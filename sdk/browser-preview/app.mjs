import { MAX_ADDON_API, validateUiSlots } from "./manifest-contract.mjs";
import { parseStrictObject } from "./strict-json.mjs";

const $=id=>document.getElementById(id);
let pkg=null,storage={},index=0,worker=null,deadline=null,epoch=0;
const status=s=>$("status").textContent=s;
const controls=()=>{for(const id of ["track","startup","timer","nativeStateChanged"])$(id).disabled=!pkg||!!worker||(id!=="track"&&pkg.api<5)||(id==="timer"&&!pkg?.permissions.includes("events.timer"))||(id==="nativeStateChanged"&&(pkg?.api<13||!pkg?.permissions.includes("events.nativeState")||!pkg?.permissions.includes("native.state")));};
function stop(){epoch++;if(worker)worker.terminate();worker=null;clearTimeout(deadline);controls();}
function reset(){stop();pkg=null;storage={};index=0;$("page").replaceChildren();$("output").textContent="No event executed.";controls();status("No package loaded.");}
function parse(){
    const raw=$("manifest").value;
    if(new TextEncoder().encode(raw).length>32768)throw Error("Maximum package size: 32 KiB");
    const p=parseStrictObject(raw);
    if(!Number.isInteger(p.api)||p.api<1||p.api>MAX_ADDON_API||p.runtime!=="javascript-v"+p.api||typeof p.script!=="string"||!p.script.trim()||p.script.length>16000||typeof p.name!=="string"||p.name.length>80||!Array.isArray(p.permissions)||!p.permissions.includes("player.read"))throw Error("Invalid JavaScript package. Use SDK validator for full validation.");
    validateUiSlots(p);
    if(p.pages!==undefined&&(!Array.isArray(p.pages)||p.pages.length>3||p.pages.some(x=>!x||typeof x.title!=="string"||!Array.isArray(x.rows)||x.rows.length>8)))throw Error("Invalid page structure");
    if(p.actions!==undefined&&(!Array.isArray(p.actions)||p.actions.length>4||p.actions.some(x=>!x||typeof x.key!=="string"||typeof x.label!=="string"||!["track","artist","playlist","home","nowPlaying",...(p.api>=17?["album"]:[])].includes(x.surface))))throw Error("Invalid surface action");
    if(p.settings!==undefined&&(!Array.isArray(p.settings)||p.settings.length>8))throw Error("Invalid settings");
    return p;
}
function node(tag,text,cls){const n=document.createElement(tag);if(text!==undefined)n.textContent=String(text);if(cls)n.className=cls;return n;}
function render(){
    const root=$("page");root.replaceChildren();if(!pkg)return;
    if(pkg.api>=11&&pkg.permissions.includes("ui.actions")&&pkg.actions?.length){
        const panel=node("article",undefined,"mockpage");panel.append(node("h2","Native surface actions (simulated)"));
        for(const action of pkg.actions){const b=node("button",action.surface+" · "+action.label);b.disabled=!!worker;b.addEventListener("click",()=>run("surfaceAction",action.key));panel.append(b);}
        root.append(panel);
    }
    for(const page of pkg.pages||[]){
        const block=node("article",undefined,"mockpage");block.append(node("h2",page.title));
        for(const row of page.rows){
            if(!row||typeof row.type!=="string")continue;
            const el=node("div",undefined,"row");
            if(row.type==="action"&&pkg.api>=7&&pkg.permissions.includes("ui.pages")){
                const button=node("button",row.label);button.disabled=!!worker;button.addEventListener("click",()=>run("pageAction",String(row.key)));el.append(button);
            }else{
                el.append(node("strong",row.label||row.key||"Setting"));
                if(row.type==="info")el.append(node("p",row.text));
                else if(row.type==="setting"){const setting=(pkg.settings||[]).find(x=>x.key===row.key);el.append(node("p",setting?String(setting.default):"Unavailable"));}
                else if(row.type==="value"||row.type==="progress"){
                    const allowed=pkg.permissions.includes("ui.pages")&&pkg.permissions.includes("storage.local");
                    const value=allowed&&Object.hasOwn(storage,row.key)?storage[row.key]:"Unavailable";
                    el.append(node("p",value));
                    if(row.type==="progress"&&Number.isInteger(row.max)&&row.max>0&&row.max<=1000000){
                        const n=Number(value);const bar=node("progress");bar.max=row.max;bar.value=Number.isFinite(n)&&n>=0&&n<=row.max?n:0;bar.setAttribute("aria-label",String(row.label));el.append(bar);
                    }
                }
            }
            block.append(el);
        }
        root.append(block);
    }
}
function fixture(event,key){
    const count=Math.max(1,index);
    const uri="spotify:track:"+String(count).padStart(22,"0");
    const track={event,uri,name:"Example song "+count,artist:"Example artist",album:"Example album",trackChanged:event==="state",contextChanged:false,contextUri:"spotify:playlist:0000000000000000000001"};
    if(key!==undefined)track.actionKey=key;
    if(event==="surfaceAction"){
        const action=pkg.actions.find(a=>a.key===key);if(!action)throw Error("Undeclared action");
        track.surface=action.surface;track.targetUri=action.surface==="home"?"":action.surface==="artist"?"spotify:artist:0000000000000000000001":action.surface==="playlist"?track.contextUri:action.surface==="album"?"spotify:album:0000000000000000000001":uri;
    }
    if(pkg.api>=12&&pkg.permissions.includes("native.state"))track.nativeState={source:"spotifyContextPlayer",positionMs:12000,durationMs:180000,playing:event!=="nativeStateChanged",paused:event==="nativeStateChanged",buffering:false,shuffle:true,repeatContext:null,repeatTrack:false};
    if(pkg.api>=18&&pkg.permissions.includes("native.pages.read")&&event==="pageAction"){
        const read=(pkg.pageReads||[]).find(r=>r.action===key),offset=read?pkg.settings?.find(s=>s.key===read.offsetKey)?.default:null;
        if(read&&Number.isInteger(offset)&&offset>=0&&offset<=100000){const kind=read.source==="library"?"album":"track";track.nativeListPage={source:read.source,uri:read.source==="playlist"?track.contextUri:null,offset,limit:read.limit,total:offset+1,nextOffset:null,items:[{uri:"spotify:"+kind+":0000000000000000000001",kind,name:null,...(pkg.api>=19&&pkg.permissions.includes("playlist.edit")&&read.source==="playlist"?{editToken:"0".repeat(64)}:{})}]};}
    }
    if(pkg.api>=22&&pkg.permissions.includes("lyrics.read")&&event==="pageAction")track.lyricsLine={source:"spotifyRenderedLyrics",startMs:1000,nextStartMs:3000,positionMs:2000,text:"Synthetic sample line"};
    if(pkg.api>=17&&pkg.permissions.includes("network.get")&&event==="pageAction")track.networkResponse='{"preview":true}';
    if(pkg.api>=12&&pkg.permissions.includes("native.queue")&&event==="pageAction")track.nativeQueue={source:"spotifyContextPlayer",current:uri,revision:"1",next:["spotify:track:0000000000000000000002"],previous:[],nextCount:1,previousCount:0,truncated:false};
    if(pkg.permissions.includes("timeline.read"))track.timeline={positionMs:12000,durationMs:180000,state:"playing",local:true,actions:["pause","resume","previous","seek"],source:"androidMediaSession"};
    if(pkg.permissions.includes("volume.read"))track.volume={current:5,min:0,max:15,fixed:false,scope:"androidMedia"};
    if(pkg.permissions.includes("queue.read"))track.queue={items:[{uri,title:track.name,artist:track.artist,active:true}],total:1,truncated:false,source:"androidMediaSession"};
    if(pkg.permissions.includes("library.read")){track.library={items:[],loading:false,limit:64};track.extendedLibrary={items:[],loading:false,limit:256,scanned:0,total:0,complete:true};}
    if(pkg.permissions.includes("library.tracks"))track.likedTracks={tracks:[],total:0,complete:true};
    return track;
}
function run(event,key){
    if(!pkg||worker||!$("trust").checked){status("Load trusted local code first.");return;}
    if(event==="state")index=index%999+1;
    const ticket=++epoch;
    worker=new Worker("/worker.mjs",{type:"module"});
    controls();render();status("Running simulated "+event+"…");
    const finish=(message)=>{if(ticket!==epoch)return;stop();render();status(message);};
    deadline=setTimeout(()=>finish("Simulation timed out; worker terminated."),2000);
    worker.onerror=()=>finish("Worker failed.");
    worker.onmessage=({data})=>{
        if(ticket!==epoch)return;
        try{
            if(!data?.ok)throw Error(data?.error||"Simulation failed");
            const result=data.value;
            if(!result||typeof result!=="object"||!result.storage||typeof result.storage!=="object"||Array.isArray(result.storage))throw Error("Invalid output");
            const entries=Object.entries(result.storage);
            if(entries.length>32||new TextEncoder().encode(JSON.stringify(result.storage)).length>8192||entries.some(([k,v])=>!/^[A-Za-z0-9_.-]{1,48}$/.test(k)||typeof v!=="string"||v.length>512))throw Error("Invalid mock storage");
            if(entries.length&&!pkg.permissions.includes("storage.local"))throw Error("Storage permission denied");
            const out=JSON.stringify({simulation:true,event,...result},null,2);
            if(out.length>20000)throw Error("Output too large");
            storage=Object.fromEntries(entries);$("output").textContent=out;finish("Simulation complete. No native commands executed.");
        }catch(e){finish(String(e.message||e).slice(0,240));}
    };
    worker.postMessage({pkg,event:fixture(event,key),storage});
}
$("file").addEventListener("change",async()=>{
    reset();$("trust").checked=false;
    const f=$("file").files[0];if(!f)return;
    if(f.size>32768){status("File exceeds 32 KiB");return;}
    $("manifest").value=await f.text();status("Package loaded into editor, not executed.");
});
$("example").addEventListener("click",async()=>{
    reset();$("trust").checked=false;
    try{const r=await fetch("/example.json");if(!r.ok)throw Error();$("manifest").value=await r.text();status("Example loaded into editor, not executed.");}catch{status("Example unavailable.");}
});
$("load").addEventListener("click",()=>{
    if(!$("trust").checked){status("Confirm you trust this local code.");return;}
    try{const p=parse();reset();pkg=p;render();controls();status("Loaded "+p.name+" (mock API "+p.api+"). Choose an event. Dependencies are not resolved in this mock.");}catch(e){status(e.message);}
});
$("clear").addEventListener("click",reset);
$("manifest").addEventListener("input",()=>{reset();$("trust").checked=false;});
$("trust").addEventListener("change",()=>{if(!$("trust").checked)reset();});
$("track").addEventListener("click",()=>run("state"));
$("startup").addEventListener("click",()=>run("startup"));
$("timer").addEventListener("click",()=>run("timer"));
$("nativeStateChanged").addEventListener("click",()=>run("nativeStateChanged"));


// User-selected file only. No directory access, uploads, background execution or device connection.
let watched=null,watchEpoch=0,watchTimer=null,lastWatchedText=null,watchBusy=false;
const watchStatus=message=>$("watchstatus").textContent=message;
function stopWatch(){
    watchEpoch++;watched=null;lastWatchedText=null;clearTimeout(watchTimer);
    $("unwatch").disabled=true;
    watchStatus("File watching stopped.");
}
async function pollFile(ticket){
    if(ticket!==watchEpoch||!watched)return;
    if(!document.hidden&&!watchBusy){
        watchBusy=true;
        try{
            const file=await watched.getFile();
            if(ticket!==watchEpoch)return;
            if(file.size>32768)throw Error("Watched file exceeds 32 KiB");
            const raw=await file.text();
            if(ticket!==watchEpoch)return;
            if(raw!==lastWatchedText){
                lastWatchedText=raw;
                reset();$("trust").checked=false;$("manifest").value=raw;
                status("Local file changed. Review the new code and confirm trust before loading.");
                watchStatus("Watching "+file.name+" · editor refreshed");
            }
        }catch(e){
            if(ticket===watchEpoch){stopWatch();watchStatus("Watch stopped: "+String(e.message||e).slice(0,160));}
        }finally{watchBusy=false;}
    }
    if(ticket===watchEpoch&&watched)watchTimer=setTimeout(()=>pollFile(ticket),1200);
}
$("watch").addEventListener("click",async()=>{
    if(typeof window.showOpenFilePicker!=="function"){watchStatus("File watching is not supported in this browser. Use Open addon.json to reload manually.");return;}
    stopWatch();const ticket=watchEpoch;
    try{
        const handles=await window.showOpenFilePicker({multiple:false,types:[{description:"Add-on package",accept:{"application/json":[".json"]}}]});
        if(ticket!==watchEpoch||!handles.length)return;
        watched=handles[0];$("unwatch").disabled=false;await pollFile(ticket);
    }catch(e){if(ticket===watchEpoch)watchStatus(e.name==="AbortError"?"No file selected.":"Cannot watch this file.");}
});
$("unwatch").addEventListener("click",stopWatch);
$("file").addEventListener("change",stopWatch);
$("example").addEventListener("click",stopWatch);
window.addEventListener("pagehide",stopWatch);
