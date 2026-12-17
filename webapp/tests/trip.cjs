'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const {webcrypto}=require('node:crypto');
const read=name=>fs.readFileSync(require.resolve('../assets/'+name),'utf8');
const ui=read('index.html'),sender=read('trip.js'),receiver=read('trip-receive.js');
const site='https://reikop.io',origin='http://veloster.local:8787',channel='nweb-trip-1';
const place={type:'route',name:'선택한 장소',addr:'도로명 주소',lat:37.5,lon:127.5,kakaoQuery:'입력한 검색어'};
const helpers=ui.slice(ui.indexOf('const text=(s,n)'),ui.indexOf('try{const a=JSON.parse(localStorage'))+
 ui.slice(ui.indexOf('function parsed(s)'),ui.indexOf('function cleanPaste'))+
 ui.slice(ui.indexOf('function destinationBody('),ui.indexOf("$('send').onclick"));
const store=new Map(),received=[],events={},elements={};
function $(id){return elements[id]??={lastElementChild:{},firstChild:{},showModal(){},close(){}}}
const popup={postMessage:(msg,url)=>{assert.equal(url,origin);received.push(msg)}};
const window={
 addEventListener:(k,f)=>events[k]=f,removeEventListener:(k,f)=>{if(events[k]===f)delete events[k]},
 open:url=>{assert.match(url,/^http:\/\/veloster\.local:8787\/#trip-[a-f\d]{24}$/);popup.token=url.split('#trip-')[1];return popup}
};
const env={window,document:{addEventListener(){}},crypto:webcrypto,navigator:{},AbortController,TextEncoder,
 setTimeout(){},clearTimeout(){},setInterval(){},clearInterval(){},$,localStorage:{
  getItem:k=>store.get(k)??null,setItem:(k,v)=>store.set(k,v),removeItem:k=>store.delete(k)
 },draw(){},hint(){},show(){},mode:'recent',field:{},selection:place,cancelSearch(){},results:[],
 requestPlaces:async()=>[{...place,addr:'변경된 주소'},place]};
const trip=vm.runInNewContext(helpers+'\n'+read('place-order.js')+'\n'+sender+'\nTrip',env);
const saved=()=>JSON.parse([...store.values()][0]);
const signal=(action,extra={})=>({source:popup,origin,data:{action,channel,token:popup.token,...extra}});
async function check(){
 await $('reserve').onclick();
 const row=saved();
 assert.equal(row.query,place.kakaoQuery);assert.equal(row.state,'pending');
 assert.doesNotMatch(JSON.stringify(row),/선택한 장소|도로명 주소|37\.5|127\.5/);
 trip.launch(()=>{});
 const ready=signal('ready');
 await events.message({...ready,origin:'https://other.example'});
 await events.message({...ready,source:{}});
 await events.message(signal('ready',{token:'old'}));
 assert.equal(received.length,0);
 await Promise.all([events.message(ready),events.message(ready)]);
 assert.equal(received.length,1);
 assert.equal(received[0].target,place);assert.equal(saved().state,'review');
 await events.message(signal('result',{id:'wrong',result:'SENT'}));assert.equal(saved().state,'review');
 await events.message(signal('result',{id:row.id,result:'CAMERA'}));assert.equal(saved().state,'pending');
 trip.launch(()=>{});
 await events.message(signal('ready'));assert.equal(received[1].id,row.id);
 await events.message(signal('result',{id:row.id,result:'SENT'}));
 assert.equal(store.size,0);
 await $('reserve').onclick();
 const key=[...store.keys()][0];
 store.set(key,JSON.stringify({...saved(),created:Date.now()-86401000}));
 assert.equal(trip.pending(),false);
 trip.render();await Promise.resolve();assert.equal(store.size,0);

 const centre={lat:37.555,lon:126.971};
 env.selection=vm.runInNewContext('PlaceOrder.rank([selection],selection.name,{lat:37.55495,lon:126.9709})[0]',env);
 await $('reserve').onclick();
 assert.deepEqual(saved().near,centre);
 assert.doesNotMatch(JSON.stringify(saved()),/37\.55495|126\.9709|37\.5,|127\.5/);
 let checked=false;
 env.requestPlaces=async(q,ctl,near)=>{assert.deepEqual({...near},centre);checked=true;return [env.selection]};
 trip.launch(()=>{});await events.message(signal('ready'));
 assert(checked);assert.doesNotMatch(JSON.stringify(received.at(-1)),/37\.555|126\.971/);
 await events.message(signal('result',{id:saved().id,result:'SENT'}));
 assert.equal(store.size,0);
 store.set(key,JSON.stringify({...row,near:{lat:37.12345,lon:127}}));
 assert.equal(trip.pending(),false);store.clear();

 const sent=[],replies=[],listeners={};
 const source={postMessage:(msg,url)=>{assert.equal(url,site);replies.push(msg)}};
 const ctx={preview:false,history:{replaceState(){}},location:{origin,hash:'#trip-'+row.id},
  window:{opener:source,addEventListener:(k,f)=>listeners[k]=f,removeEventListener(){}},
  document:{hidden:false},$,messages:{},sending:false,setTimeout(){},clearTimeout(){},
  local:async(path,body)=>{if(path==='/status')return 'READY';assert.equal(path,'/destination');sent.push(body);return 'SENT'}};
 vm.runInNewContext(helpers+'\n'+receiver,ctx);
 listeners.load();await Promise.resolve();await new Promise(r=>setImmediate(r));
 assert.equal(replies[0].action,'ready');
 const msg={source,origin:site,data:{...received[0],token:row.id}};
 await listeners.message({...msg,origin:site+'.invalid'});
 await listeners.message({...msg,source:{}});
 assert.equal(sent.length,0);
 await Promise.all([listeners.message(msg),listeners.message(msg)]);
 assert.deepEqual(sent,[[row.id,'route',place.name,place.addr,'37.5000000','127.5000000'].join('\n')]);
 assert.equal(replies.at(-1).result,'SENT');
 console.log('OK: local next destination, exact match, expiry, origin, source, nonce, rear camera retry and one dispatch');
}
check().catch(e=>{console.error(e);process.exitCode=1});
