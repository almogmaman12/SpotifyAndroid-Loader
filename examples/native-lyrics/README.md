# Lyrics Timing Panel

An optional, unlisted API 22 fixture for the Add-on Manager. It leaves Spotify's stock lyrics screen unchanged. It adds a native progress bar inside its own page, based only on the last explicitly sampled eligible native line. It never reads, displays, saves or logs lyric words; the old `text` storage key is removed whenever a sample or clear action runs, and when a playback identity or startup event is delivered.

1. Review and enable the commit-pinned fixture, play an ordinary track locally, then open Spotify's own line-synced lyrics.
2. Return promptly to the fixture's controls and tap **Sample timing**. Compare the timing and sampled progress against Spotify. A valid sample with no known next line shows the observed start and position but no progress value.
3. If timing is unavailable, keep using Spotify's stock lyrics. The loader returns no sample for unsupported renderers, a missed observation, or playback it cannot verify; the fixture never fetches, reconstructs, or estimates missing lyrics.
4. Tap **Clear sample** to discard saved timing. Automatic invalidation on startup and playback changes is best effort. Treat every shown value as an old sample until you explicitly refresh.

The current add-on UI supports declarative native rows, not animation, custom drawing, or a live lyric event. No stock screen replacement or entitlement changes are involved. SDK/mock validation does not establish availability on the actual device. The interactive check still requires a positively eligible native renderer.
