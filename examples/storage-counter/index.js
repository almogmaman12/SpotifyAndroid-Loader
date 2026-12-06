Spotify.Events.on('trackChanged', track => {
  const count = Number(Spotify.Storage.get('changes') || '0') + 1;
  Spotify.Storage.set('changes', String(count));
  Spotify.Logs.info('Observed ' + count + ' changes');
  Spotify.Notifications.toast('Count: ' + count + ' — ' + (track.name || track.uri).slice(0, 80));
});
