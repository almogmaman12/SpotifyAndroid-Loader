import test from "node:test";
import assert from "node:assert/strict";
import {runInNewContext} from "node:vm";
import {mockProgram} from "./mock-program.mjs";
const event={event:"state",trackChanged:true,uri:"spotify:track:0000000000000000000001",name:"Synthetic",timeline:{state:"playing"},queue:{items:[]}};
function run(api,permissions,script,e=event){return JSON.parse(runInNewContext(mockProgram({api,permissions,script},e,{}),{}, {timeout:1000}));}
test("version and permission restrictions",()=>{
    const p=["player.read","notifications.show"];
    assert.equal(run(1,p,"Spotify.Notifications.toast(String(Spotify.Player.currentTrack().name))").toast,"undefined");
    assert.throws(()=>run(1,p,"Spotify.Storage.get('x')"));
    assert.throws(()=>run(1,p,"Spotify.Events.on('timer',()=>{})"));
    assert.throws(()=>run(2,["player.read"],"Spotify.Player.skipNext()"));
    assert.throws(()=>run(8,["player.read"],"Spotify.Queue.snapshot()"));
    assert.equal(run(8,["player.read","logs.write"],"Spotify.Logs.info(String(Spotify.Player.currentTrack().queue))").log,"undefined");
    assert.equal(run(8,["player.read","queue.read","logs.write"],"Spotify.Logs.info(String(Spotify.Queue.snapshot().items.length))").log,"0");
});
test("native command requests respect event and numeric bounds",()=>{
    const scopes=["player.read","ui.pages","player.transport","player.skip"];
    const result=run(9,scopes,"Spotify.Events.on('trackChanged',()=>Spotify.Player.pause())");
    assert.deepEqual(result.commands,[]);assert.deepEqual(result.ignoredRequests,[["transport","pause"]]);
    assert.deepEqual(run(9,scopes,"Spotify.Events.on('pageAction',()=>Spotify.Player.seek(10000))",{...event,event:"pageAction",trackChanged:false}).commands,[["transport","seek:10000"]]);
    assert.throws(()=>run(9,scopes,"Spotify.Player.seek(-1)"));
});
