import test from "node:test";
import assert from "node:assert/strict";
import {targetTypes} from "./target-types.mjs";
test("each API exposes only its versioned methods and namespaces",()=>{
    for(let api=1;api<=11;api++){
        const types=targetTypes(api);
        for(const [feature,min] of [["readonly Storage:",2],["skipNext()",3],["readonly Playlists:",4],["page(offset",5],["readonly Library:",5],["extended()",6],["readonly Volume:",6],['"pageAction"',7],["timeline()",8],["readonly Queue:",8],['"queueChanged"',9],['"surfaceAction"',11]])
            assert.equal(types.includes(feature),api>=min,feature+" at API "+api);
    }
    assert.throws(()=>targetTypes(12));assert.throws(()=>targetTypes(0));assert.throws(()=>targetTypes(2.5));
});
