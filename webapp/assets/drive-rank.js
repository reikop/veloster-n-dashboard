'use strict';
// Public standings are read-only here. A trusted phone can ask its own head unit to participate.
// One dialog for the three boards: a winding road (pass counts per direction), drag (best times) and a circuit
// (best lap and sectors). Each has its own consent on the head unit; the nickname is shared.
const DriveRank=(()=>{
 const dialog=$('roadBoard'),tabs=$('rbTabs'),rows=$('rbRows'),note=$('rbNote'),form=$('rbForm');
 const words={NONE:'참여하면 차량 GPS로 집계한 기록이 공개됩니다.',WAIT:'차량의 인터넷 연결을 기다리고 있습니다.',
  BUSY:'다른 랭킹의 닉네임 등록이 진행 중입니다.',BAD:'한글·영문·숫자·공백·_·-로 2~16자를 입력하세요.',TAKEN:'이미 사용 중인 닉네임입니다.',
  PHONE:'차량에서 선택한 휴대폰으로 연결하세요.',OWNED:'이 차량의 기존 등록 정보를 복원해 주세요.',
  NO_VIN:'차대번호를 확인할 수 없습니다.',OFFLINE:'차량에서 다음 연결 때 다시 시도합니다.'};
 const metrics=['반응','0–60','0–100','201 m','통과 속도'];
 // The head unit's sector layouts (CircuitSession.layout) until it sends its own with lapinfo.
 const layouts={kic:'map:33130,77110',inje:'ac1:52840,81410',taebaek:'map:43000,64000',kic_permanent:'map:27000,60000'};
 let road,reverse,slot,board,info,serial=0,cancel,poll,drag=false,track=null,layout='';
 const clock=ms=>{if(!(ms>0))return '—';const m=Math.floor(ms/60000),s=(ms%60000)/1000;return (m?m+':'+(s<10?'0':''):'')+s.toFixed(3)};
 const display=n=>track?clock(n):!drag?n+'회':n<0?'—':slot===4?n+' km/h':(n/1000).toFixed(3)+' s';
 const id=()=>track?track.id:drag?'drag':road.id+(reverse?'_ba':'_ab');
 const command=kind=>(track?'lap':drag?'drag':'drive')+kind;
 const sectors=l=>l.split(':')[1].split(',').length+1;
 // A circuit board as lists like the others: the lap, then each sector, places shared on equal times.
 function lists(data){
  const out=[data.laps,...data.sectors];
  if(!out.every(Array.isArray))return null;
  return out.map(rows=>rows.map((r,i)=>({nick:r.nick,value:r.ms,rank:i&&r.ms===rows[i-1].ms?null:i+1}))
   .map((r,i,all)=>{if(r.rank===null){let j=i;while(all[j].rank===null)j--;r.rank=all[j].rank}return r}));
 }
 async function car(cmd){
  try{
   if(preview)return null;
   if(typeof CarLink!=='undefined'&&CarLink.enabled())return CarLink.connected()?await CarLink.request('driverank',cmd):null;
   if(typeof dashboardAction==='function')return await dashboardAction(cmd);
  }catch{}
  return null;
 }
 const report=$('dragReport');
 $('drClose').onclick=()=>report.close();
 function inspect(element,name,csv){
  element.onclick=element.onkeydown=null;
  element.removeAttribute('role');element.removeAttribute('tabindex');
  if(!drag||!csv)return;
  const r=csv.split(',').map(Number);
  if(r.length<8||r.length>56||(r.length-8)%6||!r.every(Number.isInteger))return;
  element.setAttribute('role','button');element.setAttribute('tabindex','0');
  const num=x=>x<0?'—':String(x);
  const seconds=x=>x<0?'—':(x/1000).toFixed(3);
  function bar(label,value,limit,text,style){
   const line=node('div','drBar '+style),track=node('span','drTrack'),fill=node('i','');
   track.setAttribute('aria-hidden','true');
   fill.style.width=Math.max(0,Math.min(100,value/limit*100))+'%';
   track.append(fill);
   line.append(node('span','',label),track,node('b','',value<0?'—':text));
   return line;
  }
  function show(){
   $('drName').textContent=name+' · 주행 상세';
   const grid=$('drMetrics'),body=$('drShifts'),splits=$('drSplits');
   grid.replaceChildren();body.replaceChildren();splits.replaceChildren();
   // Only measured events are stored with a best run. Use a common scale within each comparison.
   const rpmMax=Math.max(8000,Math.ceil(r[6]/4000)*4000);
   for(let i=8;i<r.length;i+=6){
    const item=node('div','drChange'),head=node('div','drGear');
    head.append(node('b','',r[i]+'→'+r[i+1]),node('span','',seconds(r[i+2])+' s'),node('strong','',r[i+3]+' km/h'));
    item.append(head,bar('변속 전',r[i+4],rpmMax,num(r[i+4]),'drBefore'),bar('변속 후',r[i+5],rpmMax,num(r[i+5]),'drAfter'));
    body.append(item);
   }
   if(r.length===8)body.append(node('p','','확인된 변속 없음'));
   const times=[r[1],r[2],r[1]<0||r[2]<r[1]?-1:r[2]-r[1],r[3]];
   const limit=Math.max(1,...times);
   ['0–60','0–100','60–100','201 m'].forEach((label,i)=>{
    splits.append(bar(label,times[i],limit,seconds(times[i])+' s',i===2?'drAfter':'drTime'));
   });
   for(const [label,i] of [['반응 시간',0],['통과 속도',4],['최고 속도',7],['출발 RPM',5],['최고 RPM',6]]){
    const cell=node('div','',label);
    cell.append(node('b','',r[i]<0?'—':i===0?seconds(r[i])+' s':num(r[i])+(i===4||i===7?' km/h':'')));
    grid.append(cell);
   }
   report.showModal();report.scrollTop=0;
  }
  element.onclick=show;
  element.onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();show()}};
 }
 function draw(){
  [...tabs.children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===slot)));
  const entries=board?.lists?.[slot];
  const mine=info?.shared&&entries?.find(e=>e.nick===info.nick);
  $('rbSort').textContent=!drag&&!track?'횟수 순 · 상위 20명':slot===4&&drag?'201 m 통과 속도 · 높은 순':'최단 시간 순 · 상위 20명';
  const count=(drag||track?info?.best:info?.counts)?.[slot],rank=mine?.rank||info?.ranks?.[slot];
  $('rbMe').textContent=Number.isInteger(count)?'내 차량  '+display(count)+(rank?'  ·  '+rank+'위':''):'차량 연결 시 내 기록을 확인할 수 있어요.';
  inspect($('rbMe'),'내 차량',info?.runs?.[slot]);
  rows.replaceChildren();
  if(!entries?.length){
   rows.append(node('li','rbEmpty',board===null?'순위 불러오는 중…':board===false?'순위를 불러오지 못했습니다.': '아직 등록된 기록이 없습니다.'));
   return;
  }
  for(const e of entries){
   const li=node('li',info?.shared&&info.nick===e.nick?'rbMine':'');
   li.append(node('b','',e.rank+'위'),node('span','',e.nick),node('strong','',display(drag||track?e.value:e.count)));
   inspect(li,e.nick,e.run);rows.append(li);
  }
 }
 async function account(ticket){
  const value=await car(drag?'draginfo':command('info ')+id());
  if(ticket!==serial)return;
  const waiting=info?.status==='WAIT';
  try{info=JSON.parse(value)}catch{info=null}
  if(!Array.isArray(drag||track?info?.best:info?.counts))info=null;
  if(waiting&&info?.shared){load();return}
  // The head unit times sectors with its own layout: ask the board for that one.
  if(track&&info&&/^(ac1|est|map):[0-9,]{1,60}$/.test(info.layout)&&info.layout!==layout){layouts[track.id]=info.layout;load();return}
  const none=drag?'참여하면 드래그 종목별 최고 기록이 공개됩니다.':track?'참여하면 이 차의 서킷별 최고 랩과 섹터 기록이 공개됩니다.':null;
  note.textContent=words[value]||(none&&info?.status==='NONE'?none:words[info?.status])||(info?.shared?'공유 중 · '+info.nick:'');
  $('rbEdit').hidden=!info;
  $('rbEdit').textContent=info?.shared?'닉네임 변경':'랭킹 참여';
  $('rbOff').hidden=!(info?.shared||info?.status==='WAIT'||info?.status==='NO_VIN'||info?.status==='OFFLINE');
  draw();
  if(info?.status==='WAIT')poll=setTimeout(()=>account(ticket),5000);
 }
 async function load(){
  const ticket=++serial,roadId=id();
  clearTimeout(poll);cancel?.abort();cancel=new AbortController();
  $('rbRules').hidden=!drag;
  $('rbDirection').hidden=drag||!!track;
  if(track){
   layout=layouts[track.id]||'est:33333,66667';
   const size=sectors(layout)+1;
   if(tabs.children.length!==size)makeTabs(Array.from({length:size},(_,i)=>i?'S'+i:'랩'));
   if(slot>=size)slot=0;
  }
  $('rbDirection').textContent=reverse?'B → A':'A → B';
  board=null;info=null;form.hidden=true;note.textContent='';
  $('rbEdit').hidden=$('rbOff').hidden=true;
  draw();
  // The standalone preview never contacts the live site.
  if(preview){board={lists:[]};draw();note.textContent='미리보기 · 실제 순위에 연결하지 않습니다.';return}
  account(ticket);
  try{
   const api=location.origin==='https://reikop.io'?'laps.php':'https://reikop.io/n-web/laps.php';
   const query=track?'?track='+encodeURIComponent(roadId)+'&layout='+encodeURIComponent(layout):drag?'?drag=1':'?road='+roadId;
   const r=await fetch(api+query,{signal:cancel.signal,cache:'no-store',credentials:'omit',referrerPolicy:'no-referrer'});
   if(!r.ok)throw Error();
   const data=await r.json();
   if(ticket!==serial)return;
   if(track){if(data.track!==roadId||!Array.isArray(data.laps)||!Array.isArray(data.sectors))throw Error();data.lists=lists(data)}
   if((track?data.track:drag?data.event:data.road)!==roadId||!Array.isArray(data.lists)||data.lists.length!==tabs.children.length||!data.lists.every(Array.isArray))throw Error();
   if(ticket===serial)board=data;
  }catch{if(ticket===serial)board=false}
  if(ticket===serial)draw();
 }
 function makeTabs(names){
  tabs.replaceChildren();
  names.forEach((n,i)=>{const b=node('button','',n);b.onclick=()=>{slot=i;rows.scrollTop=0;draw()};tabs.append(b)});
 }
 // r: a road, null for drag; circuit: {id,name} for a circuit board.
 function open(r,back,circuit){
  track=circuit||null;drag=!r&&!track;road=r;reverse=back;slot=drag?2:0;
  const details=track?'서킷별 최고 랩 타임과 섹터 시간':drag?'드래그 종목별 최고 기록(반응 시간, 0–60·0–100 km/h, 201 m 시간과 통과 속도) 및 해당 주행의 출발·최고 RPM, 최고 속도와 변속별 단수·시간·속도·전후 RPM':'코스·방향별 완주 횟수와 섹터 통과 횟수';
  $('rbConsent').textContent='이 차의 기존 및 이후 '+details+'를 닉네임과 함께 공개합니다. GPS 좌표'+(track?'와 주행 기록은':'는')+' 전송하지 않습니다. 닉네임은 서킷·와인딩·드래그가 함께 씁니다. 공유를 중지하면 이후 전송만 멈춥니다.';
  $('roadBoardTitle').textContent=track?track.name+' 순위':drag?'드래그 순위':r.name+' 순위';
  makeTabs(track?['랩']:drag?metrics:Array.from({length:r.gates.length+2},(_,i)=>i?'S'+i:'완주'));
  dialog.showModal();load();
 }
 $('openDragRank').onclick=()=>open(null,false);
 $('rbDirection').onclick=()=>{reverse=!reverse;load()};
 $('rbRefresh').onclick=load;
 $('rbClose').onclick=()=>dialog.close();
 dialog.onclose=()=>{serial++;clearTimeout(poll);cancel?.abort();form.hidden=true};
 $('rbEdit').onclick=()=>{
  form.hidden=!form.hidden;
  if(!form.hidden){$('rbNick').value=info.nick||'';$('rbNick').focus()}
 };
 async function change(command){
  const ticket=serial;
  $('rbSave').disabled=$('rbOff').disabled=true;
  const result=await car(command);
  $('rbSave').disabled=$('rbOff').disabled=false;
  if(ticket!==serial)return;
  if(result==='WAIT'||result==='OK')load();
  else note.textContent=words[result]||'차량 연결을 확인하세요.';
 }
 form.onsubmit=e=>{
  e.preventDefault();
  const name=$('rbNick').value.trim().replace(/ +/g,' ');
  if(!/^[가-힣ㄱ-ㅎㅏ-ㅣA-Za-z0-9_ -]{2,16}$/.test(name)){note.textContent=words.BAD;return}
  change(command('join ')+name);
 };
 $('rbOff').onclick=()=>change(command('off'));
 return {open};
})();
