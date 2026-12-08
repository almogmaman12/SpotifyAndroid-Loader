import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
import { fileURLToPath,pathToFileURL } from "node:url";

const routes=new Map([
    ["/",["./index.html","text/html; charset=utf-8"]],
    ["/app.mjs",["./app.mjs","text/javascript; charset=utf-8"]],
    ["/worker.mjs",["./worker.mjs","text/javascript; charset=utf-8"]],
    ["/mock-program.mjs",["../mock-program.mjs","text/javascript; charset=utf-8"]],
    ["/manifest-contract.mjs",["../manifest-contract.mjs","text/javascript; charset=utf-8"]],
    ["/strict-json.mjs",["../strict-json.mjs","text/javascript; charset=utf-8"]],
    ["/style.css",["./style.css","text/css; charset=utf-8"]],
    ["/example.json",["../../examples/dynamic-page/addon.json","application/json; charset=utf-8"]]
]);
export function previewServer(){
    return createServer(async(req,res)=>{
        // Static allowlist, loopback only, no uploads, remote access, file browsing or code execution.
        const port=res.socket.localPort;
        const expected="127.0.0.1:"+port;
        const csp=req.url==="/worker.mjs"?
            "default-src 'none'; script-src 'self' 'unsafe-eval'; connect-src 'none'; worker-src 'none'":
            "default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; worker-src 'self'; img-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'";
        res.setHeader("Content-Security-Policy",csp);
        res.setHeader("X-Content-Type-Options","nosniff");
        res.setHeader("Cross-Origin-Resource-Policy","same-origin");
        res.setHeader("Referrer-Policy","no-referrer");
        res.setHeader("Cache-Control","no-store");
        if(req.headers.host!==expected){res.writeHead(403);res.end("Loopback host required");return;}
        if(req.method!=="GET"){res.writeHead(405);res.end("GET only");return;}
        const route=routes.get(req.url);
        if(!route){res.writeHead(404);res.end("Not found");return;}
        try{const bytes=await readFile(new URL(route[0],import.meta.url));res.writeHead(200,{"Content-Type":route[1]});res.end(bytes);}
        catch{res.writeHead(500);res.end("Preview asset unavailable");}
    });
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
    const port=process.argv[2]===undefined?8765:Number(process.argv[2]);
    if(!Number.isInteger(port)||port<1024||port>65535)throw Error("Usage: node sdk/browser-preview/server.mjs [port]");
    previewServer().listen(port,"127.0.0.1",()=>console.log("Local developer preview: http://127.0.0.1:"+port+"/ (Ctrl+C to stop)"));
}
