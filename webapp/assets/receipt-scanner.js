'use strict';
const ReceiptScanner=(()=>{
 const live=()=>!!(window.isSecureContext&&navigator.mediaDevices?.getUserMedia);
 const canvas=(w,h)=>{
  const c=document.createElement('canvas');c.width=w;c.height=h;return c;
 };
 function frame(image,w,h){
  // Bound the decoded working copy independently of the size of the camera file.
  const k=Math.min(1,3000/Math.max(w,h),Math.sqrt(5000000/(w*h)));
  const c=canvas(Math.round(w*k),Math.round(h*k));
  if(c.width<32||c.height<32)throw Error();
  const ctx=c.getContext('2d',{willReadFrequently:true});
  ctx.fillStyle='#fff';ctx.fillRect(0,0,c.width,c.height);
  ctx.drawImage(image,0,0,c.width,c.height);
  return c;
 }
 async function decode(file){
  const url=URL.createObjectURL(file),img=new Image();
  try{
   img.src=url;await img.decode();
   return frame(img,img.naturalWidth,img.naturalHeight);
  }finally{URL.revokeObjectURL(url)}
 }
 function locate(img,w,h){
  const k=Math.min(1,320/Math.max(w,h));
  const sample=canvas(Math.round(w*k),Math.round(h*k));
  try{
   const ctx=sample.getContext('2d',{willReadFrequently:true});
   ctx.drawImage(img,0,0,sample.width,sample.height);
   const pixels=ctx.getImageData(0,0,sample.width,sample.height);
   return ReceiptImage.detect(pixels.data,pixels.width,pixels.height);
  }finally{sample.width=sample.height=1}
 }
 async function open(file,signal,manual=false){
  // File capture and album selection already imply a shutter action.
  if(file&&!manual){
   const source=await decode(file);
   if(signal.aborted){source.width=1;return null}
   return {file,source,quad:locate(source,source.width,source.height)||ReceiptImage.full(),automatic:true};
  }
  return new Promise((resolve,reject)=>{
   const panel=node('dialog','scanPanel'),bar=node('div','scanBar'),title=node('h2','','영수증 스캔');
   panel.id='receiptScan';panel.setAttribute('aria-label',title.textContent);
   const stage=node('div','scanStage'),box=node('div','scanImage'),hint=node('p','scanHint'),controls=node('div','scanTools');
   hint.setAttribute('role','status');
   const video=node('video','');
   video.muted=true;video.autoplay=true;video.playsInline=true;
   let stream,interval,playTimeout,source,quad,found,closed=false,drag=null;
   function stop(){
    clearInterval(interval);clearTimeout(playTimeout);
    stream?.getTracks().forEach(t=>t.stop());stream=null;video.srcObject=null;
   }
   function finish(result,error){
    if(closed)return;
    closed=true;stop();observer.disconnect();
    if(!result?.source&&source)source.width=1;
    signal.removeEventListener('abort',cancel);
    document.removeEventListener('visibilitychange',visibility);
    window.removeEventListener('pagehide',cancel);
    panel.close();panel.remove();
    if(error)reject(error);else resolve(result);
   }
   const cancel=()=>finish(null);
   const visibility=()=>{if(document.hidden&&!file)cancel()};
   function action(id,label,fn){
    const b=node('button','',label);b.id=id;b.type='button';b.onclick=fn;return b;
   }
   const ok=action('scanRead','완료',()=>finish({file,source,quad}));
   const auto=action('scanAuto','자동 감지',()=>{
    quad=found||ReceiptImage.full();
    hint.textContent=found?'자동 감지한 테두리예요. 네 점을 끌어 조정하세요.':'테두리가 불분명해요. 네 점을 끌어 맞춰 주세요.';
    render();
   });
   const rotate=action('scanRotate','↻ 회전',()=>{
    const c=canvas(source.height,source.width),g=c.getContext('2d',{willReadFrequently:true});
    g.translate(c.width,0);g.rotate(Math.PI/2);g.drawImage(source,0,0);
    const next=quad.map(([x,y])=>[1-y,x]);next.unshift(next.pop());
    source.width=1;source.replaceWith(c);source=c;quad=next;found=locate(c,c.width,c.height);fit();
   });
   const reset=action('scanReset','전체',()=>{quad=ReceiptImage.full();hint.textContent='사진 전체를 읽어요.';render()});
   const snap=action('scanShutter','촬영',()=>{
    if(!stream||video.readyState<2)return;
    try{
     const crop=locate(video,video.videoWidth,video.videoHeight)||ReceiptImage.full();
     const c=frame(video,video.videoWidth,video.videoHeight);
     stop();snap.disabled=true;
     c.toBlob(blob=>{
      if(closed)return;
      if(!blob){finish(null,Error());return}
      file=blob;
      finish({file,source:c,quad:crop,automatic:true});
     },'image/jpeg',.94);
    }catch(e){finish(null,e)}
   });
   ok.className=snap.className='scanPrimary';
   bar.append(action('scanCancel','취소',cancel),title);
   stage.append(box);panel.append(bar,stage,hint,controls);document.body.append(panel);
   const ns='http://www.w3.org/2000/svg';
   const overlay=document.createElementNS(ns,'svg'),shade=document.createElementNS(ns,'path'),line=document.createElementNS(ns,'polygon');
   shade.setAttribute('fill-rule','evenodd');overlay.setAttribute('aria-hidden','true');
   overlay.append(shade,line);box.append(overlay);
   const handles=['왼쪽 위','오른쪽 위','오른쪽 아래','왼쪽 아래'].map((label,i)=>{
    const b=node('button','scanHandle');b.type='button';b.setAttribute('aria-label',label+' 모서리');
    function move(x,y){
     const clamp=t=>Math.max(0,Math.min(1,t));
     const next=quad.slice();next[i]=[clamp(x),clamp(y)];
     if(ReceiptImage.valid(next)){quad=next;render()}
    }
    b.onpointerdown=e=>{
     if(!e.isPrimary)return;
     b.setPointerCapture(e.pointerId);
     drag={id:e.pointerId,x:e.clientX,y:e.clientY,origin:quad[i]};
    };
    b.onpointermove=e=>{
     if(drag?.id!==e.pointerId)return;
     move(drag.origin[0]+(e.clientX-drag.x)/box.clientWidth,drag.origin[1]+(e.clientY-drag.y)/box.clientHeight);
    };
    b.onlostpointercapture=()=>{drag=null};
    b.onkeydown=e=>{
     const d={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]}[e.key];
     if(d){e.preventDefault();move(quad[i][0]+d[0]*.005,quad[i][1]+d[1]*.005)}
    };
    return b;
   });
   function render(){
    if(!quad)return;
    const w=box.clientWidth,h=box.clientHeight;
    const points=quad.map(([x,y],i)=>{
     handles[i].style.left=x*100+'%';handles[i].style.top=y*100+'%';
     return x*w+','+y*h;
    });
    line.setAttribute('points',points.join(' '));
    shade.setAttribute('d','M0 0H'+w+'V'+h+'H0Z M'+points.join(' L')+'Z');
   }
   function fit(){
    const w=source?.width||video.videoWidth,h=source?.height||video.videoHeight;
    if(!w||!h)return;
    const scale=Math.min(stage.clientWidth/w,stage.clientHeight/h);
    box.style.width=Math.round(w*scale)+'px';box.style.height=Math.round(h*scale)+'px';render();
   }
   const observer=new ResizeObserver(fit);observer.observe(stage);
   function edit(c){
    if(closed)return;
    source=c;found=locate(c,c.width,c.height);
    quad=found||ReceiptImage.full();panel.dataset.mode='edit';
    box.replaceChildren(c,overlay,...handles);bar.append(auto);
    controls.replaceChildren(rotate,reset,ok);
    hint.textContent=found?'영수증을 찾았어요. 필요하면 네 점을 끌어 조정하세요.':'네 점을 끌어 영수증 모서리에 맞추세요.';
    fit();
   }
   async function startCamera(){
    controls.append(snap);snap.disabled=true;
    hint.textContent='카메라를 준비하고 있어요.';
    const camera=await navigator.mediaDevices.getUserMedia({audio:false,video:{
     facingMode:{ideal:'environment'},width:{ideal:2560},height:{ideal:1920}
    }});
    if(closed){camera.getTracks().forEach(t=>t.stop());return}
    stream=camera;video.srcObject=camera;box.prepend(video);
    camera.getVideoTracks()[0].onended=()=>{if(stream)cameraError()};
    playTimeout=setTimeout(cameraError,8000);
    await video.play();clearTimeout(playTimeout);
    if(closed||!stream)return;
    video.onresize=fit;fit();snap.disabled=false;
    const steady=ReceiptImage.steady();
    function guide(){
     if(!stream||video.readyState<2)return;
     const found=locate(video,video.videoWidth,video.videoHeight);
     quad=found||[[.13,.06],[.87,.06],[.87,.94],[.13,.94]];
     const inside=ReceiptImage.framed(found);
     panel.dataset.mode=inside?'found':'aim';render();
     hint.textContent=inside?'잠시 그대로 두세요. 자동으로 촬영할게요.':'네 모서리를 화면에 맞추거나 촬영을 누르세요.';
     if(steady(found,performance.now()))snap.click();
    }
    guide();interval=setInterval(guide,220);
   }
   function cameraError(){
    if(closed)return;
    stop();box.replaceChildren();hint.textContent='카메라를 열 수 없어요. 기본 카메라를 사용해 주세요.';
    controls.replaceChildren(action('scanFallback','기본 카메라 열기',()=>finish({fallback:true})));
   }
   signal.addEventListener('abort',cancel,{once:true});
   document.addEventListener('visibilitychange',visibility);
   window.addEventListener('pagehide',cancel);panel.oncancel=cancel;
   panel.showModal();
   if(signal.aborted){cancel();return}
   if(file){
    hint.textContent='영수증 테두리를 찾고 있어요.';
    decode(file).then(edit).catch(e=>finish(null,e));
   }else startCamera().catch(cameraError);
  });
 }
 return {live,open};
})();
