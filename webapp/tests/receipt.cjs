const assert=require('node:assert/strict');
const reader=require('../assets/receipt.js'),expenses=require('../assets/expenses.js');
const scan=text=>expenses.proposal(reader.parse(text),true);
assert.deepEqual(scan('거래일시 2026-12-15 14:22\n유종 단가 수량 금액\n휘발유 1750 40.00 70,000\n공급가액 63,636\n부가세 6,364\n결제금액 70,000원\n승인번호 12345678'),
 {date:'2026-12-15',price:1750,liters:40,won:70000});
assert.deepEqual(scan('단가 1.890원\n주 유 량 31.746 Ｌ\n2026년 2월 3일\n합 계 금 액 60,000 원'),{price:1890,liters:31.746,won:60000,date:'2026-02-03'});
assert.deepEqual(scan('휘발유 32.50 1,800 58,500\n카드승인금액 58,000원'),{liters:32.5,won:58000});
assert.deepEqual(scan('경유 32.50 1,800 58,500'),{liters:32.5,price:1800,won:58500});
assert.deepEqual(scan('주소 1234\n승인번호 32145678\n부가세 1,234\n카드번호 5555-****-1234\n2026.02.29'),{});
assert.deepEqual(scan('금액 25,000\n금액 26,000\n주유량 31,35 리터\n주유량 36,35 리터'),{});
assert.deepEqual(scan('상품 수량 단가 금액\n무연 30.00 1,700 23,000'),{});
assert.deepEqual(scan('승인취소 금액 -50000\n할인금액 1,500원\n정비 1234\n주유량 0 L'),{});
assert.deepEqual(scan('금액 50000원\n주유량 30.125 L\n차량번호 0123\n누적 거리 123456\n메모 test'),{won:50000,liters:30.125});
console.log('OK: Korean fuel receipt labels, table arithmetic, discounts, missing readings and ambiguity');

const image=require('../assets/receipt-image.js');
const w=140,h=160;
const photo={width:w,height:h,data:new Uint8ClampedArray(w*h*4)};
const paper=[[37,11],[114,22],[102,149],[20,127]];
function fill(inPaper){
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  const i=(y*w+x)*4;
  const light=inPaper(x,y)?246-y*.44:47;
  photo.data.set([light,light,light,255],i);
 }
}
fill(()=>true);
assert.equal(image.detect(photo.data,w,h),null,'no clipping a frame with no background');
fill((x,y)=>paper.every(([a,b],i)=>{
 const [c,d]=paper[(i+1)%4];return (x-a)*(d-b)<=(y-b)*(c-a);
}));
const q=image.detect(photo.data,w,h);
assert.ok(q&&image.valid(q));
assert.equal(image.valid(q.slice().reverse()),false);
assert.equal(image.valid([q[0],q[2],q[1],q[3]]),false);
q.forEach(([x,y],i)=>assert.ok(Math.hypot(x*(w-1)-paper[i][0],y*(h-1)-paper[i][1])<2));
for(const retry of [true,false]){
 const {width,height,matrix}=image.dimensions(q,w,h,retry);
 const result={width,height,data:new Uint8ClampedArray(width*height*4)};
 image.warp(photo,w,h,result,matrix,0,height);
 const middle=row=>4*(row*width+(width>>1));
 assert.ok(result.data[middle(10)]-result.data[middle(height-11)]>40);
 const ink=middle(height>>1);result.data.fill(65,ink,ink+3);
 image.enhance(result);
 assert.ok(result.data[ink]<85&&result.data[ink+3]===255);
 assert.ok(result.data[middle(height-11)]>240,'correct shadow');
}
const huge=image.dimensions(image.full(),4000,6000,false);
assert.ok(huge.width<=1180&&huge.height<=2150);
console.log('OK: receipt detection, corner order, perspective correction, shadow and ink');

// A steady, substantial, fully visible document can trigger the shutter.
// Clipping, motion, a tiny object and time spent in another tab cannot.
const stable=image.steady();
assert.equal(stable(q,0),false);
assert.equal(stable(q,220),false);
assert.equal(stable(q,440),false);
assert.equal(stable(q,660),false);
assert.equal(stable(q,880),true);
assert.equal(stable(image.full(),1100),false);
assert.equal(stable(q,1320),false);
const tiny=q.map(([x,y])=>[.35+.3*x,.35+.3*y]);
for(let i=0;i<9;i++){
 assert.equal(stable(tiny,2000+i*200),false);
}
for(let i=0;i<8;i++)assert.equal(stable(q.map(([x,y])=>[x+i*.01,y]),4000+i*200),false);
assert.equal(stable(q,10000),false);
const bw={...photo,data:photo.data.slice()};
const ink=(h/2*w+w/2)*4;
bw.data.fill(90,ink,ink+3);
image.enhance(bw,true);
assert.equal(bw.data[ink],0);
assert.equal(bw.data[ink+4],255);
assert.ok(bw.data.every(v=>v===0||v===255));
assert.ok(bw.data.every((v,i)=>i%4!==3||v===255));
fill(x=>x>34&&x<98);
const clipped=image.detect(photo.data,w,h);
assert.ok(clipped&&clipped[0][0]<.27&&clipped[1][0]>.68);
assert.equal(image.framed(clipped),false);
console.log('OK: automatic shutter stability, partial paper and local black/white threshold');

const cells=(...rows)=>reader.columns(rows.map(([x,text])=>({x,text})));
const row=[[300,'3.635'],[200,'단가'],[35,'무연'],[204,'1,578'],[310,'수량'],[500,'5,736']];
const fuel={won:5736,liters:3.635,price:1578};
assert.deepEqual(cells(...row),fuel);
assert.deepEqual(cells([10,'수량'],[12,'3.635'],[25,'단가'],[27,'1,578'],[100,'5,736']),fuel);
assert.deepEqual(cells([10,'휘발유'],[12,'3.635'],[22,'1,578'],[50,'5,736']),{});
assert.deepEqual(cells(...row,[36,'승인취소']),{});
assert.deepEqual(cells([10,'주유소'],[15,'승인번호 12345678']),{});
assert.deepEqual(cells(...row,[207,'1700'],[320,'10.00'],[501,'17,000']),{});
global.Expenses=expenses;
const file={...fuel,format:'vn-fuel-1',km:123,id:42,full:true,memo:'unexpected'};
assert.deepEqual(reader.importResult(file),fuel);
for(const changes of [{format:null},{liters:-1},{won:2000},{price:'1578'},{liters:3.6351}]){
 assert.equal(reader.importResult({...file,...changes}),null);
}
delete global.Expenses;
console.log('OK: Korean column order, conflicting totals and offline result whitelist');
