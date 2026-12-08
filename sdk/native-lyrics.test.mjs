import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {validate} from "./validate-addon.mjs";
import {mockProgram} from "./mock-program.mjs";
import {manifestTypes,targetTypes} from "./target-types.mjs";
const manifest=readFileSync("examples/native-lyrics/addon.json","utf8");
const p=validate(manifest);
test("native lyrics standalone fixture matches the packaged timing-only script",()=>{
    assert.equal(readFileSync("examples/native-lyrics/index.js","utf8").replace(/\r\n/g,"\n"),JSON.parse(manifest).script);
});
const e={uri:"spotify:track:0000000000000000000001",event:"pageAction",trackChanged:false,actionKey:"inspect",lyricsLine:{source:"spotifyRenderedLyrics",startMs:1000,nextStartMs:3000,positionMs:2000,text:"Synthetic sample line"}};
const run=(pkg,event,storage={})=>JSON.parse(runInNewContext(mockProgram(pkg,event,storage),{}, {timeout:1000}));
test("lyrics line is explicit, scoped and synthetic in the mock",()=>{
    const out=run(p,e,{text:"legacy value"});assert.equal(out.storage.text,undefined);assert.equal(out.storage.start,"1000");assert.equal(out.storage.position,"2000");assert.equal(out.storage.next,"3000");assert.deepEqual(out.commands,[]);
    assert.equal(run(p,{...e,lyricsLine:null},out.storage).storage.start,undefined);
    assert.deepEqual(run(p,{...e,event:"state",trackChanged:true},out.storage).storage,{});
    assert.throws(()=>run({...p,permissions:p.permissions.filter(x=>x!=="lyrics.read")},e));
    assert.match(manifestTypes(JSON.stringify(p)).split("declare const Spotify:")[1],/"currentLine"/);
    assert.doesNotMatch(targetTypes(21),/readonly Lyrics:/);
    for(const scope of ["ui.pages","timeline.read"])assert.throws(()=>validate(JSON.stringify({...p,permissions:p.permissions.filter(x=>x!==scope)})));
    assert.throws(()=>validate(JSON.stringify({...p,permissions:[...p.permissions,"player.skip"]})));
    assert.throws(()=>validate(JSON.stringify({...p,api:21,runtime:"javascript-v21"})));
});
