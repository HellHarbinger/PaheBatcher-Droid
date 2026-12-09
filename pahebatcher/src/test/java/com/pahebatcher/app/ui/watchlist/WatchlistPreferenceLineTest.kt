package com.pahebatcher.app.ui.watchlist

import com.pahebatcher.app.data.local.entity.WatchlistEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * R-4 — the Watchlist preference line (`1080p · JPN`):
 *
 * - `quality <= 0` contributes nothing (never `"0p"`);
 * - [WatchlistEntity.AUDIO_ANY] and blank audio contribute nothing;
 * - a real audio code renders UPPERCASED (the established code style used by
 *   Sessions' `jpn`/`eng` telemetry);
 * - when nothing survives, the whole line is `null` — the row renders NO
 *   preference line rather than a stray separator (AGENTS §5).
 */
class WatchlistPreferenceLineTest {

    @Test
    fun `both preferences render as one compact line`() {
        assertEquals("1080p · JPN", preferenceLine(quality = 1080, audioLang = "jpn"))
        assertEquals("720p · ENG", preferenceLine(quality = 720, audioLang = "eng"))
    }

    @Test
    fun `audio-only preference renders without a stray separator`() {
        assertEquals("JPN", preferenceLine(quality = 0, audioLang = "jpn"))
        assertEquals("JPN", preferenceLine(quality = -1, audioLang = "jpn"))
    }

    @Test
    fun `quality-only preference renders without audio`() {
        assertEquals("1080p", preferenceLine(quality = 1080, audioLang = "any"))
        assertEquals("1080p", preferenceLine(quality = 1080, audioLang = ""))
        assertEquals("1080p", preferenceLine(quality = 1080, audioLang = "   "))
    }

    @Test
    fun `AUDIO_ANY is case-insensitively omitted`() {
        // The AUDIO half disappears; a real quality still renders alone
        // (same expectation as `quality-only preference renders without audio`).
        assertEquals("1080p", preferenceLine(quality = 1080, audioLang = "any"))
        assertEquals("1080p", preferenceLine(quality = 1080, audioLang = "ANY"))
        assertEquals("1080p", preferenceLine(quality = 1080, audioLang = "Any"))
    }

    @Test
    fun `nothing to show yields null so the row renders no line at all`() {
        assertNull(preferenceLine(quality = 0, audioLang = "any"))
        assertNull(preferenceLine(quality = 0, audioLang = ""))
        assertNull(preferenceLine(quality = -1, audioLang = "   "))
    }

    @Test
    fun `surrounding whitespace in the audio code is trimmed before uppercasing`() {
        assertEquals("1080p · JPN", preferenceLine(quality = 1080, audioLang = "  jpn  "))
    }
}
