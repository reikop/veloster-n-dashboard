"""Provision a single private backup slot. Never put the recovery file in a web root."""
import argparse
import hashlib
import hmac
import os
from pathlib import Path
import re
import secrets

def prepare(secret_file, output, directory, origin='https://reikop.io'):
    if not re.fullmatch(r'(?:/[\w.-]+)+', directory) or '..' in Path(directory).parts:
        raise ValueError('Use an absolute private directory outside the document root')
    if origin != 'https://reikop.io' and not re.fullmatch(r'http://127\.0\.0\.1:[0-9]{1,5}',origin):
        raise ValueError('Unsupported origin')
    output.mkdir(parents=True,exist_ok=True)
    source = Path(__file__).with_name('backup.php.in').read_text()
    source = source.replace('__ORIGIN__',origin).replace('__DIRECTORY__',directory)
    if secret_file is None:
        # Fail closed until the operator has enrolled one physically confirmed head unit.
        dest=output/'vehicle.php'
        dest.write_text(source.replace('__VERIFIER__', "trim((string)@file_get_contents('"+directory+"/owner.sha256', false, null, 0, 128))")
                        .replace('__DB__','vehicle.sqlite').replace('__VEHICLE__','true'))
        return dest
    if output.resolve() in secret_file.resolve().parents:
        raise ValueError('Recovery file cannot be under deployment output')
    if not secret_file.exists():
        secret_file.parent.mkdir(parents=True,mode=0o700,exist_ok=True)
        with os.fdopen(os.open(secret_file,os.O_CREAT|os.O_EXCL|os.O_WRONLY,0o600),'w') as file:
            file.write('NWEB1-'+secrets.token_hex(32)+'\n')
    if secret_file.is_symlink() or secret_file.stat().st_mode & 0o077:
        raise ValueError('Recovery file must be private')
    secret = secret_file.read_text().strip()
    if not re.fullmatch('NWEB1-[0-9a-f]{64}', secret):
        raise ValueError('Invalid recovery file')
    access = hmac.digest(bytes.fromhex(secret[6:]),b'nweb/v1/access','sha256').hex()
    dest = output/'backup.php'
    dest.write_text(source.replace('__VERIFIER__',"'"+hashlib.sha256(access.encode()).hexdigest()+"'")
                    .replace('__DB__','nweb.sqlite').replace('__VEHICLE__','false'))
    return dest

if __name__ == '__main__':
    p=argparse.ArgumentParser(description=__doc__)
    mode=p.add_mutually_exclusive_group(required=True)
    mode.add_argument('--key',type=Path,help='Legacy file-based vault')
    mode.add_argument('--vehicle',action='store_true',help='Paired phone selected for Bluetooth tethering')
    p.add_argument('--output',type=Path,required=True)
    p.add_argument('--directory',required=True)
    args=p.parse_args()
    print(prepare(args.key,args.output,args.directory))
