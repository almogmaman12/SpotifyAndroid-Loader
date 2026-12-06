Spotify.Events.on('trackChanged', track => {
  const id = track.uri.split(':').pop();
  Spotify.Notifications.toast('JS track: ' + id);
});
