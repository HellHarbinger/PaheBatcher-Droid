package com.pahebatcher.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Tracks
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.text.CueGroup
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.material3.PlayerDefaults
import androidx.media3.ui.compose.material3.R as Media3R
import androidx.media3.ui.compose.material3.buttons.NextButton
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.buttons.PreviousButton
import androidx.compose.ui.tooling.preview.Preview
import com.pahebatcher.app.R
import com.pahebatcher.app.ui.common.StitchCard
import com.pahebatcher.app.ui.common.StitchChipButton
import com.pahebatcher.app.ui.common.StitchShape
import com.pahebatcher.app.ui.common.StitchSpacing
import com.pahebatcher.app.ui.common.StitchTopBar
import com.pahebatcher.app.ui.navigation.PlayerMode
import com.pahebatcher.app.ui.preview.PreviewPlayerLifecycle
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.preview.previewPlayerLoadErrorState
import com.pahebatcher.app.ui.preview.previewPlayerLoadingState
import com.pahebatcher.app.ui.theme.SpaceGrotesk
import com.pahebatcher.app.ui.theme.StitchTonal
import com.pahebatcher.app.ui.theme.telemetry
import java.util.Locale

/**
 * Phase 11 §23/§24 player route content — Stitch `video_player` mockup port.
 *
 * Layout (visual authority: `stitch_pahebatcher_oled_app_redesign/video_player`):
 *
 * - Fixed 56dp header ([StitchTopBar]): Back, episode title (title-sm on the
 *   display face) + real telemetry badge (`Downloaded · JPN · 1080P` — only the
 *   fields the media actually reports, never fabricated), subtitle control on
 *   the right. Header, Back and title are ALWAYS visible (§21/§23).
 * - 16:9 rounded video stage (`rounded-md`, 1dp divider hairline, surface-1
 *   ground) holding the Media3 [ContentFrame] plus the centre transport overlay
 *   over an `oled-background/45` scrim (prev · play/pause · next, gap-xl).
 * - Seek section below the stage: flat `h-1.5` rail (surface-3 + primary fill,
 *   no visible knob — the mockup has none) and the `09:42 / 24:10` telemetry
 *   readout as THREE separate text nodes so the instrumentation time parser
 *   keeps matching each label standalone. The mockup's `Fullscreen` button has
 *   no app capability and is therefore not rendered (AGENTS §5).
 * - Subtitle bottom sheet (mockup screen F4): full-screen `oled-background/70`
 *   scrim + surface-2 sheet with the real track list; the scrim consumes
 *   outside taps, the control toggles, selecting closes (§15 contract).
 *
 * Behavior preserved from the previous implementation:
 *
 * - The VM-owned single ExoPlayer is handed to the Media3 surfaces; no player is
 *   constructed here (§24.1).
 * - [playerLifecycle] wiring implements §24.3/§24.4 (owner-token observer).
 * - SPEC §15 episode navigation: a STREAM entry gets VM-bound neighbour
 *   buttons (the sibling list lives in the ViewModel); DOWNLOAD keeps Media3's
 *   own playlist skip controls byte-for-byte.
 * - UI-008 commit-on-finish slider: the drag holds a local value, the ticker is
 *   suppressed for the slider and the ONE seek lands at `onValueChangeFinished`.
 * - Errors show the real Media3 message plus a real retry — no fake states
 *   (AGENTS §5). Rotation is never locked; video is aspect-fit (§24.4).
 *
 * Differences from the mockup (disclosed in the gap matrix): rounded video
 * corners are achieved with a TextureView surface (SurfaceView punches a
 * window hole that Compose clipping cannot round); the ±10s seek buttons of the
 * stock Media3 controls are dropped (the mockup has none — seeking stays on the
 * rail); the subtitle cue line renders only real [CueGroup] text from the
 * player's own subtitle renderer.
 */
@OptIn(markerClass = [UnstableApi::class, ExperimentalApi::class])
@Composable
fun PlayerScreen(
    uiState: PlayerUiState,
    playerLifecycle: PlayerLifecycle,
    onBack: () -> Unit,
    onRetryLoad: () -> Unit,
    onRetryPlayback: () -> Unit,
    // First optional parameter (Compose `ModifierParameter` lint convention).
    modifier: Modifier = Modifier,
    /** SPEC §15 — STREAM "next episode" (no-op outside the STREAM path). */
    onNext: () -> Unit = {},
    /** SPEC §15 — STREAM "previous episode" (no-op outside the STREAM path). */
    onPrevious: () -> Unit = {},
    /**
     * SPEC §15 "subtitles where available" — index into
     * [PlayerUiState.subtitleOptions], or `-1` for Off.
     */
    onSelectSubtitle: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showControls by rememberSaveable { mutableStateOf(true) }
    // SPEC §15 "subtitles where available" — the subtitle sheet is open state,
    // hoisted here (not inside the control) so the scrim can close it.
    var subtitleMenuOpen by rememberSaveable { mutableStateOf(false) }
    // …and it may only exist while the media really publishes text tracks: a
    // source change that drops them closes the panel too, so it can never
    // linger open and pop back up over the next episode.
    LaunchedEffect(uiState.subtitleOptions.isEmpty()) {
        if (uiState.subtitleOptions.isEmpty()) subtitleMenuOpen = false
    }
    // Latest UI state for the measure-pass placement guard (remeasureOn): its
    // write lands during recomposition on every VM state change (the §23
    // position tick included), which is what makes the guard observable.
    val playerState = rememberUpdatedState(uiState)

    // Real cue rendering (mockup cue line): listen to the VM-owned player's
    // own subtitle renderer from the UI layer — no VM change, no fake text.
    // The listener is added/removed with the player instance and cleared on
    // disposal, so a source swap can never leave stale cues on screen.
    var cueText by remember { mutableStateOf<String?>(null) }
    val cuePlayer = uiState.player
    DisposableEffect(cuePlayer) {
        val cueListener = object : androidx.media3.common.Player.Listener {
            override fun onCues(cueGroup: CueGroup) {
                cueText = cueGroup.cues
                    .joinToString(" ") { it.text?.toString().orEmpty() }
                    .trim()
                    .ifEmpty { null }
            }
        }
        cuePlayer?.addListener(cueListener)
        onDispose {
            cuePlayer?.removeListener(cueListener)
            cueText = null
        }
    }

    // §24.3/§24.4 lifecycle observer — keyed to the nav entry's owner. The
    // owner token is the LifecycleOwner itself: identity survives within an
    // entry and differs across a configuration change, which is exactly what
    // the VM state machine needs to tell rotation from background return.
    DisposableEffect(lifecycleOwner, playerLifecycle) {
        val lifecycle = lifecycleOwner.lifecycle
        val ownerToken: Any = lifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                -> playerLifecycle.onPausedBelowResumed(ownerToken)

                Lifecycle.Event.ON_RESUME -> {
                    // Order-independent: a same-owner resume clears the pending
                    // identity pause (§24.3); a rotation attach resolves its own
                    // pending config-change resume (§24.4).
                    playerLifecycle.onResumed(ownerToken)
                    playerLifecycle.onAttached(ownerToken)
                }

                Lifecycle.Event.ON_DESTROY ->
                    playerLifecycle.onDetached(
                        ownerToken,
                        activity?.isChangingConfigurations == true,
                    )

                else -> Unit
            }
        }
        // addObserver catch-up synchronously replays ON_RESUME when the entry is
        // already RESUMED, so a freshly-composed attach never misses the signal.
        lifecycle.addObserver(observer)
        onDispose {
            playerLifecycle.onDetached(
                ownerToken,
                activity?.isChangingConfigurations == true,
            )
            lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Placement guard: re-request this root's measure+layout on every VM
            // state change so children never stay silently unplaced (dead Back
            // button). Full explanation in [remeasureOn].
            .remeasureOn(playerState)
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                // §23 tap-to-toggle, with one refinement: when the subtitle
                // sheet is open and a tap outside its nodes reaches this
                // handler, close the sheet rather than hiding the controls —
                // one gesture, one job. The sheet's scrim composes above and
                // consumes the outside taps before this root ever sees them.
                if (subtitleMenuOpen) {
                    subtitleMenuOpen = false
                } else {
                    showControls = !showControls
                }
            }
            // §21.7: the video surface exposes the episode title instead of
            // being focusable-dead; the clickable node above makes it
            // TalkBack-activatable (double-tap toggles controls).
            .semantics { contentDescription = uiState.title ?: "Video player" }
            .testTag("player_root"),
    ) {
        Column(Modifier.fillMaxSize()) {
            // ---- Header (mockup: h-14 surface-1 + divider, px-xs) ----
            StitchTopBar(
                title = uiState.title.orEmpty(),
                onBack = onBack,
                titleStyle = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = SpaceGrotesk,
                ),
                subtitle = headerTelemetry(uiState),
                subtitleStyle = MaterialTheme.telemetry.small.copy(
                    color = StitchTonal.Success80,
                ),
                actions = {
                    // Rendered ONLY when the current media really publishes a
                    // text track — no control that pretends to do something
                    // (AGENTS §5); pinned by PlayerSubtitleControlTest.
                    if (uiState.subtitleOptions.isNotEmpty() && uiState.loadError == null) {
                        IconButton(
                            onClick = { subtitleMenuOpen = !subtitleMenuOpen },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("subtitle_control"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_subtitles),
                                contentDescription = "Subtitles",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
            )

            // ---- Main (mockup: flex-1, justify-center, gap-lg, px/py-lg) ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(StitchSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(
                    StitchSpacing.lg,
                    Alignment.CenterVertically,
                ),
            ) {
                // ---- Video stage (mockup: aspect-video rounded-md border) ----
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(StitchShape.md)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = StitchShape.md,
                        ),
                ) {
                    val activePlayer = uiState.player
                    when {
                        uiState.loadError != null -> LoadErrorContent(
                            message = uiState.loadError.orEmpty(),
                            onRetryLoad = onRetryLoad,
                        )

                        // Genuine prepare only (§23): spinner while loading or
                        // before the VM-owned player exists — never a fake
                        // buffering indicator.
                        activePlayer == null || uiState.loading -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }

                        else -> {
                            // Video: aspect-fit letterbox inside the 16:9 stage
                            // (§24.4). TextureView keeps the mockup's 12dp
                            // rounded corners — a SurfaceView window hole
                            // cannot be clipped round (disclosed).
                            ContentFrame(
                                player = activePlayer,
                                modifier = Modifier.fillMaxSize(),
                                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                                contentScale = ContentScale.Fit,
                                keepContentOnReset = false,
                            )

                            // Transport overlay: scrim + prev · play/pause ·
                            // next (mockup gap-xl, pb-4). DOWNLOAD's skip
                            // buttons come from Media3's own playlist state;
                            // STREAM's are bound to the ViewModel's sibling
                            // bounds (§24.2) because a stream entry has a
                            // single-item playlist.
                            PlayerDefaults.CenterControls(
                                player = activePlayer,
                                visible = showControls,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(
                                    20.dp,
                                    Alignment.CenterHorizontally,
                                ),
                                backSecondary = {
                                    if (uiState.mode == PlayerMode.STREAM) {
                                        EpisodeSkipButton(
                                            contentDescription =
                                                stringResource(Media3R.string.previous_button),
                                            painter = painterResource(
                                                Media3R.drawable.media3_icon_previous,
                                            ),
                                            enabled = uiState.siblingIndex > 0,
                                            onClick = onPrevious,
                                        )
                                    } else {
                                        PreviousButton(
                                            player = activePlayer,
                                            modifier = Modifier.skipButton(),
                                            iconSize = 24.dp,
                                            colors = skipButtonColors(),
                                        )
                                    }
                                },
                                // The mockup has no ±10s seek buttons; seeking
                                // lives on the rail below the stage.
                                back = {},
                                central = {
                                    PlayPauseButton(
                                        player = activePlayer,
                                        modifier = Modifier.playPauseButton(),
                                        iconSize = 30.dp,
                                        colors = playPauseButtonColors(),
                                    )
                                },
                                forward = {},
                                forwardSecondary = {
                                    if (uiState.mode == PlayerMode.STREAM) {
                                        EpisodeSkipButton(
                                            contentDescription =
                                                stringResource(Media3R.string.next_button),
                                            painter = painterResource(
                                                Media3R.drawable.media3_icon_next,
                                            ),
                                            enabled = uiState.siblingIndex in
                                                0 until uiState.siblingEpisodeIds.size - 1,
                                            onClick = onNext,
                                        )
                                    } else {
                                        NextButton(
                                            player = activePlayer,
                                            modifier = Modifier.skipButton(),
                                            iconSize = 24.dp,
                                            colors = skipButtonColors(),
                                        )
                                    }
                                },
                            )

                            // Cue line (mockup: bottom-2, bg-oled/65 pill) —
                            // real cue text only; no sample captions (AGENTS §5).
                            cueText?.let { cue ->
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 8.dp)
                                        .background(
                                            Color.Black.copy(alpha = 0.65f),
                                            StitchShape.xs,
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = cue,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }

                            // Real error message + real retry (never hidden
                            // behind the transport overlay).
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    PlayerDefaults.ErrorOverlay(activePlayer)
                                    if (uiState.playerError) {
                                        TextButton(onClick = onRetryPlayback) {
                                            Text("Retry")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- Seek section (mockup: gap-xs; rail h-1.5) ----
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
                ) {
                    val durationMs = uiState.durationMs
                    val tickerFraction = if (durationMs > 0L) {
                        (uiState.positionMs.toFloat() / durationMs.toFloat())
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    // UI-008 (fixed 2026-10-20) — drag/hold contract per
                    // DECISION 98's commit-on-finish slider posture: while a
                    // drag gesture is active the slider displays this LOCALLY
                    // HELD value and the 500 ms ticker is suppressed for the
                    // slider; the player is seeked exactly ONCE per gesture, at
                    // onValueChangeFinished. A pointer-cancelled drag commits
                    // exactly once at the held value (device-pinned); a null
                    // player commits nothing, and the held value clears at
                    // finish or disposal.
                    var dragFraction by remember { mutableStateOf<Float?>(null) }
                    // Our wrapper: the tag sits on this Box so the §21.5 test
                    // measures the control area this slider presents — the Box
                    // wraps Material3 Slider's FULL reported size, including
                    // its internal minimumInteractiveComponentSize() 48dp
                    // padding (the slider's inner semantics node reports
                    // content height only).
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_seek_slider"),
                    ) {
                        val sliderState = rememberSliderState(
                            steps = 0,
                            trackRange = 0f..1f,
                        )
                        sliderState.value = dragFraction ?: tickerFraction
                        Slider(
                            state = sliderState,
                            onValueChange = { requested ->
                                dragFraction = requested
                            },
                            onValueChangeFinished = {
                                dragFraction?.let { committed ->
                                    // Duration is read from the player at
                                    // commit time (never a stale captured
                                    // value); C.TIME_UNSET/0 → no seek.
                                    val commitDurationMs = uiState.player?.duration
                                        ?: 0L
                                    if (commitDurationMs > 0L) {
                                        uiState.player?.seekTo(
                                            (committed * commitDurationMs).toLong(),
                                        )
                                    }
                                }
                                dragFraction = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            // Mockup: no visible knob — the thumb slot renders
                            // nothing, but keeps the interactive strip at 48dp
                            // tall so drag/tap stay well inside §21.5 targets.
                            thumb = { Spacer(Modifier.height(48.dp)) },
                            // Flat rail: surface-3 track with the primary fill
                            // (mockup `h-1.5 rounded-full`), computed from the
                            // slider's own state so drag feedback tracks the
                            // held value.
                            track = { slider ->
                                SeekRail(sliderState = slider)
                            },
                        )
                    }

                    // `09:42 / 24:10` — three separate text nodes on purpose:
                    // parseTimeToSeconds must match each time label ENTIRELY.
                    // The mockup's Fullscreen button has no app capability and
                    // is omitted (AGENTS §5 — disclosed, not faked).
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TelemetryTime(formatPlaybackTime(uiState.positionMs))
                            Text(
                                text = " / ",
                                style = MaterialTheme.telemetry.small,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TelemetryTime(formatPlaybackTime(uiState.durationMs))
                        }
                    }
                }
            }
        }

        // ---- Subtitle bottom sheet (mockup F4) — composed LAST: above the
        // header and the stage, full-screen scrim consuming outside taps. ----
        if (
            subtitleMenuOpen &&
            uiState.subtitleOptions.isNotEmpty() &&
            uiState.loadError == null
        ) {
            SubtitleSheet(
                options = uiState.subtitleOptions,
                selectedIndex = uiState.selectedSubtitleIndex,
                onSelect = { index ->
                    subtitleMenuOpen = false
                    onSelectSubtitle(index)
                },
                onDismiss = { subtitleMenuOpen = false },
            )
        }
    }
}

/**
 * ISO 639 placeholder codes meaning "no language assigned". They are honest
 * media metadata, but as a badge they read as noise (`Downloaded · UND ·
 * 1080P`), so they count as an UNKNOWN field and are omitted instead
 * (AGENTS §10 — never fabricate, never print meaningless telemetry).
 */
private val UnknownLanguageCodes = setOf("UND", "MUL", "ZXX", "QAA", "QTZ")

/**
 * Header telemetry badge (mockup: `Downloaded · JPN · 1080P` in success-80
 * telemetry-sm) — built ONLY from facts the app really knows: the route's
 * mode, and the player's selected audio/video tracks. Unknown fields are
 * omitted rather than guessed (AGENTS §5); the mode label alone is still a
 * truthful badge before any track metadata exists.
 */
private fun headerTelemetry(uiState: PlayerUiState): String {
    val parts = mutableListOf(
        when (uiState.mode) {
            PlayerMode.DOWNLOAD -> "Downloaded"
            PlayerMode.STREAM -> "Streaming"
        },
    )
    val tracks = uiState.player?.currentTracks ?: return parts.joinToString(" · ")
    var audioLanguage: String? = null
    var videoHeight: String? = null
    for (group in tracks.groups) {
        when (group.type) {
            C.TRACK_TYPE_AUDIO -> if (audioLanguage == null) {
                val raw = relevantFormat(group)?.language?.uppercase(Locale.US)
                if (!raw.isNullOrBlank() && raw !in UnknownLanguageCodes) {
                    audioLanguage = runCatching {
                        Locale(raw).getISO3Language().uppercase(Locale.US)
                    }.getOrNull()?.takeIf { it !in UnknownLanguageCodes } ?: raw
                }
            }

            C.TRACK_TYPE_VIDEO -> if (videoHeight == null) {
                val height = relevantFormat(group)?.height ?: C.LENGTH_UNSET
                if (height > 0) videoHeight = "${height}P"
            }
        }
    }
    audioLanguage?.let { parts += it }
    videoHeight?.let { parts += it }
    return parts.joinToString(" · ")
}

/**
 * The group's currently selected track format — or its first declared
 * rendition before a selection exists (the format's language/height are real
 * media metadata either way; nothing is inferred).
 */
private fun relevantFormat(group: Tracks.Group): Format? {
    if (group.length == 0) return null
    for (trackIndex in 0 until group.length) {
        if (group.isTrackSelected(trackIndex)) return group.getTrackFormat(trackIndex)
    }
    return group.getTrackFormat(0)
}

/** One telemetry time label of the seek row (`telemetry-sm`, tabular). */
@Composable
private fun TelemetryTime(text: String) {
    Text(
        text = text,
        style = MaterialTheme.telemetry.small,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The mockup's seek rail: `h-1.5 rounded-full bg-surface-3` with the primary
 * fill sized to the slider's current value (its own [SliderState], so the fill
 * follows the locally held value during a drag).
 */
@Composable
private fun SeekRail(sliderState: SliderState) {
    val range = sliderState.trackRange
    val span = range.endInclusive - range.start
    val fraction = if (span > 0f) {
        ((sliderState.value - range.start) / span).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(StitchShape.full)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

/**
 * SPEC §15 "subtitles where available" — the subtitle bottom sheet (mockup
 * screen F4): full-screen `oled-background/70` scrim over the whole route
 * (header included), surface-2 sheet pinned to the bottom with the real track
 * list.
 *
 * Dismissal is deterministic: the scrim closes on an outside tap, the header
 * control toggles (its second tap lands on the scrim, which closes), the close
 * button dismisses, and choosing an entry closes too — all four paths are
 * pinned by PlayerSubtitleControlTest. The sheet appears/disappears without an
 * enter/exit animation so the pinned `assertDoesNotExist` checks and injected
 * taps can never race a moving target.
 *
 * Entries are rendered even when none is selected (a media whose only track
 * the viewer never chose, or a choice this media does not publish), so the
 * viewer can always act; the check circle is the sole selection marker.
 */
@Composable
private fun SubtitleSheet(
    options: List<SubtitleOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() }
            .semantics { contentDescription = "Dismiss subtitle controls" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier.padding(
                start = StitchSpacing.lg,
                end = StitchSpacing.lg,
                bottom = StitchSpacing.lg,
            ),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                // Mockup: rounded-t-xl (24dp) over rounded-b-md (12dp).
                shape = androidx.compose.foundation.shape.RoundedCornerShape(
                    topStart = 24.dp,
                    topEnd = 24.dp,
                    bottomStart = 12.dp,
                    bottomEnd = 12.dp,
                ),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(StitchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.padding(start = StitchSpacing.xs)) {
                            Text(
                                text = "Subtitles",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = SpaceGrotesk,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                // Honest label: these are the current media's
                                // own embedded text tracks.
                                text = "Embedded track",
                                style = MaterialTheme.typography.labelSmall,
                                color = StitchTonal.Tertiary80,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss subtitle controls",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs)) {
                        options.forEachIndexed { index, option ->
                            SubtitleSheetRow(
                                label = option.label,
                                selected = index == selectedIndex,
                                onClick = { onSelect(index) },
                            )
                        }
                        // Mockup order: tracks first, Off last; the row reads
                        // "Off (Disable subtitles)" (two honest text nodes —
                        // "Off" itself stays exactly "Off" for the pinned
                        // chooser contract).
                        SubtitleSheetRow(
                            label = "Off",
                            hint = "(Disable subtitles)",
                            selected = selectedIndex == -1,
                            onClick = { onSelect(-1) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * One track row of [SubtitleSheet] (mockup: `h-12 px-md rounded-sm`).
 * Selected = primary-20 / primary-50 border / primary-90 + check_circle;
 * unselected = surface-3 / divider / secondary — exactly the mockup pair.
 * TextButton keeps the 48dp minimum interactive size.
 */
@Composable
private fun SubtitleSheetRow(
    label: String,
    hint: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = StitchShape.sm,
        contentPadding = PaddingValues(horizontal = StitchSpacing.md),
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (selected) {
                StitchTonal.Primary20
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (selected) {
                StitchTonal.Primary90
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        ),
        border = BorderStroke(
            1.dp,
            if (selected) {
                StitchTonal.Primary50
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hint != null) {
                    Spacer(Modifier.width(StitchSpacing.xs))
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // The check circle marks the selection ONLY on the selected row
            // (the mockup's hidden placeholder on other rows would add a second
            // `Subtitle selected` node the pinned count assertion forbids).
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Subtitle selected",
                    modifier = Modifier.size(18.dp),
                    tint = StitchTonal.Primary90,
                )
            }
        }
    }
}

/** Mockup skip-button footprint: 48dp circle, surface-2 at 90% over video. */
@Composable
private fun Modifier.skipButton(): Modifier = this
    .size(48.dp)
    .clip(StitchShape.full)
    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f))

/** Skip-button colours: text-primary glyph, dimmed when disabled (M3 default). */
@Composable
private fun skipButtonColors() = IconButtonDefaults.iconButtonColors(
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
)

/** Mockup play/pause footprint: 56dp primary circle, on-primary glyph. */
@Composable
private fun Modifier.playPauseButton(): Modifier = this
    .size(56.dp)
    .clip(StitchShape.full)
    .background(MaterialTheme.colorScheme.primary)

@Composable
private fun playPauseButtonColors() = IconButtonDefaults.iconButtonColors(
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onPrimary,
)

/**
 * SPEC §15 — the centre controls of a STREAM entry: everything except
 * skip-previous/skip-next is Media3's own transport (via
 * [PlayerDefaults.CenterControls]' slots), restyled to the mockup footprint.
 *
 * The two neighbour buttons are ours because they cannot be Media3's: Media3
 * derives a skip button's enabled state from the player's media-item playlist,
 * and a stream entry has exactly ONE media item. Its neighbour lives in the
 * session's episode list and can only be reached by reconstructing and
 * resolving it first — an in-place source swap the ViewModel performs (§24.2:
 * same player, same route, never a stacked one). The icons and the content
 * descriptions are Media3's own resources.
 *
 * A skip button is DISABLED rather than hidden when there is no neighbour —
 * the same presentation Media3 uses for a playlist that ends — so an
 * unreadable episode list can never be mistaken for a control that works
 * (AGENTS §5).
 */
@Composable
private fun EpisodeSkipButton(
    contentDescription: String,
    painter: Painter,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.skipButton(),
        colors = skipButtonColors(),
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Full-screen playlist/seed load failure with a real retry (§23, AGENTS §5). */
@Composable
private fun LoadErrorContent(
    message: String,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(StitchSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Design-system failure card (mockup error pattern): surface-2 card,
        // error-30 hairline, error-80 glyph, honest message, error Retry chip.
        StitchCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            borderColor = StitchTonal.Error30,
            shape = StitchShape.md,
            contentPadding = PaddingValues(StitchSpacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = StitchTonal.Error80,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(StitchSpacing.lg))
            StitchChipButton(
                text = "Retry",
                onClick = onRetryLoad,
                unselectedContainer = StitchTonal.Error10,
                unselectedBorder = StitchTonal.Error30,
                unselectedContent = StitchTonal.Error80,
            )
        }
    }
}

/**
 * Formats a media position/duration exactly like Media3's `Util.getStringForTime`
 * (zero-padded `MM:SS` under an hour, `H:MM:SS` above), so the VM-ticker-driven
 * position readout (§23) is byte-compatible with the duration label — and with
 * the instrumentation time parser.
 */
private fun formatPlaybackTime(positionMs: Long): String {
    val totalSeconds = positionMs.coerceAtLeast(0L) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Requests a fresh measure+layout pass of this root every time [state] changes.
 *
 * Compose can complete a placement pass that leaves this Box's children with
 * `isPlaced == false`. Such children stay composed and keep valid semantics and
 * bounds, but both the draw gate (`InnerNodeCoordinator.performDraw`) and the
 * hit-test gate (`InnerNodeCoordinator.hitTestChild`) skip unplaced nodes, so a
 * tap falls through to this root's controls toggle and the always-visible Back
 * button never receives it — the route then cannot be popped by touch
 * (observed in instrumentation as `poppingThePlayerEntryReleasesItsExoPlayer`
 * intermittently failing while the player itself was healthy).
 *
 * The unplaced child cannot repair itself: Compose drops layout requests from
 * nodes that are not placed (`MeasureAndLayoutDelegate.requestRelayout` —
 * "the node can't affect parent"), so recovery must be requested by this root,
 * which does stay placed. Reading [state] inside the measure block registers
 * the read with Compose's measure-pass snapshot observer, so every change of
 * the VM's player state (the §23 position tick, `POSITION_UI_TICK_MS`, while
 * the player runs) re-requests this root's measure+layout: the measure pass
 * rebuilds the Box's measure result from the real child list, and the following
 * placement pass re-runs `layoutChildren`, whose `onNodePlaced` →
 * `markNodeAndSubtreeAsPlaced` re-places every child. State-driven — no
 * polling, no sleeps, no retries — and the measured size passes through
 * unchanged.
 */
private fun Modifier.remeasureOn(state: State<PlayerUiState>): Modifier =
    this.layout { measurable, constraints ->
        // Deliberate read — this IS the guard (snapshot-observed in this pass);
        // the value itself does not influence the pass-through below.
        state.value.positionMs
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/** Tail-recursively unwraps [ContextWrapper]s to the hosting [Activity], if any. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// Deterministic fixtures live in ui/preview/PreviewData.kt; these functions
// are never called by the app. Both previews are drawn from the branches the
// screen renders WITHOUT a player instance, because layoutlib cannot construct
// an ExoPlayer - opening this file in Android Studio shows the loading stage
// and the full-screen load error.
// ---------------------------------------------------------------------------

@Preview(
    name = "Player - loading",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun PlayerLoadingPreview() {
    PreviewScaffold {
        PlayerScreen(
            uiState = previewPlayerLoadingState(),
            playerLifecycle = PreviewPlayerLifecycle,
            onBack = {},
            onRetryLoad = {},
            onRetryPlayback = {},
        )
    }
}

@Preview(
    name = "Player - load error",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun PlayerLoadErrorPreview() {
    PreviewScaffold {
        PlayerScreen(
            uiState = previewPlayerLoadErrorState(),
            playerLifecycle = PreviewPlayerLifecycle,
            onBack = {},
            onRetryLoad = {},
            onRetryPlayback = {},
        )
    }
}
