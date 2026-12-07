import { mockProgram } from "./mock-program.mjs";
self.onmessage=({data})=>{
    try{
        const {pkg,event,storage}=data;
        // The page explicitly opts into trusted local code; a short-lived worker is terminated by
        // the UI deadline. Do not use this as a secure execution environment for downloaded code.
        const value=Function("return ("+mockProgram(pkg,event,storage)+")")();
        if(typeof value!=="string"||value.length>16384)throw Error("Invalid simulation output");
        self.postMessage({ok:true,value:JSON.parse(value)});
    }catch(e){self.postMessage({ok:false,error:String(e.message||e).slice(0,240)});}
};
