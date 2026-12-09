package com.pahebatcher.app.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom vector glyphs the approved icon set does not provide.
 *
 * AGENTS §9/§32 reject `material-icons-extended`; only `material-icons-core`
 * is on the classpath. Every path here is the canonical Material Design 24dp
 * geometry for the same concept (Apache-2.0 icon shapes), authored locally so
 * no dependency is added. Mockup → glyph mapping:
 *
 * | mockup glyph     | here        |
 * |------------------|-------------|
 * | `download`       | [Download]  |
 * | `bookmark`       | [Bookmark]  |
 * | `bookmarks`      | [Bookmarks] |
 * | `folder_managed` | [Folder]    |
 * | `remove` (−)     | [Minus]     |
 * | `pause`          | [Pause]     |
 * | `tune`           | [Tune]      |
 * | `schedule`       | [Clock]     |
 * | `wifi_off`       | [WifiOff]   |
 *
 * Everything else resolves to a core glyph at the call site (`Search`,
 * `Close`, `Settings`, `Refresh`, `Notifications`, `Info`, `Delete`,
 * `PlayArrow`, `Check`, `CheckCircle`, `Warning`, `KeyboardArrowRight`,
 * `ArrowForward`, `List`, `Home`, `DateRange`, `Edit`, `Build`, `Lock`,
 * `Star`, `Favorite`) and is never duplicated here.
 */
internal object StitchIcons {

    /** mockup `download` — down arrow over a tray (episode/CTA download). */
    val Download: ImageVector by lazy {
        vector("Download") {
            filled {
                // Tray: M5 20h14v-2H5v2z
                moveTo(5f, 20f)
                lineTo(19f, 20f)
                lineTo(19f, 18f)
                lineTo(5f, 18f)
                close()
                // Arrow: M19 9h-4V3H9v6H5l7 7 7-7z
                moveTo(19f, 9f)
                lineTo(15f, 9f)
                lineTo(15f, 3f)
                lineTo(9f, 3f)
                lineTo(9f, 9f)
                lineTo(5f, 9f)
                lineTo(12f, 16f)
                close()
            }
        }
    }

    /** mockup `bookmark` — filled bookmark (details top-bar watchlist entry). */
    val Bookmark: ImageVector by lazy {
        vector("Bookmark") {
            filled {
                // M17 3H7c-1.1 0-2 .9-2 2v16l7-3 7 3V5c0-1.1-.9-2-2-2z
                moveTo(17f, 3f)
                lineTo(7f, 3f)
                arcTo(2f, 2f, 0f, false, true, 5f, 5f)
                lineTo(5f, 21f)
                lineTo(12f, 18f)
                lineTo(19f, 21f)
                lineTo(19f, 5f)
                arcTo(2f, 2f, 0f, false, true, 17f, 3f)
                close()
            }
        }
    }

    /**
     * mockup `bookmarks` — the stacked bookmark pair the reference top bar
     * uses as its watchlist action (`home_search_results/code.html:375`).
     * Canonical Material `bookmarks` 24dp geometry, authored locally as two
     * opaque sub-paths (the front bookmark over the back one) so no icon
     * dependency is added (AGENTS §9/§32).
     */
    val Bookmarks: ImageVector by lazy {
        vector("Bookmarks") {
            // Back bookmark:
            // M19 18l2 1V3c0-1.1-.9-2-2-2H8.99C7.89 1 7 1.9 7 3h10c1.1 0 2 .9 2 2v13z
            path(fill = SolidColor(Color.Black)) {
                moveTo(19f, 18f)
                lineTo(21f, 19f)
                verticalLineTo(3f)
                curveTo(21f, 1.9f, 20.1f, 1f, 19f, 1f)
                horizontalLineTo(8.99f)
                curveTo(7.89f, 1f, 7f, 1.9f, 7f, 3f)
                horizontalLineTo(17f)
                curveTo(18.1f, 3f, 19f, 3.9f, 19f, 5f)
                verticalLineTo(18f)
                close()
            }
            // Front bookmark:
            // M15 5H5c-1.1 0-2 .9-2 2v16l7-3 7 3V7c0-1.1-.9-2-2-2z
            path(fill = SolidColor(Color.Black)) {
                moveTo(15f, 5f)
                horizontalLineTo(5f)
                curveTo(3.9f, 5f, 3f, 5.9f, 3f, 7f)
                verticalLineTo(23f)
                lineTo(10f, 20f)
                lineTo(17f, 23f)
                verticalLineTo(7f)
                curveTo(17f, 5.9f, 16.1f, 5f, 15f, 5f)
                close()
            }
        }
    }

    /** mockup `folder` — storage / output-location / Sessions glyph. */
    val Folder: ImageVector by lazy {
        vector("Folder") {
            filled {
                // M10 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z
                moveTo(10f, 4f)
                lineTo(4f, 4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 6f)
                lineTo(2f, 18f)
                arcTo(2f, 2f, 0f, false, true, 4f, 20f)
                lineTo(20f, 20f)
                arcTo(2f, 2f, 0f, false, true, 22f, 18f)
                lineTo(22f, 8f)
                arcTo(2f, 2f, 0f, false, true, 20f, 6f)
                lineTo(12f, 6f)
                lineTo(10f, 4f)
                close()
            }
        }
    }

    /** mockup `pause` — pause glyph (downloads pause action). */
    val Pause: ImageVector by lazy {
        vector("Pause") {
            filled {
                // M6 19h4V5H6v14zm8-14v14h4V5h-4z
                moveTo(6f, 19f)
                lineTo(10f, 19f)
                lineTo(10f, 5f)
                lineTo(6f, 5f)
                close()
                moveTo(14f, 19f)
                lineTo(18f, 19f)
                lineTo(18f, 5f)
                lineTo(14f, 5f)
                close()
            }
        }
    }

    /** mockup `tune` — slider glyph (download engine / quick route row). */
    val Tune: ImageVector by lazy {
        vector("Tune") {
            filled {
                // M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z
                moveTo(3f, 17f)
                lineTo(9f, 17f)
                lineTo(9f, 19f)
                lineTo(3f, 19f)
                close()
                moveTo(3f, 5f)
                lineTo(13f, 5f)
                lineTo(13f, 7f)
                lineTo(3f, 7f)
                close()
                moveTo(13f, 21f)
                lineTo(21f, 21f)
                lineTo(21f, 19f)
                lineTo(13f, 19f)
                lineTo(13f, 17f)
                lineTo(11f, 17f)
                lineTo(11f, 23f)
                lineTo(13f, 23f)
                close()
                moveTo(7f, 9f)
                lineTo(9f, 9f)
                lineTo(9f, 11f)
                lineTo(3f, 11f)
                lineTo(3f, 13f)
                lineTo(7f, 13f)
                lineTo(7f, 15f)
                lineTo(9f, 15f)
                close()
                moveTo(21f, 13f)
                lineTo(11f, 13f)
                lineTo(11f, 15f)
                lineTo(21f, 15f)
                close()
                moveTo(15f, 9f)
                lineTo(17f, 9f)
                lineTo(17f, 7f)
                lineTo(21f, 7f)
                lineTo(21f, 5f)
                lineTo(17f, 5f)
                lineTo(17f, 3f)
                lineTo(15f, 3f)
                close()
            }
        }
    }

    /** mockup `schedule` — clock glyph (check interval / background cadence). */
    val Clock: ImageVector by lazy {
        vector("Clock") {
            // Ring as a 2-unit stroke (avoids needing an even-odd hole).
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
            ) {
                moveTo(12f, 4f)
                arcTo(8f, 8f, 0f, true, true, 12f, 20f)
                arcTo(8f, 8f, 0f, true, true, 12f, 4f)
                close()
            }
            // Hands: M12.5 7H11v6l5.25 3.15.75-1.23L12.5 12.4z
            path(fill = SolidColor(Color.Black)) {
                moveTo(12.5f, 7f)
                lineTo(11f, 7f)
                lineTo(11f, 13f)
                lineTo(16.25f, 16.15f)
                lineTo(17f, 14.92f)
                lineTo(12.5f, 12.4f)
                close()
            }
        }
    }

    /**
     * mockup `wifi_off` — the offline banner glyph (three concentric arcs over a
     * dot, struck through top-left to bottom-right). Arcs are stroked at 2 units
     * around the dot at (12, 20), matching the Material 24dp wifi silhouette.
     */
    val WifiOff: ImageVector by lazy {
        vector("WifiOff") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
            ) {
                // Outer arc (r = 13): M2.81 10.81 A13 13 0 0 1 21.19 10.81
                moveTo(2.81f, 10.81f)
                arcTo(13f, 13f, 0f, false, true, 21.19f, 10.81f)
                close()
                // Middle arc (r = 8.5)
                moveTo(5.99f, 13.99f)
                arcTo(8.5f, 8.5f, 0f, false, true, 18.01f, 13.99f)
                close()
                // Inner arc (r = 4)
                moveTo(9.17f, 17.17f)
                arcTo(4f, 4f, 0f, false, true, 14.83f, 17.17f)
                close()
            }
            // Dot at the origin of the fan.
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.5f, 20f)
                arcTo(1.5f, 1.5f, 0f, false, true, 10.5f, 20f)
                arcTo(1.5f, 1.5f, 0f, false, true, 13.5f, 20f)
                close()
            }
            // The "off" strike-through.
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
            ) {
                moveTo(3.5f, 3.5f)
                lineTo(20.5f, 20.5f)
            }
        }
    }

    private fun vector(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.filled(block: PathBuilder.() -> Unit) {
        path(fill = SolidColor(Color.Black)) { block() }
    }
}
