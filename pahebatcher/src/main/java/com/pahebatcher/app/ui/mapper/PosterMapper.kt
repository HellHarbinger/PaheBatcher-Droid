package com.pahebatcher.app.ui.mapper

import androidx.compose.runtime.Immutable

/**
 * Poster four-state contract (PHASE11_ARCHITECTURE_V2 §15, F-15).
 *
 * Every poster slot in the UI is exactly one of four states, modeled explicitly
 * in UiState (sealed subtype + payload — not inferred ad hoc in composables) so
 * §36-12 can test all four transitions.
 *
 * Rules:
 * 1. Posters only from real parsed data — this mapper NEVER constructs, guesses,
 *    or derives a URL (no session-derived paths, no placeholder domains). An
 *    Available/Loading/Failed state can only carry a URL its caller already has
 *    from a verified, parsed source.
 * 2. The URL arrives from the R-1 parser whitelist (`poster` on a search row,
 *    persisted through the scan cache) — [Placeholder] (state 4) remains the
 *    state for every slot whose source carried no URL, and for every slot whose
 *    load fails the composable falls back to it (honest empty-state design,
 *    never fake content).
 * 3. The image loader is Coil 3 (DECISIONS 174/144-era §32 rejection lifted by
 *    the authorized R-1 dependency decision): `ui/common/PosterImage.kt`
 *    implements states 2/3/4 at runtime over the state this mapper projects.
 */
@Immutable
sealed interface PosterUiState {

    /** State 1: real poster available — actual image from a verified, parsed URL. */
    data class Available(val posterUrl: String) : PosterUiState

    /** State 2: poster loading — a verified URL has been requested by a future loader. */
    data class Loading(val posterUrl: String) : PosterUiState

    /** State 3: poster failed — load error for a verified URL. */
    data class Failed(val posterUrl: String) : PosterUiState

    /**
     * State 4: vector/title-initial placeholder — **the state for ALL poster slots
     * in Phase 11** (no verified source exists). Carries only the real title; it
     * cannot hold a URL by construction.
     */
    data class Placeholder(val title: String) : PosterUiState
}

/** Load phase of a verified poster URL (future loader states 1–3). */
enum class PosterLoadStatus {
    /** A verified URL exists but has not been requested yet → treated as [LOADING]. */
    NONE,
    LOADING,
    LOADED,
    ERROR,
}

object PosterMapper {

    /**
     * Pure mapping: [posterUrl] + [status] → one of the four states.
     *
     * - Blank/null URL → [PosterUiState.Placeholder] regardless of status — a slot
     *   with no verified source can never become states 1/2/3.
     * - The URL passes through byte-for-byte: this function never edits, joins,
     *   prefixes, or otherwise synthesizes a URL (§15 rule 1).
     */
    fun map(posterUrl: String?, title: String, status: PosterLoadStatus): PosterUiState {
        val url = posterUrl?.takeIf { it.isNotBlank() }
            ?: return PosterUiState.Placeholder(title)
        return when (status) {
            PosterLoadStatus.NONE,
            PosterLoadStatus.LOADING,
            -> PosterUiState.Loading(url)

            PosterLoadStatus.LOADED -> PosterUiState.Available(url)
            PosterLoadStatus.ERROR -> PosterUiState.Failed(url)
        }
    }

    /**
     * Production entry point: a parsed URL projects to state 2 (`Loading` —
     * requested, outcome owned by the loader composable), an absent/blank URL
     * to state 4 (`Placeholder`). The URL passes through byte-for-byte.
     */
    fun placeholderFor(title: String): PosterUiState = PosterUiState.Placeholder(title)
}
