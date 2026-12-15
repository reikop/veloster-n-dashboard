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
 async function prepare(file,retry=false){
  const url=URL.createObjectURL(file),image=new Image();
  try{
   image.src=url;await image.decode();
   const w=image.naturalWidth,h=image.naturalHeight;
   if(!w||!h)throw Error();
   const scale=retry?Math.min(1.4,860/w,1680/h):Math.min(2,1180/w,2150/h);
   const canvas=document.createElement('canvas');
   canvas.width=Math.round(w*scale);canvas.height=Math.round(h*scale);
   const ctx=canvas.getContext('2d');
   ctx.fillStyle='#fff';ctx.fillRect(0,0,canvas.width,canvas.height);
   ctx.drawImage(image,0,0,canvas.width,canvas.height);
   const png=await new Promise(resolve=>canvas.toBlob(resolve,'image/png'));
   canvas.width=canvas.height=1;
   return await png.arrayBuffer();
  }finally{URL.revokeObjectURL(url)}
 }
 async function read(file,signal,progress){
  const input=await prepare(file);
  if(signal.aborted)throw Error();
  const inline=preview?URL.createObjectURL(new Blob([$('receiptWorker').textContent],{type:'application/javascript'})):null;
  let worker,timer,abort;
  try{
   worker=new Worker(inline||'/receipt-v1.js');
   return await new Promise((resolve,reject)=>{
    abort=()=>reject(Error());
    signal.addEventListener('abort',abort,{once:true});
    timer=setTimeout(abort,120000);
    worker.onerror=worker.onmessageerror=abort;
    let first=null;
    worker.onmessage=async({data})=>{
     if(data.phase){progress();return}
     if(typeof data.text!=='string'){if(first)resolve(first);else abort();return}
     const fields=parse(data.text);
     if(first){
      // Do not mix digits from different OCR passes. Prefer more identified
      // fields, keeping the original reading on a tie or conflicting totals.
      const score=r=>Number(!!r.won)+Number(!!r.price)+Number(!!r.liters);
      const conflict=first.won&&fields.won&&first.won!==fields.won;
      resolve(!conflict&&score(fields)>score(first)?fields:first);return;
     }
     if(fields.won&&fields.liters&&fields.price){resolve(fields);return}
     first=fields;
     try{
      const next=await prepare(file,true);
      if(!signal.aborted)worker.postMessage(next,[next]);
     }catch{resolve(first)}
    };
    worker.postMessage(input,[input]);
   });
  }finally{
   clearTimeout(timer);worker?.terminate();
   if(abort)signal.removeEventListener('abort',abort);
   if(inline)URL.revokeObjectURL(inline);
  }
 }
 return {read,parse};
})();
if(typeof module==='object')module.exports=ReceiptReader;
