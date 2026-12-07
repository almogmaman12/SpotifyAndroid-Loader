// Local, explicitly paired HTTPS preview server. Never installs or runs add-on code.
import {createServer} from "node:https";
import {randomBytes,createHash,timingSafeEqual} from "node:crypto";
import {mkdtempSync,readFileSync,rmSync,realpathSync,statSync} from "node:fs";
import {open} from "node:fs/promises";
import {tmpdir} from "node:os";
import {join,basename} from "node:path";
import {spawnSync} from "node:child_process";
import {pathToFileURL} from "node:url";
import {validate} from "./validate-addon.mjs";
const MAX=32768;
export function privateHost(host){
    if(typeof host!=="string"||! /^(?:0|[1-9][0-9]{0,2})(?:\.(?:0|[1-9][0-9]{0,2})){3}$/.test(host))return false;
    const a=host.split(".").map(Number);
    return a.every(x=>x<=255)&&(host==="127.0.0.1"||a[0]===10||a[0]===172&&a[1]>=16&&a[1]<=31||a[0]===192&&a[1]===168);
}
export function certificate(host){
    if(!privateHost(host))throw Error("Use loopback or a private IPv4 address");
    const dir=mkdtempSync(join(tmpdir(),"spotify-pair-"));
    const key=join(dir,"pair.p12"),cert=join(dir,"pair.der"),pass=randomBytes(24).toString("hex");
    const executable=process.env.JAVA_HOME?join(process.env.JAVA_HOME,"bin",process.platform==="win32"?"keytool.exe":"keytool"):"keytool";
    function run(args){
        const result=spawnSync(executable,args,{encoding:"utf8",timeout:30000,windowsHide:true});
        if(result.error||result.status!==0)throw Error("JDK keytool could not create a temporary pairing certificate");
    }
    try{
        run(["-genkeypair","-alias","pair","-keyalg","RSA","-keysize","2048","-sigalg","SHA256withRSA","-validity","1","-dname","CN=SpotifyAndroid Local Preview","-ext","SAN=IP:"+host,"-storetype","PKCS12","-keystore",key,"-storepass",pass,"-keypass",pass,"-noprompt"]);
        run(["-exportcert","-alias","pair","-keystore",key,"-storetype","PKCS12","-storepass",pass,"-file",cert]);
        const der=readFileSync(cert);
        return {pfx:readFileSync(key),passphrase:pass,der,fingerprint:createHash("sha256").update(der).digest("hex")};
    }finally{rmSync(dir,{recursive:true,force:true});}
}
async function selectedPackage(path){
    const file=await open(path,"r");
    try{
        const stat=await file.stat();
        if(!stat.isFile()||stat.size>MAX)throw Error("Selected package is not a regular file within 32 KiB");
        const bytes=Buffer.alloc(MAX+1);let total=0;
        while(total<bytes.length){
            const {bytesRead}=await file.read(bytes,total,bytes.length-total,total);
            if(!bytesRead)break;total+=bytesRead;
        }
        if(total>MAX)throw Error("Package exceeds 32 KiB");
        const raw=bytes.subarray(0,total);
        const pkg=validate(new TextDecoder("utf-8",{fatal:true}).decode(raw));
        if(!pkg.runtime.startsWith("javascript-"))throw Error("Preview supports JavaScript packages only");
        return raw;
    }finally{await file.close();}
}
export function pairedServer(file,host,material,options={}){
    if(!privateHost(host))throw Error("Use loopback or a private IPv4 address");
    const path=realpathSync(file);
    if(!statSync(path).isFile()||basename(path)!=="addon.json")throw Error("Select a regular addon.json");
    const token=randomBytes(32).toString("hex"),secret=Buffer.from(token);
    const start=performance.now(),lifetime=options.lifetimeMs??900000,interval=options.intervalMs??1000;
    let requests=0,last=-Infinity,active=false;
    const server=createServer({pfx:material.pfx,passphrase:material.passphrase,minVersion:"TLSv1.2",handshakeTimeout:5000},async(req,res)=>{
        const respond=(status,message)=>{res.writeHead(status,{"Content-Type":"text/plain; charset=utf-8","Cache-Control":"no-store","Connection":"close"});res.end(message);};
        if(performance.now()-start>=lifetime){respond(410,"Pairing expired");return;}
        if(req.method!=="GET"||req.url!=="/addon.json"){respond(404,"Not found");return;}
        if(req.headers.host!==host+":"+server.address().port){respond(400,"Invalid host");return;}
        const auth=req.headers.authorization;
        if(typeof auth!=="string"||!/^Bearer [a-f0-9]{64}$/.test(auth)||!timingSafeEqual(Buffer.from(auth.slice(7)),secret)){
            respond(401,"Pairing required");return;
        }
        const now=performance.now();
        if(active||requests>=120||now-last<interval){respond(429,"Preview rate limit");return;}
        active=true;requests++;last=now;
        try{
            if(realpathSync(path)!==path)throw Error("Selected path changed");
            const bytes=await selectedPackage(path);
            res.writeHead(200,{"Content-Type":"application/json; charset=utf-8","Content-Length":bytes.length,"Cache-Control":"no-store","Connection":"close","X-Content-Type-Options":"nosniff"});
            res.end(bytes);
        }catch{respond(422,"Selected package invalid or unavailable");}
        finally{active=false;}
    });
    server.maxConnections=8;server.headersTimeout=5000;server.requestTimeout=5000;server.keepAliveTimeout=1000;server.maxRequestsPerSocket=1;
    const expiry=setTimeout(()=>{server.closeAllConnections();server.close();},lifetime);
    expiry.unref();server.once("close",()=>clearTimeout(expiry));
    return {server,code:()=>({schema:1,host,port:server.address().port,fingerprint:material.fingerprint,token})};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const [file,host="127.0.0.1",portText="8766"]=process.argv.slice(2),port=Number(portText);
    if(!file||!privateHost(host)||!Number.isInteger(port)||port<1024||port>65535)throw Error("Usage: node sdk/pair-server.mjs path/to/addon.json [private-ip] [port]");
    const material=certificate(host),pair=pairedServer(file,host,material);
    pair.server.listen(port,host,()=>{
        console.log("Pairing active for 15 minutes. Only the selected addon.json is served. Keep this pairing code private.");
        console.log(JSON.stringify(pair.code()));
        if(host==="127.0.0.1")console.log("For USB debugging: adb reverse tcp:"+port+" tcp:"+port);
    });
    process.once("SIGINT",()=>{pair.server.closeAllConnections();pair.server.close();});
}
