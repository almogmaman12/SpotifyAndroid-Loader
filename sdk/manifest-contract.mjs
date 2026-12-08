// Browser-safe manifest metadata; no device mounting or JavaScript capability is granted here.
export const MAX_ADDON_API = 23;
const lyricsForbidden = ["network.get","player.skip","player.play","player.transport","volume.write",
    "native.options.write","native.queue.add","native.queue.edit","playlist.add","playlist.edit","playlist.create"];
export function hasReadOnlyLyrics(permissions){
    return permissions.includes("lyrics.read")&&permissions.includes("ui.pages")&&permissions.includes("timeline.read")
        &&!permissions.some(scope=>lyricsForbidden.includes(scope));
}

function textWithin(value,max){
    return typeof value==="string"&&!!value.trim()&&value.length<=max&&!/\p{C}/u.test(value);
}

export function validateUiSlots(p){
    const declared=Object.hasOwn(p,"uiSlots"), permitted=p.permissions.includes("ui.slots");
    if(declared!==permitted||permitted&&p.api<23)throw Error("Host UI slots require API 23 and ui.slots");
    if(!permitted)return;
    if(!p.permissions.includes("ui.pages"))throw Error("Host UI slots require ui.pages");
    if(!Array.isArray(p.uiSlots)||p.uiSlots.length<1||p.uiSlots.length>2)
        throw Error("Declare one or two distinct host UI slots");
    const seen=new Set();
    for(const item of p.uiSlots){
        if(!item||typeof item!=="object"||Array.isArray(item))throw Error("Invalid host UI slot");
        const key=item.slot==="nowPlaying.lyrics"?"nowPlaying.lyrics.fullscreen":item.slot;
        if(!["nowPlaying.lyrics.inline","nowPlaying.lyrics.fullscreen"].includes(key)||seen.has(key))
            throw Error("Unknown or duplicate host UI slot");
        seen.add(key);
        const keys=["slot","title","appearance","transitionMs"];
        const explicit=Object.hasOwn(item,"mode");
        if(explicit)keys.push("mode");
        if(explicit&&!["style","insert","replace"].includes(item.mode))throw Error("Invalid host UI slot mode");
        if(!explicit&&!hasReadOnlyLyrics(p.permissions))
            throw Error("Synchronized lyrics require offline, read-only lyrics permissions");
        if(item.mode==="insert"||item.mode==="replace"){
            keys.push("layout");
            const l=item.layout, fields=["direction","font","foreground","background","body","titleSp"];
            if(!l||typeof l!=="object"||Array.isArray(l)||
               !Object.keys(l).every(k=>fields.includes(k)||k==="animation"||k==="control")||
               !fields.every(k=>Object.hasOwn(l,k))||
               !["stack","row"].includes(l.direction)||!["sans","serif","mono"].includes(l.font)||
               ![l.foreground,l.background].every(c=>typeof c==="string"&&/^#[0-9A-Fa-f]{6}$/.test(c))||
               !textWithin(l.body,120)||!Number.isInteger(l.titleSp)||l.titleSp<14||l.titleSp>32||
               (Object.hasOwn(l,"animation")&&!["none","fade","rise"].includes(l.animation)))
                throw Error("Invalid host UI layout");
            if(Object.hasOwn(l,"control")){
                const c=l.control, names=["label","activeLabel","activeBody","gesture"];
                if(!c||typeof c!=="object"||Array.isArray(c)||Object.keys(c).length!==names.length||
                   !names.every(k=>Object.hasOwn(c,k))||!textWithin(c.label,32)||!textWithin(c.activeLabel,32)||
                   !textWithin(c.activeBody,120)||!["tap","longPress"].includes(c.gesture))
                    throw Error("Invalid host UI layout control");
            }
        }
        if(Object.keys(item).length!==keys.length||!keys.every(key=>Object.hasOwn(item,key))||
           typeof item.title!=="string"||!item.title.trim()||item.title.length>60||/\p{C}/u.test(item.title)||
           !["subtle","focus"].includes(item.appearance)||!Number.isInteger(item.transitionMs)||
           item.transitionMs<0||item.transitionMs>300)throw Error("Invalid host UI slot");
    }
}
