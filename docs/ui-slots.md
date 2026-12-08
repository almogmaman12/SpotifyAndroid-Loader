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

The host requires an explicitly selected installed add-on with current permissions, and a verified compatible view anchor. Synchronized replacement additionally requires eligible timing from the matching local player and renderer. Style-only keeps the original content, visibility and hit targets intact and never reads lyrics or playback. The host attaches no decoration or replacement until the checks for its mode succeed. If the add-on becomes disabled, permissions change, Safe Mode starts, the renderer becomes unusable, the view detaches, or the replacement cannot render, the host removes the extension view, clears its text, and restores the original. The Compose adapter restores Spotify by recomposing its original body. It does not move a native Spotify view into add-on code. Background content is not rendered and polling does not run while no replacement is active.

The 9.2.4.2644 integration candidate addresses two independent Compose renderers by their exact typed tag calls. The inline and fullscreen borders were both verified in signed-in Spotify on MSI Android 13; other layouts and versions remain unverified. The first style candidate uses a static border, independent of the synchronized replacement adapter. Enable only one eligible style add-on per slot; a conflict leaves the stock slot unchanged. The frame sample does not replace or read the stock lyrics. This includes the observed Tome screen, which has not yielded an eligible timed line. No accessibility scraping, private retrieval, guessed timestamps, or entitlement override is used. The Compose style adapter uses the enabled add-on as opt-in. Competing providers leave the slot stock. Both Lyrics Studio replacements were visibly verified in this version on signed-in MSI Android 13, independently of timing. Only the synchronized mode additionally needs a timing feed.

## Visual integration gate

On the exact signed-in Spotify build, record the same two visible surfaces with Lyrics Frame disabled, then enabled, then disabled again. Confirm the colored outline appears only for the matching slot and disappears without updating the APK; confirm the inline tap target, fullscreen close and stock composition still work. Keep the comparison local and restrict diagnostics to fixed render-stage categories. A tag hit is not a visible pass. This check does not require timestamps, account identifiers, saved lyrics, or lyrics playback changes.

## Validation gate

Validate on the exact Spotify and patch versions using legitimate on-screen lyrics. Compare live line boundaries at normal playback and after forward/backward seeks; test pause, track change, same-track new occurrence, remote playback, unknown or capped lyrics, rotation/unsupported layout, and no-data intervals. Then confirm add-on disable, permission revocation, Safe Mode, native view teardown, and backgrounding all immediately or on the next valid lifecycle signal return to stock, with no stale line or leaked scheduler. Do not count parser tests or standalone view tests as a live timing pass.

## Insertion and component replacement

Style preserves the stock component. Insert composes an additional host-owned Android view and continues down the stock rendering path. Replace composes the host view instead of invoking the stock component at its typed Compose entry. Both use a bounded layout object with direction (row or stack), font (sans, serif or mono), opaque foreground and background colors, bounded title size and body text, plus the existing transition limit. Low-contrast foregrounds are corrected by the host and rows stack at large font scales. These are layouts, not add-on code widgets and not a way to read lyrics. The example replacements deliberately offer the original view instead of showing fabricated lyrics or timing. The loader can register additional typed adapters for more slots; it does not use resource-name guesses or allow add-ons to target arbitrary components.

Selection is resolved independently per slot. Competing enabled claims of any mode fall back to stock in that slot only. Disabling/revoking, Safe Mode, and mount failures route back to stock without another patch. “Show Spotify’s original” suppresses only the current recipe for that slot until its eligibility changes. The layout capability does not query player state or timed lyrics. The two replacements passed on Spotify 9.2.4.2644 with engineering build b7e1702; insertion and forced renderer-failure recovery still need separate signed-in verification.

### Try it with a compatible engineering build

Install the reviewed [Lyrics Studio example](../examples/lyrics-studio/addon.json) through Add-on Manager, then enable it with other slot add-ons disabled. Open Now Playing to see the green replacement. To reach fullscreen, choose **Show Spotify's original** on the small card and open Spotify's restored card. The purple fullscreen replacement should appear in the existing Spotify screen; its own **Show Spotify's original** restores just that surface. Disable Lyrics Studio in Installed to return both slots to Spotify. The host keeps control of layout placement and navigation. The example does not supply lyrics or timestamps.

[Lyrics Note](../examples/lyrics-note/addon.json) is the separate insertion example. Run the native stock/replacement comparison on each host version rather than inferring compatibility from manifest validation alone.
