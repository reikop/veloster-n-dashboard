"""Loopback tests of the circuit and winding ranking server (laps.php). Requires PHP 8.1+ with PDO SQLite."""
from http.client import HTTPConnection
import json
import os
from pathlib import Path
import socket
import sqlite3
import subprocess
from tempfile import TemporaryDirectory
import time

VIN, OTHER = 'KMHT0000TESTVXN01', 'KMHT0000TESTVXN02'
LAYOUT = 'ac1:34120,68100'


def run():
    with TemporaryDirectory() as folder:
        web, private = Path(folder)/'www', Path(folder)/'secret'
        web.mkdir()
        private.mkdir()
        (web/'laps.php').write_text((Path(__file__).resolve().parents[1]/'search/laps.php').read_text())
        with socket.socket() as sock:
            sock.bind(('127.0.0.1', 0))
            port = sock.getsockname()[1]
        php = subprocess.Popen([os.getenv('PHP', 'php'), '-S', '127.0.0.1:'+str(port), '-t', web],
                               env=dict(os.environ, NWEB_SEARCH_DIR=str(private)), stderr=subprocess.DEVNULL)

        def call(status, body=None, method='POST', query='', token=None, origin=None, raw=None, media='application/json'):
            c = HTTPConnection('127.0.0.1', port, timeout=5)
            headers = {'Content-Type': media}
            if token:
                headers['X-N-Token'] = token
            if origin:
                headers['Origin'] = origin
            data = raw if raw is not None else (json.dumps(body, ensure_ascii=False).encode() if body is not None else None)
            c.request(method, '/laps.php' + query, data, headers)
            response = c.getresponse()
            payload = response.read()
            c.close()
            assert response.status == status, (response.status, status, payload)
            assert 'no-store' in response.getheader('Cache-Control')
            text = payload.decode()
            assert VIN not in text and OTHER not in text, 'a VIN came back'
            return json.loads(payload) if payload else None

        try:
            for _ in range(50):
                try:
                    socket.create_connection(('127.0.0.1', port), .1).close()
                    break
                except OSError:
                    time.sleep(.05)
            # claiming: VIN and nickname checks, then the first claim owns the car
            for vin in ['', 'SHORT', 'KMHT0000TESTVIN0I', '11111111111111111', 7]:
                call(400, {'op': 'claim', 'vin': vin, 'nick': '레이'})
            for nick in ['', 'a', 'x'*17, '<b>', 'a\nb', None, '😀😀']:
                call(400, {'op': 'claim', 'vin': VIN, 'nick': nick})
            first = call(200, {'op': 'claim', 'vin': VIN.lower(), 'nick': '  레이   N '})
            assert first['nick'] == '레이 N' and len(first['token']) == 64
            mine = first['token']
            call(409, {'op': 'claim', 'vin': OTHER, 'nick': '레이 n'})                  # nickname: unique, any case
            call(403, {'op': 'claim', 'vin': VIN, 'nick': '다른이름'})                 # the car: only with its token
            call(403, {'op': 'claim', 'vin': VIN, 'nick': '다른이름', 'token': 'f'*64})
            assert call(200, {'op': 'claim', 'vin': VIN, 'nick': 'Ray_N', 'token': mine}) == {'nick': 'Ray_N'}
            theirs = call(200, {'op': 'claim', 'vin': OTHER, 'nick': '레이 N'})['token']   # the old name is free again
            # the VIN is not stored, only its keyed hash
            db = sqlite3.connect(private/'laps.sqlite')
            dump = '\n'.join(db.iterdump())
            assert VIN not in dump and OTHER not in dump and mine not in dump
            db.close()
            # laps: only with a token, within limits, only improvements kept
            lap = {'op': 'lap', 'token': mine, 'track': 'inje', 'lap': 125000, 'layout': LAYOUT, 'sectors': [40000, 45000, 40000]}
            call(403, dict(lap, token='0'*64))
            for bad in [{'track': 'nurburgring'}, {'lap': 1000}, {'lap': 125000.5}, {'layout': 'ac1:70000,30000'},
                        {'sectors': [40000, 45000]}, {'sectors': [1, 2, 3]}, {'layout': 'zz:1'}]:
                call(400, dict(lap, **bad))
            board = call(200, lap)
            assert board['me']['lap'] == {'ms': 125000, 'rank': 1}
            assert [s['rank'] for s in board['me']['sectors']] == [1, 1, 1]
            call(200, dict(lap, lap=130000, sectors=[39000, 46000, None]))           # slower lap, one better sector
            board = call(200, dict(lap, token=theirs, lap=124000, sectors=[41000, 44000, 39000]))
            assert board['laps'][0] == {'nick': '레이 N', 'ms': 124000, 'at': board['laps'][0]['at']}
            assert board['me']['lap']['rank'] == 1
            board = call(200, method='GET', query='?track=inje&layout=' + LAYOUT, token=mine)
            assert [r['ms'] for r in board['laps']] == [124000, 125000]
            assert board['me']['lap'] == {'ms': 125000, 'rank': 2}
            assert [s['ms'] for s in board['sectors'][0]] == [39000, 41000]      # Ray_N's better first sector stayed
            assert [s['rank'] for s in board['me']['sectors']] == [1, 2, 2]
            other_layout = call(200, method='GET', query='?track=inje&layout=est:33333,66667')
            assert other_layout['sectors'] == [[], [], []] and 'me' not in other_layout
            assert call(200, method='GET', query='?track=kic')['laps'] == []
            call(400, method='GET', query='?track=zz')
            call(403, method='GET', query='?track=inje', token='1'*64)
            # browsers may read from the app's origins, never post
            call(200, method='GET', query='?track=inje', origin='https://reikop.io')
            call(200, method='GET', query='?track=inje', origin='http://192.168.44.2:8787')
            call(403, method='GET', query='?track=inje', origin='https://reikop.io.example')
            call(403, lap, origin='https://reikop.io')
            call(415, lap, media='text/plain')
            call(413, raw=b'{' + b' '*1100 + b'}')
            call(400, {'op': 'what'})
            call(405, method='PUT', body={})
            # Only absolute counts from registered cars, per physical sector and direction.
            ride = dict(op='drive',road='malti_ab',counts=[2,3,2,4],token=mine)
            for bad in [[-1,1,1,1],[1,1,1],[1,0,1,1],[1,1,1,True],[1,1,1,1000001]]:
                call(400,dict(ride,counts=bad))
            call(403,dict(ride,token=''))
            call(400,dict(ride,road='malti'))
            call(400,dict(ride,road='inje_ab'))
            call(400,dict(lap,track='malti_ab'))
            call(200,ride)
            call(200,ride)
            call(200,dict(ride,counts=[1,1,1,1]))
            other=call(200,dict(ride,counts=[3,3,3,3],token=theirs))
            assert other['me']==[1,1,1,2]
            assert call(200,ride)['me']==[2,1,2,1]
            assert call(200,method='GET',query='?road=malti_ba')['lists']==[[],[],[],[]]
            doc=call(200,method='GET',query='?road=malti_ab')
            assert 'me' not in doc and [x['count'] for x in doc['lists'][0]]==[3,2]
            assert [x['rank'] for x in doc['lists'][1]]==[1,1]
            for road,n in [('jungmi',4),('malti',3),('guryong',5),('hangye',5),('jian',3),('jeongnyeong',4)]:
                for d in ('ab','ba'):
                    assert len(call(200,method='GET',query='?road='+road+'_'+d)['lists'])==n+1
            assert call(200,method='GET',query='?drag=1')['lists']==[[],[],[],[],[]]
            drag={'op':'drag','token':mine,'best':[0,3100,5800,9210,128]}
            call(403,dict(drag,token=''))
            call(403,{'op':'drag','best':drag['best']})
            call(403,drag,origin='https://reikop.io')
            for invalid in [[-1,3100,6000,8990,130],[20,4000,3800,-1,-1],[30,3000,-1,-1,120],
                            [0,1,2,3],[300,3200,6100,9900,False],[44,3600,4800,9500,401]]:
                call(400,dict(drag,best=invalid))
            assert call(200,dict(drag,best=[128,3450,-1,-1,-1]))['me']==[1,1,0,0,0]
            run='0,3100,5800,9210,128,1800,6620,130,1,2,3020,59,6620,4280,2,3,5900,102,6300,4390'
            for bad in [run+',1',run.replace('6620,4280','7700,4280'),run.replace('5800','5790'),run.replace('1,2,3020','1,8,3020')]:
                call(400,dict(drag,runs=[run,run,bad,run,run]))
            assert call(200,dict(drag,runs=[run]*5))['me']==[1]*5
            call(200,dict(drag,best=[160,3700,6210,9800,125]))
            assert call(200,dict(drag,token=theirs,best=[100,3000,5800,9240,135]))['me']==[2,1,1,2,1]
            assert call(200,{'op':'drag','token':mine})['me']==[1,2,1,1,2]
            top=call(200,method='GET',query='?drag=1')
            assert 'me' not in top and top['event']=='drag'
            assert [tab[0]['value'] for tab in top['lists']]==[0,3000,5800,9210,135]
            assert [row['rank'] for row in top['lists'][2]]==[1,1]
            assert [row['value'] for row in top['lists'][4]]==[135,128]
            assert top['lists'][0][0]['run']==run
            faster=run.replace('5800','5600')
            update=call(200,dict(drag,best=[0,3100,5600,9210,128],runs=[faster]*5))
            assert update['lists'][2][0]['run']==faster and update['lists'][0][0]['run']==run
            assert call(200,method='GET',query='?road=malti_ab')==doc
            # the write budget
            (private/'laps-counts.json').write_text(json.dumps([int(time.time()) // 60, 240]))
            call(429, lap)
            key = (private/'laps.key').read_text()
            assert len(key) == 64 and oct((private/'laps.key').stat().st_mode)[-3:] == '600'
        finally:
            php.terminate()
            php.wait(5)
    print('PASS drag times & trap speeds, road counts, directions, ties, retries and circuit rankings: VIN kept as a keyed hash, unique nicknames, token-owned cars, best laps and sectors, ranks, CORS read-only')


if __name__ == '__main__':
    run()
