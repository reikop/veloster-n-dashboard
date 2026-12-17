'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const read=f=>fs.readFileSync(require.resolve('../assets/'+f),'utf8');
const html=read('index.html');
const ctx={AbortController,clearTimeout,setTimeout,window:{isSecureContext:true},navigator:{}};
const order=vm.runInNewContext(html.slice(html.indexOf('const inKorea='),html.indexOf('function valid('))+
 read('place-order.js')+'\nPlaceOrder',ctx);
const a={name:'서울역 근처 지점',addr:'서울로 5',lat:37.555,lon:126.971},
 b={name:'서울역',addr:'서울로 6',lat:37.565,lon:126.971},
 c={name:'서울',addr:'서울로 7',lat:37.558,lon:126.971};
assert.deepEqual(order.rank([a,c,b],'서울 역'),[b,a,c]);
assert.deepEqual(order.rank([b,a,c],'서울로7'),[c,b,a]);
assert.deepEqual(order.rank([c,a,b],'서울시'),[c,a,b]);
const pos={lat:37.55489,lon:126.97098};
assert.deepEqual(order.rank([c,b,a],'서울역',pos),[a,c,b]);
assert.deepEqual({...order.originOf(a)},{lat:37.555,lon:126.971});
assert.equal(order.label(a.distanceM),'10 m');
assert.equal(order.label(b.distanceM),'1.1 km');
assert.equal(order.label(999),'1.0 km');
assert(order.validCentre(order.originOf(b)));
assert(!order.validCentre(pos));
assert(!order.validCentre({lat:38,lon:1}));
assert(!order.validCentre({lat:37,lon:127,more:1}));
assert.doesNotMatch(JSON.stringify(a),/37\.55489|126\.97098/);
(async()=>{
 const ctl=new AbortController();
 let resolve;
 ctx.navigator.geolocation={getCurrentPosition:fn=>{resolve=fn}};
 const pending=order.locate(ctl.signal);
 ctl.abort();
 resolve({coords:{latitude:37,longitude:127}});
 await assert.rejects(pending,/location/);
 const outside=order.locate(new AbortController().signal);
 resolve({coords:{latitude:0,longitude:0}});
 await assert.rejects(outside,/location/);
 console.log('OK: exact place/address priority, stable relevance order, near ranking and location cancellation');
})().catch(e=>{console.error(e);process.exitCode=1});
