package com.pahebatcher.app.ui.downloads

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.pahebatcher.app.domain.util.StringUtils
import com.pahebatcher.app.ui.common.IconCircle
import com.pahebatcher.app.ui.common.StitchButton
import com.pahebatcher.app.ui.common.StitchCard
import com.pahebatcher.app.ui.common.StitchChipButton
import com.pahebatcher.app.ui.common.StitchIcons
import com.pahebatcher.app.ui.common.StitchShape
import com.pahebatcher.app.ui.common.StitchSpacing
import com.pahebatcher.app.ui.common.StitchTopBar
import com.pahebatcher.app.ui.common.StatusChip
import com.pahebatcher.app.ui.common.TelemetrySmall
import com.pahebatcher.app.ui.mapper.DownloadRowMapper
import com.pahebatcher.app.ui.mapper.DownloadRowUi
import com.pahebatcher.app.ui.mapper.DownloadUserConcept
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.preview.previewDownloadsActiveState
import com.pahebatcher.app.ui.preview.previewDownloadsCompletedState
import com.pahebatcher.app.ui.preview.previewDownloadsEmptyState
import com.pahebatcher.app.ui.preview.previewDownloadsFailedState
import com.pahebatcher.app.ui.theme.StitchTonal
import com.pahebatcher.app.ui.theme.semantic
import java.util.Locale

/**
 * Phase 11 §16/§17: Downloads dashboard — Stitch OLED restyle (task §8).
 *
 * Layout mirrors the `downloads_main` / `downloads_empty_replace` mockups:
 *
 * - top bar: brand title + the Sessions entry (CD-pinned icon, `downloads_open_sessions`)
 *   + settings icon (mockup bar has both);
 * - derived filter tabs `All/Active/Completed/Failed (N)` — computed UI-only
 *   from the real rows, no new state source;
 * - one surface-2 card per row: rounded-xs concept chip + uppercase audio meta →
 *   episode line → anime title → header actions → 6dp progress → split
 *   telemetry (progress/rate left, speed/ETA right in info colour) → footer
 *   (`Replace file` + `Play` on COMPLETED, mockup `border-t` divider);
 * - empty state = centred card, honest copy, `Search anime` → Home tab;
 * - `Replace file` = modal bottom sheet (scrim, error hairline, honest body
 *   naming the real episode/variant).
 *
 * Unchanged contracts: seven user concepts (§16), the §17.1 action matrix (the
 * row's flags are the ONLY source of its controls), speed/ETA null-guards
 * (§16.1 — `0 B/s`/`0:00` unrepresentable), terminal-only polite live regions
 * (§21.2), H5 error banners, DECISIONS 152 replacement flow, and the pinned
 * semantics tree (tags, exact texts, traversal order, exact CD set).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    uiState: DownloadsUiState,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onPlay: (String) -> Unit,
    modifier: Modifier = Modifier,
    // the Session Manager entry point — the ONLY
    // way into Sessions, always visible from this screen's top app bar.
    onOpenSessions: () -> Unit = {},
    // SPEC §20 Pause / Resume (final gap closure). Production wires both; the
    // default keeps screen-level render tests free of irrelevant plumbing.
    onPause: (String) -> Unit = {},
    onResume: (String) -> Unit = {},
    // Final-audit H5 (SPEC §26): the ViewModel's user-visible action-failure
    // message and its acknowledgement. Default keeps render tests unchanged.
    actionError: String? = null,
    onDismissActionError: () -> Unit = {},
    // `Replace file` (DECISIONS 152): the COMPLETED-row affordance and its
    // confirmation sheet. All four default to inert so screen-level render
    // tests keep working unchanged, and nothing here can start a download.
    onReplaceFile: (String) -> Unit = {},
    replacementTarget: String? = null,
    onConfirmReplacement: () -> Unit = {},
    onDismissReplacement: () -> Unit = {},
    // Stitch mockup top bar: settings gear (push) and the empty-state
    // `Search anime` action (Home tab). Inert defaults keep render tests free
    // of navigation plumbing; production wires both in AppNavHost.
    onOpenSettings: () -> Unit = {},
    onSearchAnime: () -> Unit = {},
) {
    // UI-only derived filter over the real rows — never a second state source.
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }

    Column(modifier = modifier.fillMaxSize().testTag("downloads_root")) {
        StitchTopBar(
            title = "Downloads",
            actions = {
                // DECISIONS 110: the ONLY way into Sessions — real CD, real
                // 48dp target, pinned by the a11y contract (icon-only, so no
                // duplicate "Sessions" text node exists on this screen).
                IconButton(
                    onClick = onOpenSessions,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("downloads_open_sessions"),
                ) {
                    Icon(
                        imageVector = StitchIcons.Folder,
                        contentDescription = "Sessions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )

        // Final-audit H5 (SPEC §26): the one place an action failure becomes
        // visible. Text IS the message (never color alone, §21), announced via
        // a polite live region so TalkBack reports it without interrupting.
        if (actionError != null) {
            StitchCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StitchSpacing.lg, vertical = StitchSpacing.xs)
                    .testTag("downloads_action_error")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = actionError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismissActionError) { Text("Dismiss") }
                }
            }
        }

        // A2.1 Decision 9 (UI-010): the mapper's sanitized note — some rows
        // could not be displayed while every other row renders below. Same
        // text-first, polite-live-region treatment as the action banner; it
        // clears itself when the next emission maps cleanly (state, not event).
        uiState.loadError?.let { message ->
            StitchCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StitchSpacing.lg, vertical = StitchSpacing.xs)
                    .testTag("downloads_load_error")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        when {
            uiState.isLoading && uiState.rows.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            uiState.rows.isEmpty() -> EmptyDownloadsCard(onSearchAnime = onSearchAnime)

            else -> {
                val filteredRows = when (filter) {
                    DownloadFilter.ALL -> uiState.rows
                    DownloadFilter.ACTIVE -> uiState.rows.filter { it.concept in ACTIVE_CONCEPTS }
                    DownloadFilter.COMPLETED ->
                        uiState.rows.filter { it.concept == DownloadUserConcept.COMPLETED }
                    DownloadFilter.FAILED -> uiState.rows.filter {
                        it.concept == DownloadUserConcept.FAILED ||
                            it.concept == DownloadUserConcept.CANCELLED
                    }
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    FilterTabs(
                        rows = uiState.rows,
                        filter = filter,
                        onFilterChange = { filter = it },
                    )
                    if (filteredRows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No downloads match this filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(
                                horizontal = StitchSpacing.lg,
                                vertical = StitchSpacing.sm,
                            ),
                            verticalArrangement = Arrangement.spacedBy(StitchSpacing.md),
                        ) {
                            items(filteredRows, key = { it.episodeId }) { row ->
                                DownloadRowCard(
                                    row = row,
                                    onCancel = onCancel,
                                    onRetry = onRetry,
                                    onPlay = onPlay,
                                    onPause = onPause,
                                    onResume = onResume,
                                    // Rendered OUTSIDE the §17.1 matrix on purpose: the
                                    // matrix governs the five repository actions, and
                                    // "Replace file" is a confirmation flow of its own that
                                    // applies to the one terminal concept that owns a file
                                    // (DECISIONS 152).
                                    onReplaceFile = onReplaceFile,
                                )
                            }
                        }
                    }
                }
            }
        }

        // `Replace file` (DECISIONS 152): the ONE destructive flow in the app,
        // now the mockup's modal bottom sheet (C6). Two properties are
        // load-bearing and unchanged:
        //
        //  * **the row lookup is by id, not by position** — a row that is gone
        //    (deleted, or renamed away) renders no sheet at all instead of a
        //    confirmation about nothing;
        //  * **Cancel and back do exactly the same thing** — a state clear in
        //    the ViewModel, with no repository call behind it. The export, its
        //    state and its output references are untouched until
        //    "Confirm replacement" is pressed, and pressing it twice cannot
        //    start a second replacement.
        replacementTarget?.let { targetEpisodeId ->
            val targetRow = uiState.rows.firstOrNull { it.episodeId == targetEpisodeId }
            if (targetRow != null) {
                val divider = MaterialTheme.colorScheme.outlineVariant
                ModalBottomSheet(
                    onDismissRequest = onDismissReplacement,
                    sheetState = rememberModalBottomSheetState(),
                    // mockup `rounded-t-xl rounded-b-md` on `bg-surface-2`.
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 24.dp,
                        bottomStart = 12.dp,
                        bottomEnd = 12.dp,
                    ),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    // mockup `bg-oled-background/80` scrim.
                    scrimColor = Color.Black.copy(alpha = 0.8f),
                    dragHandle = null,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(StitchSpacing.lg)
                            // Render-only handle: PreviewRenderTest captures
                            // this card instead of guessing which window root
                            // the sheet landed in.
                            .testTag("replace_file_sheet"),
                        verticalArrangement = Arrangement.spacedBy(StitchSpacing.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
                            verticalAlignment = Alignment.Top,
                        ) {
                            IconCircle(
                                containerColor = StitchTonal.Error10,
                                size = 40.dp,
                            ) {
                                // mockup `find_replace` — closest approved core glyph.
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = StitchTonal.Error80,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Replace exported file?",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    // The mockup's sentence structure with the REAL
                                    // episode + variant — honest data, never invented.
                                    text = "“${targetRow.title}” " +
                                        "(${episodeLabel(targetRow.episodeNumber, targetRow.audioLabel)}) " +
                                        "will be re-downloaded. Your existing file is preserved " +
                                        "until the replacement is verified.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = StitchSpacing.xs),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val stroke = 1.dp.toPx()
                                    drawLine(
                                        color = divider,
                                        start = Offset(0f, stroke / 2f),
                                        end = Offset(size.width, stroke / 2f),
                                        strokeWidth = stroke,
                                    )
                                },
                            horizontalArrangement = Arrangement.spacedBy(
                                StitchSpacing.sm,
                                Alignment.End,
                            ),
                        ) {
                            StitchButton(
                                text = "Cancel",
                                onClick = onDismissReplacement,
                                modifier = Modifier.weight(1f),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            StitchButton(
                                text = "Confirm replacement",
                                onClick = onConfirmReplacement,
                                modifier = Modifier.weight(1f),
                                containerColor = StitchTonal.Error10,
                                contentColor = StitchTonal.Error80,
                                borderColor = StitchTonal.Error30,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Mockup C5 empty state — honest copy + the real route into searching. */
@Composable
private fun EmptyDownloadsCard(onSearchAnime: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        StitchCard(contentPadding = PaddingValues(StitchSpacing.xxxl)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(StitchSpacing.md),
            ) {
                IconCircle(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Icon(
                        imageVector = StitchIcons.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No downloads yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Episodes you queue or complete will appear here with " +
                            "real segment and export status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = StitchSpacing.xs),
                    )
                }
                StitchButton(
                    text = "Search anime",
                    onClick = onSearchAnime,
                )
            }
        }
    }
}

/** Derived UI-only state filter (mockup `role=tablist` — counts from real rows). */
private enum class DownloadFilter { ALL, ACTIVE, COMPLETED, FAILED }

/** Concepts the mockup's `Active` tab counts (in-flight + pausable, never terminal). */
private val ACTIVE_CONCEPTS = setOf(
    DownloadUserConcept.QUEUED,
    DownloadUserConcept.DOWNLOADING,
    DownloadUserConcept.ASSEMBLING,
    DownloadUserConcept.PAUSED,
)

@Composable
private fun FilterTabs(
    rows: List<DownloadRowUi>,
    filter: DownloadFilter,
    onFilterChange: (DownloadFilter) -> Unit,
) {
    val all = rows.size
    val active = rows.count { it.concept in ACTIVE_CONCEPTS }
    val completed = rows.count { it.concept == DownloadUserConcept.COMPLETED }
    val failed = rows.count {
        it.concept == DownloadUserConcept.FAILED ||
            it.concept == DownloadUserConcept.CANCELLED
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = StitchSpacing.lg, vertical = StitchSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StitchChipButton(
            text = "All ($all)",
            onClick = { onFilterChange(DownloadFilter.ALL) },
            selected = filter == DownloadFilter.ALL,
            unselectedContainer = MaterialTheme.colorScheme.surfaceContainer,
            unselectedBorder = MaterialTheme.colorScheme.outlineVariant,
            unselectedContent = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StitchChipButton(
            text = "Active ($active)",
            onClick = { onFilterChange(DownloadFilter.ACTIVE) },
            selected = filter == DownloadFilter.ACTIVE,
            unselectedContainer = MaterialTheme.colorScheme.surfaceContainer,
            unselectedBorder = MaterialTheme.colorScheme.outlineVariant,
            unselectedContent = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StitchChipButton(
            text = "Completed ($completed)",
            onClick = { onFilterChange(DownloadFilter.COMPLETED) },
            selected = filter == DownloadFilter.COMPLETED,
            unselectedContainer = MaterialTheme.colorScheme.surfaceContainer,
            unselectedBorder = MaterialTheme.colorScheme.outlineVariant,
            unselectedContent = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StitchChipButton(
            text = "Failed ($failed)",
            onClick = { onFilterChange(DownloadFilter.FAILED) },
            selected = filter == DownloadFilter.FAILED,
            unselectedContainer = MaterialTheme.colorScheme.surfaceContainer,
            unselectedBorder = MaterialTheme.colorScheme.outlineVariant,
            unselectedContent = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One mockup download row (`bg-surface-2 border rounded-md p-md`).
 *
 * TalkBack order mirrors visual order (§21.7): chip + meta → episode line →
 * anime title → header actions → progress → telemetry → footer actions.
 * Every control comes straight from the §17.1 flags — the layout never
 * invents or hides an action.
 */
@Composable
private fun DownloadRowCard(
    row: DownloadRowUi,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onPlay: (String) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    // `Replace file` (DECISIONS 152): inert default so every existing
    // screen/row render test keeps working without the new plumbing.
    onReplaceFile: (String) -> Unit = {},
) {
    val isTerminal = row.concept == DownloadUserConcept.COMPLETED ||
        row.concept == DownloadUserConcept.FAILED ||
        row.concept == DownloadUserConcept.CANCELLED
    val percent = row.progressPercent
    val actions = row.actions
    val hasHeaderActions = actions.pause || actions.resume || actions.cancel || actions.retry
    val hasFooter = actions.play || row.concept == DownloadUserConcept.COMPLETED
    val chip = conceptChipColors(row.concept)
    // Mockup `JPN · 1080P` meta — only the REAL persisted audio code renders;
    // there is no quality field in the row, so no resolution is invented.
    val meta = row.audio.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() }

    StitchCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (row.concept == DownloadUserConcept.FAILED) {
            // mockup failed row `border-error/40`.
            MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        contentPadding = PaddingValues(StitchSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
                ) {
                    StatusChip(
                        // §16 vocabulary: the SEVEN concepts, capitalised exactly as
                        // the mockup chips render them ("Downloading", "Queued", …).
                        label = row.concept.name
                            .lowercase()
                            .replaceFirstChar { it.uppercaseChar() },
                        shape = StitchShape.xs,
                        borderColor = Color.Transparent,
                        containerColor = chip.first,
                        contentColor = chip.second,
                        // §21.2: only terminal transitions announce (polite).
                        announce = isTerminal,
                        leadingIcon = {
                            Icon(
                                imageVector = conceptIcon(row.concept),
                                contentDescription = null,
                                tint = chip.second,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                    )
                    if (meta != null) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = episodeLabel(row.episodeNumber, row.audioLabel),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (row.subLabel != null) {
                    Text(
                        text = row.subLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (row.errorMessage != null) {
                    Text(
                        text = row.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (hasHeaderActions) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (actions.pause) {
                        RowActionButton("Pause", { onPause(row.episodeId) }, ActionTint.NEUTRAL)
                    }
                    if (actions.resume) {
                        RowActionButton("Resume", { onResume(row.episodeId) }, ActionTint.PRIMARY)
                    }
                    if (actions.cancel) {
                        RowActionButton("Cancel", { onCancel(row.episodeId) }, ActionTint.NEUTRAL)
                    }
                    if (actions.retry) {
                        RowActionButton("Retry", { onRetry(row.episodeId) }, ActionTint.ERROR)
                    }
                }
            }
        }

        // §16.1: determinate only when the persisted total is known; otherwise
        // in-flight rows get indeterminate styling and QUEUED rows get no bar.
        // Mockup: `h-1.5` track surface-4, primary fill — tertiary fill while
        // paused (mockup `bg-text-tertiary`).
        val progressModifier = Modifier
            .fillMaxWidth()
            .padding(top = StitchSpacing.sm)
            .height(6.dp)
        val progressColor = if (row.concept == DownloadUserConcept.PAUSED) {
            MaterialTheme.colorScheme.outline
        } else {
            MaterialTheme.colorScheme.primary
        }
        when {
            // Mockup parity: terminal rows (Completed/Failed/Cancelled) carry
            // NO progress bar — the Completed chip and the error text are the
            // terminal statement (downloads_main completed/failed rows).
            isTerminal -> Unit

            percent != null -> LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = progressModifier,
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )

            row.concept == DownloadUserConcept.DOWNLOADING ||
                row.concept == DownloadUserConcept.ASSEMBLING -> LinearProgressIndicator(
                modifier = progressModifier,
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }

        // Split telemetry (mockup): progress facts left, live rate right in the
        // info (cyan) colour. Speed/ETA render ONLY from non-null mapper output.
        // Mockup parity: the FAILED row shows its error text only — no
        // telemetry line — and the COMPLETED row's line is bytes-focused (the
        // mockup renders "312 MB · <path>", never a redundant "100%" beside
        // the Completed chip). The destination path is not part of the row UI
        // state, so the real byte/segment facts render instead (disclosed).
        val leftMetrics = buildList {
            if (row.concept != DownloadUserConcept.FAILED) {
                segmentsText(row)?.let { add(it) }
                // SPEC §25: real bytes written. A row that has not written any
                // shows nothing — never a fabricated "0 B".
                if (row.downloadedBytes > 0) add(StringUtils.fmtBytes(row.downloadedBytes))
                if (percent != null && !isTerminal) add("$percent%")
                if (row.retryCount > 0) add("retries: ${row.retryCount}")
            }
        }
        val rightMetrics = buildList {
            if (row.concept != DownloadUserConcept.FAILED) {
                DownloadRowMapper.formatSpeed(row.speedBps)?.let { add(it) }
                DownloadRowMapper.formatEta(row.etaSeconds)?.let { add(it) }
            }
        }
        if (leftMetrics.isNotEmpty() || rightMetrics.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = StitchSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
                verticalAlignment = Alignment.Top,
            ) {
                if (leftMetrics.isNotEmpty()) {
                    TelemetrySmall(
                        text = leftMetrics.joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (rightMetrics.isNotEmpty()) {
                    TelemetrySmall(
                        text = rightMetrics.joinToString(" · "),
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }

        // §17.1 matrix: a control renders only when its flag is true, so Pause
        // and Resume are mutually exclusive by construction. COMPLETED rows get
        // the mockup footer (`border-t`, right-aligned `Replace file` + `Play`).
        if (hasFooter) {
            val divider = MaterialTheme.colorScheme.outlineVariant
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = StitchSpacing.sm)
                    .drawBehind {
                        val stroke = 1.dp.toPx()
                        drawLine(
                            color = divider,
                            start = Offset(0f, stroke / 2f),
                            end = Offset(size.width, stroke / 2f),
                            strokeWidth = stroke,
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (row.concept == DownloadUserConcept.COMPLETED) {
                    // `Replace file` (DECISIONS 152): asks for the dialog only —
                    // no download, no deletion, no overwrite by itself.
                    StitchButton(
                        text = "Replace file",
                        onClick = { onReplaceFile(row.episodeId) },
                        modifier = Modifier.testTag("replace_file_${row.episodeId}"),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (actions.play) {
                    StitchButton(
                        text = "Play",
                        onClick = { onPlay(row.episodeId) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

/** Row action tint variants (mockup: neutral surface / primary / error chip). */
private enum class ActionTint { NEUTRAL, PRIMARY, ERROR }

@Composable
private fun RowActionButton(
    text: String,
    onClick: () -> Unit,
    tint: ActionTint,
) {
    val (container, content) = when (tint) {
        ActionTint.NEUTRAL ->
            MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
        ActionTint.PRIMARY ->
            MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        ActionTint.ERROR ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    StitchButton(
        text = text,
        onClick = onClick,
        containerColor = container,
        contentColor = content,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** Mockup chip container/content per concept (info = our tertiary/cyan). */
@Composable
private fun conceptChipColors(concept: DownloadUserConcept): Pair<Color, Color> =
    when (concept) {
        DownloadUserConcept.DOWNLOADING ->
            MaterialTheme.colorScheme.tertiaryContainer to
                MaterialTheme.colorScheme.onTertiaryContainer

        DownloadUserConcept.ASSEMBLING ->
            MaterialTheme.colorScheme.primaryContainer to
                MaterialTheme.colorScheme.onPrimaryContainer

        DownloadUserConcept.COMPLETED ->
            MaterialTheme.semantic.successContainer to MaterialTheme.semantic.success

        DownloadUserConcept.FAILED ->
            MaterialTheme.colorScheme.errorContainer to
                MaterialTheme.colorScheme.onErrorContainer

        DownloadUserConcept.QUEUED ->
            MaterialTheme.colorScheme.surfaceContainerHigh to
                MaterialTheme.colorScheme.onSurfaceVariant

        DownloadUserConcept.PAUSED ->
            MaterialTheme.colorScheme.surfaceContainerHigh to
                MaterialTheme.colorScheme.onSurface

        DownloadUserConcept.CANCELLED ->
            MaterialTheme.colorScheme.surfaceContainerHigh to
                MaterialTheme.colorScheme.onSurfaceVariant
    }

/** Mockup chip glyph per concept, mapped to the approved icon set. */
private fun conceptIcon(concept: DownloadUserConcept): ImageVector = when (concept) {
    DownloadUserConcept.QUEUED -> StitchIcons.Clock
    DownloadUserConcept.DOWNLOADING -> StitchIcons.Download
    DownloadUserConcept.ASSEMBLING -> Icons.Filled.Build
    DownloadUserConcept.COMPLETED -> Icons.Filled.CheckCircle
    DownloadUserConcept.FAILED -> Icons.Filled.Warning
    DownloadUserConcept.CANCELLED -> Icons.Filled.Close
    DownloadUserConcept.PAUSED -> StitchIcons.Pause
}

/**
 * §16.1 segment text: `completed/total` only from the persisted denominator;
 * a bare completed count (denominator unknown) is always real and may show;
 * a row with neither shows no segment text at all.
 */
private fun segmentsText(row: DownloadRowUi): String? = when {
    row.totalSegments != null -> "${row.completedSegments}/${row.totalSegments} segments"
    row.completedSegments > 0 -> "${row.completedSegments} segments"
    else -> null
}

/**
 * The episode line: `Episode N`, extended with the row's audio label when the
 * persisted row carries one.
 *
 * Slice B (DECISIONS 146): the label is `DownloadRowUi.audioLabel`, derived from
 * the row's OWN `audio` column — `jpn`/`eng` render as their language, any other
 * code as itself, and a blank/legacy value renders nothing at all
 * (`DownloadRowMapper.audioLabelFor`). So this function never decides a language
 * and never invents one; it only joins what the mapper already decided.
 */
private fun episodeLabel(episodeNumber: Float, audioLabel: String? = null): String {
    // A2.1 (UI-004): the ONE renderer decides the number's text.
    val label = StringUtils.episodeNumber(episodeNumber)
    return listOfNotNull("Episode $label", audioLabel).joinToString(" · ")
}

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// Deterministic fixtures live in ui/preview/PreviewData.kt; these functions
// are never called by the app. Open this file in Android Studio to render the
// four filter states side by side.
// ---------------------------------------------------------------------------

@Preview(
    name = "Downloads - empty",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun DownloadsEmptyPreview() {
    PreviewScaffold {
        DownloadsScreen(
            uiState = previewDownloadsEmptyState(),
            onCancel = {},
            onRetry = {},
            onPlay = {},
        )
    }
}

@Preview(
    name = "Downloads - active",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun DownloadsActivePreview() {
    PreviewScaffold {
        DownloadsScreen(
            uiState = previewDownloadsActiveState(),
            onCancel = {},
            onRetry = {},
            onPlay = {},
        )
    }
}

@Preview(
    name = "Downloads - completed",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun DownloadsCompletedPreview() {
    PreviewScaffold {
        DownloadsScreen(
            uiState = previewDownloadsCompletedState(),
            onCancel = {},
            onRetry = {},
            onPlay = {},
        )
    }
}

@Preview(
    name = "Downloads - failed",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun DownloadsFailedPreview() {
    PreviewScaffold {
        DownloadsScreen(
            uiState = previewDownloadsFailedState(),
            onCancel = {},
            onRetry = {},
            onPlay = {},
        )
    }
}

// The `Replace file` confirmation sheet (DECISIONS 152): a completed row whose
// target already exists on disk. It is a modal over the SAME populated state,
// so the sheet preview reuses the completed rows rather than inventing a fifth
// row shape.
@Preview(
    name = "Downloads - replace file sheet",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun DownloadsReplacementSheetPreview() {
    PreviewScaffold {
        DownloadsScreen(
            uiState = previewDownloadsCompletedState(),
            onCancel = {},
            onRetry = {},
            onPlay = {},
            replacementTarget = "preview-1-jpn",
        )
    }
}
