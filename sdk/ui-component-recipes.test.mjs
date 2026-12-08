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

const leaf=(kind)=>({kind});
const container=(kind,align,gap,children)=>({kind,align,gap,children});
const nested=(hasControl=false)=>container("column","start",8,[
    container("row","center",4,[leaf("title"),leaf("body")]),
    ...(hasControl?[leaf("control")]:[])
]);
function layoutCase(slot="nowPlaying.lyrics.fullscreen",mode="replace"){
    const p=example("lyrics-studio"), l=p.uiSlots[0].layout;
    for(const key of ["control","tree","overlay","scroll","easing"])delete l[key];
    p.uiSlots=[{...p.uiSlots[0],slot,mode}];
    return [p,l];
}

test("accepts exact bounded nested lyrics layouts and fullscreen body scrolling",()=>{
    for(const slot of ["nowPlaying.lyrics.fullscreen","nowPlaying.lyrics"]){
        const [p,l]=layoutCase(slot);
        for(const easing of ["standard","linear","decelerate"]){
            Object.assign(l,{tree:nested(true),control:control(),overlay:{color:"#50aBeF",opacity:30},scroll:"body",easing});
            assert.doesNotThrow(()=>validateUiSlots(p));
        }
        delete l.control;
        l.tree=nested();
        assert.doesNotThrow(()=>validateUiSlots(p));
    }
    const [p,l]=layoutCase("nowPlaying.lyrics.inline","insert");
    Object.assign(l,{tree:nested(),scroll:"none",overlay:{color:"#123456",opacity:0}});
    assert.doesNotThrow(()=>validateUiSlots(p));
});

test("rejects invalid topology, overlay, easing and scroll combinations",()=>{
    for(const tree of [
        null,leaf("title"),container("column","start",8,[]),container("column","left",8,[leaf("title"),leaf("body")]),
        container("column","start",3,[leaf("title"),leaf("body")]),
        container("column","start",8,[leaf("title"),leaf("body"),leaf("title")]),
        container("column","start",8,[leaf("title"),leaf("body"),leaf("control")]),
        container("column","start",8,[leaf("title"),{kind:"body",html:"x"}]),
        container("column","start",8,[leaf("title"),leaf("body"),leaf("control"),leaf("title"),leaf("body")]),
        container("column","start",8,[leaf("title"),container("row","start",4,[
            container("row","start",0,[leaf("body")])])])
    ]){
        const [p,l]=layoutCase();
        l.tree=tree;
        assert.throws(()=>validateUiSlots(p),/layout/);
    }
    const [withControl,l]=layoutCase();
    Object.assign(l,{tree:nested(),control:control()});
    assert.throws(()=>validateUiSlots(withControl),/layout/);
    for(const [field,value] of [
        ["overlay",{color:"#112233",opacity:31}],["overlay",{color:"#00112233",opacity:5}],
        ["overlay",{color:"#112233",opacity:1.5}],["overlay",{color:"#112233",opacity:5,alpha:1}],
        ["easing","bounce"],["scroll","native"],["scroll",null]
    ]){
        const [p,layout]=layoutCase();
        layout[field]=value;
        assert.throws(()=>validateUiSlots(p),/layout/);
    }
    for(const [slot,mode] of [["nowPlaying.lyrics.inline","replace"],["nowPlaying.lyrics.fullscreen","insert"]]){
        const [p,layout]=layoutCase(slot,mode);
        layout.scroll="body";
        assert.throws(()=>validateUiSlots(p),/layout/);
    }
});
