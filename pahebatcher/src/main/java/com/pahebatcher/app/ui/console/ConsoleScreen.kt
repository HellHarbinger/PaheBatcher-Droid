package com.pahebatcher.app.ui.console

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.pahebatcher.app.logging.LogEntry
import com.pahebatcher.app.ui.common.StitchTopBar
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.preview.previewConsoleEmpty
import com.pahebatcher.app.ui.preview.previewConsoleEntries
import com.pahebatcher.app.ui.theme.telemetry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Phase 12A diagnostics Console — an OPT-IN, read-only view of the bounded
 * in-memory log buffer.
 *
 * Behaviour:
 * - retention itself is gated by `Show Console` (Phase 12B / DECISIONS 86):
 *   while the setting is OFF nothing is retained, so this screen only ever
 *   shows lines collected since it was enabled;
 * - newest entry first, so opening the screen shows the most recent activity
 *   without scrolling;
 * - [Clear] empties the shared buffer (memory only — nothing is persisted and
 *   process restart legitimately starts empty);
 * - monospace rows, one line per record with timestamp, level, tag and message;
 *   a record with a throwable shows its rendered trace on the following lines;
 * - no filtering/search/exports: those would grow a diagnostics surface far
 *   beyond its purpose (bounded retention is the contract).
 *
 * Pushed route: Up icon mirrors system back (§10.4).
 */
@Composable
fun ConsoleScreen(
    entries: List<LogEntry>,
    onBack: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().testTag("console_root")) {
        StitchTopBar(
            title = "Console",
            onBack = onBack,
            actions = {
                TextButton(onClick = onClear) {
                    Text("Clear")
                }
            },
        )

        if (entries.isEmpty()) {
            Text(
                text = "No log entries yet. Logs are collected only while Show Console is " +
                    "enabled and are cleared when the app restarts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            val listState = rememberLazyListState()
            // Newest first: the list is already at the newest record on open.
            LaunchedEffect(entries.size) { listState.scrollToItem(0) }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("console_list"),
            ) {
                items(
                    items = entries.asReversed(),
                    key = { it.sequence },
                ) { entry ->
                    ConsoleRow(entry)
                }
            }
        }
    }
}

@Composable
private fun ConsoleRow(entry: LogEntry) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = buildString {
                append(TIME_FORMAT.format(Instant.ofEpochMilli(entry.timestampMs)))
                append(' ')
                append(entry.level.name.first())
                append('/')
                append(entry.tag)
                append(": ")
                append(entry.message)
            },
            // telemetry-sm (Roboto Mono, tnum) — the mockup's diagnostics rows.
            style = MaterialTheme.telemetry.small,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (entry.throwable != null) {
            Text(
                text = entry.throwable,
                style = MaterialTheme.telemetry.small,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Level letter shown in a row: D / I / W / E (Logcat's own abbreviations). */
// UI-009: DateTimeFormatter is immutable and thread-safe, unlike the previous
// static SimpleDateFormat (which is mutable and must not be shared across threads).
private val TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.US).withZone(ZoneId.systemDefault())

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// Deterministic fixtures live in ui/preview/PreviewData.kt; these functions
// are never called by the app. Open this file in Android Studio to render the
// empty and populated consoles side by side.
// ---------------------------------------------------------------------------

@Preview(
    name = "Console - empty",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun ConsoleEmptyPreview() {
    PreviewScaffold {
        ConsoleScreen(
            entries = previewConsoleEmpty(),
            onBack = {},
            onClear = {},
        )
    }
}

@Preview(
    name = "Console - entries",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun ConsoleEntriesPreview() {
    PreviewScaffold {
        ConsoleScreen(
            entries = previewConsoleEntries(),
            onBack = {},
            onClear = {},
        )
    }
}
