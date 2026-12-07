Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='review'){
    Spotify.Storage.remove('name');Spotify.Storage.remove('uid');Spotify.Storage.remove('track');
    const name=Spotify.Settings.get('name');
    if(typeof name!=='string'||!name.trim()||name!==name.trim()||name.length>80||!t.trackUid){
      Spotify.Storage.set('status','Enter a valid playlist name and play a local track.');return;
    }
    Spotify.Storage.set('name',name);Spotify.Storage.set('uid',t.trackUid);Spotify.Storage.set('track',t.uri);
    Spotify.Storage.set('status','Review the name, then request native confirmation.');
  }else if(t.actionKey==='create'){
    const name=Spotify.Storage.get('name');
    if(name&&name===Spotify.Settings.get('name')&&t.trackUid&&t.trackUid===Spotify.Storage.get('uid')&&t.uri===Spotify.Storage.get('track')){
      Spotify.Playlists.create(name);Spotify.Storage.set('status','Native confirmation requested. Check Your Library before another attempt.');
    }else Spotify.Storage.set('status','Review missing or stale. Review again.');
    for(const k of ['name','uid','track'])Spotify.Storage.remove(k);
  }
});
