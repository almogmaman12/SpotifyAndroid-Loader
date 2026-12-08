# Device coverage and release handoff

This is a coverage map, not a validation report and not a compatibility promise. The [engineering tracker](ROADMAP-EVIDENCE.md) records the individual observations. Use the published beta's own [validation kit and promotion process](../docs/releases.md) for a release decision.

| Target | Build and profile | Evidence | Remaining checks |
| --- | --- | --- | --- |
| MSI App Player, existing Spotify profile | Android 13 / SDK 33; WebView 116.0.5845.173; Spotify 9.2.4.2644; engineering bundle 1.9.16 / API 22 | In-place upgrade, manager, native playback, reviewed queue and disposable playlist changes, paged library, manual add-on lifecycle and selected native entry points on the revisions named in the tracker. Most recent native artifact source: `32f8973`, MPP SHA-256 `ca4854272ee9f9760c859bbdb0351182a47d569d7a2e62d5d2fb23850c516954`; distinct catalog action labels and saved-catalog navigation were verified on those exact bytes. | Synced native lyrics unavailable. Offline inside Spotify not verified. No destructive restore on this profile. |
| MSI App Player, isolated development QA packages | Same Android/WebView; distinct app IDs and fresh synthetic data, no Spotify account or native hooks | Recovery/cancel and offline cache with Android Internet permission absent. These are separate shared-code tests, not independent device coverage. | Spotify-specific offline and recovery checks need an expendable Spotify profile. |
| Official Android Emulator, isolated development QA | Android 15 / SDK 35; WebView 124.0.6367.219; standalone shared-code QA from 8fa2913 | Clean manager, catalog labeling, installed search, synthetic v2 restore and cancellation, restored fixture disabled and Safe Mode enabled. Separate from MSI by Android boot, SDK and WebView. | Standalone only; not native Spotify, TalkBack, or a release validation report. |
| Independent Android phone | No exact environment or artifact tested | Not tested | Clean install and in-place migration on test data; normal playback and native API checklist, genuinely disconnected catalog, main layout and TalkBack. |
| Independent Android tablet | No exact environment or artifact tested | Not tested | Repeat relevant native checks; validate tablet layout, orientation, large text and focus navigation. |
| Published beta 1.9.15 | Separate from the locally built engineering bundle | Historical observations only; no completed version-bound report | Do not use 1.9.16 observations to promote 1.9.15. A promotion candidate needs exact immutable artifact retesting and all required passes. |

Two ADB entries for the same Android boot are one environment. Rotation, changed font scale and separate app IDs are additional tests, not another Android/WebView combination. Use the exact intended emulator/device target and collect metadata with `scripts/device-check.py --metadata-only`; do not commit raw serials or device identifiers.

## Next device pass

1. Use a separate Android device or expendable emulator/profile, not the existing Spotify profile. Record Android version, SDK, WebView, Spotify version, and the exact patch identity before attaching any results.
2. While online, seed a commit-pinned project test catalog. Disconnect that test target and verify Android no longer has an active default network. In patched Spotify, confirm a fresh catalog request errors, the saved details open and install/update review stays blocked. Reconnect to the original state. If loss of network cannot be verified, report the attempt as not verified, even if the cache opens.
3. Test restore/rollback only with synthetic add-on data on the expendable profile. Preserve the existing profile and local backup. Use disposable playlists only for writes.
4. Compare a legitimately available, uncapped line-synced lyrics view with the explicit add-on observation on the same track. If the renderer isn't observed, or timing/eligibility isn't known, record the failure or lack of evidence and leave lyrics unavailable. Never include lyric text or private track or playlist identifiers in the report.
5. Take the completed matrix back to the exact beta evidence kit. Record the original failure and the verified correction separately; never carry forward a PASS from different artifact bytes or a different environment.
