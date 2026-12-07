function clear(message){for(const k of ['sourceToken','sourceTrack','sourceSlot','sourcePlaylist','sourceUid','targetToken','targetTrack','targetSlot','targetPlaylist','targetUid'])Spotify.Storage.remove(k);Spotify.Storage.set('status',message);}
Spotify.Events.on('trackChanged',()=>clear('Playback changed. Review both rows.'));
Spotify.Events.on('occurrenceChanged',()=>clear('Occurrence changed. Review both rows.'));
Spotify.Events.on('contextChanged',()=>clear('Playlist changed. Review both rows.'));
Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='clear'){clear('Review cleared.');return;}
  if(t.actionKey==='source'||t.actionKey==='target'){
    const prefix=t.actionKey;
    for(const k of ['Token','Track','Slot','Playlist','Uid'])Spotify.Storage.remove(prefix+k);
    const p=Spotify.Lists.page(),r=p?.items[0],expected=Spotify.Settings.get(prefix+'Offset');
    if(!p||p.source!=='playlist'||p.uri!==t.contextUri||p.offset!==expected||!r?.editToken||!t.trackUid){
      Spotify.Storage.set('status','Selected row is unavailable or not editable. Review again.');return;
    }
    Spotify.Storage.set(prefix+'Token',r.editToken);
    Spotify.Storage.set(prefix+'Track',r.uri);
    Spotify.Storage.set(prefix+'Slot',String(p.offset));
    Spotify.Storage.set(prefix+'Playlist',p.uri);
    Spotify.Storage.set(prefix+'Uid',t.trackUid);
    Spotify.Storage.set('status','Reviewed '+prefix+' slot '+(p.offset+1)+'. Review both before requesting move.');
  }else if(t.actionKey==='move'){
    const read=k=>({token:Spotify.Storage.get(k+'Token'),track:Spotify.Storage.get(k+'Track'),slot:Number(Spotify.Storage.get(k+'Slot')),playlist:Spotify.Storage.get(k+'Playlist'),uid:Spotify.Storage.get(k+'Uid')});
    const a=read('source'),b=read('target');
    if(!a.token||!b.token||!a.track||!b.track||!t.trackUid||a.uid!==t.trackUid||b.uid!==t.trackUid||
       a.playlist!==t.contextUri||b.playlist!==t.contextUri||a.slot!==Spotify.Settings.get('sourceOffset')||b.slot!==Spotify.Settings.get('targetOffset')||a.slot===b.slot){clear('Review both different slots again.');return;}
    Spotify.Playlists.moveReviewedBefore(a.slot,a.track,a.token,b.slot,b.track,b.token);
    clear('Requested native confirmation. Verify the actual order afterward.');
  }
});
