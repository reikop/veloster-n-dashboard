'use strict';
// Responsive dashboard renderers for the live view and picker. Array order matches Readings.line.
const Instruments=(()=>{
 const canvas=$('meters');
 const white='#e3eff6',ice='#a4d9ef',mint='#4de9c0',muted='#8fa9bb',line='#253d4c',red='#ff4552',gold='#ffb23e';
 // Signal order is pinned by the host checks in webapp/tests.
 const labels=['차량 속도','엔진 회전수','기어','부스트','오일 온도','냉각수 온도','스로틀',
  '브레이크 압력','조향각','횡가속','종가속','외기 온도','흡기 온도','배터리 전압','배터리 SOC','조향 속도',
  '출력','토크','앞 왼쪽 공기압','앞 오른쪽 공기압','뒤 왼쪽 공기압','뒤 오른쪽 공기압',
  'TCS','ESC','ABS','앞 왼쪽 휠','앞 오른쪽 휠','뒤 왼쪽 휠','뒤 오른쪽 휠',
  '앞 왼쪽 타이어 온도','앞 오른쪽 타이어 온도','뒤 왼쪽 타이어 온도','뒤 오른쪽 타이어 온도'];
 const units=['km/h','rpm','','bar','°C','°C','%','bar','°','G','G','°C','°C','V','%','°/s',
  'PS','N·m','psi','psi','psi','psi','','','','km/h','km/h','km/h','km/h','°C','°C','°C','°C'];
 const limits=[300,8000,6,2.5,160,160,100,100,540,2,2,160,160,18,100,1020,350,500,60,60,60,60,1,1,1,300,300,300,300,100,100,100,100];
 const low=i=>i===8?-540:units[i]==='G'?-2:units[i]==='°C'?-40:0;
 const rad=Math.PI/180,empty=()=>Array(labels.length+3).fill(null);
 const values=empty(),samples=[];
 let minutes=1,current=0,active=false;
 const format=(values,i)=>values[i]==null?'—':i>=22&&i<=24?(values[i]?'ACT':'IDLE'):values[i].toFixed([3,9,10,13].includes(i)?2:[7,8].includes(i)?1:0);
 const fmt=i=>format(values,i);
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
 // Racer gauges after the current Defi catalogue (2026 Vol.2): ADVANCE BF, A1, RS II and Racer Gauge N2+.
 // 1 to 3 dials, stacked in portrait and side by side in landscape. No maker logo is drawn.
 const racerKey='vn.meters.racer',RACER=8;
 const products=[
  {name:'ADVANCE BF',variants:[['화이트','#f3f6fb'],['레드','#ff3a2c'],['블루','#38b6ff']],face:'#050607',needle:'#ff3924',bezel:'bf'},
  {name:'ADVANCE A1',variants:[['화이트','#f3f6fb']],face:'#060708',needle:'#f6f7f8',bezel:'a1'},
  {name:'ADVANCE RS II',variants:[['블랙 · 그린','#58f08a'],['블랙 · 앰버','#ffb44a'],['화이트 · 그린','#58f08a'],['화이트 · 레드','#ff4038']],face:null,needle:'#e9e3d8',bezel:'rs2'},
  {name:'Racer Gauge N2+',variants:[['블루 링','#2f7dff'],['레드 링','#e3262a']],face:'#060708',needle:'#f6f7f8',bezel:'n2'}];
 const racer={count:3,product:0,variant:0,night:false,ceremony:true,sequence:'A',choices:[3,4,5],ranges:[2,150,120]};
 try{
  const r=JSON.parse(localStorage.getItem(racerKey)||'{}');
  if([1,2,3].includes(r.count))racer.count=r.count;
  if(Number.isInteger(r.product)&&products[r.product]){racer.product=r.product;
   if(Number.isInteger(r.variant)&&products[r.product].variants[r.variant])racer.variant=r.variant}
  if(Array.isArray(r.ranges)&&r.ranges.length===3)racer.ranges=r.ranges;
  racer.night=r.night===true;
  if(r.sequence==='B')racer.sequence='B';
  if(typeof r.ceremony==='boolean')racer.ceremony=r.ceremony;
  if(Array.isArray(r.choices)&&r.choices.length===3&&r.choices.every(k=>Number.isInteger(k)&&k>=0&&k<labels.length))racer.choices=r.choices;
 }catch{}
 choices[RACER]=racer.choices;
 const saveRacer=()=>{try{localStorage.setItem(racerKey,JSON.stringify(racer))}catch{}};
 // Available scales follow the product, not the complete Readings array.
 // Readings supplies positive boost in bar (= 100 kPa), not manifold vacuum.
 const turbo=hi=>({i:3,name:'터보',print:'TURBO',unit:'×100kPa',lo:-1,hi,step:.1,detail:Math.round(hi*100)+' kPa'});
 const tach=hi=>({i:1,name:'회전계',print:'',unit:'×1000RPM',lo:0,hi,step:.2,detail:(hi*1000).toLocaleString('en-US')+' RPM'});
 const oil={i:4,name:'유온',print:'OIL TEMP',unit:'°C',lo:50,hi:150,step:2,detail:'50–150 °C'};
 const water={i:5,name:'수온',print:'WATER TEMP',unit:'°C',lo:20,hi:120,step:2,detail:'20–120 °C'};
 const temp=m=>({...m,print:'TEMP.',lo:30,hi:150,step:4,detail:'30–150 °C'});
 const volts={i:13,name:'전압',print:'VOLT',unit:'V',lo:10,hi:15,step:.2,detail:'10–15 V'};
 const catalog=[
  [turbo(2),turbo(1.2),turbo(3),oil,water,tach(9),tach(11)],
  [turbo(2),turbo(3),oil,water,tach(9),tach(11)],
  [turbo(2),oil,water,tach(9)],
  [turbo(2),temp(oil),temp(water),volts,tach(9)]
 ];
 function model(config,slot){
  const list=catalog[config.product],signal=config.choices[slot];
  return list.find(m=>m.i===signal&&m.hi===config.ranges[slot])||
         list.find(m=>m.i===signal)||list.find(m=>m.i===[3,4,5][slot]);
 }
 function normalize(config){
  for(let k=0;k<3;k++){
   const m=model(config,k);
   config.choices[k]=m.i;config.ranges[k]=m.hi;
  }
 }
 normalize(racer);
 const START=90,SPAN=270;
 function position(m,v){
  if(m.i===3&&m.hi!==3)return v<0?ratio(v+1,1)/3:(1+2*ratio(v,m.hi))/3;
  return ratio(v-m.lo,m.hi-m.lo);
 }
 function targetNeedle(m,v){
  return v==null?0:position(m,m.i===1?v/1000:v);
 }
 function printed(m,v,product){
  if(m.i===3){
   if(v<0)return (m.hi===3?[-.8,-.4]:[-.8,-.6,-.4,-.2]).includes(v)?(-v).toFixed(1):'';
   if(v===0)return '0';
   const marks=m.hi===1.2?[.2,.5,.8,1.2]:[.5,1,1.5,2,2.5,3];
   return marks.includes(v)?v.toFixed(1):'';
  }
  if(m.i===1)return Number.isInteger(v)?String(v):'';
  if(m.i===13)return Number.isInteger(v)&&v>10?String(v):'';
  if(product===0)return v%10?'':String(v);
  if(product===3)return v>30&&v%20===10?String(v):'';
  return v%20?'':String(v);
 }
 // Timings in seconds estimated from Defi's BF, A1 and RS II demonstrations
 // and N2+ footage. One clock drives the entire set, including the two lamps.
 const ramp=(t,a,b)=>ratio(t-a,b-a);
 function travel(t,a,b){
  const f=ramp(t,a,b);
  return f*f*(3-2*f);
 }
 const pulse=(t,a,b,edge=.045)=>Math.min(ramp(t,a,a+edge),1-ramp(t,b-edge,b));
 const dark={needle:0,light:0,beam:0,warn:0,peak:0};
 const endingDuration=config=>config.product===3?1.95:config.sequence==='B'?3.15:1.92;
 function sequence(config,ending,t){
  const flash=config.product===3,special=config.sequence==='B';
  let needle=0,light=0,beam=1,warn=0,peak=0;
  if(ending){
   // The closing needle position is relative to the last displayed reading.
   needle=1-travel(t,.04,.36);
   if(t>=endingDuration(config))return null;
   if(flash){
    light=Math.max(1-ramp(t,.25,.34),pulse(t,1.48,1.87,.06));
    beam=light;
   }else if(special){
    light=Math.max(1-ramp(t,0,.07),pulse(t,2,3.14,.06)*(1-ramp(t,2.18,3.14)));
    beam=Math.max(1-ramp(t,.56,.7),light);
    warn=Math.max(pulse(t,1,1.49),light*ramp(t,2,2.04));
    peak=Math.max(pulse(t,1.49,1.98),light*ramp(t,2,2.04));
   }else{
    light=1-ramp(t,.52,1);
    warn=peak=pulse(t,0,1.51);
    beam=1-ramp(t,1.67,1.92);
   }
  }else if(flash){
   if(t>=2.56)return null;
   // The unlit white pointer dwells near 9 o'clock between flashes.
   needle=travel(t,.06,.33)-.66*travel(t,.63,1.05)-.34*travel(t,1.44,1.78);
   light=Math.max(pulse(t,0,.43),pulse(t,1.45,1.82,.08),ramp(t,2.49,2.56));
   beam=light;
  }else if(special){
   if(t>=3.88)return null;
   needle=travel(t,1.65,1.97)-travel(t,2.55,2.9);
   const burst=(a,b)=>ramp(t,a,a+.035)*(1-ramp(t,a+.08,b));
   light=Math.max(burst(1.61,2.27),burst(2.48,3.14),ramp(t,3.8,3.88));
   beam=Math.max(pulse(t,0,3.16,.17),ramp(t,3.8,3.88));
   warn=Math.max(pulse(t,.6,1.09),pulse(t,1.61,2.27),pulse(t,2.53,2.63),pulse(t,2.98,3.08));
   peak=Math.max(pulse(t,1.09,1.58),pulse(t,1.61,2.27),pulse(t,2.64,2.74),pulse(t,2.85,2.95));
  }else{
   if(t>=2.88)return null;
   // SIMPLE pauses at twelve o'clock, then illuminates on the way to full scale.
   needle=2/3*travel(t,0,.35)+1/3*travel(t,.86,1.25)-travel(t,1.64,2.01);
   light=Math.max(ramp(t,.91,1.68)*(1-ramp(t,2.34,2.42)),ramp(t,2.8,2.88));
   beam=Math.max(pulse(t,0,2.42),ramp(t,2.8,2.88));
   warn=peak=Math.max(pulse(t,.81,1.61,.09),pulse(t,1.72,1.83),pulse(t,1.94,2.06),pulse(t,2.14,2.26));
  }
  return {needle:ratio(needle,1),light,beam,warn,peak};
 }
 let ceremonyAt=-1,poweredDown=false,dials=[],shown=[0,0,0],movedAt=0,moving=false;
 let closingFrom=[],tickPending=false;
 const nextFrame=globalThis.requestAnimationFrame||(f=>setTimeout(f,16));
 const power=$('dialPower');
 function setPower(off){
  poweredDown=off;
  power.setAttribute('aria-label',off?'게이지 켜기':'게이지 끄기');
  power.setAttribute('aria-pressed',String(!off));
 }
 function ceremony(ending=false){
  setPower(ending);
  if(ending)closingFrom=shown.slice();
  ceremonyAt=racer.ceremony?performance.now():-1;
  if(!tickPending&&ceremonyAt>=0)tick();
 }
 function tick(){
  tickPending=false;
  if(ceremonyAt<0||current!==RACER||!active){ceremonyAt=-1;return}
  if(!sequence(racer,poweredDown,(performance.now()-ceremonyAt)/1000))ceremonyAt=-1;
  draw();
  if(ceremonyAt>=0){tickPending=true;nextFrame(tick)}
 }
 power.onclick=()=>{editing=false;ceremony(!poweredDown)};

 // Night illumination has a sharp luminous core and a more saturated halo.
 // N2+ has a coloured light pipe around a white scale.
 const nightInk=[
  [['#edf7ff','#75baff'],['#ff7661','#ff2010'],['#8be3ff','#008aff']],
  [['#eff4ff','#83aaff']],
  [['#95ffb6','#24ea75'],['#ffda8f','#ff922a'],['#b6ffd1','#25ef83'],['#ff9980','#ff3524']],
  [['#f1f8ff','#65a5ff'],['#fff5ef','#ff8174']]
 ];
 // Source rectangles remove transparent export margins, keeping the pivot centred.
 const innerRadius=[.90,.89,.875,.815];
 const rims={bf:[14,15,1212,1218],a1:[16,19,1211,1216],rs2:[8,12,1231,1222],
  'n2-blue':[13,13,1219,1226],'n2-red':[11,12,1221,1225]};
 const faces=['전체 조망','F1','게이지','그래프','퍼포먼스','타코','나이트','레트로 VFD','DF게이지'];
 const pref='vn.portrait.face';
 try{
  const saved=localStorage.getItem(pref);
  current=saved==='레이서 게이지'?RACER:Math.max(0,faces.indexOf(saved));
 }catch{}
 const grid=wide=>{
  const cols=(dense?3:2)+(wide?1:0),rows=(dense?4:3)-(wide?1:0);
  return {cols,rows,w:344/(dense?3:2),h:500/(dense?4:3)};
 };
 function layout(index,w,h){
  const wide=w>h*1.14,{cols,rows,w:cw,h:ch}=grid(wide);
  const [width,height]=wide?[[698,276],[800,428],[cw*cols,ch*rows],[1044,392],[698,271],[700,388],[698,310],[800,428]][index]:[344,500];
  const scale=Math.min(w/width,h/height);
  return {wide,scale,x:(w-width*scale)/2,y:(h-height*scale)/2,width,height};
 }
 function surface(el){
  const d=Math.min(3,window.devicePixelRatio||1),w=el.clientWidth,h=el.clientHeight;
  if(!w||!h)return;
  const c=el.getContext('2d');
  if(el.width!==Math.round(w*d)||el.height!==Math.round(h*d)){el.width=Math.round(w*d);el.height=Math.round(h*d)}
  c.setTransform(d,0,0,d,0,0);c.clearRect(0,0,w,h);
  return {w,h,c};
 }

 // Rendering is shared by the live feed and a separate, read-only preview.
 function renderer(c,values,samples){
 const fmt=i=>format(values,i),target=()=>values[labels.length+2]??6000;
 const isPressure=i=>i>=18&&i<=21;
 const heat=i=>isPressure(i)&&Number.isFinite(values[i+11])?values[i+11]+'°C':'';
 // Only the live renderer receives taps. Stored choices and picker previews stay unchanged.
 let overviewHeat=false;
 const switched=[[],[],[]];
 function shown(face,k,i){
  if(switched[face][k]===i&&heat(i))return i+11;
  switched[face][k]=null;
  return i;
 }
 function flip(face,k){
  if(face===0){
   if(!hasHeat())return false;
   overviewHeat=!overviewHeat;return true;
  }
  const i=choices[face][k];
  if(!heat(i))return false;
  switched[face][k]=switched[face][k]===i?null:i;
  return true;
 }
 const legend=i=>heat(i)?units[i]+' · '+heat(i):units[i];
 const hasHeat=()=>[29,30,31,32].some(i=>Number.isFinite(values[i]));
 const fraction=i=>values[i]==null?0:ratio(values[i]-low(i),limits[i]-low(i));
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
 function overview(wide){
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
  if(wide)c.translate(354,-249);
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
   label(labels[i],x+32,y+12,11,muted,'center',60);
   label(fmt(i),x+32,y+29,18,k>9?mint:white,'center',61);
   label(units[i],x+32,y+45,10,ice);
  });
  if(!hasHeat())overviewHeat=false;
  panel(210,445,64,52);label(overviewHeat?'TPMS · °C':'TPMS · psi',242,457,10,overviewHeat?mint:muted);
  if(hasHeat())fill(251,463,18,1.5,overviewHeat?mint:ice);
  for(let k=0;k<4;k++){
   const i=18+k;
   label(fmt(overviewHeat?i+11:i),226+k%2*31,474+Math.floor(k/2)*15,14,
    overviewHeat?mint:values[i]!=null&&values[i]<30?gold:white,'center',30);
  }
  panel(279,445,64,52);
  [22,23,24].forEach((i,k)=>{
   const active=values[i]===1;
   label(labels[i],285,456+k*15,11,muted,'left');
   label(values[i]==null?'—':active?'작동':'비작동',338,456+k*15,10,active?ice:muted,'right',30);
  });
 }
 function pressures(x,y,dx,dy,size){
  for(let k=0;k<4;k++){
   const i=18+k;
   const cx=x+k%2*dx,cy=y+Math.floor(k/2)*dy,hot=heat(i);
   const ink=values[i]!=null&&values[i]<30?gold:white;
   if(!hot)label(fmt(i),cx,cy,size,ink);
   else{
    label(fmt(i),cx-4,cy,20,ink,'right',31);
    label(hot,cx,cy-1,13,mint,'left',35);
   }
  }
 }
 function gauges(wide){
  const {cols,w,h}=grid(wide);
  choices[2].slice(0,dense?12:6).forEach((i,k)=>cell(dense?shown(2,k,i):i,styles[k],k%cols*w,Math.floor(k/cols)*h,w,h,dense));
 }
 function cell(i,style,left,top,w,h,dense){
   const x=left+w/2,y=top+h*.54,r=dense?48:66,f=fraction(i);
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
   label(dense?units[i]:legend(i),x,y+(dense?17:24),12,(!dense&&heat(i))||i>=29?mint:muted,'center',w-18);
 }
 function graphs(wide,row=choices[3]){
  const now=performance.now(),windowMs=minutes*60000;
  const visible=samples.filter(p=>now-p.t<windowMs);
  row.forEach((i,k)=>{
   c.save();
   if(wide)c.translate(k*350,0);
   const y=2+(wide?0:k*168),color=[ice,mint,gold][k],plot=wide?312:80;
   panel(2,y,340,75+plot);label(labels[i],16,y+23,14,color,'left',170);
   if(heat(i))label(heat(i),210,y+23,14,mint);
   label(fmt(i),289,y+22,27,white,'right');label(units[i],299,y+24,12,color,'left');
   const range=visible.map(p=>p.v[i]).filter(Number.isFinite);
   if(range.length&&[8,9,10].includes(i))range.push(0);
   const min=range.length?Math.min(...range):low(i),max=range.length?Math.max(...range):limits[i];
   const margin=Math.max(({1:50,3:.05,8:5,9:.05,10:.05,13:.1})[i]??1,(max-min)*.12);
   const lower=range.length?min-margin:min,high=range.length?max+margin:max;
   fill(39,y+47,290,plot+1,'#07131b');
   for(let j=0;j<3;j++){
    stroke(39,y+47+plot*j/2,329,y+47+plot*j/2,line,.7);
    label((high-(high-lower)*j/2).toFixed(margin<1?2:0),34,y+47+plot*j/2,10,muted,'right',32);
   }
   let last;
   c.beginPath();c.lineWidth=2;c.strokeStyle=color;
   for(const p of visible){
    if(p.v[i]==null){last=null;continue}
    const pt=[329-290*(now-p.t)/windowMs,y+47+plot*(1-(p.v[i]-lower)/(high-lower))];
    if(last&&p.t-last.t<1500)c.lineTo(...pt);else c.moveTo(...pt);
    last={pt,t:p.t};
   }
   c.stroke();
   if(last&&now-last.t<1500){c.shadowBlur=7;c.shadowColor=color;dot(...last.pt,3,color);c.shadowBlur=0}
   label('−'+minutes+'분',39,y+61+plot,10,muted,'left');label('지금',329,y+61+plot,10,muted,'right');c.restore();
  });
 }
 // PerformanceRenderer: same paired lenses, centre gear and clipped corners.
 function performanceFace(wide){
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
  if(wide)c.translate(354,-252);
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
  panel(2,373,167,124);label(hasHeat()?'TPMS · psi / °C':'TPMS · psi',13,390,12,ice,'left');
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
 function night(wide){
  const x=172,y=160,r=145,f=ratio(values[1],8000),tint=values[1]>=6250?gold:ice;
  fill(0,0,wide?698:344,wide?310:500,'#000');
  c.shadowBlur=28;c.shadowColor='#4aabff';arc(x,y,r,134,272,'#162d3e',6);
  c.shadowBlur=10;arc(x,y,r,134,272*f,tint,3);if(values[1]!=null)dot(...polar(x,y,r,134+272*f),3.2,tint);c.shadowBlur=0;
  ticks(x,y,r-6,134,272,48,6,'#213d4c',i=>f>0&&i/48<=f?tint:null);
  label(fmt(0),x,153,109,'#b1c4d0','center',235);label('km/h',x,218,16,muted);
  const warning=values.slice(18,22).some(p=>p!=null&&p<30)?'타이어 공기압 낮음':values[5]>=110?'냉각수 과열':'';
  label(warning||fmt(13)+' V',172,252,16,warning?gold:muted);
  if(wide)c.translate(354,-245);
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
  const shift=values[labels.length+1]===1;
  const on=n===15?(values[labels.length]||0):Math.round(n*ratio(values[1]-target()+1000,1000));
  for(let j=0;j<n;j++){
   const x=172+(j-(n-1)/2)*spacing,col=shift?'#76e7ff':j<n/3?'#14fc74':j<2*n/3?red:'#588cff';
   dot(x,y,r+1,'#3c474d');dot(x,y,r,'#070c12');
   const lens=c.createRadialGradient(x-.26*r,y-.34*r,0,x,y,r*.9);
   lens.addColorStop(0,'#ffffff');lens.addColorStop(.5,j<on?col:'#303940');lens.addColorStop(1,'#050a0e');
   if(j<on){c.shadowColor=col;c.shadowBlur=13;dot(x,y,r,col)}
   dot(x,y,r*.88,lens);c.shadowBlur=0;
  }
 }
 function tacho(wide){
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
   const a=wide?419+k%2*140:35+k%5*68,y=wide?36+Math.floor(k/2)*75:403+Math.floor(k/5)*54;
   if(wide){panel(a-66,y-23,131,70);label(labels[i],a,y-7,14,ice);label(fmt(i)+' '+units[i],a,y+15,22,white,'center',123);
    bars(a-54,y+32,108,5,18,fraction(i),ice);return}
   label(labels[i],a,y,11,muted,'center',63);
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
 // Native 800 × 428 frames keep the wheel and VFD bezels at their original aspect ratio.
 function wideFrame(id){
  fill(0,0,800,428,'#050709');
  if($(id).naturalWidth)c.drawImage($(id),0,0,800,428);
 }
 function formulaField(i,x,y,w,h){
  fill(x,y,w,h,'#13222f');
  label(labels[i],x+w/2,y+h*.26,16,muted,'center',w-12);
  label(fmt(i)+' '+legend(i),x+w/2,y+h*.65,31,white,'center',w-12);
  fill(x,y+h-4,w*fraction(i),4,ice);
 }
 function racingWheel(){
  wideFrame('wheel');c.save();c.translate(228,22);lights(15,15,32,9);c.restore();
  fill(104,74,592,268,'#050d18');fill(104,74,592,4,ice);
  label(values[labels.length+1]?'SHIFT ↑':'GEAR',205,104,19,values[labels.length+1]?red:ice);
  label(fmt(2),205,205,176);
  bars(121,298,169,18,23,ratio(values[1],8000),ice);
  [0,1].forEach((i,k)=>{
   const x=303+k*194;label(fmt(i),x+94,122,i?59:71,white,'center',177);
   label(units[i],x+94,165,16,ice);
   label(k?'BRK':'THR',x+5,194,14,muted,'left');label(fmt(6+k)+' '+units[6+k],x+174,194,15,white,'right');
   bars(x+6,210,170,12,25,fraction(6+k),k?red:mint);
   formulaField(choices[1][k],x,239,187,92);
  });
  label('N  CARBON    /    '+target()+' rpm',400,384,18,white);
 }
 function vfdStatus(){
  return [['TCS ACT',values[22]],['ESC ACT',values[23]],['BRAKE',values[7]>3],
   ['SHIFT',values[labels.length+1]===1],['ABS ACT',values[24]],['TPMS',values.slice(18,22).some(p=>p!=null&&p<30)]];
 }
 function wideVfd(){
  wideFrame('vfd');const aqua='#4ff3d3';
  label('RPM  ×  1000',57,72,13,gold,'left');
  label('TURBO',180,72,13,values[3]>.4?gold:'#235147','left');
  label(fmt(13)+' V',739,72,15,aqua,'right');
  for(let j=0;j<80;j++){
   const x=61+j*8.45;
   stroke(x,124,x+10,112-37*(j/80)**2,j<Math.round(values[1]/100)?(j>=67?red:aqua):(j>=67?'#361614':'#092621'),5);
  }
  for(let i=0;i<=8;i++)label(i,63+i*84,139,12,i>=7?red:i>=4?gold:aqua);
  const speed=fmt(0);digits(speed,54+(3-speed.length)*69,165,100,aqua);label('KM / H',261,257,14,aqua,'left');
  label('GEAR',388,177,14,gold);digits(fmt(2),368,195,67,gold);
  const rpm=fmt(1);digits(rpm,463+(4-rpm.length)*56,170,82,aqua);label('RPM',735,248,16,aqua,'right');
  vfdStatus().forEach(([t,on],j)=>label(t,98+j*121,284,15,on?(j===2?red:gold):'#235147'));
  [4,5,3].forEach((i,k)=>{
   const x=61+233*k;
   label(['OIL','COOLANT','BOOST'][k],x,320,15,aqua,'left');
   label(fmt(i)+' '+units[i],x+207,320,24,white,'right');
   bars(x,342,207,14,31,fraction(i),aqua,'#0f3029');
  });
 }
 function formula(wide){
  if(wide)return racingWheel();
  fill(0,0,344,500,'#050709');
  frame('wheel',[0,75,79,160,164,203,207,285,289,428],[0,32,95,130,219,236,322,356,440,500]);
  lights(15,15,17,6.4);
  fill(46,36,252,424,'#050d18');fill(46,36,252,3,ice);
  label(values[labels.length+1]?'SHIFT ↑':'GEAR',172,61,14,values[labels.length+1]?red:ice);label(fmt(2),172,139,154);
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
   i=shown(1,k,i);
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
 function vfd(wide){
  if(wide)return wideVfd();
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
  vfdStatus()
   .forEach(([name,on],j)=>label(name,47+j*50,264,10,on?(j===2?red:gold):'#235147'));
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
 // The chrome N and red slash of the web app's boot dial (ignition.js), where the maker logo sits.
 const nShape='M105 324 167 192C224 186 237 211 273 248Q286 261 294 243L326 175H398L328 326C268 330 249 301 223 275Q213 264 207 264L178 324Z',
  nSlash='M295 194H315L294 239Q287 253 275 240Z';
 // Printed like the dial's own lettering: the scale's ink and night glow, the slash in N red.
 function nLogo(x,y,width,ink,slash){
  if(typeof Path2D!=='function')return;
  const k=width/293;c.save();c.translate(x-k*(105+293/2)*1.113,y-k*252);c.scale(k*1.113,k);   // boot dial aspect .128:.115
  c.fillStyle=ink;c.fill(new Path2D(nShape));
  c.fillStyle=slash;c.fill(new Path2D(nSlash));c.restore();
 }

 // Keep the reflected highlights of the photographic rim. Reduce ambient light
 // on the metal while allowing the N2+ light pipe to shine through.
 function shadeRim(x,y,r,R,spill,ring){
  const shade=c.createRadialGradient(x,y,R,x,y,r);
  shade.addColorStop(0,'#03060bc7');
  if(ring){
   shade.addColorStop(.12,'#02040b3d');
   shade.addColorStop(.41,'#02040b70');
   shade.addColorStop(.52,'#02040bdc');
  }else shade.addColorStop(.32,'#020408e6');
  shade.addColorStop(.85,'#020509c9');
  shade.addColorStop(1,'#010306f5');
  dot(x,y,r,shade);
  const bounce=c.createRadialGradient(x,y,R,x,y,r);
  bounce.addColorStop(0,spill+'42');
  bounce.addColorStop(ring ? .55 : .23,spill+(ring?'31':'16'));
  bounce.addColorStop(1,spill+'00');
  c.save();c.globalCompositeOperation='screen';dot(x,y,r,bounce);c.restore();
 }
 function plate(x,y,r,m,config){
  const {i,lo,hi,step,print:name,unit}=m,{product,variant}=config;
  const pr=products[product],tint=pr.variants[variant][1],white=product===2&&variant>=2;
  const lighting=config.night?nightInk[product][variant]:null;
  const spill=product===3?tint:lighting?.[1];
  const face=lighting?(white?'#24282b':'#010205'):pr.face??(white?'#e3e1dc':'#131416');
  const ink=lighting?lighting[0]:product===2?(white?'#16191c':tint):product===0?tint:'#f1f3f5';
  const key=product===3?(variant?'n2-red':'n2-blue'):pr.bezel;
  const rim=$('rim-'+key),R=r*innerRadius[product];
  dot(x,y,r*.969,face);
  if(rim.naturalWidth){
   c.save();c.beginPath();c.arc(x,y,r,0,Math.PI*2);c.clip();
   c.drawImage(rim,...rims[key],x-r,y-r,2*r,2*r);c.restore();
  }else arc(x,y,(r+R)/2,0,360,'#a0a5ac',r-R);
  if(lighting)shadeRim(x,y,r,R,spill,product===3);
  // A clean circular opening masks the sub-pixel fringe of transparent exports.
  dot(x,y,R,face);
  const halo=lighting?lighting[1]:product===2?tint:ink;
  if(product===1||product===3){
   arc(x,y,R*.76,0,360,lighting?'#07090c':'#1b1a1a',R*.39);
   dot(x,y,R*.38,lighting?'#020305':'#070809');arc(x,y,R*.37,0,360,lighting?spill+'1c':'#29292b',R*.014);
  }
  if(lighting){
   const reflection=c.createRadialGradient(x,y,R*.45,x,y,R);
   reflection.addColorStop(0,spill+'00');
   reflection.addColorStop(.46,spill+'0a');
   reflection.addColorStop(.86,spill+'15');
   reflection.addColorStop(1,spill+(product===3?'60':'36'));
   dot(x,y,R,reflection);
  }else if(product===2&&white)arc(x,y,R*.976,0,360,tint,.017*R);
  c.save();
  // Canvas shadows use backing pixels, independent of the current scale.
  if(lighting){
   c.shadowColor=halo;c.shadowBlur=Math.max(1.3,R*.054)*Math.min(3,window.devicePixelRatio||1);
  }else if(!white&&product!==3){c.shadowColor=halo;c.shadowBlur=R*.014}
  const fine=R>90&&product!==3?step/2:step;
  // The BF scale has a separate, reflected row of fine marks at the lip.
  if(product===0&&R>85){
   for(let j=0;j<=120;j++){
    const a=START+SPAN*j/120;
    stroke(...polar(x,y,R*.958,a),...polar(x,y,R*.989,a),ink+'75',R*(j%10?.006:.016));
   }
  }
  for(let j=0;j<=Math.round((hi-lo)/fine);j++){
   const v=+(lo+j*fine).toFixed(3),text=printed(m,v,product);
   const big=!!text||v===lo||v===hi,mid=j%2===0||fine===step;
   const a=START+SPAN*position(m,v);
   const [x1,y1]=polar(x,y,R*(big?.808:mid?.874:.905),a),[x2,y2]=polar(x,y,R*(product===0&&R>85?.94:.968),a);
   stroke(x1,y1,x2,y2,ink,R*(big?(product===1?.042:.024):mid?.012:.006));
   if(text){
    const small=i===3&&v<0,nearStart=v===lo;
    const [tx,ty]=polar(x,y,R*(small?.693:.685),a+(nearStart?8:0));
    c.save();c.translate(tx,ty);
    if(product===0||product===3)c.transform(1,0,-.16,1,0,0);
    label(text,0,0,R*(small?.112:product===0&&i!==1?.147:.163),ink,'center',R*(small?.228:.36));
    c.restore();
   }
  }
  if(product===1){
   c.save();c.translate(x,y);c.rotate(-.74);
   label(name||unit,0,R*.885,R*.085,lighting?ink:'#d1d6dc','center',R*.88);c.restore();
  }else{
   const lines=i===1?(product===3?['×1000RPM']:['×1000','RPM']):name.split(' ');
   lines.forEach((line,k)=>label(line,x+R*.658,y+R*(.155+k*.113),R*.106,ink,'center',R*.51));
  }
  if(i!==1)label(unit,x,y+R*.45,R*.092,ink);
  nLogo(x,y-R*.405,R*.24,ink,white?'#d4202c':'#ff2a3a');
  c.restore();
  const glass=c.createLinearGradient(x-R,y-R,x+R*.2,y+R*.2);
  glass.addColorStop(0,lighting?'#7da3d009':'rgba(255,255,255,.07)');glass.addColorStop(.5,lighting?'#7da3d002':'rgba(255,255,255,.02)');glass.addColorStop(1,'rgba(255,255,255,0)');
  c.save();c.beginPath();c.arc(x,y,R,0,Math.PI*2);c.clip();c.fillStyle=glass;c.fillRect(x-R,y-R,R*2,R*2);c.restore();
  if(product!==0){
   const hub=c.createRadialGradient(x-R*.04,y-R*.08,0,x,y,R*.185);
   hub.addColorStop(0,lighting?spill+'4c':white?'#fff9ed':'#48494a');hub.addColorStop(.64,lighting?'#0b1015':white?'#e2ded0':'#141416');hub.addColorStop(1,lighting?'#020308':white?'#bcb8aa':'#030305');
   dot(x,y,R*.18,hub);
  }
 }
 function pointer(x,y,r,config,needle){
  const {product,variant}=config,R=r*innerRadius[product],white=product===2&&variant>=2;
  const color=config.night?(product===0||white?'#ff5935':'#f7fcff'):white?'#ed5217':products[product].needle;
  const a=(START+SPAN*needle)*rad,width=R*(product===2?.014:.023);
  c.save();c.translate(x,y);c.rotate(a);
  c.shadowColor=config.night?(product===0||white?'#ff2e13':'#b0dbff'):white?'#51230885':color;
  c.shadowBlur=config.night?R*.037*Math.min(3,window.devicePixelRatio||1):R*.016;
  path([[-R*.027,-width],[R*.93,-width*.42],[R*.93,width*.42],[-R*.027,width]],color,1,true);
  c.shadowBlur=0;
  stroke(0,-width*.69,R*.92,-width*.27,'#ffffff69',width*.27);
  c.restore();
 }
 function dial(x,y,r,m,config,needle){
  plate(x,y,r,m,config);pointer(x,y,r,config,needle);
 }
 // Draw the expensive plate once. During a ceremony the glass, needle and
 // indicator lamps change independently, also in the editor's separate canvas.
 function animate(cache,slot,x,y,r,m,config,needle,frame){
  const {product,variant,night}=config;
  if(document.createElement){
   const size=Math.ceil(r*2*Math.min(3,window.devicePixelRatio||1));
   let entry=cache[slot];
   if(!entry||entry.m!==m||entry.night!==night||entry.variant!==variant||entry.image.width!==size||entry.r!==r||entry.product!==product){
    const image=entry?.image||document.createElement('canvas');
    image.width=image.height=size;
    const ctx=image.getContext('2d');ctx.scale(size/(r*2),size/(r*2));
    renderer(ctx,values,samples).plate(r,r,r,m,config);
    entry=cache[slot]={image,m,variant,r,product,night};
   }
   c.drawImage(entry.image,x-r,y-r,r*2,r*2);
  }else plate(x,y,r,m,config);
  if(!frame){pointer(x,y,r,config,needle);return}
  const R=r*innerRadius[product],flash=product===3,printedFace=product===2&&!night;
  // The RS II scale is printed. A1 and N2+ retain a visible unlit needle.
  c.save();
  c.globalAlpha=(1-frame.light)*(printedFace ? .12 : night ? .992 : product===1 ? .89 : .973);
  dot(x,y,flash?r*.93:R+.5,'#020306');
  if(night&&!flash){
   c.globalAlpha=(1-frame.light)*.45;
   arc(x,y,(r+R)/2,0,360,'#010205',r-R);
  }
  c.restore();
  c.save();
  const ambient=printedFace ? 1 : product===0 ? 0 : night ? .13 : .4;
  c.globalAlpha=ambient+(1-ambient)*frame.beam;
  pointer(x,y,r,config,needle);
  c.restore();
  if(!frame.warn&&!frame.peak)return;
  // The two lamps are ceremony artwork only, never vehicle warning signals.
  const lamp=(power,dx,dy,color,bar)=>{
   if(!power)return;
   const px=x+R*dx,py=y+R*dy;
   c.save();c.globalAlpha=power;c.shadowColor=color;
   c.shadowBlur=R*.09*Math.min(3,window.devicePixelRatio||1);
   if(bar){
    c.lineCap='round';stroke(px-R*.067,py,px+R*.067,py,color,R*.08);
    stroke(px-R*.053,py,px+R*.053,py,'#e4f3ff',R*.032);
   }else{
    dot(px,py,R*.07,color);dot(px,py,R*.035,'#ffe8bb');
   }
   c.restore();
  };
  lamp(frame.warn,.275,.685,'#ff2a0c',false);
  lamp(frame.peak,.48,.515,'#205bff',product!==2);
 }

 const renderers=[overview,formula,gauges,graphs,performanceFace,tacho,night,vfd];
 function face(index,w,h){
  const box=layout(index,w,h);
  c.save();c.translate(box.x,box.y);c.scale(box.scale,box.scale);
  renderers[index](box.wide);c.restore();
  return box;
 }
 // Cells in the editor have the same artwork as the selected gauge.
 function field(index,i,style,w,h){
  const [width,height]=index===2?[172,167]:index===3?[344,159]:[188,92];
  const k=Math.min(w/width,h/height);
  c.save();c.translate((w-width*k)/2,(h-height*k)/2);c.scale(k,k);
  if(index===2)cell(i,style,0,0,width,height,false);
  if(index===3)graphs(false,[i]);
  if(index===1)formulaField(i,0,0,width,height);
  c.restore();
 }
 return {face,field,flip,dial,plate,animate,fill,label,stroke,dot,arc};
 }
 const live=renderer(canvas.getContext('2d'),values,samples);
 let hit=null,editing=false,plus=null;
 const alone=()=>document.body?.classList.contains('immersive');
 function needleMoving(){if(moving)return;moving=true;nextFrame(()=>{moving=false;if(current===RACER)draw()})}
 const plates=[],previewPlate=[];
 function racerFace(w,h){
  const {fill,label,stroke,dot,arc}=live,c=canvas.getContext('2d');
  if(alone())fill(0,0,w,h,'#000');
  else{
   editing=false;
   if(poweredDown){ceremonyAt=-1;setPower(false)}
  }
  power.hidden=!racer.ceremony;
  const wide=w>h;
  h-=26;
  const n=racer.count+(editing&&racer.count<3?1:0),cell=wide?w/n:h/n,r=Math.min(wide?cell:w,wide?h:cell)*.45;
  plates.length=racer.count;dials=[];plus=null;const now=performance.now();
  const frame=(ceremonyAt<0?null:sequence(racer,poweredDown,(now-ceremonyAt)/1000))||(poweredDown?dark:null);
  for(let k=0;k<n;k++){
   const x=wide?cell*(k+.5):w/2,y=wide?h/2:cell*(k+.5);
   if(k>=racer.count){
    plus={x,y,r};c.save();c.setLineDash([r*.08,r*.06]);arc(x,y,r*.92,0,360,'#5d7385',r*.02);c.restore();
    stroke(x-r*.18,y,x+r*.18,y,'#9fc2da',r*.04);stroke(x,y-r*.18,x,y+r*.18,'#9fc2da',r*.04);
    label('게이지 추가',x,y+r*.36,r*.09,'#9fc2da');continue;
   }
   const m=model(racer,k);
   if(frame)shown[k]=frame.needle*(poweredDown?closingFrom[k]:1);
   else{
    const goal=targetNeedle(m,values[m.i]),dt=(now-movedAt)/1000;
    shown[k]+=(goal-shown[k])*(1-Math.exp(-(dt>.1?1/60:dt)/.15));
    if(Math.abs(goal-shown[k])<.002)shown[k]=goal;else needleMoving();
   }
   dials.push({x,y,r});
   live.animate(plates,k,x,y,r,m,racer,shown[k],frame);
   if(editing&&racer.count>1){
    const ex=x+r*.78,ey=y-r*.78,a=Math.max(5,r*.045);
    dot(ex,ey,2.5*a,'#1c2b38');stroke(ex-a,ey-a,ex+a,ey+a,white,2);stroke(ex+a,ey-a,ex-a,ey+a,white,2);
   }
  }
  movedAt=now;
  if(!alone())label('누르면 게이지만 크게 표시',w/2,h+13,12,'#8da9bc');
  else if(poweredDown&&ceremonyAt<0)label('누르면 게이지 켜기',w/2,h+13,12,'#8da9bc');
  else if(editing)label('게이지를 눌러 설정 · 빈 곳을 누르면 완료',w/2,h+13,12,'#8da9bc','center',w-86);
 }
 // The editor owns its draft and example data. It never advances a live needle,
 // changes a saved field or touches the vehicle link while browsing.
 const picker=$('fieldPicker'),preview=$('meterPreview');
 const example=[108,4850,3,.76,98,86,62,12,-25,.41,.12,21,36,14.2,84,63,186,285,34,34,33,33,0,0,0,108,108,108,108,34,32,28,30,9,0,6000];
 const groups=[['주행',[0,1,2,3,6,7,16,17]],['온도·전압',[4,5,11,12,13,14]],['차체',[8,9,10,15,22,23,24]],['타이어',[18,19,20,21,29,30,31,32,25,26,27,28]]];
 const productTitles=['BF','A1','RS II','N2+'];
 const pressed=(el,on)=>el.setAttribute('aria-pressed',String(on));
 const highlight=(el,index)=>[...el.children].forEach((b,k)=>pressed(b,k===index));
 const pad=n=>String(n).padStart(2,'0');
 let draft=null,previewAt=-1,previewEnding=false;
 function card(parent,name,action,brand){
  const b=node('button','meterCard'),art=node('canvas','');
  art.setAttribute('aria-hidden','true');b.append(art);
  if(brand)b.append(node('small','',brand));
  b.append(node('span','',name));b.onclick=action;parent.append(b);
 }
 function demoSamples(){
  const now=performance.now();
  return Array.from({length:121},(_,j)=>({t:now-(120-j)*minutes*500,
   v:example.map((v,i)=>v+(Math.sin(j/10+i)*.78+Math.cos(j/4+i)*.25+Math.sin(j*2+i)*.045)*Math.max(.1,Math.abs(v)*.09))}));
 }
 function illustrate(el,index,config,slot=null,style=null,frame=null){
  const box=surface(el);if(!box)return;
  const {c,w,h}=box,art=renderer(c,example,index===3?demoSamples():[]);
  if(index===RACER){
   const n=slot==null?config.count:1,r=.48*Math.min(w/n,h);
   for(let k=0;k<n;k++){
    const m=model(config,slot??k);
    const needle=targetNeedle(m,example[m.i]);
    if(slot==null)art.dial((k+.5)*w/n,h/2,r,m,config,needle);
    else art.animate(previewPlate,0,w/2,h/2,r,m,config,frame?frame.needle*(previewEnding?needle:1):needle,frame);
   }
  }else if(slot!=null)art.field(index,config.choices[slot],style,w,h);
  else art.face(index,w,h);
 }
 function previewMain(){
  if(!draft||!picker.open)return;
  const {index,slot,styles}=draft;
  const config=slot==null?racer:draft;
  picker.classList.toggle('nightPreview',index===RACER&&config.night);
  const t=(performance.now()-previewAt)/1000;
  let frame=previewAt<0?null:sequence(config,previewEnding,t);
  if(!frame&&previewAt>=0){
   if(previewEnding&&t<endingDuration(config)+.65)frame=dark;
   else previewAt=-1;
  }
  illustrate(preview,index,config,slot,styles[slot],frame);
 }
 let previewPending=false;
 function previewTick(){
  previewPending=false;
  if(previewAt<0||!draft)return;
  previewMain();
  if(previewAt>=0){previewPending=true;nextFrame(previewTick)}
 }
 function replay(ending=false){
  previewAt=performance.now();previewEnding=ending;
  if(!previewPending)previewTick();
 }
 function previewAll(){
  if(!draft||!picker.open)return;
  previewMain();
  const {slot,index}=draft;
  if(slot==null){
   [...$('faces').children].forEach((b,i)=>illustrate(b.firstElementChild,i,racer));
  }else if(index===RACER&&!$('stylePane').hidden){
   [...$('products').children].forEach((b,product)=>{
    const config={...draft,product,variant:draft.variants[product]};
    illustrate(b.firstElementChild,RACER,config,slot);
   });
  }else if(index===2){
   [...$('gaugeStyles').children].forEach((b,style)=>illustrate(b.firstElementChild,2,draft,slot,style));
  }
 }
 function closePicker(){
  draft=null;previewAt=-1;previewPlate.length=0;
  if(picker.open)picker.close();
  $('face').setAttribute('aria-expanded','false');
 }
 function caption(){
  const {index,slot}=draft;
  const gallery=slot==null,racing=index===RACER;
  const m=!gallery&&racing?model(draft,slot):null;
  $('previewName').textContent=gallery?faces[index]:m?m.name+' · '+m.detail:labels[draft.choices[slot]];
  $('previewIndex').textContent=pad(1+(gallery?index:slot))+' / '+pad(draft.count);
  $('previewNext').disabled=$('previewPrev').disabled=draft.count===1;
 }
 function choosePreview(i){
  draft.index=i;highlight($('faces'),i);caption();previewMain();
 }
 function editFields(){
  const {index,slot,group}=draft,racing=index===RACER,fields=$('signalChoices');
  const list=racing?catalog[draft.product]:groups[group][1].map(i=>({i,name:labels[i],detail:units[i]}));
  fields.replaceChildren();highlight($('signalGroups'),group);
  fields.classList.toggle('catalog',racing);
  const selected=racing?model(draft,slot):null;
  list.forEach((m,k)=>{
   const b=node('button','',m.name);
   b.append(node('small','',m.detail));
   if(!racing){const check=node('span','');check.innerHTML=icon('check');b.append(check)}
   pressed(b,racing?selected===m:draft.choices[slot]===m.i);
   b.onclick=()=>{
    draft.choices[slot]=m.i;draft.ranges[slot]=m.hi;highlight(fields,k);
    previewAt=-1;caption();previewAll();
   };
   fields.append(b);
  });
  $('catalogNote').hidden=!racing;
  if(racing)$('catalogNote').textContent=products[draft.product].name+' · 터보는 차량에서 계산한 양압만 표시합니다.';
 }
 function selectSlot(k){
  draft.slot=k;
  draft.group=groups.findIndex(([,indices])=>indices.includes(draft.choices[k]));
  highlight($('gaugeStyles'),draft.styles[k]);
  editFields();caption();previewAll();
 }
 function stylePanel(){
  const {product,variant,ceremony}=draft;
  highlight($('products'),product);highlight($('dialLighting'),draft.night?1:0);
  $('autoSweep').setAttribute('aria-checked',String(ceremony));
  const modes=$('sweepModes');
  modes.hidden=product===3;
  $('sweepHint').textContent=product===3?'FLASH · 링과 눈금이 함께 빛나요':'게이지를 열 때 자동 재생';
  modes.children[1].textContent=product===0?'B · HANABI':'B · SPECIAL';
  highlight(modes,draft.sequence==='B'?1:0);
  const colors=$('variants');colors.replaceChildren();
  products[product].variants.forEach(([name,tint],j)=>{
   const b=node('button',''),swatch=node('i','');
   swatch.style.setProperty('--light',tint);
   if(product===2)swatch.style.setProperty('--rim',j<2?'#111820':'#f6f7fa');
   b.append(swatch,node('span','',name.split(' · ').at(-1)));b.setAttribute('aria-label',name);
   pressed(b,j===variant);b.onclick=()=>{
    draft.variant=draft.variants[product]=j;highlight(colors,j);
    $('variantName').textContent=name;previewAll();
   };
   colors.append(b);
  });
  $('variantName').textContent=products[product].variants[variant][0];
  const changes=[];
  for(let k=0;k<draft.count;k++){
   const m=model(draft,k);
   if(m.i!==draft.choices[k]||m.hi!==draft.ranges[k]||m.lo!==model(racer,k).lo&&m.i===racer.choices[k])changes.push((k+1)+'번 → '+m.name+' '+m.detail);
  }
  $('scaleChange').hidden=!changes.length;
  $('scaleChange').textContent='이 제품의 눈금으로 바뀝니다. '+changes.join(' · ');
 }
 function panelTab(style){
  highlight($('meterTabs'),style?0:1);
  $('stylePane').hidden=!style;$('fieldPane').hidden=style;
  if(style)stylePanel();else editFields();
  previewAll();
 }
 function openPicker(slot=null){
  const gallery=slot==null,racing=!gallery&&current===RACER;
  const count=gallery?faces.length:racing?racer.count:current===2?(dense?12:6):choices[current].length;
  draft={...racer,count,index:current,slot,choices:(gallery?racer.choices:choices[current]).slice(),
   ranges:racer.ranges.slice(),styles:styles.slice(),variants:[1,0,2,0]};
  draft.variants[draft.product]=draft.variant;
  $('pickerHeading').textContent=gallery?'계기판 선택':racing?faces[RACER]:faces[current]+' 편집';
  $('faces').hidden=!gallery;
  $('meterTabs').hidden=$('playSweep').hidden=$('endSweep').hidden=!racing;
  $('stylePane').hidden=!racing;$('fieldPane').hidden=gallery||racing;
  $('signalGroups').hidden=racing;
  $('gaugeStyles').hidden=gallery||current!==2;
  if(racing){highlight($('meterTabs'),0);stylePanel()}
  if(gallery){highlight($('faces'),current);caption();$('face').setAttribute('aria-expanded','true')}
  else selectSlot(slot);
  picker.showModal();
  for(const id of ['faces','stylePane','fieldPane'])$(id).scrollTop=0;
  if(gallery)$('faces').children[current].scrollIntoView({block:'nearest'});
  previewAll();
 }
 function step(delta){
  const {slot,index,count}=draft;
  const n=((slot??index)+delta+count)%count;
  if(slot==null){choosePreview(n);$('faces').children[n].scrollIntoView({block:'nearest'})}
  else selectSlot(n);
 }
 $('previewPrev').onclick=()=>step(-1);$('previewNext').onclick=()=>step(1);
 $('meterCancel').onclick=()=>{closePicker();draw()};
 picker.oncancel=e=>{e.preventDefault();closePicker();draw()};
 $('meterApply').onclick=()=>{
  const change=draft;closePicker();
  if(change.slot==null){choose(change.index);return}
  if(change.index===RACER){
   normalize(change);
   for(const key of ['product','variant','night','ceremony','sequence','ranges'])racer[key]=change[key];
   document.body?.classList.toggle('racerNight',racer.night);
   racer.choices.splice(0,3,...change.choices);saveRacer();
   ceremonyAt=-1;
  }else{
   choices[change.index]=change.choices;
   if(change.index===2)styles.splice(0,12,...change.styles);
   save();
  }
  draw();
 };
 [...$('dialLighting').children].forEach((b,i)=>b.onclick=()=>{
  draft.night=i===1;highlight($('dialLighting'),i);previewAll();
 });
 $('playSweep').onclick=()=>replay();
 $('endSweep').onclick=()=>replay(true);
 [...$('sweepModes').children].forEach((b,i)=>b.onclick=()=>{
  draft.sequence=i?'B':'A';
  highlight($('sweepModes'),i);replay();
 });
 $('autoSweep').onclick=()=>{
  draft.ceremony=!draft.ceremony;
  $('autoSweep').setAttribute('aria-checked',String(draft.ceremony));
  if(draft.ceremony)replay();else{previewAt=-1;previewMain()}
 };
 [...$('meterTabs').children].forEach((b,k)=>b.onclick=()=>panelTab(k===0));
 faces.forEach((name,i)=>card($('faces'),name,()=>choosePreview(i)));
 productTitles.forEach((name,i)=>card($('products'),name,()=>{
  previewAt=-1;draft.product=i;draft.variant=draft.variants[i];
  stylePanel();caption();previewAll();
 },i===3?'Racer Gauge':'ADVANCE'));
 ['바늘','막대','숫자'].forEach((name,i)=>card($('gaugeStyles'),name,()=>{
  draft.styles[draft.slot]=i;highlight($('gaugeStyles'),i);previewMain();
 }));
 groups.forEach(([name],i)=>{
  const b=node('button','',name);
  b.onclick=()=>{draft.group=i;editFields()};$('signalGroups').append(b);
 });
 $('face').onclick=()=>openPicker();
 $('tuneFace').onclick=()=>openPicker(0);
 $('previousFace').onclick=()=>choose(current-1);$('nextFace').onclick=()=>choose(current+1);
 canvas.onclick=e=>{
  if(!hit||picker.open||(!choices[current]&&current!==0))return;
  const rect=canvas.getBoundingClientRect(),px=e.clientX-rect.left,py=e.clientY-rect.top;
  if(current===RACER){
   if(!alone()){editing=false;FullView.on();return}
   if(poweredDown){ceremony();return}
   if(!editing){editing=true;draw();return}
   const remove=racer.count>1?dials.findIndex(q=>Math.hypot(px-(q.x+q.r*.78),py-(q.y-q.r*.78))<=Math.max(21,q.r*.16)):-1;
   if(remove>=0){
    for(const row of [racer.choices,racer.ranges,shown])row.push(row.splice(remove,1)[0]);
    racer.count--;saveRacer();draw();return;
   }
   if(plus&&Math.hypot(px-plus.x,py-plus.y)<=plus.r){racer.count++;saveRacer();draw();return}
   const k=dials.findIndex(q=>Math.hypot(px-q.x,py-q.y)<=q.r);
   if(k>=0){openPicker(k);return}
   editing=false;draw();return;
  }
  const x=(px-hit.x)/hit.scale,y=(py-hit.y)/hit.scale;
  if(x<0||x>=hit.width||y<0||y>=hit.height)return;
  if(current===0){
   const tx=x-(hit.wide?354:0),ty=y+(hit.wide?249:0);
   if(tx>=210&&tx<274&&ty>=445&&ty<497&&live.flip(0))draw();
   return;
  }
  if(current===1){
   if(hit.wide){if(y>=239&&y<331&&x>=303&&x<684)openPicker(x<494?0:1)}
   else if(y>=368&&y<456&&x>=49&&x<296){
    const k=x<172?0:1;
    if(y>=401&&live.flip(1,k))draw();else openPicker(k);
   }
  }else if(current===3)openPicker(hit.wide?Math.floor(x/350):Math.floor(y/168));
  else{
   const {cols,w,h}=grid(hit.wide);
   const k=Math.floor(y/h)*cols+Math.floor(x/w);
   if(dense&&y%h>h*.25&&live.flip(2,k))draw();else openPicker(k);
  }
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
  if(!active||document.hidden||Circuit.visible()||picker.open)return;
  const box=surface(canvas);
  if(!box)return;
  const {c,w,h}=box;
  if(current===RACER){hit={};if(h>26)racerFace(w,h)}
  else{
   const top=current===3||current===2?40:0;
   if(h<=top)return;
   c.translate(0,top);
   hit=live.face(current,w,h-top);hit.y+=top;
  }
  canvas.setAttribute('aria-label',faces[current]+' · '+visibleSignals().map(i=>labels[i]+' '+fmt(i)+units[i]+(i>=18&&i<=21&&values[i+11]!=null?' '+values[i+11]+'°C':'')).join(', '));
 }
 function choose(i){
  current=(i+faces.length)%faces.length;
  $('faceTitle').textContent=faces[current];$('faceNumber').textContent=pad(current+1)+' / '+pad(faces.length);
  $('face').setAttribute('aria-label','계기판 선택 · '+faces[current]);
  $('tuneFace').hidden=!choices[current];
  $('gaugeCount').hidden=current!==2;$('windowSize').hidden=current!==3;editing=false;
  document.body?.classList.toggle('racerFace',current===RACER);
  document.body?.classList.toggle('racerNight',current===RACER&&racer.night);
  if(current===RACER&&active)ceremony();else{ceremonyAt=-1;plates.length=0;setPower(false)}
  try{localStorage.setItem(pref,faces[current])}catch{}
  draw();
 }
 const periods=[...$('windowSize').children];
 periods.forEach((b,j)=>b.onclick=()=>{
  minutes=j?5:1;save();periods.forEach(el=>el.setAttribute('aria-pressed',String(el===b)));draw();
 });
 periods[minutes===5?1:0].click();countButtons[dense?1:0].click();choose(current);
 const refresh=()=>{if(picker.open)previewAll();else draw()};
 const repaint=()=>{plates.length=previewPlate.length=0;refresh()};
 const resize=new ResizeObserver(refresh);resize.observe(canvas);resize.observe($('meterPreview'));
 document.fonts.load('700 16px Chakra').then(repaint);
 for(const id of ['wheel','vfd',...Object.keys(rims).map(key=>'rim-'+key)])$(id).onload=repaint;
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
  // Old head units have 29 signals followed by three shift cues. Keep their IDs and pad only temperatures.
  if(Array.isArray(v)&&v.length===32)v=[...v.slice(0,29),null,null,null,null,...v.slice(29)];
  if(!Array.isArray(v)||v.length!==labels.length+3||!v.every(x=>x===null||Number.isFinite(x)))v=empty();
  if(!Number.isInteger(v[2])||v[2]<1||v[2]>6)v[2]=null;
  const changed=v.some((n,i)=>values[i]!==n);
  // Only a contiguous pair of valid samples can establish a change of gear.
  const t=performance.now();
  if(t-previousAt<=650&&v[2]!=null&&values[2]!=null&&values[2]!==v[2]&&
    values[1]>0&&v[1]>0&&values[0]>0&&v[0]>0)lastShift=Math.round(values[1]);
  previousAt=t;
  if(!v.slice(0,labels.length).some(Number.isFinite))lastShift=null;
  values.splice(0,values.length,...v);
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
  values.fill(null);previousAt=-Infinity;lastShift=null;
  if(Circuit.visible())strip();
  if(samples.length)samples.push({t:performance.now(),v:empty()});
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
  if(!on){ceremonyAt=-1;plates.length=0;setPower(false);closePicker();stop();return}
  if(!connection){start();if(current===RACER&&!Circuit.visible())ceremony()}
  else if(Circuit.visible()){closePicker();strip()}
  else draw();
 }};
})();
