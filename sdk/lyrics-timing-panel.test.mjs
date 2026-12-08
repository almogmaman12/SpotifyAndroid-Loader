import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {validate} from "./validate-addon.mjs";
import {mockProgram} from "./mock-program.mjs";

const pkg = validate(readFileSync("examples/native-lyrics/addon.json", "utf8"));
const event = {
    uri: "spotify:track:0000000000000000000001",
    event: "pageAction",
    trackChanged: false,
    actionKey: "inspect"
};
const sample = {source:"spotifyRenderedLyrics", startMs:1000, positionMs:2000, nextStartMs:3000};
const run = (changes={}, storage={}) => JSON.parse(runInNewContext(
    mockProgram(pkg, {...event, ...changes}, storage), {}, {timeout:1000}
));

test("optional panel samples progress and never even reads the text property", () => {
    const handlers = new Map(), saved = new Map([["text","legacy word value"]]);
    const line = Object.defineProperty({...sample}, "text", {
        get(){throw new Error("Do not access lyric words");}
    });
    const mock = {
        Lyrics: {currentLine: () => line},
        Events: {on: (event, fn) => handlers.set(event, fn)},
        Storage: {set: (k,v) => saved.set(k,v), remove: k => saved.delete(k)}
    };
    runInNewContext(pkg.script, {Spotify:mock}, {timeout:1000});
    handlers.get("pageAction")(event);
    assert.equal(saved.get("progress"), "50");
    assert.equal(saved.get("start"), "1000");
    assert.equal(saved.get("position"), "2000");
    assert.equal(saved.get("next"), "3000");
    assert.equal(saved.has("text"), false);
    assert.deepEqual(pkg.permissions, ["player.read","ui.pages","storage.local","timeline.read","lyrics.read"]);
});

test("missing or invalid observations erase prior sample and do not guess progress", () => {
    const initial = {text:"legacy",start:"1000",position:"2000",next:"3000",progress:"50"};
    for(const line of [null, {...sample,source:"unknown"}, {...sample,nextStartMs:2000},
        {...sample,startMs:2001}, {...sample,positionMs:1000.5}, {...sample,positionMs:Number.MAX_SAFE_INTEGER}]){
        const out = run({lyricsLine:line}, initial);
        assert.deepEqual(Object.keys(out.storage), ["status"]);
        assert.match(out.storage.status, /^Timing unavailable/);
        assert.deepEqual(out.commands, []);
        assert.equal(out.log, "");
        assert.equal(out.toast, "");
    }
    const terminal = run({lyricsLine:{...sample,nextStartMs:null}}, initial).storage;
    assert.equal(terminal.start, "1000");
    assert.equal(terminal.position, "2000");
    assert.equal(terminal.next, undefined);
    assert.equal(terminal.progress, undefined);
    assert.match(terminal.status, /next line time is unavailable/);
});

test("sample can be cleared manually and is invalidated on identity and startup events", () => {
    const storage = run({lyricsLine:sample}).storage;
    assert.deepEqual(run({actionKey:"clear"},storage).storage, {});
    assert.deepEqual(run({event:"startup"},storage).storage, {});
    for(const flag of ["trackChanged", "contextChanged", "occurrenceChanged"]){
        assert.deepEqual(run({event:"state", [flag]:true},storage).storage, {});
    }
    assert.deepEqual(run({event:"pageAction",actionKey:"unknown"},storage).storage, storage);
});
