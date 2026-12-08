// SPDX-License-Identifier: AGPL-3.0-only
import {parseLrc,activeIndex,wordPose,progress,clockPosition} from "./engine.mjs";
const $=id=>document.getElementById(id);
const demo=`[ti:Original demo]
[ar:Spicy Fusion synthetic fixture]
[00:01.00]<00:01.00>Through <00:01.60>the <00:01.90>quiet<00:03.10>
[00:04.00]<00:04.00>Colors <00:04.75>drift <00:05.20>slowly<00:07.00>
[00:08.00]<00:08.00>Silver <00:08.65>rivers <00:09.30>glow<00:11.00>
[00:12.00]The horizon opens wide
[00:16.00]<00:16.00>We <00:16.40>follow <00:17.20>the <00:17.60>light<00:20.00>
[00:21.00]A moment, then the dawn
[00:24.00]`;
let doc=parseLrc(demo,{source:"Original synthetic fixture",durationMs:24000}),duration=24000,identity=0,position=0,anchor=performance.now(),playing=false,active=-2,follow=true,nodes=[],frame=0;
const media=matchMedia("(prefers-reduced-motion: reduce)");
function reduced(){return $("reduced").checked||media.matches}
function current(now){return clockPosition({identity,positionMs:Math.round(position),observedAtMs:anchor,durationMs:duration,state:playing?"playing":"paused"},now,identity)??position}
function setPosition(pos){position=Math.max(0,Math.min(duration,Math.round(pos)));anchor=performance.now()}
function format(ms){const s=Math.floor(ms/1000);return Math.floor(s/60)+":"+String(s%60).padStart(2,"0")}
function renderDocument(){
 const root=$("lyrics");root.replaceChildren();nodes=doc.lines.map((line,i)=>{
  const node=document.createElement("button");node.type="button";node.className="line";node.dir="auto";node.setAttribute("aria-label",line.text+" at "+format(line.startMs));
  const words=line.words.map(w=>{const span=document.createElement("span");span.className="word";span.textContent=w.text;node.append(span);return span});
  if(!words.length)node.textContent=line.text;
  node.addEventListener("click",()=>{setPosition(line.startMs);follow=true;$("follow").hidden=true;active=-2;draw(performance.now())});
  root.append(node);return {node,words};
 });
 $("song").textContent=doc.meta.ti||"Local lyrics";
 $("source").textContent=doc.source;
 $("quality").textContent=doc.timing==="mixed-word-line"?"Source word + line timing":doc.timing==="line"?"Line timing":"No timing";
 $("seek").max=duration;follow=true;$("follow").hidden=true;active=-2;draw(performance.now());
}
function draw(now){
 if(playing&&now-anchor>3500){position=current(now);anchor=now}
 const pos=current(now);
 if(pos>=duration&&playing){playing=false;setPosition(duration);$("play").textContent="Play"}
 $("seek").value=Math.round(pos);$("clock").textContent=format(pos)+" / "+format(duration);
 const adjusted=Math.max(0,pos+Number($("offset").value));
 const index=activeIndex(doc.lines,adjusted);
 if(index!==active){
  active=index;nodes.forEach(({node},i)=>{node.classList.toggle("active",i===index);node.classList.toggle("past",i<index);node.classList.toggle("near",Math.abs(i-index)===1);if(i===index)node.setAttribute("aria-current","true");else node.removeAttribute("aria-current")});
  if(follow&&index>=0){const root=$("lyrics"),n=nodes[index].node;root.scrollTo({top:root.scrollTop+n.getBoundingClientRect().top-root.getBoundingClientRect().top-root.clientHeight*.32,behavior:reduced()?"instant":"smooth"})}
 }
 if(index>=0){const line=doc.lines[index],n=nodes[index];line.words.forEach((word,i)=>{const p=wordPose(word,adjusted,{reducedMotion:reduced()});const w=n.words[i];w.style.setProperty("--fill",(p.fill??0)*100+"%");w.style.transform="translateY("+p.lift+"em) scale("+p.scale+")";w.style.filter=p.glow>.01?"drop-shadow(0 0 "+(p.glow*5)+"px currentColor)":"none"});}
}
function tick(now){draw(now);frame=requestAnimationFrame(tick)}
$("play").onclick=()=>{const p=current(performance.now());setPosition(p>=duration?0:p);playing=!playing;$("play").textContent=playing?"Pause":"Play";draw(performance.now())};
$("restart").onclick=()=>{setPosition(0);active=-2;follow=true;$("follow").hidden=true;draw(performance.now())};
$("seek").oninput=e=>{setPosition(Number(e.target.value));draw(performance.now())};
$("offset").oninput=e=>{$("offsetValue").textContent=e.target.value+" ms";draw(performance.now())};
$("expand").onclick=()=>{const full=$("panel").classList.toggle("full");$("expand").textContent=full?"Compact layout":"Fullscreen layout";active=-2;draw(performance.now())};
$("look").onchange=e=>$("panel").dataset.look=e.target.value;
$("minimal").onchange=e=>$("panel").dataset.minimal=String(e.target.checked);
$("reduced").onchange=()=>{$("panel").dataset.reduced=String(reduced());draw(performance.now())};
const manual=()=>{follow=false;$("follow").hidden=false};
$("lyrics").addEventListener("wheel",manual,{passive:true});$("lyrics").addEventListener("touchmove",manual,{passive:true});
$("lyrics").addEventListener("keydown",e=>{if(["ArrowDown","ArrowUp","PageDown","PageUp","Home","End"].includes(e.key))manual()});
$("follow").onclick=()=>{follow=true;$("follow").hidden=true;active=-2;draw(performance.now())};
$("file").onchange=async e=>{const f=e.target.files[0];if(!f)return;try{if(f.size>262144)throw Error("File exceeds preview size limit");const next=parseLrc(await f.text(),{source:"Local LRC file"});if(!next.lines.length)throw Error("No timed lines");const last=next.lines.at(-1);doc=next;duration=Math.max(1000,last.endMs??last.startMs);identity++;playing=false;setPosition(0);$("play").textContent="Play";$("status").textContent=last.endMs===null?"Local file loaded. Final end is unknown; preview stops at the final timestamp. No lyrics were uploaded.":"Local file loaded. No lyrics were uploaded.";renderDocument()}catch(err){$("status").textContent="Could not load LRC: "+err.message}finally{e.target.value=""}};
document.addEventListener("visibilitychange",()=>{if(document.hidden){setPosition(current(performance.now()));playing=false;$("play").textContent="Play";cancelAnimationFrame(frame)}else{cancelAnimationFrame(frame);frame=requestAnimationFrame(tick)}});
renderDocument();frame=requestAnimationFrame(tick);
