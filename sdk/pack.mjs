import { parseStrictObject } from "./strict-json.mjs";
import { readFile, writeFile, rename, unlink } from "node:fs/promises";
import { randomUUID } from "node:crypto";
import { validate } from "./validate-addon.mjs";
import { MAX_ADDON_API } from "./manifest-contract.mjs";
import { resolve } from "node:path";
const dir = process.argv[2];
if (!dir) throw new Error("Usage: node sdk/pack.mjs <addon-directory>");
const manifest = resolve(dir, "addon.json");
const pkg = parseStrictObject(await readFile(manifest, "utf8"));
if (!Number.isInteger(pkg.api)||pkg.api<1||pkg.api>MAX_ADDON_API||pkg.runtime!=="javascript-v"+pkg.api) throw new Error("Invalid manifest");
pkg.script = await readFile(resolve(dir, "index.js"), "utf8");
const output = JSON.stringify(pkg, null, 2) + "\n";
if (!pkg.script.trim() || pkg.script.length > 16000 || Buffer.byteLength(output) > 32768) throw new Error("Package too large or empty");
validate(output);
const temp=manifest+'.'+randomUUID()+'.tmp';
try{await writeFile(temp,output,{flag:'wx'});await rename(temp,manifest);}
finally{await unlink(temp).catch(()=>{});}
console.log('Validated and packed '+pkg.id+' v'+pkg.version);
