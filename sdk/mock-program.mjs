// Shared development mock, not the Android runtime or a security boundary.
export function mockProgram(p,event,data){
return `(function(){'use strict';
    const pkg=JSON.parse(${JSON.stringify(JSON.stringify(p))});
    const sample=JSON.parse(${JSON.stringify(JSON.stringify(event))});
    const data=Object.assign(Object.create(null),JSON.parse(${JSON.stringify(JSON.stringify(data))}));
    const has=k=>pkg.permissions.includes(k); const api=pkg.api;
    const track={uri:sample.uri};
    const copy=(...keys)=>{for(const k of keys)if(Object.prototype.hasOwnProperty.call(sample,k))track[k]=sample[k];};
    if(api>=2)copy("name","artist","album","artistUris");
    if(api>=4){copy("contextUri","trackChanged","contextChanged");if(has("playlist.read"))copy("playlist");}
    if(api>=5){copy("event");if(has("playlist.read"))copy("playlistScan");if(has("library.read"))copy("library");}
    if(api>=6){copy("trackUid","occurrenceChanged");if(has("library.read"))copy("extendedLibrary");if(has("library.tracks"))copy("likedTracks");if(has("volume.read"))copy("volume");}
    if(api>=7&&has("ui.pages"))copy("actionKey");
    if(api>=11&&has("ui.actions")&&sample.event==="surfaceAction")copy("actionKey","surface","targetUri");
    if(api>=12&&has("native.state"))copy("nativeState");
    if(api>=12&&has("native.queue")&&sample.event==="pageAction")copy("nativeQueue");
    if(api>=8){if(has("timeline.read"))copy("timeline");if(has("queue.read"))copy("queue");}
    if(api>=9&&has("events.playback")){if(has("timeline.read"))copy("playbackChanged");if(has("queue.read"))copy("queueChanged");}
    const freeze=o=>{if(o&&typeof o==="object"){Object.values(o).forEach(freeze);Object.freeze(o);}return o;};freeze(track);
    const allowed=["trackChanged"];if(api>=4)allowed.push("contextChanged");if(api>=5){allowed.push("startup");if(has("events.timer"))allowed.push("timer");}if(api>=6)allowed.push("occurrenceChanged");if(api>=7&&has("ui.pages"))allowed.push("pageAction");if(api>=11&&has("ui.actions"))allowed.push("surfaceAction");if(api>=13&&has("events.nativeState")&&has("native.state"))allowed.push("nativeStateChanged");if(api>=9&&has("events.playback")){if(has("timeline.read"))allowed.push("playbackChanged");if(has("queue.read"))allowed.push("queueChanged");}const guard=(scope,fn)=>(...args)=>{if(!has(scope))throw Error('Permission denied: '+scope);return fn(...args)};
    const listeners=[];const commands=[];let toast='',log='';
    const key=k=>{if(typeof k!=='string'||! /^[A-Za-z0-9_.-]{1,48}$/.test(k))throw Error('Invalid storage key')};
    const sdk={
        Events:Object.freeze({on(e,fn){if(!allowed.includes(e)||typeof fn!=='function'||listeners.length>=8)throw Error('Invalid listener');listeners.push([e,fn]);}}),
        Player:{currentTrack:()=>track,state:()=>freeze({track,contextUri:track.contextUri||null}),skipNext:guard('player.skip',()=>commands.push('skip')),playContext:guard('player.play',u=>commands.push(['play',u])),timeline:guard('timeline.read',()=>track.timeline||null),pause:guard('player.transport',()=>commands.push(['transport','pause'])),resume:guard('player.transport',()=>commands.push(['transport','resume'])),previous:guard('player.transport',()=>commands.push(['transport','previous'])),seek:guard('player.transport',n=>{if(!Number.isInteger(n)||n<0||n>999999999)throw Error('Invalid seek');commands.push(['transport','seek:'+n]);})},
        Storage:Object.freeze({get:guard('storage.local',k=>{key(k);return data[k]??null}),set:guard('storage.local',(k,v)=>{key(k);if(typeof v!=='string'||v.length>512)throw Error('Invalid storage value');data[k]=v}),remove:guard('storage.local',k=>{key(k);delete data[k]})}),
        Logs:Object.freeze({info:guard('logs.write',s=>{if(typeof s!=='string'||s.length>240)throw Error('Invalid log');log=s})}),
        Notifications:Object.freeze({toast:guard('notifications.show',s=>{if(typeof s!=='string'||s.length>120)throw Error('Invalid toast');toast=s})}),
        Settings:Object.freeze({get:k=>pkg.settings?.find(x=>x.key===k)?.default??null}),
        Library:{snapshot:guard('library.read',()=>track.library||null),extended:guard('library.read',()=>track.extendedLibrary||null),likedSongs:guard('library.tracks',()=>track.likedTracks||null)},
        Queue:{snapshot:guard('queue.read',()=>track.queue||null)},
        Playlists:{current:guard('playlist.read',()=>track.playlist||null),page:guard('playlist.read',(offset=0,limit=32)=>{if(!Number.isInteger(offset)||offset<0||!Number.isInteger(limit)||limit<1||limit>64)throw Error('Invalid page');const p=track.playlistScan;if(!p||offset>=p.tracks.length)return null;return freeze({offset,tracks:p.tracks.slice(offset,offset+limit),total:p.total,complete:p.complete});})},
        Volume:Object.freeze({get:guard('volume.read',()=>track.volume||null),set:guard('volume.write',v=>{if(!Number.isInteger(v)||v<0||v>1000)throw Error('Invalid volume');commands.push(['volume',v]);})})
    };
    if(api<2){delete sdk.Storage;delete sdk.Logs;}if(api<3){delete sdk.Settings;delete sdk.Player.skipNext;}
    if(api<4){delete sdk.Player.state;delete sdk.Player.playContext;delete sdk.Playlists;}
    if(api<5)delete sdk.Library;if(api===4)delete sdk.Playlists.page;
    if(api<6){delete sdk.Volume;if(sdk.Library){delete sdk.Library.extended;delete sdk.Library.likedSongs;}}
    if(api<8){delete sdk.Queue;for(const k of ["timeline","pause","resume","previous","seek"])delete sdk.Player[k];}
    if(api>=12){sdk.Player.nativeState=guard("native.state",()=>track.nativeState||null);sdk.Queue.nativeSnapshot=guard("native.queue",()=>track.nativeQueue||null);}
    if(api>=14){
        const request=(key,v)=>{
            if(sample.event!=="pageAction")throw Error("Explicit page action required");
            if(key==="queueAdd"?typeof v!=="string"||!/^spotify:track:[A-Za-z0-9]{22}$/.test(v):typeof v!=="boolean")throw Error("Invalid native request");
            commands.push(["transport",key+":"+v]);
        };
        sdk.Player.setShuffle=guard("native.options.write",v=>request("shuffle",v));
        sdk.Player.setRepeatContext=guard("native.options.write",v=>request("repeatContext",v));
        sdk.Player.setRepeatTrack=guard("native.options.write",v=>request("repeatTrack",v));
        sdk.Queue.add=guard("native.queue.add",v=>request("queueAdd",v));
    }
    if(api>=15){
        const edit=(key,rev,from,to,uri)=>{
            if(sample.event!=="pageAction")throw Error("Explicit page action required");
            if(typeof rev!=="string"||!/^(0|-?[1-9][0-9]{0,18})$/.test(rev)||(rev[0]==="-"?rev.length===20&&rev.slice(1)>"9223372036854775808":rev.length===19&&rev>"9223372036854775807")||!Number.isInteger(from)||from<0||from>63||typeof uri!=="string"||!/^spotify:track:[A-Za-z0-9]{22}$/.test(uri)||(key==="queueMove"&&(!Number.isInteger(to)||to<0||to>63||from===to)))throw Error("Invalid queue edit");
            commands.push(["transport",key+":"+rev+":"+from+":"+(key==="queueMove"?to+":":"")+uri]);
        };
        sdk.Queue.remove=guard("native.queue.edit",(index,revision,uri)=>edit("queueRemove",revision,index,null,uri));
        sdk.Queue.move=guard("native.queue.edit",(from,to,revision,uri)=>edit("queueMove",revision,from,to,uri));
    }
    if(api>=16)sdk.Playlists.addTrack=guard("playlist.add",(p,u)=>{
        if(sample.event!=="pageAction")throw Error("Explicit page action required");
        if(typeof p!=="string"||!/^spotify:playlist:[A-Za-z0-9]{22}$/.test(p)||p!==track.contextUri||typeof u!=="string"||!/^spotify:track:[A-Za-z0-9]{22}$/.test(u))throw Error("Invalid playlist append");
        commands.push(["transport","playlistAdd:"+p+":"+u]);
    });
    if(api>=17)sdk.Network={response:guard("network.get",()=>sample.event==="pageAction"&&pkg.resources?.some(r=>r.action===sample.actionKey)&&typeof sample.networkResponse==="string"?sample.networkResponse:null)};
    if(api>=18)sdk.Lists={page:guard("native.pages.read",()=>{
        const p=sample.nativeListPage;
        if(sample.event!=="pageAction"||!p||!pkg.pageReads?.some(r=>r.action===sample.actionKey&&r.source===p.source))return null;
        const items=p.items.map(row=>{
            if(!row)return null;const {editToken,...rest}=row;
            return api>=19&&has("playlist.edit")&&p.source==="playlist"?{...rest,...(typeof editToken==="string"?{editToken}:{})}:rest;
        });
        return freeze({...p,items});
    })};
    if(api>=19){
        const edit=(op,n,u,t)=>{
            if(sample.event!=="pageAction")throw Error("Explicit page action required");
            if(!Number.isInteger(n)||n<0||n>100000||typeof u!=="string"||!/^spotify:track:[A-Za-z0-9]{22}$/.test(u)||typeof t!=="string"||!/^[a-f0-9]{64}$/.test(t))throw Error("Invalid reviewed playlist row");
            commands.push(["transport",op+":"+n+":"+u+":"+t]);
        };
        sdk.Playlists.removeReviewed=guard("playlist.edit",(n,u,t)=>edit("playlistRemove",n,u,t));
        sdk.Playlists.moveReviewedToEnd=guard("playlist.edit",(n,u,t)=>edit("playlistMoveEnd",n,u,t));
    }
    if(api>=20)sdk.Playlists.moveReviewedBefore=guard("playlist.edit",(n,u,t,b,v,w)=>{
        if(sample.event!=="pageAction")throw Error("Explicit page action required");
        const row=(i,uri,token)=>Number.isInteger(i)&&i>=0&&i<=100000&&typeof uri==="string"&&/^spotify:track:[A-Za-z0-9]{22}$/.test(uri)&&typeof token==="string"&&/^[a-f0-9]{64}$/.test(token);
        if(!row(n,u,t)||!row(b,v,w)||n===b)throw Error("Invalid reviewed playlist move");
        commands.push(["transport","playlistMoveBefore:"+n+":"+u+":"+t+":"+b+":"+v+":"+w]);
    });
    if(api>=21)sdk.Playlists.create=guard("playlist.create",name=>{
        if(sample.event!=="pageAction")throw Error("Explicit page action required");
        if(typeof name!=="string"||name.length>80||!name.trim()||name!==name.trim()||/[\\x00-\\x1f\\x7f]/.test(name))throw Error("Invalid playlist name");
        commands.push(["transport","playlistCreate:"+name]);
    });
    if(api>=22)sdk.Lyrics={currentLine:guard("lyrics.read",()=>sample.event==="pageAction"&&sample.lyricsLine?freeze(sample.lyricsLine):null)};
    const Spotify=freeze(sdk);
    (function(Spotify){'use strict';\n${p.script}\n})(Spotify);
    for(const [e,fn] of listeners)if(e==='trackChanged'?sample.trackChanged!==false:e==='contextChanged'?track.contextChanged===true:e==='occurrenceChanged'?track.occurrenceChanged===true:e==='playbackChanged'?sample.event==='mediaChanged'&&track.playbackChanged===true:e==='queueChanged'?sample.event==='mediaChanged'&&track.queueChanged===true:e===sample.event)fn(track);
    const utf8Bytes=s=>{let n=0;for(const c of s){const v=c.codePointAt(0);n+=v<=127?1:v<=2047?2:v<=65535?3:4;}return n;};
    if(Object.keys(data).length>32||utf8Bytes(JSON.stringify(data))>8192)throw Error('Storage quota exceeded');
    if(commands.length>1)throw Error("One native command per event");
    const applied=commands.filter(c=>Array.isArray(c)&&c[0]==="transport"?sample.event==="pageAction":sample.event==="state");
    return JSON.stringify({storage:data,toast,log,commands:applied,ignoredRequests:commands.filter(c=>!applied.includes(c))});
    })()`;
}
