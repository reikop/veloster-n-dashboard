'use strict';
const Ledger=(()=>{
 const book=$('book'),money=n=>n.toLocaleString('ko-KR')+'원';
 const dateString=d=>[d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-');
 let db,loading=false,rows=[],month=dateString(new Date()).slice(0,7),page=0,view='home',draft,photos={},busy=false;
 let kmSource='',kmAttempted=false,kmRevision=0;
 const validKm=value=>/^[1-9][0-9]{0,5}$/.test(value);
 const linked=()=>!preview&&(!portable||CarLink.connected());
 const canAsk=()=>linked()||portable&&location.origin==='https://reikop.io';
 const kmLabel=value=>Number(value).toLocaleString('ko-KR')+' km';
 const kmNote=value=>({
  MOVING:'내비 앱이 조회를 보류했어요.',CAMERA:'후방 화면을 닫은 후 다시 조회하세요.',
  WAIT:'내비의 계기판 앱을 최신 버전으로 업데이트하세요.',NO_VALUE:'내비에서 유효한 누적 거리를 받지 못했어요.',
  UNAVAILABLE:'이 내비에서 누적 거리를 읽을 수 없어요.',POPUP:'차량 창을 열 수 없어요. 팝업 설정을 확인하세요.',
  EXPIRED:'차량과 다시 연결해 주세요.'
 }[value]||'누적 거리를 조회하지 못했어요.');
 let refreshKm,kmRequest;
 // Automatic reads use the active car session only. A separate vehicle
 // visit must be initiated synchronously by a tap, never by a timer.
 function distance(manual){
  if(kmRequest)return kmRequest;
  if(!linked()&&(!manual||!canAsk()))return Promise.resolve('OFFLINE');
  const direct=!linked();
  kmRequest=(async()=>{
   if(direct)return CarLink.readOnce();
   for(let i=0;i<4;i++){
    const value=await vehicleKm();
    if(i===3||!['BUSY','WAIT'].includes(value))return value;
    await new Promise(resolve=>setTimeout(resolve,900));
    if(book.hidden||document.hidden||!linked())return 'OFFLINE';
   }
  })().catch(()=>'OFFLINE').finally(()=>{kmRequest=null});
  return kmRequest;
 }
 function connectionChanged(){
  if(book.hidden||document.hidden)return;
  refreshKm?.();
 }
 const urls=[];
 const release=()=>{while(urls.length)URL.revokeObjectURL(urls.pop())};
 const transaction=(stores,access,fn)=>new Promise((resolve,reject)=>{
  const tx=db.transaction(stores,access);
  let answer;
  tx.oncomplete=()=>resolve(answer?.result);
  tx.onabort=()=>reject(tx.error||Error());
  try{answer=fn(tx)}catch(e){tx.abort();reject(e)}
 });
 const read=(name,key)=>transaction([name],'readonly',tx=>key==null?tx.objectStore(name).getAll():tx.objectStore(name).get(key));
 // WebKit transient stores can leave File/Blob transactions pending.
 // Materialize the bytes before beginning the atomic IDB write.
 async function pack(){
  const images={};
  for(const [key,file] of Object.entries(photos)){
   images[key]={type:file.type,bytes:await file.arrayBuffer()};
  }
  return images;
 }
 function unpack(images){
  const files={};
  for(const [key,image] of Object.entries(images||{})){
   files[key]=new Blob([image.bytes],{type:image.type});
  }
  return files;
 }
 const update=(item,remove,packed)=>transaction(['entries','photos'],'readwrite',tx=>{
  const entries=tx.objectStore('entries'),images=tx.objectStore('photos');
  if(remove)entries.delete(item.id);
  else if(draft.id)entries.put(item);
  else entries.add(item);
  if(remove||!Object.keys(photos).length)images.delete(item.id);
  else images.put(packed,item.id);
 });
 let opening;
 async function connect(){
  if(db)return;
  if(!opening)opening=new Promise((resolve,reject)=>{
    const req=indexedDB.open('vn.ledger.v1',1);
    req.onupgradeneeded=()=>{req.result.createObjectStore('entries',{keyPath:'id'});req.result.createObjectStore('photos')};
    req.onerror=()=>reject(req.error);
    req.onsuccess=()=>resolve(req.result);
  });
  try{db=await opening;db.onversionchange=()=>{db.close();db=null}}finally{opening=null}
 }
 async function records(){await connect();return read('entries')}
 async function merge(additions,expected){
  await connect();
  await transaction(['entries'],'readwrite',tx=>{
   const store=tx.objectStore('entries'),request=store.getAll();
   request.onsuccess=()=>{
    if(JSON.stringify(request.result)!==expected){tx.abort();return}
    for(const item of additions)store.add(item);
   };
  });
 }
 const startKey='vn.ledger.start.v1';
 let shown=false,started=false;
 try{started=!!localStorage.getItem(startKey)}catch{}
 function rememberStart(value){
  started=true;
  try{localStorage.setItem(startKey,value)}catch{}
 }
 async function open(){
  if(db&&shown&&view!=='home'&&view!=='welcome'){
   if(view==='photos'&&!reading&&book.querySelector('.aiInfo[data-status=loading]'))attachments();
   return;
  }
  if(loading)return;
  loading=true;
  if(view!=='welcome')book.replaceChildren(node('p','bookNote','차계부를 열고 있어요…'));
  try{
   await connect();shown=true;
   rows=Expenses.calculate(await read('entries'));
   if(rows.length&&!started)rememberStart('existing');
   if(!started&&!rows.length){
    const input=$('initialKm');
    if(view!=='welcome'||!input||book.dataset.day!==dateString(new Date())||!input.dataset.edited)welcome();
   }else home();
  }catch{
   db?.close();db=null;
   book.replaceChildren(node('p','bookNote','브라우저 저장소를 열 수 없어요. 일반 탭에서 사이트 데이터 저장을 허용해 주세요.'));
  }finally{loading=false}
 }
 function btn(id,label,action,style='sub'){
  const b=node('button',style,label);if(id)b.id=id;
  b.onclick=()=>{if(!busy)action()};
  return b;
 }
 function bar(...children){const box=node('div','bookActions');box.append(...children);return box}
 let reading=null,scanning=null;
 function pause(){
  if(scanning){scanning.abort();scanning=null}
  if(reading){reading.abort();reading=null}
 }
 function screen(name){
  pause();
  refreshKm=null;
  release();view=name;book.dataset.view=name;book.replaceChildren();
 }
 function title(name,back,tag){
  const line=node('div','bookHeading'),b=btn('bookBack','',back);
  b.innerHTML=icon('prev');b.setAttribute('aria-label','뒤로');
  line.append(b,node('h2','',name),node('span','bookTag',tag));book.append(line);
 }
 function message(s=''){
  let p=$('bookStatus');
  if(!p){p=node('p','bookNote');p.id='bookStatus';p.setAttribute('role','status');book.append(p)}
  p.textContent=s;
 }
 function fail(e){message(e.message);$('bookStatus').classList.add('warn')}
 function welcome(){
  screen('welcome');const day=dateString(new Date());book.dataset.day=day;
  const head=node('div','bookHeading');
  head.append(node('h2','','차계부 시작하기'),btn('skipLedger','건너뛰기',()=>{rememberStart('skip');home()}));
  const card=node('div','startDistance'),label=node('label','','현재 누적 주행거리');
  const source=btn('initialRead','직접 입력',()=>refreshKm(true),'distanceSource'),row=node('div','distanceRow'),input=node('input','');
  source.disabled=!canAsk();source.setAttribute('aria-label','차량에서 누적 거리 조회');
  label.htmlFor=input.id='initialKm';
  input.type='text';input.inputMode='numeric';input.enterKeyHint='done';input.autocomplete='off';
  input.placeholder='거리 입력';input.setAttribute('aria-describedby','distanceHelp');
  const hint=node('p','');hint.id='distanceHelp';hint.setAttribute('role','status');
  row.append(input,node('b','','km'));
  const caption=node('div','distanceLabel');caption.append(label,source);
  card.append(caption,row,hint);
  const guide=node('div','startGuide');
  guide.append(node('h3','','첫 기록에 필요한 정보'));
  function tip(title,details,svg){
   const block=node('div','startTip'),symbol=node('div',''),text=node('div','');
   symbol.innerHTML=icon(svg);text.append(node('b','',title),node('p','',details));block.append(symbol,text);
   guide.append(block);
  }
  tip('주유','주유 날짜와 누적 거리, 결제 금액·주유량·단가 중 두 가지를 입력하세요.','book');
  tip('정비 · 기타','날짜와 항목, 결제 금액만 있으면 돼요. 주행거리와 메모는 선택입니다.','gear');
  guide.append(node('p','startNote','가득 주유한 두 시점 사이의 거리와 주유량으로 연비를 계산해요.'));
  const foot=node('div','startFoot');
  const start=btn('startLedger','시작 거리 저장',async()=>{
   if(busy||!validate())return;
   if(day!==dateString(new Date())){welcome();return}
   busy=true;
   try{
    // A restore or a second tab can finish setup while this view is open.
    const latest=await records();
    if(view!=='welcome'||book.hidden)return;
    if(latest.length){rows=Expenses.calculate(latest);rememberStart('existing');home();return}
    if(!validate())return;
    Records.saveLedgerKm(number());
    rememberStart('saved');home();
   }catch(e){hint.textContent=e.name==='Error'?e.message:'거리를 저장하지 못했어요. 기기 저장 공간을 확인하세요.';hint.classList.add('warn')}
   finally{busy=false}
  },'primary');
  foot.append(node('p','','저장한 거리는 오늘 첫 기록에 미리 채워요. 영수증은 나중에 추가해도 돼요.'),bar(start));
  book.append(head,card,guide,foot);
  const kmText=n=>n.toLocaleString('ko-KR');
  const previous=Records.savedKm();
  const prior=Records.recentKm();
  let help=previous?'이전에 확인한 거리 '+kmText(previous)+' km · 지금 계기판과 비교해 주세요.':'계기판의 총 주행거리를 입력하세요. 트립 거리는 제외해요.';
  function number(){
   const s=input.value.trim();
   return /^(?:[1-9]\d{0,5}|[1-9]\d{0,2},\d{3})$/.test(s)?Number(s.replace(',','')):null;
  }
  function validate(){
   const value=number();
   const error=input.value.trim()&&!value?'1~999,999 km 사이의 정수로 입력하세요.':
    value&&previous&&value<previous?'이전 누적 거리 '+kmText(previous)+' km 이상으로 입력하세요.':'';
   start.disabled=!value||!!error;
   hint.textContent=error||help;hint.classList.toggle('warn',!!error);
   input.setAttribute('aria-invalid',String(!!error));return !start.disabled;
  }
  function suggest(n,origin){
   input.value=kmText(n);source.textContent=origin;
   help='현재 계기판과 같은지 확인하세요. 숫자를 눌러 수정할 수 있어요.';validate();
  }
  let revision=0,offer=null;
  input.oninput=()=>{
   revision++;offer=null;
   if(input.value.trim())input.dataset.edited='yes';else delete input.dataset.edited;
   source.textContent=canAsk()?'차량에서 조회':'직접 입력';
   help='계기판에 표시된 총 주행거리를 확인하세요.';validate();
  };
  input.onfocus=()=>{if(number()){input.value=String(number());input.select()}};
  input.onblur=()=>{if(number())input.value=kmText(number());validate()};
  input.onkeydown=e=>{if(e.key==='Enter')input.blur()};
  if(prior)suggest(prior,'오늘 확인');else validate();
  refreshKm=async(manual=false)=>{
   if((!manual&&input.dataset.edited)||book.hidden||source.disabled)return;
   if(manual&&offer){
    delete input.dataset.edited;suggest(offer,'차량 조회 ↻');offer=null;return;
   }
   if(!linked()&&!manual){
    source.textContent='차량에서 조회';return;
   }
   const before=revision;
   source.disabled=true;source.textContent='조회 중';
   help='내비에서 현재 누적 거리를 확인하고 있어요.';validate();
   const value=await distance(manual);
   source.disabled=false;
   if(before!==revision||input!==$('initialKm')||view!=='welcome'||day!==dateString(new Date()))return;
   if(validKm(value)&&Number(value)>=previous){
    if(input.dataset.edited&&number()!==Number(value)){
     offer=Number(value);source.textContent=kmText(offer)+' 적용';
     help='차량 조회값은 '+kmLabel(offer)+'입니다. 바꾸려면 적용을 누르세요.';validate();
    }else{
     delete input.dataset.edited;suggest(Number(value),'차량 조회 ↻');
    }
   }else{
    source.textContent='다시 조회';
    help=validKm(value)?'이전 거리보다 작아요. 계기판을 확인하세요.':kmNote(value)+(prior&&!input.dataset.edited?' 오늘 저장한 거리입니다.':' 직접 입력할 수 있어요.');
    validate();
   }
  };
  refreshKm();
 }
 function entry(label,value){
  const line=node('div','bookValue');
  line.append(node('span','',label),node('strong','',value));return line;
 }
 function changeMonth(n){
  const [y,m]=month.split('-').map(Number);
  month=dateString(new Date(y,m-1+n,1)).slice(0,7);page=0;home();
 }
 function home(){
  screen('home');draft=null;photos={};
  const data=Expenses.month(rows,month);
  const [y,m]=month.split('-'),top=node('div','switcher');
  const prev=btn('prevMonth','',()=>changeMonth(-1)),next=btn('nextMonth','',()=>changeMonth(1));
  prev.setAttribute('aria-label','이전 달');prev.innerHTML=icon('prev');
  next.setAttribute('aria-label','다음 달');next.innerHTML=icon('next');
  top.append(prev,node('h2','',y+'년 '+Number(m)+'월'),next);
  const summary=node('div','summary');
  const total=node('div','bookTotal');
  total.append(node('span','','이달의 지출'),node('strong','',money(data.total)));
  const split=node('div','split');
  if(data.total)for(const n of [data.fuel,data.maintenance,data.other]){
   const part=node('div','');part.style.width=n/data.total*100+'%';split.append(part);
  }
  const line=node('div','monthTop'),meter=btn('monthKm','',()=>refreshKm(true),'monthKm');
  const label=node('span',''),amount=node('strong','');
  const saved=rows.reduce((km,item)=>Math.max(km,item.km||0),Records.savedKm()||0);
  meter.append(label,amount);meter.setAttribute('aria-live','polite');
  line.append(total,meter);
  function display(caption,text){
   label.textContent=caption;amount.textContent=text;
   meter.setAttribute('aria-label',caption+' '+text+(canAsk()?' · 차량에서 다시 조회':''));
  }
  refreshKm=async(manual=false)=>{
   meter.disabled=!canAsk();
   display(saved?'최근 저장 거리':'누적 주행거리',saved?kmLabel(saved):canAsk()?'차량에서 조회':'— km');
   if((!manual&&!linked())||book.hidden)return;
   meter.disabled=true;
   display('누적 주행거리','조회 중…');
   const value=await distance(manual);
   if(meter!==$('monthKm')||book.hidden)return;
   meter.disabled=false;
   if(validKm(value))display('차량 누적 거리',kmLabel(value));
   else if(saved)display('최근 저장 거리',kmLabel(saved));
   else display('누적 주행거리',value==='CAMERA'?'후방 화면 사용 중':'다시 조회');
   if(manual&&!validKm(value))message(kmNote(value));
   else $('bookStatus')?.remove();
  };
  summary.append(line,split,entry('주유비  ·  '+data.liters.toLocaleString('ko-KR')+' L',money(data.fuel)),
                 entry('정비비',money(data.maintenance)),entry('기타 지출',money(data.other)));
  const actions=bar(btn('addFuel','＋ 주유 기록',()=>begin('주유'),'primary'),btn('addCost','＋ 정비 · 기타',()=>begin('정비')));
  const left=node('div','monthInfo');left.append(top,summary,actions);
  const records=node('div','records'),head=node('div','bookHeading');
  head.append(node('h2','','지출 내역'),node('span','bookTag',data.list.length+'건'));
  const items=node('div','entries'),pager=node('div','pages');
  records.append(head,items,pager);book.append(left,records);
  refreshKm();
  if(!data.list.length){
   const none=node('div','bookEmpty');none.innerHTML=icon('book');
   none.append(node('b','','이번 달 기록이 없어요'),node('span','','영수증을 찍거나 금액을 직접 입력하세요.'));
   items.append(none);return;
  }
  const size=Math.max(1,Math.floor(items.clientHeight/57)),pages=Math.ceil(data.list.length/size);
  page=Math.min(page,pages-1);
  if(pages>1){
   const prev=btn('prevEntries','이전',()=>{page--;home()}),next=btn('nextEntries','다음',()=>{page++;home()});
   prev.disabled=page===0;next.disabled=page===pages-1;
   pager.append(prev,node('span','',(page+1)+' / '+pages),next);pager.classList.add('multi');
  }
  for(const item of data.list.slice(page*size,page*size+size)){
   const b=btn('','',()=>inspect(item),'bookRow');
   const copy=node('span','copy'),details=[];
   if(item.kind==='주유'){
    details.push(item.liters+' L');
    if(item.stats.distance!=null)details.push(item.stats.distance+' km');
    if(item.stats.economy)details.push(item.stats.economy.toFixed(1)+' km/L');
   }else details.push(item.memo||'상세 보기');
   copy.append(node('strong','',item.kind+(item.kind==='주유'&&item.memo?' · '+item.memo:'')),node('span','',details.join('  ·  ')));
   const cost=node('b','',money(item.won));
   b.append(node('span','bookDay',Number(item.date.slice(-2))+'일'),copy,cost);items.append(b);
  }
 }
 function begin(kind){
  kmSource='';kmAttempted=false;
  draft={kind,date:dateString(new Date()),full:false};
  let first;
  try{if(!rows.length&&localStorage.getItem(startKey)==='saved')first=Records.recentKm()}catch{}
  if(first){draft.km=String(first);kmSource='today';kmAttempted=true}
  photos={};attachments();
 }
 async function inspect(item){
  if(busy)return;
  busy=true;
  try{
   kmSource='';kmAttempted=false;
   photos=unpack(await read('photos',item.id));draft={...item};review(true);
  }catch{message('첨부 사진을 불러오지 못했어요. 다시 열어 주세요.')}
  finally{busy=false}
 }
 async function scanPhoto(file,cameraInput,manual=false){
  if(scanning)return;
  const task=new AbortController();scanning=task;
  try{
   const result=await ReceiptScanner.open(file,task.signal,manual);
   if(task.signal.aborted||!result)return;
   if(result.fallback){cameraInput.click();return}
   photos.receipt=result.file;
   attachments(result);
  }catch{
   if(task.signal.aborted)return;
   if(file&&!photos.receipt){photos.receipt=file;attachments()}
   fail(Error('사진을 열지 못했어요. 다른 사진을 선택하거나 직접 입력하세요.'));
  }finally{
   if(scanning===task)scanning=null;
  }
 }
 function photoSlot(key,label){
  const slot=node('div','photoSlot'),pick=node('div','pickPhoto'),image=photos[key];
  const heading=node('div','photoTitle');heading.append(node('strong','',label));slot.append(heading);
  if(image){
   const img=node('img','');img.alt=label;img.src=URL.createObjectURL(image);urls.push(img.src);
   img.onerror=()=>pick.replaceChildren(node('span','','첨부됨 · 미리보기 불가'));
   const large=btn('','',()=>{
    const overlay=btn('closePhoto','',()=>overlay.remove(),'photoOverlay');
    overlay.setAttribute('aria-label','사진 닫기');
    overlay.append(img.cloneNode(),node('span','','사진 닫기'));
    book.append(overlay);overlay.focus();
   },'openPhoto');
   large.setAttribute('aria-label',label+' 크게 보기');
   large.append(img);pick.append(large);
   if(key==='receipt'&&draft.kind==='주유'){
    heading.append(btn('editCrop','영역 수정',()=>scanPhoto(image,null,true)));
   }
   heading.append(btn('remove'+key,'삭제',()=>{delete photos[key];attachments()}));
  }else pick.innerHTML=icon('camera');
  slot.append(pick);
  if(key==='odometer')return slot; // Preserve photos from 0.11 without asking for another.
  const controls=bar();
  const fuel=draft.kind==='주유';
  for(const camera of [true,false]){
   const input=node('input','');
   input.type='file';input.accept='image/*';input.hidden=true;input.id=(camera?'camera':'album')+key;
   if(camera)input.setAttribute('capture','environment');
   input.onchange=()=>{
    const file=input.files[0];if(!file)return;
    if(!/^image\/(jpe?g|png|webp|heic|heif|avif)$/i.test(file.type)||!file.size||file.size>20*1024*1024){
     input.value='';fail(Error('20 MB 이하의 사진을 선택하세요.'));return;
    }
    input.value='';
    if(fuel)scanPhoto(file);
    else{photos[key]=file;attachments()}
   };
   controls.append(input,btn('',camera?'촬영':'앨범',()=>{
    if(fuel&&camera&&ReceiptScanner.live())scanPhoto(null,input);
    else input.click();
   }));
  }
  slot.append(controls);return slot;
 }
 function attachments(documentScan=null,imported=null){
  screen('photos');
  const fuel=draft.kind==='주유';
  title(fuel?'주유 기록':'정비 · 기타',draft.id?()=>inspect(rows.find(r=>r.id===draft.id)):home,'01 / 03');
  if(fuel){
   const setup=btn('receiptSettings','인식 설정',()=>ReceiptTools.settings(values=>{
    if(view==='photos')attachments(null,values);
   }));
   book.querySelector('.bookTag').replaceWith(setup);
   setup.disabled=!!documentScan;
  }
  const slots=node('div','photoGrid');
  slots.append(photoSlot('receipt','영수증'));
  if(photos.odometer)slots.append(photoSlot('odometer','기존 계기판 사진'));
  book.append(slots);
  const info=node('div','aiInfo');info.setAttribute('role','status');
  const manual=btn('manual','직접 입력',form,'primary'),controls=bar(manual);
  book.append(info);message();book.append(controls);
  if(!fuel){
   info.append(node('b','','영수증 보관'),node('p','','사진은 이 브라우저에만 저장돼요. 금액과 내역은 직접 입력하세요.'));
   return;
  }
  const heading=node('b','','영수증 스캔'),hint=node('p','','촬영하거나 사진을 고르면 주유 내역을 자동으로 읽어요.');
  info.append(heading,hint);
  if(!photos.receipt&&!imported)return;
  const scan=btn('recognize','다시 읽기',()=>scanPhoto(photos.receipt),'primary');
  manual.className='sub';controls.append(scan);
  function apply(values){
   if(imported)delete photos.receipt;
   if(values.date&&values.date!==draft.date&&kmSource){kmSource='';draft.km=''}
   // Accepting a new receipt replaces the entire fuel group, including blanks.
   draft.price=draft.won=draft.liters='';
   Object.assign(draft,values);
   form();message('인식한 숫자와 날짜를 영수증과 비교해 주세요.');
  }
  async function recognize(){
   if(reading)return;
   const task=new AbortController();reading=task;
   info.dataset.status='loading';
   scan.disabled=true;scan.textContent='인식 중…';
   heading.textContent='영수증을 읽고 있어요';
   hint.textContent='사진은 전송하지 않아요. 이 기기에서만 처리해요.';
   try{
    const result=imported||await ReceiptReader.read(documentScan,task.signal,phase=>{
     if(reading!==task)return;
     if(phase==='loading'){heading.textContent='영수증 인식 준비 중';return}
     if(phase==='paddle'){heading.textContent='영수증을 읽고 있어요';return}
     if(phase==='detail'){heading.textContent='글자를 확대해 다시 확인하고 있어요';return}
     if(phase==='retry'){heading.textContent='숫자를 다시 확인하고 있어요';return}
     heading.textContent='휴대폰에서 숫자를 읽고 있어요';
     hint.textContent='결제 금액과 주유량, 단가를 대조하고 있어요.';
    });
    if(reading!==task)return;
    const values=Expenses.proposal(result,true);
    if(!values.won&&!values.liters&&!values.price)throw Error();
    info.dataset.status='ready';
    heading.textContent=(values.date?values.date+' · ':'')+(!values.won||!values.liters?'빈칸을 확인해 주세요':'인식 결과 확인');
    if(imported&&photos.receipt)heading.textContent='적용하면 기존 사진은 제외돼요';
    const list=node('div','receiptValues');
    for(const [name,value] of [['결제 금액',values.won&&money(values.won)],['주유량',values.liters&&values.liters+' L'],['리터당',values.price&&money(values.price)]]){
     const item=node('span','',name);item.append(node('strong','',value||'—'));list.append(item);
    }
    hint.replaceWith(list);
    scan.textContent=draft.won||draft.liters||draft.price?'인식값으로 교체':'인식값 사용';scan.onclick=()=>apply(values);
   }catch(e){
    if(reading!==task)return;
    info.dataset.status='retry';heading.textContent='주유 내역을 읽지 못했어요';
    hint.textContent=/(인식 도구|인식 파일|한국어|인터넷|영수증 인식을 지원)/.test(e.message)?e.message:'영역 수정으로 테두리를 맞추거나 직접 입력해 주세요.';
    scan.textContent='다시 읽기';
   }finally{
    if(reading===task){reading=null;$('receiptSettings').disabled=false}
    scan.disabled=false;
   }
  }
  if(documentScan||imported)recognize();
 }
 function fieldBox(key,title,placeholder,type='numeric'){
  const wrap=node('label','entryField'),input=node('input','');
  input.type=type==='date'?'date':'text';input.id='expense-'+key;
  input.value=draft[key]??'';input.placeholder=placeholder;
  input.enterKeyHint='done';input.autocomplete='off';
  if(type!=='date'){input.inputMode=type;input.maxLength=type==='text'?40:13}
  input.oninput=()=>{
   if(key==='date'||key==='km'){
    kmRevision++;
    if(key==='date'&&draft.date!==input.value&&kmSource)draft.km=$('expense-km').value='';
    if(key==='km'||draft.date!==input.value)kmSource='';
    updateKmLabel();
   }
   draft[key]=input.value;quote();
  };
  input.onkeydown=e=>{if(e.key==='Enter'&&!e.isComposing)input.blur()};
  wrap.append(node('span','',title),input);return wrap;
 }
 function quote(){
  const status=$('bookStatus');status.classList.remove('warn');
  let note=draft.kind==='주유'?'금액, 주유량, 단가 중 두 가지를 입력하세요.':'누적 거리와 메모는 선택 사항입니다.';
  if(draft.kind==='주유')try{
   const item=Expenses.record({...draft,km:draft.km||0});
   note=money(item.won)+'  ·  '+item.liters+' L  ·  리터당 '+money(Math.round(item.won/item.liters));
  }catch{}
  message(note);
 }
 function updateKmLabel(){
  $('expense-km').previousElementSibling.textContent=kmSource==='today'?'누적 거리 · 오늘 (km)':kmSource?'누적 거리 · 차량 (km)':'누적 거리 (km)';
 }
 async function lookupKm(manual=false){
  const today=dateString(new Date());
  if(draft.date!==today){fail(Error('오늘 기록에만 차량 값을 사용할 수 있어요.'));return}
  const button=$('fetchKm'),revision=++kmRevision;
  kmAttempted=true;button.disabled=true;button.textContent='조회 중…';
  const value=await distance(manual);
  if(button!==$('fetchKm'))return;
  button.disabled=false;button.textContent='거리 재조회';
  if(revision!==kmRevision||book.hidden||(!manual&&document.hidden)||view!=='form'||draft.date!==today||dateString(new Date())!==today)return;
  if(!validKm(value)){
   fail(Error(kmNote(value)+' 직접 입력할 수 있습니다.'));return;
  }
  const apply=()=>{
   if(draft.date===dateString(new Date())){draft.km=value;kmSource='vehicle'}
  };
  // A retry must not silently replace manual input or an existing reading.
  if(draft.km==null||draft.km===''){
   apply();$('expense-km').value=draft.km;updateKmLabel();quote();return;
  }
  screen('reading');title('차량 조회 결과',form,'시험 기능');
  const card=node('div','summary review'),total=node('div','bookTotal');
  total.append(node('span','','내비에서 읽은 누적 거리'),node('strong','',Number(value).toLocaleString('ko-KR')+' km'));
  card.append(total,entry('현재 입력값',String(draft.km)+' km'));book.append(card);
  message('계기판의 누적 거리와 일치할 때만 사용하세요.');
  book.append(bar(btn('rejectKm','돌아가기',form),btn('acceptKm','이 값으로 교체',()=>{apply();form()},'primary')));
 }
 function form(){
  screen('form');const fuel=draft.kind==='주유';
  title('내역 입력',attachments,'02 / 03');
  if(canAsk())book.firstElementChild.lastElementChild.before(btn('fetchKm','차량에서 조회',()=>lookupKm(true)));
  const prior=portable&&!draft.id&&Records.recentKm();
  if(prior)book.firstElementChild.lastElementChild.before(btn('usePriorKm','오늘 '+prior.toLocaleString('ko-KR')+' km',()=>{
   if(draft.date!==dateString(new Date())||prior!==Records.recentKm()){
    fail(Error('오늘 확인한 거리만 오늘 기록에 쓸 수 있어요.'));return;
   }
   if(draft.km){fail(Error('입력된 거리를 먼저 지워 주세요.'));return}
   draft.km=String(prior);kmSource='today';$('expense-km').value=draft.km;updateKmLabel();quote();
  }));
  const fields=node('div','expenseFields');
  if(!fuel){
   const choices=node('div','costKinds');
   for(const name of Expenses.kinds.slice(1)){
    const b=btn('',name,()=>{
     draft.kind=name;for(const el of choices.children)el.setAttribute('aria-pressed',String(el===b));
    });
    b.setAttribute('aria-pressed',String(name===draft.kind));choices.append(b);
   }
   fields.append(choices);
  }
  fields.append(fieldBox('date','기록 날짜','','date'),fieldBox('km','누적 거리 (km)',fuel?'예) 35640':'선택'),
    fieldBox('won','결제 금액 (원)','0'));
  if(fuel){
   fields.append(fieldBox('liters','주유량 (L)','0.00','decimal'),fieldBox('price','리터당 가격 (원)','자동 계산'));
   const full=btn('fullTank','',()=>{draft.full=!draft.full;mark()});
   function mark(){full.setAttribute('aria-pressed',String(draft.full));full.textContent=(draft.full?'✓  ':'○  ')+'가득 주유'}
   mark();fields.append(full);
  }
  const memo=fieldBox('memo','메모',fuel?'주유소명 등':'정비 내역, 상호명 등','text');
  memo.classList.add('memo');fields.append(memo);
  book.append(fields);updateKmLabel();message();quote();
  refreshKm=()=>{
   const button=$('fetchKm');
   if(linked()&&button&&!button.disabled&&!draft.id&&!draft.km&&draft.date===dateString(new Date()))lookupKm();
  };
  if(!kmAttempted)refreshKm();
  book.append(bar(btn('doneEntry','입력 완료',()=>document.activeElement.blur()),btn('review','계산 확인',()=>review(false),'primary')));
 }
 function candidate(){
  const item={...Expenses.record(draft),id:draft.id||Date.now()};
  const updated=Expenses.calculate([...rows.filter(r=>r.id!==draft.id),item]);
  return {updated,item:updated.find(r=>r.id===item.id)};
 }
 function review(saved){
  let item;
  try{item=saved?draft:candidate().item}catch(e){fail(e);return}
  screen(saved?'details':'review');title(saved?'기록 상세':'저장 전 확인',saved?home:form,saved?item.kind:'03 / 03');
  const card=node('div','summary review'),total=node('div','bookTotal');
  total.append(node('span','',item.date+' · '+item.kind),node('strong','',money(item.won)));card.append(total);
  if(item.memo)card.append(node('div','reviewMemo',item.memo));
  const details=node('div','reviewValues'),s=item.stats;
  if(item.km!=null)details.append(entry('누적 거리',item.km.toLocaleString('ko-KR')+' km'));
  if(item.kind==='주유'){
   details.append(entry(item.full?'가득 주유':'부분 주유',item.liters+' L'),entry('리터당 가격',money(s.price)),
    entry('직전 주유 후',s.distance==null?'첫 기록':s.distance+' km'));
   if(s.economy){
    details.append(entry('구간 연비',s.economy.toFixed(2)+' km/L'),entry('km당 비용',money(Math.round(s.perKm))));
   }
  }
  card.append(details);book.append(card);
  const notes=[];
  if(!saved&&kmSource)notes.push('기록 시점의 누적 거리와 같은지 확인하세요.');
  if(item.kind==='주유'&&(!kmSource||saved||s.economy))notes.push(s.economy?'가득 주유 사이 '+s.interval+' km · 총 '+s.volume+' L 기준':'가득 주유한 기록이 두 번 쌓이면 해당 구간의 연비를 표시해요.');
  if(Object.keys(photos).length)notes.push('사진 '+Object.keys(photos).length+'장 첨부');
  message(notes.join('  ·  '));
  if(saved)book.append(bar(btn('deleteEntry','삭제',confirmDelete,'danger'),btn('editEntry','사진 보기 · 수정',attachments,'primary')));
  else book.append(bar(btn('correct','수정',form),btn('saveEntry',kmSource?'거리 확인 · 저장':'저장',()=>save(false),'primary')));
 }
 function confirmDelete(){
  screen('delete');title('기록 삭제',()=>review(true),'');
  message(draft.date+' · '+draft.kind+' '+money(draft.won)+' 기록과 첨부 사진을 삭제할까요? 이후 거리는 다시 계산됩니다.');
  book.append(bar(btn('cancelDelete','취소',()=>review(true)),btn('confirmDelete','삭제',()=>save(true),'danger')));
 }
 async function save(remove){
  if(busy)return;
  busy=true;
  try{
   const {updated,item}=remove?{updated:Expenses.calculate(rows.filter(r=>r.id!==draft.id)),item:draft}:candidate();
   const {stats,...stored}=item;
   await update(stored,remove,remove?null:await pack());
   if(!remove)rememberStart('existing');
   if(portable)Cloud.changed();
   rows=updated;month=item.date.slice(0,7);page=0;home();
  }catch{fail(Error('저장하지 못했어요. 브라우저 저장 공간을 확인한 뒤 다시 시도하세요.'))}
  finally{busy=false}
 }
 let lastSize='';
 new ResizeObserver(()=>{
  const size=book.clientWidth+'x'+book.clientHeight;
  if(!book.hidden&&size!==lastSize&&db&&view==='home'&&!loading)home();
  lastSize=size;
 }).observe(book);
 function keyboard(){
  const el=document.activeElement;
  const on=book.contains(el)&&el.tagName==='INPUT'&&el.type!=='file'&&
   (window.visualViewport?.height<innerHeight*.85||window.visualViewport?.height<500);
  document.body.classList.toggle('bookKeyboard',on);
 }
 book.addEventListener('focusin',keyboard);book.addEventListener('focusout',()=>requestAnimationFrame(keyboard));
 window.visualViewport?.addEventListener('resize',keyboard);
 return {open,connectionChanged,records,merge,editing:()=>shown&&view!=='home'&&view!=='welcome',pause(){if(reading){pause();attachments()}}};
})();
