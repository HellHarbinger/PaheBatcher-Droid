package com.pahebatcher.app.ui.common

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * H7 — the top bar's watchlist action must carry the reference's `bookmarks`
 * glyph (`home_search_results/code.html:375`), not the `list` glyph it had
 * before.
 *
 * The canonical Material `bookmarks` 24dp artwork is TWO opaque sub-paths (a
 * back bookmark plus the front bookmark), which is structurally different from
 * every single-path glyph in [StitchIcons] — so this test pins the geometry
 * without needing a rasterizer:
 *
 * ```
 * M19 18l2 1V3c0-1.1-.9-2-2-2H8.99C7.89 1 7 1.9 7 3h10c1.1 0 2 .9 2 2v13z
 * M15 5H5c-1.1 0-2 .9-2 2v16l7-3 7 3V7c0-1.1-.9-2-2-2z
 * ```
 */
class StitchIconsBookmarksTest {

    private val paths: List<VectorPath>
        get() = StitchIcons.Bookmarks.root.filterIsInstance<VectorPath>()

    @Test
    fun `bookmarks is a 24dp vector with exactly two opaque sub-paths`() {
        assertEquals("Bookmarks", StitchIcons.Bookmarks.name)
        assertEquals(24f, StitchIcons.Bookmarks.viewportWidth, 0f)
        assertEquals(24f, StitchIcons.Bookmarks.viewportHeight, 0f)

        assertEquals(
            "the canonical artwork is the back bookmark + the front bookmark",
            2,
            paths.size,
        )
        paths.forEach { path ->
            assertNull("each sub-path is filled, never stroked", path.stroke)
            assertTrue("each sub-path carries a fill", path.fill != null)
            assertTrue(path.pathData.isNotEmpty())
        }
    }

    @Test
    fun `back bookmark starts and closes on the canonical anchor points`() {
        val back = paths[0]
        val first = back.pathData.first()
        val last = back.pathData.last()

        assertTrue("starts at M19 18", first is PathNode.MoveTo)
        assertEquals(19f, (first as PathNode.MoveTo).x, 0f)
        assertEquals(18f, first.y, 0f)
        assertTrue("closes its outline", last is PathNode.Close)

        // The distinctive `C7.89 1 7 1.9 7 3` corner of the back bookmark —
        // a value no other glyph in this file shares.
        assertTrue(
            "carries the canonical C7.89 1 7 1.9 7 3 corner",
            back.pathData.any {
                it is PathNode.CurveTo &&
                    it.x1 == 7.89f && it.y1 == 1f &&
                    it.x2 == 7f && it.y2 == 1.9f &&
                    it.x3 == 7f && it.y3 == 3f
            },
        )
        // `h10` — the back bookmark's straight top edge back to x = 17.
        assertTrue(
            "carries the canonical h10 edge",
            back.pathData.any { it is PathNode.HorizontalTo && it.x == 17f },
        )
        // `H8.99` — where the back bookmark's top edge begins.
        assertTrue(
            "carries the canonical H8.99 edge",
            back.pathData.any { it is PathNode.HorizontalTo && it.x == 8.99f },
        )
        // `V3` — the right edge of the back bookmark.
        assertTrue(
            "carries the canonical V3 edge",
            back.pathData.any { it is PathNode.VerticalTo && it.y == 3f },
        )
        // `v13` — the back bookmark's left edge down to its point.
        assertTrue(
            "carries the canonical v13 edge",
            back.pathData.any { it is PathNode.VerticalTo && it.y == 18f },
        )
    }

    @Test
    fun `front bookmark starts and closes on the canonical anchor points`() {
        val front = paths[1]
        val first = front.pathData.first()
        val last = front.pathData.last()

        assertTrue("starts at M15 5", first is PathNode.MoveTo)
        assertEquals(15f, (first as PathNode.MoveTo).x, 0f)
        assertEquals(5f, first.y, 0f)
        assertTrue("closes its outline", last is PathNode.Close)

        // `v16` — the front bookmark's long left edge down to y = 23.
        assertTrue(
            "carries the canonical v16 edge",
            front.pathData.any { it is PathNode.VerticalTo && it.y == 23f },
        )
        // `H5` — the top edge of the front bookmark.
        assertTrue(
            "carries the canonical H5 edge",
            front.pathData.any { it is PathNode.HorizontalTo && it.x == 5f },
        )
        // `V7` — where the front bookmark's right edge begins.
        assertTrue(
            "carries the canonical V7 edge",
            front.pathData.any { it is PathNode.VerticalTo && it.y == 7f },
        )
        val tail = front.pathData.filterIsInstance<PathNode.LineTo>()
        assertTrue(
            "carries the canonical l7-3 notch (10, 20)",
            tail.any { it.x == 10f && it.y == 20f },
        )
        assertTrue(
            "carries the canonical l7 3 return (17, 23)",
            tail.any { it.x == 17f && it.y == 23f },
        )
    }

    @Test
    fun `bookmarks is not a copy of another glyph in the file`() {
        // Two sub-paths vs one: the single-path glyphs (Bookmark, Download,
        // Folder, Pause, Tune) can never be confused with it, and the core
        // `List` glyph this replaced is a different vector entirely.
        listOf(
            StitchIcons.Bookmark,
            StitchIcons.Download,
            StitchIcons.Folder,
            StitchIcons.Pause,
            StitchIcons.Tune,
        ).forEach { other ->
            assertEquals(
                "${other.name} must stay a single sub-path",
                1,
                other.root.count { it is VectorPath },
            )
        }
        assertTrue(
            "the watchlist glyph must differ from the glyph it replaced",
            paths.size != 1,
        )
    }
}
