import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {validate} from "./validate-addon.mjs";
import {mockProgram} from "./mock-program.mjs";
const p=validate(readFileSync("examples/native-state/addon.json","utf8"));
test("native state is versioned, scoped, read-only and nullable",()=>{
    const sample={uri:"spotify:track:0000000000000000000001",event:"pageAction",trackChanged:false,actionKey:"sample",nativeState:{source:"spotifyContextPlayer",positionMs:1000,durationMs:120000,playing:true,paused:null,buffering:null,shuffle:true,repeatContext:null,repeatTrack:null}};
    const run=(pkg,event)=>JSON.parse(runInNewContext(mockProgram(pkg,event,{}),{}, {timeout:1000}));
    const value=run(p,sample);
    assert.equal(JSON.parse(value.log).shuffle,true);assert.deepEqual(value.commands,[]);
    assert.equal(run(p,{...sample,nativeState:null}).log,"Native snapshot unavailable");
    assert.throws(()=>run({...p,permissions:p.permissions.filter(x=>x!=="native.state")},sample));
    assert.throws(()=>validate(JSON.stringify({...p,api:11,runtime:"javascript-v11"})));
});

test("native queue requires the new scope and explicit page action",()=>{
    const pkg=validate(readFileSync("examples/native-queue/addon.json","utf8"));
    const uri="spotify:track:0000000000000000000001";
    const event={uri,event:"pageAction",trackChanged:false,actionKey:"sample",nativeQueue:{source:"spotifyContextPlayer",current:uri,revision:"1",next:[uri,null],previous:[],nextCount:2,previousCount:0,truncated:false}};
    const run=(p,e)=>JSON.parse(runInNewContext(mockProgram(p,e,{}),{}, {timeout:1000}));
    const result=run(pkg,event);assert.equal(result.storage.status,"Next: 2 / Previous: 0");assert.equal(result.storage.next,uri);assert.deepEqual(result.commands,[]);
    assert.equal(run(pkg,{...event,nativeQueue:null}).storage.status,"Unavailable");
    assert.throws(()=>run({...pkg,permissions:pkg.permissions.filter(x=>x!=="native.queue")},event));
    assert.throws(()=>validate(JSON.stringify({...pkg,permissions:pkg.permissions.filter(x=>x!=="ui.pages")})));
});
