import "../addon-dev/spicy-fusion/engine.test.mjs";
import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {validate} from "./validate-addon.mjs";
test("Spicy Fusion development probe declares only current read-only capabilities",()=>{
 const p=validate(readFileSync(new URL("../addon-dev/spicy-fusion/addon.json",import.meta.url),"utf8"));
 assert.equal(p.id,"spicy-fusion");
 assert.equal(p.uiSlots.length,2);
 assert.ok(p.permissions.includes("lyrics.read"));
 assert.ok(!p.permissions.includes("network.get"));
 assert.ok(!p.permissions.includes("player.transport"));
 assert.ok(p.uiSlots.every(x=>!Object.hasOwn(x,"mode")));
});
