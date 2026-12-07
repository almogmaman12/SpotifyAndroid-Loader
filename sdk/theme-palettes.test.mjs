import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {validate} from "./validate-addon.mjs";
const raw=readFileSync("examples/theme-palettes/addon.json","utf8");
test("static palette constraints",()=>{
    assert.equal(validate(raw).themes.length,1);
    const p=JSON.parse(raw);
    for(const theme of [{...p.themes[0],background:"#ffffff"},{...p.themes[0],accent:"#0B1724"},{...p.themes[0],image:"https://example.com/x.png"}])
        assert.throws(()=>validate(JSON.stringify({...p,themes:[theme]})));
    assert.throws(()=>validate(JSON.stringify({...p,api:9,runtime:"javascript-v9"})));
    assert.throws(()=>validate(JSON.stringify({...p,permissions:["player.read"]})));
});
