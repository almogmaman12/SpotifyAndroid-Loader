import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {validate} from "./validate-addon.mjs";
import {mockProgram} from "./mock-program.mjs";
import {validateScenario} from "./replay-scenario.mjs";
const p=validate(readFileSync("examples/native-option-events/addon.json","utf8"));
const event={uri:"spotify:track:0000000000000000000001",event:"nativeStateChanged",trackChanged:false,nativeState:{playing:false,paused:true,shuffle:false}};
test("native option events require API 13 and both scopes, remain read-only",()=>{
    const run=(pkg,e)=>JSON.parse(runInNewContext(mockProgram(pkg,e,{}),{}, {timeout:1000}));
    const value=run(p,event);assert.equal(JSON.parse(value.log).paused,true);assert.deepEqual(value.commands,[]);
    assert.equal(run(p,{...event,event:"state"}).log,"");
    assert.throws(()=>run({...p,permissions:p.permissions.filter(x=>x!=="events.nativeState")},event));
    assert.throws(()=>validate(JSON.stringify({...p,permissions:p.permissions.filter(x=>x!=="native.state")})));
    assert.throws(()=>validate(JSON.stringify({...p,api:12,runtime:"javascript-v12"})));
    assert.equal(validateScenario(JSON.stringify({events:[event]}),p).events[0].event,"nativeStateChanged");
});
