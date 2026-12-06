// Verify exact package bytes using a separately obtained public key.
import { readFile } from "node:fs/promises";
import { createPublicKey, createHash, verify } from "node:crypto";
const [repo,path,keyPath]=process.argv.slice(2);
if(!repo||! /^[A-Za-z0-9-]+\/[A-Za-z0-9_.-]+$/.test(repo)||!path||! /^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.json$/.test(path)||!keyPath)throw Error("Usage: node sdk/verify-package.mjs owner/repo path/to/addon.json /path/to/publisher-public.txt");
const key=createPublicKey({key:Buffer.from((await readFile(keyPath,"utf8")).trim(),"base64"),type:"spki",format:"der"});
if(key.asymmetricKeyType!=="rsa"||key.asymmetricKeyDetails.modulusLength<2048||key.asymmetricKeyDetails.modulusLength>4096)throw Error("Invalid RSA key");
const raw=await readFile(path);
const sidecar=JSON.parse(await readFile(path+".sig.json","utf8"));
if(Object.keys(sidecar).length!==2||sidecar.algorithm!=="rsa-sha256"||typeof sidecar.signature!=="string"||sidecar.signature.length>1024)throw Error("Invalid signature sidecar");
const payload=Buffer.concat([Buffer.from("SpotifyAndroid-package-v1\n"+repo.toLowerCase()+"\n"+path+"\n"),raw]);
if(!verify("sha256",payload,key,Buffer.from(sidecar.signature,"base64")))throw Error("Signature verification failed");
console.log("Verified "+path+" · "+createHash("sha256").update(key.export({type:"spki",format:"der"})).digest("hex"));
