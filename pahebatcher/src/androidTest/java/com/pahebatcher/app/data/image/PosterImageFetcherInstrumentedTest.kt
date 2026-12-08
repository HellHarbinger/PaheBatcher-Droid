package com.pahebatcher.app.data.image

import android.content.Context
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.toUri
import com.pahebatcher.app.domain.image.PosterImageRetriever
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket

/**
 * Phase B: the Coil integration surface — [PosterImageFetcher.Factory] claims
 * ONLY poster-host URLs, the fetcher returns real bytes as a
 * [SourceFetchResult], failures THROW (so `EngineInterceptor` produces an
 * `ErrorResult` → PosterImage's monogram instead of falling through to the
 * native OkHttp fetcher), and a non-poster request keeps the EXISTING
 * pipeline (loopback HTTP through the ServiceLoader OkHttp fetcher).
 */
@RunWith(AndroidJUnit4::class)
class PosterImageFetcherInstrumentedTest {

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private val posterUrl = "https://i.animepahe.pw/uploads/posters/93a/abc.webp"

    private val redPng: ByteArray = run {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.RED)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        out.toByteArray()
    }

    private class FakeRetriever(
        private val bytes: ByteArray? = null,
        private val failure: (() -> Throwable)? = null,
    ) : PosterImageRetriever {
        var calls = 0
            private set

        override suspend fun retrieve(url: String): ByteArray? {
            calls++
            failure?.let { throw it() }
            return bytes
        }
    }

    private fun options(): Options = Options(context)

    private fun loaderWith(retriever: PosterImageRetriever): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(PosterImageFetcher.Factory(retriever)) }
            .build()

    // --- factory gate ------------------------------------------------------

    @Test
    fun factoryClaimsOnlyPosterHostUrls() {
        val factory = PosterImageFetcher.Factory(FakeRetriever(redPng))
        val loader = ImageLoader.Builder(context).build()

        assertNotNull(
            "poster URL must be claimed",
            factory.create(posterUrl.toUri(), options(), loader),
        )
        assertNull(
            "other hosts must fall through",
            factory.create("https://evil.example/x.webp".toUri(), options(), loader),
        )
        assertNull(
            "cleartext scheme must fall through",
            factory.create("http://i.animepahe.pw/x.webp".toUri(), options(), loader),
        )
        assertNull(
            "loopback fixtures must fall through (existing pipeline)",
            factory.create("http://127.0.0.1:1234/poster.png".toUri(), options(), loader),
        )
        assertNull(
            "userinfo tricks must fall through",
            factory.create("https://user@i.animepahe.pw/x.webp".toUri(), options(), loader),
        )
    }

    // --- fetcher behaviour -------------------------------------------------

    @Test
    fun fetchReturnsTheRetrieverBytesAsASourceResult() = runBlocking {
        val retriever = FakeRetriever(redPng)
        val fetcher = PosterImageFetcher(posterUrl, options(), retriever)

        val result = fetcher.fetch()
        assertTrue(result is SourceFetchResult)
        result as SourceFetchResult
        assertNull("decoder sniffs the bytes", result.mimeType)
        assertTrue(result.dataSource == DataSource.NETWORK)
        val source: ImageSource = result.source
        val delivered = source.source().readByteArray()
        assertArrayEquals(redPng, delivered)
        source.close()
        assertTrue(retriever.calls == 1)
    }

    @Test
    fun fetchThrowsWhenTheRetrieverYieldsNothing() = runBlocking {
        // Returning null instead of throwing would make EngineInterceptor try
        // the NEXT fetcher — a native OkHttp request at the Cloudflare image
        // host. The exception is what produces ErrorResult → monogram.
        val fetcher = PosterImageFetcher(posterUrl, options(), FakeRetriever(bytes = null))
        try {
            fetcher.fetch()
            fail("expected PosterFetchException")
        } catch (expected: PosterFetchException) {
            // URL-free fixed message by construction (AGENTS §10)
            assertTrue(expected.message == "poster retrieval failed")
        }
    }

    @Test
    fun fetchPropagatesCancellationUntouched() = runBlocking {
        val fetcher = PosterImageFetcher(
            posterUrl,
            options(),
            FakeRetriever(failure = { CancellationException("cancelled") }),
        )
        try {
            fetcher.fetch()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // must rethrow as-is so a cancelled Coil request stops cleanly
        }
    }

    // --- full Coil pipeline ------------------------------------------------

    @Test
    fun posterRequestExecutesThroughOurFetcherAndCaches() = runBlocking {
        val retriever = FakeRetriever(redPng)
        val loader = loaderWith(retriever)

        val first = loader.execute(ImageRequest.Builder(context).data(posterUrl).build())
        assertTrue("first load: $first", first is SuccessResult)
        assertTrue("our fetcher must serve the request", retriever.calls == 1)

        // Same URL again → Coil's memory cache (UriKeyer) — no second fetch.
        val second = loader.execute(ImageRequest.Builder(context).data(posterUrl).build())
        assertTrue("second load: $second", second is SuccessResult)
        assertTrue("memory cache must absorb the repeat", retriever.calls == 1)

        // A DIFFERENT poster URL is a different key → real fetch again.
        val other = loader.execute(
            ImageRequest.Builder(context)
                .data("https://i.animepahe.pw/uploads/posters/93a/def.webp")
                .build(),
        )
        assertTrue("other poster: $other", other is SuccessResult)
        assertTrue(retriever.calls == 2)
    }

    @Test
    fun posterRequestFailureDegradesToErrorResultNotACrash() = runBlocking {
        val loader = loaderWith(FakeRetriever(bytes = null))
        val result = loader.execute(ImageRequest.Builder(context).data(posterUrl).build())
        assertTrue(
            "failure must become ErrorResult (monogram path): $result",
            result is coil3.request.ErrorResult,
        )
    }

    @Test
    fun nonPosterRequestStillUsesTheStandardNetworkFetcher() = runBlocking {
        // Our factory returns null for loopback → ServiceLoader OkHttp fetcher
        // handles it exactly as before Phase B (existing behaviour preserved).
        val retriever = FakeRetriever(redPng)
        val loader = loaderWith(retriever)
        val server = LoopbackImageServer(redPng)
        try {
            val result = loader.execute(
                ImageRequest.Builder(context).data(server.url).build(),
            )
            assertTrue("loopback must load via the standard chain: $result", result is SuccessResult)
            assertTrue(
                "our poster fetcher must NOT claim a loopback URL",
                retriever.calls == 0,
            )
        } finally {
            server.close()
        }
    }

    // --- minimal loopback fixture (same pattern as PosterMetadataRenderTest)

    private class LoopbackImageServer(bytes: ByteArray) {
        private val body = bytes
        private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))

        val url: String = "http://127.0.0.1:${server.localPort}/poster.png"

        private val worker = Thread {
            try {
                while (!server.isClosed) {
                    val client = try {
                        server.accept()
                    } catch (e: IOException) {
                        break
                    }
                    try {
                        client.soTimeout = 2_000
                        val input = client.getInputStream()
                        val buffer = ByteArray(8_192)
                        val request = StringBuilder()
                        while (request.length < 16_384 && !request.contains("\r\n\r\n")) {
                            val read = try {
                                input.read(buffer)
                            } catch (e: IOException) {
                                break
                            }
                            if (read <= 0) break
                            request.append(String(buffer, 0, read, Charsets.ISO_8859_1))
                        }
                        val output = client.getOutputStream()
                        output.write(
                            (
                                "HTTP/1.1 200 OK\r\n" +
                                    "Content-Type: image/png\r\n" +
                                    "Content-Length: ${body.size}\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray(Charsets.US_ASCII),
                        )
                        output.write(body)
                        output.flush()
                    } finally {
                        try {
                            client.close()
                        } catch (e: IOException) {
                            // connection already gone — nothing to release
                        }
                    }
                }
            } catch (e: IOException) {
                // server closed — expected teardown
            }
        }.apply {
            isDaemon = true
            start()
        }

        fun close() {
            try {
                server.close()
            } catch (e: IOException) {
                // already closed
            }
        }
    }
}
