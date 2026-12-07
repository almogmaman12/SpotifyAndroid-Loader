Spotify.Events.on('pageAction', event => {
  if (event.actionKey === 'saveMarker') {
    const marker = String(Spotify.Settings.get('marker') || '').trim();
    if (/^[A-Za-z0-9_-]{1,24}$/.test(marker)) Spotify.Storage.set('savedMarker', marker);
  } else if (event.actionKey === 'clearMarker') {
    Spotify.Storage.remove('savedMarker');
  }
});
