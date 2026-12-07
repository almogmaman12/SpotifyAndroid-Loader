import { readFile } from "node:fs/promises";
import { Script } from "node:vm";
import { parseStrictObject } from "./strict-json.mjs";
import { pathToFileURL } from "node:url";
export function validate(raw){
    const fail=message=>{throw Error(message)};
    if(Buffer.byteLength(raw)>32768)fail("Package exceeds 32 KiB");
    const p=parseStrictObject(raw);
    if(!p||typeof p!=="object"||Array.isArray(p))fail("Expected package object");
    const text=(v,max)=>typeof v==="string"&&v.trim().length>0&&v.length<=max&&!/\p{C}/u.test(v);
    if(!Number.isInteger(p.api)||p.api<1||p.api>22||!(p.runtime==="javascript-v"+p.api||(p.api===1&&p.runtime==="rules-v1")))fail("Unsupported runtime");
    if(typeof p.id!=="string"||!/^[a-z0-9][a-z0-9._-]{0,63}$/.test(p.id||"")||!text(p.name,80)||!Number.isInteger(p.version)||p.version<1||p.version>2147483647)fail("Invalid identity/version");
    const scopes={ "player.read":1,"notifications.show":1,"storage.local":2,"logs.write":2,"player.skip":3,"player.play":4,"playlist.read":4,"library.read":5,"events.timer":5,"library.tracks":6,"volume.read":6,"volume.write":6,"ui.pages":7,"timeline.read":8,"queue.read":8,"player.transport":8,"events.playback":9,"ui.theme":10,"ui.actions":11,"native.state":12,"native.queue":12,"events.nativeState":13,"native.options.write":14,"native.queue.add":14,"native.queue.edit":15,"playlist.add":16,"network.get":17,"native.pages.read":18,"playlist.edit":19,"playlist.create":21,"lyrics.read":22 };
    if(!Array.isArray(p.permissions)||new Set(p.permissions).size!==p.permissions.length||!p.permissions.includes("player.read")||p.permissions.some(x=>typeof x!=="string"||!Object.hasOwn(scopes,x)||scopes[x]>p.api))fail("Invalid permissions");
    if(p.permissions.includes("events.playback")&&!p.permissions.some(x=>x==="timeline.read"||x==="queue.read"))fail("Playback events require timeline.read or queue.read");
    if(p.permissions.includes("player.transport")&&!p.permissions.includes("ui.pages"))fail("Transport requires ui.pages");
    if(p.api===1&&(p.permissions.length!==2||!p.permissions.includes("notifications.show")))fail("API 1 permissions");
    const allowed=["api","runtime","id","name","version","permissions",p.runtime==="rules-v1"?"rule":"script"];
    if(p.api>=3&&Object.hasOwn(p,"settings"))allowed.push("settings");
    if(p.api>=4&&Object.hasOwn(p,"pages"))allowed.push("pages");
    if(p.api>=9&&Object.hasOwn(p,"dependencies"))allowed.push("dependencies");
    if(p.api>=10&&Object.hasOwn(p,"themes"))allowed.push("themes");
    if(p.api>=11&&Object.hasOwn(p,"actions"))allowed.push("actions");
    if(p.api>=17&&Object.hasOwn(p,"resources"))allowed.push("resources");
    if(p.api>=18&&Object.hasOwn(p,"pageReads"))allowed.push("pageReads");
    if(Object.keys(p).length!==allowed.length||allowed.some(k=>!Object.hasOwn(p,k)))fail("Unexpected/missing manifest fields");
    if(p.runtime==="rules-v1"){
        if(!p.rule||Object.keys(p.rule).length!==3||p.rule.event!=="trackChanged"||p.rule.action!=="toast"||!text(p.rule.message,120))fail("Invalid rule");
    }else{
        if(typeof p.script!=="string"||!p.script.trim()||p.script.length>16000)fail("Invalid script");
        new Script("(function(Spotify){'use strict';\n"+p.script+"\n})"); // syntax only, not execution
    }
    if(p.permissions.includes("events.nativeState")&&!p.permissions.includes("native.state"))fail("Native state events require native.state");
    if((p.permissions.includes("native.options.write")||p.permissions.includes("native.queue.add"))&&!p.permissions.includes("ui.pages"))fail("Native write requests require ui.pages");
    if(p.permissions.includes("playlist.add")&&(!p.permissions.includes("playlist.read")||!p.permissions.includes("ui.pages")))fail("Playlist append requires playlist.read and ui.pages");
    if(p.permissions.includes("native.queue.edit")&&(!p.permissions.includes("native.queue")||!p.permissions.includes("ui.pages")))fail("Queue editing requires native.queue and ui.pages");
    if(p.permissions.includes("native.queue")&&!p.permissions.includes("ui.pages"))fail("Native queue requires ui.pages");
    if(p.permissions.includes("ui.theme")!==(p.api>=10&&Object.hasOwn(p,"themes")))fail("Theme contributions require API 10 and ui.theme");
    if(p.permissions.includes("ui.actions")!==(p.api>=11&&Object.hasOwn(p,"actions")))fail("Surface actions require API 11 and ui.actions");
    if(p.actions!==undefined){
        if(!Array.isArray(p.actions)||p.actions.length<1||p.actions.length>4)fail("Provide one to four surface actions");
        const keys=new Set();
        for(const a of p.actions){
            if(!a||Object.keys(a).length!==3||typeof a.key!=="string"||! /^[A-Za-z0-9_.-]{1,48}$/.test(a.key)||keys.has(a.key)||!text(a.label,60)||!["track","artist","playlist","home","nowPlaying",...(p.api>=17?["album"]:[])].includes(a.surface))fail("Invalid surface action");
            keys.add(a.key);
        }
    }
    if(p.themes!==undefined){
        if(!Array.isArray(p.themes)||p.themes.length<1||p.themes.length>3)fail("Provide one to three palettes");
        const names=new Set();
        const lum=hex=>{
            const n=parseInt(hex.slice(1),16),lin=v=>{const s=v/255;return s<=0.04045?s/12.92:((s+0.055)/1.055)**2.4;};
            return 0.2126*lin(n>>16&255)+0.7152*lin(n>>8&255)+0.0722*lin(n&255);
        };
        const contrast=(a,b)=>{const x=lum(a),y=lum(b);return (Math.max(x,y)+0.05)/(Math.min(x,y)+0.05);};
        for(const t of p.themes){
            if(!t||Object.keys(t).length!==4||!text(t.name,48)||names.has(t.name)||["background","surface","accent"].some(k=>typeof t[k]!=="string"||!/^#[a-fA-F0-9]{6}$/.test(t[k])))fail("Invalid theme palette");
            names.add(t.name);
            for(const c of [t.background,t.surface])if(contrast(c,"#ffffff")<4.5||contrast(c,"#b3b3b3")<3||contrast(c,t.accent)<3)fail("Palette contrast too low");
        }
    }
    if(p.dependencies!==undefined){
        if(!Array.isArray(p.dependencies)||p.dependencies.length>4)fail("Invalid dependency count");
        const ids=new Set();
        for(const d of p.dependencies){
            if(!d||Object.keys(d).length!==4||typeof d.id!=="string"||! /^[a-z0-9][a-z0-9._-]{0,63}$/.test(d.id)||d.id===p.id||ids.has(d.id)||typeof d.path!=="string"||d.path.length>256||! /^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.json$/.test(d.path)||!Number.isInteger(d.minVersion)||!Number.isInteger(d.maxVersion)||d.minVersion<1||d.maxVersion<d.minVersion||d.maxVersion>2147483647)fail("Invalid dependency");
            ids.add(d.id);
        }
    }
    if(p.settings!==undefined){
        if(!Array.isArray(p.settings)||p.settings.length>8)fail("Invalid settings");
        const keys=new Set();
        for(const item of p.settings){
            if(!item||typeof item!=="object"||Array.isArray(item)||typeof item.key!=="string"||! /^[A-Za-z0-9_.-]{1,48}$/.test(item.key)||keys.has(item.key)||!text(item.label,80))fail("Invalid setting identity");
            keys.add(item.key);
            const fields=["key","label","type","default"];
            if(Object.hasOwn(item,"section")){if(!text(item.section,40))fail("Invalid setting section");fields.push("section");}
            const v=item.default;
            switch(item.type){
                case "toggle":if(typeof v!=="boolean")fail("Invalid toggle default");break;
                case "text":if(typeof v!=="string"||v.length>120||/\p{C}/u.test(v))fail("Invalid text default");break;
                case "color":if(typeof v!=="string"||!/^#[0-9a-fA-F]{6}$/.test(v))fail("Invalid color default");break;
                case "number":case "slider":
                    fields.push("min","max");
                    if(!Number.isInteger(item.min)||!Number.isInteger(item.max)||item.min< -100000||item.max>100000||item.min>=item.max||item.max-item.min>10000||!Number.isInteger(v)||v<item.min||v>item.max)fail("Invalid numeric setting");
                    break;
                case "select":
                    fields.push("options");
                    if(!Array.isArray(item.options)||item.options.length<2||item.options.length>16||new Set(item.options).size!==item.options.length||item.options.some(x=>!text(x,80))||!item.options.includes(v))fail("Invalid choices or default");
                    break;
                default:fail("Invalid setting type");
            }
            if(Object.keys(item).length!==fields.length||fields.some(k=>!Object.hasOwn(item,k)))fail("Unexpected setting fields");
        }
    }
    if(p.pages!==undefined){
        if(!Array.isArray(p.pages)||p.pages.length>3)fail("Too many pages");
        const titles=new Set(),keys=new Set((p.settings||[]).map(x=>x.key));
        for(const page of p.pages){
            if(!page||typeof page!=="object"||Array.isArray(page)||!text(page.title,60)||titles.has(page.title)||Object.keys(page).length!==2||!Array.isArray(page.rows)||page.rows.length<1||page.rows.length>8)fail("Invalid page");
            titles.add(page.title);
            for(const row of page.rows){
                if(!row||typeof row!=="object"||Array.isArray(row))fail("Invalid page row");
                if(row.type==="info"&&Object.keys(row).length===3&&text(row.label,80)&&text(row.text,240))continue;
                if(row.type==="setting"&&Object.keys(row).length===2&&keys.has(row.key))continue;
                if(p.api>=7&&p.permissions.includes("ui.pages")&&text(row.label,80)&&typeof row.key==="string"&&/^[A-Za-z0-9_.-]{1,48}$/.test(row.key)){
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
    if(p.permissions.includes("network.get")!==(p.api>=17&&Object.hasOwn(p,"resources")))fail("Resources require API 17 and network.get");
    if(p.resources!==undefined){
        if(!p.permissions.includes("ui.pages")||p.permissions.some(x=>["player.skip","player.play","player.transport","volume.write","native.options.write","native.queue.add","native.queue.edit","playlist.add","playlist.edit","playlist.create"].includes(x)))fail("Network requires read-only playback and ui.pages");
        const actions=new Set((p.pages||[]).flatMap(page=>page.rows).filter(r=>r.type==="action").map(r=>r.key)),seen=new Set();
        if(!Array.isArray(p.resources)||p.resources.length<1||p.resources.length>3)fail("One to three HTTPS resources required");
        for(const r of p.resources){
            if(!r||Object.keys(r).length!==2||typeof r.action!=="string"||!actions.has(r.action)||seen.has(r.action)||typeof r.url!=="string"||r.url.length>300)fail("Invalid resource");
            const m=/^https:\/\/([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\.[a-z]{2,63})(\/[A-Za-z0-9_./~-]{1,200})$/.exec(r.url);
            if(!m||m[1].length>253||/\.(local|localhost|internal|home|lan|onion)$/.test(m[1])||m[2].includes("//")||m[2].split("/").some(s=>s==="."||s===".."))fail("Unsupported resource address");
            seen.add(r.action);
        }
    }
    if(p.permissions.includes("native.pages.read")!==(p.api>=18&&Object.hasOwn(p,"pageReads")))fail("Page reads require API 18 and native.pages.read");
    if(p.pageReads!==undefined){
        if(!p.permissions.includes("ui.pages")||!Array.isArray(p.pageReads)||p.pageReads.length<1||p.pageReads.length>3)fail("One to three native page reads required");
        const actions=new Set((p.pages||[]).flatMap(page=>page.rows).filter(r=>r.type==="action").map(r=>r.key)),seen=new Set();
        for(const r of p.pageReads){
            if(!r||Object.keys(r).length!==4||typeof r.action!=="string"||!actions.has(r.action)||seen.has(r.action)||typeof r.offsetKey!=="string"||!Number.isInteger(r.limit)||r.limit<1||r.limit>64)fail("Invalid page read");
            const scope={playlist:"playlist.read",library:"library.read",likedSongs:"library.tracks"}[r.source];
            if(typeof r.source!=="string"||!["playlist","library","likedSongs"].includes(r.source)||!p.permissions.includes(scope))fail("Missing page source scope");
            if((p.resources||[]).some(x=>x.action===r.action))fail("Network and native page actions must be separate");
            if(!(p.settings||[]).some(x=>x.key===r.offsetKey&&["number","slider"].includes(x.type)&&x.min>=0))fail("Offset must reference a nonnegative integer setting");
            seen.add(r.action);
        }
    }
    if(p.permissions.includes("playlist.edit")&&(!p.permissions.includes("playlist.read")||!p.permissions.includes("native.pages.read")||!p.permissions.includes("ui.pages")||!(p.pageReads||[]).some(r=>r.source==="playlist")))fail("Playlist editing requires a declared native playlist page");
    if(p.permissions.includes("lyrics.read")&&(!p.permissions.includes("ui.pages")||!p.permissions.includes("timeline.read")||p.permissions.some(x=>["network.get","player.skip","player.play","player.transport","volume.write","native.options.write","native.queue.add","native.queue.edit","playlist.add","playlist.edit","playlist.create"].includes(x))))fail("Lyrics requires ui.pages, timeline.read and read-only offline scopes");
    if(p.permissions.includes("playlist.create")&&!p.permissions.includes("ui.pages"))fail("Playlist creation requires ui.pages");
    return p;
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const file=process.argv[2];if(!file)throw Error("Usage: node sdk/validate-addon.mjs <addon.json>");
    const pkg=validate(await readFile(file,"utf8"));console.log("Passed basic manifest and JavaScript syntax checks: "+pkg.id+" v"+pkg.version+" (device validation still required)");
}
