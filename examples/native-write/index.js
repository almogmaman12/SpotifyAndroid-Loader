Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='shuffleOn')Spotify.Player.setShuffle(true);
  else if(t.actionKey==='shuffleOff')Spotify.Player.setShuffle(false);
  else if(t.actionKey==='repeatTrackOn')Spotify.Player.setRepeatTrack(true);
  else if(t.actionKey==='repeatTrackOff')Spotify.Player.setRepeatTrack(false);
  else if(t.actionKey==='repeatContextOn')Spotify.Player.setRepeatContext(true);
  else if(t.actionKey==='repeatContextOff')Spotify.Player.setRepeatContext(false);
  else if(t.actionKey==='addCurrent')Spotify.Queue.add(t.uri);
});
