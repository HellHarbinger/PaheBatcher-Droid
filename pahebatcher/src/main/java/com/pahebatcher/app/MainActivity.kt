package com.pahebatcher.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pahebatcher.app.di.AppViewModelFactory
import com.pahebatcher.app.domain.model.ThemeSettings
import com.pahebatcher.app.ui.common.StitchButton
import com.pahebatcher.app.ui.common.StitchShape
import com.pahebatcher.app.ui.common.StitchSpacing
import com.pahebatcher.app.ui.navigation.AppNavHost
import com.pahebatcher.app.ui.navigation.PlayerMode
import com.pahebatcher.app.ui.navigation.PlayerTarget
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.sessionprompt.SessionRefreshPromptState
import com.pahebatcher.app.ui.sessionprompt.SessionRefreshViewModel
import com.pahebatcher.app.ui.theme.PaheBatcherTheme
import com.pahebatcher.app.ui.theme.StitchTonal
import com.pahebatcher.app.ui.theme.shouldUseDarkColors
import com.pahebatcher.app.ui.theme.telemetry
import com.pahebatcher.app.ui.validation.ValidationOverlayEntry
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.unit.dp

/**
 * Single-Activity shell (PHASE11_ARCHITECTURE_V2 §10/§19/§31).
 *
 * Owns:
 *  - theme + edge-to-edge bar styling (§4/§8),
 *  - the flat [AppNavHost] (single NavHost, two-tab bottom bar),
 *  - §19 `navigate_to` consumption on BOTH activity paths (cold [onCreate],
 *    warm [onNewIntent]) feeding one consume-once state the NavHost navigates
 *    from (single-top; unknown values navigate nowhere; a read value is
 *    removed from the Intent so recreation cannot re-navigate),
 *  - the debug-gated ValidationScreen overlay (§31 — not a route),
 *  - final-audit H1 (SPEC §6.10): the root session-refresh prompt, rendered
 *    above every route from the [SessionRefreshViewModel] observation of
 *    [com.pahebatcher.app.domain.session.SessionRefreshSignal].
 *
 * Test seams: [onNavigateTarget] (drives §36-5 warm/duplicate/unknown intent
 * deliveries through the exact point the real handler uses) and [navController]
 * (live back-stack assertions for §36-4/§36-5).
 */
class MainActivity : ComponentActivity() {

    /** §19.2 single ingestion result — non-null exactly once per delivered extra. */
    private val navigateTarget = MutableStateFlow<String?>(null)

    /**
     * §19.2/§36-5 test seam: the ONE entry point both the real [onNewIntent]
     * handler and instrumentation use to deliver a `navigate_to` value. The
     * NavHost's LaunchedEffect consumes it (navigation or discard) and clears it.
     */
    fun onNavigateTarget(target: String?) {
        navigateTarget.value = target
    }

    /**
     * §36-4/§36-5 test seam: the live NavHost controller, assigned via
     * [SideEffect] after every successful composition, so tests can assert the
     * actual back stack (duplicate-tap size, restoration, current route).
     */
    var navController: NavHostController? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Cold path (§19.2): read + consume the extra exactly once. Removing it
        // here means Activity recreation (rotation) re-reads nothing, while a
        // warm notification tap delivers a FRESH Intent whose extra is intact.
        onNavigateTarget(consumeNavigateTarget(intent))

        setContent {
            val appContainer = (application as PaheBatcherApplication).appContainer
            val themeSettings by appContainer.appConfig.themeSettings
                .collectAsStateWithLifecycle(initialValue = ThemeSettings.DEFAULT)
            PaheBatcherTheme(
                themeMode = themeSettings.themeMode,
                dynamicColor = themeSettings.dynamicColor,
            ) {
                // §4: bar/icon colors derive from the SELECTED scheme (not the system
                // setting) so the "space" background stays continuous — the default
                // DARK theme gets light bar icons even on a light system setting.
                val darkTheme = shouldUseDarkColors(themeSettings.themeMode)
                LaunchedEffect(darkTheme) {
                    val transparent = android.graphics.Color.TRANSPARENT
                    if (darkTheme) {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.dark(transparent),
                            navigationBarStyle = SystemBarStyle.dark(transparent),
                        )
                    } else {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.light(transparent, transparent),
                            navigationBarStyle = SystemBarStyle.light(transparent, transparent),
                        )
                    }
                }

                var showValidation by remember { mutableStateOf(false) }
                val pendingNavTarget by navigateTarget.collectAsStateWithLifecycle()
                val navController = rememberNavController()
                SideEffect { this.navController = navController }

                val viewModelFactory = remember { AppViewModelFactory(appContainer) }

                // Final-audit H1 (SPEC §6.10): the ROOT session-refresh prompt —
                // above every route, raised by the data layer's detection sites
                // through SessionRefreshSignal. Scoped to the Activity, so a
                // rotation keeps an unanswered prompt and a finished refresh is
                // never re-shown from stale state.
                val sessionPromptViewModel: SessionRefreshViewModel =
                    viewModel(factory = viewModelFactory)
                val sessionPrompt by sessionPromptViewModel.state
                    .collectAsStateWithLifecycle()
                if (sessionPrompt.visible) {
                    SessionRefreshPrompt(
                        state = sessionPrompt,
                        onDismiss = sessionPromptViewModel::dismiss,
                        onRefresh = sessionPromptViewModel::refresh,
                    )
                }

                // §31: release builds can never reach the validation overlay —
                // the only setter of showValidation is the gated lambda below.
                // A2.1 Decision 3 (NET-014): the overlay (and its spike
                // validators) now lives in the debug source set; the per-variant
                // ValidationOverlayEntry is a no-op in release.
                if (BuildConfig.DEBUG && showValidation) {
                    ValidationOverlayEntry.Content(onBack = { showValidation = false })
                } else {
                    AppNavHost(
                        navController = navController,
                        viewModelFactory = viewModelFactory,
                        pendingNavTarget = pendingNavTarget,
                        onNavTargetConsumed = { onNavigateTarget(null) },
                        onOpenValidation = { if (BuildConfig.DEBUG) showValidation = true },
                    )
                }
            }
        }
    }

    /** Warm path (§19.2): same single ingestion point as the cold path. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        onNavigateTarget(consumeNavigateTarget(intent))
    }

    /**
     * Reads the §19 routing extra and REMOVES it (consume-once): a recreated
     * Activity holds the same Intent instance, so rotation never re-navigates;
     * unknown values are returned as-is and discarded by the NavHost without
     * navigation or crash (§19.1).
     */
    private fun consumeNavigateTarget(intent: Intent?): String? {
        val target = intent?.getStringExtra(EXTRA_NAVIGATE_TO) ?: return null
        intent.removeExtra(EXTRA_NAVIGATE_TO)
        return target
    }

    companion object {
        /** Exact extra name attached by DownloadNotificationManager (§19). */
        const val EXTRA_NAVIGATE_TO = "navigate_to"

        /**
         * `Replace file` (DECISIONS 152): the §19 routing prefix for the
         * confirmation flow, `replace:<episodeId>`.
         *
         * Encoded as a single string on the same §19 contract the player target
         * uses (`player:<episodeId>:<mode>` since AQR-138) so it travels the one
         * navigation contract every other notification target
         * already uses — no new intent mechanism, no second deep-link parser.
         * The string is the WHOLE command: it identifies which episode's
         * confirmation to open and nothing else, so it can never carry — or
         * be mistaken for — something destructive.
         */
        const val NAV_TARGET_REPLACE_PREFIX = "replace:"

        /** Builds the §19 target for episode [episodeId]'s confirmation. */
        fun replaceTarget(episodeId: String): String = NAV_TARGET_REPLACE_PREFIX + episodeId

        /** Media-session activity request code (§7); numeric value pinned by `MediaSessionLifecycleTest`. */
        const val MEDIA_SESSION_REQUEST_CODE = -9002

        /**
         * Creates the session activity PendingIntent for
         * MediaSession.setSessionActivity. Encodes the player target as
         * "player:<episodeId>:<mode>" ([com.pahebatcher.app.ui.navigation.PlayerTarget],
         * AQR-138) so MainActivity's single-string navigation contract
         * (EXTRA_NAVIGATE_TO) can route it to PlayerRoute(episodeId, mode): a
         * media notification posted for a STREAM session re-opens STREAM, one
         * posted for a DOWNLOAD session re-opens DOWNLOAD. The mode is always
         * explicit here — no notification target relies on the route's implicit
         * default.
         * Request code is [MEDIA_SESSION_REQUEST_CODE] (-9002), disjoint from the
         * watchlist namespace (-9001: `WATCHLIST_NOTIFICATION_ID`, reused as its
         * content-intent request code), batch-content (-9003), and the masked
         * hashCode-derived progress codes (`DownloadNotificationManager.requestCodeFor`).
         * (The batch-failure NOTIFICATION id also reads -9002 — a notification id
         * and an activity request code are separate namespaces; PB-001/AQR-057.)
         */
        fun createSessionActivityIntent(
            context: Context,
            episodeId: String?,
            mode: PlayerMode,
        ): android.app.PendingIntent {
            val target = episodeId?.let { PlayerTarget.encode(it, mode) } ?: ""
            val intent = Intent(
                context,
                MainActivity::class.java
            ).apply {
                putExtra(EXTRA_NAVIGATE_TO, target)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return android.app.PendingIntent.getActivity(
                context,
                MEDIA_SESSION_REQUEST_CODE,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MainActivityPreview() {
    PaheBatcherTheme {
        androidx.compose.material3.Text("PaheBatcher")
    }
}

/**
 * The ROOT session-refresh prompt (SPEC §6.10 / DECISIONS H1), extracted
 * verbatim from [onCreate]'s `setContent` so the state it renders can be
 * previewed in Android Studio.
 *
 * This is a presentation-only extraction: the composable receives the state
 * and the two ViewModel actions it already received inline, the emitted tree
 * (including the `session_refresh_prompt` test tag) is byte-for-byte the one
 * that was inside `setContent`, and no behaviour, string or callback changed.
 * The extraction exists solely so `SessionRefreshPromptPreview` can compose it
 * without an Activity, a ViewModel or the DI graph.
 */
@Composable
private fun SessionRefreshPrompt(
    state: SessionRefreshPromptState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
) {
    // session_recovery_offline (H1): surface-2 card with a
    // primary-30 hairline, primary-20 glyph circle, headline +
    // honest body, a surface-3 reason row carrying the REAL
    // detection reason, and the two existing VM actions.
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .testTag("session_refresh_prompt")
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = StitchShape.lg,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .border(
                        1.dp,
                        StitchTonal.Primary30,
                        StitchShape.lg,
                    )
                    .padding(StitchSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(StitchSpacing.md),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(StitchSpacing.lg)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(StitchTonal.Primary20),
                        contentAlignment = Alignment.Center,
                    ) {
                        // mockup `security_update_warning` →
                        // core `Warning` (core-only icon policy)
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = StitchTonal.Primary80,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(StitchSpacing.xs)) {
                        Text(
                            text = "Refresh session",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "The WebView session for AnimePahe is no " +
                                "longer valid, so requests are failing. Refresh " +
                                "it to continue browsing and downloading.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                state.error?.let { reason ->
                    Surface(
                        shape = StitchShape.sm,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = "Reason: $reason",
                            style = MaterialTheme.telemetry.small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                horizontal = StitchSpacing.lg,
                                vertical = StitchSpacing.sm,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StitchButton(
                        text = "Not now",
                        onClick = onDismiss,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StitchButton(
                        text = if (state.refreshing) "Refreshing…" else "Refresh now",
                        onClick = onRefresh,
                        enabled = !state.refreshing,
                    )
                }
            }
        }
    }
}

/**
 * The recovery state the Offline/Recovery preview row asks for: the prompt
 * with the REAL detection reason it would carry, over the production theme.
 * Fixture-only - no signal is raised and no refresh is attempted.
 */
@Preview(
    name = "Offline / Recovery - session refresh prompt",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun SessionRefreshPromptPreview() {
    PreviewScaffold {
        SessionRefreshPrompt(
            state = SessionRefreshPromptState(
                visible = true,
                refreshing = false,
                error = "Preview reason - the WebView session expired.",
            ),
            onDismiss = {},
            onRefresh = {},
        )
    }
}
