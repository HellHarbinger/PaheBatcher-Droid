package com.pahebatcher.app.data.image

import coil3.disk.DiskCache
import com.pahebatcher.app.domain.image.PosterHostGateway
import com.pahebatcher.app.domain.image.PosterHostResult
import com.pahebatcher.app.domain.image.PosterHostUrls
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Phase B unit tests for the poster retriever pipeline: host gate, disk
 * cache, single-flight coalescing, bounded retry, cancellation semantics,
 * validation (signature/size/decode), and lock release — all against a fake
 * [PosterHostGateway] (mocks allowed in tests, never in production — AGENTS §5).
 */
class PosterImageRetrieverImplTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val posterUrl = "https://i.animepahe.pw/uploads/posters/93a/abc.webp"
    private val otherUrl = "https://i.animepahe.pw/uploads/posters/93a/def.webp"

    private val gatewayCalls = CopyOnWriteArrayList<String>()
    private lateinit var pageLock: Mutex
    private lateinit var diskCache: DiskCache
    private var handler: suspend (String) -> PosterHostResult = { unreachable("unset") }

    private val webp: ByteArray = ByteArray(64).also {
        it[0] = 0x52; it[1] = 0x49; it[2] = 0x46; it[3] = 0x46
        it[8] = 0x57; it[9] = 0x45; it[10] = 0x42; it[11] = 0x50
    }

    @Before
    fun setUp() {
        gatewayCalls.clear()
        pageLock = Mutex()
        diskCache = DiskCache.Builder()
            .directory(temporaryFolder.newFolder("poster-cache").absolutePath.toPath())
            .maxSizeBytes(8L * 1024 * 1024)
            .build()
        handler = { unreachable("no gateway call expected") }
    }

    @After
    fun tearDown() {
        diskCache.shutdown()
    }

    private fun newRetriever(
        decodeProbe: (ByteArray) -> Boolean = { true },
    ): PosterImageRetrieverImpl {
        val gateway = object : PosterHostGateway {
            override suspend fun fetchPosterBytes(
                url: String,
                timeoutMs: Long,
            ): PosterHostResult {
                gatewayCalls += url
                return handler(url)
            }
        }
        return PosterImageRetrieverImpl(
            gateway = gateway,
            pageLock = pageLock,
            diskCache = lazy { diskCache },
            decodeProbe = decodeProbe,
            fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
    }

    private fun ok(url: String, bytes: ByteArray = webp): PosterHostResult =
        PosterHostResult(
            success = true,
            bytes = bytes,
            contentType = "image/webp",
            statusCode = 200,
            error = null,
            finalUrl = url,
        )

    private fun fail(error: String): PosterHostResult =
        PosterHostResult.failure(error, statusCode = 403)

    private fun unreachable(message: String): PosterHostResult =
        throw AssertionError(message)

    // --- host gate ---------------------------------------------------------

    @Test
    fun invalidUrlNeverTouchesGateway() = runBlocking {
        val retriever = newRetriever()
        assertNull(retriever.retrieve("https://evil.example/x.webp"))
        assertNull(retriever.retrieve("http://i.animepahe.pw/x.webp"))
        assertNull(retriever.retrieve("https://i.animepahe.pw.evil.example/x.webp"))
        assertNull(retriever.retrieve("https://user@i.animepahe.pw/x.webp"))
        assertNull(retriever.retrieve("https://i.animepahe.pw/a'b.webp"))
        assertNull(retriever.retrieve(""))
        assertTrue("gateway must stay untouched", gatewayCalls.isEmpty())
    }

    // --- success + disk cache ---------------------------------------------

    @Test
    fun successIsReturnedAndCachedOnDisk() = runBlocking {
        handler = { ok(it) }
        val retriever = newRetriever()

        val first = retriever.retrieve(posterUrl)
        assertArrayEquals(webp, first)
        assertEquals(1, gatewayCalls.size)

        val snapshot = diskCache.openSnapshot(posterUrl)
        assertNotNull("validated bytes must be disk-cached", snapshot)
        snapshot?.close()

        val second = retriever.retrieve(posterUrl)
        assertArrayEquals(webp, second)
        assertEquals("disk hit must skip the gateway", 1, gatewayCalls.size)
    }

    @Test
    fun diskHitSurvivesAcrossRetrieverInstances() = runBlocking {
        handler = { ok(it) }
        newRetriever().retrieve(posterUrl)
        assertEquals(1, gatewayCalls.size)

        val fresh = newRetriever()
        assertArrayEquals(webp, fresh.retrieve(posterUrl))
        assertEquals(1, gatewayCalls.size)
    }

    // --- coalescing --------------------------------------------------------

    @Test
    fun duplicateRequestsCoalesceIntoOneGatewayCall() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        handler = { gate.await(); ok(it) }
        val retriever = newRetriever()

        val a = async { retriever.retrieve(posterUrl) }
        val b = async { retriever.retrieve(posterUrl) }
        val c = async { retriever.retrieve(posterUrl) }
        delay(200)
        gate.complete(Unit)

        assertArrayEquals(webp, a.await())
        assertArrayEquals(webp, b.await())
        assertArrayEquals(webp, c.await())
        assertEquals("exactly one shared fetch", 1, gatewayCalls.size)
    }

    @Test
    fun distinctUrlsAreFetchedSeparately() = runBlocking {
        handler = { delay(30); ok(it) }
        val retriever = newRetriever()

        val one = async { retriever.retrieve(posterUrl) }
        val two = async { retriever.retrieve(otherUrl) }

        assertArrayEquals(webp, one.await())
        assertArrayEquals(webp, two.await())
        assertEquals(2, gatewayCalls.size)
        assertTrue(gatewayCalls.contains(posterUrl))
        assertTrue(gatewayCalls.contains(otherUrl))
    }

    // --- retry -------------------------------------------------------------

    @Test
    fun transientFailureIsRetriedOnceAndSucceeds() = runBlocking {
        var attempt = 0
        handler = {
            if (++attempt == 1) fail("fetch-timeout") else ok(it)
        }
        val retriever = newRetriever()

        assertArrayEquals(webp, retriever.retrieve(posterUrl))
        assertEquals("one failure + one retry", 2, gatewayCalls.size)
    }

    @Test
    fun persistentFailureReturnsNullAndIsNeverCached() = runBlocking {
        handler = { fail("session-not-ready") }
        val retriever = newRetriever()

        assertNull(retriever.retrieve(posterUrl))
        assertEquals(2, gatewayCalls.size)

        assertNull(retriever.retrieve(posterUrl))
        assertEquals("failures must not be cached", 4, gatewayCalls.size)
        assertNull(diskCache.openSnapshot(posterUrl)?.also { it.close() })
    }

    @Test
    fun gatewayExceptionDegradesToNull() = runBlocking {
        handler = { throw IllegalStateException("boom") }
        val retriever = newRetriever()

        assertNull(retriever.retrieve(posterUrl))
        assertEquals(2, gatewayCalls.size)
    }

    // --- validation --------------------------------------------------------

    @Test
    fun htmlPayloadIsRejectedAndNotCached() = runBlocking {
        handler = {
            PosterHostResult(
                success = true,
                bytes = "<!DOCTYPE html><html>challenge</html>".toByteArray(),
                contentType = "image/webp",
                statusCode = 200,
                error = null,
                finalUrl = it,
            )
        }
        val retriever = newRetriever()

        assertNull(retriever.retrieve(posterUrl))
        assertNull("not cached — retried", retriever.retrieve(posterUrl))
        assertEquals("one gateway call per retrieve; validation runs after the retry loop", 2, gatewayCalls.size)
        assertNull(diskCache.openSnapshot(posterUrl)?.also { it.close() })
    }

    @Test
    fun emptyPayloadIsRejected() = runBlocking {
        handler = { ok(it, ByteArray(0)) }
        val retriever = newRetriever()

        assertNull(retriever.retrieve(posterUrl))
        assertNull(retriever.retrieve(posterUrl))
        assertEquals("one gateway call per retrieve — validation runs after the retry loop", 2, gatewayCalls.size)
    }

    @Test
    fun oversizePayloadIsRejected() = runBlocking {
        val oversize = ByteArray(PosterHostUrls.MAX_POSTER_BYTES + 1).also {
            it[0] = 0x52; it[1] = 0x49; it[2] = 0x46; it[3] = 0x46
            it[8] = 0x57; it[9] = 0x45; it[10] = 0x42; it[11] = 0x50
        }
        handler = { ok(it, oversize) }
        val retriever = newRetriever()

        assertNull(retriever.retrieve(posterUrl))
        assertNull(retriever.retrieve(posterUrl))
        assertEquals("one gateway call per retrieve — validation runs after the retry loop", 2, gatewayCalls.size)
        assertNull(diskCache.openSnapshot(posterUrl)?.also { it.close() })
    }

    @Test
    fun undecodablePayloadIsRejectedByProbe() = runBlocking {
        handler = { ok(it) }
        val retriever = newRetriever(decodeProbe = { false })

        assertNull(retriever.retrieve(posterUrl))
        assertNull(retriever.retrieve(posterUrl))
        assertEquals("one gateway call per retrieve — validation runs after the retry loop", 2, gatewayCalls.size)
        assertNull(diskCache.openSnapshot(posterUrl)?.also { it.close() })
    }

    // --- cancellation ------------------------------------------------------

    @Test
    fun cancelledWaiterDoesNotCancelTheSharedFetch() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        handler = { gate.await(); ok(it) }
        val retriever = newRetriever()

        val first = async { retriever.retrieve(posterUrl) }
        delay(100)
        first.cancelAndJoin()
        assertTrue(first.isCancelled)

        // The shared fetch (owned by the retriever's scope) is still running;
        // a later waiter joins it and still receives the bytes.
        val second = async { retriever.retrieve(posterUrl) }
        delay(50)
        gate.complete(Unit)

        assertArrayEquals(webp, second.await())
        assertEquals("still one shared fetch", 1, gatewayCalls.size)
    }

    @Test
    fun callerCancellationPropagatesOut() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        handler = { gate.await(); ok(it) }
        val retriever = newRetriever()

        val waiter = async { retriever.retrieve(posterUrl) }
        delay(100)
        waiter.cancelAndJoin()
        assertTrue(waiter.isCancelled)

        gate.complete(Unit)
        delay(100) // let the orphaned fetch finish cleanly
    }

    // --- lock discipline ---------------------------------------------------

    @Test
    fun pageLockIsReleasedAfterFailure() = runBlocking {
        handler = { fail("fetch-timeout") }
        val retriever = newRetriever()

        assertNull(retriever.retrieve(posterUrl))
        assertTrue("page lock must be free for the next page operation", pageLock.tryLock())
        pageLock.unlock()
    }

    @Test
    fun pageLockIsReleasedAfterSuccess() = runBlocking {
        handler = { ok(it) }
        val retriever = newRetriever()

        assertNotNull(retriever.retrieve(posterUrl))
        assertTrue(pageLock.tryLock())
        pageLock.unlock()
    }

    @Test
    fun pageLockIsHeldDuringTheFetch() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        handler = { gate.await(); ok(it) }
        val retriever = newRetriever()

        val waiter = async { retriever.retrieve(posterUrl) }
        delay(300)
        assertTrue("fetch runs under the shared page lock", pageLock.isLocked)
        gate.complete(Unit)
        waiter.await()
        assertTrue(pageLock.tryLock())
        pageLock.unlock()
    }

    // --- stale/racing repeats ---------------------------------------------

    @Test
    fun racingRepeatAfterCompletionServesCachedBytes() = runBlocking {
        handler = { delay(30); ok(it) }
        val retriever = newRetriever()

        repeat(3) {
            assertArrayEquals(webp, retriever.retrieve(posterUrl))
        }
        assertEquals("first call fetches, the rest are disk hits", 1, gatewayCalls.size)
    }

    @Test
    fun gatewayFailureThenCacheBypassGivesFreshResult() = runBlocking {
        // A failed first attempt caches nothing; after the gateway recovers,
        // the next retrieve performs a REAL fetch (no stale failure stored).
        var down = true
        handler = {
            if (down) fail("fetch-timeout") else ok(it)
        }
        val retriever = newRetriever()

        assertNull(retriever.retrieve(posterUrl))
        down = false
        assertArrayEquals(webp, retriever.retrieve(posterUrl))
        assertEquals(3, gatewayCalls.size) // 2 failed attempts + 1 success
    }
}
