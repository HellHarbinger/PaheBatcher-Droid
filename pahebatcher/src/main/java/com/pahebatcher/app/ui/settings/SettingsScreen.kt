package com.pahebatcher.app.ui.settings

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.tooling.preview.Preview
import com.pahebatcher.app.R
import com.pahebatcher.app.data.export.OutputTreeState
import com.pahebatcher.app.domain.model.AppContext
import com.pahebatcher.app.domain.model.ThemeMode
import com.pahebatcher.app.ui.common.IconTile
import com.pahebatcher.app.ui.common.SectionLabel
import com.pahebatcher.app.ui.common.StitchChipButton
import com.pahebatcher.app.ui.common.StitchShape
import com.pahebatcher.app.ui.common.StitchSpacing
import com.pahebatcher.app.ui.common.StitchTopBar
import com.pahebatcher.app.ui.common.TelemetryText
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.preview.previewNotificationPermissionPromptState
import com.pahebatcher.app.ui.preview.previewSettingsDefaultState
import com.pahebatcher.app.ui.preview.previewSettingsPromptState
import com.pahebatcher.app.ui.theme.StitchTonal
import com.pahebatcher.app.ui.theme.telemetry
import kotlin.math.roundToInt

/**
 * Settings — the Stitch OLED grouped-card composition (mockup
 * `stitch_pahebatcher_oled_app_redesign/settings/code.html`): pinned 56dp
 * Stitch top bar, then six `surface-2 / divider / rounded-md` GROUP CARDS
 * (Appearance, Download engine, Storage, Notifications, Background checks,
 * Diagnostics) on pure black, each row carrying a 32dp tinted glyph tile, a
 * `title-sm` + `body-sm` text column and the real control on the right.
 *
 * The controls follow the mockup's own language:
 *  - 3-up SEGMENTED controls for Theme mode / Preferred quality / Auto retry
 *    (`surface-1` well, 48dp cells, selected cell = tinted container + tinted
 *    hairline);
 *  - wrap-picked chip groups where a fixed grid cannot hold the production
 *    labels at §21.5 size (max parallel 1..6, check frequency, resolve ahead);
 *  - −/+ STEPPER pills for the two bounded numeric settings (HLS workers
 *    8..32 step 4, scan cache TTL 0..240 step 15), value rendered in Roboto
 *    Mono tnum;
 *  - switch rows (§21.5: the WHOLE row is the `Role.Switch` target) and
 *    action rows for the state-derived buttons (permission, output location,
 *    Open console).
 *
 * Everything persisted here is unchanged: every row is DataStore-backed with a
 * production consumer (see [SettingsUiState] for the exact consumed-mapping
 * table), no control without a consumer exists (AGENTS §5), and the screen
 * still exposes exactly the same visible strings, `settings_row` inventory
 * (18 with Show Console OFF) and callback signature as before — only the
 * composition changed.
 *
 * Pushed route: the pinned StitchTopBar Up icon mirrors system back (§10.4)
 * and carries its §21.1 content description.
 *
 * @param onOpenConsole shown only when `Show Console` is ON — the Console entry
 *   point (diagnostics, opt-in).
 */
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onQuality: (Int) -> Unit,
    onMaxParallel: (Int) -> Unit,
    onHlsWorkers: (Int) -> Unit,
    onCacheTtl: (Int) -> Unit,
    onKeepTemp: (Boolean) -> Unit,
    onAutoRetry: (Int) -> Unit,
    onResolveAhead: (Int) -> Unit,
    onShowConsole: (Boolean) -> Unit,
    onOpenConsole: () -> Unit,
    // `wifi_only` — persisted toggle whose only
    // consumer is the enqueue-time WorkManager constraint.
    onWifiOnly: (Boolean) -> Unit,
    // `auto_resume` — persisted
    // toggle consumed by DownloadWorker's transport-failure eligibility decision
    // (and the enqueue-time constraint helper at the three build sites).
    onAutoResume: (Boolean) -> Unit,
    // the two episode-terminal notification toggles —
    // consumed at the single post site each (DownloadWorker completion / failure).
    onNotifyCompletion: (Boolean) -> Unit,
    onNotifyFailure: (Boolean) -> Unit,
    // the watchlist detection toggle — consumed
    // at WatchlistCheckWorker's single post site.
    onNotifyWatchlist: (Boolean) -> Unit,
    // the background check frequency — consumed by
    // the Application collector that re-registers the unique periodic work.
    onWatchlistCheckInterval: (Long) -> Unit,
    // the notification permission status row — the real
    // platform state, its refresh points, the one-time request result, and the
    // manual system-settings escape hatch.
    notificationPermissionState: NotificationPermissionUiState,
    onRefreshNotificationPermission: () -> Unit,
    onNotificationPermissionResult: (Boolean) -> Unit,
    onOpenNotificationSystemSettings: () -> Unit,
    // the `Output location` row — the persisted SAF
    // export destination (DECISIONS 92), its refresh points, the picker result,
    // and the revert-to-default action.
    outputLocationState: OutputTreeState,
    onRefreshOutputLocation: () -> Unit,
    onOutputTreePicked: (String) -> Unit,
    onUseDefaultOutputLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // the row's ONE-time POST_NOTIFICATIONS request —
    // the same asked-once latch the Phase 13 first-enqueue prompt consumes, so
    // whichever happens first is the only ask.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> onNotificationPermissionResult(granted) }

    // the SAF folder picker. A cancelled picker
    // returns null → no state change; a real tree is handed to the ViewModel,
    // which takes the persistable grant and persists the key. When the folder
    // is already configured the picker opens AT it (EXTRA_INITIAL_URI via the
    // contract's input), so "Change" starts where the user already is.
    val outputTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) onOutputTreePicked(uri.toString()) }

    // The grant can change while this screen stays composed (a system-settings
    // round trip) — re-project on every resume so the row never lies. The same
    // applies to the output tree: the picker is a round trip too, and a folder
    // can be deleted in the Files app meanwhile.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshNotificationPermission()
                onRefreshOutputLocation()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = modifier.fillMaxSize().testTag("settings_root")) {
        StitchTopBar(title = "Settings", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = StitchSpacing.lg, vertical = StitchSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(StitchSpacing.xl),
        ) {
            // ------------------------------------------------------------------
            // Appearance
            // ------------------------------------------------------------------
            SettingsSection(title = "Appearance") {
                SegmentedRow(
                    title = "Theme",
                    description = null,
                    icon = R.drawable.ic_tile_theme,
                    glyph = Glyph.Primary,
                    accent = Accent.Violet,
                    options = listOf(
                        SegmentOption("System", uiState.themeSettings.themeMode == ThemeMode.SYSTEM),
                        SegmentOption("Dark", uiState.themeSettings.themeMode == ThemeMode.DARK),
                        SegmentOption("Light", uiState.themeSettings.themeMode == ThemeMode.LIGHT),
                    ),
                    onSelect = { index ->
                        onThemeMode(
                            when (index) {
                                0 -> ThemeMode.SYSTEM
                                1 -> ThemeMode.DARK
                                else -> ThemeMode.LIGHT
                            },
                        )
                    },
                )
                GroupDivider()
                SwitchRow(
                    title = "Dynamic color",
                    description = "Replaces the curated palette with your system wallpaper colors.",
                    icon = R.drawable.ic_tile_dynamic_color,
                    glyph = Glyph.Neutral,
                    checked = uiState.themeSettings.dynamicColor,
                    onCheckedChange = onDynamicColor,
                )
            }

            // ------------------------------------------------------------------
            // Download engine
            //
            // Section title deliberately avoids the bottom-bar word "Downloads" —
            // NavigationTest taps the bottom-nav "Downloads" while this screen is
            // pushed, and a second identical text node would make that ambiguous.
            // ------------------------------------------------------------------
            SettingsSection(title = "Download engine") {
                SegmentedRow(
                    title = "Quality",
                    description = "Resolution requested when an episode's stream is resolved.",
                    icon = R.drawable.ic_tile_quality,
                    glyph = Glyph.Tertiary,
                    accent = Accent.Blue,
                    telemetryLabels = true,
                    options = listOf(
                        SegmentOption("360p", uiState.quality == 360),
                        SegmentOption("720p", uiState.quality == 720),
                        SegmentOption("1080p", uiState.quality == 1080),
                    ),
                    onSelect = { index -> onQuality(listOf(360, 720, 1080)[index]) },
                )
                GroupDivider()

                // Quality is the LAST download-engine row that selects a source
                // attribute globally. Audio deliberately has NO row here: audio is
                // chosen per episode from that episode's own variants (SPEC §22
                // "Audio selection (per episode)" / §23), so the former
                // `Preferred audio` row and its `audio_lang` key are gone.

                // The mockup shows this row as a −/+ stepper. The published
                // range (1..6) is exposed as six directly selectable chips
                // instead: every value stays one 48dp tap away (§21.5) and the
                // existing exact-option contract (all six labels visible) holds.
                ChipsRow(
                    title = "Max parallel downloads",
                    description = "How many episodes download at the same time.",
                    icon = R.drawable.ic_tile_parallel,
                    glyph = Glyph.Neutral,
                    accent = Accent.Violet,
                    options = (AppContext.MIN_PARALLEL..AppContext.MAX_PARALLEL).map { value ->
                        SegmentOption(value.toString(), uiState.maxParallel == value)
                    },
                    onSelect = { index ->
                        onMaxParallel(AppContext.MIN_PARALLEL + index)
                    },
                )
                GroupDivider()

                StepperRow(
                    title = "HLS workers",
                    description = "Concurrent segment downloads per episode.",
                    icon = R.drawable.ic_tile_workers,
                    glyph = Glyph.Neutral,
                    value = uiState.hlsWorkers.toFloat(),
                    format = { value -> "$value segments at once" },
                    range = AppContext.MIN_HLS_WORKERS..AppContext.MAX_HLS_WORKERS,
                    step = 4,
                    decreaseLabel = "Decrease HLS workers",
                    increaseLabel = "Increase HLS workers",
                    onValue = onHlsWorkers,
                )
                GroupDivider()

                StepperRow(
                    title = "Scan cache TTL",
                    description = "Cached episode lists expire after this many minutes. 0 disables the cache.",
                    icon = R.drawable.ic_tile_cache_ttl,
                    glyph = Glyph.Neutral,
                    value = uiState.cacheTtlMinutes.toFloat(),
                    format = { value -> "$value min" },
                    range = 0..240,
                    step = 15,
                    decreaseLabel = "Decrease cache TTL",
                    increaseLabel = "Increase cache TTL",
                    onValue = onCacheTtl,
                )
                GroupDivider()

                SegmentedRow(
                    title = "Auto retry",
                    description = "Extra attempts for an episode that fails.",
                    icon = R.drawable.ic_tile_auto_retry,
                    glyph = Glyph.Neutral,
                    accent = Accent.Violet,
                    options = listOf(
                        SegmentOption("None", uiState.autoRetry == 0),
                        SegmentOption("Once", uiState.autoRetry == 1),
                        SegmentOption("Twice", uiState.autoRetry == 2),
                    ),
                    onSelect = { index -> onAutoRetry(index) },
                )
                GroupDivider()

                // Wi-Fi-only downloads — consumed ONLY
                // at enqueue time (`NetworkType.UNMETERED` at the three WorkRequest
                // build sites); queued work keeps the constraints it was built with,
                // so flipping this never cancels or rewrites an existing download.
                SwitchRow(
                    title = "Wi-Fi-only downloads",
                    description = "Only start downloads on unmetered (Wi-Fi) networks. " +
                        "Downloads already waiting keep their current behavior.",
                    icon = R.drawable.ic_tile_wifi,
                    glyph = Glyph.Primary,
                    checked = uiState.wifiOnly,
                    onCheckedChange = onWifiOnly,
                )
                GroupDivider()

                // Auto-resume — consumed by `DownloadWorker.shouldAutoResume`,
                // which parks a TRANSPORT-class failure back to QUEUED and returns
                // `Result.retry()` (bounded, exponential backoff) instead of
                // failing terminally. Every other failure class still fails
                // immediately (AGENTS §5: the row only exists because it changes
                // real behavior).
                SwitchRow(
                    title = "Auto-resume downloads",
                    description = "Retries failed downloads automatically when connectivity " +
                        "returns; bounded attempts.",
                    icon = R.drawable.ic_tile_auto_resume,
                    glyph = Glyph.Neutral,
                    checked = uiState.autoResume,
                    onCheckedChange = onAutoResume,
                )
                GroupDivider()

                // Keep temp — consumed by EpisodeDownloader after muxing.
                SwitchRow(
                    title = "Keep temp files",
                    description = "Keep downloaded segments after muxing instead of deleting them.",
                    icon = R.drawable.ic_tile_keep_temp,
                    glyph = Glyph.Neutral,
                    checked = uiState.keepTemp,
                    onCheckedChange = onKeepTemp,
                )
                GroupDivider()

                // Phase 12C row: `resolve_ahead`, the batch staging bound. The
                // mockup has no counterpart (app-only capability), so it keeps the
                // production labels and renders as a selected-option list under the
                // same group card. Values are the practical depths; 999 is Python's
                // default (effectively unbounded), so the shipped default never
                // throttles a batch.
                OptionsRow(
                    title = "Resolve ahead",
                    description = "How many resolved episodes may wait ahead of the running " +
                        "downloads during a batch.",
                    icon = R.drawable.ic_tile_resolve,
                    glyph = Glyph.Neutral,
                    options = listOf(
                        SegmentOption("0 — resolve only when a download starts", uiState.resolveAhead == 0),
                        SegmentOption("1 episode", uiState.resolveAhead == 1),
                        SegmentOption("2 episodes", uiState.resolveAhead == 2),
                        SegmentOption("4 episodes", uiState.resolveAhead == 4),
                        SegmentOption("8 episodes", uiState.resolveAhead == 8),
                        SegmentOption("Unlimited (999, default)", uiState.resolveAhead == 999),
                    ),
                    onSelect = { index ->
                        onResolveAhead(listOf(0, 1, 2, 4, 8, 999)[index])
                    },
                )
            }

            // ------------------------------------------------------------------
            // Storage — SAF export destination. The consumer is
            // OutputTreeRepository; no decorative row exists (AGENTS §5).
            // ------------------------------------------------------------------
            SettingsSection(title = "Storage") {
                ActionsRow(
                    title = "Output location",
                    description = outputLocationDescription(outputLocationState),
                    icon = R.drawable.ic_tile_output,
                    glyph = Glyph.Neutral,
                ) {
                    when (outputLocationState) {
                        OutputTreeState.NotConfigured ->
                            StitchChipButton(
                                text = "Choose",
                                onClick = {
                                    outputTreeLauncher.launch(null)
                                },
                            )

                        is OutputTreeState.Valid -> {
                            StitchChipButton(
                                text = "Change",
                                onClick = {
                                    outputTreeLauncher.launch(Uri.parse(outputLocationState.treeUri))
                                },
                            )
                            StitchChipButton(text = "Default", onClick = onUseDefaultOutputLocation)
                        }

                        is OutputTreeState.Unusable ->
                            StitchChipButton(
                                text = "Choose",
                                onClick = {
                                    outputTreeLauncher.launch(null)
                                },
                            )
                    }
                }
            }

            // ------------------------------------------------------------------
            // Notifications — the real platform permission state with its
            // ONE-time request ("Allow", same asked-once latch as the
            // first-enqueue prompt) or the manual "Open settings" escape hatch.
            // The consumer is NotificationPermissionRepository (AGENTS §5).
            // ------------------------------------------------------------------
            SettingsSection(title = "Notifications") {
                ActionsRow(
                    title = "Notifications",
                    description = notificationPermissionStatus(notificationPermissionState),
                    icon = R.drawable.ic_tile_permission,
                    glyph = Glyph.Success,
                ) {
                    val canRequest = !notificationPermissionState.granted &&
                        notificationPermissionState.runtimeRequestApplies &&
                        !notificationPermissionState.askedOnce
                    when {
                        canRequest -> StitchChipButton(
                            text = "Allow",
                            onClick = {
                                notificationPermissionLauncher
                                    .launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                        )

                        !notificationPermissionState.granted -> StitchChipButton(
                            text = "Open settings",
                            onClick = onOpenNotificationSystemSettings,
                        )
                        // granted → the status text says everything; no dead control.
                    }
                }
                GroupDivider()
                // which notifications are posted at all. All three are read fresh
                // at their post site, so a flip applies to the NEXT notification of
                // that type and never touches one already shown. None of them can
                // gate `download_progress` — that is the foreground-service
                // notification of running work (§R7).
                SwitchRow(
                    title = "Completion notifications",
                    description = "Notify when an episode finishes downloading.",
                    icon = R.drawable.ic_tile_completion,
                    glyph = Glyph.Neutral,
                    checked = uiState.notifyCompletion,
                    onCheckedChange = onNotifyCompletion,
                )
                GroupDivider()
                SwitchRow(
                    title = "Failure notifications",
                    description = "Notify when an episode fails after all retries.",
                    icon = R.drawable.ic_tile_failure,
                    glyph = Glyph.Neutral,
                    checked = uiState.notifyFailure,
                    onCheckedChange = onNotifyFailure,
                )
                GroupDivider()
                // §12.2: reports DETECTION of new episodes; a foreground
                // `checkNow()` never posts at all, so this row only shapes
                // background checks.
                SwitchRow(
                    title = "New watchlist episodes",
                    description = "Notify when a background check finds new episodes.",
                    icon = R.drawable.ic_tile_watchlist_notify,
                    glyph = Glyph.Secondary,
                    checked = uiState.notifyWatchlist,
                    onCheckedChange = onNotifyWatchlist,
                )
            }

            // ------------------------------------------------------------------
            // Background checks — how often the background check re-registers.
            // Deliberately its own section — this is a schedule, not a
            // notification choice — and deliberately bounded to values >=
            // WorkManager's 15-minute periodic minimum (SPEC §19).
            // ------------------------------------------------------------------
            SettingsSection(title = "Background checks") {
                ChipsRow(
                    title = "Check frequency",
                    description = "How often the background watchlist check runs.",
                    icon = R.drawable.ic_tile_schedule,
                    glyph = Glyph.Secondary,
                    accent = Accent.Lime,
                    options = listOf(
                        SegmentOption("15 minutes (default)", uiState.watchlistCheckIntervalMinutes == 15L),
                        SegmentOption("30 minutes", uiState.watchlistCheckIntervalMinutes == 30L),
                        SegmentOption("1 hour", uiState.watchlistCheckIntervalMinutes == 60L),
                        SegmentOption("4 hours", uiState.watchlistCheckIntervalMinutes == 240L),
                        SegmentOption("12 hours", uiState.watchlistCheckIntervalMinutes == 720L),
                    ),
                    onSelect = { index ->
                        onWatchlistCheckInterval(listOf(15L, 30L, 60L, 240L, 720L)[index])
                    },
                )
            }

            // ------------------------------------------------------------------
            // Diagnostics
            // ------------------------------------------------------------------
            SettingsSection(title = "Diagnostics") {
                // show console — gates the Console entry (default OFF) AND whether
                // log lines are retained at all (DECISIONS 86).
                SwitchRow(
                    title = "Show Console",
                    description = "Adds an in-app log console. Logs are kept only while this is on.",
                    icon = R.drawable.ic_tile_console,
                    glyph = Glyph.Neutral,
                    checked = uiState.showConsole,
                    onCheckedChange = onShowConsole,
                )

                // only rendered when the user opted in — never a dead row.
                if (uiState.showConsole) {
                    GroupDivider()
                    ClickRow(
                        title = "Open console",
                        description = "View the in-app diagnostic log (cleared when the app restarts).",
                        icon = R.drawable.ic_tile_open_console,
                        glyph = Glyph.Tertiary,
                        onClick = onOpenConsole,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Composition primitives (Stitch OLED mockup)
// ---------------------------------------------------------------------------

/** One selectable option of a segmented control / chip group / option list. */
private data class SegmentOption(val label: String, val selected: Boolean)

/** Mockup glyph-tile tints (`bg-*-10 text-*-80`, or the neutral `surface-3`). */
private enum class Glyph { Neutral, Primary, Tertiary, Success, Secondary }

/** Mockup selection accents (selected cell/container + hairline). */
private enum class Accent { Violet, Blue, Lime }

@Composable
private fun glyphColors(glyph: Glyph): Pair<Color, Color> = when (glyph) {
    Glyph.Neutral ->
        MaterialTheme.colorScheme.surfaceContainerHigh to
            MaterialTheme.colorScheme.onSurfaceVariant

    Glyph.Primary -> StitchTonal.Primary10 to StitchTonal.Primary80
    Glyph.Tertiary -> StitchTonal.Tertiary10 to StitchTonal.Tertiary80
    Glyph.Success -> StitchTonal.Success10 to StitchTonal.Success80
    Glyph.Secondary -> StitchTonal.Secondary10 to StitchTonal.Secondary80
}

/** Mockup `bg-primary-20 text-primary-90 border-primary-40` family. */
private data class SelectionColors(val container: Color, val content: Color, val border: Color)

@Composable
private fun accentColors(accent: Accent): SelectionColors = when (accent) {
    Accent.Violet ->
        SelectionColors(StitchTonal.Primary20, StitchTonal.Primary90, StitchTonal.Primary40)

    Accent.Blue ->
        SelectionColors(StitchTonal.Tertiary10, StitchTonal.Tertiary80, StitchTonal.Tertiary40)

    Accent.Lime ->
        SelectionColors(StitchTonal.Secondary10, StitchTonal.Secondary80, StitchTonal.Secondary40)
}

/**
 * Section: `label-md uppercase tracking-wider text-primary-80` heading over a
 * `bg-surface-2 border border-divider rounded-md` group card holding the rows
 * (the mockup's `settings-group`).
 */
@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel(
            text = title,
            color = StitchTonal.Primary80,
            modifier = Modifier.padding(start = StitchSpacing.xs),
        )
        Spacer(Modifier.height(StitchSpacing.sm))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StitchShape.md)
                .background(MaterialTheme.colorScheme.surfaceContainer, StitchShape.md)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = StitchShape.md,
                ),
            content = content,
        )
    }
}

/** `divide-y divide-divider` hairline between two rows of one group card. */
@Composable
private fun GroupDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

/** 32dp `rounded-sm` glyph tile + `title-sm` / `body-sm` text column. */
@Composable
private fun RowHeader(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    modifier: Modifier = Modifier,
) {
    val (container, tint) = glyphColors(glyph)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(containerColor = container, shape = StitchShape.sm) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Row shell: the `settings_row` tag plus the optional whole-row interaction.
 * Switch rows are `Role.Switch` (§21.5: the entire row is the target, floored
 * at 48dp by its content); action rows are `Role.Button`.
 */
private fun Modifier.settingsRow(
    selected: Boolean? = null,
    role: Role? = null,
    onClick: (() -> Unit)? = null,
): Modifier = when {
    onClick != null && selected != null ->
        this.then(
            Modifier
                .fillMaxWidth()
                .testTag("settings_row")
                .defaultMinSize(minHeight = 48.dp)
                .selectable(selected = selected, role = role, onClick = onClick),
        )

    onClick != null ->
        this.then(
            Modifier
                .fillMaxWidth()
                .testTag("settings_row")
                .defaultMinSize(minHeight = 48.dp)
                .selectable(selected = false, role = role ?: Role.Button, onClick = onClick),
        )

    else ->
        this.then(
            Modifier
                .fillMaxWidth()
                .testTag("settings_row"),
        )
}

/** Switch row — icon tile, text column, M3 Switch; whole row toggles. */
@Composable
private fun SwitchRow(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .settingsRow(
                selected = checked,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
    ) {
        RowHeader(
            title = title,
            description = description,
            icon = icon,
            glyph = glyph,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Segmented control row — icon tile + text column, then the mockup's 3-up
 * `bg-surface-1 p-1 border-divider` well of 48dp cells (`rounded-xs`, selected
 * cell painted with the row's accent). Cells are `Role.RadioButton` targets
 * and therefore measured at ≥48dp by the touch-target contract.
 */
@Composable
private fun SegmentedRow(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    accent: Accent,
    options: List<SegmentOption>,
    onSelect: (Int) -> Unit,
    telemetryLabels: Boolean = false,
) {
    val selection = accentColors(accent)
    Column(
        modifier = Modifier
            .settingsRow()
            .selectableGroup()
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
    ) {
        RowHeader(title = title, description = description, icon = icon, glyph = glyph)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StitchShape.sm)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, StitchShape.sm)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, StitchShape.sm)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEachIndexed { index, option ->
                val selected = option.selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(StitchShape.xs)
                        .background(
                            if (selected) selection.container else Color.Transparent,
                            StitchShape.xs,
                        )
                        .then(
                            if (selected) {
                                Modifier.border(1.dp, selection.border, StitchShape.xs)
                            } else {
                                Modifier
                            },
                        )
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = if (telemetryLabels) {
                            MaterialTheme.telemetry.small
                        } else {
                            MaterialTheme.typography.labelMedium
                        },
                        color = if (selected) selection.content else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Chip-group row — icon tile + text column, then a wrapping run of 48dp pill
 * targets. Used where a fixed grid cannot hold the production labels at §21.5
 * size (max parallel 1..6, the five check-frequency labels).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipsRow(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    accent: Accent,
    options: List<SegmentOption>,
    onSelect: (Int) -> Unit,
) {
    val selection = accentColors(accent)
    Column(
        modifier = Modifier
            .settingsRow()
            .selectableGroup()
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
    ) {
        RowHeader(title = title, description = description, icon = icon, glyph = glyph)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEachIndexed { index, option ->
                StitchChipButton(
                    text = option.label,
                    onClick = { onSelect(index) },
                    selected = option.selected,
                    selectedContainer = selection.container,
                    selectedBorder = selection.border,
                    selectedContent = selection.content,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/**
 * Option-list row — icon tile + text column, then full-width 48dp selectable
 * option rows with a leading selection dot. Used for `Resolve ahead`, whose
 * production labels are longer than any fixed grid cell can hold honestly.
 */
@Composable
private fun OptionsRow(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    options: List<SegmentOption>,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .settingsRow()
            .selectableGroup()
            .padding(vertical = StitchSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
    ) {
        RowHeader(
            title = title,
            description = description,
            icon = icon,
            glyph = glyph,
            modifier = Modifier.padding(horizontal = StitchSpacing.md),
        )
        options.forEachIndexed { index, option ->
            val selected = option.selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = StitchSpacing.xxl)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) },
                    )
                    .padding(vertical = StitchSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(StitchShape.full)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            StitchShape.full,
                        )
                        .then(
                            if (selected) {
                                Modifier
                            } else {
                                Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    StitchShape.full,
                                )
                            },
                        ),
                )
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Stepper row — icon tile + text column with the live value in Roboto Mono
 * (`tnum`), then the mockup's −/+ pill (two 48dp IconButtons, aria-labelled
 * exactly as the mockup names them, disabled at the published bounds).
 *
 * One press = ONE write: the press moves the LOCAL [SliderGesture] and commits
 * it immediately, so the DECISIONS 98.3 "never one write per tick" contract
 * survives the slider → stepper change.
 */
@Composable
private fun StepperRow(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    value: Float,
    format: (Int) -> String,
    range: ClosedRange<Int>,
    step: Int,
    decreaseLabel: String,
    increaseLabel: String,
    onValue: (Int) -> Unit,
) {
    val gesture = remember(value) { SliderGesture(value) { onValue(it.roundToInt()) } }
    fun stepBy(delta: Int) {
        val next = (gesture.value + delta * step.toFloat()).roundToInt()
            .coerceIn(range.start, range.endInclusive)
        gesture.drag(next.toFloat())
        gesture.release()
    }
    Column(
        modifier = Modifier
            .settingsRow()
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
    ) {
        RowHeader(title = title, description = description, icon = icon, glyph = glyph)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TelemetryText(
                text = format(gesture.value.roundToInt()),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.telemetry.medium,
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier
                    .clip(StitchShape.sm)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, StitchShape.sm)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, StitchShape.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { stepBy(-1) },
                    enabled = gesture.value.roundToInt() > range.start,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_step_remove),
                        contentDescription = decreaseLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { stepBy(1) },
                    enabled = gesture.value.roundToInt() < range.endInclusive,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_step_add),
                        contentDescription = increaseLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Action row — icon tile, text column and state-derived buttons on the right
 * (permission request / system settings, output-location pickers). The row
 * itself is not a dead click target: only the real actions are.
 */
@Composable
private fun ActionsRow(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .settingsRow()
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
    ) {
        RowHeader(
            title = title,
            description = description,
            icon = icon,
            glyph = glyph,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** Navigation row — icon tile, text column, trailing chevron (mockup `<a>` row). */
@Composable
private fun ClickRow(
    title: String,
    description: String?,
    @DrawableRes icon: Int,
    glyph: Glyph,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .settingsRow(role = Role.Button, onClick = onClick)
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
    ) {
        RowHeader(
            title = title,
            description = description,
            icon = icon,
            glyph = glyph,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

// ---------------------------------------------------------------------------
// Notification permission projection (real platform state, URL-free copy)
// ---------------------------------------------------------------------------

/**
 * The notification permission status line — display is derived from the same
 * three reported facts the action buttons use, so the UI never invents a state
 * the repository did not report:
 *
 * - granted → honest "Allowed" status, no action (nothing decorative);
 * - not granted + the runtime prompt still available and never asked → "Allow"
 *   launches the one-time system prompt;
 * - otherwise (denied after asking, or API ≤ 32 with the permission revoked) →
 *   "Open settings" hands the user to the system notification settings.
 */
@Composable
internal fun notificationPermissionStatus(state: NotificationPermissionUiState): String {
    val canRequest = !state.granted && state.runtimeRequestApplies && !state.askedOnce
    return when {
        state.granted -> "Allowed — download progress can be shown."
        canRequest -> "Not allowed yet — progress notifications are hidden."
        else -> "Blocked — progress notifications are hidden. Allow them in system settings."
    }
}

// ---------------------------------------------------------------------------
// Output location projection (pure derivation, JVM-tested)
// ---------------------------------------------------------------------------

/**
 * The `Output location` row description —
 * pure derivation over the reported [state] so the EXACT texts (including the
 * 104.4 rename-less clause) are JVM-testable instead of only reachable through
 * a composed screen.
 *
 * The rename-less clause is Decision 104.4's mandated wording "this folder
 * can't be used — exports go to …", sentence-cased to stand alone as the row's
 * description. The destination is spelled `Movies/<anime title>` — the
 * per-anime directory structure exports really use (Gate A: Python output
 * parity via OutputPathNames/MediaStoreExporter).
 * Every other state stays byte-identical to the original inline mapping.
 */
internal fun outputLocationDescription(state: OutputTreeState): String =
    when (state) {
        OutputTreeState.NotConfigured ->
            "Not set — exports go to Movies/<anime title> (system default)."
        is OutputTreeState.Valid ->
            if (state.renameOk) {
                "Exports go to: ${outputTreeLabel(state.treeUri)}"
            } else {
                "This folder can't be used — exports go to Movies/<anime title>."
            }
        is OutputTreeState.Unusable ->
            "Problem: ${state.reason} — exports go to Movies/<anime title> " +
                "until you choose the folder again."
    }

// ---------------------------------------------------------------------------
// Bounded numeric gesture (DECISIONS 98.3 — JVM-tested)
// ---------------------------------------------------------------------------

/**
 * The stepper commit point as a plain unit (AGENTS §8): a press updates ONLY
 * this local gesture state — never DataStore — and [release] hands the final
 * value to the ViewModel exactly once, so one press is ONE DataStore write
 * (never one write per tick). The composable holds the instance in `remember`,
 * which is the "value held in local UI state until release" the decision
 * requires; the committed ViewModel value re-seeds it through [remember] once
 * it lands.
 */
internal class SliderGesture(
    initial: Float,
    private val persist: (Float) -> Unit,
) {

    /** Compose snapshot state — each press recomposes the value locally. */
    private val state = mutableStateOf(initial)

    /** Current (pressed) value — the row's telemetry readout reads straight from here. */
    val value: Float
        get() = state.value

    /** A press step — LOCAL only; nothing is written to DataStore here. */
    fun drag(newValue: Float) {
        state.value = newValue
    }

    /** Release: the single commit point — one write per gesture (98.3). */
    fun release() {
        persist(state.value)
    }
}

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// Deterministic fixtures live in ui/preview/PreviewData.kt; these functions
// are never called by the app. Open this file in Android Studio to render the
// fresh-install defaults and the notification-prompt state side by side.
// ---------------------------------------------------------------------------

@Preview(
    name = "Settings - defaults",
    showBackground = true,
    widthDp = 411,
    heightDp = 1600,
)
@Composable
internal fun SettingsDefaultsPreview() {
    PreviewScaffold {
        SettingsScreen(
            uiState = previewSettingsDefaultState(),
            onBack = {},
            onThemeMode = {},
            onDynamicColor = {},
            onQuality = {},
            onMaxParallel = {},
            onHlsWorkers = {},
            onCacheTtl = {},
            onKeepTemp = {},
            onAutoRetry = {},
            onResolveAhead = {},
            onShowConsole = {},
            onOpenConsole = {},
            onWifiOnly = {},
            onAutoResume = {},
            onNotifyCompletion = {},
            onNotifyFailure = {},
            onNotifyWatchlist = {},
            onWatchlistCheckInterval = {},
            notificationPermissionState = NotificationPermissionUiState(),
            onRefreshNotificationPermission = {},
            onNotificationPermissionResult = {},
            onOpenNotificationSystemSettings = {},
            outputLocationState = OutputTreeState.NotConfigured,
            onRefreshOutputLocation = {},
            onOutputTreePicked = {},
            onUseDefaultOutputLocation = {},
        )
    }
}

@Preview(
    name = "Settings - permission prompt",
    showBackground = true,
    widthDp = 411,
    heightDp = 1600,
)
@Composable
internal fun SettingsPermissionPromptPreview() {
    PreviewScaffold {
        SettingsScreen(
            uiState = previewSettingsPromptState(),
            onBack = {},
            onThemeMode = {},
            onDynamicColor = {},
            onQuality = {},
            onMaxParallel = {},
            onHlsWorkers = {},
            onCacheTtl = {},
            onKeepTemp = {},
            onAutoRetry = {},
            onResolveAhead = {},
            onShowConsole = {},
            onOpenConsole = {},
            onWifiOnly = {},
            onAutoResume = {},
            onNotifyCompletion = {},
            onNotifyFailure = {},
            onNotifyWatchlist = {},
            onWatchlistCheckInterval = {},
            notificationPermissionState = previewNotificationPermissionPromptState(),
            onRefreshNotificationPermission = {},
            onNotificationPermissionResult = {},
            onOpenNotificationSystemSettings = {},
            outputLocationState = OutputTreeState.NotConfigured,
            onRefreshOutputLocation = {},
            onOutputTreePicked = {},
            onUseDefaultOutputLocation = {},
        )
    }
}
