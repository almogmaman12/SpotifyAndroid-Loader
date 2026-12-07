import test from "node:test";
import assert from "node:assert/strict";
import {mkdtempSync,mkdirSync,writeFileSync,readFileSync,rmSync,realpathSync,symlinkSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import {digest} from "./catalog-v3-tools.mjs";
import {checkSubmission,DEVICE_CHECKS} from "./submission-check.mjs";
import {validate} from "./validate-addon.mjs";
test("settings validator matches native bounds and defaults",()=>{
    const pkg=JSON.parse(readFileSync("addons/track-bookmark/addon.json","utf8"));
    const check=settings=>validate(JSON.stringify({...pkg,pages:[],settings}));
    const setting={key:"x",label:"Value",type:"slider",min:0,max:100,default:50};
    assert.doesNotThrow(()=>check([setting]));
    for(const bad of [{...setting,default:101},{...setting,max:10001},{...setting,default:2.5},{...setting,extra:true},{key:"x",label:"Choice",type:"select",options:["a","a"],default:"a"},{key:"x",label:"Toggle",type:"toggle",default:"true"}])assert.throws(()=>check([bad]));
    assert.throws(()=>check([setting,setting]));
});
test("production gate binds every device report to the exact package",()=>{
    const root=realpathSync(mkdtempSync(join(tmpdir(),"loader-submission-")));
    try{
        const path="addons/track-bookmark/addon.json";
        const bytes=readFileSync(path),pkg=validate(bytes.toString("utf8"));
        mkdirSync(join(root,"addons/track-bookmark"),{recursive:true});
        writeFileSync(join(root,path),bytes);
        const entry={id:pkg.id,name:pkg.name,version:pkg.version,path,sha256:digest(bytes)};
        // Synthetic test record only; not a real device report or published validation.
        const record={schema:1,id:pkg.id,version:pkg.version,sha256:entry.sha256,loaderVersion:"1.9.2",spotifyVersion:"9.2.4.2644",androidSdk:35,reviewedBy:"Synthetic test",evidence:"Synthetic fixture for unit test only",checks:Object.fromEntries(DEVICE_CHECKS.map(k=>[k,"PASS"])),permissionJustifications:Object.fromEntries(pkg.permissions.map(k=>[k,"Synthetic reason"])),license:"MIT"};
        assert.equal(checkSubmission(entry,record,root).id,pkg.id);
        assert.throws(()=>checkSubmission(entry,{...record,sha256:"0".repeat(64)},root));
        assert.throws(()=>checkSubmission(entry,{...record,checks:{...record.checks,enable:"PENDING"}},root));
        assert.throws(()=>checkSubmission(entry,{...record,permissionJustifications:{}},root));
        assert.throws(()=>checkSubmission({...entry,path:"examples/dynamic-page/addon.json"},record,root));
        writeFileSync(join(root,path),Buffer.concat([bytes,Buffer.from(" ")]));
        assert.throws(()=>checkSubmission(entry,record,root));
    }finally{rmSync(root,{recursive:true,force:true});}
});
