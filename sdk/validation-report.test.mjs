import test from "node:test";
import assert from "node:assert/strict";
import {verifyReport} from "./validation-report.mjs";
import {CORE_CHECKS,statuses} from "./validation-kit.mjs";
const sha="a".repeat(64),source="b".repeat(40),pkg="examples/native-state/addon.json",optional="examples/volume-control/addon.json",candidate="addons/track-bookmark/addon.json",expected={repo:"owner/repo",version:"1.9.13",sourceCommit:source,patchSha256:sha,patchBytes:100,catalogSha256:sha};
const paths=[pkg,optional,candidate],inventory=Object.fromEntries(paths.map(p=>[p,sha])),url=p=>"https://raw.githubusercontent.com/owner/repo/"+source+"/"+p;
const kit={schema:1,repo:expected.repo,version:expected.version,sourceCommit:source,deviceValidation:"NOT TESTED",patchBundle:{filename:"patches-1.9.13.mpp",sha256:sha,bytes:100},fixtures:paths.map((p,i)=>({path:p,sha256:sha,category:["fixture","optional-fixture","candidate"][i],url:url(p)})),catalogFixture:{path:"examples/catalog-media/catalog-v3.json",sha256:sha,url:url("examples/catalog-media/catalog-v3.json")}};
const pass={status:"PASS",notes:"Observed fixture outcome"};
const report=()=>({schema:1,sourceCommit:source,version:expected.version,patchSha256:sha,androidSdk:35,webViewVersion:"140.0.1.2",spotifyVersion:"9.2.4.2644",checks:Object.fromEntries(CORE_CHECKS.map(k=>[k,{...pass}])),fixtures:{[pkg]:{...pass,sha256:sha},[optional]:{status:"NOT TESTED",notes:"Optional volume fixture omitted",sha256:sha},[candidate]:{status:"NOT TESTED",notes:"Unlisted candidate",sha256:sha}},catalog:{...pass},allowedStatuses:statuses});
test("stable gate accepts only exact reported required PASS and records optional omissions",()=>{
    const result=verifyReport(kit,report(),expected,inventory);
    assert.equal(result.optionalPending,2);assert.equal(result.requiredChecks,CORE_CHECKS.length+2);
    assert.match(result.attestation,/not independently verified/);
    for(const status of ["FAIL","NOT AVAILABLE","NOT TESTED"]){const r=report();r.fixtures[pkg].status=status;assert.throws(()=>verifyReport(kit,r,expected,inventory));}
    const r=report();r.checks.upgrade.status="NOT TESTED";assert.throws(()=>verifyReport(kit,r,expected,inventory));
    const failed=report();failed.fixtures[optional].status="FAIL";assert.throws(()=>verifyReport(kit,failed,expected,inventory));
    assert.throws(()=>verifyReport(kit,report(),expected,inventory,[candidate]));
    const listed=report();listed.fixtures[candidate]={...pass,sha256:sha};assert.doesNotThrow(()=>verifyReport(kit,listed,expected,inventory,[candidate]));
});
test("identity mismatch and missing entries cannot promote",()=>{
    for(const patch of [{patchSha256:"c".repeat(64)},{sourceCommit:"c".repeat(40)},{androidSdk:null},{webViewVersion:""},{spotifyVersion:"other"}])assert.throws(()=>verifyReport(kit,{...report(),...patch},expected,inventory));
    const wrong=report();wrong.fixtures[pkg].sha256="c".repeat(64);assert.throws(()=>verifyReport(kit,wrong,expected,inventory));
    const missing=report();delete missing.fixtures[pkg];assert.throws(()=>verifyReport(kit,missing,expected,inventory));
    const blank=report();blank.checks.safeMode.notes="";assert.throws(()=>verifyReport(kit,blank,expected,inventory));
    assert.throws(()=>verifyReport({...kit,fixtures:kit.fixtures.slice(1)},report(),expected,inventory));
    assert.throws(()=>verifyReport({...kit,fixtures:kit.fixtures.map(x=>({...x,category:"optional-fixture"}))},report(),expected,inventory));
});
