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
