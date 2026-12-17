'use strict';
const Nearby=(()=>{
 const site='https://reikop.io',channel='nweb-near-1';
 let distance=false,consented=false;
 function set(on){
  distance=on;
  $('byMatch').setAttribute('aria-pressed',String(!on));
  $('byDistance').setAttribute('aria-pressed',String(on));
 }
 function switchTo(on){
  if(sending||ime||distance===on)return;
  Quick.close();cancelSearch();set(on);
  if(text(field.value,160))search();
  else{results=[];hint('');draw();field.focus()}
 }
 $('byMatch').onclick=()=>switchTo(false);
 $('byDistance').onclick=()=>{
  if(distance)return;
  if(!window.isSecureContext||consented){switchTo(true);return}
  Quick.askNear('',()=>{consented=true;switchTo(true)},()=>{});
 };
 async function lookup(q,ctl,coarse=false){
  if(!window.isSecureContext&&!portable)return viaPhone(q,ctl.signal);
  const position=await PlaceOrder.locate(ctl.signal);
  if(ctl.signal.aborted)throw Error('cancel');
  hint('가까운 장소를 찾고 있어요…');
  return requestPlaces(q,ctl,coarse?PlaceOrder.centre(position):position);
 }

 // HTTP on the Bluetooth link cannot request browser geolocation. A user-initiated
 // HTTPS window does one search. No query, position or vehicle token in the URL.
 function viaPhone(q,signal){
  return new Promise((resolve,reject)=>{
   const id=requestId(),child=window.open(site+'/n-web/#near-'+id,'_blank');
   if(!child)return reject(Error('popup'));
   const end=Date.now()+60000;
   let sent=false;
   function finish(error,items){
    clearInterval(timer);window.removeEventListener('message',receive);
    signal.removeEventListener('abort',cancel);
    if(!child.closed)child.close();
    if(error)reject(Error(error));else resolve(items);
   }
   function cancel(){finish('cancel')}
   function receive(e){
    const msg=e.data;
    if(e.origin!==site||e.source!==child||msg?.channel!==channel||msg.id!==id)return;
    if(msg.action==='ready'&&!sent){
     sent=true;child.postMessage({channel,id,action:'search',q},site);return;
    }
    if(!sent)return;
    if(msg.action==='error'){finish(String(msg.error));return}
    if(msg.action!=='results'||!Array.isArray(msg.items))return;
    const items=locations(msg,q);
    if(items.length!==msg.items.length)return;
    for(const [i,p] of items.entries()){
     const d=msg.items[i].distanceM;
     if(!Number.isSafeInteger(d)||d<0||d>1200000)return;
     p.distanceM=d;
    }
    finish('',items);
   }
   const timer=setInterval(()=>{
    if(child.closed||Date.now()>end){finish(sent?'cancel':'popup');return}
    if(!sent)child.postMessage({channel,id,action:'hello'},site);
   },300);
   signal.addEventListener('abort',cancel,{once:true});
   window.addEventListener('message',receive);
  });
 }
 function carOrigin(origin){
  if(origin==='http://veloster.local:8787')return true;
  const match=/^http:\/\/(\d+)\.(\d+)\.\d+\.\d+:8787$/.exec(origin);
  if(!match)return false;
  const a=Number(match[1]),b=Number(match[2]);
  return a===10||a===172&&b>=16&&b<=31||a===192&&b===168;
 }
 if(portable&&location.origin===site&&window.opener&&/^#near-[a-f0-9]{24}$/.test(location.hash)){
  const id=location.hash.slice(6),source=window.opener,ctl=new AbortController();
  history.replaceState(null,'',location.pathname);
  let origin='',finished=false;
  const send=data=>source.postMessage({channel,id,...data},origin);
  function finish(data){
   if(finished)return;
   finished=true;ctl.abort();clearTimeout(deadline);
   window.removeEventListener('message',listen);
   if(origin&&!source.closed)send(data);
   window.opener=null;
  }
  function listen(e){
   const msg=e.data;
   if(e.source!==source||!carOrigin(e.origin)||msg?.channel!==channel||msg.id!==id)return;
   if(msg.action==='hello'&&!origin){origin=e.origin;send({action:'ready'});return}
   if(e.origin!==origin||msg.action!=='search'||typeof msg.q!=='string'||
      text(msg.q,100)!==msg.q||parsed(msg.q)?.type!=='search')return;
   window.removeEventListener('message',listen);
   const q=msg.q;
   show('recent');field.value=q;$('clear').hidden=false;
   Quick.askNear(q,async()=>{
    if(finished||source.closed)return;
    try{
     hint('현재 위치 확인 중…');
     // Several precise distances can disclose the starting point by trilateration.
     const items=await lookup(q,ctl,true);
     finish({action:'results',items});
    }catch(e){finish({action:'error',error:e.message})}
   },()=>finish({action:'error',error:'cancel'}));
  }
  const deadline=setTimeout(()=>{finish({action:'error',error:'cancel'});window.close()},61000);
  window.addEventListener('message',listen);
  window.addEventListener('pagehide',()=>finish({action:'error',error:'cancel'}),{once:true});
 }
 return {lookup,active:()=>distance,set};
})();
