Spotify.Events.on('nativeStateChanged',()=>{const s=Spotify.Player.nativeState();Spotify.Logs.info(s?JSON.stringify(s).slice(0,240):'Unavailable');});
