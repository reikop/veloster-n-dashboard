const Preferences=(()=>{
 const dock=$('customDock'),options=$('options'),panel=document.createElement('div');
 const levels=['NORMAL','SPORT','SPORT+'],labels=['엔진','배기음','서스펜션','스티어링','e-LSD','ESC','레브 매칭','변속기','크리프'];
 const choicesByPart=[levels,levels,levels,levels,levels.slice(0,2),['NORMAL','SPORT','OFF'],[...levels,'OFF'],levels,['OFF','ON']];
 const valid=s=>/^[012]{5}[01][012][0123][012][01]$/.test(s);
 const key='n-custom-v2',demoDates=[1,2,3,5].map(n=>String(Date.now()-86400000*n));
 let slots=['000000000','111110110','222210220'],chosen=0,reported='---------',saved='',dates=[],page=0,pending=false,busy=false;
 try{
  const data=localStorage.getItem(key);
  if(data&&data.length===28){
   const list=data.slice(1).match(/.{9}/g);
   if(list.every(s=>valid(data[0]+s))){chosen=+data[0];slots=list}
  }
 }catch{}
 function store(){
  try{localStorage.setItem(key,chosen+slots.join(''))}catch{}
 }
 function button(parent,text,click){
  const b=document.createElement('button');b.textContent=text;b.onclick=click;parent.append(b);return b;
 }
 async function action(cmd){
  if(portable)return cmd==='vehicle'&&CarLink.connected()?CarLink.request('mode'):'OFFLINE';
  if(preview){
   if(cmd==='vehicle')return 'MODE 2111102-- N CUSTOM';
   if(cmd==='list')return 'LIST '+demoDates.join(',');
   if(cmd==='backup'){demoDates.unshift(String(Date.now()));return 'SAVED'}
   if(cmd==='draft')return 'DRAFT '+saved;
   if(cmd.startsWith('custom '))return 'DRAFT';
   return 'CONFIRM';
  }
  try{return await dashboardAction(cmd)}catch{return 'FAILED'}
 }
 function error(code){
  return ({OFFLINE:'내비의 계기판 앱 연결을 확인하세요.',WAIT:'내비에서 계기판을 열고 다시 시도하세요.',CAMERA:'후방 화면을 닫고 다시 시도하세요.',MOVING:'내비에서 요청을 보류했어요.',EXPIRED:'접속 주소를 다시 열어 주세요.',SLOW:'잠시 후 다시 시도하세요.',BUSY:'내비에서 진행 중인 요청을 확인하세요.',FULL:'저장 공간이 부족합니다.'})[code]||'완료 여부를 확인하지 못했습니다.';
 }
 panel.id='customPanel';
 panel.innerHTML='<div class="customHead"><strong>N CUSTOM</strong><span id="driveStatus"></span><div id="slots"></div></div><div id="parts"></div><div class="customActions"><span id="customStatus" role="status"></span><button id="readCustom">차량값 복사</button><button id="saveCustom">조합 저장</button></div>';
 dock.append(panel);
 const buttons=slots.map((v,i)=>button($('slots'),'ABC'[i],()=>{chosen=i;store();paint()}));
 // One page: every item the car has. Rev matching is 6MT only; transmission and creep are DCT only.
 const gearbox=()=>reported[6]!=='-'?'MT':reported[7]!=='-'||reported[8]!=='-'?'DCT':'';
 const rows=labels.map((name,i)=>{
  const row=document.createElement('div');row.innerHTML='<span>'+name+'<small></small></span><div class="seg"></div>';$('parts').append(row);
  const seg=row.querySelector('.seg');
  const choices=choicesByPart[i].map((name,j)=>button(seg,name,()=>{
   const chars=slots[chosen].split('');chars[i]=j;slots[chosen]=chars.join('');store();paint();
  }));
  return {row,choices,actual:row.querySelector('small')};
 });
 let note='';
 function paint(msg){
  if(msg!==undefined&&portable)note=msg;
  buttons.forEach((b,i)=>b.setAttribute('aria-pressed',String(i===chosen)));
  const box=gearbox();
  rows.forEach(({row,choices,actual},i)=>{
   row.hidden=box==='MT'&&i>6||box==='DCT'&&i===6;
   actual.textContent=choicesByPart[i][reported[i]]||'';
   choices.forEach((b,j)=>{b.setAttribute('aria-pressed',String(+slots[chosen][i]===j));b.disabled=i===8});   // creep: shown only, like the factory app
  });
  $('readCustom').disabled=!/[0123]/.test(reported);
  $('customStatus').textContent=portable?note||'차와 다른 항목만 차에 보냅니다.':msg||((preview?'예시 · ':'')+(saved===chosen+slots[chosen]?'계기판에 저장됨':'조합 편집')+' · 차량 미적용');
 }
 $('readCustom').onclick=()=>{if(/[0123]/.test(reported)){slots[chosen]=[...reported].map((v,i)=>v==='-'?slots[chosen][i]:v).join('');store();paint()}};
 $('saveCustom').onclick=async()=>{
  if(portable)return applyToCar();
  const value=chosen+slots[chosen];
  $('saveCustom').disabled=true;
  const result=await action('custom '+value);
  $('saveCustom').disabled=false;
  if(result==='DRAFT'){saved=value;paint()}else paint(error(result));
 };
 const refusal={OFF:'시동과 차량 연결을 확인하세요.',ABSENT:'이 차에 없는 항목입니다.',FAULT:'장치 고장 상태라 바꿀 수 없어요.',
  CONFIRM:'ESC 끄기 확인이 필요해요.',TIMEOUT:'차량 응답이 없어요.',REFUSED:'차량이 요청을 받지 않았어요.',
  PHONE:'계기판에서 선택한 휴대폰에서만 적용할 수 있어요.',OFFLINE:'내비 연결을 확인하세요.'};
 // Like the factory N mode app: one item at a time, each confirmed by the car's feedback.
 async function applyToCar(){
  if(busy||!CarLink.connected())return;
  const target=slots[chosen];
  const items=[...target].map((c,i)=>[i,+c]).filter(([i,c])=>i<8&&!rows[i].row.hidden&&reported[i]!=='-'&&String(c)!==reported[i]);
  if(!items.length){paint('차량과 같은 조합입니다.');return}
  const escOff=items.some(([i,c])=>i===5&&c===2);
  if(escOff&&!confirm('ESC를 끄면 차량 자세 제어가 꺼집니다. 서킷처럼 안전한 곳에서만 사용하세요.\nESC를 끌까요?'))return;
  busy=true;$('saveCustom').disabled=true;
  let done=0,fail='';
  for(const [i,c] of items){
   paint('차에 적용 중 · '+labels[i]+' ('+(done+1)+'/'+items.length+')');
   const r=await CarLink.request('nset','nset '+i+' '+c+' '+(i===5&&c===2?1:0));
   if(r==='SET'){done++;continue}
   fail=labels[i]+' · '+(refusal[r]||'연결이 끊겼어요.');break;
  }
  busy=false;$('saveCustom').disabled=false;
  paint(fail?done+'개 적용 후 중단 · '+fail:done+'개 항목을 차에 적용했어요.');
  await refresh();
 }
 async function refresh(){
  if(document.hidden||pending||!panel.offsetWidth)return;
  if(portable){
   $('readCustom').hidden=$('saveCustom').hidden=!CarLink.connected();
   if(!CarLink.connected()){
    $('driveStatus').textContent='오프라인';
    if(reported!=='---------'){reported='---------';paint()}
    return;
   }
  }
  pending=true;
  const result=await action('vehicle'),m=/^MODE ([0123-]{9}) (N CUSTOM|ECO|NORMAL|SPORT|N|-)$/.exec(result);
  $('driveStatus').textContent='차량 · '+(m&&m[2]!=='-'?m[2]:'신호 대기');
  const next=m?m[1]:'---------';
  if(next!==reported){reported=next;paint()}
  pending=false;
 }
 async function loadSaved(){
  const match=/^DRAFT ([0123]{10})$/.exec(await action('draft'));
  if(match&&valid(match[1])){saved=match[1];if(!localStorageAvailable()){chosen=+saved[0];slots[chosen]=saved.slice(1)}paint()}
 }
 function localStorageAvailable(){try{return !!localStorage.getItem(key)}catch{return false}}
 let started=false;
 new ResizeObserver(()=>{if(panel.offsetWidth){refresh();if(!started){started=true;loadSaved()}}}).observe(panel);
 if(portable){
  $('readCustom').hidden=$('saveCustom').hidden=true;$('saveCustom').textContent='차에 적용';
  $('driveStatus').textContent='오프라인';
 }
 setInterval(refresh,2000);
 paint();
 function close(){
  dock.append(panel);options.hidden=true;document.body.classList.remove('options');
 }
 function open(custom){
  $('vault').hidden=custom;$('customHere').hidden=!custom;
  document.body.classList.add('options');options.hidden=false;
  $('optTitle').textContent=custom?'조합 편집':'계기판 설정';
  if(custom){$('customHere').append(panel);refresh()}
  else{page=0;loadDates()}
 }
 function drawDates(){
  const list=$('savedList'),n=innerHeight<540?1:3;
  page=Math.max(0,Math.min(page,Math.ceil(dates.length/n)-1));
  list.replaceChildren();
  dates.slice(n*page,n*page+n).forEach(id=>{
   const row=document.createElement('div'),date=new Date(+id);
   row.textContent=date.toLocaleDateString('ko-KR')+'  '+date.toLocaleTimeString('ko-KR',{hour12:false});list.append(row);
   button(row,'복구 요청',()=>change('restore '+id));
  });
  if(!dates.length)list.textContent='저장된 백업이 없습니다.';
  $('countBackup').textContent=dates.length+'개 보관 · '+(page+1)+' / '+Math.max(1,Math.ceil(dates.length/n));
  $('newer').disabled=!page;$('older').disabled=(page+1)*n>=dates.length;
 }
 async function loadDates(note){
  const result=await action('list');
  if(!/^LIST (?:[0-9]{13}(?:,[0-9]{13})*)?$/.test(result)){
   dates=[];drawDates();$('backupNote').textContent=error(result);return;
  }
  dates=result.slice(5).split(',').filter(Boolean);drawDates();
  $('backupNote').textContent=note||(preview?'미리보기 · 예시 백업':'내비 앱에 보관 · 계기판에서 복구를 확인하세요.');
 }
 async function change(cmd){
  if(busy)return;
  busy=true;$('backupNote').textContent='확인 중…';
  const result=await action(cmd);
  if(result==='SAVED'){page=0;await loadDates(preview?'미리보기 · 백업 예시':'계기판에 백업을 저장했습니다.')}
  else $('backupNote').textContent=result==='CONFIRM'?(preview?'미리보기 · 복구 요청 예시':'내비에서 확인하세요. 복구 직전 현재 설정도 보관합니다.'):error(result);
  busy=false;
 }
 $('older').onclick=()=>{page++;drawDates()};$('newer').onclick=()=>{page--;drawDates()};
 $('newBackup').onclick=()=>change('backup');
 $('closeOptions').onclick=close;$('snapshots').onclick=()=>open(false);$('editCustom').onclick=()=>open(true);
 window.addEventListener('resize',()=>{if(!options.hidden)drawDates()});
 return {close};
})();
