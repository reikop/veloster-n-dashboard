'use strict';
// Storage is deliberately independent of ledger entries and their photos.
// HTTP veloster.local lacks SubtleCrypto. Check even cached bytes before
// creating a blob worker. Never load a user-selected HTML file as a page.
const ReceiptTools=(()=>{
 const pack=__RECEIPT_PACK__,basic=__RECEIPT_BASIC__;
 const embedded=document.getElementById('n-receipt-data');
 const supported=()=>typeof DecompressionStream==='function'&&typeof WebAssembly==='object'&&
  WebAssembly.validate(Uint8Array.of(0,97,115,109,1,0,0,0,1,5,1,96,0,1,123,3,2,1,0,10,10,1,8,0,65,0,253,15,253,98,11));
 function verify(bytes,meta){
  if(bytes?.byteLength!==meta.size)throw Error('인식 도구의 크기가 맞지 않아요.');
  const digest=ReceiptHash.sha256(new Uint8Array(bytes));
  const hex=Array.from(digest,b=>b.toString(16).padStart(2,'0')).join('');
  if(hex!==meta.hash)throw Error('인식 도구가 손상됐거나 버전이 달라요. 다시 저장해 주세요.');
  return bytes;
 }
 function decode(text){
  if(text.length!==4*Math.ceil(pack.size/3))throw Error('이 버전의 한국어 인식 파일을 선택하세요.');
  const data=new Uint8Array(pack.size);
  for(let i=0;i<text.length;i+=65536){
   const piece=atob(text.slice(i,i+65536));
   for(let j=0;j<piece.length;j++)data[i/4*3+j]=piece.charCodeAt(j);
  }
  return verify(data.buffer,pack);
 }
 function store(mode,operation){
  return new Promise((resolve,reject)=>{
   const req=indexedDB.open('vn.receipt.tools',1);
   req.onupgradeneeded=()=>req.result.createObjectStore('reader');
   req.onerror=()=>reject(req.error);
   req.onsuccess=()=>{
    const db=req.result,tx=db.transaction('reader',mode);
    tx.onabort=()=>reject(tx.error||Error());
    try{
     const result=operation(tx.objectStore('reader'));
     tx.oncomplete=()=>resolve(result.result);
    }catch(e){tx.abort();reject(e)}
    finally{db.close()}
   };
  });
 }
 const saved=()=>store('readonly',s=>s.get('status'));
 const clear=()=>store('readwrite',s=>s.clear());
 async function save(kind,data){
  const meta=kind==='paddle'?pack:basic;
  const compressed=kind==='basic'&&typeof CompressionStream==='function'&&typeof DecompressionStream==='function';
  if(compressed){
   const stream=new Blob([data]).stream().pipeThrough(new CompressionStream('gzip'));
   data=await new Response(stream).arrayBuffer();
  }
  // Atomic replacement. Never accumulate old versions or both engines.
  await store('readwrite',s=>{
   s.put(data,'bytes');
   return s.put({kind,compressed,size:data.byteLength,hash:meta.hash},'status');
  });
 }
 async function install(file){
  if(!supported())throw Error('이 브라우저에서는 기본 인식을 사용하세요.');
  if(!file.size||file.size>30000000)throw Error('한국어 인식 파일을 선택하세요.');
  const text=await file.text(),marker='<script type="application/octet-stream" id="n-receipt-data">';
  const start=text.indexOf(marker),end=text.indexOf('</'+'script>',start);
  if(start<0||end<0)throw Error('vn-receipt-ko.html 파일을 선택하세요.');
  await save('paddle',decode(text.slice(start+marker.length,end)));
 }
 async function basicBytes(signal,mustSave=false){
  if(portable){
   const response=await fetch('./reader.bin',{signal,credentials:'omit',redirect:'error'});
   if(!response.ok)throw Error('기본 인식 파일을 다시 저장하세요.');
   return verify(await new Response(response.body.pipeThrough(new DecompressionStream('gzip'))).arrayBuffer(),basic);
  }
  if(preview)return new TextEncoder().encode($('receiptWorker').textContent).buffer;
  let data;
  try{
   const response=await fetch('/receipt-v1.js',{signal,credentials:'omit'});
   if(!response.ok)throw Error();
   data=verify(await response.arrayBuffer(),basic);
  }catch{throw Error('내비에 연결해 기본 인식을 받거나 한국어 파일을 설치하세요.')}
  try{await save('basic',data)}catch(e){if(mustSave)throw e}
  return data;
 }
 async function engine(signal){
  if(embedded)return unpack(decode(embedded.textContent));
  const meta=await saved().catch(()=>null);
  if(meta){
   const spec=meta.kind==='paddle'?pack:basic;
   if(meta.hash===spec.hash){
    let bytes=await store('readonly',s=>s.get('bytes'));
    if(meta.kind==='paddle')return unpack(verify(bytes,pack));
    if(meta.compressed){
     const input=new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip')).getReader();
     const data=new Uint8Array(basic.size);
     let offset=0;
     try{
      for(;;){
       const {value,done}=await input.read();
       if(done)break;
       data.set(value,offset);offset+=value.length;
      }
      bytes=data.buffer;
     }finally{input.cancel().catch(()=>{})}
    }
    return {script:new Blob([verify(bytes,basic)])};
   }
   if(meta.kind==='paddle')throw Error('인식 도구에서 최신 한국어 파일을 설치해 주세요.');
  }
  return {script:new Blob([verify(await basicBytes(signal),basic)])};
 }
 async function unpack(bytes){
  if(!supported())throw Error('한국어 인식을 지원하지 않아요. 기본 인식을 선택하세요.');
  const stream=new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'));
  const raw=await new Response(stream).blob();
  let offset=0;
  const [script,...files]=pack.lengths.map(n=>raw.slice(offset,offset+=n));
  if(raw.size!==offset)throw Error('인식 파일을 다시 받아 주세요.');
  const [wasm,det,rec]=await Promise.all(files.map(f=>f.arrayBuffer()));
  return {script,parts:{wasm,det,rec}};
 }
 function settings(accept){
  const dialog=node('dialog','ocrSettings'),header=node('div','ocrHeader');
  const title=node('h2','','영수증 인식'),status=node('p','ocrStatus'),note=node('p','ocrNote');
  const tools=node('div','ocrOptions'),controller=new AbortController();
  status.setAttribute('role','status');dialog.setAttribute('aria-label',title.textContent);
  const close=node('button','','닫기');
  function dismiss(){controller.abort();dialog.close();dialog.remove()}
  close.onclick=dismiss;dialog.oncancel=dismiss;
  header.append(title,close);
  note.textContent='사진은 이 기기에서만 읽어요. 저장한 도구는 같은 주소와 브라우저에서 사용할 수 있어요.';
  const explain=node('p','ocrNote','내비 연결이 끊겨도 열린 탭에서 읽을 수 있어요. 탭을 닫았다면 파일 실행을 지원하는 브라우저에서 한국어 인식 파일을 여세요.');
  if(portable)explain.textContent='오프라인 준비가 끝나면 차에 연결하지 않아도 영수증을 읽을 수 있어요.';
  dialog.append(header,note,status,tools,explain);document.body.append(dialog);dialog.showModal();
  function button(id,label,fn){
   const b=node('button','',label);b.id=id;b.onclick=fn;tools.append(b);return b;
  }
  function chooser(id,label,acceptType,fn){
   const input=node('input','');input.type='file';input.accept=acceptType;input.hidden=true;input.id=id+'File';
   input.onchange=()=>{const file=input.files[0];input.value='';if(file)run(()=>fn(file))};
   tools.append(input);button(id,label,()=>input.click());
  }
  async function run(work){
   status.textContent='인식 도구를 확인하고 있어요…';
   for(const b of tools.querySelectorAll('button'))b.disabled=true;
   try{await work();if(dialog.open)await refresh()}
   catch(e){
    status.textContent=e.name==='QuotaExceededError'?'저장 공간이 부족해요. 공간을 확보한 후 다시 시도하세요.':
     e instanceof DOMException?'파일 또는 저장 공간을 확인하세요.':e.message||'저장하지 못했어요.';
    for(const b of tools.querySelectorAll('button'))b.disabled=false;
   }
  }
  async function refresh(){
   const meta=await saved();
   tools.replaceChildren();
   const paddle=meta?.kind==='paddle',active=meta&&meta.hash===(paddle?pack:basic).hash;
   status.textContent=active?(paddle?'한국어 정밀 인식':'기본 인식')+' · '+(meta.size/1e6).toFixed(1)+' MB 저장됨':
    meta?'새 버전의 인식 도구가 필요해요.':preview||portable?'기본 인식 내장':'기본 인식은 첫 판독 때 내비에서 2.7 MB를 받아요.';
   if(!portable&&!preview&&(!active||paddle))button('saveBasic',paddle?'기본 인식으로 교체':'기본 인식 미리 저장',()=>run(()=>basicBytes(controller.signal,true)));
   if(supported()){
    chooser('loadReader',paddle?'한국어 파일 다시 설치':'한국어 정밀 인식 설치 · '+(pack.size/1e6).toFixed(1)+' MB','.html,text/html',install);
    tools.append(node('p','ocrNote','릴리스에서 받은 vn-receipt-ko.html을 선택하세요. 설치하면 기존 인식 도구를 교체해요.'));
   }else tools.append(node('p','ocrNote','이 브라우저는 기본 인식만 지원해요.'));
   if(meta)button('clearReader',portable?'기본 인식으로 돌아가기':'인식 도구만 삭제',()=>run(clear));
   chooser('loadReading','오프라인 판독 결과 불러오기','.json,application/json',async file=>{
    const invalid=Error('판독기에서 저장한 결과 파일을 선택하세요.');
    if(!file.size||file.size>1024)throw invalid;
    let data;
    try{data=JSON.parse(await file.text())}catch{throw invalid}
    const values=ReceiptReader.importResult(data);
    if(!values)throw invalid;
    if(dialog.open){dismiss();accept(values)}
   });
  }
  run(async()=>{});
 }
 return {engine,settings};
})();
