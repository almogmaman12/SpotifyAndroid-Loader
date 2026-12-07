// Verifies a maintainer's completed device report against an already released immutable beta.
import {readFileSync,lstatSync} from "node:fs";
import {createHash} from "node:crypto";
import {execFileSync} from "node:child_process";
import {pathToFileURL} from "node:url";
import {parseStrictObject} from "./strict-json.mjs";
import {CORE_CHECKS,statuses} from "./validation-kit.mjs";
const hash=b=>createHash("sha256").update(b).digest("hex");
const digest=s=>typeof s==="string"&&/^[a-f0-9]{64}$/.test(s);
const commit=s=>typeof s==="string"&&/^[a-f0-9]{40}$/.test(s);
const repo=s=>typeof s==="string"&&/^[A-Za-z0-9-]+\/[A-Za-z0-9_.-]+$/.test(s);
const version=s=>typeof s==="string"&&/^[0-9]+\.[0-9]+\.[0-9]+$/.test(s);
const pathPattern=/^(examples|addons)\/[a-z0-9][a-z0-9._-]{0,63}\/addon\.json$/;
const optional=new Set(["examples/volume-control/addon.json","examples/settings-skip/addon.json","examples/playlist-context/addon.json"]);
const fail=m=>{throw Error("Device release gate: "+m);};
const plain=o=>o!==null&&typeof o==="object"&&!Array.isArray(o);
function exact(o,keys){
    return plain(o)&&Object.keys(o).length===keys.length&&keys.every(k=>Object.hasOwn(o,k));
}
function observation(o,label,required,packageHash){
    const keys=packageHash===undefined?["status","notes"]:["status","notes","sha256"];
    if(!exact(o,keys)||!statuses.includes(o.status)||typeof o.notes!=="string"||o.notes.length>500||/[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]/.test(o.notes))fail("Invalid observation: "+label);
    if(packageHash!==undefined&&o.sha256!==packageHash)fail("Fixture digest mismatch: "+label);
    if(o.status==="FAIL"||required&&o.status!=="PASS")fail(label+" is "+o.status);
    if(o.notes.trim().length<3)fail("Record an actual observation or a reason: "+label);
    return o.status==="PASS";
}
export function verifyReport(kit,report,expected,inventory,listed=[]){
    if(!repo(expected.repo)||!version(expected.version)||!commit(expected.sourceCommit)||!digest(expected.patchSha256))fail("Invalid expected beta identity");
    if(!plain(kit)||kit.schema!==1||kit.repo!==expected.repo||kit.sourceCommit!==expected.sourceCommit||kit.version!==expected.version||kit.deviceValidation!=="NOT TESTED"||
        !plain(kit.patchBundle)||kit.patchBundle.sha256!==expected.patchSha256||kit.patchBundle.filename!=="patches-"+expected.version+".mpp"||
        !Number.isSafeInteger(kit.patchBundle.bytes)||kit.patchBundle.bytes!==expected.patchBytes)fail("Manifest does not match released beta");
    if(!Array.isArray(kit.fixtures)||!kit.fixtures.length||kit.fixtures.length>128||!plain(inventory))fail("Invalid fixture inventory");
    const paths=kit.fixtures.map(x=>x?.path);
    if(paths.some(p=>typeof p!=="string"||!pathPattern.test(p))||new Set(paths).size!==paths.length||paths.length!==Object.keys(inventory).length||paths.some(p=>!Object.hasOwn(inventory,p)))fail("Incomplete source fixture inventory");
    for(const x of kit.fixtures){
        const category=x.path.startsWith("addons/")?"candidate":optional.has(x.path)?"optional-fixture":"fixture";
        if(!digest(x.sha256)||x.sha256!==inventory[x.path]||x.category!==category||
            x.url!=="https://raw.githubusercontent.com/"+expected.repo+"/"+expected.sourceCommit+"/"+x.path)fail("Fixture identity mismatch: "+x.path);
    }
    const cat=kit.catalogFixture;
    if(!plain(cat)||cat.path!=="examples/catalog-media/catalog-v3.json"||cat.sha256!==expected.catalogSha256||!digest(cat.sha256)||
        cat.url!=="https://raw.githubusercontent.com/"+expected.repo+"/"+expected.sourceCommit+"/"+cat.path)fail("Catalog fixture mismatch");
    if(!exact(report,["schema","sourceCommit","version","patchSha256","androidSdk","webViewVersion","spotifyVersion","checks","fixtures","catalog","allowedStatuses"])||
        report.schema!==1||report.sourceCommit!==expected.sourceCommit||report.version!==expected.version||report.patchSha256!==expected.patchSha256||
        !Number.isInteger(report.androidSdk)||report.androidSdk<26||report.androidSdk>100||typeof report.webViewVersion!=="string"||!/^[0-9]{1,4}(\.[0-9]{1,8}){1,4}$/.test(report.webViewVersion)||
        report.spotifyVersion!=="9.2.4.2644"||!Array.isArray(report.allowedStatuses)||JSON.stringify(report.allowedStatuses)!==JSON.stringify(statuses))fail("Report identity or environment incomplete");
    if(!exact(report.checks,CORE_CHECKS)||!exact(report.fixtures,paths))fail("Missing or unexpected check entries");
    for(const k of CORE_CHECKS)observation(report.checks[k],k,true);
    observation(report.catalog,"catalog",true);
    let required=0,passed=0,optionalPending=0;
    for(const x of kit.fixtures){
        const mustPass=x.category==="fixture"||listed.includes(x.path);
        if(mustPass)required++;
        if(observation(report.fixtures[x.path],x.path,mustPass,x.sha256))passed++;
        else optionalPending++;
    }
    return {schema:1,sourceCommit:expected.sourceCommit,version:expected.version,patchSha256:expected.patchSha256,requiredChecks:CORE_CHECKS.length+1+required,passedFixtures:passed,optionalPending,androidSdk:report.androidSdk,webViewVersion:report.webViewVersion,spotifyVersion:report.spotifyVersion,attestation:"maintainer-reported; not independently verified"};
}
function read(path,max){
    const s=lstatSync(path);if(!s.isFile()||s.size<=0||s.size>max)fail("Invalid file input");
    return readFileSync(path);
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const [manifestPath,reportPath,artifactPath,owner,release,source]=process.argv.slice(2);
    if(process.argv.length!==8||!repo(owner)||!version(release)||!commit(source))fail("Usage: node sdk/validation-report.mjs <manifest.json> <results.json> <patch.mpp> <owner/repo> <version> <source-commit>");
    const manifestRaw=read(manifestPath,262144),reportRaw=read(reportPath,262144),artifact=read(artifactPath,128*1024*1024);
    const git=(args)=>execFileSync("git",args,{maxBuffer:4*1024*1024});
    const files=git(["ls-tree","-r","--name-only",source,"--","examples","addons"]).toString("utf8").split("\n").filter(p=>pathPattern.test(p));
    if(files.length>128)fail("Too many source fixtures");
    const inventory=Object.fromEntries(files.map(p=>[p,hash(git(["show",source+":"+p]))]));
    const catalog=git(["show",source+":catalog-v3.json"]),fixture=git(["show",source+":examples/catalog-media/catalog-v3.json"]);
    const listed=parseStrictObject(catalog.toString("utf8"),262144).addons;
    if(!Array.isArray(listed)||listed.some(x=>!plain(x)||typeof x.path!=="string"))fail("Invalid published source catalog");
    for(const entry of listed)if(!Object.hasOwn(inventory,entry.path)||entry.sha256!==inventory[entry.path])fail("Listed package lacks exact validation fixture");
    const result=verifyReport(parseStrictObject(manifestRaw.toString("utf8"),262144),parseStrictObject(reportRaw.toString("utf8"),262144),
        {repo:owner,version:release,sourceCommit:source,patchSha256:hash(artifact),patchBytes:artifact.length,catalogSha256:hash(fixture)},inventory,listed.map(x=>x.path));
    console.log(JSON.stringify({...result,reportSha256:hash(reportRaw),manifestSha256:hash(manifestRaw)},null,2));
}
