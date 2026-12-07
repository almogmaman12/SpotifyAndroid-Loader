Spotify.Events.on('pageAction',t=>{
  if(t.actionKey!=='fetch')return;
  const body=Spotify.Network.response();
  Spotify.Storage.set('status',body===null?'Unavailable or rate limited':'Response received ('+body.length+' characters)');
  // Display only a short value from the explicitly fetched resource.
  Spotify.Storage.set('sample',body===null?'':body.slice(0,240));
});
