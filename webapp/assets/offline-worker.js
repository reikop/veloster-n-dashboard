'use strict';
// This script is only shipped by the static HTTPS build. Never cache a
// session page, a request to the head unit, a geocoder response or a photo.
const files=__PRECACHE__,base=self.registration.scope;
const prefix='n-web:'+base+':',version=prefix+'__VERSION__';
const urls=new Map(Object.keys(files).map(name=>[new URL(name,base).href,name]));
const modelPrefix='n-drive-model:'+base+':',model=modelPrefix+'__MODEL_HASH__';
const storageFor=name=>name.startsWith('paddle-')?model:version;
async function progress(done,name){
 if(!self.clients.matchAll)return;
 const windows=await self.clients.matchAll({type:'window',includeUncontrolled:true});
 for(const client of windows)if(client.url.startsWith(base))
  client.postMessage({type:'n-drive-install',done,total:urls.size,ocr:name.startsWith('paddle-')});
}
self.addEventListener('install',event=>{
 event.waitUntil((async()=>{
  const previous=(await caches.keys()).filter(key=>key.startsWith(prefix)&&key!==version);
  const digest=async response=>{
   const hash=await crypto.subtle.digest('SHA-256',await response.clone().arrayBuffer());
   return Array.from(new Uint8Array(hash),b=>b.toString(16).padStart(2,'0')).join('');
  };
  // The previous worker remains active unless every file matches this build.
  let done=0;
  for(const [url,name] of urls){
   const cache=await caches.open(storageFor(name));
   // Resume interrupted installs. The model cache also survives UI revisions.
   const partial=await cache.match(url);
   if(partial?.ok&&await digest(partial)===files[name]){
    await progress(++done,name);continue;
   }
   let response;
   for(const key of storageFor(name)===model?[]:previous){
    const saved=await (await caches.open(key)).match(url);
    if(saved?.ok&&await digest(saved)===files[name]){response=saved;break}
   }
   if(!response){
    // Use content hashes on the network so a CDN cannot keep returning an
    // earlier binary to a new installer. Keep the local cache keys stable.
    const source=/\.(bin|txt)$/.test(name)?url+'?v='+files[name].slice(0,16):url;
    response=await fetch(source,{cache:'reload',redirect:'error',credentials:'omit'});
    if(!response.ok)throw Error('Missing '+name);
    if(await digest(response)!==files[name])throw Error('Incomplete version: '+name);
   }
   await cache.put(url,response);
   await progress(++done,name);
  }
 })());
});
// An explicit refresh may activate a fully verified version without waiting
// for other tabs to close. Never force navigation or touch user records.
self.addEventListener('message',event=>{
 if(event.data==='n-drive-activate')event.waitUntil(self.skipWaiting());
});
self.addEventListener('activate',event=>{
 event.waitUntil((async()=>{
  for(const key of await caches.keys()){
   if((key.startsWith(prefix)&&key!==version)||(key.startsWith(modelPrefix)&&key!==model))await caches.delete(key);
  }
  await self.clients.claim();
 })());
});
self.addEventListener('fetch',event=>{
 const request=event.request;
 if(request.method!=='GET'||request.headers.has('X-N-Code'))return;
 const url=request.url===base?new URL('index.html',base).href:request.url;
 if(!urls.has(url))return;
 event.respondWith(caches.open(storageFor(urls.get(url))).then(cache=>cache.match(url)).then(hit=>hit||fetch(request)));
});
