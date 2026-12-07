import { readFileSync, writeFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
const source=readFileSync(new URL("./index.d.ts",import.meta.url),"utf8");
const line=name=>{
    const found=source.split("\n").find(s=>s.trimStart().startsWith("readonly "+name+":"));
    if(!found)throw Error("Missing type declaration: "+name);return found.trim();
};
const part=(value,start,end)=>{
    const i=value.indexOf(start),j=end?value.indexOf(end,i+start.length):value.length;
    if(i<0||j<0)throw Error("Type anchor missing: "+start);return value.slice(i,j);
};
export function targetTypes(api){
    if(!Number.isInteger(api)||api<1||api>11)throw Error("API must be an integer 1–11");
    const track=["readonly uri: string"];
    if(api>=2)track.push("readonly name?: string","readonly artist?: string","readonly album?: string","readonly artistUris?: readonly string[]");
    if(api>=4)track.push("readonly contextUri?: string","readonly trackChanged?: boolean","readonly contextChanged?: boolean");
    if(api>=5)track.push("readonly event?: string");
    if(api>=6)track.push("readonly trackUid?: string","readonly occurrenceChanged?: boolean");
    if(api>=7)track.push("readonly actionKey?: string");
    if(api>=9)track.push("readonly playbackChanged?: boolean","readonly queueChanged?: boolean");
    if(api>=11){if(!track.includes("readonly actionKey?: string"))track.push("readonly actionKey?: string");track.push("readonly surface?: 'track' | 'artist' | 'playlist' | 'home' | 'nowPlaying'","readonly targetUri?: string");}
    const events=["trackChanged"];
    if(api>=4)events.push("contextChanged");if(api>=5)events.push("startup","timer");
    if(api>=6)events.push("occurrenceChanged");if(api>=7)events.push("pageAction");if(api>=9)events.push("playbackChanged","queueChanged");
    if(api>=11)events.push("surfaceAction");
    const player=["currentTrack(): SpotifyTrack"];
    if(api>=3)player.push("skipNext(): void");
    if(api>=4)player.push("state(): { readonly track: SpotifyTrack; readonly contextUri: string | null }","playContext(uri: string): void");
    if(api>=8)player.push(part(line("Player"),"timeline():"," };").trim());
    const members=["readonly Events: { on(event: "+events.map(JSON.stringify).join(" | ")+", handler: (track: SpotifyTrack) => void): void };","readonly Player: { "+player.join("; ")+" };",line("Notifications")];
    if(api>=2)members.push(line("Storage"),line("Logs"));
    if(api>=3)members.push(line("Settings"));
    if(api>=4){
        let declaration=line("Playlists");
        if(api===4)declaration=part(declaration,"readonly Playlists:","; page(")+" };";
        members.push(declaration);
    }
    if(api>=5){
        let declaration=line("Library");
        if(api===5)declaration=part(declaration,"readonly Library:","; extended(")+" };";
        members.push(declaration);
    }
    if(api>=6)members.push(line("Volume"));
    if(api>=8)members.push(line("Queue"));
    return "// Generated for javascript-v"+api+". Permissions remain separately enforced at runtime.\ninterface SpotifyTrack { "+track.join("; ")+"; }\ndeclare const Spotify: {\n    "+members.join("\n    ")+"\n};\n";
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const [api,output]=process.argv.slice(2);
    if(!output)throw Error("Usage: node sdk/target-types.mjs <api> <output.d.ts>");
    writeFileSync(output,targetTypes(Number(api)),{flag:"wx"});
    console.log("Generated API "+api+" declarations: "+output);
}
