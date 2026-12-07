import { mkdir, writeFile } from "node:fs/promises";
import { resolve } from "node:path";
const [id, template="counter"] = process.argv.slice(2);
if (!/^[a-z0-9][a-z0-9._-]{0,63}$/.test(id || "") || !["counter","notifier","library"].includes(template))
    throw Error("Usage: node sdk/create-addon.mjs <id> [counter|notifier|library]");
const dir = resolve("addons-dev", id);
await mkdir(resolve("addons-dev"),{recursive:true});
await mkdir(dir); // Never overwrite an existing project.
const manifest = {api:7,runtime:"javascript-v7",id,name:id,version:1,permissions:["player.read"],script:""};
let script;
if(template==="counter"){
    manifest.permissions.push("storage.local","ui.pages");
    manifest.pages=[{title:"Dashboard",rows:[{type:"value",label:"Track changes",key:"count"},{type:"action",label:"Reset",key:"reset"}]}];
    script="Spotify.Events.on('trackChanged',()=>Spotify.Storage.set('count',String(Number(Spotify.Storage.get('count')||'0')+1)));\nSpotify.Events.on('pageAction',e=>{if(e.actionKey==='reset')Spotify.Storage.set('count','0');});\n";
}else if(template==="notifier"){
    manifest.permissions.push("notifications.show");
    script="Spotify.Events.on('trackChanged',t=>Spotify.Notifications.toast((t.name||t.uri).slice(0,120)));\n";
}else{
    manifest.permissions.push("library.read","logs.write");
    script="Spotify.Events.on('trackChanged',()=>{const l=Spotify.Library.extended();Spotify.Logs.info(l?String(l.items.length)+' captured library entries':'Library unavailable');});\n";
}
manifest.script=script;
await writeFile(resolve(dir,"addon.json"),JSON.stringify(manifest,null,2)+"\n",{flag:"wx"});
await writeFile(resolve(dir,"index.js"),script,{flag:"wx"});
await writeFile(resolve(dir,"README.md"),"# "+id+"\n\nEdit index.js, run node sdk/pack.mjs addons-dev/"+id+", then node sdk/validate-addon.mjs addons-dev/"+id+"/addon.json. Test your own trusted code with sdk/replay-addon.mjs. Install via an immutable GitHub commit and manually review updates.\n",{flag:"wx"});
console.log("Created "+dir);
