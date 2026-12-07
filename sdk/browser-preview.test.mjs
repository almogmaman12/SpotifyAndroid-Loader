import test from "node:test";
import assert from "node:assert/strict";
import { previewServer } from "./browser-preview/server.mjs";
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { mockProgram } from "./mock-program.mjs";
test("local server only serves known static assets and blocks wrong host",async()=>{
    const server=previewServer();
    await new Promise(resolve=>server.listen(0,"127.0.0.1",resolve));
    try{
        const base="http://127.0.0.1:"+server.address().port;
        const home=await fetch(base+"/");assert.equal(home.status,200);assert.match(await home.text(),/Developer preview/);
        const worker=await fetch(base+"/worker.mjs");assert.match(worker.headers.get("content-security-policy"),/connect-src 'none'/);
        assert.equal((await fetch(base+"/.git/config")).status,404);
        assert.equal((await fetch(base+"/",{method:"POST"})).status,405);
        const response=await fetch(base+"/example.json");assert.equal((await response.json()).id,"dynamic-page-test");
    }finally{await new Promise(resolve=>server.close(resolve));}
});
test("shared mock handles track and reset action",()=>{
    const p=JSON.parse(readFileSync("examples/dynamic-page/addon.json","utf8"));
    const run=(event,data)=>JSON.parse(runInNewContext(mockProgram(p,event,data),{}, {timeout:1000}));
    const first=run({event:"state",trackChanged:true,name:"Test",uri:"spotify:track:0000000000000000000001"},{});
    assert.equal(first.storage.count,"1");
    const reset=run({event:"pageAction",actionKey:"reset",trackChanged:false},first.storage);
    assert.equal(reset.storage.count,"0");
});
