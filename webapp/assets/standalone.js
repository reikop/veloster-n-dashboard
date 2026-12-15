'use strict';
// The HTTPS app keeps its own UI, ledger and bookmarks. An isolated vehicle
// frame holds the short-lived credentials. No vehicle traffic goes to the site.
const CarLink=(()=>{
 const origin='http://veloster.local:8787',channel='nweb-standalone-1';
 const calls=new Map();
 let enabled=false,connected=false,frame,port,nonce,stream,next=0,timer,deadline,attempt=0;
 let initial=true,phase='idle',cacheLabel='',active=false,reserved,permission,apple=false,installed=false;
 // A real, user-tapped link can open the tethered site in Safari even when
 // iOS cannot embed it in the HTTPS app. Never navigate the PWA on startup.
 function addShortcut(){
  const shortcut=node('a','pill','차량 화면 열기');
  shortcut.id='carShortcut';
  shortcut.href=origin+'/#drive';
  shortcut.target='_blank';shortcut.rel='noopener noreferrer';
  shortcut.onclick=VehicleUI.open;
  shortcut.setAttribute('aria-label','Safari에서 차량 화면 열기');
  $('state').hidden=true;
  $('state').after(shortcut);
 }
 // Old bookmarks should open the installed UI without leaving its origin.
 if(window===top&&location.origin==='https://reikop.io'&&location.hash==='#drive')
  history.replaceState(null,'',location.pathname+location.search);
 function render(cache){
  if(cache)cacheLabel=cache;
  if(apple){
   $('linkTitle').textContent='차량 화면';
   $('linkNote').textContent='내비와 블루투스 테더링으로 연결한 뒤 차량 화면을 열면 Safari에서 실시간 계기판을 볼 수 있어요.';
   $('linkHostLabel').textContent='휴대폰 저장 상태';
   $('linkHost').textContent=cacheLabel;
   $('openVehicle').hidden=false;
   $('recheck').hidden=true;
   return;
  }
  if(!enabled)return;
  document.body.classList.toggle('connected',connected);
  const trying=phase==='checking',denied=phase==='denied';
  const name=connected?'차량 연결됨':trying?'차량 연결 중':denied?'연결 권한 필요':'차량 미연결';
  $('state').textContent=name;
  $('state').dataset.state=connected?'READY':trying?'WAIT':'OFFLINE';
  $('state').setAttribute('aria-label',name+' · 연결 설정');
  $('linkTitle').textContent=name;
  $('linkNote').textContent=connected?'게이지와 서킷에서 실시간 정보를 확인하세요.':
   denied?'휴대폰의 앱 또는 사이트 설정에서 로컬 네트워크 접근을 허용하고 다시 시도하세요.':
   trying?'블루투스 테더링으로 연결된 내비를 찾고 있어요.':
   '테더링과 내비 계기판을 확인하세요. 자동 연결을 지원하지 않는 기기는 직접 연결할 수 있어요.';
  $('linkHostLabel').textContent='휴대폰 저장 상태';
  $('linkHost').textContent=cacheLabel;
  $('recheck').hidden=phase!=='offline'&&!denied;
  $('openVehicle').hidden=$('recheck').hidden;
  $('recheck').lastElementChild.textContent='다시 시도';
  $('direct').lastChild.textContent=connected?'내비에서 검색':'검색어 확인';
  $('direct').setAttribute('aria-label',connected?'순정 내비 검색어 확인':'검색어 즐겨찾기 확인');
  $('snapshots').hidden=true;
  if(!connected)$('signal').textContent=trying?'차량을 찾고 있어요.':'차량 미연결 · 설정에서 다시 시도할 수 있어요.';
 }
 function update(){
  render();Trip.render();statusInfo();
  if(mode==='ledger')Ledger.connectionChanged();
  if(mode==='gauges'||mode==='circuit')Instruments.reconnect();
  if(mode==='recent'&&!selection)draw();
 }
 function close(){
  clearTimeout(deadline);clearTimeout(timer);
  port?.close();port=null;frame?.remove();frame=null;
  stream=null;
  for(const done of [...calls.values()])done(null);
 }
 function lost(){
  close();
  if(!active)return;
  connected=false;status='OFFLINE';phase=permission?.state==='denied'?'denied':'offline';update();
  if(phase==='denied')return;
  timer=setTimeout(()=>connect(false),[5000,12000,30000][Math.min(attempt++,2)]);
 }
 async function watchPermission(){
  if(!navigator.permissions?.query)return;
  for(const name of ['local-network','local-network-access']){
   try{permission=await navigator.permissions.query({name})}catch{continue}
   permission.onchange=()=>{
    if(!active)return;
    if(permission.state==='denied')lost();
    else if(!connected&&!port)connect();
   };
   if(active&&!connected&&permission.state==='denied')lost();
   break;
  }
 }
 function request(op,value,signal){
  if(!port||signal?.aborted)return Promise.resolve(null);
  return new Promise(resolve=>{
   const id=++next,limit=['sample','circuit','status'].includes(op)?2100:5600;
   const expire=setTimeout(cancel,limit);
   function cancel(){port?.postMessage({id,op:'cancel'});done(null)}
   function done(result){
    clearTimeout(expire);signal?.removeEventListener('abort',cancel);
    calls.delete(id);resolve(result);
   }
   calls.set(id,done);signal?.addEventListener('abort',cancel,{once:true});
   port.postMessage({id,op,value});
  });
 }
 function receive({data}){
  if(!Number.isSafeInteger(data?.id))return;
  if(stream&&data.id===stream.id){
   if(data.ended)stream.onclose?.();
   else if(typeof data.sample==='string'&&data.sample.length<=2048)stream.onmessage?.({data:data.sample});
  }else if(typeof data.result==='string'&&data.result.length<=65536)calls.get(data.id)?.(data.result);
 }
 function socket(){
  if(!connected||!port)throw Error('offline');
  const id=++next;
  stream={id,close(){if(stream?.id===id){stream=null;port?.postMessage({id,op:'stop'})}}};
  port.postMessage({id,op:'start'});
  return stream;
 }
 async function ping(){
  const at=port;
  const result=await request('status');
  if(!at||at!==port||!active)return;
  if(!['READY','WAIT','CAMERA','MOVING','UNAVAILABLE'].includes(result)){lost();return}
  clearTimeout(deadline);
  const first=!connected;
  const changed=status!==result;
  status=result;connected=true;phase='online';attempt=0;
  timer=setTimeout(ping,4000);
  if(first){
   update();
   if(installed&&initial&&!Trip.pending()&&mode==='recent'&&!selection&&!field.value&&!document.querySelector('dialog[open]'))show('gauges');
   initial=false;
   Cloud.refreshMileage();
  }else if(changed){
   statusInfo();
   if(mode==='ledger'&&status==='READY')Ledger.connectionChanged();
  }
  if(reserved&&status==='READY'&&mode==='recent'&&!selection&&!field.value&&!document.querySelector('dialog[open]')){
   const id=reserved;reserved=null;Trip.deliver(id);
  }
 }
 function greet(e){
  if(!frame||port||e.origin!==origin||e.source!==frame.contentWindow||
      e.data?.channel!==channel||e.data.nonce!==nonce)return;
  const pair=new MessageChannel();
  port=pair.port1;port.onmessage=receive;
  e.source.postMessage({channel,nonce},origin,[pair.port2]);
  ping();
 }
 function connect(visible=true){
  if(!active||document.hidden||connected)return;
  if(permission?.state==='denied'){lost();return}
  close();
  if(visible){phase='checking';render()}
  nonce=requestId();
  frame=document.createElement('iframe');
  frame.hidden=true;frame.title='차량 연결';frame.referrerPolicy='no-referrer';
  frame.setAttribute('sandbox','allow-scripts allow-same-origin');
  frame.src=origin+'/app-link#'+nonce;
  deadline=setTimeout(lost,attempt?5000:8000);
  document.body.append(frame);
 }
 function pause(){
  active=false;close();
  if(connected){connected=false;status='OFFLINE';phase='idle';update()}
 }
 function resume(){
  if(document.hidden||active)return;
  reserved=installed?Trip.automatic():null;active=true;connect();
 }
 function start(ios,app){
  if(enabled||apple||window!==top||location.origin!=='https://reikop.io')return;
  // iOS uses a top-level HTTP link only. Do not start a bridge, schedule
  // retries, request permissions, or mark an offline reservation as automatic.
  if(ios){
   apple=true;addShortcut();render();Trip.render();return;
  }
  if(!window.MessageChannel)return;
  installed=app;enabled=true;document.body.classList.add('standalone');
  $('state').onclick=()=>{if(!sending)show('connection',true)};
  $('recheck').onclick=()=>{attempt=0;connect()};
  for(const name of ['pointerdown','keydown','input'])document.addEventListener(name,()=>{initial=false;reserved=null},true);
  window.addEventListener('message',greet);
  window.addEventListener('online',()=>{if(active&&!connected)connect()});
  document.addEventListener('visibilitychange',()=>document.hidden?pause():resume());
  window.addEventListener('pagehide',pause);window.addEventListener('pageshow',resume);
  render();Trip.render();resume();watchPermission();
 }
 async function send(body){
  if(!connected||document.hidden||status!=='READY')return 'WAIT';
  return await request('destination',body)||'UNKNOWN';
 }
 async function readOnce(){
  // Called synchronously by a manual lookup when the in-app link is down.
  // Use the HTTP launcher, including on iOS, and only accept its nonce reply.
  const nonce=requestId(),channel='n-drive-odometer';
  const child=window.open(origin+'/#km-'+nonce,'_blank');
  if(!child)return Promise.resolve('POPUP');
  return new Promise(resolve=>{
   const timer=setTimeout(()=>finish('OFFLINE'),45000);
   function finish(value){
    clearTimeout(timer);window.removeEventListener('message',receive);resolve(value);
   }
   function receive(e){
    if(e.origin!==origin||e.source!==child||e.data?.channel!==channel||e.data.nonce!==nonce||
       typeof e.data.km!=='string'||!/^[1-9][0-9]{0,5}$/.test(e.data.km))return;
    child.postMessage({channel,nonce,action:'received'},origin);
    finish(e.data.km);
   }
   window.addEventListener('message',receive);
  });
 }
 return {start,render,request,socket,send,readOnce,connected:()=>connected,enabled:()=>enabled,direct:()=>apple};
})();
function liveSocket(){return CarLink.socket()}
function readCircuit(ctl){return CarLink.request('circuit',null,ctl.signal)}
function gaugeSample(ctl){return CarLink.request('sample',null,ctl.signal)}
function vehicleKm(){return CarLink.request('odometer')}
