# SpotifyAndroid Loader — experimental 0.5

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

Rules work on Android 7+. JavaScript requires Android 8+ and a compatible System WebView supporting isolate heap limits and termination. It runs in a separate sandbox process, with a 16 MiB heap and one-second evaluation timeout. There is no Android object bridge, arbitrary networking, dynamic native code, player write API or persistent JavaScript globals. The runtime accepts a bounded result and validates every granted permission natively. Packages are limited to 32 KiB; up to 16 installed add-ons. See [SDK](../sdk/README.md) for exact quotas and event behavior.

A SHA-256 fingerprint is not publisher authentication or a package signature. Trust publishers before installing. Automatic background update polling, signed package verification, arbitrary UI, playback/queue/playlist APIs, and a fork-hosted Morphe release source are not implemented yet. Events are best-effort, not precise listening statistics. Upstream native extensions are unaffected by safe mode. API 1 was tested on a real device; API 2 needs device validation.

## Marketplace (0.4)
Open Add-on Manager > Marketplace > Official add-ons. The catalog and its packages are downloaded from the same immutable Git commit. The catalog lists a SHA-256 of each exact file; the loader validates the hash and ID, name, version before displaying the permission review. This does not authenticate the publisher. The Sources tab accepts up to eight custom commit-pinned GitHub catalog URLs. Catalog refresh resolves the repository's default branch; all paths are repository-root-relative. No silent installation. The Updates tab provides per-add-on checks. Search is available in the catalog dialog. Background polling and automatic installation are not implemented yet. The fork preview publisher is configured; see [release instructions](releases.md). The remote source is available only after successful publication.

## Loader 0.5 security and update center
Automatic discovery defaults on and scans at startup if due, then every six hours while the Spotify process is alive (timer checks every 15 minutes). No OS background job is installed. Safe mode pauses scans. Updates require explicit installation and activation. The Updates tab includes manual Check all and Refresh results. No private account credentials are used.

Publisher keys are pinned separately under Sources > Trusted publisher keys. Pinned repositories must provide valid RSA-SHA256 signatures over the exact package bytes, repository and path. Signature sidecars live beside the package as addon.json.sig.json at the same commit. Unpinned publishers are still manually reviewable and labeled unverified. Existing packages are not retroactively verified. No official key is pinned or generated automatically. See SDK signing instructions. Automatic installation remains disabled until recovery is validated on-device.

API 3 introduces native-rendered toggle and text settings, and permission-gated skip-next (current track only, globally rate-limited). The developer can reload active listeners without restarting Spotify. See the [SDK](../sdk/README.md), [settings demo](../examples/settings-skip/addon.json) and [recovery test](../examples/recovery-test/README.md). Timeout and rollback still need device validation. Play/pause/seek, custom views, additional settings types, automatic activation of signed updates and richer marketplace metadata remain future work.

## Loader 0.6
Signed automatic updates require global and individual opt-in, a previously verified installed version, matching signing key, path, runtime and API, and no new permissions. Rollback disables the add-on and its automatic update option. See [publisher setup](publisher.md). API 3 settings now also accept number/slider (integer min/max), select (2–16 options), color (#RRGGBB) and an optional section label. The loader renders these controls natively. Catalog v2 adds category, developer and changelog, while the original catalog remains for older loaders.

API 4 adds context snapshots, contextChanged events, read-only current playlist snapshots (first 32 playable tracks, cached 60 seconds, unavailable outside supported playlist contexts), and permission-gated playContext for playlist/album URIs. Events remain best effort, bounded and throttled. No arbitrary Spotify routes are exposed. Queue editing, playlist mutation, pause/resume/seek/previous and their events need native bridge evidence; they are not implemented. See examples/playlist-context.

API 4 supports declarative custom pages with information rows and references to native settings. Developer tools expose installed source, a 20-entry per-add-on log history and reviewed update loading. Full unattended developer hot reload, live remote debugging, marketplace images and version history remain pending. No official private key has been generated in CI or uploaded.

## Loader 0.7 interface refresh
The public catalogs are intentionally empty until production add-ons are published. All first-party development fixture IDs are removed once from existing installs when their repository and exact fixture path match. Third-party add-ons are untouched. The examples remain in the repository for SDK documentation and regression tests, and can still be explicitly installed for development. The manager now uses selected navigation chips, summary and package cards, dedicated add-on details, inline marketplace search, loading/empty/error states, and grouped controls. No Spotify player or home-screen changes are made by this interface refresh.

## Loader 0.8 development
API 5 introduces bounded playlist scanning, a unique playable-list position (not shuffle queue order), playlist pages, previous/next playlist tracks, a bounded saved-playlist/album snapshot and best-effort startup/timer events. These features need real-device verification; playback time, native pause/resume/seek/previous, true queue, playlist mutation, saved songs/artists and lyrics are still pending. Development fixtures remain unlisted.
