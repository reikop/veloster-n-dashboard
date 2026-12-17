'use strict';
// The search centre belongs to this lookup only. It must not follow a place into
// a bookmark, a vehicle message or a CSV export.
const PlaceOrder=(()=>{
 const centres=new WeakMap();
 const coarse=n=>Math.round(n*1000)/1000;
 const key=s=>s.normalize('NFC').replace(/\s+/g,'').toLowerCase();
 function validCentre(p){
  return !!p&&inKorea(p.lat,p.lon)&&Object.keys(p).length===2&&coarse(p.lat)===p.lat&&coarse(p.lon)===p.lon;
 }
 function locate(signal){
  return new Promise((resolve,reject)=>{
   if(signal.aborted||!window.isSecureContext||!navigator.geolocation)return reject(Error('location'));
   const fail=()=>finish(null);
   const timer=setTimeout(fail,8000);
   function finish(p){
    clearTimeout(timer);signal.removeEventListener('abort',fail);
    if(!p||signal.aborted)reject(Error('location'));else resolve(p);
   }
   signal.addEventListener('abort',fail,{once:true});
   try{
    navigator.geolocation.getCurrentPosition(({coords:c})=>{
     finish(inKorea(c.latitude,c.longitude)?{lat:c.latitude,lon:c.longitude}:null);
    },fail,{enableHighAccuracy:true,timeout:7000,maximumAge:30000});
   }catch{fail()}
  });
 }
 function metres(a,b){
  const rad=Math.PI/180;
  const h=Math.sin((b.lat-a.lat)*rad/2)**2+
   Math.cos(a.lat*rad)*Math.cos(b.lat*rad)*Math.sin((b.lon-a.lon)*rad/2)**2;
  return 12742000*Math.asin(Math.sqrt(h));
 }
 function label(m){
  if(m<10)return '10 m 이내';
  return m<995?Math.round(m/10)*10+' m':(m/1000).toFixed(m<10000?1:0)+' km';
 }
 function rank(items,q,position){
  if(position){
   const near=centre(position);
   for(const p of items){p.distanceM=Math.round(metres(position,p));centres.set(p,near)}
   return items.sort((a,b)=>a.distanceM-b.distanceM);
  }
  // Preserve Kakao's relevance order within each group, including ties.
  const query=key(q),exact=p=>key(p.name)===query||key(p.addr)===query;
  return items.sort((a,b)=>Number(exact(b))-Number(exact(a)));
 }
 function centre(p){return {lat:coarse(p.lat),lon:coarse(p.lon)}}
 return {rank,label,locate,centre,validCentre,originOf:p=>centres.get(p)};
})();
