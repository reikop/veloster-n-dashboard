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
from enroll import enroll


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
            send(400,'save',data='bad',revision=0)
            assert not (db/'nweb.sqlite').exists()
            assert send(200)=={'revision':0,'data':''}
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
            send(403)
            assert not (db/'vehicle.sqlite').exists()
            access=os.urandom(32).hex()
            owner=db/'owner.sha256'
            digest=hashlib.sha256(access.encode()).hexdigest()
            with patch('enroll.subprocess.run') as adb:
                adb.return_value.stdout=b'permission denied'
                try:
                    enroll('adb','mock',db)
                    raise AssertionError('Enrolled without verification')
                except ValueError:
                    pass
                assert not owner.exists()
                adb.return_value.stdout=('<map><string name="verifier">'+digest+'</string></map>').encode()
                assert enroll('adb','mock',db)==owner and owner.read_text().strip()==digest
                assert adb.call_args.args[0][-1]=='shared_prefs/nweb_vault_verifier.xml'
                assert enroll('adb','mock',db)==owner
                adb.return_value.stdout=('<map><string name="verifier">'+'a'*64+'</string></map>').encode()
                try:
                    enroll('adb','mock',db)
                    raise AssertionError('Replaced enrolled owner')
                except FileExistsError:
                    pass
            send(403,headers={'X-N-Consent':'0'})
            send(403,headers={'X-N-Vault':'1'*64})
            assert send(200)==dict(revision=0,generation=0,data='')
            send(200,'save',generation=0,revision=0,data=payload)
            send(409,'save',generation=0,revision=0,data=payload)
            send(200,'delete',generation=0,revision=1)
            assert send(200)==dict(revision=2,generation=1,data='')
            send(409,'save',generation=0,revision=2,data=payload)
            assert payload.encode() not in (db/'vehicle.sqlite').read_bytes()
            access=os.urandom(32).hex()
            owner.write_text(hashlib.sha256(access.encode()).hexdigest())
            send(403)
            print('PASS unregistered car, owner binding, concurrent save, revoke stale devices')
        finally:
            proc.terminate()
            proc.wait(timeout=4)


if __name__=='__main__':
    test()
