"""PHP 8.2 with pdo_sqlite. Only ephemeral secrets and loopback HTTP."""
import base64
import hashlib
import hmac
import json
import os
from pathlib import Path
import socket
import subprocess
import sys
import tempfile
import time
from http.client import HTTPConnection
from unittest.mock import patch

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'backup'))
from prepare import prepare
import sqlite3


def test():
    with tempfile.TemporaryDirectory() as work:
        root=Path(work)
        web=root/'www'
        db=root/'private'
        db.mkdir()
        with socket.socket() as sock:
            sock.bind(('127.0.0.1',0))
            port=sock.getsockname()[1]
        origin='http://127.0.0.1:'+str(port)
        key=root/'test.key'
        php=prepare(key,web,str(db),origin)
        prepare(None,web,str(db),origin)
        route='/backup.php'
        secret=key.read_text().strip()[6:]
        access=hmac.digest(bytes.fromhex(secret),b'nweb/v1/access','sha256').hex()
        assert secret not in php.read_text() and access not in php.read_text()
        proc=subprocess.Popen([os.getenv('PHP','php'),'-S','127.0.0.1:'+str(port),'-t',web],
                              stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        def send(status,op='read',method='POST',headers=None,**extra):
            conn=HTTPConnection('127.0.0.1',port,timeout=5)
            h={'Content-Type':'application/json','Origin':origin,'X-N-Vault':access,'X-N-Consent':'1'}
            h.update(headers or {})
            conn.request(method,route,json.dumps(dict(op=op,**extra)),h)
            resp=conn.getresponse()
            assert resp.status==status,(resp.status,status)
            assert 'no-store' in resp.getheader('Cache-Control')
            data=json.loads(resp.read())
            conn.close()
            return data
        try:
            for i in range(70):
                try:
                    send(405,method='GET')
                    break
                except OSError:
                    time.sleep(.05)
            send(403,headers={'X-N-Vault':'0'*64})
            send(403,headers={'X-N-Consent':'0'})
            send(403,headers={'Origin':origin+'.invalid'})
            send(403,headers={'Content-Type':'text/plain'})
            send(403,headers={'Origin':'null'})
            send(403,headers={'Origin':'null','Sec-Fetch-Site':'cross-site'})
            send(400,'save',data='bad',revision=0)
            assert not (db/'nweb.sqlite').exists()
            assert send(200,headers={'Content-Type':'application/json;charset=UTF-8'})=={'revision':0,'data':''}
            assert send(200,headers={'Origin':'null','Sec-Fetch-Site':'same-origin'})=={'revision':0,'data':''}
            payload=base64.b64encode(os.urandom(96)).decode()
            assert send(200,'save',data=payload,revision=0)=={'revision':1}
            send(409,'save',data=payload,revision=0)
            send(409,'delete',revision=0)
            assert send(200)=={'revision':1,'data':payload}
            send(200,'delete',revision=1)
            assert send(200)=={'revision':2,'data':''}
            assert payload.encode() not in (db/'nweb.sqlite').read_bytes()
            print('PASS private SQLite, origin, consent, recovery token, stale revision, deletion')
            route='/vehicle.php'
            # A car that was enrolled under the earlier single-slot schema keeps its copy.
            legacy=os.urandom(32).hex()
            kept=base64.b64encode(os.urandom(64)).decode()
            con=sqlite3.connect(db/'vehicle.sqlite')
            con.executescript('CREATE TABLE vault (slot INTEGER PRIMARY KEY CHECK(slot=1), revision INTEGER NOT NULL, data TEXT NOT NULL);'
                              'CREATE TABLE binding (slot INTEGER PRIMARY KEY CHECK(slot=1), owner TEXT NOT NULL, generation INTEGER NOT NULL);')
            con.execute('INSERT INTO vault VALUES(1,3,?)',(kept,))
            con.execute('INSERT INTO binding VALUES(1,?,1)',(hashlib.sha256(legacy.encode()).hexdigest(),))
            con.commit();con.close()
            send(403,headers={'X-N-Consent':'0'})
            send(403,headers={'X-N-Vault':'x'*64})
            assert send(200,headers={'X-N-Vault':legacy})==dict(revision=3,generation=1,data=kept)
            # Self-registration: the first save from a car creates its own slot.
            access=os.urandom(32).hex()
            assert send(200)==dict(revision=0,generation=0,data='')
            send(409,'delete',generation=0,revision=0)
            send(409,'save',generation=0,revision=1,data=payload)
            assert send(200,'save',generation=0,revision=0,data=payload)=={'revision':1}
            send(409,'save',generation=0,revision=0,data=payload)
            other=os.urandom(32).hex()
            assert send(200,headers={'X-N-Vault':other})==dict(revision=0,generation=0,data='')
            assert send(200,headers={'X-N-Vault':legacy})==dict(revision=3,generation=1,data=kept)
            send(200,'delete',generation=0,revision=1)
            assert send(200)==dict(revision=2,generation=1,data='')
            send(409,'save',generation=0,revision=2,data=payload)
            assert payload.encode() not in (db/'vehicle.sqlite').read_bytes()
            # New slots are capped per hour server wide.
            made=sqlite3.connect(db/'vehicle.sqlite')
            made.executemany('INSERT INTO slots VALUES(?,1,?,0,?)',[(os.urandom(32).hex(),'',int(time.time())) for _ in range(60)])
            made.commit();made.close()
            send(429,'save',generation=0,revision=0,data=payload,headers={'X-N-Vault':os.urandom(32).hex()})
            print('PASS per-car self-registration, legacy slot kept, concurrent save, revoke stale devices, creation cap')
        finally:
            proc.terminate()
            proc.wait(timeout=4)


if __name__=='__main__':
    test()
