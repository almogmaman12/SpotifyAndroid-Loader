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
