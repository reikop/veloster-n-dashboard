'use strict';
// Exercise the real vehicle loader without a browser, network, or user storage.
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const {createHash}=require('node:crypto');
const read=s=>fs.readFileSync(require.resolve(s),'utf8');
const view='<html>__BRAND__ __PAN_SESSION__ __LOCAL_URL__</html>';
const icon='{"BRAND":"image"}';
const parts={'car-art.bin':new TextEncoder().encode(icon),'car-view.bin':new TextEncoder().encode(view)};
const meta=Object.fromEntries(Object.entries(parts).map(([n,b])=>[n,{hash:createHash('sha256').update(b).digest('hex'),size:b.byteLength}]));
const script=read('../assets/launch.html').match(/<script>([\s\S]*?)<\/script>/)[1]
 .replace('__PAN_SESSION__','example-session').replace('__LOCAL_URL__','')
 .replace('/* LOADER */',()=>read('../../third_party/receipt/receipt-hash.js')+'\n'+
  read('../assets/launch.js').replace('__PARTS__',JSON.stringify(meta)));
const site='https://reikop.io';
async function run({hash='',hostname='veloster.local',online=true,offer=false,corrupt=false,badDownload=false}={}){
 const calls=[],events={},state={},button={};
 let redirected,page;
 const source={postMessage(msg,target){
  assert.equal(target,site);assert.doesNotMatch(JSON.stringify(msg),/example-session/);
  const data=Object.fromEntries(Object.entries(parts).map(([n,b])=>[n,b.slice().buffer]));
  const dataMessage={action:'parts',channel:msg.channel,data};
  events.message({source,origin:'https://other.example',data:dataMessage});
  events.message({source:{},origin:site,data:dataMessage});
  if(corrupt)new Uint8Array(data['car-view.bin'])[0]^=1;
  events.message({source,origin:site,data:dataMessage});
 }};
 const context={
  window:{opener:offer?source:null,addEventListener:(k,f)=>events[k]=f,removeEventListener:k=>delete events[k]},
  document:{querySelector:s=>s==='button'?button:{},open(){},write(s){page=s},close(){}},
  localStorage:{getItem:k=>state[k],setItem:(k,v)=>state[k]=v},
  location:{hash,hostname,port:'8787',replace:s=>redirected=s},
  navigator:{onLine:online},matchMedia:()=>({matches:false}),setTimeout,clearTimeout,
  TextEncoder,TextDecoder,ArrayBuffer,Uint8Array,AbortController,
  fetch:async path=>{
   calls.push(path);
   const bytes=parts[path.slice(1)].slice();
   if(badDownload)bytes[0]^=1;
   return {ok:true,arrayBuffer:async()=>bytes.buffer};
  }
 };
 vm.runInNewContext(script,context);
 await new Promise(resolve=>setImmediate(resolve));
 assert.doesNotMatch(JSON.stringify(state),/example-session/);
 return {page,redirected,calls,button};
}
(async()=>{
 const first=await run();
 assert.equal(first.redirected,site+'/n-web/#connect');assert.deepEqual(first.calls,[]);
 assert.equal((await run({hostname:'172.20.10.2'})).redirected,site+'/n-web/#connect-172.20.10.2');
 for(const hash of ['#drive','#vehicle-link','#meter-link','#trip-123456789abcdef012345678']){
  const linked=await run({hash,offer:true});
  assert.equal(linked.page,'<html>image example-session </html>');assert.deepEqual(linked.calls,[]);
 }
 const fallback=await run({hash:'#drive',offer:true,corrupt:true});
 assert.deepEqual(fallback.calls,['/car-view.bin']);assert(fallback.page);
 const offline=await run({online:false});
 assert.deepEqual(offline.calls,['/car-art.bin','/car-view.bin']);assert(offline.page);
 const invalid=await run({online:false,badDownload:true});
 assert.equal(invalid.page,undefined);assert.equal(invalid.button.hidden,false);
 console.log('OK: vehicle redirect, installed link, bad origin/source, digest, offline fallback and session isolation');
})().catch(e=>{console.error(e);process.exitCode=1});
