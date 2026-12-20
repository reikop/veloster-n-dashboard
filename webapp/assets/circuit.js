'use strict';
// CircuitData geometry © OpenStreetMap contributors, ODbL 1.0.
// The vehicle sends progress along a known course. Never infer a position from speed.
const Circuit=(()=>{
 const tracks=__TRACKS__;
 const board=$('trackBoard'),box=$('trackPlot'),svg=$('course'),key='vn.circuit';
 let selected=0,painted=null;
 try{selected=Math.max(0,tracks.findIndex(t=>t.id===localStorage.getItem(key)))}catch{}
 function shape(parent,name,attrs){
  const el=document.createElementNS('http://www.w3.org/2000/svg',name);
  for(const k in attrs)el.setAttribute(k,attrs[k]);
  parent.append(el);return el;
 }
 // Rotate the whole course to fit the map, with one scale for both axes.
 // The north arrow rotates with the outline. Order and shape are preserved.
 function fit(track,w,h){
  let best;
  for(let angle=-90;angle<=90;angle+=3){
   const a=angle*Math.PI/180,s=Math.sin(a),c=Math.cos(a);
   const pts=track.xy.map(([x,y])=>[x*c-y*s,y*c+x*s]);
   const xs=pts.map(p=>p[0]),ys=pts.map(p=>p[1]),left=Math.min(...xs),top=Math.min(...ys);
   const dx=Math.max(...xs)-left,dy=Math.max(...ys)-top,scale=Math.min(w/dx,h/dy);
   const score=scale*(1-Math.abs(angle)*.00065);
   if(!best||score>best.score)best={score,scale,angle,pts:pts.map(([x,y])=>[w/2+(x-left-dx/2)*scale,h/2+(y-top-dy/2)*scale])};
  }
  return best;
 }
 const pathOf=(pts,open)=>'M'+pts.map(p=>p.map(n=>n.toFixed(1)).join(',')).join('L')+(open?'':'Z');
 const builtIn=tracks.length;
 // 내 코스: a course recorded on the head unit arrives with the live data (metres east / north of its line)
 function adopt(data){
  const c=data?.course;
  if(!c||!Number.isInteger(data.index)||data.index<builtIn||data.index>builtIn+50||!Array.isArray(c.xy)||c.xy.length<8)return;
  const known=tracks[data.index];
  if(known&&known.id===c.id&&known.meters===c.meters)return;
  const xy=[];for(let i=0;i+1<c.xy.length;i+=2)xy.push([+c.xy[i],-c.xy[i+1]]);
  tracks[data.index]={bends:[],id:String(c.id),name:String(c.name||'내 코스').slice(0,30),meters:+c.meters||0,xy,estimate:false,
   gates:[33333,66667],sprint:!!c.sprint};
 }
 // The server owns lap timing. Interpolate only the clock between snapshots.
 let live=null,map=null,browsing=false,received=0,task=null;
 const pad=n=>String(n).padStart(2,'0');
 function clock(ms){
  if(!Number.isFinite(ms)||ms<0)return '—';
  ms=Math.floor(ms);
  return Math.floor(ms/60000)+':'+pad(Math.floor(ms/1000)%60)+'.'+String(ms%1000).padStart(3,'0');
 }
 // Completed rows arrive as [lap number, total, S1, S2, S3] in milliseconds.
 const split=ms=>Number.isFinite(ms)&&ms>=0?(ms/1000).toFixed(3):'—';
 function makeRow(style){
  const row=node('div','lapRow '+style);
  row.setAttribute('role','row');
  const cells=Array.from({length:5},(_,i)=>{
   const cell=node('span','','—');cell.setAttribute('role',i?'cell':'rowheader');
   row.append(cell);return cell;
  });
  $('lapTable').append(row);return cells;
 }
 const current=makeRow('running'),best=makeRow('bestLap');
 const rows=Array.from({length:5},()=>makeRow('recent')),personal=makeRow('sectorBest');
 best[4].id='lapBest';
 let lastHistory=null;
 function set(cell,value){if(cell.textContent!==value)cell.textContent=value}
 function history(data){
  const pb=data?.sectorBest;
  function complete(cells,record,isBest){
   const number=record?.[0];
   set(cells[0],isBest?'BEST'+(number?' '+number:''):number?'L'+number:'—');
   for(let i=0;i<3;i++){
    const ms=record?.[i+2];
    set(cells[i+1],split(ms));
    cells[i+1].dataset.pb=String(!isBest&&ms>0&&ms===pb?.[i]);
   }
   set(cells[4],clock(record?.[1]??(isBest?data?.best:null)));
  }
  complete(best,data?.bestRow,true);
  rows.forEach((cells,i)=>complete(cells,data?.recent?.[i],false));
  // the optimal lap: this session's best of each sector, added up
  set(personal[0],'옵티멀');
  for(let i=0;i<3;i++)set(personal[i+1],split(pb?.[i]));
  // an older head unit sends no total: add up the sector bests here
  const optimal=data?.optimal>0?data.optimal:pb?.length===3&&pb.every(ms=>ms>0)?pb[0]+pb[1]+pb[2]:null;
  set(personal[4],clock(optimal));
 }
 function running(data){
  const a=data?.crossings?.[0],b=data?.crossings?.[1];
  set(current[0],data?'L'+data.lap:'진행');
  set(current[1],a>0?split(a):'—');
  set(current[2],b>a&&a>0?split(b-a):'—');
  set(current[3],'—');
  const sector=b>0?3:a>0?2:1;
  set(current[4],data?'S'+sector:'—');
  for(let i=1;i<=3;i++)current[i].dataset.active=String(!!data&&i===sector);
 }
 // Per-corner absolute lateral peaks are measured by the head unit in hundredths of g.
 // Wait for the exit before comparing so a developing peak never reads as a loss.
 const strip=$('cornerStrip'),sheet=$('cornerSheet');
 let group=0,older=false,focus=-1,active=-1;
 const idOf=i=>'C'+pad(i+1);
 const measured=v=>Number.isInteger(v)&&v>=0;
 const peak=v=>measured(v)?(v/100).toFixed(2):'—';
 function difference(label,value,ref,inside,short){
  const ready=measured(value)&&measured(ref),d=ready?value-ref:0;
  label.dataset.trend=inside?'inside':d>0?'up':d<0?'down':'';
  set(label,inside?'측정 중':!ready?(measured(value)&&!short?'첫 기록':'—'):
   (d>0?'↑ +':d<0?'↓ −':'= ')+peak(Math.abs(d)));
 }
 function showSheet(open){
  sheet.hidden=!open;
  strip.setAttribute('aria-expanded',String(open));
  strip.disabled=open;
  box.disabled=open||!$('trackChoices').hidden;
  $('selectTrack').disabled=open;
  if(open){
   older=false;group=0;
   listPeaks(true);
  }
 }
 function listPeaks(center){
  if(sheet.hidden||strip.hidden)return;
  const bends=tracks[selected].bends,rows=live.cornerG,n=live.lap-(older?1:0);
  const now=rows[older?1:0],prev=rows[older?2:1];
  $('olderG').disabled=live.lap<2;
  set($('olderG'),older?'이번 랩':'지난 랩');
  set($('gLap'),'L'+n);
  set($('gRef'),n>1?'L'+(n-1):'직전');
  const list=$('gList'),size=Math.max(1,Math.floor(list.clientHeight/(sheet.clientHeight>=400?32:23)));
  const pages=Math.ceil(bends.length/size);
  if(center&&focus>=0)group=Math.floor((live.reverse?bends.length-1-focus:focus)/size);
  group=Math.max(0,Math.min(pages-1,group));
  $('prevG').disabled=group===0;$('nextG').disabled=group===pages-1;
  set($('gPage'),(group+1)+' / '+pages);
  const first=group*size,count=Math.min(size,bends.length-first);
  if(list.children.length!==count){
   list.replaceChildren();
   for(let j=0;j<count;j++){
    const row=node('div','gRow');
    for(let k=0;k<4;k++)row.append(node('span',''));
    list.append(row);
   }
  }
  for(let j=0;j<count;j++){
   const i=live.reverse?bends.length-1-first-j:first+j;
   const row=list.children[j],cells=row.children;
   row.dataset.current=String(!older&&i===focus);
   set(cells[0],idOf(i));set(cells[1],peak(now[i]));set(cells[2],peak(prev[i]));
   difference(cells[3],now[i],prev[i],!older&&i===active,true);
  }
 }
 function corners(data){
  const bends=tracks[selected].bends,rows=data?.cornerG;
  focus=active=-1;
  strip.hidden=!(bends?.length&&Array.isArray(rows)&&rows.length===3&&
   rows.every(r=>Array.isArray(r)&&r.length===bends.length)&&Number.isInteger(data.lap));
  if(strip.hidden){if(!sheet.hidden)showSheet(false);return}
  const pos=data.position;
  for(let j=0;j<bends.length;j++){
   const i=data.reverse?bends.length-1-j:j,[a,b]=bends[i];
   if(pos>=a&&pos<b){active=focus=i;break}
   if(data.reverse?pos>=b:pos<a)break;
   focus=i;
  }
  const i=focus>=0?focus:data.reverse?bends.length-1:0;
  set($('cornerNumber'),idOf(i));
  set($('cornerPeak'),peak(rows[0][i]));
  set($('cornerRef'),peak(rows[1][i]));
  difference($('cornerDiff'),rows[0][i],rows[1][i],i===active,false);
  if(focus<0)set($('cornerDiff'),'진입 전');
  strip.setAttribute('aria-label',idOf(i)+' 최대 횡G '+peak(rows[0][i])+', 직전 랩 '+peak(rows[1][i])+', '+$('cornerDiff').textContent+', 코너별 기록 열기');
  listPeaks(false);
 }
 strip.onclick=()=>showSheet(true);
 $('closeG').onclick=()=>showSheet(false);
 $('olderG').onclick=()=>{older=!older;listPeaks(false)};
 $('prevG').onclick=()=>{group--;listPeaks(false)};
 $('nextG').onclick=()=>{group++;listPeaks(false)};
 new ResizeObserver(()=>listPeaks(false)).observe(sheet);
 let ahead=false;
 function view(on){
  ahead=on;
  box.setAttribute('aria-pressed',String(on));
  $('ahead').hidden=!on;
  $('viewHint').textContent=on?'전체 보기':'전방 보기';
  mark();
 }
 box.onclick=()=>view(!ahead);
 function mark(){
  const fix=live?.index===selected?live:null;
  const title=tracks[selected].name+(ahead?' 전방 코스, 전체 보기':' 전체 코스, 전방 보기');
  box.setAttribute('aria-label',title);
  if(ahead&&visible()&&!document.hidden)Approach.update(tracks[selected],fix);
  else Approach.stop();
  if(!map)return;
  const {road,trail,dot,total,bend}=map;
  const zone=live?.index===selected&&focus>=0?tracks[selected].bends[focus]:null;
  bend.style.display=zone?'':'none';
  if(zone){
   const a=total*zone[0]/100000,b=total*zone[1]/100000;
   bend.setAttribute('stroke-dasharray','0 '+a+' '+(b-a)+' '+total);
  }
  const show=!!live&&live.index===selected;
  dot.style.display=show?'':'none';
  trail.style.display=show&&live.state==='timing'?'':'none';
  if(!show)return;
  map.marks.forEach((label,i)=>set(label,'S'+(live.reverse?2-i:i+1)));
  const length=total*live.position/100000,p=road.getPointAtLength(length);
  dot.setAttribute('transform','translate('+p.x+' '+p.y+')');
  trail.setAttribute('stroke-dasharray',live.reverse?'0 '+length+' '+(total-length)+' '+total:length+' '+total);
 }
 function tick(){
  if(!live)return;
  const elapsed=performance.now()-received;
  if(elapsed+live.age>=5000){present({state:'lost'});return}
  if(live.index===selected&&live.state==='timing'){
   const ms=live.ms+elapsed;
   $('lapTime').textContent=clock(ms);
   const a=live.crossings?.[0],b=live.crossings?.[1];
   if(b>0)current[3].textContent=split(ms-b);
   else if(a>0)current[2].textContent=split(ms-a);
   else current[1].textContent=split(ms);
  }
 }
 function present(data){
  adopt(data);
  const valid=['timing','line'].includes(data?.state)&&Number.isInteger(data.index)&&tracks[data.index]&&
   Number.isFinite(data.position)&&data.position>=0&&data.position<=100000&&data.age>=0&&data.age<5000;
  live=valid?data:null;
  received=performance.now();
  if(live&&!browsing&&selected!==live.index)pick(live.index);
  const different=live&&live.index!==selected,show=different?null:live,timing=show?.state==='timing';
  $('followTrack').hidden=!different;
  $('lapStatus').textContent=different?'다른 코스':timing?'LAP '+live.lap:show?'출발선 대기':
   ({map:'코스 보기',wait:'GPS 수신 대기',lost:'GPS 끊김',away:'서킷 밖',expired:'연결 만료'})[data?.state]||'연결 대기';
  $('lapStatus').dataset.active=String(!!show);
  // Progress is relative to the start line in the direction of this lap.
  const position=$('lapPosition');
  position.hidden=!timing;
  position.textContent=timing?'현위치 '+((live.reverse?100000-live.position:live.position)/1000).toFixed(1)+'%':'';
  if(!timing)$('lapTime').textContent='—';
  if(live)lastHistory=live;
  else if(data?.state!=='lost')lastHistory=null;
  const records=lastHistory?.index===selected?lastHistory:null;
  history(records);running(timing?show:null);
  $('lapLast').textContent=clock(records?.last);
  const delta=timing&&Number.isFinite(live.delta)?live.delta:null;
  $('lapDelta').textContent=delta===null?'—':(delta>0?'+':'')+(delta/1000).toFixed(3);
  $('lapDelta').style.color=delta===null?'':delta<=0?'#5cf1c2':'#ff687a';
  $('lapPrediction').textContent=clock(delta!==null&&live.best>0?live.best+delta:-1);
  const speed=timing?live.speedGap:null;
  $('lapSpeedGap').textContent=speed==null?'—':(speed>=0?'+':'')+speed;
  $('lapSpeedGap').style.color=speed==null?'':speed>=0?'#5cf1c2':'#ff687a';
  $('lapTop').textContent=show?(show.top??'—')+' / '+(show.lastTop??'—')+' km/h':'';
  corners(timing?show:null);mark();tick();
 }
 function refresh(){
  if(!live){history(null);return}
  const elapsed=performance.now()-received;
  present({...live,age:live.age+elapsed,ms:live.ms+elapsed});
 }
 $('followTrack').onclick=()=>{view(false);browsing=false;refresh()};
 function watch(event){
  const on=event?.type!=='pagehide'&&visible()&&!document.hidden;
  // Keep the car GPS subscription alive on an open road, without applying lap data.
  const driving=board.dataset.view==='drives';
  if(on&&task&&task.driving!==driving)watch({type:'pagehide'});
  if(on===!!task)return;
  if(!on){
   view(false);
   choices(false);
   task.abort?.abort();clearInterval(task.clock);clearTimeout(task.next);task=null;
   present({state:'wait'});return;
  }
  if(portable&&!CarLink.connected()){task={driving};present({state:'map'});return}
  const run=task={driving,clock:driving?null:setInterval(tick,50)};
  async function read(){
   run.abort=new AbortController();
   let data;
   try{
    // PREVIEW_CIRCUIT
    if(!preview){
     const response=await readCircuit(run.abort);
     data=response==='EXPIRED'?{state:'expired'}:JSON.parse(response);
    }
   }catch{}
   if(task!==run)return;
   if(driving){run.next=setTimeout(read,2000);return}
   present(data);
   // Match the animation interval only while following a live forward view.
   const following=ahead&&sheet.hidden&&live?.index===selected;
   run.next=setTimeout(read,following?Approach.interval:800);
  }
  read();
 }
 function render(){
  const w=box.clientWidth,h=box.clientHeight;
  if(w<10||h<10||board.hidden)return;
  const track=tracks[selected],r=Math.min(17,Math.min(w,h)*.045,Math.max(7,Math.min(w,h)*.029)),pad=r*2.25;
  const {pts,angle,scale}=fit(track,w-pad*2,h-pad*2);
  svg.setAttribute('viewBox','0 0 '+w+' '+h);
  svg.setAttribute('aria-label',track.name+' 코스 · '+track.meters+' m');
  svg.replaceChildren();
  const g=shape(svg,'g',{transform:'translate('+pad+' '+pad+')','stroke-linejoin':'round','stroke-linecap':'round'});
  const d=pathOf(pts,track.sprint);
  const stroke=(color,width,shift=0)=>shape(g,'path',{d,fill:'none',stroke:color,'stroke-width':width,transform:'translate(0 '+shift+')'});
  stroke('#010911',r*1.65,3);
  stroke('#396983',r*1.56);
  stroke('#0d2538',r*1.35);
  const road=stroke('#c0e8ff',r*.74);
  stroke('#82d4ff',r*.36);
  const total=road.getTotalLength(),trail=stroke('#4df0bf',r*.68);
  const bend=stroke('#ffc27b',r*.74);
  bend.setAttribute('stroke-linecap','butt');
  // 기록 → 분석: where the chosen lap gained (green) or lost (red) against the reference, as fractions of the road
  if(painted)for(const [a,b,color] of painted){
   let dd='';
   for(let k=0;k<=6;k++){const p=road.getPointAtLength(Math.min(1,a+(b-a)*k/6)*total);dd+=(k?'L':'M')+p.x.toFixed(1)+' '+p.y.toFixed(1)}
   shape(g,'path',{d:dd,fill:'none',stroke:color,'stroke-width':r*.74,'stroke-linecap':'butt'});
  }
  // S1 and S2 mark the ends of those sectors. The chequered line ends S3.
  const reverse=live?.index===selected&&live.reverse;
  const marks=track.gates.map((gate,i)=>{
   const pos=road.getPointAtLength(gate*total/100000);
   const tag=shape(g,'g',{transform:'translate('+pos.x+' '+pos.y+')'});
   const size=Math.min(17,Math.max(8,r*1.16));
   shape(tag,'circle',{r:size,fill:'#14263b',stroke:'#ffc978','stroke-width':1.6});
   const label=shape(tag,'text',{'text-anchor':'middle',y:size*.32,fill:'#ffdb9b','font-size':size*.88,'font-family':'Chakra,sans-serif','font-weight':700});
   label.textContent='S'+(reverse?2-i:i+1);
   return label;
  });
  const [x,y]=pts[0],f=road.getPointAtLength(7);
  const flag=shape(g,'g',{transform:'translate('+x+' '+y+') rotate('+Math.atan2(f.y-y,f.x-x)*180/Math.PI+')'});
  shape(flag,'rect',{x:-r*.51,y:-r*1.35,width:r*1.02,height:r*2.7,rx:1.8,fill:'#ff405c'});
  const q=r*.46;
  for(let i=0;i<8;i++)shape(flag,'rect',{x:(i%2-1)*q,y:(Math.floor(i/2)-2)*q,width:q,height:q,fill:[0,3,4,7].includes(i)?'#081422':'#fff'});
  const dot=shape(g,'g',{id:'carPosition','aria-label':'차량 위치'});
  const radius=Math.max(5,r*.94);
  shape(dot,'circle',{r:radius*2.05,fill:'#ff405c',opacity:.30});
  shape(dot,'circle',{r:radius,fill:'#ff354e',stroke:'#fff','stroke-width':Math.max(2,r*.24)});
  map={road,total,trail,dot,marks,bend};mark();
  if(h<145||w<210)return;
  // Leave the racing line and the position marker clear on narrow maps.
  const corner=[28,w-28].find(cx=>!pts.some(([x,y])=>Math.hypot(x+pad-cx,y+pad-30)<28+radius*2));
  if(corner!==undefined){
   const compass=shape(svg,'g',{transform:'translate('+corner+' 30) rotate('+angle+')'});
   shape(compass,'path',{d:'M0 -12L6 9 0 5 -6 9Z',fill:'#849cb5'});
   shape(compass,'text',{'text-anchor':'middle',y:-15,fill:'#a2bacb','font-size':10}).textContent='N';
  }
  // Keep labels out of the track even for wide circuits with a low left turn.
  if(pts.some(([x,y])=>x+pad<110&&y+pad>h-40))return;
  const meters=scale>1?50:scale>.42?100:200,x0=16,x1=x0+scale*meters;
  shape(svg,'path',{d:'M'+x0+' '+(h-10)+'v4H'+x1+'v-4',stroke:'#7897ad',fill:'none'});
  shape(svg,'text',{x:x0,y:h-15,fill:'#9cb3c5','font-size':10}).textContent=meters+' m';
 }
 function pick(index){
  selected=index;
  const t=tracks[index];
  $('sectorSource').textContent=t.id==='kic'?'KIC 구간 지도':t.id==='inje'?'AC 섹터':t.id==='taebaek'||t.id==='kic_permanent'?'코너 기준 구간':'가상 3분할';
  $('trackMarks').textContent=(t.estimate?'출발선 추정':'출발선')+' · S3';
  $('trackName').textContent=t.name;$('trackLength').textContent=(t.meters/1000).toFixed(3);
  choices(false);
  [...$('trackChoices').children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===index)));
  try{localStorage.setItem(key,t.id)}catch{}
  render();
 }
 tracks.forEach((track,i)=>{
  const b=node('button',''),pic=shape(b,'svg',{viewBox:'-6 -6 172 102','aria-hidden':'true'});
  shape(pic,'path',{d:pathOf(fit(track,160,90).pts),stroke:'currentColor','stroke-linejoin':'round','stroke-width':3,fill:'none'});
  b.append(node('b','',track.name),node('span','',(track.meters/1000).toFixed(3)+' km'));
  b.onclick=()=>{
   view(false);browsing=i!==live?.index;pick(i);
   refresh();
  };$('trackChoices').append(b);
 });
 function choices(open){
  if(open&&ahead)view(false);
  $('trackChoices').hidden=!open;
  $('selectTrack').setAttribute('aria-expanded',String(open));
  box.disabled=open||!sheet.hidden;
  strip.style.visibility=open?'hidden':'';
 }
 $('selectTrack').onclick=()=>choices($('trackChoices').hidden);
 pick(selected);new ResizeObserver(render).observe(box);
 function visible(){return !$('race').hidden}
 document.addEventListener('visibilitychange',watch);
 window.addEventListener('pageshow',watch);
 window.addEventListener('pagehide',watch);
 function paint(segments){painted=segments;render()}
 return {visible,watch,fit,paint,track:()=>tracks[selected],names:()=>Object.fromEntries(tracks.map(t=>[t.id,t.name]))};
})();
