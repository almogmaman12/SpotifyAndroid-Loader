# Marketplace submission and review

Production entries belong in `addons/<id>/addon.json`. Development examples are not eligible. Submit source, human-readable explanation, license, changelog, compatibility, and real screenshots if available. Keep the script small, readable, and limited to necessary permissions. Do not submit credentials, account tokens, telemetry, copyrighted lyric collections, or downloaded Spotify APKs.

Before listing:
1. Run the SDK validator, review all source and dependencies, and verify the exact version and SHA-256.
2. Test the exact package on the supported loader and Spotify build. Record Android SDK and the loader bundle version.
3. Create `addons/<id>/validation.json` with schema 1, id, version, sha256, loaderVersion, spotifyVersion, androidSdk, reviewedBy, evidence (a real test report or issue reference), license, checks, and permissionJustifications. Each of the eight checks below must be explicitly reported PASS by the maintainer. Never fabricate a report; pending items keep the package unlisted.
4. Use the catalog generation CLI, then run `node sdk/check-catalog.mjs` and `node sdk/submission-check.mjs`. Review the change before committing. New package bytes require a new validation record; CI checks the binding, not the truth of human attestations.

| Check key | Required evidence |
| --- | --- |
| install | Download, review and disabled installation |
| permissionReview | All requested scopes justified and displayed |
| enable | Explicit enable and successful execution |
| declaredFeatures | Each advertised feature observed on device |
| safeMode | Execution stops in safe mode |
| restart | State and settings persist as expected |
| manualUpdates | No automatic install/check; reviewed update or no-update behavior |
| normalSpotify | Unrelated playback and navigation remain normal |

The permissionJustifications object must contain exactly the package's declared scopes, each with a meaningful explanation. Use real evidence for the license and maintainer review. The gate does not certify safety, prove device testing or replace human review. No signing keys, paid hosting, or automatic installation are needed.

## Feedback
Open a GitHub issue using the Add-on feedback template. Include package ID, version and experience on a real device; remove account information and private logs. Reports are public and subject to moderation. No aggregate rating or download count is displayed without genuine data.

Marketplace details include a first-party feedback shortcut that opens the public GitHub issue form only after confirmation. The package ID/version are passed to the browser; the user writes and submits their own report. Recent browsing history is device-local and stores up to 40 hashed repository/path/package identities. It can be cleared independently of favorites. No popularity or aggregate rating is inferred from these local views.

## Prepare a candidate for device testing
Run `node sdk/prepare-validation.mjs addons/<id>/addon.json` to create a non-overwriting draft bound to the exact manifest bytes. It starts with all eight checks PENDING, blank evidence and permission explanations, and no claimed device version. Complete it only after real testing. The catalog updater now validates the completed record before modifying the local catalog, rather than relying exclusively on CI. It still never commits or publishes. Strict JSON parsing rejects ambiguous duplicate keys in records and catalogs.
