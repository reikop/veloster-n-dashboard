'use strict';
// Portrait ports of the dashboard renderers. Array order matches Readings.line.
const Instruments=(()=>{
 const canvas=$('meters'),c=canvas.getContext('2d');
 const white='#e3eff6',ice='#a4d9ef',mint='#4de9c0',muted='#8fa9bb',line='#253d4c',red='#ff4552',gold='#ffb23e';
 // Signal order is pinned by the host checks in webapp/tests.
 const labels=['차량 속도','엔진 회전수','기어','부스트 (계산)','오일 온도','냉각수 온도','스로틀',
  '브레이크 압력','조향각','횡가속','종가속','외기 온도','흡기 온도','배터리 전압','배터리 SOC','조향 속도',
  '출력 (계산)','토크 (계산)','앞 왼쪽 공기압','앞 오른쪽 공기압','뒤 왼쪽 공기압','뒤 오른쪽 공기압',
  'TCS','ESC','ABS','앞 왼쪽 휠','앞 오른쪽 휠','뒤 왼쪽 휠','뒤 오른쪽 휠'];
 const units=['km/h','rpm','','bar','°C','°C','%','bar','°','G','G','°C','°C','V','%','°/s',
  'PS','N·m','psi','psi','psi','psi','','','','km/h','km/h','km/h','km/h'];
 const limits=[300,8000,6,2.5,160,160,100,100,540,2,2,160,160,18,100,1020,350,500,60,60,60,60,1,1,1,300,300,300,300];
 const low=i=>i===8?-540:units[i]==='G'?-2:units[i]==='°C'?-40:0;
 const fraction=i=>values[i]==null?0:ratio(values[i]-low(i),limits[i]-low(i));
 const rad=Math.PI/180,empty=()=>Array(labels.length+3).fill(null);
 let values=empty(),samples=[],minutes=1,current=0,active=false;
 const fmt=i=>values[i]==null?'—':i===22||i===23?(values[i]?'OFF':'ON'):i===24?(values[i]?'WARN':'OK'):values[i].toFixed([3,9,10,13].includes(i)?2:[7,8].includes(i)?1:0);
 const target=()=>values[31]??6000;
 const configKey='vn.meters.1';
 const defaults={1:[4,5],2:[1,0,6,4,5,7,9,10,16,17,3,8],3:[4,5,8]};
 const choices={},styles=defaults[2].map((_,i)=>i<3?0:2);
 let dense=false;
 for(const i in defaults)choices[i]=defaults[i].slice();
 try{
  const saved=JSON.parse(localStorage.getItem(configKey)||'{}');
  for(const i in choices){
   const row=saved.choices?.[i];
   if(Array.isArray(row)&&row.length===choices[i].length&&row.every(k=>Number.isInteger(k)&&k>=0&&k<labels.length))choices[i]=row;
  }
  if(Array.isArray(saved.styles)&&saved.styles.length===12&&saved.styles.every(k=>[0,1,2].includes(k)))styles.splice(0,12,...saved.styles);
  dense=saved.dense===true;
  if(saved.minutes===5)minutes=5;
 }catch{}
 function save(){
  try{localStorage.setItem(configKey,JSON.stringify({choices,styles,dense,minutes}))}catch{}
 }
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
   stroke(x,246,x+4,top,j<Math.round(values[1]/100)?(j*100>=target()?red:ice):(j*100>=target()?'#48202b':'#263845'),2.7);
  }
  for(let j=0;j<=8;j++)label(j,16+j*39,260,11,j*1000>=target()?red:muted);
  // Match OverviewLayout's two pedal bars and grouped pressure/indicator cells.
  [6,7].forEach((i,k)=>{
   const x=3+173*k;panel(x,275,165,52);
   label(k?'브레이크':'스로틀',x+10,291,12,ice,'left');
   label(fmt(i)+' '+units[i],x+154,291,16,white,'right');
   bars(x+9,306,150,10,26,fraction(i),k?red:mint);
  });
  [4,5,12,11,8,16,17,3,9,10,13,14,15].forEach((i,k)=>{
   const x=3+k%5*69,y=333+Math.floor(k/5)*56;
   panel(x,y,64,52);
   label(labels[i].replace(' (계산)',''),x+32,y+12,11,muted,'center',60);
   label(fmt(i),x+32,y+29,18,k>9?mint:white,'center',61);
   label(units[i],x+32,y+45,10,ice);
  });
  panel(210,445,64,52);label('TPMS · psi',242,457,10,muted);
  pressures(226,474,31,15,13);
  panel(279,445,64,52);
  [22,23,24].forEach((i,k)=>{
   label(labels[i],287,456+k*15,11,muted,'left');
   label(fmt(i),338,456+k*15,10,values[i]?gold:ice,'right',27);
  });
 }
 function pressures(x,y,dx,dy,size){
  for(let k=0;k<4;k++){
   const i=18+k;
   label(fmt(i),x+k%2*dx,y+Math.floor(k/2)*dy,size,values[i]!=null&&values[i]<30?gold:white);
  }
 }
 function gauges(){
  const cols=dense?3:2,w=344/cols,h=500/(dense?4:3);
  choices[2].slice(0,dense?12:6).forEach((i,k)=>{
   const left=k%cols*w,top=Math.floor(k/cols)*h,x=left+w/2,y=top+h*.54,r=dense?48:66;
   const f=fraction(i),style=styles[k];
   panel(left+2,top+2,w-5,h-6,style===0?'#091621':'#101e2a');
   label(labels[i],x,top+15,dense?11:13,ice,'center',w-14);
   if(style===0){
    arc(x,y,r,133,274,line,4);arc(x,y,r,133,274*f,ice,4);
    ticks(x,y,r-6,133,274,40,5,muted);
    if(values[i]!=null){
     const a=133+274*f;
     stroke(...polar(x,y,r*.60,a),...polar(x,y,r,a),red,3);
    }
    label(low(i),x-r*.66,y+r*.77,10,muted);label(limits[i],x+r*.66,y+r*.77,10,muted);
   }else if(style===1)bars(left+12,top+h-26,w-24,10,24,f,ice);
   label(fmt(i),x,y-5,style===0?(dense?23:34):(dense?34:47),white,'center',style===0?r*1.31:w-18);
   label(units[i],x,y+(dense?17:24),12,muted);
  });
 }
 function graphs(){
  const now=performance.now(),windowMs=minutes*60000;
  const visible=samples.filter(p=>now-p.t<windowMs);
  choices[3].forEach((i,k)=>{
   const y=2+k*168,color=[ice,mint,gold][k];
   panel(2,y,340,155);label(labels[i],16,y+23,14,color,'left');
   label(fmt(i),289,y+22,27,white,'right');label(units[i],299,y+24,12,color,'left');
   const range=visible.map(p=>p.v[i]).filter(Number.isFinite);
   if(range.length&&[8,9,10].includes(i))range.push(0);
   const min=range.length?Math.min(...range):low(i),max=range.length?Math.max(...range):limits[i];
   const margin=Math.max(({1:50,3:.05,8:5,9:.05,10:.05,13:.1})[i]??1,(max-min)*.12);
   const lower=range.length?min-margin:min,high=range.length?max+margin:max;
   fill(39,y+47,290,81,'#07131b');
   for(let j=0;j<3;j++){
    stroke(39,y+47+40*j,329,y+47+40*j,line,.7);
    label((high-(high-lower)*j/2).toFixed(margin<1?2:0),34,y+47+40*j,10,muted,'right',32);
   }
   let last;
   c.beginPath();c.lineWidth=2;c.strokeStyle=color;
   for(const p of visible){
    if(p.v[i]==null){last=null;continue}
    const pt=[329-290*(now-p.t)/windowMs,y+127-80*(p.v[i]-lower)/(high-lower)];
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
  label(fmt(13)+' V',336,20,15,ice,'right');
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
  [11,12].forEach((i,k)=>{
   const x=5+174*k;
   label(labels[i],x,287,12,muted,'left');label(fmt(i)+' °C',x+154,287,17,white,'right');
  });
  [6,7].forEach((i,k)=>{
   const x=2+k*173;panel(x,306,167,59);
   label(k?'브레이크':'스로틀',x+10,323,12,ice,'left');
   label(fmt(i)+' '+units[i],x+157,323,18,white,'right');
   bars(x+12,342,144,10,28,fraction(i),k?red:mint);
  });
  panel(2,373,167,124);label('TPMS · psi',13,390,12,ice,'left');
  label('앞',86,420,11,muted);label('뒤',86,453,11,muted);
  pressures(41,420,90,33,24);
  label('조향각',13,480,12,ice,'left');label(fmt(8)+'°',156,480,18,white,'right');
  panel(175,373,167,124);label('G FORCE',187,390,12,ice,'left');
  const cx=224,cy=448;
  arc(cx,cy,34,0,360,line,2);arc(cx,cy,18,0,360,line,1);
  stroke(cx-34,cy,cx+34,cy,line);stroke(cx,cy-34,cx,cy+34,line);
  if(values[9]!=null&&values[10]!=null){
   const f=30/Math.max(1,Math.hypot(values[9],values[10]));
   dot(cx+f*values[9],cy+f*values[10],4,mint);
  }
  [9,10].forEach((i,k)=>{
   label(labels[i],327,412+42*k,11,muted,'right');
   label(fmt(i)+' G',327,431+42*k,17,white,'right',66);
  });
 }
 function night(){
  const x=172,y=160,r=145,f=ratio(values[1],8000),tint=values[1]>=6250?gold:ice;
  fill(0,0,344,500,'#000');
  c.shadowBlur=28;c.shadowColor='#4aabff';arc(x,y,r,134,272,'#162d3e',6);
  c.shadowBlur=10;arc(x,y,r,134,272*f,tint,3);if(values[1]!=null)dot(...polar(x,y,r,134+272*f),3.2,tint);c.shadowBlur=0;
  ticks(x,y,r-6,134,272,48,6,'#213d4c',i=>f>0&&i/48<=f?tint:null);
  label(fmt(0),x,153,109,'#b1c4d0','center',235);label('km/h',x,218,16,muted);
  const warning=values.slice(18,22).some(p=>p!=null&&p<30)?'타이어 공기압 낮음':values[5]>=110?'냉각수 과열':'';
  label(warning||fmt(13)+' V',172,252,16,warning?gold:muted);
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
  const shift=values[30]===1;
  const on=n===15?(values[29]||0):Math.round(n*ratio(values[1]-target()+1000,1000));
  for(let j=0;j<n;j++){
   const x=172+(j-(n-1)/2)*spacing,col=shift?'#76e7ff':j<n/3?'#14fc74':j<2*n/3?red:'#588cff';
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
  ticks(x,y,155,135,270,80,5,'#94a5b1',i=>i*100>=6750?red:null);
  arc(x,y,144,362.8,42.2,'#da271d',5);
  const shiftAngle=135+target()*270/8000;
  stroke(...polar(x,y,142,shiftAngle),...polar(x,y,161,shiftAngle),mint,4);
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
  [4,5,12,3,6,7,11,13,14,15].forEach((i,k)=>{
   const a=35+k%5*68,y=403+Math.floor(k/5)*54;
   label(labels[i].replace(' (계산)',''),a,y,11,muted,'center',63);
   label(fmt(i)+' '+units[i],a,y+20,15,white,'center',62);
   bars(a-28,y+35,57,4,12,fraction(i),ice);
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
  label(values[30]?'SHIFT ↑':'GEAR',172,61,14,values[30]?red:ice);label(fmt(2),172,139,154);
  bars(63,214,220,10,50,ratio(values[1],8000),ice);
  [0,1].forEach((i,k)=>{
   const x=109+126*k;
   label(fmt(i),x,263,i?38:49,white,'center',110);label(units[i],x,295,14,ice);
  });
  stroke(172,245,172,299,line);
  [6,7].forEach((i,k)=>{
   const x=55+124*k;
   label(k?'BRK':'THR',x,321,11,ice,'left');
   label(fmt(i)+' '+units[i],x+111,321,13,white,'right');
   bars(x,338,111,17,22,ratio(values[i],limits[i]),k?red:'#44ef83');
  });
  choices[1].forEach((i,k)=>{
   const x=49+125*k;fill(x,368,121,87,'#13222f');
   label(labels[i],x+61,389,12,muted,'center',106);label(fmt(i)+' '+units[i],x+61,425,27,white,'center',110);
   fill(x,452,121*fraction(i),3,ice);
  });
  label('N  CARBON    /    '+target()+' rpm',172,480,13,white);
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
   stroke(x,101,x+6,101-(11+49*f*f),j<Math.round(values[1]/100)?(j>=67?red:aqua):(j>=67?'#30120f':'#092621'),2.45);
  }
  for(let i=0;i<=8;i++)label(i,30+i*35,114,10,i>=7?red:i>=4?gold:aqua);
  box(21,130,302,150);
  const speed=fmt(0);
  digits(speed,66+(3-speed.length)*67,151,98,aqua);
  label('KM / H',308,239,10,aqua,'right');
  label(fmt(13)+' V',309,49,11,aqua,'right');
  label('TURBO',31,67,11,values[3]>.4?gold:'#235147','left');
  [['TCS OFF',values[22]],['ESC OFF',values[23]],['BRAKE',values[7]>35],['SHIFT',values[1]>6250],['ABS',values[24]]]
   .forEach(([name,on],j)=>label(name,56+j*58,264,11,on?(j===2?red:gold):'#235147'));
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
   const f=values[i]==null?0:i===3?ratio(values[i]+.7,2.7):ratio(values[i]-40,k===0?110:80);
   bars(x+8,424,82,9,16,f,aqua,dim);
   label(fmt(i)+' '+units[i],x+89,449,16,i===3?gold:aqua,'right');
  });
 }
 // Racer gauges after the current Defi catalogue (2026 Vol.2): ADVANCE BF, A1, RS II and Racer Gauge N2+.
 // 1 to 3 dials, stacked in portrait and side by side in landscape. No maker logo is drawn.
 const racerKey='vn.meters.racer',RACER=8;
 const products=[
  {name:'ADVANCE BF',variants:[['화이트','#f3f6fb'],['레드','#ff3a2c'],['블루','#38b6ff']],face:'#050607',needle:'#f6f7f8',bezel:'silver'},
  {name:'ADVANCE A1',variants:[['화이트','#f3f6fb']],face:'#060708',needle:'#f6f7f8',bezel:'thick'},
  {name:'ADVANCE RS II',variants:[['블랙 · 그린','#58f08a'],['블랙 · 앰버','#ffb44a'],['화이트 · 그린','#1c2226'],['화이트 · 레드','#1c2226']],face:null,needle:'#ff6a1c',bezel:'silver'},
  {name:'Racer Gauge N2+',variants:[['블루 링','#2f7dff'],['레드 링','#e3262a']],face:'#060708',needle:'#f6f7f8',bezel:'ring'}];
 const racer={count:3,product:0,variant:0,ceremony:true,choices:[3,4,5]};
 try{
  const r=JSON.parse(localStorage.getItem(racerKey)||'{}');
  if([1,2,3].includes(r.count))racer.count=r.count;
  if(Number.isInteger(r.product)&&products[r.product]){racer.product=r.product;
   if(Number.isInteger(r.variant)&&products[r.product].variants[r.variant])racer.variant=r.variant}
  if(typeof r.ceremony==='boolean')racer.ceremony=r.ceremony;
  if(Array.isArray(r.choices)&&r.choices.length===3&&r.choices.every(k=>Number.isInteger(k)&&k>=0&&k<labels.length))racer.choices=r.choices;
 }catch{}
 choices[RACER]=racer.choices;
 const saveRacer=()=>{try{localStorage.setItem(racerKey,JSON.stringify(racer))}catch{}};
 // Printed scales of the catalogue dials: [min,max,major,minor,divider,name,unit].
 // Turbo dials compress the vacuum side into the first quarter (0.8 … 0.2 below zero).
 function racerScale(i){
  return {0:[0,260,20,10,1,'SPEED','km/h'],1:[0,9,1,.5,1000,'','×1000RPM'],3:[-1,2,.5,.1,1,'TURBO','×100kPa'],
   4:[50,150,20,10,1,'OIL TEMP','℃'],5:[20,120,20,10,1,'WATER TEMP','℃'],11:[-20,60,20,10,1,'OUTSIDE','℃'],
   12:[-20,80,20,10,1,'IN-TEMP','℃'],13:[11,15,1,.5,1,'VOLT','V'],6:[0,100,20,10,1,'THROTTLE','%'],7:[0,100,20,10,1,'BRAKE','bar'],
   16:[0,300,50,10,1,'POWER','PS'],17:[0,400,100,20,1,'TORQUE','N·m']}[i]||(()=>{
   const lo=low(i),hi=limits[i],raw=(hi-lo)/5,mag=10**Math.floor(Math.log10(raw)),step=[1,2,2.5,5,10].map(k=>k*mag).find(k=>k>=raw)||raw;
   return [lo,hi,step,step/2,1,'',units[i]]})();
 }
 const START=135,SPAN=270;
 // The chrome N and red slash of the web app's boot dial (ignition.js), where the maker logo sits.
 const nShape='M105 324 167 192C224 186 237 211 273 248Q286 261 294 243L326 175H398L328 326C268 330 249 301 223 275Q213 264 207 264L178 324Z',
  nSlash='M295 194H315L294 239Q287 253 275 240Z';
 function nLogo(x,y,width){
  if(typeof Path2D!=='function')return;
  const k=width/293;c.save();c.shadowBlur=0;c.translate(x-k*(105+293/2)*1.113,y-k*252);c.scale(k*1.113,k);   // boot dial aspect .128:.115
  const shape=new Path2D(nShape),chrome=c.createLinearGradient(105,175,105+293*.36,330);
  chrome.addColorStop(0,'#848399');chrome.addColorStop(.58,'#e2e1f1');chrome.addColorStop(1,'#9998ad');
  c.translate(13,8);c.fillStyle='#00010a';c.fill(shape);c.translate(-13,-8);
  c.fillStyle=chrome;c.fill(shape);c.lineWidth=3;c.strokeStyle='#39364a';c.stroke(shape);
  c.fillStyle='#982637';c.fill(new Path2D(nSlash));c.restore();
 }
 function position(i,v){
  const [lo,hi]=racerScale(i),clamp=x=>Math.min(1,Math.max(0,x));
  if(i===3)return v<0?.25*clamp(v+1):.25+.75*clamp(v/2);
  return clamp((v-lo)/(hi-lo));
 }
 // Opening ceremony: the needle sweeps to full scale and back while the lights come up.
 let ceremonyAt=-1,dials=[],shown=[0,0,0],movedAt=0,moving=false;
 const nextFrame=globalThis.requestAnimationFrame||(f=>setTimeout(f,16));
 function ceremony(){ceremonyAt=racer.ceremony?performance.now():-1;if(ceremonyAt>=0)tick()}
 function tick(){if(ceremonyAt<0||current!==RACER)return;draw();if(performance.now()-ceremonyAt<2300)nextFrame(tick);else{ceremonyAt=-1;draw()}}
 function sweep(){
  if(ceremonyAt<0)return null;
  const t=(performance.now()-ceremonyAt)/1000,ease=x=>x<0?0:x>1?1:x*x*(3-2*x);
  return t<1?ease(t):t<1.3?1:t<2.2?1-ease((t-1.3)/.9):null;
 }
 function dial(x,y,r,slot){
  const i=racer.choices[slot],[lo,hi,major,minor,div,name,unit]=racerScale(i),pr=products[racer.product],[,tint]=pr.variants[racer.variant];
  const white=pr.face===null&&racer.variant>=2,face=pr.face??(white?'#eceeee':'#060708');
  const ink=pr.name==='ADVANCE RS II'?(white?'#16191c':'#eef1f3'):pr.name==='ADVANCE BF'?tint:'#f1f3f5';
  const raw=values[i]==null?null:values[i]/div,swing=sweep(),light=ceremonyAt<0?1:Math.min(1,(performance.now()-ceremonyAt)/500);
  // Bezel
  const chrome=c.createLinearGradient(x-r,y-r,x+r,y+r);
  chrome.addColorStop(0,'#f2f4f5');chrome.addColorStop(.45,'#7c8287');chrome.addColorStop(.55,'#c9cdd0');chrome.addColorStop(1,'#3a3e42');
  dot(x,y,r,chrome);
  const inner=pr.bezel==='thick'?.86:.9;
  if(pr.bezel==='ring'){dot(x,y,r*.95,'#0b0d10');arc(x,y,r*.885,0,360,tint,r*.07);dot(x,y,r*.85,face)}
  else{dot(x,y,r*.94,'#1b1e21');dot(x,y,r*inner,face)}
  const R=pr.bezel==='ring'?r*.85:r*inner;
  c.save();c.globalAlpha=.2+.8*light;
  // Night light on the dark dials, as in the catalogue's night shots.
  if(!white&&pr.name!=='Racer Gauge N2+'){c.shadowColor=pr.name==='ADVANCE RS II'?tint:ink;c.shadowBlur=R*.05}
  const fine=R>90?minor/2:minor;
  for(let v=lo;v<=hi+1e-9;v+=fine){
   const big=Math.abs((v-lo)/major-Math.round((v-lo)/major))<1e-6,mid=!big&&Math.abs((v-lo)/minor-Math.round((v-lo)/minor))<1e-6,a=START+SPAN*position(i,v);
   const [x1,y1]=polar(x,y,R*(big?.83:mid?.88:.91),a),[x2,y2]=polar(x,y,R*.95,a);
   stroke(x1,y1,x2,y2,ink,big?R*.024:mid?R*.011:R*.007);
   if(big&&!(i===3&&v<=0)){const [tx,ty]=polar(x,y,R*.68,a);label(i===3?v.toFixed(1):String(+v.toFixed(2)),tx,ty,R*.15,ink)}
  }
  // Turbo: the vacuum side carries small 0.8 … 0.2 and 0, as printed on the dials.
  if(i===3)for(const v of [-.8,-.6,-.4,-.2,0]){const a=START+SPAN*position(i,v),[tx,ty]=polar(x,y,R*.72,a);label(v?(-v).toFixed(1):'0',tx,ty,R*.085,ink)}
  if(name){const [nx,ny]=polar(x,y,R*.5,35);label(name,nx,ny,R*.085,ink,'center',R*.6)}
  label(unit,x,y+R*.5,R*.07,ink);
  nLogo(x,y-R*.33,R*.3);
  c.restore();
  const glass=c.createLinearGradient(x-R,y-R,x+R*.2,y+R*.2);
  glass.addColorStop(0,'rgba(255,255,255,.07)');glass.addColorStop(.5,'rgba(255,255,255,.02)');glass.addColorStop(1,'rgba(255,255,255,0)');
  c.save();c.beginPath();c.arc(x,y,R,0,Math.PI*2);c.clip();c.fillStyle=glass;c.fillRect(x-R,y-R,R*2,R*2);c.restore();
  // Needle: long and thin, white on BF/A1/N2+, orange on RS II. It eases toward the value (about 0.15 s).
  const goal=swing??(raw==null?0:position(i,raw));
  if(swing!=null)shown[slot]=goal;
  else{const dt=(performance.now()-movedAt)/1000,k=1-Math.exp(-(dt>.1?1/60:dt)/.15);shown[slot]+=(goal-shown[slot])*k;
   if(Math.abs(goal-shown[slot])<.002)shown[slot]=goal;else needleMoving()}
  const a=START+SPAN*shown[slot];
  const [nx,ny]=polar(x,y,R*.92,a),[bx,by]=polar(x,y,R*.2,a+180),[lx,ly]=polar(x,y,R*.022,a+90),[rx,ry]=polar(x,y,R*.022,a-90);
  c.save();c.shadowColor=pr.needle;c.shadowBlur=white?0:R*.04;
  path([[nx,ny],[lx,ly],[bx,by],[rx,ry]],pr.needle,1,true);c.restore();
  dot(x,y,R*.085,white?'#d9dcdd':'#0d0f11');arc(x,y,R*.085,0,360,'#5b6166',R*.012);
 }
 // Tap: gauges only on black (full screen). Tap again: + in the free place (up to 3) and × to remove.
 let editing=false,plus=null;
 const alone=()=>typeof document!=='undefined'&&document.body?.classList.contains('immersive');
 function needleMoving(){if(moving)return;moving=true;nextFrame(()=>{moving=false;if(current===RACER)draw()})}
 function racerFace(w,h){
  if(alone())fill(0,0,w,h,'#000');else editing=false;
  const n=racer.count+(editing&&racer.count<3?1:0),wide=w>h,cell=wide?w/n:h/n,r=Math.min(wide?cell:w,wide?h:cell)*.46;
  dials=[];plus=null;const now=performance.now();
  for(let k=0;k<n;k++){
   const x=wide?cell*(k+.5):w/2,y=wide?h/2:cell*(k+.5);
   if(k>=racer.count){
    plus={x,y,r};c.save();c.setLineDash([r*.08,r*.06]);arc(x,y,r*.92,0,360,'#5d7385',r*.02);c.restore();
    stroke(x-r*.18,y,x+r*.18,y,'#9fc2da',r*.04);stroke(x,y-r*.18,x,y+r*.18,'#9fc2da',r*.04);
    label('게이지 추가',x,y+r*.36,r*.09,'#9fc2da');continue;
   }
   dials.push({x,y,r});dial(x,y,r,k);
   if(editing&&racer.count>1){const [ex,ey]=[x+r*.78,y-r*.78];dot(ex,ey,r*.11,'#1c2b38');stroke(ex-r*.045,ey-r*.045,ex+r*.045,ey+r*.045,'#e8f2fa',r*.02);stroke(ex+r*.045,ey-r*.045,ex-r*.045,ey+r*.045,'#e8f2fa',r*.02)}
  }
  movedAt=now;
  if(!alone())label('누르면 게이지만 크게 표시',w/2,h-10,12,'#8da9bc');
  else if(editing)label('게이지를 눌러 설정 · 빈 곳을 누르면 완료',w/2,h-14,12,'#8da9bc');
 }
 const faces=[['전체 조망',overview],['F1',formula],['게이지',gauges],['그래프',graphs],
              ['퍼포먼스',performanceFace],['타코',tacho],['나이트',night],['레트로 VFD',vfd],['레이서 게이지',racerFace]];
 const pref='vn.portrait.face';
 try{current=Math.max(0,faces.findIndex(([name])=>name===localStorage.getItem(pref)))}catch{}
 // Use the same transform as the canvas, including letterboxing and the graph toolbar.
 let hit=null;
 const picker=$('fieldPicker');
 function closePicker(){picker.hidden=true;picker.replaceChildren()}
 function edit(slot){
  const row=choices[current],selected=row[slot];
  let style=styles[slot];
  const head=node('div','pickerTitle');
  const close=node('button','','닫기');
  close.onclick=closePicker;
  head.append(node('strong','',(slot+1)+'번 · '+labels[selected]),close);
  picker.replaceChildren(head);
  if(current===2){
   const bar=node('div','gaugeStyles');
   ['바늘','막대','숫자'].forEach((name,i)=>{
    const b=node('button','',name);
    b.setAttribute('aria-pressed',String(style===i));
    b.onclick=()=>{style=i;[...bar.children].forEach((e,k)=>e.setAttribute('aria-pressed',String(k===i)))};
    bar.append(b);
   });
   picker.append(bar);
  }
  if(current===RACER){
   const row=(items,on,pick)=>{const bar=node('div','gaugeStyles');items.forEach((text,i)=>{const b=node('button','',text);
    b.setAttribute('aria-pressed',String(on(i)));b.onclick=()=>{pick(i);saveRacer();edit(slot);draw()};bar.append(b)});picker.append(bar)};
   row(products.map(p=>p.name),i=>racer.product===i,i=>{racer.product=i;racer.variant=0;ceremony()});
   row(products[racer.product].variants.map(v=>v[0]),i=>racer.variant===i,i=>{racer.variant=i});
   row(['세레모니 켬','세레모니 끔'],i=>racer.ceremony===(i===0),i=>{racer.ceremony=i===0;if(racer.ceremony)ceremony()});
  }
  const grid=node('div','pickerGrid');
  labels.forEach((name,i)=>{
   const b=node('button','',name);
   b.setAttribute('aria-pressed',String(selected===i));
   b.onclick=()=>{row[slot]=i;if(current===2)styles[slot]=style;save();if(current===RACER)saveRacer();closePicker();draw()};
   grid.append(b);
  });
  picker.append(grid);picker.hidden=false;
 }
 canvas.onclick=e=>{
  if(!hit||!choices[current])return;
  if(current===RACER){
   const b=canvas.getBoundingClientRect(),px=(e.clientX-b.left)*canvas.width/b.width/hit.d,py=(e.clientY-b.top)*canvas.height/b.height/hit.d-hit.top;
   if(!alone()){editing=false;if(typeof FullView!=='undefined')FullView.on();return}
   if(!editing){editing=true;draw();return}
   const remove=racer.count>1?dials.findIndex(q=>Math.hypot(px-(q.x+q.r*.78),py-(q.y-q.r*.78))<=q.r*.16):-1;
   if(remove>=0){racer.choices.push(racer.choices.splice(remove,1)[0]);racer.count--;saveRacer();draw();return}
   if(plus&&Math.hypot(px-plus.x,py-plus.y)<=plus.r){racer.count++;saveRacer();draw();return}
   const k=dials.findIndex(q=>Math.hypot(px-q.x,py-q.y)<=q.r);
   if(k>=0){edit(k);return}
   editing=false;closePicker();draw();return;
  }
  const r=canvas.getBoundingClientRect(),x=((e.clientX-r.left)*canvas.width/r.width-hit.x)/hit.scale,
        y=((e.clientY-r.top)*canvas.height/r.height-hit.y)/hit.scale;
  if(x<0||x>=344||y<0||y>=500)return;
  if(current===1){
   if(y>=368&&y<456&&x>=49&&x<296)edit(x<172?0:1);
  }else if(current===3)edit(Math.floor(y/168));
  else edit(Math.floor(y/(dense?125:500/3))*(dense?3:2)+Math.floor(x/(344/(dense?3:2))));
 };
 const countButtons=[...$('gaugeCount').children];
 countButtons.forEach((b,i)=>b.onclick=()=>{
  dense=i===1;countButtons.forEach(e=>e.setAttribute('aria-pressed',String(e===b)));save();draw();
 });
 function visibleSignals(){
  switch(current){
   case 0:return labels.slice(0,25).map((_,i)=>i);
   case 1:return [0,1,2,6,7,...choices[1]];
   case 2:return choices[2].slice(0,dense?12:6);
   case 3:return choices[3];
   case 4:return [0,1,2,4,5,6,7,8,9,10,11,12,13,18,19,20,21];
   case 5:return [0,1,2,3,4,5,6,7,11,12,13,14,15];
   case 6:return [0,1,2,4,5,13];
   case 7:return [0,1,2,3,4,5,13,22,23,24];
   case RACER:return racer.choices.slice(0,racer.count);
  }
 }
 function draw(){
  if(!active||document.hidden||Circuit.visible()||!$('faces').hidden)return;
  const d=Math.min(3,window.devicePixelRatio||1),w=Math.round(canvas.clientWidth*d),h=Math.round(canvas.clientHeight*d);
  if(!w||!h)return;
  if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h}
  c.resetTransform();c.clearRect(0,0,w,h);
  if(current===RACER){
   const top=0;hit={d,top};c.setTransform(d,0,0,d,0,0);racerFace(w/d,h/d);
   canvas.setAttribute('aria-label',faces[current][0]+' · '+visibleSignals().map(i=>labels[i]+' '+fmt(i)+units[i]).join(', '));return;
  }
  const top=current===3||current===2?40*d:0,scale=Math.min(w/344,(h-top)/500);
  hit={scale,x:(w-344*scale)/2,y:top+(h-top-500*scale)/2};
  c.setTransform(scale,0,0,scale,hit.x,hit.y);
  faces[current][1]();
  const fields=visibleSignals();
  canvas.setAttribute('aria-label',faces[current][0]+' · '+fields.map(i=>labels[i]+' '+fmt(i)+units[i]).join(', '));
 }
 function choose(i){
  current=(i+faces.length)%faces.length;
  $('faceTitle').textContent=faces[current][0];$('faceNumber').textContent='0'+(current+1)+' / 0'+faces.length;
  $('faces').hidden=true;$('face').setAttribute('aria-expanded','false');
  for(const list of [$('faces'),$('tabletFaces')])[...list.children].forEach((btn,j)=>btn.setAttribute('aria-pressed',String(current===j)));
  closePicker();
  $('gaugeCount').hidden=current!==2;editing=false;
  globalThis.document?.body?.classList.toggle('racerFace',current===RACER);
  if(current===RACER)ceremony();
  $('windowSize').hidden=current!==3;
  try{localStorage.setItem(pref,faces[current][0])}catch{}
  draw();
 }
 for(const list of [$('faces'),$('tabletFaces')])faces.forEach(([name],i)=>{
  const b=node('button','',name);b.prepend(node('span','','0'+(i+1)));
  b.onclick=()=>choose(i);list.append(b);
 });
 $('face').onclick=()=>{
  closePicker();$('faces').hidden=!$('faces').hidden;
  $('face').setAttribute('aria-expanded',String(!$('faces').hidden));draw();
 };
 $('previousFace').onclick=()=>choose(current-1);$('nextFace').onclick=()=>choose(current+1);
 const periods=[...$('windowSize').children];
 periods.forEach((b,j)=>b.onclick=()=>{
  minutes=j?5:1;save();periods.forEach(el=>el.setAttribute('aria-pressed',String(el===b)));draw();
 });
 periods[minutes===5?1:0].click();countButtons[dense?1:0].click();choose(current);
 const resize=new ResizeObserver(draw);resize.observe(canvas);
 document.fonts.load('700 16px Chakra').then(draw);
 $('wheel').onload=$('vfd').onload=draw;
 // One active transport only. A lost/stalled socket drops stale data and
 // switches to authenticated GETs. Page visibility and tabs own its lifetime.
 let connection=null,previousAt=-Infinity,lastShift=null;
 const stripFields={raceSpeed:0,raceRpm:1,raceGear:2,raceOil:4,raceWater:5,raceThrottle:6,raceBrake:7,raceLat:9,raceLong:10};
 function strip(){
  for(const id in stripFields){
   const value=fmt(stripFields[id]);
   if($(id).textContent!==value)$(id).textContent=value;
  }
  const percent=(n,max)=>100*Math.min(1,Math.max(0,(n||0)/max))+'%';
  $('rpmFill').style.clipPath='inset(0 '+(100-Math.min(100,Math.max(0,(values[1]||0)/80)))+'% 0 0)';
  $('thrFill').style.width=percent(values[6],100);
  $('brakeFill').style.width=percent(values[7],100);
  $('shiftMark').hidden=lastShift==null;
  if(lastShift!=null)$('shiftMark').style.left=percent(lastShift,8000);
  $('shiftRpm').textContent=lastShift==null?'—':String(lastShift);
  const dot=$('gPoint'),x=values[9],y=values[10];
  dot.hidden=x==null||y==null;
  if(!dot.hidden){
   const scale=42/Math.max(1.5,Math.hypot(x,y));
   dot.style.left=(50+x*scale)+'%';dot.style.top=(50+y*scale)+'%';
  }
 }
 function receive(v,transport){
  if(!Array.isArray(v)||v.length!==labels.length+3||!v.every(x=>x===null||Number.isFinite(x)))v=empty();
  if(!Number.isInteger(v[2])||v[2]<1||v[2]>6)v[2]=null;
  const changed=v.some((n,i)=>values[i]!==n);
  // Only a contiguous pair of valid samples can establish a change of gear.
  const t=performance.now();
  if(t-previousAt<=650&&v[2]!=null&&values[2]!=null&&values[2]!==v[2]&&
    values[1]>0&&v[1]>0&&values[0]>0&&v[0]>0)lastShift=Math.round(values[1]);
  previousAt=t;
  if(!v.slice(0,labels.length).some(Number.isFinite))lastShift=null;
  values=v;
  if(!samples.length||t-samples[samples.length-1].t>=240){
   samples.push({t,v});while(samples[0].t<t-300000)samples.shift();
  }
  const msg=v.slice(0,labels.length).some(Number.isFinite)?transport+'  ·  부스트·출력·토크는 계산값입니다':'차량 신호 대기 중';
  if($('signal').textContent!==msg)$('signal').textContent=msg;
  if(Circuit.visible()){if(changed)strip()}
  else if(changed||current===3)draw();
 }
 function stop(){
  const old=connection;connection=null;
  if(old){clearTimeout(old.timer);old.ws?.close();old.request?.abort()}
  values=empty();previousAt=-Infinity;lastShift=null;closePicker();
  if(Circuit.visible())strip();
  if(samples.length)samples.push({t:performance.now(),v:values});
 }
 function start(){
  if(!active||document.hidden||connection)return;
  const link=connection={};$('signal').textContent='차량 신호 대기 중';if(Circuit.visible())strip();else draw();
  if(portable&&!CarLink.connected()){
   // PWA_BEGIN
   if(CarLink.direct()){$('signal').textContent='상단 ‘차량 화면 열기’에서 실시간 게이지를 확인하세요.';return}
   // PWA_END
   $('signal').textContent=CarLink.enabled()?'차량 미연결 · 설정에서 다시 시도할 수 있어요.':'설정에서 차량을 연결하세요.';return;
  }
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
    try{receive(JSON.parse(event.data),'실시간 · 블루투스')}catch{fallback()}
   };
   link.timer=setTimeout(fallback,2000);
  }catch{fallback()}
 }
 // Both views share the same signal feed. The map alone requests lap timing.
 document.addEventListener('visibilitychange',()=>document.hidden?stop():start());
 window.addEventListener('pagehide',stop);window.addEventListener('pageshow',start);
 return {reconnect(){
  if(!active)return;
  stop();Circuit.watch({type:'pagehide'});Circuit.watch();start();
 },activate(on){
  active=on;Circuit.watch();
  if(!on){stop();return}
  if(!connection)start();
  else if(Circuit.visible()){closePicker();strip()}
  else draw();
 }};
})();
