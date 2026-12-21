// Only the vehicle serves this frame. The session value and socket stay here.
(()=>{
 'use strict';
 const site='https://reikop.io',channel='nweb-standalone-1',nonce=location.hash.slice(1);
 if(top===window||parent!==top||location.origin!=='http://veloster.local:8787'||!/^[a-f0-9]{24}$/.test(nonce))return;
 const token='__PAN_SESSION__';
 /* LOCAL_TRANSPORT */
 let port,socket;
 const pending=new Map();
 function emit(msg){port?.postMessage(msg)}
 function disconnect(){
  if(socket){const old=socket;socket=null;old.close()}
 }
 function stream(id,tyres){
  disconnect();
  try{
   const ws=socket=liveSocket(tyres);
   ws.onmessage=e=>{if(socket===ws&&typeof e.data==='string')emit({id,sample:e.data})};
   ws.onclose=()=>{if(socket===ws){socket=null;emit({id,ended:true})}};
  }catch{emit({id,ended:true})}
 }
 async function command({data}){
  const {id,op,value}=data||{};
  if(!Number.isSafeInteger(id)||id<=0||document.hidden)return;
  if(op==='cancel'){pending.get(id)?.abort();return}
  if(op==='stop'){disconnect();return}
  if(op==='start'){stream(id,value==='tyres');return}
  if(pending.size>=8||pending.has(id))return;
  let path,body;
  switch(op){
   case 'status':path='/status';break;
   case 'sample':path='/sample';break;
   case 'circuit':path='/circuit';break;
   case 'odometer':path='/odometer';break;
   case 'mode':path='/settings';body='vehicle';break;
   case 'driverank':
    if(typeof value!=='string'||!/^(driveinfo [a-z]{4,12}_(ab|ba)|draginfo|lapinfo [a-z][a-z0-9_]{1,19}|(drive|drag|lap)off|(drive|drag|lap)join [가-힣ㄱ-ㅎㅏ-ㅣA-Za-z0-9_ -]{2,16})$/.test(value))return;
    path='/settings';body=value;break;
   case 'laps':path='/settings';body='laps';break;
   case 'trace':
    if(typeof value!=='string'||!/^trace [0-9]{10,16}-[a-z_]{2,20}-L[0-9]{1,4}$/.test(value))return;
    path='/settings';body=value;break;
   case 'mileage':
    if(typeof value!=='string'||!/^mileage [a-f0-9]{32} [a-f0-9]{64}$/.test(value))return;
    path='/settings';body=value;break;
   case 'nset':
    if(typeof value!=='string'||!/^nset [0-8] [0-3] [01]$/.test(value))return;
    path='/settings';body=value;break;
   case 'navsearch':
    // 내비 검색: one keyword; the car checks it again and answers with the navigation's list.
    if(typeof value!=='string'||!value||value.length>60||value!==value.trim()||/[\u0000-\u001f\u007f]/.test(value))return;
    path='/navsearch';body=value;break;
   case 'destination':
    if(typeof value!=='string'||value.length>1200||!/^[a-f0-9]{24}\n(route|search)\n/.test(value))return;
    // The local destination handler validates the fields and deduplicates requests.
    path='/destination';body=value;break;
   default:return;
  }
  const ctl=new AbortController();
  pending.set(id,ctl);
  try{emit({id,result:await local(path,body,ctl,value==='tyres')})}
  catch{emit({id,result:op==='destination'?'UNKNOWN':'OFFLINE'})}
  finally{pending.delete(id)}
 }
 function accept(e){
  if(e.origin!==site||e.source!==parent||e.data?.channel!==channel||e.data.nonce!==nonce||e.ports.length!==1)return;
  window.removeEventListener('message',accept);
  port=e.ports[0];port.onmessage=command;
 }
 window.addEventListener('message',accept);
 window.addEventListener('pagehide',()=>{
  disconnect();port?.close();port=null;
  for(const ctl of pending.values())ctl.abort();
 });
 parent.postMessage({channel,nonce},site);
})();
