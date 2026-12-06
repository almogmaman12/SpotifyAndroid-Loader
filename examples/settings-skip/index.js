Spotify.Events.on('trackChanged', track => {
  if (Spotify.Settings.get('enabled') && Spotify.Settings.get('trackUri') === track.uri) Spotify.Player.skipNext();
  Spotify.Notifications.toast('Track: ' + (track.name || track.uri).slice(0,80));
});
