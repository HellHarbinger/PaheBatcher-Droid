package com.pahebatcher.app.domain.image

/**
 * Pure byte-level validation for poster images (no Android types — unit
 * testable on the JVM).
 *
 * The session gateway already enforces HTTP status, an image content type
 * and the byte ceiling while streaming; these checks are the retriever's
 * defence in depth (AGENTS §12 — incomplete/invalid data must never be
 * treated as completed):
 *
 * * [hasImageSignature] rejects an empty body, an HTML challenge/document
 *   that slipped through, and truncated files whose header cannot complete.
 * * The decode probe (data layer, injected into the retriever) proves the
 *   bytes actually decode to a bitmap with real dimensions before they are
 *   cached or handed to Coil.
 */
object PosterImageValidator {

    /** True only for a plausible JPEG/PNG/WebP/GIF header. */
    fun hasImageSignature(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        // '<' can only begin markup — an HTML body is never a poster.
        if (bytes[0] == '<'.code.toByte()) return false
        return isJpeg(bytes) || isPng(bytes) || isWebp(bytes) || isGif(bytes)
    }

    private fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            u8(bytes, 0) == 0xFF && u8(bytes, 1) == 0xD8 && u8(bytes, 2) == 0xFF

    private fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 8 &&
            u8(bytes, 0) == 0x89 && u8(bytes, 1) == 0x50 &&
            u8(bytes, 2) == 0x4E && u8(bytes, 3) == 0x47 &&
            u8(bytes, 4) == 0x0D && u8(bytes, 5) == 0x0A &&
            u8(bytes, 6) == 0x1A && u8(bytes, 7) == 0x0A

    private fun isWebp(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            u8(bytes, 0) == 0x52 && u8(bytes, 1) == 0x49 &&
            u8(bytes, 2) == 0x46 && u8(bytes, 3) == 0x46 &&
            u8(bytes, 8) == 0x57 && u8(bytes, 9) == 0x45 &&
            u8(bytes, 10) == 0x42 && u8(bytes, 11) == 0x50

    private fun isGif(bytes: ByteArray): Boolean =
        bytes.size >= 6 &&
            u8(bytes, 0) == 0x47 && u8(bytes, 1) == 0x49 &&
            u8(bytes, 2) == 0x46 && u8(bytes, 3) == 0x38 &&
            (u8(bytes, 4) == 0x37 || u8(bytes, 4) == 0x39) && u8(bytes, 5) == 0x61

    private fun u8(bytes: ByteArray, index: Int): Int = bytes[index].toInt() and 0xFF
}
