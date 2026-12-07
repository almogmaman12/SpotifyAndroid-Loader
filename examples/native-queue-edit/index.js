// Explicitly sample first, then request a mutation on the reviewed revision.
Spotify.Events.on('pageAction',t=>{
  if(t.actionKey==='inspect'){
    const q=Spotify.Queue.nativeSnapshot();
    if(!q||q.truncated||!q.next[0]){Spotify.Storage.set('review','Unavailable');Spotify.Storage.set('revision','');Spotify.Storage.set('first','');return;}
    Spotify.Storage.set('revision',q.revision);
    Spotify.Storage.set('first',q.next[0]);
    Spotify.Storage.set('review',q.next[0]+' (revision '+q.revision+')');
    Spotify.Storage.set('count',String(q.next.length));
  }else if(t.actionKey==='removeFirst'||t.actionKey==='moveFirst'){
    const rev=Spotify.Storage.get('revision'),uri=Spotify.Storage.get('first');
    if(!rev||!uri)return;
    if(t.actionKey==='removeFirst')Spotify.Queue.remove(0,rev,uri);
    else if(Number(Spotify.Storage.get('count'))>=2)Spotify.Queue.move(0,1,rev,uri);
    Spotify.Storage.set('review','Request submitted; verify actual queue and inspect again.');
    Spotify.Storage.set('revision','');Spotify.Storage.set('first','');
  }
});
