package com.pahebatcher.app.domain.image

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase B gate tests for the ONE rule that decides which URLs the poster
 * bridge may touch (AGENTS §11 — narrow, explicit surface).
 */
class PosterHostUrlsTest {

    private val realPoster =
        "https://i.animepahe.pw/uploads/posters/93a/0123456789abcdef.webp"

    // --- isPosterUrl -------------------------------------------------------

    @Test
    fun `real poster url shape is accepted`() {
        assertTrue(PosterHostUrls.isPosterUrl(realPoster))
    }

    @Test
    fun `poster url without file extension on image host is accepted as path`() {
        // The gate is host+charset based; path shape is not over-constrained.
        assertTrue(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/uploads/posters/x/y"))
    }

    @Test
    fun `cleartext http scheme is rejected`() {
        assertFalse(
            PosterHostUrls.isPosterUrl("http://i.animepahe.pw/uploads/posters/93a/x.webp"),
        )
    }

    @Test
    fun `other hosts are rejected`() {
        assertFalse(PosterHostUrls.isPosterUrl("https://evil.example/x.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://animepahe.com/uploads/x.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw.evil.example/x.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://xi.animepahe.pw/x.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw@evil.example/x.webp"))
    }

    @Test
    fun `userinfo and port tricks are rejected`() {
        assertFalse(PosterHostUrls.isPosterUrl("https://user@i.animepahe.pw/x.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw:8443/x.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw./x.webp"))
    }

    @Test
    fun `javascript-string-breaking characters in the path are rejected`() {
        // The path is interpolated into evaluateJavascript — anything that
        // could alter that script must never pass the gate.
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a'b.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a\"b.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a\\b.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a b.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a\nb.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a;b.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a`b.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a\${b}.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a?b=1"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a#b"))
        assertFalse(PosterHostUrls.isPosterUrl("https://i.animepahe.pw/a=b"))
    }

    @Test
    fun `null empty and non-http values are rejected`() {
        assertFalse(PosterHostUrls.isPosterUrl(null))
        assertFalse(PosterHostUrls.isPosterUrl(""))
        assertFalse(PosterHostUrls.isPosterUrl("ftp://i.animepahe.pw/x.webp"))
        assertFalse(PosterHostUrls.isPosterUrl("file:///etc/passwd"))
        assertFalse(PosterHostUrls.isPosterUrl(realPoster + "?token=abc"))
    }

    // --- isImageHostUrl (warm-up / redirect enforcement) -------------------

    @Test
    fun `image host root and subpaths are image-host urls`() {
        assertTrue(PosterHostUrls.isImageHostUrl("https://i.animepahe.pw/"))
        assertTrue(PosterHostUrls.isImageHostUrl("https://i.animepahe.pw"))
        assertTrue(PosterHostUrls.isImageHostUrl(realPoster))
        assertTrue(PosterHostUrls.isImageHostUrl("https://i.animepahe.pw/anything/else?x=1#f"))
    }

    @Test
    fun `redirects off the image host are not image-host urls`() {
        assertFalse(PosterHostUrls.isImageHostUrl("https://evil.example/"))
        assertFalse(PosterHostUrls.isImageHostUrl("http://i.animepahe.pw/"))
        assertFalse(PosterHostUrls.isImageHostUrl("https://i.animepahe.pw.evil.example/"))
        assertFalse(PosterHostUrls.isImageHostUrl("https://user@i.animepahe.pw/"))
        assertFalse(PosterHostUrls.isImageHostUrl(null))
    }
}
