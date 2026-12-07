// Read-only, deterministic candidate inventory; never publishes or marks device tests PASS.
import {readFileSync,readdirSync,realpathSync,lstatSync} from "node:fs";
import {resolve} from "node:path";
import {pathToFileURL} from "node:url";
import {createHash} from "node:crypto";
import {validate} from "./validate-addon.mjs";
import {parseStrictObject} from "./strict-json.mjs";
import {DEVICE_CHECKS,checkSubmission} from "./submission-check.mjs";

const versionPattern=/^[0-9]+\.[0-9]+\.[0-9]+$/;
const digest=b=>createHash("sha256").update(b).digest("hex");
function read(root,path){
    const full=resolve(root,path);
    if(realpathSync(full)!==full||!lstatSync(full).isFile())throw Error("Expected regular file: "+path);
    return readFileSync(full);
}
function optional(root,path){
    try{return read(root,path);}catch(e){if(e.code==="ENOENT")return null;throw e;}
}
function manifest(root,path){
    const raw=optional(root,path);
    if(raw===null)return null;
    const m=parseStrictObject(raw.toString("utf8"));
    if(typeof m.version!=="string"||!versionPattern.test(m.version))throw Error("Invalid release version: "+path);
    return m.version;
}
export function readiness(root=realpathSync(".")){
    const versions=[...read(root,"gradle.properties").toString("utf8").matchAll(/^version\s*=\s*(\S+)\s*$/gm)];
    if(versions.length!==1||!versionPattern.test(versions[0][1]))throw Error("Invalid candidate version");
    const version=versions[0][1];
    const catalog=parseStrictObject(read(root,"catalog-v3.json").toString("utf8"));
    if(catalog.schema!==3||!Array.isArray(catalog.addons))throw Error("Invalid official catalog");
    const candidates=[];
    for(const dir of readdirSync(resolve(root,"addons"),{withFileTypes:true}).sort((a,b)=>a.name.localeCompare(b.name))){
        if(!dir.isDirectory()||!/^[a-z0-9][a-z0-9._-]{0,63}$/.test(dir.name))continue;
        const path="addons/"+dir.name+"/addon.json",raw=optional(root,path);
        if(!raw)continue;
        const p=validate(raw.toString("utf8"));
        if(p.id!==dir.name)throw Error("Candidate ID mismatch: "+path);
        const entry={id:p.id,name:p.name,version:p.version,api:p.api,path,sha256:digest(raw)};
        const record=optional(root,"addons/"+p.id+"/validation.json");
        let status="not-recorded";
        if(record){
            try{
                const metadata=parseStrictObject(record.toString("utf8"));
                const listed=catalog.addons.find(x=>x.id===p.id);
                checkSubmission({...entry,...(listed?{compatibility:listed.compatibility}:{})},metadata,root);
                status="maintainer-attested";
            }catch{status="incomplete-or-mismatched";}
        }
        const published=catalog.addons.find(x=>x.id===p.id);
        candidates.push({...entry,permissions:[...p.permissions].sort(),deviceRecord:status,listed:!!published&&published.sha256===entry.sha256});
    }
    return {candidateVersion:version,published:{legacyBeta:manifest(root,"loader-bundle.json"),beta:manifest(root,"beta-bundle.json"),developer:manifest(root,"developer-bundle.json"),stable:manifest(root,"stable-bundle.json")},requiredAddonDeviceChecks:DEVICE_CHECKS,candidates,deviceValidation:"not verified by this inventory",notes:["This report is a source inventory, not CI or device evidence.","An attestation is a maintainer statement, not independently verified.","Use the combined device checklist before stable promotion."]};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    if(process.argv.length!==2)throw Error("Usage: node sdk/release-readiness.mjs");
    console.log(JSON.stringify(readiness(),null,2));
}
