import test from "node:test";
import assert from "node:assert/strict";
import {mkdtempSync,mkdirSync,writeFileSync,readFileSync,rmSync,realpathSync,cpSync,existsSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import {createHash} from "node:crypto";
import {buildKit} from "./validation-kit.mjs";
const hash=b=>createHash("sha256").update(b).digest("hex");
test("kit binds exact package and bundle bytes to one source and never marks tests passed",t=>{
    const root=realpathSync(mkdtempSync(join(tmpdir(),"loader-kit-")));
    t.after(()=>rmSync(root,{recursive:true,force:true}));
    for(const dir of ["examples","addons"])cpSync(dir,join(root,dir),{recursive:true});
    mkdirSync(join(root,"docs"));cpSync("docs/device-validation-1.9.2.md",join(root,"docs/device-validation-1.9.2.md"));
    writeFileSync(join(root,"catalog-v3.json"),readFileSync("catalog-v3.json"));
    writeFileSync(join(root,"catalog-testing.json"),readFileSync("catalog-testing.json"));
    writeFileSync(join(root,"gradle.properties"),"version = 1.9.11\n");
    mkdirSync(join(root,"patches/build/libs"),{recursive:true});
    const bundle=Buffer.from("synthetic patch fixture");writeFileSync(join(root,"patches/build/libs/patches-1.9.11.mpp"),bundle);
    const output=join(root,"validation-kit"),commit="a".repeat(40);
    const kit=buildKit(root,output,"owner/repo",commit);
    assert.equal(kit.sourceCommit,commit);assert.equal(kit.patchBundle.sha256,hash(bundle));assert.equal(kit.deviceValidation,"NOT TESTED");
    assert.ok(kit.fixtures.some(x=>x.path==="examples/native-page/addon.json"));
    assert.ok(kit.fixtures.some(x=>x.path==="examples/lifecycle-audit/addon.json"&&x.category==="fixture"));
    assert.ok(kit.fixtures.some(x=>x.category==="candidate"));
    for(const x of kit.fixtures){
        assert.equal(x.sha256,hash(readFileSync(join(output,x.path))));
        assert.deepEqual(readFileSync(join(output,x.path)),readFileSync(join(root,x.path)));
        assert.equal(x.url,"https://raw.githubusercontent.com/owner/repo/"+commit+"/"+x.path);
    }
    const results=JSON.parse(readFileSync(join(output,"results-template.json"),"utf8"));
    assert.ok(Object.values(results.checks).every(x=>x.status==="NOT TESTED"));
    assert.ok(Object.values(results.fixtures).every(x=>x.status==="NOT TESTED"));
    assert.equal(results.patchSha256,kit.patchBundle.sha256);
    assert.throws(()=>buildKit(root,output,"owner/repo",commit));
    assert.throws(()=>buildKit(root,join(root,"other"),"owner/repo","main"));
    assert.ok(!existsSync(join(root,"other")));
});
