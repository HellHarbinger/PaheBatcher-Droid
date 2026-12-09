package com.pahebatcher.app.data.image

import android.graphics.BitmapFactory

/**
 * Android decode probe for poster bytes: header-only (`inJustDecodeBounds`)
 * decode proving the payload is a real, decodable image with positive
 * dimensions — without allocating the bitmap.
 *
 * Injected into [PosterImageRetrieverImpl] as its decode step; kept out of
 * the domain layer because it depends on `android.graphics` (and out of JVM
 * unit tests, which inject their own probe).
 */
object BitmapImageProbe {

    fun isDecodable(bytes: ByteArray): Boolean = try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        options.outWidth > 0 && options.outHeight > 0 && !options.outMimeType.isNullOrEmpty()
    } catch (t: Throwable) {
        // Any decoder failure (truncated/garbage payload) = not an image.
        false
    }
}
