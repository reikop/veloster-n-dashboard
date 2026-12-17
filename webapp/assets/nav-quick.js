'use strict';
const Quick=(()=>{
 const historyKey='vn.recent.v1', liveKey='vn.liveSuggestions.v1';
 const pins={home:'집',office:'사무실',often:'자주 가는 곳'};
 const editor=$('placeEditor'),body=$('editorBody'),matches=$('matches'),panel=$('suggestions');
 const toggle=$('liveSuggest');
 let live=false,lookupId=0,controller,timer,active=-1;
 function setLive(enabled){
  live=enabled;
  toggle.setAttribute('aria-checked',String(live));
 }
 try{
  setLive(localStorage.getItem(liveKey)==='yes');
  const history=JSON.parse(localStorage.getItem(historyKey));
  if(Array.isArray(history))recents=history.filter(valid).slice(0,20).map(plain);
 }catch{}
 function saveHistory(){
  try{localStorage.setItem(historyKey,JSON.stringify(recents.map(plain)))}catch{}
 }
 function plain(p){
  const {type,name,addr,lat,lon}=p;
  return type==='route'?{type,name,addr,lat,lon}:{type,name,addr};
 }
 function favorite(p){
  const out=plain(p);
  if(Array.isArray(p.pins)){
   const list=Object.keys(pins).filter(k=>p.pins.includes(k));
   if(list.length)out.pins=list;
  }
  if(typeof p.alias==='string'&&text(p.alias,16))out.alias=text(p.alias,16);
  return out;
 }
 function merge(old,added){
  // An existing shortcut wins. Other imported destinations remain ordinary favorites.
  const items=old.map(favorite);
  for(const place of added){
   const next=favorite(place);
   let entry=items.find(p=>match(p,next));
   if(!entry){entry=plain(next);items.push(entry)}
   if(next.alias&&!entry.alias)entry.alias=next.alias;
   for(const pin of next.pins||[]){
    if(!items.some(p=>p.pins?.includes(pin)))(entry.pins??=[]).push(pin);
   }
  }
  return items;
 }
 stars=merge([],stars);
 function storePlaces(list){
  try{localStorage.setItem(key,JSON.stringify(list))}
  catch{return false}
  stars=list;
  if(portable)Cloud.changed();
  return true;
 }
 function title(p){return p.alias||p.name}
 const tagged=p=>(p.pins||[]).map(k=>pins[k]).join(' · ');
 function open(p){
  if(sending)return;
  close();stopVoice();dictating=false;
  if(p.type==='route'){
   remember(p);
   select(p);
  }else{
   field.value=p.name;$('clear').hidden=false;search();
  }
 }
 function shortcuts(){
  const wrap=$('quickPlaces');
  wrap.hidden=mode!=='recent'||!!selection;
  if(wrap.hidden)return;
  wrap.replaceChildren();
  for(const [id,label] of Object.entries(pins)){
   const p=stars.find(item=>item.pins?.includes(id));
   const btn=node('button','quickPlace');
   btn.dataset.pin=id;
   btn.innerHTML=icon(id==='often'?'pin':id);
   btn.append(node('b','',label));
   const tag=node('span');
   if(!p||editing){tag.className='pinHint';tag.innerHTML=icon(p?'pen':'plus')+(p?'수정':'등록')}
   else tag.textContent=title(p);
   btn.append(tag);
   btn.setAttribute('aria-label',label+(p?' · '+title(p)+(editing?' 수정':' 열기'):' 등록'));
   btn.onclick=()=>p&&!editing?open(p):manage(id,p);
   wrap.append(btn);
  }
 }
 function dialog(heading){
  close();field.blur();body.replaceChildren();
  $('editorTitle').textContent=heading;
  editor.showModal();
 }
 $('closeEditor').onclick=()=>editor.close();
 editor.addEventListener('close',()=>{body.replaceChildren();draw()});
 function button(id,label,action){
  const b=node('button','action',label);
  b.type='button';b.id=id;b.onclick=action;return b;
 }
 function askNear(query,accept,cancel){
  dialog('내 위치에서 가까운 순');
  if(query)body.append(node('strong','nearQuery',query));
  body.append(node('p','pinNotice','검색할 때 검색어와 대략적인 휴대폰 위치를 카카오맵에 보내요. '+
   (query?'차량 화면에 검색 결과와 직선거리만 표시해요.':'입력 중인 자동완성에는 위치를 쓰지 않아요.')));
  let accepted=false;
  editor.addEventListener('close',()=>{if(!accepted)cancel()},{once:true});
  const actions=node('div','pinActions');
  actions.append(button('nearCancel','취소',()=>editor.close()),button('nearAccept','위치 사용',()=>{
   accepted=true;editor.close();accept();
  }));
  body.append(actions);
 }
 function manage(pin='',previous=null){
  const label=pins[pin]||'즐겨찾기';
  dialog(label+(previous?' 수정':' 등록'));
  const alias=node('input'),destination=node('input');
  for(const [input,id,placeholder,length] of [[alias,'pinAlias','별명 (선택)',16],[destination,'pinQuery','장소명, 주소 또는 좌표',100]]){
   input.id=id;input.placeholder=placeholder;input.setAttribute('aria-label',placeholder);
   input.autocomplete='off';input.spellcheck=false;input.maxLength=length;
  }
  let picked;
  function fill(place){
   picked=place;
   alias.value=place.alias||'';
   destination.value=place.type==='route'?place.lat+', '+place.lon:place.name;
  }
  if(previous)fill(previous);
  else if(field.value.trim())destination.value=text(field.value,100);
  destination.oninput=()=>{picked=null};
  destination.onpaste=e=>{
   const data=e.clipboardData?.getData('text/plain');
   if(data&&/[\r\n]|https?:\/\//i.test(data)){
    e.preventDefault();destination.value=cleanPaste(data).slice(0,100);picked=null;
   }
  };
  const warning=node('p','pinNotice','저장한 검색어는 다시 검색하고, 좌표는 바로 열어요.');
  warning.setAttribute('role','status');
  const form=node('form','pinForm');
  form.append(destination,alias,warning);
  const available=[...stars];
  for(const p of recents)if(!available.some(s=>match(p,s)))available.push(p);
  if(available.length){
   const list=node('div','pickPlaces');
   for(const p of available){
    const b=node('button');b.type='button';
    b.innerHTML=icon(starred(p)?'star':'clock');
    b.append(node('span','',p.type==='route'&&!p.alias&&p.name==='입력한 좌표'?p.lat+', '+p.lon:title(p)));
    b.onclick=()=>{fill(p);destination.blur();warning.textContent='선택한 장소를 확인한 뒤 저장하세요.'};
    list.append(b);
   }
   form.append(node('b','pickCaption','즐겨찾기 · 최근 검색'),list);
  }
  const actions=node('div','pinActions');
  const submit=button('pinSave','저장');submit.type='submit';
  function commit(place){
   const items=stars.map(favorite);
   if(pin)for(const item of items)if(item.pins)item.pins=item.pins.filter(k=>k!==pin);
   if(place){
    let entry=items.find(p=>match(p,place));
    if(!entry){
     if(items.length>=30){warning.textContent='즐겨찾기가 30개예요. 먼저 하나를 지워 주세요.';return}
     entry=plain(place);items.unshift(entry);
    }
    if(pin)(entry.pins??=[]).push(pin);
    const nickname=text(alias.value,16);
    if(nickname)entry.alias=nickname;
    else if(picked)delete entry.alias;
   }
   if(!storePlaces(items.map(favorite))){warning.textContent='저장 공간을 확인해 주세요.';return}
   editing=false;page=0;editor.close();draw();
   hint(place?label+'에 저장했어요.':'바로가기를 해제했어요. 즐겨찾기는 유지돼요.');
  }
  if(previous)actions.append(button('unpin','바로가기 해제',()=>commit(null)));
  actions.append(submit);
  form.onsubmit=e=>{
   e.preventDefault();
   const place=picked||parsed(text(destination.value,100));
   if(!place||!valid(place)){warning.textContent='장소명, 주소 또는 국내 좌표를 입력하세요.';return}
   commit(place);
  };
  form.append(actions);body.append(form);
 }
 function removePinned(p,remove){
  dialog('즐겨찾기 해제');
  body.append(node('p','pinNotice','이 장소를 지우면 '+tagged(p)+' 바로가기도 사라져요.'));
  const actions=node('div','pinActions');
  actions.append(button('keepPlace','취소',()=>editor.close()),button('removePlace','해제',()=>{editor.close();remove()}));
  body.append(actions);
 }
 function clearHistory(p){
  recents=recents.filter(item=>!match(item,p));saveHistory();draw();
 }
 function fold(value){return value.normalize('NFC').toLowerCase().replace(/\s+/g,'')}
 function initials(value){
  return value.replace(/[가-힣]/g,ch=>'ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ'[Math.floor((ch.charCodeAt(0)-44032)/588)]);
 }
 function localMatches(query){
  const q=fold(query),items=[],seen=new Set();
  for(const p of q?[...stars,...recents]:[...recents,...stars]){
   if(seen.has(identity(p)))continue;
   seen.add(identity(p));
   const terms=[p.alias||'',p.name,p.addr,...(p.pins||[]).map(k=>pins[k])].map(fold);
   const score=!q||terms.some(t=>t===q)?0:terms.some(t=>t.startsWith(q))?1:
      terms.some(t=>t.includes(q))?2:terms.some(t=>initials(t).includes(q))?3:4;
   if(score<4)items.push({p,score});
  }
  return items.sort((a,b)=>a.score-b.score).map(v=>v.p);
 }
 function stop(){
  lookupId++;clearTimeout(timer);
  if(controller)controller.abort();
  controller=null;
 }
 function close(){
  stop();panel.hidden=true;document.body.classList.remove('suggesting');
  matches.replaceChildren();active=-1;
  field.setAttribute('aria-expanded','false');field.removeAttribute('aria-activedescendant');
 }
 function render(local,remote,note){
  active=-1;field.removeAttribute('aria-activedescendant');
  matches.replaceChildren();
  const list=remote.length?[...local.slice(0,2),...remote,...local.slice(2)]:local;
  for(const p of list.slice(0,10)){
   const row=node('button','choice');
   row.id='match-'+matches.children.length;row.type='button';row.tabIndex=-1;
   row.setAttribute('role','option');row.setAttribute('aria-selected','false');
   const mark=node('span','mark'),copy=node('span','copy');
   mark.innerHTML=icon(p.kakaoQuery?'pin':starred(p)?'star':'clock');
   copy.append(node('strong','',title(p)),node('span','',p.kakaoQuery?p.addr||'카카오맵':
    tagged(p)||(starred(p)?'즐겨찾기':'최근 검색')+(p.alias?' · '+p.name:'')));
   row.append(mark,copy);row.insertAdjacentHTML('beforeend',icon('next'));
   row.onmousedown=e=>e.preventDefault();
   row.onclick=()=>open(p);matches.append(row);
  }
  $('suggestNote').textContent=remote.length&&Nearby.active()?'거리순은 검색 버튼을 눌러 확인하세요.':note;
  $('suggestTitle').textContent=remote.length?'자동완성 · 카카오맵':'자동완성';
 }
 function suggest(){
  stop();
  if(document.activeElement!==field||mode!=='recent'||selection||document.body.dataset.tab!=='destination')return;
  const q=text(field.value,100),place=parsed(q);
  const local=localMatches(q);
  const eligible=live&&!ime&&q.length>=2&&field.value.trim().length<=100&&place?.type==='search'&&
    /[가-힣a-z0-9]/i.test(q)&&!/[ㄱ-ㅎㅏ-ㅣ]$/.test(q)&&!/^[-\d\s,.]+$/.test(q)&&!/[:/]/.test(q);
  if(!q&&!local.length){close();return}
  panel.hidden=false;document.body.classList.add('suggesting');
  field.setAttribute('aria-expanded','true');
  render(local,[],local.length?'':eligible?'추천 장소를 찾고 있어요.':'저장한 장소와 최근 검색에서 일치하는 항목이 없어요.');
  if(!eligible)return;
  const ticket=lookupId;
  timer=setTimeout(async()=>{
   const ctl=controller=new AbortController();
   try{
    const remote=await requestPlaces(q,ctl);
    if(ticket===lookupId)render(local,remote,remote.length?'카카오맵 오픈 API':local.length?'':'다른 지역명이나 주소를 입력해 보세요.');
   }catch{
    if(ticket===lookupId)render(local,[],'실시간 추천을 불러오지 못했어요. 저장한 장소는 계속 쓸 수 있어요.');
   }finally{if(controller===ctl)controller=null}
  },550);
 }
 toggle.onclick=()=>{
  if(live){
   close();setLive(false);
   try{localStorage.removeItem(liveKey)}catch{}
   hint('실시간 추천을 껐어요. 저장한 장소만 추천해요.');return;
  }
  dialog('카카오맵 실시간 추천');
  body.append(node('p','pinNotice','두 글자 이상 입력하고 잠시 멈추면 입력 중인 검색어가 카카오맵에 전달돼요. 이 브라우저에서 언제든 끌 수 있어요.'));
  const actions=node('div','pinActions');
  actions.append(button('liveCancel','취소',()=>editor.close()),button('liveAccept','추천 켜기',()=>{
   setLive(true);try{localStorage.setItem(liveKey,'yes')}catch{}
   editor.close();hint('두 글자부터 카카오맵에서 장소를 추천해요.');
   field.focus();
  }));
  body.append(actions);
 };
 $('closeSuggest').onclick=()=>{close();field.blur();draw()};
 field.addEventListener('keydown',e=>{
  if(panel.hidden||ime||e.isComposing)return;
  const rows=Array.from(matches.children);
  if(e.key==='Escape'){e.preventDefault();close();draw();return}
  if(e.key==='Enter'&&active>=0){e.preventDefault();rows[active].click();return}
  if(!['ArrowDown','ArrowUp'].includes(e.key)||!rows.length)return;
  e.preventDefault();
  active=(active+(e.key==='ArrowDown'?1:active<0?0:-1)+rows.length)%rows.length;
  rows.forEach((row,i)=>row.setAttribute('aria-selected',String(i===active)));
  field.setAttribute('aria-activedescendant',rows[active].id);
  rows[active].scrollIntoView({block:'nearest'});
 });
 field.addEventListener('focus',suggest);
 document.addEventListener('pointerdown',e=>{
  if(!panel.hidden&&!panel.contains(e.target)&&!$('search').contains(e.target)){close();draw()}
 });
 window.addEventListener('pagehide',close);
 return {shortcuts,manage,open,removePinned,clearHistory,saveHistory,storePlaces,plain,favorite,merge,tagged,title,close,suggest,askNear};
})();
