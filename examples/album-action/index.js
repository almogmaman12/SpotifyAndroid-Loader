Spotify.Events.on('surfaceAction',t=>{if(t.surface==='album')Spotify.Storage.set('album',t.targetUri);});
