import test from "node:test";
import assert from "node:assert/strict";
import { imageDimensions,historyBytes,assetPath } from "./catalog-v3-tools.mjs";
test("media size and path limits",()=>{
    const png=Buffer.alloc(24);
    Buffer.from([137,80,78,71,13,10,26,10]).copy(png);
    png.write("IHDR",12);png.writeUInt32BE(100,16);png.writeUInt32BE(100,20);
    assert.deepEqual(imageDimensions(png),{width:100,height:100});
    png.writeUInt32BE(4000,16);assert.throws(()=>imageDimensions(png));
    assert.throws(()=>imageDimensions(Buffer.alloc(512*1024+1)));
    assert.equal(assetPath("../x.png"),false);assert.equal(assetPath("https://x/x.png"),false);
    assert.throws(()=>historyBytes("main","addon.json"));
});
