package com.pahebatcher.app.data.session

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pahebatcher.app.domain.image.PosterImageValidator
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase B device proof: the NARROW poster bridge ([AndroidCloudflareSession]
 * as `PosterHostGateway`) retrieves REAL image bytes through the ONE session
 * WebView — the mechanism Phase A validated with disposable probes, now
 * exercised through the production entry point.
 *
 * Real poster URLs arrive as `-e posterUrls 'url1|url2'` (never fabricated —
 * AGENTS §15/§10). Evidence is logged under the `PosterGateway` tag: status,
 * content type, byte count and a header-only decode of every payload. No
 * cookie, token or page body is ever logged.
 */
@RunWith(AndroidJUnit4::class)
class PosterHostGatewayDeviceTest {

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private val posterUrls: List<String> by lazy {
        InstrumentationRegistry.getArguments()
            .getString("posterUrls")
            ?.split("|")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    private lateinit var session: AndroidCloudflareSession

    @Before
    fun setUp() {
        session = AndroidCloudflareSession(context, AndroidSessionPersistence(context))
    }

    @After
    fun tearDown() {
        try {
            session.releaseSession()
        } catch (t: Throwable) {
            // teardown must never mask a test result
        }
    }

    @Test
    fun realPosterUrlsReturnDecodableImageBytesThroughTheSession() {
        assumeTrue("posterUrls argument required", posterUrls.size >= 2)

        for (url in posterUrls.take(2)) {
            val result = runBlocking {
                session.fetchPosterBytes(url, timeoutMs = 30_000L)
            }
            Log.i(
                TAG,
                "GATEWAY success=${result.success} status=${result.statusCode} " +
                    "ct=${result.contentType} bytes=${result.bytes?.size ?: -1} " +
                    "err=${result.error}",
            )
            assertTrue("poster fetch must succeed: err=${result.error}", result.success)

            val bytes = result.bytes!!
            assertTrue("payload must be substantial (${bytes.size})", bytes.size > 10_000)
            assertTrue(
                "payload must carry a real image signature",
                PosterImageValidator.hasImageSignature(bytes),
            )
            assertTrue(
                "content type must be an image (${result.contentType})",
                result.contentType.startsWith("image/"),
            )

            // Header-only decode — proves the bytes really decode (Phase A gate
            // semantics) without allocating the full bitmap.
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            Log.i(
                TAG,
                "GATEWAY decoded=${options.outWidth}x${options.outHeight} " +
                    "mime=${options.outMimeType}",
            )
            assertTrue(
                "payload must decode to positive dimensions",
                options.outWidth > 0 && options.outHeight > 0,
            )
        }

        // Repeat within the same session: warm origin + memory/disk of the
        // bridge — the second round must succeed again (Phase A repeatability
        // gate, now through production code).
        val repeat = runBlocking {
            session.fetchPosterBytes(posterUrls[0], timeoutMs = 30_000L)
        }
        Log.i(
            TAG,
            "GATEWAY repeat success=${repeat.success} bytes=${repeat.bytes?.size ?: -1}",
        )
        assertTrue("repeat fetch within one session must succeed", repeat.success)
    }

    @Test
    fun nonPosterUrlsAreRejectedBeforeAnySessionWork() = runBlocking {
        val rejected = listOf(
            "https://evil.example/uploads/posters/x.webp",
            "http://i.animepahe.pw/uploads/posters/x.webp",
            "https://i.animepahe.pw.evil.example/x.webp",
            "https://user@i.animepahe.pw/x.webp",
            "https://i.animepahe.pw/a'b.webp",
            "file:///etc/passwd",
        )
        for (url in rejected) {
            val result = session.fetchPosterBytes(url, timeoutMs = 5_000L)
            Log.i(TAG, "REJECT success=${result.success} err=${result.error}")
            assertTrue("must be rejected: $url", !result.success)
            assertEquals("rejected-url", result.error)
        }
    }

    private companion object {
        const val TAG = "PosterGateway"
    }
}
