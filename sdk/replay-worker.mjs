// Development simulation only, NOT a security boundary. Called only for trusted local scripts.
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { mockProgram } from "./mock-program.mjs";
const {pkg:p,scenario}=JSON.parse(readFileSync(0,"utf8"));
const uri="spotify:track:0000000000000000000001";
const fixtures=[{event:"state",trackChanged:true,name:"Example song",uri},{event:"state",trackChanged:true,name:"Second song",uri:"spotify:track:0000000000000000000002"}];
if(p.api>=7&&p.permissions.includes("ui.pages")){
    const action=p.pages?.flatMap(x=>x.rows).find(x=>x.type==="action");
    if(action)fixtures.push({event:"pageAction",actionKey:action.key,trackChanged:false,uri});
}
if(p.api>=11&&p.permissions.includes("ui.actions")&&p.actions?.length){
    const action=p.actions[0],targetUri=action.surface==="home"?"":action.surface==="playlist"?"spotify:playlist:0000000000000000000001":action.surface==="artist"?"spotify:artist:0000000000000000000001":uri;
    fixtures.push({event:"surfaceAction",trackChanged:false,uri,actionKey:action.key,surface:action.surface,targetUri});
}
let data=scenario?.initialStorage||{};const outputs=[];
for(const event of scenario?.events||fixtures){
    const program=mockProgram(p,event,data);
    const output=JSON.parse(runInNewContext(program,Object.create(null),{timeout:1000,contextCodeGeneration:{strings:false,wasm:false}}));
    data=output.storage;outputs.push({event:event.event,...(scenario?{actionKey:event.actionKey??null}:{}),...output});
}
console.log(JSON.stringify({simulation:true,warning:"Mock fixtures; no real Spotify commands executed. Not a replacement for Android sandbox or device tests.",outputs},null,2));
