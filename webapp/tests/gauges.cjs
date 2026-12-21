// Run the shipped renderers with a recording canvas, no browser or vehicle required.
const assert=require('node:assert/strict')
const fs=require('node:fs')
const vm=require('node:vm')
const path=require('node:path')
const source=fs.readFileSync(path.join(__dirname,'../assets/instruments.js'),'utf8')
const readings=[87,4620,3,.82,99,91,64,12.5,-34.7,.23,-.09,22,38,14.2,81,88,162,261,32,33,34,35,0,1,0,87,86,86,87,2,0,6000]
const noop=()=>{}
const storage=new Map()
function open(){
 const ink={},text=[],elements={},sockets=[],turns=[],lamps=[],frames=[]
 let track=false,now=1000
 const showTrack=on=>{track=on;instruments.activate(true)}
 const liveSocket=()=>{
  const socket={close(){this.closed=true}}
  sockets.push(socket)
  return socket
 }
 const canvas=new Proxy({
  clearRect(){text.length=turns.length=lamps.length=0},
  rotate(angle){turns.push(angle)},
  fill(){if(this.fillStyle==='#ff2a0c')lamps.push('warning')},
  stroke(){if(this.strokeStyle==='#205bff')lamps.push('peak')},
  fillText(value){ink[String(value).trim()]=this.fillStyle;text.push(String(value).trim())},
  createRadialGradient(){return {addColorStop:noop}},
  createLinearGradient(){return {addColorStop:noop}}
 },{get:(obj,key)=>obj[key]??noop})
 const node=(tag,style,label)=>({
  children:[],style:{setProperty:noop},classList:{toggle:noop},textContent:label,
  scrollIntoView:noop,showModal(){this.open=true},close(){this.open=false},
  get firstElementChild(){return this.children[0]},setAttribute(k,v){this[k]=v},click(){this.onclick()},
  append(...a){this.children.push(...a)},prepend(...a){this.children.unshift(...a)},
  replaceChildren(...a){this.children=a}
 })
 const $=id=>elements[id]??=node()
 Object.assign($('meters'),{clientWidth:344,clientHeight:540,getContext:()=>canvas,getBoundingClientRect:()=>({left:0,top:0,width:344,height:540})})
 for(const key of ['windowSize','gaugeCount','meterTabs','dialLighting','sweepModes'])$(key).append(node(),node())
 const advance=ms=>{
  now+=ms
  for(const fn of frames.splice(0))fn(now)
 }
 const context={requestAnimationFrame:fn=>frames.push(fn),portable:false,$,node,icon:noop,liveSocket,performance:{now:()=>now},setTimeout:noop,clearTimeout:noop,
  Circuit:{visible:()=>track,watch:noop},localStorage:{setItem:(k,v)=>storage.set(k,v),getItem:k=>storage.get(k)},
  window:{addEventListener:noop},document:{addEventListener:noop,fonts:{load:()=>({then:noop})}},
  ResizeObserver:class {observe(){}}
 }
 const instruments=vm.runInNewContext(source+'\nInstruments',context)
 instruments.activate(true)
 const send=(v,ms=100)=>{now+=ms;sockets.at(-1).onmessage({data:JSON.stringify(v)})}
 send(readings)
 return {$,text,ink,send,sockets,showTrack,turns,lamps,advance,face:i=>{$('face').click();$('faces').children[i].click();$('meterApply').click()},tap:(x,y)=>$('meters').onclick({clientX:x,clientY:y})}
}
const {$,text,ink,send,face,tap}=open()
const expected=[
 ['전체 조망','브레이크','12.5 bar','TPMS · psi','33','ESC','작동','14.20','162','261'],
 ['F1','GEAR','BRK','12.5 bar','오일 온도','냉각수 온도','N  CARBON    /    6000 rpm'],
 ['게이지','엔진 회전수','차량 속도','스로틀','오일 온도','냉각수 온도','브레이크 압력'],
 ['그래프','오일 온도','냉각수 온도','조향각','-34.7','−1분'],
 ['퍼포먼스','TPMS · psi','32','33','34','35','조향각','-34.7°','G FORCE','0.23 G','-0.09 G','12.5 bar','14.20 V'],
 ['타코','0.82 bar','흡기 온도','배터리 SOC','조향 속도','12.5 bar'],
 ['나이트','14.20 V','km/h','RPM','오일','냉각수'],
 ['레트로 VFD','14.20 V','TCS ACT','ESC ACT','BRAKE','SHIFT','ABS ACT','TURBO','TPMS'],
 ['DF게이지','TURBO','OIL','WATER','TEMP','×100kPa','°C','1.5','0.8','0','130','100']
]
assert.equal($('faces').children.length,expected.length)
assert.equal($('products').children.length,4)
expected.forEach(([name,...fields],i)=>{
 face(i)
 assert.equal($('faceTitle').textContent,name)
 for(const field of fields)assert(text.includes(field),name+' missing '+field)
 send(Array(29).fill(null).concat([0,0,6000]))
 assert($('signal').textContent.includes('대기'))
 assert(!text.some(t=>/14\.20|12\.5|34\.7|4620/.test(t)))
 send(readings)
})
face(6)
const hot=readings.slice();hot[5]=110;send(hot)
assert(text.includes('냉각수 과열'))
hot[18]=28;send(hot);assert(text.includes('타이어 공기압 낮음'))
face(7);send(hot)
assert(text.includes('ABS ACT')&&!text.includes('TCS OFF')&&!text.includes('ESC OFF'))
const vfdOn={...ink}
const quiet=readings.slice();quiet[7]=3;quiet[1]=6600;quiet[23]=0;send(quiet)
for(const key of ['BRAKE','ESC ACT','TPMS'])assert.notEqual(ink[key],vfdOn[key],key)
const off=ink.SHIFT;quiet[30]=1;send(quiet);assert.notEqual(off,ink.SHIFT)
const thermal=[...readings.slice(0,29),34,32,28,30,...readings.slice(29)]
face(0)
for(const packet of [readings,thermal]){
 for(const states of [[0,0,0],[1,0,0],[0,1,0],[0,0,1],[1,1,0],[null,null,null]]){
  const sample=packet.slice()
  sample.splice(22,3,...states)
  send(sample)
  for(const [k,name] of ['TCS','ESC','ABS'].entries()){
   const row=text.indexOf(name)
   assert(row>=0,name)
   assert.equal(text[row+1],states[k]==null?'—':states[k]?'작동':'비작동',name)
  }
  if(states.includes(1))assert.notEqual(ink['작동'],ink['비작동'])
 }
}
send(thermal);assert(text.includes('TPMS · psi'))
tap(240,493);assert(text.includes('TPMS · °C')&&text.includes('28'))
tap(240,493);assert(text.includes('TPMS · psi'))
tap(240,493);send(readings);assert(text.includes('TPMS · psi'))
face(4);send(thermal);assert(text.includes('28°C'))
send(readings);assert(!text.includes('28°C'))
face(1);hot[30]=1;hot[31]=6400;send(hot)
assert(text.includes('SHIFT ↑')&&text.includes('N  CARBON    /    6400 rpm'))
send(readings)
function pick(index,style){
 assert($('fieldPicker').open)
 if(style!=null)$('gaugeStyles').children[style].click()
 const fields=new Map()
 for(const group of $('signalGroups').children){
  group.click()
  for(const b of $('signalChoices').children)fields.set(b.textContent,b)
 }
 assert.equal(fields.size,33)
 fields.get(index).click()
 $('meterApply').click()
 assert(!$('fieldPicker').open)
}
tap(90,431);pick('앞 오른쪽 공기압');send(thermal)
tap(90,431);assert(text.includes('32 °C')&&!$('fieldPicker').open)
tap(90,431);assert(text.includes('33 psi'))
tap(90,409);pick('배터리 전압');send(readings);assert(text.includes('14.20 V'))
face(2);$('gaugeCount').children[1].click()
assert(text.includes('토크'))
tap(260,460);pick('앞 왼쪽 공기압',1);assert(text.includes('앞 왼쪽 공기압'))
send(thermal);assert(!text.includes('psi · 34°C'))
tap(260,460);assert(text.includes('앞 왼쪽 타이어 온도')&&!$('fieldPicker').open)
tap(260,460);assert(text.includes('앞 왼쪽 공기압'))
face(3);$('windowSize').children[1].click()
tap(10,450);pick('뒤 왼쪽 타이어 온도');send(thermal)
assert(text.includes('뒤 왼쪽 타이어 온도')&&text.includes('28'))
send(readings);tap(10,450);pick('횡가속')
assert(text.includes('−5분')&&text.includes('횡가속'))
const again=open()
assert(again.text.includes('−5분')&&again.text.includes('횡가속'))
again.face(2);assert(again.text.includes('앞 왼쪽 공기압'))
again.face(1);assert(again.text.includes('14.20 V'))
again.showTrack(true)
assert.equal(again.sockets.length,1)
assert(!again.sockets[0].closed)
const fields=again.$
const sample=(rpm,gear,ms)=>again.send([readings[0],rpm,gear,...readings.slice(3)],ms)
assert.equal(fields('raceRpm').textContent,'4620')
assert.equal(fields('raceBrake').textContent,'12.5')
assert.equal(fields('raceLat').textContent,'0.23')
assert.equal(fields('raceLong').textContent,'-0.09')
assert(fields('shiftMark').hidden)
sample(6200,3)
sample(4300,4)
assert.equal(fields('raceRpm').textContent,'4300')
assert.equal(fields('shiftRpm').textContent,'6200')
assert.equal(fields('shiftMark').style.left,'77.5%')
sample(5100,4)
sample(5000,null)
sample(5700,3)
sample(4400,4,1000)
assert.equal(fields('shiftRpm').textContent,'6200')
sample(5300,3)
assert.equal(fields('shiftRpm').textContent,'4400')
again.send(null)
assert(fields('shiftMark').hidden&&fields('gPoint').hidden)
assert.equal(fields('raceOil').textContent,'—')
again.showTrack(false)
assert.equal(again.sockets.length,1)
again.send(readings)
assert(again.text.includes('14.20 V'))
console.log('OK: shared circuit feed, pre-shift RPM, missed samples, stale data and downshift')
console.log('OK: 9 rendered faces, empty signals, units, warnings, shift cue and saved field selection')

// Persist only supported product scales. A cancelled preview must leave all slots intact.
const key='vn.meters.racer'
storage.set(key,JSON.stringify({product:0,choices:[8,6,13],count:3,ceremony:false}))
storage.set('vn.portrait.face','레이서 게이지')
const car=open(),el=car.$
assert.equal(el('faceTitle').textContent,'DF게이지')
assert.equal(storage.get('vn.portrait.face'),'DF게이지')
car.face(8)
assert.match(el('meters')['aria-label'],/부스트 .*오일 온도 .*냉각수 온도/)
assert.equal(car.text.filter(t=>t==='0').length,1)
const before=storage.get(key)
el('tuneFace').click()
const modes=el('sweepModes').children
assert.equal(modes[0]['aria-pressed'],'true')
assert.equal(el('autoSweep')['aria-checked'],'false')
modes[1].click()
el('endSweep').click()
assert.equal(modes[1]['aria-pressed'],'true')
const lighting=el('dialLighting').children
assert.equal(lighting[0]['aria-pressed'],'true')
lighting[1].click()
assert.equal(lighting[1]['aria-pressed'],'true')
assert.equal(lighting[0]['aria-pressed'],'false')
const catalog=[
 ['200 kPa','120 kPa','300 kPa','50–150 °C','20–120 °C','9,000 RPM','11,000 RPM'],
 ['200 kPa','300 kPa','50–150 °C','20–120 °C','9,000 RPM','11,000 RPM'],
 ['200 kPa','50–150 °C','20–120 °C','9,000 RPM'],
 ['200 kPa','30–150 °C','30–150 °C','10–15 V','9,000 RPM']
]
for(const [i,scales] of catalog.entries()){
 el('meterTabs').children[0].click()
 el('products').children[i].click()
 assert.equal(el('variants').children.length,[3,1,4,2][i])
 assert.equal(el('sweepModes').hidden,i===3)
 if(i<3)assert.equal(modes[1].textContent,i===0?'B · HANABI':'B · SPECIAL')
 el('playSweep').click()
 el('meterTabs').children[1].click()
 assert(el('signalGroups').hidden)
 assert.deepEqual(el('signalChoices').children.map(b=>b.firstElementChild.textContent),scales)
 el('signalChoices').children.at(-1).click()
}
el('meterCancel').click()
assert.equal(storage.get(key),before)
assert(!el('fieldPicker').open)
el('tuneFace').click()
assert.equal(lighting[0]['aria-pressed'],'true')
lighting[1].click()
assert.equal(modes[0]['aria-pressed'],'true')
modes[1].click()
el('products').children[3].click()
el('variants').children[1].click()
el('meterTabs').children[1].click()
el('signalChoices').children[3].click()
el('previewNext').click()
el('signalChoices').children[4].click()
el('meterApply').click()
const n2=JSON.parse(storage.get(key))
assert.deepEqual(n2.choices,[13,1,5])
assert.deepEqual(n2.ranges,[15,9,150])
assert.equal(n2.variant,1)
assert.equal(n2.night,true)
assert.equal(n2.ceremony,false)
assert.equal(n2.sequence,'B')
const reload=open()
for(const name of ['VOLT','V','×1000RPM','TEMP.','°C','150'])assert(reload.text.includes(name),name)
assert(!reload.text.includes('TURBO'))
reload.$('tuneFace').click()
assert.equal(reload.$('dialLighting').children[1]['aria-pressed'],'true')
reload.$('dialLighting').children[0].click()
reload.$('products').children[0].click()
assert(!reload.$('scaleChange').hidden)
assert.equal(reload.$('sweepModes').children[1]['aria-pressed'],'true')
reload.$('autoSweep').click()
reload.$('sweepModes').children[0].click()
reload.$('meterTabs').children[1].click()
reload.$('signalChoices').children[1].click()
reload.$('meterApply').click()
assert(reload.text.includes('1.2')&&!reload.text.includes('2.0'))
assert.deepEqual(JSON.parse(storage.get(key)).ranges,[1.2,9,120])
assert.equal(JSON.parse(storage.get(key)).night,false)
assert.equal(JSON.parse(storage.get(key)).sequence,'A')
assert.equal(JSON.parse(storage.get(key)).ceremony,true)
reload.$('face').click()
reload.$('faces').children[4].click()
reload.$('meterCancel').click()
assert.equal(reload.$('faceTitle').textContent,'DF게이지')
console.log('OK: gallery cancel, 4 racer catalogues, legacy slots, N2+ scales, day/night settings, ceremony modes, shared style and units')

// A single animation frame may span several phases in a backgrounded browser.
// Check the actual rotations and indicator drawings against elapsed time.
function startup(product,sequence){
 storage.set(key,JSON.stringify({count:3,product,sequence,night:true,ceremony:true}))
 const sim=open()
 sim.face(8)
 return sim
}
const simple=startup(0,'A')
simple.advance(550)
assert.deepEqual(simple.turns,[1.5*Math.PI,1.5*Math.PI,1.5*Math.PI])
assert.equal(simple.lamps.length,0)
simple.advance(790)
assert.equal(simple.lamps.length,6)
assert(simple.turns.every(r=>Math.abs(r-2*Math.PI)<1e-6))
const hanabi=startup(0,'B')
hanabi.advance(750)
assert.deepEqual(hanabi.lamps,Array(3).fill('warning'))
hanabi.advance(520)
assert.deepEqual(hanabi.lamps,Array(3).fill('peak'))
hanabi.advance(560)
assert.equal(hanabi.lamps.length,6)
hanabi.advance(1130)
assert.deepEqual(hanabi.turns,Array(3).fill(.5*Math.PI))
hanabi.advance(1100)
assert.equal(hanabi.lamps.length,0)
assert(hanabi.turns.every(r=>r>.5*Math.PI))
const flash=startup(3,'B')
flash.advance(400)
assert.equal(flash.turns.length,3)
assert.equal(flash.lamps.length,0)
assert(flash.turns.every(r=>Math.abs(r-2*Math.PI)<1e-6))
flash.advance(800)
assert(flash.turns.every(r=>Math.abs(r-Math.PI)<.04))
assert.equal(flash.lamps.length,0)
console.log('OK: synchronized SIMPLE, HANABI lamps, independent N2+ sweep, return to live readings')

// Hit tests use the same fitted bounds as the landscape renderers.
storage.clear()
const wide=open()
Object.assign(wide.$('meters'),{clientWidth:800,clientHeight:428})
expected.forEach(([name,...fields],i)=>{
 wide.face(i)
 for(const field of fields)assert(wide.text.includes(field),name+' landscape missing '+field)
})
wide.face(0);wide.send(thermal);wide.tap(672,312)
assert(wide.text.includes('TPMS · °C')&&wide.text.includes('28'))
wide.send(readings);assert(wide.text.includes('TPMS · psi'))
wide.face(1);wide.tap(600,285)
assert.equal(wide.$('previewIndex').textContent,'02 / 02')
wide.$('meterCancel').click()
wide.face(2);wide.$('gaugeCount').children[0].click();wide.tap(615,335)
assert.equal(wide.$('previewIndex').textContent,'06 / 06')
wide.$('meterCancel').click();wide.$('gaugeCount').children[1].click();wide.tap(600,370)
assert.equal(wide.$('previewIndex').textContent,'12 / 12')
wide.$('meterCancel').click();wide.face(3);wide.tap(679,198)
assert.equal(wide.$('previewIndex').textContent,'03 / 03')
console.log('OK: landscape renderers and editable field hit targets')
