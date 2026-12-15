"""Read just the owner's one-way verifier via USB after the first Bluetooth backup link."""
import argparse
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET


def enroll(adb, serial, folder):
    result = subprocess.run([adb, '-s', serial, 'shell', 'run-as', 'com.veloster.dashboard',
                             'cat', 'shared_prefs/nweb_vault_verifier.xml'],
                            check=True, capture_output=True, timeout=15)
    try:
        value = ET.fromstring(result.stdout).findtext("./string[@name='verifier']")
    except ET.ParseError:
        value = None
    if not value or not re.fullmatch('[0-9a-f]{64}', value):
        raise ValueError('Check USB access and enable N Drive backup on the selected tethered phone while parked')
    folder.mkdir(mode=0o700, parents=True, exist_ok=True)
    target = folder / 'owner.sha256'
    if target.exists() and target.read_text().strip() == value:
        return target
    with target.open('x') as out:
        out.write(value + '\n')
    return target


if __name__ == '__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--adb',default='adb')
    p.add_argument('--serial',required=True)
    p.add_argument('--folder',type=Path,default=Path.home()/'.local/share/n-web-private')
    args=p.parse_args()
    print(enroll(args.adb,args.serial,args.folder))
