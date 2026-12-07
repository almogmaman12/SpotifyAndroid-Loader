# Marketplace release candidates

These are intended as useful end-user add-ons, not regression fixtures. They are **unlisted candidates**, not yet production marketplace listings. Their JavaScript logic has mock tests; Android device checks are still required before official catalog publication. Install only the exact reviewed commit from GitHub if you want to test.

- **Track Bookmark**: manually save the current playable track, artist, URI and an optional local note. One bookmark, no account/network access, no playback changes. The user can select the URI text to copy it. Clearing deletes the bookmark from current storage; use the loader's clear-local-data control for rollback storage too.
- **Playlist Progress**: last observed playable playlist position and percentage. Unknown, incomplete or ambiguous positions display unavailable, never a fabricated queue index. Track changes/context changes update the local snapshot; this is not elapsed playback progress.

- **Playback Inspector** (API 12): manual native playback and queue snapshots, position/duration, captured progress, shuffle/repeat, upcoming URI entries and exact queue revision. Unavailable values stay unknown; track/context changes clear saved snapshots. No playback commands or network permission. Queue data may change between samples; no live queue editor or lyrics access.

After on-device tests, use the catalog publication toolkit to list validated packages. No automatic installation or updates.

For each candidate, run `node sdk/prepare-validation.mjs addons/<id>/addon.json` when preparing device tests. Drafts intentionally contain PENDING checks; publication is blocked until real evidence is supplied.
