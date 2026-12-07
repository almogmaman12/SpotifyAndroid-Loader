import test from "node:test";
import assert from "node:assert/strict";
import {targetTypes,manifestTypes} from "./target-types.mjs";
test("each API exposes only its versioned methods and namespaces",()=>{
    for(let api=1;api<=22;api++){
        const types=targetTypes(api);
        for(const [feature,min] of [["readonly Storage:",2],["skipNext()",3],["readonly Playlists:",4],["page(offset",5],["readonly Library:",5],["extended()",6],["readonly Volume:",6],['"pageAction"',7],["timeline()",8],["readonly Queue:",8],['"queueChanged"',9],['"surfaceAction"',11],["nativeState()",12],["nativeSnapshot()",12],['"nativeStateChanged"',13],["setShuffle(",14],["add(uri:",14],["remove(index:",15],["move(from:",15],["addTrack(playlistUri:",16],["readonly Network:",17],["readonly Lists:",18],["removeReviewed(",19],["moveReviewedToEnd(",19],["editToken?:",19],["moveReviewedBefore(",20],["create(name:",21],["readonly Lyrics:",22]])
            assert.equal(types.includes(feature),api>=min,feature+" at API "+api);
    }
    assert.throws(()=>targetTypes(23));assert.throws(()=>targetTypes(0));assert.throws(()=>targetTypes(2.5));
});

const packageFor=(permissions,extra={})=>JSON.stringify({api:11,runtime:"javascript-v11",id:"scope-test",name:"Scope Test",version:1,permissions:["player.read",...permissions],script:"void 0;",...extra});
test("manifest types expose only approved capabilities and events",()=>{
    const scoped=manifestTypes(packageFor(["library.tracks","volume.write","queue.read","events.playback","logs.write"]));
    const exposed=scoped.split("declare const Spotify:")[1];
    assert.match(exposed,/Pick<SpotifyCapabilityTypes\["Library"\], "likedSongs">/);
    assert.match(exposed,/Pick<SpotifyCapabilityTypes\["Volume"\], "set">/);
    assert.match(exposed,/Pick<SpotifyCapabilityTypes\["Queue"\], "snapshot">/);
    assert.doesNotMatch(exposed,/skipNext|pause|timeline|Notifications|Storage|Playlists/);
    assert.match(scoped,/on\(event: [^\n]*"queueChanged"/);
    assert.doesNotMatch(scoped,/on\(event: [^\n]*"playbackChanged"|"surfaceAction"|"timer"/);
    assert.throws(()=>manifestTypes(packageFor(["unknown.permission"])));
    assert.throws(()=>manifestTypes(packageFor(["player.transport"])));
});

test("native state event requires its separate API 13 scope",()=>{
    const build=permissions=>manifestTypes(packageFor(permissions,{api:13,runtime:"javascript-v13"}));
    assert.doesNotMatch(build(["native.state"]),/"nativeStateChanged"/);
    assert.match(build(["native.state","events.nativeState"]),/"nativeStateChanged"/);
    assert.throws(()=>build(["events.nativeState"]));
    assert.throws(()=>manifestTypes(packageFor(["native.state","events.nativeState"],{api:12,runtime:"javascript-v12"})));
});

test("API 14 write scopes are distinct and require ui.pages",()=>{
    const build=permissions=>manifestTypes(packageFor(permissions,{api:14,runtime:"javascript-v14"})).split("declare const Spotify:")[1];
    assert.match(build(["ui.pages","native.options.write"]),/"setShuffle"/);
    assert.doesNotMatch(build(["ui.pages","native.options.write"]),/"add"/);
    assert.match(build(["ui.pages","native.queue.add"]),/"add"/);
    assert.doesNotMatch(build(["ui.pages","native.queue.add"]),/"setShuffle"/);
    assert.throws(()=>build(["native.queue.add"]));
});

test("API 15 queue editing requires read and UI scopes",()=>{
    const build=permissions=>manifestTypes(packageFor(permissions,{api:15,runtime:"javascript-v15"})).split("declare const Spotify:")[1];
    assert.match(build(["ui.pages","native.queue","native.queue.edit"]),/"remove" \| "move"/);
    assert.doesNotMatch(build(["ui.pages","native.queue"]),/"move"/);
    assert.doesNotMatch(build(["ui.pages","native.queue","native.queue.edit"]),/"add"/);
    assert.throws(()=>build(["ui.pages","native.queue.edit"]));
});

test("API 16 playlist append requires dedicated write, read and page scopes",()=>{
    const build=permissions=>manifestTypes(packageFor(permissions,{api:16,runtime:"javascript-v16"})).split("declare const Spotify:")[1];
    assert.match(build(["ui.pages","playlist.read","playlist.add"]),/"addTrack"/);
    assert.doesNotMatch(build(["ui.pages","playlist.read"]),/"addTrack"/);
    assert.throws(()=>build(["ui.pages","playlist.add"]));
});
