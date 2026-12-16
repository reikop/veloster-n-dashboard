'use strict';
// Storage is deliberately independent of ledger entries and their photos.
// HTTP veloster.local lacks SubtleCrypto. Check even cached bytes before
// creating a blob worker. Never load a user-selected HTML file as a page.
const ReceiptTools=(()=>{
 const pack=__RECEIPT_PACK__,unsupported='이 브라우저는 영수증 인식을 지원하지 않아요.';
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
 async function save(data){
  // Atomic replacement. Never accumulate old versions.
  await store('readwrite',s=>{
   s.put(data,'bytes');
   return s.put({kind:'paddle',size:data.byteLength,hash:pack.hash},'status');
  });
  try{await navigator.storage?.persist?.()}catch{}
 }
 async function install(file){
  if(!supported())throw Error(unsupported);
  if(!file.size||file.size>30000000)throw Error('한국어 인식 파일을 선택하세요.');
  const text=await file.text(),marker='<script type="application/octet-stream" id="n-receipt-data">';
  const start=text.indexOf(marker),end=text.indexOf('</'+'script>',start);
  if(start<0||end<0)throw Error('vn-receipt-ko.html 파일을 선택하세요.');
  await save(decode(text.slice(start+marker.length,end)));
 }
 // Published reader files on the HTTPS site. Every byte is checked against
 // the hash built into this page before it is stored or executed.
 function remote(name,signal){
  return fetch('https://reikop.io/n-web/ocr.php?f='+name+'&v='+pack.hash.slice(0,16),
   {signal,mode:'cors',credentials:'omit',redirect:'error',referrerPolicy:'no-referrer'}).then(r=>{
   if(!r.ok)throw Error('인식 도구를 받지 못했어요. 인터넷 연결을 확인하세요.');
   return r;
  });
 }
 const current=()=>saved().then(meta=>meta?.hash===pack.hash).catch(()=>false);
 // One shared download per page. Once stored, the reader is never fetched again.
 let pending=null,progress=null,failure=null;
 const watchers=new Set(),notify=()=>watchers.forEach(fn=>fn());
 function fetchPack(){
  if(pending)return pending;
  failure=null;
  pending=(async()=>{
   if(!supported())throw Error(unsupported);
   if(await current())return false;
   const chunk=4194304,count=Math.ceil(pack.size/chunk),data=new Uint8Array(pack.size);
   let offset=0;
   progress={done:0,total:pack.size};banner('progress');notify();
   for(let i=1;i<=count;i++){
    const expected=Math.min(chunk,pack.size-offset),reader=(await remote('paddle-'+i+'.bin')).body.getReader();
    let got=0;
    for(;;){
     const {value,done}=await reader.read();
     if(done)break;
     if(got+value.length>expected){reader.cancel().catch(()=>{});throw Error('인식 파일을 다시 받아 주세요.')}
     data.set(value,offset+got);got+=value.length;
     progress={done:offset+got,total:pack.size};notify();
    }
    if(got!==expected)throw Error('인식 파일을 다시 받아 주세요.');
    offset+=got;
   }
   progress={done:pack.size,total:pack.size,checking:true};notify();
   await save(verify(data.buffer,pack));
   return true;
  })().then(fresh=>{if(fresh)banner('done');return fresh},e=>{failure=e.message||'인식 파일을 받지 못했어요.';banner('failed');throw e})
   .finally(()=>{pending=null;progress=null;notify()});
  return pending;
 }
 const mb=n=>(n/1e6).toFixed(1);
 function progressText(){
  if(!progress)return '';
  if(progress.checking)return '받은 파일을 확인하고 있어요…';
  return Math.floor(progress.done/progress.total*100)+'% · '+mb(progress.done)+' / '+mb(progress.total)+' MB';
 }
 // Floating notice above the tab bar. Closing it never cancels the download.
 let card=null,hideTimer;
 function banner(state){
  if(!automatic)return;
  clearTimeout(hideTimer);
  if(!card){
   card=node('section','ocrFetch');card.setAttribute('role','status');card.setAttribute('aria-live','polite');
   const head=node('div','ocrFetchHead'),title=node('strong',''),close=node('button','ocrFetchClose','닫기');
   close.type='button';close.onclick=()=>{card.hidden=true};
   const bar=node('div','ocrFetchBar');bar.append(node('i',''));
   const retry=node('button','ocrFetchRetry','다시 시도');retry.type='button';
   retry.onclick=()=>fetchPack().catch(()=>{});
   head.append(title,close);card.append(head,node('p','ocrFetchNote'),bar,node('p','ocrFetchMeta'),retry);
   document.body.append(card);
   watchers.add(()=>{if(progress&&card)paint('progress')});
  }
  card.hidden=false;paint(state);
  if(state==='done')hideTimer=setTimeout(()=>{if(card)card.hidden=true},5000);
 }
 function paint(state){
  card.dataset.state=state;
  const [title,note]={
   progress:['영수증 인식 준비 중','처음 한 번만 인터넷에서 받아요. 다음부터는 다시 받지 않아요.'],
   done:['영수증 인식 준비 완료','휴대폰에 저장했어요. 이제 인터넷 없이 영수증을 읽어요.'],
   failed:['영수증 인식 파일을 받지 못했어요',(failure?failure+' ':'')+'인터넷이 연결되면 자동으로 다시 받아요.']
  }[state];
  card.querySelector('strong').textContent=title;
  card.querySelector('.ocrFetchNote').textContent=note;
  const pct=state==='done'?100:progress?Math.floor(progress.done/progress.total*100):0;
  card.querySelector('.ocrFetchBar i').style.width=pct+'%';
  card.querySelector('.ocrFetchBar').hidden=state==='failed';
  card.querySelector('.ocrFetchMeta').textContent=state==='progress'?progressText():state==='done'?mb(pack.size)+' MB 저장됨':'';
  card.querySelector('.ocrFetchRetry').hidden=state!=='failed';
 }
 // Vehicle page: fetch once in the background after the first visit online.
 const automatic=!portable&&!preview&&!embedded;
 function prefetch(){
  if(!automatic||pending||!navigator.onLine||!supported())return;
  fetchPack().catch(()=>{});
 }
 if(automatic){
  window.addEventListener('load',()=>setTimeout(prefetch,4000),{once:true});
  window.addEventListener('online',prefetch);
 }
 // PWA_BEGIN
 const segments=__PRECISION_FILES__;
 async function precision(signal){
  if(!supported()||!window.caches)return null;
  const scope=new URL('./',document.baseURI).href;
  const cache=await caches.open('n-drive-model:'+scope+':'+pack.hash);
  // Read only verified local chunks. Never download the model during a scan.
  const data=signal?new Uint8Array(pack.size):null;
  let offset=0;
  for(const [name,meta] of Object.entries(segments)){
   if(signal?.aborted)throw Error();
   const response=await cache.match(new URL(name,scope).href);
   if(!response?.ok)return null;
   if(data){
    const chunk=await response.arrayBuffer();
    if(chunk.byteLength!==meta.size)throw Error('인식 파일을 다시 저장하세요.');
    data.set(new Uint8Array(chunk),offset);
   }
   offset+=meta.size;
  }
  if(!data)return offset===pack.size;
  return unpack(verify(data.buffer,pack));
 }
 // PWA_END
 async function engine(signal){
  if(embedded)return unpack(decode(embedded.textContent));
  // PWA_BEGIN
  if(portable){
   const ready=await precision(signal||new AbortController().signal);
   if(ready)return ready;
  }
  // PWA_END
  if(!supported())throw Error(unsupported);
  if(!await current()){
   if(!automatic)throw Error('인식 설정에서 한국어 인식 파일을 설치해 주세요.');
   const wait=fetchPack();
   await (signal?Promise.race([wait,new Promise((_,reject)=>signal.addEventListener('abort',()=>reject(Error()),{once:true}))]):wait);
  }
  return unpack(verify(await store('readonly',s=>s.get('bytes')),pack));
 }
 async function unpack(bytes){
  if(!supported())throw Error(unsupported);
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
  function dismiss(){controller.abort();watchers.delete(update);dialog.close();dialog.remove()}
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
   // PWA_BEGIN
   if(portable){
    const available=await precision().catch(()=>false);
    status.textContent=available?'PaddleOCR · 한국어 인식 20.5 MB 저장됨':
     supported()?'한국어 인식 저장 대기 중':unsupported;
    explain.textContent=available?'앱에 함께 저장한 인식기로 인터넷 없이 영수증을 읽어요.':
     '인터넷 연결 후 설정에서 오프라인 설치 상태를 확인하세요.';
    return;
   }
   // PWA_END
   const meta=await saved().catch(()=>null),active=meta?.hash===pack.hash,size=(pack.size/1e6).toFixed(1)+' MB';
   tools.replaceChildren();
   status.textContent=!supported()?unsupported:active?'한국어 인식 · '+size+' 저장됨':
    progress?'인터넷에서 받는 중 · '+progressText():
    meta?'새 버전의 인식 파일이 필요해요.':automatic?'아직 받지 않았어요. 인터넷에 연결되면 '+size+'를 한 번 받아요.':'인식 파일이 필요해요.';
   explain.textContent=active?'이 주소에 저장돼 다시 받지 않아요. 인터넷 없이 영수증을 읽어요.':
    automatic?'한 번 받으면 이 주소와 브라우저에 저장돼요. 인터넷이 없으면 릴리스의 vn-receipt-ko.html을 선택하세요.':
    '릴리스에서 받은 vn-receipt-ko.html을 선택하세요.';
   if(supported()&&!active){
    if(automatic&&!progress)button('fetchReader','지금 받기 · '+size,()=>run(fetchPack));
    chooser('loadReader','파일로 설치','.html,text/html',install);
   }
   if(meta)button('clearReader','인식 파일 삭제',()=>run(clear));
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
  function update(){
   if(!dialog.open)return;
   if(progress)status.textContent='인터넷에서 받는 중 · '+progressText();
   else if(!tools.querySelector('button:disabled'))refresh().catch(()=>{});
  }
  watchers.add(update);
  run(async()=>{});
 }
 return {engine,settings};
})();
