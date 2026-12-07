// Static, read-only production submission gate. Never executes submitted scripts.
import { readFileSync, lstatSync, realpathSync } from "node:fs";
import { resolve, relative, sep } from "node:path";
import { pathToFileURL } from "node:url";
import { validate } from "./validate-addon.mjs";
import { digest } from "./catalog-v3-tools.mjs";
import { parseStrictObject } from "./strict-json.mjs";

export const DEVICE_CHECKS=Object.freeze(["install","permissionReview","enable","declaredFeatures","safeMode","restart","manualUpdates","normalSpotify"]);
const exact=(o,keys)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).length===keys.length&&keys.every(k=>Object.hasOwn(o,k));
const text=(s,max)=>typeof s==="string"&&s.trim().length>0&&s.length<=max&&!/\p{C}/u.test(s);
function localFile(root,path){
    const absolute=resolve(root,path),rel=relative(root,absolute);
    if(rel===".."||rel.startsWith(".."+sep)||!lstatSync(absolute).isFile()||realpathSync(absolute)!==absolute)throw Error("Expected regular repository file: "+path);
    return readFileSync(absolute);
}
export function checkSubmission(entry,record,root=realpathSync(".")){
    if(!/^addons\/[a-z0-9][a-z0-9._-]{0,63}\/addon\.json$/.test(entry.path)||entry.path!=="addons/"+entry.id+"/addon.json")throw Error("Production packages must use addons/<id>/addon.json");
    const bytes=localFile(root,entry.path),pkg=validate(bytes.toString("utf8")),hash=digest(bytes);
    if(pkg.id!==entry.id||pkg.version!==entry.version||pkg.name!==entry.name||entry.sha256!==hash)throw Error("Production manifest mismatch");
    if(!exact(record,["schema","id","version","sha256","loaderVersion","spotifyVersion","androidSdk","reviewedBy","evidence","checks","permissionJustifications","license"])||record.schema!==1||record.id!==pkg.id||record.version!==pkg.version||record.sha256!==hash)throw Error("Missing or outdated device validation record: "+pkg.id);
    if(typeof record.loaderVersion!=="string"||!/^\d+\.\d+\.\d+$/.test(record.loaderVersion)||typeof record.spotifyVersion!=="string"||!/^\d+(?:\.\d+){2,4}$/.test(record.spotifyVersion)||!Number.isInteger(record.androidSdk)||record.androidSdk<24||record.androidSdk>1000||!text(record.reviewedBy,80)||!text(record.evidence,500)||!text(record.license,80))throw Error("Invalid validation metadata");
    if(entry.compatibility&&(record.androidSdk<entry.compatibility.minAndroid||(entry.compatibility.spotifyVersions.length&&!entry.compatibility.spotifyVersions.includes(record.spotifyVersion))))throw Error("Validation does not match declared compatibility");
    if(!exact(record.checks,DEVICE_CHECKS)||DEVICE_CHECKS.some(k=>record.checks[k]!=="PASS"))throw Error("All device checks must be explicitly reported PASS");
    if(!exact(record.permissionJustifications,pkg.permissions)||pkg.permissions.some(k=>!text(record.permissionJustifications[k],400)))throw Error("Explain each declared permission");
    return {id:pkg.id,version:pkg.version,sha256:hash,api:pkg.api,permissionCount:pkg.permissions.length};
}
export function checkProduction(root=realpathSync(".")){
    const reports=[];
    for(const file of ["catalog.json","catalog-v2.json","catalog-v3.json"]){
        const catalog=parseStrictObject(localFile(root,file).toString("utf8"));
        if(!Array.isArray(catalog.addons))throw Error("Invalid catalog");
        for(const entry of catalog.addons){
            if(typeof entry.id!=="string"||! /^[a-z0-9][a-z0-9._-]{0,63}$/.test(entry.id))throw Error("Invalid ID");
            const record=parseStrictObject(localFile(root,"addons/"+entry.id+"/validation.json").toString("utf8"));
            reports.push(checkSubmission(entry,record,root));
        }
    }
    return reports;
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const checked=checkProduction();
    console.log("Production submission gate passed: "+checked.length+" catalog entries. Device reports are maintainer attestations, not automated device evidence.");
}
