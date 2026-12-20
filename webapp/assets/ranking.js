'use strict';
// 서킷 순위: the boards on reikop.io (laps.php: nicknames and times only) and this car's nickname, which the head
// unit claims with its VIN through the phone. The phone never sees the VIN or the car's token. Shown in place of the
// lap table on the circuit page (the 순위 / 내 랩 switch), not in a popup.
const Ranking=(()=>{
 const api=location.origin==='https://reikop.io'?'laps.php':'https://reikop.io/n-web/laps.php';
 // The head unit's sector layouts (CircuitSession.layout); it sends its own when connected.
 const layouts={kic:'map:33130,77110',inje:'ac1:52840,81410',taebaek:'map:43000,64000',kic_permanent:'map:27000,60000'},fallback='est:33333,66667';
 const words={WAIT:'휴대폰 인터넷으로 등록하는 중이에요 (1분 안팎).',TAKEN:'이미 쓰는 닉네임이에요. 다른 이름을 정해 주세요.',
  OWNED:'이 차는 다른 설치본에서 등록됐어요. 설정 백업을 되돌리면 이어서 쓸 수 있어요.',NO_VIN:'차대번호를 읽지 못해 등록하지 못했어요.',
  OFFLINE:'내비가 휴대폰 인터넷에 연결되면 등록해요.',NONE:'닉네임을 정하면 이 차의 최고 기록이 순위에 올라가요.',
  BAD:'2~16자 한글·영문·숫자·공백·_·-만 쓸 수 있어요.',PHONE:'계기판에서 선택한 휴대폰에서만 바꿀 수 있어요.'};
 const timing=$('timing'),table=$('lapTable');
 const panel=node('section','');panel.id='rankPanel';panel.hidden=true;panel.setAttribute('aria-label','서킷 순위');
 const tabs=node('div','rankTabs'),list=node('ol','rankList'),note=node('p','rankNote');note.setAttribute('role','status');
 const nickRow=node('div','rankNick'),nickName=node('b',''),edit=node('button','','변경');
 const form=node('form','rankForm'),input=node('input',''),save=node('button','','저장');
 input.maxLength=16;input.autocomplete='off';input.enterKeyHint='done';input.placeholder='닉네임 2~16자';
 input.setAttribute('aria-label','닉네임');save.type='submit';form.hidden=true;form.append(input,save);
 nickRow.append(node('span','','닉네임'),nickName,edit);
 panel.append(tabs,list,note,nickRow,form);
 table.after(panel);
 // 기록: every lap the head unit saved (vndashboard/laps.csv), by day and circuit, and the file as CSV
 const history=node('section','');history.id='lapHistory';history.hidden=true;history.setAttribute('aria-label','랩 기록');
 const days=node('div','historyDays'),csv=node('button','','CSV 저장');
 // 분석: one lap against the circuit's best saved lap, along the distance (RaceChrono-style comparison)
 const study=node('section','study');study.hidden=true;
 const studyHead=node('div','studyHead'),back=node('button','','‹ 기록'),studyTitle=node('b','');
 const plot=node('canvas','studyPlot'),studyNote=node('p','rankNote');
 studyHead.append(back,studyTitle);study.append(studyHead,plot,studyNote);
 history.append(days,csv,study);panel.after(history);
 const views=node('div','lapViews');
 const buttons=['내 랩','순위','기록'].map((label,i)=>{const b=node('button','',label);b.setAttribute('aria-pressed',String(!i));b.onclick=()=>view(i);return b});
 views.append(...buttons);
 timing.querySelector('.lapHeading>div')?.append(views);
 let saved='';
 let tab=0,board=null,boardOf='',nick='',status='',poll=0,asked=0;

 function navi(op,value){
  if(typeof CarLink!=='undefined'&&CarLink.enabled())return CarLink.connected()?CarLink.request(op,value):Promise.resolve(null);
  if(typeof dashboardAction==='function')return dashboardAction(value||op).catch(()=>null);
  return Promise.resolve(null);
 }
 function clock(ms){
  if(!(ms>0))return '—';
  const m=Math.floor(ms/60000),s=(ms%60000)/1000;
  return (m?m+':'+(s<10?'0':''):'')+s.toFixed(3);
 }
 function track(){return Circuit.track()}
 function layout(){return layouts[track().id]||fallback}
 function sectors(){return layout().split(':')[1].split(',').length+1}
 function showTabs(){
  const names=['전체',...Array.from({length:sectors()},(_,i)=>'S'+(i+1))];
  if(tab>=names.length)tab=0;
  tabs.replaceChildren(...names.map((n,i)=>{
   const b=node('button','',n);b.setAttribute('aria-pressed',String(i===tab));
   b.onclick=()=>{tab=i;showTabs();showList()};return b;
  }));
 }
 function showList(){
  const rows=!board?null:tab===0?board.laps:board.sectors?.[tab-1];
  if(!rows)return;
  if(!rows.length){list.replaceChildren(node('li','empty','아직 기록이 없어요.'));return}
  list.replaceChildren(...rows.map((r,i)=>{
   const li=node('li',r.nick===nick?'mine':'');
   li.append(node('span','place',String(i+1)),node('span','who',r.nick),node('b','',clock(r.ms)));
   return li;
  }));
 }
 function showNick(){
  nickName.textContent=nick||'없음';
  note.textContent=words[status]||'';
  note.hidden=!note.textContent;
 }
 async function load(){
  const t=track();showTabs();
  if(/^my\d+$/.test(t.id)){board=null;list.replaceChildren(node('li','empty','내 코스는 순위 없이 내 기록만 남겨요.'));return}
  if(boardOf!==t.id){board=null;list.replaceChildren(node('li','empty','불러오는 중…'))}
  try{
   const r=await fetch(api+'?track='+encodeURIComponent(t.id)+'&layout='+encodeURIComponent(layout()),{cache:'no-store',credentials:'omit'});
   if(!r.ok)throw Error();
   const data=await r.json();
   if(track().id!==t.id||panel.hidden)return;
   board=data;boardOf=t.id;showList();
  }catch{if(!board)list.replaceChildren(node('li','empty','순위를 불러오지 못했어요. 인터넷 연결을 확인하세요.'))}
 }
 async function ask(){
  const at=++asked,reply=await navi('rank');
  if(at!==asked)return;
  if(reply)try{
   const r=JSON.parse(reply);
   if(typeof r.nick==='string')nick=r.nick;
   if(typeof r.status==='string')status=r.status;
   if(r.layouts&&typeof r.layouts==='object')for(const [k,v] of Object.entries(r.layouts))
    if(/^(ac1|est|map):[0-9,]{1,60}$/.test(v))layouts[k]=v;
  }catch{}
  showNick();
  clearTimeout(poll);
  if(status==='WAIT'&&!panel.hidden)poll=setTimeout(ask,4000);
 }
 function view(i){
  table.hidden=i!==0;panel.hidden=i!==1;history.hidden=i!==2;
  if(i!==2)closeStudy();
  buttons.forEach((b,k)=>b.setAttribute('aria-pressed',String(k===i)));
  clearTimeout(poll);
  if(i===1){showNick();ask().then(load)}
  if(i===2)laps();
 }
 // lines: time,circuit,lap,lap_ms,s1,s2,s3,top,layout (LapLog)
 async function laps(){
  const text=await navi('laps');
  if(history.hidden)return;
  if(!text||!text.startsWith('time,')){days.replaceChildren(node('p','rankNote',text?'기록을 읽지 못했어요.':'차량에 연결되면 저장된 랩을 보여 드려요.'));csv.hidden=true;return}
  saved=text;closeStudy();
  const names=Circuit.names(),groups=new Map(),all=[];
  for(const line of text.trim().split('\n').slice(1)){
   const f=line.split(',');
   if(f.length<9||!(+f[3]>0))continue;
   all.push(f);
   const key=f[0].slice(0,10)+' · '+(names[f[1]]||f[1]);
   if(!groups.has(key))groups.set(key,[]);
   groups.get(key).push(f);
  }
  csv.hidden=!groups.size;
  if(!groups.size){days.replaceChildren(node('p','rankNote','아직 저장된 랩이 없어요.'));return}
  days.replaceChildren(...[...groups].reverse().map(([key,rows])=>{
   const box=node('div','historyDay'),best=Math.min(...rows.map(f=>+f[3]));
   box.append(node('h3','',key+' · '+rows.length+'랩'));
   const ol=node('ol','rankList');
   for(const f of rows.slice().reverse()){
    const li=node('li',+f[3]===best?'mine':'');
    if(/^\d+-[a-z_]+-L\d+$/.test(f[11]||'')){li.classList.add('opens');li.onclick=()=>analyze(f,all)}
    li.append(node('span','place','L'+f[2]),node('span','who',f[0].slice(11,16)+'  '+[4,5,6].map(i=>f[i]?(f[i]/1000).toFixed(2):'—').join(' / ')),
     node('b','',clock(+f[3])));
    ol.append(li);
   }
   box.append(ol);return box;
  }));
 }
 // trace text (CircuitSession.trace): "VNLAP1 circuit lap ms layout wall r|f", "F t,s;...", "C t,kmh,thr,brk,lat;..."
 function parse(text){
  const [head,fix,ch]=text.trim().split('\n');
  const h=head?.split(' ');
  if(h?.[0]!=='VNLAP1'||!fix?.startsWith('F ')||!ch?.startsWith('C '))return null;
  const F=fix.slice(2).split(';').map(p=>p.split(',').map(Number)).filter(p=>p.length===2&&p.every(Number.isFinite));
  const C=ch.length>2?ch.slice(2).split(';').map(p=>p.split(',').map(Number)).filter(p=>p.length===5&&Number.isFinite(p[0])):[];
  if(F.length<2)return null;
  return {track:h[1],lap:+h[2],ms:+h[3],reverse:h[6]==='r',F,C,length:F[F.length-1][1]};
 }
 function lerp(xs,ys,x){   // xs ascending
  if(x<=xs[0])return ys[0];
  let lo=0,hi=xs.length-1;
  if(x>=xs[hi])return ys[hi];
  while(hi-lo>1){const m=(lo+hi)>>1;if(xs[m]<=x)lo=m;else hi=m}
  const f=(x-xs[lo])/(xs[hi]-xs[lo]||1);return ys[lo]+f*(ys[hi]-ys[lo]);
 }
 const sAt=(lap,t)=>lerp(lap.F.map(p=>p[0]),lap.F.map(p=>p[1]),t);
 const tAt=(lap,s)=>lerp(lap.F.map(p=>p[1]),lap.F.map(p=>p[0]),s);
 let studyRun=0;
 async function analyze(f,all){
  const run=++studyRun;
  const peers=all.filter(r=>r[1]===f[1]&&/^\d+-[a-z_]+-L\d+$/.test(r[11]||'')).sort((a,b)=>a[3]-b[3]);
  const ref=peers.find(r=>r[11]!==f[11]);
  days.hidden=true;csv.hidden=true;study.hidden=false;
  studyTitle.textContent='L'+f[2]+' '+clock(+f[3])+(ref?'  vs  L'+ref[2]+' '+clock(+ref[3]):'');
  studyNote.textContent='불러오는 중…';
  const [a,b]=await Promise.all([navi('trace','trace '+f[11]),ref?navi('trace','trace '+ref[11]):null]);
  if(run!==studyRun||study.hidden)return;
  const A=a&&parse(a),B=b&&parse(b);
  if(!A){studyNote.textContent='이 랩의 주행 기록이 내비에 없어요(오래된 랩은 300개까지만 보관).';return}
  draw(A,B);
  const trap=r=>[8,9,10].map(i=>r[i]?r[i]:'—').join(' / ');
  studyNote.textContent='트랩 속도 S1 / S2 / 결승선: '+trap(f)+' km/h'+(ref?'  ·  기준 '+trap(ref):'')+
   (B?'':'  ·  같은 서킷의 다른 랩이 있으면 비교해요.');
 }
 function closeStudy(){studyRun++;study.hidden=true;days.hidden=false;if(saved)csv.hidden=false;Circuit.paint(null)}
 back.onclick=()=>closeStudy();
 function draw(A,B){
  const L=B?Math.min(A.length,B.length):A.length,N=200;
  const grid=Array.from({length:N+1},(_,i)=>L*i/N);
  const delta=B?grid.map(s=>(tAt(A,s)-tAt(B,s))/1000):null;
  const series=(lap,k)=>lap.C.filter(c=>Number.isFinite(c[k])).map(c=>[sAt(lap,c[0]),c[k]]);
  const dpr=devicePixelRatio||1,w=plot.clientWidth||300,h=plot.clientHeight||180;
  plot.width=w*dpr;plot.height=h*dpr;
  const c=plot.getContext('2d');c.setTransform(dpr,0,0,dpr,0,0);c.clearRect(0,0,w,h);
  const strips=[['Δ s',delta?[[grid.map((s,i)=>[s,delta[i]]),'#ffd479']]:[],true],
   ['km/h',[[series(A,1),'#9addff']].concat(B?[[series(B,1),'#7f8fa0']]:[]),false],
   ['스로틀 · 브레이크',[[series(A,2),'#5cf1c2'],[series(A,3).map(([s,v])=>[s,v*2]),'#ff687a']].concat(B?[[series(B,2),'#3d6f63'],[series(B,3).map(([s,v])=>[s,v*2]),'#7a3a44']]:[]),false],
   ['횡G',[[series(A,4).map(([s,v])=>[s,Math.abs(v)]),'#c9a7ff']].concat(B?[[series(B,4).map(([s,v])=>[s,Math.abs(v)]),'#6b5a88']]:[]),false]];
  const sh=h/strips.length;
  c.font='10px system-ui';c.textBaseline='top';
  strips.forEach(([label,lines,zero],k)=>{
   const y0=k*sh+2,y1=(k+1)*sh-2,vals=lines.flatMap(([pts])=>pts.map(p=>p[1])).filter(Number.isFinite);
   c.fillStyle='#0b1a2a';c.fillRect(0,y0,w,y1-y0);
   c.fillStyle='#8fa5bb';c.fillText(label,4,y0+2);
   if(!vals.length)return;
   let lo=Math.min(...vals),hi=Math.max(...vals);
   if(zero){const m=Math.max(Math.abs(lo),Math.abs(hi),.1);lo=-m;hi=m}
   if(hi-lo<1e-6){hi+=1;lo-=1}
   const X=s=>s/L*w,Y=v=>y1-(v-lo)/(hi-lo)*(y1-y0-12);
   if(zero){c.strokeStyle='#3a5068';c.beginPath();c.moveTo(0,Y(0));c.lineTo(w,Y(0));c.stroke()}
   for(const [pts,color] of lines){
    c.strokeStyle=color;c.lineWidth=1.4;c.beginPath();
    pts.forEach(([s,v],i)=>{if(s>L)return;i?c.lineTo(X(s),Y(v)):c.moveTo(X(s),Y(v))});c.stroke();
   }
   if(zero&&delta){const end=delta[N];c.fillStyle=end<=0?'#5cf1c2':'#ff687a';c.textAlign='right';
    c.fillText((end>0?'+':'')+end.toFixed(3)+' s',w-4,y0+2);c.textAlign='left'}
  });
  // the map: gaining (green) or losing (red) segments, along the road's own direction
  if(delta){
   const segs=[];
   for(let i=0;i<N;i+=4){
    const d=delta[Math.min(N,i+4)]-delta[i];
    if(Math.abs(d)<0.02)continue;
    let a=grid[i]/L,b=grid[Math.min(N,i+4)]/L;
    if(A.reverse){[a,b]=[1-b,1-a]}
    segs.push([a,b,d<0?'#5cf1c2':'#ff687a']);
   }
   Circuit.paint(segs);
  }
 }
 csv.onclick=()=>{
  const a=node('a','');
  a.href=URL.createObjectURL(new Blob([saved],{type:'text/csv'}));
  a.download='n-drive-laps-'+new Date().toISOString().slice(0,10)+'.csv';
  document.body.append(a);a.click();a.remove();
  setTimeout(()=>URL.revokeObjectURL(a.href),10000);
 };
 edit.onclick=()=>{form.hidden=!form.hidden;if(!form.hidden){input.value=nick;input.focus()}};
 form.onsubmit=async e=>{
  e.preventDefault();
  const name=input.value.trim().replace(/ +/g,' ');
  save.disabled=true;
  const r=await navi('nick','nick '+name);
  save.disabled=false;
  if(!r){note.hidden=false;note.textContent='차량에 연결된 뒤 바꿀 수 있어요.';return}
  if(r==='BAD'||r==='PHONE'){note.hidden=false;note.textContent=words[r];return}
  form.hidden=true;status=r;showNick();ask();
 };
 // a new track: its board, if the panel is open
 new MutationObserver(()=>{if(!panel.hidden)load()}).observe($('trackName'),{childList:true,characterData:true,subtree:true});
 return {view};
})();
