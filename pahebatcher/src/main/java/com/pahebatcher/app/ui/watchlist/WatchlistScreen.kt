package com.pahebatcher.app.ui.watchlist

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.pahebatcher.app.data.local.entity.WatchlistEntity
import com.pahebatcher.app.domain.watchlist.WatchlistCheckResult
import com.pahebatcher.app.domain.watchlist.WatchlistCheckStatus
import com.pahebatcher.app.ui.common.OfflineBanner
import com.pahebatcher.app.ui.common.PosterImage
import com.pahebatcher.app.ui.common.StitchButton
import com.pahebatcher.app.ui.common.StitchCard
import com.pahebatcher.app.ui.common.StitchShape
import com.pahebatcher.app.ui.common.StitchSpacing
import com.pahebatcher.app.ui.common.StitchTopBar
import com.pahebatcher.app.ui.common.SweepTrack
import com.pahebatcher.app.ui.mapper.PosterLoadStatus
import com.pahebatcher.app.ui.mapper.PosterMapper
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.preview.previewWatchlistEmptyState
import com.pahebatcher.app.ui.preview.previewWatchlistPopulatedState
import com.pahebatcher.app.ui.theme.StitchTonal
import com.pahebatcher.app.ui.theme.semantic
import com.pahebatcher.app.ui.theme.telemetry

/**
 * The watchlist list screen (minimal Phase 13 prerequisite surface).
 *
 * Stateless (AGENTS §4): [WatchlistUiState] in, lambdas out; every visible line
 * is either a persisted row or a real check result. It renders the reference's
 * `wl` behaviors the user can reach:
 *
 * * **Add** — offline URL validation + persisted entry (`wl add`);
 * * **Check now** — one foreground run over every entry (`wl check`), showing
 *   each entry's result as it lands: queued new episodes, up-to-date, deleted
 *   episodes skipped, relinked/ambiguous/dead link, or a scan failure;
 * * **Remove** — `wl remove`.
 * * **Relink** (Phase 13, DECISIONS 108) — a per-row manual relink over the
 *   shared candidate search (`cli_relink` with an identifier): candidate
 *   dialog, confirm → persist + standard rescan on the new key.
 * * **Open details** — the mockup row's 48dp chevron → anime details
 *   ([onOpenDetails]), an existing route (UI-only integration).
 *
 * Layout follows the `watchlist` mockup: contextual top bar with the
 * primary-20 `Check now` chip, a surface-2 Add panel, the tertiary-bordered
 * checking strip (sweep bar, real "Scanning <title>…" line) while a run is
 * active, and surface-2 row cards with a poster monogram slot, the honest
 * result line and a chevron. The Relink/Remove actions are NOT in the mockup
 * but must remain reachable (every `wl` verb stays exposed).
 *
 * Nothing here fetches, resolves or downloads: the screen only calls the
 * ViewModel, which calls the use case (AGENTS §4).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistScreen(
    uiState: WatchlistUiState,
    onBack: () -> Unit,
    onUrlChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    onCheckNow: () -> Unit,
    // the manual relink flow — open/search, list
    // selection, confirm (persist + standard rescan), dismiss (zero writes).
    onRelink: (WatchlistEntity) -> Unit,
    onSelectRelinkCandidate: (Int) -> Unit,
    onConfirmRelink: () -> Unit,
    onDismissRelink: () -> Unit,
    // First optional parameter (Compose `ModifierParameter` lint convention).
    modifier: Modifier = Modifier,
    // mockup chevron → anime details (production wires the route).
    onOpenDetails: (String) -> Unit = {},
) {
    val runningEntry = uiState.runningSessionId?.let { id ->
        uiState.entries.firstOrNull { it.sessionId == id }
    }
    val runningTitle = runningEntry?.let { displayEntryTitle(it) }

    Column(modifier = modifier.fillMaxSize().testTag("watchlist_root")) {
        StitchTopBar(
            title = "Watchlist",
            onBack = onBack,
            actions = {
                CheckNowChip(
                    enabled = !uiState.checking && uiState.entries.isNotEmpty() && !uiState.offline,
                    onClick = onCheckNow,
                )
            },
        )

        // the Watchlist's network-bound
        // controls (Check now) are guarded while OFFLINE — `wl add` stays
        // enabled because it validates offline, exactly like the reference.
        if (uiState.offline) {
            OfflineBanner()
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(StitchSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(StitchSpacing.lg),
        ) {
            // --- `wl add` ---------------------------------------------------
            item(key = "add-panel") {
                StitchCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Add anime URL",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(StitchSpacing.sm))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = uiState.urlInput,
                            onValueChange = onUrlChange,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "https://animepahe.pw/anime/...",
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            },
                            isError = uiState.addError != null,
                            supportingText = uiState.addError?.let { { Text(text = it) } },
                            enabled = !uiState.checking,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("watchlist_url_field"),
                        )
                        Spacer(modifier = Modifier.width(StitchSpacing.sm))
                        StitchButton(
                            text = "Add",
                            onClick = onAdd,
                            enabled = !uiState.checking,
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.testTag("watchlist_add"),
                        )
                    }
                }
            }

            uiState.addedMessage?.let { message ->
                item(key = "added-message") {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = StitchSpacing.xs)
                            .testTag("watchlist_add_message"),
                    )
                }
            }
            uiState.removedMessage?.let { message ->
                item(key = "removed-message") {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = StitchSpacing.xs)
                            .testTag("watchlist_remove_message"),
                    )
                }
            }
            uiState.loadError?.let { message ->
                item(key = "load-error") {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(horizontal = StitchSpacing.xs)
                            .testTag("watchlist_load_error"),
                    )
                }
            }

            // --- active check strip (mockup E3) -----------------------------
            if (uiState.checking) {
                item(key = "checking-strip") {
                    StitchCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = StitchTonal.Tertiary30,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // mockup `manage_search` → core `Search`
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = StitchTonal.Tertiary80,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(StitchSpacing.xs))
                                Text(
                                    text = "Checking saved anime…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StitchTonal.Tertiary80,
                                    modifier = Modifier.testTag("watchlist_checking"),
                                )
                            }
                            // The configured interval lives in Settings/AppConfig
                            // and is NOT part of WatchlistUiState — no number is
                            // claimed here (disclosed).
                        }
                        SweepTrack(
                            modifier = Modifier.fillMaxWidth(),
                            height = 4.dp,
                            barColor = StitchTonal.Tertiary70,
                        )
                        Text(
                            text = if (runningTitle != null) {
                                "Scanning $runningTitle…"
                            } else {
                                "Scanning saved anime…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // --- empty state -------------------------------------------------
            if (uiState.entries.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = "Nothing saved yet. Add an animepahe anime URL to follow new episodes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(StitchSpacing.xs)
                            .testTag("watchlist_empty"),
                    )
                }
            } else {
                items(uiState.entries, key = { it.sessionId }) { entry ->
                    WatchlistRow(
                        entry = entry,
                        result = uiState.results[entry.sessionId],
                        // R-1: joined from the scan cache by session; null → monogram.
                        posterUrl = uiState.posterUrls[entry.animeSession],
                        checking = uiState.checking,
                        running = uiState.runningSessionId == entry.sessionId,
                        // 108.2: EVERY entry — no status gating — but the
                        // network-bound search is guarded like `Check now` (97.4).
                        relinkEnabled = !uiState.checking && !uiState.offline,
                        onRelink = { onRelink(entry) },
                        onRemove = { onRemove(entry.sessionId) },
                        onOpenDetails = { onOpenDetails(entry.animeSession) },
                    )
                }
            }
        }
    }

    // the candidate dialog sits above the screen —
    // one at a time, rendered only while the ViewModel holds an open session.
    uiState.relink?.let { state ->
        RelinkDialog(
            state = state,
            onSelect = onSelectRelinkCandidate,
            onConfirm = onConfirmRelink,
            onDismiss = onDismissRelink,
        )
    }
}

/**
 * The mockup's top-bar action: `h-9 px-md rounded-sm bg-primary-20 border
 * border-primary-40 text-primary-90` chip with the `sync` glyph (core `Refresh`)
 * inside a 48dp touch target. The tag is the pinned
 * `watchlist_check_now` contract; disabled exactly like the reference (`checking`,
 * nothing saved, offline).
 */
@Composable
private fun CheckNowChip(enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .testTag("watchlist_check_now")
            .clickable(enabled = enabled, onClick = onClick, role = Role.Button),
        contentAlignment = Alignment.Center,
    ) {
        // Disabled = a NEUTRAL surface with the spec's `text-disabled` content
        // colour (compose spec "Disabled Content" #484854), not an opacity
        // dim of the enabled chip: the state stays legible and the enabled
        // violet treatment is unmistakably absent (audit M-1).
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(StitchShape.sm)
                .background(
                    if (enabled) StitchTonal.Primary20
                    else MaterialTheme.colorScheme.surfaceVariant,
                )
                .border(
                    1.dp,
                    if (enabled) StitchTonal.Primary40
                    else MaterialTheme.colorScheme.outlineVariant,
                    StitchShape.sm,
                )
                .padding(horizontal = StitchSpacing.md),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val contentColor =
                if (enabled) StitchTonal.Primary90 else StitchTonal.TextDisabled
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(StitchSpacing.xs))
            Text(
                text = "Check now",
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * One saved anime. The `result` line is the last [WatchlistCheckResult] for
 * that session; while it is being checked, the strip above names the entry the
 * run is on (real progress, not an animation).
 *
 * Card = mockup `surface-2 border-divider rounded-md pl-md pr-xs py-md`: poster
 * slot 56x80 (R-1: the scan cache's parsed URL through [PosterImage], honest
 * monogram when the anime was never scanned or carried none), `title-sm` line,
 * the compact R-4 preference line (`1080p · JPN`, only when something real
 * renders), honest result line (NEW_EPISODES in the success telemetry style,
 * up-to-date secondary, failures error), the relative last-checked line, and
 * the 48dp chevron → details. Relink/Remove stay below the hairline — the
 * mockup omits them, but every `wl` verb must stay reachable.
 */
@Composable
private fun WatchlistRow(
    entry: WatchlistEntity,
    result: WatchlistCheckResult?,
    posterUrl: String?,
    checking: Boolean,
    running: Boolean,
    relinkEnabled: Boolean,
    onRelink: () -> Unit,
    onRemove: () -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A placeholder title is the session UUID (`wl add` before the first check).
    val title = displayEntryTitle(entry)

    StitchCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("watchlist_row"),
        contentPadding = PaddingValues(
            start = StitchSpacing.lg,
            end = StitchSpacing.xs,
            top = StitchSpacing.lg,
            bottom = StitchSpacing.lg,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PosterImage(
                poster = PosterMapper.map(posterUrl, title, PosterLoadStatus.NONE),
                title = title,
                width = 56.dp,
                height = 80.dp,
            )
            Spacer(modifier = Modifier.width(StitchSpacing.lg))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                // R-4: the persisted quality/audio preference as one compact
                // line — absent entirely when there is nothing to say.
                val preferences = preferenceLine(entry.quality, entry.audioLang)
                if (preferences != null) {
                    Text(
                        text = preferences,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.testTag("watchlist_row_preferences"),
                    )
                }
                result?.let { value ->
                    val failed = value.status != WatchlistCheckStatus.UP_TO_DATE &&
                        value.status != WatchlistCheckStatus.NEW_EPISODES
                    Text(
                        text = describeResult(value),
                        // mockup: queued-results ride the telemetry style, every
                        // other honest line is body copy.
                        style = if (value.status == WatchlistCheckStatus.NEW_EPISODES) {
                            MaterialTheme.telemetry.small
                        } else {
                            MaterialTheme.typography.bodySmall
                        },
                        // Status line: success-80 telemetry for queued episodes,
                        // secondary for "up to date", the error token for failures.
                        color = when {
                            failed -> MaterialTheme.colorScheme.error
                            value.status == WatchlistCheckStatus.NEW_EPISODES ->
                                MaterialTheme.semantic.success

                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("watchlist_row_result"),
                    )
                }
                if (running) {
                    Text(
                        text = "Checking now…",
                        style = MaterialTheme.typography.bodySmall,
                        color = StitchTonal.Tertiary80,
                    )
                } else if (entry.lastCheckedAt > 0L) {
                    Text(
                        text = "Last checked ${formatCheckedAt(entry.lastCheckedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(StitchShape.full)
                    .clickable(onClick = onOpenDetails, role = Role.Button),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = "Open $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(top = StitchSpacing.sm))
        Row(modifier = Modifier.padding(top = StitchSpacing.sm)) {
            // manual relink on EVERY row —
            // present regardless of the entry's status, guarded exactly
            // like `Check now` (97.4 network, AGENTS §12 re-entrancy).
            StitchButton(
                text = "Relink",
                onClick = onRelink,
                enabled = relinkEnabled,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .weight(1f)
                    .testTag("watchlist_row_relink"),
            )
            Spacer(modifier = Modifier.width(StitchSpacing.sm))
            StitchButton(
                text = "Remove",
                onClick = onRemove,
                enabled = !checking,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .weight(1f)
                    .testTag("watchlist_row_remove"),
            )
        }
    }
}

/**
 * The manual Relink dialog.
 *
 * - **loading** (108.5): the shared candidate search in flight;
 * - **outcome** (108.6): the exact wording the automatic path uses for
 *   "no session found" / "search unreachable" — one source, never paraphrased;
 * - **candidates** (108.5): selectable list carrying the search row's metadata
 *   (title · type · year · eps · score) plus the shortened session;
 * - a single candidate is pre-selected (108.7), Confirm stays disabled until a
 *   selection exists (108.8), and Current → New session ids frame the change
 *   (108.9, shortened);
 * - Cancel/dismiss writes nothing (108.9) and is blocked only while the
 *   confirm flow is in flight (AGENTS §12).
 */
@Composable
private fun RelinkDialog(
    state: RelinkState,
    onSelect: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val selected = state.candidates.getOrNull(state.selectedIndex)
    AlertDialog(
        onDismissRequest = { if (!state.confirming) onDismiss() },
        // Design-system dialog styling (16dp radius, surface2 fill) —
        // same contract as the leave-batch confirmation.
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(text = "Relink \"${displayEntryTitle(state.entry)}\"") },
        text = {
            when {
                state.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Searching for sessions…",
                        modifier = Modifier.testTag("relink_searching"),
                    )
                }

                state.message != null -> Text(
                    text = state.message,
                    modifier = Modifier.testTag("relink_outcome"),
                )

                else -> Column {
                    // 108.9: the identity being changed, both ends shortened.
                    Text(
                        text = "Current: ${shortenSession(state.entry.animeSession)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (selected != null) {
                        Text(
                            text = "New: ${shortenSession(selected.session)}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("relink_new_session"),
                        )
                    }
                    state.candidates.forEachIndexed { index, candidate ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            // 48dp floor: a candidate without metadata (no
                            // type/year/eps/score) would otherwise compose
                            // below the minimum touch target (§21.5); grows
                            // only when the content is smaller.
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = index == state.selectedIndex,
                                    enabled = !state.confirming,
                                    onClick = { onSelect(index) },
                                    role = Role.RadioButton,
                                )
                                .testTag("relink_candidate"),
                        ) {
                            RadioButton(
                                selected = index == state.selectedIndex,
                                onClick = null,
                            )
                            // R-1: the candidate's own parsed poster when the
                            // search row carried one; monogram otherwise. Kept
                            // small (40×56) so the dialog's dense candidate
                            // list keeps its geometry.
                            PosterImage(
                                poster = PosterMapper.map(
                                    candidate.posterUrl,
                                    candidate.title,
                                    PosterLoadStatus.NONE,
                                ),
                                title = candidate.title,
                                width = 40.dp,
                                height = 56.dp,
                                monogramStyle = MaterialTheme.typography.labelLarge,
                            )
                            Spacer(modifier = Modifier.width(StitchSpacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                // The same metadata string family as
                                // SearchResultRow — fields the parser really
                                // produced, never fabricated (108.5).
                                val meta = listOfNotNull(
                                    candidate.type,
                                    candidate.year?.toString(),
                                    candidate.episodes?.let { "$it eps" },
                                    candidate.score,
                                ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = shortenSession(candidate.session),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (state.confirming) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Rechecking the new link…",
                                modifier = Modifier.testTag("relink_confirming"),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state.message == null && !state.loading) {
                TextButton(
                    onClick = onConfirm,
                    // 108.8: disabled until a candidate is selected; dead again
                    // once the confirm flow is in flight (AGENTS §12).
                    enabled = state.selectedIndex >= 0 && !state.confirming,
                    modifier = Modifier.testTag("relink_confirm"),
                ) { Text(text = "Confirm") }
            }
        },
        dismissButton = {
            if (!state.confirming) {
                TextButton(
                    onClick = onDismiss, // 108.9: zero writes
                    modifier = Modifier.testTag("relink_cancel"),
                ) { Text(text = if (state.message != null) "Close" else "Cancel") }
            }
        },
    )
}

/**
 * The row/dialog identity: a stored title once the first check filled it, else
 * the session UUID placeholder (`wl add` before the first check) — the exact
 * expression the list row has always used, shared with the Relink dialog so
 * both name the identical entry (DECISIONS 108.9).
 */
internal fun displayEntryTitle(entry: WatchlistEntity): String =
    if (entry.title.isBlank() || entry.title == entry.animeSession) {
        entry.animeSession
    } else {
        entry.title
    }

/**
 * A session UUID shortened for display — enough of
 * the id to disambiguate in a dialog line, never all 36 characters.
 */
internal fun shortenSession(session: String): String =
    if (session.length <= 8) session else session.take(8) + "…"

/** One honest sentence per check result — never a generic success/failure. */
internal fun describeResult(result: WatchlistCheckResult): String = when (result.status) {
    WatchlistCheckStatus.UP_TO_DATE,
    WatchlistCheckStatus.NEW_EPISODES,
    -> result.message ?: "Checked."

    WatchlistCheckStatus.LINK_DEAD,
    WatchlistCheckStatus.UNKNOWN_TITLE,
    WatchlistCheckStatus.AMBIGUOUS,
    WatchlistCheckStatus.FAILED,
    -> result.message ?: "Check failed."
}

/**
 * `lastCheckedAt` is a wall-clock epoch; render it relative so the row does not
 * age into a misleading bare timestamp (mockup "Last checked 4m ago").
 */
private fun formatCheckedAt(epochMillis: Long): String {
    val delta = System.currentTimeMillis() - epochMillis
    return when {
        delta < 60_000L -> "just now"
        delta < 3_600_000L -> "${delta / 60_000L}m ago"
        delta < 86_400_000L -> "${delta / 3_600_000L}h ago"
        else -> "${delta / 86_400_000L}d ago"
    }
}

/**
 * R-4 — the entry's persisted download preferences as ONE compact telemetry
 * line: `"1080p · JPN"`.
 *
 * Honesty rules:
 * * `quality <= 0` (unset/unknown) contributes NOTHING — never `"0p"`;
 * * [WatchlistEntity.AUDIO_ANY] and blank audio contribute nothing (the
 *   default "any" preference has no useful rendering);
 * * an audio code renders uppercased, matching the established code style of
 *   Sessions (`jpn` → `JPN`);
 * * when NEITHER part survives, the whole line is `null` — the row renders no
 *   preference line at all rather than a stray `"·"` or an empty Text
 *   (AGENTS §5, no placeholder).
 *
 * Pure function so §36 tests can cover every branch directly.
 */
internal fun preferenceLine(quality: Int, audioLang: String): String? {
    val parts = buildList {
        if (quality > 0) add("${quality}p")
        val audio = audioLang.trim()
        if (audio.isNotEmpty() && !audio.equals(WatchlistEntity.AUDIO_ANY, ignoreCase = true)) {
            add(audio.uppercase())
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// Deterministic fixtures live in ui/preview/PreviewData.kt; these functions
// are never called by the app. Open this file in Android Studio to render the
// empty and populated surfaces side by side.
// ---------------------------------------------------------------------------

@Preview(
    name = "Watchlist - empty",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun WatchlistEmptyPreview() {
    PreviewScaffold {
        WatchlistScreen(
            uiState = previewWatchlistEmptyState(),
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

@Preview(
    name = "Watchlist - populated",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun WatchlistPopulatedPreview() {
    PreviewScaffold {
        WatchlistScreen(
            uiState = previewWatchlistPopulatedState(),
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
