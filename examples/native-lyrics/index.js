const fields=['text','start','position','next','status'];
const clear=()=>{for(const key of fields)Spotify.Storage.remove(key);};
Spotify.Events.on('pageAction',t=>{
  if(t.actionKey!=='inspect')return;
  clear();
  const line=Spotify.Lyrics.currentLine();
  if(!line){Spotify.Storage.set('status',"Unavailable. Open Spotify's lyrics for the current local track, then return promptly.");return;}
  Spotify.Storage.set('status','Recently observed native line. This fixture stores timing only.');
  Spotify.Storage.set('start',String(line.startMs));
  Spotify.Storage.set('position',String(line.positionMs));
  Spotify.Storage.set('next',line.nextStartMs===null?'Unknown':String(line.nextStartMs));
});
Spotify.Events.on('trackChanged',clear);
