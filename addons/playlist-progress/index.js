function update(t){
  const p=Spotify.Playlists.current();
  Spotify.Storage.set('song',(t.name||t.uri).slice(0,240));
  if(!p){
    Spotify.Storage.set('position','Playlist snapshot unavailable');
    Spotify.Storage.set('percent','');
    Spotify.Storage.set('context','Not observed');
    return;
  }
  Spotify.Storage.set('context',p.uri||'Unavailable');
  if(Number.isInteger(p.position)&&p.position>0&&Number.isInteger(p.total)&&p.total>=p.position&&p.positionStatus==='unique'){
    Spotify.Storage.set('position',p.position+' / '+p.total+' playable tracks');
    Spotify.Storage.set('percent',String(Math.round(100*p.position/p.total)));
  }else{
    Spotify.Storage.set('position','Position unavailable: '+(p.positionStatus||'unknown'));
    Spotify.Storage.set('percent','');
  }
}
Spotify.Events.on('trackChanged',update);
Spotify.Events.on('contextChanged',update);
Spotify.Events.on('occurrenceChanged',update);
