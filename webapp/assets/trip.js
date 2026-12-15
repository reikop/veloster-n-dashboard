'use strict';
// Only the installable app holds the next destination. Never include it in Records or URLs.
const Trip=(()=>{
 const key='vn.nextDestination.v1',lifetime=24*60*60*1000,origin='http://veloster.local:8787';
 const channel='nweb-trip-1',open=$('openVehicle'),card=$('tripCard');
 let current,notice='',expiry,visit,busy=false;
 const installed=()=>typeof CarLink!=='undefined'&&CarLink.enabled();
 function read(){
  try{
   const row=JSON.parse(localStorage.getItem(key));
   if(!row)return null;
   const age=Date.now()-row.created;
   if(/^[0-9a-f]{24}$/.test(row.id)&&Number.isSafeInteger(row.created)&&age>=0&&age<lifetime&&
      ['pending','review'].includes(row.state)&&(!('near' in row)||row.proof&&PlaceOrder.validCentre(row.near))&&
      (row.proof?typeof row.query==='string'&&text(row.query,100)===row.query&&parsed(row.query)?.type==='search'&&
       /^[a-f0-9]{64}$/.test(row.proof):valid(row.place)&&!row.place.kakaoQuery))return row;
  }catch{}
  return null;
 }
 function pending(){return !!read()}
 function change(fn){
  const apply=()=>{const prev=read(),next=fn(prev);if(next===undefined)return false;
   if(next)localStorage.setItem(key,JSON.stringify(next));else localStorage.removeItem(key);
   return true};
  return navigator.locks?navigator.locks.request(key,apply):Promise.resolve().then(apply);
 }
 // Match the exact result again after a fresh lookup, even if results have been reordered.
 // Do not persist the returned place name, address or coordinates.
 async function fingerprint(id,p){
  const bytes=new TextEncoder().encode(JSON.stringify([id,p.name,p.addr,p.lat,p.lon]));
  return Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes)),v=>v.toString(16).padStart(2,'0')).join('');
 }
 function render(){
  current=read();
  clearTimeout(expiry);
  if(current)expiry=setTimeout(refresh,Math.max(5,lifetime-(Date.now()-current.created)+5));
  else {
   // Remove stale data on expiry, or on the next launch if the app was closed.
   try{if(localStorage.getItem(key)!==null)change(old=>old?undefined:null).catch(()=>{})}catch{}
  }
  card.hidden=!current||mode!=='recent'||!!selection;
  const waiting=current?.state==='pending';
  const app=installed();
  open.firstChild.textContent=app?(waiting?'직접 연결 · 예약 전송 ':'직접 연결 '):waiting?'차량 화면 열기 · 예약 전송 ':'차량 화면 열기 ';
  if(!current)return;
  const until=new Date(current.created+lifetime);
  const fmt=v=>String(v).padStart(2,'0');
  $('tripBadge').textContent=waiting?'전송 예약 · '+(until.getMonth()+1)+'/'+until.getDate()+' '+fmt(until.getHours())+':'+fmt(until.getMinutes())+'까지':'내비 확인 필요';
  $('tripTitle').textContent=current.query||(current.place.type==='search'?current.place.name:
   current.place.name==='입력한 좌표'?current.place.lat+', '+current.place.lon:current.place.name);
  const help=app?(current.auto?'앱을 다시 열고 차량에 연결되면 자동으로 보내요.':'연결 후 예약 전송을 눌러 주세요.'):'차량 화면을 열면 자동으로 보내요.';
  $('tripNote').textContent=notice||(waiting?help:'전송 여부를 확인할 수 없어요. 내비를 먼저 확인하세요.');
  $('tripCancel').textContent=waiting?'예약 취소':'목록에서 삭제';
  if(app)$('tripLaunch').textContent='예약 전송';
  $('tripLaunch').hidden=!waiting||app&&!CarLink.connected();
  $('tripCancel').disabled=$('tripLaunch').disabled=busy;
 }
 function refresh(){
  const before=current;
  if(before&&read()?.id!==before.id)notice='';
  render();draw();
 }
 function detail(p){
  const prev=read();
  $('reserve').hidden=false;$('reserve').lastElementChild.textContent=prev?'예약 교체':'전송 예약';
  $('send').lastElementChild.textContent='복사';
  $('explain').className='';
  $('explain').textContent=(prev?'기존 예약을 교체해요. ':'')+
   (PlaceOrder.originOf(p)?'검색 기준 위치도 휴대폰에 최대 24시간 보관해요. ':'휴대폰에 24시간 보관해요. ')+
   (installed()?'다음에 앱을 열고 차량에 연결되면 ':'차량 화면을 열면 ')+
   (p.kakaoQuery?'같은 장소를 다시 조회해 보내요.':
    p.type==='search'?'순정 내비에 검색어를 보내요.':'이 지점으로 경로 탐색을 요청해요.')+
   (p.type==='route'?' 기존 경로가 바뀔 수 있어요.':'');
 }
 $('reserve').onclick=async()=>{
  const target=selection,prev=read(),id=requestId();
  if(!target||!valid(target)||$('reserve').disabled)return;
  $('reserve').disabled=true;
  try{
   const row={id,created:Date.now(),state:'pending'};
   if(installed())row.auto=true;
   if(target.kakaoQuery){
    row.query=target.kakaoQuery;row.proof=await fingerprint(id,target);
    const near=PlaceOrder.originOf(target);
    if(near)row.near=near;
   }else row.place=Quick.plain(target);
   if(selection!==target)return;
   if(!await change(old=>old?.id===prev?.id&&old?.state===prev?.state?row:undefined)){
    $('explain').textContent='다른 창에서 예약을 변경했어요. 예약을 확인하세요.';return;
   }
   notice='';visit?.stop();field.value='';$('clear').hidden=true;
   cancelSearch();results=[];show('recent');
  }catch{$('explain').textContent='휴대폰에 저장할 수 없어요. 저장 공간과 브라우저 설정을 확인하세요.'}
  finally{$('reserve').disabled=false}
 };
 $('tripCancel').onclick=async()=>{
  const row=current;if(!row)return;
  try{
   const removed=await change(old=>old?.id===row.id&&old.state===row.state?null:undefined);
   if(removed){visit?.stop();notice='';hint(row.state==='pending'?'전송 예약을 취소했어요.':'목록에서 삭제했어요.')}
  }catch{notice='삭제하지 못했어요. 저장 공간을 확인하세요.'}
  refresh();
 };
 async function resolvePlace(row,ctl){
  if(!row.proof)return row.place;
  const matches=await requestPlaces(row.query,ctl,row.near);
  for(const p of matches)if(await fingerprint(row.id,p)===row.proof)return p;
 }
 async function complete(id,result){
  const sent=['SENT','DUPLICATE'].includes(result);
  const retry=['WAIT','CAMERA','MOVING','SLOW','UNAVAILABLE','EXPIRED','CLOSED','CANCEL'].includes(result);
  if(sent||retry)await change(old=>old?.id===id&&old.state==='review'?(sent?null:{...old,state:'pending'}):undefined);
  return {sent,retry};
 }
 function automatic(){
  const row=read();
  return row?.auto===true&&row.state==='pending'?row.id:null;
 }
 async function deliver(id){
  const row=read();
  if(busy||sending||!id||row?.id!==id||row.state!=='pending'||visit)return;
  const ready=()=>!document.hidden&&CarLink.connected()&&status==='READY'&&!sending&&mode==='recent'&&!selection;
  if(!ready()){notice='내비 연결을 확인한 뒤 다시 보내세요.';render();return}
  const ctl=new AbortController();
  busy=true;notice='예약한 목적지를 확인하고 있어요.';render();
  try{
   const target=await resolvePlace(row,ctl);
   if(!target){notice='장소가 달라졌어요. 다시 검색해 주세요.';return}
   // Claim before POST. A lost reply must not cause another route request.
   const claimed=await change(old=>ready()&&old?.id===id&&old.state==='pending'?{...old,state:'review'}:undefined);
   if(!claimed){notice='';return}
   const result=ready()?await CarLink.send(destinationBody(id,target)):'CANCEL';
   const {sent,retry}=await complete(id,result);
   notice=retry?'예약이 남아 있어요. 내비 연결 후 다시 보내세요.':'';
   if(sent&&mode==='recent'&&!selection)hint('내비에 예약한 목적지를 보냈어요.');
  }catch{notice=read()?.state==='review'?'차량 내비에서 전송 결과를 확인하세요.':'예약을 유지했어요. 인터넷 연결 후 다시 시도하세요.'}
  finally{busy=false;refresh()}
 }
 $('tripLaunch').onclick=()=>installed()?deliver(current?.id):open.click();
 function launch(mileage){
  const row=read();
  if(!row||row.state!=='pending'){show('recent');return}
  if(visit&&!visit.child.closed){visit.child.focus();return}
  visit?.stop();
  const token=requestId(),child=window.open(origin+'/#trip-'+token,'_blank');
  if(!child){notice='차량 창을 열 수 없어요. 팝업을 허용해 주세요.';show('recent');return}
  const ctl=new AbortController(),end=Date.now()+48000;
  let phase='waiting';
  function post(message){child.postMessage({channel,token,...message},origin)}
  function stop(message){
   if(phase==='done')return;
   if(phase==='checking'||phase==='waiting'){
    try{if(!child.closed)post({action:'cancel'})}catch{}
   }
   phase='done';clearInterval(watch);ctl.abort();
   window.removeEventListener('message',listen);visit=null;
   if(message&&read()?.id===row.id)notice=message;
   refresh();
  }
  const watch=setInterval(()=>{
   if(child.closed||Date.now()>end)stop(phase==='sent'?'전송 응답이 없어요. 차량 내비를 확인하세요.':'차량 연결과 내장 N Drive 버전을 확인해 주세요.');
  },800);
  async function listen(e){
   const msg=e.data;
   if(e.source!==child||e.origin!==origin||msg?.channel!==channel||msg.token!==token||phase==='done')return;
   try{
    if(msg.action==='stop'&&phase!=='sent'){stop('예약을 유지했어요. 차량 화면을 다시 열어 주세요.');return}
    if(msg.action==='ready'&&phase==='waiting'){
     phase='checking';
     const target=await resolvePlace(row,ctl);
     if(!target){post({action:'changed'});stop('장소가 달라졌어요. 다시 검색해 주세요.');return}
     if(phase!=='checking')return;
     // Persist the uncertain state before handing off. No automatic resend after a lost acknowledgement.
     const claimed=await change(old=>phase==='checking'&&!child.closed&&Date.now()<end&&
      old?.id===row.id&&old.state==='pending'?{...old,state:'review'}:undefined);
     if(!claimed||phase!=='checking'){post({action:'cancel'});stop();return}
     phase='sent';
     post({action:'deliver',id:row.id,target,until:Math.min(end,row.created+lifetime)});
     refresh();return;
    }
    if(msg.action!=='result'||phase!=='sent'||msg.id!==row.id)return;
    phase='result';
    const {sent,retry}=await complete(row.id,msg.result);
    stop(sent?'':retry?'예약을 유지했어요. 차량 화면을 다시 열어 주세요.':'응답을 확인할 수 없어요. 차량 내비를 확인하세요.');
    if(sent&&mode==='recent'&&!selection)hint('내비에 요청을 보냈어요. 차량 화면에서 확인하세요.');
   }catch{
    if(phase==='done')return;
    if(phase!=='sent'&&phase!=='result')post({action:'failed'});
    stop(phase==='checking'?'장소를 확인하지 못했어요. 인터넷 연결 후 다시 열어 주세요.':'차량 내비에서 전송 결과를 확인하세요.');
   }
  }
  notice='차량과 내비 연결을 확인하고 있어요.';
  visit={child,stop};window.addEventListener('message',listen);
  mileage(child);render();
 }
 window.addEventListener('storage',e=>{if(e.key===key||!e.key){notice='';refresh()}});
 window.addEventListener('pageshow',refresh);
 document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh()});
 window.addEventListener('pagehide',()=>visit?.stop());
 return {render,detail,launch,pending,automatic,deliver};
})();
