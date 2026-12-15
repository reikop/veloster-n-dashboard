'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const read=s=>fs.readFileSync(require.resolve('../assets/'+s),'utf8');
const script=read('app-link.js').replace('/* LOCAL_TRANSPORT */',read('transport.js')).replace('__PAN_SESSION__','fake-session');
const site='https://reikop.io',origin='http://veloster.local:8787',nonce='c'.repeat(24);
async function run(){
 const requests=[],responses=[],events={},port={postMessage:r=>responses.push(r),close(){this.closed=true}};
 let greeting;
 const parent={postMessage:(value,target)=>{assert.equal(target,site);greeting=value}};
 const window={addEventListener:(k,f)=>events[k]=f,removeEventListener:k=>delete events[k]};
 const document={hidden:false},location={origin,hash:'#'+nonce};
 const fetch=async (path,opt)=>{
  assert.equal(opt.mode,'same-origin');assert.equal(opt.headers['X-N-Code'],'fake-session');
  requests.push([path,opt.method,opt.body]);
  return {ok:true,text:async()=>'READY'};
 };
 const env={parent,window,location,document,fetch,top:parent,AbortController,clearTimeout,setTimeout};
 for(const modify of [{top:window},{top:{}},{location:{origin,hash:'#wrong'}},{location:{origin:site,hash:'#'+nonce}}]){
  vm.runInNewContext(script,{...env,...modify});assert.equal(greeting,undefined);
 }
 vm.runInNewContext(script,env);
 assert.equal(greeting.nonce,nonce);
 const hello={origin:site,source:parent,ports:[port],data:greeting};
 for(const bad of [{origin:site+'.invalid'},{source:{}},{data:{...greeting,nonce:'old'}},{ports:[]}]){
  events.message({...hello,...bad});assert.equal(port.onmessage,undefined);
 }
 events.message(hello);assert.equal(events.message,undefined);
 let id=0;
 const send=(op,value)=>port.onmessage({data:{id:++id,op,value}});
 for(const op of ['settings','custom','backup','restore','profile','pair','mileage','destination','https://example.com'])
  await send(op,'bad');
 assert.equal(requests.length,0);
 await send('status');await send('mode');await send('odometer');await send('circuit');
 const route=nonce+'\nsearch\n역\n\n\n';
 await send('destination',route);
 assert.deepEqual(requests,[['/status','GET',undefined],['/settings','POST','vehicle'],
  ['/odometer','GET',undefined],['/circuit','GET',undefined],['/destination','POST',route]]);
 document.hidden=true;await send('destination',route);assert.equal(requests.length,5);
 events.pagehide();assert(port.closed);
 assert.doesNotMatch(JSON.stringify([greeting,responses]),/fake-session/);
 console.log('OK: standalone frame origin, source, nonce, command scope, no credential transfer or background delivery');
}
run().catch(e=>{console.error(e);process.exitCode=1});
