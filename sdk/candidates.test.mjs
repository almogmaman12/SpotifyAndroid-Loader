import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { validate } from "./validate-addon.mjs";
import { mockProgram } from "./mock-program.mjs";
const load=id=>validate(readFileSync("addons/"+id+"/addon.json","utf8"));
const run=(p,event,storage={})=>JSON.parse(runInNewContext(mockProgram(p,event,storage),{}, {timeout:1000}));
const track={uri:"spotify:track:0000000000000000000001",name:"Example song",artist:"Example artist"};
test("bookmark saves only after explicit action and clears on request",()=>{
    const p=load("track-bookmark");
    assert.deepEqual(run(p,{...track,event:"state",trackChanged:true}).storage,{});
    const result=run(p,{...track,event:"pageAction",actionKey:"save",trackChanged:false});
    assert.equal(result.storage.uri,track.uri);assert.equal(result.storage.song,track.name);
    assert.deepEqual(result.commands,[]);
    assert.deepEqual(run(p,{...track,event:"pageAction",actionKey:"clear",trackChanged:false},result.storage).storage,{});
});
test("playlist progress respects unknown positions and never sends playback commands",()=>{
    const p=load("playlist-progress");
    const event={...track,event:"state",trackChanged:true,playlist:{uri:"spotify:playlist:0000000000000000000001",position:3,total:10,positionStatus:"unique"}};
    const result=run(p,event);
    assert.equal(result.storage.percent,"30");assert.equal(result.storage.position,"3 / 10 playable tracks");
    const ambiguous=run(p,{...event,playlist:{...event.playlist,position:null,positionStatus:"ambiguous"}},result.storage);
    assert.equal(ambiguous.storage.percent,"");assert.match(ambiguous.storage.position,/ambiguous/);
    const noList=run(p,{...event,playlist:null},ambiguous.storage);
    assert.equal(noList.storage.percent,"");assert.deepEqual(noList.commands,[]);
});
