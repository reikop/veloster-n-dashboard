'use strict';
// CircuitData geometry © OpenStreetMap contributors, ODbL 1.0.
// The vehicle feed contains no GPS. Never integrate speed into a fictitious position.
const Circuit=(()=>{
 const tracks=__TRACKS__;
 const board=$('trackBoard'),box=$('trackPlot'),svg=$('course'),key='vn.circuit';
 let selected=0;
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
 const pathOf=pts=>'M'+pts.map(p=>p.map(n=>n.toFixed(1)).join(',')).join('L')+'Z';
 function render(){
  const w=box.clientWidth,h=box.clientHeight;
  if(!w||!h||board.hidden)return;
  const track=tracks[selected],r=Math.max(10,Math.min(17,Math.min(w,h)*.029)),pad=r*2.25;
  const {pts,angle,scale}=fit(track,w-pad*2,h-pad*2);
  svg.setAttribute('viewBox','0 0 '+w+' '+h);
  svg.setAttribute('aria-label',track.name+' 코스 · '+track.meters+' m');
  svg.replaceChildren();
  const g=shape(svg,'g',{transform:'translate('+pad+' '+pad+')','stroke-linejoin':'round','stroke-linecap':'round'});
  const d=pathOf(pts);
  const stroke=(color,width,shift=0)=>shape(g,'path',{d,fill:'none',stroke:color,'stroke-width':width,transform:'translate(0 '+shift+')'});
  stroke('#010911',r*1.65,3);
  stroke('#396983',r*1.56);
  stroke('#0d2538',r*1.35);
  const road=stroke('#c0e8ff',r*.74);
  stroke('#82d4ff',r*.36);
  const total=road.getTotalLength();
  for(let m=1000;m<track.meters-150;m+=1000){
   const pos=road.getPointAtLength(m*total/track.meters);
   const tag=shape(g,'g',{transform:'translate('+pos.x+' '+pos.y+')'});
   shape(tag,'circle',{r:r*.86,fill:'#112537',stroke:'#d5f2ff','stroke-width':1.4});
   shape(tag,'text',{'text-anchor':'middle',y:r*.34,fill:'#effaff','font-size':r*1.02,'font-family':'Chakra,sans-serif','font-weight':700}).textContent=m/1000;
  }
  const [x,y]=pts[0],f=road.getPointAtLength(7);
  const flag=shape(g,'g',{transform:'translate('+x+' '+y+') rotate('+Math.atan2(f.y-y,f.x-x)*180/Math.PI+')'});
  shape(flag,'rect',{x:-r*.51,y:-r*1.35,width:r*1.02,height:r*2.7,rx:1.8,fill:'#ff405c'});
  const q=r*.46;
  for(let i=0;i<8;i++)shape(flag,'rect',{x:(i%2-1)*q,y:(Math.floor(i/2)-2)*q,width:q,height:q,fill:[0,3,4,7].includes(i)?'#081422':'#fff'});
  const compass=shape(svg,'g',{transform:'translate(28 30) rotate('+angle+')'});
  shape(compass,'path',{d:'M0 -12L6 9 0 5 -6 9Z',fill:'#849cb5'});
  shape(compass,'text',{'text-anchor':'middle',y:-15,fill:'#a2bacb','font-size':10}).textContent='N';
  const meters=scale>1?50:scale>.42?100:200,x0=16,x1=x0+scale*meters;
  shape(svg,'path',{d:'M'+x0+' '+(h-10)+'v4H'+x1+'v-4',stroke:'#7897ad',fill:'none'});
  shape(svg,'text',{x:x0,y:h-15,fill:'#9cb3c5','font-size':10}).textContent=meters+' m';
 }
 function pick(index){
  selected=index;
  const t=tracks[index];
  $('trackName').textContent=t.name;$('trackLength').textContent=(t.meters/1000).toFixed(3);
  $('trackMarks').textContent=(t.estimate?'출발선 추정':'출발선')+'  ·  1 km 간격';
  $('trackChoices').hidden=true;$('selectTrack').setAttribute('aria-expanded','false');
  [...$('trackChoices').children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===index)));
  try{localStorage.setItem(key,t.id)}catch{}
  render();
 }
 tracks.forEach((track,i)=>{
  const b=node('button',''),pic=shape(b,'svg',{viewBox:'-6 -6 172 102','aria-hidden':'true'});
  shape(pic,'path',{d:pathOf(fit(track,160,90).pts),stroke:'currentColor','stroke-linejoin':'round','stroke-width':3,fill:'none'});
  b.append(node('b','',track.name),node('span','',(track.meters/1000).toFixed(3)+' km'));
  b.onclick=()=>pick(i);$('trackChoices').append(b);
 });
 $('selectTrack').onclick=()=>{
  $('trackChoices').hidden=!$('trackChoices').hidden;
  $('selectTrack').setAttribute('aria-expanded',String(!$('trackChoices').hidden));
 };
 pick(selected);new ResizeObserver(render).observe(box);
 const dials=[['부스트 (계산)',3,'bar',2,'#ffbb70'],['스로틀',6,'%',100,'#58e0bd'],['오일 온도',4,'°C',150,'#9cbdff'],['냉각수 온도',5,'°C',130,'#78d9fa']].map(([name,i,unit,max,color])=>{
  const tile=node('div','auxDial');tile.style.setProperty('--tint',color);
  const svg=shape(tile,'svg',{viewBox:'0 0 138 120','aria-hidden':'true',fill:'none'});
  const d='M25.16 107.84 A62 62 0 1 1 112.84 107.84';
  shape(svg,'path',{d,stroke:'#263b50','stroke-width':6});
  const arc=shape(svg,'path',{d,stroke:color,'stroke-width':6,pathLength:100,'stroke-dasharray':'0 100'});
  for(let j=0;j<=24;j++){
   const a=(135+j*270/24)*Math.PI/180,r=j%4?51:47;
   shape(svg,'line',{x1:69+r*Math.cos(a),y1:60+r*Math.sin(a),x2:69+55*Math.cos(a),y2:64+55*Math.sin(a),stroke:j%4?'#3e556e':'#89a3ba','stroke-width':1.4});
  }
  const num=node('b','','—'),legend=node('div','');
  legend.append(node('span','',name),num,node('small','',unit));tile.append(legend);$('aux').append(tile);
  return {i,num,arc,max};
 });
 const showTrack=on=>{
  $('instrument').dataset.layout=on?'track':'faces';
  $('mapMode').setAttribute('aria-pressed',String(on));$('dialMode').setAttribute('aria-pressed',String(!on));
 };
 $('mapMode').onclick=()=>showTrack(true);$('dialMode').onclick=()=>showTrack(false);
 const width=matchMedia('(min-width:600px) and (min-height:500px)');
 function visible(){return width.matches&&$('instrument').dataset.layout==='track'}
 function update(v,fmt){
  for(const [key,i] of [['trackSpeed',0],['trackGear',2],['trackRpm',1]])if($(key).textContent!==fmt(i))$(key).textContent=fmt(i);
  $('rpmRail').firstElementChild.style.clipPath='inset(0 '+(100-Math.min(100,Math.max(0,(v[1]||0)/80)))+'% 0 0)';
  for(const {i,num,arc,max} of dials){
   if(num.textContent===fmt(i))continue;
   num.textContent=fmt(i);arc.setAttribute('stroke-dasharray',Math.max(0,Math.min(100,100*v[i]/max))+' 100');
  }
 }
 return {visible,update};
})();
