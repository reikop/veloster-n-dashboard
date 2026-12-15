'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const source=fs.readFileSync(require.resolve('../assets/nav-quick.js'),'utf8');
const html=fs.readFileSync(require.resolve('../assets/index.html'),'utf8');
function el(){
 return {children:[],dataset:{},addEventListener(){},setAttribute(k,v){this[k]=v},removeAttribute(k){delete this[k]},
  append(...items){this.children.push(...items)},replaceChildren(){this.children=[]},insertAdjacentHTML(){},
  classList:{remove(){},add(){},toggle(){}}};
}
const word=name=>({name,addr:'',type:'search'});
const saved={...word('서울역'),alias:'출퇴근',pins:['office']};
const plain=obj=>JSON.parse(JSON.stringify(obj));
function setup(consent){
 const elements={},$=id=>elements[id]??=el(),field=$('query');
 const doc=Object.assign(el(),{body:el(),activeElement:field});
 doc.body.dataset.tab='destination';
 const store=new Map([['vn.recent.v1',JSON.stringify([word('서울역'),word('수원역')])]]);
 if(consent)store.set('vn.liveSuggestions.v1','yes');
 const timers=new Set();
 const env={document:doc,window:el(),field,$,node:el,icon:()=>'',stars:[saved],recents:[],
   mode:'recent',selection:null,ime:false,localStorage:{getItem:k=>store.get(k)},
   clearTimeout:id=>timers.delete(id),setTimeout:fn=>{timers.add(fn);return fn}};
 const pageHelpers=html.slice(html.indexOf('const text=(s,n)'),html.indexOf('const icon=name'))+
  html.slice(html.indexOf('function parsed(s)'),html.indexOf('function cleanPaste'));
 const quick=vm.runInNewContext(pageHelpers+'\n'+source+'\nQuick',env);
 const suggest=q=>{field.value=q;quick.suggest();return $('matches').children.length};
 return {quick,suggest,env,timers};
}
const offline=setup(false);
for(const term of ['ㅅㅇ','사무실','출퇴','ㅅㅇㅇ','인제스피디움'])offline.suggest(term);
assert.equal(offline.suggest('ㅅㅇ'),2);
assert.equal(offline.suggest('사무실'),1);
assert.equal(offline.suggest('출퇴'),1);
assert.equal(offline.timers.size,0);
const {quick,suggest,timers,env}=setup(true);
for(const term of ['ㅅㅇ','수','37.5, 127.5','https://example.com','37.5, 12']){
 suggest(term);assert.equal(timers.size,0);
}
env.ime=true;suggest('서울');assert.equal(timers.size,0);
env.ime=false;suggest('서울');assert.equal(timers.size,1);
suggest('서울역');assert.equal(timers.size,1);
quick.close();assert.equal(timers.size,0);
const merged=quick.merge([saved],[{...word('서울역'),pins:['home','bogus'],alias:'수정'},
 {...word('인제'),pins:['office','often'],junk:true}]);
assert.deepEqual(plain(merged),[{...saved,pins:['office','home']},{...word('인제'),pins:['often']}]);
assert.deepEqual(plain(quick.plain(saved)),word('서울역'));
assert.equal(quick.tagged(saved),'사무실');
console.log('OK: shortcuts, duplicate merge, Korean initials, consent, composition, coordinate exclusion and debounce');
