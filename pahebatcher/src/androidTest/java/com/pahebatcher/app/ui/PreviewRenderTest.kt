package com.pahebatcher.app.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pahebatcher.app.SessionRefreshPromptPreview
import com.pahebatcher.app.ui.common.OfflineBannerLargeFontPreview
import com.pahebatcher.app.ui.common.OfflineBannerPreview
import com.pahebatcher.app.ui.console.ConsoleEmptyPreview
import com.pahebatcher.app.ui.console.ConsoleEntriesPreview
import com.pahebatcher.app.ui.details.BatchDefaultSelectionPreview
import com.pahebatcher.app.ui.details.BatchOverriddenAudioPreview
import com.pahebatcher.app.ui.details.BatchSelectedEpisodesPreview
import com.pahebatcher.app.ui.details.DetailsHeroCollapsedPreview
import com.pahebatcher.app.ui.details.DetailsHeroExpandedLongSynopsisPreview
import com.pahebatcher.app.ui.details.DetailsLoadingPreview
import com.pahebatcher.app.ui.details.DetailsOverviewPreview
import com.pahebatcher.app.ui.details.DetailsResolvedStreamPreview
import com.pahebatcher.app.ui.details.EpisodeRowArtworkPreview
import com.pahebatcher.app.ui.details.EpisodeRowFallbackPreview
import com.pahebatcher.app.ui.details.ResolutionFailedPreview
import com.pahebatcher.app.ui.details.ResolutionResolvedPreview
import com.pahebatcher.app.ui.details.ResolutionResolvingPreview
import com.pahebatcher.app.ui.downloads.DownloadsActivePreview
import com.pahebatcher.app.ui.downloads.DownloadsCompletedPreview
import com.pahebatcher.app.ui.downloads.DownloadsEmptyPreview
import com.pahebatcher.app.ui.downloads.DownloadsFailedPreview
import com.pahebatcher.app.ui.downloads.DownloadsReplacementSheetPreview
import com.pahebatcher.app.ui.home.HomeEmptyResultsPreview
import com.pahebatcher.app.ui.home.HomeFirstLaunchPreview
import com.pahebatcher.app.ui.home.HomeLargeFontPreview
import com.pahebatcher.app.ui.home.HomeOfflinePreview
import com.pahebatcher.app.ui.home.HomeResultsPreview
import com.pahebatcher.app.ui.home.HomeSearchErrorPreview
import com.pahebatcher.app.ui.home.HomeSearchingPreview
import com.pahebatcher.app.ui.player.PlayerLoadErrorPreview
import com.pahebatcher.app.ui.player.PlayerLoadingPreview
import com.pahebatcher.app.ui.sessions.SessionsEmptyPreview
import com.pahebatcher.app.ui.sessions.SessionsPopulatedPreview
import com.pahebatcher.app.ui.settings.SettingsDefaultsPreview
import com.pahebatcher.app.ui.settings.SettingsPermissionPromptPreview
import com.pahebatcher.app.ui.watchlist.WatchlistEmptyPreview
import com.pahebatcher.app.ui.watchlist.WatchlistPopulatedPreview
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders EVERY `@Preview` function the project defines, on a real device.
 *
 * Why this exists (task §3.6 - "compilation alone is insufficient"):
 *
 *  - Android Studio's preview pane cannot be driven headlessly in this
 *    environment, so layoutlib rendering cannot be asserted directly;
 *  - `compileDebugKotlin` proves the preview functions COMPILE, not that they
 *    COMPOSE - a missing `CompositionLocal` owner, a null dereference or an
 *    exception in a screen branch would only surface at composition time;
 *  - so each preview is composed through the exact same code path the IDE
 *    uses (`setContent` -> the preview function), forced through a real draw
 *    pass with [captureToImage], and asserted to have produced opaque pixels.
 *
 * Every render also writes a PNG under `files/pb_previewdocs/`, which is
 * pulled off the device for the Phase 7 visual comparison against the Stitch
 * references.
 *
 * The previews themselves are `internal` rather than `private` purely so this
 * test can call them; they are still unreachable from production code, which
 * never references [com.pahebatcher.app.ui.preview] outside `@Preview`
 * functions.
 */
@RunWith(AndroidJUnit4::class)
class PreviewRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    /**
     * Composes [content], forces a draw pass and asserts the result actually
     * painted something.
     *
     * @param name file stem for the captured PNG.
     * @param fontScale applied around the preview when the preview's own
     *   `@Preview(fontScale = ...)` must be reproduced - the annotation only
     *   affects the IDE, so a 2.0 preview has to be scaled here too.
     * @param captureTag captures this node instead of the root; used for
     *   previews whose content lives in a separate dialog/sheet window the
     *   root interaction cannot see (session-recovery prompt, replace sheet).
     */
    private fun render(
        name: String,
        fontScale: Float? = null,
        captureTag: String? = null,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            if (fontScale != null) {
                // Same override the responsive/accessibility suites use.
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = LocalDensity.current.density,
                        fontScale = fontScale,
                    ),
                ) { content() }
            } else {
                content()
            }
        }

        val target = when {
            captureTag != null -> composeRule.onNodeWithTag(captureTag)
            else -> composeRule.onRoot()
        }
        target.assertExists()

        val pixels = target.captureToImage().toPixelMap()
        assertTrue("$name captured a zero-sized image", pixels.width > 0 && pixels.height > 0)

        // Sampled rather than exhaustive: proves the frame is not blank without
        // walking every pixel of a full-screen capture.
        var painted = 0
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                if (pixels[x, y].alpha > 0f) painted++
                x += 4
            }
            y += 4
        }
        assertTrue("$name rendered no opaque pixels", painted > 0)

        savePng(name, pixels.width, pixels.height, target.captureToImage().asAndroidBitmap())
    }

    private fun savePng(name: String, width: Int, height: Int, bitmap: Bitmap) {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir(null)
            ?: InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        val dir = File(base, "pb_previewdocs").apply { mkdirs() }
        val file = File(dir, "$name.png")
        FileOutputStream(file).use { out ->
            assertTrue(
                "PNG encode failed for $name",
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out),
            )
        }
        assertTrue("$name wrote an empty PNG", file.length() > 0L)
        assertTrue(
            "$name captured ${width}x$height but wrote ${file.length()} bytes",
            file.length() > 0L,
        )
    }

    // --- Home ---------------------------------------------------------------

    @Test fun homeFirstLaunch() = render("home_first_launch") { HomeFirstLaunchPreview() }

    @Test fun homeSearching() = render("home_searching") { HomeSearchingPreview() }

    @Test fun homeResults() = render("home_results") { HomeResultsPreview() }

    @Test fun homeSearchError() = render("home_search_error") { HomeSearchErrorPreview() }

    @Test fun homeEmptyResults() = render("home_empty_results") { HomeEmptyResultsPreview() }

    @Test fun homeOffline() = render("home_offline") { HomeOfflinePreview() }

    @Test fun homeLargeFont() = render("home_fontscale_2", fontScale = 2f) {
        HomeLargeFontPreview()
    }

    // --- Anime details ------------------------------------------------------

    @Test fun detailsOverview() = render("details_overview") { DetailsOverviewPreview() }

    @Test fun detailsLoading() = render("details_loading") { DetailsLoadingPreview() }

    @Test fun detailsResolvedStream() = render("details_resolved_stream") {
        DetailsResolvedStreamPreview()
    }

    @Test fun detailsHeroExpandedLongSynopsis() = render("details_hero_expanded_long_synopsis") {
        DetailsHeroExpandedLongSynopsisPreview()
    }

    @Test fun detailsHeroCollapsed() = render("details_hero_collapsed") {
        DetailsHeroCollapsedPreview()
    }

    // --- Episode row artwork (A1) ------------------------------------------

    @Test fun episodeRowArtwork() = render("episode_row_artwork") {
        EpisodeRowArtworkPreview()
    }

    @Test fun episodeRowFallback() = render("episode_row_fallback") {
        EpisodeRowFallbackPreview()
    }

    // --- Batch selection ----------------------------------------------------

    @Test fun batchDefaultSelection() = render("batch_default_selection") {
        BatchDefaultSelectionPreview()
    }

    @Test fun batchSelectedEpisodes() = render("batch_selected_episodes") {
        BatchSelectedEpisodesPreview()
    }

    @Test fun batchOverriddenAudio() = render("batch_overridden_audio") {
        BatchOverriddenAudioPreview()
    }

    // --- Stream resolution --------------------------------------------------

    @Test fun resolutionResolving() = render("resolution_resolving") {
        ResolutionResolvingPreview()
    }

    @Test fun resolutionResolved() = render("resolution_resolved") {
        ResolutionResolvedPreview()
    }

    @Test fun resolutionFailed() = render("resolution_failed") { ResolutionFailedPreview() }

    // --- Downloads ----------------------------------------------------------

    @Test fun downloadsEmpty() = render("downloads_empty") { DownloadsEmptyPreview() }

    @Test fun downloadsActive() = render("downloads_active") { DownloadsActivePreview() }

    @Test fun downloadsCompleted() = render("downloads_completed") { DownloadsCompletedPreview() }

    @Test fun downloadsFailed() = render("downloads_failed") { DownloadsFailedPreview() }

    @Test fun downloadsReplacementSheet() = render(
        name = "downloads_replacement_sheet",
        captureTag = "replace_file_sheet",
    ) {
        DownloadsReplacementSheetPreview()
    }

    // --- Watchlist ----------------------------------------------------------

    @Test fun watchlistEmpty() = render("watchlist_empty") { WatchlistEmptyPreview() }

    @Test fun watchlistPopulated() = render("watchlist_populated") { WatchlistPopulatedPreview() }

    // --- Sessions -----------------------------------------------------------

    @Test fun sessionsEmpty() = render("sessions_empty") { SessionsEmptyPreview() }

    @Test fun sessionsPopulated() = render("sessions_populated") { SessionsPopulatedPreview() }

    // --- Offline / recovery -------------------------------------------------

    @Test fun offlineBanner() = render("offline_banner") { OfflineBannerPreview() }

    @Test fun offlineBannerLargeFont() = render("offline_banner_fontscale_2", fontScale = 2f) {
        OfflineBannerLargeFontPreview()
    }

    /**
     * The recovery prompt renders in its own dialog window, so the root
     * interaction cannot see it - capture the tagged card instead, which is
     * also the node the existing session-recovery instrumentation tests use.
     */
    @Test fun sessionRefreshPrompt() = render(
        name = "session_refresh_prompt",
        captureTag = "session_refresh_prompt",
    ) {
        SessionRefreshPromptPreview()
    }

    // --- Player -------------------------------------------------------------

    @Test fun playerLoading() = render("player_loading") { PlayerLoadingPreview() }

    @Test fun playerLoadError() = render("player_load_error") { PlayerLoadErrorPreview() }

    // --- Settings -----------------------------------------------------------

    @Test fun settingsDefaults() = render("settings_defaults") { SettingsDefaultsPreview() }

    @Test fun settingsPermissionPrompt() = render("settings_permission_prompt") {
        SettingsPermissionPromptPreview()
    }

    // --- Console ------------------------------------------------------------

    @Test fun consoleEmpty() = render("console_empty") { ConsoleEmptyPreview() }

    @Test fun consoleEntries() = render("console_entries") { ConsoleEntriesPreview() }
}
