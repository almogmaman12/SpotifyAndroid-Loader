# SpotifyAndroid Loader — experimental 0.8.1

This fork retains upstream Spicetify patches and their GPL-3.0 licensing. Select **Spicetify extensions** in Morphe. Open Spotify > Spicetify > Add-on Manager.

## What works

- API 1 rules and JavaScript add-ons; API 2 adds per-add-on storage, best-effort metadata and diagnostics.
- Install from an immutable commit-pinned raw GitHub JSON URL. Review permissions and code before installation. Enable separately.
- Check update per add-on: resolves the public repository's default-branch HEAD and retrieves the same path at that immutable commit. Newer versions require approval and are installed disabled.
- Safe mode pauses downloaded add-ons. Remove deletes the add-on and its backup.
- One previous version and storage snapshot are retained. Manual rollback and automatic rollback after script failure restore that version disabled, requiring explicit approval to run again.
- No APK rebuild for compatible downloaded add-ons or their updates.

## Try the examples

See [Track Notifier](../examples/track-notifier/addon.json), [JavaScript Notifier](../examples/javascript-notifier/addon.json) and [Storage Counter](../examples/storage-counter/addon.json). In GitHub press **y** to pin to a commit, open Raw and copy the URL. Install from the manager, enable, play a song to establish the baseline, and skip to another. Wait at least three seconds between changes. Storage Counter should increment across Spotify restarts. Disable or enable safe mode to pause it.

## Security and limitations

Rules work on Android 7+. JavaScript requires Android 8+ and a compatible System WebView supporting isolate heap limits and termination. It runs in a separate sandbox process, with a 16 MiB heap and one-second evaluation timeout. There is no Android object bridge, arbitrary networking, dynamic native code, player write API or persistent JavaScript globals. The runtime accepts a bounded result and validates every granted permission natively. Packages are limited to 32 KiB. There is no fixed install-count limit; backup and setup transfer keep their byte budgets, and automatic execution has separate limits. See [SDK](../sdk/README.md) for exact quotas and event behavior.

A SHA-256 fingerprint is not publisher authentication or a package signature. Trust publishers before installing. Add-on signing and automatic update polling/installation were removed in 0.8.1. Review code and permissions before installing; a repository compromise can still affect a manually reviewed update. Events are best-effort, not precise listening statistics. Upstream native extensions are unaffected by safe mode. API 1 was tested on a real device; API 2 needs device validation.

## Marketplace (0.4)
Open Add-on Manager > Marketplace > Official add-ons. The catalog and its packages are downloaded from the same immutable Git commit. The catalog lists a SHA-256 of each exact file; the loader validates the hash and ID, name, version before displaying the permission review. This does not authenticate the publisher. The Sources tab accepts up to eight custom commit-pinned GitHub catalog URLs. Catalog refresh resolves the repository's default branch; all paths are repository-root-relative. No silent installation. The Updates tab provides per-add-on checks. Search is available in the inline catalog. Background polling and automatic installation are not supported. The fork preview publisher is configured; see [release instructions](releases.md). The remote source is available only after successful publication.

## Loader 0.5 security and update center
Update discovery is manual only. Safe mode pauses scans. The Updates tab includes Check all updates and Refresh results. Every update requires explicit review and installation, and installs disabled.

API 3 introduces native-rendered toggle and text settings, and permission-gated skip-next (current track only, globally rate-limited). The developer can reload active listeners without restarting Spotify. See the [SDK](../sdk/README.md), [settings demo](../examples/settings-skip/addon.json) and [recovery test](../examples/recovery-test/README.md). Timeout and rollback still need device validation. Play/pause/seek, custom views, additional settings types, richer marketplace metadata remain future work.

## Loader 0.6
API 3 settings now also accept number/slider (integer min/max), select (2–16 options), color (#RRGGBB) and an optional section label. The loader renders these controls natively. Catalog v2 adds category, developer and changelog, while the original catalog remains for older loaders.

API 4 adds context snapshots, contextChanged events, read-only current playlist snapshots (first 32 playable tracks, cached 60 seconds, unavailable outside supported playlist contexts), and permission-gated playContext for playlist/album URIs. Events remain best effort, bounded and throttled. No arbitrary Spotify routes are exposed. Queue editing, playlist mutation, pause/resume/seek/previous and their events need native bridge evidence; they are not implemented. See examples/playlist-context.

API 4 supports declarative custom pages with information rows and references to native settings. Developer tools expose installed source, a 20-entry per-add-on log history and reviewed update loading. Full unattended developer hot reload, live remote debugging, marketplace images and version history remain pending.

## Loader 0.7 interface refresh
The public catalogs are intentionally empty until production add-ons are published. All first-party development fixture IDs are removed once from existing installs when their repository and exact fixture path match. Third-party add-ons are untouched. The examples remain in the repository for SDK documentation and regression tests, and can still be explicitly installed for development. The manager now uses selected navigation chips, summary and package cards, dedicated add-on details, inline marketplace search, loading/empty/error states, and grouped controls. No Spotify player or home-screen changes are made by this interface refresh.

## Loader 0.8 development
API 5 introduces bounded playlist scanning, a unique playable-list position (not shuffle queue order), playlist pages, previous/next playlist tracks, a bounded saved-playlist/album snapshot and best-effort startup/timer events. These features need real-device verification; playback time, native pause/resume/seek/previous, true queue, playlist mutation, saved songs/artists and lyrics are still pending. Development fixtures remain unlisted.

## Loader 0.8.1 manual-update policy
Package signing, publisher key management, automatic background discovery and automatic installation are removed. Existing real add-ons, settings, storage, backups and enabled states are preserved; legacy signing/automatic-update preferences and the exact official signed OTA fixture are removed on upgrade. Manual discovery is read-only. A review binds to the exact downloaded package and installed revision, checks source repository/path and version, shows newly requested permissions, and requires explicit installation and activation. Automatic rollback after runtime failure remains enabled for safety. Android APK signing/Morphe installation is unchanged.

## Loader 0.8.2 preview
API 6 extends read-only library snapshots to saved artists and bounded playable Liked Songs, adds track occurrence identity and a permission-gated local media-volume API. Device validation pending. Manual-only add-on updates are unchanged.

## Loader 0.9 preview
API 7 adds native custom page live values, progress bars and explicit action buttons. The sandbox can update its scoped local storage and handle pageAction events; all dynamic rows and actions are inactive in safe mode. No arbitrary Android views, HTML, network or native routes are exposed. See examples/dynamic-page and SDK. Device validation pending.

## Loader 0.9.1
Catalog schema 3 is the default official marketplace; old catalogs remain available for previous loaders. Developer tools include process-local profiler counts, elapsed times and busy-worker drops. Backup & recovery stores one explicit app-private snapshot (maximum 2 MiB), containing installed packages, settings, storage and rollback copies. Restore replaces installed entries atomically, gives them fresh revisions, leaves all disabled and turns on safe mode. It is not an off-device backup; clearing app data removes it. Device tests pending.

### Interrupted evaluation recovery
A local marker exists only while an add-on JavaScript evaluation is running. If Spotify's process ends before clearing it, the next runtime startup disables the exact matching add-on revision as a precaution. Two such interruptions within 15 minutes activate safe mode. A normal force stop or OS memory kill can also interrupt an evaluation, so this is not a crash attribution claim. The existing rollback copy is retained. The Installed page shows a recovery notice; review and re-enable manually when appropriate.

### Portable setup
Backup & recovery offers a portable JSON setup plan (64 KiB max, 16 entries). Export source URLs only or explicitly include settings, which may contain personal information. Package bodies, logs and local storage are excluded. Import parses a bounded schema, previews sources, downloads each immutable package only when tapped, checks its normalized package fingerprint and exact identity, reviews permissions and settings, and installs disabled after confirmation. Existing add-ons are never overwritten. This is not a cryptographic publisher verification or a full backup of app data.

## Loader 0.9.2 preview
Manage add-on → Manage permissions allows per-required-scope revocation/restoration. Revocation disables the add-on; restoring scopes does not auto-enable it. API 9 optional same-repository dependencies have inclusive version ranges and exact relative paths, must be separately reviewed and enabled, and are checked transitively before execution. Dependencies cannot execute each other's scripts or read each other's storage. Missing, incompatible, revoked or disabled dependencies block the dependent runtime; revision changes invalidate stale work. Device validation remains pending.

### Marketplace browsing and compatibility
Favorites are local, tied to repository/path/package ID, and survive new commits without treating a different repository as the same add-on. Developer profiles show catalog-declared names and the actual GitHub repository, not verified identities. The last successfully parsed catalog for up to nine sources is cached in private app data. Saved catalogs display metadata/changelogs only, explicitly marked outdated; package review, images and historical code downloads require an online catalog refresh. No code or background fetching is cached or enabled. Clear saved catalogs in Marketplace. Developer tools report WebView JavaScript sandbox support; JavaScript package review refuses unsupported devices. The actual runtime still checks required heap/termination features before evaluation.

### On-device developer preview
Developer tools → Android sandbox preview accepts your own trusted pasted addon.json (JavaScript only). Validate and review its permissions and select a supported synthetic event. It shares the real Android evaluation worker and permission/output validators, uses empty temporary storage and default settings, and returns a text-only synthetic result. No package is installed, no playback command or notification is dispatched, no real Spotify metadata is read, and no production add-on state is changed. The preview is unavailable in safe mode or when the worker is busy. It is not a complete live integration test; playlist/library data are intentionally unavailable. No PC pairing or automatic updates are introduced.

### Pinned pages and quick panels
Active custom pages can be pinned to the Installed screen. Pins are local and tied to repository, package path, ID and page title; a renamed page is not silently rebound. The dashboard offers a host-rendered bottom quick panel for pages with `ui.pages`: static information, bounded local values, progress and existing declared actions. Settings remain on the full page. The panel closes if the manager detaches or eligibility is lost; actions always recheck current revisions and safe mode. No arbitrary Android views or new Spotify Now Playing/Home hooks are introduced. Device layout validation remains pending.

### Reviewed historical versions
An online catalog's immutable historical release can be reviewed and installed disabled. For an existing package, only the same repository/path/ID and a lower version qualify; normal updates must still increase versions. A downgrade starts with default settings and empty storage, preserves the original package/data as the single recovery copy and carries shared revoked scopes. The original installation can be restored disabled even if its version is higher. A failed historical switch may also restore that recovery copy. Older releases may be incompatible or lack fixes; current catalog compatibility is not a guarantee about older versions. Offline history remains metadata-only. Device validation pending.

### Add-on theme palettes (API 10)
A bounded declarative dark palette can be previewed and explicitly copied to the existing personal theme settings. Applying is a separate user action, not a script command. It replaces the selected theme and removes any background image; reset through Theme settings. Requires Theme colors patch on Android 11+; unsupported devices only show previews. Device verification pending.

### Runtime execution budgets
The shared single worker never queues playback events. Automatic evaluations are admitted at most 30 times per package per 60-second window; after eight seconds of a dispatch, no new automatic evaluation starts (a running evaluation retains its existing sandbox deadlines). Subsequent automatic dispatches rotate toward skipped work when available. Explicit page actions remain subject to busy-worker rejection, revision/permission checks and existing sandbox limits, but are not counted against automatic quota. The profiler distinguishes busy dispatches, batch skips and per-package rate skips. Successful startup markers are recorded only after output is accepted and bounded to 128 entries. All counters reset with the process; no guaranteed delivery, CPU or memory measurement is implied.

### Native surface action shortcuts (API 11)
Enable the separate Native add-on shortcuts control and a package requesting `ui.actions`. One Add-ons pill on Home, Add-on actions in supported track/artist/playlist menus, or the existing shuffle long-press opens a bounded chooser. Only explicitly selected active actions are dispatched, no playback commands are applied, and no new Spotify native objects enter scripts. Normal taps, Trash Bin and Shuffle+ are preserved. Stale native menus may need a rebuild to remove an entry, but execution is rejected immediately after disable or safe mode. No album hook, new dedicated player button or rich Home widget is claimed. Real-device testing pending.
