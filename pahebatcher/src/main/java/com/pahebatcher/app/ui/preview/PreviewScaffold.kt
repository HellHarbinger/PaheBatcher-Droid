package com.pahebatcher.app.ui.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.pahebatcher.app.ui.common.LocalReduceMotionOverride
import com.pahebatcher.app.ui.theme.PaheBatcherTheme

/**
 * The single wrapper every `@Preview` in this module composes inside.
 *
 * It reproduces exactly what production puts around a screen and nothing more:
 *
 *  - [PaheBatcherTheme] at its own defaults (DARK, dynamic colour OFF) - the
 *    same call [com.pahebatcher.app.MainActivity] makes with a fresh install's
 *    `ThemeSettings.DEFAULT`, so a preview shows the real Stitch palette rather
 *    than a bare `MaterialTheme`;
 *  - a [Surface] in `colorScheme.surface`, matching the `Scaffold`'s
 *    `containerColor` in [com.pahebatcher.app.ui.navigation.AppNavHost] that
 *    every screen actually sits on.
 *
 * It deliberately does NOT reproduce the navigation host, the bottom bar, the
 * window insets or a ViewModel: a preview renders one screen in isolation, and
 * the screens are stateless precisely so that is possible (AGENTS 4).
 *
 * @param reduceMotion forced to `true` by default so a preview renders the
 * RESTING state of every sweep/skeleton deterministically - no animation clock
 * is created and layoutlib draws the same frame every time. It uses the
 * [LocalReduceMotionOverride] seam that exists for previews and tests; no
 * production code path ever provides it.
 */
@Composable
internal fun PreviewScaffold(
    reduceMotion: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalReduceMotionOverride provides reduceMotion) {
        PaheBatcherTheme {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface,
            ) {
                content()
            }
        }
    }
}
