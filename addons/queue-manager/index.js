// All changes require a reviewed snapshot and a separate explicit page action.
const validUri=u=>typeof u==='string'&&/^spotify:track:[A-Za-z0-9]{22}$/.test(u);
const get=k=>Spotify.Storage.get(k);
const set=(k,v)=>Spotify.Storage.set(k,String(v));
function invalidate(message){
  for(const k of ['reviewUri','reviewIndex','reviewTo','revision','currentUri','currentUid','context'])Spotify.Storage.remove(k);
  set('status',message);
}
function changed(){invalidate('Playback changed. Review again.');}
function inspect(t){
  invalidate('Queue unavailable. Try reviewing again.');
  const q=Spotify.Queue.nativeSnapshot(),from=Spotify.Settings.get('from'),to=Spotify.Settings.get('to');
  if(!q||q.current!==t.uri||!t.trackUid||q.truncated||q.nextCount!==q.next.length||
     q.previousCount!==q.previous.length||!/^(0|-?[1-9][0-9]{0,18})$/.test(q.revision)||
     !Number.isInteger(from)||from<1||from>64||!Number.isInteger(to)||to<1||to>64)return;
  const uri=q.next[from-1];
  if(!validUri(uri)){set('status','Selected slot is empty or unsupported.');return;}
  set('reviewUri',uri);set('reviewIndex',from);set('reviewTo',to);
  set('revision',q.revision);set('currentUri',t.uri);set('currentUid',t.trackUid);set('context',t.contextUri||'');
  set('status','Reviewed slot '+from+' of '+q.next.length+'. Remove it, or move to slot '+to+' if available.');
}
function edit(t,move){
  const uri=get('reviewUri'),rev=get('revision'),from=Number(get('reviewIndex')),to=Number(get('reviewTo'));
  if(!validUri(uri)||!rev||get('currentUri')!==t.uri||!t.trackUid||get('currentUid')!==t.trackUid||
     get('context')!==(t.contextUri||'')||from!==Spotify.Settings.get('from')||to!==Spotify.Settings.get('to')){
    invalidate('Review missing, expired or selection changed. Review again.');return;
  }
  if(move&&from===to){invalidate('Choose a different destination and review again.');return;}
  // A fresh native queue and exact revision are checked by the host before writing.
  if(move)Spotify.Queue.move(from-1,to-1,rev,uri);
  else Spotify.Queue.remove(from-1,rev,uri);
  invalidate('Requested once. Verify the actual Spotify queue; review again before another edit.');
}
Spotify.Events.on('trackChanged',changed);
Spotify.Events.on('occurrenceChanged',changed);
Spotify.Events.on('contextChanged',changed);
Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='inspect')inspect(t);
  else if(t.actionKey==='remove')edit(t,false);
  else if(t.actionKey==='move')edit(t,true);
  else if(t.actionKey==='clear')invalidate('Review cleared.');
});
