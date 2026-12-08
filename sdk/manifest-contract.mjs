// Browser-safe manifest metadata; no device mounting or JavaScript capability is granted here.
export const MAX_ADDON_API = 23;
const lyricsForbidden = ["network.get","player.skip","player.play","player.transport","volume.write",
    "native.options.write","native.queue.add","native.queue.edit","playlist.add","playlist.edit","playlist.create"];
export function hasReadOnlyLyrics(permissions){
    return permissions.includes("lyrics.read")&&permissions.includes("ui.pages")&&permissions.includes("timeline.read")
        &&!permissions.some(scope=>lyricsForbidden.includes(scope));
}

export function validateUiSlots(p){
    const declared=Object.hasOwn(p,"uiSlots"), permitted=p.permissions.includes("ui.slots");
    if(declared!==permitted||permitted&&p.api<23)throw Error("Host UI slots require API 23 and ui.slots");
    if(!permitted)return;
    if(!p.permissions.includes("ui.pages"))
        throw Error("Host UI slots require ui.pages");
    // There is exactly one supported slot, so extra entries would necessarily conflict or be unknown.
    if(!Array.isArray(p.uiSlots)||p.uiSlots.length!==1)
        throw Error("Declare the supported host UI slot exactly once");
    const item=p.uiSlots[0], keys=["slot","title","appearance","transitionMs"];
    const styleOnly=item&&Object.hasOwn(item,"mode");
    if(styleOnly)keys.push("mode");
    if(styleOnly&&item.mode!=="style")throw Error("Invalid host UI slot mode");
    if(!styleOnly&&!hasReadOnlyLyrics(p.permissions))
        throw Error("Synchronized lyrics require offline, read-only lyrics permissions");
    if(!item||typeof item!=="object"||Array.isArray(item)||Object.keys(item).length!==keys.length||
       !keys.every(key=>Object.hasOwn(item,key))||item.slot!=="nowPlaying.lyrics"||
       typeof item.title!=="string"||!item.title.trim()||item.title.length>60||/\p{C}/u.test(item.title)||
       !["subtle","focus"].includes(item.appearance)||!Number.isInteger(item.transitionMs)||
       item.transitionMs<0||item.transitionMs>300)throw Error("Invalid host UI slot");
}
