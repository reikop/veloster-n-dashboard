"""Negative requests to the test loopback process. No contact with a vehicle or a phone."""
from pathlib import Path
from urllib.parse import urlparse
from http.client import HTTPConnection
import gzip, hashlib, json, struct, sys, time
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
    if status==101:assert r.getheader('Sec-WebSocket-Protocol')==headers['Sec-WebSocket-Protocol'].split(',')[0]
    data=r.read()
    if route=='/' and status==200:
        policy=r.getheader('Content-Security-Policy')
        assert "'unsafe-eval'" not in policy and "'wasm-unsafe-eval'" in policy
        assert "worker-src 'self' blob:" in policy and "manifest-src 'self'" in policy
        assert b'rel="manifest"' in data and b'rel="apple-touch-icon"' in data
        assert b'<title>N Drive</title>' in data
        assert b'data-installable>' not in data
        assert b'vn-receipt-ko.html' not in data and b'location.replace(' not in data
        assert b'name="apple-mobile-web-app-capable" content="yes"' in data
        assert b'name="apple-mobile-web-app-title" content="N Drive"' in data
        assert r.getheader('Cache-Control')=='no-store'
        assert len(data)<20000
    if route=='/sample' and status==200:assert data.startswith(b'[87,4620,3,')
    elif route=='/circuit' and status==200:assert b'"position":37500' in data
    elif route=='/odometer' and status==200:assert data==b'35200'
    else:assert not data or (status==200 and b'car-view.bin' in data and code.encode() in data and b"__PAN_SESSION__" not in data)
    c.close()
    return data

fixed='veloster.local:'+str(endpoint.port)
named='http://'+fixed
request(404,'/app-link')
request(403,'/app-link',Host=fixed,Origin='https://reikop.io')
request(403,'/sample',Host=fixed,Origin='https://reikop.io',**{'X-N-Code':code})
request(404,'/app-link?x',Host=fixed,Origin=named)
c=HTTPConnection('127.0.0.1',endpoint.port,timeout=3)
c.request('GET','/app-link',headers={'Host':fixed,'Accept-Encoding':'gzip'})
adapter=c.getresponse()
assert adapter.status==200 and 'no-store' in adapter.getheader('Cache-Control')
assert adapter.getheader('Access-Control-Allow-Origin') is None
assert 'frame-ancestors https://reikop.io;' in adapter.getheader('Content-Security-Policy')
assert adapter.getheader('Content-Encoding')=='gzip'
wire=adapter.read()
decoded=gzip.decompress(wire)
assert code.encode() in decoded and b'__PAN_SESSION__' not in decoded
assert b'nweb-standalone-1' in decoded and b'local(path,body' in decoded and len(wire)<4096
c.close()
print('OK: standalone adapter bytes',len(wire),'fixed host, no-store and restricted frame origin')
assert named.encode() in request(200,'/')
assert named.encode() not in request(200,'/',Host=fixed,Origin=named)
launch=request(200,'/')
for accept,encoded in [('gzip, deflate',True),('gzip;q=0',False)]:
    c=HTTPConnection('127.0.0.1',endpoint.port,timeout=5)
    c.request('GET','/',headers={'Accept-Encoding':accept})
    res=c.getresponse()
    assert res.getheader('Cache-Control')=='no-store'
    assert (res.getheader('Content-Encoding')=='gzip')==encoded
    raw=res.read()
    assert (gzip.decompress(raw) if encoded else raw)==launch
    if encoded:
        assert len(raw)<10000
        print('OK: compressed launcher bytes',len(raw))
    c.close()
for file in ['car-view.bin','car-art.bin']:
    c=HTTPConnection('127.0.0.1',endpoint.port,timeout=5)
    c.request('GET','/'+file)
    res=c.getresponse()
    assert res.status==200 and res.getheader('Content-Encoding')=='gzip'
    assert res.getheader('Cross-Origin-Resource-Policy')=='same-origin'
    raw=gzip.decompress(res.read())
    assert hashlib.sha256(raw).hexdigest().encode() in launch and code.encode() not in raw
    if file=='car-view.bin':
        assert b'/destination' in raw and b'__PAN_SESSION__' in raw and b'vn-receipt-ko.html' in raw
    c.close()
    request(403,'/'+file,Origin='https://reikop.io')
    request(404,'/'+file+'?version=old')
print('OK: tiny private launcher, hashed session-free compressed parts and strict origins')
legacy=json.loads(request(200,'/sample',Host=fixed,Origin=named,**{'X-N-Code':code}))
extended=json.loads(request(200,'/sample',Host=fixed,Origin=named,**{'X-N-Code':code,'X-N-Tyres':'1'}))
assert len(legacy)==32 and extended==legacy[:29]+[34,32,28,30]+legacy[29:]
for version in ('n-live-v1','n-live-v2'):
    request(101,Host=fixed,Origin=named,**{'Sec-WebSocket-Protocol':version+', session-'+code})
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
send('invalid',{'Host':fixed,'Origin':'https://reikop.io'},403)
send('list',{'Origin':'http://evil.invalid'},403,route='/settings')
send('draft',{'X-N-Code':'abc'},403,route='/settings')
for bad in ['custom 0211110202','custom 0211120201','apply 0111','custom 1234','custom -100','show','restore /data','restore 00000000000000','backup\n','custom 1212\0']:
    send(bad,route='/settings',expected=400)
assert send('custom 0211110200',route='/settings')=='DRAFT'
assert send('draft',route='/settings')=='DRAFT 0211110200'
assert send('vehicle',route='/settings')=='MODE 2111102-- N CUSTOM'
send('profile',route='/settings',expected=400)
send('profile',origin=False,route='/settings',expected=403)
send('profile',{'X-N-Code':'abc'},403,route='/settings')
send('profile',{'Origin':'https://reikop.io'},403,route='/settings')
send('pair '+'a'*511+'1',origin=False,route='/settings',expected=403)
send('pair '+'a'*511+'1',{'X-N-Code':'abc'},403,route='/settings')
send('pair '+'a'*511+'1',{'Origin':'https://reikop.io'},403,route='/settings')
send('pair 123',route='/settings',expected=400)
send('mileage 123',route='/settings',expected=400)
for cmd in ['drivejoin 바다', 'driveinfo hangye_ab', 'driveoff', 'draginfo', 'dragjoin 달빛', 'dragoff']:
    send(cmd,route='/settings',origin=False,expected=403)
    send(cmd,route='/settings')
for cmd in ['drivejoin x', 'drivejoin bad/name', 'driveinfo ../etc', 'driveinfo hangye_aa', 'driveoff x', 'driveupload 99', 'dragjoin /test', 'dragupload 9999', 'draginfo 0', 'dragoff x']:
    send(cmd,route='/settings',expected=400)
assert send('mileage '+'0'*32+' '+'0'*64,route='/settings')=='UNAVAILABLE'
send('vin',route='/settings',expected=400)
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
def artwork(name):
    c=HTTPConnection('127.0.0.1',endpoint.port,timeout=3)
    c.request('GET','/'+name,headers={'Host':fixed,'Origin':named})
    r=c.getresponse()
    assert r.status==200
    assert r.getheader('Cross-Origin-Resource-Policy')=='same-origin'
    payload=r.read()
    assert code.encode() not in payload
    assert r.getheader('Content-Type').startswith('application/manifest+json' if name.endswith('webmanifest') else 'image/png')
    c.close()
    return payload

manifest=json.loads(artwork('n-web.webmanifest'))
assert manifest['display']=='standalone' and manifest['start_url']==manifest['scope']=='/'
assert {icon['sizes'] for icon in manifest['icons']}=={'192x192','512x512'}
for name,side in [('apple-touch-icon.png',180),('n-web-48.png',48),('n-web-192.png',192),('n-web-512.png',512)]:
    data=artwork(name)
    assert data.startswith(b'\x89PNG\r\n\x1a\n') and struct.unpack('>II',data[16:24])==(side,side)
request(403,'/n-web.webmanifest',Origin='http://other.invalid')
request(403,'/apple-touch-icon.png',Host='other.invalid')
request(404,'/n-web-512.png?extra')
request(404,'/sw.js')
request(404,'/index.html')
print('OK: vehicle-only app manifest, icons, host and origin checks')
request(404,'/receipt-v1.js')
print('OK: no OCR worker route on the head unit')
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
