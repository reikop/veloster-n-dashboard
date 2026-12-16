// Run the shipped circuit tab, including the forward view, without a PAN device.
const assert=require('node:assert/strict')
const fs=require('node:fs')
const path=require('node:path')
const vm=require('node:vm')
const source=['approach','circuit'].map(name=>fs.readFileSync(path.join(__dirname,'../assets/'+name+'.js'),'utf8')).join('\n')
const noop=()=>{}
function node(tag,style,textContent){
 return {children:[],textContent,dataset:{},style:{setProperty:noop},clientWidth:0,clientHeight:0,
  replaceChildren(){this.children=[]},append(...nodes){this.children.push(...nodes)},setAttribute(k,v){this[k]=v}}
}
function open(){
 const elements={},requests=[],drawn=[]
 let resolve,next,delay,points,road
 const $=id=>elements[id]??=node()
 $('race').hidden=true
 $('cornerSheet').hidden=true
 $('gList').clientHeight=72
 $('cornerSheet').clientHeight=200
 const canvas=new Proxy({
  clearRect(){drawn.length=0;road=null},
  beginPath(){points=[]},
  lineTo(x,y){assert(Number.isFinite(x)&&Number.isFinite(y));points.push([x,y]);drawn.push('lineTo')},
  fill(){road??=points},
  createLinearGradient:()=>({addColorStop:noop}),
  fillText(label){drawn.push(label)}
 },{get:(obj,key)=>obj[key]??((...args)=>{assert(args.every(Number.isFinite));drawn.push(key)})})
 Object.assign($('ahead'),{hidden:true,clientWidth:360,clientHeight:240,getContext:()=>canvas})
 const context={$,node,portable:false,preview:false,matchMedia:()=>({matches:true}),AbortController,performance,
  __TRACKS__:[{name:'Course',id:'test',bends:[[8000,19000],[31000,36000],[59000,61000],[85000,92000]],meters:1000,gates:[33333,66667],xy:[[0,0],[0,250],[250,250],[250,0]]}],
  localStorage:{getItem:noop,setItem:noop},window:{addEventListener:noop},
  document:{createElementNS:node,addEventListener:noop},ResizeObserver:class{observe(){}},
  cancelAnimationFrame:noop,setTimeout:(fn,ms)=>{delay=ms;next=fn},setInterval:noop,clearInterval:noop,clearTimeout:noop,
  readCircuit(controller){requests.push(controller.signal);return new Promise(done=>resolve=done)}
 }
 const circuit=vm.runInNewContext(source+'\nCircuit',context)
 const tab=on=>{$('race').hidden=!on;circuit.watch()}
 return {$,circuit,tab,drawn,requests,outline:()=>road,delay:()=>delay,reply:async data=>{resolve(JSON.stringify(data));await new Promise(setImmediate)},poll:()=>next()}
}
async function check(){
 const {$,tab,circuit,drawn,requests,reply,poll,outline,delay}=open()
 assert(!circuit.visible())
 assert.equal(requests.length,0)
 tab(true)
 assert(circuit.visible())
 circuit.watch()
 assert.equal(requests.length,1)
 $('selectTrack').onclick()
 assert($('trackPlot').disabled)
 tab(false)
 assert(!$('trackPlot').disabled)
 assert(requests[0].aborted)
 assert($('trackChoices').hidden)
 assert.equal($('selectTrack')['aria-expanded'],'false')
 const recent=Array.from({length:5},(_,i)=>[7-i,90000+i,30000,30000,30000+i])
 const lap={state:'timing',index:0,age:100,position:37500,lap:8,ms:45000,crossings:[30000,-1],
  recent,bestRow:[2,89000,30000,29000,30000],sectorBest:[30000,29000,30000]}
 const row=i=>$('lapTable').children[i].children.map(c=>c.textContent)
 const cornerG=[[105,82,-1,-1],[95,94,85,97],[95,92,92,93]]
 tab(true)
 await reply({...lap,cornerG})
 assert(!$('cornerStrip').hidden)
 assert.equal($('cornerNumber').textContent,'C02')
 assert.equal($('cornerPeak').textContent,'0.82')
 assert.equal($('cornerRef').textContent,'0.94')
 assert.equal($('cornerDiff').textContent,'↓ −0.12')
 $('cornerStrip').onclick()
 assert(!$('cornerSheet').hidden)
 assert($('trackPlot').disabled)
 const gRow=i=>$('gList').children[i].children.map(n=>n.textContent)
 assert.deepEqual(gRow(0),['C01','1.05','0.95','↑ +0.10'])
 $('nextG').onclick()
 assert.deepEqual(gRow(0),['C04','—','0.97','—'])
 $('prevG').onclick()
 $('olderG').onclick()
 assert.deepEqual(gRow(0),['C01','0.95','0.95','= 0.00'])
 $('closeG').onclick()
 assert(!$('trackPlot').disabled)
 poll();await reply({...lap,cornerG,position:31800})
 assert.equal($('cornerDiff').textContent,'측정 중')
 poll();await reply({...lap,cornerG,reverse:true,position:29000})
 assert.equal($('cornerNumber').textContent,'C02')
 poll();await reply({...lap,lap:1,cornerG:[cornerG[0],[-1,-1,-1,-1],[-1,-1,-1,-1]]})
 assert.equal($('cornerDiff').textContent,'첫 기록')
 $('cornerStrip').onclick()
 poll();await reply({state:'lost'})
 assert($('cornerStrip').hidden&&$('cornerSheet').hidden)
 tab(false)
 for(const [reverse,expected] of [[false,'37.5%'],[true,'62.5%']]){
  tab(true)
  await reply({...lap,reverse})
  assert($('cornerStrip').hidden)
  assert.equal($('lapPosition').textContent,'현위치 '+expected)
  assert(!$('lapPosition').hidden)
  assert.equal(row(0)[4],'S2')
  assert.deepEqual(row(1),['BEST 2','30.000','29.000','30.000','1:29.000'])
  assert.deepEqual([2,3,4,5,6].map(i=>row(i)[0]),['L7','L6','L5','L4','L3'])
  assert.equal(row(7)[2],'29.000')
  $('trackPlot').onclick()
  assert(!$('ahead').hidden)
  assert(drawn.includes('lineTo')&&drawn.includes('scale'))
  // S1 is physically on opposite sides of the course for the two directions.
  poll()
  await reply({...lap,reverse,position:reverse?76000:24000})
  assert(drawn.includes('S1'))
  assert.equal(delay(),350)
  // The two sides of each road section must stay in order around a sharp
  // corner and the start/finish seam, even with the viewport held fixed.
  const area=([x,y],[u,v],[a,b])=>(u-x)*(b-y)-(v-y)*(a-x)
  for(const position of [0,2000,12000,19900,24000,24900,25000,76000,98000,100000]){
   poll();await reply({...lap,position,reverse})
   const line=outline(),n=line.length
   assert(n>4&&n%2===0)
   for(let j=0;j<n/2-1;j++){
    const a=line[j],b=line[j+1],c=line[n-2-j],d=line[n-1-j]
    assert(area(a,b,d)>0&&area(b,c,d)>0,'folded edge at '+position)
   }
  }
  $('trackPlot').onclick()
  assert($('ahead').hidden)
  $('trackPlot').onclick()
  poll()
  await reply({state:'lost'})
  assert.equal(delay(),800)
  assert(!drawn.includes('scale'))
  assert($('viewHint').textContent.includes('출발선 미리보기'))
  assert($('lapPosition').hidden)
  assert.equal($('lapPosition').textContent,'')
  assert.equal(row(1)[0],'BEST 2')
  tab(false)
  assert(requests.at(-1).aborted)
  assert($('ahead').hidden)
  assert.equal(row(1)[4],'—')
 }
}
check().then(()=>console.log('OK: independent circuit tab, forward view, both directions, GPS loss, recent five, best lap, sectors and corner G comparisons'))
