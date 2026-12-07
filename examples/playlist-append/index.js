Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='review'){
    const p=t.contextUri||'',u=Spotify.Settings.get('track');
    if(!/^spotify:playlist:[A-Za-z0-9]{22}$/.test(p)||!/^spotify:track:[A-Za-z0-9]{22}$/.test(u)||!t.trackUid){
      for(const k of ['playlist','track','uid','current'])Spotify.Storage.remove(k);
      Spotify.Storage.set('status','Unavailable: select a track URI and play an owned playlist.');return;
    }
    Spotify.Storage.set('playlist',p);Spotify.Storage.set('track',u);Spotify.Storage.set('uid',t.trackUid);Spotify.Storage.set('current',t.uri);
    Spotify.Storage.set('status','Review both URIs. The host checks playlist permissions when you request the append.');
  }else if(t.actionKey==='append'){
    const p=Spotify.Storage.get('playlist'),u=Spotify.Storage.get('track');
    if(p&&u&&p===t.contextUri&&u===Spotify.Settings.get('track')&&t.trackUid===Spotify.Storage.get('uid')&&t.uri===Spotify.Storage.get('current')){
      Spotify.Playlists.addTrack(p,u);
      Spotify.Storage.set('status','Requested once. Verify the real playlist.');
    }else Spotify.Storage.set('status','Review missing or expired. Review again.');
    for(const k of ['playlist','track','uid','current'])Spotify.Storage.remove(k);
  }
});
