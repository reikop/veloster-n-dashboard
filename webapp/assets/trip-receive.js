'use strict';
// This script is included only on the tethered head unit, never in the installable page.
const tripVisit=!preview&&location.origin==='http://veloster.local:8787'&&/^#trip-[0-9a-f]{24}$/.test(location.hash);
if(tripVisit)window.addEventListener('load',()=>{
 const site='https://reikop.io',source=window.opener,channel='nweb-trip-1',nonce=location.hash.slice(6);
 history.replaceState(null,'',location.pathname);
 const dialog=$('tripStatus'),title=$('tripStatusTitle'),note=$('tripMessage'),cancel=$('tripClose');
 const until=Date.now()+42000;
 let phase='waiting',timer,deadline;
 const post=data=>{if(source&&!source.closed)source.postMessage({channel,token:nonce,...data},site)};
 function finish(heading,description){
  if(phase==='done')return;
  phase='done';clearTimeout(timer);clearTimeout(deadline);
  window.removeEventListener('message',listen);
  title.textContent=heading;note.textContent=description;
  cancel.textContent='확인';cancel.disabled=false;cancel.onclick=()=>dialog.close();
  window.opener=null;
 }
 function halt(heading,description){
  if(phase==='sending'||phase==='done')return;
  post({action:'stop'});finish(heading,description);
 }
 cancel.onclick=()=>{halt('전송 취소','휴대폰에서 예약을 확인하세요.');dialog.close()};
 dialog.oncancel=e=>{e.preventDefault();if(!cancel.disabled)cancel.click()};
 dialog.showModal();
 if(!source){finish('예약을 가져오지 못했어요','예약한 N Drive에서 차량 화면을 열어 주세요. 창 연결이 차단되면 복사를 이용하세요.');return}
 async function waitReady(){
  if(phase!=='waiting')return;
  if(document.hidden){timer=setTimeout(waitReady,700);return}
  let state;
  try{state=await local('/status')}catch{state='OFFLINE'}
  if(phase!=='waiting')return;
  if(state==='READY'&&!document.hidden){
   phase='checking';title.textContent='예약 확인 중';note.textContent='휴대폰에서 목적지를 확인하고 있어요.';
   post({action:'ready'});return;
  }
  if(state==='CAMERA'||state==='MOVING'||state==='EXPIRED'){halt('전송을 보류했어요',messages[state]);return}
  note.textContent=messages[state]||'차량 연결을 확인하고 있어요.';
  timer=setTimeout(waitReady,1200);
 }
 async function listen(e){
  const msg=e.data;
  if(e.origin!==site||e.source!==source||msg?.channel!==channel||msg.token!==nonce)return;
  if(phase==='waiting'&&msg.action==='cancel'){finish('예약이 변경됐어요','전송하지 않았어요. 휴대폰에서 예약을 확인하세요.');return}
  if(phase!=='checking')return;
  if(msg.action==='changed'){finish('장소를 다시 확인해 주세요','처음 고른 장소와 검색 결과가 달라서 전송하지 않았어요.');return}
  if(msg.action==='failed'){finish('목적지를 확인하지 못했어요','휴대폰 인터넷 연결과 예약을 확인한 뒤 다시 열어 주세요.');return}
  if(msg.action==='cancel'){finish('예약이 변경됐어요','전송하지 않았어요. 휴대폰에서 예약을 확인하세요.');return}
  if(msg.action!=='deliver'||!/^[a-f0-9]{24}$/.test(msg.id)||!valid(msg.target)||!Number.isSafeInteger(msg.until))return;
  phase='sending';clearTimeout(deadline);cancel.disabled=true;
  const p=msg.target;
  let result='CANCEL';
  if(!document.hidden&&!source.closed&&Date.now()<Math.min(until,msg.until)&&!sending){
   title.textContent='내비로 전송 중';note.textContent=p.name;
   try{
    // Recheck vehicle signal freshness and rear camera at dispatch.
    result=await local('/destination',destinationBody(msg.id,p));
   }catch{result='UNKNOWN'}
  }
  post({action:'result',id:msg.id,result});
  if(result==='SENT'||result==='DUPLICATE'){
   finish('내비에 요청을 보냈어요',p.name+' · '+(p.type==='route'?'차량 화면에서 경로를 확인하세요.':'차량 화면에서 검색 결과를 선택하세요.'));
  }else finish('전송 결과를 확인해 주세요',messages[result]||'휴대폰의 예약과 차량 내비를 확인하세요.');
 }
 window.addEventListener('message',listen);
 window.addEventListener('pagehide',()=>halt('전송 중단','차량 화면을 다시 열어 주세요.'),{once:true});
 deadline=setTimeout(()=>halt('연결 시간이 지났어요','예약한 N Drive와 차량 연결을 확인해 주세요.'),42000);
 note.textContent='차량과 내비 연결을 확인하고 있어요.';
 waitReady();
},{once:true});
