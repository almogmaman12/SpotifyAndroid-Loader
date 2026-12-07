import test from "node:test";
import assert from "node:assert/strict";
import { validate } from "./validate-addon.mjs";
import { spawnSync } from "node:child_process";
import { readFileSync } from "node:fs";
const path="examples/dynamic-page/addon.json";
test("valid dynamic package and permission guard",()=>{
    const raw=readFileSync(path,"utf8");
    const p=validate(raw);assert.equal(p.api,7);
    p.permissions=p.permissions.filter(x=>x!=="ui.pages");
    assert.throws(()=>validate(JSON.stringify(p)));
});
test("local replay resets counter and requires explicit trust",()=>{
    const refused=spawnSync(process.execPath,["sdk/replay-addon.mjs",path],{encoding:"utf8"});assert.notEqual(refused.status,0);
    const result=spawnSync(process.execPath,["sdk/replay-addon.mjs",path,"--trusted-local-code"],{encoding:"utf8",timeout:10000});
    assert.equal(result.status,0,result.stderr);
    const output=JSON.parse(result.stdout);assert.equal(output.simulation,true);assert.equal(output.outputs[1].storage.count,"2");assert.equal(output.outputs[2].storage.count,"0");
});
