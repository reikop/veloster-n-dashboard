'use strict';
// The two origins never share a session. Only explicit, validated data copies cross the boundary.
const Records=(()=>{
 const panel=node('dialog','ocrSettings');panel.id='recordPanel';
 panel.setAttribute('aria-labelledby','recordsTitle');document.body.append(panel);
 const vehicleKey='vn.record.vehicle.v1',limit=1048576;
 let busy=false,closeExtra=()=>{};
 const put=(tag,css,txt)=>{const e=node(tag,css,txt);panel.append(e);return e};
 function start(title){
  panel.replaceChildren();const header=put('div','ocrHeader'),h=node('h2','',title),x=node('button','','닫기');
  h.id='recordsTitle';x.onclick=()=>{if(!busy)panel.close()};header.append(h,x);
  panel.scrollTop=0;
 }
 function note(s,c=''){return put('p',c,s)}
 function info(title,s){const box=put('div','recCard');box.append(node('b','',title),node('p','',s))}
 function alertUser(e){
  if(!panel.open)return;
  $('recordError')?.remove();
  const msg=note(e?.message&&e.name==='Error'?e.message:'처리할 수 없어요. 저장 공간과 연결을 확인하세요.','warning');
  msg.id='recordError';msg.setAttribute('role','alert');msg.scrollIntoView({block:'nearest'});
 }
 function actions(...options){
  const row=put('div','recActions');
  for(const [id,label,fn,style] of options){
   const b=node('button',style||'',label);b.id=id;
   b.onclick=async()=>{
    if(busy)return;
    busy=true;b.disabled=true;
    try{await fn()}catch(e){alertUser(e)}
    finally{busy=false;b.disabled=false}
   };
   row.append(b);
  }
 }
 panel.addEventListener('cancel',e=>{if(busy)e.preventDefault()});
 panel.addEventListener('close',()=>{panel.replaceChildren();closeExtra()});
 function selectFile(accept,fn){
  const input=node('input','');input.type='file';input.accept=accept;
  input.onchange=async()=>{
   if(!panel.open||!input.files.length||busy)return;
   busy=true;
   try{await fn(input.files[0])}catch(e){alertUser(e)}finally{busy=false}
  };
  input.click();
 }
 const size=str=>new TextEncoder().encode(str).length;
 function normalize(src,transfer=true){
  const invalid=()=>{throw Error('N Drive 기록 형식과 내용을 확인하세요.')};
  if(src?.format!=='nweb-1'||!Array.isArray(src.entries)||!Array.isArray(src.places)||
    src.places.length>30||(transfer&&src.entries.length>6000)||!Number.isSafeInteger(src.created)||src.created<1||src.created>253402268399999)invalid();
  if(src.car!=null&&(typeof src.car!=='string'||!/^(CAR|UNIT) [a-f0-9]{32}$/.test(src.car)))invalid();
  let reading=null;
  if(src.reading!=null){
   const {km,at}=src.reading;
   if(!Number.isInteger(km)||km<1||km>999999||!Number.isSafeInteger(at)||at<1||at>src.created+60000)invalid();
   reading={km,at};
  }
  const ids=new Set(),entries=src.entries.map(r=>{
   if(!Number.isSafeInteger(r?.id)||r.id<1||ids.has(r.id)||typeof r.memo!=='string'||r.memo.length>40||
     !Number.isInteger(r.won)||typeof r.full!=='boolean'||(r.km!=null&&!Number.isInteger(r.km))||
     (r.kind==='주유'&&!Number.isFinite(r.liters)))invalid();
   ids.add(r.id);
   return {...Expenses.record({date:r.date,kind:r.kind,won:r.won,liters:r.liters,km:r.km,memo:r.memo,full:r.full}),id:r.id};
  });
  Expenses.calculate(entries);
  const places=src.places.map(p=>{
   if(!valid(p))invalid();
   return Quick.favorite(p);
  });
  const data={format:'nweb-1',created:src.created,entries,places,car:src.car||null,reading};
  if(transfer&&size(JSON.stringify(data))>limit)throw Error('기록이 1 MB를 넘었습니다.');
  return data;
 }
 function vehicle(){return JSON.parse(localStorage.getItem(vehicleKey)||'{}')}
 async function snapshot(transfer=true){
  const entries=await Ledger.records();
  return normalize({...vehicle(),format:'nweb-1',created:Date.now(),entries,places:stars},transfer);
 }
 const lastKm=data=>data.entries.reduce((n,e)=>Math.max(n,e.km||0),data.reading?.km||0);
 // Another phone may have obtained a stale OEM reading more recently.
 function mergeReading(base,incoming){
  const a=base.reading,b=incoming.reading;
  if(!b||b.km<lastKm(base)||(a&&a.km===b.km&&a.at>=b.at))return a;
  return b;
 }
 function summary(data){
  const km=lastKm(data);
  return '차계부 '+data.entries.length+'건 · 즐겨찾기 '+data.places.length+'개'+(km?'\n누적 거리 '+km.toLocaleString('ko-KR')+' km':'');
 }
 function compatible(a,b){
  if(a.car&&b.car&&a.car!==b.car)throw Error('다른 차량의 기록이거나 내비 ID가 변경됐어요. 기록을 합치지 않았습니다.');
 }
 async function review(raw,source){
  if(Ledger.editing())throw Error('작성 중인 차계부를 먼저 저장하거나 닫아 주세요.');
  const data=normalize(raw),saved=await Ledger.records();
  const now=normalize({...vehicle(),format:'nweb-1',created:Date.now(),entries:saved,places:stars});
  const profile=localStorage.getItem(vehicleKey),oldStars=localStorage.getItem(key);
  compatible(now,data);
  const merge=new Map(now.entries.map(r=>[r.id,r])),extra=[];
  for(const r of data.entries){
   if(!merge.has(r.id))extra.push(r);
   else if(JSON.stringify(merge.get(r.id))!==JSON.stringify(r))
    throw Error('같은 기록이 서로 다르게 수정됐어요. '+r.date+' 내역을 확인하세요. 기존 기록은 유지됩니다.');
  }
  Expenses.calculate([...extra,...now.entries]);
  const places=Quick.merge(now.places,data.places);
  if(places.length>30)throw Error('즐겨찾기가 30개를 넘어요. 먼저 정리해 주세요.');
  const car=data.car||now.car,reading=mergeReading(now,data);
  start('기록 가져오기');info(source,summary(data));
  note('차계부 '+extra.length+'건과 장소 '+(places.length-now.places.length)+'개를 추가합니다. 기존 기록과 사진은 유지돼요.');
  actions(['dataBack','취소',home],['applyRecords','확인하고 합치기',async()=>{
   if(profile!==localStorage.getItem(vehicleKey)||oldStars!==localStorage.getItem(key))throw Error('기록이 바뀌었어요. 다시 열어 주세요.');
   const rollback=(k,v)=>v==null?localStorage.removeItem(k):localStorage.setItem(k,v);
   try{
    localStorage.setItem(key,JSON.stringify(places));
    localStorage.setItem(vehicleKey,JSON.stringify({car,reading}));
    await Ledger.merge(extra,JSON.stringify(saved));
   }catch{
    rollback(key,oldStars);rollback(vehicleKey,profile);throw Error('저장할 수 없어 가져오기를 중단했어요. 다시 확인하세요.');
   }
   stars=places;if(portable)Cloud.changed();await home('기록을 합쳤어요.');
  },'yes']);
 }
 async function loadFile(file){
  if(file.size>limit)throw Error('1 MB 이하의 기록 파일을 선택하세요.');
  const data=JSON.parse(await file.text());
  await review(data,'기록 파일');
 }
 function download(filename,content,type){
  const href=URL.createObjectURL(new Blob([content],{type}));
  const a=node('a','');a.download=filename;a.href=href;
  document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(href),60000);
 }
 async function exportFile(){
  const data=await snapshot();
  download('N-Web-'+RecordCsv.dateTime(data.created).slice(0,10)+'.json',JSON.stringify(data),'application/json');
 }
 function csvView(data,back,checkAccess){
  checkAccess?.();
  const source=checkAccess?'서버 백업':'이 기기',date=RecordCsv.dateTime(data.created);
  const choices=RecordCsv.choices(data);
  start('내 데이터 목록');
  const caption=put('div','csvSource');
  caption.append(node('b','',source),node('span','',date.slice(0,16)+' 기준 · 한국 시간'));
  const tabs=put('div','csvTabs');tabs.setAttribute('role','group');tabs.setAttribute('aria-label','내려받을 항목');
  const list=put('ul','csvList'),pager=put('div','csvPager');
  const prev=node('button','','‹'),next=node('button','','›'),position=node('span','');
  prev.setAttribute('aria-label','이전 기록');next.setAttribute('aria-label','다음 기록');
  position.setAttribute('aria-live','polite');pager.append(prev,position,next);
  note('CSV에는 선택한 항목의 모든 페이지가 포함돼요. 주소와 메모 등이 암호화되지 않으니 파일을 안전하게 보관하세요.');
  let selected=choices[0],page=0;
  const count=4;
  actions(['csvBack','뒤로',back],['saveCsv','CSV 받기',()=>{
   checkAccess?.();
   if(!selected.rows.length)return;
   download('N-Web-'+source.replace(' ','')+'-'+selected.label+'-'+date.slice(0,10)+'.csv',RecordCsv.encode(selected),'text/csv;charset=utf-8');
  },'yes']);
  function draw(){
   const {rows}=selected,pages=Math.ceil(rows.length/count);
   list.replaceChildren();
   if(!rows.length)list.append(node('li','csvEmpty','아직 저장된 기록이 없어요.'));
   for(const r of rows.slice(page*count,(page+1)*count)){
    const item=node('li',''),title=node('strong',''),detail=node('span','');
    if(r.group==='차계부'){
     title.textContent=r.kind+(r.memo?' · '+r.memo:'');
     detail.textContent=r.date+(r.km!=null?' · '+r.km.toLocaleString('ko-KR')+' km':'');
     item.append(node('b','',r.won.toLocaleString('ko-KR')+'원'));
    }else if(r.group==='즐겨찾기'){
     title.textContent=r.name;detail.textContent=r.addr||r.kind;
    }else{
     title.textContent='누적 주행거리 · '+r.km.toLocaleString('ko-KR')+' km';detail.textContent=r.at;
    }
    item.append(title,detail);list.append(item);
   }
   pager.hidden=pages<=1;prev.disabled=page===0;next.disabled=page+1>=pages;
   position.textContent=(page+1)+' / '+pages;
   $('saveCsv').disabled=!rows.length;
   $('saveCsv').textContent=rows.length?rows.length.toLocaleString('ko-KR')+'건 CSV 받기':'CSV 받기';
   choices.forEach((c,i)=>tabs.children[i].setAttribute('aria-pressed',String(c===selected)));
  }
  for(const c of choices){
   const b=node('button','');b.append(node('span','',c.label),node('b','',c.rows.length.toLocaleString('ko-KR')));
   b.onclick=()=>{selected=c;page=0;draw()};tabs.append(b);
  }
  prev.onclick=()=>{page--;draw()};next.onclick=()=>{page++;draw()};draw();
 }
 async function home(message){
  const data=await snapshot(false);if(!panel.open)return;
  start('내 기록');info('이 기기',summary(data));
  if(message)note(message,'recStatus');
  actions(['localCsv','내 데이터 목록 · CSV 받기',()=>csvView(data,home),'yes']);
  if(portable)await Cloud.menu();
  else if(!preview){
   note('서버 백업은 휴대폰 설치용 N Drive에서 동의 후 사용할 수 있어요.');
   const link=put('a','','설치용 N Drive 열기 ↗');link.href='https://reikop.io/n-web/';link.target='_blank';link.rel='noopener noreferrer';
  }
  put('h3','','기기 간 기록 이동');
  note('사진을 제외한 기록을 JSON 파일로 옮길 수 있어요. 파일에 포함된 주소와 메모 등은 암호화되지 않아요.');
  actions(['downloadRecords','JSON 저장',exportFile],['readRecords','JSON 가져오기',()=>selectFile('.json,application/json',loadFile)]);
 }
 $('myData').onclick=()=>{
  if(panel.open)return;
  panel.showModal();start('내 기록');home().catch(alertUser);
 };
 function recentKm(){
  try{
   const r=vehicle().reading;
   if(r&&Number.isInteger(r.km)&&r.km>0&&r.km<1000000&&Number.isSafeInteger(r.at)&&
      Date.now()>=r.at&&new Date(r.at).toDateString()===new Date().toDateString())return r.km;
  }catch{}
  return null;
 }
 function savedKm(){
  try{
   const km=vehicle().reading?.km;
   if(Number.isInteger(km)&&km>0&&km<1000000)return km;
  }catch{}
  return null;
 }
 function saveLedgerKm(km){
  if(!Number.isInteger(km)||km<1||km>999999||km<savedKm())throw Error('기존 주행거리와 입력값을 확인하세요.');
  const current=vehicle();
  localStorage.setItem(vehicleKey,JSON.stringify({car:current.car||null,reading:{km,at:Date.now()}}));
  if(portable)Cloud.changed();
 }
 function linkVehicle(car,km){
  const current=vehicle();compatible(current,{car});
  const reading=km&&km>=(current.reading?.km||0)?{km,at:Date.now()}:current.reading||null;
  localStorage.setItem(vehicleKey,JSON.stringify({car,reading}));
 }
 return {panel,put,actions,info,note,home,start,selectFile,snapshot,summary,compatible,normalize,review,recentKm,savedKm,saveLedgerKm,csvView,linkVehicle,lastKm,mergeReading,onClose(fn){closeExtra=fn}};
})();
