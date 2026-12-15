"""Negative requests to the test loopback process. No contact with a vehicle or a phone."""
from pathlib import Path
from urllib.parse import urlparse
from http.client import HTTPConnection
import sys, time
url,code=Path(sys.argv[1]).read_text().splitlines()[-1].split()
endpoint=urlparse(url)
assert endpoint.hostname=='127.0.0.1'
def request(status,route='/live',**changes):
    c=HTTPConnection('127.0.0.1',endpoint.port,timeout=2)
    headers={'Origin':url,'Connection':'Upgrade','Upgrade':'websocket','Sec-WebSocket-Version':'13',
             'Sec-WebSocket-Key':'dGhlIHNhbXBsZSBub25jZQ==','Sec-WebSocket-Protocol':'n-live-v1, session-'+code}
    headers.update(changes)
    c.request('GET',route,headers=headers)
    r=c.getresponse()
    assert r.status==status,(status,r.status)
    data=r.read()
    if route=='/sample' and status==200:assert data.startswith(b'[87,4620,3,')
    elif route=='/circuit' and status==200:assert b'"position":37500' in data
    elif route=='/odometer' and status==200:assert data==b'35200'
    else:assert not data or (status==200 and b'/destination' in data and code.encode() in data and b"__PAN_SESSION__" not in data)
    c.close()
    return data

fixed='veloster.local:'+str(endpoint.port)
named='http://'+fixed
assert named.encode() in request(200,'/')
assert named.encode() not in request(200,'/',Host=fixed,Origin=named)
request(200,'/sample',Host=fixed,Origin=named,**{'X-N-Code':code})
request(403,'/circuit')
request(403,'/circuit',Host=fixed,Origin=url,**{'X-N-Code':code})
request(200,'/circuit',Host=fixed,Origin=named,**{'X-N-Code':code})
request(403,'/odometer')
request(403,'/odometer',Host=fixed,Origin=url,**{'X-N-Code':code})
request(200,'/odometer',Host=fixed,Origin=named,**{'X-N-Code':code})
request(403,'/',Host=fixed,Origin=url)
request(403,'/',Origin=named)
request(403,'/live',Host=fixed,Origin=url)
for bad in ('veloster.local.attacker.invalid:'+str(endpoint.port),fixed+'@localhost','veloster.local:80','another.local:'+str(endpoint.port)):
    request(403,'/',Host=bad,Origin='http://'+bad)
print('OK: numeric and veloster.local hosts, same origin only, fixed-port validation')
def send(payload,headers=None,expected=200,origin=True,route='/destination'):
    c=HTTPConnection('127.0.0.1',endpoint.port,timeout=3)
    h={'X-N-Code':code,'Content-Type':'text/plain;charset=UTF-8'}
    if origin:h['Origin']=url
    if headers:h.update(headers)
    c.request('POST',route,payload.encode('utf8'),headers=h)
    r=c.getresponse()
    assert r.status==expected,(r.status,expected)
    body=r.read().decode()
    c.close()
    return body
send('backup',origin=False,route='/settings',expected=403)
send('list',{'Origin':'http://evil.invalid'},403,route='/settings')
send('draft',{'X-N-Code':'abc'},403,route='/settings')
for bad in ['custom 0211110202','custom 0211120201','apply 0111','custom 1234','custom -100','show','restore /data','restore 00000000000000','backup\n','custom 1212\0']:
    send(bad,route='/settings',expected=400)
assert send('custom 0211110200',route='/settings')=='DRAFT'
assert send('draft',route='/settings')=='DRAFT 0211110200'
assert send('vehicle',route='/settings')=='MODE 2111102-- N CUSTOM'
assert send('list',route='/settings').startswith('LIST ')
assert send('restore 1797000000000',route='/settings')=='CONFIRM'
print('OK: settings commands, draft roundtrip, origin, token, rejected actuator and path inputs')
item='abcdef1234567890abcdef12\nroute\n서울시청\n서울 중구 세종대로 110\n37.5665\n126.978'
send(item,expected=403,origin=False)
send(item,{'Origin':'http://invalid.local'},403)
send(item,{'X-N-Code':'12345'},403)
send(item,{'Content-Type':'application/json'},400)
send('x'*1201,expected=400)
assert send(item.replace('37.5665','NaN'))=='INVALID'
time.sleep(2.6) # Previous browser submission may still be rate-limited.
assert send(item,{'Host':fixed,'Origin':named})=='SENT'
assert send(item)=='DUPLICATE'
request(404,'/destination')
print('OK: fixed destination endpoint, origin, session token, body bounds, duplicate dispatch')
request(403,Origin='http://example.invalid')
request(403,Host='example.invalid')
request(404,'/update')
request(403,'/receipt-v1.js',Origin='http://other.invalid')
request(404,'/receipt-v1.js?file=x')
c=HTTPConnection('127.0.0.1',endpoint.port,timeout=5)
c.request('GET','/receipt-v1.js')
r=c.getresponse()
assert r.status==200 and r.getheader('Content-Encoding')=='gzip'
assert "connect-src 'none'" in r.getheader('Content-Security-Policy')
import gzip
asset=gzip.decompress(r.read())
assert b'TesseractCore' in asset and b'kor.traineddata' in asset and code.encode() not in asset
c.close()
print('OK: static OCR worker, pinned asset route, no worker connections')
request(403,'/sample')
request(403,'/sample',**{'Origin':'http://other.invalid','X-N-Code':code})
request(403,'/sample',**{'X-N-Code':'0'*32})
request(400,**{'Sec-WebSocket-Key':'bad'})
request(400,**{'Sec-WebSocket-Protocol':'n-live-v1, pin-123456'})
request(403,'/sample',**{'X-N-Code':'123456'})
for _ in range(4):
    request(403,**{'Sec-WebSocket-Protocol':'n-live-v1, session-'+'0'*32})
request(429)
print('OK: origin, host, invalid handshake, route, access code throttling')
