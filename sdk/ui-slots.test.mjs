import test from "node:test";
import assert from "node:assert/strict";
import {mkdtempSync,readFileSync,writeFileSync,rmSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import {spawnSync} from "node:child_process";
import {runInNewContext} from "node:vm";
import {validate} from "./validate-addon.mjs";
import {targetTypes,manifestTypes} from "./target-types.mjs";
import {mockProgram} from "./mock-program.mjs";

const slot={slot:"nowPlaying.lyrics",title:"Lyrics focus",appearance:"focus",transitionMs:140};
const base={api:23,runtime:"javascript-v23",id:"slot-test",name:"Slot test",version:1,
    permissions:["player.read","ui.pages","timeline.read","lyrics.read","ui.slots"],uiSlots:[slot],
    script:"void 0;"};
const parse=p=>validate(JSON.stringify(p));
const without=(obj,key)=>Object.fromEntries(Object.entries(obj).filter(([entry])=>entry!==key));

test("API 23 opt-in has the exact closed lyrics slot contract and valid boundaries",()=>{
    assert.deepEqual(parse(base).uiSlots,[slot]);
    assert.doesNotThrow(()=>parse({...base,uiSlots:[{...slot,title:"x".repeat(60),appearance:"subtle",transitionMs:0}]}));
    assert.doesNotThrow(()=>parse({...base,uiSlots:[{...slot,transitionMs:300}]}));
    const optOut=without({...base,permissions:["player.read"]},"uiSlots");
    assert.doesNotThrow(()=>parse(optOut));
    assert.doesNotThrow(()=>parse({...optOut,api:22,runtime:"javascript-v22"}));
    assert.throws(()=>parse({...base,api:22,runtime:"javascript-v22"}));
    assert.throws(()=>parse({...base,api:24,runtime:"javascript-v24"}));
    assert.throws(()=>parse({...base,runtime:"javascript-v22"}));
});

test("slot scope cannot be omitted or combined with network or native write scopes",()=>{
    assert.throws(()=>parse(without(base,"uiSlots")));
    for(const scope of ["ui.slots","ui.pages","timeline.read","lyrics.read"]){
        assert.throws(()=>parse({...base,permissions:base.permissions.filter(s=>s!==scope)}));
    }
    for(const scope of ["network.get","player.play","player.transport","volume.write","native.options.write","native.queue.add","playlist.create"]){
        assert.throws(()=>parse({...base,permissions:[...base.permissions,scope]}));
    }
});

test("unknown slot fields and values, duplicate contributions and ambiguous JSON are rejected",()=>{
    const invalid=[
        null,{},[null],[],[slot,slot],
        [{...slot,slot:"home.lyrics"}],[{...slot,title:"a".repeat(61)}],
        [{...slot,title:"   "}],[{...slot,title:"\u00a0"}],[{...slot,title:"Unsafe\u202e"}],
        [{...slot,appearance:"custom"}],[{...slot,transitionMs:-1}],[{...slot,transitionMs:301}],
        [{...slot,transitionMs:0.25}],[{...slot,transitionMs:"140"}], [{...slot,transitionMs:null}],
        [{...slot,html:"<b>text</b>"}],[{...without(slot,"title"),label:"Substitute"}]
    ];
    for(const uiSlots of invalid)assert.throws(()=>parse({...base,uiSlots}), JSON.stringify(uiSlots));
    const raw=JSON.stringify(base).replace('"transitionMs":140','"transitionMs":140,"transitionMs":10');
    assert.throws(()=>validate(raw));
});

test("v23 slot metadata adds no generated capability or mock runtime global",()=>{
    assert.equal(targetTypes(23).replace("javascript-v23","javascript-v22"),targetTypes(22));
    assert.equal(manifestTypes(JSON.stringify(base)),manifestTypes(JSON.stringify(
        without({...base,permissions:base.permissions.filter(x=>x!=="ui.slots")},"uiSlots")
    )));
    const script='if ("UiSlots" in Spotify || "uiSlots" in Spotify || "Slots" in Spotify) throw Error("Unexpected slot API");';
    const output=JSON.parse(runInNewContext(mockProgram(parse({...base,script}),{
        event:"pageAction",actionKey:"sample",uri:"spotify:track:0000000000000000000001"
    },{}),{},{timeout:1000}));
    assert.deepEqual(output.commands,[]);
});

test("SDK pack preserves v23 slot metadata while validating the final package",t=>{
    const folder=mkdtempSync(join(tmpdir(),"loader-ui-slot-"));
    t.after(()=>rmSync(folder,{recursive:true,force:true}));
    const manifest=join(folder,"addon.json");
    writeFileSync(manifest,JSON.stringify(without(base,"script")));
    writeFileSync(join(folder,"index.js"),"void 0;\n");
    const result=spawnSync(process.execPath,["sdk/pack.mjs",folder],{encoding:"utf8",timeout:15000});
    assert.equal(result.status,0,result.stderr);
    assert.deepEqual(validate(readFileSync(manifest,"utf8")).uiSlots,[slot]);
});

test("style-only mode needs no lyrics access and does not grant synced mode", () => {
    const permissions=["player.read","ui.pages","ui.slots"];
    const style={...slot,mode:"style"};
    assert.doesNotThrow(()=>parse({...base,permissions,uiSlots:[style]}));
    assert.throws(()=>parse({...base,permissions,uiSlots:[slot]}));
    assert.throws(()=>parse({...base,permissions,uiSlots:[{...style,mode:"synced"}]}));
    assert.throws(()=>parse({...base,permissions,uiSlots:[{...style,mode:null}]}));
    assert.throws(()=>parse({...base,permissions:["player.read","ui.slots"],uiSlots:[style]}));
});

test("the inline card and fullscreen views support independent style-only recipes", () => {
    const permissions=["player.read","ui.pages","ui.slots"];
    const inline={...slot,slot:"nowPlaying.lyrics.inline",mode:"style"};
    const fullscreen={...slot,slot:"nowPlaying.lyrics.fullscreen",mode:"style"};
    assert.doesNotThrow(()=>parse({...base,permissions,uiSlots:[inline]}));
    assert.doesNotThrow(()=>parse({...base,permissions,uiSlots:[fullscreen]}));
    assert.doesNotThrow(()=>parse({...base,permissions,uiSlots:[inline,fullscreen]}));
    assert.throws(()=>parse({...base,permissions,uiSlots:[fullscreen,{...slot,mode:"style"}]}));
    assert.throws(()=>parse({...base,permissions,uiSlots:[inline,slot]}));
});
