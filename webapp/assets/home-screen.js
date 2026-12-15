'use strict';
(()=>{
 const guide=$('homeGuide'),standalone=()=>navigator.standalone===true||matchMedia('(display-mode: standalone)').matches;
 const fromCar=portable&&/^#connect(?:-[0-9.]+)?$/.test(location.hash);
 const prompted='vn.install.guide.v1';
 const onboarding=portable&&(!location.hash||fromCar);
 let prompt=null,installed=standalone(),state='saving';
 const ios=/iPhone|iPad|iPod/.test(navigator.userAgent)||(navigator.platform==='MacIntel'&&navigator.maxTouchPoints>1);
 function platform(apple){
  $('iosSteps').hidden=!apple;$('androidSteps').hidden=apple;
  $('showIos').setAttribute('aria-pressed',String(apple));
  $('showAndroid').setAttribute('aria-pressed',String(!apple));
 }
 platform(ios||(!/Android|Chrome|Chromium/i.test(navigator.userAgent)));
 $('showIos').onclick=()=>platform(true);
 $('showAndroid').onclick=()=>platform(false);
 function render(){
  const done=installed||standalone();
  $('guideLabel').textContent=done?'홈 화면 안내':portable&&prompt&&state==='ready'?'N Drive 설치':'홈 화면에 추가';
  $('homeTitle').textContent=done?'홈 화면 안내':'홈 화면에 추가';
  $('installNow').hidden=!prompt||done||state!=='ready';
  let note;
  if(portable){
   const description={
    saving:'오프라인 실행에 필요한 파일을 저장하고 있어요.',
    ready:'오프라인 준비 완료 · 인터넷 없이 차계부와 영수증 인식을 사용할 수 있어요.',
    error:'오프라인 저장 실패 · 연결과 저장 공간을 확인한 뒤 다시 열어 주세요.'
   };
   note=description[state];
   const cache=state==='ready'?'오프라인 준비 완료':state==='saving'?'저장 중…':'저장 확인 필요';
   $('state').textContent=cache;
   $('state').dataset.state=state==='ready'?'READY':'WAIT';
   $('linkTitle').textContent='차량에 연결하기';
   $('linkNote').textContent='블루투스 테더링으로 내비에 연결한 뒤 차량 화면을 여세요. 저장한 화면 파일을 먼저 사용해요.';
   if(!done&&guide.classList.contains('firstVisit')){
    $('homeTitle').textContent='N Drive 설치하기';
    note='이미 설치했다면 홈 화면에서 N Drive를 여세요.';
   }
   $('iosNote').textContent='설치 후 온라인에서 N Drive를 열고 설정에서 ‘오프라인 준비 완료’를 확인하세요.';
   $('chromeAction').innerHTML='<strong>설치</strong> 또는 <strong>앱 설치</strong>를 누르고 한 번 더 확인하세요.';
   $('chromeNote').textContent='설치가 보이지 않으면 바로가기 만들기를 선택하세요.';
   CarLink.render(cache);
  }else if(preview){
   note='미리보기 파일에서는 등록할 수 없어요. 휴대폰에서 N Drive 주소를 연 다음 진행하세요.';
  }else if($('fixed').hidden){
   note='차량 연결용 바로가기예요. 내비에 연결한 상태에서만 열려요.';
  }else{
   note='QR의 숫자 주소는 바뀔 수 있어요. 먼저 고정 주소를 열고 등록하세요. 주소별로 차계부는 따로 저장돼요.';
  }
  $('homeNote').textContent=note;
 }
 if(!$('fixed').hidden){
  $('homeFixed').hidden=false;$('homeFixed').href=$('fixed').href+'#home-screen';
 }
 function open(){render();if(!guide.open)guide.showModal()}
 $('openGuide').onclick=open;
 $('closeGuide').onclick=()=>guide.close();
 render();
 if(location.hash==='#home-screen'){
  history.replaceState(null,'',location.pathname);open();
 }
 if(!portable){
  if(!preview){
   $('guideLabel').textContent='N Drive 설치';
   $('openGuide').removeAttribute('aria-haspopup');
   $('openGuide').onclick=()=>location.assign('https://reikop.io/n-web/#home-screen');
  }
  if(!preview&&(location.hash==='#drive'||location.hash==='#meter-link'||!location.hash&&!tripVisit&&location.port==='8787')){
   show('gauges');
  }
  return;
 }

 // The browser installation guide and QR fallback still work independently.
 $('state').onclick=open;
 $('state').setAttribute('aria-label','오프라인 저장 및 홈 화면 안내');
 $('linkHostLabel').textContent='차량 화면 주소';
 $('linkHost').textContent=VehicleUI.address;
 $('openVehicle').href=VehicleUI.address+'/#drive';
 $('snapshots').hidden=true;
 $('myData').firstChild.textContent='내 기록 · 백업 ';
 $('recheck').hidden=true;
 $('openVehicle').hidden=false;
 $('direct').lastChild.textContent='검색어 확인';
 $('direct').setAttribute('aria-label','검색어 즐겨찾기 확인');
 window.addEventListener('beforeinstallprompt',event=>{
  event.preventDefault();prompt=event;render();
 });
 window.addEventListener('appinstalled',()=>{installed=true;prompt=null;guide.close();render()});
 $('installNow').onclick=async()=>{
  const event=prompt;if(!event)return;
  prompt=null;render();
  try{await event.prompt();await event.userChoice}catch{render()}
 };
 async function cacheApp(){
  try{
   if(!window.isSecureContext||!navigator.serviceWorker)throw Error();
   // A previous worker can already have installed this version before the
   // first offline launch. A new CDN URL must not invalidate that local copy.
   const existing=await navigator.serviceWorker.getRegistration('./');
   const controlled=existing?.scope===new URL('./',document.baseURI).href&&
    existing.active?.state==='activated'&&navigator.serviceWorker.controller===existing.active;
   if(controlled){state='ready';render()}
   const registration=await navigator.serviceWorker.register('./sw.js?v=__CACHE_TAG__',{scope:'./',updateViaCache:'none'})
    .catch(e=>{if(controlled)return existing;throw e});
   function check(){
    if(registration.active?.state==='activated'){state='ready';render()}
    else if(!registration.active&&!registration.installing&&!registration.waiting){state='error';render()}
   }
   const worker=registration.installing||registration.waiting||registration.active;
   worker?.addEventListener('statechange',check);check();
   navigator.serviceWorker.ready.then(()=>{state='ready';render()});
  }catch{state='error';render()}
 }
 const auto=installed&&onboarding&&location.origin==='https://reikop.io';
 show(auto||Trip.pending()&&!fromCar?'recent':'connection');
 if(auto)CarLink.start();
 if(fromCar)history.replaceState(null,'',location.pathname);
 let seen=false;
 try{seen=localStorage.getItem(prompted)==='1'}catch{}
 if(installed)try{localStorage.setItem(prompted,'1')}catch{}
 if(onboarding&&!installed&&!seen&&!Trip.pending()){
  guide.classList.add('firstVisit');
  const skip=$('continueBrowser');
  skip.hidden=false;
  if(fromCar)skip.textContent='설치 없이 차량 화면 열기';
  skip.onclick=()=>{guide.close();if(fromCar)$('openVehicle').click()};
  guide.addEventListener('close',()=>{
   try{localStorage.setItem(prompted,'1')}catch{}
   skip.hidden=true;guide.classList.remove('firstVisit');render();
  },{once:true});
  open();
 }
 cacheApp();
})();
