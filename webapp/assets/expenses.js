'use strict';
// Pure ledger calculations. Store source readings, never cached mileage or totals.
const Expenses=(()=>{
 const kinds=['주유','정비','세차','주차','통행료','기타'];
 const limits={km:9999999,won:999999999,liters:999.999,price:99999};
 const day=v=>typeof v==='string'&&/^[12]\d{3}-\d\d-\d\d$/.test(v)&&Number.isFinite(Date.parse(v))&&new Date(v).toISOString().slice(0,10)===v;
 function numeric(value,key){
  if(value==null||value==='')return null;
  const raw=String(value).trim();
  if(!/^(?:\d+|\d{1,3}(?:,\d{3})+)(?:\.\d{1,3})?$/.test(raw))return NaN;
  const n=Number(raw.replaceAll(',',''));
  return n<=limits[key]&&(key==='liters'||Number.isInteger(n))&&(key==='km'||n>0)?n:NaN;
 }
 // A future provider can propose these fields only. Never accept an id,
 // photo, full-tank assumption or derived economy figure from a provider.
 function proposal(raw,fuel){
  const out={};
  if(!raw||typeof raw!=='object')return out;
  if(day(raw.date))out.date=raw.date;
  if(!fuel&&kinds.slice(1).includes(raw.kind))out.kind=raw.kind;
  if(typeof raw.memo==='string')out.memo=raw.memo.trim().slice(0,40);
  for(const key of fuel?['won','liters','price']:['won']){
   const n=numeric(raw[key],key);if(Number.isFinite(n))out[key]=n;
  }
  return out;
 }
 function record(input){
  const {date,kind}=input,fuel=kind==='주유';
  if(!day(date))throw Error('기록 날짜를 확인해 주세요.');
  if(!kinds.includes(kind))throw Error('비용 항목을 선택해 주세요.');
  const km=numeric(input.km,'km');
  if(Number.isNaN(km)||(fuel&&km===null))throw Error('계기판의 누적 거리를 정수로 입력하세요.');
  let won=numeric(input.won,'won'),liters=null;
  if(fuel){
   liters=numeric(input.liters,'liters');
   const price=numeric(input.price,'price');
   if([won,liters,price].some(Number.isNaN))throw Error('금액과 단가는 양의 정수, 주유량은 소수 세 자리까지 입력하세요.');
   if([won,liters,price].filter(Number.isFinite).length<2)throw Error('금액, 주유량, 단가 중 두 가지를 입력하세요.');
   if(liters===null)liters=Math.round(won/price*1000)/1000;
   else if(won===null)won=Math.round(liters*price);
   else if(price!==null&&Math.abs(price*liters-won)>Math.max(2,liters/2+price*.005))
    throw Error('금액과 단가가 맞지 않아요. 할인된 경우 단가를 비워 주세요.');
   if(!numeric(liters,'liters'))throw Error('주유량을 확인해 주세요.');
  }
  if(!numeric(won,'won'))throw Error('결제 금액을 원 단위로 입력하세요.');
  return {date,kind,km,won,liters,full:fuel&&input.full===true,memo:String(input.memo||'').trim().slice(0,40)};
 }
 function ordered(rows){
  // Same-day readings follow the odometer even if receipts were added later.
  return rows.slice().sort((a,b)=>a.date.localeCompare(b.date)||(a.km??Infinity)-(b.km??Infinity)||a.id-b.id);
 }
 function calculate(rows){
  let prev=null,full=null,milli=0,cost=0,lastKm=null;
  return ordered(rows).map(row=>{
   const stats={};
   if(row.km!=null){
    if(row.km<lastKm)throw Error('다른 날짜의 누적 거리와 맞지 않아요. 날짜와 거리를 확인하세요.');
    lastKm=row.km;
   }
   if(row.kind==='주유'){
    stats.price=Math.round(row.won/row.liters);
    if(prev)stats.distance=row.km-prev.km;
    prev=row;
    milli+=Math.round(row.liters*1000);cost+=row.won;
    if(row.full){
     if(full&&row.km>full.km){
      stats.interval=row.km-full.km;
      stats.economy=stats.interval*1000/milli;
      stats.perKm=cost/stats.interval;
      stats.volume=milli/1000;
     }
     full=row;milli=0;cost=0;
    }
   }
   return {...row,stats};
  });
 }
 function month(rows,prefix){
  const list=rows.filter(r=>r.date.slice(0,7)===prefix).reverse();
  let fuel=0,maintenance=0,other=0,milli=0;
  for(const r of list){
   if(r.kind==='주유'){fuel+=r.won;milli+=Math.round(r.liters*1000)}
   else if(r.kind==='정비')maintenance+=r.won;
   else other+=r.won;
  }
  return {list,fuel,maintenance,other,total:fuel+maintenance+other,liters:milli/1000};
 }
 return {kinds,proposal,record,calculate,month};
})();
if(typeof module==='object')module.exports=Expenses;
