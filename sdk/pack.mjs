import { parseStrictObject } from "./strict-json.mjs";
import { readFile, writeFile, rename, unlink } from "node:fs/promises";
import { randomUUID } from "node:crypto";
import { validate } from "./validate-addon.mjs";
import { resolve } from "node:path";
const dir = process.argv[2];
if (!dir) throw new Error("Usage: node sdk/pack.mjs <addon-directory>");
const manifest = resolve(dir, "addon.json");
const pkg = parseStrictObject(await readFile(manifest, "utf8"));
if (!((pkg.runtime === "javascript-v1" && pkg.api === 1) || (pkg.runtime === "javascript-v2" && pkg.api === 2) || (pkg.runtime === "javascript-v3" && pkg.api === 3) || (pkg.runtime === "javascript-v4" && pkg.api === 4) || (pkg.runtime === "javascript-v5" && pkg.api === 5) || (pkg.runtime === "javascript-v6" && pkg.api === 6) || (pkg.runtime === "javascript-v7" && pkg.api === 7) || (pkg.runtime === "javascript-v8" && pkg.api === 8) || (pkg.runtime === "javascript-v9" && pkg.api === 9) || (pkg.runtime === "javascript-v10" && pkg.api === 10) || (pkg.runtime === "javascript-v11" && pkg.api === 11) || (pkg.runtime === "javascript-v12" && pkg.api === 12) || (pkg.runtime === "javascript-v13" && pkg.api === 13) || (pkg.runtime === "javascript-v14" && pkg.api === 14) || (pkg.runtime === "javascript-v15" && pkg.api === 15) || (pkg.runtime === "javascript-v16" && pkg.api === 16) || (pkg.runtime === "javascript-v17" && pkg.api === 17) || (pkg.runtime === "javascript-v18" && pkg.api === 18) || (pkg.runtime === "javascript-v19" && pkg.api === 19) || (pkg.runtime === "javascript-v20" && pkg.api === 20) || (pkg.runtime === "javascript-v21" && pkg.api === 21) || (pkg.runtime === "javascript-v22" && pkg.api === 22))) throw new Error("Invalid manifest");
pkg.script = await readFile(resolve(dir, "index.js"), "utf8");
const output = JSON.stringify(pkg, null, 2) + "\n";
if (!pkg.script.trim() || pkg.script.length > 16000 || Buffer.byteLength(output) > 32768) throw new Error("Package too large or empty");
validate(output);
const temp=manifest+'.'+randomUUID()+'.tmp';
try{await writeFile(temp,output,{flag:'wx'});await rename(temp,manifest);}
finally{await unlink(temp).catch(()=>{});}
console.log('Validated and packed '+pkg.id+' v'+pkg.version);
