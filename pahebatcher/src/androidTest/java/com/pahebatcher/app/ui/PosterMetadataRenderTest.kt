package com.pahebatcher.app.ui

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pahebatcher.app.data.local.entity.WatchlistEntity
import com.pahebatcher.app.domain.model.AnimeStatus
import com.pahebatcher.app.support.allTexts
import com.pahebatcher.app.support.awaitConditionQuietly
import com.pahebatcher.app.support.contentDescriptionsWithSuffix
import com.pahebatcher.app.ui.common.PosterImage
import com.pahebatcher.app.ui.details.AnimeDetailsScreen
import com.pahebatcher.app.ui.details.AnimeDetailsUiState
import com.pahebatcher.app.ui.home.HomeScreen
import com.pahebatcher.app.ui.home.SearchUiState
import com.pahebatcher.app.ui.mapper.PosterUiState
import com.pahebatcher.app.ui.mapper.SearchResultUi
import com.pahebatcher.app.ui.theme.PaheBatcherTheme
import com.pahebatcher.app.ui.watchlist.WatchlistScreen
import com.pahebatcher.app.ui.watchlist.WatchlistUiState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket

/**
 * R-1/R-2/R-3/R-4 — the artwork & metadata RENDER contracts
 * (docs/UI_DATA_UTILIZATION_AUDIT.md P1 rows), verified on a real device
 * through the production composables:
 *
 *  * **R-1 posters** — `PosterImage`'s four states: missing/placeholder and
 *    non-http URLs render the framed monogram without ever issuing a request;
 *    an unreachable host degrades to the same monogram (never a broken-image
 *    state, never a crash); a REAL load (loopback HTTP fixture — the actual
 *    hosts are unreachable from the CI IP, documented honestly) paints the
 *    decoded bitmap over the monogram; a state change back to placeholder
 *    never leaves a stale frame behind. Home rows expose the pinned
 *    `"<title> poster"` description while a row tap still navigates (a
 *    pending poster load can never block search interaction).
 *  * **R-2 status** — Home renders the source's own status as the FIRST
 *    telemetry token (`· Finished · …`); an absent/unrecognized status
 *    renders NO token and never the literal "Unknown"; the Details hero
 *    renders the full source label (`· 220 episodes · Finished Airing`).
 *  * **R-3 synopsis** — the hero renders the source's description BESIDE
 *    the poster only when real text exists (no node at all otherwise),
 *    content-driven with no line clamp while expanded, hidden by the
 *    scroll-driven hero collapse; there is no separate toggle section.
 *  * **R-4 preference line** — Watchlist rows render `1080p · JPN` from the
 *    persisted quality/audio values and render NO line when neither part is
 *    renderable (never `0p`, never a stray `·`).
 *
 * Large-font readability (fontScale = 2f) is asserted for the Details and
 * Home metadata surfaces.
 *
 * JVM suites own the pure logic (parser, mapper, `preferenceLine`, cache
 * round-trip, ViewModel state); this class owns what the pixels do.
 */
@RunWith(AndroidJUnit4::class)
class PosterMetadataRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    // -----------------------------------------------------------------------
    // Harness state — one mutable UiState per surface, updated exactly the
    // way production state flows in (holder var + recomposition), never a
    // second setContent for a state change.
    // -----------------------------------------------------------------------

    private var posterState by mutableStateOf<PosterUiState>(
        PosterUiState.Placeholder("Naruto"),
    )

    private var searchState by mutableStateOf(SearchUiState())

    private var detailsState by mutableStateOf(AnimeDetailsUiState())

    private var watchlistState by mutableStateOf(WatchlistUiState())

    private fun setPoster() {
        composeRule.setContent {
            PaheBatcherTheme {
                PosterImage(
                    poster = posterState,
                    title = "Naruto",
                    width = 80.dp,
                    height = 112.dp,
                )
            }
        }
    }

    private fun setHome(onOpenDetails: (String) -> Unit = {}) {
        composeRule.setContent {
            PaheBatcherTheme {
                HomeScreen(
                    searchState = searchState,
                    onQueryChange = {},
                    onSubmitSearch = {},
                    onRetrySearch = {},
                    onOpenSettings = {},
                    onOpenDownloads = {},
                    onOpenDetails = onOpenDetails,
                    onLongPress = {},
                )
            }
        }
    }

    private fun setDetails() {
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
                    )
                }
            }
        }
    }

    /** Home at the mandated largest font scale (accessibility contract). */
    private fun setHomeAtFontScaleTwo() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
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
        }
    }

    private fun setWatchlist() {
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
    }

    // -----------------------------------------------------------------------
    // Fixtures (androidTest-only — never production data)
    // -----------------------------------------------------------------------

    private fun detailsFixture(
        posterUrl: String? = null,
        status: AnimeStatus? = null,
        synopsis: String? = null,
        apiTotal: Int? = null,
    ) = AnimeDetailsUiState(
        session = "sess-1",
        loading = false,
        title = "Naruto",
        apiTotal = apiTotal,
        posterUrl = posterUrl,
        status = status,
        synopsis = synopsis,
    )

    private fun homeResult(
        session: String,
        title: String,
        poster: PosterUiState,
        status: AnimeStatus?,
        type: String? = null,
        year: Int? = null,
        episodes: Int? = null,
        score: String? = null,
    ) = SearchResultUi(
        session = session,
        title = title,
        type = type,
        year = year,
        episodes = episodes,
        score = score,
        poster = poster,
        status = status,
    )

    private fun entry(
        session: String = "sess-1",
        title: String = "One Piece",
        quality: Int = 1080,
        audioLang: String = "jpn",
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

    /** Long enough that the 3-line clamp and the expanded layout differ. */
    private val longSynopsis =
        "A shinobi's long journey across the five nations, told across many " +
            "arcs of rivalry, loss and hard-won alliances. ".repeat(8)

    // -----------------------------------------------------------------------
    // Pixel probes — theme-independent (measured, never assumed):
    //  * a framed monogram samples at least 2 distinct colours (surface +
    //    outline border, plus the glyph);
    //  * a painted red fixture samples a red-dominant majority.
    // -----------------------------------------------------------------------

    private fun posterPixelStats(contentDescription: String): Pair<Int, Float> {
        val pixels = composeRule
            .onNodeWithContentDescription(contentDescription)
            .captureToImage()
            .toPixelMap()
        val colors = HashSet<Int>()
        var red = 0
        var total = 0
        val stepX = maxOf(1, pixels.width / 24)
        val stepY = maxOf(1, pixels.height / 24)
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                val c = pixels[x, y]
                colors.add(c.toArgb())
                if (c.red > 0.75f && c.green < 0.35f && c.blue < 0.35f) red++
                total++
                x += stepX
            }
            y += stepY
        }
        return colors.size to red.toFloat() / total
    }

    private fun awaitRedPoster(contentDescription: String): Boolean =
        awaitConditionQuietly(timeoutMs = 10_000) {
            posterPixelStats(contentDescription).second > 0.8f
        }

    private fun awaitMonogramBack(contentDescription: String): Boolean =
        awaitConditionQuietly(timeoutMs = 10_000) {
            val stats = posterPixelStats(contentDescription)
            stats.second < 0.2f && stats.first >= 2
        }

    /** An 8×8 opaque red PNG — the REAL decode fixture for the success path. */
    private fun redPng(): ByteArray {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.RED)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    /**
     * Minimal loopback HTTP/1.1 server serving one PNG (DECISIONS-era test
     * infrastructure pattern: raw ServerSocket on 127.0.0.1, cleartext allowed
     * by the DEBUG network security config). The real poster hosts are
     * unreachable from this environment (Cloudflare 403), so the success path
     * is proven against this honest fixture instead of a live host.
     */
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
                            // connection already gone — nothing to release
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

    // -----------------------------------------------------------------------
    // R-1 — PosterImage four-state contract
    // -----------------------------------------------------------------------

    @Test
    fun posterMissingStateRendersTheFramedMonogramUnderThePinnedDescription() {
        posterState = PosterUiState.Placeholder("Naruto")
        setPoster()

        // §21.1: exactly one node, the pinned description, in every state.
        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        assertEquals(
            listOf("Naruto poster"),
            composeRule.contentDescriptionsWithSuffix(" poster"),
        )
        // The framed monogram really paints (surface + outline border/glyph
        // sample as more than one colour) — not an empty box.
        val stats = posterPixelStats("Naruto poster")
        assertTrue("monogram must paint its framed surface (stats=$stats)", stats.first >= 2)
        assertTrue("no poster pixels may be claimed (stats=$stats)", stats.second < 0.2f)
    }

    @Test
    fun posterNonHttpUrlIsTreatedAsMissingAndNeverRequested() {
        // A truncated/mis-schemed value the source should never send: the
        // loader must treat it as "no poster" (monogram), not hand it to Coil.
        posterState = PosterUiState.Loading("ftp://poster.invalid/naruto.jpg")
        setPoster()

        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        val stats = posterPixelStats("Naruto poster")
        assertTrue("non-http URL must render the framed monogram (stats=$stats)", stats.first >= 2)
        assertTrue("non-http URL must never paint image pixels (stats=$stats)", stats.second < 0.2f)
    }

    @Test
    fun posterUnreachableHostDegradesToTheMonogramNotABrokenImage() {
        // Port 1 on loopback refuses instantly — the real OkHttp attempt
        // fails and the slot must keep the monogram underlay.
        posterState = PosterUiState.Loading("http://127.0.0.1:1/poster.png")
        setPoster()

        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        // Give the real load attempt time to be refused, then re-probe: the
        // description, the framed monogram and the absence of any painted
        // (or broken) artwork must all still hold.
        Thread.sleep(1_000)
        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        val stats = posterPixelStats("Naruto poster")
        assertTrue("failed load must keep the framed monogram (stats=$stats)", stats.first >= 2)
        assertTrue("failed load must never paint artwork (stats=$stats)", stats.second < 0.2f)
    }

    @Test
    fun posterLoadSuccessPaintsTheRealImageOverTheMonogram() {
        val server = LoopbackImageServer(redPng())
        try {
            posterState = PosterUiState.Loading(server.url)
            setPoster()

            // The pinned description holds while the load is in flight.
            composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
            assertTrue(
                "the loopback poster must paint real decoded pixels over " +
                    "the monogram underlay",
                awaitRedPoster("Naruto poster"),
            )
            composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        } finally {
            server.close()
        }
    }

    @Test
    fun posterStateChangeNeverLeavesAStaleFrameBehind() {
        val server = LoopbackImageServer(redPng())
        try {
            posterState = PosterUiState.Loading(server.url)
            setPoster()
            assertTrue("fixture load must succeed first", awaitRedPoster("Naruto poster"))

            // Lazy recycling / state change: the slot returns to the honest
            // monogram and the previous frame can never linger.
            posterState = PosterUiState.Placeholder("Naruto")
            assertTrue(
                "a recycled slot must drop the previous frame immediately",
                awaitMonogramBack("Naruto poster"),
            )
            composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        } finally {
            server.close()
        }
    }

    // -----------------------------------------------------------------------
    // R-1 + R-2 — Home search rows
    // -----------------------------------------------------------------------

    @Test
    fun homeRowRendersThePosterAndTheSourceStatusTelemetry() {
        searchState = SearchUiState(
            query = "naruto",
            results = listOf(
                homeResult(
                    session = "sess-naruto",
                    title = "Naruto",
                    // Pending load on an unreachable host — the row must still
                    // render its slot and stay interactive (posters never
                    // block search interaction).
                    poster = PosterUiState.Loading("http://127.0.0.1:1/poster.jpg"),
                    status = AnimeStatus.FINISHED_AIRING,
                    type = "TV",
                    year = 2002,
                    episodes = 220,
                    score = "8.5",
                ),
                homeResult(
                    session = "sess-bleach",
                    title = "Bleach",
                    poster = PosterUiState.Placeholder("Bleach"),
                    status = null,
                ),
            ),
        )
        var openedSession: String? = null
        setHome(onOpenDetails = { openedSession = it })

        assertEquals(
            listOf("Bleach poster", "Naruto poster"),
            composeRule.contentDescriptionsWithSuffix(" poster").sorted(),
        )
        // R-2: the source's own status LEADS the telemetry line, exact format.
        composeRule
            .onNodeWithText("· Finished · 2002 · 220 eps · 8.5")
            .assertIsDisplayed()

        // A pending poster load never blocks the row's navigation affordance.
        composeRule.onAllNodesWithTag("search_result_row")[0].performClick()
        assertEquals("sess-naruto", openedSession)
    }

    @Test
    fun homeRowWithoutStatusRendersNoStatusTokenAndNeverUnknown() {
        searchState = SearchUiState(
            query = "bleach",
            results = listOf(
                homeResult(
                    session = "sess-bleach",
                    title = "Bleach",
                    poster = PosterUiState.Placeholder("Bleach"),
                    status = null,
                    year = 2004,
                    episodes = 366,
                    score = "8.0",
                ),
            ),
        )
        setHome()

        // Absent status → the telemetry line keeps its other honest tokens
        // and gains NO status token at all (the format would be
        // "· Airing · …" if one leaked in).
        composeRule.onNodeWithText("· 2004 · 366 eps · 8.0").assertIsDisplayed()
        val texts = composeRule.allTexts()
        assertTrue(
            "no status word may ever be fabricated for an unknown status: $texts",
            texts.none {
                it.contains("Finished") || it.contains("Airing") || it.contains("Unknown")
            },
        )
        // The slot itself still renders (monogram fallback).
        composeRule.onNodeWithContentDescription("Bleach poster").assertIsDisplayed()
    }

    @Test
    fun homeScoreSegmentIsTintedInfoTertiaryWhileTheLeadingTokensStaySecondary() {
        searchState = SearchUiState(
            query = "naruto",
            results = listOf(
                homeResult(
                    session = "sess-naruto",
                    title = "Naruto",
                    poster = PosterUiState.Placeholder("Naruto"),
                    status = AnimeStatus.FINISHED_AIRING,
                    type = "TV",
                    year = 2002,
                    episodes = 220,
                    score = "8.5",
                ),
            ),
        )
        setHome()

        // H3 — the reference splits this ONE line by token colour: `· 8.9`
        // carries `text-info` (#4DE4E8 = tertiary) and everything before it
        // stays secondary (#A1A1B0 = onSurfaceVariant). The line is still a
        // single semantics node (measured, not assumed), so the text contract
        // asserted above is untouched.
        val line = "· Finished · 2002 · 220 eps · 8.5"
        val pixels = composeRule.onNodeWithText(line).captureToImage().toPixelMap()

        val leadingCutoff = pixels.width / 2
        var tertiaryPixels = 0
        var tertiaryInTheLeadingHalf = 0
        var secondaryPixels = 0
        var paintedInTheLeadingHalf = 0
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                val c = pixels[x, y]
                if (c.alpha > 0.3f) {
                    // Tolerant colour classes: anti-aliased glyph edges blend
                    // toward the card, so the core hue is matched loosely but
                    // the two tokens can never be confused with each other
                    // (#4DE4E8 has red 0.30, #A1A1B0 has red 0.63).
                    val isTertiary = c.red < 0.5f && c.green > 0.6f && c.blue > 0.6f
                    val isSecondary = c.red in 0.4f..0.8f &&
                        c.green in 0.4f..0.8f &&
                        c.blue in 0.45f..0.85f &&
                        abs(c.red - c.green) < 0.1f &&
                        c.blue > c.red
                    if (isTertiary) {
                        tertiaryPixels++
                        if (x < leadingCutoff) tertiaryInTheLeadingHalf++
                    }
                    if (isSecondary) secondaryPixels++
                    if (x < leadingCutoff) paintedInTheLeadingHalf++
                }
                x++
            }
            y++
        }

        assertTrue(
            "the score segment must paint in info/tertiary (#4DE4E8) — " +
                "found $tertiaryPixels tinted pixels",
            tertiaryPixels > 0,
        )
        assertTrue(
            "the tint must NOT leak into the leading status/year/episode " +
                "tokens — found $tertiaryInTheLeadingHalf tertiary pixels in " +
                "the leading half",
            tertiaryInTheLeadingHalf == 0,
        )
        assertTrue(
            "the leading tokens must still paint in secondary (#A1A1B0) — " +
                "found $secondaryPixels secondary pixels",
            secondaryPixels > 0,
        )
        assertTrue(
            "the leading half of the telemetry line rendered nothing",
            paintedInTheLeadingHalf > 0,
        )
    }

    // -----------------------------------------------------------------------
    // R-1 + R-2 + R-3 — Details hero & synopsis
    // -----------------------------------------------------------------------

    @Test
    fun detailsHeroRendersThePosterAndTheFullStatusTelemetry() {
        detailsState = detailsFixture(
            posterUrl = "http://127.0.0.1:1/poster.webp",
            status = AnimeStatus.FINISHED_AIRING,
            apiTotal = 220,
        )
        setDetails()

        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        // Details uses the FULL source-faithful label (Home uses the compact
        // one) — both are the source's own words, never inferred.
        composeRule
            .onNodeWithText("· 220 episodes · Finished Airing")
            .assertIsDisplayed()
    }

    @Test
    fun detailsWithoutMetadataRendersTheMonogramAndNoFabricatedTelemetry() {
        detailsState = detailsFixture(
            posterUrl = null,
            status = null,
            synopsis = null,
            apiTotal = null,
        )
        setDetails()

        // R-1: no parsed URL → the honest monogram under the pinned
        // description (never a constructed URL).
        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        val texts = composeRule.allTexts()
        assertTrue(
            "absent status must render no telemetry line and never " +
                "'Unknown'/'Airing': $texts",
            texts.none {
                it.startsWith("·") || it.contains("Airing") || it.contains("Unknown")
            },
        )
        // R-3: no synopsis text → no hero synopsis, no empty box.
        composeRule.onNodeWithTag("hero_synopsis").assertDoesNotExist()
        assertTrue(
            "no SYNOPSIS label may render without real text: $texts",
            texts.none { it.contains("SYNOPSIS") },
        )
    }

    @Test
    fun fullSynopsisRendersBesideThePosterAsContentDrivenHeroText() {
        detailsState = detailsFixture(synopsis = longSynopsis)
        setDetails()

        // The hero carries the synopsis BESIDE the poster, content-driven:
        // the whole text renders (a 3-line clamp would sit far under the
        // 160dp poster) — and the old toggle section is gone for good.
        val body = composeRule.onNodeWithTag("hero_synopsis")
        body.assertExists()
        composeRule.onNodeWithContentDescription("Expand synopsis").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Collapse synopsis").assertDoesNotExist()
        composeRule.onNodeWithTag("synopsis_toggle").assertDoesNotExist()

        val bodyHeight = body.fetchSemanticsNode().boundsInRoot.height
        val posterHeight = composeRule
            .onNodeWithContentDescription("Naruto poster")
            .fetchSemanticsNode()
            .boundsInRoot.height

        // Content-driven, MEASURED: the node must carry the entire fixture
        // text — a 3-line clamp would truncate it — and be far taller than a
        // 3-line block could ever be (3 lines of bodySmall ≈ 114px here, vs
        // the 420px poster; anything over half the poster cannot be a clamp).
        // The poster is the layout companion, not a ruler: a full synopsis is
        // allowed to be shorter than the 160dp poster.
        val rendered = body.fetchSemanticsNode().config[SemanticsProperties.Text]
            .first().text
        assertEquals(
            "the ENTIRE synopsis must render — nothing clamped, nothing dropped",
            longSynopsis,
            rendered,
        )
        assertTrue(
            "the expanded hero synopsis must be content-driven, not clamped " +
                "(body=${bodyHeight}px vs poster=${posterHeight}px)",
            bodyHeight > posterHeight / 2,
        )
        assertTrue(
            "the synopsis block must be a substantial multi-line body",
            bodyHeight > with(composeRule.density) { 100.dp.toPx() },
        )
        // The rest of the hero is untouched by the synopsis.
        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
    }

    @Test
    fun synopsisWithoutRealTextRendersNothingInTheHero() {
        detailsState = detailsFixture(synopsis = null)
        setDetails()

        // No description text → the hero simply shows no synopsis (no
        // placeholder copy, no empty box, no error line).
        composeRule.onNodeWithTag("hero_synopsis").assertDoesNotExist()
        assertTrue(
            "no SYNOPSIS label may render without real text",
            composeRule.allTexts().none { it.contains("SYNOPSIS") },
        )
        // The rest of the loaded screen is unaffected.
        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
    }

    // -----------------------------------------------------------------------
    // R-4 — Watchlist rows
    // -----------------------------------------------------------------------

    @Test
    fun watchlistRowRendersThePosterAndThePreferenceLine() {
        watchlistState = WatchlistUiState(
            entries = listOf(entry()),
            posterUrls = mapOf("sess-1" to "http://127.0.0.1:1/poster.webp"),
        )
        setWatchlist()

        // R-4: persisted quality + audio as ONE compact line, exact format.
        composeRule.onNodeWithText("1080p · JPN").assertIsDisplayed()
        // R-1: the row's poster slot under the pinned description (pending
        // load on an unreachable host → monogram underlay).
        composeRule.onNodeWithContentDescription("One Piece poster").assertIsDisplayed()
    }

    @Test
    fun watchlistRowWithoutRenderablePreferencesRendersNoLine() {
        // quality 0 (unset) + audio "any" (the default preference): neither
        // part renders → NO line at all, never "0p" and never a stray "·".
        watchlistState = WatchlistUiState(
            entries = listOf(entry(quality = 0, audioLang = WatchlistEntity.AUDIO_ANY)),
            posterUrls = emptyMap(),
        )
        setWatchlist()

        composeRule.onNodeWithTag("watchlist_row").assertIsDisplayed()
        composeRule.onNodeWithTag("watchlist_row_preferences").assertDoesNotExist()
        // No poster URL → monogram fallback under the same pinned description.
        composeRule.onNodeWithContentDescription("One Piece poster").assertIsDisplayed()
    }

    // -----------------------------------------------------------------------
    // Accessibility — the new metadata at the largest font scale
    // -----------------------------------------------------------------------

    @Test
    fun detailsMetadataIsReadableAtFontScaleTwo() {
        detailsState = detailsFixture(
            posterUrl = "http://127.0.0.1:1/poster.webp",
            status = AnimeStatus.FINISHED_AIRING,
            synopsis = longSynopsis,
            apiTotal = 220,
        )
        setDetailsAtFontScaleTwo()

        // Poster slot keeps its pinned description at 2×.
        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        // The status telemetry node still exists and is on screen (the line
        // may ellipsize visually, but the status token leads the line, so the
        // "is it done?" answer stays visible).
        composeRule
            .onNodeWithText("· 220 episodes · Finished Airing")
            .assertIsDisplayed()
        // The hero synopsis exists beside the poster at 2× — the full text
        // may extend below the fold (content-driven, never clamped), so the
        // contract asserted here is presence, not full visibility.
        composeRule.onNodeWithTag("hero_synopsis").assertExists()
    }

    @Test
    fun homeRowMetadataIsReadableAtFontScaleTwo() {
        searchState = SearchUiState(
            query = "naruto",
            results = listOf(
                homeResult(
                    session = "sess-naruto",
                    title = "Naruto",
                    poster = PosterUiState.Placeholder("Naruto"),
                    status = AnimeStatus.FINISHED_AIRING,
                    year = 2002,
                    episodes = 220,
                    score = "8.5",
                ),
            ),
        )
        setHomeAtFontScaleTwo()

        composeRule.onNodeWithContentDescription("Naruto poster").assertIsDisplayed()
        composeRule
            .onNodeWithText("· Finished · 2002 · 220 eps · 8.5")
            .assertIsDisplayed()
    }
}
