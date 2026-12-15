# N Drive 정적 파일 배포

홈 화면 앱은 [N Drive](https://reikop.io/n-web/)에서 설치합니다. 계기판 APK와 설치용 앱은 같은 버전의 소스로 빌드합니다. 휴대폰 앱만 갱신해도 기존 내비 APK에는 자동 연결 기능이 생기지 않습니다.

## 맥에서 처음 등록하기

1. WebDAV에서 기존 사이트의 `n-web` 폴더에만 파일 읽기·쓰기·이름 변경·삭제 권한이 있는 배포 전용 계정을 준비합니다. 관리자 계정과 개인 계정은 사용하지 마세요. 이 도구는 정적 파일만 다루지만 계정 권한은 NAS에서 제한해야 합니다. 인증서 검증이 가능한 HTTPS 주소를 사용합니다.
2. 공개 저장소 루트에서 아래 명령을 실행합니다. WebDAV 전체 URL에는 포트와 공유 폴더 이름을 포함합니다. URL은 `/n-web/`으로 끝나야 합니다. 비밀번호는 터미널에 표시되지 않습니다.

```sh
python3 scripts/deploy_n_web.py --setup --github
```

기존 사이트의 첫 화면과 앱이 등록하는 서비스 워커를 WebDAV 파일과 비교한 다음 맥 키체인에 저장합니다. `--github`를 지정하면 GitHub CLI로 `reikop/veloster-n-dashboard` 저장소의 Actions 비밀값 `N_WEB_DAV`도 등록하거나 교체합니다. 맥에서만 쓸 때는 `--github`를 생략하세요. 비밀번호를 교체할 때도 같은 명령을 사용합니다. 접속 정보나 키 파일을 소스에 추가하지 마세요.

## 확인과 게시

처음 빌드할 때와 인식 모델을 바꿀 때는 Node 24로 다음 두 명령을 실행합니다. CI와 릴리스 작업에도 이 단계가 있습니다.

```sh
npm ci --prefix webapp/ocr --ignore-scripts --no-audit --no-fund
python3 webapp/ocr/package_reader.py --download
```

설치용 앱에는 `build/receipt/pack.gz`의 검증된 데이터를 `paddle-1.bin`부터 `paddle-5.bin`까지 나누어 넣습니다. 다섯 파일과 나머지 앱을 한 번에 설치합니다. 배포 전 합친 해시를 `webapp/ocr/pack.json`과 대조합니다. 스마트폰의 서비스 워커는 파일별 해시를 확인하고, 화면만 바뀌면 저장해 둔 모델을 재사용합니다. 웹 주소별 저장소가 다르므로 내비 주소에서 별도로 저장한 기록은 유지됩니다.

```sh
# 실제 NAS에 쓰지 않고 업로드, 캐시, 실패 복구 과정을 로컬 HTTPS 서버에서 시험
python3 -m unittest discover -s tests -p 'test_n_web_deploy.py' -v

# 현재 소스로 빌드하고 변경 파일만 표시
python3 scripts/deploy_n_web.py

# 현재 소스로 빌드하고 운영 사이트에 적용
python3 scripts/deploy_n_web.py --publish

# 릴리스 빌드에서 이미 생성한 파일을 그대로 적용
python3 scripts/deploy_n_web.py --site build/release/pwa/n-web --publish
```

- 첫 화면과 등록된 워커가 운영 사이트와 다르면 업로드 전에 중지합니다. 대상은 코드에 명시된 정적 파일 16개입니다. 다른 파일은 삭제하거나 덮어쓰지 않습니다. 홈페이지, PHP 서비스, 데이터베이스, API 키와 APK는 대상에서 제외됩니다.
- 바뀐 파일은 임시 이름으로 업로드해 다시 읽어본 후 WebDAV의 `MOVE`로 교체합니다. 마지막 두 파일은 `index.html`과 `sw.js` 순서로 바꿉니다. 앱이 등록하는 버전별 워커 주소와 정적 파일 전체를 공개 HTTPS 주소에서 다시 확인합니다.
- 교체나 검증에 실패하면 해당 실행에서 바뀐 파일의 복원을 시도합니다. 다른 쪽에서 바꾼 파일은 덮어쓰지 않습니다. 프로세스 강제 종료나 연결 단절 시에는 복원이 끝나지 않을 수 있습니다. 복원 오류가 표시되면 파일 목록을 확인하고 직전 배포본을 대조하세요. 같은 시간에 맥과 Actions에서 동시에 게시하지 마세요.
- 설치한 앱은 열려 있는 이전 창을 닫고 다시 열면 갱신됩니다. 처음 한 번은 인터넷 연결이 필요합니다. 설정에서 **오프라인 준비 완료**를 확인하세요.

## 정식 릴리스

`scripts/build_release.sh`는 설치용 정적 파일과 `build/release/pwa/vn-web-pwa.zip`을 만듭니다. 정식 버전 태그를 푸시해 릴리스가 성공하면 `.github/workflows/release.yml`의 `deploy-n-web` 작업이 같은 빌드의 정적 파일을 내려받아 게시합니다. GitHub에서 최신 정식 태그인지 확인하고 배포 작업을 한 번에 하나씩 실행합니다. 테스트 프리릴리스와 PR, 일반 커밋에서는 운영 사이트를 변경하지 않습니다.

`N_WEB_DAV`가 없으면 경고를 남기고 게시를 건너뜁니다. 게시만 실패하면 이미 생성된 릴리스는 유지됩니다. 원인을 해결하고 Actions에서 실패한 배포 작업을 다시 실행하세요. 빌드 파일은 7일간 보관됩니다. 비밀값은 공개용 빌드 파일에 포함되지 않습니다.
