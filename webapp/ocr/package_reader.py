"""Prepare the optional Korean reader separately from the head unit and web preview."""
import argparse
import base64
import hashlib
import html
from pathlib import Path
import subprocess
import sys

HERE = Path(__file__).resolve().parent
APP = HERE.parents[1]
sys.path.insert(0, str(HERE.parent))
from webapp import ASSETS, reader_scripts

PADDLE = 'https://paddle-model-ecology.bj.bcebos.com/paddlex/official_inference_model/paddle3.0.0/'
MIRROR = 'https://reikop.io/n-web/'
ORT = 'https://raw.githubusercontent.com/microsoft/onnxruntime/v1.31.1/'
FILES = {
    'PP-OCRv5_mobile_det.tar': (PADDLE+'PP-OCRv5_mobile_det_onnx_infer.tar', '781056046c9ed77a15c94681605db6a0f62317c2e9cce6931c71da2478d4bc30'),
    'korean_PP-OCRv5_mobile_rec.tar': (PADDLE+'korean_PP-OCRv5_mobile_rec_onnx_infer.tar', '568ed8b43a260adc9f484d92105e425ea8cddf8ce16940c177bc12864cfb0eb0'),
    'ort-notices.txt': (ORT+'ThirdPartyNotices.txt', '143764b952fdb1a7c69ce653bfba74a7744d6a8a573bfb73e235fba356c83de3'),
    'ort-license.txt': (ORT+'LICENSE', '2f07c72751aed99790b8a4869cf2311df85a860b22ded05fa22803587a48922c'),
    'boost.txt': ('https://www.boost.org/LICENSE_1_0.txt', 'c9bff75738922193e67fa726fa225535870d2aa1059f91452c411736284ad566'),
    'jsbn.txt': ('https://raw.githubusercontent.com/andyperlitch/jsbn/master/LICENSE', 'e0e396530fd1624126e9a7e0df94811e4062e03baeccb07bc33c934b0fd93a85')
}


def build(out, download):
    out.mkdir(parents=True, exist_ok=True)
    for name, (url, digest) in FILES.items():
        dest = out / name
        if download and not dest.exists():
            # The model host refuses some CI runners; the hash pin makes the mirror equivalent.
            for source in [url] + ([MIRROR+'paddle-'+name] if url.startswith(PADDLE) else []):
                if subprocess.run(['curl', '-fsSL', '--proto', '=https', '--max-time', '120', '--retry', '2',
                                   '--max-filesize', '16000000', '-o', dest, source]).returncode == 0:
                    break
            else:
                raise RuntimeError('Download failed: '+name)
        if hashlib.sha256(dest.read_bytes()).hexdigest() != digest:
            raise ValueError('Unexpected OCR dependency '+name)
    subprocess.run(['node', HERE/'build.cjs', out], cwd=HERE, check=True)
    if ((out/'pack.json').read_bytes() != (HERE/'pack.json').read_bytes() or
            (out/'receipt-hash.js').read_bytes() != (APP/'third_party/receipt/receipt-hash.js').read_bytes()):
        raise ValueError('Recheck pinned runtime and verifier before distributing')
    modules = HERE/'node_modules'
    notices = [
        'PaddleOCR.js 0.4.2 and PaddlePaddle PP-OCRv5 mobile detection and Korean recognition models, Apache 2.0',
        'OpenCV.js 4.10.0-release.1, Apache 2.0. Modified Emscripten bindings to use static functions.',
        (modules/'@techstark/opencv-js/LICENSE').read_text(),
        (modules/'js-yaml/LICENSE').read_text(),
        'Clipper 6.4.2 copyright Angus Johnson 2010-2017. JavaScript translation by Timo.',
        *[(out/name).read_text() for name in FILES if name.endswith('.txt')]]
    (out/'paddle-notices.txt').write_text('\n'.join(notices), encoding='utf-8')
    css = (ASSETS/'phone.css').read_text()
    css = css[css.index('.scanPanel{'):css.index('#book #receiptSettings')]
    scripts = '<script>'+(ASSETS/'expenses.js').read_text()+'</script>'+reader_scripts(APP)
    page = (HERE/'offline.html').read_text().replace('__SCAN_CSS__', css).replace('__SCRIPTS__', scripts)
    page = page.replace('__NOTICES__', html.escape('\n'.join(notices), quote=False))
    page = page.replace('__PACK__', base64.b64encode((out/'pack.gz').read_bytes()).decode())
    (out/'vn-receipt-ko.html').write_text(page)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, default=APP/'build/receipt')
    parser.add_argument('--download', action='store_true', help='Fetch missing build inputs and verify digests')
    args = parser.parse_args()
    build(args.out.resolve(), args.download)
