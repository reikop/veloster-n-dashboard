"""Loopback-only Kakao search contract tests. Requires PHP 8.1+ with cURL."""
from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import os
from pathlib import Path
import socket
import subprocess
from tempfile import TemporaryDirectory
from threading import Thread
import time
from urllib.parse import parse_qs, urlsplit

SITE = 'https://reikop.io'
TOKEN = 'test-only-placeholder-not-a-real-key'


class Fixture(BaseHTTPRequestHandler):
    calls = []

    def log_message(self, *args):
        pass

    def do_GET(self):
        url = urlsplit(self.path)
        query = parse_qs(url.query)
        assert self.headers.get('Authorization') == 'KakaoAK ' + TOKEN
        q = query['query'][0]
        expected = {'query': [q], 'size': ['15']}
        if q == '거리검색':
            expected.update(x=['126.971'], y=['37.555'], sort=['distance'])
        assert query == expected
        self.calls.append((url.path, q))
        status = {'quota': 429, 'auth': 403, 'redirect': 302}.get(q, 200)
        docs = []
        if url.path == '/v2/local/search/address.json':
            docs = [
                {'address_type': 'REGION', 'address_name': '지역 중심', 'x': '127.1', 'y': '37.2'},
                {'address_type': 'ROAD_ADDR', 'road_address': {'address_name': '테스트로 12', 'building_name': '목적지'},
                 'x': '127.11', 'y': '37.01'}
            ]
        elif q != '재조회':
            docs = [
                {'place_name': '제외', 'x': '135', 'y': '37'},
                {'place_name': '카페', 'road_address_name': '가상로 1', 'x': '127.2', 'y': '37.3', 'phone': 'private'},
            ]
        self.send_response(status)
        if status == 302:
            self.send_header('Location', '/redirected')
        self.end_headers()
        self.wfile.write(json.dumps({'documents': docs, 'secret': TOKEN}).encode())


def run():
    with TemporaryDirectory() as folder, HTTPServer(('127.0.0.1', 0), Fixture) as upstream:
        Thread(target=upstream.serve_forever, daemon=True).start()
        web, private = Path(folder)/'www', Path(folder)/'secret'
        web.mkdir()
        private.mkdir()
        source = (Path(__file__).resolve().parents[1]/'search/search.php').read_text()
        assert source.count('https://dapi.kakao.com/') == 1
        (web/'search.php').write_text(source.replace('https://dapi.kakao.com/', f'http://127.0.0.1:{upstream.server_port}/'))
        with socket.socket() as sock:
            sock.bind(('127.0.0.1', 0))
            port = sock.getsockname()[1]
        php = subprocess.Popen([os.getenv('PHP', 'php'), '-S', '127.0.0.1:'+str(port), '-t', web],
                               env=dict(os.environ, NWEB_SEARCH_DIR=str(private)), stderr=subprocess.DEVNULL)
        def call(q, status, origin=SITE, method='POST', raw=None, media='application/json'):
            c = HTTPConnection('127.0.0.1', port, timeout=5)
            c.request(method, '/search.php', raw if raw is not None else json.dumps({'q': q}),
                      {'Origin': origin, 'Content-Type': media})
            response = c.getresponse()
            payload = response.read()
            c.close()
            assert response.status == status, (response.status, status)
            assert b'private' not in payload and TOKEN.encode() not in payload
            assert 'no-store' in response.getheader('Cache-Control')
            assert response.getheader('Access-Control-Allow-Origin') == (None if status == 403 else origin)
            return json.loads(payload) if payload else None
        try:
            for _ in range(50):
                try:
                    socket.create_connection(('127.0.0.1',port),.1).close()
                    break
                except OSError:
                    time.sleep(.05)
            call('없음', 503)
            (private/'kakao.key').write_text(TOKEN)
            for origin in ['null', 'https://bad.example', SITE+'.example', 'http://8.8.8.8:8787',
                           'http://veloster.local:8788', 'http://192.168.1.2:8787.example']:
                call('origin', 403, origin)
            call('cors', 204, 'http://172.20.10.2:8787', 'OPTIONS')
            call('get', 405, method='GET')
            call('type', 415, media='text/plain')
            for q in ['', 'a'*101, 'https://example.org', 'x\ny', None, {}]:
                call(q, 400)
            call('', 413, raw='a'*1025)
            call('', 400, raw='{"q":"hello","url":"test"}')
            point = {'lat':37.55488, 'lon':126.97098}
            for near in [None, [], False, {'lat':37}, dict(point, alt=0), dict(point, lat='37.555'),
                         dict(point, lon=False), dict(point, lon=132.01), dict(point, lat=32.99)]:
                call('', 400, raw=json.dumps({'q':'위치', 'near':near}))
            assert not Fixture.calls
            assert call('서울 카페', 200, 'http://veloster.local:8787')['items'] == [
                {'name':'카페', 'addr':'가상로 1', 'lon':127.2, 'lat':37.3}]
            for q in ['테스트로 12', '가상동 12-3', '재조회']:
                assert call(q, 200, 'http://192.168.43.25:8787')['items'] == [
                    {'name':'목적지', 'addr':'테스트로 12', 'lon':127.11, 'lat':37.01}]
            assert [Path(p).stem for p, q in Fixture.calls] == ['keyword','address','address','keyword','address']
            for q in ['거리검색', '테스트로 12']:
                assert call('', 200, raw=json.dumps({'q':q,'near':point}))['items']
            assert [Path(p).stem for p, q in Fixture.calls[-2:]] == ['keyword','address']
            for q, status in [('quota',429), ('auth',503), ('redirect',502)]:
                call(q, status)
            state = private/'search-counts.json'
            assert all(s not in state.read_text() for s in ['서울','거리검색','126.97','37.55'])
            assert len(list(private.iterdir())) == 2
            minute, _, day, _ = json.loads(state.read_text())
            state.write_text(json.dumps([minute,60,day,10000]))
            call('limited',429)
            assert len(Fixture.calls)==10
        finally:
            php.terminate()
            php.wait(5)
            upstream.shutdown()
    print('PASS Kakao place/address lookup, no key, CORS, quota, redirects, private metadata, no query retention')


if __name__ == '__main__':
    run()
