'use strict';
// Only offer the same two public files that the service worker checks on
// installation. The vehicle never sends its session, address or readings here.
const VehicleUI=(()=>{
 const channel='nweb-ui-1',origin='http://veloster.local:8787',parts=__PARTS__;
 const link=/^#connect-(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(location.hash);
 let address=origin;
 if(link){
  const ip=link.slice(1).map(Number),[a,b]=ip;
  if(ip.every(v=>v<=255)&&(a===10||a===172&&b>=16&&b<=31||a===192&&b===168)){
   address='http://'+ip.join('.')+':8787';
  }
 }
 function offer(child,peer=origin){
  if(!child)return;
  const timer=setTimeout(stop,20000);
  function stop(){clearTimeout(timer);window.removeEventListener('message',listen)}
  async function listen(e){
   const msg=e.data;
   if(e.source!==child||e.origin!==peer||msg?.channel!==channel||msg.action!=='request'||
      !Array.isArray(msg.want)||msg.want.length>2)return;
   stop();
   const data={};
   await Promise.all(Object.entries(parts).map(async([name,meta])=>{
    if(!msg.want.some(item=>item?.name===name&&item.hash===meta.hash))return;
    try{
     const response=await fetch('./'+name,{mode:'same-origin',credentials:'omit',redirect:'error'});
     if(!response.ok)return;
     const bytes=await response.arrayBuffer();
     if(bytes.byteLength===meta.size)data[name]=bytes;
    }catch{}
   }));
   if(!child.closed)child.postMessage({channel,action:'parts',data},peer,Object.values(data));
  }
  window.addEventListener('message',listen);
 }
 function open(event){
  // Keep the real anchor as a fallback if the browser rejects window.open.
  if(event.defaultPrevented||event.metaKey||event.ctrlKey||event.shiftKey||event.altKey)return;
  const child=window.open(address+'/#drive','_blank');
  if(child){event.preventDefault();offer(child,address)}
 }
 return {offer,address,open};
})();
