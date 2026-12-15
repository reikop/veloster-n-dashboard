// The vehicle selects the exact hashes. Verify all bytes before parsing a
// template, even if it came from IndexedDB or the installed HTTPS window.
const parts=__PARTS__,names=Object.keys(parts);
const site='https://reikop.io',channel='nweb-ui-1',source=window.opener;
const note=document.querySelector('p'),retry=document.querySelector('button');
const values=new Map(),changed=new Map();
function accept(name,bytes,save){
 const meta=parts[name];
 if(!names.includes(name)||!(bytes instanceof ArrayBuffer)||bytes.byteLength!==meta.size)return false;
 const hash=Array.from(ReceiptHash.sha256(new Uint8Array(bytes)),v=>v.toString(16).padStart(2,'0')).join('');
 if(hash!==meta.hash)return false;
 values.set(name,bytes);
 if(save)changed.set(name,bytes);
 return true;
}
function storage(write){
 return new Promise(resolve=>{
  const timer=setTimeout(resolve,450);
  const done=()=>{clearTimeout(timer);resolve()};
  try{
   const open=indexedDB.open('vn.vehicle.ui',1);
   open.onupgradeneeded=()=>open.result.createObjectStore('files');
   open.onerror=open.onblocked=done;
   open.onsuccess=()=>{
    const db=open.result;
    try{
     const tx=db.transaction('files',write?'readwrite':'readonly'),store=tx.objectStore('files');
     tx.oncomplete=tx.onabort=done;
     if(write)changed.forEach((bytes,name)=>store.put(bytes,name));
     else for(const name of names){
      const req=store.get(name);
      req.onsuccess=()=>{if(!values.has(name))accept(name,req.result,false)};
     }
    }catch{done()}finally{db.close()}
   };
  }catch{done()}
 });
}
const missing=()=>names.filter(name=>!values.has(name));
function phone(){
 return new Promise(resolve=>{
  if(!source||source.closed||!missing().length)return resolve();
  const finish=()=>{clearTimeout(timer);window.removeEventListener('message',listen);resolve()};
  function listen(event){
   const msg=event.data;
   if(event.source!==source||event.origin!==site||msg?.channel!==channel||msg.action!=='parts')return;
   for(const name of missing())accept(name,msg.data?.[name],true);
   finish();
  }
  const timer=setTimeout(finish,1300);
  window.addEventListener('message',listen);
  try{source.postMessage({channel,action:'request',want:missing().map(name=>({name,hash:parts[name].hash}))},site)}
  catch{finish()}
 });
}
async function download(name){
 const ctl=new AbortController(),timer=setTimeout(()=>ctl.abort(),45000);
 try{
  const r=await fetch('/'+name,{mode:'same-origin',credentials:'omit',cache:'no-store',redirect:'error',signal:ctl.signal});
  if(!r.ok||!accept(name,await r.arrayBuffer(),true))throw Error();
 }finally{clearTimeout(timer)}
}
async function start(){
 await storage(false);
 await phone();
 if(missing().length){
  note.textContent='차량에서 필요한 화면 파일을 받고 있어요.';
  await Promise.all(missing().map(download));
 }
 if(changed.size)await storage(true);
 const decode=name=>new TextDecoder('utf-8',{fatal:true}).decode(values.get(name));
 let page=decode('car-view.bin');
 for(const [key,value] of Object.entries(JSON.parse(decode('car-art.bin')))){
  page=page.replaceAll('__'+key+'__',value);
 }
 // Never write the populated page back to storage or share it with the opener.
 page=page.replace('__PAN_'+'SESSION__',session).replace('__LOCAL_'+'URL__',shortcut);
 try{localStorage.setItem(known,'1')}catch{}
 if(!/^#(trip-|vehicle-link$|meter-link$)/.test(fragment))window.opener=null;
 document.open();
 document.write(page);
 document.close();
}
start().catch(()=>{
 note.textContent='화면을 받지 못했어요. 차량 연결을 확인하고 다시 시도해 주세요.';
 document.querySelector('i').hidden=true;
 retry.hidden=false;retry.onclick=()=>location.reload();
});
