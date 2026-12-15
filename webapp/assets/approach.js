'use strict';
// Use the overview's ODbL path and the original distance axis for every fix and
// sector. Smooth only the drawing, including across the start/finish seam.
const Approach=(()=>{
 const canvas=$('ahead'),range=200,behind=62,step=2,interval=350;
 let track,line,total,direction=1,position=0,active=false,animation=0,target=0;
 function index(t){
  track=t;
  const at=[0],xy=t.xy;
  for(let i=0;i<xy.length;i++){
   const a=xy[i],b=xy[(i+1)%xy.length];
   at.push(at[i]+Math.hypot(b[0]-a[0],b[1]-a[1]));
  }
  total=at[xy.length];
  // Vertices can be less than a metre or several hundred metres apart.
  // Sample at equal distances before applying a 10 m Gaussian on the closed lap.
  const n=Math.ceil(total/step),spacing=total/n,raw=[];
  for(let i=0,j=0;i<n;i++){
   const s=i*spacing;
   while(at[j+1]<=s)j++;
   const a=xy[j],b=xy[(j+1)%xy.length],f=(s-at[j])/(at[j+1]-at[j]);
   raw.push([a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f]);
  }
  const radius=Math.ceil(30/spacing),weights=[];
  let sum=0;
  for(let j=-radius;j<=radius;j++){
   const weight=Math.exp(-.5*(j*spacing/10)**2);
   weights.push(weight);sum+=weight;
  }
  line=raw.map((_,i)=>{
   let x=0,y=0;
   for(let j=-radius;j<=radius;j++){
    const p=raw[(i+j+n)%n],k=weights[j+radius];
    x+=p[0]*k;y+=p[1]*k;
   }
   return [x/sum,y/sum];
  });
 }
 function centre(d){
  const n=line.length,s=((position+d*direction)%total+total)%total*n/total;
  const i=Math.floor(s),f=s-i,a=line[i%n],b=line[(i+1)%n];
  return [a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f];
 }
 function paint(){
  const w=canvas.clientWidth,h=canvas.clientHeight;
  if(!w||!h)return;
  const dpr=Math.min(2,window.devicePixelRatio||1),W=Math.round(w*dpr),H=Math.round(h*dpr);
  if(canvas.width!==W||canvas.height!==H){canvas.width=W;canvas.height=H}
  const c=canvas.getContext('2d');
  c.setTransform(W/w,0,0,H/h,0,0);c.clearRect(0,0,w,h);
  // The heading follows a chord through the car. Keep a fixed camera for the
  // viewport: a bend at the end of the preview must not rescale the near road.
  const origin=centre(0),p=centre(-14),q=centre(18);
  const angle=Math.atan2(q[1]-p[1],q[0]-p[0]),cos=Math.cos(angle),sin=Math.sin(angle);
  const mid=w/2,base=h*.695,depth=190,size=Math.min(w,h),scale=Math.min(h*.0077,w*.0069);
  const points=[];
  for(let d=-behind-step;d<=range+step;d+=step){
   const a=centre(d),x=a[0]-origin[0],y=a[1]-origin[1];
   const right=-sin*x+cos*y,forward=cos*x+sin*y;
   points.push({right,forward,d});
   if(d>65&&forward<-60)break;
  }
  // Offset both edges in the road plane before projecting. This keeps the
  // ribbon a constant width through turns, even when it runs across the screen.
  for(let i=1;i<points.length-1;i++){
   const a=points[i],prev=points[i-1],next=points[i+1];
   const dx=next.right-prev.right,dy=next.forward-prev.forward;
   const width=6.3/Math.max(.001,Math.hypot(dx,dy));
   a.nx=dy*width;a.ny=-dx*width;
  }
  points.shift();points.pop();
  function project(a,side){
   const forward=a.forward+side*a.ny,k=scale*depth/(depth+forward);
   return [mid+(a.right+side*a.nx)*k,base-forward*k*.84];
  }
  function band(left,right,fill,first=0,last=points.length-1){
   c.beginPath();
   for(let i=first;i<=last;i++)c.lineTo(...project(points[i],left));
   for(let i=last;i>=first;i--)c.lineTo(...project(points[i],right));
   c.closePath();c.fillStyle=fill;c.fill();
  }
  const shine=c.createLinearGradient(0,0,0,h);
  shine.addColorStop(0,'#95d9ff');shine.addColorStop(.3,'#e2f6ff');
  shine.addColorStop(.64,'#ffffff');shine.addColorStop(1,'#90cce8');
  band(-1.13,1.13,'#061726');band(-.65,.65,'#13506b');
  band(-1.04,-.48,shine);band(.48,1.04,shine);
  // Fade along the road at both ends, including when the exit of a hairpin
  // points down the screen. Limit the mask to the terminal section.
  function fade(end,start){
   const [x,y]=project(points[start],0),[u,v]=project(points[end],0);
   const gradient=c.createLinearGradient(x,y,u,v);
   gradient.addColorStop(0,'#0000');gradient.addColorStop(.85,'#000');
   band(-1.3,1.3,gradient,Math.min(end,start),Math.max(end,start));
   // Cover the antialiased last pixel too, so no bright cap flickers at the tip.
   c.strokeStyle=gradient;c.lineWidth=1.5;c.stroke();
  }
  c.save();c.globalCompositeOperation='destination-out';
  fade(0,14);
  const last=points.length-1;
  if(points[last].d===range)fade(last,last-17);
  c.restore();
  const font=Math.max(10,Math.min(16,size*.055));
  c.font='700 '+font+'px Chakra, sans-serif';c.textAlign='center';c.textBaseline='middle';
  for(const [i,gate] of [...track.gates,0].entries()){
   const distance=((total*gate/100000-position)*direction%total+total)%total;
   if(distance<14||distance>points[points.length-1].d)continue;
   const pt=points[Math.round((distance+behind)/step)];
   const [x,y]=project(pt,0),[lx,ly]=project(pt,-1.4),[rx,ry]=project(pt,1.4);
   c.strokeStyle='#ffcd78';c.lineWidth=3;c.beginPath();c.moveTo(lx,ly);c.lineTo(rx,ry);c.stroke();
   const side=x>mid?-1:1,tx=x+side*(Math.hypot(rx-lx,ry-ly)/2+font*1.32);
   c.fillStyle='#081c30';c.beginPath();c.arc(tx,y,font,0,2*Math.PI);c.fill();
   c.fillStyle='#ffd17a';c.fillText('S'+(i===2?3:direction>0?i+1:2-i),tx,y);
  }
  if(active){
   const radius=Math.max(8,Math.min(32,size*.084));
   c.save();c.translate(mid,base);c.scale(radius,radius);
   c.fillStyle='rgba(71,233,249,.22)';c.beginPath();c.arc(0,0,1.32,0,Math.PI*2);c.fill();
   c.fillStyle='#24d9e6';c.beginPath();c.arc(0,0,1,0,Math.PI*2);c.fill();
   c.lineWidth=.045;c.strokeStyle='#a6fbff';c.stroke();
   c.fillStyle='white';c.beginPath();c.moveTo(0,-.69);c.lineTo(.61,.47);c.lineTo(0,.17);c.lineTo(-.61,.47);c.closePath();c.fill();
   c.restore();
  }
 }
 function stop(){cancelAnimationFrame(animation);animation=0;active=false}
 function update(t,fix){
  const dir=fix?.reverse?-1:1;
  const snap=t!==track||dir!==direction||!active||!fix;
  if(t!==track)index(t);
  direction=dir;active=!!fix;
  const next=fix?total*fix.position/100000:0;
  $('viewHint').textContent=fix?'전체 보기':'출발선 미리보기 · 전체 보기';
  // A resize or repeated fix must not restart motion toward the same point.
  if(!snap&&next===target){paint();return}
  target=next;
  const delta=((target-position+total*1.5)%total)-total*.5;
  cancelAnimationFrame(animation);
  if(snap||Math.abs(delta)<.2||Math.abs(delta)>120||matchMedia('(prefers-reduced-motion:reduce)').matches){
   animation=0;position=target;paint();return;
  }
  const start=performance.now(),from=position;
  // Move only between received positions, including across the finish line.
  function frame(now){
   const f=Math.max(0,Math.min(1,(now-start)/interval));
   position=f===1?target:from+f*delta;paint();
   animation=f===1?0:requestAnimationFrame(frame);
  }
  animation=requestAnimationFrame(frame);
 }
 return {update,stop,interval};
})();
