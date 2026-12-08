# SpotifyAndroid Loader — roadmap to 1.0

This is the project's living roadmap. All development is on `main`; use small, reviewable commits and the existing Morphe remote source. No paid hosting is required for the core platform. Version numbers below are milestones, not delivery dates. A checked implementation item is not a substitute for automated checks and on-device validation.

**Last reviewed:** 2026-12-08

**Published and device-tested baseline:** Loader 0.8 / bundle 1.8.0 (first API 5 preview).  
**Current work:** source and local CI test builds are bundle 1.9.16 / experimental API 23; the published beta is 1.9.15. The earlier 1.8.0 preview has the reported device-tested baseline. Newer targeted emulator checks are recorded in the [roadmap evidence ledger](validation/ROADMAP-EVIDENCE.md); they are not an exact-release stable validation report.
**Release gates:** [Check workflow](../../actions/workflows/check.yml) · [Publish preview](../../actions/workflows/release.yml) · [Releases](../../releases).

## Ground rules

- Keep APIs 1–4 and existing user settings compatible; version new contracts and migrate data explicitly.
- Use the supported Spotify APK/ABI and verify each new native route against evidence before exposing it. Never silently assume desktop Spicetify APIs work on Android.
- Preserve isolation, bounded execution, safe mode, explicit permissions, manual package review, catalog integrity and rollback. No arbitrary native access or account tokens in add-on JavaScript.
- Keep native UI theme-aware, accessible and usable on phones and tablets; avoid altering unrelated Spotify screens.
- Use GitHub and local storage by default. Any optional external service must have a documented purpose, privacy boundary and free/local alternative where feasible.
- Test fixtures stay available for regression testing but are not listed as production add-ons. Publish only real, reviewed packages.
- A milestone is complete only after its required tests pass and the released build is validated on a real device. Record evidence in this file or linked tests/issues. Do not mark untested capabilities as working.

## Active work order

Use the [evidence ledger](validation/ROADMAP-EVIDENCE.md) and [device matrix](validation/DEVICE-MATRIX.md) for actual results. Older milestone notes describe individual implementation slices, not the current runtime verdict.

| Priority | Unfinished work | What would count as evidence |
| --- | --- | --- |
| P0 | **Synchronized lyrics:** identify a typed, already-rendered native path that proves matching playback identity, uncapped availability and line timing. The tested Tome screen has not produced that evidence. | Compare a legitimate synchronized line, then verify seek, pause, track change, expiry and restricted/unsupported cases without retaining words. |
| P0 | **Protected release validation:** exercise restore, migration, offline catalog and first-time setup on an expendable installation. | Record distinct Android/WebView environments and the immutable candidate artifact, separating Spotify runtime from isolated shared-code QA. Keep existing Spotify data untouched and stable unpublished. |
| P1 | **Manager and contributed UI:** simplify large libraries and cover TalkBack/focus, text scaling, theme contrast, narrow and wide layouts, and actions disappearing on disable/revoke. | Verify Installed, Browse and Settings and the scoped native action fallbacks on a clean test profile. |
| P1 | **Playback, queues and playlists:** cover local volume, play-context, duplicate occurrence handling, queue conflicts, absent/remote playback, large offsets and events. | Exercise accepted and refused operations on fixtures and compare actual before/after state on the target. |
| P1 | **Reliability and performance:** exercise recovery across versions, quotas, cancellation and permission changes; measure startup latency, responsiveness and dropped events under repeatable fixture load. | Record reproducible baselines and negative results without private state or raw logs. |
| P2 | **Developer tools, marketplace and release operations:** verify preview invalidation, media/history and support flows; finish SDK/event docs, API compatibility and production catalog review. | Use test catalogs and read-only preview sessions; keep test fixtures out of production and do not infer release readiness from CI alone. |

### Desktop-style customization on Android

- The loader already owns its theme, add-on pages, pinned pages, and selected native launcher placements. Android does not expose arbitrary desktop-style DOM/CSS replacement. Prefer explicit supported placements over replacing stock views globally.
- [API 23 UI slots](docs/ui-slots.md) replace the hardcoded concept preview with a reusable host foundation. Animated Lyrics is a third-party package example, not a built-in feature; no verified Spotify lyric slot is mounted yet. The separate timing test add-on never reads or saves lyric words.
- An optional live lyrics view remains gated on verified, already-rendered line timing for the exact current local track and eligible response. Unknown, stale, background, mismatched and restricted cases must preserve the original Spotify lyrics experience. Do not substitute private requests, generic screen text or guessed timings.

## Progress so far

| Milestone | Status | Evidence / scope |
| --- | --- | --- |
| 0.1 Native loader | Device-tested | Install, toggle, track notifications, persistence, safe mode |
| 0.2 JavaScript sandbox | Device-tested | Isolated JavaScript on supported Android/WebView |
| 0.3 Storage and recovery | Device-tested | Storage, logs, diagnostics, reviewed updates |
| 0.4 Marketplace and distribution | Device-tested | Catalog, search, sources and permanent Morphe remote source |
| 0.5 Settings and playback | Device-tested | API 3, toggle/text controls, skip-next, update discovery; timeout and rollback verified |
| 0.6 Advanced APIs | Device-tested | API 4, native controls and pages, playlist snapshots, context playback implementation, diagnostics, catalog metadata; user confirmed general UI and snapshot functionality, but full native command coverage remains open |
| 0.7 Interface redesign | Published, 10/10 device checks passed | New installed, marketplace, update, source, review and developer screens; one-time demo cleanup |
| 0.8 Spotify integration | First preview published, 11/11 device checks passed; remaining integration in development | Full playback, timeline, queue, library, lyrics and events |
| 0.9 UI extension framework | Partial implementation | Player buttons, menus, sheets, pages, widgets, themes |
| 0.10 Developer platform | Partial implementation | Development server, live reload, console, SDK, profiling, emulator |
| 0.11 Marketplace ecosystem | Partial implementation | Discovery, manual package review, publishing, reviews |
| 0.12 Security and reliability | Partial implementation | Recovery, permissions, backups, dependencies, resource limits |
| 0.13 Release infrastructure | Planned | Website, dedicated add-on repository, channels, compatibility automation |
| 1.0 Stable public release | Planned | All release gates and core capabilities validated |

## 0.7 — finish the interface refresh

- [x] Retire first-party development add-ons from both public catalogs.
- [x] Implement one-time cleanup matching exact official fixture IDs, repository and paths; preserve third-party add-ons.
- [x] Redesign Installed, Marketplace, Updates, Sources, custom settings, developer tools and package review.
- [x] Add inline marketplace search, status/empty/loading/error states, and grouped controls.
- [x] Resolve or rerun the latest CI dependency failure (Robolectric nativeruntime-dist-compat resolution/transform); [subsequent Check passed](https://github.com/almogmaman12/SpotifyAndroid-Loader/actions/runs/47709656841).
- [x] Confirm full Check workflow succeeds, publish 1.7.0 and test remote Morphe installation.
- [ ] Device-test every redesigned screen, theme colors, accessibility, phone/tablet layout, and cleanup while retaining real third-party data.
- [ ] Verify install/review, permissions, settings, rollback, safe mode, update discovery and sources still work.

**Device evidence (2026-12-07):** user reported 10/10 PASS: Morphe recognizes 1.7.0; automatic fixture removal; Installed, Marketplace, Updates, Sources and Developer tools appearance; navigation; safe mode; normal Spotify behavior. Third-party data retention, additional device/theme/accessibility coverage and detailed package lifecycle regression were not separately confirmed, so their broader checkboxes remain open.

**Exit gate:** successful build and publication; user confirmed the new UI and cleanup on-device. Broader regression coverage remains tracked above.

## 0.8 — Spotify integration

### Playback and timeline
- [x] Existing current track metadata, skip-next, context snapshot and play-context implementation.
- [ ] Verify native play-context command on-device.
- [ ] Play/resume, pause, previous track and seek, with distinct permission-gated commands. **In progress:** API 8 Android media-session transport, only on explicit UI action, matched current track/local session and advertised capability; device validation pending.
- [ ] Current playback position (milliseconds), duration, progress, playing/paused state, shuffle and repeat state. **In progress:** API 8 matching media-session timeline snapshot; shuffle/repeat pending.
- [ ] Expose current playlist position separately from playback time and shuffled queue position; handle repeated tracks using stable track identity where available. **In progress:** API 5 bounded playable-list scan, unique-URI position and neighbor access implemented; unique position and playlist total verified on device, including beyond track 32; duplicate occurrence identity, full pagination and raw row order outstanding.
- [ ] Volume read/control; distinguish app/device volume and never exceed documented native capabilities. **In progress:** API 6 local Android media-stream read/write bridge, pending device verification; remote Spotify Connect volume not implemented.

### Queue, playlists, library and lyrics
- [x] Bounded read-only snapshot of current playlist (first 32 playable tracks).
- [ ] Paginated playlist reads, total track count, actual track index and previous/upcoming playlist tracks.
- [ ] Actual queue including shuffle order; add/remove/reorder upcoming tracks with explicit scopes and conflict handling. **In progress:** API 8 bounded session-published queue, not guaranteed actual shuffle order; mutation pending.
- [ ] Create, edit and manage playlists; read/write scopes separate, validated identifiers, user confirmation for destructive operations.
- [ ] Library API for saved songs, albums and artists with pagination and bounded results. **In progress:** bounded saved-playlist/album snapshot implemented; library snapshot verified on device; API 6 adds bounded artist/library paging and playable Liked Songs, pending device validation; full pagination remains outstanding.
- [ ] Synchronized lyrics where available, with timestamps, availability reporting and applicable access rights; no fabricated lyrics or access bypass. **Blocker on Spotify 9.2.4.2644:** the tested Tome lyrics screen opened without a positively identified, eligible timed-renderer observation. Timing and refusal tests do not establish native data availability. See [native ABI evidence](docs/native-api-research.md).

### Events and lifecycle
- [x] Track-change and context-change events implemented.
- [ ] Playback state, pause, resume, seek, shuffle, repeat and queue-change events. **In progress:** API 9 matched Android session state/queue callbacks, coalesced snapshot diff; seek/shuffle/repeat not claimed. Device validation pending.
- [ ] Startup/shutdown events and bounded scheduled tasks with cancellation, lifecycle awareness, quotas and no unbounded background polling. **In progress:** best-effort first playable state startup and fixed one-minute opt-in timer; startup and timer logs verified on device; shutdown and configurable scheduling pending.
- [ ] Distinguish event snapshots, dropped/coalesced events and stale state in SDK documentation.
- [ ] Verify request/response formats and supported Spotify versions; add native parser and permission tests for each capability.

**Device evidence (2026-12-07):** user reported 11/11 PASS: Morphe recognizes 1.8.0, loader opens, API 5 packages install and enable, playlist position and total correct (including beyond track 32), startup/library/timer logs, safe mode, and normal Spotify behavior. This validates the first preview, not all planned 0.8 capabilities. Full pagination, neighbor results, additional native APIs remain outstanding.

**Exit gate:** all exposed commands and events tested on a supported APK; no player regressions, feedback loops or arbitrary native routes. Unsupported routes stay explicitly unavailable.

## 0.9 — UI extension framework (first API 7 preview in development)

- [x] Declarative native add-on pages and toggle/text/number/slider/select/color settings.
- [ ] Now Playing custom buttons and actions with placement limits. **In progress:** API 11 action chooser on the existing verified shuffle-button long-press hook, normal taps and Shuffle+ retained; no new dedicated player button.
- [ ] Song, album and playlist context menu integration. **In progress:** one opt-in Add-on actions entry on verified track, artist and playlist menu hooks; selected URI validation, bounded declared actions and current-revision checks; album hook and real-device verification outstanding.
- [ ] Custom bottom sheets with bounded interactive controls. **In progress:** host-rendered bottom quick panel for active `ui.pages` contributions with bounded rows/actions, full page link and lifecycle cleanup; device validation pending.
- [ ] Custom navigation pages inside Spotify, with consistent back navigation and lifecycle. **In progress:** active add-on dashboard inside the existing manager, live eligibility checks, source-bound persistent page pins and quick panels; no new Spotify Home ABI hooks.
- [ ] Home screen widgets for statistics, shortcuts and recommendations. **In progress:** one opt-in Add-ons pill in the existing verified Home filter row opens declared actions; actual rich Home widget model remains unverified.
- [ ] Dynamic native UI updates while pages are open; validated data bindings and event handling, no arbitrary Android view or HTML execution. **In progress:** API 7 native value/progress rows and explicit page actions, with bounded local storage bindings and attached-view refresh; device validation pending.
- [ ] Add-on theme presets compatible with Spotify themes; preview, reset and safe fallback. **In progress:** API 10 static validated dark palettes, host preview and explicit personal-theme import using existing Theme colors engine; user-owned selection is independent of add-on activation, reset via Theme settings. Device validation pending.
- [ ] UI permission scopes, collision handling, stable IDs, accessibility and phone/tablet layouts.
- [ ] Remove contributed UI immediately when an add-on is disabled, removed or safe mode is active.

**Exit gate:** every contribution type works on-device, supports safe removal and preserves stock Spotify behavior when disabled.

## 0.10 — developer platform

- [x] Basic TypeScript declarations, package tooling, runtime reload, source inspection and bounded log history.
- [ ] Complete TypeScript SDK with versioned types, documented permissions and type checking. **In progress:** API 1–11 target declaration generator and positive/negative compiler fixtures; compile checks in CI; manifest-scoped declarations now filter methods, event names and optional metadata by declared scopes; runtime/device semantics remain separately validated.
- [ ] Desktop local development server (no paid hosting, explicit device pairing and authenticated access). **In progress:** ephemeral local HTTPS server, exact certificate pin and token, bounded file/requests, Android preview pairing and explicit refresh; device interoperability pending.
- [ ] Live hot reload for development packages without repatching; opt-in developer mode, isolation from production trust and reviewed permissions. **In progress:** desktop browser preview can watch an explicitly selected local package and refresh the editor, resetting trust and mock state on each edit. Paired Android preview supports manual refresh and opt-in visible-editor draft watching without repatching; stale requests are discarded and each execution requires review. Installed-package hot reload remains outstanding.
- [ ] JavaScript console with real-time local logs/errors and filtering; no unrestricted eval into Spotify. **In progress:** native attached-view log console with per-add-on and search filters; no remote console or eval.
- [ ] Add-on profiler for execution duration, memory/resource usage where measurable, failures and dropped events. **In progress:** local per-package elapsed timing, failure counts and busy-worker drop counter; memory/CPU sampling pending.
- [ ] Add-on templates and scaffolding CLI with example manifests, validation and tests. **In progress:** counter/notifier/library templates, basic validation and Node regression tests added.
- [ ] API documentation website with complete reference, migration guide, permissions and examples. **In progress:** static API 1–11 version/permission reference, example and migration notes, links to detailed SDK; deployment and exhaustive method documentation pending.
- [ ] Browser-based emulator for supported add-on APIs, fixtures and native UI approximations; clearly distinguish simulated from device behavior. **In progress:** loopback-only browser preview, trusted local scripts, mock events, local storage and native page approximations; version-aware simulation and validated packing added; full parity and device validation remain outstanding.
- [ ] Developer test harness with deterministic event replay and sandbox/output validation. **In progress:** explicit trusted-local-only Node simulation; Android sandbox equivalence and output validation remain outstanding.

**Exit gate:** a developer can scaffold, test, debug, hot reload and package an add-on without rebuilding the loader; real-device verification remains required.

## 0.11 — marketplace ecosystem

### Manual update policy (owner decision, 2026-12-07)
Add-on signing and unattended discovery/installation have been retired. The signed-install experiment passed 7/7 device checks, but its ongoing maintenance cost was not acceptable. No signing infrastructure or keys are required for future add-on releases. Manual approval reduces unattended execution risk; it does not authenticate publishers.
- [x] Remove signature/key UI, tools, background update checks and automatic installation code.
- [x] Preserve commit-pinned packages, catalog hash checks, review/permission gates, disabled installation and rollback.
- [ ] Validate migration and manual discovery/review/update/rollback on-device, including old automatic-update settings.

### Discovery and publishing
- [x] Catalog search, custom sources, category/developer text and changelog metadata.
- [ ] Add-on icons and screenshots, bounded downloads/cache, accessible descriptions and safe formats. **In progress:** schema 3 commit-pinned PNG/JPEG gallery, SHA-256 check, limits and in-memory cache; device tests pending.
- [ ] Featured and popular add-ons using transparent criteria and genuine metrics.
- [ ] Category filters, sorting and installed/update/compatibility filters. **In progress:** native category/status/sort filters and source conflict indicator; compatibility metadata and device tests pending.
- [ ] Developer profiles and repository links. **In progress:** repository-based package grouping, browser link to the actual source, explicit unverified catalog name; local source-bound favorites and sorting. Bounded offline catalog metadata cache with online refresh required for installation. Device checks pending.
- [ ] Version history, per-release changelogs and reviewed rollback choices. **In progress:** schema 3 hash-checked history with explicit disabled install/downgrade, same source and stale-review checks, fresh older-version data and reversible recovery copy. Device verification pending.
- [ ] Compatibility indicators for loader API, Spotify version, Android/WebView and required capabilities. **In progress:** schema 3 API/Android/Spotify version metadata and filters; WebView support preflight and developer diagnostics added; required heap/termination feature support still checked at execution.
- [ ] Clearly identify repository and developer metadata without claiming cryptographic publisher verification.
- [ ] GitHub-based package publishing automation and catalog update workflow. **In progress:** explicit local catalog-generation CLI and CI checks of exact package/media/history bytes; publication remains manual.
- [ ] User reviews and ratings, potentially using GitHub Discussions; only genuine feedback, moderation and opt-in. **In progress:** public opt-in GitHub feedback issue template; aggregate ratings/moderation workflow not implemented.
- [ ] Publish an initial curated selection of useful production add-ons (no test fixtures in the public catalog). **In progress:** Track Bookmark and Playlist Progress unlisted release candidates, deterministic mock tests; production catalog remains unchanged pending real-device checks.

**Exit gate:** production packages install and update reliably with manual review; marketplace data is validated; no misleading publisher badge or fabricated ratings.

## 0.12 — security and reliability

- [x] Bounded JavaScript execution, timeout protection, safe mode, permissions and single-version rollback.
- [ ] Crash-loop detection and automatic safe mode after repeated attributable failures, with recovery UI. **In progress:** durable per-evaluation interruption marker; disable the matching revision on next startup, enter safe mode after two interruptions within 15 minutes, and show a recovery notice. Process death is not proof of causation. Device tests pending.
- [ ] Per-add-on permission management and re-review on scope changes; immediate enforcement and stale-worker cancellation. **In progress:** individual required-scope revocation disables the package and invalidates revisions; restore requires explicit enable; update/rollback preserve shared revoked scopes. Device validation pending.
- [ ] Dependency resolution, conflict detection, cycle rejection and compatibility checks; no silent dependency execution. **In progress:** API 9 bounded same-repository dependencies, source/version/enable checks, transitive graph validation and dependency revision stamps. No auto-install or shared module execution. Device validation pending.
- [ ] Export/import installed add-on list and settings; explicit user choice for data, schema validation, preview, backups and no secrets in exports. **In progress:** portable setup JSON, sources-only default, optional settings, strict bounds and immutable download review; no package bodies or runtime storage/logs. Existing installs skipped. Device validation pending.
- [ ] Configurable network access with explicit per-domain permission, HTTPS, size/time/rate limits, no local/private address access by default, no implicit cookies or tokens.
- [ ] Per-add-on resource monitoring, execution quotas, bounded concurrency and diagnostics; keep Spotify responsive. **In progress:** bounded automatic execution quota, 8-second batch admission deadline, rotation after budget skips, separate quota/budget profiler counters, bounded successful startup markers. No memory/CPU measurement or real-device performance baseline yet.
- [ ] Durable update transaction and recovery tests covering interrupted install, rollback, corrupted state, trust revocation and restart.
- [ ] Security regression suite and threat model; verify permission, package integrity, path, parsing, UI and network boundaries. **In progress:** strict JSON, bounded input, permission/revision checks, malformed backup tests and documented threat model; independent review and device tests pending.
- [ ] Document recovery steps and provide a user-visible way to disable all add-ons. **Implemented; device verification pending:** recovery guide and confirmed disable-all transaction with safe mode.

**Exit gate:** safe behavior under malicious/malformed packages, timeouts, crashes, offline state and interrupted updates; no high-severity known security regressions.

## 0.13 — project and release infrastructure

- [ ] Public project website with real screenshots, installation guide, changelog and roadmap. **In progress:** static responsive homepage, API/permission reference, allowlisted site build and manual GitHub Pages workflow; deployment requires repository Pages configuration and a successful workflow run. No fabricated screenshots.
- [ ] Dedicated add-on repository separate from the loader; plan migration without breaking current source URLs or trust.
- [ ] Automated marketplace submission checks: schema, package hashes, permissions, compatibility, size limits, review and provenance. **In progress:** production-only paths, exact version/hash-bound device attestation, required permission justifications and license metadata, SDK native settings validation, CI release gate. Human review and actual device evidence still required.
- [ ] Stable, beta and developer release channels with explicit opt-in and separate manifests; stable users never receive beta builds implicitly. **In progress:** explicit beta/developer publication and monotonic stable promotion of the identical tested beta asset with maintainer validation evidence; legacy preview URLs preserved. Workflows not yet dispatched.
- [ ] Automated compatibility checks for new Spotify versions using legally available target APKs and ABI evidence; no redistribution of Spotify APKs.
- [ ] Centralized documentation, release notes, compatibility matrix and migration instructions.
- [ ] Preserve the existing remote Morphe source and signed APK update path; test updates from supported old releases.
- [ ] CI artifact validation and reproducible build instructions, release recovery, backup and versioning procedures.
- [ ] Maintain GitHub-only/free core infrastructure; optional services require a separate decision.

**Exit gate:** repeatable release workflow, documented onboarding, tested channels and compatibility checks.

## 1.0 — stable public platform

- [ ] All earlier mandatory exit gates satisfied; unsupported or optional features explicitly documented rather than silently promised.
- [ ] Stable versioned SDK and deprecation/migration policy.
- [ ] Production marketplace with verified packages and published submission guidelines.
- [ ] Successful clean installation, migration, OTA, rollback, safe-mode and backup/restore matrix.
- [ ] Real-device coverage for supported Android/WebView/Spotify combinations; phone and tablet UI acceptance.
- [ ] Performance and reliability baseline, regression budget and security review.
- [ ] Public stable release, support/reporting guide and maintenance plan.

## How to track progress

For every task, record its implementation commit, automated test result and device evidence when relevant. Check a box only when its stated scope is satisfied. Keep partial implementations explicitly marked. Update the roadmap when a milestone is started or completed, or a blocker is discovered. The current main branch and release manifest, not this document alone, determine what has actually shipped.

**Immediate order:** validate the manual-only update migration; carry forward outstanding broader 0.7 regression coverage; implement 0.8 verified native routes in small increments; then proceed with 0.9–1.0. Website/docs can be developed in parallel without blocking native API research.

**0.9.1 recovery work:** explicit bounded app-private backup and restore; atomic replacement, restored entries disabled, safe mode on, new revisions. Portable backups, resource monitoring and device validation remain outstanding.

**Developer preview progress:** explicit on-device Android sandbox evaluation with synthetic permitted events, default settings and temporary storage. Shares the production worker and output validation but never installs, persists or dispatches commands. Native device validation and pairing remain outstanding.

**Next release gate:** consolidated [1.9.2 device validation plan](docs/device-validation-1.9.2.md) with immutable fixtures; local `:patches:inspectPlayerAbi` task for target-specific evidence. No additional device PASS results or publication claimed.

**APK evidence (API 12):** supplied split base APK inspected locally; read-only native position, duration and playback option snapshot implemented using verified field constants on the existing GetState stream. Queue, playlist modification and timed lyrics schemas identified; call-site and runtime validation outstanding. No APK redistribution.

**Native queue progress:** actual GetQueue streaming call and byte parser identified in supplied DEX; API 12 adds a bounded explicit-page snapshot with occurrence validation, timeout and rate limit. AddToQueue/SetQueue and PlaylistService/Modify call sites located, but writes not enabled pending revision/access and device tests.

**Developer scaffolding:** API 12 native-state and native-queue templates, generated manifest-scoped editor declarations and JavaScript project configuration for all five templates. Regression coverage checks validation, packaging, scope visibility and non-overwrite behavior. Check and preview publication discover all SDK tests; preview publication also compiles TypeScript targets and validates the website. On-device testing remains deferred to the combined beta.

**Production candidate progress:** Playback Inspector (API 12) adds manually sampled playback details and bounded queue inspection, with no write scopes. Mock regressions cover missing state, false versus unknown options, mismatched queue identity, exact revision strings and snapshot clearing. Remains unlisted pending combined device validation.

**Page-action reliability:** capture an immutable track/occurrence/context identity; recheck it, enabled revision, safe mode and generation at worker admission and output application. Native queue action acknowledgement now follows actual dispatch admission, not merely starting a request. Missing occurrence identity remains unsupported for native queue reads. Unit regression coverage added; device confirmation pending.

**Deterministic replay:** optional bounded custom event scenarios with declared page/surface action checks, initial storage, event-by-event output and example native snapshot replay. Mock storage limits now count UTF-8 bytes and media callbacks require mediaChanged events. Automated tests cover invalid scenarios and stale flags; the simulator remains trusted-local only and cannot establish Android sandbox equivalence.

**API 13 native option events (bundle 1.9.6):** opt-in read-only nativeStateChanged callback on known-to-known playback option transitions, same occurrence/context only, rate limited and no polling; no native commands on the event. Java, SDK, browser and replay coverage added. No exact seek event or mutation route claimed. Device verification remains pending.

**Profiler and diagnostics:** process-local host worker CPU timing (not the isolated WebView process), aggregate privacy-safe report with explicit review/copy in Developer tools, no add-on identifiers, code, source, logs or song data. Java regression coverage added; actual isolated JS CPU/memory attribution and device baseline remain outstanding.

**Native ABI tooling:** local APKM root base extraction with bounded size/count and cleanup; service/method/client-call co-occurrence inventory to prioritize instruction-level validation. Synthetic extraction tests added. The previously uploaded archive is not available in this conversation's working files, so no fresh target-specific evidence or new native write/lyrics implementation is claimed.

**API 14 native write preview (bundle 1.9.7):** reuploaded target APKM matched the documented base SHA-256. Exact SetOptions and AddToQueue call sites, field numbers, optional boolean and local-only command option confirmed. Separate permissions, explicit page actions, matching local session/occurrence, rate limit and bounded single request; no bypass of Spotify restrictions or retries. SDK, fixture, patch-time field checks and automated tests added. Queue removal/reordering, playlist editing and authorized lyrics observation remain outstanding; no device verification or publication claimed.

**API 15 queue edit preview (bundle 1.9.8):** reviewed revision + selected URI/index, fresh queue identity/revision checks and local-only bounded single-item move/removal. Untouched native ProvidedTrack payloads and all previous entries are preserved verbatim, rather than reconstructed from the lossy public URI snapshot. Rejects unknown queue-level fields, oversized lists, restricted/ambiguous occurrences and malformed wire data. Added exact field checks, SDK/fixture and synthetic regressions. Real queue service enforcement, completeness and mutation effects still require device validation; no stable release claimed.

**Marketplace discovery:** local recently viewed list (40 hashed package identities), filter/sort, independent clear action, and explicit public GitHub feedback link for first-party packages. No tracking service, fake ratings or automated submission; production listings remain gated by real device reports.

**Marketplace release preparation:** generate exact-hash pending validation drafts, refuse overwrite, require a completed device record before catalog changes, and reject ambiguous JSON in production records. Regression tests use temporary synthetic records only. No production entry has been listed.

**Developer review:** compare an editor draft with an installed same-ID package, showing API/version, permission differences, manifest-section changes, installed source and draft hash. No installation or automatic execution. Installed hot reload remains deliberately separate from the manual update policy.

**Release readiness inventory:** deterministic version/channel status, exact candidate package hashes, permission scopes, listing and device-attestation status; exported by Check and preview publication. Does not mark tests passed or publish automatically.

**Queue Manager candidate:** production-oriented two-step queue review/edit pages with configurable upcoming slots, one-use revision, occurrence/context and setting checks, and mock regressions. Remains unlisted until real validation.

**API 16 / bundle 1.9.9:** guarded single-track playlist append request. Explicit page action only, current playlist identity, positive fresh ownership/insert/editable/loaded checks and local playback. No generic operation or removal/reordering. Fixture, ABI guards and SDK tests added; target response and actual append semantics require device verification.

**API 17 network resources:** exact manifest-declared public HTTPS GET per explicitly confirmed page action, no dynamic URLs or write-scope combinations, bounded response/time/rate, numeric IPv4 connection after DNS filtering, platform TLS hostname verification, no redirects/cookies/tokens/proxy. SDK, synthetic fixtures and parser/address tests added. Device TLS interoperability and independent security review pending; no arbitrary fetch or background networking.

**Network fixture and distribution preparation:** use an explicit public JSON GitHub API resource for the HTTPS fixture, with a fixed non-identifying host User-Agent. Document repository migration without silently changing installed source identity, and release recovery checks. Dedicated repository and Pages deployment not yet performed.

**Live developer iteration:** explicitly approved paired draft watch can automatically evaluate changed script-only bytes for a selected synthetic event while the editor remains visible. Any non-script manifest change cancels approval; temporary outputs only, no real commands, network or installed mutation. Unit tests for the approval contract added; device lifecycle verification pending.

**Album-context action preview:** API 17 accepts album declarations and routes ordinary album URIs through the existing shared list menu provider without changing Shuffle+. Static DEX evidence shows the provider is reached with the player context URI; native album-screen placement is not proven. SDK, preview fixture and source/target isolation tests added.

**Home dashboard:** existing Add-ons pill can open a host-owned read-only panel of active user-pinned page cards and value/progress rows, even without Home action declarations. Visible refresh only, bounded to 12 cards, closes on stale revision, unpin or safe mode. No arbitrary Home feed injection or playback/network action from dashboard. Device layout/lifecycle verification pending.

**API 18 fresh native ranges:** explicit playlist, library and Liked Songs page reads beyond the old cached scan caps using existing verified range-query fields. Preserves duplicate/unknown rows and null unknown totals, refuses ambiguous pinned rows and inconsistent responses, enforces source scopes and rechecks offset/context/revision. SDK, preview/replay and parser regressions added. Real range semantics, large-list and duplicate-row behavior still require device testing; no unfiltered playlist row identities or exact duplicate playback position claimed.

**Combined device validation kit:** CI produces a source-commit-bound package/fixture inventory, exact built patch digest, immutable URLs, copied review-only package manifests and pending structured results. Historical test checklist is included with current-build guidance. No fake device evidence or stock APK distribution. Tests cover byte identity and non-overwriting output.

**API 19 reviewed playlist row edits:** verified string row IDs and content signature, separate playlist.edit scope, exact current owned playlist and row permission checks, row-specific fingerprint, explicit native confirmation and fresh row validation before remove or move-to-end. No removal by URI, arbitrary destination or bulk operations. No server-side compare-and-set field identified; concurrent changes after fresh validation are still possible. SDK, ABI guards, synthetic fixture and duplicate/stale regression tests added; real-device semantics and confirmation lifecycle must be tested.

**API 20 playlist repositioning:** move one reviewed occurrence before another reviewed occurrence at a separate offset. Explicit native confirmation, two fresh permission-checked reads, matching content signature and total, exact tokens and distinct row IDs. Native before-field ABI guard, fixture and regression tests. This supports widely separated offsets within the declared settings range; no bulk move or server-side atomic revision guarantee. Device semantics still need testing.

**Stable evidence gate:** publish exact validation manifest and pending report template with each new preview; verify downloaded release assets byte-for-byte before updating sources. Stable workflow requires reviewed version-bound report on main, exact source/tag and artifact hashes, full fixture coverage and actual observations for every required PASS. Any FAIL blocks. Optional/unlisted omitted checks require reasons, listed candidates require PASS. No stable publication or fabricated results.

**API 21 empty playlist creation:** distinct permission, explicit reviewed name and native confirmation, verified fresh rootlist create request with no arbitrary account/folder/visibility/clone parameters. Bounded local admission and no retries. Positive status plus ordinary created URI required for host success toast. SDK, ABI and fixture tests added. No creation performed on a real account yet; actual visibility/defaults and response semantics require device testing.

**Installed developer hot reload (read-only development session):** explicit paired PC approval for script-only changes of the same enabled installed manifest, real permitted events/settings and temporary in-memory storage. No installation, persistence, notifications, network scopes or write commands. Foreground-only, stops at pairing expiry, safe mode/revision change, manifest mismatch, connection failure or user stop. Original package/data unchanged. Runtime/session generation tests added; real-device lifecycle and layout verification pending. Full write-capable production hot reload is intentionally not supported under the manual update policy.

**API 22 native lyrics observation:** optional verified render-state observer, explicit page action and one current line from matching local playback and positively uncapped line-synced model, short-lived weak reference. No service request, cap override, preview lines or export API. Scoped SDK and synthetic fixture/tests added. Device availability and timing unverified.

**Optional native shortcut entry points:** Home dashboard tile in the verified native shortcuts grid only when free capacity exists; exact native navigation hook consumes its reserved URI. Dedicated Now Playing action button only when the existing verified shuffle view sits in a compatible horizontal LinearLayout with enough measured space. Both off by default, no stock row displacement, generic tile label only, existing Home chip and shuffle long-press fallback. Live custom values remain in the host dashboard, not arbitrary feed cards. Actual placement requires device verification.

**Testing marketplace catalog:** four unvalidated candidate packages discoverable through a separate, manually imported commit-pinned catalog. Deterministic generation and exact-hash CI checks; included with validation kit and preview notes. Official production catalog and listing gate unchanged.

**Website deployment:** initial Pages deployment [passed](https://github.com/almogmaman12/SpotifyAndroid-Loader/actions/runs/47896122266). [Public website](https://almogmaman12.github.io/SpotifyAndroid-Loader/) is available; source changes redeploy independently of patches. The API 22 combined beta has an explicit version-bound publication request; actual publication and real device evidence remain pending until the corresponding workflow and device checks succeed.
