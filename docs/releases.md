# Fork preview releases

The **Check** workflow builds the tested .mpp artifact on each main push. The separate **Publish loader preview** workflow is manually dispatched on main and repeats the tests before publishing a GitHub prerelease. It refuses to overwrite existing releases and checks that main has not moved. Only then does it write loader-bundle.json. If publishing succeeds but the manifest commit fails, inspect the release and repair the manifest; do not overwrite the artifact. Increase the Gradle version for each new preview release.

Once loader-bundle.json exists, add this URL in Morphe Manager > Sources > Add > Remote:

```
https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/refs/heads/main/loader-bundle.json
```

Both loader-bundle.json and the standard patches-bundle.json point to this fork's published release. You may also add the GitHub repository URL in Morphe. This fork releases only .mpp patch bundles, not Spotify APKs. The preview source has no detached signature yet; use the trusted repository. Repatch and install with the same key as before to preserve app data. Add-on updates do not require this repatch.

## Separate release channels
The existing Morphe `loader-bundle.json` and `patches-bundle.json` URLs remain beta/preview aliases, preserving current installations. The Publish loader preview workflow offers `beta` (default) or `developer`. Beta also writes `beta-bundle.json`; developer writes `developer-bundle.json` only and never moves the beta or stable sources. Each channel must be explicitly selected in Morphe. No stable manifest exists until a maintainer runs **Promote tested beta to stable**, selects the exact current published beta version, records real-device validation evidence and confirms the release gate. Promotion references the same already-built beta asset, records its SHA-256, refuses non-increasing stable versions, and writes only `stable-bundle.json` and `stable-validation.json`. The workflow cannot independently confirm the truth of the maintainer's device report. No first stable release has been published. Add-on updates remain manual and separate from Morphe patch-bundle updates.

## Next combined validation
Use the [1.9.2 device validation plan](device-validation-1.9.2.md) for the accumulated API 6–20 changes, including the subsequent candidate sections. This is a checklist, not evidence of successful device tests.

## Candidate inventory
Run `node sdk/release-readiness.mjs` to inspect the source candidate version, current published channel manifests, exact production-candidate hashes, declared permissions and device-record status. Check and preview publication attach this JSON as a separate `release-readiness` artifact after the build safeguards. It never publishes a release, certifies a device test, or modifies the catalog. The patch artifact and actual CI result are still separate evidence.

## Release recovery checklist
Before the final beta, record the exact Check run, source commit, patch SHA-256 and candidate inventory. Verify all release aliases before publication. After publication, verify the release tag and uploaded asset match the built source; if the manifest push fails, recover it only against the already published immutable release, never rebuild under the same version. Do not treat a developer-channel preview as beta or stable. The published 1.8.0 baseline remains the currently available Morphe preview until a successful explicit beta publication. For stable promotion, retain actual device results and the same tested beta artifact. Never publish stock Spotify APKs.

## Combined device validation kit
Check and preview publication build a separate `validation-kit` artifact containing the exact candidate source commit, patch bundle fingerprint, current immutable raw package URLs, fixture/candidate package bytes and hashes, combined historical/current checklist, and a structured results template with every item NOT TESTED. The script verifies source changes against HEAD for the fixture paths. No stock Spotify APK, signing key, account data or device results are included. The kit itself does not publish a beta or establish device validation; use the kit from the actual release workflow after the matching release is published. A distinct Check build's patch digest is not assumed to match a rebuilt release artifact.

## Stable release evidence gate
New preview releases publish the exact build's validation-manifest.json and all-pending validation-results-template.json next to the .mpp. The workflow downloads all three assets back and compares their bytes before updating the channel manifests. After actual device testing, fill the release's template with real observations (including Android SDK, WebView and Spotify version), and commit the reviewed, privacy-redacted report as `validation/<version>.json` on main. Do not include usernames, device IDs, private playlist names, tokens or logs. The stable workflow checks the tag commit, released patch size/hash, manifest, source fixture hashes and full report coverage. Every core check, catalog check and required platform fixture must PASS with an observation. An optional fixture or unlisted candidate may be NOT TESTED or NOT AVAILABLE with a reason; any FAIL blocks promotion, and listed candidates must PASS. This strict gate verifies consistency and completeness of the maintainer's report, not the truth of device behavior. Older beta releases without the published validation manifest cannot use the new gate; publish and test a fresh beta first. No signing keys or automatic add-on update behavior are introduced.

## Testing marketplace catalog
The separately committed `catalog-testing.json` is explicitly unvalidated and only lists candidate packages for maintainer testing. It is not the official catalog. CI checks its exact hashes and requires deterministic regeneration (`node sdk/testing-catalog.mjs --write`) when candidate bytes change. The combined kit and preview release notes link to its exact commit. Import manually as a custom catalog source, review each candidate and enable it explicitly. Production publication still requires the real per-package submission report; a testing listing does not satisfy that gate.
