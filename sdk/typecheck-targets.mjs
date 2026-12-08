// Run using an installed TypeScript compiler (no implicit dependency installation).
import { mkdtempSync,writeFileSync,rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { spawnSync } from "node:child_process";
import { targetTypes,manifestTypes } from "./target-types.mjs";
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
    [11,"Spotify.Events.on('surfaceAction',t=>Spotify.Logs.info(t.targetUri||''));","Spotify.Player.nativeState();"],
    [12,"Spotify.Player.nativeState()?.shuffle; Spotify.Queue.nativeSnapshot()?.next;","Spotify.Events.on('nativeStateChanged',()=>{});"],
    [13,"Spotify.Events.on('nativeStateChanged',()=>{Spotify.Player.nativeState()?.shuffle;});","Spotify.Player.setShuffle(true);"],
    [14,"Spotify.Player.setShuffle(true); Spotify.Player.setRepeatTrack(false); Spotify.Queue.add('spotify:track:0000000000000000000001');","Spotify.Queue.remove(0,'1','x');"],
    [15,"Spotify.Queue.remove(0,'1','spotify:track:0000000000000000000001'); Spotify.Queue.move(0,1,'1','spotify:track:0000000000000000000001');","Spotify.Playlists.addTrack('p','t');"],
    [16,"Spotify.Playlists.addTrack('spotify:playlist:0000000000000000000001','spotify:track:0000000000000000000002');","Spotify.Network.response();"],
    [17,"Spotify.Network.response()?.slice(0,20);","Spotify.Lists.page();"],
    [18,"Spotify.Lists.page()?.items[0]?.uri;","Spotify.Playlists.removeReviewed(0,'x','y');"],
    [19,"Spotify.Lists.page()?.items[0]?.editToken; Spotify.Playlists.removeReviewed(0,'x','y'); Spotify.Playlists.moveReviewedToEnd(0,'x','y');","Spotify.Playlists.moveReviewedBefore(0,'x','y',1,'x','z');"],
    [20,"Spotify.Playlists.moveReviewedBefore(0,'x','y',1,'x','z');","Spotify.Playlists.create('Test');"],
    [21,"Spotify.Playlists.create('Disposable test playlist');","Spotify.Lyrics.currentLine();"],
    [22,"Spotify.Lyrics.currentLine()?.startMs;","Spotify.Lyrics.currentLine(0);"],
    [23,"Spotify.Lyrics.currentLine()?.startMs;","Spotify.UiSlots.mount();"]
];
try{
    for(const [api,valid,invalid] of cases){
        const types=join(dir,"api"+api+".d.ts"),script=join(dir,"test"+api+".ts");
        writeFileSync(types,targetTypes(api));writeFileSync(script,valid+"\n// @ts-expect-error Unsupported API\n"+invalid+"\n");
        const result=spawnSync(process.argv[2]||"tsc",["--noEmit","--strict","--target","ES2020","--lib","ES2020",types,script],{encoding:"utf8",shell:process.platform==="win32"});
        if(result.error)throw result.error;
        if(result.status!==0)throw Error("Type check failed for API "+api+"\n"+result.stdout+result.stderr);
    }
    const scopedCases=[
        [["logs.write","volume.write","library.tracks","events.playback","queue.read"],
            "Spotify.Logs.info('ok'); Spotify.Volume.set(500); Spotify.Library.likedSongs(); Spotify.Events.on('queueChanged',()=>{});",
            ["Spotify.Storage.get('x');","Spotify.Volume.get();","Spotify.Library.snapshot();","Spotify.Player.timeline();","Spotify.Events.on('timer',()=>{});","Spotify.Events.on('playbackChanged',()=>{});","Spotify.Player.pause();"]],
        [["timeline.read","events.playback","player.skip","ui.pages","player.transport"],
            "Spotify.Player.pause(); Spotify.Player.skipNext(); Spotify.Player.timeline(); Spotify.Events.on('playbackChanged',()=>{});",
            ["Spotify.Queue.snapshot();","Spotify.Player.playContext('spotify:playlist:x');","Spotify.Events.on('queueChanged',()=>{});","Spotify.Events.on('surfaceAction',()=>{});"]],
        [[], "Spotify.Player.currentTrack(); Spotify.Settings.get('x');",
            ["Spotify.Notifications.toast('test');","Spotify.Storage.set('x','y');","Spotify.Player.skipNext();","Spotify.Events.on('pageAction',()=>{});"]]
    ];
    for(const [i,[permissions,valid,invalid]] of scopedCases.entries()){
        const types=join(dir,"scoped"+i+".d.ts"),script=join(dir,"scoped"+i+".ts");
        writeFileSync(types,manifestTypes(JSON.stringify({api:11,runtime:"javascript-v11",id:"scope-test",name:"Scope Test",version:1,permissions:["player.read",...permissions],script:"void 0;"})));
        writeFileSync(script,valid+"\n"+invalid.map(line=>"// @ts-expect-error Undeclared permission\n"+line).join("\n")+"\n");
        const result=spawnSync(process.argv[2]||"tsc",["--noEmit","--strict","--target","ES2020","--lib","ES2020",types,script],{encoding:"utf8",shell:process.platform==="win32"});
        if(result.error)throw result.error;
        if(result.status!==0)throw Error("Manifest type check failed for case "+i+"\n"+result.stdout+result.stderr);
    }
    console.log("All twenty-three API targets and manifest-scoped type-check fixtures passed.");
}finally{rmSync(dir,{recursive:true,force:true});}
