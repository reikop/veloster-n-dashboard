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
