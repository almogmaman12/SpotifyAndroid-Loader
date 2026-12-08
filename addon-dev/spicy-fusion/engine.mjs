// SPDX-License-Identifier: AGPL-3.0-only
// Adapted from SpotifyTablet LrcConverter, LyricsTimelineBuilder, SequenceMatcher, BlendText/LyricsBlender;
// and SpotTV KineticMath. See NOTICE.md. No network or host access.
const MAX_MS=24*60*60*1000,MAX_LINES=512,MAX_TEXT=512;
export function stamp(m){const min=Number(m[1]),sec=Number(m[2]);if(sec>=60)return null;return (min*60+sec)*1000+Number((m[3]||"").padEnd(3,"0")||0)}

export function validTime(v){return Number.isSafeInteger(v)&&v>=0&&v<=MAX_MS}

export function clamp(v,lo=0,hi=1){return Math.max(lo,Math.min(hi,v))}

export function key(text){return String(text).normalize("NFC").toLowerCase().replace(/[^\p{L}\p{N}\p{M}]/gu,"")}

export function parseLrc(raw,{durationMs=null,source="Local LRC"}={}){
 if(typeof raw!=="string"||raw.length>262144)throw Error("Invalid LRC size");
 if(durationMs!==null&&!validTime(durationMs))throw Error("Invalid duration");
 const meta={};let offset=0;const entries=[];
 for(const original of raw.replace(/^\uFEFF/,"").split(/\r?\n/)){
  const line=original.trim(),tag=line.match(/^\[([a-z]+):(.*)\]$/i);
  if(tag){const k=tag[1].toLowerCase();if(["ti","ar","al"].includes(k))meta[k]=tag[2].trim().slice(0,MAX_TEXT);if(k==="offset"&&/^[+-]?\d{1,7}$/.test(tag[2].trim()))offset=Number(tag[2]);continue}
  let rest=line;const starts=[];let m;
  while((m=rest.match(/^\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]/))){const t=stamp(m);if(t===null)throw Error("Invalid line stamp");starts.push(t);rest=rest.slice(m[0].length)}
  for(const t of starts){if(entries.length>=MAX_LINES)throw Error("Too many lines");if(rest.length>MAX_TEXT*4)throw Error("Line too large");entries.push({start:t,body:rest})}
 }
 const adjust=t=>clamp(t-offset,0,MAX_MS);
 entries.sort((a,b)=>a.start-b.start);
 const lines=[];
 for(let i=0;i<entries.length;i++){
  const e=entries[i],startMs=adjust(e.start),next=entries.slice(i+1).find(x=>adjust(x.start)>startMs),endMs=next?adjust(next.start):durationMs!==null&&durationMs>startMs?durationMs:null;
  const matches=[...e.body.matchAll(/<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>/g)];
  const text=e.body.replace(/<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>/g,"").trim();
  if(!text)continue;
  if(text.length>MAX_TEXT)throw Error("Line text too large");
  let words=[];let prefix=matches.length?e.body.slice(0,matches[0].index):"";
  if(matches.length&&!prefix.trim()){
   let previous=-1,ok=true;
   for(let j=0;j<matches.length;j++){
    const m=matches[j],rawStart=stamp(m),rawEnd=matches[j+1]?stamp(matches[j+1]):null;
    if(rawStart===null||matches[j+1]&&rawEnd===null){ok=false;break}
    const from=adjust(rawStart),to=rawEnd!==null?adjust(rawEnd):null;
    const piece=e.body.slice(m.index+m[0].length,matches[j+1]?.index??e.body.length);
    if(from<startMs||from<previous||endMs!==null&&from>=endMs){if(piece.trim())ok=false;break}
    if(piece.trim()){if(to===null||to<=from||endMs!==null&&to>endMs){ok=false;break}words.push({text:piece,startMs:from,endMs:to,timing:"source"})}
    previous=from;
   }
   if(!ok||words.map(w=>w.text).join("").trim()!==text)words=[];
  }
  lines.push({text,startMs,endMs,endKind:next?"next-line":endMs===null?"unknown":"track-duration",role:"lead",words,translation:null,romanization:null});
 }
 return {source,meta,lines,timing:lines.some(l=>l.words.length)?"mixed-word-line":lines.length?"line":"none"};
}

export function matchingBlocks(a,b){
 if(a.length>2048||b.length>2048)throw Error("Sequence limit");
 const queue=[[0,a.length,0,b.length]],found=[];
 const positions=new Map();b.forEach((x,j)=>{if(!positions.has(x))positions.set(x,[]);positions.get(x).push(j)});
 let operations=0;
 while(queue.length){const [al,ah,bl,bh]=queue.pop();let best=[al,bl,0],old=new Map();
  for(let i=al;i<ah;i++){const now=new Map();for(const j of positions.get(a[i])||[]){if(j<bl)continue;if(j>=bh)break;if(++operations>4_000_000)throw Error("Alignment budget");const k=(old.get(j-1)||0)+1;now.set(j,k);if(k>best[2])best=[i-k+1,j-k+1,k]}old=now}
  const [i,j,n]=best;if(n){found.push(best);if(al<i&&bl<j)queue.push([al,i,bl,j]);if(i+n<ah&&j+n<bh)queue.push([i+n,ah,j+n,bh])}
 }
 found.sort((x,y)=>x[0]-y[0]||x[1]-y[1]);const out=[];
 for(const m of found){const last=out.at(-1);if(last&&last[0]+last[2]===m[0]&&last[1]+last[2]===m[1])last[2]+=m[2];else out.push(m)}
 return [...out,[a.length,b.length,0]];
}

export function ratio(a,b){return a.length+b.length?2*matchingBlocks(a,b).reduce((n,x)=>n+x[2],0)/(a.length+b.length):1}

export function pairLines(base,donor){
 const a=base.map(l=>key(l.text)),b=donor.map(l=>key(l.text)),pairs=new Map();
 for(const [i,j,n] of matchingBlocks(a,b))for(let k=0;k<n;k++)if(a[i+k])pairs.set(i+k,j+k);
 const total=Math.min(a.filter(Boolean).length,b.filter(Boolean).length);
 if(!total||pairs.size<Math.max(2,Math.ceil(total*.55)))return [];
 return [...pairs].map(([baseIndex,donorIndex])=>({baseIndex,donorIndex})).filter(({baseIndex:i,donorIndex:j})=>{
  const line=base[i],other=donor[j];if(Math.abs(line.startMs-other.startMs)>350)return false;
  // Repeated choruses need unique timing alignment, not merely matching words.
  return b.filter((v,k)=>v===a[i]&&Math.abs(donor[k].startMs-line.startMs)<=350).length===1;
 });
}

export function relayExact(baseText,donorWords){
 const characters=[...baseText],indices=[];for(let i=0;i<characters.length;i++)if(key(characters[i]))indices.push(i);
 if(!indices.length||!Array.isArray(donorWords)||!donorWords.length||donorWords.length>128)return null;
 const parts=donorWords.map(w=>key(w.text));if(parts.some(x=>!x)||parts.join("")!==key(baseText))return null;
 let consumed=0,cursor=0,previous=-1;const words=[];
 for(let i=0;i<donorWords.length;i++){const w=donorWords[i];if(w.timing!=="source"||!validTime(w.startMs)||!validTime(w.endMs)||w.endMs<=w.startMs||w.startMs<previous)return null;
  consumed+=Array.from(parts[i]).length;const end=indices[consumed]??characters.length;if(end<=cursor)return null;
  words.push({text:characters.slice(cursor,end).join(""),startMs:w.startMs,endMs:w.endMs,timing:"source"});cursor=end;previous=w.endMs;
 }
 return words.map(w=>w.text).join("")===baseText?words:null;
}

export function blendExact(base,donor,{sameRecording=false}={}){
 if(!sameRecording||!base||!donor||!Array.isArray(base.lines)||!Array.isArray(donor.lines))return base;
 const pairs=pairLines(base.lines,donor.lines),lines=base.lines.map(l=>({...l,words:[...l.words]}));let borrowed=0;
 for(const {baseIndex:i,donorIndex:j} of pairs){const l=lines[i],d=donor.lines[j];if(l.role!=="lead"||d.role!=="lead"||l.words.length||!d.words.length||l.endMs===null)continue;
  const words=relayExact(l.text,d.words);if(!words||words[0].startMs<l.startMs||words.at(-1).endMs>l.endMs)continue;
  lines[i]={...l,words,timingDonor:donor.source};borrowed++;
 }
 return {...base,lines,timing:lines.some(l=>l.words.length)?"mixed-word-line":base.timing,blend:borrowed?{base:base.source,donor:donor.source,borrowed}:null};
}

export function buildTimeline(lines,{minimal=false,holdShortGaps=false}={}){
 if(!Array.isArray(lines)||lines.length>MAX_LINES)throw Error("Invalid timeline");
 const leads=lines.filter(l=>l.role==="lead");
 const threshold=minimal?5000:3000;let previous=null,leadIndex=0;const result=[];
 for(const line of lines){if(!validTime(line.startMs)||line.endMs!==null&&(!validTime(line.endMs)||line.endMs<line.startMs))throw Error("Invalid line time");
  let displayEndMs=line.endMs;
  if(line.role==="lead"){
   if(previous&&line.startMs<previous.startMs)throw Error("Unsorted leads");
   const from=previous?previous.endMs:0,to=previous?line.startMs:(line.words[0]?.startMs??line.startMs);
   if(from!==null&&to-from>=threshold&&(!previous||previous.endKind==="source"))result.push({kind:"interlude",startMs:from,endMs:to});
   const next=leads[++leadIndex];
   if(holdShortGaps&&next&&line.endMs!==null&&next.startMs>line.endMs&&next.startMs-line.endMs<threshold)displayEndMs=next.startMs;
   previous=line;
  }
  result.push({...line,kind:"lyric",displayEndMs});
 }
 return result;
}

export function activeIndex(leads,positionMs){let lo=0,hi=leads.length-1,found=-1;while(lo<=hi){const mid=(lo+hi)>>>1;if(leads[mid].startMs<=positionMs){found=mid;lo=mid+1}else hi=mid-1}return found}

export function progress(positionMs,startMs,endMs){return validTime(startMs)&&validTime(endMs)&&endMs>startMs?clamp((positionMs-startMs)/(endMs-startMs)):null}

export function wordPose(word,positionMs,{reducedMotion=false}={}){
 if(!word||word.timing!=="source")return {fill:null,scale:1,lift:0,glow:0};
 const d=word.endMs-word.startMs,elapsed=positionMs-word.startMs,p=progress(positionMs,word.startMs,word.endMs);
 if(p===null)return {fill:null,scale:1,lift:0,glow:0};
 const fill=p*p*(3-2*p);if(reducedMotion||elapsed<0)return {fill,scale:1,lift:0,glow:0};
 const held=d>=650,rise=Math.max(d,260),q=clamp(elapsed/rise),k=q*q*(3-2*q)*(elapsed>rise?Math.exp(-(elapsed-rise)/450):1);
 const hit=elapsed<=480?Math.sin(Math.PI*elapsed/480):0;
 return {fill,scale:1+.07*(held?k:hit),lift:held?0:-.05*hit,glow:held?.9*k:0};
}

export function clockPosition(sample,nowMs,identity){
 if(!sample||sample.identity!==identity||!validTime(sample.positionMs)||!Number.isFinite(nowMs)||!Number.isFinite(sample.observedAtMs)||nowMs<sample.observedAtMs||nowMs-sample.observedAtMs>5000||!["playing","paused"].includes(sample.state))return null;
 const delta=sample.state==="playing"?nowMs-sample.observedAtMs:0;
 return Math.min(validTime(sample.durationMs)?sample.durationMs:MAX_MS,sample.positionMs+delta);
}

export function graphemes(text){return typeof Intl!=="undefined"&&typeof Intl.Segmenter==="function"?[...new Intl.Segmenter(undefined,{granularity:"grapheme"}).segment(text)].map(x=>x.segment):[text]}
