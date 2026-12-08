# UI slots (experimental API 23)

A third-party package declares a recipe; the loader owns the native view, compatibility checks, data lookup, and cleanup. There is no JavaScript view access, arbitrary selector, injected native code, background UI callback, or network permission implicit in this API.

```json
{
  "slot": "nowPlaying.lyrics",
  "title": "Animated Lyrics",
  "appearance": "focus",
  "transitionMs": 180
}
```

Declare the recipe in `uiSlots`, with `api: 23`, `runtime: "javascript-v23"`, `ui.pages` and `ui.slots`. Declare either `nowPlaying.lyrics.inline` (the small Now Playing card), `nowPlaying.lyrics.fullscreen` (the expanded screen), or both. The original `nowPlaying.lyrics` spelling is a fullscreen alias; it cannot coexist with the explicit fullscreen entry. Each surface must have an independently verified view anchor. Without a mode, a slot uses the synchronized adapter, which requires `lyrics.read` and `timeline.read`. Add `"mode": "style"` to customize the stock panel without requesting or reading lyrics or timing. The [Lyrics Frame](../examples/lyrics-frame/addon.json) example draws a reversible accent around the stock content; only the ornament may animate, never the lines in sync. The only appearances are `subtle` and `focus`. The transition is an integer from 0 to 300 ms; 0 disables it, and Android's animation setting is respected. A title is 1–60 UTF-16 code units, not blank, with no control characters. Unknown slot IDs, duplicate slots, extra fields, and unapproved combinations are rejected. The [Animated Lyrics add-on](../examples/animated-lyrics/addon.json) is the first example; it does not embed, fetch, cache or generate lyrics or timing.

## Availability and fallback

The host requires an explicitly selected installed add-on with current permissions, and a verified compatible view anchor. Synchronized replacement additionally requires eligible timing from the matching local player and renderer. Style-only keeps the original content, visibility and hit targets intact and never reads lyrics or playback. The host attaches no decoration or replacement until the checks for its mode succeed. If the add-on becomes disabled, permissions change, Safe Mode starts, the renderer becomes unusable, the view detaches, or the replacement cannot render, the host removes the extension view, clears its text, and restores the original. The stock view is never removed or reparented. Background content is not rendered and polling does not run while no replacement is active.

The experimental contract and Android host foundation exist; no supported Spotify lyrics layout is registered yet. Installing the sample will not replace stock lyrics. This includes the observed Tome screen, which has not yielded an eligible timed line. No accessibility scraping, private retrieval, guessed timestamps, or entitlement override is used. The platform entry point needs opt-in selection and a positive native layout check before shipping either mode. Only the synchronized mode additionally needs a timing feed.

## Validation gate

Validate on the exact Spotify and patch versions using legitimate on-screen lyrics. Compare live line boundaries at normal playback and after forward/backward seeks; test pause, track change, same-track new occurrence, remote playback, unknown or capped lyrics, rotation/unsupported layout, and no-data intervals. Then confirm add-on disable, permission revocation, Safe Mode, native view teardown, and backgrounding all immediately or on the next valid lifecycle signal return to stock, with no stale line or leaked scheduler. Do not count parser tests or standalone view tests as a live timing pass.