import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {validate} from "./validate-addon.mjs";
import {mockProgram} from "./mock-program.mjs";
const raw=readFileSync("examples/native-actions/addon.json","utf8");
test("surface event and selected target work only in API 11 with scope",()=>{
    const p=validate(raw),target="spotify:playlist:0000000000000000000001";
    const event={event:"surfaceAction",trackChanged:false,uri:"",actionKey:"playlist",surface:"playlist",targetUri:target};
    const run=p=>JSON.parse(runInNewContext(mockProgram(p,event,{}),{}, {timeout:1000}));
    const result=run(p);
    assert.equal(result.storage.last,"playlist: "+target);assert.deepEqual(result.commands,[]);
    assert.throws(()=>run({...p,api:10}));
    assert.throws(()=>validate(JSON.stringify({...p,permissions:p.permissions.filter(x=>x!=="ui.actions")})));
    assert.throws(()=>validate(JSON.stringify({...p,actions:[...p.actions,p.actions[0]]})));
    const transport={...p,permissions:[...p.permissions,"player.transport"],script:"Spotify.Events.on('surfaceAction',()=>Spotify.Player.pause());"};
    assert.deepEqual(run(transport).commands,[]);assert.deepEqual(run(transport).ignoredRequests,[["transport","pause"]]);
});

test("album actions require API 17 and preserve the selected album URI",()=>{
    const pkg={api:17,runtime:"javascript-v17",id:"album-test",name:"Album test",version:1,permissions:["player.read","ui.actions","storage.local"],actions:[{key:"album",surface:"album",label:"Save album"}],script:"Spotify.Events.on('surfaceAction',t=>Spotify.Storage.set('album',t.targetUri));"};
    const p=validate(JSON.stringify(pkg)),targetUri="spotify:album:0000000000000000000001";
    const out=JSON.parse(runInNewContext(mockProgram(p,{uri:"",event:"surfaceAction",trackChanged:false,actionKey:"album",surface:"album",targetUri},{}),{}, {timeout:1000}));
    assert.equal(out.storage.album,targetUri);assert.deepEqual(out.commands,[]);
    assert.throws(()=>validate(JSON.stringify({...pkg,api:16,runtime:"javascript-v16"})));
});
