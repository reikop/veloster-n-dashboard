#!/usr/bin/env python3
"""Build, compare or publish the static N Drive app. No DAV directory mirroring."""
import argparse
import base64
import getpass
import hashlib
import http.client
import json
import os
from pathlib import Path
import re
import secrets
import ssl
import subprocess
import sys
import tempfile
from urllib.parse import quote, unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = 'https://reikop.io/n-web/'
REPO = 'reikop/veloster-n-dashboard'
KEYCHAIN = ['-s', 'io.reikop.n-web.deploy', '-a', 'n-web-deploy']
PACKS = tuple(f'paddle-{n}.bin' for n in range(1, 6))
FILES = (*PACKS, 'apple-touch-icon.png', 'n-web-48.png', 'n-web-192.png', 'n-web-512.png',
         'n-web.webmanifest', 'receipt-notices.txt', 'car-art.bin',
         'car-view.bin', 'index.html', 'sw.js')
LIMIT = 16 * 1024 * 1024


class DeployError(Exception):
    pass


def load_build(folder):
    """Only release known assets whose bytes match the generated offline worker."""
    data = {}
    for name in FILES:
        path = folder / name
        if path.is_symlink() or not path.is_file() or not 0 < path.stat().st_size <= LIMIT:
            raise DeployError('Missing or invalid build asset: ' + name)
        data[name] = path.read_bytes()
    pinned = json.loads((ROOT/'webapp/ocr/pack.json').read_text())
    digest = hashlib.sha256()
    for name in PACKS:
        digest.update(data[name])
    if digest.hexdigest() != pinned['hash']:
        raise DeployError('Invalid Korean receipt reader')
    expected = {name: hashlib.sha256(data[name]).hexdigest() for name in FILES[:-1]}
    manifest = re.search(rb'^const files=(\{[^\n]+\}),base=', data['sw.js'], re.M)
    if (not manifest or json.loads(manifest[1]) != expected or
            b'data-installable>' not in data['index.html'] or b'__PAN_SESSION__' in data['index.html']):
        raise DeployError('Invalid N Drive build or offline file hashes')
    return data


class Endpoint:
    def __init__(self, url, user=None, password=None):
        parsed = urlsplit(url)
        parts = unquote(parsed.path).strip('/').split('/')
        if (parsed.scheme != 'https' or not parsed.hostname or parsed.username is not None
                or parsed.query or parsed.fragment or parts[-1] != 'n-web'
                or any(part in ('', '.', '..') or '\\' in part for part in parts)):
            raise DeployError('Use a full HTTPS URL ending in /n-web/ without credentials or query')
        self.host, self.port = parsed.hostname, parsed.port
        self.prefix = '/' + quote('/'.join(parts), safe='/') + '/'
        self.base = 'https://' + parsed.netloc + self.prefix
        # Request the same unmodified static response as the offline worker.
        self.headers = {'Cache-Control': 'no-cache', 'Accept-Encoding': 'identity',
                        'Accept': '*/*', 'User-Agent': 'N-Web-Deploy/1.0'}
        if user is not None:
            if not user or ':' in user or not password:
                raise DeployError('Missing or invalid WebDAV account')
            token = base64.b64encode((user + ':' + password).encode()).decode('ascii')
            self.headers['Authorization'] = 'Basic ' + token

    def request(self, method, name, body=None, headers=None, success=(200,)):
        # No redirect handling. Never send DAV credentials to the public site.
        connection = http.client.HTTPSConnection(self.host, self.port, timeout=35,
                                                 context=ssl.create_default_context())
        try:
            connection.request(method, self.prefix + name, body, {**self.headers, **(headers or {})})
            response = connection.getresponse()
            if response.status not in success:
                raise DeployError(f'{method} {name}: HTTP {response.status}')
            data = response.read(LIMIT + 1)
            if len(data) > LIMIT:
                raise DeployError('Oversize response: ' + name)
            return None if response.status == 404 else data
        finally:
            connection.close()

    def read(self, name):
        return self.request('GET', name, success=(200, 404))

    def remove(self, name):
        self.request('DELETE', name, success=(200, 204, 404))

    def stage(self, data):
        temp = 'nweb-' + secrets.token_hex(16) + '.tmp'
        self.request('PUT', temp, data, {'If-None-Match': '*', 'Content-Type': 'application/octet-stream'},
                     success=(200, 201, 204))
        try:
            if self.read(temp) != data:
                raise DeployError('Uploaded bytes differ from build')
        except BaseException:
            self.remove(temp)
            raise
        return temp

    def move(self, temp, name, replace):
        self.request('MOVE', temp, headers={'Destination': self.base + name,
                     'Overwrite': 'T' if replace else 'F'}, success=(200, 201, 204))


def public_name(name, files):
    # Match the exact registration URL. Unversioned sw.js can be cached for hours.
    if name.endswith(('.bin', '.txt')):
        return name + '?v=' + hashlib.sha256(files[name]).hexdigest()[:16]
    if name == 'sw.js':
        match = re.search(rb"register\('\./sw\.js\?v=([a-f0-9]{16})'", files['index.html'])
        if match:
            return name + '?v=' + match[1].decode('ascii')
    return name


def deploy(files, dav, public, publish):
    original = {name: dav.read(name) for name in FILES}
    if not original['index.html'] or b'data-installable>' not in original['index.html']:
        raise DeployError('This path does not contain the existing N Drive site')
    for name in ('index.html', 'sw.js'):
        if not original[name] or original[name] != public.read(public_name(name, original)):
            raise DeployError('WebDAV folder does not match public N Drive: ' + name)
    changes = [name for name in FILES if original[name] != files[name]]
    print('Changed assets:', ', '.join(changes) or 'none')
    if not publish:
        print('Read-only check complete. No uploads.')
        return
    staged, attempted = {}, []
    try:
        # Stage and read back all changes first. Make the new worker visible last.
        for name in changes:
            staged[name] = dav.stage(files[name])
        for name in changes:
            if dav.read(name) != original[name]:
                raise DeployError('Concurrent edit: ' + name)
            attempted.append(name)
            dav.move(staged[name], name, original[name] is not None)
            del staged[name]
        for name in FILES:
            if public.read(public_name(name, files)) != files[name]:
                raise DeployError('Public verification failed: ' + name)
        if public.read('') != files['index.html']:
            raise DeployError('Public app URL did not return the new build')
        print('Verified', len(FILES), 'static assets and the app entry point.')
    except BaseException:
        failed = []
        for name in reversed(attempted):
            try:
                current = dav.read(name)
                if current == original[name]:
                    continue
                if current != files[name]:
                    raise DeployError('Concurrent edit')
                if original[name] is None:
                    dav.remove(name)
                else:
                    staged[name] = dav.stage(original[name])
                    dav.move(staged[name], name, True)
                    del staged[name]
                if dav.read(name) != original[name]:
                    raise DeployError('Rollback mismatch')
            except Exception:
                failed.append(name)
        if failed:
            raise DeployError('Check rollback manually: ' + ', '.join(failed)) from None
        if attempted:
            print('Previous WebDAV assets restored.')
        raise
    finally:
        for temp in staged.values():
            try:
                dav.remove(temp)
            except Exception:
                print('Check temporary file:', temp, file=sys.stderr)


def credentials(setup):
    if setup:
        if not sys.stdin.isatty() or sys.platform != 'darwin':
            raise DeployError('Run --setup interactively in a Mac terminal')
        return dict(url=input('N Drive WebDAV URL (https://…/n-web/): ').strip(),
                    user=input('WebDAV user: ').strip(), password=getpass.getpass('WebDAV password: '))
    raw = os.getenv('N_WEB_DAV')
    if not raw and sys.platform == 'darwin' and not os.getenv('CI'):
        raw = subprocess.run(['security', 'find-generic-password', *KEYCHAIN, '-w'],
                             capture_output=True, text=True).stdout
    if not raw:
        raise DeployError('Set N_WEB_DAV or use --setup on your Mac')
    value = json.loads(raw)
    if not isinstance(value, dict) or set(value) != {'url', 'user', 'password'} or not all(
            isinstance(v, str) and v for v in value.values()):
        raise DeployError('Invalid N_WEB_DAV configuration')
    return value


def save(config, github):
    # Pass secrets via stdin only. Do not put them in shell history, files or argv.
    data = json.dumps(config, separators=(',', ':')).encode()
    cmd = ' '.join(['add-generic-password', *KEYCHAIN, '-U', '-X', data.hex()])
    subprocess.run(['security', '-i'], input=(cmd + '\n').encode(), capture_output=True, check=True)
    if credentials(False) != config:
        raise DeployError('Could not verify the saved Keychain item')
    print('Saved in macOS Keychain.')
    if github:
        subprocess.run(['gh', 'secret', 'set', 'N_WEB_DAV', '--repo', REPO], input=data, check=True)
        print('Configured GitHub Actions for release tags.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--site', type=Path, help='Already built n-web directory')
    group = parser.add_mutually_exclusive_group()
    group.add_argument('--publish', action='store_true', help='Upload changed static assets and verify')
    group.add_argument('--setup', action='store_true', help='Validate and save WebDAV login in macOS Keychain')
    parser.add_argument('--github', action='store_true', help='Also configure the release repository secret')
    args = parser.parse_args()
    if args.github and not args.setup:
        parser.error('--github requires --setup')
    if args.setup and (os.getenv('N_WEB_DAV') or os.getenv('CI')):
        parser.error('Set up from a local terminal without N_WEB_DAV or CI set')
    config = credentials(args.setup)
    with tempfile.TemporaryDirectory() as tmp:
        if not args.site:
            subprocess.run([sys.executable, ROOT / 'webapp/pwa.py', '--out', tmp], check=True)
        deploy(load_build(args.site or Path(tmp) / 'n-web'), Endpoint(**config),
               Endpoint(PUBLIC), args.publish)
    if args.setup:
        save(config, args.github)


if __name__ == '__main__':
    try:
        main()
    except DeployError as error:
        sys.exit(str(error))
    except (ValueError, OSError, subprocess.CalledProcessError, http.client.HTTPException) as error:
        sys.exit('N Drive deployment failed: ' + type(error).__name__)
