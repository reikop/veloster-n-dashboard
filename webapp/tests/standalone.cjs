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
 for(const op of ['settings','custom','backup','restore','profile','pair','mileage','driverank','destination','https://example.com'])
  await send(op,'bad');
 assert.equal(requests.length,0);
 await send('driverank','dragupload 100');
 assert.equal(requests.length,0);
 await send('driverank','dragjoin 달빛');
 assert.deepEqual(requests.pop(),['/settings','POST','dragjoin 달빛']);
 await send('driverank','drivejoin 바다');
 assert.deepEqual(requests.pop(),['/settings','POST','drivejoin 바다']);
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

function viewport(){
 const html=read('index.html');
 const source=html.match(/let lastLayout=''[\s\S]*?function fit\(\)\{[\s\S]*?\n\}/)[0];
 const field={},screen={width:440,height:956};
 const window={innerWidth:440,innerHeight:956,visualViewport:{height:894}};
 let height,keyboard;
 const root={clientHeight:956,style:{setProperty:(key,value)=>{if(key==='--vh')height=value}}};
 const document={documentElement:root,activeElement:null,
  body:{classList:{toggle:(key,value)=>{if(key==='keyboard')keyboard=value}}}};
 const fit=vm.runInNewContext(source+'\nfit',{document,window,navigator:{standalone:true},screen,field,draw(){}});
 const check=(h,k=false)=>{fit();assert.equal(height,h+'px');assert.equal(keyboard,k)};
 // The physical display can extend below the last drawable and tappable row.
 check(894);
 root.clientHeight=window.innerHeight=894;check(894);
 document.activeElement=field;window.visualViewport.height=552;check(552,true);
 window.visualViewport.height=894;check(894);
 document.activeElement=null;window.visualViewport.height=956;check(894);
 root.clientHeight=window.innerHeight=956;check(956);
 window.innerWidth=956;window.innerHeight=440;check(440);
 console.log('OK: controls stay in the visible viewport on launch, keyboard close and rotation');
}
viewport();
// The installed iPhone app must remain usable without the car. Only a tap
// follows the separate HTTP link, without automatic frame or certificate requests.
{
 const window={MessageChannel:true,addEventListener(){}};
 const nodes={},frames=[];
 const element=()=>({dataset:{},classList:{add(){},toggle(){}},setAttribute(){},after(a){nodes[a.id]=a},lastElementChild:{},lastChild:{}});
 const $=id=>nodes[id]??=element();
 const document={body:{...element(),append:f=>frames.push(f)},createElement:element,addEventListener(){}};
 const location={origin:site,hash:''};
 const Trip={render(){},automatic(){return null}};
 const unexpected=()=>assert.fail('iPhone must not probe or retry in the background');
 window.addEventListener=document.addEventListener=unexpected;
 const env={window,top:window,document,location,Trip,$,node:element,VehicleUI:{open:unexpected},navigator:{permissions:{query:unexpected}},
  requestId:unexpected,setTimeout:unexpected,clearTimeout(){}};
 vm.runInNewContext(read('standalone.js')+'\nCarLink.start(true,true);',env);
 vm.runInNewContext("CarLink.render('오프라인 준비 완료');CarLink.start(true,false)",env);
 assert.equal(frames.length,0);
 assert.equal(vm.runInNewContext('CarLink.enabled()',env),false);
 assert.equal($('linkHost').textContent,'오프라인 준비 완료');
 assert.equal($('linkTitle').textContent,'차량 화면');
 assert.equal($('recheck').hidden,true);
 assert.equal($('state').hidden,true);
 assert.equal($('carShortcut').href,origin+'/#drive');
 assert.equal($('carShortcut').target,'_blank');
 assert.equal($('carShortcut').rel,'noopener noreferrer');
 assert.notEqual($('carShortcut').hidden,true);
 assert.equal($('openVehicle').hidden,false);
 assert.equal(nodes.tlsSetup,undefined);
}
// Legacy startup settings and bookmarks must never navigate out of the app.
{
 const actions=[];
 const window={};
 const location={origin:site,hash:'#drive',pathname:'/n-web/',search:'?update=1'};
 const history={replaceState:(a,b,url)=>actions.push(url)};
 vm.runInNewContext(read('standalone.js'),{window,top:window,location,history});
 assert.deepEqual(actions,['/n-web/?update=1']);
 assert.doesNotMatch(read('standalone.js'),/location\.(?:assign|replace)\(|vn\.openVehicleOnLaunch/);
}
run().catch(e=>{console.error(e);process.exitCode=1});
