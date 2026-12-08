package com.pahebatcher.app.data.image

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.pahebatcher.app.domain.image.PosterHostUrls
import com.pahebatcher.app.domain.image.PosterImageRetriever
import kotlinx.coroutines.CancellationException
import okio.Buffer

/**
 * The Coil bridge to real poster artwork (Phase B).
 *
 * Registered ONCE by `PaheBatcherApplication` via
 * `SingletonImageLoader.setSafe { ImageLoader.Builder(...).components { add(Factory) } }`.
 *
 * Two design facts, both verified against Coil 3.6.3 bytecode/source:
 *
 * * **Factory gate** — [Factory.create] claims ONLY
 *   `https://i.animepahe.pw/...` URLs ([PosterHostUrls]); everything else
 *   returns `null`, which makes Coil's `newFetcher` continue to the next
 *   factory (the ServiceLoader OkHttp fetcher) — so every non-poster image
 *   request keeps its existing pipeline byte-for-byte.
 * * **Never return null from [fetch]** — `EngineInterceptor.fetch` loops to
 *   the NEXT fetcher when `fetch()` returns null; a null here would send a
 *   native OkHttp request at the Cloudflare image host (403 challenge).
 *   Failures therefore THROW: `EngineInterceptor.intercept` converts any
 *   non-cancellation Throwable into `ErrorResult`, which `PosterImage`
 *   renders as its monogram placeholder.
 *
 * Cancellation propagates untouched (a scrolled-away row stops waiting);
 * every other failure degrades to the placeholder, never a crash.
 */
class PosterImageFetcher(
    private val url: String,
    private val options: Options,
    private val retriever: PosterImageRetriever,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val bytes = try {
            retriever.retrieve(url)
        } catch (e: CancellationException) {
            throw e
        } ?: throw PosterFetchException()
        // Buffer-backed source: BitmapFactoryDecoder reads it as a stream;
        // the EngineInterceptor closes the source when the load finishes.
        return SourceFetchResult(
            source = ImageSource(Buffer().write(bytes), options.fileSystem),
            mimeType = null, // decoder sniffs the bytes themselves
            dataSource = DataSource.NETWORK,
        )
    }

    /**
     * Claims poster URLs only. Registered BEFORE the ServiceLoader OkHttp
     * fetcher (user components are prepended), and the typed data here is
     * `coil3.Uri` (String requests are mapped by `StringMapper` first) —
     * the OkHttp factory can never be reached for a poster URL.
     */
    class Factory(
        private val retriever: PosterImageRetriever,
    ) : Fetcher.Factory<coil3.Uri> {

        override fun create(
            data: coil3.Uri,
            options: Options,
            loader: ImageLoader,
        ): Fetcher? {
            val url = data.toString()
            if (!PosterHostUrls.isPosterUrl(url)) return null
            return PosterImageFetcher(url, options, retriever)
        }
    }
}

/**
 * Thrown when poster retrieval yields no usable bytes. Message is a fixed,
 * URL-free token (AGENTS §10 — no cookies, tokens or page bodies anywhere).
 */
class PosterFetchException : RuntimeException("poster retrieval failed")
