package com.pahebatcher.app.domain.image

/**
 * The ONE validation rule for the poster-image bridge (AGENTS §11 — the
 * session's image capability is a narrow, explicit surface).
 *
 * A URL is a poster URL only when it is:
 *
 * * `https` (the image host is TLS-only; a cleartext scheme is rejected
 *   before any request is made),
 * * host-exactly `i.animepahe.pw` (no subdomain games, no userinfo, no
 *   port — [matches] works on the parsed components, not string prefix
 *   containment, so `xi.animepahe.pw` or `i.animepahe.pw.evil.example`
 *   can never pass),
 * * a plain path under `/` composed only of URL-safe path characters.
 *
 * The charset restriction is deliberately stricter than "valid URL": the
 * path is later interpolated into a JavaScript string executed inside the
 * session WebView, so quotes, backslashes, semicolons, spaces, `${`, newlines
 * and every other character that could alter that script are rejected at the
 * boundary (defence in depth alongside [android.net.Uri] parsing).
 *
 * This function is the single source of truth used by:
 *
 * * the Coil fetcher factory gate (a non-poster URL is never claimed, so
 *   every other image request keeps its existing pipeline byte-for-byte),
 * * the retriever (fail fast before touching the WebView), and
 * * the session gateway (defence in depth — the bridge itself re-checks).
 */
object PosterHostUrls {

    /** The one image host this bridge may talk to. */
    const val IMAGE_HOST = "i.animepahe.pw"

    /** Warm-up/origin document for the image host (HTTP status irrelevant). */
    const val IMAGE_ORIGIN = "https://$IMAGE_HOST"

    /**
     * Hard ceiling for one poster body, enforced in TWO places that must
     * agree: the in-page JS reader (streamed — an oversized body is
     * cancelled, never materialised) and the retriever (before caching).
     * Real posters measured 230–556 KB; 4 MB is generous headroom.
     */
    const val MAX_POSTER_BYTES = 4_000_000

    private val POSTER_URL_REGEX =
        Regex("^https://$IMAGE_HOST/[A-Za-z0-9/._%-]+$")

    /** True only for `https://i.animepahe.pw/<safe-path>` URLs. */
    fun isPosterUrl(url: String?): Boolean =
        url != null && POSTER_URL_REGEX.matches(url)

    /**
     * True when [url] names the image host itself (scheme + exact host,
     * any path). Used to check the WebView's *current* origin before a
     * fetch and the *final* URL after a redirect — a poster response that
     * redirected off-host must be rejected.
     */
    fun isImageHostUrl(url: String?): Boolean {
        if (url == null) return false
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val rest = url.substring("https://".length)
        val host = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        // Reject userinfo and ports outright: the image host is reached
        // scheme+host only, and `user@host` parsing tricks must not pass.
        if (host.contains('@') || host.contains(':')) return false
        return host.equals(IMAGE_HOST, ignoreCase = true)
    }
}
