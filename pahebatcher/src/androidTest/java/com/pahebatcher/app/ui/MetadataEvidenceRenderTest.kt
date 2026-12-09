package com.pahebatcher.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pahebatcher.app.data.local.entity.WatchlistEntity
import com.pahebatcher.app.domain.model.AnimeStatus
import com.pahebatcher.app.domain.model.EpisodeInfo
import com.pahebatcher.app.support.awaitConditionQuietly
import com.pahebatcher.app.ui.details.AnimeDetailsScreen
import com.pahebatcher.app.ui.details.AnimeDetailsUiState
import com.pahebatcher.app.ui.home.HomeScreen
import com.pahebatcher.app.ui.home.SearchUiState
import com.pahebatcher.app.ui.mapper.PosterUiState
import com.pahebatcher.app.ui.mapper.SearchResultUi
import com.pahebatcher.app.ui.theme.PaheBatcherTheme
import com.pahebatcher.app.ui.watchlist.WatchlistScreen
import com.pahebatcher.app.ui.watchlist.WatchlistUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket

/**
 * R-1..R-4 screenshot evidence — five rendered sets written as PNGs under
 * `files/pb_previewdocs/` (the same evidence directory `PreviewRenderTest`
 * uses) and pulled off the device for the milestone report:
 *
 *  1. `r1_r2_home_posters_status`   — Home rows: poster slots (pending load
 *     on an unreachable host → honest monogram) + the source-status telemetry
 *     leading the line, and a status-less row that renders no token.
 *  2. `r1_details_hero_success_poster` — Details hero with a REAL decode over
 *     loopback (fixture PNG painted into the hero slot) + full status label.
 *  3. `r3_synopsis_collapsed` / `r3_synopsis_expanded` — the collapsible
 *     `SYNOPSIS` section in both states.
 *  4. `r4_watchlist_rows` — Watchlist rows with (`1080p · JPN`) and without
 *     a renderable preference line, plus row poster slots.
 *  5. `fontscale2_details_metadata` — the Details metadata surface at the
 *     largest font scale.
 *
 * Every fixture is synthetic (titles from the preview-fixture family, a
 * clearly-marked `R-1 FIXTURE` canvas as the poster bitmap, loopback-only
 * URLs) — this is render evidence of the production composables, never
 * production data. Assertions alongside each capture pin WHAT the PNG must
 * contain, so a blank or wrong surface fails instead of shipping.
 */
@RunWith(AndroidJUnit4::class)
class MetadataEvidenceRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var posterState by mutableStateOf<PosterUiState>(
        PosterUiState.Placeholder("Ashen Horizon"),
    )
    private var searchState by mutableStateOf(SearchUiState())
    private var detailsState by mutableStateOf(AnimeDetailsUiState())
    private var watchlistState by mutableStateOf(WatchlistUiState())

    // -----------------------------------------------------------------------
    // Evidence set 1 — Home rows (R-1 poster slots + R-2 status telemetry)
    // -----------------------------------------------------------------------

    @Test
    fun r1R2HomePostersStatus() {
        searchState = SearchUiState(
            query = "ashen",
            results = listOf(
                SearchResultUi(
                    session = "sess-evidence-1",
                    title = "Ashen Horizon",
                    type = "TV",
                    year = 2024,
                    episodes = 12,
                    score = "8.4",
                    // Pending load against an unreachable host: the capture
                    // must show the honest monogram fallback + status line.
                    poster = PosterUiState.Loading("http://127.0.0.1:1/poster.jpg"),
                    status = AnimeStatus.FINISHED_AIRING,
                ),
                SearchResultUi(
                    session = "sess-evidence-2",
                    title = "The Wandering Alchemist",
                    type = null,
                    year = 2023,
                    episodes = 24,
                    score = "7.9",
                    poster = PosterUiState.Placeholder("The Wandering Alchemist"),
                    status = null,
                ),
            ),
        )
        composeRule.setContent {
            PaheBatcherTheme {
                HomeScreen(
                    searchState = searchState,
                    onQueryChange = {},
                    onSubmitSearch = {},
                    onRetrySearch = {},
                    onOpenSettings = {},
                    onOpenDownloads = {},
                    onOpenDetails = {},
                    onLongPress = {},
                )
            }
        }

        // What the PNG must contain — asserted, not assumed.
        composeRule.onNodeWithContentDescription("Ashen Horizon poster").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("The Wandering Alchemist poster")
            .assertIsDisplayed()
        composeRule.onNodeWithText("· Finished · 2024 · 12 eps · 8.4").assertIsDisplayed()
        composeRule.onNodeWithText("· 2023 · 24 eps · 7.9").assertIsDisplayed()

        capture("r1_r2_home_posters_status")
    }

    // -----------------------------------------------------------------------
    // Evidence set 2 — Details hero with a REAL decoded poster (R-1)
    // -----------------------------------------------------------------------

    @Test
    fun r1DetailsHeroSuccessPoster() {
        val server = LoopbackImageServer(fixturePosterPng())
        try {
            detailsState = AnimeDetailsUiState(
                session = "sess-evidence-1",
                loading = false,
                title = "Ashen Horizon",
                apiTotal = 12,
                posterUrl = server.url,
                status = AnimeStatus.FINISHED_AIRING,
                synopsis = null,
            )
            composeRule.setContent {
                PaheBatcherTheme {
                    AnimeDetailsScreen(
                        uiState = detailsState,
                        onBack = {},
                        onRetry = {},
                        onSelectEpisode = {},
                        onRetryResolution = {},
                        onDownload = {},
                    )
                }
            }

            composeRule.onNodeWithContentDescription("Ashen Horizon poster").assertIsDisplayed()
            composeRule
                .onNodeWithText("· 12 episodes · Finished Airing")
                .assertIsDisplayed()
            // Wait for the real decode+paint so the PNG shows loaded artwork,
            // not the underlay — this IS the on-device load verification.
            val painted = awaitConditionQuietly(timeoutMs = 10_000) {
                val pixels = composeRule
                    .onNodeWithContentDescription("Ashen Horizon poster")
                    .captureToImage()
                    .toPixelMap()
                // Sample the panel area (left of the lime mark and the
                // fixture text): violet #1F1933 paints over the monogram.
                val c = pixels[pixels.width / 5, pixels.height / 2]
                c.red > 0.05f && c.red < 0.25f &&
                    c.green < 0.2f && c.blue > 0.15f
            }
            assertTrue("fixture poster must paint in the Details hero", painted)

            capture("r1_details_hero_success_poster")
        } finally {
            server.close()
        }
    }

    // -----------------------------------------------------------------------
    // Evidence set 3 — synopsis in the hero + scroll-driven collapse (R-3)
    // -----------------------------------------------------------------------

    @Test
    fun r3SynopsisInHero() {
        detailsState = AnimeDetailsUiState(
            session = "sess-evidence-1",
            loading = false,
            title = "Ashen Horizon",
            apiTotal = 12,
            status = AnimeStatus.FINISHED_AIRING,
            synopsis = longSynopsis,
        )
        composeRule.setContent {
            PaheBatcherTheme {
                AnimeDetailsScreen(
                    uiState = detailsState,
                    onBack = {},
                    onRetry = {},
                    onSelectEpisode = {},
                    onRetryResolution = {},
                    onDownload = {},
                )
            }
        }

        // Expanded hero: the full synopsis renders BESIDE the poster and the
        // old toggle section does not exist.
        composeRule.onNodeWithTag("hero_synopsis").assertExists()
        composeRule.onNodeWithTag("synopsis_toggle").assertDoesNotExist()

        capture("r3_synopsis_hero")
    }

    @Test
    fun r3HeroCollapsesOnScroll() {
        detailsState = AnimeDetailsUiState(
            session = "sess-evidence-1",
            loading = false,
            title = "Ashen Horizon",
            apiTotal = 12,
            status = AnimeStatus.FINISHED_AIRING,
            synopsis = longSynopsis,
            // Enough real rows for the list to scroll past the 24dp
            // collapse threshold (spec §7 line 173).
            episodes = evidenceEpisodes(30),
            selectedAudio = "jpn",
        )
        composeRule.setContent {
            PaheBatcherTheme {
                AnimeDetailsScreen(
                    uiState = detailsState,
                    onBack = {},
                    onRetry = {},
                    onSelectEpisode = {},
                    onRetryResolution = {},
                    onDownload = {},
                )
            }
        }

        val poster = composeRule.onNodeWithContentDescription("Ashen Horizon poster")
        val expandedWidthDp = with(composeRule.density) {
            poster.fetchSemanticsNode().boundsInRoot.width.toDp().value
        }
        composeRule.onNodeWithTag("hero_synopsis").assertExists()

        // Scroll the episode list well past 24dp → the hero collapses.
        composeRule.onNodeWithTag("anime_details_episodes").performScrollToIndex(5)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hero_synopsis").assertDoesNotExist()
        val collapsedWidthDp = with(composeRule.density) {
            poster.fetchSemanticsNode().boundsInRoot.width.toDp().value
        }
        assertTrue(
            "the poster must shrink 112dp → 48dp on collapse " +
                "(expanded=${expandedWidthDp}dp collapsed=${collapsedWidthDp}dp)",
            collapsedWidthDp < expandedWidthDp - 40f,
        )
        // The main title and the actions stay reachable while collapsed.
        composeRule.onNodeWithText("Ashen Horizon").assertIsDisplayed()

        capture("r3_hero_collapsed")
    }

    // -----------------------------------------------------------------------
    // Evidence set 4 — Watchlist rows with/without the preference line (R-4)
    // -----------------------------------------------------------------------

    @Test
    fun r4WatchlistRows() {
        watchlistState = WatchlistUiState(
            entries = listOf(
                evidenceEntry(
                    session = "sess-evidence-1",
                    title = "Ashen Horizon",
                    quality = 1080,
                    audioLang = "jpn",
                ),
                evidenceEntry(
                    session = "sess-evidence-2",
                    title = "The Wandering Alchemist",
                    quality = 0,
                    audioLang = WatchlistEntity.AUDIO_ANY,
                ),
            ),
            posterUrls = mapOf("sess-evidence-1" to "http://127.0.0.1:1/poster.jpg"),
        )
        composeRule.setContent {
            PaheBatcherTheme {
                WatchlistScreen(
                    uiState = watchlistState,
                    onBack = {},
                    onUrlChange = {},
                    onAdd = {},
                    onRemove = {},
                    onCheckNow = {},
                    onRelink = {},
                    onSelectRelinkCandidate = {},
                    onConfirmRelink = {},
                    onDismissRelink = {},
                )
            }
        }

        // Row 1 renders the compact preference line; row 2 renders NO line.
        composeRule.onNodeWithText("1080p · JPN").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Ashen Horizon poster").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("The Wandering Alchemist poster")
            .assertIsDisplayed()

        capture("r4_watchlist_rows")
    }

    // -----------------------------------------------------------------------
    // Evidence set 5 — Details metadata at fontScale 2 (accessibility)
    // -----------------------------------------------------------------------

    @Test
    fun fontscale2DetailsMetadata() {
        detailsState = AnimeDetailsUiState(
            session = "sess-evidence-1",
            loading = false,
            title = "Ashen Horizon",
            apiTotal = 12,
            posterUrl = "http://127.0.0.1:1/poster.jpg",
            status = AnimeStatus.FINISHED_AIRING,
            synopsis = longSynopsis,
        )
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
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Ashen Horizon poster").assertIsDisplayed()
        composeRule
            .onNodeWithText("· 12 episodes · Finished Airing")
            .assertIsDisplayed()
        // The hero synopsis is present at 2× (content-driven: it may extend
        // below the fold, so presence — not visibility — is the contract).
        composeRule.onNodeWithTag("hero_synopsis").assertExists()

        capture("fontscale2_details_metadata")
    }

    // -----------------------------------------------------------------------
    // Fixtures + capture plumbing (same evidence directory as
    // PreviewRenderTest: files/pb_previewdocs/)
    // -----------------------------------------------------------------------

    private val longSynopsis =
        "A lighthouse keeper's daughter maps the ash storms that buried the " +
            "old capital, one surviving ledger at a time, while the last " +
            "cartographers argue over who inherits the sky. ".repeat(4)

    /** Enough REAL rows for the episode list to scroll past the 24dp threshold. */
    private fun evidenceEpisodes(count: Int): List<EpisodeInfo> =
        (1..count).map { number ->
            EpisodeInfo(
                number = number.toFloat(),
                session = "sess-$number",
                title = "Episode $number",
                fansub = "evidence",
                audio = EpisodeInfo.AUDIO_JAPANESE,
                playUrl = "https://animepahe.local/play/anim/$number",
                snapshot = null,
            )
        }

    private fun evidenceEntry(
        session: String,
        title: String,
        quality: Int,
        audioLang: String,
    ) = WatchlistEntity(
        sessionId = session,
        url = "https://animepahe.local/anime/$session",
        animeSession = session,
        host = "animepahe.local",
        title = title,
        quality = quality,
        audioLang = audioLang,
        outputDir = "./downloads",
        maxParallel = 2,
        hlsWorkers = 24,
        keepTemp = false,
        autoRetry = 2,
        addedAt = 1_000L,
        lastCheckedAt = 0L,
        downloadedEpisodesJson = "[]",
    )

    /** Forces a draw pass, asserts the frame painted, writes `<name>.png`. */
    private fun capture(name: String) {
        val target = composeRule.onRoot()
        target.assertExists()
        val pixels = target.captureToImage().toPixelMap()
        assertTrue("$name captured a zero-sized image", pixels.width > 0 && pixels.height > 0)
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

        val base = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir(null)
            ?: InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        val dir = File(base, "pb_previewdocs").apply { mkdirs() }
        val file = File(dir, "$name.png")
        FileOutputStream(file).use { out ->
            assertTrue(
                "PNG encode failed for $name",
                target.captureToImage().asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, out),
            )
        }
        assertTrue("$name wrote an empty PNG", file.length() > 0L)
    }

    /**
     * A deliberately synthetic poster bitmap: violet panel + a lime mark +
     * the literal text `R-1 FIXTURE`, so any screenshot showing it can never
     * be mistaken for real catalogue artwork (AGENTS §5 — no fake content
     * presented as real).
     */
    private fun fixturePosterPng(): ByteArray {
        val bitmap = Bitmap.createBitmap(120, 168, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(AndroidColor.parseColor("#1F1933"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#A3E635")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(60f, 56f, 30f, paint)
        paint.color = AndroidColor.parseColor("#F5F5FA")
        paint.textSize = 18f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("R-1", 60f, 128f, paint)
        paint.textSize = 12f
        canvas.drawText("FIXTURE", 60f, 146f, paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    /** Loopback HTTP server for the success-paint capture (see the class KDoc). */
    private class LoopbackImageServer(bytes: ByteArray) {
        private val body = bytes
        private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))

        val url: String = "http://127.0.0.1:${server.localPort}/poster.png"

        private val worker = Thread {
            try {
                while (!server.isClosed) {
                    val client = try {
                        server.accept()
                    } catch (e: IOException) {
                        break
                    }
                    try {
                        client.soTimeout = 2_000
                        val input = client.getInputStream()
                        val buffer = ByteArray(8_192)
                        val request = StringBuilder()
                        while (request.length < 16_384 &&
                            !request.contains("\r\n\r\n")
                        ) {
                            val read = try {
                                input.read(buffer)
                            } catch (e: IOException) {
                                break
                            }
                            if (read <= 0) break
                            request.append(String(buffer, 0, read, Charsets.ISO_8859_1))
                        }
                        val output = client.getOutputStream()
                        output.write(
                            (
                                "HTTP/1.1 200 OK\r\n" +
                                    "Content-Type: image/png\r\n" +
                                    "Content-Length: ${body.size}\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray(Charsets.US_ASCII),
                        )
                        output.write(body)
                        output.flush()
                    } finally {
                        try {
                            client.close()
                        } catch (e: IOException) {
                            // connection already gone
                        }
                    }
                }
            } catch (e: IOException) {
                // server closed — expected teardown
            }
        }.apply {
            isDaemon = true
            start()
        }

        fun close() {
            try {
                server.close()
            } catch (e: IOException) {
                // already closed
            }
        }
    }
}
