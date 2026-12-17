'use strict';
// Installed HTTPS app only. Consent for manual v1 backups never opts a phone into v2.
const Cloud=(()=>{
 const {panel,put,actions,info,note,start,snapshot,summary,compatible,normalize,review,lastKm,mergeReading}=Records;
 const consent='vn.vehicleBackup.auto.v2',utf=new TextEncoder(),origin='http://veloster.local:8787';
 const hex=data=>Array.from(new Uint8Array(data),v=>v.toString(16).padStart(2,'0')).join('');
 const unhex=s=>Uint8Array.from(s.match(/../g),v=>parseInt(v,16));
 const decode=s=>Uint8Array.from(atob(s),c=>c.charCodeAt(0));
 function encode(bytes){
  let out='';
  for(let i=0;i<bytes.length;i+=8192)out+=String.fromCharCode(...bytes.subarray(i,i+8192));
  return btoa(out);
 }
 const session=()=>{try{return localStorage.getItem(consent)}catch{return null}};
 let cancelPair,active=new Set(),timer,chain=Promise.resolve(),status='';
 const stopped='자동 백업 연결이 해제됐어요.';
 function ensure(id){if(!id||id!==session())throw Error(stopped)}
 function report(text){
  status=text;
  card();
 }
 // Settings shows the backup state and its actions directly; detail pages open as a sheet.
 const box=node('section','');box.id='backupCard';box.setAttribute('aria-labelledby','backupTitle');
 $('storage').after(box);
 async function home(message){
  if(message)report(message);
  if(panel.open)panel.close();
  card();
 }
 function sheet(fn){
  if(!panel.open)panel.showModal();
  try{return Promise.resolve(fn()).catch(e=>home(e.name==='Error'?e.message:'백업에 연결할 수 없어요. 기기 저장을 유지합니다.'))}
  catch(e){return home(e.message)}
 }
 let drawing=0;
 async function card(){
  const turn=++drawing,id=session(),bound=id&&await device(id).catch(()=>null);
  if(turn!==drawing)return;
  const head=node('div','backupHead'),title=node('b','','데이터 백업'),state=node('span','',id?(bound?'켜짐':'연결 대기'):'꺼짐');
  title.id='backupTitle';state.dataset.on=bound?'1':'';head.append(title,state);
  const line=node('p','',!id?'지금은 이 기기에만 저장해요. 켜면 차계부와 즐겨찾기를 다른 휴대폰에서도 복원할 수 있어요.':
   bound?(status||'새 기록을 자동으로 백업해요.'):'계기판에서 선택한 휴대폰으로 블루투스 테더링을 연결한 뒤 다시 연결해 주세요.');
  line.id='backupLine';line.setAttribute('role','status');
  const row=node('div','backupActions');
  const button=(label,fn,style)=>{const b=node('button',style||'',label);b.onclick=fn;row.append(b);return b};
  if(!id)button('자동 백업 켜기',()=>sheet(policy),'yes');
  else if(!bound){
   button('백업 다시 연결',()=>sheet(()=>guardedPair(id)),'yes');
   button('동의 관리',()=>sheet(policy));
  }else{
   const now=button('지금 백업',()=>{
    now.disabled=true;
    serial(()=>backup(id)).catch(e=>{if(session()===id)report(e.name==='Error'?e.message:'기기에 저장했어요. 보관함 연결을 확인하세요.')})
     .finally(()=>{now.disabled=false});
   },'yes');
   button('보관함 · 복원',()=>sheet(()=>{start('데이터 백업');note('서버 사본을 확인하고 있어요.');return serial(()=>overview(id))}));
   button('동의 관리',()=>sheet(policy),'link');
  }
  box.replaceChildren(head,line,row);
 }
 function stop(){
  clearTimeout(timer);cancelPair?.();
  for(const task of active)task.abort();
  status='';
 }
 Records.onClose(()=>cancelPair?.());
 window.addEventListener('pagehide',stop);
 window.addEventListener('storage',e=>{
  if(e.key===consent||e.key===null){stop();if(panel.open)panel.close();card()}
 });
 // Structured cloning keeps the HMAC key non-exportable. Never put it in JSON or a URL.
 function device(id,value){
  return new Promise((resolve,reject)=>{
   const req=indexedDB.open('vn.private.device',1);
   req.onupgradeneeded=()=>req.result.createObjectStore('devices');
   req.onerror=()=>reject(req.error);
   req.onsuccess=()=>{
    const db=req.result,tx=db.transaction('devices',value===undefined?'readonly':'readwrite');
    const store=tx.objectStore('devices');
    const op=value===undefined?store.get(id):value===null?store.delete(id):store.put(value,id);
    tx.oncomplete=()=>{db.close();resolve(op.result)};
    tx.onabort=()=>{db.close();reject(tx.error)};
   };
  });
 }
 async function withdraw(id){
  ensure(id);localStorage.removeItem(consent);stop();
  await device(id,null);
 }
 async function connect(id,record){
  ensure(id);
  const d=record||await device(id);
  if(!d)throw Error('내비에 연결된 휴대폰에서 자동 백업을 켜 주세요.');
  const derive=label=>crypto.subtle.sign('HMAC',d.key,utf.encode('nweb/v1/'+label));
  const access=hex(await derive('access'));
  const cipher=await crypto.subtle.importKey('raw',await derive('cipher'),'AES-GCM',false,['encrypt','decrypt']);
  ensure(id);
  return {id,d,access,cipher};
 }
 function alg(iv,rev){return {name:'AES-GCM',iv,additionalData:utf.encode('nweb/1/'+rev)}}
 async function request(auth,payload){
  ensure(auth.id);
  const ctrl=new AbortController();active.add(ctrl);
  const timeout=setTimeout(()=>ctrl.abort(),12000);
  let res,answer;
  try{
   res=await fetch('./vehicle.php',{method:'POST',credentials:'omit',redirect:'error',referrerPolicy:'same-origin',
     cache:'no-store',mode:'same-origin',signal:ctrl.signal,body:JSON.stringify(payload),
     headers:{'Content-Type':'application/json','X-N-Consent':'1','X-N-Vault':auth.access}});
   if(res.ok)answer=await res.json();
  }catch{throw Error('서버 응답을 확인하지 못했어요. 인터넷 연결 후 보관함에서 다시 확인하세요.')}
  finally{clearTimeout(timeout);active.delete(ctrl)}
  ensure(auth.id);
  if(res.status===403)throw Error('백업 권한이 아직 없어요. 지금은 이 기기에만 저장합니다.');
  if(res.status===409)throw Error('다른 기기가 먼저 변경했어요. 보관함을 다시 열어 주세요.');
  if(!res.ok||!Number.isSafeInteger(answer?.revision)||answer.revision<0)throw Error('서버가 백업을 처리하지 못했어요.');
  return answer;
 }
 async function read(auth){
  const {data,revision,generation}=await request(auth,{op:'read'});
  const {id,d}=auth;
  if(!Number.isSafeInteger(generation)||generation<0)throw Error('보관함 상태를 확인할 수 없어요.');
  if(d.generation!=null&&generation!==d.generation){
   await withdraw(id);
   throw Error('서버 사본이 삭제되어 자동 백업을 중단했어요. 다시 사용하려면 자동 백업을 켜세요.');
  }
  let remote=null;
  if(data!==''){
   try{
    if(typeof data!=='string'||data.length>1400000)throw Error();
    const bytes=decode(data);
    const plain=await crypto.subtle.decrypt(alg(bytes.slice(0,12),revision),auth.cipher,bytes.slice(12));
    remote=normalize(JSON.parse(new TextDecoder().decode(plain)));
   }catch{throw Error('백업 무결성을 확인할 수 없어요. 이 기기의 기록은 그대로입니다.')}
   if(remote.car!==d.car)throw Error('다른 차량의 백업이라 중단했어요.');
  }
  ensure(id);
  if(d.generation==null){
   d.generation=generation;
   await device(id,d);
  }
  return {remote,revision,generation};
 }
 async function save(auth,version,data){
  const {revision,generation}=version;
  const iv=crypto.getRandomValues(new Uint8Array(12));
  const cipher=await crypto.subtle.encrypt(alg(iv,revision+1),auth.cipher,utf.encode(JSON.stringify(normalize(data))));
  const bytes=new Uint8Array(iv.length+cipher.byteLength);bytes.set(iv);bytes.set(new Uint8Array(cipher),iv.length);
  await request(auth,{op:'save',revision,generation,data:encode(bytes)});
 }
 // Only append unseen records automatically. An edit or removal is never authority
 // to discard a record from another phone.
 function additions(local,remote){
  if(!remote)return local;
  compatible(local,remote);
  const entries=new Map(remote.entries.map(r=>[r.id,r])),places=Quick.merge(remote.places,local.places);
  for(const r of local.entries){
   const old=entries.get(r.id);
   if(old&&JSON.stringify(old)!==JSON.stringify(r))throw Error('수정된 차계부 내역이 달라요. 보관함에서 비교해 주세요.');
   entries.set(r.id,r);
  }
  if(places.length>30)throw Error('즐겨찾기 합계가 30개를 넘어요. 보관함에서 확인해 주세요.');
  const reading=mergeReading(remote,local);
  if(entries.size===remote.entries.length&&JSON.stringify(places)===JSON.stringify(remote.places)&&reading===remote.reading)return null;
  return normalize({...local,entries:[...entries.values()],places,reading});
 }
 async function localData(auth){
  const local=await snapshot();
  if(local.car!==auth.d.car)throw Error('등록한 차량과 이 기기의 차량이 달라요. 자동 백업을 중단했어요.');
  ensure(auth.id);return local;
 }
 function serial(task){
  const result=chain.then(task);chain=result.catch(()=>{});return result;
 }
 async function backup(id){
  const auth=await connect(id),local=await localData(auth);
  report('백업 확인 중…');
  const version=await read(auth);
  const merged=additions(local,version.remote);
  if(merged)await save(auth,version,merged);
  ensure(id);report('자동 백업 완료 · '+new Date().toLocaleTimeString('ko-KR',{hour:'2-digit',minute:'2-digit'}));
 }
 function changed(){
  const id=session();if(!id)return;
  clearTimeout(timer);
  timer=setTimeout(()=>serial(()=>backup(id)).catch(e=>{
   if(session()===id)report(e.name==='Error'?e.message:'기기에 저장했어요. 보관함 연결을 확인하세요.');
   else card();
  }),450);
 }
 window.addEventListener('online',changed);
 window.addEventListener('pageshow',changed);
 document.addEventListener('visibilitychange',()=>{if(!document.hidden)changed()});
 const reasons={CAMERA:'후방 화면을 닫고 다시 연결해 주세요.',PARK:'차량 화면을 다시 열어 주세요.',NO_VIN:'내비에서 백업에 필요한 값을 받지 못했어요. 이 기기에만 저장합니다.',
  CHANGED:'처음 등록한 차량과 달라 연결하지 않았어요.',
  PHONE:'계기판에서 선택한 휴대폰으로 블루투스 테더링을 연결해 주세요.',CANCEL:'연결을 취소했어요.'};
 const rsa=()=>crypto.subtle.generateKey({name:'RSA-OAEP',modulusLength:2048,publicExponent:new Uint8Array([1,0,1]),hash:'SHA-256'},false,['encrypt','decrypt']);
 async function modulusOf(keys){
  const jwk=await crypto.subtle.exportKey('jwk',keys.publicKey);
  return hex(decode(jwk.n.replaceAll('-','+').replaceAll('_','/')));
 }
 // The dashboard seals the backup root for this car to the one-time RSA key.
 async function unseal(keys,reply){
  if(typeof reply!=='string'||!/^LINK [0-9a-f]{512}$/.test(reply))
   throw Error(reasons[reply]||'차량과 연결하지 못했어요. 계기판 버전과 테더링을 확인해 주세요.');
  const plain=await crypto.subtle.decrypt({name:'RSA-OAEP'},keys.privateKey,unhex(reply.slice(5)));
  const parts=/^([0-9a-f]{64}) ([0-9a-f]{32}) (0|[1-9][0-9]{0,5})$/.exec(new TextDecoder().decode(plain));
  if(!parts)throw Error('기기 확인에 실패했어요. 기기의 기록은 유지됩니다.');
  const key=await crypto.subtle.importKey('raw',unhex(parts[1]),{name:'HMAC',hash:'SHA-256'},false,['sign']);
  new Uint8Array(plain).fill(0);
  return {key,car:'CAR '+parts[2],km:Number(parts[3])};
 }
 // The installed N Drive links over its data channel to the head unit; no extra window.
 async function receiveLink(id){
  const keys=await rsa();ensure(id);
  const reply=await CarLink.request('pair','pair '+await modulusOf(keys));
  ensure(id);if(!panel.open)throw Error(stopped);
  return unseal(keys,reply??'OFFLINE');
 }
 function receive(id){
  if(typeof CarLink!=='undefined'&&CarLink.connected())return receiveLink(id);
  // Must run in the tap handler for iOS. Neither the URL nor the page receives a reusable key.
  const child=window.open(origin+'/#vehicle-link','_blank');
  if(!child)throw Error('차량 연결 창을 열 수 없어요. 브라우저에서 팝업을 허용하고 다시 시도하세요.');
  VehicleUI.offer(child);
  return new Promise((resolve,reject)=>{
   let started=false,keys;
   const deadline=Date.now()+20000;
   const loadBy=Date.now()+12000;
   const watch=setInterval(()=>{
    if(child.closed||Date.now()>deadline)finish('차량 창이 닫혔거나 시간이 지났어요. 테더링과 내비 연결을 확인하세요.');
    else if(!started&&Date.now()>loadBy)finish('내비 응답이 없어요. 휴대폰 테더링과 계기판 버전을 확인한 뒤 같은 브라우저에서 연결하세요.');
   },500);
   function finish(error,answer){
    clearInterval(watch);cancelPair=null;
    window.removeEventListener('message',listen);child.close();
    if(error)reject(Error(error));else resolve(answer);
   }
   cancelPair=()=>finish(stopped);
   async function listen(e){
    const msg=e.data;
    if(e.origin!==origin||e.source!==child)return;
    if(msg?.channel==='nweb-pair-1'&&msg.ready){
     finish('블루투스 자동 연결을 지원하는 계기판 버전이 필요해요. 기기 기록은 유지됩니다.');return;
    }
    if(msg?.channel!=='nweb-pair-2')return;
    try{
     ensure(id);
     if(msg.ready&&!started){
      started=true;
      const pair=await rsa();
      const modulus=await modulusOf(pair);
      ensure(id);if(!panel.open||child.closed)return;
      keys=pair;
      child.postMessage({channel:'nweb-pair-2',modulus},origin);
     }else if(keys&&typeof msg.reply==='string'){
      try{finish(null,await unseal(keys,msg.reply))}catch(e){finish(e.message)}
     }
    }catch{finish('기기 확인에 실패했어요. 기기의 기록은 유지됩니다.')}
   }
   window.addEventListener('message',listen);
  });
 }
 // Only a previously paired vehicle can refresh a consented backup.
 function visit(event){
  if(Trip.pending()){event.preventDefault();Trip.launch(visitMileage);return}
  // Numeric QR addresses can load the public UI, but only the fixed name
  // can participate in a private backup or a reserved destination handoff.
  const peer=VehicleUI.address;
  const mileage=peer===origin&&session();
  if(!mileage)return VehicleUI.open(event);
  const child=window.open(peer+'/#meter-link','_blank');
  if(!child)return;
  event.preventDefault();
  visitMileage(child);
 }
 function visitMileage(child){
  if(child)VehicleUI.offer(child);
  const id=session();if(!id)return;
  const nonce=hex(crypto.getRandomValues(new Uint8Array(16)));
  let d,asked=false;
  const end=()=>window.removeEventListener('message',listen);
  const sign=async label=>hex(await crypto.subtle.sign('HMAC',d.key,utf.encode('nweb/v1/'+label)));
  async function verify(reply){
   const m=/^KM ([1-9][0-9]{0,5}) ([a-f0-9]{64})$/.exec(reply);
   if(!m||await sign('km/'+nonce+'/'+m[1])!==m[2])return;
   const before=await snapshot(false);ensure(id);
   if(before.car!==d.car||Number(m[1])<lastKm(before))return;
   Records.linkVehicle(d.car,Number(m[1]));changed();
  }
  async function challenge(){
   d=await device(id);if(!d)return;
   const proof=await sign('refresh/'+nonce);ensure(id);
   return proof;
  }
  if(!child){
   challenge().then(async proof=>{
    if(proof&&CarLink.connected())await verify(await CarLink.request('mileage','mileage '+nonce+' '+proof));
   }).catch(()=>{});
   return;
  }
  async function listen(e){
   if(e.origin!==origin||e.source!==child||e.data?.channel!=='nweb-km-1')return;
   try{
    ensure(id);
    if(e.data.ready&&!asked){
     asked=true;const proof=await challenge();if(!proof){end();return}
     child.postMessage({channel:'nweb-km-1',nonce,proof},origin);
    }else if(d&&typeof e.data.reply==='string'){
     end();
     await verify(e.data.reply);
    }
   }catch{end()}
  }
  window.addEventListener('message',listen);setTimeout(end,20000);
 }
 $('openVehicle').addEventListener('click',visit);
 async function pair(id){
  ensure(id);start('자동 백업 연결');
  note('내비에 연결된 휴대폰에서 자동 백업을 준비하고 있어요.');
  const {key,car,km}=await receive(id);
  ensure(id);if(!panel.open)return;
  const local=await snapshot(false);
  compatible(local,{car});
  const prev=await device(id);ensure(id);
  if(prev&&prev.car!==car)throw Error('기존에 등록한 차량과 다릅니다.');
  Records.linkVehicle(car,km>=lastKm(local)?km:0);
  const d={key,car,generation:prev?.generation??null};
  await device(id,d);ensure(id);
  report('백업 준비 중…');await home();
  changed();
 }
 function guardedPair(id){
  return pair(id).catch(async e=>{
   if(panel.open&&session()===id)await home(e.name==='Error'?e.message:'백업에 연결할 수 없어요. 기기 저장을 유지합니다.');
  });
 }
 async function overview(id){
  const auth=await connect(id);
  const version=await read(auth),local=await localData(auth);
  display(auth,version,local);
 }
 function display(auth,version,local){
  const {id}=auth,{remote,revision,generation}=version;
  const check=()=>{ensure(id);if(!panel.open)throw Error(stopped)};
  check();start('데이터 백업');
  info('이 기기',summary(local));
  put('h3','','N Drive 백업');
  if(remote)info(new Date(remote.created).toLocaleString('ko-KR'),summary(remote));
  else note('아직 서버에 백업한 기록이 없어요.');
  note('새 기록은 자동으로 추가해요. 수정과 삭제를 서버에도 반영하려면 두 목록을 비교한 후 사본을 교체하세요.');
  if(remote)actions(['cloudCsv','백업 데이터 목록 · CSV 받기',()=>Records.csvView(remote,()=>display(auth,version,local),check)]);
  const back=['cloudBack','뒤로',home];
  actions(back,['cloudSave',remote?'사본 교체':'지금 백업',()=>{
   start('백업 확인');info('이 기기에서 보낼 기록',summary(local));
   note(remote?'서버 사본 전체를 교체해요. 다른 기기에서 추가한 기록은 먼저 복원하세요.':'이 기기의 기록을 암호화해서 저장합니다.','warning');
   actions(back,['confirmSave','확인하고 백업',()=>serial(async()=>{
    check();const now=await localData(auth);
    if(JSON.stringify({...now,created:local.created})!==JSON.stringify(local))throw Error('기록이 바뀌었어요. 다시 열어 주세요.');
    await save(auth,version,now);await home('암호화 백업을 저장했어요.');
   }),'yes']);
  }]);
  if(remote)actions(['cloudRestore','이 기기에 복원',()=>{check();return review(remote,'서버 백업')}],['cloudDelete','서버 사본 삭제',()=>{
   start('백업 삭제');info('삭제할 서버 사본',summary(remote));note('사본을 삭제하고 자동 백업을 중단합니다. 휴대폰과 차량의 기기 기록은 유지돼요.','warning');
   actions(back,['confirmDeleteCloud','삭제하고 동의 철회',()=>serial(async()=>{
    check();await request(auth,{op:'delete',revision,generation});await withdraw(id);await home('서버 사본을 삭제하고 동의를 철회했어요.');
   }),'remove']);
  },'remove']);
 }
 function policy(){
  start('자동 백업 설정');
  info('선택 사항','차계부와 즐겨찾기를 다른 휴대폰에서도 복원할 수 있도록 서버에 암호화해 보관해요. 차마다 따로 보관하며 서버는 내용을 읽을 수 없어요. 켜지 않아도 차계부와 CSV를 사용할 수 있어요.');
  put('h3','','백업할 내용');
  note('기존 내역과 새 차계부·메모, 즐겨찾기 이름·주소·좌표, 누적 거리와 측정 시각, 백업 시각을 저장해요. 사진과 실시간 위치는 제외해요.');
  note('내비는 차대번호로 백업용 식별값을 만들고 원문은 전송하지 않아요. 계기판에서 선택한 휴대폰이 블루투스 테더링으로 연결돼 있으면 이 브라우저에 백업 연결 정보를 저장해요.');
  note('앱 실행, 기록 저장, 인터넷 재연결 시 자동으로 백업해요. 모바일 데이터가 사용될 수 있어요.');
  put('h3','','보관과 삭제');
  note('최신 사본과 버전은 삭제할 때까지, 식별값은 등록 해제까지 보관해요. 접속 로그가 남을 수 있어요.');
  note('동의를 철회하면 이 기기의 백업이 중단돼요. 서버 기록도 지우려면 먼저 보관함에서 ‘서버 사본 삭제’를 선택하세요.');
  const id=session();
  if(id)actions(['cloudBack','돌아가기',home],['withdraw','동의 철회',async()=>{
   await withdraw(id);await home('동의를 철회하고 이 휴대폰 연결을 해제했어요.');
  },'remove']);
  else{
   const label=put('label','recChoice'),agree=node('input','');agree.type='checkbox';agree.id='cloudOptIn';
   label.append(agree,'[선택] 내 데이터의 수집과 자동 백업에 동의합니다.');
   actions(['decline','동의하지 않음',home],['agree','자동 백업 켜기',()=>{
    if(!agree.checked)return;
    const id=hex(crypto.getRandomValues(new Uint8Array(16)));
    localStorage.setItem(consent,id);return guardedPair(id);
   },'yes']);
   $('agree').disabled=true;agree.onchange=()=>{$('agree').disabled=!agree.checked};
  }
 }
 card();
 return {changed,refreshMileage:()=>visitMileage(null)};
})();
