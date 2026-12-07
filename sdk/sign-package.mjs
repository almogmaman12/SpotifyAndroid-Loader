// Sign exact bytes with an independently distributed RSA publisher key.
// Never commit the private key.
import { readFile, writeFile } from "node:fs/promises";
import { createPrivateKey, createPublicKey, createHash, sign } from "node:crypto";
const [repo, path, keyPath] = process.argv.slice(2);
if (!repo || !/^[A-Za-z0-9-]+\/[A-Za-z0-9_.-]+$/.test(repo) || !path || !/^(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*\/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\.json$/.test(path) || !keyPath)
  throw Error("Usage: node sdk/sign-package.mjs owner/repo path/to/addon.json /outside/repo/private.pem");
const key = createPrivateKey(await readFile(keyPath));
if (key.asymmetricKeyType !== "rsa" || key.asymmetricKeyDetails.modulusLength < 2048 || key.asymmetricKeyDetails.modulusLength > 4096) throw Error("Use RSA 2048–4096");
const raw = await readFile(path);
// Packages use LF in Git. Refuse CRLF instead of creating a locally valid but remotely invalid signature.
if (raw.includes(13)) throw Error("Package contains CR/CRLF bytes. Convert to LF before signing (see docs/publisher.md).");
if (raw.length >= 3 && raw[0] === 0xef && raw[1] === 0xbb && raw[2] === 0xbf) throw Error("Remove the UTF-8 BOM before signing.");
const payload = Buffer.concat([Buffer.from("SpotifyAndroid-package-v1\n" + repo.toLowerCase() + "\n" + path + "\n"),raw]);
const signature = sign("sha256",payload,key).toString("base64");
await writeFile(path+".sig.json", JSON.stringify({algorithm:"rsa-sha256",signature},null,2)+"\n");
const pub = createPublicKey(key).export({type:"spki",format:"der"});
console.log("Public key (pin independently): "+pub.toString("base64"));
console.log("Public key SHA-256: "+createHash("sha256").update(pub).digest("hex"));
