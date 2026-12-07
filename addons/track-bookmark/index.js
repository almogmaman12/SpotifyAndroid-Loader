Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='save'){
    Spotify.Storage.set('song',(t.name||t.uri).slice(0,240));
    Spotify.Storage.set('artist',(t.artist||'Unknown artist').slice(0,160));
    Spotify.Storage.set('uri',t.uri);
    Spotify.Storage.set('note',String(Spotify.Settings.get('note')||'').slice(0,120));
    Spotify.Logs.info('Saved current track bookmark');
  }else if(t.actionKey==='clear'){
    for(const key of ['song','artist','uri','note'])Spotify.Storage.remove(key);
    Spotify.Logs.info('Cleared bookmark');
  }
});
