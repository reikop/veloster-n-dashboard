# Neon Drive / 네온 드라이브

N 계기판의 `네온 드라이브` 화면 소스입니다. 따로 설치하는 단독 앱은 없습니다(2026-11-29 단독 앱 매니페스트·실행 화면·빌드 대상 삭제). 계기판 빌드(`scripts/build.py dashboard`)가 이 폴더의 소스를 함께 넣습니다.

80년대 네온 시티팝 분위기의 직선 고속도로를 달리는 스크린세이버형 화면입니다. 게임이 아니며, 화면 속 벨로스터 N이 실제 차량의 **가속페달·브레이크·좌우 방향지시등·비상등·조향**과 속도를 따라 움직입니다. 핸들을 돌리면 도로가 그쪽으로 휘고(주행 중) 차체가 기웁니다.

- 입력: 계기판과 같은 수신 전용 `hscan_mux` 소켓만 사용합니다. OEM `automotive` 라이브러리, 진단 요청, 소켓 쓰기가 없습니다. `jsn_kr` 내비가 아니면 소켓을 열지 않고 데모를 재생합니다. 빌드 번호가 `250902`가 아니어도 소켓은 열며, 수신 형식이 다르면 값을 버리고 `NO SIGNAL`로 남습니다(데모 모드 끄기는 항상 됩니다).
- 신호: CLU11 속도, EMS12 페달·브레이크 스위치, ESP12 제동 압력, SAS11 조향각, CGW1 방향지시등·비상등 스위치·하향등. 바이트/비트 배치는 `src/com/veloster/neondrive/DriveSignals.java` 주석에 있습니다.
- 조작: 탭=HUD·돌아가기 버튼 표시, 1.2초 길게 누르기=데모 강제 켜기/끄기, 뒤로=이전 계기판 화면.
- 빌드: 계기판에 포함(`python3 scripts/build.py dashboard ...`). 테스트: `python3 scripts/test.py`(`tests/NeonDriveTest.java`). 미리보기: `tests/neondrive-preview/`의 Java2D 대역으로 실제 렌더러를 PNG/GIF로 그립니다.

확인 범위: 호스트 테스트와 에뮬레이터 실행. 실차에서는 계기판 화면으로 깜빡이 동작을 사용자가 확인했습니다. 기존 캡처에는 방향지시등을 켠 구간이 없어 깜빡이 비트 해석과 조향 좌/우 방향은 실차에서 확인이 필요합니다.

## 차 스프라이트

`art/veloster-n-sheet-qwen.png`는 Higgsfield API(Qwen Image 3)로 생성한 7방향 시트입니다(실제 사진이 아닌 AI 생성물). `art/SpriteForge.java`가 이를 공통 팔레트 도트 스프라이트 `res/drawable-nodpi/car_sprites.png`와 좌표 소스 `src/.../CarSprite.java`로 변환합니다.

```sh
java apps/neondrive/art/SpriteForge.java apps/neondrive/art/veloster-n-sheet-qwen.png \
  apps/neondrive/res/drawable-nodpi/car_sprites.png apps/neondrive/src/com/veloster/neondrive/CarSprite.java 0.32 32
```
