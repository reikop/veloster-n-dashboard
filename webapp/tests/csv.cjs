'use strict';
const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
const {execFileSync}=require('node:child_process');
const Expenses=require('../assets/expenses.js');
const src=fs.readFileSync(require.resolve('../assets/record-csv.js'),'utf8');
const csv=vm.runInNewContext(src+'\nRecordCsv',{Expenses});
const parse=selection=>{
 const input=csv.encode(selection);
 assert(input.startsWith('\ufeff')&&input.endsWith('\r\n'));
 return JSON.parse(execFileSync('python3',['-c','import csv,json,sys;print(json.dumps(list(csv.reader(sys.stdin))))'],
   {input:input.slice(1),encoding:'utf8'}));
};
const date='2026-12-15',car='CAR '+'a'.repeat(32),at=Date.parse('2026-12-14T15:00:00Z');
const entries=[
 {date,kind:'주유',km:0,won:50000,liters:25,full:true,memo:'서울, "주유소"\n2호',id:1,photos:'PRIVATE'},
 {date,kind:'주유',km:300,won:54000,liters:30,full:true,memo:'=SUM(A1)',id:2},
 {date,kind:'정비',km:null,won:10000,memo:' +cmd',id:3}
];
const places=[{type:'route',lat:37.1234,lon:127.1234,name:'@서울',addr:'도로명, 5'},
 {type:'search',name:'－테스트',addr:''}];
const [all,ledger,stars,mileage]=csv.choices({entries,places,car,reading:{km:310,at},key:'PRIVATE'});
const rows=parse(ledger);
assert.equal(rows.length,4);
assert.equal(rows[3][2],'0');
assert.equal(rows[3].at(-1),entries[0].memo);
assert.equal(rows[1][2],'');
assert.equal(rows[1].at(-1),"' +cmd");
assert.deepEqual(rows[2].slice(5),['1800','예','300','10.00','180.00',"'=SUM(A1)"]);
assert.deepEqual(parse(stars).slice(1),[['장소',"'@서울",'도로명, 5','37.1234','127.1234'],['검색어',"'－테스트",'','','']]);
assert.deepEqual(parse(mileage)[1],['310','2026-12-15 00:00:00']);
assert.equal(mileage.label,'주행거리');
assert.equal(csv.choices({entries:[],places:[],car})[0].rows.length,0);
assert(!csv.encode(all).includes('차량 표시명'));
assert.equal(parse(all).length,7);
assert(!csv.encode(all).includes(car)&&!csv.encode(all).includes('PRIVATE'));
assert(csv.choices({entries:[],places:[]},'').every(x=>x.rows.length===0));
console.log('OK: UTF-8 CSV, Korean labels, quoting, formulas, empty values, KST, trip calculations and privacy');
