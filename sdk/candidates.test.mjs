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

test("playback inspector is read-only, manually sampled, and clears stale snapshots",()=>{
    const p=load("playback-inspector");
    assert.equal(p.script,readFileSync("addons/playback-inspector/index.js","utf8"));
    assert.deepEqual(p.permissions,["player.read","native.state","native.queue","storage.local","ui.pages"]);
    const event={...track,event:"pageAction",trackChanged:false,actionKey:"sampleState",nativeState:{source:"spotifyContextPlayer",positionMs:65000,durationMs:130000,playing:true,paused:false,buffering:false,shuffle:false,repeatContext:true,repeatTrack:false}};
    const s=run(p,event);
    assert.equal(s.storage.state,"Playing");
    assert.equal(s.storage.time,"1:05 / 2:10");
    assert.equal(s.storage.progress,"50");
    assert.equal(s.storage.shuffle,"Off");
    assert.equal(s.storage.repeat,"Context");
    const unknown=run(p,{...event,nativeState:null},s.storage);
    assert.equal(unknown.storage.state,"Unavailable");
    assert.equal(unknown.storage.progress,"");
    assert.equal(unknown.storage.shuffle,"Unavailable");
    assert.equal(unknown.storage.repeat,"Unavailable");
    const partial=run(p,{...event,nativeState:{...event.nativeState,positionMs:140000,repeatTrack:null}},s.storage);
    assert.equal(partial.storage.progress,"");
    assert.equal(partial.storage.repeat,"Unavailable");
    const queue={source:"spotifyContextPlayer",current:track.uri,revision:"9007199254740993",next:[track.uri,null],previous:[],nextCount:65,previousCount:0,truncated:true};
    const q=run(p,{...event,actionKey:"sampleQueue",nativeQueue:queue},s.storage);
    assert.equal(q.storage.counts,"65 upcoming / 0 previous (bounded)");
    assert.equal(q.storage.next1,track.uri);
    assert.equal(q.storage.next2,"Unsupported item");
    assert.equal(q.storage.next3,"Not in captured snapshot");
    assert.equal(q.storage.revision,queue.revision);
    assert.equal(q.storage.progress,"50");
    const mismatched=run(p,{...event,actionKey:"sampleQueue",nativeQueue:{...queue,current:"spotify:track:0000000000000000000002"}},q.storage);
    assert.equal(mismatched.storage.next1,"Unavailable");
    assert.equal(mismatched.storage.revision,"Unavailable");
    for(const e of [{...track,event:"state",trackChanged:true},{...track,event:"state",trackChanged:false,occurrenceChanged:true},{...track,event:"state",trackChanged:false,contextChanged:true},{...event,actionKey:"clear"}]){
        const cleared=run(p,e,q.storage);
        assert.deepEqual(cleared.storage,{});
        assert.deepEqual(cleared.commands,[]);
    }
    const ignored=run(p,{...event,event:"timer",actionKey:"sampleQueue",nativeQueue:queue},q.storage);
    assert.deepEqual(ignored.storage,q.storage);
    for(const result of [s,unknown,partial,q,mismatched,ignored])assert.deepEqual(result.commands,[]);
});

test("queue manager requires matching reviewed occurrence and explicit action",()=>{
    const p=load("queue-manager");
    assert.equal(p.script,readFileSync("addons/queue-manager/index.js","utf8"));
    const uri="spotify:track:0000000000000000000002",rev="9007199254740993";
    const event={...track,event:"pageAction",trackChanged:false,trackUid:"occurrence",contextUri:"spotify:playlist:0000000000000000000001",nativeQueue:{current:track.uri,revision:rev,next:[uri,track.uri],previous:[],nextCount:2,previousCount:0,truncated:false}};
    const reviewed=run(p,{...event,actionKey:"inspect"});
    assert.equal(reviewed.storage.reviewUri,uri);assert.equal(reviewed.storage.revision,rev);
    assert.deepEqual(reviewed.commands,[]);
    const removed=run(p,{...event,actionKey:"remove"},reviewed.storage);
    assert.deepEqual(removed.commands,[["transport","queueRemove:"+rev+":0:"+uri]]);
    assert.equal(removed.storage.reviewUri,undefined);
    assert.deepEqual(run(p,{...event,actionKey:"remove"},removed.storage).commands,[]);
    assert.deepEqual(run(p,{...event,actionKey:"move"},reviewed.storage).commands,[["transport","queueMove:"+rev+":0:1:"+uri]]);
    assert.deepEqual(run(p,{...event,actionKey:"remove",trackUid:"new"},reviewed.storage).commands,[]);
    assert.deepEqual(run(p,{...event,actionKey:"remove",contextUri:"other"},reviewed.storage).commands,[]);
    assert.deepEqual(run(p,{...event,event:"state",occurrenceChanged:true},reviewed.storage).commands,[]);
    assert.equal(run(p,{...event,actionKey:"inspect",nativeQueue:{...event.nativeQueue,truncated:true}},reviewed.storage).storage.reviewUri,undefined);
    assert.equal(run(p,{...event,actionKey:"inspect",nativeQueue:null},reviewed.storage).storage.reviewUri,undefined);
    const changed={...p,settings:p.settings.map(s=>s.key==="from"?{...s,default:2}:s)};
    assert.deepEqual(run(changed,{...event,actionKey:"remove"},reviewed.storage).commands,[]);
});
