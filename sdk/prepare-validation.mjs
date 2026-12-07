// Prepare a deliberately incomplete validation record for the exact candidate bytes.
import {readFileSync,writeFileSync,realpathSync,lstatSync} from "node:fs";
import {resolve,dirname} from "node:path";
import {pathToFileURL} from "node:url";
import {validate} from "./validate-addon.mjs";
import {digest} from "./catalog-v3-tools.mjs";
import {DEVICE_CHECKS} from "./submission-check.mjs";

export function prepareValidation(path,root=realpathSync(".")){
    if(typeof path!=="string"||!/^addons\/[a-z0-9][a-z0-9._-]{0,63}\/addon\.json$/.test(path))throw Error("Use addons/<id>/addon.json");
    const absolute=resolve(root,path);
    if(!lstatSync(absolute).isFile()||realpathSync(absolute)!==absolute)throw Error("Expected regular repository package");
    const bytes=readFileSync(absolute),pkg=validate(bytes.toString("utf8"));
    if(path!=="addons/"+pkg.id+"/addon.json")throw Error("Package ID does not match directory");
    const record={schema:1,id:pkg.id,version:pkg.version,sha256:digest(bytes),loaderVersion:"",spotifyVersion:"",androidSdk:null,reviewedBy:"",evidence:"",license:"",checks:Object.fromEntries(DEVICE_CHECKS.map(k=>[k,"PENDING"])),permissionJustifications:Object.fromEntries(pkg.permissions.map(k=>[k,""]))};
    const output=resolve(dirname(absolute),"validation.json");
    writeFileSync(output,JSON.stringify(record,null,2)+"\n",{flag:"wx"});
    return {path:output,id:pkg.id,version:pkg.version,sha256:record.sha256};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    if(process.argv.length!==3)throw Error("Usage: node sdk/prepare-validation.mjs addons/<id>/addon.json");
    const result=prepareValidation(process.argv[2]);
    console.log("Created pending validation draft for "+result.id+" v"+result.version+" ("+result.sha256+"). No checks were marked PASS. Complete actual device evidence before listing.");
}
