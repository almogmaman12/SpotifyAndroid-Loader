// Strict integer-only interchange JSON, shared by developer tooling.
export function parseStrictObject(raw,max=32768){
    const invalid=()=>{throw Error("Invalid or ambiguous loader JSON");};
    if(typeof raw!=="string"||raw.length>max||new TextEncoder().encode(raw).length>max)throw Error("JSON size limit");
    let i=0,tokens=0;
    const space=()=>{while(i<raw.length&&" \r\n\t".includes(raw[i]))i++;};
    const take=c=>{space();if(raw[i]===c){i++;return true;}return false;};
    const expect=c=>{if(!take(c))invalid();};
    function string(){
        if(raw[i]!=='"')invalid();
        const start=i++;
        while(i<raw.length){
            const c=raw[i++];
            if(c==='\\'){if(i>=raw.length)invalid();i++;continue;}
            if(c==='"'){
                const value=JSON.parse(raw.slice(start,i));
                for(let j=0;j<value.length;j++){
                    const u=value.charCodeAt(j);
                    if(u>=0xd800&&u<=0xdbff){const next=value.charCodeAt(++j);if(!(next>=0xdc00&&next<=0xdfff))invalid();}
                    else if(u>=0xdc00&&u<=0xdfff)invalid();
                }
                return value;
            }
        }
        invalid();
    }
    function value(depth){
        if(depth>32||++tokens>100000)invalid();
        space();
        if(take("{")){
            const keys=new Set();if(take("}"))return;
            do{space();const k=string();if(keys.has(k))invalid();keys.add(k);expect(":");value(depth+1);}while(take(","));
            expect("}");return;
        }
        if(take("[")){
            if(take("]"))return;
            do{value(depth+1);}while(take(","));
            expect("]");return;
        }
        if(raw[i]==='"'){string();return;}
        for(const t of ["true","false","null"])if(raw.startsWith(t,i)){i+=t.length;return;}
        const number=/-?(?:0|[1-9][0-9]*)/y;number.lastIndex=i;
        const match=number.exec(raw);if(!match)invalid();i=number.lastIndex;
        if(i<raw.length&&/[0-9.eE]/.test(raw[i]))invalid();
    }
    space();if(raw[i]!=="{")invalid();value(0);space();if(i!==raw.length)invalid();
    return JSON.parse(raw);
}
