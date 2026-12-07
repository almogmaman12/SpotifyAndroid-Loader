// Development simulation only, NOT a security boundary. Called only for trusted local scripts.
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
const p=JSON.parse(readFileSync(0,"utf8"));
const uri="spotify:track:0000000000000000000001";
const fixtures=[{event:"state",trackChanged:true,name:"Example song",uri},{event:"state",trackChanged:true,name:"Second song",uri:"spotify:track:0000000000000000000002"}];
if(p.api>=7&&p.permissions.includes("ui.pages")){
    const action=p.pages?.flatMap(x=>x.rows).find(x=>x.type==="action");
    if(action)fixtures.push({event:"pageAction",actionKey:action.key,trackChanged:false,uri});
}
let data={};const outputs=[];
for(const event of fixtures){
    const program=`(function(){'use strict';
    const pkg=JSON.parse(${JSON.stringify(JSON.stringify(p))});
    const track=Object.freeze(JSON.parse(${JSON.stringify(JSON.stringify(event))}));
    const data=Object.assign(Object.create(null),JSON.parse(${JSON.stringify(JSON.stringify(data))}));
    const has=k=>pkg.permissions.includes(k);const guard=(scope,fn)=>(...args)=>{if(!has(scope))throw Error('Permission denied: '+scope);return fn(...args)};
    const listeners=[];const commands=[];let toast='',log='';
    const key=k=>{if(typeof k!=='string'||! /^[A-Za-z0-9_.-]{1,48}$/.test(k))throw Error('Invalid storage key')};
    const Spotify=Object.freeze({
        Events:Object.freeze({on(e,fn){if(typeof fn!=='function'||listeners.length>=8)throw Error('Invalid listener');listeners.push([e,fn]);}}),
        Player:Object.freeze({currentTrack:()=>track,state:()=>({track,contextUri:null}),skipNext:guard('player.skip',()=>commands.push('skip')),playContext:guard('player.play',u=>commands.push(['play',u]))}),
        Storage:Object.freeze({get:guard('storage.local',k=>{key(k);return data[k]??null}),set:guard('storage.local',(k,v)=>{key(k);if(typeof v!=='string'||v.length>512)throw Error('Invalid storage value');data[k]=v}),remove:guard('storage.local',k=>{key(k);delete data[k]})}),
        Logs:Object.freeze({info:guard('logs.write',s=>{if(typeof s!=='string'||s.length>240)throw Error('Invalid log');log=s})}),
        Notifications:Object.freeze({toast:guard('notifications.show',s=>{if(typeof s!=='string'||s.length>120)throw Error('Invalid toast');toast=s})}),
        Settings:Object.freeze({get:k=>pkg.settings?.find(x=>x.key===k)?.default??null}),
        Library:Object.freeze({snapshot:guard('library.read',()=>null),extended:guard('library.read',()=>null),likedSongs:guard('library.tracks',()=>null)}),
        Playlists:Object.freeze({current:guard('playlist.read',()=>null),page:guard('playlist.read',()=>null)}),
        Volume:Object.freeze({get:guard('volume.read',()=>({current:5,min:0,max:15,fixed:false,scope:'androidMedia'})),set:guard('volume.write',v=>commands.push(['volume',v]))})
    });
    (function(Spotify){'use strict';\n${p.script}\n})(Spotify);
    for(const [e,fn] of listeners)if(e==='trackChanged'?track.trackChanged:e===track.event)fn(track);
    if(Object.keys(data).length>32||JSON.stringify(data).length>8192)throw Error('Storage quota exceeded');
    return JSON.stringify({storage:data,toast,log,commands});
    })()`;
    const output=JSON.parse(runInNewContext(program,Object.create(null),{timeout:1000,contextCodeGeneration:{strings:false,wasm:false}}));
    data=output.storage;outputs.push({event:event.event,...output});
}
console.log(JSON.stringify({simulation:true,warning:"Mock fixtures; no real Spotify commands executed. Not a replacement for Android sandbox or device tests.",outputs},null,2));
