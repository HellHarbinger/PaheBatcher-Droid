package com.pahebatcher.app.domain.image

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase B: byte-level poster validation — empty, HTML-challenge, truncated
 * and garbage payloads must never be accepted as image data (AGENTS §12).
 */
class PosterImageValidatorTest {

    private fun webpBytes(size: Int = 64): ByteArray {
        val bytes = ByteArray(size)
        // RIFF....WEBP (WEBP magic only when the header can complete)
        bytes[0] = 0x52; bytes[1] = 0x49; bytes[2] = 0x46; bytes[3] = 0x46
        if (size >= 12) {
            bytes[8] = 0x57; bytes[9] = 0x45; bytes[10] = 0x42; bytes[11] = 0x50
        }
        return bytes
    }

    @Test
    fun `webp signature is accepted`() {
        assertTrue(PosterImageValidator.hasImageSignature(webpBytes()))
    }

    @Test
    fun `jpeg signature is accepted`() {
        assertTrue(
            PosterImageValidator.hasImageSignature(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())),
        )
    }

    @Test
    fun `png signature is accepted`() {
        val png = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00,
        )
        assertTrue(PosterImageValidator.hasImageSignature(png))
    }

    @Test
    fun `gif signatures are accepted`() {
        assertTrue(
            PosterImageValidator.hasImageSignature("GIF89a....".toByteArray()),
        )
        assertTrue(
            PosterImageValidator.hasImageSignature("GIF87a....".toByteArray()),
        )
    }

    @Test
    fun `empty payload is rejected`() {
        assertFalse(PosterImageValidator.hasImageSignature(ByteArray(0)))
    }

    @Test
    fun `html challenge document is rejected`() {
        val html = "<!DOCTYPE html><html><head><title>Just a moment...</title>"
            .toByteArray()
        assertFalse(PosterImageValidator.hasImageSignature(html))
        assertFalse(
            PosterImageValidator.hasImageSignature("  \n<!doctype html>".toByteArray()),
        )
    }

    @Test
    fun `truncated riff header is rejected`() {
        // 4 bytes: RIFF — cannot complete the 12-byte WebP header.
        assertFalse(
            PosterImageValidator.hasImageSignature("RIFF".toByteArray()),
        )
        assertFalse(
            PosterImageValidator.hasImageSignature(webpBytes(size = 11)),
        )
    }

    @Test
    fun `truncated jpeg header is rejected`() {
        assertFalse(
            PosterImageValidator.hasImageSignature(byteArrayOf(0xFF.toByte(), 0xD8.toByte())),
        )
    }

    @Test
    fun `random garbage is rejected`() {
        val garbage = ByteArray(256) { (it * 37 % 251).toByte() }
        assertFalse(PosterImageValidator.hasImageSignature(garbage))
    }

    @Test
    fun `webp magic at wrong offset is rejected`() {
        val bytes = ByteArray(32)
        bytes[4] = 0x52; bytes[5] = 0x49; bytes[6] = 0x46; bytes[7] = 0x46
        assertFalse(PosterImageValidator.hasImageSignature(bytes))
    }
}
