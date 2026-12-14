'use strict';
// Portrait ports of the dashboard renderers. Array order matches Readings.line.
// Values that aren't shared over PAN (brakes, TPMS, steering, etc.) have no tile.
const Instruments=(()=>{
 const canvas=$('meters'),c=canvas.getContext('2d');
 const white='#e3eff6',ice='#a4d9ef',mint='#4de9c0',muted='#8fa9bb',line='#253d4c',red='#ff4552',gold='#ffb23e';
 const labels=['차량 속도','엔진 회전수','기어','부스트 (계산)','오일 온도','냉각수 온도','스로틀'];
 const units=['km/h','rpm','','bar','°C','°C','%'],limits=[300,8000,6,2,150,130,100];
 const rad=Math.PI/180,empty=()=>Array(7).fill(null);
 let values=empty(),samples=[],minutes=1,current=0,active=false;
 const fmt=i=>values[i]==null?'—':values[i].toFixed(i===3?2:0);
 const ratio=(n,d)=>Math.min(1,Math.max(0,(n||0)/d));
 const fill=(x,y,w,h,color)=>{c.fillStyle=color;c.fillRect(x,y,w,h)};
 function path(points,color,width=1,solid=false){
  c.beginPath();points.forEach(([x,y],i)=>i?c.lineTo(x,y):c.moveTo(x,y));
  if(solid){c.closePath();c.fillStyle=color;c.fill()}
  else{c.lineWidth=width;c.strokeStyle=color;c.stroke()}
 }
 const stroke=(x,y,a,b,color,w=1)=>path([[x,y],[a,b]],color,w);
 function arc(x,y,r,start,sweep,color,width){
  if(sweep<=0)return;
  c.beginPath();c.arc(x,y,r,start*rad,(start+sweep)*rad);
  if(width){c.strokeStyle=color;c.lineWidth=width;c.stroke()}
  else{c.fillStyle=color;c.fill()}
 }
 const dot=(x,y,r,color)=>arc(x,y,r,0,360,color);
 const polar=(x,y,r,a)=>[x+r*Math.cos(a*rad),y+r*Math.sin(a*rad)];
 function label(str,x,y,size,color=white,align='center',max=340){
  c.fillStyle=color;c.font='700 '+size+'px Chakra, -apple-system, sans-serif';
  c.textAlign=align;c.textBaseline='middle';c.fillText(str,x,y,max);
 }
 function panel(x,y,w,h,color='#101e2a',edge=line,cut=8){
  const p=[[x+cut,y],[x+w,y],[x+w,y+h-cut],[x+w-cut,y+h],[x,y+h],[x,y+cut],[x+cut,y]];
  path(p,color,1,true);path(p,edge);
 }
 function ticks(x,y,r,start,span,n,major,color,lit){
  for(let i=0;i<=n;i++){
   const a=start+span*i/n,m=i%major===0;
   stroke(...polar(x,y,r,a),...polar(x,y,r-(m?8:4),a),lit?.(i)||color,m?1.6:.8);
  }
 }
 function bars(x,y,w,h,n,f,color,off='#223341'){
  const step=w/n;
  for(let j=0;j<n;j++)fill(x+j*step,y,step*.76,h,j<Math.round(f*n)?color:off);
 }
 function metric(i,x,y,w,h,color=ice){
  panel(x,y,w,h);label(labels[i],x+12,y+17,12,color,'left');
  label(fmt(i),x+11,y+h*.57,Math.min(h*.4,41),white,'left',w-54);
  label(units[i],x+w-12,y+h*.62,12,muted,'right');
  fill(x+12,y+h-12,w-24,2,line);fill(x+12,y+h-12,(w-24)*ratio(values[i],limits[i]),2,color);
 }
 // PitRenderer: speed/gear, stepped LED tach, two rows of telemetry.
 function overview(){
  panel(2,2,340,146,'#182d38','#354c55',15);
  stroke(15,26,22,12,ice,3);stroke(21,26,28,12,red,3);
  label('SPEED',108,24,13,muted);label(fmt(0),108,77,87,white,'center',185);label('km/h',108,132,13,muted);
  panel(216,9,118,132,'#05111a','#48606d',12);
  label('GEAR',275,27,13,ice);label(fmt(2),275,88,86,ice);
  fill(2,154,340,120,'#0d1b25');label('RPM',15,180,14,ice,'left');label(fmt(1),327,181,42,white,'right');
  for(let j=0;j<80;j++){
   const x=15+j*3.9,top=224-Math.min(23,j*.55);
   stroke(x,246,x+4,top,j<Math.round(values[1]/100)?(j>=60?red:ice):(j>=60?'#48202b':'#263845'),2.7);
  }
  for(let j=0;j<=8;j++)label(j,16+j*39,260,11,j>=6?red:muted);
  [4,5,6,3].forEach((i,k)=>metric(i,2+k%2*173,281+Math.floor(k/2)*111,167,104,k===3?gold:ice));
 }
 // GaugeRenderer keeps its three needles followed by three numeric meters.
 function gauges(){
  [1,0,6].forEach((i,k)=>{
   const x=85+k%2*174,y=86+Math.floor(k/2)*169,r=69;
   label(labels[i],x,y-80,12);dot(x,y,r,'#071520');
   arc(x,y,r,133,274,line,4);arc(x,y,r,133,274*ratio(values[i],limits[i]),ice,4);
   ticks(x,y,63,133,274,40,5,muted);
   if(values[i]!=null){
    const a=133+274*ratio(values[i],limits[i]);
    stroke(...polar(x,y,38,a),...polar(x,y,69,a),red,3);
   }
   label(fmt(i),x,y,34,white,'center',94);label(units[i],x,y+32,12,muted);
   label(0,x-49,y+53,10,muted);label(limits[i],x+49,y+53,10,muted);
  });
  [4,5,3].forEach((i,k)=>{
   const x=k===1?2:176,y=k===0?170:339;
   panel(x,y,166,158);label(labels[i],x+83,y+24,14);
   fill(x+13,y+41,140,2,line);fill(x+13,y+41,140*ratio(values[i],limits[i]),2,ice);
   label(fmt(i),x+83,y+86,51);label(units[i],x+83,y+131,14,ice);
  });
 }
 // GraphRenderer. The third trace uses throttle since steering isn't on PAN.
 function graphs(){
  const now=performance.now(),windowMs=minutes*60000;
  [4,5,6].forEach((i,k)=>{
   const y=2+k*168,color=[ice,mint,gold][k];
   panel(2,y,340,155);label(labels[i],16,y+23,14,color,'left');
   label(fmt(i),289,y+22,27,white,'right');label(units[i],299,y+24,12,color,'left');
   const visible=samples.filter(p=>now-p.t<windowMs),range=visible.map(p=>p.v[i]).filter(Number.isFinite);
   const low=i===6||!range.length?0:Math.min(...range)-1,high=i===6||!range.length?100:Math.max(...range)+1;
   fill(39,y+47,290,81,'#07131b');
   for(let j=0;j<3;j++){
    stroke(39,y+47+40*j,329,y+47+40*j,line,.7);
    label(Math.round(high-(high-low)*j/2),32,y+47+40*j,10,muted,'right');
   }
   let last;
   c.beginPath();c.lineWidth=2;c.strokeStyle=color;
   for(const p of visible){
    if(p.v[i]==null){last=null;continue}
    const pt=[329-290*(now-p.t)/windowMs,y+127-80*(p.v[i]-low)/(high-low)];
    if(last&&p.t-last.t<1500)c.lineTo(...pt);else c.moveTo(...pt);
    last={pt,t:p.t};
   }
   c.stroke();
   if(last&&now-last.t<1500){c.shadowBlur=7;c.shadowColor=color;dot(...last.pt,3,color);c.shadowBlur=0}
   label('−'+minutes+'분',39,y+141,10,muted,'left');label('지금',329,y+141,10,muted,'right');
  });
 }
 // PerformanceRenderer: same paired lenses, centre gear and clipped corners.
 function performanceFace(){
  label('N',8,19,24,white,'left');stroke(22,26,32,11,red,4);label('PERFORMANCE',41,19,15,white,'left');
  label('VELOSTER N',336,20,11,muted,'right');
  [1,0].forEach((i,k)=>{
   const x=79+k*186,y=132,col=k?mint:ice,f=ratio(values[i],limits[i]);
   dot(x,y,76,'#0c1b25');arc(x,y,74,127,286,line,2);arc(x,y,69,127,286,'#203440',5);
   arc(x,y,69,127,f*286,col,5);ticks(x,y,63,127,286,40,5,muted);
   label(k?'SPEED':'ENGINE',x,y-27,10,col);label(i===1&&values[i]!=null?values[i].toLocaleString('en-US'):fmt(i),x,y+2,k?40:29,white,'center',98);
   label(units[i],x,y+32,11,muted);
  });
  panel(138,166,68,79,ice,ice,13);label('GEAR',172,181,11,'#071824');label(fmt(2),172,214,56,'#071824');
  [5,4].forEach((i,k)=>{
   const x=3+214*k;label(labels[i],x+63,213,12,muted);label(fmt(i)+' °C',x+63,243,21);
   fill(x,264,124,3,line);fill(x,264,124*ratio(values[i],limits[i]),3,ice);
  });
  [6,3].forEach((i,k)=>{
   const y=295+106*k;
   panel(2,y,340,97,'#122631');
   label(labels[i],16,y+24,14,muted,'left');label(fmt(i),280,y+36,44,white,'right');label(units[i],293,y+42,13,ice,'left');
   bars(16,y+69,314,12,48,ratio(values[i],limits[i]),k?ice:mint,'#27404c');
  });
 }
 function night(){
  const x=172,y=160,r=145,f=ratio(values[0],300);
  fill(0,0,344,500,'#000');
  c.shadowBlur=28;c.shadowColor='#4aabff';arc(x,y,r,134,272,'#162d3e',6);
  c.shadowBlur=10;arc(x,y,r,134,272*f,ice,3);if(values[0]!=null)dot(...polar(x,y,r,134+272*f),3.2,ice);c.shadowBlur=0;
  ticks(x,y,r-6,134,272,48,6,'#213d4c',i=>i/48<=f?ice:null);
  label(fmt(0),x,153,109,'#b1c4d0','center',235);label('km/h',x,218,16,muted);
  [2,1].forEach((i,k)=>{
   const a=84+k*176;
   arc(a,341,65,29,302,'#1a3442',1);arc(a,341,65,252,36,ice,1.3);
   label(fmt(i),a,333,k?36:55,ice);label(k?'RPM':'GEAR',a,371,12,muted);
  });
  [4,5].forEach((i,k)=>{
   const a=9+k*176;label(k?'냉각수':'오일',a,460,13,muted,'left');label(fmt(i)+' °C',a+148,460,17,'#adcddd','right');
   fill(a,477,148,2,'#203742');fill(a,477,148*ratio(values[i],limits[i]),2,'#83b4ce');
  });
 }
 function lights(n,y,spacing,r){
  const on=Math.max(0,Math.floor((values[1]-4500)/100)+1);
  for(let j=0;j<n;j++){
   const x=172+(j-(n-1)/2)*spacing,col=j<n/3?'#14fc74':j<2*n/3?red:'#588cff';
   dot(x,y,r+1,'#3c474d');dot(x,y,r,'#070c12');
   const lens=c.createRadialGradient(x-.26*r,y-.34*r,0,x,y,r*.9);
   lens.addColorStop(0,'#ffffff');lens.addColorStop(.5,j<on?col:'#303940');lens.addColorStop(1,'#050a0e');
   if(j<on){c.shadowColor=col;c.shadowBlur=13;dot(x,y,r,col)}
   dot(x,y,r*.88,lens);c.shadowBlur=0;
  }
 }
 function tacho(){
  lights(12,24,24,7);
  const x=172,y=215;
  dot(x,y,165,'#07111b');arc(x,y,162,135,270,'#25313c',1.4);
  ticks(x,y,155,135,270,80,5,'#94a5b1',i=>i>=70?red:null);
  arc(x,y,144,371.25,33.75,'#da271d',5);
  for(let i=0;i<=8;i++)label(i,...polar(x,y,126,135+i*33.75),22,i>=7?red:white);
  label('x1000 rpm',x,115,11,muted);
  dot(x,y,84,'#030911');arc(x,y,84,0,360,'#344957',2);
  if(values[1]!=null){
   const a=135+270*ratio(values[1],8000);
   arc(x,y,79,135,a-135,ice,3);
   path([polar(x,y,80,a-2),polar(x,y,149,a),polar(x,y,80,a+2)],'#ff773a',1,true);
  }
  label('GEAR',x,164,11,muted);label(fmt(2),x,215,79);label(fmt(1),x,268,23);
  panel(105,312,134,73,'#0b141d','#2e404e',16);label(fmt(0),172,342,54);label('km/h',172,374,12,muted);
  [4,5,6].forEach((i,k)=>{
   const a=58+k*114;
   label(labels[i],a,424,12,muted);label(fmt(i)+' '+units[i],a,454,23);
   bars(a-46,478,94,7,20,ratio(values[i],limits[i]),ice);
  });
 }
 // Preserve the bitmap's round buttons, screw heads and bezel. Only flat
 // stretches of the side rails and blank LCD are extended for portrait.
 function frame(id,ys,dy){
  const img=$(id);
  if(!img.naturalWidth)return;
  for(let j=1;j<ys.length;j++)
   c.drawImage(img,0,ys[j-1],800,ys[j]-ys[j-1],0,dy[j-1],344,dy[j]-dy[j-1]);
 }
 function formula(){
  fill(0,0,344,500,'#050709');
  frame('wheel',[0,75,79,160,164,203,207,285,289,428],[0,32,95,130,219,236,322,356,440,500]);
  lights(15,15,17,6.4);
  fill(46,36,252,424,'#050d18');fill(46,36,252,3,ice);
  label('GEAR',172,61,14,ice);label(fmt(2),172,139,154);
  bars(63,214,220,10,50,ratio(values[1],8000),ice);
  [0,1].forEach((i,k)=>{
   const x=109+126*k;
   label(fmt(i),x,263,i?38:49,white,'center',110);label(units[i],x,295,14,ice);
  });
  stroke(172,245,172,299,line);
  [6,3].forEach((i,k)=>{
   const x=55+124*k;
   label(k?'BOOST':'THR',x,321,11,ice,'left');
   label(fmt(i)+' '+units[i],x+111,321,13,white,'right');
   bars(x,338,111,17,22,ratio(values[i],limits[i]),k?ice:'#44ef83');
  });
  [4,5].forEach((i,k)=>{
   const x=49+125*k;fill(x,368,121,87,'#13222f');
   label(k?'COOLANT':'OIL',x+61,389,12,muted);label(fmt(i)+' °C',x+61,425,27);
   fill(x,452,121*ratio(values[i],limits[i]),3,ice);
  });
  label('N  CARBON',172,480,13,white);
 }
 // VfdCluster, teal panel: seven-segment figures, unlit cells, and 80 slashes.
 function digits(str,x,y,h,col){
  const width=h*.52,t=h*.078,half=h/2;
  function segment(x,y,dx,dy,on){
   const len=Math.hypot(dx,dy);
   c.save();c.translate(x,y);c.rotate(Math.atan2(dy,dx));
   path([[t*.17,0],[t*.72,-t/2],[len-t*.72,-t/2],[len-t*.17,0],[len-t*.72,t/2],[t*.72,t/2]],on?col:'#0a201c',1,true);
   c.restore();
  }
  c.save();c.translate(x,y);c.transform(1,0,-.075,1,.04*h,0);
  for(const digit of str){
   const mask=([63,6,91,79,102,109,125,7,127,111])[digit]??64;
   [[0,0,width,0],[width,0,0,half],[width,half,0,half],[0,h,width,0],[0,half,0,half],[0,0,0,half],[0,half,width,0]]
     .forEach((s,i)=>segment(...s,mask&(1<<i)));
   c.translate(h*.685,0);
  }
  c.restore();
 }
 function vfd(){
  const aqua='#4ff3d3',dim='#0f3029';
  frame('vfd',[0,87,326,428],[0,38,456,500]);
  const box=(x,y,w,h)=>panel(x,y,w,h,'#00110d',dim,5);
  box(21,36,302,89);label('RPM  ×  1000',30,49,10,gold,'left');
  for(let j=0;j<80;j++){
   const f=(j+.5)/80,x=29+3.48*j;
   stroke(x,101,x+6,101-(11+49*f*f),j<Math.round(values[1]/100)?(j>=70?red:aqua):(j>=70?'#30120f':'#092621'),2.45);
  }
  for(let i=0;i<=8;i++)label(i,30+i*35,114,10,i>=7?red:i>=4?gold:aqua);
  box(21,130,302,150);
  const speed=fmt(0);
  digits(speed,66+(3-speed.length)*67,151,98,aqua);
  label('KM / H',308,262,11,aqua,'right');
  box(21,285,86,108);box(112,285,211,108);
  label('GEAR',32,302,10,aqua,'left');digits(fmt(2),48,320,53,gold);
  const rpm=fmt(1);
  digits(rpm,132+(4-rpm.length)*33,301,48,gold);
  label('RPM',311,342,10,gold,'right');
  bars(124,363,187,10,40,ratio(values[0],240),aqua,dim);
  for(let j=0;j<=4;j++)label(j*60,127+44*j,383,9,aqua);
  [4,5,3].forEach((i,k)=>{
   const x=21+102*k;box(x,399,98,67);
   label(['OIL','COOLANT','BOOST'][k],x+8,412,10,aqua,'left');
   bars(x+8,424,82,9,16,ratio(values[i],limits[i]),aqua,dim);
   label(fmt(i)+' '+units[i],x+89,449,16,i===3?gold:aqua,'right');
  });
 }
 const faces=[['전체 조망',overview],['F1',formula],['게이지',gauges],['그래프',graphs],
              ['퍼포먼스',performanceFace],['타코',tacho],['나이트',night],['레트로 VFD',vfd]];
 const pref='vn.portrait.face';
 try{current=Math.max(0,faces.findIndex(([name])=>name===localStorage.getItem(pref)))}catch{}
 function draw(){
  if(!active||document.hidden)return;
  if(Circuit.visible()){Circuit.update(values,fmt);return}
  if(!$('faces').hidden)return;
  const d=Math.min(3,window.devicePixelRatio||1),w=Math.round(canvas.clientWidth*d),h=Math.round(canvas.clientHeight*d);
  if(!w||!h)return;
  if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h}
  const top=current===3?40*d:0,scale=Math.min(w/344,(h-top)/500);
  c.resetTransform();c.clearRect(0,0,w,h);
  c.setTransform(scale,0,0,scale,(w-344*scale)/2,top+(h-top-500*scale)/2);
  faces[current][1]();
  canvas.setAttribute('aria-label',faces[current][0]+' · '+labels.map((name,i)=>name+' '+fmt(i)+units[i]).join(', '));
 }
 function choose(i){
  current=(i+faces.length)%faces.length;
  $('faceTitle').textContent=faces[current][0];$('faceNumber').textContent='0'+(current+1)+' / 08';
  $('faces').hidden=true;$('face').setAttribute('aria-expanded','false');
  for(const list of [$('faces'),$('tabletFaces')])[...list.children].forEach((btn,j)=>btn.setAttribute('aria-pressed',String(current===j)));
  $('windowSize').hidden=current!==3;
  try{localStorage.setItem(pref,faces[current][0])}catch{}
  draw();
 }
 for(const list of [$('faces'),$('tabletFaces')])faces.forEach(([name],i)=>{
  const b=node('button','',name);b.prepend(node('span','','0'+(i+1)));
  b.onclick=()=>choose(i);list.append(b);
 });
 $('face').onclick=()=>{
  $('faces').hidden=!$('faces').hidden;
  $('face').setAttribute('aria-expanded',String(!$('faces').hidden));draw();
 };
 $('previousFace').onclick=()=>choose(current-1);$('nextFace').onclick=()=>choose(current+1);
 const periods=[...$('windowSize').children];
 periods.forEach((b,j)=>b.onclick=()=>{
  minutes=j?5:1;periods.forEach(el=>el.setAttribute('aria-pressed',String(el===b)));draw();
 });
 periods[0].click();choose(current);
 const resize=new ResizeObserver(draw);resize.observe(canvas);resize.observe($('trackBoard'));
 document.fonts.load('700 16px Chakra').then(draw);
 $('wheel').onload=$('vfd').onload=draw;
 // One active transport only. A lost/stalled socket drops stale data and
 // switches to authenticated GETs. Page visibility and tabs own its lifetime.
 let connection=null;
 function receive(v,transport){
  if(!Array.isArray(v)||v.length!==7||!v.every(x=>x===null||Number.isFinite(x)))v=empty();
  if(!Number.isInteger(v[2])||v[2]<1||v[2]>6)v[2]=null;
  const changed=v.some((n,i)=>values[i]!==n);
  values=v;
  const t=performance.now();
  if(!samples.length||t-samples[samples.length-1].t>=240){
   samples.push({t,v});while(samples[0].t<t-300000)samples.shift();
  }
  const msg=v.some(Number.isFinite)?transport+'  ·  부스트는 계산값입니다':'차량 신호 대기 중';
  if($('signal').textContent!==msg)$('signal').textContent=msg;
  if(changed||current===3)draw();
 }
 function stop(){
  const old=connection;connection=null;
  if(old){clearTimeout(old.timer);old.ws?.close();old.request?.abort()}
  values=empty();samples=[];
 }
 function start(){
  if(!active||document.hidden||connection)return;
  const link=connection={};$('signal').textContent='차량 신호 대기 중';draw();
  // PREVIEW_ONLY
  async function poll(){
   if(connection!==link)return;
   link.request=new AbortController();
   let data;
   try{data=JSON.parse(await gaugeSample(link.request))}catch{}
   if(connection!==link)return;
   receive(data,'실시간 · HTTP');
   link.timer=setTimeout(poll,data?250:1100);
  }
  function fallback(){
   if(connection!==link||link.request)return;
   clearTimeout(link.timer);link.ws?.close();receive(null);poll();
  }
  try{
   const ws=link.ws=liveSocket();
   ws.onclose=fallback;
   ws.onmessage=event=>{
    if(connection!==link||link.request)return;
    clearTimeout(link.timer);link.timer=setTimeout(fallback,1500);
    try{receive(JSON.parse(event.data),'실시간 · PAN')}catch{fallback()}
   };
   link.timer=setTimeout(fallback,2000);
  }catch{fallback()}
 }
 document.addEventListener('visibilitychange',()=>document.hidden?stop():start());
 window.addEventListener('pagehide',stop);window.addEventListener('pageshow',start);
 return {activate(on){active=on;if(on)start();else stop()}};
})();
