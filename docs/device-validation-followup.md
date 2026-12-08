# 1.9.15 device follow-up

This is the original failure report for 1.9.15. Later exact-build Windows emulator results, including fixed native queue and disposable playlist workflows, are tracked separately in [roadmap evidence](../validation/ROADMAP-EVIDENCE.md) and the [device coverage matrix](../validation/DEVICE-MATRIX.md). Native synced lyrics and a completed release report remain open.


During combined validation, screenshots showed Playback Inspector with track and duration but missing position/shuffle/repeat, and its native queue page had no counts or revision. Queue Manager could not review an entry. This is direct evidence of unavailability at that moment, despite earlier reported successful native snapshots. Do not infer a queue cap, missing revision or protocol mismatch without further evidence. Native shuffle/repeat commands were subsequently reported working; writes and reads are separate.

The next build exposes fixed, process-local status categories under Developer tools → Native playback fields / Last native queue read. No identifiers, playback values or raw response bytes are included. No queue edit restrictions are loosened; no missing field is fabricated. Retest after the combined feature checks, then use the diagnostic categories to choose the next fix. This is diagnostic instrumentation, not a verified retrieval repair.

## Playlist device results
All 14 checklist items in the user's playlist test were reported FAIL, including range reads, append review and request, row review, confirmation, edit, reorder, and create. This does not prove every native command reached the service; the UI navigation bug and upstream review failures may prevent later actions. Stable release remains blocked. The next candidate consolidates control pages and logs fixed native list admission/response categories in the privacy-safe report. The supplied APKM was reopened locally (SHA-256 34fa60ba40e5a2f96550c0eb7f08fb3fdd6c1a1cb6fb975b87e311e85e019095; base SHA-256 334a93e6ca8c6e0a2acf38526bd7a3dffeceaaffaa42ac50078913cd1c80545e). Direct DEX class/static-field inspection confirmed player state fields 11–17, queue 1–4, SetQueue 1–4, playlist response items 1, playlist 2, unranged length 4, loading 6, signature 29, item URI 18 and row ID 7, decoration allows 35 and owned-by-self 19, rootlist modification wrapper 1/2. These checks are static only. No Android emulator, ADB or KVM device was available in the assistant runtime, so neither native calls nor Spotify login were executed locally. No APK has been uploaded to GitHub.

## Lyrics Studio native UI retest (MSI Android 13)

The project build for `c1e529a` passed CI and was patched and installed in place on Spotify 9.2.4.2644. Both original lyrics surfaces and Back worked before enabling the test. In the signed-in Now Playing screen, the Lyrics Studio sample replaced the small card (the stock card was absent and 21,252 samples matched the custom teal). Its own original-view button restored the stock card in the same process. Fullscreen was not verified: the frame hook logged a composition, but the foreground Tome activity still showed its stock content and zero of the expected purple samples.

The next candidate targets the verified fullscreen content region and retains Spotify's surrounding controls. Its behavior, insertion, multi-add-on conflict transitions, and renderer failure recovery still need live verification. Synchronized timing is independent and remains unverified.

### Visible fullscreen content follow-up

The exact successful [Check build](https://github.com/almogmaman12/SpotifyAndroid-Loader/actions/runs/48042580627) for `b7e1702` passed on the existing signed-in MSI Android 13 installation. The test first opened both original surfaces and used Back. With only Lyrics Studio v1 enabled, the actual Now Playing card changed to its green layout (21,252 matching samples, original card absent) and Spotify's live Tome fullscreen changed to its purple layout (356,337 matching samples, native Close still present). The original-view buttons restored each slot without another patch or process restart. The exact restore observations were in the same Spotify process. The APK was installed in place with the same signer; Android's original install timestamp was unchanged. No Spotify APK or lyrics were published or copied into the project.

The signed-in live test verifies native replacements, not synchronized timing, cross-device compatibility, insertion, or forced renderer-failure recovery.

In the same test process, enabling Lyrics Frame v2 while Lyrics Studio v1 was active caused both overlapping slots to use stock, without either style border or custom layout. Turning Frame off let Studio's small replacement return. Turning Studio off restored the original card and fullscreen again; both examples were left disabled. No restart or repatch was needed for these switches.

### Lyrics Controls Lab and renderer recovery

On the exact signed-in MSI Android 13 app built from `2400ad6`, Lyrics Controls Lab inserted one visible listening-tip panel inside Now Playing alongside one working stock Lyrics card. Tapping its button changed the local text. The stock card then opened the actual Tome fullscreen replacement; a physical 750 ms hold changed that control's text. Three fullscreen reopen cycles restored the initial state and each showed one panel. Disabling the example returned both originals in the same process.

The separate fault-only artifact from Check 48050171830 forced one Android view creation failure on Lyrics Studio's small card. The catch-path log and the visible stock card proved recovery without a tap or process restart. The independent custom fullscreen remained visible in that same process. The Studio test was disabled, the normal same-signer artifact was reinstalled in place, and both stock paths and Back were rechecked. The original install timestamp remained unchanged. This demonstrates recovery from a scoped renderer exception, not arbitrary process or Compose corruption.

The direct fullscreen route, nested Lyrics Atelier visuals, exact motion characteristics, track transitions, larger fonts and longer frame-time/memory testing are separate gates. No stable release was published.
