"""Run access checks against an ephemeral host listener. Never attach to a vehicle."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile
import time

HERE = Path(__file__).resolve().parent
with tempfile.TemporaryDirectory() as tmp:
    log = Path(tmp) / "fixture.log"
    with log.open("w") as out:
        process = subprocess.Popen(["java", "-ea", "-cp", os.pathsep.join(sys.argv[1:3]),
                                    "com.veloster.dashboard.Check", sys.argv[3], "--loopback"], stdout=out)
    try:
        for _ in range(100):
            if "http://127.0.0.1:" in log.read_text() or process.poll() is not None:
                break
            time.sleep(.05)
        subprocess.run([sys.executable, HERE / "access.py", log], check=True)
    finally:
        process.terminate()
        process.wait(timeout=5)
