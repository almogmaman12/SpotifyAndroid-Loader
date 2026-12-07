import { parseStrictObject } from "./strict-json.mjs";
import { readFile } from "node:fs/promises";
import { createHash } from "node:crypto";
import { validate } from "./validate-addon.mjs";
import { validateV3 } from "./catalog-v3-tools.mjs";
for (const filename of ["catalog.json","catalog-v2.json","catalog-v3.json","catalog-testing.json","examples/catalog-media/catalog-v3.json"]) {
const catalog = parseStrictObject(await readFile(filename, "utf8"));
const seen = new Set();
if (![1,2,3].includes(catalog.schema) || catalog.addons.length > 40) throw Error("Invalid catalog");
for (const entry of catalog.addons) {
  if (!/^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.json$/.test(entry.path) || seen.has(entry.id)) throw Error("Invalid catalog path or duplicate ID");
  seen.add(entry.id);
  const raw = await readFile(entry.path);
  const pkg = validate(raw.toString("utf8"));
  if (createHash("sha256").update(raw).digest("hex") !== entry.sha256 || pkg.id !== entry.id || pkg.name !== entry.name || pkg.version !== entry.version) throw Error("Stale catalog entry: " + entry.id);
  if(catalog.schema===3)validateV3(entry,pkg);
}
console.log("Verified " + seen.size + " catalog packages in "+filename);
}

await import("./testing-catalog.mjs");
