Spotify.Events.on('pageAction',t=>{
  const line=Spotify.Lyrics.currentLine();
  Spotify.Storage.remove('text');Spotify.Storage.remove('start');Spotify.Storage.remove('position');Spotify.Storage.remove('next');
  if(!line){Spotify.Storage.set('status','Unavailable. Open Spotify’s lyrics for the current local track, then return promptly.');return;}
  Spotify.Storage.set('status','Recently observed native line; not a lyrics retrieval service.');
  Spotify.Storage.set('text',line.text);
  Spotify.Storage.set('start',String(line.startMs));
  Spotify.Storage.set('position',String(line.positionMs));
  Spotify.Storage.set('next',line.nextStartMs===null?'Unknown':String(line.nextStartMs));
});
Spotify.Events.on('trackChanged',()=>{for(const k of ['text','start','position','next','status'])Spotify.Storage.remove(k);});
