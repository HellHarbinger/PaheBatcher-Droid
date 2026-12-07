package com.pahebatcher.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.theme.StitchTonal

/**
 * The offline banner on the
 * network-dependent surfaces (Home/Search, Anime Details, Watchlist).
 *
 * Stateless and dumb on purpose — the ViewModel has already decided the screen
 * is [com.pahebatcher.app.data.network.NetworkStatus.OFFLINE]; this only renders
 * the honest indication. Offline-capable screens (Downloads, Player, Sessions,
 * Settings, Console — SPEC §27's own list) never call it.
 *
 * A polite live region announces the appearance/disappearance to TalkBack (V2
 * §21 / Decision 55: status changes are announced, state is text, never silent).
 *
 * Styling + copy follow the `session_recovery_offline` mockup (H2): secondary-10
 * strip, secondary-30 lower hairline, `wifi_off` glyph in secondary-80, and the
 * secondary-90 body line "Offline — local downloads remain playable".
 */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_banner")
            // DECISIONS 97.3 / Decision 55: `mergeDescendants = true` makes this
            // status block its OWN semantics node — it absorbs its Text instead of
            // being flattened into an interactive ancestor's merged node (Home's
            // long-press root is clickable, and interactive/plain nodes merge
            // differently). That scopes the polite live region to THIS message,
            // so TalkBack announces exactly the offline status — not the whole
            // screen — and keeps the node addressable by tag in the merged tree.
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            // Mockup: 1dp secondary-30 hairline on the lower edge only.
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = StitchTonal.Secondary30,
                    start = Offset(0f, size.height - stroke / 2f),
                    end = Offset(size.width, size.height - stroke / 2f),
                    strokeWidth = stroke,
                )
            },
        color = StitchTonal.Secondary10,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = StitchIcons.WifiOff,
                contentDescription = null,
                tint = StitchTonal.Secondary80,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Offline — local downloads remain playable",
                style = MaterialTheme.typography.bodyMedium,
                color = StitchTonal.Secondary90,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// The banner is a single honest strip, so its two variants cover the two ways
// it is actually seen: at the default font scale, and at the 2x accessibility
// scale where the body line must still fit without clipping. These functions
// are never called by the app.
// ---------------------------------------------------------------------------

@Preview(
    name = "Offline banner",
    showBackground = true,
    widthDp = 411,
)
@Composable
internal fun OfflineBannerPreview() {
    PreviewScaffold {
        OfflineBanner()
    }
}

@Preview(
    name = "Offline banner - fontScale 2.0",
    showBackground = true,
    widthDp = 411,
    fontScale = 2f,
)
@Composable
internal fun OfflineBannerLargeFontPreview() {
    PreviewScaffold {
        OfflineBanner()
    }
}
