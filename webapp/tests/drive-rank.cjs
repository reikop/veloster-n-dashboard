const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const source=fs.readFileSync(__dirname+'/../assets/drive-rank.js','utf8');
const elements={},node=(tag,className,textContent)=>({
 tag,className,textContent,style:{},children:[],hidden:true,
 append(...el){this.children.push(...el)},replaceChildren(){this.children=[]},
 removeAttribute(k){delete this[k]},setAttribute(k,v){this[k]=v},focus(){},showModal(){this.hidden=false},close(){this.onclose();this.hidden=true}
});
const $=id=>elements[id]??=node(id);
const commands=[],fetches=[];
let share=false;
const context={$,node,preview:false,location:{origin:'https://reikop.io'},AbortController,setTimeout,clearTimeout,
 CarLink:{enabled:()=>true,connected:()=>true,async request(op,cmd){
  assert.equal(op,'driverank');commands.push(cmd);
  // the head unit keeps one consent for every ranking
  if(cmd==='draginfo')return JSON.stringify({shared:share,nick:'달빛',best:[0,3120,5900,-1,-1]});
  if(cmd.startsWith('lapinfo ')){const id=cmd.slice(8);return JSON.stringify({shared:share,nick:'달빛',status:share?'OK':'NONE',
   layout:id==='amg'?'est:40000,70000':'ac1:52840,81410',best:[101500,-1,36120,-1]})}
  if(cmd.startsWith('driveinfo '))return JSON.stringify({shared:share,nick:share?'달빛':'',counts:[3,5,4,3]});
  share=/join 달빛$/.test(cmd);return 'OK';
 }},
 fetch(url,opts){
  assert.equal(opts.credentials,'omit');assert.equal(opts.body,undefined);
  return new Promise(resolve=>fetches.push({url,answer(nick){
   if(url.includes('?track='))return resolve({ok:true,json:async()=>({track:url.split('track=')[1].split('&')[0],
    laps:[{nick:'바람',ms:98234,at:1},{nick,ms:98234,at:2},{nick:'구름',ms:101500,at:3}],sectors:[[{nick,ms:31002}],[],[]]})});
   if(url.endsWith('?drag=1'))return resolve({ok:true,json:async()=>({event:'drag',lists:[0,3120,5900,9123,133].map(value=>[{nick,rank:1,value,run:value===0?'0,3180,-1,-1,-1,-1,-1,61':'0,3120,5900,9123,133,1900,6500,139,1,2,3000,61,6500,4300,2,3,6020,105,-1,4200'}])})});
   resolve({ok:true,json:async()=>({road:url.split('=')[1],lists:[0,1,2,3].map(i=>[{nick,rank:1,count:3+i}])})});
  },fail:()=>resolve({ok:false})}));
 }
};
const rank=vm.runInNewContext(source+'\nDriveRank',context);
const tick=()=>new Promise(r=>setImmediate(r));
(async()=>{
 const road={id:'malti',name:'말티재',gates:[10,22]};
 rank.open(road,false);
 assert.equal(fetches[0].url,'laps.php?road=malti_ab');
 assert.equal($('rbTabs').children.length,4);
 $('rbDirection').onclick();
 assert.equal(fetches[1].url,'laps.php?road=malti_ba');
 fetches[1].answer('달빛');await tick();
 fetches[0].answer('old');await tick();
 assert.equal($('rbRows').children[0].children[1].textContent,'달빛');
 $('rbTabs').children[2].onclick();
 assert.match($('rbMe').textContent,/4회/);
 assert.equal($('rbRows').children[0].children[2].textContent,'5회');
 $('rbEdit').onclick();$('rbNick').value='bad/';
 $('rbForm').onsubmit({preventDefault(){}});assert.match($('rbNote').textContent,/2~16/);
 $('rbNick').value=' 달빛 ';$('rbForm').onsubmit({preventDefault(){}});await tick();
 assert.ok(commands.includes('drivejoin 달빛'));
 fetches[2].answer('달빛');await tick();
 assert.equal($('rbRows').children[0].className,'rbMine');
 assert.match($('rbMe').textContent,/1위/);
 $('rbOff').onclick();await tick();
 assert.equal(share,false);assert.ok(commands.includes('driveoff'));
 fetches[3].fail();await tick();
 assert.match($('rbRows').children[0].textContent,/못했습니다/);
 $('rbClose').onclick();
 $('openDragRank').onclick();await tick();
 assert.equal(fetches[4].url,'laps.php?drag=1');
 assert.equal(share,false);assert.equal(commands.at(-1),'draginfo');
 fetches[4].answer('달빛');await tick();
 assert.equal($('rbDirection').hidden,true);
 assert.equal($('rbTabs').children.length,5);
 assert.match($('rbMe').textContent,/5.900 s/);
 $('rbRows').children[0].onclick();
 const shift=$('drShifts').children[0].children;
 const width=line=>parseFloat(line.children[1].children[0].style.width);
 assert.equal(shift[1].children[2].textContent,'6500');
 assert.equal(shift[2].children[2].textContent,'4300');
 const missing=$('drShifts').children[1].children[1];
 assert.equal(missing.children[2].textContent,'—');
 assert.equal(width(missing),0);
 assert.equal(width(shift[1]),81.25);
 assert.equal(width(shift[2]),53.75);
 assert.equal(width($('drSplits').children[3]),100);
 assert.equal($('drSplits').children[2].children[2].textContent,'2.780 s');
 $('rbTabs').children[0].onclick();
 assert.match($('rbMe').textContent,/0.000 s/);
 $('rbRows').children[0].onclick();
 assert.equal($('drShifts').children[0].textContent,'확인된 변속 없음');
 assert.equal(width($('drSplits').children[2]),0);
 $('rbTabs').children[4].onclick();
 assert.match($('rbMe').textContent,/—/);
 assert.equal($('rbRows').children[0].children[2].textContent,'133 km/h');
 $('rbEdit').onclick();$('rbForm').onsubmit({preventDefault(){}});await tick();
 assert.ok(share&&commands.includes('dragjoin 달빛'));
 fetches[5].answer('달빛');await tick();
 $('rbOff').onclick();await tick();
 assert.ok(!share&&commands.includes('dragoff'));
 $('rbClose').onclick();
 // a circuit: the same dialog, its own consent, times by lap and sector, places shared on equal times
 let n=fetches.length;
 rank.open(null,false,{id:'inje',name:'인제 스피디움'});
 assert.equal(fetches[n].url,'laps.php?track=inje&layout=ac1%3A52840%2C81410');
 assert.equal($('rbTabs').children.length,4);assert.equal($('rbDirection').hidden,true);
 assert.equal($('roadBoardTitle').textContent,'인제 스피디움 순위');
 await tick();assert.ok(commands.includes('lapinfo inje'));
 fetches[n].answer('달빛');await tick();
 assert.equal($('rbRows').children[0].children[2].textContent,'1:38.234');
 assert.equal($('rbRows').children[1].children[0].textContent,'1위');
 assert.equal($('rbRows').children[2].children[0].textContent,'3위');
 assert.match($('rbMe').textContent,/1:41.500/);
 assert.equal(share,false);assert.match($('rbNote').textContent,/참여 없이 볼 수 있습니다/);
 assert.match($('rbNote').textContent,/한 번 참여하면 서킷·와인딩·드래그/);
 assert.match($('rbConsent').textContent,/세 순위에 모두 적용|순위에 모두 적용/);assert.match($('rbConsent').textContent,/세 순위 모두 이후 전송을 멈춥니다/);
 $('rbTabs').children[1].onclick();
 assert.equal($('rbRows').children[0].children[2].textContent,'31.002');
 $('rbTabs').children[2].onclick();
 assert.match($('rbMe').textContent,/36.120/);assert.match($('rbRows').children[0].textContent,/아직/);
 $('rbEdit').onclick();$('rbNick').value='달빛';$('rbForm').onsubmit({preventDefault(){}});await tick();
 assert.ok(share&&commands.includes('lapjoin 달빛'));
 fetches[n+1].answer('달빛');await tick();
 $('rbTabs').children[0].onclick();
 assert.equal($('rbRows').children[1].className,'rbMine');
 $('rbOff').onclick();await tick();
 assert.ok(!share&&commands.includes('lapoff'));
 $('rbClose').onclick();
 // the head unit's own sector layout replaces the default one
 n=fetches.length;
 rank.open(null,false,{id:'amg',name:'AMG'});await tick();await tick();
 assert.equal(fetches[n].url,'laps.php?track=amg&layout=est%3A33333%2C66667');
 assert.equal(fetches[n+1].url,'laps.php?track=amg&layout=est%3A40000%2C70000');
 $('rbClose').onclick();context.preview=true;
 n=fetches.length;
 rank.open(road,true);await tick();
 assert.equal(fetches.length,n);assert.match($('rbNote').textContent,/미리보기/);
 console.log('OK: circuit laps and sectors, drag times, speed, one consent for every ranking, winding directions, stale responses, sector counts, nickname consent, opt-out, offline and preview');
})().catch(e=>{console.error(e);process.exitCode=1});
