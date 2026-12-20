// Exercise the actual road picker with no vehicle, GPS or remote service.
const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
const file=name=>fs.readFileSync(require.resolve('../assets/'+name+'.js'),'utf8');
const fit=file('circuit').split(' function fit(')[1].split(' const pathOf')[0];
const source=file('drives');
const noop=()=>{},elements={},events={};
function node(tag,style,textContent){
 return {tag,style:{},textContent,dataset:{},children:[],hidden:false,clientWidth:360,clientHeight:240,
  append(...items){this.children.push(...items)},replaceChildren(){this.children=[]},
  setAttribute(k,v){this[k]=v},querySelector(key){return this[key]??=node(key)}};
}
const $=id=>elements[id]??=node(id);
let sample,fail,active=0,selection,expire;
const roads=[{name:'말티재',area:'충북 보은',road:'속리산로',start:'장재리',end:'말티재전망대',metres:2200,
 lat:3649507,lon:12777445,gates:[1,2],offsets:[0,0,600,0,800,0,800,800]}];
let arcs=0;
const labels=[];
$('roadAhead').getContext=()=>new Proxy({}, {get:(_,key)=>(...args)=>{
 if(key==='clearRect'){arcs=0;labels.length=0}
 if(key==='arc')arcs++;
 if(key==='fillText')labels.push(args[0]);
 for(const a of args)if(typeof a==='number')assert(Number.isFinite(a));
}});
const env={$,node,matchMedia:()=>({matches:true}),__DRIVES__:roads,show:noop,select:p=>selection=p,
 Circuit:{fit:vm.runInNewContext('(function fit('+fit+')'),watch:noop},
 ResizeObserver:class{observe(){}},MutationObserver:class{observe(){}},
 window:{isSecureContext:true,addEventListener:(k,f)=>events[k]=f},document:{createElementNS:(_,t)=>node(t),addEventListener:noop},
 navigator:{geolocation:{watchPosition(ok,err){sample=ok;fail=err;return ++active},clearWatch(){active--}}},
 clearTimeout:noop,setTimeout:f=>expire=f};
vm.runInNewContext(source,env);
$('toDrives').onclick();
assert.equal(active,0);
assert.equal($('timing').hidden,true);
const marker=()=>$('driveLine').children.at(-1);
assert(!$('driveLine').children[0].d.endsWith('Z'));
$('drivePlot').onclick();
assert.equal($('drivePlot')['aria-pressed'],'true');
assert.equal(active,0);
assert.match($('roadRange').textContent,/미리보기/);
assert.equal(arcs,0);
$('driveLocate').onclick();
const send=(latitude,longitude,accuracy=5)=>sample({coords:{latitude,longitude,accuracy},timestamp:Date.now()});
send(36.49907,127.77445);
assert.equal(marker().display,'inline');
assert.equal(arcs,2);
assert.equal($('roadRange').textContent,'200 m');
assert(Number.isFinite(marker().cx)&&Number.isFinite(marker().cy));
assert.equal($('roadSector').textContent,'S1 / 3');
assert.match($('sectorLeft').textContent,/^30[0-9] m$/);
const course=parseFloat($('courseLeft').textContent);
assert(course>1.5&&course<1.7);
$('roadDirection').onclick();
assert.equal($('roadDirection').textContent,'B → A');
assert.equal($('sectorLeft').textContent,$('courseLeft').textContent);
send(36.50107,127.77445);
assert.equal($('roadSector').textContent,'S1 / 3');
$('roadDirection').onclick();
assert.equal($('roadSector').textContent,'S2 / 3');
send(36.50307,127.78245);
assert.equal($('roadSector').textContent,'S3 / 3');
assert.equal($('courseLeft').textContent,'0 m');
assert.equal($('roadRange').textContent,'0 m');
assert(labels.includes('B'));
$('roadDirection').onclick();
assert.equal($('roadRange').textContent,'200 m');
$('roadDirection').onclick();
expire();assert.equal(marker().display,'none');
assert.match($('roadRange').textContent,/미리보기/);
assert.equal(arcs,0);
$('drivePlot').onclick();
assert.equal($('roadAhead').hidden,true);
assert.equal($('drivePlot')['aria-pressed'],'false');
assert.equal($('roadSector').textContent,'— / 3');
assert.equal($('courseLeft').textContent,'—');
send(36.49907,127.77845);assert.equal(marker().display,'none');
send(36.49907,127.77445,90);assert.equal(marker().display,'none');
$('driveB').onclick();
assert.equal(active,0);assert.equal(selection.name,'말티재전망대');
assert.equal(selection.lat,36.50307);assert.equal(selection.lon,127.78245);
send(36.49907,127.77445);assert.equal(marker().display,'none');
$('driveA').onclick();assert.equal(selection.lat,36.49507);
$('driveLocate').onclick();fail({code:1});assert.equal(active,0);
$('driveLocate').onclick();events.pagehide();assert.equal(active,0);
$('toTrack').onclick();assert.equal($('timing').hidden,false);
console.log('OK: open roads, endpoint selection, GPS consent, expiry and cleanup');
