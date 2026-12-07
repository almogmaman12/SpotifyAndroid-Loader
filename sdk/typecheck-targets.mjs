// Run using an installed TypeScript compiler (no implicit dependency installation).
import { mkdtempSync,writeFileSync,rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { spawnSync } from "node:child_process";
import { targetTypes } from "./target-types.mjs";
const dir=mkdtempSync(join(tmpdir(),"loader-types-"));
const cases=[
    [1,"Spotify.Player.currentTrack().uri; Spotify.Notifications.toast('test');","Spotify.Storage.get('x');"],
    [2,"Spotify.Storage.set('x','1'); Spotify.Logs.info('ok');","Spotify.Player.skipNext();"],
    [3,"Spotify.Player.skipNext(); Spotify.Settings.get('x');","Spotify.Playlists.current();"],
    [4,"Spotify.Playlists.current(); Spotify.Player.playContext('spotify:playlist:x');","Spotify.Playlists.page();"],
    [5,"Spotify.Playlists.page(); Spotify.Library.snapshot();","Spotify.Library.extended();"],
    [6,"Spotify.Library.extended(); Spotify.Volume.get();","Spotify.Events.on('pageAction',()=>{});"],
    [7,"Spotify.Events.on('pageAction',()=>{});","Spotify.Player.timeline();"],
    [8,"Spotify.Queue.snapshot(); Spotify.Player.seek(1000);","Spotify.Events.on('queueChanged',()=>{});"],
    [9,"Spotify.Events.on('queueChanged',()=>{});","Spotify.Player.nonexistent();"],
    [10,"Spotify.Player.currentTrack();","Spotify.Events.on('surfaceAction',()=>{});"],
    [11,"Spotify.Events.on('surfaceAction',t=>Spotify.Logs.info(t.targetUri||''));","Spotify.Theme.apply();"]
];
try{
    for(const [api,valid,invalid] of cases){
        const types=join(dir,"api"+api+".d.ts"),script=join(dir,"test"+api+".ts");
        writeFileSync(types,targetTypes(api));writeFileSync(script,valid+"\n// @ts-expect-error Unsupported API\n"+invalid+"\n");
        const result=spawnSync(process.argv[2]||"tsc",["--noEmit","--strict","--target","ES2020","--lib","ES2020",types,script],{encoding:"utf8",shell:process.platform==="win32"});
        if(result.error)throw result.error;
        if(result.status!==0)throw Error("Type check failed for API "+api+"\n"+result.stdout+result.stderr);
    }
    console.log("All eleven API type-check targets passed.");
}finally{rmSync(dir,{recursive:true,force:true});}
