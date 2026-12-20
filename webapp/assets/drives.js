'use strict';
// Open road geometry © OpenStreetMap contributors, ODbL 1.0.
// Phone fixes stay in this view. Only a public endpoint can enter the destination form.
(()=>{
 const roads=__DRIVES__;
 const panel=$('drivePanel'),plot=$('drivePlot'),svg=$('driveLine'),locate=$('driveLocate');
 const status=$('roadGpsStatus'),buttons=[],ends=[$('driveA'),$('driveB')];
 let reverse=false,along=[],boundaries=[],lines=[],selected=0,points=[],east,marker,screen,subscription=null,expiry,fix=null;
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
  if(fix)place();
 };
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
  if(fix)place();else progress(null);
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
  progress(distance);
  status.textContent=nearest?'구간 내 위치':'구간 밖';
 }
 function clear(message){
  clearTimeout(expiry);fix=null;progress(null);marker?.setAttribute('display','none');status.textContent=message;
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
  if(i!==selected)reverse=false;
  selected=i;updateDirection();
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
  if(open)pick(selected);else stop();
 }
 $('openDriveRank').onclick=()=>DriveRank.open(roads[selected],reverse);
 $('toDrives').onclick=()=>toggle(true);$('toTrack').onclick=()=>toggle(false);
 new ResizeObserver(draw).observe(plot);
 new MutationObserver(()=>{if($('race').hidden)stop()}).observe($('race'),{attributes:true,attributeFilter:['hidden']});
 document.addEventListener('visibilitychange',()=>{if(document.hidden)stop()});
 window.addEventListener('pagehide',()=>stop());
})();
