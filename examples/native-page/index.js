Spotify.Events.on('pageAction',t=>{
  const page=Spotify.Lists.page();
  for(const k of ['source','offsetRead','total','next','first','count'])Spotify.Storage.remove(k);
  if(!page){Spotify.Storage.set('status','Unavailable: retry or select a supported source.');return;}
  Spotify.Storage.set('source',page.source);
  Spotify.Storage.set('offsetRead',String(page.offset));
  Spotify.Storage.set('total',page.total===null?'Unknown':String(page.total));
  Spotify.Storage.set('next',page.nextOffset===null?'Not established':String(page.nextOffset));
  Spotify.Storage.set('first',page.items[0]?.uri||'Unknown or empty');
  Spotify.Storage.set('count',String(page.items.length));
  Spotify.Storage.set('status','Fresh range received; order is source-specific, not shuffled queue order.');
});
