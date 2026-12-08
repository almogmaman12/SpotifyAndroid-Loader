const sampleKeys = ['text', 'status', 'progress', 'start', 'position', 'next'];
const clear = () => {
  for (const key of sampleKeys) Spotify.Storage.remove(key);
};
const timestamp = value => Number.isSafeInteger(value) && value >= 0 && value <= 999999999;

Spotify.Events.on('pageAction', event => {
  if (event.actionKey === 'clear') {
    clear();
    return;
  }
  if (event.actionKey !== 'inspect') return;
  clear();
  const line = Spotify.Lyrics.currentLine();
  if (!line || line.source !== 'spotifyRenderedLyrics'
      || !timestamp(line.startMs) || !timestamp(line.positionMs) || line.positionMs < line.startMs
      || (line.nextStartMs !== null && (!timestamp(line.nextStartMs) || line.nextStartMs <= line.positionMs))) {
    Spotify.Storage.set('status', "Timing unavailable. Open Spotify's synced lyrics for the matching local track, then return promptly. Some layouts do not expose a compatible renderer.");
    return;
  }
  Spotify.Storage.set('status', line.nextStartMs === null
    ? 'Timing sampled. The next line time is unavailable; progress cannot be calculated.'
    : 'Timing sampled. The bar is a snapshot, not live playback.');
  Spotify.Storage.set('start', String(line.startMs));
  Spotify.Storage.set('position', String(line.positionMs));
  if (line.nextStartMs !== null) {
    Spotify.Storage.set('next', String(line.nextStartMs));
    const percentage = Math.floor(100 * (line.positionMs - line.startMs) / (line.nextStartMs - line.startMs));
    Spotify.Storage.set('progress', String(percentage));
  }
});

for (const event of ['startup', 'trackChanged', 'contextChanged', 'occurrenceChanged']) {
  Spotify.Events.on(event, clear);
}
