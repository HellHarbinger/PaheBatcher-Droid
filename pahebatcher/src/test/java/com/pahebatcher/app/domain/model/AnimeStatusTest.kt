package com.pahebatcher.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * R-2 — the explicit status enum:
 *
 * - [AnimeStatus.fromRaw] is the ONLY entry point from a parsed response and
 *   is total: null/blank/unexpected → [AnimeStatus.UNKNOWN], never a throw;
 * - [AnimeStatus.UNKNOWN] renders NOTHING anywhere (no "Unknown" label);
 * - the source's exact strings (case-insensitively) map to the three real
 *   statuses — "finished" is NEVER derived from episode counts, so no test
 *   here (and no code path) can produce [AnimeStatus.FINISHED_AIRING] from
 *   anything but the source's own words.
 */
class AnimeStatusTest {

    @Test
    fun `fromRaw maps the source's known strings case-insensitively`() {
        assertEquals(AnimeStatus.FINISHED_AIRING, AnimeStatus.fromRaw("Finished Airing"))
        assertEquals(AnimeStatus.FINISHED_AIRING, AnimeStatus.fromRaw("finished airing"))
        assertEquals(AnimeStatus.CURRENTLY_AIRING, AnimeStatus.fromRaw("Currently Airing"))
        assertEquals(AnimeStatus.CURRENTLY_AIRING, AnimeStatus.fromRaw("CURRENTLY AIRING"))
        assertEquals(AnimeStatus.NOT_YET_AIRED, AnimeStatus.fromRaw("Not yet aired"))
        assertEquals(AnimeStatus.NOT_YET_AIRED, AnimeStatus.fromRaw("not yet aired"))
    }

    @Test
    fun `fromRaw trims surrounding whitespace before matching`() {
        assertEquals(AnimeStatus.FINISHED_AIRING, AnimeStatus.fromRaw("  Finished Airing  "))
    }

    @Test
    fun `fromRaw maps null blank and unexpected values to UNKNOWN without throwing`() {
        assertEquals(AnimeStatus.UNKNOWN, AnimeStatus.fromRaw(null))
        assertEquals(AnimeStatus.UNKNOWN, AnimeStatus.fromRaw(""))
        assertEquals(AnimeStatus.UNKNOWN, AnimeStatus.fromRaw("   "))
        assertEquals(AnimeStatus.UNKNOWN, AnimeStatus.fromRaw("Hiatus"))
        assertEquals(AnimeStatus.UNKNOWN, AnimeStatus.fromRaw("finished"))
    }

    @Test
    fun `UNKNOWN has no display label in either density`() {
        assertNull(AnimeStatus.UNKNOWN.displayLabel())
        assertNull(AnimeStatus.UNKNOWN.displayLabel(compact = true))
    }

    @Test
    fun `known statuses expose a full and a compact label`() {
        assertEquals("Finished Airing", AnimeStatus.FINISHED_AIRING.displayLabel())
        assertEquals("Finished", AnimeStatus.FINISHED_AIRING.displayLabel(compact = true))
        assertEquals("Currently Airing", AnimeStatus.CURRENTLY_AIRING.displayLabel())
        assertEquals("Airing", AnimeStatus.CURRENTLY_AIRING.displayLabel(compact = true))
        assertEquals("Not yet aired", AnimeStatus.NOT_YET_AIRED.displayLabel())
        assertEquals("Not yet aired", AnimeStatus.NOT_YET_AIRED.displayLabel(compact = true))
    }
}
