// Regenerate with playwright-core on NODE_PATH and Chrome installed.
// Each cassette plate is drawn here, with clearances for the live cartridge,
// counter, needles and lights in SpectroFace. No product photos are packaged.
const {chromium}=require('playwright-core');
const path=require('node:path');
const fs=require('node:fs');

// Store the same 16-bit colours that the head unit displays. A BMP without the
// three explicit BI_BITFIELDS masks would be interpreted as RGB555.
async function save565(page,folder,name){
  const {width,height,rows}=await page.evaluate(()=>{
    const canvas=document.querySelector('canvas');
    const {width,height}=canvas;
    const rgba=canvas.getContext('2d').getImageData(0,0,width,height).data;
    // Shared Bayer threshold for the three channels keeps the brushed metal gradients smooth.
    const bayer=[0,8,2,10,12,4,14,6,3,11,1,9,15,7,13,5];
    const row=new Uint8Array((width*2+3)&~3),rows=[];
    for(let y=height-1;y>=0;y--){
      for(let x=0,i=y*width*4;x<width;x++,i+=4){
        if(rgba[i+3]!==255)throw new Error('RGB565 requires an opaque image');
        const t=(bayer[(y&3)*4+(x&3)]+0.5)/16;
        const r=Math.floor(rgba[i]*31/255+t),g=Math.floor(rgba[i+1]*63/255+t),b=Math.floor(rgba[i+2]*31/255+t);
        row[x*2]=(g<<5)|b;
        row[x*2+1]=(r<<3)|(g>>3);
      }
      rows.push(btoa(String.fromCharCode(...row)));
    }
    return {width,height,rows};
  });
  const pixels=Buffer.concat(rows.map(row=>Buffer.from(row,'base64')));
  const header=Buffer.alloc(66);
  header.write('BM');
  header.writeUInt32LE(header.length+pixels.length,2);
  header.writeUInt32LE(header.length,10);
  header.writeUInt32LE(40,14);
  header.writeUInt32LE(width,18);
  header.writeUInt32LE(height,22);
  header.writeUInt16LE(1,26);
  header.writeUInt16LE(16,28);
  header.writeUInt32LE(3,30);
  header.writeUInt32LE(pixels.length,34);
  header.writeUInt32LE(0xf800,54);
  header.writeUInt32LE(0x07e0,58);
  header.writeUInt32LE(0x001f,62);
  const dir=path.resolve(__dirname,'../assets',folder);
  fs.mkdirSync(dir,{recursive:true});
  fs.writeFileSync(path.join(dir,name+'.bmp'),Buffer.concat([header,pixels]));
}

// Keep the source images outside the APK. Use their native size and quantize only once.
async function convertArtwork(page,folder,files){
  for(const file of files){
    const source=fs.readFileSync(path.join(__dirname,folder,file));
    const mime=file.endsWith('.jpg')?'jpeg':'png';
    await page.setContent('<canvas></canvas>');
    await page.evaluate(async url=>{
      const img=new Image();
      img.src=url;
      await img.decode();
      const canvas=document.querySelector('canvas');
      canvas.width=img.naturalWidth;
      canvas.height=img.naturalHeight;
      canvas.getContext('2d').drawImage(img,0,0);
    },'data:image/'+mime+';base64,'+source.toString('base64'));
    await save565(page,folder,path.parse(file).name);
  }
}

async function exportPanels(){
  const browser=await chromium.launch({channel:'chrome'});
  try {
    const page=await browser.newPage({viewport:{width:800,height:428}});
    await page.setContent('<body style="margin:0"><canvas width="800" height="428"></canvas></body>');
    for(const model of ['KD-A7','KD-65','KD-85','KD-D4','TC-RX80ES','KX-W602']){
      await page.evaluate(paint,model);
      await save565(page,'deck',model);
    }
    // The transparent tape still uses its RGBA source, including the reel cut-outs.
    await convertArtwork(page,'deck',['display.png','key.png','vu.png','well.jpg']);
    await convertArtwork(page,'car-audio',['night.jpg','pioneer.jpg','alpine.jpg','kenwood.jpg','mcintosh.jpg','bremen.jpg']);
  } finally {await browser.close();}
}
function paint(model){
  // Work at 4x in absolute 800 x 480 dashboard coordinates, clipping the navigation.
  const res=4, surface=document.createElement('canvas');
  surface.width=800*res; surface.height=428*res;
  const c=surface.getContext('2d',{alpha:false});
  c.scale(res,res);c.translate(0,-52);
  const dark=model==='TC-RX80ES'||model==='KX-W602', early=model==='KD-65', amber=model==='KD-85';
  const ink=dark?'#d5d1c8':'#201f1c', white='#f6f5ec', gold='#edb87d', goldInk='#988254', black='#080807';
  const pi=Math.PI;
  let seed=972;
  function rand(){seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed/4294967296;}
  function grad(g,stops){
    stops.forEach((s,i)=>Array.isArray(s)?g.addColorStop(...s):g.addColorStop(i/(stops.length-1),s));
    return g;
  }
  const h=(x,w,...colors)=>grad(c.createLinearGradient(x,0,x+w,0),colors);
  const v=(y,b,...colors)=>grad(c.createLinearGradient(0,y,0,y+b),colors);
  const rad=(x,y,r,...colors)=>grad(c.createRadialGradient(x,y,0,x,y,r),colors);
  function box(x,y,w,b,color,r=0){
    c.fillStyle=color;
    if(!r)c.fillRect(x,y,w,b);
    else {c.beginPath();c.roundRect(x,y,w,b,r);c.fill();}
  }
  function rule(x,y,X,Y,w,color){
    c.strokeStyle=color;c.lineWidth=w;c.beginPath();c.moveTo(x,y);c.lineTo(X,Y);c.stroke();
  }
  function frame(x,y,w,b,color=ink,weight=.6){
    c.strokeStyle=color;c.lineWidth=weight;c.strokeRect(x,y,w,b);
  }
  function poly(points,color){
    c.beginPath();for(let i=0;i<points.length;i+=2)c.lineTo(points[i],points[i+1]);
    c.closePath();c.fillStyle=color;c.fill();
  }
  function circle(x,y,r,color){
    c.fillStyle=color;c.beginPath();c.arc(x,y,r,0,pi*2);c.fill();
  }
  function halo(x,y,r,color){circle(x,y,r,rad(x,y,r,color,color.slice(0,7)+'00'));}
  function shadow(x,y,blur,fn,color='#080604af'){
    c.save();c.shadowColor=color;c.shadowOffsetX=x*res;c.shadowOffsetY=y*res;c.shadowBlur=blur*res;fn();c.restore();
  }
  function text(label,x,y,size=7.3,color=ink,bold=500,align='center',width=200,family='Arial'){
    c.font=bold+' '+size+'px '+family;c.fillStyle=color;c.textAlign=align;c.fillText(label,x,y,width);
  }
  function nameplate(y){
    shadow(.7,1,1,()=>text('JVC',53,y,21,'#191915',1000,'center',45,'Arial Black,Arial'), '#00000078');
    text(model,112,y,10.3,ink,500);
    text('STEREO  CASSETTE  DECK',213,y,10,ink,400,'center',145);
    box(297,y-7,7,7,ink);rule(297,y-1,304,y-6,1.2,white);
    text('Super',321,y,7.7);text('ANRS',353,y,10,ink,700,'center',42);
  }
  // Long, diffuse reflections, short tool marks and an edge rolled towards the light.
  function alloy(x,y,w,b,shade='silver'){
    const tones={
      silver:['#aba89f','#d7d3c8','#eeeae0','#c2bfb7','#e3e0d7','#aaa9a4'],
      bright:['#cecbc2','#faf6e9','#dad5c9','#b9b7b0','#eeede6','#c7c5bd'],
      smoke:['#242324','#3a3531','#4b443e','#423d39','#302d29','#1a1917'],
      black:['#121216','#29292b','#383637','#28262b','#1c1c1d','#101013'],
      ivory:['#bfb7a6','#f7f2df','#e6e0d3','#cfc7b8','#f5efdc','#c1bbb3']
    };
    box(x,y,w,b,h(x,w,...tones[shade]));
    box(x,y,w,b,v(y,b,'#ffffff38','#ffffff05','#c4bbaa08','#40270d16','#0a030233'));
    for(let i=0;i<b*5;i++){
      const l=rand()*.72,t=y+rand()*b;
      box(x+l*w,t,(1-l)*rand()*w,.26+rand()*.34,rand()<.5?'#ffffff12':'#14050010');
    }
    box(x,y,w,.95,'#ffffff9a');box(x,y+b-1,w,1,'#05030085');
    box(x,y,.6,b,'#ffffff75');box(x+w-.6,y,.6,b,'#19160d6c');
  }
  function chassis(top,end,style,vents=false){
    box(0,52,800,428,v(52,428,'#0e0d0c','#181513','#100d0c','#241f1a','#070707'));
    box(0,359,800,121,v(359,121,'#1d1713','#39312b','#171616','#0b0b0b'));
    for(let i=0;i<1100;i++)box(rand()*790,362+rand()*118,rand()*217,.45,rand()>.5?'#fff0ce09':'#07050322');
    const base=459;
    shadow(1,4,12,()=>box(12,base-16,776,31,'#050403',7),'#000000ed');
    for(const x of [50,665]){
      box(x,base-3,85,20,h(x,85,'#0b0909','#3e3833','#161412','#3b3531','#050504'),5);
      box(x,base+5,85,9,h(x,85,'#161211',dark?'#846951':'#948775','#39352e','#5e5347','#10100e'));
      box(x,base+7,85,1,'#ffffff29');
    }
    const cap=dark?['#242423','#373637','#393839','#1b1918']:['#77736c','#aaa7a0','#d3d0c7','#a29c91'];
    poly([9,top,43,58,756,58,791,top],h(9,780,...cap));
    poly([10,top,43,58,756,58,790,top],v(58,top-58,'#09050377','#1812081f','#ffffff1a'));
    if(vents)for(let i=0;i<4;i++)for(let j=0;j<55;j++){
      const x=400+(j-27)*(5.9+i*.08),y=62+i*4;
      rule(x,y+1,x+(x-400)*.008,y+3,.95,'#ffffff60');
      rule(x,y,x+(x-400)*.008,y+2.3,1.5,'#141310');
    }
    box(8,top,784,end-top+5,'#09090a',2);
    alloy(8,top,784,end-top,style);box(8,top,784,2,v(top,2,'#ffffffaa','#ffffff00'));
    box(8,end-3,784,3,v(end-3,3,'#00000023','#00000095'));
  }
  function rim(x,y,w,b){
    box(x-1,y-1,w+2,b+2,v(y,b,'#221f1a','#ada69b','#fffbed'),1);
    box(x,y,w,b,'#161512',1);
  }
  function window(x,y,w,b,color='#11100e'){
    rim(x-2,y-2,w+4,b+4);
    box(x,y,w,b,color);
    box(x,y,w,b,v(y,b,'#000000bb',[.125,'#00000000'],[.88,'#00000000'],'#00000061'));
    box(x,y,w,b,h(x,w,'#00000090',[.04,'#00000000'],[.94,'#00000000'],'#000000aa'));
  }
  function glint(x,y,w,b){
    box(x,y,w,b,grad(c.createLinearGradient(x,y+b,x+w*.55,y),
      ['#adb9dd03',[.45,'#c6e2ff0f'],[.46,'#fffefe03'],[.87,'#fffefe09'],'#ffffff00']));
    box(x,y,w,.8,'#f9ffec50');
  }
  function satin(x,y,w,b,deep=false){
    const colors=deep?['#49494b','#303132','#202021','#1b1c1e','#111113']:
      ['#fffdf4','#d8d7d1','#b1aea8','#878684','#f6f3e7'];
    shadow(1.4,2,2,()=>box(x,y,w,b,v(y,b,...colors),.8));
    box(x,y,w,b,h(x,w,'#ffffff32','#ffffff00','#06020018'));
    box(x,y,w,.8,deep?'#777':'#fff');box(x,y+b-1,w,1,'#00000062');
  }
  function button(x,y,w,b,isDark=false){
    rim(x-1,y-1,w+2,b+2);satin(x,y+1,w,b-2,isDark);
  }
  function dial(x,y,r,a=0,deep=false,graduated=true){
    if(graduated)for(let i=-15;i<=15;i++){
      const t=i*pi/18,L=r+(i%3?4:6);
      rule(x+Math.sin(t)*(r+2),y-Math.cos(t)*(r+2),x+Math.sin(t)*L,y-Math.cos(t)*L,.65,ink);
      if(i%3===0&&r>20)text((i+15)/3,x+Math.sin(t)*(L+4),y-Math.cos(t)*(L+4)+2.2,6.8);
    }
    const chrome=deep?['#121214','#535155','#1a191b','#090909','#27262a','#131316']:
      ['#453e39','#faf6ed','#847e73','#fdfcf8','#746e64','#ebe8e0','#494641'];
    const bezel=h(x-r,r*2,...chrome);
    shadow(r*.13,r*.19,r*.21,()=>circle(x,y,r+1,'#161512'),'#080504c7');
    circle(x,y,r,bezel);
    const cy=y+r*.15,R=r*.89;
    circle(x,cy,R+1,deep?'#050505':'#e7e4db');
    circle(x,cy,R,grad(c.createConicGradient(.76,x,cy),deep?
      ['#0b0b0c','#202024','#101011','#302e31','#181819','#232325','#0b0b0c']:
      ['#a29a8c','#e8e3d9','#aaa69c','#fffef9','#bdb9b1','#e2ded2','#949089','#eae4d9','#b1aba4','#faf8f2','#a29a8c']));
    for(let i=2;i<R;i+=.8){c.lineWidth=.19;c.strokeStyle='#26180826';c.beginPath();c.arc(x,cy,i,0,pi*2);c.stroke();}
    if(a!==null){
      const t=a*pi/180;
      rule(x+Math.sin(t)*R*.64,cy-Math.cos(t)*R*.64,x+Math.sin(t)*R,cy-Math.cos(t)*R,deep?1.8:1.2,deep?'#c94436':'#28241e');
    }
  }
  function jack(x,y,r=10){
    circle(x,y+.9,r+1,'#fffbefbf');circle(x,y,r+1,'#29231d');circle(x,y,r,h(x-r,r*2,'#3a3028','#fff8d9','#88705a','#ecd8ad','#4a4039'));
    circle(x,y,r*.75,'#181411');circle(x,y+.6,r*.61,'#020202');circle(x,y+r*.56,r*.1,'#5d4831');
  }
  function toggle(x,y,name,on,round=false){
    text(name,x,y-26,7.1,ink,500,'center',43);
    rim(x-6,y-19,12,38);
    const cy=y+(on?-8:8);
    if(round)dial(x+1,cy,8,null,false,false);
    else {box(x-5,cy-3,10,14,'#3a3634');satin(x-6,cy-3,12,13);}
  }
  function lamp(x,y,color){
    circle(x,y,4.9,'#eee9de');circle(x,y-.45,4.5,'#3a3731');
    circle(x,y,3.5,color||'#16251b');
    if(color)halo(x,y,10,color+'77');
    circle(x-.7,y-1,1,'#ffffff7f');
  }
  function counter(x,y){
    rim(x-22,y-12,44,24);box(x-21,y-11,42,22,black);
    for(let i=0;i<3;i++){
      const cx=x-13+i*13;
      box(cx-6,y-10,12,20,v(y-10,20,'#070607','#333236','#131316','#080808'));
      box(cx-6,y-10,12,4,'#17161573');
    }
  }
  function emblem(x,y){
    box(x-12,y-9,24,18,'#141414');
    box(x-8,y-7,16,3,white,1);box(x-8,y+4,16,3,white,1);
    text('SA',x,y+2.6,7.8,white,900);
  }
  function symbol(id,x,y,color=ink,size=4){
    if(id==='stop')box(x-size*.8,y-size*.8,size*1.6,size*1.6,color);
    if(id==='pause')for(const sign of [-1,1])box(x+sign*size*.54-size*.21,y-size,size*.43,size*2,color);
    if(id==='rec')circle(x,y,size*.86,color);
    if(id==='play'||id==='left'||id==='rev'||id==='ff'){
      const d=id==='rev'||id==='left'?-1:1;
      for(const mid of id==='ff'||id==='rev'?[x-size,x+size]:[x])
        poly([mid-d*size*.8,y-size,mid+d*size,y,mid-d*size*.8,y+size],color);
    }
  }
  function tapeSlot(x,y,w,b){
    window(x,y,w,b,'#1c1916');
    for(const mid of [x+w*.21,x+w*.79]){
      circle(mid,y+b*.54,15,'#0c0b0a');circle(mid,y+b*.54,12,'#3a3731');circle(mid,y+b*.54,7,'#141313');
    }
    box(x+w*.4,y+b*.41,w*.2,b*.2,v(y+b*.41,b*.2,'#704415','#d9902c','#51290e'));
  }


  function verticalMeter(cx,sign,lit){
    const x=cx-30,y=117;
    const light=lit?'#ffcc89':'#64eedc';
    window(x,y,60,128,lit?h(x,60,'#c78a50','#ffdda4','#fff0d4','#ffdb9b','#c58442'):
      h(x,60,'#324442','#45605c','#51706a','#263835'));
    box(x+(sign===1?58:0),y,2,128,v(y,128,'#f4e0ab35',light,'#f4e0ab55'));
    const labels=['20','10','7','5','3','1','0','1','3','5'];
    const ox=cx-95*sign;
    for(let i=0;i<19;i++){
      const a=(25-50*i/18)*pi/180,co=Math.cos(a)*sign,si=Math.sin(a);
      const col=i>=12?(lit?'#b3301e':'#ff8558'):(lit?'#422315':light);
      const lineEnd=i%2===0?105:100;
      rule(ox+co*94,181+si*94,ox+co*lineEnd,181+si*lineEnd,i%2?.62:.96,col);
      if(i%2===0){
        text(labels[i/2],ox+co*113,181+si*113+2.5,8.1,col,600);
        if(i<14)text(['10','20','40','60','80','90','100'][i/2],ox+co*83,181+si*83+2,5.7,col);
      }
    }
    text('VU',cx-14*sign,232,8.5,lit?'#50332c':'#7efae9',600);
    text(sign===1?'RMS':'PEAK',cx,128,6.5,lit?'#603c2c':'#95f3dd');
    glint(x,y,60,128);
  }
  function verticalBank(lit){
    const mid=lit?347:335,pitch=lit?29:26;
    const base=lit?222:227,top=lit?132:129;
    const color=lit?'#211e18':'#363226';
    text('SPECTRO-PEAK  LEVEL  INDICATOR',mid,lit?241:120,7.45,color);
    for(let i=0;i<6;i++){
      const y=top+(base-top)*i/5;
      rule(mid-67,y,mid+67,y,.65,'#312a26bb');
      text(['+6','+3','0','−5','−10','−20'][i],mid-73,y+2,6.4,color);
      for(let j=-2;j<2;j++)box(mid+(j+.5)*pitch-2.7,y-.6,5.4,1.2,'#544d43');
    }
    for(let i=0;i<5;i++){
      const cx=mid+(i-2)*pitch;
      box(cx-3.25,top-4,6.5,base-top+9,h(cx-3.25,6.5,'#58534d','#ede8de','#51453e'));
      box(cx-2,top-1,4,base-top+3,v(top,base-top,'#2e1c19','#180e0d','#400d16'));
      text(['100Hz','300Hz','1kHz','3kHz','10kHz'][i],cx,base+(lit?10:15),6.25,color);
    }
  }
  function springKeys(){
    alloy(485,278,278,84,'silver');
    box(496,310,256,43,v(310,43,'#030302','#1b1917','#28221e','#0a0807'));
    const names=['STOP/EJECT','REWIND','REC','PLAY/REC','FF','PAUSE'];
    const icons=['stop','rev','rec','play','ff','pause'];
    for(let i=0;i<6;i++){
      const x=518+i*42;
      symbol(icons[i],x,293,ink,3.2);
      text(names[i],x,305,7,ink,600,'center',40);
      shadow(2,3,3,()=>poly([x-16,312,x+16,312,x+20,340,x-20,340],'#181613'));
      poly([x-16,312,x+16,312,x+19,336,x-19,336],v(312,24,'#242322','#676460','#999792','#cecbc3','#acaaa4'));
      satin(x-19,335,38,7);
      rule(x-16,315,x-18,334,.85,'#d6d4ca');
    }
    rule(599,285,728,285,.6,ink);rule(599,285,599,289,.6,ink);rule(728,285,728,289,.6,ink);
    text('TIMER STANDBY',724,283,5.9);
  }
  function earlyDeck(){
    chassis(78,380,early?'ivory':'silver');
    nameplate(99);
    for(let i=0;i<3;i++){
      const y=134+45*i;jack(46,y,10.7);
      text(['L','R','PHONES'][i],46,y+19,7.1);
    }
    text('MIC',70,160,7.7);
    if(early){
      shadow(.5,2,3,()=>alloy(87,107,384,151,'ivory'),'#402f1c41');
      counter(440,160);text('RESET',440,193,7.2);button(430,199,20,13);
    }else{
      window(86,108,354,148,h(86,354,'#5c5750','#999084','#877e70','#908a81','#625c52'));
      glint(86,108,354,148);
    }
    verticalMeter(125,1,amber);verticalMeter(222,-1,amber);
    if(early){text('REC',174,128,6.3);lamp(174,138);}
    text('SUPER',174,early?165:141,6.1);text('ANRS',174,early?172:148,6.2);
    lamp(174,early?181:158,early?'#51c2ac':null);
    if(early)text('ANRS',174,213,6.5);
    lamp(174,early?224:208,early?'#90ef87':'#b7fa19');
    if(amber)text('ANRS',174,223,6.3);
    verticalBank(amber);
    text('INPUT  LEVEL   L  ◉  R',early?193:145,274,8.6);
    const x=early?193:145;
    dial(x,325,36,early?-65:-120);
    text('MIN',x-35,370,6.5);text('MAX',x+35,370,6.5);
    if(early){
      text('POWER',51,292,8);
      circle(51,323,19,'#7d1813');dial(51,323,15.5,null,false,false);
      text('ON     OFF',51,357,6.8);
    }
    const input=early?112:52;
    toggle(input,326,'INPUT SELECT',true,true);
    for(const [i,f] of ['LINE','MIC','DIN'].entries())text(f,input-19,314+i*14,6.1);
    const a=early?273:231;
    text('SUPER',a-21,311,5.9);text('ON',a-19,326,6);text('OFF',a-19,343,6);
    toggle(a,326,'ANRS',false,true);
    text('TAPE  SELECT',a+60,289,7.4);
    text('70',a+26,313,6.7);text('120',a+26,345,6.7);
    toggle(a+42,326,'EQ',true,true);toggle(a+81,326,'BIAS',false,true);
    text('SA',a+65,311,6.3);text('Fe-Cr',a+64,328,5.5);text('SF',a+64,343,6.3);
    for(let i=0;i<2;i++){
      const xx=a+130+i*51;
      text(i?'OUTPUT LEVEL':'REC EQ',xx,295,7.4,ink,500,'center',49);
      dial(xx,324,15,i?27:-31);text(i?'MIN      MAX':'−         +',xx,354,7.2);
    }
    for(let i=0;i<2;i++){
      const xx=a+94+51*i;
      text(i?(early?'MEMORY':'TIMER'):'SPECTRO-PEAK',xx,267,6.1);
      button(xx-11,271,22,10);text('ON',xx-18,277,5.3);
    }
    if(early){
      shadow(1,3,5,()=>box(480,102,286,265,'#2b2825',4));
      alloy(482,104,282,260,'silver');
      alloy(484,108,278,168,'bright');
      box(484,108,278,4,v(108,4,'#ffffff','#999792'));
      tapeSlot(530,139,188,92);
      emblem(624,253);springKeys();
    }else{
      shadow(2,3,4,()=>box(451,103,263,262,'#0f0e0d'));
      alloy(455,105,256,256,'silver');
      box(458,106,252,162,v(106,162,'#373532','#282723','#474440','#242321'));
      alloy(460,108,249,5,'smoke');tapeSlot(484,131,201,117);
      for(let x of [477,692])dial(x,245,6.8,null,false,false);
      alloy(457,267,253,31,'silver');emblem(583,283);
      for(let x of [472,696]){
        circle(x,282,4.5,'#58504b');circle(x,282,3.3,'#272522');
        rule(x-2,280,x+2,284,.85,'#080707');rule(x-2,284,x+2,280,.85,'#080707');
      }
      for(const [i,id] of ['rev','ff','play','stop','rec','pause'].entries()){
        const cx=485+i*40;
        symbol(id,cx,307,ink,3.45);
        text(['REWIND','FF','PLAY/REC','STOP','REC','PAUSE'][i],cx,318,7.25,ink,500,'center',38);
        circle(cx,338,16.7,'#24201d');dial(cx,338,14.4,null,false,false);
      }
      text('MEMORY',752,122,7.6);button(738,129,27,12);
      counter(751,176);text('RESET',751,206);button(739,212,24,13);
      button(729,253,44,13);text('EJECT',751,278);
      text('POWER',751,308,8);circle(751,335,20,'#7b2a21');dial(751,335,17,null,false,false);
      text('ON    OFF',751,367,7);
    }
  }


  function scale(x,top,height,reverse=false){
    for(let i=0;i<9;i++){
      const y=top+i*height/8;
      rule(x,y,x+(reverse?-5:5),y,.7,'#c9cabf');
      text(['+9','6','3','0','3','5','7','10','20'][i],x+(reverse?11:-9),y+2.3,6.2,'#e0dfd8');
    }
  }
  function slots(xs,base,n,pitch,width,labels,tint){
    xs.forEach((x,j)=>{
      for(let i=0;i<n;i++)box(x-width/2,base-pitch*i-1,width,pitch-1.5,tint);
      text(labels[j],x,base+12,6.7,'#e2e3df',500,'center',width+1);
    });
  }
  function a7(){
    chassis(94,368,'silver',true);
    nameplate(118);
    shadow(1,1,4,()=>alloy(19,129,450,223,'silver'));
    window(30,146,388,99,h(30,388,'#191710','#443221','#352c1c','#15110a','#080c13','#050910'));
    for(let j=0;j<2;j++){
      const x=82+j*100;
      frame(x-48,151,96,89,'#8a78644d');
      text('VU',x,174,11,'#d3c194');
      text(j?'PEAK':'RMS',x,232,7.2,'#ccb68d');
      halo(x,194,43,'#aaff611f');
      box(x-41,188,82,2.5,'#b6e771');
      for(let i=0;i<19;i++){
        const l=x-41+i*4.32;
        const tilt=(i-9)*.24;
        poly([l,194,l+3.65,194,l+3.65-tilt,201,l-tilt,201],i<12?'#a9d665':'#e2c164');
        if(i%3===0)text((j?['−36','24','12','6','3','1','0']:['−36','30','24','18','12','6','0'])[i/3],l+2,212,6.8,'#ece3b6');
      }
      text('0      20      40      60      80     100  %',x,185,5.15,'#e3e3af',400,'center',84);
    }
    box(232,151,183,88,'#070c14');
    scale(247,164,60);scale(400,164,60,true);
    slots([258,276,294,312,330,348,366,389],222,15,4,12,
          ['40','150','400','1k','2.4k','6k','12.5k','TOTAL'],'#11222c');
    glint(30,146,388,99);
    text('SPECTRO      PEAK',309,257,6.8);text('PEAK',389,257,6.8);
    for(let i=0;i<2;i++){
      const y=150+i*19;
      box(425,y,37,12,'#7c78736e');frame(425,y,37,12,'#484643');
      box(428,y+5,7,2,i?'#5aef27':'#1b1b19');text(i?'ANRS':'SUPER',450,y+8,6.8);
    }
    text('SPECTRO   PEAK',444,197,6.3);button(430,202,27,10);
    text('PEAK    HOLD',444,231,6.6);button(430,236,27,10);
    const lines=[22,72,142,180,218,298,347,421,466];
    const titles=['PHONES','MIC','INPUT','ANRS','TAPE SELECT','REC EQ','INPUT LEVEL','OUTPUT LEVEL'];
    for(let i=0;i<8;i++){
      const x=lines[i],w=lines[i+1]-x;
      frame(x,265,w,82,'#423e34',.72);
      box(x+.35,265,w-.7,11,'#191814');text(titles[i],x+w/2,273,7.4,'#f2ede3',400,'center',w-4);
    }
    jack(47,308);jack(90,308);jack(123,308);
    text('L',90,290,7);text('R',123,290,7);
    toggle(161,313,'',false);toggle(199,313,'',true);
    toggle(239,313,'',true);toggle(274,313,'',false);
    for(const [i,f] of ['METAL','SA','SF'].entries())text(f,257,303+i*11,5.4);
    text('LINE',161,340,6.6);text('SUPER',199,340,6.6);
    dial(322,310,14,15);dial(384,311,25,94);dial(443,310,14,53);
    shadow(1,2,5,()=>box(477,126,234,228,'#131312',2));
    alloy(479,129,230,172,'bright');
    tapeSlot(497,149,194,125);
    emblem(594,283);
    box(479,304,230,48,v(304,48,'#504f4d','#acaead','#727782','#585d65'));
    for(let i=0;i<7;i++){
      const x=498+i*32;
      text(['REW','FF','PLAY','STOP','REC','PAUSE','REC MUTE'][i],x,318,6.8,ink,500,'center',30);
      button(x-13,324,26,15);
      if(i<6)symbol(['rev','ff','play','stop','rec','pause'][i],x,332,'#141418',3.6);
    }
    box(718,99,68,20,'#192436');text('METAL',735,113,10,'#fafcfc',900,'center',31);
    text('TAPE',769,107,6.6,white);text('COMPATIBLE',769,115,5.6,white,600,'center',29);
    frame(718,120,68,111,'#433f34');text('MEMORY',752,136,8);text('AUTO REW',752,146,7.6);
    button(735,154,34,10);text('STOP    OFF    PLAY',752,176,6.1);
    counter(742,205);button(770,196,10,18);
    frame(718,236,68,40);button(724,250,31,13);text('EJECT',771,260,7.2);
    frame(718,282,68,69);box(718,282,68,11,ink);text('POWER',752,290,7.6,white);
    text('TIMER  STANDBY',752,305,7);button(727,310,21,9);text('OFF',767,317,6.9);
    button(725,330,32,13);text('ON',771,339,6.7);
  }
  function d4(){
    chassis(88,373,'ivory',true);
    nameplate(111);frame(388,103,40,9);text('DOLBY SYSTEM',408,110,5.5);
    window(25,124,339,103,h(25,339,'#161318','#0b0c10','#171214'));
    text('SPECTRO',51,164,7.3,white);text('PEAK',51,174,7.3,white);text('INDICATOR',51,184,7.1,white);
    text('SPECTRO   PEAK',147,139,6.8,white);
    text('VU     PEAK      VU',230,139,6.7,white);
    scale(84,145,59);scale(262,145,59,true);
    slots([101,122,143,164,185,212,230,248],204,16,4,15,
          ['63','250','1k','4k','12.5k','RMS','TOTAL','PK'],'#14242d');
    text('PROGRAM NUMBER',316,143,6.4,white);
    text('MULTI COUNTER',316,161,7.4,white);text('MINUTE    SECOND',316,209,6.9,white);
    glint(25,124,339,103);
    box(23,232,343,11,'#25437a');text('M U L T I F U N C T I O N   C O U N T E R',146,240,7.1,white);
    text('MUSIC SCAN     RESET     MEMORY',305,240,6.2,white);
    text('20-PROGRAM MUSIC SCAN  •  REMAINING TIME COUNTER  •  STOP WATCH',143,254,6.5);
    for(let i=0;i<3;i++)button(263+i*34,248,30,11);
    frame(372,122,54,138,'#6d6558');
    for(let i=0;i<2;i++){
      const y=159+i*64;
      text(i?'TAPE LENGTH':'COUNTER MODE',399,y-24,6.6,ink,500,'center',52);
      dial(399,y,12,i?64:-35);
      text(i?'C-46     C-60     C-90':'TIME        MEMORY',399,y+24,5.8);
    }
    button(42,286,36,12);text('POWER',60,280,7.3);text('ON    OFF',101,295,6.1);
    for(let i=0;i<3;i++){jack(43+i*38,337,10);text(['PHONES','L   MIC','R   MIC'][i],43+i*38,319,7.4);}
    for(const [i,x] of [173,210,235,273,298].entries()){
      toggle(x,329,'',i%2===0);text(['LINE','OFF','DOLBY','SA','SF'][i],x,358,6.4);
    }
    text('INPUT',173,294,7.6);text('NR SYSTEM',222,294,7.6);
    text('TAPE SELECT',285,294,7.6);
    dial(356,321,31,-61);
    text('REC LEVEL',405,290,7.4,ink,500,'center',38);
    text('L       R',410,303,6.8);
    shadow(2,2,3,()=>box(434,120,241,230,'#100e0b'));
    alloy(438,124,233,194,'smoke');tapeSlot(459,140,191,127);
    for(const x of [439,650]){
      box(x,128,20,185,h(x,20,'#60513d','#8a7b62','#a4957b','#86785f'));
      box(x,127,20,21,v(127,21,'#1e1c18','#9b8f79','#5a4e3c'));
    }
    alloy(464,269,182,34,'silver');text('METAPERM HEAD',555,290,11,ink,400,'center',133,'Times New Roman');
    box(474,301,161,16,v(301,16,'#9d9483','#201d18','#080707'));
    alloy(438,318,233,29,'bright');
    for(const [i,x] of [707,744].entries()){
      symbol(i?'ff':'rev',x-8,126,ink,3.8);text(i?'CUE':'REV',x+7,129,8);
      button(x-16,136,32,16);
    }
    box(762,134,23,16,'#304a7f');text('MUSIC',773,141,6.4,white);text('SCAN',773,148,6.4,white);
    for(let i=0;i<3;i++){
      const y=176+i*42;
      button(692,y,i===2?47:68,17);
      symbol(['play','stop','rec'][i],696,y-7,ink,3.3);
      text(['PLAY','STOP','REC'][i],772,y+15,7.5);
      if(i!==1)box(765,y-1,14,6,'#2a2620');
    }
    button(692,300,31,14);button(728,300,31,14);
    text('PAUSE',707,327,7.5);text('REC MUTE',747,327,7);
    symbol('pause',697,293,ink,3.5);button(689,337,58,17);text('EJECT',768,348,8);
  }


  function sony(){
    chassis(90,368,'black');
    box(12,102,776,239,h(12,776,'#090909','#101012','#020203'));
    alloy(13,105,69,237,'black');
    text('SONY',47,129,19,'#deddd9',900,'center',64,'Times New Roman');
    button(22,150,51,27,true);text('POWER',48,166,8.4,white,700);
    text('ON / STANDBY',48,190,6.8);
    text('TIMER',48,214,7.3);
    text('REC   OFF   PLAY',48,225,6.3);button(34,231,26,9,true);
    button(22,303,50,24,true);text('EJECT',47,318,7.4);
    // Door, smoke glass and the separately printed lower rail.
    window(89,109,224,170,v(109,170,'#393535','#211e21','#0d0b0c','#343132'));
    tapeSlot(109,134,185,108);
    for(const x of [100,302])for(const y of [119,267]){
      circle(x,y,6,'#0a0808');circle(x,y,5,h(x-5,10,'#18191a','#8b8580','#282428'));
      circle(x,y,4,rad(x-2,y-2,7,'#9c9184','#161515'));
    }
    glint(90,109,222,169);
    text('AUTO REVERSE',201,265,12.5,gold,600);
    for(const sign of [-1,1]){
      let x=201+sign*54;
      poly([x,256,x+sign*14,261,x,266],gold);poly([x+sign,257,x+sign*10,261,x+sign,265],'#161418');
    }
    alloy(87,284,228,56,'black');
    text('LC-OFC  LASERAMORPHOUS HEAD',157,311,7.3,gold);
    frame(229,303,78,10,gold);text('DOLBY B-C NR HX PRO',268,311,6.2,gold,500,'center',73);
    window(321,109,242,170,v(109,170,'#171317','#121316','#22191d','#101011'));
    text('LINEAR COUNTER',358,130,7.4,white);
    text('MEMORY',358,175,7.7,'#5d4e4a');text('DIRECTION',358,192,7.6,'#bcf7ff');
    text('DOLBY NR    C',358,227,7.4,'#c5faff');
    frame(337,239,42,11,'#9cbabb');text('CrO₂',358,247,8.7,'#b1dbdb');
    slots([401,419,437,455,473],246,23,4.7,13,['100','300','1k','3k','10k'],'#29252a');
    slots([507,528],246,23,4.7,16,['RMS','PK'],'#272528');
    for(let i=0;i<=5;i++){
      text(i*2,389,248-i*21,6.6,'#d3ebf1');
      text(['−40','−20','−10','0','+4','+10'][i],547,248-i*21,6.6,i<3?'#b9e8f6':'#f89257');
    }
    for(let i=0;i<13;i++){
      box(489,141+i*3.5,2,2,'#ea8049');
      box(537,141+i*3.5,2,2,'#ea8049');
    }
    text('SPECTRUM ANALYZER',437,272,7.2);text('PEAK PROGRAM',520,272,7.2);
    glint(321,109,242,170);
    for(let i=0;i<2;i++){
      const x=570+54*i;
      satin(x,108,52,28,true);symbol(i?'ff':'rev',x+26,122,'#bababa',4.6);
      satin(x,140,52,50,true);symbol(i?'play':'left',x+26,165,'#111111',6.7);
    }
    satin(570,194,64,45,true);symbol('stop',602,216,'#c3c4c1',5.2);
    satin(636,194,40,45,true);symbol('pause',656,216,'#c3c4c1',4.6);
    alloy(570,243,106,37,'black');
    button(603,252,36,18,true);text('MUTE',621,264,7.1);button(645,252,24,18,true);circle(657,261,4,'#921e1b');
    alloy(319,284,359,56,'black');
    text('COUNTER',356,297,7.7);text('RESET      MEMORY',356,308,6.3);
    button(327,314,28,10,true);button(358,314,28,10,true);
    text('TAPE OPERATION',437,301,7.4);button(415,314,44,10,true);
    text('REC CAL',501,301,7.8,'#df6b58');button(482,314,38,10,true);
    for(let i=0;i<3;i++){
      text(['BIAS','LEVEL L','LEVEL R'][i],551+i*50,298,7.4);
      dial(551+i*50,318,10,i*26-32,true,false);
    }
    alloy(681,105,107,235,'black');
    text('REC LEVEL',742,129,9,white,600);text('L     R',742,140,6.8);
    dial(741,187,33,38,true);
    text('DOLBY NR',709,255,7.7);text('MPX FILTER',761,255,7.2);
    button(697,264,24,9,true);button(749,264,24,9,true);
    jack(709,310,9);dial(756,308,13,-21,true,false);text('PHONES',709,331,7);text('LEVEL',756,331,7);
    text('STEREO CASSETTE DECK',617,359,8.2,ink,500,'center',126);
    text('TC-RX80ES',732,359,12.8,white,600);
    for(let i=0;i<5;i++)for(let j=0;j<5-i;j++)box(19+j*3,346+i*3,2.4,2.4,goldInk);
  }
  // The index and transport readouts are an addition for the dashboard. Continue
  // the original chassis down to the feet, keeping the working deck at 1:1.
  function indexPanel(y,finish){
    alloy(8,y,784,459-y,finish);
    box(8,y,784,2,v(y,2,'#080704','#161410'));
    box(8,y+2,784,1.3,'#ffffff8a');
    box(8,455,784,5,v(455,5,'#0000000a','#00000040','#000000ae','#080706'));
  }
  function rollerTime(cx,cy,light){
    window(cx-66,cy-18,132,36,'#070705');
    for(const dx of [-48,-20,20,48]){
      box(cx+dx-13,cy-17,26,34,v(cy-17,34,'#030303',light?'#554838':'#383b39','#181816','#060606'));
      box(cx+dx-12,cy-13,24,1,'#ffffff14');
    }
    for(const dy of [-5,5])circle(cx,cy+dy,1.65,light?'#ffbb73':'#e2dbbf');
    glint(cx-66,cy-18,132,36);
  }
  function a7Index(){
    indexPanel(367,'silver');
    shadow(1,1,3,()=>alloy(19,378,450,69,'silver'),'#0a060547');
    window(29,384,430,57,h(29,430,'#121915','#0d1516','#080d11','#171915'));
    glint(29,384,430,57);
    // Narrow VU-style tape travel scale, under the two horizontal meters.
    for(let i=0;i<80;i++){
      const x=44+i*5;
      poly([x,432,x+4.35,432,x+3,436,x-1,436],'#303b28');
    }
    for(const [x,w,label] of [[480,107,'TAPE  OPERATION'],[590,189,'TIME  COUNTER']]){
      frame(x,380,w,64,'#4b453e');box(x,380,w,12,'#1f1d18');
      text(label,x+w/2,389,8.6,'#f5f0e1');
    }
    box(492,403,15,6,'#20311c',1);
    rule(492,417,575,417,.6,'#7c776a');
    window(604,398,161,40,'#0a1217');
    glint(604,398,161,40);
  }
  function k65Index(){
    indexPanel(379,'ivory');
    // Cream ruled cassette index in a satin aluminium lip, with the pink
    // spectro-peak scale and the same cylindrical number wheels as the meter.
    shadow(1,1.5,2,()=>alloy(25,389,445,60,'bright'),'#3028148a');
    window(33,394,428,50,h(33,428,'#d4c6a6','#fff6d8','#f8eed5','#e9e2ca'));
    box(36,395,47,48,v(395,48,'#355b51','#25534a','#1f413b'));
    rule(97,422,449,422,.7,'#7b756c');
    text('SIDE',59,406,8.4,'#d6fff1',600);
    for(let i=0;i<34;i++)rule(492+i*3.35,432,492+i*3.35,i%3?435:438,.85,'#3a3030');
    rim(491,421,113,7);box(491,421,113,7,'#371122');
    lamp(507,404);
    text('MINUTE',672,399,8.6);text('SECOND',735,399,8.6);
    rollerTime(704,425,false);
  }
  function k85Index(){
    indexPanel(379,'silver');
    text('E L A P S E D    T I M E',106,399,8.3);
    rollerTime(106,425,true);
    // The amber glass and red cursor follow the backlit moving-coil dials.
    window(203,391,406,57,h(203,406,'#b98147','#ffd390','#ffebbb','#ffe5ad','#ffce81','#af753c'));
    glint(203,391,406,57);
    for(let i=0;i<=76;i++){
      const x=216+i*5;
      rule(x,444,x,i%4?441:437,.85,'#584326');
    }
    rule(215,435,597,435,.65,'#725932');
    for(const [cx,name] of [[657,'SIDE'],[738,'MODE']]){
      circle(cx,415,9,'#625d54');circle(cx,415,8,h(cx-8,16,'#393730','#efe8dc','#97938a','#eee9db'));
      circle(cx,415,6,'#241f19');
      text(name,cx,399,8.3);
    }
  }
  function d4Index(){
    indexPanel(372,'ivory');
    window(25,384,649,55,h(25,649,'#131619','#0b0e11','#181413','#0b1014'));
    glint(25,384,649,55);
    for(const x of [141,531])rule(x,392,x,432,.9,'#3c4645');
    for(let j=0;j<46;j++)box(153+j*8,431,6,3,'#233136');
    box(23,442,653,10,'#264377');
    text('TRANSPORT',82,450,7.7,white);
    text('P R O G R A M    I N D E X',334,450,7.6,white);
    text('MINUTE      SECOND',603,450,7.4,white);
    text('TAPE  DIRECTION',733,397,9.2);
    for(let i=0;i<2;i++){
      const x=709+i*47;
      rim(x-15,406,30,13);
      symbol(i?'play':'left',x,412,'#555044',4.3);
    }
  }
  function sonyIndex(){
    indexPanel(366,'black');
    // The left sub-panel is below the power switch. Connect its smoked glass
    // to the linear counter and leave a separate anodised ES end cap.
    window(21,382,656,61,h(21,656,'#170f0c','#100f11','#11151b','#090a0e','#181013'));
    glint(21,382,656,61);
    rule(132,392,132,434,1,'#705137');rule(544,392,544,434,1,'#504635');
    for(let j=0;j<54;j++)box(147+j*7.1,434,5.4,2.4,'#36291e');
    text('LINEAR COUNTER',611,396,8.2,gold);
    text('DIRECTION',76,396,8.4,gold);
    for(let i=0;i<2;i++){
      const x=52+48*i;
      symbol(i?'play':'left',x,410,'#59412e',7);
    }
    rule(688,377,688,447,.9,'#100e0e');rule(689,377,689,447,.6,'#58514b');
    text('ES',738,417,25,'#cc9a65',700,'center',56,'Times New Roman');
    text('AUTO REVERSE',738,435,8.4,gold);
  }

  function yamaha(){
    // KX-W602, A bay and centre transport only. Keep the power/phones column
    // and the six transport keys in their original order on the front panel.
    chassis(78,367,'black');
    const silk='#e7e5e3',fire='#ff6753',orange='#ffb56c';
    text('YAMAHA',63,102,20,silk,900,'center',89,'Arial Black,Arial');
    text('NATURAL SOUND',176,101,10.5,silk,700);
    text('STEREO DOUBLE CASSETTE DECK',336,101,10.5,silk,600);
    text('KX-W602',492,101,13.5,silk,700);
    text('RS',552,101,13,silk,'italic 800');
    text('Auto Tape Selector',640,101,9.8,silk,'italic 500');
    frame(699,91,81,12,silk,.9);text('DOLBY B-C NR  HX PRO',740,100,7,white,700);
    button(24,117,69,32,true);text('POWER',58,132,9.6,silk,600);
    text('PHONES',58,170,9.5,silk,600);jack(58,190,13);
    for(let i=0;i<2;i++){
      const y=219+43*i;
      text(i?'MODE':'TIMER',58,y,8.4,silk,700);
      text(i?'     —       ∞     RELAY':'REC    OFF    PLAY',58,y+11,7.5,silk);
      box(23,y+15,70,10,black);satin(45,y+15,26,10,true);
      rule(58,y+16,58,y+23,1.3,silk);
    }
    text('REMOTE CONTROL',58,306,7.2,silk);
    box(26,310,64,10,v(310,10,'#514443','#180e0e','#080808'));
    circle(38,315,3.3,'#491e19');
    text('EJECT',58,335,8.5,silk,600);button(34,340,48,15,true);

    // Crosshatched pillars, recessed smoked glass and the tall lower pull.
    shadow(1,3,3,()=>box(108,113,365,242,'#040404',1));
    frame(110,115,361,237,'#757373',1.3);
    box(112,117,357,233,v(117,233,'#282627','#121113','#100f11','#242427'));
    for(const x of [114,414]){
      box(x,119,53,149,'#141417');
      for(let i=0;i<10;i++)for(let j=0;j<29;j++){
        const xx=x+5.23*i,yy=119+j*5.13;
        box(xx,yy,4.3,4.4,v(yy,4.4,'#595859','#39383a','#302f31','#181819'));
        box(xx+.6,yy+1,3.3,2.8,'#28282b');
      }
    }
    box(167,119,247,132,v(119,132,'#2b2928','#131113','#0a090a'));
    tapeSlot(177,141,227,98);
    glint(113,119,354,148);
    box(112,268,356,5,v(268,5,'#050506','#535254','#151317'));
    shadow(1,3,6,()=>alloy(162,247,257,101,'black'));
    box(162,247,257,6,v(247,6,'#d6d5ce','#666665','#282728'));
    for(const sign of [-1,1]){
      const x=290+sign*4;
      poly([x,279,x+sign*36,283.5,x,288],silk);
      poly([x+sign*1.2,280.4,x+sign*27,283.5,x+sign*1.2,286.6],'#232326');
    }
    text('DECK A',209,328,15.3,silk,500,'center',75);
    rule(174,332,318,332,.8,silk);
    text('RECORD / PLAYBACK',364,325,8,silk,500,'center',81);
    text('Amorphous Head',364,336,8,silk);

    // Peak meter. Android supplies a single signal for the two level readings.
    window(480,118,297,81,v(118,81,'#201918','#100d0d','#1b1513'));
    text('DECK A',547,142,10,fire,'italic 700');
    text('RMS',506,161,8,orange,'italic 600');
    text('dB',506,174,7.5,orange);
    text('PEAK',506,187,8,orange,'italic 600');
    for(let i=0;i<52;i++)for(const y of [155,181])
      box(530+i*4.5,y,3,7,i<32?'#362418':'#321918');
    for(const [i,n] of [36,30,24,18,15,12,10,8,6,4,3,2,1,0].entries())
      text((n?'−':'')+n,531+i*18,174,7.3,i<8?orange:fire);
    glint(480,118,297,81);
    box(475,204,186,92,'#070609');
    const edges=[477,533,603,660];
    for(let i=0;i<6;i++){
      const j=i%3,x=edges[j],w=edges[j+1]-x-1.5,y=i<3?206:251,m=x+w/2;
      satin(x,y,w,43,true);
      if(i===0||i===2){
        const d=i?1:-1;
        for(const mid of [m-6,m+6]){
          poly([mid-d*6,y+11,mid+d*7,y+15,mid-d*6,y+19],silk);
          poly([mid-d*5,y+12.3,mid+d*3.8,y+15,mid-d*5,y+17.7],'#343437');
        }
      }else text(['','PLAY','','REC/PAUSE','STOP','MUTE/SEARCH'][i],m,y+18,i===1||i===4?11.7:8.6,i===3?fire:silk,700,'center',w-6);
    }
    for(let i=0;i<4;i++){
      const x=690+(i%2)*60,y=i<2?214:277;
      text(['COUNTER RESET','DECK A/B','DUBBING MODE','START'][i],x,y,7.3,i===2?fire:silk,600,'center',54);
      button(x-22,y+4,44,12,true);
    }
    text('A     DIRECTION     B',720,245,8.4,silk,600);
    button(668,250,44,11,true);button(728,250,44,11,true);
    rule(476,299,780,299,1,'#09090a');
    for(let i=0;i<3;i++){
      const x=526+i*100;
      text(['DOLBY NR','BALANCE','REC LEVEL'][i],x,311,9.2,silk,600);
      if(i===0){
        text('OFF',x,320,6.5);text('B',x-26,347,7);text('C',x+26,347,7);
      }
      dial(x,336,16,i===1?-24:0,true,i!==0);
      c.save();c.translate(x,338);c.rotate(i===1?-.42:0);
      box(-4,-14,8,29,h(-4,8,'#171619','#a19f9a','#3f3e41','#0c0b0d'));
      box(-.7,-13,1.4,9,silk);c.restore();
    }
    indexPanel(366,'black');
    window(25,379,443,67,v(379,67,'#211916','#110d0b','#171110'));glint(25,379,443,67);
    window(480,379,297,67,v(379,67,'#211916','#110d0b','#171110'));glint(480,379,297,67);
    rule(610,390,610,434,.8,'#60433a');
    text('TIME COUNTER',692,394,8.3,orange,600);
    for(let i=0;i<57;i++)box(496+4.66*i,434,3.5,4,i<48?'#352418':'#381817');
  }

  if(model==='KX-W602')yamaha();
  else if(early){earlyDeck();k65Index();}
  else if(amber){earlyDeck();k85Index();}
  else if(dark){sony();sonyIndex();}
  else if(model==='KD-A7'){a7();a7Index();}
  else {d4();d4Index();}
  const out=document.querySelector('canvas').getContext('2d',{alpha:false});
  out.imageSmoothingQuality='high';
  out.drawImage(surface,0,0,800,428);
}
exportPanels().catch(error=>{ console.error(error);process.exitCode=1; });
