// Produce one review-only test kit tied to the exact checkout and built patch bundle.
import {readFileSync,writeFileSync,mkdirSync,realpathSync,lstatSync,existsSync} from "node:fs";
import {resolve,dirname,relative,sep} from "node:path";
import {createHash} from "node:crypto";
import {execFileSync} from "node:child_process";
import {pathToFileURL} from "node:url";
import {validate} from "./validate-addon.mjs";
import {readiness} from "./release-readiness.mjs";
import {parseStrictObject} from "./strict-json.mjs";

const fixtures={
    "track-notifier":"Legacy rule and normal track behavior",
    "javascript-notifier":"Legacy sandbox and notifications",
    "storage-counter":"Storage, restart, manual update and rollback",
    "advanced-settings":"Native settings and pages",
    "lifecycle-library":"Startup and opt-in timer",
    "playlist-position":"Filtered playlist position, duplicates and totals",
    "library-volume":"Library and local volume read",
    "dynamic-page":"Dynamic value/progress, action, pins and Home dashboard",
    "media-session":"Timeline and explicit transport; verify actual player",
    "media-events":"Observed playback and queue changes",
    "theme-palettes":"Explicit personal theme import/reset",
    "native-actions":"Home/menu/Now Playing actions",
    "native-state":"Native playback state",
    "native-queue":"Native queue snapshot",
    "native-option-events":"Known-to-known option change events",
    "native-write":"Explicit shuffle/repeat and queue append; disposable queue",
    "native-queue-edit":"Reviewed queue move/removal; disposable queue",
    "playlist-append":"Owned playlist append; disposable playlist",
    "network-resource":"Confirmed public HTTPS read; cancel/rate/timeout checks",
    "album-action":"Selected album context, if native menu is available",
    "native-page":"Fresh playlist/library/Liked Songs ranges",
    "playlist-edit":"Reviewed single-row removal and move to end; disposable owned playlist",
    "playlist-reorder":"Reviewed move before a second occurrence; disposable owned playlist",
    "playlist-create":"Confirmed creation of one disposable empty playlist",
    "native-lyrics":"Observe currently rendered uncapped synchronized lyrics; verify unavailable states",
    "lifecycle-audit":"Disposable local settings/storage migration, manual update, rollback and recovery",
    "volume-control":"OPTIONAL: changes local media volume; comfortable level only",
    "settings-skip":"OPTIONAL: requests track skips; disposable playback only",
    "playlist-context":"OPTIONAL: play context request; disposable playback"
};
const sha=b=>createHash("sha256").update(b).digest("hex");
const read=(root,path,max)=>{
    const file=resolve(root,path),stat=lstatSync(file);
    if(realpathSync(file)!==file||!stat.isFile()||stat.size>max||stat.size===0)throw Error("Invalid kit input: "+path);
    return readFileSync(file);
};
const repoPattern=/^[A-Za-z0-9-]+\/[A-Za-z0-9_.-]+$/;
const commitPattern=/^[a-f0-9]{40}$/;
export const statuses=["PASS","FAIL","NOT AVAILABLE","NOT TESTED"];
export const CORE_CHECKS=["upgrade","manualUpdates","safeMode","backupRestore","permissions","dependencies","offlineCatalog","nativeUI","developerPreview","performance","normalSpotify"];
export function buildKit(root,output,repo,commit){
    if(!repoPattern.test(repo)||!commitPattern.test(commit))throw Error("Expected repository and full lowercase commit SHA");
    root=realpathSync(root);output=resolve(output);
    const rel=relative(root,output);
    if(!rel||rel===".."||rel.startsWith(".."+sep)||existsSync(output)||realpathSync(dirname(output))!==dirname(output))throw Error("Use a new output directory inside the checkout");
    const ready=readiness(root),version=ready.candidateVersion;
    const bundlePath="patches/build/libs/patches-"+version+".mpp";
    const bundle=read(root,bundlePath,128*1024*1024);
    const files=[],manifest=[];
    function add(path,purpose,category){
        const bytes=read(root,path,32768),pkg=validate(bytes.toString("utf8"));
        const entry={path,id:pkg.id,name:pkg.name,api:pkg.api,version:pkg.version,category,purpose,sha256:sha(bytes),permissions:[...pkg.permissions].sort(),url:"https://raw.githubusercontent.com/"+repo+"/"+commit+"/"+path};
        files.push({path,bytes});manifest.push(entry);
    }
    for(const [id,purpose] of Object.entries(fixtures))add("examples/"+id+"/addon.json",purpose,purpose.startsWith("OPTIONAL:")?"optional-fixture":"fixture");
    for(const entry of ready.candidates)add(entry.path,"Production candidate: complete actual device record before listing","candidate");
    const testingPath="catalog-testing.json",testingBytes=read(root,testingPath,32768);
    files.push({path:testingPath,bytes:testingBytes});
    const catalogPath="examples/catalog-media/catalog-v3.json",catalogBytes=read(root,catalogPath,131072);
    const catalog=parseStrictObject(catalogBytes.toString("utf8"));
    if(catalog.schema!==3||!Array.isArray(catalog.addons))throw Error("Invalid catalog fixture");
    files.push({path:catalogPath,bytes:catalogBytes});
    const kit={schema:1,repo,sourceCommit:commit,version,patchBundle:{filename:bundlePath.split("/").at(-1),sha256:sha(bundle),bytes:bundle.length},published:ready.published,fixtures:manifest,catalogFixture:{path:catalogPath,sha256:sha(catalogBytes),url:"https://raw.githubusercontent.com/"+repo+"/"+commit+"/"+catalogPath},deviceValidation:"NOT TESTED"};
    const results={schema:1,sourceCommit:commit,version,patchSha256:kit.patchBundle.sha256,androidSdk:null,webViewVersion:"",spotifyVersion:"",checks:Object.fromEntries(CORE_CHECKS.map(k=>[k,{status:"NOT TESTED",notes:""}])),fixtures:Object.fromEntries(manifest.map(x=>[x.path,{sha256:x.sha256,status:"NOT TESTED",notes:""}])),catalog:{status:"NOT TESTED",notes:""},allowedStatuses:statuses};
    const checklist=read(root,"docs/device-validation-1.9.2.md",262144);
    const links=manifest.map(x=>"- ["+x.name+" (API "+x.api+") ]("+x.url+") — "+x.purpose+"; SHA-256: `"+x.sha256+"`").join("\n");
    const guide="# Combined beta validation kit — "+version+"\n\nSource commit: `"+commit+"`\n\nPatch bundle SHA-256: `"+kit.patchBundle.sha256+"`\n\nThis kit is generated by a build, not proof that a release is published or that a device test passed. Use the identical published beta artifact after successful publication; do not install stock APKs from this kit (none are included). Keep the existing APK signing key and app data. All packages require manual review and explicit enablement. Use disposable playlists/queues for write tests; do not enable optional write fixtures together. Stop on unexpected behavior.\n\nFill results-template.json only with real observations. NOT AVAILABLE and NOT TESTED are not PASS. The copied checklist contains historical version sections; use the exact links below for this build. Production candidates remain unlisted until real validation.\n\n## Immutable package links\n"+links+"\n\nCatalog fixture: "+kit.catalogFixture.url+"\n\nUnvalidated candidate testing catalog (add manually as a custom source, never the production source): https://raw.githubusercontent.com/"+repo+"/"+commit+"/catalog-testing.json\n\nSee combined-checklist.md for detailed checks. The kit does not contain Spotify APKs, device data, account information, credentials or signing keys.\n";
    mkdirSync(output);
    for(const file of files){const destination=resolve(output,file.path);mkdirSync(dirname(destination),{recursive:true});writeFileSync(destination,file.bytes,{flag:"wx"});}
    writeFileSync(resolve(output,"manifest.json"),JSON.stringify(kit,null,2)+"\n",{flag:"wx"});
    writeFileSync(resolve(output,"results-template.json"),JSON.stringify(results,null,2)+"\n",{flag:"wx"});
    writeFileSync(resolve(output,"README.md"),guide,{flag:"wx"});
    writeFileSync(resolve(output,"combined-checklist.md"),checklist,{flag:"wx"});
    return kit;
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    if(process.argv.length!==4)throw Error("Usage: node sdk/validation-kit.mjs owner/repo <new-output-directory>");
    const root=realpathSync("."),commit=execFileSync("git",["rev-parse","HEAD"],{cwd:root,encoding:"utf8"}).trim();
    // Ensure the copied source fixtures/checklist match the commit named in every URL.
    execFileSync("git",["diff","--exit-code","HEAD","--","examples","addons","docs/device-validation-1.9.2.md","gradle.properties"],{cwd:root,stdio:"pipe"});
    const kit=buildKit(root,process.argv[3],process.argv[2],commit);
    console.log("Prepared "+kit.fixtures.length+" review-only packages for "+kit.version+" at "+commit+". No device tests marked PASS.");
}
