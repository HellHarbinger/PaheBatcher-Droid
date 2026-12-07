package com.pahebatcher.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import com.pahebatcher.app.support.allTexts
import com.pahebatcher.app.support.contentDescriptionsWithSuffix
import com.pahebatcher.app.ui.home.HomeScreen
import com.pahebatcher.app.ui.home.SearchUiState
import com.pahebatcher.app.ui.theme.PaheBatcherTheme

/**
 * §36-3 — Home first-use semantics (PHASE11_ARCHITECTURE_V2 §12, F-03):
 * the semantics tree contains EXACTLY the first-launch Stitch composition and
 * nothing else — no invented rows, cards, recommendations, or fake data.
 *
 * Expected text set (exact, order-insensitive) — `home_first_launch`:
 *  1. top-bar title "PaheBatcher"
 *  2. hero eyebrow "ANIMEPAHE CLIENT"
 *  3. hero headline "Discover, select, and batch-download anime."
 *  4. hero body (the queue-up-to-100 sentence)
 *  5. search placeholder "Search anime title..."
 *  6. section label "QUICK ROUTES"
 *  7-10. the two Quick-route rows (title + subtitle each)
 *  11. empty-downloads guidance "No downloads yet — downloads you start will appear here."
 *
 * Any additional text node (an invented card/row) fails the set equality; any
 * missing required element fails it too. First use has no search results, so
 * no poster slots exist and NO "<title> poster" content descriptions may appear.
 */
class HomeFirstUseSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun firstUseRendersExactlyTheMandatedComposition() {
        composeRule.setContent {
            PaheBatcherTheme {
                HomeScreen(
                    searchState = SearchUiState(),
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

        val expectedTexts = listOf(
            "PaheBatcher",
            "ANIMEPAHE CLIENT",
            "Discover, select, and batch-download anime.",
            "Search the catalogue, inspect episode lists and audio variants, and " +
                "queue up to 100 episodes in the background.",
            "Search anime title...",
            "QUICK ROUTES",
            "Watchlist",
            "Track anime URLs and check for new episodes",
            "Download & storage settings",
            "1080p default · Movies/<title>/ · Wi-Fi preferences",
            "No downloads yet — downloads you start will appear here.",
        ).sorted()

        val actualTexts = composeRule.allTexts()
        assertEquals(
            "first-use semantics tree must contain exactly the Stitch composition",
            expectedTexts,
            actualTexts.sorted(),
        )

        // The search field exists as a tagged, editable node with its hint text.
        composeRule.onNodeWithTag("search_field").assertIsDisplayed()
        // The §10.2 gear entry exists with its §21.1 content description.
        composeRule.onNodeWithContentDescription("Settings").assertIsDisplayed()
        // The empty-downloads guidance is present (and is a real click target —
        // the navigation behavior itself is verified in NavigationTest).
        composeRule.onNodeWithTag("empty_downloads_guidance").assertIsDisplayed()
    }

    @Test
    fun firstUseHasNoPosterSlotsAtAll() {
        composeRule.setContent {
            PaheBatcherTheme {
                HomeScreen(
                    searchState = SearchUiState(),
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

        assertEquals(
            "no search results exist on first use → no poster content descriptions",
            emptyList<String>(),
            composeRule.contentDescriptionsWithSuffix(" poster"),
        )
    }
}
