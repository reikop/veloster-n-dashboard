"""Check the embedded PAN server and generate the interactive HTML preview without a car."""
import argparse
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from webapp import home_assets, vehicle_assets

HERE = Path(__file__).resolve().parent
PUBLIC = HERE.parent


def check(dest, work):
    core = PUBLIC / 'shared/src/com/veloster/vehicle'
    common = [core / (s + '.java') for s in ['VehicleProfile', 'Telemetry', 'SpeedSource', 'EcoReadings', 'DriveModes', 'Fmt', 'ShiftGuide', 'DashboardPage']]
    server = [p for p in sorted((HERE/'src').glob('*.java')) if p.stem not in ('WebSession', 'NaviDestination', 'NaviSearch')]
    pan = PUBLIC / 'pan'
    transport = [pan / 'src' / (name + '.java') for name in (
        'DriveLoop', 'InstallOrder', 'InternetUsage', 'InternetRecovery', 'NetPlan', 'ApkDelta', 'ReleaseFile', 'ReleaseHttp',
        'ReleaseNotes')]
    verifier = PUBLIC / 'apps/hub/src/com/veloster/carplayhub/usb'
    transport += [verifier / 'UsbBundle.java', verifier / 'UsbUpdateKey.java']
    transport += sorted((pan / 'tests').glob('*.java'))
    page = work / 'index.html'
    for name, data in {**home_assets(), **vehicle_assets(PUBLIC)}.items():
        (work / name).write_bytes(data)
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', work, *common, *server, *transport, *sorted((HERE/'tests').glob('*.java'))],check=True)
    subprocess.run(['java', '-ea', '-cp', work, 'com.veloster.dashboard.Check', page],check=True)
    subprocess.run(['java', '-ea', '-cp', work, 'com.veloster.dashboard.AutoCheck'], check=True)
    subprocess.run(['java', '-ea', '-cp', work, 'com.veloster.dashboard.OtaCheck',
                    pan / 'tests/release-1.18.1-prefix.b64'], check=True)
    subprocess.run(['java', '-ea', '-cp', work, 'com.veloster.dashboard.NotesCheck'], check=True)
    if os.name == 'posix':
        subprocess.run([sys.executable, pan / 'tests/net_test.py', work], check=True)
    subprocess.run([sys.executable, HERE/'tests/loopback.py', work, work, page],check=True)
    subprocess.run([sys.executable, HERE/'tests/preview.py', dest/'vn-web-preview.html'],check=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, default=PUBLIC/'build/webapp')
    args = parser.parse_args()
    args.out.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory(dir=args.out) as work:
        check(args.out, Path(work))
