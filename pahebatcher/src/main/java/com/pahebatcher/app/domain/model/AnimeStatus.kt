package com.pahebatcher.app.domain.model

/**
 * Airing status of an anime, as the source reports it on a search row
 * (R-2, audit §2.1 `status`).
 *
 * Explicit enum — never a raw string in UI state:
 *
 * * [fromRaw] is the ONLY entry point from a parsed response; it is total
 *   (never throws) and maps every unexpected / blank / null value to
 *   [UNKNOWN], so a field the source changes tomorrow degrades to "no status
 *   shown" instead of a crash or a wrong claim.
 * * [UNKNOWN] carries no display label: callers MUST render nothing for it
 *   (a fabricated status is worse than an absent one).
 * * "finished" is NEVER derived from episode counts — only the source's own
 *   string ever produces [FINISHED_AIRING].
 */
enum class AnimeStatus(
    /** Full source-faithful label (Details hero). */
    val label: String,
    /** Compact label for dense telemetry lines (Home search rows). */
    val compactLabel: String,
) {
    FINISHED_AIRING("Finished Airing", "Finished"),
    CURRENTLY_AIRING("Currently Airing", "Airing"),
    NOT_YET_AIRED("Not yet aired", "Not yet aired"),

    /**
     * The source sent something this build does not recognize (or nothing at
     * all). Renders as NO status anywhere — never the literal "Unknown".
     */
    UNKNOWN("", "");

    /** The text to render, or `null` when there is nothing honest to show. */
    fun displayLabel(compact: Boolean = false): String? {
        if (this == UNKNOWN) return null
        return if (compact) compactLabel else label
    }

    companion object {
        /**
         * Map the raw `status` string of a search row to an enum value.
         * Total function: null/blank/unexpected → [UNKNOWN].
         */
        fun fromRaw(raw: String?): AnimeStatus {
            val value = raw?.trim() ?: return UNKNOWN
            return when {
                value.isEmpty() -> UNKNOWN
                value.equals("Finished Airing", ignoreCase = true) -> FINISHED_AIRING
                value.equals("Currently Airing", ignoreCase = true) -> CURRENTLY_AIRING
                value.equals("Not yet aired", ignoreCase = true) -> NOT_YET_AIRED
                else -> UNKNOWN
            }
        }
    }
}
