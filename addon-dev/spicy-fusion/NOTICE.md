# Attribution

Spicy Fusion development engine, AGPL-3.0-only. Adaptations from the following exact upstream revisions:

- [SpotifyTablet 196aa2a](https://github.com/almogmaman12/SpotifyTablet/tree/196aa2a299c49f956503ab1110b13e6f7447192c): LrcConverter, LyricsTimelineBuilder, SequenceMatcher, BlendText and LyricsBlender. This is a JavaScript subset port: the original conservative pairing and text-preserving donor approach is retained, with strict source-only timing and bounded work.
- [SpotTV 6619927](https://github.com/almogmaman12/spotv/tree/6619927d6ea4d8bca37fe6a4633006edab358f45): KineticMath WordMotion and KineticTimeline active-index approach; LyricModels grapheme preservation.

Original mobile notice (as supplied by SpotifyTablet):

The code in this directory (package com.almog.spotifytablet.lyrics.mobile) is copied and adapted from
Spicy Lyrics Mobile, https://github.com/spicylyrics/mobile
Copyright (C) its contributors. Licensed under the GNU Affero General Public License v3 (see
LICENSE-spicy-lyrics-mobile). It in turn adapts Spicy Lyrics (https://github.com/Spikerko/spicy-lyrics, AGPL-3.0),
cubic-spline (MIT) and spr (MIT); see https://github.com/spicylyrics/mobile/blob/main/THIRD_PARTY_NOTICES.md.
Changes: package renamed, translation/footer/control dependencies replaced by small stand-ins, Apple SF fonts
dropped in favour of the system sans font. Fonts in res/font (Vazirmatn, Noto Sans Georgian, Inter, DM Sans, Plus Jakarta Sans, Figtree) are SIL OFL 1.1.


No original fonts or external lyric content are bundled. No API keys, Spotify tokens or private server addresses are copied. The complete corresponding source of this prototype is in this directory. Before distribution, review combined-work AGPL obligations and provider terms.
