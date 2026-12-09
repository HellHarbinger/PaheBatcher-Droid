package com.pahebatcher.app.domain.image

/**
 * Centralised poster-image byte retrieval (Phase B — live poster artwork).
 *
 * The Coil fetcher in `data.image` delegates here; this interface is the
 * seam that unit tests substitute with a fake. Contract:
 *
 * * Returns the raw image bytes for a poster URL, or `null` on ANY failure
 *   (unreachable host, Cloudflare refusal, timeout, oversized body, HTML
 *   challenge page, undecodable bytes, destroyed WebView, cancellation of
 *   internal work). `null` means "no image" — callers degrade to their
 *   placeholder, never to an error state.
 * * Never throws for ordinary failures; `CancellationException` propagates
 *   so a cancelled Coil request stops waiting.
 * * Never logs URLs, cookies, tokens or clearance material (AGENTS §10).
 * * Implementations must be safe to call concurrently: duplicate requests
 *   for the same URL are coalesced, distinct URLs are bounded, and no call
 *   may run on the main thread's expense path or block it.
 */
interface PosterImageRetriever {

    /**
     * Retrieve poster bytes for [url].
     *
     * @param url a poster URL as carried by the UI (validated by
     *   [PosterHostUrls] before any network activity; implementations
     *   re-validate defensively).
     * @return the image bytes, or `null` when no valid image could be
     *   retrieved.
     */
    suspend fun retrieve(url: String): ByteArray?
}
