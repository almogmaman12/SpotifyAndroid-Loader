# Combined beta validation plan (historical and current checks)

**Not a completed test report.** The last device-confirmed baseline is loader 0.8 / bundle 1.8.0. The accumulated API 6–9 features and manual update migration should be tested in one combined repatch rather than one per commit. Candidate source: `f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910` (later documentation/build-only commits may follow). Record the actual published release commit, artifact hash, Android SDK, WebView version and stock Spotify version in the report.

## Before installation
Use the exact source commit, patch SHA-256, current release version and immutable package links from the successful build's `validation-kit` artifact. The 1.9.2 links and version references in the original sections below are historical; do not mistake them for the latest beta.
- Wait for the Check workflow for the exact intended main commit to pass.
- Publish beta via the existing Publish loader preview workflow. Do not promote stable.
- Refresh the existing Morphe remote source and confirm the exact published candidate bundle.
- Preserve the same APK signing key and existing app data; no add-on publisher key is needed. Keep a recovery copy of the prior known working build.
- Leave a real previously installed add-on in place to test migration. Avoid clearing Spotify app data.

## Core regression checks

| Area | Expected result |
| --- | --- |
| Upgrade | Existing real add-ons/settings/storage survive; signed test fixture and signing controls disappear |
| Updates | No automatic check/install switches or background scans; explicit check and review required; installation disabled |
| Existing APIs | API 1–5 fixtures and existing packages retain supported behavior |
| Sandbox | Safe mode stops execution; no unapproved native actions; normal Spotify still works |
| Navigation | Installed, Marketplace, Updates, Sources, Developer tools and custom pages render and navigate correctly |
| Recovery | Backup/restore works on disposable test data; restored packages disabled and safe mode on |
| Permissions | Revoke a required scope, confirm disabled, restore scope, explicitly enable |
| Dependencies | Missing and incompatible dependency blocks execution; no implicit installation |
| Setup transfer | Sources-only export, optional settings, preview/import disabled; existing IDs not overwritten |
| Restart | Add-on settings, favorites and manual-update policy persist |

## New device fixtures

Use the immutable commit URLs below (development fixtures are not production marketplace listings). Review the requested permissions before enabling. Do not replace a newer installed package with an older fixture.

| Fixture | Test |
| --- | --- |
| [Library & volume](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/examples/library-volume/addon.json) | Observe saved artists, bounded library, Liked Songs and local media volume in logs; note unavailable data rather than counting it as PASS |
| [Dynamic pages](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/examples/dynamic-page/addon.json) | Track counter, last song, progress, reset action, disabled/safe-mode behavior |
| [Media session](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/examples/media-session/addon.json) | Refresh timeline and queue, compare position/duration with player; explicitly test pause, resume, previous and seek if advertised |
| [Media events](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/examples/media-events/addon.json) | Observe playback-state and published queue change logs; missing session identity/queue is NOT AVAILABLE, not PASS |
| [Catalog fixture](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/examples/catalog-media/catalog-v3.json) | Add as catalog source; compatibility, icon, historical version, favorites, developer profile, saved offline browse; offline installation unavailable |
| [Track Bookmark](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/addons/track-bookmark/addon.json) | Save current track and optional note, copy URI, clear; no playback changes |
| [Playlist Progress](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/addons/playlist-progress/addon.json) | Compare unique playable playlist position, unknown/duplicate handling and progress display |

Optional [media volume control fixture](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/f923d3cf2fccb2c143e5a18ff1fb4e84dd75b910/examples/volume-control/addon.json) reduces local media volume by one step on an observed track change. Test only at a comfortable volume, then disable/remove it.

## Developer and offline tests
- Open Developer tools, inspect sandbox support, profiler and live console. Change tracks and refresh the visible console.
- Paste the Dynamic pages package JSON into Android sandbox preview. Run a synthetic track event and verify output says `commandsApplied: false`. Verify that no installed package changes and safe mode refuses preview.
- Save an item in the catalog, close/reopen Spotify, verify the favorite is retained. Open the saved catalog offline; ensure no install button is offered.
- Inspect phone and tablet layouts, font scaling and the currently selected Spotify theme. Capture actual screenshots only with private data removed.

Report each item as PASS, FAIL, NOT AVAILABLE, or NOT TESTED, with details when not PASS. A passed build does not mean the native session data is available. Remove temporary fixtures after testing and preserve normal user packages.

## Native research
If private native APIs are still missing, run the local ABI inventory task from [native API research](native-api-research.md). A report is evidence for further analysis, not proof of runtime support. Do not publish the APK. Stable promotion and official catalog listing remain blocked until relevant real-device evidence is recorded.

### Additional UI checks (latest candidate)
Pin an active dynamic page, return to Installed and verify the shortcut survives restart. Unpin and verify it disappears. Open the quick panel, test values and declared actions, close it, and verify rotation/back navigation. Disabled or blocked pages and safe mode must not expose active shortcuts or commands. The panel is inside the manager, not Spotify's Now Playing or Home screen.

### Subsequent 1.9.3 / API 10 candidate
The preceding 1.9.2 fixture URLs remain valid, but use the actual published 1.9.3 bundle when testing the newer features. Also test [static theme fixture](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/653ea07223975e9c1337478b87f4a1ea7a6e1b25/examples/theme-palettes/addon.json): preview before activation, enable, explicitly apply only if Theme colors patch is installed, restart, inspect text and controls, reset to Spotify in Theme settings. Applying replaces the personal theme and removes any existing image. It is independent of add-on removal. Test historical downgrade from the catalog fixture's v2 to v1, then restore v2 and its prior settings/storage disabled; verify ordinary updates remain monotonic.

### Combined 1.9.4 / API 11 candidate
Use one compatible published beta for all preceding checks. Install the [native actions fixture](https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/56d233e30e46ec6c6c9ec4ab5fadad1cfe8b4d9b/examples/native-actions/addon.json). Enable native shortcuts and fixture; test Home, track, playlist, and Now Playing shuffle long-press action chooser. Check saved target data and normal shuffle tap; disable the fixture and verify stale launchers cannot execute. Test developer pairing with sdk/pair-server.mjs and manually refresh a draft, then explicitly run synthetic preview; no installed state or player commands should change. Test runtime budget counters and disable-all with disposable test packages. Restore a local backup and confirm safe mode plus disabled entries. See [recovery and security](recovery-and-security.md). Native ABI hooks remain version-specific; real-device evidence is required before stable promotion.

### Paired draft watch
After pairing, start Watch PC draft; modify the selected valid local file and check that the editor refreshes without installing or running anything. Edit locally or leave the preview while a fetch is in flight; verify stale bytes cannot overwrite the draft. Return, explicitly start watching again and confirm that review stops watching. Stop the PC server and verify a failed refresh stops the watcher. Installed add-ons must remain unchanged throughout.

### API 12 / bundle 1.9.5
Install the native-state test fixture from the published candidate source. Open its page and sample while playing, paused, seeking and with shuffle/repeat toggled. Compare reported position-as-of-timestamp and duration with the player, and mark null fields as NOT AVAILABLE rather than treating them as false. Confirm no playback command is executed. Test with the documented universal build and verify patch-time field checks.

### Native queue test
Install the native-queue fixture and explicitly tap Read native queue. Compare the next URI and counts with Spotify's visible queue. Add/reorder tracks using normal Spotify UI and sample again; verify no command is issued by the fixture. Repeat across track changes, duplicate songs, and stale responses; report missing identity/response as unavailable rather than passing a fabricated value.

### Page-action stale response checks
While requesting the native queue, change the current track or playlist, disable the add-on or enable safe mode. An old response must not update add-on storage or dispatch playback. Repeated requests while the worker is busy must not build a backlog. An action acknowledgement indicates worker admission only; a null snapshot or failed script is not a successful native operation.

### API 13 / bundle 1.9.6 native option events
Install the native-option-events development fixture from the candidate commit. Toggle pause/resume, shuffle and repeat on an identified occurrence with at least one second between changes. Compare logged observed flags with Spotify; report missing flags as unavailable. Merely advancing position must not trigger an event. Changing track or context establishes a new baseline. Disable the fixture and confirm no more callbacks; safe mode must prevent execution. Busy or rate-limited events can be dropped, and no playback command should be sent by the fixture.

### Runtime diagnostics
Run several add-on actions, open Developer tools and inspect elapsed and host worker CPU timing. Review and copy the privacy-safe diagnostics report. Verify it contains no source URLs, song names, package names/IDs, scripts, logs or stored settings. Reset counters and confirm the aggregate report resets. Do not treat host CPU timing as isolated JavaScript CPU or memory use.

### API 14 / bundle 1.9.7 native write requests
Install the native-write development fixture from the exact tested candidate commit. Use a disposable local playback queue. Explicitly request shuffle on/off and each repeat flag on/off with at least three seconds between actions; verify the actual Spotify UI (not the action acknowledgement). Append the current track once and verify one new queue entry; remove it using Spotify's normal UI. Check that remote playback, missing/ambiguous session, stale occurrence, disabled add-on, revoked permission or safe mode do not send a request. Test Spotify refusal, timeout/no retry and the unchanged normal playback controls. Record PASS/FAIL/NOT AVAILABLE; the fixture and mock do not guarantee that the target accepts the commands.

### API 15 / bundle 1.9.8 queue edit requests
Use a disposable local queue and the native-queue-edit development fixture from the exact candidate commit. Inspect the first upcoming URI/revision, request a move, and verify the new actual order, current song and previous entries. Inspect again and remove the reviewed first item; verify exactly that item was removed. Repeat with a stale revision after editing in Spotify's normal UI, a track/context change, duplicate occurrences, missing or oversized queue, revoked permission and remote playback. All unsupported/stale requests must refuse without retry. Test that ordinary Spotify queue operations remain unchanged. Record actual outcomes; a mock or request acknowledgement does not establish success.

### Marketplace recent history and feedback
Using an available test catalog, open several package detail pages, return to browsing, and test Recently viewed and Recently viewed first. Confirm order survives restart, distinct source conflicts are separate, and clear history does not clear favorites or installed packages. For a first-party package, verify the feedback shortcut opens a browser only after confirmation, contains the correct package ID/version, and does not submit a public issue automatically.

### Draft comparison
In Android sandbox preview, compare a trusted local draft with an installed same-ID package. Confirm added and removed permissions, changed script/version sections, exact draft hash and installed source. Comparison stops watching and does not modify the installed revision, storage or enablement. A different ID must show no installed match.

### Queue Manager candidate
On a disposable local queue, set upcoming source and destination slots, review, verify the shown URI/revision, then request one move or removal. Verify the actual result in Spotify. Confirm changing the selected slots or playback invalidates the review, repeating an action without review does nothing, and a stale queue revision is refused. Record the actual candidate package hash and device results before listing.

### API 16 / bundle 1.9.9 playlist append
Use a disposable owned playlist with a local playing track. Install the playlist-append fixture from the exact tested commit, enter a different valid track URI, review both URIs, then request one append. Confirm actual playlist count and placement and restore the disposable list through Spotify's normal UI. Verify refusal for other people's playlists, Liked Songs, missing capabilities, changed playback context, revoked permission, safe mode and a repeated action without review. If the metadata fields are not populated by this build, report NOT AVAILABLE; do not weaken permission checks to force a result. Record whether the `after=end` positioning and optional save-source omission are accepted.

### API 17 / bundle 1.9.10 HTTPS resources
Install the reviewed network-resource fixture. Confirm exact URL is shown in installation and before each fetch. Cancel once; verify no result or request. Confirm and inspect the bounded response or explicit unavailable status. Test rate limit, offline/timeout, disabling/revoking/safe mode, changing track while fetching, and preview (synthetic only). Verify local/private address and redirects remain refused. Check actual TLS handshake/hostname enforcement using a controlled test endpoint; no credentials or track data may appear in request headers or path. Record real behavior before enabling production network add-ons.

### Live synthetic developer preview
Pair and refresh a trusted local package, choose a synthetic event, approve live preview, and edit only its script on the PC. Verify changed output appears once per changed source, no actual playback command/storage/notification/network effect, and no installed package modification. Change a permission or version; live preview must stop for review. Leave the page, lose window focus, enable safe mode or expire pairing; no further evaluations should be admitted and stale output should not appear. Test busy worker and retry. Do not equate this with installed-package hot reload.

### Album-context action preview
Install the album-action fixture, enable native shortcuts and check menus on an album page and album playback context. If Add-on actions appears, select the album action and verify the exact selected album URI in its page, even if another track is playing. Confirm ordinary playlist actions do not appear for album targets, Shuffle+ behavior remains unchanged, and disabled/safe-mode packages do not execute. If the album page does not use the shared provider, report NOT AVAILABLE rather than claiming a verified album hook.

### Home pinned dashboard
Pin a page containing a value and progress row, enable native shortcuts, and open the Add-ons pill from Home. Confirm the dashboard appears even without a declared home action and shows current local values with correct progress. No page actions or settings edits are available there. Disable the package, unpin it, change its revision or enter safe mode; visible dashboard must close and stale shortcuts must not expose data. Verify layout on phone and tablet, scrolling, back dismissal and no continued refresh after closing.

### API 18 / bundle 1.9.11 native ranges
Install the native-page fixture. Play a disposable long ordinary playlist and request offsets 0, 32, 512 and later valid offsets; compare the filtered playable rows and reported totals with Spotify. Include duplicates, unsupported rows, final and out-of-range pages. Repeat for Liked Songs and saved playlist/album/artist library ranges. Verify no stale result after changing the offset, context, permission or package; verify rate limit, loading, timeout and permission refusal. A null nextOffset means not established, not necessarily end-of-list. Record actual service range semantics before claiming full pagination. No native mutation or arbitrary URI query is available through this method.

### API 19 / bundle 1.9.12 reviewed playlist editing
Use the current kit's playlist-edit fixture and a disposable owned playlist containing repeated identical track URIs. Choose an offset, review the row, then request removal or move-to-end; cancel the native confirmation first and confirm that nothing changes. Repeat and confirm. Verify exactly the selected occurrence changed, not all duplicate tracks. Review, edit the list through Spotify before confirming, and verify stale content or row identity refuses. Test changing playback, setting/revision, revoking permission, safe mode, missing row ID/signature, other people's lists and remote playback. Verify no automatic retries and that native confirmation expires. Do not interpret a request acknowledgement as success. Record if signature or permission metadata is unavailable; do not weaken checks to force a result. No atomic server revision guarantee, arbitrary moves or bulk removal.

### API 20 / bundle 1.9.13 move before another occurrence
Use the kit's playlist-reorder fixture on a disposable owned playlist, choose source and destination offsets first, review both (allow the native read cooldown between them), request move, cancel the first dialog and check no change. Repeat and confirm; verify the source occurrence appears immediately before the destination occurrence. Test earlier/later and widely separated rows, repeated identical track URIs, same-row rejection, stale review after changing either setting, intervening playlist edit, canceled/expired confirmation and loss of ownership/permission. Native results remain requests; record actual order and unavailable cases. Verify the API 19 remove and move-to-end behavior remains unchanged. No atomic revision guarantee.

### API 21 / bundle 1.9.14 playlist creation
Use the exact kit's playlist-create fixture with a local playing track and a unique disposable name. Review the name, request creation and cancel the first native confirmation; check that no playlist appears. Repeat and confirm; verify exactly one empty playlist appears in Your Library and the actual visibility follows Spotify defaults. Verify name with Unicode, invalid/blank names, stale playback/settings/revision, safe mode, revoked permission, canceled/expired dialog and cooldown. Check that a timeout does not retry or imply success. Delete disposable playlist afterward through Spotify's normal UI. Record actual result and any unavailable behavior, not just request admission.

### Installed developer session
Install/enable a read-only fixture such as dynamic-page with an exact matching local package. Record installed storage and revision. Pair and explicitly start an installed developer session, change only the script on PC and trigger a real page action or track event. Verify temporary labeled page values change while the saved source/data remain unchanged; change script during an evaluation and ensure stale output is not applied. Stop and check original values return. Verify changed manifest/permission/revision, safe mode, pairing expiry, background, connection failure and process restart stop the session; write-capable or dependency-bearing packages must not be eligible. No native commands, network or notifications from draft, and no automatic installed update. Verify foreground transitions and dashboard/quick-panel labels on device.

### API 22 native synchronized lyrics
Install the native-lyrics fixture. Open Spotify’s own lyrics for a local ordinary track with uncapped line-synced lyrics; return promptly and inspect current line/timing. Compare to the actual Spotify display, including seek and pause. Test missing, capped/preview, unsynced, unsupported model, remote playback, track/occurrence change, expiry and safe mode. Ensure no stale result or preview lines, no extra retrieval, and no write/network scopes. Record unavailable cases honestly; a passing synthetic fixture is not proof of actual lyrics access.

### Optional Home tile and dedicated player control
Enable native shortcuts and pin a page. Turn on Home dashboard tile, rebuild Home and check that the generic tile appears only if the shortcuts grid has room, opens the dashboard and never navigates to a stale loader URI. Verify full grid, only-pins, disabled switch and safe mode; existing shortcut objects and order remain unchanged. Enable dedicated player button, inspect Now Playing on phone/tablet/rotation, verify no overlap or changed stock taps, accessibility label and correct action chooser. Unsupported row layouts must omit the dedicated control; existing shuffle long-press remains available. Test repeated attach/detach, safe mode and runtime toggles. Do not record PASS for placement if only the fallback is available.


## Disposable lifecycle audit fixture

Use the exact kit-pinned Lifecycle Audit package, never an existing real add-on, to check restart, manual update and rollback. After explicit review install it disabled, verify its action cannot run before activation, then enable it. Set and save a non-private marker, restart Spotify without clearing data, and verify both the stored marker and setting. Evaluate a separately reviewed later fixture version on the same package path, verify the review fingerprint and permission changes, and check the marker after explicit re-enable. Verify rollback and affected permissions on that fixture only. Restore any temporary Safe Mode changes; test a registry restore only in an isolated install. Record what actually ran under the exact artifact, including any unavailable step.
