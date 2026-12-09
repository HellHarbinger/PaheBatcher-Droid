package com.pahebatcher.app.data.image

import coil3.disk.DiskCache
import com.pahebatcher.app.domain.image.PosterHostGateway
import com.pahebatcher.app.domain.image.PosterHostUrls
import com.pahebatcher.app.domain.image.PosterImageRetriever
import com.pahebatcher.app.domain.image.PosterImageValidator
import com.pahebatcher.app.logging.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * Production [PosterImageRetriever]: one validated, cached byte-retrieval
 * pipeline over the ONE session WebView.
 *
 * Layering (AGENTS §4/§11/§12):
 *
 * ```
 * Coil fetcher → retrieve(url)
 *   1. host validation        (PosterHostUrls — reject before any activity)
 *   2. disk cache lookup      (stable URL key; hit = zero WebView work)
 *   3. single-flight fetch    (duplicate URLs coalesce onto ONE gateway call)
 *        → pageLock.withLock  (the shared lock — serialises against bridge/resolver)
 *        → gateway.fetchPosterBytes (bounded by FETCH_TIMEOUT_MS)
 *        → bounded retry (FETCH_ATTEMPTS, RETRY_DELAY_MS)
 *   4. validation             (signature ceiling + decode probe)
 *   5. disk cache write       (ONLY validated image bytes; never failures)
 * ```
 *
 * Semantics:
 *
 * * **Cancellation**: a cancelled waiter stops waiting but does NOT cancel
 *   the shared fetch — other waiters (and the disk cache) still benefit.
 * * **Coalescing**: exactly one gateway call per URL at a time; the loser of
 *   a start race cancels its unstarted coroutine (no duplicate WebView work).
 * * **Retry**: bounded to [FETCH_ATTEMPTS] with a fixed delay; no unbounded
 *   loops, no polling of any kind.
 * * **Never the main thread**: disk work and the fetch coroutine run on
 *   [Dispatchers] dispatchers; the gateway itself hops to the main thread
 *   only for the WebView operations Android requires.
 * * **Logging**: only URL-free reason tokens (AGENTS §10).
 */
class PosterImageRetrieverImpl(
    private val gateway: PosterHostGateway,
    private val pageLock: Mutex,
    private val diskCache: Lazy<DiskCache?>,
    private val decodeProbe: (ByteArray) -> Boolean = BitmapImageProbe::isDecodable,
    private val fetchScope: CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : PosterImageRetriever {

    /** In-flight fetches by URL — the coalescing table. */
    private val inFlight = ConcurrentHashMap<String, Deferred<ByteArray?>>()

    override suspend fun retrieve(url: String): ByteArray? {
        // 1) Host gate — same rule as the fetcher factory and the gateway.
        if (!PosterHostUrls.isPosterUrl(url)) return null

        // 2) Disk cache (stable URL key). Transient failures are never
        //    written, so a hit is always validated image bytes.
        withContext(Dispatchers.IO) { readFromDisk(url) }?.let { return it }

        // 3) Single-flight: join an existing fetch or become the owner.
        //    LAZY start keeps "insert" and "start" atomic with respect to
        //    the putIfAbsent race — no duplicate gateway call can slip in.
        val created = fetchScope.async(start = CoroutineStart.LAZY) { fetchAndStore(url) }
        val existing = inFlight.putIfAbsent(url, created)
        if (existing != null) {
            created.cancel() // lost the race — never started, no side effects
            return awaitShared(existing)
        }
        created.invokeOnCompletion { inFlight.remove(url, created) }
        created.start()
        return awaitShared(created)
    }

    /**
     * Await a shared fetch: caller cancellation stops ONLY this waiter; the
     * fetch itself belongs to [fetchScope] and keeps running for everyone
     * else (its result still lands in the disk cache).
     */
    private suspend fun awaitShared(deferred: Deferred<ByteArray?>): ByteArray? = try {
        deferred.await()
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        // fetchAndStore is written not to throw; belt-and-braces so an
        // unexpected failure degrades to "no image", never a crash.
        null
    }

    /** Validate → decode-probe → cache → return. Never throws (except cancellation). */
    private suspend fun fetchAndStore(url: String): ByteArray? {
        val bytes = fetchWithRetry(url) ?: return null
        if (!PosterImageValidator.hasImageSignature(bytes)) {
            AppLog.w(TAG, "Poster rejected: bad signature size=${bytes.size}")
            return null
        }
        if (bytes.size > PosterHostUrls.MAX_POSTER_BYTES) {
            AppLog.w(TAG, "Poster rejected: oversize size=${bytes.size}")
            return null
        }
        if (!decodeProbe(bytes)) {
            AppLog.w(TAG, "Poster rejected: decode failed size=${bytes.size}")
            return null
        }
        withContext(Dispatchers.IO) { writeToDisk(url, bytes) }
        return bytes
    }

    /** Bounded attempts around the locked gateway call. */
    private suspend fun fetchWithRetry(url: String): ByteArray? {
        var lastError = "unknown"
        for (attempt in 1..FETCH_ATTEMPTS) {
            val result = try {
                pageLock.withLock {
                    gateway.fetchPosterBytes(url, FETCH_TIMEOUT_MS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                AppLog.w(TAG, "Poster gateway failure: ${t.javaClass.simpleName}")
                null
            }
            if (result != null && result.success && result.bytes != null) {
                return result.bytes
            }
            lastError = result?.error ?: "gateway-exception"
            if (attempt < FETCH_ATTEMPTS) delay(RETRY_DELAY_MS)
        }
        AppLog.w(TAG, "Poster fetch failed after $FETCH_ATTEMPTS attempts: err=$lastError")
        return null
    }

    /** Disk hit → bytes, miss/corruption → null (best-effort, never throws). */
    private fun readFromDisk(url: String): ByteArray? {
        return try {
            val cache = diskCache.value ?: return null
            val snapshot = cache.openSnapshot(url) ?: return null
            snapshot.use {
                cache.fileSystem.read(it.data) { readByteArray() }
            }
        } catch (t: Throwable) {
            null
        }
    }

    /** Write-through of VALIDATED bytes only; abort on any failure. */
    private fun writeToDisk(url: String, bytes: ByteArray) {
        try {
            val cache = diskCache.value ?: return
            val editor = cache.openEditor(url) ?: return
            var committed = false
            try {
                cache.fileSystem.write(editor.data) { write(bytes) }
                editor.commit()
                committed = true
            } finally {
                if (!committed) editor.abort()
            }
        } catch (t: Throwable) {
            // Cache is an optimisation — a failure must not fail the load.
        }
    }

    private companion object {
        const val TAG = "PosterRetriever"

        /** Hard bound for one gateway round-trip (navigation + fetch + read). */
        const val FETCH_TIMEOUT_MS = 15_000L

        /** Bounded retry: one re-attempt after a short delay. */
        const val FETCH_ATTEMPTS = 2
        const val RETRY_DELAY_MS = 300L
    }
}
