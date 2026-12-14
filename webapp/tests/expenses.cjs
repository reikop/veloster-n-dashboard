const assert=require('node:assert/strict')
const {proposal,record,calculate,month}=require('../assets/expenses.js')
const fuel={kind:'주유',date:'2026-11-30',km:1000,liters:40,won:'72,000',full:true}
const start={...record(fuel),id:1}
const partial={...record({...fuel,date:'2026-12-03',km:1100,full:false,liters:null,won:34000,price:1700}),id:2}
const service={...record({kind:'정비',date:'2026-12-04',won:90000,km:1120}),id:3}
const full={...record({...fuel,date:'2026-12-09',km:1500,liters:30,won:null,price:1800}),id:4}
const wash={...record({...service,kind:'세차',won:12000,km:null}),id:5}
const rows=calculate([full,service,wash,partial,start])
assert.equal(rows[0].stats.economy,undefined)
assert.equal(rows[1].stats.economy,undefined)
assert.equal(partial.liters,20)
assert.equal(full.won,54000)
assert.deepEqual(rows.at(-1).stats,{price:1800,distance:400,interval:500,economy:10,perKm:176,volume:50})
assert.equal(calculate([start,full])[1].stats.distance,500)
assert.equal(calculate([partial,full])[1].stats.economy,undefined)
assert.equal(calculate([full,{...partial,date:full.date}])[1].stats.distance,400)
const totals=month(rows,'2026-12')
assert.deepEqual([totals.total,totals.liters,totals.fuel,totals.maintenance,totals.other],[190000,50,88000,90000,12000])
assert.throws(()=>calculate([start,{...full,km:970}]))
for(const data of [{liters:-1},{km:''},{won:'1,2'},{price:2500},{km:23.4},{liters:'1.2222'},{date:'2026-02-29'},{won:null},{liters:0}]){
 assert.throws(()=>record({...fuel,...data}))
}
assert.deepEqual(proposal({...fuel,id:7,km:98765,uri:'https://invalid'},true),{date:fuel.date,liters:40,won:72000})
assert.deepEqual(proposal({date:'2026-15-15',full:true,price:4,kind:'정비',won:'50,000'},false),{kind:'정비',won:50000})
console.log('OK: fuel, partial fills, costs, chronology, monthly summary and untrusted OCR proposals')
