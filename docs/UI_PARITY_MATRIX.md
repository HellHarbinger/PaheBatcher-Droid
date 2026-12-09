# UI Parity Discrepancy Matrix — Stitch Reference vs Current Implementation

Milestone: **Episode Artwork Completion, Stitch Visual Parity & Anime Details UX Refinement**
Branch: `feature/anime-metadata-artwork`

Built BEFORE code changes (milestone gate B1). Authorities:

* **Design tokens / component anatomy** — `stitch_pahebatcher_oled_app_redesign/*/code.html`
  (HTML is the stated parity authority; PNGs are corroborating).
* **Collapse / pinned-pagination behaviour** — `pahebatcher_jetpack_compose_ui_spec.md` §7 line 173
  (explicitly authoritative over the HTML CSS scroll thresholds).
* **Interaction model** — `app_test_hub_animations/code.html` (15 screens + Motion area).

Token comparison result (no changes needed): every dark token already matches the reference —
`background #000000`, surfaces `#09090F/#11111A/#191923/#242431`, `primary #A78BFA`
(the reference HTML/design docs all define `primary: #A78BFA`; the milestone brief's
`#B69CFF` equals the reference `primary-70` tone, not `primary`), `secondary #579BFF`,
`tertiary/info #4DE4E8`, text `#F5F5FA/#A1A1B0`, `outline #828294`, divider `#292934`,
`error #FF647C`, `success #C6F36B`. Spacing (`xs4/sm8/md12/lg16`) and radius
(`xs4/sm8/md12/lg16`) scales match `StitchSpacing`/`StitchShape`.

Legend — Correction: **DO** = change in this milestone · **KEEP** = current is correct or
deliberate · **DOC** = data/scope limitation, documented, never fabricated.

## 1. Home Search Results

| # | Screen/component | Reference (HTML) | Current (code) | Correction | Verification |
|---|---|---|---|---|---|
| H1 | Result card — Japanese title | `body-sm` tertiary `truncate` under the title (`home_search_results/code.html:413`) | absent — `SearchResultUi` has no ja-title field (search API row carries none) | **DOC** — no field exists in `m=search` payload; fabricating is forbidden (AGENTS §5) | `LIMITATIONS.md` entry; card screenshot vs reference |
| H2 | Result card — synopsis preview | `body-sm` secondary `line-clamp-2` at card bottom (`:421`) | absent — no synopsis field on search rows | **DOC** — synopsis lives only on the anime page; fetching it per result row = N new requests (forbidden, §10) | `LIMITATIONS.md` entry |
| H3 | Result card — rating colour | `· 8.9` in `text-info` (`#4DE4E8`) (`:418`) | same telemetry token, colour `onSurfaceVariant` | **DO** — tint only the score segment with `tertiary` (info token) | unit test on mapper-independent rendering + screenshot |
| H4 | Result card — type chip | `label-sm`, `bg-surface-3`, `rounded-xs`, px `xs` py `0.5` (`:415`) | `labelSmall` + `surfaceVariant` (`#191923` = `surface-3` ✓) + xs/1dp | **KEEP** (token-equivalent) | screenshot |
| H5 | Result count row | `label-sm` tertiary `N results from AnimePahe` (`:396`) | `labelSmall` + `outline` (`#828294` = `text-tertiary` ✓) | **KEEP** | existing render tests |
| H6 | Updating indicator | `telemetry-sm` `text-info` + `sync` 14dp (`:397`) | `TelemetrySmall` `tertiary` (`#4DE4E8` ✓) + `Refresh` 14dp | **KEEP** (glyph-equivalent) | screenshot |
| H7 | Top-bar watchlist action | `bookmarks` glyph 20dp (`:375`) | `Icons.Filled.List` (`HomeScreen.kt:167`) | **DO** — swap glyph to a bookmarks icon (same 48dp target, same CD) | render test (existing `home_watchlist` tag) |
| H8 | Bottom nav — Downloads badge | `min-w-16px h-16px bg-primary` count pill (`:478`) | none (`AppNavHost.kt:286-300`) | **DOC** — badge = active-download count; wiring Room counts into Home/Nav ViewModel is outside this milestone's allowed ViewModel scope (artwork/synopsis only) | `LIMITATIONS.md` entry |
| H9 | Card poster slot | `w-20 h-28` `rounded-xs` + `border border-divider` (`:409`) | `PosterImage` 80×112, radius from clip; **no hairline border** | **DO** — add 1dp `outlineVariant` border around the poster slot | screenshot vs reference |
| H10 | Search field | `h-12`, `pl-md pr-xs`, `rounded-sm`, active border `primary/70` (`:388`) | `minH 48dp`, start md/end xs, `sm` radius, border machine `primary @0.7` when query non-empty (`HomeScreen.kt:465-470`) | **KEEP** | existing IME/search tests |
| H11 | Card layout | `justify-between` (synopsis pinned to card bottom) | top-aligned column | **DOC** — follows from H2 (no synopsis to pin) | screenshot |

## 2. Anime Details

| # | Screen/component | Reference (HTML/spec) | Current (code) | Correction | Verification |
|---|---|---|---|---|---|
| D1 | Hero synopsis | beside poster inside sticky hero, full content (`anime_details_overview/code.html:402`; spec §7: "Place the synopsis beside the poster") | separate `SynopsisSection` below hero, collapsed `maxLines=3` + tap toggle (`AnimeDetailsScreen.kt:497-503, 2505-2552`) | **DO** — move synopsis into the hero right column, **content-driven (no line clamp)** when expanded; remove the toggle section (spec + brief; `synopsisExpanded`/`toggleSynopsis` become dead and are removed) | regression tests (long/Unicode/entity/multiline), preview `expanded/collapsed hero`, device screenshots |
| D2 | Scroll-driven hero collapse | spec §7 line 173: list scrolls past **24dp** → poster `112×160 → 48×64`, hide JA title/genres/synopsis, tighten spacing, actions + audio stay pinned; `AnimatedVisibility`/`animateDpAsState`, reduced motion respected | **no collapse of any kind** (0 matches in `AnimeDetailsScreen.kt`) | **DO** — implement collapse driven by the EXISTING `lazyListState` (no second scroll state) | device test (scroll → collapsed state), screenshots expanded+collapsed, reduced-motion test |
| D3 | Pagination bar | `sticky bottom-20` — pinned directly above the 80dp bottom nav (`code.html:605`; spec §7 last sentence) | `PageBar` sits in the outer Column BETWEEN audio selector and list (`AnimeDetailsScreen.kt:553-562`) — top of the list area, not the screen bottom | **DO** — move `PageBar` to the last slot of the screen Column (directly above bottom nav) | device test (position), screenshot |
| D4 | Top-bar actions | back + title + bookmark only (`code.html:368-377`) | back + title + **List (batch entry)** + Bookmark (`AnimeDetailsScreen.kt:422-447`) | **KEEP** (evaluation result) — the tentative removal was evaluated and rejected: `AnimeDetailsBatchScreenTest:185/195` pins `Select episodes` as the non-batch bar action, and the hero's `Batch select` is HIDDEN whenever `title == null` (metadata failed while the release scan succeeded), leaving the top bar as the only batch entry in that state | batch destination tests pass unchanged; deviation recorded in outcomes §5 |
| D5 | Top-bar bookmark | in-place save toggle: `aria-pressed`, filled/unfilled, "Saved/Add to watchlist" (`code.html:375, 678-694`) | navigates to the Watchlist screen, CD "Open watchlist" (`AnimeDetailsScreen.kt:438-447`) | **DOC** — an in-place toggle is a watchlist-domain ViewModel/repository change, outside this milestone's allowed scope (artwork/synopsis only) | `LIMITATIONS.md`; D-verification confirms the current navigation works |
| D6 | Hero metadata row | TV chip + `2023` + `· 28 eps` + `· 8.9` in info (`code.html:391-396`) | `· N episodes · status` telemetry (`AnimeDetailsScreen.kt:2431-2442`) | **DOC** — year/score/type are not carried by the details scan payload (`AnimeInfo`); adding them = model changes outside scope | `LIMITATIONS.md`; screenshot |
| D7 | Genre chips / JA title | chips `bg-surface-2 border divider rounded-full` (`:397-401`), JA title `body-sm tertiary` (`:390`) | absent — no fields (comments at `AnimeDetailsScreen.kt:466-468`) | **DOC** — never fabricated (AGENTS §5); collapse hides them when they ever exist | `LIMITATIONS.md` |
| D8 | Episode row thumbnail | `w-16 h-10 object-cover rounded-xs border divider`; numbered `surface-3` fallback box (`:454, 489`) | 64×40 number tile only — `snapshot` dropped at the parser whitelist (`AnimePaheParser.kt:169-216`, audit R-9) | **DO — Workstream A** — parse `data[].snapshot` (verified live: string, `i.animepahe.pw/uploads/snapshots/…​.sm.webp`, 8/8 items; bytes retrieved 200 `image/webp` 600×338 through the existing session bridge), render with the existing gated Coil path, numbered fallback box when absent/unfetchable | unit (parser/cache/model), device render tests w/ + w/o artwork, live device screenshots |
| D9 | Episode row padding | `pl-md pr-xs py-xs` (`:453`) | card margin lg/xs (≈ container `px-lg` ✓), inner start md/end xs ✓, top/bottom `sm`(8) vs ref `xs`(4) | **DO** — inner vertical padding → `xs` to match `py-xs`; keep the outer card margin (equivalent to container padding) | screenshot |
| D10 | Episode row text | line1 = number telemetry + title (`:457-459`), line2 = state/meta | line1 `Episode N` (`titleSmall`), line2 title, line3 `audio · fansub` | **KEEP** — "Episode N" carries the number for TalkBack and existing tests; the reference's inline `001` exists to re-home the number once artwork occupies the tile; our column already carries it. Documented deviation | a11y test (row semantics unchanged), screenshot |
| D11 | Row state line (Downloaded/Downloading) | success/info state text + icon (`:460-463, 480`) | absent — download states are not wired into Details rows | **DOC** — wiring Room download state into Details rows is a ViewModel change outside this milestone's allowed scope; states remain fully surfaced on Downloads (unchanged) | `LIMITATIONS.md` |
| D12 | Audio variant chips | pill `h-8 rounded-full`, selected `bg-primary-container border-primary/50 + check`, 48dp min target (`:427-438`) | `StitchChipButton` row inside `AudioContextSelector` with hairlines + labels (`AnimeDetailsScreen.kt:2286-2354`) | **VERIFY then DO if mismatched** — align pill radius/selected check only if current deviates | audio tests (existing 9) + screenshot |
| D13 | Batch select / Stream Ep. 1 | grid-cols-2, `h-12`, primary + secondary-container (`:409-417`) | two `StitchButton weight(1f)`, primary + secondaryContainer+outlineVariant border (`:2445-2484`) | **KEEP** (structure matches; icon glyphs `checklist`→`List` equivalent) | batch/stream destination tests |
| D14 | Episodes header | `Episodes` + `Page 1 of 10 · 28 episodes` telemetry tertiary (`:447-449`) | header item + `pageTelemetryText` (`:689-719`) | **VERIFY** — align colour/style only if deviating | screenshot |
| D15 | Bottom nav on Details | shown, 80dp, Home/Downloads (`:627`) | shown unless batch mode (`AppNavHost.kt:252-257`) | **KEEP** — batch mode intentionally owns the screen (existing behaviour outside this milestone) | existing nav tests |

## 3. Interactive parity (Workstream D) — hub-derived checklist

From `app_test_hub_animations/code.html` (link interception `:2665-2677`, hero collapse
`:2505-2515`, watchlist `:2517`, audio `:2535`):

| Interaction | Expected (hub/reference) | Current path | Verification |
|---|---|---|---|
| Result card → Details | intercepted link opens Overview (`PATH_MAP`) | `SearchResultCard` `clickable` → nav (`HomeScreen.kt:680`) | existing nav tests + device run |
| Details back | back arrow → previous screen | `StitchTopBar` `onBack` (routes through batch warning) | existing destination tests |
| Bookmark action | toggle or navigate (see D5) | navigate to Watchlist | device run + documented deviation |
| Audio selection | chip select updates episode meta | `AudioContextSelector` → `onSelectAudio` → VM state | existing `AnimeDetailsAudioScreenTest` (9) |
| Hero collapse on scroll | >24dp collapse, back at top expands | **new** (D2) | new device test + screenshots |
| Episode rows | thumbnail/fallback + play action | current + D8 artwork | new render tests + screenshots |
| Pagination | Prev/page/Next pinned above nav | current `PageBar` + D3 relocation | existing paging tests (43 VM) + device run |
| Batch / Stream nav | hero buttons → Batch / Stream Resolution | `onToggleBatch` / `onSelectEpisode` | existing `AnimeDetailsDestinationTest`, batch tests (24) |
| Loading states | skeleton/progressive (ref PNGs) | existing scan progress + skeletons | screenshot vs `anime_details_progressive_loading` |

## 4. Scope guard applied to this matrix

No new endpoints, no third-party services, no changes to session/WebView/search/scan/
parsing-pipeline/pagination/download/audio/watchlist/playback/Room/DataStore behaviour.
Parser/model/cache/ViewModel changes appear ONLY in D8 (verified artwork) and D1
(full synopsis). H1/H2/H8/D5/D6/D7/D11 are data-or-scope limitations: documented,
never faked.

## 5. Outcomes (recorded AFTER implementation — plan above, results here)

| Row | Outcome | Evidence |
|---|---|---|
| H3 | **DONE** — score segment tinted `tertiary` inside ONE `AnnotatedString` node (a two-`Text` split would have broken 4 existing `onNodeWithText` assertions) | `TelemetrySmall(AnnotatedString)` overload in `Stitch.kt`; full JVM suite green |
| H7 | **DONE** — `StitchIcons.Bookmarks` (canonical Material `bookmarks` 24dp, two opaque sub-paths, exact cubics) replacing `Icons.Filled.List`; 48dp target, `home_watchlist` tag and `Watchlist` CD unchanged | `StitchIcons.kt`; `assembleDebug`/`assembleAndroidTest` build |
| H9 | **DONE** — 1dp `outlineVariant` hairline + `rounded-xs` clip added once in `PosterImage` (the reference borders every poster: home `:409`, details `:387`, watchlist `:420`), drawn last so a loaded bitmap keeps it | `PosterImage.kt`; monogram fallback state pixel-unchanged (same stroke underneath) |
| D1 | **DONE** — synopsis in the hero right column, content-driven, toggle section + `synopsisExpanded`/`toggleSynopsis()` removed; carrier fixed so the page's own `anime-synopsis` section wins over the truncated meta/og SEO hooks (the "full" synopsis was source-truncated at carrier level, measured live) | DECISIONS 181 + 183; `PosterMetadataRenderTest` 16/16, `AnimeDetailsViewModelTest` + 3 new carrier tests in full unit suite (EXIT=0); live Bleach 901 chars / Berserk 1,117 chars |
| D2 | **DONE** — `derivedStateOf` over the existing `episodeListState`, 24dp threshold per spec §7, `animateDpAsState` + `AnimatedVisibility`, reduced motion → `snap()`/`None` | `MetadataEvidenceRenderTest.r3HeroCollapsesOnScroll` 6/6 |
| D3 | **DONE** — `PageBar` is the last slot of the screen Column; branches wrapped in `weight(1f)` boxes | DECISIONS 181; `AnimeDetailsScreenTest` 46/46 |
| D4 | **KEPT after evaluation** — tests pin `Select episodes`, and the hero's `Batch select` is hidden when `title == null` | `AnimeDetailsBatchScreenTest:185/195`; LIMITATIONS 56.7 |
| D8 | **DONE (Workstream A)** — `EpisodeInfo.snapshot`, parser, 7th cache key, `EpisodeSnapshotSlot` over an always-present numbered tile | DECISIONS 180; `EpisodeSnapshotRenderTest` 6/6; parser/cache unit tests |
| D9 | **DONE** — non-batch rows `py-xs`, batch rows `py-sm` (reference batch rows use `py-sm`) | `AnimeDetailsScreen.kt` row padding |
| D12 | **VERIFIED, then corrected** — pill radius/48dp/colours already matched; only the selected `check` glyph was missing → added | DECISIONS 182.4 |
| D14 | **VERIFIED KEEP** — `outline` = reference `text-tertiary`; `titleMedium` = the `title-md` token; the reference's `font-headline` class has no CSS definition in that file | DECISIONS 182.5 |
| H1/H2/H8/D5/D6/D7/D11 | **DOC** — implemented as documented limitations, never fabricated | `LIMITATIONS.md` 56.1–56.6 |
| H4/H5/H6/H10/D10/D13/D15 | **KEEP** — already token- or structure-equivalent, no change | this matrix's analysis |
