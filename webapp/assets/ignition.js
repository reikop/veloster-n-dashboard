// Startup self-test. The dial is decorative and never displays live warning states.
(()=>{
 const intro=document.getElementById('ignition');
 if(location.hash||matchMedia('(prefers-reduced-motion: reduce)').matches)return;

 // The photographed scale is more tightly spaced above 5,000 rpm.
 const angles=[90.6,126.6,162.4,197.8,234.7,271.3,300.9,330.7,360];
 const centers=[[179,291],[113,270],[75,216],[72.5,145],[113,90],[183,69.5],[241,88],[280,130],[295,181]];
 // Outlined numerals keep the same slant and stroke on iOS and Android.
 const figures=[
  'M7 0Q14 0 14 8.5T7 17T0 8.5T7 0M7 3.5Q4 3.5 4 8.5T7 13.5T10 8.5T7 3.5',
  'M1.2 5.4 6.3.4H10V16.6H6V5.2L3.3 7.9Z',
  'M.5 5.6C.9 1.8 3.6 0 7 0 11.1 0 13.2 2 13.2 5.3 13.2 9.7 8 11.1 5.9 13.2H13.1V16.6H.5V14C.7 10 9.2 8.3 9.2 5.4 9.2 2.7 4.9 2.6 4.2 6Z',
  'M.6 4.2C1.5 1.1 4 0 7.2 0 12.9 0 15.4 5.1 11.2 8 16.4 10.2 13.9 17 7.1 17 3.6 17 1.1 15.3.3 12.3L4.1 11.4C5.5 15 10 13.7 9.9 11.6 9.9 10.1 8.2 9.9 5.4 9.9V6.9C7.4 6.9 9.4 6.9 9.4 5.1 9.4 3.2 5.6 2.2 4.4 5.2Z',
  'M.1 10.1 7.6.3H12V10H14V13.3H12V16.6H8.2V13.3H.1ZM4 10H8.2V4.6Z',
  'M2 .4H13V3.8H5.2L4.8 6.5C9.2 4 13.8 6.5 13.8 11.1 13.8 14.7 11.1 17 7 17 3.5 17 1 15.4.2 12.8L4 11.9C5.9 15.3 10 13.6 10 11.2 10 8.8 7 7.7 4.4 10L.9 9.4Z',
  'M6 6.3C10.6 4.8 14 7.4 14 11 14 14.4 11.3 17 7.1 17 3.1 17 .4 14.7.4 11 .4 8.4 2 6.2 6.8.3H11.4ZM7.2 9Q4.4 9 4.4 11.3T7.2 13.7T10 11.3T7.2 9',
  'M.5.4H13.3V3.4L7 16.7H2.8L9.1 3.8H.5Z',
  'M3 8C-1 5.3.9 0 7 0 13.1 0 15 5.3 11 8 16 10.4 14.2 17 7 17S-2 10.4 3 8M7 3Q4.7 3 4.7 4.9T7 6.8T9.3 4.9T7 3M7 9.7Q4.2 9.7 4.2 11.7T7 13.7T9.8 11.7T7 9.7'
 ];
 const radial=(x,y,angle,r,width,height,fill)=>'<rect transform="translate('+x+' '+y+') rotate('+angle.toFixed(2)+')" x="'+(r-width/2)+'" y="'+(-height/2)+'" width="'+width+'" height="'+height+'" rx="'+Math.min(1.25,height/2)+'" fill="'+fill+'"/>';
 let marks='',letters='',lamps='',water='';
 angles.forEach((angle,i)=>{
  marks+=radial(179,180,angle,137.4,i>6?11:13.5,4.5,i>=7?'#ff1747':'#dceaff');
  if(i<8)for(let j=1;j<5;j++){
   const a=angle+(angles[i+1]-angle)*j/5;
   marks+=radial(179,180,a,139,3.3,3.3,a>=321?'#d32442':'#dbe8ff');
  }
  const [x,y]=centers[i];
  letters+='<path transform="translate('+x+' '+y+') skewX(-10) translate(-7 -8.5)" d="'+figures[i]+'"/>';
 });
 // The lamps cross the needle between 5,900 and 8,000 rpm. The end lamps
 // are closer to the turnaround, where the needle is moving more slowly.
 const lampTimes=[[587,534],[599,512],[612,489],[626,464],[640,436],[656,406],[674,372],[695,333],[720,284],[755,215]];
 lampTimes.forEach(([start,duration],i)=>{
  const angle=297.5+i*6.45;
  lamps+='<g style="animation-delay:'+start+'ms;animation-duration:'+duration+'ms">'+
   radial(179,180,angle,155.5,4.1,14.8,i<4?'#ffab08':'#ff1646')+'</g>';
 });
 for(let i=0;i<=8;i++){
  water+=radial(241.5,244,90+i*22.5,39,i%2?6:12,i%2?1.9:3.2,i===8?'#ff1f49':'#eef4ff');
 }
 intro.insertAdjacentHTML('beforeend',`<svg class="sweepFace" viewBox="0 0 360 360" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
 <defs>
  <linearGradient id="rpm-rim" x2=".38" y2="1">
   <stop stop-color="#303849"/><stop offset=".13" stop-color="#0c1020"/><stop offset=".36" stop-color="#171c30"/>
   <stop offset=".55" stop-color="#02030b"/><stop offset=".79" stop-color="#38455e"/><stop offset=".94" stop-color="#0b0d15"/><stop offset="1" stop-color="#555661"/>
  </linearGradient>
  <radialGradient id="rpm-bowl">
   <stop stop-color="#04050c"/><stop offset=".84" stop-color="#050611"/><stop offset=".93" stop-color="#10162b"/>
   <stop offset=".97" stop-color="#090b16"/><stop offset="1" stop-color="#010207"/>
  </radialGradient>
  <radialGradient id="rpm-scale">
   <stop stop-color="#080913"/><stop offset=".83" stop-color="#050610"/><stop offset=".86" stop-color="#18223a"/>
   <stop offset=".89" stop-color="#0b1122"/><stop offset=".98" stop-color="#050918"/><stop offset="1" stop-color="#101838"/>
  </radialGradient>
  <linearGradient id="rpm-blue" x2="1" y2=".35">
   <stop stop-color="#223e85"/><stop offset=".39" stop-color="#618ce7"/><stop offset=".69" stop-color="#264587"/><stop offset="1" stop-color="#517ee7"/>
  </linearGradient>
  <radialGradient id="rpm-center" cx=".27" cy=".3" r=".84"><stop stop-color="#111223"/><stop offset="1" stop-color="#060711"/></radialGradient>
  <linearGradient id="rpm-hub" x1=".13" y1=".97" x2=".85" y2=".07">
   <stop stop-color="#acb2cc"/><stop offset=".16" stop-color="#0b0d17"/><stop offset=".56" stop-color="#02040b"/><stop offset=".86" stop-color="#282d43"/><stop offset="1" stop-color="#10121e"/>
  </linearGradient>
  <linearGradient id="rpm-needle">
   <stop stop-color="#b3132d"/><stop offset=".28" stop-color="#ff304a"/><stop offset=".7" stop-color="#f92336"/><stop offset="1" stop-color="#fb4452"/>
  </linearGradient>
  <linearGradient id="rpm-chrome" x2=".36" y2="1">
   <stop stop-color="#848399"/><stop offset=".58" stop-color="#e2e1f1"/><stop offset="1" stop-color="#9998ad"/>
  </linearGradient>
  <path id="rpm-unit" d="M189 322 A142 142 0 0 0 270 289"/>
  <path id="rpm-n" d="M105 324 167 192C224 186 237 211 273 248Q286 261 294 243L326 175H398L328 326C268 330 249 301 223 275Q213 264 207 264L178 324Z"/>
  <g id="rpm-cap">
   <circle r="29" cx="1" cy="2" fill="#00010a"/>
   <circle r="27" fill="url(#rpm-hub)"/>
   <circle r="23" fill="#040510"/><circle r="19" fill="url(#rpm-center)" stroke="#121420"/>
   <path d="M-19-12Q-8-26 12-19" stroke="#485168" stroke-width=".85" fill="none"/>
  </g>
 </defs>
 <circle cx="179" cy="180" r="178" fill="url(#rpm-bowl)" stroke="url(#rpm-rim)" stroke-width="2.7"/>
 <circle cx="179" cy="180" r="160" fill="#04040b" stroke="#01020a" stroke-width="3"/>
 <circle cx="179" cy="180" r="149.5" fill="url(#rpm-scale)" stroke="url(#rpm-blue)" stroke-width="1.8"/>
 <circle cx="179" cy="180" r="129" fill="#04050e" stroke="#314164" stroke-width=".8"/>
 <circle cx="179" cy="180" r="127" fill="url(#rpm-center)" opacity=".44"/>
 <circle cx="179" cy="180" r="83" fill="url(#rpm-center)" stroke="#04050b" stroke-width="1.4"/>
 <g class="rpmIllum">${marks}<g fill="#e4efff" fill-rule="evenodd">${letters}</g>
  <text fill="#e2ebff" font-family="Arial,sans-serif" font-weight="bold" font-size="10.2" letter-spacing=".25"><textPath href="#rpm-unit">x1000rpm</textPath></text>
 </g>
 <g class="rpmShift">${lamps}</g>
 <g transform="translate(147.7 94.5) scale(.128 .115)">
  <use href="#rpm-n" x="13" y="8" fill="#00010a" stroke="#02030a" stroke-width="14"/>
  <use href="#rpm-n" fill="url(#rpm-chrome)" stroke="#39364a" stroke-width="3"/>
  <path d="M295 194H315L294 239Q287 253 275 240Z" fill="#982637"/>
 </g>
 <g class="rpmCheck" fill="none" stroke="#ff164b" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">
  <path d="M225 167H250V180H225ZM229 167V164H233V167M243 167V164H247V167M229 172H233M242 172H246M244 170V174"/>
  <path d="M226 142 221 139 224 136 229 140H240L250 138 251 141 247 140 240 148H228V142Z M235 137V140M231 137H239"/>
  <path d="M252 142Q249 147 252 147Q255 147 252 142" fill="#ff164b" stroke="none"/>
  <circle cx="118" cy="169" r="4.7"/><circle cx="134" cy="169" r="4.7"/>
  <path d="M112 164Q108 169 112 174M124 164Q128 169 124 174M128 164Q124 169 128 174M140 164Q144 169 140 174M118 166.6V169M118 171.6h.1M133 171.6V166.5H135Q137.5 168 135 169.5H133" stroke-width="1.55"/>
  <text x="110" y="187" textLength="32" lengthAdjust="spacingAndGlyphs" stroke-width=".5" font-family="Arial,sans-serif" font-size="12.5" font-weight="900" fill="#ff164b">BRAKE</text>
 </g>
 <g class="rpmWater">
  <circle cx="241.5" cy="244" r="49" fill="url(#rpm-center)" stroke="#060710"/>
  ${water}
  <path fill="none" stroke="#eaf3ff" stroke-width="2.4" stroke-linecap="round" d="M251 206V214M256 206V214M251 210H256M256 278C256 273 250 273 250 279S256 285 256 282"/>
  <g fill="none" stroke="#edf3ff" stroke-width="1.65" stroke-linecap="round">
   <path d="M275 244V235Q277 233 277 235V244M278 236H280M278 239H280M278 242H280"/>
   <path d="M267 245q2.2 2.4 4.5 0t4.5 0t4.5 0t4.5 0M267 248q2.2 2.4 4.5 0t4.5 0t4.5 0t4.5 0"/>
  </g>
  <use href="#rpm-cap" transform="translate(241.5 244) scale(.65)"/>
  <g class="sweepCoolant">
   <path d="M239 231H244L244.1 255 245 257 243 285H239L238 256 239 254Z" fill="#000109" opacity=".8" transform="translate(1 1.5)"/>
   <path d="M239 231H244L244.1 255 245 257 243 285H239L238 256 239 254Z" fill="url(#rpm-needle)"/>
  </g>
 </g>
 <use href="#rpm-cap" transform="translate(176 178)"/>
 <g class="sweepNeedle">
  <path d="M173 158H179V201L181 202 179 316H173L171 202 173 201Z" fill="#030109" transform="translate(1.7 2.5)" opacity=".85"/>
  <path d="M173 159Q176 157 179 159V201L181 203 179 316Q176 317 173 316L171 203 173 201Z" fill="url(#rpm-needle)"/>
  <path d="M173.2 159H175V201L173.4 203 174 315 172 203 173.2 201" fill="#ff6173" opacity=".58"/>
 </g>
 </svg>`);
 const done=()=>intro.remove();
 intro.addEventListener('pointerdown',e=>{e.preventDefault();done()},{once:true});
 intro.addEventListener('animationend',e=>{if(e.target===intro)done()});
 intro.hidden=false;
 setTimeout(done,2150);
})();
