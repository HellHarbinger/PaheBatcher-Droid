package com.pahebatcher.app.ui.preview

import com.pahebatcher.app.data.local.entity.WatchlistEntity
import com.pahebatcher.app.domain.model.EpisodeInfo
import com.pahebatcher.app.domain.model.ScanProgress
import com.pahebatcher.app.domain.model.StreamInfo
import com.pahebatcher.app.domain.watchlist.WatchlistCheckResult
import com.pahebatcher.app.domain.watchlist.WatchlistCheckStatus
import com.pahebatcher.app.logging.LogEntry
import com.pahebatcher.app.logging.LogLevel
import com.pahebatcher.app.ui.details.AnimeDetailsUiState
import com.pahebatcher.app.ui.downloads.DownloadsUiState
import com.pahebatcher.app.ui.home.SearchUiState
import com.pahebatcher.app.ui.mapper.DownloadRowActions
import com.pahebatcher.app.ui.mapper.DownloadRowUi
import com.pahebatcher.app.ui.mapper.DownloadUserConcept
import com.pahebatcher.app.ui.mapper.PosterUiState
import com.pahebatcher.app.ui.mapper.SearchResultUi
import com.pahebatcher.app.ui.player.PlayerLifecycle
import com.pahebatcher.app.ui.player.PlayerUiState
import com.pahebatcher.app.ui.sessions.SessionRowUi
import com.pahebatcher.app.ui.sessions.SessionsUiState
import com.pahebatcher.app.ui.settings.NotificationPermissionUiState
import com.pahebatcher.app.ui.settings.SettingsUiState
import com.pahebatcher.app.ui.watchlist.WatchlistUiState

/*
 * PREVIEW-ONLY FIXTURES - NEVER CALLED BY PRODUCTION CODE.
 *
 * Every symbol in this file exists solely so the `@Preview` functions
 * co-located at the bottom of each Screen.kt can compose a screen without a
 * ViewModel, a database, a repository or the network (AGENTS 4: the screens
 * are stateless and receive UI state + lambdas only - which is exactly what
 * makes them previewable at all).
 *
 * House rules for this file (DECISIONS 173):
 *
 *  - DETERMINISTIC: no randomness, no coroutines, no Android types. The same
 *    call always yields the same state, so a rendered preview is reproducible
 *    and an instrumentation render test is assertable. The single deliberate
 *    exception is [previewWatchlistEntry], whose relative-time label is
 *    derived from the wall clock so the RENDERED text stays stable.
 *  - ISOLATED: nothing here reads production singletons, DataStore, Room,
 *    BuildConfig or the network. It is plain data construction.
 *  - HONEST CONTENT (task §3.4): titles, episode names, statuses and metadata
 *    are PLAUSIBLE but entirely fictional - no real AnimePahe title, session id
 *    or error string is reproduced, and no value is copied from a live
 *    response. The only URL-shaped value is `https://example.invalid/...`,
 *    the IANA reserved documentation TLD that can never resolve, and it is
 *    never rendered as a link (`EpisodeInfo.playUrl` is metadata the screen
 *    does not display). Messages that stand in for failures are prefixed
 *    `Preview` so a fixture can never be mistaken for a captured real error.
 *  - `internal` on purpose: these are not API. A production (non-preview)
 *    reference to any symbol here would be a defect; the Phase 8 scope audit
 *    greps for exactly that.
 *
 * The fixtures intentionally exercise the states each screen must render
 * honestly: empty, loading, populated, error and offline.
 */

// ---------------------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------------------

/**
 * The one fictional series most fixtures show, so the previews read as a real
 * session rather than as placeholder text. Deliberately not a real title.
 */
private const val PREVIEW_ANIME = "Ashen Horizon"

/** A second, longer title used where row wrapping actually matters. */
private const val PREVIEW_ANIME_LONG = "The Chronicle of the Wandering Alchemist"

/**
 * Twelve distinct episode names, cycled by [previewEpisodes]. Twelve is the
 * fixture's default episode count, so the default listing never repeats a
 * title - a repeat would read as a bug rather than as a fixture.
 */
private val PREVIEW_EPISODE_TITLES = listOf(
    "Before the Gate",
    "Ash and Lantern",
    "The Wandering Road",
    "A Nameless Vow",
    "Winter's Ledger",
    "The Second Blade",
    "Where the River Turns",
    "Last Light Over the Plains",
    "An Unsent Letter",
    "The Hollow Watchtower",
    "Salt, Iron and Rain",
    "Nothing Left to Carry",
)

/**
 * Synthetic episode numbers for the Details screen.
 *
 * [EpisodeInfo] carries no default values, so every field is stated. The
 * alternating audio mirrors how the real listing interleaves SUB/DUB rows.
 */
internal fun previewEpisodes(count: Int = 12): List<EpisodeInfo> =
    (1..count).map { n ->
        EpisodeInfo(
            number = n.toFloat(),
            session = "preview-episode-session-$n",
            title = PREVIEW_EPISODE_TITLES[(n - 1) % PREVIEW_EPISODE_TITLES.size],
            fansub = "PreviewSub",
            audio = if (n % 2 == 0) "eng" else "jpn",
            // RFC 2606 reserved TLD: structurally a URL, practically unresolvable.
            playUrl = "https://example.invalid/play/preview/anime/$n",
        )
    }

/** The single episode a resolution preview is anchored on. */
internal fun previewEpisode(number: Float = 1f): EpisodeInfo =
    previewEpisodes().firstOrNull { it.number == number }
        ?: EpisodeInfo(
            number = number,
            session = "preview-episode-session-$number",
            title = PREVIEW_EPISODE_TITLES[0],
            fansub = "PreviewSub",
            audio = "jpn",
            playUrl = "https://example.invalid/play/preview/anime/$number",
        )

// ---------------------------------------------------------------------------
// Home / Search
// ---------------------------------------------------------------------------

/** Four fictional results covering long, short, and fully-null metadata. */
internal fun previewSearchResults(): List<SearchResultUi> = listOf(
    previewSearchResult(
        session = "preview-session-alpha",
        title = PREVIEW_ANIME,
        type = "TV",
        year = 2023,
        episodes = 12,
        score = "8.1",
    ),
    previewSearchResult(
        session = "preview-session-beta",
        title = PREVIEW_ANIME_LONG,
        type = "TV",
        year = 2019,
        episodes = 26,
        score = "9.0",
    ),
    previewSearchResult(
        session = "preview-session-gamma",
        title = "Glasswing",
        type = null,
        year = null,
        episodes = null,
        score = null,
    ),
    previewSearchResult(
        session = "preview-session-delta",
        title = "Quiet Harbour, Long Winter",
        type = "Movie",
        year = 2021,
        episodes = 1,
        score = "7.4",
    ),
)

private fun previewSearchResult(
    session: String,
    title: String,
    type: String?,
    year: Int?,
    episodes: Int?,
    score: String?,
): SearchResultUi = SearchResultUi(
    session = session,
    title = title,
    type = type,
    year = year,
    episodes = episodes,
    score = score,
    // Phase 11 renders state 4 everywhere - there is no verified poster source.
    poster = PosterUiState.Placeholder(title),
)

/** Blank query + no error == the first-launch surface. */
internal fun previewFirstLaunchState(): SearchUiState = SearchUiState()

/** Query typed, request in flight: the querying row + skeleton list. */
internal fun previewSearchingState(): SearchUiState = SearchUiState(
    query = "preview",
    loading = true,
)

/** Query typed with a populated result set. */
internal fun previewResultsState(): SearchUiState = SearchUiState(
    query = "preview",
    results = previewSearchResults(),
)

/** Query typed with an honest failure message from the repository. */
internal fun previewSearchErrorState(): SearchUiState = SearchUiState(
    query = "preview",
    error = "Preview search failure - the host could not be reached.",
)

/**
 * Query typed, request settled, zero matches - the `SearchEmptyCard` branch.
 * Distinct from [previewFirstLaunchState]: `firstLaunch` is gated on a BLANK
 * query, so an empty result set needs a non-blank query with no error.
 */
internal fun previewEmptyResultsState(): SearchUiState = SearchUiState(
    query = "preview with no matches",
    results = emptyList(),
    loading = false,
)

/**
 * The offline indication (97.2). The query stays blank so the banner is shown
 * alongside the first-launch surface rather than being conflated with a search.
 */
internal fun previewOfflineState(): SearchUiState = SearchUiState(offline = true)

// ---------------------------------------------------------------------------
// Anime details (+ batch + resolution)
// ---------------------------------------------------------------------------

/** The resolved M3U8 the resolver would hand back - never fetched in a preview. */
internal fun previewStream(): StreamInfo = StreamInfo(
    url = "https://example.invalid/preview/master.m3u8",
    userAgent = "PreviewUserAgent",
    referer = "https://example.invalid/",
    title = "$PREVIEW_ANIME - Episode 1",
    audio = "jpn",
    fansub = "PreviewSub",
)

/** Catalogue still scanning: the honest skeleton + spinner branch. */
internal fun previewDetailsLoadingState(): AnimeDetailsUiState = AnimeDetailsUiState(
    loading = true,
    scanProgress = ScanProgress(
        sessionIndex = 1,
        sessionCount = 2,
        page = 3,
        pagesInSession = 7,
    ),
)

/** Loaded catalogue: hero, actions and the episode list. */
internal fun previewDetailsLoadedState(): AnimeDetailsUiState = AnimeDetailsUiState(
    loading = false,
    title = PREVIEW_ANIME,
    episodes = previewEpisodes(count = 12),
    apiTotal = 12,
    perPage = 30,
    apiLastPage = 1,
    currentPage = 1,
    audioOptions = listOf("jpn", "eng"),
    selectedAudio = "jpn",
)

/** Batch selection mode with a partial selection, nothing queued yet. */
internal fun previewBatchSelectingState(): AnimeDetailsUiState =
    previewDetailsLoadedState().copy(
        batchMode = true,
        selectedNumbers = setOf(1f, 2f, 3f),
        batchRunning = false,
    )

/** Resolution stage 1: the bounded probe is running. */
internal fun previewResolutionResolvingState(): AnimeDetailsUiState =
    previewDetailsLoadedState().copy(
        selectedEpisode = previewEpisode(1f),
        resolving = true,
    )

/** Resolution stage 2: a stream really resolved, with the enqueue outcomes idle. */
internal fun previewResolutionResolvedState(): AnimeDetailsUiState =
    previewDetailsLoadedState().copy(
        selectedEpisode = previewEpisode(1f),
        resolving = false,
        resolvedStream = previewStream(),
    )

/** Resolution stage 3: the honest failure + retry. */
internal fun previewResolutionErrorState(): AnimeDetailsUiState =
    previewDetailsLoadedState().copy(
        selectedEpisode = previewEpisode(1f),
        resolving = false,
        resolutionError = "Preview resolution failure - no stream was found.",
    )

/**
 * Batch selection with two numbers re-pointed to the other audio variant -
 * the per-episode override the mockup shows as an inline chip on the row.
 * The discovered option set must be real for the selector to render, so the
 * listing carries both options exactly as the probe/release fallback does.
 */
internal fun previewBatchAudioOverrideState(): AnimeDetailsUiState =
    previewDetailsLoadedState().copy(
        batchMode = true,
        selectedNumbers = setOf(3f, 5f),
        explicitAudioOverrides = mapOf(3f to "eng", 5f to "eng"),
        selectedAudio = "jpn",
    )

// ---------------------------------------------------------------------------
// Downloads
// ---------------------------------------------------------------------------

private fun previewActions(
    cancel: Boolean = false,
    retry: Boolean = false,
    play: Boolean = false,
    pause: Boolean = false,
    resume: Boolean = false,
): DownloadRowActions = DownloadRowActions(
    cancel = cancel,
    retry = retry,
    play = play,
    pause = pause,
    resume = resume,
)

/**
 * One immutable dashboard row. The action flags mirror the A17.1 matrix the
 * mapper produces for the matching concept, so a preview can never advertise a
 * control the engine would reject.
 */
internal fun previewDownloadRow(
    episodeId: String,
    title: String,
    episodeNumber: Float,
    concept: DownloadUserConcept,
    subLabel: String? = null,
    errorMessage: String? = null,
    downloadedBytes: Long = 0L,
    speedBps: Long? = null,
    etaSeconds: Long? = null,
    completedSegments: Int = 0,
    totalSegments: Int? = null,
    progressPercent: Int? = null,
    audio: String = "jpn",
): DownloadRowUi = DownloadRowUi(
    episodeId = episodeId,
    title = title,
    episodeNumber = episodeNumber,
    concept = concept,
    subLabel = subLabel,
    retryCount = 0,
    errorMessage = errorMessage,
    downloadedBytes = downloadedBytes,
    speedBps = speedBps,
    etaSeconds = etaSeconds,
    completedSegments = completedSegments,
    totalSegments = totalSegments,
    progressPercent = progressPercent,
    actions = when (concept) {
        DownloadUserConcept.QUEUED -> previewActions(cancel = true)
        DownloadUserConcept.DOWNLOADING -> previewActions(cancel = true, pause = true)
        DownloadUserConcept.ASSEMBLING -> previewActions(cancel = true)
        DownloadUserConcept.COMPLETED -> previewActions(play = true)
        DownloadUserConcept.FAILED -> previewActions(retry = true)
        DownloadUserConcept.CANCELLED -> previewActions(retry = true)
        DownloadUserConcept.PAUSED -> previewActions(cancel = true, resume = true)
    },
    audio = audio,
)

internal fun previewDownloadsEmptyState(): DownloadsUiState = DownloadsUiState(
    rows = emptyList(),
    isLoading = false,
)

/** In-flight rows: queued, downloading (with real telemetry) and assembling. */
internal fun previewDownloadsActiveState(): DownloadsUiState = DownloadsUiState(
    isLoading = false,
    rows = listOf(
        previewDownloadRow(
            episodeId = "preview-1-jpn",
            title = PREVIEW_ANIME,
            episodeNumber = 1f,
            concept = DownloadUserConcept.QUEUED,
        ),
        previewDownloadRow(
            episodeId = "preview-2-jpn",
            title = PREVIEW_ANIME,
            episodeNumber = 2f,
            concept = DownloadUserConcept.DOWNLOADING,
            downloadedBytes = 52_428_800L,
            speedBps = 2_621_440L,
            etaSeconds = 95L,
            completedSegments = 18,
            totalSegments = 42,
            progressPercent = 43,
        ),
        previewDownloadRow(
            episodeId = "preview-3-jpn",
            title = PREVIEW_ANIME,
            episodeNumber = 3f,
            concept = DownloadUserConcept.ASSEMBLING,
            downloadedBytes = 104_857_600L,
            completedSegments = 42,
            totalSegments = 42,
            progressPercent = 100,
            audio = "eng",
        ),
    ),
)

/** Terminal rows: a completed episode (play) and a paused one (resume). */
internal fun previewDownloadsCompletedState(): DownloadsUiState = DownloadsUiState(
    isLoading = false,
    rows = listOf(
        previewDownloadRow(
            episodeId = "preview-1-jpn",
            title = PREVIEW_ANIME,
            episodeNumber = 1f,
            concept = DownloadUserConcept.COMPLETED,
            downloadedBytes = 104_857_600L,
            completedSegments = 42,
            totalSegments = 42,
            progressPercent = 100,
        ),
        previewDownloadRow(
            episodeId = "preview-2-eng",
            title = PREVIEW_ANIME,
            episodeNumber = 2f,
            concept = DownloadUserConcept.COMPLETED,
            downloadedBytes = 98_568_448L,
            completedSegments = 40,
            totalSegments = 40,
            progressPercent = 100,
            audio = "eng",
        ),
        previewDownloadRow(
            episodeId = "preview-3-jpn",
            title = PREVIEW_ANIME,
            episodeNumber = 3f,
            concept = DownloadUserConcept.PAUSED,
            downloadedBytes = 41_943_040L,
            completedSegments = 12,
            totalSegments = 42,
            progressPercent = 29,
        ),
    ),
)

/** A terminal failure carrying its real, human-readable reason. */
internal fun previewDownloadsFailedState(): DownloadsUiState = DownloadsUiState(
    isLoading = false,
    rows = listOf(
        previewDownloadRow(
            episodeId = "preview-1-jpn",
            title = PREVIEW_ANIME,
            episodeNumber = 1f,
            concept = DownloadUserConcept.FAILED,
            errorMessage = "Preview failure - the segment could not be fetched.",
            downloadedBytes = 12_582_912L,
            completedSegments = 4,
            totalSegments = 42,
            progressPercent = 9,
        ),
        previewDownloadRow(
            episodeId = "preview-2-jpn",
            title = PREVIEW_ANIME,
            episodeNumber = 2f,
            concept = DownloadUserConcept.CANCELLED,
            downloadedBytes = 0L,
        ),
    ),
)

// ---------------------------------------------------------------------------
// Watchlist
// ---------------------------------------------------------------------------

internal fun previewWatchlistEntry(
    sessionId: String,
    title: String,
    audioLang: String = "any",
): WatchlistEntity = WatchlistEntity(
    sessionId = sessionId,
    url = "https://example.invalid/anime/$sessionId",
    animeSession = sessionId,
    host = "example.invalid",
    title = title,
    quality = 1080,
    audioLang = audioLang,
    outputDir = "/storage/emulated/0/Preview",
    maxParallel = 3,
    hlsWorkers = 4,
    keepTemp = false,
    autoRetry = 3,
    addedAt = System.currentTimeMillis() - 7 * 24 * 3_600_000L,
    // Relative labels are rendered against the wall clock (formatCheckedAt), so
    // the fixture stores "four minutes ago" to keep the DISPLAYED string stable
    // at "4m ago" - the one place where determinism is defined as the rendered
    // text rather than the raw epoch.
    lastCheckedAt = System.currentTimeMillis() - 4 * 60_000L,
)

internal fun previewWatchlistEmptyState(): WatchlistUiState = WatchlistUiState(
    entries = emptyList(),
    urlInput = "",
)

/** Two tracked titles, one already checked and one freshly queued. */
internal fun previewWatchlistPopulatedState(): WatchlistUiState {
    val first = previewWatchlistEntry("preview-session-alpha", PREVIEW_ANIME)
    val second = previewWatchlistEntry("preview-session-beta", PREVIEW_ANIME_LONG)
    return WatchlistUiState(
        entries = listOf(first, second),
        results = mapOf(
            first.sessionId to WatchlistCheckResult(
                sessionId = first.sessionId,
                title = first.title,
                status = WatchlistCheckStatus.UP_TO_DATE,
                episodesTotal = 12,
            ),
            second.sessionId to WatchlistCheckResult(
                sessionId = second.sessionId,
                title = second.title,
                status = WatchlistCheckStatus.NEW_EPISODES,
                episodesTotal = 26,
                newEpisodes = 3,
                queued = 3,
            ),
        ),
        urlInput = "",
    )
}

// ---------------------------------------------------------------------------
// Sessions
// ---------------------------------------------------------------------------

internal fun previewSessionRow(
    sessionId: String,
    title: String,
    completed: Int,
    incomplete: Int,
    displayState: String,
): SessionRowUi = SessionRowUi(
    sessionId = sessionId,
    resumeSession = sessionId,
    title = title,
    url = "https://example.invalid/anime/$sessionId",
    qualityLabel = "1080P",
    audioLang = "jpn",
    episodeCount = completed + incomplete,
    completedEpisodes = completed,
    incompleteEpisodes = incomplete,
    completedSegments = completed * 42,
    totalSegments = (completed + incomplete) * 42,
    segmentPercent = if (completed + incomplete == 0) null else {
        (completed * 100) / (completed + incomplete)
    },
    cacheBytes = 104_857_600L,
    displayState = displayState,
    cancelCount = 0,
    retryCount = 0,
    pauseCount = 0,
    resumeCount = 0,
    deleteEnabled = incomplete == 0,
    deleteDisabledReason = if (incomplete == 0) {
        null
    } else {
        "Preview reason - episodes are still downloading."
    },
    tempCacheEnabled = true,
    tempCacheDisabledReason = null,
)

internal fun previewSessionsEmptyState(): SessionsUiState = SessionsUiState(
    isLoading = false,
    rows = emptyList(),
)

/** Two sessions: one running, one finished and clear-cache eligible. */
internal fun previewSessionsPopulatedState(): SessionsUiState = SessionsUiState(
    isLoading = false,
    rows = listOf(
        previewSessionRow(
            sessionId = "preview-session-alpha",
            title = PREVIEW_ANIME,
            completed = 4,
            incomplete = 8,
            displayState = "Downloading",
        ),
        previewSessionRow(
            sessionId = "preview-session-beta",
            title = PREVIEW_ANIME_LONG,
            completed = 12,
            incomplete = 0,
            displayState = "Completed",
        ),
    ),
    globalCacheBytes = 209_715_200L,
    clearAllEnabled = false,
    clearAllDisabledReason = "Preview reason - one session is still active.",
)

// ---------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------

/** Every field at its code default (dark theme, dynamic colour off). */
internal fun previewSettingsDefaultState(): SettingsUiState = SettingsUiState()

/**
 * The notification permission row is a SEPARATE projection from
 * [SettingsUiState] (a platform fact, not a DataStore flow), so it has its own
 * fixture. This is the "not yet asked" state that renders the `Allow` action.
 */
internal fun previewNotificationPermissionPromptState(): NotificationPermissionUiState =
    NotificationPermissionUiState(
        runtimeRequestApplies = true,
        granted = false,
        askedOnce = false,
    )

/**
 * The two rows that differ most from a fresh install: the enabled Console
 * entry, a flipped Wi-Fi-only toggle, and a disabled watchlist notification.
 * The permission row is supplied separately - see
 * [previewNotificationPermissionPromptState].
 */
internal fun previewSettingsPromptState(): SettingsUiState = SettingsUiState(
    showConsole = true,
    notifyWatchlist = false,
    wifiOnly = true,
)

// ---------------------------------------------------------------------------
// Console
// ---------------------------------------------------------------------------

internal fun previewLogEntry(
    sequence: Long,
    level: LogLevel,
    tag: String,
    message: String,
    throwable: String? = null,
): LogEntry = LogEntry(
    sequence = sequence,
    timestampMs = 1_700_000_000_000L + sequence * 1_000L,
    level = level,
    tag = tag,
    message = message,
    throwable = throwable,
)

internal fun previewConsoleEmpty(): List<LogEntry> = emptyList()

/** One record per severity so every Console colour is exercised at once. */
internal fun previewConsoleEntries(): List<LogEntry> = listOf(
    previewLogEntry(1, LogLevel.DEBUG, "PreviewTag", "Preview debug record"),
    previewLogEntry(2, LogLevel.INFO, "PreviewTag", "Preview info record"),
    previewLogEntry(
        3,
        LogLevel.WARN,
        "PreviewTag",
        "Preview warning record - a bounded retry is in flight.",
    ),
    previewLogEntry(
        4,
        LogLevel.ERROR,
        "PreviewTag",
        "Preview error record - the request failed.",
        throwable = "java.lang.Exception: Preview failure\n\tat preview(Source.kt:1)",
    ),
)

// ---------------------------------------------------------------------------
// Player
// ---------------------------------------------------------------------------

/**
 * `player` is ALWAYS null in a preview: layoutlib has no ExoPlayer, and a
 * preview must never construct one (AGENTS 17 - no new infrastructure to make
 * a preview work). Both player previews are therefore chosen from the two
 * branches the screen renders before it needs a real player instance:
 * the genuine-prepare spinner and the full-screen load error.
 */
internal fun previewPlayerLoadingState(): PlayerUiState = PlayerUiState(
    player = null,
    loading = true,
    title = "$PREVIEW_ANIME - Episode 1",
)

internal fun previewPlayerLoadErrorState(): PlayerUiState = PlayerUiState(
    player = null,
    loading = false,
    loadError = "Preview load failure - the playlist could not be opened.",
    title = "$PREVIEW_ANIME - Episode 1",
)

/**
 * The inert [PlayerLifecycle] a preview hands to the screen.
 *
 * [PlayerScreen] registers a lifecycle observer keyed to this token; a preview
 * never observes a real owner, so the implementation must simply accept the
 * four callbacks and do nothing. This is a preview/test double only - the
 * production implementation is owned by the ViewModel layer.
 */
internal object PreviewPlayerLifecycle : PlayerLifecycle {
    override fun onAttached(owner: Any) = Unit

    override fun onResumed(owner: Any) = Unit

    override fun onPausedBelowResumed(owner: Any) = Unit

    override fun onDetached(owner: Any, destroyedForConfigChange: Boolean) = Unit
}
