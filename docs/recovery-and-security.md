# Recovery and security

## Recovering an installation
In Add-on Manager, enable Safe mode to pause all add-ons. Use Disable all add-ons to persistently disable every readable installed entry and invalidate prior approvals. Leave safe mode only when ready to test; enable packages individually. Neither option removes package data. Remove a problematic package or use its reviewed rollback. A local backup is app-private, not protection against uninstall or cleared app data; restore replaces the registry, leaves all restored packages disabled and enters safe mode. Export setup separately for reinstalling reviewed sources; it is not a complete storage backup. If Spotify cannot open, use a known-good compatible Morphe build with the same APK signing identity when possible. Do not clear app data unless prepared to lose it.

## Trust boundaries
- A catalog is discovery metadata, not proof of safety. Hashes detect mismatched package bytes, not malicious publishers. Review pinned source, permissions and changes before installing. No publisher keys or automatic updates.
- The JavaScript evaluator is isolated and bounded; only declared permission-gated host operations are exposed. Arbitrary add-on network access and account tokens are not exposed. Safe mode, dependency checks and revisions gate work; already performed effects cannot be undone.
- Native shortcuts are opt-in launchers for declared actions, not arbitrary injected UI. Rebuilt Spotify menus reflect current state; stale launchers must not dispatch disabled actions.
- Developer pairing is explicit, ephemeral, certificate-pinned local HTTPS for draft preview only. Never share the pairing token; do not treat an untrusted PC as a safe developer source. Preview cannot install or execute production player commands.
- Input parsers reject ambiguous JSON, excessive depth and oversized payloads. Backups are local registry snapshots; malformed restore is rejected before committing. A compromised device, rooted process, compromised trusted build or publisher, and platform sandbox vulnerabilities remain outside these guarantees.

## Validation
CI exercises parser rejection, scope enforcement, stale approvals, recovery, dependency constraints and developer preview boundaries. A passing build is not a security audit or proof of real-device behavior. Report suspected vulnerabilities privately to the maintainer with minimal reproduction, without credentials, private listening data or APK redistribution.

### Privacy-safe runtime diagnostic report
Developer tools can show and explicitly copy an aggregate diagnostic report: loader API, Android SDK, safe mode, sandbox availability, installed count, elapsed timing, host worker CPU timing, busy drops and execution quotas. It omits add-on IDs/names, source URLs, scripts, song metadata, storage, settings and logs. Nothing is uploaded. Host CPU is the dispatch worker's CPU only, not CPU used by the remote WebView isolate; per-add-on memory remains unavailable. Counters are process-local and bounded. Review the report before sharing it.
