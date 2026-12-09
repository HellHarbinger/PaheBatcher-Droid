package com.pahebatcher.app.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.pahebatcher.app.ui.mapper.PosterUiState

/**
 * R-1 — the ONE reusable poster component (Home rows, Details hero,
 * Watchlist rows).
 *
 * Rendering is keyed on the explicit four-state [PosterUiState] contract:
 *
 * * **missing** (state 4 [PosterUiState.Placeholder], or a URL that is not
 *   loadable) → no request is made at all; the honest title-initial monogram
 *   ([PosterThumb]) renders, byte-identical to the pre-R-1 slot.
 * * **loading** (state 2) → the monogram underlay is visible until the image
 *   arrives; there is no shimmer/fake progress (AGENTS §5).
 * * **success** → the decoded bitmap paints OVER the monogram with
 *   [ContentScale.Crop] (aspect ratio preserved, slot never distorted) and
 *   crossfade disabled, so a loaded frame can never blend with the glyph.
 * * **network error / decode failure** (state 3) → Coil paints nothing and
 *   the monogram underlay is what remains — an unreachable image host degrades
 *   to the placeholder, never to a broken-image icon or a fake poster.
 * * **cancellation / lazy recycling** → Coil keys the request on the model
 *   (the URL) and cancels work when the composable leaves composition, so a
 *   recycled row can never show another item's artwork.
 *
 * Sizing: the slot is exactly [width] × [height] and Coil decodes against the
 * composable's constraints, so a list row never decodes a full-size poster.
 *
 * Semantics: the whole slot collapses to the pinned `"<title> poster"`
 * description — the glyph/image itself is never separately spoken.
 * No poster URL is ever logged (AGENTS §10).
 */
@Composable
internal fun PosterImage(
    poster: PosterUiState,
    title: String,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    monogramStyle: TextStyle = MaterialTheme.typography.titleLarge,
) {
    val url = posterUrlFor(poster)?.takeIf { isLoadablePosterUrl(it) }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            // H9 — the reference borders EVERY poster slot with the 1dp
            // `divider` hairline and clips it `rounded-xs`
            // (`home_search_results/code.html:409`, details `:387`,
            // watchlist `:420`): the clip also keeps a loaded bitmap's
            // corners round instead of square.
            .clip(StitchShape.xs)
            // The §21.1 contract: one node, `"<title> poster"`, for every state.
            .clearAndSetSemantics { contentDescription = "$title poster" },
    ) {
        if (url == null) {
            // Missing / invalid-URL state — no request is ever issued.
            PosterThumb(
                title = title,
                width = width,
                height = height,
                monogramStyle = monogramStyle,
            )
        } else {
            // Underlay: visible while loading and when the load fails.
            PosterThumb(
                title = title,
                width = width,
                height = height,
                monogramStyle = monogramStyle,
            )
            val context = LocalContext.current
            val density = LocalDensity.current
            val request = remember(url, width, height) {
                ImageRequest.Builder(context)
                    .data(url)
                    // Bounded decode: a 1000×1500 source never becomes a
                    // full-size bitmap inside an 80×112 list slot.
                    .size(
                        width = with(density) { width.roundToPx() },
                        height = with(density) { height.roundToPx() },
                    )
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                // The container carries the semantics; the image is decorative.
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        // Drawn LAST so the hairline survives a loaded bitmap (the monogram's
        // own stroke sits underneath the image). Same colour, width and shape
        // as [PosterThumb]'s, so the fallback state is pixel-unchanged.
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, StitchShape.xs),
        )
    }
}

/** The URL a four-state payload carries, or `null` for the placeholder state. */
internal fun posterUrlFor(poster: PosterUiState): String? = when (poster) {
    is PosterUiState.Available -> poster.posterUrl
    is PosterUiState.Loading -> poster.posterUrl
    is PosterUiState.Failed -> poster.posterUrl
    is PosterUiState.Placeholder -> null
}

/**
 * Only real http(s) poster URLs are requested — anything else (blank, a
 * scheme the source should never send, a truncated value) is treated as
 * "no poster" instead of handing Coil something it would try to resolve.
 */
internal fun isLoadablePosterUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
}
