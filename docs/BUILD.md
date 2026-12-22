# 공개 소스 빌드와 테스트

[Documentation / 문서 안내](README.md) · [Status / 확인 범위](STATUS.md)

## 설치 파일과 빌드 결과 구분

설치할 파일은 [정식 릴리스](https://github.com/reikop/veloster-n-dashboard/releases/latest)에서 받으세요. 저장소의 `apks/`에는 과거 버전이 있습니다. 아래 공개 빌더는 **서명 전 APK**를 만들며 차량에 연결하지 않습니다.

새 코드를 실제 차량에 설치하려면 해당 기기가 허용하는 서명과 Android 4.2 호환 V1 서명 형식이 필요합니다. 아무 로컬 키로 서명하면 되는 것으로 확인하지 않았습니다. 기존 설치본 업데이트에는 서명 일치도 필요합니다. 이 배포에는 키 발급·OTA 서명·차량 신뢰정책 변경 기능이 없습니다.

## 준비물

- Python 3.9 이상과 JDK 17 (`java`, 같은 디렉터리의 `javac`).
- 외부 Android SDK `android.jar` API 16 또는 17. 공개 준비 검증은 기존 API 16 JAR로 컴파일하고 min/target SDK는 17로 지정했습니다.
- AAPT2 실행 파일과 D8가 포함된 R8 JAR. 도구는 사용자 설치 경로를 인자로 전달하며 이 폴더에 배포하지 않습니다.

소스는 Java 7 언어/클래스 수준으로 컴파일하고 D8 `--min-api 17`을 사용합니다. 제조사 API 선언은 별도 클래스 디렉터리에 컴파일해 javac의 classpath에만 넣고, 앱 DEX에 패키징하지 않습니다. 실제 실행에는 차량의 OEM `automotive` 라이브러리가 필요합니다.

계기판 빌드는 `pan/src`와 내 앱의 USB 검증·설치 클래스, [API 17용 HTTPS 모듈과 인증서](../pan/README.md)를 포함합니다. 빌드 시 보관한 바이너리와 인증서의 SHA256 및 완성 APK의 구성 요소를 검사합니다. 네이티브 모듈 자체의 컴파일은 이 빌드에 포함되지 않습니다.

### DF게이지 리소스 갱신

계기판 빌드는 저장소의 `apps/dashboard/assets/racer/`를 그대로 사용합니다. [N Drive](../webapp/README.md)의 문자판이나 세레모니를 수정한 경우에만 Chrome과 Node.js의 `playwright-core`를 준비한 뒤 저장소 루트에서 `node scripts/bake_racer.cjs`를 실행합니다. 이 스크립트는 로컬 미리보기에서 바늘을 제외한 문자판 102장과 오프닝·엔딩 6종의 동작 데이터를 추출합니다. 생성된 WebP와 `motion.bin`도 함께 커밋합니다. 내비에서는 Android Canvas로 실시간 바늘과 표시등을 그립니다.

## 호스트 테스트

```sh
python3 webapp/build.py
python3 scripts/test.py --java /path/to/jdk17/bin/java
python3 -m unittest discover -s tests -p 'test_*.py'
python3 scripts/verify_release.py
```

테스트는 임시 폴더에서 컴파일하고 끝나면 삭제합니다. Telemetry 유효성·2초·30초·60초 이후 표시 유지와 실시간 계산 분리·TPMS·추가 신호·프레임 분할/오류 처리와 Bluetooth/무선 시험/재시작의 상태 정책을 검사합니다. 합성 입력만 사용하며 실차 로그, Android 실행 환경, ADB가 필요하지 않습니다. UI·실제 Bluetooth 하드웨어·실차 통신을 재현하는 테스트는 아닙니다.

## 빌드

공개 폴더에서 아래 `/path/to/...`를 본인의 도구 경로로 바꿉니다. 기존 출력 폴더는 덮어쓰지 않으므로 다시 빌드할 때 새 `--out`을 지정합니다.

```sh
python3 scripts/build.py dashboard \
  --java /path/to/jdk17/bin/java \
  --android-jar /path/to/android.jar \
  --aapt2 /path/to/aapt2 \
  --r8-jar /path/to/r8.jar \
  --out build/dashboard

python3 scripts/build.py hub \
  --java /path/to/jdk17/bin/java \
  --android-jar /path/to/android.jar \
  --aapt2 /path/to/aapt2 \
  --r8-jar /path/to/r8.jar \
  --out build/hub
```

결과는 각각 `dashboard-UNSIGNED.apk`, `hub-UNSIGNED.apk`입니다. APK의 리소스·DEX 구성은 확인하지만 ZIP 정렬과 서명은 수행하지 않습니다. 기존 배포본과 바이트 단위 재현을 보장하지 않습니다. 도구 버전·타임스탬프·서명 과정이 영향을 줍니다.

배포 APK는 API 17, DEX 035, V1/JAR 서명 형식입니다. V2 전용 서명은 Android 4.2에 맞지 않습니다. 서명 배경은 [AOSP 앱 서명 문서](https://source.android.com/docs/security/features/apksigning)를 참고하세요. 새 서명본의 설치 성공과 차량 동작은 별도 검증해야 합니다.

## 공개 폴더를 유지할 때

개인키, 원본 차량 로그/스크린샷, VIN·기기 일련번호·페어링 주소, 순정 APK/ODEX/펌웨어, 개인 백업은 추가하지 않습니다. `build/`, `private-backups/`, 키 확장자는 `.gitignore`에 제외되어 있습니다. 새 바이너리를 배포하면 `release.json`, `SHA256SUMS`, `VALIDATION.json`과 확인 범위를 함께 갱신합니다.

## 실행 바로가기와 선택형 메뉴 도구

두 앱과 모든 설치기는 같은 릴리스 버전을 사용합니다. v1.20.6의 버전 코드는 N 계기판 59, 내 앱 45입니다. 계기판은 [블루투스 인터넷과 앱 업데이트](../pan/README.md)에 필요한 HTTPS 모듈을 포함합니다.

[단일 설치 명령](INSTALL.md)은 Python 표준 라이브러리와 ADB만 사용합니다. 빌드 도구나 키가 필요하지 않습니다. [선택형 OEM 메뉴 재구성](MENU_ENTRY_ko.md)에만 별도 JDK·Androguard·smali·개인 원본이 필요합니다. 관련 소스는 `menu-entry/`와 `scripts/build_menu_entry.py`이며, 외부 키를 받아 해당 로컬 메뉴 APK를 서명하는 경로입니다. OEM 코드가 포함된 생성물을 공개하지 않습니다.

다국어 문자열은 `translations/en.json`, `ko.json`을 수정하고 `python3 scripts/generate_translations.py`로 Java 카탈로그를 갱신합니다. 빌더는 카탈로그 일치 여부를 검사하고 `res/values`, `res/values-ko`의 앱 이름 리소스도 컴파일합니다.

## Removed experiments / 정리된 실험

The AVRCP Cover Art and SystemUI experiment sources, and the wireless CarPlay, USB Wi-Fi, app-update and HTTPS module previews, were removed from this repository (2026-11-24); they were never part of the released APKs.

앨범아트(AVRCP)·SystemUI 실험 소스와 무선 CarPlay·USB Wi-Fi·앱 업데이트·HTTPS 모듈 미리보기를 이 저장소에서 삭제했습니다(2026-11-24). 배포 APK에는 포함된 적이 없습니다.

<a id="offline-oem-system-experiments--오프라인-시스템-수정본"></a>
<a id="native-transport-and-private-trial-apks--native-전송부와-비공개-시험-apk"></a>

`SOURCE_SHA256SUMS`, `SHA256SUMS` and `VALIDATION.json` remain earlier build/distribution snapshots.

## 릴리스 빌드 (GitHub Actions)

릴리스는 GitHub Actions가 소스에서 만듭니다. 손으로 APK를 빌드해 올리지 않습니다.

- **CI (`.github/workflows/ci.yml`)**: main에 올리거나 PR을 열 때마다 버전 일치(`scripts/check_versions.py`), 번역, 호스트 시험, 두 앱 빌드(서명 전)를 돌립니다.
- **릴리스 (`.github/workflows/release.yml`)**: 소스의 버전과 같은 태그 `vMAJOR.MINOR.PATCH`를 올리면 두 앱을 AOSP 플랫폼 테스트 키로 서명하고, 폰 설치 앱과 설치기 4종을 만들어 릴리스를 만듭니다. 수동 실행은 `test` 사전 배포를 갱신합니다. 비밀값: `INSTALLER_KEYSTORE_B64`, `INSTALLER_KEYSTORE_PASS`(폰 설치 앱 서명 키).
- **도구**: `scripts/ci_tools.sh`가 SDK 플랫폼 16 `android.jar`, R8 8.3.37, AOSP 플랫폼 테스트 키를 SHA-256으로 고정해 받습니다. 같은 일을 맥에서는 `scripts/build_release.sh`로 할 수 있습니다.
- **버전**: 두 앱 매니페스트의 versionName, `Flow.VERSION`, `install.ps1`, `설치.command`가 같은 MAJOR.MINOR.PATCH여야 합니다. 올릴 때는 이 다섯 곳과 두 앱의 versionCode를 함께 올립니다.
