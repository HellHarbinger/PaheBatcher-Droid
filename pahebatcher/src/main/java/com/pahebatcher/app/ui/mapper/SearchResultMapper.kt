package com.pahebatcher.app.ui.mapper

import androidx.compose.runtime.Immutable
import com.pahebatcher.app.domain.model.AnimeStatus

/**
 * Pure mapper: parser search result → immutable search-row UI model
 * (PHASE11_ARCHITECTURE_V2 §14, §15).
 *
 * Whitelist matches `AnimePaheParser.parseSearchResults` exactly — the fields the
 * Python TUI renders (session / title / type / year / episodes / score) plus the
 * R-1/R-2 fields this milestone added to the parser (`poster`, `status`). Nothing
 * is invented:
 *
 * - Optional fields that the parser fills with `0` / `""` defaults map to `null`
 *   so the composable renders the field or NOTHING (never a fake `0` year or an
 *   empty label).
 * - Rows without a non-blank `session` or `title` are dropped — neither can be
 *   rendered or (Phase 13) navigated honestly.
 * - [SearchResultUi.poster] carries the PARSED URL byte-for-byte through
 *   [PosterMapper.map] (state 2 `Loading` when a URL exists, state 4
 *   `Placeholder` when it does not) — this mapper never constructs, joins or
 *   edits a URL (DECISIONS 44 / §15 rule 1). The composable loader owns the
 *   loading/error transitions over that state.
 * - [SearchResultUi.status] is `null` for an unrecognized source value
 *   ([AnimeStatus.UNKNOWN] never reaches the row).
 *
 * Lives outside composables so §36 tests exercise it directly (§13).
 */
@Immutable
data class SearchResultUi(
    /** Anime session UUID — the ID-only navigation argument for Phase 13 details. */
    val session: String,
    val title: String,
    /** `null` when the parser produced a blank value. */
    val type: String?,
    /** `null` when the parser produced `0`. */
    val year: Int?,
    /** `null` when the parser produced `0`. */
    val episodes: Int?,
    /** `null` when the parser produced a blank value. */
    val score: String?,
    /**
     * R-1 — [PosterUiState.Loading] when the source sent a poster URL,
     * [PosterUiState.Placeholder] when it did not.
     */
    val poster: PosterUiState,
    /** R-2 — source-reported airing status; `null` when absent/unrecognized. */
    val status: AnimeStatus? = null,
)

object SearchResultMapper {

    /** Map one parser row; returns `null` when the row cannot be rendered honestly. */
    fun map(raw: Map<String, Any>): SearchResultUi? {
        val session = (raw["session"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val title = (raw["title"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val posterUrl = (raw["poster"] as? String)?.takeIf { it.isNotBlank() }
        return SearchResultUi(
            session = session,
            title = title,
            type = (raw["type"] as? String)?.takeIf { it.isNotBlank() },
            year = (raw["year"] as? Int)?.takeIf { it > 0 },
            episodes = (raw["episodes"] as? Int)?.takeIf { it > 0 },
            score = (raw["score"] as? String)?.takeIf { it.isNotBlank() },
            poster = PosterMapper.map(posterUrl, title, PosterLoadStatus.NONE),
            status = AnimeStatus.fromRaw(raw["status"] as? String)
                .takeIf { it != AnimeStatus.UNKNOWN },
        )
    }

    /** Map a result list, dropping unrenderable rows; order is preserved. */
    fun mapAll(raw: List<Map<String, Any>>): List<SearchResultUi> = raw.mapNotNull(::map)
}
