// Decorative startup sweep. It never reads or simulates a live vehicle signal.
(()=>{
 const intro=document.getElementById('ignition');
 if(location.hash||matchMedia('(prefers-reduced-motion: reduce)').matches)return;
 const point=(angle,r)=>{
  const a=angle*Math.PI/180;
  return [180+r*Math.cos(a),180+r*Math.sin(a)].map(v=>v.toFixed(2)).join(' ');
 };
 const track=(start,end,r)=>'M'+point(start,r)+'A'+r+' '+r+' 0 '+(end-start>180?1:0)+' 1 '+point(end,r);
 let marks='',digits='';
 for(let i=0;i<=80;i++){
  const a=142+i*3.2,major=i%10===0;
  marks+='<path d="M'+point(a,major?122:i%5?132:128)+'L'+point(a,139)+'" stroke="'+
    (i>=65?'#ff445a':major?'#ddf5ff':'#7196b5')+'" stroke-width="'+(major?2.5:1)+'"/>';
  if(major){
   const [x,y]=point(a,108).split(' ');
   digits+='<text x="'+x+'" y="'+(+y+5)+'" fill="'+(i>=70?'#ff5962':'#b2cde1')+'">'+(i/10)+'</text>';
  }
 }
 intro.innerHTML='<div class="sweepFace">'+
  '<svg viewBox="0 0 360 360" fill="none" aria-hidden="true">'+
  '<defs><linearGradient id="sweepColor"><stop stop-color="#3b9af1"/><stop offset=".46" stop-color="#baeaff"/><stop offset=".85" stop-color="#7bcbff"/><stop offset="1" stop-color="#fff"/></linearGradient></defs>'+
  '<circle cx="180" cy="180" r="163" stroke="#6287a3" stroke-opacity=".27"/>'+
  '<path d="'+track(137,403,154)+'" stroke="#253d54" stroke-width="5"/>'+
  '<path d="'+track(142,398,146)+'" stroke="#30485e" stroke-width="5"/>'+
  '<path d="'+track(350,398,146)+'" stroke="#ce203f" stroke-width="5"/>'+
  '<g class="sweepMarks">'+marks+digits+'</g>'+
  '<path class="sweepBand" d="'+track(142,398,146)+'" stroke="url(#sweepColor)" stroke-width="5" pathLength="100"/>'+
  '<path class="sweepNeedle" d="M270 177L340 180 270 183Z" fill="#ff354c"/>'+
  '<circle cx="180" cy="180" r="85" stroke="#93c7e3" stroke-opacity=".18"/>'+
  '<path stroke="#5983a5" stroke-width="1" d="'+track(46,134,145)+'"/>'+
  '<path transform="translate(180 308) skewX(-24)" d="M-15-8h8V8h-8z" fill="#9edcff"/>'+
  '<path transform="translate(180 308) skewX(-24)" d="M-4-8h8V8h-8z" fill="#2865af"/>'+
  '<path transform="translate(180 308) skewX(-24)" d="M7-8h8V8H7z" fill="#f52e4d"/>'+
  '</svg><div class="sweepBrand"></div><b>N DRIVE</b></div>';
 intro.querySelector('.sweepBrand').append(document.querySelector('.brand').cloneNode());
 const done=()=>intro.remove();
 intro.addEventListener('pointerdown',e=>{e.preventDefault();done()},{once:true});
 intro.addEventListener('animationend',e=>{if(e.target===intro)done()});
 intro.hidden=false;
 setTimeout(done,1650);
})();
