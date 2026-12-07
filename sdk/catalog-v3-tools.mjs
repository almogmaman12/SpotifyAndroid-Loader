import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { validate } from "./validate-addon.mjs";
export const digest=bytes=>createHash("sha256").update(bytes).digest("hex");
export const packagePath=p=>typeof p==="string"&&/^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.json$/.test(p);
export const assetPath=p=>typeof p==="string"&&/^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.(?:png|jpg|jpeg)$/.test(p);
const checkText=(x,max)=>typeof x==="string"&&x.trim()&&x.length<=max&&!/\p{C}/u.test(x);
export function historyBytes(commit,path){
    if(!/^[a-f0-9]{40}$/.test(commit)||!packagePath(path))throw Error("Invalid history source");
    return execFileSync("git",["show",commit+":"+path],{maxBuffer:32769});
}
export function imageDimensions(bytes){
    if(bytes.length>512*1024)throw Error("Image exceeds 512 KiB");
    let width,height;
    if(bytes.length>=24&&bytes.subarray(0,8).equals(Buffer.from([137,80,78,71,13,10,26,10]))&&bytes.toString("ascii",12,16)==="IHDR"){
        width=bytes.readUInt32BE(16);height=bytes.readUInt32BE(20);
    }else if(bytes.length>=4&&bytes[0]===255&&bytes[1]===216){
        for(let i=2;i+3<bytes.length;){
            if(bytes[i++]!==255)break;
            while(i<bytes.length&&bytes[i]===255)i++;
            const marker=bytes[i++];
            if(marker===217||marker===218||i+2>bytes.length)break;
            const length=bytes.readUInt16BE(i);
            if(length<2||i+length>bytes.length)break;
            if([192,193,194,195,197,198,199,201,202,203,205,206,207].includes(marker)&&length>=7){
                height=bytes.readUInt16BE(i+3);width=bytes.readUInt16BE(i+5);break;
            }
            i+=length;
        }
    }
    if(!width||!height||width>2048||height>2048||width*height>1600000)throw Error("Invalid image dimensions or format");
    return {width,height};
}
export function validateV3(entry,pkg){
    const c=entry.compatibility;
    if(!c||Object.keys(c).length!==3||c.api!==pkg.api||!Number.isInteger(c.minAndroid)||c.minAndroid<24||c.minAndroid>1000||!Array.isArray(c.spotifyVersions)||c.spotifyVersions.length>8||new Set(c.spotifyVersions).size!==c.spotifyVersions.length||c.spotifyVersions.some(x=>typeof x!=="string"||x.length>40||!/^[0-9]+(?:\.[0-9]+){1,4}$/.test(x)))throw Error("Invalid compatibility");
    if(!Array.isArray(entry.media)||entry.media.length>4||!Array.isArray(entry.history)||entry.history.length>10)throw Error("Invalid media/history limits");
    let icon=false;const paths=new Set(),versions=new Set();
    for(const image of entry.media){
        if(Object.keys(image).length!==4||!["icon","screenshot"].includes(image.kind)||!assetPath(image.path)||paths.has(image.path)||!checkText(image.alt,120)||(image.kind==="icon"&&icon))throw Error("Invalid media entry");
        paths.add(image.path);if(image.kind==="icon")icon=true;
        const bytes=readFileSync(image.path);imageDimensions(bytes);
        if(digest(bytes)!==image.sha256)throw Error("Image hash mismatch");
    }
    for(const old of entry.history){
        if(Object.keys(old).length!==4||!Number.isInteger(old.version)||old.version<1||old.version>=entry.version||versions.has(old.version)||!checkText(old.changelog,400))throw Error("Invalid historical release");
        versions.add(old.version);
        const bytes=historyBytes(old.commit,entry.path);
        const historical=validate(bytes.toString("utf8"));
        if(historical.id!==entry.id||historical.version!==old.version||digest(bytes)!==old.sha256)throw Error("Historical release mismatch");
    }
}
