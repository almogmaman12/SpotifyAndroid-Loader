// Read-only, manually sampled snapshots. Never request a playback command.
const unavailable='Unavailable';
const keys=['stateTrack','state','time','progress','shuffle','repeat','queueTrack','counts','next1','next2','next3','revision'];
function clear(){
  for(const key of keys)Spotify.Storage.remove(key);
}
function name(t){return (t.name||t.uri).slice(0,240);}
function time(ms){
  if(!Number.isSafeInteger(ms)||ms<0)return unavailable;
  const seconds=Math.floor(ms/1000);
  return Math.floor(seconds/60)+':'+String(seconds%60).padStart(2,'0');
}
function toggle(v){return v===true?'On':v===false?'Off':unavailable;}
function state(t){
  const s=Spotify.Player.nativeState();
  Spotify.Storage.set('stateTrack',name(t));
  Spotify.Storage.set('state',!s?unavailable:s.buffering===true?'Buffering':s.paused===true?'Paused':s.playing===true?'Playing':s.playing===false?'Not playing':unavailable);
  Spotify.Storage.set('time',s?time(s.positionMs)+' / '+time(s.durationMs):unavailable);
  const valid=s&&Number.isSafeInteger(s.positionMs)&&s.positionMs>=0&&Number.isSafeInteger(s.durationMs)&&s.durationMs>0&&s.positionMs<=s.durationMs;
  Spotify.Storage.set('progress',valid?String(Math.round(100*s.positionMs/s.durationMs)):'');
  Spotify.Storage.set('shuffle',toggle(s?.shuffle));
  Spotify.Storage.set('repeat',s?.repeatTrack===true?'Track':s?.repeatContext===true&&s.repeatTrack===false?'Context':s?.repeatContext===false&&s.repeatTrack===false?'Off':unavailable);
}
function item(list,i){
  if(i>=list.length)return 'Not in captured snapshot';
  return list[i]||'Unsupported item';
}
function queue(t){
  const q=Spotify.Queue.nativeSnapshot();
  Spotify.Storage.set('queueTrack',name(t));
  if(!q||q.current!==t.uri){
    for(const key of ['counts','next1','next2','next3','revision'])Spotify.Storage.set(key,unavailable);
    return;
  }
  Spotify.Storage.set('counts',q.nextCount+' upcoming / '+q.previousCount+' previous'+(q.truncated?' (bounded)':''));
  for(let i=0;i<3;i++)Spotify.Storage.set('next'+(i+1),item(q.next,i));
  Spotify.Storage.set('revision',q.revision||unavailable);
}
Spotify.Events.on('trackChanged',clear);
Spotify.Events.on('occurrenceChanged',clear);
Spotify.Events.on('contextChanged',clear);
Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='sampleState')state(t);
  if(t.actionKey==='sampleQueue')queue(t);
  if(t.actionKey==='clear')clear();
});
