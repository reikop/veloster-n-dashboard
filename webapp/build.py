"""Check the embedded PAN server and generate the interactive HTML preview without a car."""
import argparse
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from webapp import bundle

HERE = Path(__file__).resolve().parent
PUBLIC = HERE.parent


def check(dest, work):
    core = PUBLIC / 'shared/src/com/veloster/vehicle'
    common = [core / (s + '.java') for s in ['VehicleProfile', 'Telemetry', 'DriveModes', 'Fmt', 'ShiftGuide', 'DashboardPage']]
    server = [p for p in sorted((HERE/'src').glob('*.java')) if p.stem not in ('WebSession', 'NaviDestination')]
    page = work / 'index.html'
    page.write_text(bundle(PUBLIC))
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', work, *common, *server, *sorted((HERE/'tests').glob('*.java'))],check=True)
    subprocess.run(['java', '-ea', '-cp', work, 'com.veloster.dashboard.Check', page],check=True)
    subprocess.run([sys.executable, HERE/'tests/loopback.py', work, work, page],check=True)
    subprocess.run([sys.executable, HERE/'tests/preview.py', dest/'vn-web-preview.html'],check=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, default=PUBLIC/'build/webapp')
    args = parser.parse_args()
    args.out.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory(dir=args.out) as work:
        check(args.out, Path(work))
