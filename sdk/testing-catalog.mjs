// Deterministic developer catalog; separate from the production submission gate.
import {readFileSync,writeFileSync} from "node:fs";
import {readiness} from "./release-readiness.mjs";
const descriptions={
  "playback-inspector": "Read-only native playback and queue inspection.",
  "playlist-progress": "Observe progress through supported playlists.",
  "queue-manager": "Review and request individual upcoming queue edits.",
  "track-bookmark": "Save and inspect local track bookmarks."
};
const inventory=readiness();
const catalog={schema:3,name:"Testing catalog - NOT device validated",addons:inventory.candidates.map(p=>({
  id:p.id,name:p.name,version:p.version,description:"UNVALIDATED TEST CANDIDATE. "+(descriptions[p.id]||"Candidate package for maintainer testing."),path:p.path,sha256:p.sha256,
  category:"Development",developer:"SpotifyAndroid Loader",changelog:"Testing only; production listing requires real device evidence.",
  compatibility:{api:p.api,minAndroid:26,spotifyVersions:["9.2.4.2644"]},media:[],history:[]
}))};
if(catalog.addons.length>40)throw Error("Testing catalog exceeds limit");
const raw=JSON.stringify(catalog,null,2)+"\n";
if(process.argv.length===3&&process.argv[2]==="--write")writeFileSync("catalog-testing.json",raw);
else if(process.argv.length===2){if(readFileSync("catalog-testing.json","utf8")!==raw)throw Error("Testing catalog stale; run node sdk/testing-catalog.mjs --write");}
else throw Error("Usage: node sdk/testing-catalog.mjs [--write]");
console.log("Checked "+catalog.addons.length+" unvalidated testing entries");
