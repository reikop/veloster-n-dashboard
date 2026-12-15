'use strict';
// This script is only shipped by the static HTTPS build. Never cache a
// session page, a request to the head unit, a geocoder response or a photo.
const files=__PRECACHE__,base=self.registration.scope;
const prefix='n-web:'+base+':',version=prefix+'__VERSION__';
const urls=new Map(Object.keys(files).map(name=>[new URL(name,base).href,name]));
self.addEventListener('install',event=>{
 event.waitUntil((async()=>{
  const cache=await caches.open(version);
  const previous=(await caches.keys()).filter(key=>key.startsWith(prefix)&&key!==version);
  const digest=async response=>{
   const hash=await crypto.subtle.digest('SHA-256',await response.clone().arrayBuffer());
   return Array.from(new Uint8Array(hash),b=>b.toString(16).padStart(2,'0')).join('');
  };
  // The previous worker remains active unless every file matches this build.
  for(const [url,name] of urls){
   let response;
   for(const key of previous){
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
  }
 })());
});
self.addEventListener('activate',event=>{
 event.waitUntil((async()=>{
  for(const key of await caches.keys()){
   if(key.startsWith(prefix)&&key!==version)await caches.delete(key);
  }
  await self.clients.claim();
 })());
});
self.addEventListener('fetch',event=>{
 const request=event.request;
 if(request.method!=='GET'||request.headers.has('X-N-Code'))return;
 const url=request.url===base?new URL('index.html',base).href:request.url;
 if(!urls.has(url))return;
 event.respondWith(caches.open(version).then(cache=>cache.match(url)).then(hit=>hit||fetch(request)));
});
