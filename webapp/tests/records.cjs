'use strict';
// Exercise the same snapshot rules used by the setup form, restore and auto backup.
const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
const src=fs.readFileSync(require.resolve('../assets/records.js'),'utf8');
const records=vm.runInNewContext(src+'\nRecords',{
 node:()=>({setAttribute(){},addEventListener(){}}),
 document:{body:{append(){}}},$:()=>({})
});
const old={km:35300,at:110},cached={km:35200,at:120},fresh={km:35300,at:130};
const data=(reading,...kms)=>({reading,entries:kms.map(km=>({km}))});
assert.equal(records.lastKm(data(null)),0);
assert.equal(records.lastKm(data(cached,null,35300,35000)),35300);
assert.equal(records.mergeReading(data(old),data(cached)),old);
assert.equal(records.mergeReading(data(cached),data(old)),old);
assert.equal(records.mergeReading(data(null,35300),data(cached)),null);
assert.equal(records.mergeReading(data(null),data(fresh)),fresh);
assert.equal(records.mergeReading(data(fresh),data(null)),fresh);
assert.equal(records.mergeReading(data(old),data(fresh)),fresh);
assert.equal(records.mergeReading(data(fresh),data(old)),fresh);
console.log('OK: registration mileage floor, unreported distance, stale readings and equal-distance timestamps');
