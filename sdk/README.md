# Experimental JavaScript SDK

Use index.d.ts in a TypeScript project. A package embeds the compiled JavaScript as the script field of addon.json, with runtime javascript-v1, API 1, and permissions player.read and notifications.show. See ../examples/javascript-notifier.

The runtime invokes the script in a new Android JavaScript isolate on each eligible track-change event. Register callbacks during synchronous evaluation. No persistent global state, timers, DOM, Node.js, network, async handlers, storage or playback control is supported. The only supported player field is uri. The last toast requested by each script is its output; only the first nonempty output across JavaScript add-ons is displayed per event. Events can be dropped while the worker is busy. Maximum script length 16,000 UTF-16 units, package 32 KiB, toast 120 characters. Sandbox support, heap limits and termination support are mandatory. Evaluation timeout one second; connection timeout five seconds. Exceptions disable the failing current package and show a status in Add-on Manager. Re-enable explicitly to retry.

To package your script, save it as index.js and run node sdk/pack.mjs examples/javascript-notifier (or another folder with addon.json and index.js). Commit and use a commit-pinned raw URL to addon.json.
