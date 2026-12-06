# Experimental JavaScript SDK

Use index.d.ts in a TypeScript project. A package embeds the compiled JavaScript as the script field of addon.json, with runtime javascript-v1, API 1, and permissions player.read and notifications.show. See ../examples/javascript-notifier.

For API 1, the runtime invokes the script in a new Android JavaScript isolate on each eligible track-change event. Register callbacks during synchronous evaluation. No persistent global state, timers, DOM, Node.js, network, async handlers, storage or playback control is supported. The only supported player field is uri. The last toast requested by each script is its output; only the first nonempty output across JavaScript add-ons is displayed per event. Events can be dropped while the worker is busy. Maximum script length 16,000 UTF-16 units, package 32 KiB, toast 120 characters. Sandbox support, heap limits and termination support are mandatory. Evaluation timeout one second; connection timeout five seconds. Exceptions disable the failing current package (restoring the prior version if available) and show a status in Add-on Manager. Re-enable explicitly to retry.

To package your script, save it as index.js and run node sdk/pack.mjs examples/javascript-notifier (or another folder with addon.json and index.js). Commit and use a commit-pinned raw URL to addon.json.

## API 2 (Loader 0.3)
Use javascript-v2 and api:2. Declare player.read and optionally notifications.show, storage.local and logs.write. Each event has uri, name, artist, album and artistUris (metadata may be absent; empty strings). Storage supports string keys and values only (32 keys, 48-character keys, 512-character values, 8 KiB total). Logs.info stores the latest message, not a history. Changes commit only after a successful event; updates retain storage when both versions have storage permission, rollback restores its snapshot. A failing update rolls back disabled. Clear data also clears the rollback copy. Events are best-effort (rate limited and dropped when busy); this is not an accurate listening-history API yet. No player write, network, timers or arbitrary UI APIs.

## Catalogs
Use the root catalog.json as a template. schema is 1; name is a display name, addons is an array of up to 40 entries with id, name, version, description, path (repository-relative JSON), sha256 (lowercase hex of exact UTF-8 package file). Run node sdk/check-catalog.mjs before publishing. The catalog and packages must share the same Git commit. Hash checks detect inconsistent content, not malicious publishers.
