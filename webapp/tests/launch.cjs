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
  read('../assets/launch.js').replace('__PARTS__',JSON.stringify(meta)))
 .replace('/* LOCAL_TRANSPORT */',()=>read('../assets/transport.js'));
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
async function distance(withOpener,value){
 const nonce='9'.repeat(24),calls=[],events={},sent=[],elements={};
 let closed=false;
 const opener={postMessage:(data,target)=>{assert.equal(target,site);sent.push(data)}};
 const window={opener:withOpener?opener:null,addEventListener:(k,f)=>events[k]=f,
  removeEventListener:k=>delete events[k],close:()=>{closed=true}};
 const context={
  window,document:{querySelector:s=>elements[s]??={}},
  location:{hash:'#km-'+nonce,hostname:'veloster.local',port:'8787',origin:'http://veloster.local:8787'},
  navigator:{onLine:true},matchMedia:()=>({matches:false}),AbortController,setTimeout,clearTimeout,
  fetch:async(path,options)=>{
   calls.push(path);assert.equal(options.headers['X-N-Code'],'example-session');
   assert.equal(options.method,'GET');assert.equal(options.mode,'same-origin');
   return {ok:true,text:async()=>value};
  }
 };
 vm.runInNewContext(script,context);
 await new Promise(resolve=>setImmediate(resolve));
 assert.deepEqual(calls,['/odometer']);
 if(value==='CAMERA'){
  assert.equal(sent.length,0);assert.equal(elements.button.hidden,false);
  assert.match(elements.p.textContent,/후방/);return;
 }
 assert.equal(elements.strong.textContent,'35,200 km');
 if(!withOpener){assert.equal(sent.length,0);return}
 const channel='n-drive-odometer';
 assert.deepEqual({...sent[0]},{channel,nonce,km:value});
 const ack={source:opener,origin:site,data:{channel,nonce,action:'received'}};
 for(const bad of [{source:{}},{origin:site+'.invalid'},{data:{...ack.data,nonce:'other'}}]){
  events.message({...ack,...bad});assert(!closed);
 }
 events.message(ack);assert(closed);
}
(async()=>{
 await distance(true,'35200');await distance(false,'35200');await distance(true,'CAMERA');
 for(const hostname of ['veloster.local','172.20.10.2'])for(const online of [true,false]){
  const first=await run({hostname,online});
  assert.equal(first.redirected,undefined);
  assert.deepEqual(first.calls,['/car-art.bin','/car-view.bin']);
  assert.equal(first.page,'<html>image example-session </html>');
 }
 for(const hash of ['#drive','#vehicle-link','#meter-link','#trip-123456789abcdef012345678']){
  const linked=await run({hash,offer:true});
  assert.equal(linked.page,'<html>image example-session </html>');assert.deepEqual(linked.calls,[]);
 }
 const fallback=await run({hash:'#drive',offer:true,corrupt:true});
 assert.deepEqual(fallback.calls,['/car-view.bin']);assert(fallback.page);
 const invalid=await run({online:false,badDownload:true});
 assert.equal(invalid.page,undefined);assert.equal(invalid.button.hidden,false);
 console.log('OK: local first launch with or without internet, installed link, bad origin/source, digest and session isolation');
})().catch(e=>{console.error(e);process.exitCode=1});
