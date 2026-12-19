'use strict';
// The navi's QR fragment (#n + IPv4, see LocalQr.app) is kept where CarLink looks first and leaves the address bar.
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const read=s=>fs.readFileSync(require.resolve('../assets/'+s),'utf8');
const html=read('index.html'),script=html.slice(html.indexOf('<script>')+8,html.indexOf('</script>'));
const key=/key:'([^']+)'/.exec(read('standalone.js'))[1];
function visit(hash){
 const store={},url={pathname:'/n-web/',search:'',hash};
 vm.runInNewContext(script,{navigator:{},matchMedia:()=>({matches:false}),document:{documentElement:{classList:{add(){}}}},atob,
  location:url,localStorage:{setItem:(k,v)=>store[k]=v},history:{replaceState:(s,t,u)=>{url.hash='';url.replaced=u}}});
 return {ip:store[key],url};
}
assert.equal(visit('#nwKgsAg').ip,'192.168.44.2');
assert.equal(visit('#nCv83_g').ip,'10.255.55.254');
assert.equal(visit('#nrBQKAg').ip,'172.20.10.2');
assert.equal(visit('#nwKgsAg').url.replaced,'/n-web/');
for(const bad of ['#nCAgICA','#nZEBAQE','#nrCAKAg','#nwKgsA','#nwKgsAgA','#drive','']){
 const r=visit(bad);assert.equal(r.ip,undefined,bad);
 assert.equal(r.url.replaced,/^#n[A-Za-z0-9_-]{6}$/.test(bad)?'/n-web/':undefined,bad);
}
console.log('OK: navi QR address - private IPv4 kept under the CarLink key, others refused, fragment cleared');
