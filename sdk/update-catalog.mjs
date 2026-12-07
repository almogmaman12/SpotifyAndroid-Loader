// Explicit maintainer command: creates/updates a local schema 3 entry, never commits or publishes.
import { readFile,writeFile } from "node:fs/promises";
import { validate } from "./validate-addon.mjs";
import { checkSubmission } from "./submission-check.mjs";
import { parseStrictObject } from "./strict-json.mjs";
import { digest,packagePath,assetPath,historyBytes,imageDimensions,validateV3 } from "./catalog-v3-tools.mjs";
const [path,metadataPath]=process.argv.slice(2);
if(!packagePath(path)||!metadataPath)throw Error("Usage: node sdk/update-catalog.mjs path/to/addon.json metadata.json");
const bytes=await readFile(path),pkg=validate(bytes.toString("utf8")),metadata=parseStrictObject(await readFile(metadataPath,"utf8"));
const {description,category,developer,changelog,compatibility,media=[],history=[]}=metadata;
const valid=(v,n)=>typeof v==="string"&&v.trim()&&v.length<=n&&!/\p{C}/u.test(v);
if(!valid(description,240)||!valid(category,40)||!valid(developer,80)||!valid(changelog,400))throw Error("Missing catalog metadata");
const entry={id:pkg.id,name:pkg.name,version:pkg.version,path,sha256:digest(bytes),description,category,developer,changelog,compatibility,media:[],history:[]};
for(const image of media){
    if(!assetPath(image.path))throw Error("Invalid media path");
    const data=await readFile(image.path);imageDimensions(data);
    entry.media.push({kind:image.kind,path:image.path,alt:image.alt,sha256:digest(data)});
}
for(const old of history){
    const data=historyBytes(old.commit,path);
    entry.history.push({version:old.version,commit:old.commit,changelog:old.changelog,sha256:digest(data)});
}
validateV3(entry,pkg);
// Fail before changing the catalog if the candidate has no complete device record.
if(path!=="addons/"+pkg.id+"/addon.json")throw Error("Only production candidates can be listed");
const record=parseStrictObject(await readFile("addons/"+pkg.id+"/validation.json","utf8"));
checkSubmission(entry,record);
const catalog=parseStrictObject(await readFile("catalog-v3.json","utf8"));
if(catalog.schema!==3||!Array.isArray(catalog.addons))throw Error("Invalid catalog");
const existing=catalog.addons.findIndex(x=>x.id===pkg.id);
if(existing<0){if(catalog.addons.length>=40)throw Error("Catalog full");catalog.addons.push(entry);}
else{
    const old=catalog.addons[existing];
    if(old.path!==path||pkg.version<=old.version)throw Error("Updates require same path and higher version");
    catalog.addons[existing]=entry;
}
await writeFile("catalog-v3.json",JSON.stringify(catalog,null,2)+"\n");
console.log("Updated local catalog-v3.json. Review the diff and commit manually; nothing was published.");
