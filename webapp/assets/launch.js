// The vehicle selects the exact hashes. Verify all bytes before parsing a
// template, even if it came from IndexedDB or the installed HTTPS window.
const parts=__PARTS__,names=Object.keys(parts);
const site='https://reikop.io',channel='nweb-ui-1',source=window.opener;
const note=document.querySelector('p'),retry=document.querySelector('button');
const bar=document.querySelector('i'),meter=document.querySelector('small');
// A user-initiated, top-level visit works even when an HTTPS page cannot
// embed this HTTP origin. Do not load the full UI or create a second ledger.
if(/^#km-[a-f0-9]{24}$/.test(fragment)&&location.origin==='http://veloster.local:8787'){
 const token=session,nonce=fragment.slice(4),channel='n-drive-odometer';
 /* LOCAL_TRANSPORT */
 let reply;
 function receive(e){
  if(!source||e.source!==source||e.origin!==site||e.data?.channel!==channel||e.data.nonce!==nonce)return;
  if(e.data.action==='received'&&reply){window.removeEventListener('message',receive);window.close()}
 }
 window.addEventListener('message',receive);
 async function measure(){
  retry.hidden=true;reply=null;
  note.textContent='누적 주행거리를 확인하고 있어요.';
  try{
   for(let n=0;n<4;n++){
    reply=await local('/odometer');
    if(reply!=='WAIT'&&reply!=='BUSY')break;
    if(n<3)await new Promise(resolve=>setTimeout(resolve,900));
   }
  }catch{reply='OFFLINE'}
  document.querySelector('i').hidden=true;
  if(/^[1-9][0-9]{0,5}$/.test(reply)){
   const km=document.querySelector('strong');km.hidden=false;
   km.textContent=Number(reply).toLocaleString('ko-KR')+' km';
   note.textContent='차량 누적 주행거리입니다. 차계부로 돌아가서 값이 비어 있으면 위 거리를 입력하세요.';
   if(source)source.postMessage({channel,nonce,km:reply},site);
  }else{
   note.textContent=reply==='CAMERA'?'후방 화면을 닫고 다시 조회하세요.':'거리를 읽지 못했어요. 내비 계기판과 블루투스 연결을 확인하세요.';
   retry.textContent='거리 다시 조회';retry.hidden=false;
  }
 }
 retry.onclick=measure;measure();return;
}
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
  // A slow phone database must not trigger another Bluetooth download.
  const timer=setTimeout(resolve,2000);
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
const received=new Map();
function shown(){
 // Bytes after gzip decoding, against the sizes pinned in this page.
 let done=0,total=0;
 for(const name of received.keys()){done+=received.get(name);total+=parts[name].size}
 const pct=total?Math.min(100,Math.floor(done/total*100)):0;
 bar.classList?.add('bar');bar.style?.setProperty('--p',pct+'%');
 if(meter)meter.textContent=pct+'% · '+Math.round(done/1024)+' / '+Math.round(total/1024)+' KB';
}
async function download(name){
 const ctl=new AbortController(),timer=setTimeout(()=>ctl.abort(),45000);
 received.set(name,0);shown();
 try{
  const r=await fetch('/'+name,{mode:'same-origin',credentials:'omit',cache:'no-store',redirect:'error',signal:ctl.signal});
  if(!r.ok)throw Error();
  if(!r.body?.getReader){
   if(!accept(name,await r.arrayBuffer(),true))throw Error();
   received.set(name,parts[name].size);shown();return;
  }
  const out=new Uint8Array(parts[name].size),reader=r.body.getReader();
  let got=0;
  for(;;){
   const {value,done}=await reader.read();
   if(done)break;
   if(got+value.length>out.length){reader.cancel().catch(()=>{});throw Error()}
   out.set(value,got);got+=value.length;received.set(name,got);shown();
  }
  if(got!==out.length||!accept(name,out.buffer,true))throw Error();
 }finally{clearTimeout(timer)}
}
async function start(){
 await storage(false);
 await phone();
 if(missing().length){
  note.textContent='처음 한 번만 차량에서 화면 파일을 받아요. 다음부터는 저장된 화면으로 바로 열려요.';
  await Promise.all(missing().map(download));
  note.textContent='화면을 여는 중이에요.';
 }
 if(changed.size)await storage(true);
 const decode=name=>new TextDecoder('utf-8',{fatal:true}).decode(values.get(name));
 let page=decode('car-view.bin');
 for(const [key,value] of Object.entries(JSON.parse(decode('car-art.bin')))){
  page=page.replaceAll('__'+key+'__',value);
 }
 // Never write the populated page back to storage or share it with the opener.
 page=page.replace('__PAN_'+'SESSION__',session).replace('__LOCAL_'+'URL__',shortcut);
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
