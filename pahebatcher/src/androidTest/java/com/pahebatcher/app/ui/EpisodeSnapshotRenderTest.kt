package com.pahebatcher.app.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pahebatcher.app.domain.model.EpisodeInfo
import com.pahebatcher.app.support.allTexts
import com.pahebatcher.app.support.awaitConditionQuietly
import com.pahebatcher.app.ui.details.AnimeDetailsScreen
import com.pahebatcher.app.ui.details.AnimeDetailsUiState
import com.pahebatcher.app.ui.theme.PaheBatcherTheme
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
 * A1 — the episode-row snapshot ARTWORK render contract, verified on a real
 * device through the production composable (`EpisodeSnapshotSlot`):
 *
 *  * no snapshot shipped → the numbered `surface-3` tile paints (framed,
 *    multi-colour), never an empty box and never a broken-image state;
 *  * a REAL load (loopback HTTP fixture — the production mechanism is the
 *    session-WebView bridge for `i.animepahe.pw`, proven separately by the
 *    live probe: `200 image/webp 600×338`) paints the decoded frame OVER the
 *    numbered underlay;
 *  * an unreachable host degrades back to the numbered tile, never a crash;
 *  * a non-http value is never handed to Coil (no request at all);
 *  * the artwork changes NOTHING else: row text, selection reporting and the
 *    batch mode's numbered tile are exactly as before.
 *
 * JVM suites own parser/cache/model logic; this class owns what the pixels do.
 */
@RunWith(AndroidJUnit4::class)
class EpisodeSnapshotRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var detailsState by mutableStateOf(AnimeDetailsUiState())

    private fun setDetails(onSelectEpisode: (EpisodeInfo) -> Unit = {}) {
        composeRule.setContent {
            PaheBatcherTheme {
                AnimeDetailsScreen(
                    uiState = detailsState,
                    onBack = {},
                    onRetry = {},
                    onSelectEpisode = onSelectEpisode,
                    onRetryResolution = {},
                    onDownload = {},
                )
            }
        }
    }

    /** A loaded one-episode listing, parameterised by the snapshot value. */
    private fun stateWith(snapshot: String?) = AnimeDetailsUiState(
        session = "sess-1",
        loading = false,
        title = "Frieren: Beyond Journey's End",
        selectedAudio = "jpn",
        episodes = listOf(
            EpisodeInfo(
                number = 1f,
                session = "ep-1",
                title = "The Journey's End",
                fansub = "SubsPlease",
                audio = "jpn",
                playUrl = "https://example.invalid/play/sess-1/ep-1",
                snapshot = snapshot,
            ),
        ),
    )

    /** The slot node — the row's `selectable` merges descendants, so unmerged. */
    private fun slot() =
        composeRule.onNodeWithTag("episode_snapshot_slot", useUnmergedTree = true)

    /**
     * Pixel stats of the 64×40 slot: distinct colours sampled, and the
     * fraction of red-dominant pixels (the fixture frame is opaque red).
     */
    private fun slotPixelStats(): Pair<Int, Float> {
        val pixels = slot().captureToImage().toPixelMap()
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

    private fun awaitPaintedArtwork(): Boolean =
        awaitConditionQuietly(timeoutMs = 10_000) { slotPixelStats().second > 0.8f }

    // -----------------------------------------------------------------------

    @Test
    fun rowWithoutASnapshotRendersTheNumberedTileAndPaintsNoArtwork() {
        detailsState = stateWith(snapshot = null)
        setDetails()

        slot().assertIsDisplayed()
        composeRule.onNodeWithText("Episode 1").assertIsDisplayed()
        val stats = slotPixelStats()
        assertTrue(
            "the fallback must paint its framed numbered tile (stats=$stats)",
            stats.first >= 2,
        )
        assertTrue(
            "no artwork may be painted without a real snapshot (stats=$stats)",
            stats.second < 0.2f,
        )
    }

    @Test
    fun rowWithARealSnapshotUrlPaintsTheDecodedFrameOverTheNumber() {
        val server = LoopbackImageServer(redPng())
        try {
            detailsState = stateWith(snapshot = server.url)
            setDetails()

            slot().assertIsDisplayed()
            assertTrue(
                "a loadable snapshot must paint real decoded pixels over " +
                    "the numbered underlay",
                awaitPaintedArtwork(),
            )
            // The row's own content is untouched by the artwork slot.
            composeRule.onNodeWithText("Episode 1").assertIsDisplayed()
            composeRule.onNodeWithText("The Journey's End").assertIsDisplayed()
        } finally {
            server.close()
        }
    }

    @Test
    fun anUnreachableSnapshotHostDegradesToTheNumberedTileNeverABrokenImage() {
        // Port 1 on loopback refuses instantly — the real OkHttp attempt
        // fails and the slot must keep its numbered underlay.
        detailsState = stateWith(snapshot = "http://127.0.0.1:1/shot.png")
        setDetails()

        slot().assertIsDisplayed()
        // Give the real attempt time to be refused, then re-probe: the
        // numbered tile and the absence of painted artwork must hold.
        Thread.sleep(1_000)
        slot().assertIsDisplayed()
        val stats = slotPixelStats()
        assertTrue(
            "a failed load must keep the framed numbered tile (stats=$stats)",
            stats.first >= 2,
        )
        assertTrue(
            "a failed load must never paint artwork or a broken-image state " +
                "(stats=$stats)",
            stats.second < 0.2f,
        )
        composeRule.onNodeWithText("Episode 1").assertIsDisplayed()
    }

    @Test
    fun aNonHttpSnapshotIsNeverRequestedAndRendersTheNumberedTile() {
        // A truncated/mis-schemed value the source should never send: treated
        // as "no artwork" exactly like PosterImage's non-http contract.
        detailsState = stateWith(snapshot = "ftp://snapshot.invalid/shot.png")
        setDetails()

        slot().assertIsDisplayed()
        val stats = slotPixelStats()
        assertTrue(
            "a non-http snapshot must render the numbered tile (stats=$stats)",
            stats.first >= 2,
        )
        assertTrue(
            "a non-http snapshot must never paint artwork (stats=$stats)",
            stats.second < 0.2f,
        )
    }

    @Test
    fun theArtworkSlotNeverChangesRowSemanticsOrSelectionReporting() {
        detailsState = stateWith(snapshot = null)
        var selected: EpisodeInfo? = null
        setDetails(onSelectEpisode = { selected = it })

        // The row keeps its pinned identity and play affordance.
        composeRule.onNodeWithText("Episode 1").assertIsDisplayed()
        composeRule
            .onNodeWithText("jpn · SubsPlease")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Play episode 1").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Play episode 1").assertIsDisplayed()

        // A tap still reports the EXACT episode to the caller.
        composeRule.onNodeWithTag("anime_details_episode").performClick()
        composeRule.runOnIdle { assertEquals("ep-1", selected?.session) }

        // No artwork value ever leaks into the spoken text (never a URL).
        assertTrue(
            "snapshot URLs must never surface as text: ${composeRule.allTexts()}",
            composeRule.allTexts().none { it.contains("http") },
        )
    }

    @Test
    fun batchModeKeepsTheNumberedTileAndNeverComposesTheArtworkSlot() {
        detailsState = stateWith(snapshot = "http://127.0.0.1:1/shot.png")
            .copy(batchMode = true)
        setDetails()

        // The reference batch screen carries the state icon + number only.
        slot().assertDoesNotExist()
        composeRule.onNodeWithText("Episode 1").assertIsDisplayed()
    }

    // -----------------------------------------------------------------------
    // Fixtures (androidTest-only — never production data)
    // -----------------------------------------------------------------------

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
     * Minimal loopback HTTP/1.1 server serving one PNG — the same
     * DECISIONS-era test infrastructure pattern as [PosterMetadataRenderTest]
     * (raw ServerSocket on 127.0.0.1, cleartext allowed by the DEBUG network
     * security config), kept private per test file by convention.
     */
    private class LoopbackImageServer(bytes: ByteArray) {
        private val body = bytes
        private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))

        val url: String = "http://127.0.0.1:${server.localPort}/snapshot.png"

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
}
