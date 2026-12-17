'use strict';
// Clockwise corners in fractions of the displayed image, starting at the top left.
const ReceiptImage=(()=>{
 const full=()=>[[0,0],[1,0],[1,1],[0,1]];
 const cross=([a,b],[c,d],[x,y])=>(c-a)*(y-b)-(d-b)*(x-a);
 const valid=q=>q.length===4&&q.every(([x,y],i)=>x>=0&&x<=1&&y>=0&&y<=1&&
  cross(q[i],q[(i+1)%4],q[(i+2)%4])>.012);
 const gray=(rgba,i)=>(77*rgba[i]+150*rgba[i+1]+29*rgba[i+2]+128)>>8;

 // Separate light paper from its surroundings on a small, bounded thumbnail.
 // There may be text holes, specular highlights or another light object.
 function detect(rgba,w,h){
  const n=w*h,luma=new Uint8Array(n),hist=new Uint32Array(256);
  let total=0;
  for(let i=0;i<n;i++){
   const g=gray(rgba,i*4);luma[i]=g;hist[g]++;total+=g;
  }
  let count=0,sum=0,best=0,threshold=0;
  for(let t=0;t<255;t++){
   count+=hist[t];sum+=t*hist[t];
   if(!count||count===n)continue;
   const low=sum/count,high=(total-sum)/(n-count);
   const score=count*(n-count)*(high-low)**2;
   if(score>best){threshold=(low+high)/2;best=score}
  }
  if(best<n*n*16)return null;
  const queue=new Int32Array(n),seen=new Uint8Array(n);
  let largest=n*.075,found=null;
  for(let start=0;start<n;start++){
   if(seen[start]||luma[start]<threshold)continue;
   let size=0,sx=0,sy=0,border=0;
   const push=i=>{
    if(!seen[i]&&luma[i]>=threshold){seen[i]=1;queue[size++]=i}
   };
   push(start);
   for(let j=0;j<size;j++){
    const i=queue[j],x=i%w,y=(i/w)|0;
    sx+=x;sy+=y;
    if(!x||!y||x===w-1||y===h-1)border++;
    if(x)push(i-1);
    if(x<w-1)push(i+1);
    if(y)push(i-w);
    if(y<h-1)push(i+w);
   }
   if(size<largest||border>0.65*(w+h))continue;
   // A diagonal and the two furthest points on either side give the hull
   // corners even when the paper is rotated or photographed obliquely.
   function farthest(score){
    let point,value=-Infinity;
    for(let j=0;j<size;j++){
     const i=queue[j],x=i%w,y=(i/w)|0,v=score(x,y);
     if(v>value){value=v;point=[x,y]}
    }
    return point;
   }
   const far=([u,v])=>farthest((x,y)=>(x-u)**2+(y-v)**2);
   const a=far([sx/size,sy/size]),c=far(a);
   const side=s=>farthest((x,y)=>s*((c[0]-a[0])*(y-a[1])-(c[1]-a[1])*(x-a[0])));
   const b=side(-1),d=side(1),area=(cross(a,b,c)+cross(a,c,d))*.5;
   if(area>n*.985||size<area*.66||size>area*1.10)continue;
   const corners=[a,b,c,d];
   // Choose the upper edge by its midpoint rather than the highest vertex.
   let top=0;
   const height=i=>corners[i][1]+corners[(i+1)%4][1];
   for(let i=1;i<4;i++)if(height(i)<height(top))top=i;
   const q=corners.slice(top).concat(corners.slice(0,top)).map(([x,y])=>[x/(w-1),y/(h-1)]);
   if(valid(q)){found=q;largest=size}
  }
  if(!found||found.some(p=>p.some(t=>t<.01||t>.99)))return paperSides(luma,w,h)||found;
  return found;
 }

 // A long receipt may cross the image boundary, or touch a hand or another
 // bright surface. Look for two long edges facing inwards on the thumbnail.
 function paperSides(luma,w,h){
  if(w<48||h<60)return null;
  const stride=w+1,sum=new Int32Array(stride*(h+1));
  for(let y=0;y<h;y++){
   let total=0;
   for(let x=0;x<w;x++){
    total+=luma[y*w+x];
    sum[(y+1)*stride+x+1]=sum[y*stride+x+1]+total;
   }
  }
  const light=(x,y)=>sum[(y+2)*stride+x+2]-sum[(y-2)*stride+x+2]
                     -sum[(y+2)*stride+x-2]+sum[(y-2)*stride+x-2];
  const edges=[[],[]];
  for(let y=2;y<h-2;y+=2){
   let last=0;
   for(let x=5;x<w-5;x++){
    const a=light(x-3,y),b=light(x+3,y),diff=(b-a)/16;
    if(Math.abs(diff)<18||Math.max(a,b)<16*90)continue;
    const list=edges[diff>0?0:1],weight=Math.min(70,Math.abs(diff));
    const prev=list[list.length-1];
    if(prev&&prev.y===y&&x-last<5){
     if(weight>prev.weight){prev.x=x;prev.weight=weight}
    }else list.push({x,y,weight});
    last=x;
   }
  }
  function lines(points){
   const options=[],votes=new Float32Array(w),mid=h/2;
   // Hough votes for x = offset + slope * (y - mid).
   for(let s=-24;s<=24;s++){
    const slope=s/50;votes.fill(0);
    for(const p of points){
     const x=Math.round(p.x-slope*(p.y-mid));
     if(x>0&&x<w-1)votes[x]+=p.weight;
    }
    for(let i=4;i<w-4;i++){
     const strength=votes[i-2]+votes[i-1]+votes[i]+votes[i+1]+votes[i+2];
     if(strength>h*4)options.push({strength,slope,i});
    }
   }
   options.sort((a,b)=>b.strength-a.strength);
   const result=[];
   for(const {i,slope,strength} of options){
    if(result.some(p=>Math.abs(p.i-i)<w*.045))continue;
    const x=y=>i+slope*(y-mid);
    const rows=points.filter(p=>Math.abs(p.x-x(p.y))<4).map(p=>p.y);
    if(rows.length<h*.11)continue;
    result.push({i,slope,strength,x,top:rows[Math.floor(rows.length*.05)],bottom:rows[Math.floor(rows.length*.95)]});
    if(result.length===8)break;
   }
   return result;
  }
  const left=lines(edges[0]),right=lines(edges[1]);
  let best=0,quad;
  for(const a of left)for(const b of right){
   const width=b.i-a.i,angle=Math.abs(a.slope-b.slope);
   if(width<w*.21||width>w*.94||angle>.19||width>1.12*h)continue;
   const overlap=Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top);
   if(overlap<h*.34)continue;
   const score=Math.sqrt(a.strength*b.strength)*overlap/(1+angle*3);
   if(score<=best)continue;
   const top=Math.min(a.top,b.top),bottom=Math.max(a.bottom,b.bottom);
   const slope=(a.slope+b.slope)/2;
   const end=(line,side,dir)=>{
    const y=dir<0?top:bottom;
    const v=y+dir*h*.12-side*slope*width/2;
    const row=Math.max(0,Math.min(h-1,v));
    return [Math.max(0,Math.min(1,(line.x(row)+side*4)/(w-1))),row/(h-1)];
   };
   const q=[end(a,-1,-1),end(b,1,-1),end(b,1,1),end(a,-1,1)];
   if(valid(q)){best=score;quad=q}
  }
  return quad;
 }

 // Compare every corner to the first frame in the hold, not just the last
 // frame, so slow camera drift cannot add up to a false shutter event.
 const framed=q=>q&&valid(q)&&q.every(p=>p.every(t=>t>=.015&&t<=.985))&&
  (cross(q[0],q[1],q[2])+cross(q[0],q[2],q[3]))*.5>=.17;
 function steady(){
  let anchor,start,count;
  return (q,now)=>{
   if(!framed(q)){
    anchor=null;return false;
   }
   if(!anchor||now-start>1600||q.some(([x,y],i)=>Math.hypot(x-anchor[i][0],y-anchor[i][1])>.018)){
    anchor=q;start=now;count=1;return false;
   }
   return ++count>=5&&now-start>=750;
  };
 }

 // Map the unit output rectangle back to the quadrilateral in source pixels.
 function project([a,b,c,d]){
  const dx=b[0]-c[0],dy=b[1]-c[1],ex=d[0]-c[0],ey=d[1]-c[1];
  const sx=a[0]-b[0]+c[0]-d[0],sy=a[1]-b[1]+c[1]-d[1],det=dx*ey-ex*dy;
  const g=(sx*ey-ex*sy)/det,h=(dx*sy-sx*dy)/det;
  return [(1+g)*b[0]-a[0],(1+h)*d[0]-a[0],a[0],
          (1+g)*b[1]-a[1],(1+h)*d[1]-a[1],a[1],g,h];
 }
 function dimensions(q,w,h,retry){
  const pixels=q.map(([x,y])=>[x*(w-1),y*(h-1)]);
  const dist=(i,j)=>Math.hypot(pixels[i][0]-pixels[j][0],pixels[i][1]-pixels[j][1]);
  const width=Math.max(dist(0,1),dist(2,3))+1,height=Math.max(dist(0,3),dist(1,2))+1;
  const k=retry?Math.min(1.4,860/width,1680/height):Math.min(2,1180/width,2150/height);
  return {width:Math.max(2,Math.round(width*k)),height:Math.max(2,Math.round(height*k)),matrix:project(pixels)};
 }
 // Bilinear resampling avoids stair steps on small digits and decimal points.
 function warp(input,w,h,out,m,start,end){
  const [a,b,c,d,e,f,g,k]=m,data=input.data,dest=out.data;
  for(let y=start;y<end;y++){
   const v=y/(out.height-1);
   for(let x=0;x<out.width;x++){
    const u=x/(out.width-1),z=1+g*u+k*v;
    const X=Math.min(w-1,Math.max(0,(a*u+b*v+c)/z)),Y=Math.min(h-1,Math.max(0,(d*u+e*v+f)/z));
    const i=Math.min(w-2,X|0),j=Math.min(h-2,Y|0),tx=X-i,ty=Y-j;
    const p=4*(i+w*j),r=p+4*w,t=4*(x+y*out.width);
    const light=(1-ty)*((1-tx)*gray(data,p)+tx*gray(data,p+4))+ty*((1-tx)*gray(data,r)+tx*gray(data,r+4));
    dest[t]=dest[t+1]=dest[t+2]=light;dest[t+3]=255;
   }
  }
 }
 // Rolling local statistics avoid two full-size integral images on mobile.
 // Auto retains antialiasing. The optional adaptive threshold is strictly 1-bit.
 function enhance({data,width:w,height:h},binary=false){
  const radius=Math.max(12,Math.round(w*.04)),cols=new Int32Array(w);
  const plane=new Uint8Array(w*h),squares=binary?new Int32Array(w):null;
  for(let i=0;i<plane.length;i++)plane[i]=data[i*4];
  function row(y,sign){
   for(let x=0;x<w;x++){
    const v=plane[y*w+x];cols[x]+=sign*v;
    if(binary)squares[x]+=sign*v*v;
   }
  }
  for(let y=0;y<Math.min(radius,h);y++)row(y,1);
  for(let y=0;y<h;y++){
   if(y+radius<h)row(y+radius,1);
   if(y>radius)row(y-radius-1,-1);
   const rows=Math.min(y+radius+1,h)-Math.max(0,y-radius);
   let sum=0,sum2=0;
   function add(x,sign){sum+=sign*cols[x];if(binary)sum2+=sign*squares[x]}
   for(let x=0;x<Math.min(radius,w);x++)add(x,1);
   for(let x=0;x<w;x++){
    if(x+radius<w)add(x+radius,1);
    if(x>radius)add(x-radius-1,-1);
    const count=rows*(Math.min(x+radius+1,w)-Math.max(0,x-radius));
    const i=y*w+x,p=i*4;
    const mean=sum/count;
    if(binary){
     const sigma=Math.sqrt(Math.max(0,sum2/count-mean*mean));
     const threshold=mean-Math.max(7,.16*sigma);
     data[p]=data[p+1]=data[p+2]=plane[i]<threshold?0:255;
     continue;
    }
    const normalized=plane[i]*255/Math.max(60,mean);
    data[p]=data[p+1]=data[p+2]=(normalized-205)*1.18+205;
   }
  }
 }
 return {full,valid,detect,framed,steady,project,dimensions,warp,enhance};
})();
if(typeof module==='object')module.exports=ReceiptImage;
