# SpotifyAndroid Loader — experimental 0.3

This fork retains upstream Spicetify patches and their GPL-3.0 licensing. The add-on manager is available when **Spicetify extensions** is selected in Morphe.

## JavaScript preview (0.2)

The rules runtime remains supported. The [JavaScript SDK](../sdk/README.md) and [JavaScript Notifier](../examples/javascript-notifier/addon.json) are experimental. On Android 8+ with a suitable System WebView, scripts run in the out-of-process AndroidX JavaScriptEngine, with a 16 MiB heap, one-second evaluation timeout, bounded output, and automatic disabling on failures. AndroidX dependency injection into real Spotify still needs device verification. No automatic updates, signature verification, network or privileged native access. The native extension retains minSdk 24; JavaScript execution is gated to API 26+ and requires a compatible WebView.

## First milestone

- Install a bounded JSON add-on from a full-commit-pinned raw GitHub URL.
- Preview ID, repository, permissions, notification text and the downloaded SHA-256 fingerprint.
- Installed packages start disabled; enabling is separate. Safe mode pauses all downloaded add-ons.
- Updates are manually reviewed, must increase the integer version, and must use the same owner/repository. They disable the add-on until enabled again.
- One previous version is retained for manual rollback (also disabled). Remove deletes the installed entry and backup.
- No APK rebuilding is required for compatible rules-v1 add-ons or updates once the loader is installed.

## Try the first add-on

Use the [example](../examples/track-notifier/addon.json). In GitHub, open the file, press **y** to pin the view to a commit, then use its Raw button. Copy the resulting URL (must contain the full 40-character commit SHA). In patched Spotify, open Spicetify > Add-on Manager > Install or update from GitHub. Review and install, then enable Track Notifier. Play one song to establish a baseline, then skip to another song. A toast should appear. Notifications are rate-limited to one per three seconds globally.

## Package API 1

The example is the complete format. IDs are lowercase ASCII (1–64 characters), names up to 80 characters, version a positive integer. Package limit 32 KiB, 16 installed add-ons. For rules-v1, only trackChanged → toast is supported, with a plain text message up to 120 characters. No script, HTML, reflection, network calls, dynamic native code or raw player data are exposed to packages. Initial player state, episodes and advertisements do not trigger rules. Rule evaluation uses the existing player state bridge.

## Threat model and limits

Only HTTPS raw.githubusercontent.com links pinned to a Git commit are accepted; redirects are rejected. A hash shown in the review is an integrity fingerprint, NOT publisher authentication or a signature. Trust the repository owner before installing; no automatic updates yet. Packages are stored in app-private preferences. This is a restricted declarative interpreter, not a JavaScript sandbox. Existing native Spicetify extensions are unaffected by add-on safe mode.

## Next milestones

1. Verify build and on-device patching, install, enable, update, rollback and safe mode on stock target Spotify.
2. Prototype a genuinely isolated JavaScript runtime with CPU/memory limits and kill/restart semantics, compatible with Morphe APK injection (including manifest restrictions). Do not expose a WebView Java interface or execute downloaded DEX.
3. Version a permission-gated player/events/storage API, add fault isolation and automatic rollback; then publish TypeScript SDK and signed packages.
4. GitHub catalog, update checks, developer tooling and add-on marketplace.

Signed package verification, automatic OTA discovery and automatic rollback remain unimplemented. JavaScript failures disable the current package; users may manually roll back.

## Loader 0.3
API 2 adds local per-add-on storage, best-effort track metadata, last-run diagnostics, permission review, automatic rollback to a disabled previous version after evaluation failure, and per-add-on GitHub update checks. Checks resolve the default-branch HEAD, then fetch the same path at that immutable commit. Review and enable separately; no silent installation or background polling. The GitHub SHA fingerprint is not a publisher signature. See the [SDK](../sdk/README.md). API 1 remains supported. 
