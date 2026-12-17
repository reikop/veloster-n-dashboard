"""Exercise the real HTTPS requests against an isolated WebDAV directory."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import ssl
import subprocess
import sys
import tempfile
import threading
import unittest
from unittest.mock import patch

from scripts import deploy_n_web as web


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def reply(self, code, data=b''):
        self.send_response(code)
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def handle_request(self):
        dav = self.path.startswith('/share/n-web/')
        prefix = '/share/n-web/' if dav else '/n-web/'
        auth = self.headers.get('Authorization')
        if not self.path.startswith(prefix) or (not dav and (auth or self.command != 'GET')):
            return self.reply(403)
        if dav and auth != 'Basic dXNlcjp0ZXN0':
            return self.reply(401)
        name = self.path[len(prefix):] or 'index.html'
        server = self.server
        files = server.files
        if self.command == 'GET':
            if not dav and name.split('?')[0].endswith(('.bin', '.txt')):
                if '?v=' not in name:
                    return self.reply(200, b'stale binary')
                name = name.split('?')[0]
            if not dav and name.startswith('sw.js?v='):
                server.worker_requests.append(name)
                name = 'sw.js'
            elif not dav and name == 'sw.js':
                return self.reply(200, b'stale unversioned script')
            if name not in files:
                return self.reply(404)
            if not dav and server.bad_public == name:
                return self.reply(200, b'wrong site')
            if server.corrupt_upload and name.endswith('.tmp'):
                return self.reply(200, b'bad')
            return self.reply(200, files[name])
        server.writes.append((self.command, name))
        if self.command == 'PUT':
            if not name.endswith('.tmp') or self.headers.get('If-None-Match') != '*' or name in files:
                return self.reply(409)
            files[name] = self.rfile.read(int(self.headers['Content-Length']))
            return self.reply(201)
        if self.command == 'DELETE':
            files.pop(name, None)
            return self.reply(204)
        if self.command == 'MOVE':
            target = self.headers['Destination']
            if not target.startswith(server.prefix) or not name.endswith('.tmp'):
                return self.reply(403)
            dest = target[len(server.prefix):]
            if dest not in web.FILES or (dest in files and self.headers['Overwrite'] != 'T'):
                return self.reply(409)
            server.moves.append(dest)
            files[dest] = files.pop(name)
            if dest == server.lost_reply:
                server.lost_reply = None
                return self.reply(502)
            return self.reply(201)
        return self.reply(405)

    do_GET = do_PUT = do_MOVE = do_DELETE = handle_request


class WebDAVTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        temp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(temp.cleanup)
        root = Path(temp.name)
        cert, key = root / 'cert.pem', root / 'key.pem'
        conf = root / 'openssl.cnf'
        conf.write_text('[req]\ndistinguished_name=dn\nx509_extensions=ext\n[dn]\n'
                        '[ext]\nsubjectAltName=IP:127.0.0.1\nbasicConstraints=CA:TRUE\n')
        subprocess.run(['openssl', 'req', '-x509', '-newkey', 'rsa:2048', '-nodes', '-days', '1',
                        '-subj', '/CN=localhost', '-config', conf,
                        '-keyout', key, '-out', cert], check=True, capture_output=True)
        server = cls.server = ThreadingHTTPServer(('127.0.0.1', 0), Handler)
        tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        tls.load_cert_chain(cert, key)
        server.socket = tls.wrap_socket(server.socket, server_side=True)
        cls.addClassCleanup(server.server_close)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        cls.addClassCleanup(server.shutdown)
        origin = 'https://127.0.0.1:' + str(server.server_port)
        server.prefix = origin + '/share/n-web/'
        cls.dav = web.Endpoint(server.prefix, 'user', 'test')
        cls.public = web.Endpoint(origin + '/n-web/')
        cls.cert = str(cert)
        subprocess.run([sys.executable, web.ROOT / 'webapp/pwa.py', '--out', root], check=True)
        cls.folder = root / 'n-web'
        cls.build = web.load_build(cls.folder)

    def setUp(self):
        env = patch.object(ssl, 'create_default_context', return_value=ssl.create_default_context(cafile=self.cert))
        env.start()
        self.addCleanup(env.stop)
        s = self.server
        s.moves, s.writes, s.worker_requests = [], [], []
        s.bad_public = s.lost_reply = None
        s.corrupt_upload = False
        self.original = dict(self.build)
        self.original.update({'index.html': b"<html data-installable>register('./sw.js?v=1234567890123456')", 'sw.js': b'old',
                              'backup.php': b'private', 'search.php': b'private', 'vehicle.php': b'private'})
        del self.original['car-art.bin']
        s.files = self.original.copy()

    def run_deploy(self, publish=True):
        web.deploy(self.build, self.dav, self.public, publish)

    def test_readonly_then_publish_then_no_changes(self):
        self.run_deploy(False)
        self.assertFalse(self.server.writes)
        self.run_deploy()
        self.assertEqual(self.server.moves, ['car-art.bin', 'index.html', 'sw.js'])
        self.assertEqual(self.server.worker_requests[0], 'sw.js?v=1234567890123456')
        self.assertNotEqual(self.server.worker_requests[-1], self.server.worker_requests[0])
        self.assertEqual(self.server.files, {**self.original, **self.build})
        self.server.writes.clear()
        self.run_deploy()
        self.assertFalse(self.server.writes)

    def test_rollback_partial_move_lost_reply(self):
        self.server.lost_reply = 'index.html'
        with self.assertRaisesRegex(web.DeployError, '502'):
            self.run_deploy()
        self.assertEqual(self.server.files, self.original)

    def test_rollback_wrong_public_bytes(self):
        self.server.bad_public = 'car-art.bin'
        with self.assertRaisesRegex(web.DeployError, 'verification failed'):
            self.run_deploy()
        self.assertEqual(self.server.files, self.original)

    def test_corrupt_upload_never_activated(self):
        self.server.corrupt_upload = True
        with self.assertRaisesRegex(web.DeployError, 'Uploaded bytes'):
            self.run_deploy()
        self.assertEqual(self.server.files, self.original)
        self.assertFalse(self.server.moves)

    def test_wrong_folder_and_access(self):
        for url in ['http://example.com/n-web/', 'https://example.com/', 'https://example.com/web/',
                    'https://user:pw@example.com/n-web/', 'https://example.com/%2e%2e/n-web/']:
            with self.assertRaises(web.DeployError):
                web.Endpoint(url, 'user', 'test')
        with self.assertRaisesRegex(web.DeployError, '401'):
            web.Endpoint(self.server.prefix, 'user', 'wrong').read('index.html')
        self.server.bad_public = 'index.html'
        with self.assertRaisesRegex(web.DeployError, 'does not match'):
            self.run_deploy()
        self.assertFalse(self.server.writes)

    def test_tampered_build(self):
        asset = self.folder / 'car-view.bin'
        self.addCleanup(asset.write_bytes, asset.read_bytes())
        asset.write_bytes(b'corrupt')
        with self.assertRaises(web.DeployError):
            web.load_build(self.folder)

    def test_incomplete_reader(self):
        asset = self.folder / 'paddle-2.bin'
        self.addCleanup(asset.write_bytes, asset.read_bytes())
        asset.write_bytes(b'broken model')
        with self.assertRaisesRegex(web.DeployError, 'Korean receipt reader'):
            web.load_build(self.folder)


if __name__ == '__main__':
    unittest.main()
