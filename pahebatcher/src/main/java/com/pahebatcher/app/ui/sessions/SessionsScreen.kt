package com.pahebatcher.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.pahebatcher.app.domain.util.StringUtils
import com.pahebatcher.app.ui.common.PosterThumb
import com.pahebatcher.app.ui.common.StitchButton
import com.pahebatcher.app.ui.common.StitchCard
import com.pahebatcher.app.ui.common.StitchShape
import com.pahebatcher.app.ui.common.StitchSpacing
import com.pahebatcher.app.ui.common.StitchTopBar
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.preview.previewSessionsEmptyState
import com.pahebatcher.app.ui.preview.previewSessionsPopulatedState
import com.pahebatcher.app.ui.theme.StitchTonal
import com.pahebatcher.app.ui.theme.telemetry

/**
 * The Sessions screen.
 *
 * Display list exactly per SPEC §20: title, URL, quality, audio language,
 * episode count, download progress, completed/incomplete episodes, cache
 * size (temporary artifacts only) and the derived state (DECISIONS 109).
 *
 * Actions exactly per SPEC §20: **Resume** (navigates to the download flow — the
 * composable only reports the session id; DECISIONS 94), **Pause**, **Cancel**,
 * **Retry**, **Delete session**, **Delete temporary cache**, **Clear all cache**,
 * plus **Resume all** which appears only while the session holds `PAUSED` rows
 * and puts them back to work.
 *
 * Pause/Resume are the final SPEC gap closure. DECISIONS 94.2 said "there is
 * intentionally no Pause control" — that described the PYTHON reference, which
 * has none and prints `Paused` as a literal (`sessions.py:75`); SPEC §20 lists
 * Pause among the required session actions and SPEC §25 requires a `paused`
 * state, so Android implements a real one: `DownloadRepository.pause()` writes
 * the durable `PAUSED` intent before the unique Work is cancelled (WorkManager
 * has no pause primitive — see DECISIONS 94.2's supersession note).
 *
 * Terminal-only gates (DECISIONS 106) render as DISABLED actions WITH their
 * reason shown — the state is never hidden. Confirmations name what they
 * remove; exported media is never in scope (SPEC §20).
 *
 * Layout follows the `sessions_manager` mockup: contextual top bar with the
 * error `Clear all cache` chip, the tertiary-bordered cache-vs-export notice,
 * and surface-2 session cards (poster monogram, telemetry lines, hairline,
 * action grid, disabled-reason line). Every pinned SPEC §20 line and action
 * label the tests require stays present.
 */
@Composable
fun SessionsScreen(
    uiState: SessionsUiState,
    onBack: () -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDeleteTempCache: (String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onRequestClearCache: () -> Unit,
    onConfirmClearCache: () -> Unit,
    onDismissClearCache: () -> Unit,
    modifier: Modifier = Modifier,
    // SPEC §20 Pause / Resume-all (final gap closure). Production wires both;
    // the defaults keep render-only tests free of irrelevant plumbing.
    onPause: (String) -> Unit = {},
    onResumeDownloads: (String) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize().testTag("sessions_root")) {
        StitchTopBar(
            title = "Sessions",
            onBack = onBack,
            actions = {
                // The mockup puts `Clear all cache` in the bar as an error
                // chip; reachability is unchanged (rows must exist, exactly
                // like the summary card it replaces).
                if (uiState.rows.isNotEmpty()) {
                    ClearAllChip(
                        enabled = uiState.clearAllEnabled && uiState.busySessionId == null,
                        onClick = onRequestClearCache,
                    )
                }
            },
        )

        when {
            uiState.isLoading && uiState.rows.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            uiState.rows.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No sessions yet — sessions you start will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(StitchSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(StitchSpacing.lg),
            ) {
                item(key = "summary") {
                    CacheSummaryCard(
                        globalCacheBytes = uiState.globalCacheBytes,
                        disabledReason = uiState.clearAllDisabledReason,
                    )
                }
                items(uiState.rows, key = { it.sessionId }) { row ->
                    SessionCard(
                        row = row,
                        actionsEnabled = uiState.busySessionId == null,
                        onResume = onResume,
                        onCancel = onCancel,
                        onRetry = onRetry,
                        onDelete = onDelete,
                        onDeleteTempCache = onDeleteTempCache,
                        onPause = onPause,
                        onResumeDownloads = onResumeDownloads,
                    )
                }
            }
        }

        uiState.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("sessions_message")
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }

    uiState.deleteDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = onDismissDelete,
            modifier = Modifier.testTag("sessions_delete_dialog"),
            // Design-system dialog styling (16dp radius, surface2 fill) —
            // same contract as the leave-batch confirmation.
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete session \"${dialog.title}\"?") },
            text = {
                Column {
                    Text(
                        "Removes temporary download cache: " +
                            StringUtils.fmtBytes(dialog.temporaryBytes),
                    )
                    if (dialog.unexportedNames.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Not yet exported — these video files will be " +
                                "deleted too:",
                            fontWeight = FontWeight.Bold,
                        )
                        dialog.unexportedNames.forEach { name ->
                            Text(text = "• $name")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Exported videos in your library are never touched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmDelete,
                    modifier = Modifier.testTag("sessions_confirm_delete"),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDelete,
                    modifier = Modifier.testTag("sessions_cancel_delete"),
                ) { Text("Cancel") }
            },
        )
    }

    uiState.clearCacheDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = onDismissClearCache,
            modifier = Modifier.testTag("sessions_clear_dialog"),
            // Design-system dialog styling (16dp radius, surface2 fill) —
            // same contract as the leave-batch confirmation.
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Clear all cache?") },
            text = {
                Text(
                    "Removes ${StringUtils.fmtBytes(dialog.totalBytes)} of temporary " +
                        "download files. Sessions and completed videos are kept.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmClearCache,
                    modifier = Modifier.testTag("sessions_confirm_clear"),
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissClearCache,
                    modifier = Modifier.testTag("sessions_cancel_clear"),
                ) { Text("Cancel") }
            },
        )
    }
}

/**
 * The mockup's top-bar `Clear all cache` chip: `h-8 px-sm rounded-sm
 * bg-error-10 border border-error-30 text-error-80` inside a 48dp target.
 */
@Composable
private fun ClearAllChip(enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .testTag("sessions_clear_all")
            .clickable(enabled = enabled, onClick = onClick, role = androidx.compose.ui.semantics.Role.Button),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(32.dp)
                .clip(StitchShape.sm)
                .background(StitchTonal.Error10)
                .border(1.dp, StitchTonal.Error30, StitchShape.sm)
                .padding(horizontal = StitchSpacing.sm),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Clear all cache",
                style = MaterialTheme.typography.labelMedium,
                color = StitchTonal.Error80,
                maxLines = 1,
            )
        }
    }
}

/**
 * Mockup "Honest Cache vs Export Notice": surface-2 card with a tertiary-30
 * hairline, `info` glyph in tertiary-80, the real total in the tertiary
 * headline style, the exported-library guarantee line, and the disabled reason
 * (DECISIONS 106 — the reason is always shown when the chip is off).
 *
 * Copy deviation (disclosed): the mockup headline reads "Total temporary
 * cache: <bytes>"; the pinned contract is a separate "Total cache size" label
 * plus the byte value node (`sessions_global_cache`), so both are kept.
 */
@Composable
private fun CacheSummaryCard(
    globalCacheBytes: Long,
    disabledReason: String?,
) {
    StitchCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = StitchTonal.Tertiary30,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md)) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = StitchTonal.Tertiary80,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
            ) {
                Text(
                    text = "Total cache size",
                    style = MaterialTheme.typography.titleSmall,
                    color = StitchTonal.Tertiary80,
                )
                Text(
                    text = StringUtils.fmtBytes(globalCacheBytes),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("sessions_global_cache"),
                )
                Text(
                    text = "Exported videos in your library are never touched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (disabledReason != null) {
                    Text(
                        text = disabledReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

/** One cell of the mockup's action grid (label + gate + real action). */
private class SessionAction(
    val label: String,
    val enabled: Boolean,
    val error: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
private fun SessionCard(
    row: SessionRowUi,
    actionsEnabled: Boolean,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDeleteTempCache: (String) -> Unit,
    onPause: (String) -> Unit,
    onResumeDownloads: (String) -> Unit,
) {
    StitchCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sessions_row"),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            PosterThumb(title = row.title, width = 56.dp, height = 80.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
            ) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("sessions_row_title"),
                )
                Text(
                    text = row.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${row.qualityLabel} · ${row.audioLang}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${row.episodeCount} episodes · " +
                        "${row.completedEpisodes} completed · " +
                        "${row.incompleteEpisodes} incomplete",
                    style = MaterialTheme.telemetry.small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // §20 download progress: determinate only when the persisted
                // denominator exists (§16.1 — never a fabricated 0%).
                val percent = row.segmentPercent
                if (percent != null) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "$percent% · ${row.completedSegments}/${row.totalSegments} segments",
                        style = MaterialTheme.telemetry.small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (row.completedSegments > 0) {
                    Text(
                        text = "${row.completedSegments} segments",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    SessionStateChip(state = row.displayState)
                    Spacer(Modifier.width(StitchSpacing.sm))
                    Text(
                        text = "Cache: ${StringUtils.fmtBytes(row.cacheBytes)}",
                        style = MaterialTheme.telemetry.small,
                        color = StitchTonal.Tertiary80,
                        modifier = Modifier.testTag("sessions_row_cache"),
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(top = StitchSpacing.md))

        // Mockup grid: operational actions wrap in 3 columns, the terminal
        // delete pair in 2 — every button keeps its full pinned text label.
        val operational = buildList {
            add(SessionAction("Resume", actionsEnabled) { onResume(row.resumeSession) })
            add(
                SessionAction(
                    "Pause",
                    actionsEnabled && row.pauseCount > 0,
                ) { onPause(row.sessionId) },
            )
            if (row.resumeCount > 0) {
                add(SessionAction("Resume all", actionsEnabled) { onResumeDownloads(row.sessionId) })
            }
            add(
                SessionAction(
                    "Cancel",
                    actionsEnabled && row.cancelCount > 0,
                    error = true,
                ) { onCancel(row.sessionId) },
            )
            add(
                SessionAction(
                    "Retry",
                    actionsEnabled && row.retryCount > 0,
                ) { onRetry(row.sessionId) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs)) {
            operational.chunked(3).forEach { chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(StitchSpacing.xs)) {
                    chunk.forEach { action ->
                        SessionActionButton(action = action, modifier = Modifier.weight(1f))
                    }
                    // keep the last short row from stretching unevenly
                    repeat(3 - chunk.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.padding(top = StitchSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
        ) {
            SessionActionButton(
                action = SessionAction(
                    "Delete",
                    actionsEnabled && row.deleteEnabled,
                    error = true,
                ) { onDelete(row.sessionId) },
                modifier = Modifier.weight(1f),
            )
            SessionActionButton(
                action = SessionAction(
                    "Delete temporary cache",
                    actionsEnabled && row.tempCacheEnabled,
                ) { onDeleteTempCache(row.sessionId) },
                modifier = Modifier.weight(1f),
            )
        }

        // The disabled STATE is shown with its reason (DECISIONS 106).
        (row.deleteDisabledReason ?: row.tempCacheDisabledReason)?.let { reason ->
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.testTag("sessions_row_disabled_reason"),
            )
        }
    }
}

/**
 * Mockup action cell: `h-12 rounded-sm bg-surface-3 border border-divider` —
 * the destructive cells (`Cancel`, `Delete`) switch to the error-10/30/80
 * variant. The 16px mockup glyphs are omitted so the full pinned labels stay
 * readable in a narrow grid column (disclosed).
 */
@Composable
private fun SessionActionButton(
    action: SessionAction,
    modifier: Modifier = Modifier,
) {
    StitchButton(
        text = action.label,
        onClick = action.onClick,
        enabled = action.enabled,
        modifier = modifier,
        containerColor = if (action.error) StitchTonal.Error10 else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (action.error) StitchTonal.Error80 else MaterialTheme.colorScheme.onSurface,
        borderColor = if (action.error) StitchTonal.Error30 else MaterialTheme.colorScheme.outlineVariant,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** §21.3-style state chip: the state IS the text (never color alone). */
@Composable
private fun SessionStateChip(state: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = StitchShape.sm,
    ) {
        Text(
            text = state.lowercase(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("sessions_row_state")
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// Deterministic fixtures live in ui/preview/PreviewData.kt; these functions
// are never called by the app. Open this file in Android Studio to render the
// empty and populated surfaces side by side.
// ---------------------------------------------------------------------------

@Preview(
    name = "Sessions - empty",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun SessionsEmptyPreview() {
    PreviewScaffold {
        SessionsScreen(
            uiState = previewSessionsEmptyState(),
            onBack = {},
            onResume = {},
            onCancel = {},
            onRetry = {},
            onDelete = {},
            onDeleteTempCache = {},
            onConfirmDelete = {},
            onDismissDelete = {},
            onRequestClearCache = {},
            onConfirmClearCache = {},
            onDismissClearCache = {},
        )
    }
}

@Preview(
    name = "Sessions - populated",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun SessionsPopulatedPreview() {
    PreviewScaffold {
        SessionsScreen(
            uiState = previewSessionsPopulatedState(),
            onBack = {},
            onResume = {},
            onCancel = {},
            onRetry = {},
            onDelete = {},
            onDeleteTempCache = {},
            onConfirmDelete = {},
            onDismissDelete = {},
            onRequestClearCache = {},
            onConfirmClearCache = {},
            onDismissClearCache = {},
        )
    }
}
