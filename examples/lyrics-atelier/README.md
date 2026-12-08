# Lyrics Atelier

An experimental, two-surface presentation example: a compact teal Now Playing card and a lavender listening room. It asks for no synchronized lyrics data and does not populate a lyric renderer with mock text.

On a compatible Loader engineering build, enable this package without other lyrics slot add-ons. When Spotify offers fullscreen, the small card's **Open fullscreen lyrics** opens the real Spotify lyrics screen, where the second recipe replaces its lyrics content. Tap **Panel info** in the small card and hold **Hold for panel notes** in fullscreen to change the local view state. **Show Spotify's original** restores just that surface. Disable the add-on to restore both.

The manifest demonstrates nested row/column containers, responsive stacking, alignment, decorative tint, a scrolled fullscreen content region, independent motion and durations through the supported animation controls, and touch/long-press state. It does not request playback or store information. See [the UI slot contract](../../docs/ui-slots.md).
