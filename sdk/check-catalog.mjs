import { readFile } from "node:fs/promises";
import { createHash } from "node:crypto";
for (const filename of ["catalog.json","catalog-v2.json","catalog-v3.json"]) {
const catalog = JSON.parse(await readFile(filename, "utf8"));
const seen = new Set();
if (![1,2,3].includes(catalog.schema) || catalog.addons.length > 40) throw Error("Invalid catalog");
for (const entry of catalog.addons) {
  if (!/^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.json$/.test(entry.path) || seen.has(entry.id)) throw Error("Invalid catalog path or duplicate ID");
  seen.add(entry.id);
  const raw = await readFile(entry.path);
  const pkg = JSON.parse(raw);
  if (createHash("sha256").update(raw).digest("hex") !== entry.sha256 || pkg.id !== entry.id || pkg.name !== entry.name || pkg.version !== entry.version) throw Error("Stale catalog entry: " + entry.id);
  if(catalog.schema===3){
    if(entry.compatibility?.api!==pkg.api||!Array.isArray(entry.media)||entry.media.length>4||!Array.isArray(entry.history)||entry.history.length>10)throw Error("Invalid catalog v3 metadata: "+entry.id);
    for(const image of entry.media){
      if(!/^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.(?:png|jpg|jpeg)$/.test(image.path))throw Error("Invalid image path");
      const bytes=await readFile(image.path);if(bytes.length>512*1024||createHash("sha256").update(bytes).digest("hex")!==image.sha256)throw Error("Invalid image bytes/hash");
    }
    for(const old of entry.history)if(!/^[a-f0-9]{40}$/.test(old.commit)||!Number.isInteger(old.version)||old.version<1||old.version>=entry.version||!/^[a-f0-9]{64}$/.test(old.sha256))throw Error("Invalid version history");
  }
}
console.log("Verified " + seen.size + " catalog packages in "+filename);
}
