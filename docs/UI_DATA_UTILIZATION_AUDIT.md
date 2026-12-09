# UI Data Utilization Audit — AnimePahe Data → Compose UI

**Date:** 2026-12-07
**Branch:** `ui-stitch-parity
**Scope:** Task §4 of the final corrective pass — trace every data source the
application actually consumes from source to screen, and classify each field
that reaches (or fails to reach) the UI.

This is an **audit and analysis** document. Per task §4.5, no API, repository,
ViewModel or navigation change was made to populate more fields; the only
recommendations marked P0/P1 are proposals for a future authorized pass.

---

## 0. Method and honesty notes

### 0.1 How the pipeline was traced

Every claim below was derived from the **actual Android source** in this
repository, not from assumptions about what AnimePahe "probably" returns:

| Layer | Files inspected |
|---|---|
| HTTP + parsing | `data/remote/HttpClient.kt`, `data/remote/parser/AnimePaheParser.kt`, `data/remote/parser/PlayPageParser.kt` |
| Repositories | `data/repository/AnimeRepository.kt`, `EpisodeRepository.kt`, `WatchlistRepository.kt`, `SessionRepository.kt`, `AudioOptionRepository.kt`, `ScanCacheRepository.kt` |
| Domain models | `domain/model/{AnimeInfo,EpisodeInfo,StreamInfo,ResolutionEntry,ScanProgress,AudioProbe,ThemeSettings}.kt` |
| Persistence | `data/local/entity/{EpisodeDownloadEntity,DownloadSessionEntity,WatchlistEntity,ScanCacheEntity,PlaybackPositionEntity}.kt` |
| UI state | `ui/home/HomeViewModel.kt`, `ui/details/AnimeDetailsViewModel.kt`, `ui/downloads/DownloadsViewModel.kt`, `ui/watchlist/WatchlistViewModel.kt`, `ui/sessions/SessionsViewModel.kt`, `ui/settings/SettingsViewModel.kt`, `ui/player/PlayerViewModel.kt` |
| Mappers | `ui/mapper/SearchResultMapper.kt`, `ui/mapper/DownloadRowMapper.kt` |
| Screens | every `ui/**/*Screen.kt` (grep of rendered fields) |
| Logging | `logging/AppLog.kt` (`LogEntry`, `LogBuffer`) |
| Python reference | `D:\pahebatcher-cli` (`scanner.py`, `tables.py`) — parity cross-check |

### 0.2 Remote response schemas — how they were verified

The application talks to **four remote sources** (§1). None of them is a
documented first-party API, and **no live request was made for this audit**
(task §4 forbids inventing fields; §8 forbids unnecessary network use).
Response-schema claims are therefore corroborated by **multiple independent
public sources**, each cited inline:

1. **The Android parser itself** — definitive for what the app *reads*.
2. **The Python reference** (`D:\pahebatcher-cli`) — definitive for parity.
3. **Independent public integrations** of the same raw endpoints (used only
   to establish which fields the endpoint *returns* beyond what we read):
   - Stremio `stremio-addon-animepahe` (zod schema over the raw
     `api?m=search` and `api?m=release` JSON),
   - `EmoFa/tsuzuki` docs (`docs/providers/animepahe.md`, "Verified live
     2026-09-15"),
   - CoorenLabs AnimePahe provider docs (example search payload),
   - `IsNoobgrammer/AnimePahe-dl_extractor` (reads `status` from the raw
     search endpoint).

Where a field's presence is only single-sourced or could not be confirmed,
the row says **E (conditionally available — verify against a live response
before implementing)**. No field below was invented to make the matrix look
complete.

---

## 1. Remote endpoints the application actually calls

| # | Endpoint | Consumed by | Purpose |
|---|---|---|---|
| R1 | `GET /api?m=search&q={query}` | `AnimeRepository.search()` | Home search, Watchlist Relink candidates, SUB/DUB variant discovery |
| R2 | `GET /api?m=release?id={session}&sort=episode_asc&page={n}` | `AnimeRepository.fetchEpisodePage()` → `EpisodeRepository` | Episode listing (Details scan), pagination meta, `anime.title` envelope |
| R3 | `GET /anime/{session}` (HTML) | `AnimeRepository.fetchTitle()` ← `EpisodeRepository:159,460` | **Title fallback only** — `<title>` extraction when the API title is missing |
| R4 | `GET /play/{animeSession}/{epSession}` (HTML) | `StreamResolverImpl` → `PlayPageParser` | Stream option buttons (kwik URLs, resolution, audio, fansub) + page title |
| R5 | HLS playlists + segments (from R4's `data-src`) | download engine / Media3 playback | Actual media transport; variant selection happens in `QualitySelector`/`AudioSelector` over **R4's** parsed options, and inside **Media3** at playback time |

Local (non-network) sources, equally in scope:

| # | Source | Consumed by |
|---|---|---|
| L1 | Room: `EpisodeDownloadEntity` | Downloads rows, resume base, session aggregates |
| L2 | Room: `DownloadSessionEntity` | Sessions rows, delete/export dialogs |
| L3 | Room: `WatchlistEntity` | Watchlist rows, check scheduling |
| L4 | Room: `ScanCacheEntity` | Instant Details load, persisted audio probe |
| L5 | Room: `PlaybackPositionEntity` | Player seek bar / resume |
| L6 | `AppConfig` / `AppContext` (DataStore) | Settings rows |
| L7 | `LogBuffer` (in-memory ring, 500 entries) | Console |
| L8 | `NetworkMonitor`, `NotificationPermissionRepository`, `AudioProbeResult`, `ScanProgress`, `EnqueueOutcome` | banners, settings rows, honesty lines |

---

## 2. Data utilization matrix

Classification key (task §4.3):
**A** available & displayed · **B** available (mapped) but not displayed ·
**C** returned but discarded before mapping · **D** locally available but not
surfaced · **E** conditionally available · **F** not available.

### 2.1 Home / Search results (R1)

Displayed per row today: `title`, `type · year · episodes · score` telemetry
line, letter-tile poster placeholder (`PosterUiState.Placeholder`), navigation
on `session`. Relink dialog additionally shows the same five fields.

| Response field | Parser (`parseSearchResults`) | Mapper/UI state | Current UI usage | Class | Potential UI usage / recommendation | Priority |
|---|---|---|---|---|---|---|
| `session` | read | `SearchResultUi.session` | row tap → Details; Relink "New session" | A | — | — |
| `title` | read | `SearchResultUi.title` | row title | A | — | — |
| `type` | read (`""` → null) | `SearchResultUi.type` | row chip `TV`/`Movie` | A | — | — |
| `year` | read (`0` → null) | `SearchResultUi.year` | row telemetry | A | — | — |
| `episodes` | read (`0` → null) | `SearchResultUi.episodes` | row telemetry `12 eps` | A | — | — |
| `score` | read (blank → null) | `SearchResultUi.score` | row telemetry + Relink | A | — | — |
| `poster` | **not read** | not mapped (always `Placeholder`) | letter tile everywhere | **C** | Real artwork on Home rows, Details hero, Watchlist rows. Multi-source confirmed (Stremio zod, CoorenLabs example, tsuzuki). Requires an image-loading decision (no image loader dependency exists today) — see §5, R-1 | **P1** |
| `status` | **not read** | not mapped | nothing | **C** | `Finished Airing` / `Currently Airing` secondary chip; on Details it answers "is this done?" — also useful to explain `episodes = 0` (airing titles) honestly | **P1** |
| `id` (numeric) | not read | not mapped | nothing | A | redundant with `session` (navigational id) — no action | — |
| `season` (single source, anikuro-api wrapper) | not read | not mapped | nothing | **E** | only if verified on the raw endpoint; Fall/Winter chip — cosmetic | P3 |

### 2.2 Anime Details — scan & episode listing (R2)

Displayed per row today: `Episode 1` number, episode `title`, `jpn · PreviewSub`
(audio + fansub), selection/override chips, pagination line
`Page 1 of 1 · 12 episodes` (from `parsePageMeta`), title hero, scan progress.

| Response field | Parser | Domain/UI state | Current UI usage | Class | Potential UI usage / recommendation | Priority |
|---|---|---|---|---|---|---|
| `data[].session` | read | `EpisodeInfo.session` | identity, resolution, relink | A | — | — |
| `data[].episode` | read | `EpisodeInfo.number` | row number, batch selection, pagination counts | A | — | — |
| `data[].title` | read (`"?"` → "") | `EpisodeInfo.title` | row second line (hidden when blank) | A | — | — |
| `data[].audio` | read + title-based SUB/DUB correction | `EpisodeInfo.audio` | audio selector, batch chips, download labels | A | — | — |
| `data[].fansub` | read | `EpisodeInfo.fansub` | row `· PreviewSub` suffix | A | — | — |
| `anime.title` (envelope) | `extractAnimeTitle` | `AnimeDetailsUiState.title` | hero + top bar | A | — | — |
| `total / per_page / current_page / last_page` | `parsePageMeta` → `ReleasePageMeta` | `apiTotal/perPage/apiLastPage/currentPage/loadedPages` | pagination line + range validation | A | — | — |
| `data[].filler` | **not read** | not mapped | nothing | **C** (schema: tsuzuki + Stremio `videosSchema`) | `FILLER` chip on the episode row so users can skip recap/filler — genuine decision value | **P2** |
| `data[].duration` | **not read** | not mapped | nothing | **C** (tsuzuki) | `24 min` on the row telemetry line; helps batch sizing | **P2** |
| `data[].snapshot` | **not read** | not mapped | nothing | **C** (Stremio `videosSchema`) | thumbnail in the episode row (image-loading dependency required — same decision as R-1) | P2 |
| `data[].edition` | **not read** | not mapped | nothing | **C**/**E** (Stremio) | e.g. `Director's Cut` label — only some anime carry it | P3 |
| `data[].episode2` | **not read** | not mapped | nothing | **C**/**E** (tsuzuki, Stremio) | multi-part episode range display (`13a–13b`) | P3 |
| `data[].created_at` | **not read** | not mapped | nothing | **C** (Stremio) | release date on row — low value in a batch tool | P3 |
| `data[].disc`, `data[].id`, `data[].anime_id` | not read | not mapped | nothing | A | transport identifiers, never user-facing — no action | — |

### 2.3 Anime Details — the anime page (R3)

`fetchTitle()` already downloads `GET /anime/{session}` HTML whenever the
Details flow needs a title fallback (`EpisodeRepository:159,460`). Only
`<title>` is extracted (`AnimePaheParser.extractTitle`).

| Page content | Read today? | Class | Potential UI usage / recommendation | Priority |
|---|---|---|---|---|
| `<title>` | yes → `EpisodeRepository` title fallback | A | — | — |
| poster / cover `<meta og:image>` + gallery images | no | **C** — the page is (already) fetched on the fallback path | Details hero artwork (pairs with R-1) | P1 |
| synopsis / description | no | **C** | collapsed `SYNOPSIS` section under the hero — the single biggest "editorial" gap the Stitch mockup itself sketches (the screen comment at `AnimeDetailsScreen.kt:452` notes the mockup's synopsis/year/score/genre chips "have no field") | **P1** |
| status / year / type (page header) | no | **C** | hero metadata row — or prefer R1's `status`/`year` (§2.1), which come from JSON and are cheaper to parse | P1 |
| genres | no | **C** | genre chips (mockup has them) — secondary, risk of clutter | P2 |
| external links (AniList/MAL meta) | no | **C**/**E** | only if a "More info" affordance is ever wanted | P3 |
| duration / rating / studio | no | **E** — single-sourced page content | only if verified against a real page | P3 |

> **Caveat (honesty):** R3 is a *fallback* path, not guaranteed on every
> scan. The cheap, always-on alternative for Details metadata is R1: the
> variant-discovery step (`discoverVariantsWithTitle`) already runs a search
> for this exact title and **discards** its `status`/`year`/`poster`/`type`
> rows after matching sessions — i.e. the metadata is fetched and dropped on
> the normal path too (§2.1 rows, class C).

### 2.4 Stream resolution (R4 + R5)

Displayed: `Stream resolved` panel with episode title, `audio · fansub`,
resolved URL text, `Stream`/`Download` actions; resolution choice via
`ResolutionEntry(resolution, kwikUrl, audio, fansub)`.

| Field | Read? | State | UI usage | Class | Potential / recommendation | Priority |
|---|---|---|---|---|---|---|
| `data-src` (kwik URL) | yes | `ResolutionEntry.kwikUrl` | resolution option → `StreamInfo.url` | A | — | — |
| `data-resolution` / `NNNp` text | yes | `ResolutionEntry.resolution` | quality chips + `QualitySelector` | A | — | — |
| `data-audio` (open set) | yes | `ResolutionEntry.audio` → `StreamInfo.audio` | audio chips, row labels | A | — | — |
| `data-fansub` | yes | `ResolutionEntry.fansub` → `StreamInfo.fansub` | resolved panel line | A | — | — |
| page `<title>` | yes (`PlayPageParser.extractTitle`) | `StreamInfo.title` | resolved panel heading | A | — | — |
| `data-av1` (codec flag on buttons) | **no** | — | nothing | **C**/**E** (tsuzuki documents `data-av1`) | `AV1` badge on the resolution chip so users know which variant they pick — codec-awareness without new endpoints | P3 |
| `edition` label on play-page buttons | **no** | — | nothing | **E** | only where present | P3 |
| master-playlist `BANDWIDTH/RESOLUTION/CODECS` | handled inside **Media3** at playback; download uses the chosen play-page entry | — | not projected into app state | **F** (as app-level data) | would require parsing the manifest into app state — not recommended; Media3 already picks correctly | — |

### 2.5 Downloads (L1 + derived)

`EpisodeDownloadEntity` → `DownloadRowMapper` → `DownloadRowUi` → row.

| Entity field | UI state | Row usage | Class | Potential / recommendation | Priority |
|---|---|---|---|---|---|
| `title` | `DownloadRowUi.title` | row title | A | — | — |
| `episodeNumber` | `episodeNumber` | row number | A | — | — |
| `state` | `concept` + `subLabel` (7-concept matrix) | status chip | A | — | — |
| `progress` (`completedSegments/totalSegments`) | `completedSegments/totalSegments/progressPercent` | progress bar | A | — | — |
| `downloadedBytes`, `speed`, `etaSeconds` | same names | bytes / speed / ETA telemetry | A | — | — |
| `retryCount`, `errorMessage` | same | retry badge / honest error line | A | — | — |
| `actions` (A17.1 matrix) | `DownloadRowActions` | Cancel/Retry/Play/Resume | A | — | — |
| `audio` | `audio` → `audioLabel` | `JPN`/`ENG`… secondary label | A | — | — |
| `fansub` | **not projected** | nothing | **D** | `· PreviewSub` suffix beside the audio label — identity data already persisted with the row | P3 |
| `createdAt` | **not projected** | nothing | **D** | "queued 3 h ago" on failed/paused rows — moderate value | P3 |
| `outputPath` / `outputUri` | not on the row (surfaced only via export flow) | nothing on row | D | row-level "exported to …" only if a real need appears | P3 |
| `episodeSession`, `playUrl`, `m3u8Url`, `userAgent`, `referer`, `segmentDir`, `replacePriorUri`, `downloadRunId` | internal | — | A | **deliberately never displayed** — expiring URLs/secrets (AGENTS §10); no action | — |

### 2.6 Sessions (L2 + derived)

`DownloadSessionEntity` + aggregates → `SessionRowUi`.

| Field | Usage | Class | Potential | Priority |
|---|---|---|---|---|
| `title` | row title | A | — | — |
| derived episode/segment counts, `segmentPercent` | `4 of 12 · 37%` telemetry | A (derived from L1) | — | — |
| `displayState`, action counts, delete/temp gates | state chip + dialogs | A | — | — |
| `qualityLabel` (`quality`), `audioLang` | shown in row metadata | A | — | — |
| `cacheBytes` (filesystem walk) | cache size + clear-cache dialog | A (derived) | — | — |
| `host` | **not projected** | **D** | only relevant for multi-host users; likely noise | P3 |
| `outputDir` | **not projected** on the row (known in Settings) | D | no action — Settings already owns it | — |
| `createdAt/updatedAt` | **not projected** | **D** | "session created …" — low value | P3 |
| delete dialog: `exportedCount`, `unexportedNames`, `temporaryBytes` | shown in confirm dialog | A | — | — |

### 2.7 Watchlist (L3 + R1 via Relink)

Displayed: title, check status line (`Checked.` / new-episode outcome),
`Last checked 4m ago`, Relink/Remove, add-URL row, per-entry sessions.

| Field | Usage | Class | Potential / recommendation | Priority |
|---|---|---|---|---|
| `title` | row title | A | — | — |
| `lastCheckedAt` | relative time line | A | — | — |
| `downloadedEpisodesJson` | drives check outcomes/status line | A | surface a **count** (`12 downloaded`) — the data is right there and answers "how much do I have?" without a tap | **P2** |
| `quality`, `audioLang` | **not projected** | **D** | `1080p · jpn` chip on the row — Sessions already shows exactly this (`qualityLabel`/`audioLang`); asymmetry the user can feel | **P1** |
| `addedAt` | not projected | **D** | "Added …" — P3, secondary to `lastCheckedAt` | P3 |
| `url`, `animeSession`, `host` | internal / shortened in Relink | A | identity only — no action | — |
| `maxParallel`, `hlsWorkers`, `keepTemp`, `autoRetry`, `outputDir` | enqueue configuration, not row metadata | A | correctly owned by the enqueue flow, not the row | — |
| Relink candidates: `type/year/eps/score` from R1 | **displayed** in Relink dialog | A | — | — |

### 2.8 Player (L5 + PlayerUiState)

| Field | Usage | Class | Potential | Priority |
|---|---|---|---|---|
| `PlaybackPositionEntity.position/duration` | seek slider + `00:00 / 24:00` readout + resume | A | — | — |
| `PlayerUiState.title` | always-visible overlay | A | — | — |
| `subtitleOptions` / `selectedSubtitleIndex` | subtitle control (hidden when empty) | A | — | — |
| `siblingEpisodeIds/Index`, `mode` | next/prev honesty-gated controls | A | — | — |
| `loading/loadError/playerError` | spinner / full-screen retry / overlay retry | A | — | — |
| current stream `resolution` + `audio` | **not projected into `PlayerUiState`** | **D**/**E** | `1080p · JPN` in the top overlay — the values exist on the download row / resolution entry but the player state never carries them; requires a narrow state addition, no API change | **P2** |

### 2.9 Settings (L6/L8), Console (L7), Offline (L8)

| Field | Usage | Class | Potential | Priority |
|---|---|---|---|---|
| `quality/maxParallel/hlsWorkers/cacheTtl/keepTemp/autoRetry/resolveAhead` | Settings rows (all 18 `settings_row` tags) | A | — | — |
| `themeSettings` (mode/dynamic) | theme row | A | — | — |
| `wifiOnly/autoResume/notify*/showConsole/watchlistCheckIntervalMinutes` | toggles + interval | A | — | — |
| `NotificationPermissionUiState` | Allowed / Allow / Open settings row | A | — | — |
| `OutputTreeState` (SAF tree) | output-location row | A | — | — |
| storage free space (`StorageSpace`) | shown where the engine reports it (sessions/cache) | A | consider a Settings storage summary line — **only if already surfaced elsewhere**; not a data gap | P3 |
| `LogEntry.{level,tag,message,timestampMs,throwable}` | Console rows (filterable) | A | `sequence` used for ordering only — correct | — |
| `NetworkStatus` | offline banner + guarded actions | A | — | — |
| `AudioProbeResult.{audios,targets,fetched,state}` | audio selector + "Audio not checked…" honesty line + Ret(probe) affordance | A | — | — |
| `ScanProgress.{sessionIndex,sessionCount,page,pagesInSession}` | `Scanning episodes · session 1 of 2 · page 3 of 7` | A | — | — |
| `EnqueueOutcome` | honest "already downloading / paused / …" chip | A | — | — |
| watchlist `WatchlistCheckResult` status/new-episode outcome | status line + aggregated notification | A | — | — |

### 2.10 Offline / Recovery (L8 + R3-adjacent)

| Field | Usage | Class |
|---|---|---|
| `NetworkStatus.OFFLINE` | `OfflineBanner` on Home/Details/Watchlist | A |
| session-refresh prompt (`SessionRefreshPromptState.visible/refreshing/error`) | root dialog with real detection reason | A |

---

## 3. Classification summary

Field-level rows above (remote 49 + local 44 ≈ **93 tracked rows**):

| Class | Count (approx.) | Meaning |
|---|---|---|
| **A** — available & displayed | ~66 | core flows are well covered; every identity, progress, status and action field the UI needs is present |
| **B** — mapped but not displayed | 0 | the mappers are strict whitelists that exist to feed the UI; nothing mapped-but-hidden was found |
| **C** — returned but discarded | ~21 | the two JSON endpoints return `poster`, `status`, `filler`, `duration`, `snapshot`, `edition`, `episode2`, `created_at`, `data-av1`; the anime page returns synopsis/genres/artwork/status — all dropped at the parser whitelist |
| **D** — local but not surfaced | ~13 | watchlist `quality/audioLang` (biggest), download `fansub/createdAt`, player resolution/audio, session `host/createdAt` |
| **E** — conditional | ~6 | `edition`, `episode2`, `data-av1`, page-only metadata, `season` |
| **F** — not available | ~3 | manifest codec attributes as app data; MAL/AniList IDs outside fetched HTML; anything requiring a new endpoint or third-party metadata service |

**Data-quality observation:** there is *no* mapped-but-unused data (B = 0) and
no fake/derived placeholders in production UI. Every current gap is upstream
of the mapper (C/D), which is exactly where a future authorized pass should
work — no architectural change is implied.

---

## 4. Prioritized recommendations

**P0 — none.** No correctness or missing-essential-information defect was
found: failures are honest, progress is real, and every action the UI offers
is backed by data it has.

### P1 — high value, existing data, no API change

| ID | Screen | Field(s) | Availability | Layer to change | User benefit | Placement | API/arch change? |
|---|---|---|---|---|---|---|---|
| **R-1** | Home, Details, Watchlist, Relink | `poster` (R1) | C — returned today, discarded at `parseSearchResults` | parser whitelist + mapper + **image-loading dependency decision** (none exists today) | the app stops showing letter tiles; posters are the primary visual signal of an anime browsing UI and the Stitch mockup shows artwork | Home result card left slot (already laid out), Details hero slot (already laid out), Watchlist thumb | No API change. **Dependency decision required** (image loader) — cannot be done under "no new dependencies" without an explicit authorization |
| **R-2** | Home, Details | `status` (R1) | C — discarded at the same whitelist | parser + mapper + one chip | distinguishes `Finished Airing` from airing titles where `episodes = 0` (honest empty-count explanation) | secondary chip beside `TV · 2023 · 12 eps` | No |
| **R-3** | Anime Details | synopsis/status/year/type (R3 page **or** R1 row already fetched during variant discovery) | C — fetched and dropped on the normal path (discovery search) and the fallback path (anime page) | repository projection → `AnimeDetailsUiState` new optional fields → hero section | the editorial screen finally carries the description the Stitch mockup sketches; answers "what is this?" without leaving the app | collapsible `SYNOPSIS` section under the hero; metadata row beside the title | No new endpoint (page/row already fetched); requires HTML-field verification before implementation |
| **R-4** | Watchlist | `quality`, `audioLang` (L3) | D — persisted, never projected | `WatchlistUiState` row projection + one chip | parity with Sessions rows; users see what they're downloading without opening the entry | row metadata line under the title | No |

**Implementation status — R-1…R-4 implemented and verified (2026-12-08,
`feature/anime-metadata-artwork`).** All four P1 rows are now live:

* **R-1 — posters.** Coil 3.6.3 (DECISIONS 174, AGENTS §17-verified) behind the
  single reusable `ui/common/PosterImage.kt` component. Pipeline: parser
  whitelist → `SearchResultUi` / `RelinkCandidate` / scan-cache payload →
  Home rows (80×112), Details hero (112×160), Watchlist rows (56×80) and
  relink candidates (40×56). Explicit four-state contract (missing / loading /
  success / error) with monogram fallback, slot-bounded decodes, the pinned
  `"<title> poster"` description in every state, and no URL logging. The
  "image-loading dependency decision" blocker above is resolved. Live
  delivery runs through the session-WebView retrieval bridge (DECISIONS
  179); LIMITATIONS 55.1 corrected.
* **R-2 — status.** `AnimeStatus` enum (parser → domain → mapper → UI); Home
  leads the telemetry line with the compact label, the Details hero carries
  the full source label; absent/unrecognized renders nothing (never
  "Unknown"); never inferred from episode counts. Rendered as telemetry text,
  not chips (DECISIONS 177).
* **R-3 — synopsis.** `extractSynopsis()` on the anime-page HTML the scan
  already fetches — meta description → `og:description` → JSON-LD, HTML
  entities decoded, **zero extra requests** (DECISIONS 176). Collapsible
  `SYNOPSIS` section gated on real text only; expand flag in ViewModel state;
  genres deliberately not displayed.
* **R-4 — preference line.** Persisted `quality`/`audioLang` → compact
  `1080p · JPN` line on Watchlist rows; unset/`any`/blank renders no line
  (DECISIONS 177).

Persistence rides inside the existing `scan_cache.episodesJson` payload — no
Room schema change (DECISIONS 175). One source-side change was found and
fixed during live verification: the real `m=release` payload no longer ships
the `anime` object the discovery search query came from, so discovery now
searches by the anime-page title it already fetches (zero extra requests,
DECISIONS 178). Verification: JVM suites (parser, mapper, repository, cache,
ViewModel, `preferenceLine`, `AnimeStatus`, title-hint discovery) in the
full unit run **1295 tests / 0 failures**, plus **16/16 on-device render
tests** in `PosterMetadataRenderTest` (four poster states incl. a loopback
success decode and stale-frame drop, Home/Details/Watchlist exact telemetry
strings, synopsis expand/collapse + 48dp target, fontScale 2). Live on
device: Home search rows render the status telemetry, Details renders
`· N episodes · Finished Airing` + the real synopsis (meta-description
source) with working expand/collapse, and the scan-cache payload persists
`status`/`poster_url`/`synopsis`; live poster IMAGE delivery was
Cloudflare-blocked over native HTTP (LIMITATIONS §55.1) and was subsequently
SOLVED through the session-WebView retrieval bridge (DECISIONS 179): real
artwork now renders in Home rows and the Details hero with saved screenshot
evidence, while failure still degrades to the framed monogram. Full-battery
numbers: `PARITY.md` / `ROADMAP.md`.

### P2 — useful, moderate value

| ID | Screen | Field(s) | Class | Benefit / placement | API/arch change? |
|---|---|---|---|---|---|
| R-5 | Details episode rows | `filler` | C | `FILLER` chip → informed skip decision | No |
| R-6 | Details episode rows | `duration` | C | `24 min` in the row telemetry → batch planning | No |
| R-7 | Watchlist | `downloadedEpisodesJson` count | D | `N downloaded` count line | No |
| R-8 | Player overlay | stream `resolution` + `audio` | D/E | `1080p · JPN` in top overlay; needs `PlayerUiState` projection only | No API change; narrow state addition |
| R-9 | Details rows | `snapshot` thumbnail | C | richer rows; same image-loader decision as R-1 | Dependency decision (R-1) |

**Implementation status — R-9 implemented and verified (2026-12-09,
`feature/anime-metadata-artwork`).** The release JSON's `snapshot` field
(measured live: `https://i.animepahe.pw/uploads/snapshots/…`, `200
image/webp`, decoded 600×338) now renders as the Details row's 64×40dp
`object-cover` thumbnail through the same session-WebView image path R-1
established (DECISIONS 180). Rows whose release ships no frame keep the
numbered tile at identical geometry (stable row height, never a fabricated
URL); the value rides the existing `scan_cache.episodesJson` payload as a 7th
key (missing/blank/JsonNull → null, no Room schema change); the row slot
gates on a plain http(s) URL while host policy stays at the fetcher factory;
no repeated requests (Coil memory/disk cache + the existing single-flight
retriever). Verified: parser + cache unit tests, `EpisodeSnapshotRenderTest`
6/6 on device, live evidence 8/8 release items + 1/1 movie item shipping
snapshots, and pixel-measured artwork in device screenshot
`04_episode_rows_artwork.png`. The §5 "image loading (R-1, R-9)" blocker is
resolved for both rows.

### P3 — optional / cosmetic

`edition` label (E), multi-part `episode2` range (E), `data-av1` codec badge
(C/E), `created_at` on rows (C), download-row `fansub` (D), download
`createdAt` age (D), session `host` (D), `season` chip (E, single-sourced),
external AniList/MAL links (C/E), Settings storage summary (D).

### Explicit non-recommendations

- **Do not** add AnimePahe endpoints (`latest` feed, `/a/{id}`) or any
  third-party metadata service (task §4.5) — every P1 above uses bytes the
  app already downloads.
- **Do not** surface `m3u8Url`/`userAgent`/`referer`/cookies anywhere in the
  UI (AGENTS §10 — expiring URLs and secrets).
- **Do not** add genres/status chips beyond the OLED editorial density rules;
  more data ≠ more cards (task §4.3).

---

## 5. What would block implementation (for the next authorized pass)

1. **Image loading (R-1, R-9):** the project has *no* image-loading
   dependency and task rules forbid adding one without demonstrable need.
   Displaying posters requires either Coil (or equivalent) or a hand-rolled
   `HttpURLConnection`+cache loader; this is a deliberate decision to
   authorize, not a coding obstacle.
2. **Schema re-verification:** C-class rows for `filler/duration/edition/
   episode2/created_at/data-av1` rest on public integrations of the same raw
   endpoints (cited in §0.2), not on a captured response in this repo (no API
   fixtures exist under `src/test/resources`). Before implementing any P2/P3
   row, capture one live response and confirm — that is a two-minute check,
   not a redesign.
3. **R-3 field choice:** decide between parsing the anime page (fallback
   path only) versus projecting the variant-discovery search row (normal
   path). The latter is cheaper and JSON-native.

---

## 6. Coverage limits (what this audit did NOT inspect)

Stated per task §4.6 honesty requirements:

- **No live AnimePahe request was made**; remote schemas are source-cited
  (§0.2) but not response-verified from this application.
- HLS **segment-level** fields and CDN response headers were not traced field
  by field — they are transport concerns, and the UI derives progress from
  local segment state (class A, §2.5).
- The **Python reference** was cross-checked for search/release parsing
  parity only (`scanner.py`, `tables.py`), not for its TUI rendering.
- Worker/WorkManager constraints and notification payloads were treated as
  local state (L6/L8) rather than traced per-field; they are already fully
  surfaced in Settings.
- `PlaybackPositionEntity` fields beyond position/duration (e.g. per-mode
  keys) were not enumerated; the player UI consumes exactly those two.
