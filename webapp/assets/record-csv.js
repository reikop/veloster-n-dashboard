'use strict';
// Export a readable allowlist. Never serialize the recovery key, photos or full vehicle tag.
const RecordCsv=(()=>{
 const headers={
  group:'구분',date:'기록일',kind:'항목',km:'누적 거리(km)',won:'결제 금액(원)',liters:'주유량(L)',
  price:'단가(원/L)',full:'가득 주유',distance:'직전 주유 후 거리(km)',economy:'구간 연비(km/L)',
  perKm:'구간 주유비(원/km)',memo:'메모',name:'장소명·검색어',addr:'주소',lat:'위도',lon:'경도',
  at:'거리 확인 시각(KST)'
 };
 const dateTime=ms=>new Date(ms+9*3600000).toISOString().slice(0,19).replace('T',' ');
 function choices(data){
  const ledger=Expenses.calculate(data.entries).reverse().map(r=>({
   group:'차계부',date:r.date,kind:r.kind,km:r.km,won:r.won,liters:r.liters,price:r.stats.price,
   full:r.kind==='주유'?(r.full?'예':'아니요'):'',distance:r.stats.distance,
   economy:r.stats.economy?.toFixed(2),perKm:r.stats.perKm?.toFixed(2),memo:r.memo
  }));
  const places=data.places.map(p=>({
   group:'즐겨찾기',kind:[p.type==='route'?'장소':'검색어',p.pins&&Quick.tagged(p),p.alias].filter(Boolean).join(' · '),name:p.name,addr:p.addr,lat:p.lat,lon:p.lon
  }));
  const mileage=data.reading?[{
   group:'주행거리',km:data.reading.km,at:dateTime(data.reading.at)
  }]:[];
  return [
   {label:'전체',rows:[...ledger,...places,...mileage],columns:Object.keys(headers)},
   {label:'차계부',rows:ledger,columns:['date','kind','km','won','liters','price','full','distance','economy','perKm','memo']},
   {label:'즐겨찾기',rows:places,columns:['kind','name','addr','lat','lon']},
   {label:'주행거리',rows:mileage,columns:['km','at']}
  ];
 }
 function field(value){
  if(value==null||value==='')return '';
  if(typeof value==='number')return String(value);
  let s=String(value).replace(/\0/g,'');
  // Guard free-form text against spreadsheet formulas, including full-width prefixes.
  if(/^[\s\u200b-\u200f\u2060]*[=+\-@＝＋－＠\t\r\n]/u.test(s))s="'"+s;
  return '"'+s.replaceAll('"','""')+'"';
 }
 function encode({columns,rows}){
  const line=r=>columns.map(c=>field(r[c])).join(',');
  return '\uFEFF'+[line(headers),...rows.map(line)].join('\r\n')+'\r\n';
 }
 return {choices,encode,dateTime};
})();
