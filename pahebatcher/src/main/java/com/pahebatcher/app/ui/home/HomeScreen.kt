package com.pahebatcher.app.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import com.pahebatcher.app.ui.common.OfflineBanner
import com.pahebatcher.app.ui.common.PosterImage
import com.pahebatcher.app.ui.common.SectionLabel
import com.pahebatcher.app.ui.common.SkeletonBar
import com.pahebatcher.app.ui.common.StitchCard
import com.pahebatcher.app.ui.common.StitchIcons
import com.pahebatcher.app.ui.common.StitchShape
import com.pahebatcher.app.ui.common.StitchSpacing
import com.pahebatcher.app.ui.common.StitchTopBar
import com.pahebatcher.app.ui.common.SweepTrack
import com.pahebatcher.app.ui.common.TelemetrySmall
import com.pahebatcher.app.ui.common.skeletonPulse
import com.pahebatcher.app.ui.mapper.SearchResultUi
import com.pahebatcher.app.ui.preview.PreviewScaffold
import com.pahebatcher.app.ui.preview.previewEmptyResultsState
import com.pahebatcher.app.ui.preview.previewFirstLaunchState
import com.pahebatcher.app.ui.preview.previewOfflineState
import com.pahebatcher.app.ui.preview.previewResultsState
import com.pahebatcher.app.ui.preview.previewSearchErrorState
import com.pahebatcher.app.ui.preview.previewSearchingState
import com.pahebatcher.app.ui.theme.StitchTonal
import java.util.Locale

/**
 * Home / Search — the Stitch `home_first_launch`, `home_search_results` and
 * `home_search_loading_errors` compositions.
 *
 * Layout contract (mockup):
 *
 *  - 56dp brand top bar (PaheBatcher + the watchlist / settings icon actions).
 *  - First launch: hero (eyebrow / headline / body) above the 48dp search form,
 *    with the Quick-routes card and the honest empty-downloads guidance pinned
 *    to the bottom of the content area (`justify-between` in the mockup).
 *  - Any active query: the same search form followed by exactly one state —
 *    querying (sweep + skeleton), results (count header + cards), failure
 *    (error card + Retry) or the no-match card.
 *
 * Stateless (AGENTS §4): receives [SearchUiState] + lambdas only. Every string
 * shown here is either the approved mockup copy or a real ViewModel message.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    searchState: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onRetrySearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    /** Anime details destination: receives the tapped row's session UUID (11.5E-2). */
    onOpenDetails: (String) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Watchlist destination pushed from the top bar (§10.2 — never a bottom
     * tab). Defaults to a no-op so existing fixtures compile; production
     * wiring lives in [com.pahebatcher.app.ui.navigation.AppNavHost].
     */
    onOpenWatchlist: () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var searchFocused by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val query = searchState.query
    val results = searchState.results
    val error = searchState.error
    val loading = searchState.loading
    val queryActive = query.isNotBlank()
    // Blank query + no failure == the mockup's first-launch surface.
    val firstLaunch = !queryActive && error == null

    /** Clears the field's focus (hiding the IME) before handing off elsewhere. */
    fun clearSearchFocus() {
        if (searchFocused) {
            focusManager.clearFocus()
            searchFocused = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_root")
            // Long-press entry to ValidationScreen (§10.3) — the BuildConfig.DEBUG
            // gate lives at the MainActivity handler (§31).
            .combinedClickable(onClick = {}, onLongClick = onLongPress),
    ) {
        StitchTopBar(
            title = "PaheBatcher",
            brand = true,
            actions = {
                // §10.2: the watchlist entry is pushed from this top-bar action
                // (never a bottom tab) — 48dp target, real CD.
                IconButton(
                    onClick = onOpenWatchlist,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_watchlist"),
                ) {
                    Icon(
                        imageVector = StitchIcons.Bookmarks,
                        contentDescription = "Watchlist",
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

        // Home/Search is network-dependent — the honest offline indication,
        // driven purely by ViewModel UiState.
        if (searchState.offline) {
            OfflineBanner()
        }

        // -----------------------------------------------------------------
        // Single scroll container shared by EVERY state. The search form is
        // composed from exactly one source position: state changes add or
        // remove siblings around it, which Compose recovers by source-key
        // matching, so the field — and its focus/IME — survives typing and
        // submission (SearchImeTest).
        // -----------------------------------------------------------------
        val resultsState = results.isNotEmpty()
        val queryingState = loading && results.isEmpty()
        // Mockup `aria-busy` on the form — never while a failure is shown.
        val formBusy = loading && error == null

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(
                    horizontal = StitchSpacing.lg,
                    vertical = if (firstLaunch) StitchSpacing.xl else StitchSpacing.lg,
                ),
            // mockup first launch: `justify-between` (hero+form top, routes
            // bottom); every other state: `gap-lg`.
            verticalArrangement = if (firstLaunch) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.spacedBy(StitchSpacing.lg)
            },
        ) {
            // Mockup section 1 — stable across every state: hero (first launch
            // only), the search form at a fixed call site, then the
            // state-specific content below it.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (firstLaunch) StitchSpacing.sm else 0.dp),
                verticalArrangement = when {
                    firstLaunch -> Arrangement.spacedBy(StitchSpacing.lg)
                    resultsState -> Arrangement.spacedBy(StitchSpacing.xs)
                    queryingState -> Arrangement.spacedBy(StitchSpacing.sm)
                    else -> Arrangement.spacedBy(StitchSpacing.lg)
                },
            ) {
                if (firstLaunch) {
                    HomeHero()
                }
                HomeSearchForm(
                    query = query,
                    loading = formBusy,
                    focused = searchFocused,
                    focusRequester = focusRequester,
                    onFocus = { searchFocused = it },
                    onQueryChange = onQueryChange,
                    onSubmitSearch = onSubmitSearch,
                )
                when {
                    firstLaunch -> Unit
                    error != null -> SearchErrorCard(message = error, onRetry = onRetrySearch)
                    queryingState -> {
                        QueryingRow(query = query)
                        SearchSkeletonRow()
                    }
                    resultsState -> ResultCountRow(count = results.size, loading = loading)
                    else -> SearchEmptyCard()
                }
            }

            // Mockup section 2 — Quick routes + the honest empty-downloads
            // guidance (first launch), or the results list (`gap-md` cards).
            if (firstLaunch) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = StitchSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(StitchSpacing.md),
                ) {
                    QuickRoutes(onWatchlist = onOpenWatchlist, onSettings = onOpenSettings)
                    DownloadsGuidance(
                        onClick = {
                            clearSearchFocus()
                            onOpenDownloads()
                        },
                    )
                }
            } else if (resultsState) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(StitchSpacing.md),
                ) {
                    results.forEach { result ->
                        SearchResultCard(
                            result = result,
                            onClick = {
                                clearSearchFocus()
                                onOpenDetails(result.session)
                            },
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// First launch — hero + quick routes + guidance live in HomeScreen's single
// scroll container; this file only holds their pieces.
// ---------------------------------------------------------------------------

@Composable
private fun HomeHero() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
    ) {
        Text(
            text = HOME_EYEBROW.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = MaterialTheme.colorScheme.tertiary,
            maxLines = 1,
        )
        Text(
            text = HOME_HEADLINE,
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = HOME_BODY,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Mockup: single `rounded-md` card of two navigable rows split by a divider. */
@Composable
private fun QuickRoutes(onWatchlist: () -> Unit, onSettings: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel(HOME_QUICK_ROUTES)
        Spacer(Modifier.height(StitchSpacing.md))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StitchShape.md)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, StitchShape.md),
        ) {
            QuickRouteRow(
                icon = Icons.Filled.List,
                title = HOME_ROUTE_WATCHLIST,
                subtitle = HOME_ROUTE_WATCHLIST_SUB,
                onClick = onWatchlist,
            )
            Divider()
            QuickRouteRow(
                icon = StitchIcons.Tune,
                title = HOME_ROUTE_SETTINGS,
                subtitle = HOME_ROUTE_SETTINGS_SUB,
                onClick = onSettings,
            )
        }
    }
}

@Composable
private fun QuickRouteRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(horizontal = StitchSpacing.lg, vertical = StitchSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(StitchSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(StitchSpacing.xs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(StitchSpacing.sm))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

/** §12.4 — honest empty-downloads guidance; tapping opens the downloads tab. */
@Composable
private fun DownloadsGuidance(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(StitchShape.sm)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick, role = Role.Button)
            .testTag("empty_downloads_guidance")
            .padding(horizontal = StitchSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = StitchIcons.Download,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.width(StitchSpacing.md))
        Text(
            text = HOME_GUIDANCE,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

// ---------------------------------------------------------------------------
// Search form (48dp, mockup `searchbar-standard`)
// ---------------------------------------------------------------------------

/**
 * The mockup's search form: 48dp `surface-2` container, 20dp glyph, the field,
 * then EITHER the primary submit circle (blank query) OR the clear action
 * (query present / busy). While a request is in flight the container takes the
 * `primary-40` border and an `animate-sweep` track runs along its lower edge.
 */
@Composable
private fun HomeSearchForm(
    query: String,
    loading: Boolean,
    focused: Boolean,
    focusRequester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = when {
        loading -> StitchTonal.Primary40
        focused -> MaterialTheme.colorScheme.primary
        query.isNotEmpty() -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val glyphTint = when {
        loading -> StitchTonal.Primary80
        focused || query.isNotEmpty() -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(StitchShape.sm)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, borderColor, StitchShape.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // mockup `h-12`; `heightIn` keeps the 48dp target at 1x while
                // letting the form grow instead of clipping at large font scales.
                .heightIn(min = 48.dp)
                .padding(start = StitchSpacing.md, end = StitchSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = glyphTint,
            )
            Spacer(Modifier.width(StitchSpacing.sm))
            HomeSearchField(
                query = query,
                onQueryChange = onQueryChange,
                onSubmitSearch = onSubmitSearch,
                focusRequester = focusRequester,
                onFocus = onFocus,
                // No fillMaxHeight: inside the shared scroll container the row
                // governs the 48dp height; a filling field would explode the
                // form when measured under bounded constraints.
                modifier = Modifier.weight(1f),
            )
            if (query.isEmpty()) {
                SearchSubmitButton(onClick = onSubmitSearch)
            } else {
                SearchClearButton(onClick = { onQueryChange("") })
            }
        }
        if (loading) {
            SweepTrack(
                modifier = Modifier.fillMaxWidth(),
                height = 2.dp,
            )
        }
    }
}

@Composable
private fun HomeSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    focusRequester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onBackground,
        ),
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { onFocus(it.isFocused) }
            .testTag("search_field")
            .semantics { testTagsAsResourceId = true },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = HOME_SEARCH_PLACEHOLDER,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    innerTextField()
                }
            }
        },
    )
}

/** Mockup submit affordance: 48dp hit area around a 32dp `primary` circle. */
@Composable
private fun SearchSubmitButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(StitchShape.full)
            .clickable(onClick = onClick, role = Role.Button)
            .semantics { contentDescription = SEARCH_SUBMIT_CD },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(StitchShape.full)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

/** Mockup clear affordance — same 48dp hit area, `text-secondary` glyph. */
@Composable
private fun SearchClearButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(StitchShape.full)
            .clickable(onClick = onClick, role = Role.Button)
            .semantics { contentDescription = SEARCH_CLEAR_CD },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Active-search states
// ---------------------------------------------------------------------------

/**
 * Mockup results header — `px-xs justify-between` row under the form: the
 * honest count on the left, the `Updating` telemetry while a refresh is in
 * flight on the right.
 */
@Composable
private fun ResultCountRow(count: Int, loading: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = StitchSpacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (count == 1) {
                "1 result from AnimePahe"
            } else {
                "$count results from AnimePahe"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.width(StitchSpacing.xs))
                TelemetrySmall(
                    text = "Updating",
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

/**
 * Mockup result card: `surface-2` / `rounded-md` / `p-md`, an 80×112 poster and
 * the title + status/year/episode/score telemetry. The mockup's Japanese title
 * and synopsis lines are omitted — neither exists in the data model (§10).
 */
@Composable
private fun SearchResultCard(result: SearchResultUi, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Deterministic test seam: the row's title text is NOT unique (the
            // search FIELD holds the same query text), so a tap target that is
            // only ever a result row keeps UI tests from hitting the field.
            .testTag("search_result_row")
            .clip(StitchShape.md)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, StitchShape.md)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(StitchSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        PosterSlot(result = result)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // R-2: the source's own status leads the telemetry so "is it
            // done?" is answerable at a glance; `null` (absent/unrecognized)
            // simply renders nothing — never "Unknown" (AGENTS §5).
            val leading = listOfNotNull(
                result.status?.displayLabel(compact = true),
                result.year?.toString(),
                result.episodes?.let { "$it eps" },
            )
            // H3: the reference splits the line by token colour — everything
            // but the SCORE stays secondary, and `· 8.9` alone carries
            // `text-info` (#4DE4E8 = tertiary). Still ONE node, so the pinned
            // telemetry text contract is unchanged.
            val score = result.score
            if (result.type != null || leading.isNotEmpty() || score != null) {
                Spacer(Modifier.height(StitchSpacing.xs))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(StitchSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val type = result.type
                    if (type != null) {
                        Text(
                            text = type,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(StitchShape.xs)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = StitchSpacing.xs, vertical = 1.dp),
                        )
                    }
                    if (leading.isNotEmpty() || score != null) {
                        val line = (leading + listOfNotNull(score))
                            .joinToString(" · ", prefix = "· ")
                        val telemetry = if (score == null) {
                            AnnotatedString(line)
                        } else {
                            // The score is the LAST segment, separator included
                            // — exactly the reference's `· 8.9` span.
                            AnnotatedString.Builder(line).apply {
                                addStyle(
                                    SpanStyle(color = MaterialTheme.colorScheme.tertiary),
                                    start = line.lastIndexOf(" · ") + 1,
                                    end = line.length,
                                )
                            }.toAnnotatedString()
                        }
                        TelemetrySmall(
                            text = telemetry,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueryingRow(query: String) {
    Row(
        modifier = Modifier.padding(horizontal = StitchSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.width(StitchSpacing.xs))
        Text(
            text = "Querying AnimePahe for “$query”…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

/** Mockup skeleton row: `p-md gap-md` card with an 80×112 poster placeholder. */
@Composable
private fun SearchSkeletonRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StitchShape.md)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, StitchShape.md)
            .padding(StitchSpacing.md)
            .skeletonPulse(),
        horizontalArrangement = Arrangement.spacedBy(StitchSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(width = 80.dp, height = 112.dp)
                .clip(StitchShape.xs)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = StitchSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
        ) {
            SkeletonBar(fraction = 0.75f, height = 16.dp)
            SkeletonBar(fraction = 0.5f, height = 12.dp)
            SkeletonBar(fraction = 1f, height = 12.dp)
        }
    }
}

/**
 * Mockup failure card — `surface-2`, `border-error-30`, the real ViewModel
 * message as the body (never a fabricated one) and a Retry bound to the same
 * real failing call. [com.pahebatcher.app.ui.home.ErrorPanel] keeps the shared
 * panel used by the anime details destination unchanged.
 */
@Composable
private fun SearchErrorCard(message: String, onRetry: () -> Unit) {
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = HOME_ERROR_TITLE,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(StitchSpacing.xs))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RetryChip(onClick = onRetry)
        }
    }
}

/** Mockup Retry: `error-10` fill / `error-30` hairline / `error-80` label. */
@Composable
private fun RetryChip(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(StitchShape.sm)
            .background(StitchTonal.Error10)
            .border(1.dp, StitchTonal.Error30, StitchShape.sm)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(horizontal = StitchSpacing.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Retry",
            style = MaterialTheme.typography.labelSmall,
            color = StitchTonal.Error80,
            maxLines = 1,
        )
    }
}

@Composable
private fun SearchEmptyCard() {
    StitchCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        shape = StitchShape.md,
        contentPadding = PaddingValues(StitchSpacing.lg),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StitchSpacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = HOME_EMPTY_TITLE,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(StitchSpacing.xs))
                Text(
                    text = HOME_EMPTY_BODY,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

/**
 * Shared honest error branch — message + Retry bound to the caller's real
 * failing call. `internal` so the anime details destination reuses exactly
 * this panel rather than a second copy of it (11.5E-2).
 *
 * G8 design-system restyle: standalone instances render as the mockup failure
 * card (`surface-2` + `border-error-30`, `cloud_off`-family glyph in
 * `error-80`, honest body, the same `RetryChip` the Home error card uses —
 * never a default pill button). The resolution branch passes
 * [asCard] = false because it already sits inside `ResolutionCard` (§ no nested
 * cards); there only the content differs, the container stays the caller's.
 */
@Composable
internal fun ErrorPanel(
    message: String,
    onRetry: () -> Unit,
    asCard: Boolean = true,
) {
    if (asCard) {
        StitchCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            borderColor = StitchTonal.Error30,
            shape = StitchShape.md,
            contentPadding = PaddingValues(StitchSpacing.lg),
        ) {
            ErrorPanelContent(message = message, onRetry = onRetry)
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp),
        ) {
            ErrorPanelContent(message = message, onRetry = onRetry)
        }
    }
}

/** The panel body — identical in both containers (same text nodes, same order). */
@Composable
private fun ErrorPanelContent(message: String, onRetry: () -> Unit) {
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
    RetryChip(onClick = onRetry)
}

/**
 * §15 poster slot — rendering keyed on the explicit four-state model.
 * [PosterImage] resolves every state: states 1–3 load the real parsed URL
 * (monogram underlay while loading and on failure), state 4 renders the
 * honest title-initial monogram; the §21.1 `"<title> poster"` description
 * holds for all of them.
 */
@Composable
private fun PosterSlot(result: SearchResultUi, modifier: Modifier = Modifier) {
    PosterImage(
        poster = result.poster,
        title = result.title,
        width = 80.dp,
        height = 112.dp,
        modifier = modifier,
        monogramStyle = MaterialTheme.typography.headlineSmall,
    )
}

// ---------------------------------------------------------------------------
// Copy — the finalized mockup strings (UI copy, not fabricated data)
// ---------------------------------------------------------------------------

private const val HOME_EYEBROW = "AnimePahe Client"
private const val HOME_HEADLINE = "Discover, select, and batch-download anime."
private const val HOME_BODY =
    "Search the catalogue, inspect episode lists and audio variants, and " +
        "queue up to 100 episodes in the background."
private const val HOME_SEARCH_PLACEHOLDER = "Search anime title..."
private const val HOME_QUICK_ROUTES = "Quick routes"
private const val HOME_ROUTE_WATCHLIST = "Watchlist"
private const val HOME_ROUTE_WATCHLIST_SUB = "Track anime URLs and check for new episodes"
private const val HOME_ROUTE_SETTINGS = "Download & storage settings"
private const val HOME_ROUTE_SETTINGS_SUB = "1080p default · Movies/<title>/ · Wi-Fi preferences"
private const val HOME_GUIDANCE = "No downloads yet — downloads you start will appear here."
private const val HOME_ERROR_TITLE = "Couldn't reach AnimePahe"
private const val HOME_EMPTY_TITLE = "No matching anime found"
private const val HOME_EMPTY_BODY = "Try a shorter romaji or English title."

/** Mockup `aria-label` on the search input and its submit button. */
private const val SEARCH_SUBMIT_CD = "Search AnimePahe"
private const val SEARCH_CLEAR_CD = "Clear search"

// ---------------------------------------------------------------------------
// Android Studio previews (audit Phase 4).
//
// Deterministic fixtures live in ui/preview/PreviewData.kt; nothing here runs
// in production - these functions are never called by the app. Open this file
// in Android Studio to render each state side by side.
// ---------------------------------------------------------------------------

@Preview(
    name = "Home - first launch",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun HomeFirstLaunchPreview() {
    PreviewScaffold {
        HomeScreen(
            searchState = previewFirstLaunchState(),
            onQueryChange = {},
            onSubmitSearch = {},
            onRetrySearch = {},
            onOpenSettings = {},
            onOpenDownloads = {},
            onOpenDetails = {},
            onLongPress = {},
        )
    }
}

@Preview(
    name = "Home - searching",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun HomeSearchingPreview() {
    PreviewScaffold {
        HomeScreen(
            searchState = previewSearchingState(),
            onQueryChange = {},
            onSubmitSearch = {},
            onRetrySearch = {},
            onOpenSettings = {},
            onOpenDownloads = {},
            onOpenDetails = {},
            onLongPress = {},
        )
    }
}

@Preview(
    name = "Home - results",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun HomeResultsPreview() {
    PreviewScaffold {
        HomeScreen(
            searchState = previewResultsState(),
            onQueryChange = {},
            onSubmitSearch = {},
            onRetrySearch = {},
            onOpenSettings = {},
            onOpenDownloads = {},
            onOpenDetails = {},
            onLongPress = {},
        )
    }
}

@Preview(
    name = "Home - search error",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun HomeSearchErrorPreview() {
    PreviewScaffold {
        HomeScreen(
            searchState = previewSearchErrorState(),
            onQueryChange = {},
            onSubmitSearch = {},
            onRetrySearch = {},
            onOpenSettings = {},
            onOpenDownloads = {},
            onOpenDetails = {},
            onLongPress = {},
        )
    }
}

@Preview(
    name = "Home - empty results",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun HomeEmptyResultsPreview() {
    PreviewScaffold {
        HomeScreen(
            searchState = previewEmptyResultsState(),
            onQueryChange = {},
            onSubmitSearch = {},
            onRetrySearch = {},
            onOpenSettings = {},
            onOpenDownloads = {},
            onOpenDetails = {},
            onLongPress = {},
        )
    }
}

@Preview(
    name = "Home - offline",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
)
@Composable
internal fun HomeOfflinePreview() {
    PreviewScaffold {
        HomeScreen(
            searchState = previewOfflineState(),
            onQueryChange = {},
            onSubmitSearch = {},
            onRetrySearch = {},
            onOpenSettings = {},
            onOpenDownloads = {},
            onOpenDetails = {},
            onLongPress = {},
        )
    }
}

// The one large-font preview mandated by the task: Home is the densest
// first-contact screen (section labels, quick routes, result cards), so it is
// where a 2.0 scale would break first.
@Preview(
    name = "Home - fontScale 2.0",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
    fontScale = 2f,
)
@Composable
internal fun HomeLargeFontPreview() {
    PreviewScaffold {
        HomeScreen(
            searchState = previewResultsState(),
            onQueryChange = {},
            onSubmitSearch = {},
            onRetrySearch = {},
            onOpenSettings = {},
            onOpenDownloads = {},
            onOpenDetails = {},
            onLongPress = {},
        )
    }
}
