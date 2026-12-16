'use strict';
(()=>{
 const guide=$('homeGuide'),standalone=()=>navigator.standalone===true||matchMedia('(display-mode: standalone)').matches;
 const fromCar=portable&&/^#connect(?:-[0-9.]+)?$/.test(location.hash);
 const prompted='vn.install.guide.v1';
 // PWA_BEGIN
 const workerURL=new URL('./sw.js?v=__CACHE_TAG__',document.baseURI).href;
 let progressText='오프라인 설치 중 · 약 __OFFLINE_MB__ MB';
 const install=node('button','','오프라인 설치');
 install.id='offlineInstall';install.type='button';
 const meter=node('progress','');meter.max=100;
 meter.setAttribute('aria-label','오프라인 설치 진행률');
 $('linkHost').after(install,meter);
 const inventory=node('div','installInventory');
 inventory.hidden=true;
 const packRows=[['N Drive','화면과 글꼴'],['차량 화면','HTML · JS · 이미지'],['한국어 정밀 인식','PaddleOCR · 20.5 MB']];
 for(const [name,note] of packRows){
  const row=node('div','');
  row.append(node('strong','',name),node('span','',note));inventory.append(row);
 }
 const browsers=guide.querySelector('.homeBrowsers');
 browsers.before(inventory);
 guide.addEventListener('close',()=>{inventory.hidden=true;browsers.hidden=false});
 install.onclick=()=>{
  if(state==='browser'){open();return}
  if(state==='error'){state='saving';render();cacheApp();return}
  inventory.hidden=false;browsers.hidden=true;
  open();
 };
 navigator.serviceWorker?.addEventListener('message',event=>{
  const msg=event.data;
  if(event.source?.scriptURL!==workerURL||msg?.type!=='n-drive-install'||state!=='saving')return;
  if(!Number.isInteger(msg.total)||!Number.isInteger(msg.done)||msg.total<=0||msg.done<0||msg.done>msg.total)return;
  meter.value=Math.floor(msg.done/msg.total*100);
  progressText=(msg.ocr?'PaddleOCR':'오프라인 설치 중')+' · '+msg.done+'/'+msg.total;
  render();
 });
 window.addEventListener('online',()=>{if(state==='error'){state='saving';render();cacheApp()}});
 // PWA_END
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
    error:'오프라인 저장 실패 · 연결과 저장 공간을 확인한 뒤 다시 열어 주세요.',
    browser:'Safari에서는 저장하지 않아요. 홈 화면에 추가한 N Drive를 처음 열 때 오프라인 설치가 진행돼요.'
   };
   note=description[state];
   const cache=state==='ready'?'오프라인 준비 완료':state==='saving'?'저장 중…':state==='browser'?'홈 화면에서 설치':'저장 확인 필요';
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
   // PWA_BEGIN
   const ready=state==='ready',failed=state==='error';
   const browser=state==='browser';
   install.textContent=ready?'설치 내역':failed?'다시 설치':browser?'설치 방법':'설치 정보';
   meter.hidden=state!=='saving';
   $('linkHost').textContent=ready?'오프라인 준비 완료':failed?'오프라인 설치 실패':browser?'홈 화면 앱에서 오프라인 설치':progressText;
   if(!inventory.hidden){
    $('homeTitle').textContent=ready?'오프라인 설치 완료':'오프라인 설치';
    note=failed?description.error:(ready?'약 __OFFLINE_MB__ MB 저장 완료':progressText)+'\n영수증은 휴대폰에서 읽어요. 실시간 정보는 내비 연결이 필요해요.';
   }else if(browser)note=description.browser+' 약 __OFFLINE_MB__ MB의 데이터가 필요합니다.';
   else if(guide.classList.contains('firstVisit'))note='앱과 차량 화면, 한국어 영수증 인식기를 함께 저장해요. 약 __OFFLINE_MB__ MB의 데이터가 필요합니다.';
   // PWA_END
  }else if(preview){
   note='미리보기 파일에서는 등록할 수 없어요. 휴대폰에서 N Drive 주소를 연 다음 진행하세요.';
  }else if($('fixed').hidden){
   note='내비와 블루투스 테더링이 연결돼 있으면 인터넷 없이 열려요.';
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
  if(!preview&&(location.hash==='#drive'||location.hash==='#meter-link'||!location.hash&&!tripVisit&&location.port==='8787')){
   show('gauges');
  }
  return;
 }

 // The browser installation guide and QR fallback still work independently.
 if(ios)document.body.classList.add('appleMobile');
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
 const refresh=location.search==='?update=1';
 async function checkRevision(registration){
  if(!navigator.onLine||registration.installing||registration.waiting)return;
  try{
   // Use a query outside the offline cache. Only a build id is accepted.
   const r=await fetch('./n-web.webmanifest?revision',{mode:'same-origin',credentials:'omit',redirect:'error',cache:'no-store'});
   if(!r.ok)return;
   const next=(await r.json()).n_drive_revision;
   if(typeof next!=='string'||!/^[a-f0-9]{16}$/.test(next)||next==='__CACHE_TAG__')return;
   await navigator.serviceWorker.register('./sw.js?v='+next,{scope:'./',updateViaCache:'none'});
  }catch{} // Keep the working offline app.
 }
 async function cacheApp(){
  try{
   if(!window.isSecureContext||!navigator.serviceWorker)throw Error();
   // A previous worker can already have installed this version before the
   // first offline launch. A new CDN URL must not invalidate that local copy.
   const existing=await navigator.serviceWorker.getRegistration('./');
   // PWA_BEGIN
   {
   const current=reg=>reg?.active?.state==='activated'&&reg.active.scriptURL===workerURL&&
    navigator.serviceWorker.controller===reg.active;
   if(current(existing)){
    state='ready';render();checkRevision(existing);
    window.addEventListener('online',()=>checkRevision(existing),{once:true});
    return;
   }
   // iPhone Safari and its home screen app have separate storage. Download
   // the 25 MB set once, in the home screen app, never in a Safari tab.
   if(ios&&!standalone()){state='browser';render();return}
   const registration=await navigator.serviceWorker.register('./sw.js?v=__CACHE_TAG__',{scope:'./',updateViaCache:'none'});
   const checkInstall=()=>{
    if(current(registration)){
     state='ready';render();
     navigator.serviceWorker.removeEventListener('controllerchange',checkInstall);
    }else if(registration.waiting?.scriptURL===workerURL){
     registration.waiting.postMessage('n-drive-activate');
    }else if(!registration.installing&&!registration.waiting&&registration.active?.scriptURL!==workerURL){
     state='error';render();
     navigator.serviceWorker.removeEventListener('controllerchange',checkInstall);
    }
   };
   navigator.serviceWorker.addEventListener('controllerchange',checkInstall);
   const candidate=registration.installing||registration.waiting||registration.active;
   candidate?.addEventListener('statechange',checkInstall);
   checkInstall();
   return;
   }
   // PWA_END
   // VEHICLE_BEGIN
   const controlled=existing?.scope===new URL('./',document.baseURI).href&&
    existing.active?.state==='activated'&&navigator.serviceWorker.controller===existing.active;
   if(controlled){
    state='ready';render();
    if(!refresh&&existing.active.scriptURL===new URL('./sw.js?v=__CACHE_TAG__',document.baseURI).href){
     checkRevision(existing);
     window.addEventListener('online',()=>checkRevision(existing),{once:true});
     return;
    }
   }
   const registration=await navigator.serviceWorker.register('./sw.js?v=__CACHE_TAG__',{scope:'./',updateViaCache:'none'})
    .catch(e=>{if(controlled)return existing;throw e});
   function check(){
    if(refresh&&registration.waiting)registration.waiting.postMessage('n-drive-activate');
    if(registration.active?.state==='activated'){state='ready';render()}
    else if(!registration.active&&!registration.installing&&!registration.waiting){state='error';render()}
   }
   const worker=registration.installing||registration.waiting||registration.active;
   worker?.addEventListener('statechange',check);check();
   navigator.serviceWorker.ready.then(()=>{state='ready';render()});
   // VEHICLE_END
  }catch{state='error';render()}
 }
 const auto=installed&&onboarding&&location.origin==='https://reikop.io';
 show(auto||Trip.pending()&&!fromCar?'recent':'connection');
 if(auto)CarLink.start(ios,true);
 if(fromCar||refresh)history.replaceState(null,'',location.pathname);
 let seen=false;
 try{seen=localStorage.getItem(prompted)==='1'}catch{}
 const safari=ios&&!installed&&onboarding&&!fromCar&&location.origin==='https://reikop.io';
 if(safari&&(seen||Trip.pending()))CarLink.start(true,false);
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
   if(safari)CarLink.start(true,false);
  },{once:true});
  open();
 }
 cacheApp();
})();
