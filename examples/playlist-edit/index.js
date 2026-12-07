function clear(message){for(const k of ['token','track','slot','playlist','uid'])Spotify.Storage.remove(k);Spotify.Storage.set('status',message);}
Spotify.Events.on('trackChanged',()=>clear('Playback changed. Review again.'));
Spotify.Events.on('occurrenceChanged',()=>clear('Playback occurrence changed. Review again.'));
Spotify.Events.on('contextChanged',()=>clear('Playlist changed. Review again.'));
Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='review'){
    clear('Unavailable: current owned editable playlist and row signature required.');
    const p=Spotify.Lists.page(),row=p?.items[0];
    if(!p||p.source!=='playlist'||!row?.editToken||p.uri!==t.contextUri||!t.trackUid)return;
    Spotify.Storage.set('token',row.editToken);Spotify.Storage.set('track',row.uri);Spotify.Storage.set('slot',String(p.offset));Spotify.Storage.set('playlist',p.uri);Spotify.Storage.set('uid',t.trackUid);
    Spotify.Storage.set('status','Review exact track and playlist. Confirm again in the native dialog.');
  }else if(t.actionKey==='remove'||t.actionKey==='move'){
    const token=Spotify.Storage.get('token'),track=Spotify.Storage.get('track'),slot=Number(Spotify.Storage.get('slot'));
    if(!token||!track||Spotify.Storage.get('playlist')!==t.contextUri||Spotify.Storage.get('uid')!==t.trackUid||slot!==Spotify.Settings.get('offset')){clear('Review missing or stale. Review again.');return;}
    if(t.actionKey==='remove')Spotify.Playlists.removeReviewed(slot,track,token);
    else Spotify.Playlists.moveReviewedToEnd(slot,track,token);
    clear('Request submitted for native confirmation. Check the actual playlist afterward.');
  }
});
