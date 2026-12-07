import { readFile } from "node:fs/promises";
import { Script } from "node:vm";
import { pathToFileURL } from "node:url";
export function validate(raw){
    const fail=message=>{throw Error(message)};
    if(Buffer.byteLength(raw)>32768)fail("Package exceeds 32 KiB");
    const p=JSON.parse(raw);
    const text=(v,max)=>typeof v==="string"&&v.trim().length>0&&v.length<=max&&!/\p{C}/u.test(v);
    if(!Number.isInteger(p.api)||p.api<1||p.api>9||!(p.runtime==="javascript-v"+p.api||(p.api===1&&p.runtime==="rules-v1")))fail("Unsupported runtime");
    if(!/^[a-z0-9][a-z0-9._-]{0,63}$/.test(p.id||"")||!text(p.name,80)||!Number.isInteger(p.version)||p.version<1||p.version>2147483647)fail("Invalid identity/version");
    const scopes={ "player.read":1,"notifications.show":1,"storage.local":2,"logs.write":2,"player.skip":3,"player.play":4,"playlist.read":4,"library.read":5,"events.timer":5,"library.tracks":6,"volume.read":6,"volume.write":6,"ui.pages":7,"timeline.read":8,"queue.read":8,"player.transport":8,"events.playback":9 };
    if(!Array.isArray(p.permissions)||new Set(p.permissions).size!==p.permissions.length||!p.permissions.includes("player.read")||p.permissions.some(x=>typeof x!=="string"||!Object.hasOwn(scopes,x)||scopes[x]>p.api))fail("Invalid permissions");
    if(p.permissions.includes("events.playback")&&!p.permissions.some(x=>x==="timeline.read"||x==="queue.read"))fail("Playback events require timeline.read or queue.read");
    if(p.permissions.includes("player.transport")&&!p.permissions.includes("ui.pages"))fail("Transport requires ui.pages");
    if(p.api===1&&(p.permissions.length!==2||!p.permissions.includes("notifications.show")))fail("API 1 permissions");
    const allowed=["api","runtime","id","name","version","permissions",p.runtime==="rules-v1"?"rule":"script"];
    if(p.api>=3&&Object.hasOwn(p,"settings"))allowed.push("settings");
    if(p.api>=4&&Object.hasOwn(p,"pages"))allowed.push("pages");
    if(p.api>=9&&Object.hasOwn(p,"dependencies"))allowed.push("dependencies");
    if(Object.keys(p).length!==allowed.length||allowed.some(k=>!Object.hasOwn(p,k)))fail("Unexpected/missing manifest fields");
    if(p.runtime==="rules-v1"){
        if(!p.rule||Object.keys(p.rule).length!==3||p.rule.event!=="trackChanged"||p.rule.action!=="toast"||!text(p.rule.message,120))fail("Invalid rule");
    }else{
        if(typeof p.script!=="string"||!p.script.trim()||p.script.length>16000)fail("Invalid script");
        new Script("(function(Spotify){'use strict';\n"+p.script+"\n})"); // syntax only, not execution
    }
    if(p.dependencies!==undefined){
        if(!Array.isArray(p.dependencies)||p.dependencies.length>4)fail("Invalid dependency count");
        const ids=new Set();
        for(const d of p.dependencies){
            if(!d||Object.keys(d).length!==4||typeof d.id!=="string"||! /^[a-z0-9][a-z0-9._-]{0,63}$/.test(d.id)||d.id===p.id||ids.has(d.id)||typeof d.path!=="string"||d.path.length>256||! /^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.json$/.test(d.path)||!Number.isInteger(d.minVersion)||!Number.isInteger(d.maxVersion)||d.minVersion<1||d.maxVersion<d.minVersion||d.maxVersion>2147483647)fail("Invalid dependency");
            ids.add(d.id);
        }
    }
    if(p.settings!==undefined&&(!Array.isArray(p.settings)||p.settings.length>8))fail("Invalid settings");
    if(p.pages!==undefined){
        if(!Array.isArray(p.pages)||p.pages.length>3)fail("Too many pages");
        const titles=new Set(),keys=new Set((p.settings||[]).map(x=>x.key));
        for(const page of p.pages){
            if(!text(page.title,60)||titles.has(page.title)||Object.keys(page).length!==2||!Array.isArray(page.rows)||page.rows.length<1||page.rows.length>8)fail("Invalid page");
            titles.add(page.title);
            for(const row of page.rows){
                if(row.type==="info"&&Object.keys(row).length===3&&text(row.label,80)&&text(row.text,240))continue;
                if(row.type==="setting"&&Object.keys(row).length===2&&keys.has(row.key))continue;
                if(p.api>=7&&p.permissions.includes("ui.pages")&&text(row.label,80)&&/^[A-Za-z0-9_.-]{1,48}$/.test(row.key||"")){
                    if(row.type==="action"&&Object.keys(row).length===3)continue;
                    if(p.permissions.includes("storage.local")){
                        if(row.type==="value"&&Object.keys(row).length===3)continue;
                        if(row.type==="progress"&&Object.keys(row).length===4&&Number.isInteger(row.max)&&row.max>=1&&row.max<=1000000)continue;
                    }
                }
                fail("Invalid page row");
            }
        }
    }
    return p;
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const file=process.argv[2];if(!file)throw Error("Usage: node sdk/validate-addon.mjs <addon.json>");
    const pkg=validate(await readFile(file,"utf8"));console.log("Passed basic manifest and JavaScript syntax checks: "+pkg.id+" v"+pkg.version+" (device validation still required)");
}
