package com.pahebatcher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pahebatcher.app.ui.common.LocalReduceMotionOverride
import com.pahebatcher.app.ui.common.SweepTrack
import com.pahebatcher.app.ui.common.skeletonPulse
import com.pahebatcher.app.ui.details.AnimeDetailsScreen
import com.pahebatcher.app.ui.details.AnimeDetailsUiState
import com.pahebatcher.app.ui.theme.PaheBatcherTheme
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Behavioural coverage for the reduced-motion seam and the shared skeleton
 * pulse (audit L-9 / L-10).
 *
 * The clock is manual ([composeRule.mainClock] with `autoAdvance = false`):
 * two frames captured at different animation times prove motion actually runs,
 * and two such frames under the reduced-motion override must be pixel-identical
 * — i.e. no animation clock is doing visible work, not merely a parked bar.
 *
 * Components are exercised DIRECTLY (never a whole screen): production screens
 * also render Material's indeterminate `CircularProgressIndicator`, which is
 * not governed by this app's reduce-motion seam and would make screen-level
 * frame comparisons meaningless.
 */
@RunWith(AndroidJUnit4::class)
class StitchMotionTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Largest per-channel difference between two captures (0 = identical). */
    private fun maxChannelDelta(a: Color, b: Color): Float =
        maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))

    private fun averageColor(tag: String): Color {
        val pixels = composeRule.onNodeWithTag(tag).captureToImage().toPixelMap()
        var red = 0f
        var green = 0f
        var blue = 0f
        var count = 0
        val stepX = maxOf(1, pixels.width / 24)
        val stepY = maxOf(1, pixels.height / 8)
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                val c = pixels[x, y]
                red += c.red
                green += c.green
                blue += c.blue
                count++
                x += stepX
            }
            y += stepY
        }
        return Color(red / count, green / count, blue / count)
    }

    // -----------------------------------------------------------------------
    // SweepTrack (L-9)
    // -----------------------------------------------------------------------

    @Test
    fun sweepTrackAnimatesWhenMotionIsAllowed() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotionOverride provides false) {
                PaheBatcherTheme {
                    SweepTrack(
                        modifier = Modifier.testTag("sweep").size(width = 200.dp, height = 6.dp),
                    )
                }
            }
        }
        // 900ms and 1500ms into the 1800ms loop: the bar is at clearly
        // different x positions (mid-track vs near the right edge).
        composeRule.mainClock.advanceTimeBy(900)
        val first = averageColor("sweep")
        composeRule.mainClock.advanceTimeBy(600)
        val second = averageColor("sweep")

        assertTrue(
            "sweep bar must move when motion is allowed " +
                "(first=$first second=$second)",
            maxChannelDelta(first, second) > 0.01f,
        )
    }

    @Test
    fun sweepTrackIsFrameStaticUnderReducedMotion() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotionOverride provides true) {
                PaheBatcherTheme {
                    SweepTrack(
                        modifier = Modifier.testTag("sweep").size(width = 200.dp, height = 6.dp),
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(900)
        val first = averageColor("sweep")
        composeRule.mainClock.advanceTimeBy(600)
        val second = averageColor("sweep")

        assertTrue(
            "sweep must render identical frames under reduced motion — no " +
                "animation clock may do visible work (first=$first " +
                "second=$second delta=${maxChannelDelta(first, second)})",
            maxChannelDelta(first, second) <= 0.01f,
        )
    }

    // -----------------------------------------------------------------------
    // skeletonPulse (L-9 gating + L-10 shared behaviour)
    // -----------------------------------------------------------------------

    private fun skeletonContent(reduceMotion: Boolean): @Composable () -> Unit = {
        CompositionLocalProvider(LocalReduceMotionOverride provides reduceMotion) {
            PaheBatcherTheme {
                // Structure mirrors production's DetailsSkeletonRow (audit
                // L-10): the pulse is applied to the TAGGED node itself and
                // the opaque placeholder lives as its child, so the captured
                // composite carries the layer alpha exactly the way the real
                // skeleton rows do.
                Box(
                    modifier = Modifier
                        .testTag("skeleton")
                        .size(width = 120.dp, height = 48.dp)
                        .skeletonPulse(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            }
        }
    }

    @Test
    fun skeletonPulseAnimatesWhenMotionIsAllowed() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent(skeletonContent(reduceMotion = false))
        // 0.55 -> 0.9 over 1000ms: the two frames straddle a large alpha gap.
        composeRule.mainClock.advanceTimeBy(100)
        val first = averageColor("skeleton")
        composeRule.mainClock.advanceTimeBy(900)
        val second = averageColor("skeleton")

        assertTrue(
            "skeleton must pulse when motion is allowed " +
                "(first=$first second=$second)",
            maxChannelDelta(first, second) > 0.01f,
        )
    }

    @Test
    fun skeletonPulseIsFrameStaticUnderReducedMotion() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent(skeletonContent(reduceMotion = true))
        composeRule.mainClock.advanceTimeBy(100)
        val first = averageColor("skeleton")
        composeRule.mainClock.advanceTimeBy(900)
        val second = averageColor("skeleton")

        assertTrue(
            "skeleton must render identical frames under reduced motion " +
                "(first=$first second=$second " +
                "delta=${maxChannelDelta(first, second)})",
            maxChannelDelta(first, second) <= 0.01f,
        )
    }

    // -----------------------------------------------------------------------
    // Anime Details skeleton wiring (L-10: same pulse as Home)
    // -----------------------------------------------------------------------

    private fun detailsLoadingContent(reduceMotion: Boolean): @Composable () -> Unit = {
        CompositionLocalProvider(LocalReduceMotionOverride provides reduceMotion) {
            PaheBatcherTheme {
                AnimeDetailsScreen(
                    uiState = AnimeDetailsUiState(session = "sess-1", loading = true),
                    onBack = {},
                    onRetry = {},
                    onSelectEpisode = {},
                    onRetryResolution = {},
                    onDownload = {},
                )
            }
        }
    }

    @Test
    fun theDetailsSkeletonRowsCarryTheSharedPulse() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent(detailsLoadingContent(reduceMotion = false))
        // The tagged region holds ONLY the placeholder boxes (no spinner, no
        // sweep track), so a frame delta proves the pulse itself runs there —
        // the same shared treatment Home's search skeleton uses.
        composeRule.mainClock.advanceTimeBy(100)
        val first = averageColor("anime_details_skeleton")
        composeRule.mainClock.advanceTimeBy(900)
        val second = averageColor("anime_details_skeleton")

        assertTrue(
            "details skeleton rows must pulse like Home's skeleton " +
                "(first=$first second=$second)",
            maxChannelDelta(first, second) > 0.01f,
        )
    }

    @Test
    fun theDetailsSkeletonRowsAreStaticUnderReducedMotion() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent(detailsLoadingContent(reduceMotion = true))
        composeRule.mainClock.advanceTimeBy(100)
        val first = averageColor("anime_details_skeleton")
        composeRule.mainClock.advanceTimeBy(900)
        val second = averageColor("anime_details_skeleton")

        assertTrue(
            "details skeleton rows must be static under reduced motion " +
                "(first=$first second=$second " +
                "delta=${maxChannelDelta(first, second)})",
            maxChannelDelta(first, second) <= 0.01f,
        )
    }
}
