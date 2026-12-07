import test from "node:test";
import assert from "node:assert/strict";
import {request} from "node:https";
import {X509Certificate} from "node:crypto";
import {mkdtempSync,writeFileSync,readFileSync,rmSync} from "node:fs";
import {join} from "node:path";
import {tmpdir} from "node:os";
import {privateHost,certificate,pairedServer} from "./pair-server.mjs";
test("pairing is restricted to canonical local addresses",()=>{
    for(const h of ["127.0.0.1","10.1.2.3","172.16.1.1","192.168.1.2"])assert.equal(privateHost(h),true);
    for(const h of ["8.8.8.8","localhost","127.1","192.168.01.2","192.168.1.256","169.254.1.2","::1","172.32.0.1"])assert.equal(privateHost(h),false);
});
test("paired TLS server authenticates and serves only selected current bytes",async()=>{
    const dir=mkdtempSync(join(tmpdir(),"pair-test-")),path=join(dir,"addon.json"),raw=readFileSync("examples/dynamic-page/addon.json","utf8");
    writeFileSync(path,raw);
    const material=certificate("127.0.0.1"),pair=pairedServer(path,"127.0.0.1",material,{intervalMs:0,lifetimeMs:60000});
    try{
        await new Promise((resolve,reject)=>pair.server.listen(0,"127.0.0.1",resolve).once("error",reject));
        const code=pair.code(),cert=new X509Certificate(material.der);
        assert.equal(cert.fingerprint256.replaceAll(":","").toLowerCase(),code.fingerprint);
        function get(path,token,options={}){
            return new Promise((resolve,reject)=>{
                const req=request({hostname:code.host,port:code.port,path,ca:cert.toString(),headers:token?{Authorization:"Bearer "+token}:{},...options},res=>{
                    const parts=[];res.on("data",b=>parts.push(b));res.on("end",()=>resolve({status:res.statusCode,raw:Buffer.concat(parts).toString()}));
                });
                req.on("error",reject);req.end();
            });
        }
        assert.equal((await get("/addon.json")).status,401);
        assert.equal((await get("/addon.json","0".repeat(64))).status,401);
        assert.equal((await get("/other",code.token)).status,404);
        assert.equal((await get("/addon.json",code.token,{method:"POST"})).status,404);
        assert.equal((await get("/addon.json",code.token)).raw,raw);
        const changed=JSON.stringify({...JSON.parse(raw),version:3});writeFileSync(path,changed);
        assert.equal((await get("/addon.json",code.token)).raw,changed);
        writeFileSync(path,"invalid");assert.equal((await get("/addon.json",code.token)).status,422);
    }finally{pair.server.closeAllConnections();await new Promise(resolve=>pair.server.close(resolve));rmSync(dir,{recursive:true,force:true});}
});
