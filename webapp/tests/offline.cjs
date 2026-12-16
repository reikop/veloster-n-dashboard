'use strict';
// Exercise the actual generated worker at a non-root scope. No network or DOM.
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const {webcrypto}=require('node:crypto'),{execFileSync}=require('node:child_process');
const path=require('node:path'),os=require('node:os');
const folder=fs.mkdtempSync(path.join(os.tmpdir(),'vn-web-test-'));
async function phoneLink(){
 const html=fs.readFileSync(path.resolve(__dirname,'../assets/index.html'),'utf8');
 const bridge=html.match(/^if\(!preview&&location\.hash==='#vehicle-link'&&window\.opener\)\{[\s\S]*?^\}/m);
 assert.ok(bridge);
 const origin='https://reikop.io',listeners={},messages=[],requests=[];
 const source={postMessage:(m,site)=>{assert.equal(site,origin);messages.push(m)}};
 const window={opener:source,addEventListener:(event,fn)=>{listeners[event]=fn}};
 const Records={panel:{open:false,showModal(){this.open=true}},start(){},note(){}};
 const dashboardAction=async cmd=>{requests.push(cmd);return 'PHONE'};
 vm.runInNewContext(bridge[0],{preview:false,location:{hash:'#vehicle-link'},window,Records,dashboardAction});
 listeners.load();
 assert.equal(messages[0].ready,true);
 const data={channel:'nweb-pair-2',modulus:'d'.repeat(512)};
 assert.equal(messages[0].channel,data.channel);
 for(const override of [{origin:'https://example.test'},{source:{}},
     {data:{...data,channel:'nweb-pair-1'}},{data:{...data,modulus:'bad'}}]){
  await listeners.message({source,origin,data,...override});
 }
 assert.equal(requests.length,0);
 await Promise.all([listeners.message({source,origin,data}),listeners.message({source,origin,data})]);
 assert.deepEqual(requests,['pair '+data.modulus]);
 assert.equal(messages.length,2);
 assert.equal(messages[1].reply,'PHONE');
 assert.equal(window.opener,null);
 console.log('OK: Bluetooth backup bridge, opener, origin, invalid key and duplicate requests');
}
async function check(){
 await phoneLink();
 execFileSync(process.env.PYTHON||'python3',[path.resolve(__dirname,'../pwa.py'),'--out',folder]);
 const file=name=>fs.readFileSync(path.join(folder,'n-web',name));
 const manifest=JSON.parse(file('n-web.webmanifest'));
 assert.equal(manifest.name,'N Drive');
 assert.equal(manifest.short_name,'N Drive');
 assert.equal(manifest.display,'standalone');
 assert(!('id' in manifest));
 const scope='https://example.test/apps/n-web/';
 assert.equal(new URL(manifest.start_url,scope).href,scope);
 assert.equal(new URL(manifest.scope,scope).href,scope);
 const page=file('index.html').toString();
 assert.match(manifest.n_drive_revision,/^[0-9a-f]{16}$/);
 assert.ok(page.includes("register('./sw.js?v="+manifest.n_drive_revision+"'"));
 assert.ok(page.includes('sweepCoolant')&&page.includes('rpmSweep'));
 assert.ok(page.includes('class="ignitionTitle"')&&!page.includes('ignitionSignature'));
 const wordmark=fs.readFileSync(path.resolve(__dirname,'../assets/n-drive.svg'),'utf8').trim();
 assert.ok(page.includes(wordmark)&&wordmark.includes('aria-label="N Drive"'));
 assert.doesNotMatch(wordmark,/<(?:image|text|use|filter|mask)\b|data:/i);
 // The symbol and all five letters share a single slant.
 assert.deepEqual(wordmark.match(/skewX\([^)]+\)/g),['skewX(-25)']);
 assert.doesNotMatch(page,/N WEB|N Web/);
 assert.ok(page.includes('<title>N Drive</title>'));
 assert.ok(page.includes('name="apple-mobile-web-app-title" content="N Drive"'));
 assert.ok(page.includes("frame-src http://veloster.local:8787/app-link;"));
 assert.ok(page.includes('data-installable>')&&page.includes('navigator.serviceWorker.register'));
 assert.doesNotMatch(page,/__PAN_SESSION__|X-N-Code|new WebSocket|preview=true/);
 assert.doesNotMatch(page,/vaultKey|keyFile|NWEB1-|__VERIFIER__|nweb_vehicle_private/);
 assert.match(page,/vn\.vehicleBackup\.auto\.v2/);
 assert.match(page,/nweb-pair-2/);
 assert.doesNotMatch(page,/photon\.komoot|dapi\.kakao\.com|KakaoAK|kakao\.key/);
 assert.match(page,/카카오맵 오픈 API/);
 const bookmark=vm.runInNewContext('('+page.match(/^function bookmark\(place\)\{[^}]*\}[^}]*\}/m)[0]+')');
 const result={type:'route',name:'검색 결과',addr:'도로명주소',lat:37.2,lon:127.1,kakaoQuery:'사용자 입력'};
 assert.deepEqual({...bookmark(result)},{type:'search',name:'사용자 입력',addr:''});
 const old={type:'route',name:'기존 장소',addr:'',lat:37.2,lon:127.1};
 assert.deepEqual(bookmark(old),old);
 assert.doesNotMatch(page,/내 휴대폰 승인|내 휴대폰 확인 번호|승인 시간|한 번 승인/);
 assert.match(page,/내 데이터 목록 · CSV 받기/);
 assert.doesNotMatch(page,/내 차 첫 등록|finishRegistration|regSteps/);
 assert.doesNotMatch(page,/identifyVehicle|readProfile|keepProfile|내 차 정보 갱신|차량 미지정|내 차 확인|차량 확인과 기록|차량 표시명/);
 assert.match(page,/차계부 시작하기/);
 assert.match(page,/현재 누적 주행거리/);
 assert.match(page,/startLedger/);
 const events={},storage=new Map([['other-app',new Map()]]),self={
  addEventListener:(event,listener)=>events[event]=listener,
  registration:{scope},clients:{claim:async()=>{}}
 };
 let damaged='paddle-4.bin',offline=false;
 const downloadsByName={};
 const env={self,URL,crypto:webcrypto,Uint8Array,
  fetch:async url=>{
   assert(!offline&&url.startsWith(scope));
   const name=new URL(url).pathname.split('/').pop();
   if(/\.(bin|txt)$/.test(name))assert.match(url,/\?v=[a-f0-9]{16}$/);
   downloadsByName[name]=(downloadsByName[name]||0)+1;
   return new Response(damaged===name?'damaged':file(name));
  },
  caches:{
   keys:async()=>[...storage.keys()],
   delete:async name=>storage.delete(name),
   open:async name=>{
    if(!storage.has(name))storage.set(name,new Map());
    const map=storage.get(name);
    return {put:(url,res)=>map.set(url,res),match:url=>map.get(url)?.clone()};
   }
  }
 };
 vm.runInNewContext(file('sw.js').toString(),env);
 const activate=name=>new Promise(resolve=>events[name]({waitUntil:resolve}));
 await assert.rejects(activate('install'),/Incomplete version: paddle-4/);
 damaged=false;
 await activate('install');await activate('activate');
 assert.equal(downloadsByName['paddle-1.bin'],1);
 assert.equal(downloadsByName['paddle-4.bin'],2);
 assert.ok(storage.has('other-app'));
 offline=true;
 function load(url,options={}){
  let result;
  events.fetch({request:new Request(new URL(url,scope),options),respondWith:task=>result=task});
  return result;
 }
 assert.equal(await (await load('./')).text(),page);
 const korean=require('../ocr/pack.json');
 const chunks=[];
 for(let i=1;i<=5;i++)chunks.push(Buffer.from(await (await load('paddle-'+i+'.bin')).arrayBuffer()));
 const complete=Buffer.concat(chunks);
 assert.equal(complete.length,korean.size);
 assert.equal(require('node:crypto').createHash('sha256').update(complete).digest('hex'),korean.hash);
 assert.match(page,/PaddleOCR · 한국어 인식/);
 assert(!page.includes('__PRECISION_FILES__')&&!page.includes('__OFFLINE_MB__'));
 for(const name of ['car-view.bin','car-art.bin']){
  const bytes=file(name);
  assert.deepEqual(Buffer.from(await (await load(name)).arrayBuffer()),bytes);
  assert(page.includes(require('node:crypto').createHash('sha256').update(bytes).digest('hex')));
 }
 assert.match(file('car-view.bin').toString(),/__PAN_SESSION__/);
 assert.doesNotMatch(file('car-view.bin').toString(),/location\.assign\('https:\/\/reikop\.io/);
 assert.doesNotMatch(page,/n-drive\.cer|tlsSetup|https:\/\/veloster\.local|:8788/);
 assert.match(page,/N Drive 설치하기/);
 for(const label of ['주소 막대를 길게 눌러','페이지 메뉴','홈 화면에 추가','동작 편집','웹 앱으로 열기'])
  assert.ok(page.includes(label));
 for(const icon of manifest.icons)assert.equal((await load(icon.src)).status,200);
 for(const url of ['/','./?code=secret','sample','live','http://veloster.local:8787/','./search.php','https://dapi.kakao.com/']){
  assert.equal(load(url),undefined);
 }
 assert.equal(load('./',{method:'POST'}),undefined);
 assert.equal(load('./',{headers:{'X-N-Code':'secret'}}),undefined);
 // On a UI-only update the worker must avoid refetching artwork and OCR.
 const fresh=Buffer.from('changed layout'),downloads=[];
 const hash=b=>require('node:crypto').createHash('sha256').update(b).digest('hex');
 const upgraded=file('sw.js').toString().replace(hash(file('car-view.bin')),hash(fresh))
  .replace(/version=prefix\+'[a-f0-9]+'/,"version=prefix+'next'");
 const refresh=async url=>{
  downloads.push(url);
  return new Response(fresh);
 };
 vm.runInNewContext(upgraded,{...env,fetch:refresh});
 await activate('install');await activate('activate');
 assert.deepEqual(downloads,[scope+'car-view.bin?v='+hash(fresh).slice(0,16)]);
 assert.deepEqual(Buffer.from(await (await load('car-view.bin')).arrayBuffer()),fresh);
 assert.deepEqual(Buffer.from(await (await load('car-art.bin')).arrayBuffer()),file('car-art.bin'));
 console.log('OK: installation scope, corrupt download rejection, offline startup and cache isolation');
}
check().finally(()=>fs.rmSync(folder,{recursive:true})).catch(e=>{console.error(e);process.exitCode=1});
