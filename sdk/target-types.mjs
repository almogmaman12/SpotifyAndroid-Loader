import { readFileSync, writeFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { validate } from "./validate-addon.mjs";
import { MAX_ADDON_API } from "./manifest-contract.mjs";
const source=readFileSync(new URL("./index.d.ts",import.meta.url),"utf8");
const line=name=>{
    const found=source.split("\n").find(s=>s.trimStart().startsWith("readonly "+name+":"));
    if(!found)throw Error("Missing type declaration: "+name);return found.trim();
};
const part=(value,start,end)=>{
    const i=value.indexOf(start),j=end?value.indexOf(end,i+start.length):value.length;
    if(i<0||j<0)throw Error("Type anchor missing: "+start);return value.slice(i,j);
};
function generate(api,manifest){
    if(!Number.isInteger(api)||api<1||api>MAX_ADDON_API)throw Error("API must be an integer 1-"+MAX_ADDON_API);
    const has=scope=>!manifest||manifest.permissions.includes(scope);
    const track=["readonly uri: string"];
    if(api>=2)track.push("readonly name?: string","readonly artist?: string","readonly album?: string","readonly artistUris?: readonly string[]");
    if(api>=4)track.push("readonly contextUri?: string","readonly trackChanged?: boolean","readonly contextChanged?: boolean");
    if(api>=5)track.push("readonly event?: string");
    if(api>=6)track.push("readonly trackUid?: string","readonly occurrenceChanged?: boolean");
    if(api>=7&&has("ui.pages")||api>=11&&has("ui.actions"))track.push("readonly actionKey?: string");
    if(api>=9&&has("events.playback")&&has("timeline.read"))track.push("readonly playbackChanged?: boolean");
    if(api>=9&&has("events.playback")&&has("queue.read"))track.push("readonly queueChanged?: boolean");
    if(api>=11&&has("ui.actions")){if(!track.includes("readonly actionKey?: string"))track.push("readonly actionKey?: string");track.push("readonly surface?: 'track' | 'artist' | 'playlist' | 'home' | 'nowPlaying'"+(api>=17?" | 'album'":""),"readonly targetUri?: string");}
    const events=["trackChanged"];
    if(api>=4)events.push("contextChanged");if(api>=5){events.push("startup");if(has("events.timer"))events.push("timer");}
    if(api>=6)events.push("occurrenceChanged");if(api>=7&&has("ui.pages"))events.push("pageAction");if(api>=9&&has("events.playback")){if(has("timeline.read"))events.push("playbackChanged");if(has("queue.read"))events.push("queueChanged");}
    if(api>=11&&has("ui.actions"))events.push("surfaceAction");
    if(api>=13&&has("events.nativeState")&&has("native.state"))events.push("nativeStateChanged");
    const player=["currentTrack(): SpotifyTrack"];
    if(api>=3)player.push("skipNext(): void");
    if(api>=4)player.push("state(): { readonly track: SpotifyTrack; readonly contextUri: string | null }","playContext(uri: string): void");
    if(api>=8)player.push(part(line("Player"),"timeline():","; nativeState():").trim());
    if(api>=12)player.push(part(line("Player"),"nativeState():","; setShuffle(").trim());
    if(api>=14)player.push(part(line("Player"),"setShuffle("," };").trim());
    const members=["readonly Events: { on(event: "+events.map(JSON.stringify).join(" | ")+", handler: (track: SpotifyTrack) => void): void };","readonly Player: { "+player.join("; ")+" };",line("Notifications")];
    if(api>=2)members.push(line("Storage"),line("Logs"));
    if(api>=3)members.push(line("Settings"));
    if(api>=4){
        let declaration=line("Playlists");
        if(api===4)declaration=part(declaration,"readonly Playlists:","; page(")+" };";
        else if(api<16)declaration=part(declaration,"readonly Playlists:","; addTrack(")+" };";
        else if(api<19)declaration=part(declaration,"readonly Playlists:","; removeReviewed(")+" };";
        else if(api<20)declaration=part(declaration,"readonly Playlists:","; moveReviewedBefore(")+" };";
        else if(api<21)declaration=part(declaration,"readonly Playlists:","; create(")+" };";
        members.push(declaration);
    }
    if(api>=5){
        let declaration=line("Library");
        if(api===5)declaration=part(declaration,"readonly Library:","; extended(")+" };";
        members.push(declaration);
    }
    if(api>=6)members.push(line("Volume"));
    if(api>=8)members.push(api>=15?line("Queue"):api>=14?part(line("Queue"),"readonly Queue:","; remove(")+" };":api>=12?part(line("Queue"),"readonly Queue:","; add(")+" };":part(line("Queue"),"readonly Queue:","; nativeSnapshot():")+" };");
    if(api>=17)members.push(line("Network"));
    if(api>=22)members.push(line("Lyrics"));
    if(api>=18)members.push(api>=19&&has("playlist.edit")?line("Lists"):line("Lists").replace(";readonly editToken?:string",""));
    const header="// Generated for javascript-v"+api+". Permissions remain separately enforced at runtime.\ninterface SpotifyTrack { "+track.join("; ")+"; }\n";
    const body=members.join("\n    ");
    if(!manifest)return header+"declare const Spotify: {\n    "+body+"\n};\n";
    // Keep the version-specific shapes in a type-only interface, then expose only allowed methods.
    // A missing namespace is deliberately a compile error, even where Android supplies a denying stub.
    const visible=[];
    const pick=(ns,keys)=>{if(keys.length)visible.push("readonly "+ns+": Pick<SpotifyCapabilityTypes["+JSON.stringify(ns)+"], "+keys.map(JSON.stringify).join(" | ")+">;");};
    pick("Events",["on"]);
    const methods=["currentTrack"];
    if(api>=3&&has("player.skip"))methods.push("skipNext");
    if(api>=4){methods.push("state");if(has("player.play"))methods.push("playContext");}
    if(api>=8&&has("timeline.read"))methods.push("timeline");
    if(api>=8&&has("player.transport"))methods.push("pause","resume","previous","seek");
    if(api>=12&&has("native.state"))methods.push("nativeState");
    if(api>=14&&has("native.options.write"))methods.push("setShuffle","setRepeatContext","setRepeatTrack");
    pick("Player",methods);
    if(has("notifications.show"))pick("Notifications",["toast"]);
    if(api>=2&&has("storage.local"))pick("Storage",["get","set","remove"]);
    if(api>=2&&has("logs.write"))pick("Logs",["info"]);
    if(api>=3)pick("Settings",["get"]);
    if(api>=4){
        const playlist=[];
        if(has("playlist.read")){playlist.push("current");if(api>=5)playlist.push("page");}
        if(api>=16&&has("playlist.add"))playlist.push("addTrack");
        if(api>=19&&has("playlist.edit"))playlist.push("removeReviewed","moveReviewedToEnd");
        if(api>=20&&has("playlist.edit"))playlist.push("moveReviewedBefore");
        if(api>=21&&has("playlist.create"))playlist.push("create");
        pick("Playlists",playlist);
    }
    if(api>=5){
        const library=[];
        if(has("library.read")){library.push("snapshot");if(api>=6)library.push("extended");}
        if(api>=6&&has("library.tracks"))library.push("likedSongs");
        pick("Library",library);
    }
    if(api>=6)pick("Volume",[...(has("volume.read")?["get"]:[]),...(has("volume.write")?["set"]:[])]);
    if(api>=8)pick("Queue",[...(has("queue.read")?["snapshot"]:[]),...(api>=12&&has("native.queue")?["nativeSnapshot"]:[]),...(api>=14&&has("native.queue.add")?["add"]:[]),...(api>=15&&has("native.queue.edit")?["remove","move"]:[])]);
    if(api>=17&&has("network.get"))pick("Network",["response"]);
    if(api>=22&&has("lyrics.read"))pick("Lyrics",["currentLine"]);
    if(api>=18&&has("native.pages.read"))pick("Lists",["page"]);
    return "// Manifest-scoped capabilities; re-generate after changing API or permissions.\n"+header+"interface SpotifyCapabilityTypes {\n    "+body+"\n}\ndeclare const Spotify: {\n    "+visible.join("\n    ")+"\n};\n";
}
export function targetTypes(api){return generate(api,null);}
export function manifestTypes(raw){
    const pkg=validate(raw);
    if(!pkg.runtime.startsWith("javascript-"))throw Error("Type generation requires a JavaScript package");
    return generate(pkg.api,pkg);
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const args=process.argv.slice(2);
    const scoped=args[0]==="--manifest";
    if(args.length!==(scoped?3:2))throw Error("Usage: node sdk/target-types.mjs <api> <output.d.ts> OR --manifest <addon.json> <output.d.ts>");
    const output=args[args.length-1];
    writeFileSync(output,scoped?manifestTypes(readFileSync(args[1],"utf8")):targetTypes(Number(args[0])),{flag:"wx"});
    console.log("Generated "+(scoped?"manifest-scoped":"API "+args[0])+" declarations: "+output);
}
