'use strict';
// The HTTPS app keeps its own UI, ledger and bookmarks. It reaches the navi
// over a WebRTC data channel, or else an isolated vehicle frame that holds the
// short-lived credentials. No vehicle traffic goes to the site.
const CarLink=(()=>{
 const origin='http://veloster.local:8787',channel='nweb-standalone-1';
 // Every navi shares these public values, so the page can build the answer
 // itself: no signaling server and no internet connection.
 const rtc={fp:'4A:12:E9:86:7B:9C:D8:06:5E:7F:B8:D6:6D:81:AB:C3:DD:41:42:EE:0F:91:FE:4D:67:41:DF:9E:A1:2B:6D:B8',
  pwd:'n-drive-vehicle-link-v1-public',prefix:'nd',port:8787,label:'n-link-v1',live:'n-live-v1',key:'n-drive-navi-ip',where:'n-drive-navi-key'};
 const calls=new Map();
 let enabled=false,connected=false,frame,port,nonce,stream,next=0,timer,deadline,attempt=0,tries=0,rtcOnly=false;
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
  steps(!connected);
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
   '아래 순서대로 확인한 뒤 다시 시도하세요.';
  $('linkHostLabel').textContent='휴대폰 저장 상태';
  $('linkHost').textContent=cacheLabel;
  $('recheck').hidden=phase!=='offline'&&!denied;
  // Android browsers do not resolve veloster.local, so the direct page only showed an error there: the steps instead.
  $('openVehicle').hidden=$('recheck').hidden||/Android/.test(navigator.userAgent);
  $('recheck').lastElementChild.textContent='다시 시도';
  $('direct').lastChild.textContent=connected?'내비에서 검색':'검색어 확인';
  $('direct').setAttribute('aria-label',connected?'순정 내비 검색어 확인':'검색어 즐겨찾기 확인');
  $('snapshots').hidden=true;
  if(!connected)$('signal').textContent=trying?'차량을 찾고 있어요.':'차량 미연결 · 설정에서 다시 시도할 수 있어요.';
 }
 // Android: what most often keeps the link down, Samsung Internet included (the camera's QR opens it by default)
 function steps(show){
  const list=$('linkSteps');list.hidden=!show;if(!show)return;
  const samsung=/SamsungBrowser/.test(navigator.userAgent);
  const chrome=node('li','',samsung?'지금은 삼성 인터넷이에요. 삼성 인터넷 말고 Chrome으로 여세요.':'삼성 인터넷 말고 Chrome으로 여세요.');
  if(samsung){
   const open=node('a','','Chrome으로 열기');
   open.href='intent://'+location.host+location.pathname+location.search+'#Intent;scheme=https;package=com.android.chrome;end';
   chrome.append(open);
  }
  list.replaceChildren(node('li','','휴대폰 블루투스를 켜고 내비와 연결하세요.'),
   node('li','','휴대폰 설정 → 테더링에서 블루투스 테더링을 켜세요.'),chrome,
   node('li','','Chrome이 로컬 네트워크 기기 접근을 물으면 허용을 누르세요.'));
 }
 function update(){
  render();Trip.render();statusInfo();
  if(mode==='ledger')Ledger.connectionChanged();
  if(mode==='gauges'||mode==='circuit')Instruments.reconnect();
  if(mode==='recent'&&!selection)draw();
 }
 // Candidate navi addresses, split so that each peer connection checks a
 // short list: one long list takes Chrome over 15 s, groups of 32 in parallel
 // under one second.
 function rtcGroups(){
  let last='';
  try{last=localStorage.getItem(rtc.key)||'';if(!/^(?:\d{1,3}\.){3}\d{1,3}$/.test(last))last=''}catch{}
  // iPhone Personal Hotspot leases 172.20.10.2-14 to Bluetooth clients.
  const first=[last];
  for(let i=2;i<=14;i++)first.push('172.20.10.'+i);
  const groups=[[...new Set(first.filter(Boolean))]];
  // Android Bluetooth tethering: AOSP leases 192.168.44.x; some phones use 10.255.55.x.
  if(!rtcOnly)for(const net of ['192.168.44.','10.255.55.']){
   const android=[];
   for(let i=2;i<=254;i++)if(net+i!==last)android.push(net+i);
   for(let i=0;i<android.length;i+=32)groups.push(android.slice(i,i+32));
  }
  groups.remembered=!!last;
  return groups;
 }
 // The navi reports its address on the phone link to the site (where.php) under a
 // random key that this app learns on its first connection, so a tethering range
 // chosen at random later is found too. Without the key the site offers the navis
 // recently seen near this phone's IPv6 network.
 function rtcWhere(){
  if(location.protocol!=='https:')return Promise.resolve([]);
  let key='';
  try{key=localStorage.getItem(rtc.where)||'';if(!/^[0-9a-f]{32}$/.test(key))key=''}catch{}
  const stop=new AbortController();setTimeout(()=>stop.abort(),3000);
  const ask=url=>fetch(url,{cache:'no-store',signal:stop.signal}).then(r=>r.ok?r.json():null)
   .then(j=>(Array.isArray(j?.ips)?j.ips:[]).filter(ip=>/^(?:\d{1,3}\.){3}\d{1,3}$/.test(ip)).slice(0,4))
   .catch(()=>[]);
  return key?ask('where.php?t='+key).then(ips=>ips.length?ips:ask('where.php')):ask('where.php');
 }
 function learnWhere(){
  request('where').then(r=>{
   const m=/^WHERE ([0-9a-f]{32})$/.exec(r||'');
   if(m)try{localStorage.setItem(rtc.where,m[1])}catch{}
  });
 }
 // The first data channel that opens wins; the other attempts are closed.
 function rtcConnect(){
  const peers=new Set(),groups=rtcGroups(),known=new Set(groups.flat());
  return new Promise((resolve,reject)=>{
   let left=groups.length+1,won=null,scanning=false;
   const fail=()=>{if(--left===0&&!won)reject(Error('rtc'))};
   const attempt=hosts=>rtcPort(hosts,peers).then(p=>{
    if(won){p.close();return}
    won=p;resolve(p);
    for(const pc of peers)if(pc!==p.pc)pc.close();
   },()=>{fail();scan()});
   // The address the navi QR (or the last connection) left, and the site's answer for its key, come first; the
   // tethering ranges only when those have not connected within 2.5 s.
   const scan=()=>{if(scanning||won)return;scanning=true;for(const hosts of groups.slice(1))attempt(hosts)};
   attempt(groups[0]);
   if(groups.remembered)setTimeout(scan,2500);else scan();
   rtcWhere().then(ips=>{
    const fresh=ips.filter(ip=>!known.has(ip));
    if(fresh.length&&!won)attempt(fresh);else fail();
   });
  });
 }
 function rtcAnswer(offer,hosts){
  const mid=(/^a=mid:(\S+)/m.exec(offer)||[,'0'])[1];
  const ufrag=rtc.prefix+requestId().slice(0,8);
  return ['v=0','o=- 1 1 IN IP4 0.0.0.0','s=-','t=0 0','a=group:BUNDLE '+mid,'a=ice-lite',
   `m=application ${rtc.port} UDP/DTLS/SCTP webrtc-datachannel`,'c=IN IP4 0.0.0.0','a=mid:'+mid,
   'a=ice-ufrag:'+ufrag,'a=ice-pwd:'+rtc.pwd,'a=fingerprint:sha-256 '+rtc.fp,'a=setup:passive',
   'a=sctp-port:5000','a=max-message-size:262144',
   ...hosts.map((h,i)=>`a=candidate:${i+1} 1 udp ${2130706431-i} ${h} ${rtc.port} typ host`),
   'a=end-of-candidates',''].join('\r\n');
 }
 // Resolves to an object shaped like the frame's MessagePort.
 function rtcPort(hosts,peers){
  if(!window.RTCPeerConnection)return Promise.reject(Error('rtc'));
  // Gauge samples use their own channel: a lost one is skipped, never waited for.
  const pc=new RTCPeerConnection(),dc=pc.createDataChannel(rtc.label),
   live=pc.createDataChannel(rtc.live,{ordered:false,maxRetransmits:0});
  let liveId=0,liveSeq=0;
  peers.add(pc);
  const adapter={pc,onmessage:null,onclose:null,
   postMessage({id,op,value}){if(dc.readyState==='open')dc.send(id+' '+op+(typeof value==='string'?'\n'+value:''))},
   close(){adapter.onclose=null;pc.close()}};
  const ended=()=>{const f=adapter.onclose;adapter.onclose=null;f?.()};
  dc.onmessage=({data})=>{
   const m=typeof data==='string'&&/^([1-9][0-9]{0,15}) (result|sample|ended)(?:\n([\s\S]*))?$/.exec(data);
   if(!m)return;
   const id=+m[1];
   if(m[2]==='sample'&&id<=liveId)return;
   adapter.onmessage?.({data:m[2]==='result'?{id,result:m[3]??''}:m[2]==='sample'?{id,sample:m[3]??''}:{id,ended:true}});
  };
  live.onmessage=({data})=>{
   const m=typeof data==='string'&&/^([1-9][0-9]{0,15}) sample ([1-9][0-9]{0,9})\n([\s\S]*)$/.exec(data);
   if(!m||+m[1]<liveId)return;
   const id=+m[1],seq=+m[2];
   if(id>liveId){liveId=id;liveSeq=0}
   if(seq<=liveSeq)return; // an older sample arriving late
   liveSeq=seq;
   adapter.onmessage?.({data:{id,sample:m[3]}});
  };
  dc.onclose=ended;
  return new Promise((resolve,reject)=>{
   const fail=()=>{clearTimeout(limit);pc.close();reject(Error('rtc'))};
   const limit=setTimeout(fail,7000);
   pc.onconnectionstatechange=()=>{if(pc.connectionState==='failed')dc.readyState==='open'?ended():fail()};
   dc.onopen=async()=>{
    clearTimeout(limit);
    // Remember the navi address so the next connection checks it first.
    try{
     const stats=await pc.getStats();
     stats.forEach(s=>{
      const ip=s.type==='candidate-pair'&&s.state==='succeeded'&&stats.get(s.remoteCandidateId)?.address;
      if(ip&&/^(?:\d{1,3}\.){3}\d{1,3}$/.test(ip))localStorage.setItem(rtc.key,ip);
     });
    }catch{}
    resolve(adapter);
   };
   pc.createOffer().then(offer=>pc.setLocalDescription(offer).then(()=>
    pc.setRemoteDescription({type:'answer',sdp:rtcAnswer(offer.sdp,hosts)}))).catch(fail);
  });
 }
 function close(){
  tries++;
  clearTimeout(deadline);clearTimeout(timer);
  port?.close();port=null;frame?.remove();frame=null;
  stream=null;
  for(const done of [...calls.values()])done(null);
 }
 function lost(){
  close();
  if(!active)return;
  connected=false;status='OFFLINE';phase=permission?.state==='denied'?'denied':'offline';update();
  // Chrome may also gate the data channel on this permission: show the hint but keep retrying.
  timer=setTimeout(()=>connect(false),[5000,12000,30000][Math.min(attempt++,2)]);
 }
 async function watchPermission(){
  if(!navigator.permissions?.query)return;
  for(const name of ['local-network','local-network-access']){
   try{permission=await navigator.permissions.query({name})}catch{continue}
   permission.onchange=()=>{if(active&&!connected&&!port&&permission.state!=='denied')connect()};
   break;
  }
 }
 function request(op,value,signal){
  if(!port||signal?.aborted)return Promise.resolve(null);
  return new Promise(resolve=>{
   const id=++next,limit=['sample','circuit','status'].includes(op)?2100:op==='navsearch'?8000:5600;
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
  port.postMessage({id,op:'start',value:'tyres'});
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
  close();
  if(visible){phase='checking';render()}
  deadline=setTimeout(lost,rtcOnly?9000:attempt?14000:16000);
  const turn=tries;
  rtcConnect().then(p=>{
   if(turn!==tries||!active){p.close();return}
   port=p;port.onmessage=receive;port.onclose=()=>{if(port===p)lost()};
   ping();learnWhere();
  },()=>{
   if(turn!==tries||!active)return;
   if(rtcOnly||permission?.state==='denied')lost();else embed();
  });
 }
 function embed(){
  nonce=requestId();
  frame=document.createElement('iframe');
  frame.hidden=true;frame.title='차량 연결';frame.referrerPolicy='no-referrer';
  frame.setAttribute('sandbox','allow-scripts allow-same-origin');
  frame.src=origin+'/app-link#'+nonce;
  clearTimeout(deadline);deadline=setTimeout(lost,attempt?5000:8000);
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
  if(ios&&!window.RTCPeerConnection){
   apple=true;addShortcut();render();Trip.render();return;
  }
  // iOS cannot embed the HTTP frame, so it only uses the data channel.
  rtcOnly=ios;
  if(!window.MessageChannel&&!rtcOnly)return;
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
function gaugeSample(ctl){return CarLink.request('sample','tyres',ctl.signal)}
function vehicleKm(){return CarLink.request('odometer')}
