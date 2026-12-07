import { mkdir, writeFile } from "node:fs/promises";
import { resolve } from "node:path";
import { manifestTypes } from "./target-types.mjs";
const [id, template="counter"] = process.argv.slice(2);
if (!/^[a-z0-9][a-z0-9._-]{0,63}$/.test(id || "") || !["counter","notifier","library","native-state","native-queue"].includes(template))
    throw Error("Usage: node sdk/create-addon.mjs <id> [counter|notifier|library|native-state|native-queue]");
const dir = resolve("addons-dev", id);
const api = template.startsWith("native-") ? 12 : 7;
const manifest = {api,runtime:"javascript-v"+api,id,name:id,version:1,permissions:["player.read"],script:""};
let script;
if(template==="counter"){
    manifest.permissions.push("storage.local","ui.pages");
    manifest.pages=[{title:"Dashboard",rows:[{type:"value",label:"Track changes",key:"count"},{type:"action",label:"Reset",key:"reset"}]}];
    script="Spotify.Events.on('trackChanged',()=>Spotify.Storage.set('count',String(Number(Spotify.Storage.get('count')||'0')+1)));\nSpotify.Events.on('pageAction',e=>{if(e.actionKey==='reset')Spotify.Storage.set('count','0');});\n";
}else if(template==="notifier"){
    manifest.permissions.push("notifications.show");
    script="Spotify.Events.on('trackChanged',t=>Spotify.Notifications.toast((t.name||t.uri).slice(0,120)));\n";
}else if(template==="native-state"){
    manifest.permissions.push("native.state","storage.local","ui.pages");
    manifest.pages=[{title:"Playback state",rows:[{type:"action",label:"Refresh state",key:"sample"},{type:"value",label:"Playback",key:"state"},{type:"value",label:"Shuffle",key:"shuffle"}]}];
    script="Spotify.Events.on('pageAction',e=>{if(e.actionKey!=='sample')return;const s=Spotify.Player.nativeState();Spotify.Storage.set('state',s?.playing==null?'Unavailable':s.playing?'Playing':'Not playing');Spotify.Storage.set('shuffle',s?.shuffle==null?'Unavailable':s.shuffle?'On':'Off');});\n";
}else if(template==="native-queue"){
    manifest.permissions.push("native.queue","storage.local","ui.pages");
    manifest.pages=[{title:"Native queue",rows:[{type:"action",label:"Read queue",key:"sample"},{type:"value",label:"Upcoming tracks",key:"count"},{type:"value",label:"Next track",key:"next"}]}];
    script="Spotify.Events.on('pageAction',e=>{if(e.actionKey!=='sample')return;const q=Spotify.Queue.nativeSnapshot();Spotify.Storage.set('count',q?String(q.nextCount)+(q.truncated?' (bounded snapshot)':''):'Unavailable');Spotify.Storage.set('next',q?(q.next.length?q.next[0]||'Unsupported item':'None observed'):'Unavailable');});\n";
}else{
    manifest.permissions.push("library.read","logs.write");
    script="Spotify.Events.on('trackChanged',()=>{const l=Spotify.Library.extended();Spotify.Logs.info(l?String(l.items.length)+' captured library entries':'Library unavailable');});\n";
}
manifest.script=script;
const raw=JSON.stringify(manifest,null,2)+"\n";
const types=manifestTypes(raw); // Validate before creating files.
await mkdir(resolve("addons-dev"),{recursive:true});
await mkdir(dir); // Never overwrite an existing project.
await writeFile(resolve(dir,"addon.json"),raw,{flag:"wx"});
await writeFile(resolve(dir,"spotify.d.ts"),types,{flag:"wx"});
await writeFile(resolve(dir,"jsconfig.json"),JSON.stringify({compilerOptions:{checkJs:true,noEmit:true,target:"ES2020"},files:["spotify.d.ts","index.js"]},null,2)+"\n",{flag:"wx"});
await writeFile(resolve(dir,"index.js"),script,{flag:"wx"});
await writeFile(resolve(dir,"README.md"),"# "+id+"\n\nEdit index.js, run node sdk/pack.mjs addons-dev/"+id+", then node sdk/validate-addon.mjs addons-dev/"+id+"/addon.json. Test your own trusted code with sdk/replay-addon.mjs. The generated spotify.d.ts and jsconfig.json enable permission-aware JavaScript editor checks. After changing permissions or API, generate new declarations to a temporary file using node sdk/target-types.mjs --manifest addons-dev/"+id+"/addon.json <new-output.d.ts> and replace spotify.d.ts. Native snapshots may be unavailable on devices; mock results do not establish real Spotify behavior. Install via an immutable GitHub commit and manually review updates.\n",{flag:"wx"});
console.log("Created "+dir);
