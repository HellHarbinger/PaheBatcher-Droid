package com.pahebatcher.app.domain.image

/**
 * Result of a poster-host byte fetch through the session WebView.
 *
 * A regular class (not `data class`) because it carries a [ByteArray]:
 * reference equality is the correct semantics for the payload, and the
 * generated `data class` `equals`/`copy` over a byte array would be
 * misleading.
 *
 * [error] carries only a short, URL-free reason token (AGENTS §10) —
 * never a cookie, header value, token or page body.
 */
class PosterHostResult(
    val success: Boolean,
    val bytes: ByteArray?,
    val contentType: String,
    val statusCode: Int,
    val error: String?,
    /** Final URL after redirects — host-checked by the caller. */
    val finalUrl: String,
) {
    companion object {
        fun failure(error: String, statusCode: Int = 0): PosterHostResult =
            PosterHostResult(
                success = false,
                bytes = null,
                contentType = "",
                statusCode = statusCode,
                error = error,
                finalUrl = "",
            )
    }
}

/**
 * The narrow bridge API: retrieve raw bytes of a poster-host resource
 * through the ONE session WebView.
 *
 * Why a WebView bridge at all: `i.animepahe.pw` sits behind a Cloudflare
 * managed JS challenge whose `cf_clearance` is bound to the TLS fingerprint
 * that solved it — OkHttp's differs, so native HTTP receives 403 challenge
 * pages (measured). The WebView's own fetch, running from an
 * `i.animepahe.pw` document (cross-origin JS fetch is CORS-refused —
 * measured), receives the real image bytes.
 *
 * Contract for implementations:
 *
 * * **Host restriction**: only `https://i.animepahe.pw` URLs may be
 *   fetched ([PosterHostUrls]); every other scheme/host/path is rejected
 *   before any navigation, and a redirect that leaves the host is a
 *   failure.
 * * **No session prompts**: a poster fetch must never raise
 *   [com.pahebatcher.app.domain.session.SessionRefreshSignal] — a missing
 *   poster degrades silently to the placeholder.
 * * **No navigation side effects beyond the warm-up**: implementations may
 *   navigate the shared WebView to the image host (that is required for
 *   same-origin JS fetch) but must never navigate it anywhere else, and
 *   must respect the caller's page-lock discipline (the retriever holds
 *   the shared page lock around this call).
 * * **Bounded**: every internal wait (navigation, fetch completion, chunk
 *   read-back) is bounded by [timeoutMs]-class deadlines; no unbounded
 *   polling, no main-thread blocking.
 */
interface PosterHostGateway {

    /**
     * Fetch [url]'s bytes through the session WebView.
     *
     * @param url poster URL — enforced against [PosterHostUrls].
     * @param timeoutMs upper bound for the navigation/fetch phase.
     */
    suspend fun fetchPosterBytes(url: String, timeoutMs: Long): PosterHostResult
}
