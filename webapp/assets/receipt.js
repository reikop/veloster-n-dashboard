'use strict';
// Only the three fuel fields and an unambiguous transaction date can leave the reader.
const ReceiptReader=(()=>{
 const amount=t=>Number(t.replace(/^(\d{1,3})[.,](\d{3})$/,'$1$2').replaceAll(',',''));
 const volume=t=>Number(t.replace(',','.'));
 const price=n=>Number.isInteger(n)&&n>=500&&n<=5000;
 const paid=n=>Number.isInteger(n)&&n>=1000&&n<=2000000;
 const fuel=n=>n>0&&n<=200;
 const consistent=(w,l,p)=>Math.abs(w-l*p)<=Math.max(2,l/2+p*.005);
 const only=set=>set.size===1?[...set][0]:undefined;
 function parse(text){
  const dates=new Set(),liters=new Set(),prices=new Set(),payments=new Set(),totals=new Set(),rows=new Map();
  let table=false;
  for(const source of text.normalize('NFKC').split(/[\n\r]+/)){
   const line=source.trim().replace(/(\d)\s*([.,])\s*(?=\d)/g,'$1$2');
   if(!line)continue;
   const label=line.replace(/\s/g,'');
   const date=line.match(/(?:^|\D)(20\d\d)\s*[-./년]\s*(\d{1,2})\s*[-./월]\s*(\d{1,2})(?:\D|$)/);
   if(date&&!/유효|만료|발급기한/.test(label)){
    dates.add(date[1]+'-'+date[2].padStart(2,'0')+'-'+date[3].padStart(2,'0'));
    continue;
   }
   if(/승인번호|카드번호|사업자|전화|적립|잔액|포인트|부가세|부가가치세|공급가|과세|세액|면세|주문번호|거스름|취소|환불|할인금액|선승인/.test(label))continue;
   const numbers=line.match(/\d+(?:[.,]\d+)?/g)||[];
   if(!numbers.length){
    if(/수량|주유량|단가/.test(label))table=true;
    continue;
   }
   if(numbers.length>6||/[-−]\s*\d/.test(line))continue;
   const item=/휘발|경유|가솔린|무연|고급|LPG|디젤/i.test(label);
   if(numbers.length>=3&&(table||item||/단가|주유량/.test(label))){
    // Columns can be printed in either order. Require three separate tokens
    // and an arithmetic match before trusting an unlabeled product row.
    for(const [i,a] of numbers.entries())for(const [j,b] of numbers.entries())for(const [k,c] of numbers.entries()){
     if(i===j||i===k||j===k)continue;
     const w=amount(a),l=volume(b),p=amount(c);
     if(paid(w)&&fuel(l)&&price(p)&&consistent(w,l,p))rows.set([w,l,p].join('/'),{won:w,liters:l,price:p});
    }
   }
   table=false;
   if(numbers.length!==1)continue;
   const token=numbers[0],n=amount(token),l=volume(token);
   if(/단가|리터당|원\/[Ll]/.test(label)){if(price(n))prices.add(n)}
   else if(/주유량|수량|주유수량|공급량|\d(?:[Ll]|리터)$/.test(label)){if(fuel(l))liters.add(l)}
   else if(/결제금액|승인금액|실결제|카드결제|청구금액|지불금액|받을금액/.test(label)){if(paid(n))payments.add(n)}
   else if(/합계|총금액|주유금액|판매금액|^금액/.test(label)&&paid(n))totals.add(n);
  }
  const row=rows.size===1?[...rows.values()][0]:{};
  const result={
   won:payments.size?only(payments):totals.size?only(totals):row.won,
   liters:liters.size?only(liters):row.liters,
   price:prices.size?only(prices):row.price
  };
  if(result.won&&result.liters&&result.price&&!consistent(result.won,result.liters,result.price))delete result.price;
  for(const k of Object.keys(result))if(!Number.isFinite(result[k]))delete result[k];
  if(Object.keys(result).length&&dates.size===1)result.date=only(dates);
  return result;
 }
 // Paddle returns separate cells. Recover column order before deciding
 // whether e.g. 1,578 and 3.635 mean won/L or liters. Ambiguity stays blank.
 function columns(items){
  const lines=items.slice().sort((a,b)=>a.x-b.x).map(i=>i.text.normalize('NFKC'));
  const flat=lines.join('').replace(/\s/g,'');
  const header=flat.match(/(단가|수량|주유량).*?(수량|주유량|단가)/);
  if(!/주유기|휘발유|경유|무연|주유량|연료|단가/.test(flat)||/승인취소|환불/.test(flat))return {};
  const totals=[],prices=[],quantities=[],dates=new Set();
  let i=0;
  for(const line of lines){
   const date=line.match(/(?:^|\D)(20\d\d)\s*[-./년]\s*(\d{1,2})\s*[-./월]\s*(\d{1,2})(?:\D|$)/);
   if(date&&!/유효|만료|발급기한/.test(line))dates.add(date[1]+'-'+date[2].padStart(2,'0')+'-'+date[3].padStart(2,'0'));
   if(date||/번호|일련|유효|연락|등록|날짜|사업자|승인일시|과세|부가세|공급가|세액|포인트|카드|적립|\d:\d|\*\*|\/|[0-9]{7}/.test(line))continue;
   for(const token of line.replace(/([0-9])[.,]\s+([0-9])/g,'$1.$2').match(/\d+(?:[.,]\d+)?/g)||[]){
    if(++i>160)return {};
    const n=volume(token),cash=/[.,]\d{3}$/.test(token)?amount(token):n;
    if(paid(cash))totals.push({i,cash});
    if(price(cash))prices.push({i,cash});
    if(fuel(n)&&/\d[.,]\d{2,3}$/.test(token))quantities.push({i,n,precision:token.split(/[,.]/)[1].length});
   }
  }
  const matches=new Map();
  for(const q of quantities)for(const p of prices)for(const w of totals){
   if(p.i===q.i||p.i===w.i||q.i===w.i)continue;
   if(Math.abs(p.cash*q.n-w.cash)>1+p.cash*.5/10**q.precision)continue;
   if(header&&header[1]!==header[2]&&((header[1]==='단가')!==(p.i<q.i)))continue;
   matches.set([w.cash,q.n,p.cash].join('/'),{won:w.cash,liters:q.n,price:p.cash});
  }
  if(matches.size!==1)return {};
  const result=matches.values().next().value;
  if(dates.size===1)result.date=only(dates);
  return result;
 }
 function importResult(data){
  if(data?.format!=='vn-fuel-1')return null;
  const {won,liters,price:p,date}=data;
  if(!paid(won)||typeof liters!=='number'||!fuel(liters)||!price(p)||!consistent(won,liters,p))return null;
  const result=Expenses.proposal({won,liters,price:p,date},true);
  return result.liters?result:null;
 }
 async function process({source,quad},signal,mode){
  if(!ReceiptImage.valid(quad)||signal.aborted)throw Error();
  const w=source.width,h=source.height;
  const {width,height,matrix}=ReceiptImage.dimensions(quad,w,h,mode==='binary');
  const input=source.getContext('2d').getImageData(0,0,w,h);
  const canvas=document.createElement('canvas');
  canvas.width=width;canvas.height=height;
  try{
   const ctx=canvas.getContext('2d'),output=ctx.createImageData(width,height);
   let start=performance.now();
   for(let y=0;y<height;y+=64){
    ReceiptImage.warp(input,w,h,output,matrix,y,Math.min(height,y+64));
    if(performance.now()-start>14){
     await new Promise(resolve=>setTimeout(resolve,0));
     if(signal.aborted)throw Error();
     start=performance.now();
    }
   }
   ReceiptImage.enhance(output,mode==='binary');
   ctx.putImageData(output,0,0);
   return canvas;
  }catch(e){canvas.width=1;throw e}
 }
 // One frame in flight. Terminate the worker and release its WASM heaps
 // when leaving the photo step, even if inference has not returned yet.
 async function read(scan,signal,progress){
  if(signal.aborted)throw Error();
  let worker,url,timer,canvas;
  const controller=new AbortController(),cancel=()=>controller.abort();
  signal.addEventListener('abort',cancel,{once:true});
  const stop=controller.signal;
  function send(data,transfer){
   return new Promise((resolve,reject)=>{
    if(stop.aborted){reject(Error());return}
    const fail=()=>reject(Error());
    stop.addEventListener('abort',fail,{once:true});
    worker.onerror=worker.onmessageerror=fail;
    worker.onmessage=({data})=>{
     if(data.phase){progress('reading');return}
     stop.removeEventListener('abort',fail);
     if(data.error)fail();else resolve(data);
    };
    worker.postMessage(data,transfer);
   });
  }
  try{
   timer=setTimeout(cancel,120000);
   progress('loading');
   const {script,parts}=await ReceiptTools.engine(stop);
   if(stop.aborted)throw Error();
   url=URL.createObjectURL(new Blob([script],{type:'text/javascript'}));
   worker=new Worker(url);
   if(parts){
    const init=await send(parts,Object.values(parts));
    if(!init.ready)throw Error();
    progress('paddle');
    // Paddle's detector already thresholds its text probability map. Preserve
    // color and punctuation for the first pass on automatic captures. If it
    // fails, retry at higher detail and then on the deskewed, binary paper.
    const passes=scan.automatic?['photo','detail','binary']:['auto','binary'];
    for(const mode of passes){
     if(mode!==passes[0])progress('detail');
     const limit=mode===passes[0]?960:1280;
     if(canvas&&canvas!==scan.source)canvas.width=1;
     canvas=mode==='photo'||mode==='detail'?scan.source:await process(scan,stop,mode);
     const image=canvas.getContext('2d').getImageData(0,0,canvas.width,canvas.height);
     const {items}=await send({image,limit},[image.data.buffer]);
     const fields=columns(items);
     if(fields.won)return fields;
    }
    return {};
   }
   let first;
   for(const mode of ['auto','binary']){
    if(mode==='binary')progress('retry');
    canvas=await process(scan,stop,mode);
    const png=await new Promise(resolve=>canvas.toBlob(resolve,'image/png'));
    const input=await png.arrayBuffer();
    canvas.width=1;
    const {text}=await send(input,[input]);
    const fields=parse(text);
    if(fields.won&&fields.liters&&fields.price&&!first)return fields;
    if(first){
     const score=r=>Number(!!r.won)+Number(!!r.price)+Number(!!r.liters);
     const conflict=first.won&&fields.won&&first.won!==fields.won;
     return !conflict&&score(fields)>score(first)?fields:first;
    }
    first=fields;
   }
  }finally{
   clearTimeout(timer);worker?.terminate();
   if(url)URL.revokeObjectURL(url);
   signal.removeEventListener('abort',cancel);
   for(const c of [scan.source,canvas])if(c)c.width=c.height=1;
  }
 }
 return {read,parse,columns,importResult};
})();
if(typeof module==='object')module.exports=ReceiptReader;
