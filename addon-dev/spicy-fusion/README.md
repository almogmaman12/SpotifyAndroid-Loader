# Spicy Fusion — development candidate

Spicy Lyrics-inspired extension based on Almog's SpotifyTablet and SpotTV engines, targeting the small and fullscreen lyrics slots in SpotifyAndroid Loader. This folder is deliberately outside the marketplace candidate inventory while Dot works on the host. Do not publish or list it as a finished extension.

## First port

- Enhanced LRC parser: actual line and explicit word/syllable boundaries, offset handling, blank stamps, unknown tails. Unlike the original converter, missing terminal timestamps are not guessed. No synthesized words are presented as real timing.
- Bounded sequence matcher and conservative timing donor relay: exact ordered line matches, recording identity required, duplicate timing ambiguity rejected, wording retained. This is a subset, not the complete upstream blender (near matching, recut, spare donor and restream are not ported).
- Display timeline and interludes, binary search for current line, SpotTV smooth word fill, held-note glow and rise, grapheme-safe text and reduced motion. Estimated playback position is bounded to a fresh identity-matched monotonic sample; stale and mismatched samples return null.

Run `node --test addon-dev/spicy-fusion/engine.test.mjs`. The engine has no I/O; only pass authorized lyrics documents to it. The original Compose renderer, remote providers, translation/romanization, cache, TTML adapter and full kinetic staging are not ported yet. No provider requests or credentials are included.

## Host integration

`addon.json` is an API 23 engineering probe using the existing synchronized slot adapter, not a package that executes engine.mjs or replaces the full renderer. The current SDK accepts recipes and timing-only current-line snapshots; it cannot bind a custom lyrics document to a custom frame renderer. The probe does not display lyrics text or persist lyric content, and leaves stock UI when the native adapter is unavailable. It is not an install recommendation. The portable engine and preview are separate from the probe until the loader exposes a supported integration contract.

## Visual direction

Compact inline: three nearby lines, active line emphasis, gradient from album palette, direct native expansion. Fullscreen: large left/right-aligned lead/duet lyrics, smooth follow, background vocals, instrumental interludes, held-word motion, translation/romanization beneath, manual scroll and return-to-live, native tap-to-seek when authorized. Accessibility: scalable text, RTL/graphemes, reduced motion and contrast, no overlapping native controls. Only the actual authorized document determines timing. Keep the renderer original on missing/unsupported input, conflict or failure.

## Required host contract (proposal, not an existing API)

1. Authorized transient document feed with recording and occurrence identity; source attribution; typed lines, roles, timestamps with precision, words, translation and romanization when available. No entitlement bypass. Never persist Spotify lyric content unless expressly allowed.
2. Monotonic playback position + pause/seek/discontinuity signal; host-owned refresh while attached; immediate cleanup on track, revision, permission, lifecycle or Safe Mode changes.
3. Bounded custom rendering model or host-owned renderer adapter with state, word-level fills, virtualized scroll and reduced motion. Native fullscreen navigation and confirmed seek stay host-owned. No arbitrary native access.
4. Explicit separately reviewed provider capability for track-scoped metadata requests with per-source permissions, limits, consent and attribution. Existing network.get is static JSON and cannot implement this pipeline. Do not import auth or API secrets or sidestep the host restrictions.
5. Test two actual Spotify slots on MSI, switch tracks, seek, pause, rotate, scroll, disable, conflict and force renderer failure; test phone/tablet and actual live source timing. Stable/public catalog inclusion only after evidence on exact artifact.

## Local visual playground

From the repository root, run `python -m http.server 8000 --bind 127.0.0.1`, then open `http://127.0.0.1:8000/addon-dev/spicy-fusion/preview.html`. It uses the ported engine, original synthetic text, an explicit preview-only playback clock, and optionally a user-selected local LRC. No network service is contacted by the playground. It supports compact/fullscreen layout, word motion, line highlighting, seek, pause, offset, themes, reduced motion and manual-scroll follow. This is not a Spotify screenshot or live integration pass. The SDK test glob now runs the port regression tests and validates the engineering probe against the current manifest validator.
