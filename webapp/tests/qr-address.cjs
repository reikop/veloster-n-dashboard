'use strict';
// The navi's QR (#n + IPv4, then the where.php key: LocalQr.app) is kept where CarLink looks, the address bar is
// cleared, and Samsung Internet hands the page to Chrome once with the same value in ?n=.
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const read=s=>fs.readFileSync(require.resolve('../assets/'+s),'utf8');
const html=read('index.html'),script=html.slice(html.indexOf('<script>')+8,html.indexOf('</script>'));
const keys=read('standalone.js'),ipKey=/key:'([^']+)'/.exec(keys)[1],whereKey=/where:'([^']+)'/.exec(keys)[1];
const KEY='0123456789abcdef0123456789abcdef',KEYED='wKgsAgASNFZ4mrze8BI0VniavN7w';   // 192.168.44.2 + KEY (NameCheck)
const CHROME='Mozilla/5.0 (Linux; Android 14) Chrome/131 Mobile',SAMSUNG='Mozilla/5.0 (Linux; Android 14) SamsungBrowser/27.0 Chrome/125 Mobile';
function visit({hash='',search='',agent=CHROME,session={},origin='https://reikop.io',standalone=false}={}){
 const store={},url={origin,pathname:'/n-web/',search,hash};
 const env={navigator:{userAgent:agent},atob,matchMedia:q=>({matches:standalone&&q.includes('standalone')}),
  document:{documentElement:{classList:{add(){}}}},location:Object.assign(url,{replace:u=>{url.went=u}}),
  localStorage:{setItem:(k,v)=>store[k]=v},sessionStorage:{getItem:k=>session[k]??null,setItem:(k,v)=>session[k]=v},
  history:{replaceState:(s,t,u)=>{url.hash='';url.search='';url.replaced=u}}};
 vm.runInNewContext(script,env);
 return {ip:store[ipKey],key:store[whereKey],url,session};
}
// the QR's value: the address alone (v1.19.8) or with the key (v1.19.9)
assert.equal(visit({hash:'#nwKgsAg'}).ip,'192.168.44.2');
assert.equal(visit({hash:'#nwKgsAg'}).key,undefined);
let r=visit({hash:'#n'+KEYED});
assert.equal(r.ip,'192.168.44.2');assert.equal(r.key,KEY);assert.equal(r.url.replaced,'/n-web/');
assert.equal(visit({hash:'#nCv83_g'}).ip,'10.255.55.254');
assert.equal(visit({hash:'#nrBQKAg'}).ip,'172.20.10.2');
for(const bad of ['#nCAgICA','#nrCAKAg','#nwKgsA','#nwKgsAgA','#n'+KEYED+'x','#drive']){
 r=visit({hash:bad});assert.equal(r.ip,undefined,bad);assert.equal(r.key,undefined,bad);
}
// Chrome after the hand-over: the same value from ?n=, then a clean address
r=visit({search:'?n='+KEYED+'&stay=1'});
assert.equal(r.key,KEY);assert.equal(r.url.replaced,'/n-web/');assert.equal(r.url.went,undefined);
// Samsung Internet: once per tab to Chrome (with a way back when Chrome is missing); not twice, not the installed app
r=visit({hash:'#n'+KEYED,agent:SAMSUNG});
assert.match(r.url.went,/^intent:\/\/reikop\.io\/n-web\/\?n=wKgsAgASNFZ4mrze8BI0VniavN7w#Intent;scheme=https;package=com\.android\.chrome;S\.browser_fallback_url=/);
assert.ok(decodeURIComponent(r.url.went.split('S.browser_fallback_url=')[1]).startsWith('https://reikop.io/n-web/?n='+KEYED+'&stay=1'));
assert.equal(r.key,KEY,'Samsung keeps it too');
assert.equal(visit({agent:SAMSUNG,session:r.session}).url.went,undefined,'once per tab');
assert.match(visit({agent:SAMSUNG}).url.went,/^intent:\/\/reikop\.io\/n-web\/#Intent;/,'a plain visit goes over too');
assert.equal(visit({agent:SAMSUNG,search:'?stay=1'}).url.went,undefined,'the fallback stays');
assert.equal(visit({agent:SAMSUNG,standalone:true}).url.went,undefined,'an installed app stays');
assert.equal(visit({agent:SAMSUNG,origin:'http://veloster.local:8787'}).url.went,undefined,'the car page stays');
console.log('OK: navi QR address and key kept, address bar cleared, Samsung Internet handed to Chrome once');
