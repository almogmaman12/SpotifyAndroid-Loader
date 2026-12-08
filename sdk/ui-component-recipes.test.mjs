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

const control=()=>({label:"Show details",activeLabel:"Hide details",activeBody:"Details",gesture:"tap"});

test("accepts animations and bounded local controls without timing permissions",()=>{
    for(const name of ["lyrics-studio","lyrics-note"]){
        const p=example(name);
        for(const animation of ["none","fade","rise"]){
            for(const gesture of ["tap","longPress"]){
                Object.assign(p.uiSlots[0].layout,{animation,control:{...control(),gesture}});
                assert.doesNotThrow(()=>validateUiSlots(p));
            }
        }
        delete p.uiSlots[0].layout.animation;
        assert.doesNotThrow(()=>validateUiSlots(p)); // omitted animation retains the host default
        delete p.uiSlots[0].layout.control;
        assert.doesNotThrow(()=>validateUiSlots(p)); // legacy packages remain valid
    }
});

test("rejects malformed animations, gestures and dynamic control text",()=>{
    for(const [field,value] of [
        ["animation","spring"],["animation",null],["control",null],["control",[]],
        ["control",{...control(),gesture:"swipe"}],["control",{...control(),script:"alert(1)"}],
        ["control",{...control(),label:"a".repeat(33)}],["control",{...control(),activeLabel:"\u00A0"}],
        ["control",{...control(),activeLabel:"\u202Ehidden"}],["control",{...control(),activeBody:"a".repeat(121)}],
        ["control",{label:"Show",activeLabel:"Hide",gesture:"tap"}]
    ]){
        const p=example("lyrics-studio");
        p.uiSlots[0].layout[field]=value;
        assert.throws(()=>validateUiSlots(p),/layout/);
    }
    const p=example("lyrics-studio");
    delete p.uiSlots[0].layout.body;
    p.uiSlots[0].layout.animation="fade";
    assert.throws(()=>validateUiSlots(p),/layout/);
});
