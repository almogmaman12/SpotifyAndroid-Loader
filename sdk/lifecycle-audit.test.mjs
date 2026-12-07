import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {validate} from "./validate-addon.mjs";
import {mockProgram} from "./mock-program.mjs";

const root="examples/lifecycle-audit/";
const fixture=validate(readFileSync(root+"addon.json","utf8"));
const event={uri:"spotify:track:0000000000000000000001",trackChanged:false};
function run(actionKey, marker, storage={}, kind="pageAction"){
    const pkg={...fixture, settings:fixture.settings.map(x=>({...x,default:marker}))};
    return JSON.parse(runInNewContext(mockProgram(pkg,{...event,event:kind,actionKey},storage),{}, {timeout:1000}));
}

test("disposable lifecycle fixture makes only explicit bounded local writes",()=>{
    assert.equal(fixture.script,readFileSync(root+"index.js","utf8"));
    assert.deepEqual(fixture.permissions,["player.read","storage.local","ui.pages"]);
    const starting={unrelated:"keep"};
    const saved=run("saveMarker","  scoped-before  ",starting);
    assert.deepEqual(saved.storage,{...starting,savedMarker:"scoped-before"});
    for(const result of [saved,run("saveMarker","unsafe marker",saved.storage),
        run("saveMarker","x".repeat(25),saved.storage),run("saveMarker","other",saved.storage,"startup"),
        run("unknown","other",saved.storage)]){
        assert.deepEqual(result.storage,{...starting,savedMarker:"scoped-before"});
        assert.deepEqual(result.commands,[]);
        assert.deepEqual(result.ignoredRequests,[]);
        assert.equal(result.log,"");
    }
    assert.deepEqual(run("clearMarker","still local",saved.storage).storage,starting);
});
