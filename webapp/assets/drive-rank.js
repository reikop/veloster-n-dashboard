'use strict';
// Public standings are read-only here. A trusted phone can ask its own head unit to participate.
const DriveRank=(()=>{
 const dialog=$('roadBoard'),tabs=$('rbTabs'),rows=$('rbRows'),note=$('rbNote'),form=$('rbForm');
 const words={NONE:'참여하면 차량 GPS로 집계한 기록이 공개됩니다.',WAIT:'차량의 인터넷 연결을 기다리고 있습니다.',
  BUSY:'다른 랭킹의 닉네임 등록이 진행 중입니다.',BAD:'한글·영문·숫자·공백·_·-로 2~16자를 입력하세요.',TAKEN:'이미 사용 중인 닉네임입니다.',
  PHONE:'차량에서 선택한 휴대폰으로 연결하세요.',OWNED:'이 차량의 기존 등록 정보를 복원해 주세요.',
  NO_VIN:'차대번호를 확인할 수 없습니다.',OFFLINE:'차량에서 다음 연결 때 다시 시도합니다.'};
 const metrics=['반응','0–60','0–100','201 m','통과 속도'];
 let road,reverse,slot,board,info,serial=0,cancel,poll,drag=false;
 const display=n=>!drag?n+'회':n<0?'—':slot===4?n+' km/h':(n/1000).toFixed(3)+' s';
 const id=()=>drag?'drag':road.id+(reverse?'_ba':'_ab');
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
  $('rbSort').textContent=!drag?'횟수 순 · 상위 20명':slot===4?'201 m 통과 속도 · 높은 순':'최단 시간 순 · 상위 20명';
  const count=(drag?info?.best:info?.counts)?.[slot],rank=mine?.rank||info?.ranks?.[slot];
  $('rbMe').textContent=Number.isInteger(count)?'내 차량  '+display(count)+(rank?'  ·  '+rank+'위':''):'차량 연결 시 내 기록을 확인할 수 있어요.';
  inspect($('rbMe'),'내 차량',info?.runs?.[slot]);
  rows.replaceChildren();
  if(!entries?.length){
   rows.append(node('li','rbEmpty',board===null?'순위 불러오는 중…':board===false?'순위를 불러오지 못했습니다.': '아직 등록된 기록이 없습니다.'));
   return;
  }
  for(const e of entries){
   const li=node('li',info?.shared&&info.nick===e.nick?'rbMine':'');
   li.append(node('b','',e.rank+'위'),node('span','',e.nick),node('strong','',display(drag?e.value:e.count)));
   inspect(li,e.nick,e.run);rows.append(li);
  }
 }
 async function account(ticket){
  const value=await car(drag?'draginfo':'driveinfo '+id());
  if(ticket!==serial)return;
  const waiting=info?.status==='WAIT';
  try{info=JSON.parse(value)}catch{info=null}
  if(!Array.isArray(drag?info?.best:info?.counts))info=null;
  if(waiting&&info?.shared){load();return}
  note.textContent=words[value]||(drag&&info?.status==='NONE'?'참여하면 드래그 종목별 최고 기록이 공개됩니다.':words[info?.status])||(info?.shared?'공유 중 · '+info.nick:'');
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
  $('rbDirection').hidden=drag;
  $('rbDirection').textContent=reverse?'B → A':'A → B';
  board=null;info=null;form.hidden=true;note.textContent='';
  $('rbEdit').hidden=$('rbOff').hidden=true;
  draw();
  // The standalone preview never contacts the live site.
  if(preview){board={lists:[]};draw();note.textContent='미리보기 · 실제 순위에 연결하지 않습니다.';return}
  account(ticket);
  try{
   const api=location.origin==='https://reikop.io'?'laps.php':'https://reikop.io/n-web/laps.php';
   const r=await fetch(api+(drag?'?drag=1':'?road='+roadId),{signal:cancel.signal,cache:'no-store',credentials:'omit',referrerPolicy:'no-referrer'});
   if(!r.ok)throw Error();
   const data=await r.json();
   if(ticket!==serial)return;
   if((drag?data.event:data.road)!==roadId||!Array.isArray(data.lists)||data.lists.length!==tabs.children.length||!data.lists.every(Array.isArray))throw Error();
   if(ticket===serial)board=data;
  }catch{if(ticket===serial)board=false}
  if(ticket===serial)draw();
 }
 function open(r,back){
  drag=!r;road=r;reverse=back;slot=drag?2:0;
  const details=drag?'드래그 종목별 최고 기록(반응 시간, 0–60·0–100 km/h, 201 m 시간과 통과 속도) 및 해당 주행의 출발·최고 RPM, 최고 속도와 변속별 단수·시간·속도·전후 RPM':'코스·방향별 완주 횟수와 섹터 통과 횟수';
  $('rbConsent').textContent='이 차의 기존 및 이후 '+details+'를 닉네임과 함께 공개합니다. GPS 좌표는 전송하지 않습니다. 공유를 중지하면 이후 전송만 멈춥니다.';
  $('roadBoardTitle').textContent=drag?'드래그 순위':r.name+' 순위';
  tabs.replaceChildren();
  const size=drag?metrics.length:r.gates.length+2;
  for(let i=0;i<size;i++){
   const b=node('button','',drag?metrics[i]:i?'S'+i:'완주');
   b.onclick=()=>{slot=i;rows.scrollTop=0;draw()};tabs.append(b);
  }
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
  change((drag?'dragjoin ':'drivejoin ')+name);
 };
 $('rbOff').onclick=()=>change(drag?'dragoff':'driveoff');
 return {open};
})();
