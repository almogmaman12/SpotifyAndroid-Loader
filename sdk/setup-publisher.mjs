// Generate and keep a long-lived publisher key on the operator's own machine.
// The private key is never written to this repository or uploaded.
import { generateKeyPairSync, createHash } from "node:crypto";
import { mkdir, writeFile, readFile } from "node:fs/promises";
import { resolve, relative, isAbsolute, sep } from "node:path";
import { homedir } from "node:os";
const dir = resolve(process.argv[2] || resolve(homedir(), ".spotifyandroid-publisher"));
const root = resolve(".");
const rel = relative(root,dir);
if (rel === "" || (!rel.startsWith(".."+sep) && rel !== ".." && !isAbsolute(rel))) throw Error("Use a directory outside the repository");
await mkdir(dir,{recursive:true,mode:0o700});
const {privateKey,publicKey}=generateKeyPairSync("rsa",{modulusLength:3072,privateKeyEncoding:{type:"pkcs8",format:"pem"},publicKeyEncoding:{type:"spki",format:"der"}});
await writeFile(resolve(dir,"publisher-private.pem"),privateKey,{flag:"wx",mode:0o600});
await writeFile(resolve(dir,"publisher-public.txt"),publicKey.toString("base64")+"\n",{flag:"wx",mode:0o644});
console.log("Public key: "+publicKey.toString("base64"));
console.log("Fingerprint: "+createHash("sha256").update(publicKey).digest("hex"));
console.log("Private key is stored outside the repository. Keep it private and back it up.");
