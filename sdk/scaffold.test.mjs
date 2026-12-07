import test from "node:test";
import assert from "node:assert/strict";
import {mkdtempSync, readFileSync, rmSync, existsSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import {fileURLToPath} from "node:url";
import {spawnSync} from "node:child_process";
import {validate} from "./validate-addon.mjs";
import {manifestTypes} from "./target-types.mjs";

const cli=name=>fileURLToPath(new URL("./"+name,import.meta.url));
const run=(cwd,name,...args)=>spawnSync(process.execPath,[cli(name),...args],{cwd,encoding:"utf8",timeout:10000});
test("all scaffolds validate, generate scoped editor types and pack",t=>{
    const cwd=mkdtempSync(join(tmpdir(),"loader-scaffold-"));
    t.after(()=>rmSync(cwd,{recursive:true,force:true}));
    for(const template of ["counter","notifier","library","native-state","native-queue"]){
        const result=run(cwd,"create-addon.mjs",template,template);
        assert.equal(result.status,0,result.stderr);
        const dir=join(cwd,"addons-dev",template);
        const raw=readFileSync(join(dir,"addon.json"),"utf8");
        const pkg=validate(raw);
        assert.equal(pkg.api,template.startsWith("native-")?12:7);
        assert.equal(pkg.script,readFileSync(join(dir,"index.js"),"utf8"));
        assert.equal(readFileSync(join(dir,"spotify.d.ts"),"utf8"),manifestTypes(raw));
        const config=JSON.parse(readFileSync(join(dir,"jsconfig.json"),"utf8"));
        assert.deepEqual(config.files,["spotify.d.ts","index.js"]);
        assert.equal(config.compilerOptions.checkJs,true);
        const types=manifestTypes(raw).split("declare const Spotify:").at(-1);
        assert.equal(types.includes('"nativeState"'),template==="native-state");
        assert.equal(types.includes('"nativeSnapshot"'),template==="native-queue");
        assert.ok(!types.includes('"skipNext"'));
        assert.ok(!types.includes('"playContext"'));
        const packed=run(cwd,"pack.mjs",dir);
        assert.equal(packed.status,0,packed.stderr);
        assert.equal(readFileSync(join(dir,"addon.json"),"utf8"),raw);
        const collision=run(cwd,"create-addon.mjs",template,"notifier");
        assert.notEqual(collision.status,0);
        assert.equal(readFileSync(join(dir,"addon.json"),"utf8"),raw);
    }
    assert.notEqual(run(cwd,"create-addon.mjs","../escape","counter").status,0);
    assert.ok(!existsSync(join(cwd,"escape")));
    assert.notEqual(run(cwd,"create-addon.mjs","unknown","unsupported").status,0);
    assert.ok(!existsSync(join(cwd,"addons-dev","unknown")));
});
