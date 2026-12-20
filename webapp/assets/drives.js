'use strict';
// Open road geometry © OpenStreetMap contributors, ODbL 1.0.
// Phone fixes stay in this view. Only a public endpoint can enter the destination form.
(()=>{
 const roads=__DRIVES__;
 const panel=$('drivePanel'),plot=$('drivePlot'),svg=$('driveLine'),locate=$('driveLocate');
 const status=$('roadGpsStatus'),buttons=[],ends=[$('driveA'),$('driveB')];
 let reverse=false,along=[],boundaries=[],lines=[],selected=0,points=[],east,marker,screen,subscription=null,expiry,fix=null;
 const canvas=$('roadAhead'),hint=$('roadHint'),range=$('roadRange');
 let ahead=false,displayed=null,animation=0;
 const km=r=>(r.metres/1000).toFixed(1)+' km';
 const direction=$('roadDirection');
 const remaining=m=>m<1000?Math.round(m)+' m':(m/1000).toFixed(2)+' km';
 function progress(distance){
  const count=boundaries.length-1;
  let current=-1;
  if(distance!=null){
   current=0;
   while(current<count-1){
    const gate=along[boundaries[current+1]];
    if(reverse?distance<=gate+.001:distance<gate-.001)break;
    current++;
   }
   const end=along[boundaries[reverse?current:current+1]];
   $('sectorLeft').textContent=remaining(Math.abs(end-distance));
   $('courseLeft').textContent=remaining(reverse?distance:roads[selected].metres-distance);
  }else{
   $('sectorLeft').textContent=$('courseLeft').textContent='—';
  }
  $('roadSector').textContent=(current<0?'—':'S'+(current+1))+' / '+count;
  lines.forEach((line,i)=>line.setAttribute('display',current===i?'inline':'none'));
 }
 function updateDirection(){
  direction.textContent=reverse?'B → A':'A → B';
  direction.setAttribute('aria-label',direction.textContent+' 주행 방향 바꾸기');
 }
 direction.onclick=()=>{
  reverse=!reverse;updateDirection();
  resetCamera();
  if(fix)place();else follow(null);
 };
 // Unlike a lap, the route ends at A or B. Never interpolate across that gap.
 function sample(metres){
  let a=0,b=points.length-1;
  const d=Math.max(0,Math.min(along[b],metres));
  while(b-a>1){
   const i=(a+b)>>1;
   if(along[i]<=d)a=i;else b=i;
  }
  const u=(d-along[a])/(along[b]-along[a]||1);
  return [points[a][0]+(points[b][0]-points[a][0])*u,points[a][1]+(points[b][1]-points[a][1])*u];
 }
 function paintAhead(distance){
  const w=plot.clientWidth,h=plot.clientHeight;
  if(panel.hidden||w<40||h<25)return;
  const live=distance!=null,total=roads[selected].metres,sign=reverse?-1:1;
  const at=live?distance:reverse?total:0;
  const left=reverse?at:total-at,tail=Math.min(30,total-left),span=Math.min(200,left);
  range.textContent=(live?'':'미리보기 · ')+Math.round(span)+' m';
  const dpr=Math.min(2,window.devicePixelRatio||1);
  const W=Math.round(w*dpr),H=Math.round(h*dpr);
  if(canvas.width!==W||canvas.height!==H){canvas.width=W;canvas.height=H}
  const c=canvas.getContext('2d');
  c.setTransform(W/w,0,0,H/h,0,0);c.clearRect(0,0,w,h);
  const a=sample(at-sign*14),b=sample(at+sign*18),origin=sample(at);
  const angle=Math.atan2(b[1]-a[1],b[0]-a[0]),east=Math.cos(angle),north=Math.sin(angle);
  $('roadNorth').querySelector('b').style.transform='rotate('+(angle-Math.PI/2)+'rad)';
  // Match the dashboard's heading-up camera. Fit the entire bend when it turns back.
  const road=[],o=Math.ceil(tail/2),last=o+Math.ceil(span/2);
  let side=0,front=0,back=0;
  for(let i=0;i<=last;i++){
   const d=i===0?-tail:i===last?span:2*(i-o);
   const pt=sample(at+sign*d),dx=pt[0]-origin[0],dy=pt[1]-origin[1];
   const z=east*dx+north*dy,k=190/(190+Math.max(-60,z));
   const x=(north*dx-east*dy)*k,y=-z*k*.84;
   road.push({x,y});
   side=Math.max(side,Math.abs(x));front=Math.max(front,-y);back=Math.max(back,y);
  }
  const pad=Math.min(22,h*.1),size=Math.min(w,h);
  const scale=Math.min(h*.0071,w*.007,(w/2-pad)/Math.max(1,side),(h-2*pad)/Math.max(1,front+back));
  const base=Math.min(h-pad-back*scale,Math.max(.68*h,pad+front*scale));
  for(let i=0;i<=last;i++){
   const p=road[i],prev=road[Math.max(0,i-1)],next=road[Math.min(last,i+1)];
   const dx=next.x-prev.x,dy=next.y-prev.y;
   const half=Math.max(2.5,Math.min(18,7*scale*(1+p.y/159.6)));
   const k=half/Math.max(.001,Math.hypot(dx,dy));
   p.nx=-dy*k;p.ny=dx*k;
   p.cx=w/2+p.x*scale;p.cy=base+p.y*scale;
  }
  function band(radius,fill){
   c.beginPath();
   for(const p of road)c.lineTo(p.cx+radius*p.nx,p.cy+radius*p.ny);
   for(let i=last;i>=0;i--){
    const p=road[i];c.lineTo(p.cx-radius*p.nx,p.cy-radius*p.ny);
   }
   c.closePath();c.fillStyle=fill;c.fill();
  }
  band(1.25,'#224b64');band(1,'#cef3ff');band(.68,'#12617b');
  function disc(x,y,r,fill){
   c.fillStyle=fill;c.beginPath();c.arc(x,y,r,0,Math.PI*2);c.fill();
  }
  function tag(x,y,text,fill){
   const r=Math.max(8,Math.min(14,size*.06));
   x=Math.max(r+1,Math.min(w-r-1,x));y=Math.max(r+1,Math.min(h-r-1,y));
   disc(x,y,r+1,'#081921');disc(x,y,r,fill);
   c.fillStyle='#081921';c.font='bold '+r+'px sans-serif';
   c.textBaseline='middle';c.textAlign='center';c.fillText(text,x,y);
  }
  for(let j=1;j<boundaries.length-1;j++){
   const d=(along[boundaries[j]]-at)*sign;
   if(d<14||d>span)continue;
   const p=road[Math.min(last,o+Math.round(d/2))];
   c.beginPath();c.moveTo(p.cx-1.5*p.nx,p.cy-1.5*p.ny);c.lineTo(p.cx+1.5*p.nx,p.cy+1.5*p.ny);
   c.lineWidth=3;c.strokeStyle='#ffc067';c.stroke();
   tag(p.cx+(p.cx>w/2?-26:26),p.cy,'S'+(reverse?j:j+1),'#ffc067');
  }
  const tip=road[last];
  if(left<=200)tag(tip.cx+(left<25?36:0),tip.cy,reverse?'A':'B',reverse?'#56e6c3':'#ffc067');
  if(live){
   const r=Math.max(7,Math.min(22,size*.07)),x=w/2;
   disc(x,base,r+2,'#0a2536');disc(x,base,r,'#19c4d3');
   c.beginPath();c.moveTo(x,base-r*.7);c.lineTo(x+r*.6,base+r*.5);c.lineTo(x,base+r*.23);
   c.lineTo(x-r*.6,base+r*.5);c.closePath();c.fillStyle='white';c.fill();
  }
 }
 function resetCamera(){
  if(animation)cancelAnimationFrame(animation);
  animation=0;displayed=null;
 }
 function follow(distance){
  if(!ahead||panel.hidden||document.hidden)return;
  const from=displayed;
  resetCamera();
  if(distance==null||from==null||Math.abs(distance-from)<.2||Math.abs(distance-from)>120||
     matchMedia('(prefers-reduced-motion:reduce)').matches){
   displayed=distance;paintAhead(displayed);return;
  }
  const start=performance.now();
  function frame(now){
   const f=Math.min(1,Math.max(0,(now-start)/Approach.interval));
   displayed=from+(distance-from)*f;paintAhead(displayed);
   animation=f<1?requestAnimationFrame(frame):0;
  }
  animation=requestAnimationFrame(frame);
 }
 function view(on){
  resetCamera();ahead=on;
  canvas.hidden=range.hidden=!on;
  plot.setAttribute('aria-pressed',String(on));
  hint.textContent=on?'전체 보기':'전방 200 m';
  plot.setAttribute('aria-label',roads[selected].name+' '+hint.textContent);
 }
 plot.onclick=()=>{view(!ahead);draw()};
 function shape(name,attrs){
  const el=document.createElementNS('http://www.w3.org/2000/svg',name);
  for(const [k,v] of Object.entries(attrs))el.setAttribute(k,v);
  svg.append(el);return el;
 }
 function draw(){
  const w=plot.clientWidth,h=plot.clientHeight;
  if(panel.hidden||w<40||h<25)return;
  const small=h<100,pad=small?11:17;
  // Use the same rigid map rotation as the circuit view. Project fixes from A.
  const {pts,scale,angle}=Circuit.fit({xy:points.map(([x,y])=>[x,-y])},w-40,h-2*pad);
  const cos=Math.cos(angle*Math.PI/180)*scale,sin=Math.sin(angle*Math.PI/180)*scale;
  screen=([x,y])=>[20+pts[0][0]+x*cos+y*sin,pad+pts[0][1]+x*sin-y*cos];
  $('roadNorth').querySelector('b').style.transform='rotate('+angle+'deg)';
  svg.replaceChildren();svg.setAttribute('viewBox','0 0 '+w+' '+h);
  const coords=points.map(p=>screen(p).map(n=>n.toFixed(1)).join(','));
  const d='M'+coords.join('L');
  for(const [stroke,width] of [['#214d67',small?6:9],['#a8eaff',small?2.5:3.5]])
   shape('path',{d,fill:'none',stroke,'stroke-width':width,'stroke-linejoin':'round','stroke-linecap':'round'});
  lines=boundaries.slice(1).map((end,i)=>shape('path',{
   d:'M'+coords.slice(boundaries[i],end+1).join('L'),fill:'none',stroke:'#56e6c3',
   'stroke-width':small?3.5:5,'stroke-linejoin':'round','stroke-linecap':'round',display:'none'
  }));
  for(const index of roads[selected].gates){
   const [cx,cy]=screen(points[index]);
   shape('circle',{cx,cy,r:small?3.5:4.5,fill:'#eff9ff',stroke:'#081921','stroke-width':2});
  }
  [points[0],points[points.length-1]].forEach((p,i)=>{
   const [x,y]=screen(p);
   shape('circle',{cx:x,cy:y,r:small?9:12,fill:i?'#ffc067':'#5be4bf',stroke:'#081921','stroke-width':2});
   shape('text',{x,y:y+4,'font-size':small?11:13,'font-weight':800,fill:'#091c25','text-anchor':'middle'}).textContent=i?'B':'A';
  });
  marker=shape('circle',{id:'drivePosition',r:small?5:7,fill:'#ff405c',stroke:'white','stroke-width':2,display:'none'});
  if(fix)place();else{progress(null);follow(null)}
 }
 function place(){
  if(!marker||!fix)return;
  const r=roads[selected],x=(fix.longitude-r.lon/1e5)*east,y=(fix.latitude-r.lat/1e5)*110540;
  let nearest=null,best=50,distance=null;
  for(let i=1;i<points.length;i++){
   const [a,b]=points[i-1],dx=points[i][0]-a,dy=points[i][1]-b;
   const u=Math.max(0,Math.min(1,((x-a)*dx+(y-b)*dy)/(dx*dx+dy*dy)));
   const px=a+dx*u,py=b+dy*u,d=Math.hypot(px-x,py-y);
   if(d<best){
    nearest=[px,py];best=d;
    distance=along[i-1]+u*(along[i]-along[i-1]);
   }
  }
  marker.setAttribute('display',nearest?'inline':'none');
  if(nearest){
   const [cx,cy]=screen(nearest);
   marker.setAttribute('cx',cx);marker.setAttribute('cy',cy);
  }
  progress(distance);follow(distance);
  status.textContent=nearest?'구간 내 위치':'구간 밖';
 }
 function clear(message){
  clearTimeout(expiry);fix=null;progress(null);resetCamera();follow(null);marker?.setAttribute('display','none');status.textContent=message;
 }
 function stop(message=''){
  if(subscription)navigator.geolocation.clearWatch(subscription.id);
  subscription=null;locate.setAttribute('aria-pressed','false');clear(message);
 }
 locate.onclick=()=>{
  if(subscription){stop();return}
  if(!window.isSecureContext||!navigator.geolocation){clear('HTTPS 웹앱에서 사용');return}
  const session=subscription={};
  locate.setAttribute('aria-pressed','true');clear('GPS 수신 대기');
  session.id=navigator.geolocation.watchPosition(pos=>{
   if(session!==subscription)return;
   clearTimeout(expiry);
   const ttl=5000-Math.max(0,Date.now()-pos.timestamp);
   if(ttl<=0){clear('GPS 끊김');return}
   if(pos.coords.accuracy>50){clear('정확도 낮음');return}
   fix=pos.coords;place();
   expiry=setTimeout(()=>clear('GPS 끊김'),ttl);
  },e=>{
   if(session!==subscription)return;
   if(e.code===1)stop('위치 권한 필요');else clear('GPS 수신 대기');
  },{enableHighAccuracy:true,maximumAge:0,timeout:10000});
 };
 function pick(i){
  const changed=i!==selected;
  if(changed)reverse=false;
  selected=i;updateDirection();view(!changed&&ahead);
  const r=roads[i];
  east=111320*Math.cos(r.lat/1e5*Math.PI/180);
  points=[];
  for(let j=0;j<r.offsets.length;j+=2)
   points.push([r.offsets[j+1]*east/1e5,r.offsets[j]*1.1054]);
  boundaries=[0,...r.gates,points.length-1];
  along=[0];
  for(let j=1;j<points.length;j++){
   const [x,y]=points[j],prev=points[j-1];
   along.push(along[j-1]+Math.hypot(x-prev[0],y-prev[1]));
  }
  const scale=r.metres/along[along.length-1];
  along=along.map(v=>v*scale);
  along[along.length-1]=r.metres;
  $('driveName').textContent=r.name;$('driveArea').textContent=r.area+' · '+r.road;
  $('driveLength').textContent=km(r);
  svg.setAttribute('aria-label',r.name+' '+r.start+'에서 '+r.end+'까지');
  buttons.forEach((b,k)=>b.setAttribute('aria-pressed',String(i===k)));
  ends.forEach((btn,k)=>{
   const label=k?r.end:r.start;
   btn.querySelector('span').textContent=label;
   btn.setAttribute('aria-label',label+' 내비 목적지 확인');
  });
  draw();
 }
 roads.forEach((r,i)=>{
  const b=node('button','');
  b.append(node('strong','',r.name),node('small','',r.area),node('b','',km(r)));
  b.onclick=()=>pick(i);buttons.push(b);$('driveChoices').append(b);
 });
 ends.forEach((button,k)=>button.onclick=()=>{
  const r=roads[selected],j=k?r.offsets.length-2:0;
  const p={type:'route',name:k?r.end:r.start,addr:r.area+' '+r.road,
   lat:(r.lat+r.offsets[j])/1e5,lon:(r.lon+r.offsets[j+1])/1e5};
  stop();show('recent');select(p);
 });
 function toggle(open){
  $('trackBoard').dataset.view=open?'drives':'circuit';
  $('trackBox').hidden=$('timing').hidden=open;
  $('driveMap').hidden=panel.hidden=!open;
  Circuit.watch();
  if(open)pick(selected);else{view(false);stop()}
 }
 $('openDriveRank').onclick=()=>DriveRank.open(roads[selected],reverse);
 $('toDrives').onclick=()=>toggle(true);$('toTrack').onclick=()=>toggle(false);
 new ResizeObserver(draw).observe(plot);
 new MutationObserver(()=>{if($('race').hidden){view(false);stop()}}).observe($('race'),{attributes:true,attributeFilter:['hidden']});
 document.addEventListener('visibilitychange',()=>{if(document.hidden)stop();else if(ahead)draw()});
 window.addEventListener('pagehide',()=>stop());
})();
