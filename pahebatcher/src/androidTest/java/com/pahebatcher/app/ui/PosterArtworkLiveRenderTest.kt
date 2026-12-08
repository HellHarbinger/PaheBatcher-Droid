package com.pahebatcher.app.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pahebatcher.app.support.awaitConditionQuietly
import com.pahebatcher.app.ui.details.AnimeDetailsScreen
import com.pahebatcher.app.ui.details.AnimeDetailsUiState
import com.pahebatcher.app.ui.home.HomeScreen
import com.pahebatcher.app.ui.home.SearchUiState
import com.pahebatcher.app.ui.mapper.PosterUiState
import com.pahebatcher.app.ui.mapper.SearchResultUi
import com.pahebatcher.app.ui.theme.PaheBatcherTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Phase B visual evidence: REAL poster artwork from `i.animepahe.pw` painted
 * by `PosterImage` through the session-WebView retrieval bridge — in the Home
 * rows AND the Details hero — with PNG screenshots saved for inspection.
 *
 * The monogram is NOT success here: [awaitRealArtwork] only passes when the
 * captured slot samples a photo-like palette (many distinct colours, no flat
 * dominant surface), which the framed monogram can never produce.
 *
 * Poster URLs arrive as `-e posterUrls 'url1|url2|…'` — never fabricated
 * (AGENTS §15). Screenshots land in `<external-files>/poster-evidence/` and
 * are announced through the `PosterEvidence` log tag.
 *
 * Covered alongside the evidence:
 *  * multi-row scroll — a row below the fold loads its own poster;
 *  * surface cycling (Details ⇄ Home) — repeated navigation keeps rendering
 *    and never crashes;
 *  * invalid poster path — degrades to the monogram while the row stays
 *    interactive (app usable on failure);
 *  * large font (fontScale 2f) Details still paints the artwork.
 */
@RunWith(AndroidJUnit4::class)
class PosterArtworkLiveRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private val posterUrls: List<String> by lazy {
        InstrumentationRegistry.getArguments()
            .getString("posterUrls")
            ?.split("|")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    private var searchState by mutableStateOf(SearchUiState())
    private var detailsState by mutableStateOf(AnimeDetailsUiState())
    private var screen by mutableStateOf(Surface.HOME)
    private var openedDetails: String? = null

    private enum class Surface { HOME, DETAILS }

    /**
     * Poster-slot width share inside a MERGED Home row capture
     * (p-md + 80dp slot before the title text begins).
     */
    private val ROW_POSTER_FRACTION = 0.25f

    // -----------------------------------------------------------------------
    // One setContent — surface switching happens through state, mirroring
    // navigation without a second setContent (Compose test contract).
    // -----------------------------------------------------------------------

    private fun setSurface(onOpenDetails: (String) -> Unit = { openedDetails = it }) {
        composeRule.setContent {
            PaheBatcherTheme {
                when (screen) {
                    Surface.HOME -> HomeScreen(
                        searchState = searchState,
                        onQueryChange = {},
                        onSubmitSearch = {},
                        onRetrySearch = {},
                        onOpenSettings = {},
                        onOpenDownloads = {},
                        onOpenDetails = onOpenDetails,
                        onLongPress = {},
                    )
                    Surface.DETAILS -> AnimeDetailsScreen(
                        uiState = detailsState,
                        onBack = { screen = Surface.HOME },
                        onRetry = {},
                        onSelectEpisode = {},
                        onRetryResolution = {},
                        onDownload = {},
                        onToggleSynopsis = {},
                    )
                }
            }
        }
    }

    /** Details at the mandated largest font scale (accessibility contract). */
    private fun setDetailsAtFontScaleTwo() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                PaheBatcherTheme {
                    AnimeDetailsScreen(
                        uiState = detailsState,
                        onBack = {},
                        onRetry = {},
                        onSelectEpisode = {},
                        onRetryResolution = {},
                        onDownload = {},
                        onToggleSynopsis = {},
                    )
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Fixtures (androidTest-only)
    // -----------------------------------------------------------------------

    private val rowTitles = listOf(
        "Naruto", "Bleach", "One Piece", "Fairy Tail",
        "Tokyo Ghoul", "Death Note", "Fullmetal Alchemist", "Steins Gate",
    )

    private fun homeState() = SearchUiState(
        query = "naruto",
        results = rowTitles.mapIndexed { index, title ->
            SearchResultUi(
                session = "sess-$index",
                title = title,
                type = "TV",
                year = 2002 + index,
                episodes = 20,
                score = "8.5",
                poster = PosterUiState.Loading(posterUrls[index % posterUrls.size]),
                status = null,
            )
        },
    )

    private fun detailsFixture(posterUrl: String?) = AnimeDetailsUiState(
        session = "sess-1",
        loading = false,
        title = "Naruto",
        apiTotal = 220,
        posterUrl = posterUrl,
        status = null,
        synopsis = null,
    )

    // -----------------------------------------------------------------------
    // Pixel probes — measured, never assumed:
    //  * photo artwork → many distinct sampled colours, no flat dominant fill;
    //  * framed monogram → flat surface dominates the slot.
    // -----------------------------------------------------------------------

    private data class Stats(val distinct: Int, val dominant: Float)

    /**
     * Pixel probe over the poster region of the captured node.
     *
     * Home rows MERGE semantics (clickable row absorbs the slot's
     * `"<title> poster"` description), so the captured node is the whole row:
     * sampling it wholesale would let the flat row surface dominate and mask
     * real artwork. [widthFraction] restricts sampling to the left-hand
     * poster slot (p-md + 80dp within the row). The Details hero captures the
     * unmerged slot itself → fraction 1f.
     */
    private fun posterStats(contentDescription: String, widthFraction: Float): Stats {
        val pixels = composeRule
            .onNodeWithContentDescription(contentDescription)
            .captureToImage()
            .toPixelMap()
        val counts = HashMap<Int, Int>()
        val sampleWidth = maxOf(1, (pixels.width * widthFraction).toInt())
        val stepX = maxOf(1, sampleWidth / 24)
        val stepY = maxOf(1, pixels.height / 32)
        var total = 0
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < sampleWidth) {
                val argb = pixels[x, y].toArgb()
                counts[argb] = (counts[argb] ?: 0) + 1
                total++
                x += stepX
            }
            y += stepY
        }
        val dominant = (counts.values.maxOrNull() ?: 0).toFloat() / total
        return Stats(counts.size, dominant)
    }

    private fun isArtwork(stats: Stats): Boolean =
        stats.distinct >= 10 && stats.dominant < 0.5f

    private fun awaitRealArtwork(
        contentDescription: String,
        timeoutMs: Long = 90_000,
        widthFraction: Float = 1f,
    ): Boolean {
        val passed = awaitConditionQuietly(timeoutMs = timeoutMs) {
            isArtwork(posterStats(contentDescription, widthFraction))
        }
        if (!passed) {
            val final = try {
                posterStats(contentDescription, widthFraction)
            } catch (t: Throwable) {
                null
            }
            android.util.Log.i(
                TAG,
                "ARTWORK_TIMEOUT desc=$contentDescription frac=$widthFraction stats=$final",
            )
        }
        return passed
    }

    private fun saveScreenshot(tag: String, contentDescription: String) {
        val bitmap = composeRule
            .onNodeWithContentDescription(contentDescription)
            .captureToImage()
            .asAndroidBitmap()
        val dir = File(context.getExternalFilesDir(null), "poster-evidence").apply { mkdirs() }
        val file = File(dir, "$tag.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        android.util.Log.i(TAG, "SCREENSHOT_SAVED tag=$tag path=${file.absolutePath} bytes=${file.length()}")
    }

    // -----------------------------------------------------------------------
    // Evidence tests
    // -----------------------------------------------------------------------

    @Test
    fun homeRowsPaintRealPosterArtworkIncludingRowsBelowTheFold() {
        assumeTrue("posterUrls argument required", posterUrls.size >= 4)
        searchState = homeState()
        setSurface()

        // Above-the-fold row.
        composeRule.onNodeWithContentDescription("Naruto poster").assertExists()
        assertTrue(
            "Home must paint REAL artwork for the first row (monogram is not success)",
            awaitRealArtwork("Naruto poster", widthFraction = ROW_POSTER_FRACTION),
        )
        saveScreenshot("home", "Naruto poster")

        // Second row on the same screen.
        assertTrue(
            "the second row must paint REAL artwork too",
            awaitRealArtwork(
            "Bleach poster",
            timeoutMs = 60_000,
            widthFraction = ROW_POSTER_FRACTION,
        ),
        )

        // Row below the fold — swipe and wait for ITS OWN artwork, retrying
        // with more swipes until it scrolls fully into view and paints
        // (touch lands on the innermost scrollable; a row can sit in
        // composition while still outside the capturable viewport).
        val lastTitle = rowTitles.last()
        var paintedBelowFold = false
        repeat(5) {
            if (!paintedBelowFold) {
                paintedBelowFold = awaitRealArtwork(
                    "$lastTitle poster",
                    timeoutMs = 30_000,
                    widthFraction = ROW_POSTER_FRACTION,
                )
                if (!paintedBelowFold) {
                    composeRule.onNodeWithTag("home_root").performTouchInput { swipeUp() }
                    composeRule.waitForIdle()
                }
            }
        }
        assertTrue(
            "a scrolled-to row must paint REAL artwork (monogram is not success)",
            paintedBelowFold,
        )
        composeRule.onNodeWithContentDescription("$lastTitle poster").assertExists()
        saveScreenshot("home_scrolled", "$lastTitle poster")

        // The bottom row is on screen and stays interactive while (and
        // after) its poster loads.
        composeRule.onNodeWithText(lastTitle).performClick()
        assertTrue(
            "row tap must still navigate",
            openedDetails == "sess-${rowTitles.lastIndex}",
        )
    }

    @Test
    fun detailsHeroPaintsRealPosterArtworkAndSavesEvidence() {
        assumeTrue("posterUrls argument required", posterUrls.isNotEmpty())
        detailsState = detailsFixture(posterUrl = posterUrls[2 % posterUrls.size])
        setSurface()
        screen = Surface.DETAILS

        composeRule.onNodeWithContentDescription("Naruto poster").assertExists()
        assertTrue(
            "Details must paint REAL artwork (monogram is not success)",
            awaitRealArtwork("Naruto poster"),
        )
        saveScreenshot("details", "Naruto poster")
    }

    @Test
    fun detailsAtFontScaleTwoPaintsRealPosterArtwork() {
        assumeTrue("posterUrls argument required", posterUrls.isNotEmpty())
        detailsState = detailsFixture(posterUrl = posterUrls[3 % posterUrls.size])
        setDetailsAtFontScaleTwo()

        composeRule.onNodeWithContentDescription("Naruto poster").assertExists()
        assertTrue(
            "largest-font Details must still paint REAL artwork",
            awaitRealArtwork("Naruto poster"),
        )
        saveScreenshot("details_fontscale2", "Naruto poster")
    }

    @Test
    fun surfaceCyclingKeepsPaintingRealArtworkWithoutCrashing() {
        assumeTrue("posterUrls argument required", posterUrls.size >= 2)
        searchState = homeState()
        detailsState = detailsFixture(posterUrl = posterUrls[0])
        setSurface()

        assertTrue(
            awaitRealArtwork(
                "Naruto poster",
                timeoutMs = 60_000,
                widthFraction = ROW_POSTER_FRACTION,
            ),
        )

        repeat(3) {
            screen = Surface.DETAILS
            composeRule.waitForIdle()
            assertTrue("cycle $it: details must paint", awaitRealArtwork("Naruto poster", timeoutMs = 60_000))

            screen = Surface.HOME
            composeRule.waitForIdle()
            assertTrue(
                "cycle $it: home must paint",
                awaitRealArtwork(
                    "Naruto poster",
                    timeoutMs = 60_000,
                    widthFraction = ROW_POSTER_FRACTION,
                ),
            )
        }
        saveScreenshot("home_cycled", "Naruto poster")
    }

    @Test
    fun invalidPosterPathFallsBackToTheMonogramAndTheRowStaysUsable() {
        assumeTrue("posterUrls argument required", posterUrls.isNotEmpty())
        searchState = SearchUiState(
            query = "naruto",
            results = listOf(
                SearchResultUi(
                    session = "sess-missing",
                    title = "Naruto",
                    type = "TV",
                    year = 2002,
                    episodes = 220,
                    score = "8.5",
                    // Valid HOST (bridge path) but a file that does not exist:
                    // the gateway must fail cleanly → monogram, no crash.
                    poster = PosterUiState.Loading(
                        "https://i.animepahe.pw/uploads/posters/000/missing-12345.webp",
                    ),
                    status = null,
                ),
            ),
        )
        setSurface()

        composeRule.onNodeWithContentDescription("Naruto poster").assertExists()
        val paintedAsArtwork = awaitRealArtwork(
            "Naruto poster",
            timeoutMs = 60_000,
            widthFraction = ROW_POSTER_FRACTION,
        )
        assertFalse(
            "a missing poster must NEVER paint as artwork (monogram expected)",
            paintedAsArtwork,
        )
        composeRule.onNodeWithContentDescription("Naruto poster").assertExists()
        saveScreenshot("home_invalid_poster", "Naruto poster")

        // App usable on failure: the row is still clickable and navigates.
        composeRule.onNodeWithText("Naruto").performClick()
        assertTrue("row tap must still navigate after a poster failure", openedDetails == "sess-missing")
    }

    private companion object {
        const val TAG = "PosterEvidence"
    }
}
