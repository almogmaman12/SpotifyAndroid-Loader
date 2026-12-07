const $=id=>document.getElementById(id);
let pkg=null,storage={},index=0,worker=null,deadline=null,epoch=0;
const status=s=>$("status").textContent=s;
const controls=()=>{for(const id of ["track","startup","timer"])$(id).disabled=!pkg||!!worker||(id!=="track"&&pkg.api<5)||(id==="timer"&&!pkg?.permissions.includes("events.timer"));};
function stop(){epoch++;if(worker)worker.terminate();worker=null;clearTimeout(deadline);controls();}
function reset(){stop();pkg=null;storage={};index=0;$("page").replaceChildren();$("output").textContent="No event executed.";controls();status("No package loaded.");}
function parse(){
    const raw=$("manifest").value;
    if(new TextEncoder().encode(raw).length>32768)throw Error("Maximum package size: 32 KiB");
    const p=JSON.parse(raw);
    if(!Number.isInteger(p.api)||p.api<1||p.api>9||p.runtime!=="javascript-v"+p.api||typeof p.script!=="string"||!p.script.trim()||p.script.length>16000||typeof p.name!=="string"||p.name.length>80||!Array.isArray(p.permissions)||!p.permissions.includes("player.read"))throw Error("Invalid JavaScript package. Use SDK validator for full validation.");
    if(p.pages!==undefined&&(!Array.isArray(p.pages)||p.pages.length>3||p.pages.some(x=>!x||typeof x.title!=="string"||!Array.isArray(x.rows)||x.rows.length>8)))throw Error("Invalid page structure");
    if(p.settings!==undefined&&(!Array.isArray(p.settings)||p.settings.length>8))throw Error("Invalid settings");
    return p;
}
function node(tag,text,cls){const n=document.createElement(tag);if(text!==undefined)n.textContent=String(text);if(cls)n.className=cls;return n;}
function render(){
    const root=$("page");root.replaceChildren();if(!pkg)return;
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
    if(pkg.permissions.includes("timeline.read"))track.timeline={positionMs:12000,durationMs:180000,state:"playing",local:true,actions:["pause","resume","previous","seek"],source:"androidMediaSession"};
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
