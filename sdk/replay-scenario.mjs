// Bounded custom test input for the trusted-local-code replay CLI only.
import {parseStrictObject} from "./strict-json.mjs";
const track=/^spotify:track:[A-Za-z0-9]{22}$/;
const target=(surface,uri)=>surface==="home"?uri==="":typeof uri==="string"&&
    (surface==="nowPlaying"?track.test(uri):new RegExp("^spotify:"+surface+":[A-Za-z0-9]{22}$").test(uri));
const fields=new Set(["event","uri","name","artist","album","artistUris","trackChanged","contextChanged","occurrenceChanged","contextUri","trackUid","actionKey","surface","targetUri","playbackChanged","queueChanged","playlist","playlistScan","library","extendedLibrary","likedTracks","volume","timeline","queue","nativeState","nativeQueue","networkResponse","nativeListPage","lyricsLine"]);
const own=(v,k)=>Object.hasOwn(v,k);
const plain=v=>v!==null&&typeof v==="object"&&!Array.isArray(v);
const fail=message=>{throw Error("Invalid replay scenario: "+message);};
export function validateScenario(raw,pkg){
    const s=parseStrictObject(raw,65536);
    if(!Array.isArray(s.events)||s.events.length<1||s.events.length>16||Object.keys(s).some(k=>!["events","initialStorage"].includes(k)))fail("provide 1–16 events");
    const storage=own(s,"initialStorage")?s.initialStorage:{};
    if(!plain(storage)||Object.keys(storage).length>32||Buffer.byteLength(JSON.stringify(storage))>8192||
       Object.entries(storage).some(([k,v])=>!/^[A-Za-z0-9_.-]{1,48}$/.test(k)||typeof v!=="string"||v.length>512)||
       Object.keys(storage).length&&!pkg.permissions.includes("storage.local"))fail("initial storage");
    const allowed=["state"];
    const has=k=>pkg.permissions.includes(k);
    if(pkg.api>=5){allowed.push("startup");if(has("events.timer"))allowed.push("timer");}
    if(pkg.api>=7&&has("ui.pages"))allowed.push("pageAction");
    if(pkg.api>=9&&has("events.playback"))allowed.push("mediaChanged");
    if(pkg.api>=11&&has("ui.actions"))allowed.push("surfaceAction");
    if(pkg.api>=13&&has("native.state")&&has("events.nativeState"))allowed.push("nativeStateChanged");
    const pages=(pkg.pages||[]).flatMap(p=>p.rows).filter(r=>r.type==="action");
    const events=s.events.map(e=>{
        if(!plain(e)||Object.keys(e).some(k=>!fields.has(k))||!allowed.includes(e.event))fail("unknown event or field");
        const surface=e.event==="surfaceAction";
        if(typeof e.uri!=="string"||(!track.test(e.uri)&&!(surface&&e.uri==="")))fail("track URI");
        for(const k of ["name","artist","album","contextUri","trackUid"])if(own(e,k)&&(typeof e[k]!=="string"||e[k].length>256))fail(k);
        if(own(e,"artistUris")&&(!Array.isArray(e.artistUris)||e.artistUris.length>16||e.artistUris.some(v=>typeof v!=="string"||v.length>256)))fail("artistUris");
        for(const k of ["trackChanged","contextChanged","occurrenceChanged","playbackChanged","queueChanged"])if(own(e,k)&&typeof e[k]!=="boolean")fail(k);
        if(e.event!=="state"&&(e.trackChanged===true||e.contextChanged===true||e.occurrenceChanged===true))fail("track change flags only on state events");
        if(e.event==="pageAction"){
            if(typeof e.actionKey!=="string"||!pages.some(r=>r.key===e.actionKey))fail("undeclared page action");
        }else if(surface){
            const a=(pkg.actions||[]).find(r=>r.key===e.actionKey&&r.surface===e.surface);
            if(!a||!target(a.surface,e.targetUri)||(a.surface==="nowPlaying"&&e.targetUri!==e.uri))fail("undeclared or mismatched surface action");
        }else if(own(e,"actionKey"))fail("unexpected action key");
        if(!surface&&(own(e,"surface")||own(e,"targetUri")))fail("unexpected surface fields");
        if(e.event==="mediaChanged"){
            if(!(e.playbackChanged===true&&has("timeline.read")||e.queueChanged===true&&has("queue.read")))fail("no permitted media change");
        }else if(own(e,"playbackChanged")||own(e,"queueChanged"))fail("unexpected media change flags");
        if(own(e,"nativeListPage")&&(e.event!=="pageAction"||!has("native.pages.read")||!plain(e.nativeListPage)||!(pkg.pageReads||[]).some(r=>r.action===e.actionKey&&r.source===e.nativeListPage.source&&r.limit===e.nativeListPage.limit)||!Number.isInteger(e.nativeListPage.offset)||e.nativeListPage.offset<0||e.nativeListPage.offset>100000||!Array.isArray(e.nativeListPage.items)||e.nativeListPage.items.length>e.nativeListPage.limit))fail("invalid synthetic native page");
        if(own(e,"nativeListPage")&&e.nativeListPage.items.some(row=>row&&own(row,"editToken")&&(pkg.api<19||!has("playlist.edit")||e.nativeListPage.source!=="playlist"||typeof row.editToken!=="string"||!/^[a-f0-9]{64}$/.test(row.editToken))))fail("invalid synthetic edit token");
        if(own(e,"lyricsLine")){const l=e.lyricsLine;if(e.event!=="pageAction"||pkg.api<22||!has("lyrics.read")||!plain(l)||Object.keys(l).length!==5||l.source!=="spotifyRenderedLyrics"||!Number.isInteger(l.startMs)||l.startMs<0||!Number.isInteger(l.positionMs)||l.positionMs<l.startMs||l.positionMs>999999999||!(l.nextStartMs===null||Number.isInteger(l.nextStartMs)&&l.nextStartMs>l.positionMs&&l.nextStartMs<=999999999)||typeof l.text!=="string"||l.text.length>240)fail("invalid synthetic lyrics line");}
        if(own(e,"networkResponse")&&(e.event!=="pageAction"||!has("network.get")||!(pkg.resources||[]).some(r=>r.action===e.actionKey)||typeof e.networkResponse!=="string"||Buffer.byteLength(e.networkResponse)>8192))fail("invalid synthetic network response");
        if(own(e,"nativeQueue")&&e.event!=="pageAction")fail("native queue is page-action only");
        // Nested snapshot payloads are synthetic, not a validator of native wire data.
        for(const k of ["playlist","playlistScan","library","extendedLibrary","likedTracks","volume","timeline","queue","nativeState","nativeQueue"])
            if(own(e,k)&&e[k]!==null&&!plain(e[k]))fail(k);
        return {...e,trackChanged:e.event==="state"?(e.trackChanged??true):false};
    });
    return {events,initialStorage:storage};
}
