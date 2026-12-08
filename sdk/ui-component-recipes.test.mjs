import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {test} from "node:test";
import {validateUiSlots} from "./manifest-contract.mjs";

const example=(name)=>JSON.parse(readFileSync(new URL("../examples/"+name+"/addon.json",import.meta.url)));

test("native layouts are bounded and do not require lyric timing",()=>{
    for(const id of ["lyrics-studio","lyrics-note"]){
        const p=example(id);
        assert.doesNotThrow(()=>validateUiSlots(p));
        assert.equal(p.permissions.includes("lyrics.read"),false);
        assert.equal(p.permissions.includes("timeline.read"),false);
        assert.notEqual(p.uiSlots[0].slot,p.uiSlots[1].slot);
        assert.notEqual(p.uiSlots[0].layout.direction,p.uiSlots[1].layout.direction);
    }
});

test("rejects executable, inaccessible or unbounded layout input",()=>{
    for(const [field,value] of [["direction","arbitrary"],["titleSp",33],["body",""],["font","userFont"],
        ["foreground","#00000000"],["background","url(x)"],["html","<button>"]]){
        const p=example("lyrics-studio");
        p.uiSlots[0].layout[field]=value;
        assert.throws(()=>validateUiSlots(p),/layout/);
    }
    const p=example("lyrics-studio");
    p.uiSlots[0].mode="style";
    assert.throws(()=>validateUiSlots(p));
});
