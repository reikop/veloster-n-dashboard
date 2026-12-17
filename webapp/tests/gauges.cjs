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
 const text=[],elements={},sockets=[]
 let track=false,now=1000
 const showTrack=on=>{track=on;instruments.activate(true)}
 const liveSocket=()=>{
  const socket={close(){this.closed=true}}
  sockets.push(socket)
  return socket
 }
 const canvas=new Proxy({
  clearRect(){text.length=0},
  fillText(value){text.push(String(value).trim())},
  createRadialGradient(){return {addColorStop:noop}},
  createLinearGradient(){return {addColorStop:noop}}
 },{get:(obj,key)=>obj[key]??noop})
 const node=(tag,style,label)=>({
  children:[],style:{},textContent:label,setAttribute(k,v){this[k]=v},click(){this.onclick()},
  append(...a){this.children.push(...a)},prepend(...a){this.children.unshift(...a)},
  replaceChildren(...a){this.children=a}
 })
 const $=id=>elements[id]??=node()
 Object.assign($('meters'),{clientWidth:344,clientHeight:540,getContext:()=>canvas,getBoundingClientRect:()=>({left:0,top:0,width:344,height:540})})
 for(const key of ['windowSize','gaugeCount'])$(key).append(node(),node())
 $('racerCount').append(node(),node(),node())
 const context={portable:false,$,node,liveSocket,performance:{now:()=>now},setTimeout:noop,clearTimeout:noop,
  Circuit:{visible:()=>track,watch:noop},localStorage:{setItem:(k,v)=>storage.set(k,v),getItem:k=>storage.get(k)},
  window:{addEventListener:noop},document:{addEventListener:noop,fonts:{load:()=>({then:noop})}},
  ResizeObserver:class {observe(){}}
 }
 const instruments=vm.runInNewContext(source+'\nInstruments',context)
 instruments.activate(true)
 const send=(v,ms=100)=>{now+=ms;sockets.at(-1).onmessage({data:JSON.stringify(v)})}
 send(readings)
 return {$,text,send,sockets,showTrack,face:i=>$('faces').children[i].click(),tap:(x,y)=>$('meters').onclick({clientX:x,clientY:y})}
}
const {$,text,send,face,tap}=open()
const expected=[
 ['전체 조망','브레이크','12.5 bar','TPMS · psi','33','ESC','OFF','14.20','162','261'],
 ['F1','GEAR','BRK','12.5 bar','오일 온도','냉각수 온도','N  CARBON    /    6000 rpm'],
 ['게이지','엔진 회전수','차량 속도','스로틀','오일 온도','냉각수 온도','브레이크 압력'],
 ['그래프','오일 온도','냉각수 온도','조향각','-34.7','−1분'],
 ['퍼포먼스','TPMS · psi','32','33','34','35','조향각','-34.7°','G FORCE','0.23 G','-0.09 G','12.5 bar','14.20 V'],
 ['타코','0.82 bar','흡기 온도','배터리 SOC','조향 속도','12.5 bar'],
 ['나이트','14.20 V','km/h','RPM','오일','냉각수'],
 ['레트로 VFD','14.20 V','TCS OFF','ESC OFF','BRAKE','SHIFT','ABS','TURBO'],
 ['레이서 게이지','TURBO','OIL TEMP','WATER TEMP','×100kPa','℃','1.5','0.8','0','130','100']
]
assert.equal($('faces').children.length,expected.length)
assert.equal($('tabletFaces').children.length,expected.length)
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
face(1);hot[30]=1;hot[31]=6400;send(hot)
assert(text.includes('SHIFT ↑')&&text.includes('N  CARBON    /    6400 rpm'))
send(readings)
function pick(index,style){
 const dialog=$('fieldPicker')
 assert.equal(dialog.hidden,false)
 assert.equal(dialog.children.at(-1).children.length,29)
 if(style!=null)dialog.children[1].children[style].click()
 dialog.children.at(-1).children[index].click()
 assert(dialog.hidden)
}
tap(90,431);pick(13);assert(text.includes('14.20 V'))
face(2);$('gaugeCount').children[1].click()
assert(text.includes('토크 (계산)'))
tap(260,460);pick(18,1);assert(text.includes('앞 왼쪽 공기압'))
face(3);$('windowSize').children[1].click();tap(10,450);pick(9)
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
