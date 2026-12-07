# Lifecycle Audit Fixture

Disposable add-on for manager lifecycle validation, not a marketplace package. It stores only one invented local marker after a reviewed, explicit page action. It does not consume track data, log anything, access the network, or issue playback or account commands. The loader requires the `player.read` permission for all add-ons. This fixture registers no automatic listeners.

## Device checklist

1. Review the immutable v1 package, install it disabled, and explicitly enable it. Keep an ordinary track playing locally for the loader to admit page actions. Open **Installed → Lifecycle Audit Fixture → Open controls**.
2. Set **Test marker** to a throwaway token such as `fixture-before`, tap **Save marker** and observe **Saved marker**. Enter another token without saving; settings and saved storage must remain distinct. Restart without clearing app data and check both values. Invalid input must leave the saved marker unchanged; **Clear marker** must remove only that saved marker.
3. Revoke a required permission and confirm the fixture disables and no action can change its storage. Restore permission and explicitly enable. Check the fixture in safe mode without changing another add-on.
4. For later manual update and rollback tests, keep the same repository, path, ID, setting/storage keys and permissions. Change the visible fixture-version label, increment the package version to 2, and repack with `node sdk/pack.mjs examples/lifecycle-audit`. Test v1 and v2 from their respective immutable commits. Explicitly review the update and verify it installs disabled, then enable and compare settings/marker. Review rollback and check retained v1 state. Do not reuse this file as evidence across versions.

No device outcome is asserted by this fixture or its SDK validation. Do not use real names, track details, credentials or existing user packages for this test.
