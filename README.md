# Veloster N Dashboard — 독립 N 계기판

**한국어** | [English](README_en.md)

벨로스터 N 순정 내비게이션용 독립 계기판과 앱 실행 도우미 **내 앱**입니다. 한국어·영어를 지원하며 순정 N 모드와 별도로 설치합니다.

**[계기판 26종 가상 주행과 설치 안내 보기](https://reikop.github.io/veloster-n-dashboard/)**

[설치](#설치) · [호환성·확인 범위](docs/STATUS.md#한국어) · [문서](docs/README.md) · [보안·검증](SECURITY_ko.md)

[![CI](https://github.com/reikop/veloster-n-dashboard/actions/workflows/ci.yml/badge.svg)](https://github.com/reikop/veloster-n-dashboard/actions/workflows/ci.yml) [![CodeQL](https://github.com/reikop/veloster-n-dashboard/actions/workflows/codeql.yml/badge.svg)](https://github.com/reikop/veloster-n-dashboard/actions/workflows/codeql.yml)

N 계기판은 Bluetooth PAN 웹 공유와 앱 업데이트에 인터넷 권한을 사용합니다. 내 앱에는 인터넷 권한이 없습니다. [권한과 릴리스 검증](SECURITY_ko.md)

## v1.20.12 · 카세트 데크 7종과 카오디오 표시 39가지

[차량 업데이트](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.12) · [v1.20.12 변경 내역](docs/releases/v1.20.12.md) · [첫 설치 및 USB 도구](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10) · [v1.20.11](docs/releases/v1.20.11.md) · [v1.20.10 변경 내역](docs/releases/v1.20.10.md) · [v1.20.8](docs/releases/v1.20.8.md) · [v1.20.7](docs/releases/v1.20.7.md) · [v1.20.6](docs/releases/v1.20.6.md) · [v1.20.5](docs/releases/v1.20.5.md) · [v1.20.3](docs/releases/v1.20.3.md) · [v1.20.2](docs/releases/v1.20.2.md) · [v1.20.1](docs/releases/v1.20.1.md) · [v1.20.0](docs/releases/v1.20.0.md) · [v1.19.9](docs/releases/v1.19.9.md) · [v1.19.8](docs/releases/v1.19.8.md) · [v1.19.7](docs/releases/v1.19.7.md) · [v1.19.6](docs/releases/v1.19.6.md) · [v1.19.5](docs/releases/v1.19.5.md) · [v1.19.4](docs/releases/v1.19.4.md) · [v1.19.2 전체 변경 내역](docs/releases/v1.19.2.md) · [계기판 26개 보기](#화면) · [USB 업데이트](docs/USB_UPDATE.md#한국어)

- **전체 목록 → 오디오 → 17 카세트**에서 테이프나 덮개를 눌러 보세요. 기본 화면과 새 데크 6종을 오갑니다. 같은 앨범에서는 오토리버스 소리가 나고, 새 데크에서 앨범이 바뀌면 덮개가 열리며 테이프 교체음이 납니다.
- [26 카오디오](docs/CAR_AUDIO.md)의 표시창을 짧게 눌러 데크별 패턴을 고르세요. 6종을 합쳐 39가지입니다.
- 열린 화면의 **카세트** 또는 **카오디오** 탭을 다시 누르면 다음 데크가 열립니다. 두 화면은 마지막 선택을 따로 기억합니다.

**처음 설치할 때**는 [v1.20.10 설치기](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10) 하나로 두 앱을 설치하세요. 계기판을 열면 블루투스 패치, 휴대폰 인터넷 공유, OTA 업데이트를 차례로 안내합니다. 처음 설치했거나 **v1.19.3 이상**을 사용 중이라면 **휴대폰 아이콘 → 연결 설정 → 앱 업데이트**에서 v1.20.12를 받으세요. v1.20.0부터는 계기판 변경분을 먼저 받고 복원이 어려우면 전체 파일을 받습니다. 데이터 요금이 발생할 수 있습니다.

**휴대폰 아이콘 → 연결 설정**에서 페어링한 기기를 고르면 시동 시 블루투스 인터넷 연결과 복구를 시도합니다. 자동 연결을 끄거나 이번 연결의 계기판 인터넷 사용량 추정치를 볼 수 있습니다. 순정 블루투스는 인터넷 공유(PAN)가 꺼져 있어서, 같은 화면에서 차에 있는 순정 블루투스로 만드는 블루투스 패치를 설치하고 되돌릴 수 있습니다. [연결과 업데이트 안내](pan/README.md)

계기판 휴대폰 아이콘의 **N Drive QR**을 스캔하고 N Drive를 홈 화면에 추가하세요. **네비 · 게이지 · 서킷 · 차계부 · 설정** 다섯 탭에서 목적지를 전송하고, 계기판 9종을 보고, 주유 영수증을 휴대폰 안에서 읽고, 기록을 암호화해 백업할 수 있습니다.

휴대폰이 내비에 블루투스 테더링으로 연결돼 있으면 N Drive를 열 때 내비를 자동으로 찾아 WebRTC로 직접 연결합니다. Android Chrome은 처음 한 번 로컬 네트워크 접근 허용을 묻습니다. Android 휴대폰이 테더링 대역을 무작위로 고르면 계기판이 내부 주소를 알려 N Drive가 찾게 합니다([보내는 내용](SECURITY_ko.md)). [아이폰·안드로이드 등록 안내](webapp/README.md#install)와 [CSV·기록 이동·백업](webapp/README.md#records)을 참고하세요. 백업은 계기판에 선택한 휴대폰으로 테더링한 상태에서 동의하면 켜지며, 차대번호와 내비의 비밀값으로 만든 열쇠로 차마다 암호화해 보관합니다. 가입은 필요 없습니다.

![태블릿의 인제 스피디움 현재 위치, 랩 기록과 N CUSTOM 모의 화면](docs/images/nweb-laps.png)

**서킷**에서 6개 코스의 현위치와 최근 5랩, 베스트랩, 구간 기록을 봅니다. 지도를 누르면 최대 약 200m 앞의 코스가 보이고, 최대 횡G 줄을 누르면 직전 랩의 같은 코너와 비교할 수 있습니다.

| 전방 보기 | 코너별 최대 횡G | 전체 조망 |
| --- | --- | --- |
| ![전방 코스](docs/images/nweb-approach.png) | ![코너별 횡G 비교](docs/images/nweb-corner.png) | ![웹 계기판](docs/images/nweb-gauges.png) |

[N CUSTOM 화면](docs/images/nweb-custom.png)에서 사양별 9개 항목을 확인하고 조합을 한 화면에서 편집하고 N Drive에서 차에 적용할 수 있습니다. [웹앱 사용법](webapp/README.md) · [브라우저 미리보기 다운로드](https://github.com/reikop/veloster-n-dashboard/releases/download/v1.20.10/vn-web-preview.html) · [영수증 인식기 다운로드](https://github.com/reikop/veloster-n-dashboard/releases/download/v1.20.10/vn-receipt-ko.html)

한국형 택시 미터의 외관과 조작부를 다듬고 빈차·예약·휴무 표시등을 넣었습니다. 레트로 VFD의 기어 표시도 고쳤습니다.

| 음악 전용 플로팅 | 내 차 · 야외 서킷 |
| --- | --- |
| ![음악 창과 크기 조절 메뉴](docs/images/float-player-ko.png) | ![서킷 트랙의 벨로스터 N](docs/images/screens/ko/21-car3d.png) |

| F1 핸들 12종 | 내 앱 |
| --- | --- |
| ![N Carbon과 팀별 핸들 선택 화면](docs/images/f1-wheels-ko.png) | ![계기판 바로가기와 앱 목록](docs/images/my-apps-ko.png) |
| 하단 로고로 핸들을 고르고 작은 계기를 길게 눌러 표시할 값을 바꿉니다. | 왼쪽에서 계기판을 열고 오른쪽에서 자주 쓰는 앱과 도구를 고릅니다. [목록 편집 화면](docs/images/my-apps-editor-ko.png) |

### 내비 전체 화면 밝기

![내 앱에서 순정 설정과 상황별 밝기 선택](docs/images/my-apps-brightness-ko.png)

**내 앱 → 화면 밝기**에서 대낮 80, 낮에 미등 켬 55, 야간 30을 각각 10~100 사이로 조절하세요. 초기에는 순정 설정을 유지합니다. **상황별 밝기 → 적용**을 선택하면 내비의 수동 밝기 모드를 사용합니다. 내 앱을 닫아도 지도와 홈 등 모든 화면에 적용됩니다. 끄려면 **순정 설정**을 누르세요.

내비 시계와 서울 월별 일출·일몰표로 야간을 추정합니다. 낮에만 순정 조명 신호에 따라 밝기를 바꿉니다. GPS나 인터넷은 사용하지 않습니다. 미등 신호 방향과 시동 후 복원은 실차 확인 전입니다. [적용 조건과 복원 방법](docs/MY_APPS_ko.md#화면-밝기)

위 화면은 에뮬레이터에서 촬영했습니다. 주행 값과 음악 정보는 예시입니다.

- **주행 중 궁금한 값**은 N 에이펙스에서 코너·엔진·타이어별로 모아 봅니다. 드래그에서는 출발 후 12초간 속도와 RPM, 기어가 바뀐 시점을 비교합니다.
- **내 차**의 자동 카메라는 여섯 시점을 순회합니다. 레트로는 VFD를 포함해 9종이고, 카세트는 앨범 표지에 맞춰 테이프 색을 바꿉니다.
- **다른 앱 위에 띄우는 계기**와 **계기판 안의 내비 안내**를 원하는 위치로 옮길 수 있습니다. [플로팅 창과 바로가기 설정](docs/QUICK_ENTRY_ko.md#계기판의-플로팅-창)

<details>
<summary>이전 버전 실차 사진 보기</summary>

<img src="docs/images/dashboard-overview-in-car.jpg" alt="국내 벨로스터 N 순정 내비에서 실행한 N 계기판 전체조망" width="480">

차주가 촬영한 실차 화면입니다. 수신하지 못한 값은 `-`로 표시합니다. 위치·촬영기기 메타데이터를 제거했으며 사진 픽셀은 변경하지 않았습니다.

</details>

## 기능

| N 계기판 | 내 앱 |
| --- | --- |
| 26개 화면과 전환 애니메이션, N 에이펙스, F1 핸들 12종, 레트로 9종 | 계기판 카드, 한 페이지에 앱 4개, 목록 편집 |
| 내 차 3D, 한국 번호판 5종, 주행 연동 자동 카메라, 국내 서킷 6곳 랩 타이머 | 기본 앱과 도구, Bluetooth 페어링과 연결 점검 |
| 게이지·그래프 편집, 테마 20종, 즐겨찾기·순서·주행 모드 연동 | 기본형·가로형·소형 가장자리 버튼, 알림 바로가기 |
| RPM·온도·TPMS·TCS/ESC/ABS, 플로팅 창, 내비 안내, 미디어 제어 | 별 버튼 연결 상태, USB 업데이트 |
| 한·일 택시 요금, 기록실, 엔진음·변속음·과속 차임, 설정 백업, [글꼴](docs/FONTS.md) | 언어 선택, 엔지니어링 모드, USB 디버깅, 재시작 확인 |

플로팅 창·설정 백업·기록실·테마·화면 목록·레이스/람다/타코·소리·택시 지역 요금·차주용 설치기는 i30 PD 포팅 [sung9155/i30-pd-dashboard](https://github.com/sung9155/i30-pd-dashboard)(MIT)에서 가져와 벨로스터 N에 맞췄습니다. 차주용 설치 안내: [INSTALL.md](INSTALL.md).

Special thanks to Threads [@trigger.1997](https://www.threads.com/@trigger.1997).

지원 차량에서는 기본으로 공기압을 받은 후 차체 제어 모듈(BCM)에 타이어 온도를 조회합니다. 한 번도 받지 못하거나 무효로 확인된 값은 비워 둡니다. Bluetooth 앨범아트 수신·배기온·e-LSD는 미해결이며 무선 CarPlay는 지원하지 않습니다. 앱 업데이트를 설치하려면 사용자 확인이 필요합니다. [상세 한계](docs/LIMITATIONS.md)

## 화면

v1.20.12에는 화면 26개가 있습니다. 상단 바에서 즐겨찾기를 열고 점 9개 버튼으로 전체 목록을 봅니다. **설정 → 화면**에서 순서·즐겨찾기·숨김을 바꾸세요.

즐겨찾기 줄 위에 보이는 화면만 앱 시작과 주행 모드 자동 전환 때 열립니다. 즐겨찾기를 모두 숨기면 전체 목록에서 시작합니다. 줄 아래의 화면은 전체 목록에서 직접 열 때만 작동하며, 다른 화면으로 이동하거나 계기판을 나가면 임시 집계를 지웁니다. 저장한 설정과 기록실 기록은 유지됩니다.

**전체 목록 → 스타일 → 23 DF게이지**를 열면 검은 배경에 [게이지만 전체 화면](docs/images/screens/ko/24-racer.png)으로 나옵니다. 화면을 한 번 누르면 `+`와 `×`로 1~3개를 배치하거나 왼쪽 아래에서 전체 화면을 끝낼 수 있습니다. 게이지를 누르면 [미리보기와 설정](docs/images/screens/ko/24-racer-editor.png)이 열립니다. **스타일**에서 제품·조명·세레모니를 함께 바꾸고 **표시 항목**에서 각 게이지의 눈금을 선택하세요. 조명은 기본으로 내비의 주야간 설정을 따릅니다. 터보는 차량에서 계산한 양압만 표시합니다.

계기판과 플로팅 창은 새 신호가 1분간 없어도 마지막 정상 수치를 표시합니다. 수신이 멈추면 실제 상태와 다를 수 있습니다. 오류 신호나 연결 초기화 뒤에는 새 값을 기다립니다. 타이어 온도는 30초가 지나도, TCS·ESC·ABS 작동과 경고등은 2초가 지나도 마지막 상태를 유지합니다. 실시간 계산은 원래 수신 시각을 씁니다. **내 차**로 다시 켤 때 로딩에 멈추던 문제도 고쳤습니다.

대표 화면 26개는 **800×480 Android 에뮬레이터**와 앱의 호스트 렌더러로 확인했습니다. 카세트와 카오디오는 v1.20.12로 다시 그렸습니다. 전체 목록과 내 앱 홈은 구성이 같은 v1.20.11 캡처입니다. 주행·음악·순위는 예시 데이터이며 실차에서는 글꼴이 다를 수 있습니다.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/01-overview.png" alt="전체 조망" width="100%"><br><b>1. 전체 조망</b> · 모든 값 한눈에</td><td width="50%" valign="top"><img src="docs/images/screens/ko/02-f1.png" alt="F1" width="100%"><br><b>2. F1</b> · 페라리 배치 · 하단 로고를 눌러 핸들 선택</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/03-gauges.png" alt="게이지" width="100%"><br><b>3. 게이지</b> · 고른 값 게이지</td><td width="50%" valign="top"><img src="docs/images/screens/ko/04-graphs.png" alt="그래프" width="100%"><br><b>4. 그래프</b> · 시간 그래프</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/05-performance.png" alt="퍼포먼스" width="100%"><br><b>5. 퍼포먼스</b> · N 퍼포먼스 화면</td><td width="50%" valign="top"><img src="docs/images/screens/ko/06-taxi.png" alt="택시" width="100%"><br><b>6. 택시</b> · 한국형은 속도에 맞춰 말이 달립니다. <a href="docs/images/screens/ko/06-taxi-jp.png">일본형</a>으로 바꿔도 두 요금은 계속 계산됩니다.</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/07-records.png" alt="기록" width="100%"><br><b>7. 기록</b> · 가속 측정·최고값</td><td width="50%" valign="top"><img src="docs/images/screens/ko/08-race.png" alt="레이스" width="100%"><br><b>8. 레이스</b> · 변속 표시·공기압·G볼</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/09-lambda.png" alt="람다" width="100%"><br><b>9. 람다</b> · Λ RPM·속도계</td><td width="50%" valign="top"><img src="docs/images/screens/ko/10-tacho.png" alt="타코" width="100%"><br><b>10. 타코</b> · 원형 RPM·다운시프트</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/11-neon.png" alt="네온 드라이브" width="100%"><br><b>11. 네온 드라이브</b> · 도트 드라이브 화면</td><td width="50%" valign="top"><img src="docs/images/screens/ko/12-night.png" alt="나이트" width="100%"><br><b>12. 나이트</b> · 밤용 최소 화면</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/14-hud.png" alt="HUD" width="100%"><br><b>13. HUD</b> · 전투기 HUD</td><td width="50%" valign="top"><img src="docs/images/screens/ko/15-gcircle.png" alt="G 원" width="100%"><br><b>14. G 원</b> · 마찰원·G 꼬리</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/16-warp.png" alt="워프" width="100%"><br><b>15. 워프</b> · 우주선 워프</td><td width="50%" valign="top"><img src="docs/images/screens/ko/17-drag.png" alt="드래그" width="100%"><br><b>16. 드래그</b> · 출발등·0–100 km/h·RPM과 변속 기록</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/18-cassette.png" alt="카세트" width="100%"><br><b>17. 카세트</b> · 데크 7종과 앨범 표지, 오토리버스·교체음</td><td width="50%" valign="top"><img src="docs/images/screens/ko/19-show.png" alt="쇼" width="100%"><br><b>18. 쇼</b> · 출력 곡선·부스트·G 원</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/20-circuit.png" alt="서킷" width="100%"><br><b>19. 서킷</b> · 서킷 지도·랩 타임</td><td width="50%" valign="top"><img src="docs/images/screens/ko/21-car3d.png" alt="내 차" width="100%"><br><b>20. 내 차</b> · 3D 모델·램프·핸들 연동</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/21-car3d-doors.png" alt="내 차" width="100%"><br><b>20. 내 차</b> · 문·후드 열림(시험 버튼)</td><td width="50%" valign="top"><img src="docs/images/screens/ko/21-car3d-hatch.png" alt="내 차" width="100%"><br><b>20. 내 차</b> · 오른쪽 문 2개·트렁크 열림(시험 버튼)</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-1.png" alt="트윈 포드" width="100%"><br><b>21. 레트로</b> · 트윈 포드 (오른쪽을 누르면 다음, 왼쪽은 이전 스타일)</td><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-2.png" alt="그린 아크" width="100%"><br><b>21. 레트로</b> · 그린 아크</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-3.png" alt="곡선 타코" width="100%"><br><b>21. 레트로</b> · 곡선 타코</td><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-4.png" alt="LED 매트릭스" width="100%"><br><b>21. 레트로</b> · LED 매트릭스</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-5.png" alt="레인보우" width="100%"><br><b>21. 레트로</b> · 레인보우</td><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-6.png" alt="원근 도로" width="100%"><br><b>21. 레트로</b> · 원근 도로</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-7.png" alt="앰버 트리플" width="100%"><br><b>21. 레트로</b> · 앰버 트리플</td><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-8.png" alt="트윈 서클" width="100%"><br><b>21. 레트로</b> · 트윈 서클</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/22-retro-9.png" alt="VFD" width="100%"><br><b>21. 레트로</b> · VFD (첫 화면에서 왼쪽 터치)</td><td width="50%" valign="top"><img src="docs/images/screens/ko/23-apex-corner.png" alt="N 에이펙스 · 코너" width="100%"><br><b>22. N 에이펙스</b> · 코너</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/23-apex-engine.png" alt="N 에이펙스 · 엔진" width="100%"><br><b>22. N 에이펙스</b> · 엔진</td><td width="50%" valign="top"><img src="docs/images/screens/ko/23-apex-tyres.png" alt="N 에이펙스 · 타이어" width="100%"><br><b>22. N 에이펙스</b> · 타이어</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/24-racer.png" alt="DF게이지" width="100%"><br><b>23. DF게이지</b> · 게이지 1~3개를 전체 화면에 배치</td><td width="50%" valign="top"><img src="docs/images/screens/ko/24-racer-editor.png" alt="DF게이지" width="100%"><br><b>23. DF게이지</b> · 스타일·조명·세레모니 설정</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/25-eco.png" alt="ECO" width="100%"><br><b>24. ECO</b> · 평균 대비 연비와 주행 연료비</td><td width="50%" valign="top"><img src="docs/images/screens/ko/26-namp.png" alt="레트로오디오" width="100%"><br><b>25. 레트로오디오</b> · 음악 파형·스펙트럼, 재생 목록과 10밴드 EQ</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/car-audio/night-ko.png" alt="카오디오" width="100%"><br><b>26. 카오디오</b> · 6종, 표시 39가지와 순정 음량 조절</td><td width="50%" valign="top"><img src="docs/images/car-audio/menu-ko.png" alt="카오디오를 선택한 전체 목록" width="100%"><br><b>전체 목록 · 오디오 그룹</b></td></tr>
</table>

목록의 두 자리 번호는 화면 순서를 바꿔도 유지됩니다. **퍼포먼스**는 회전계와 속도계를 양옆에 표시합니다. **나이트**는 속도 둘레의 빛으로 회전수를 보여 줍니다. **레트로**는 1980년대 디지털 계기판 9종에 월넛과 황동, 스모크 글라스 등 스타일마다 다른 내장재를 조합했습니다. 본문 오른쪽을 누르면 다음 스타일로, 왼쪽을 누르면 이전 스타일로 바뀝니다.

### F1 핸들과 계기 편집

**F1**에서 하단 가운데의 **로고나 팀 이름**을 누르면 N Carbon과 2026년 F1 참가 팀 11종을 비교할 수 있습니다. 선택한 핸들은 다음 실행에도 유지됩니다. 핸들마다 큰 기어 표시의 위치가 다르고 상단의 변속등 15개가 녹색·빨간색·파란색 순서로 켜집니다. 핸들 위쪽의 **− / +** 버튼으로 목표 회전수를 100rpm씩 조절합니다. 아래쪽 양옆 버튼은 이전 곡과 다음 곡입니다. 왼쪽 아래의 곡 정보를 누르면 앨범 표지와 재생 시간이 펼쳐집니다.

팀마다 기본 항목과 배치가 다릅니다. 예를 들어 페라리는 오일·냉각수·흡기 온도, 메르세데스는 출력·토크와 배터리, 윌리엄스는 네 바퀴 공기압, 알핀은 G 궤적과 조향각을 보여 줍니다. 레드불의 TO TARGET은 목표 RPM까지 남은 회전수입니다. 팀에서 영감을 받아 이 차의 데이터에 맞게 구성했습니다. 출력·토크·부스트는 계산값입니다. [음악을 펼친 F1 화면](docs/images/f1-media-ko.png)

**표시 항목 변경**은 F1의 작은 정보 칸이나 게이지·그래프를 길게 눌러 시작합니다. 편집창에서 왼쪽 분류를 누르고 오른쪽 현재 값을 확인한 뒤 원하는 항목을 누릅니다. F1은 음악을 펼쳐도 같은 항목을 쓰고, 변경한 값은 핸들별로 저장합니다. **기본값으로 되돌리기**는 해당 칸만 복원합니다. 게이지는 원형·막대·숫자 미리보기를 비교하거나 다른 칸과 위치를 바꿀 수 있습니다. 전체 게이지 초기화에는 확인이 필요합니다.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/gauge-reading-ko.png" alt="항목별 현재 값 비교" width="100%"><br>항목별 현재 값 비교</td><td width="50%" valign="top"><img src="docs/images/gauge-style-ko.png" alt="원형·막대·숫자 미리보기" width="100%"><br>원형·막대·숫자 미리보기</td></tr>
</table>

### 드래그 출발과 기록

**드래그**에 들어가면 신호등이 위에서부터 두 개씩 소리 없이 켜졌다가 함께 꺼집니다. 속도 위의 변속등 15개는 **F1**에서 정한 목표 RPM에 가까워질수록 녹색·황색·적색 순으로 채워집니다. 주행 중 변속 시점이 되면 푸른빛으로 깜빡이며 **SHIFT ↑**가 표시됩니다.

하단 그래프는 출발 후 12초 동안 속도(하늘색, 왼쪽 눈금)와 RPM(황색, 오른쪽 눈금)을 기록합니다. 흰색 세로선은 새 기어 신호가 들어온 시점입니다. **1→2  2.81 s**는 출발 2.81초 후 1단에서 2단으로 바뀌었다는 뜻입니다. 변속 간격이 짧으면 표기를 줄입니다.

**드래그 → 측정 준비**를 누르면 매번 안전 안내가 나타납니다. 주변을 살펴본 뒤 **확인 후 준비**를 누르세요. **취소**나 뒤로가기로 닫으면 측정이 시작되지 않습니다. 정차 상태를 유지하면 황색등 세 개가 차례로 켜지며 짧은 소리가 한 번씩 납니다. 녹색등은 높고 긴 소리로, 부정 출발은 낮은 소리 두 번으로 알려 줍니다. **DRAG** 옆 스피커로 신호음만 끌 수 있습니다. 앱을 다시 열어도 설정이 유지됩니다. 음량은 **설정 → 사운드 → 효과음 볼륨**에서 조절합니다.

브레이크를 밟고 가속 페달에서 발을 뗀 채 1.5초간 정차하면 신호가 시작됩니다. 녹색 신호 후 브레이크를 놓고 **가속 페달을 밟은 순간**부터 시간을 잽니다. 반응 시간은 녹색 신호부터 가속 페달 입력까지입니다. 두 페달을 함께 밟았다면 가속 페달을 뗐다가 다시 밟아야 합니다. 브레이크를 놓기만 하거나 차가 구르면 측정이 시작되지 않습니다.

정차 후 **이번 기록 상세** 또는 하단 그래프를 누르면 12초 속도·RPM 그래프가 확대됩니다. 세로선은 변속 시점입니다. 오른쪽 막대는 변속 전(주황색)과 변속 후(민트색) RPM을 같은 눈금으로 보여 줍니다. 변속이 세 번 이상이면 화살표로 두 건씩 넘겨 보세요. 순위표의 저장 기록은 구간별 시간을 막대로 비교합니다. 전후 RPM은 이전 단에서 마지막으로, 새 단에서 처음으로 수신한 값입니다. 신호가 부족하면 —로 표시합니다.

**순위**에서 반응 시간, 0–60, 0–100, 201 m, 통과 속도를 선택하세요. 네 가지 시간은 짧은 순, 통과 속도는 높은 순입니다. 정상 출발 후 60 km/h 이상 도달하고 속도 신호가 유지된 주행에서 달성한 종목만 집계합니다. `›`가 있는 기록을 누르면 해당 주행의 상세 데이터가 열립니다. 드래그와 서킷의 공개 순위는 참여 동의 없이 볼 수 있습니다. 서킷은 기본 제공 코스를 선택하세요. 직접 만든 코스에는 순위가 없습니다.

내 기록은 N Drive의 **순위 → 랭킹 참여 → 동의하고 참여**에서 닉네임을 등록한 뒤에만 전송합니다. 서킷·와인딩·드래그에 한 번에 적용되며, **공유 중지**를 누르면 세 순위 모두 추가 전송을 멈춥니다. 이미 공개된 기록은 남습니다.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/17-drag-rank.png" alt="드래그 종목별 순위" width="100%"><br><b>드래그 종목별 순위</b></td><td width="50%" valign="top"><img src="docs/images/screens/ko/20-circuit-rank.png" alt="서킷 랩·섹터 순위" width="100%"><br><b>서킷 랩·섹터 순위</b></td></tr>
</table>


<table>
<tr><td width="50%" valign="top"><img src="docs/images/green-ko.png" alt="녹색 출발 신호" width="100%"><br>녹색 출발 신호</td><td width="50%" valign="top"><img src="docs/images/trace-ko.png" alt="12초간의 속도·RPM·변속 시점" width="100%"><br>12초간의 속도·RPM·변속 시점</td></tr>
</table>

### 와인딩 코스와 순위

**서킷 → 와인딩**에서 국내 와인딩 코스 6곳을 고릅니다. 중미산 6.1 km, 한계령 7.9 km, 구룡령 10.5 km, 말티재 2.2 km, 정령치 6.1 km, 지안재·오도재 5.1 km입니다. A → B 또는 B → A 방향을 고르면 헤어핀을 기준으로 나눈 섹터(코스당 3~5개)와 다음 섹터·코스 끝까지 남은 거리가 나옵니다. 지도를 누르면 진행 방향을 위로 둔 전방 200 m 확대 지도로 바뀝니다. A나 B를 내비 목적지로 보낼 수 있습니다. 웹앱(N Drive)에도 같은 지도가 있습니다.

**순위**에서는 코스와 방향별로 완주 횟수와 섹터별 통과 횟수를 비교합니다. 시간 기록이 아니라 차량 GPS로 확인한 통과 횟수입니다. 웹앱 순위 화면에서 **랭킹 참여**에 동의한 경우에만 닉네임과 횟수가 공개됩니다. 닉네임은 서킷·와인딩·드래그가 함께 씁니다.

도로 자료는 © OpenStreetMap 기여자(ODbL 1.0)이고 구간과 섹터는 앱에서 정했습니다. 도로 통제나 현재 상황은 반영하지 않습니다. 공도에서는 교통 법규를 지키세요.

### 레트로 표시등

**TCS ACT · ESC ACT · ABS ACT**는 각 제어 시스템의 개입을 표시합니다. **SHIFT**는 설정한 변속 알림을 따르고, **BRAKE**는 브레이크 압력이 3 bar를 넘을 때 켜집니다. **TPMS**는 앱이 30 psi 미만인 바퀴를 감지한 표시입니다.

9개 스타일 하단의 **ABS WARN · TCS OFF · CHECK ENGINE · LOW FUEL**은 해당 경고 신호를 수신한 동안만 나타납니다. **LOW FUEL**은 잔량이나 주유량을 알려주지 않습니다. 한국형 JSN의 실제 점등과 일치하는지는 확인 중입니다. 신호가 없을 때에도 표시가 사라지므로 차량 상태는 순정 계기판에서 확인하세요.

### 내 차 3D

**내 차** 상단에서 색상·배경·번호판을 바꾸고 앞·뒤·옆·위 시점을 고를 수 있습니다. 배경은 블루 쇼룸, 해안 노을, 서킷 트랙, 한강 야경입니다. 이전 서킷 피트를 선택해 뒀다면 야외 트랙이 열립니다. 전환이 길어지면 현재 화면 위에 새 배경 이름과 로딩 표시가 나타납니다. 운전석 문·조수석 문·오른쪽 뒷문·후드·트렁크의 열림 신호가 들어오면 해당 부위가 열리고 화면 위에 이름이 표시됩니다. 신호가 1.5초 이상 끊기면 해당 표시가 사라집니다. 실차에서 열린 상태의 신호는 아직 확인 중입니다. **모형 조작**은 모델에서만 동작하며 열림 알림에는 반영되지 않습니다.

**자동**을 선택하면 시속 4km부터 여섯 시점으로 차량을 보여 줍니다. 시점에 따라 카메라가 앞바퀴에 다가가거나 운전석에서 앞을 바라봅니다. 운전석 핸들은 차량 조향각에 맞춰 회전하며 앞바퀴에는 조향비를 적용합니다. 정차·후진·주차 브레이크·속도 신호 단절 시 기본 보기로 돌아가며 조건이 맞으면 다시 시작합니다. 자동 촬영 중 메뉴가 숨겨지면 화면을 한 번 눌러 수동 보기로 복귀합니다. 차를 드래그하거나 시점을 직접 선택해도 자동이 꺼집니다. 마지막 선택은 다음 실행까지 저장됩니다. 3D 화면만 전환하며 실제 자동차는 제어하지 않습니다.

### N 에이펙스와 레이스

**N 에이펙스**는 상단의 점 9개 버튼 → 주행 데이터 → N 에이펙스에서 엽니다. 속도·기어·RPM은 왼쪽에 고정됩니다. 오른쪽에서 코너(2초 G 궤적과 조향각, 스로틀·브레이크 압력), 엔진(10초 부스트 그래프와 출력·토크, 온도 4종), 타이어(휠별 공기압과 속도, 배터리 전압·SOC)를 전환합니다. 타이어에서 **측면**(기본)·**탑뷰**·**숫자** 중 하나를 고르면 다음 실행에도 탭과 보기 방식이 유지됩니다. 숫자를 선택하면 차량 그림 없이 공기압이 크게 보입니다. 퍼포먼스·레이스·플로팅의 공기압 칸은 탑뷰를 사용합니다. 출력·토크·부스트는 계산값입니다. RPM 눈금의 빨간 구간은 F1 화면에서 설정한 변속 알림 기준을 따릅니다.

**타이어 온도**는 기본으로 켜집니다. v1.20.6부터 펌웨어 번호와 관계없이 조회합니다. **설정 → 주행 모드 → 타이어 온도**에서 직접 끄면 업데이트 후에도 꺼진 상태를 유지합니다. 공기압을 받으면 차체 제어 모듈(BCM)에 온도를 조회하고, 유효한 값만 바퀴별로 °C로 표시합니다. TPMS 센서 부근 온도이며 노면에 닿는 고무의 온도와 다릅니다. 한국형 JSN 실차에서 온도 표시를 확인했습니다. 뒷바퀴 좌우 순서는 별도로 대조하지 않았습니다.

온도를 수신하면 **전체 조망**의 타이어 칸, F1·레이스의 공기압 칸, 12칸 게이지와 플로팅 창에서 숫자를 눌러 **psi ↔ °C**를 전환합니다. 온도 수신이 늦어도 선택한 단위를 유지합니다. 온도 기능을 끄면 공기압으로 돌아갑니다. 플로팅 창은 제목을 누르면 계기판이 열립니다. N 에이펙스·퍼포먼스·6칸 게이지·그래프에는 두 값을 함께 표시합니다. 항목 설정에서 각 바퀴의 온도도 따로 고를 수 있습니다.

정상 응답 후 10초 간격으로 조회하며 30초를 넘겨도 마지막 정상 온도를 유지합니다. 세 번 연속 실패하면 조회를 중단합니다. 설정에서 수신 상태를 확인하고 껐다 켜서 다시 시도할 수 있습니다.

**레이스**에서는 오른쪽 위 속도 칸을 누르면 음악 패널이 열립니다. 지원되는 재생 소스에서 이전 곡·재생/일시정지·다음 곡을 쓸 수 있습니다. 속도 칸을 다시 누르면 타이어와 조향 정보가 돌아옵니다.

레트로의 **레인보우·원근 도로·VFD**는 브라운관처럼 한 번 번쩍이며 켜집니다. 주행 중에는 표시창이 가끔 살짝 휘고 소리 없이 잔노이즈가 나타납니다.

### ECO

**전체 목록 → 주행 데이터 → ECO**는 연비 화면입니다. 원형 게이지는 순간 연료 소비를 집계 시작 후 평균과 비교합니다. 가운데가 평균이고 왼쪽은 절약, 오른쪽은 더 쓰는 쪽입니다. 테두리는 평균보다 10% 이상 좋으면 초록, 10% 이상 나쁘면 주황으로 바뀝니다. 5 km/h 미만에서는 시간당 연료 소모(L/h)로 바뀝니다.

오른쪽에는 집계 시작 후 사용한 연료, 최근 2분 사용량, 주행 중과 정차 중에 쓴 연료의 비율, 연료비(기본 1,650원/L, 눌러서 조절)가 나옵니다. 아래 그래프는 최근 2분의 연료 소모 또는 평균 대비 효율을 보여 줍니다. **목표 연비**를 켜면 달성률이 나옵니다. 엔진 그래프 버튼을 누르면 최근 30초의 연료 소모, 부하, 연료 레일 압력, 흡기 압력, 점화 시기, 연료 보정률을 봅니다.

연비와 엔진 값은 차량 신호로 계산한 추정치입니다. ECO를 즐겨찾기에 두면 다른 화면에서도 집계가 이어집니다. 즐겨찾기에서 빼거나 앱을 완전히 종료하면 누적값을 지웁니다.

### 차속 설정

**설정 → 차속**에서 앱의 차속 기준을 고릅니다. 기본값은 **기존 방식**이며 업데이트 전 화면별 기준을 유지합니다. **순정 차속**을 고르면 차량이 제공하는 차속, **뒷바퀴 평균**을 고르면 뒤 좌우 바퀴의 평균을 사용합니다. 뒷바퀴 신호가 없으면 순정 차속으로 전환합니다.

직접 고른 기준은 계기판·플로팅·네온 드라이브의 속도 표시와 택시 거리·ECO·주행 기록에 반영됩니다. 이전 집계는 유지하며 변경 이후부터 새 기준을 사용합니다. 진행 중인 가속 측정은 기준 변경 시 취소합니다. 실제 차량의 순정 계기판 설정은 바꾸지 않습니다.

![차속 기준 선택](docs/images/speed-source-ko.png)

### 카오디오

[전체 목록 → 오디오](docs/CAR_AUDIO.md)에서 카세트, 레트로오디오, **26 카오디오**를 고릅니다.

![McIntosh의 파란색 RMS·피크 미터와 순정 음량 노브](docs/images/car-audio/mcintosh-ko.png)

열린 카오디오 탭을 다시 누르거나, 좌우로 밀거나 **1~6번**을 눌러 [데크 6종](docs/CAR_AUDIO.md)을 바꿔 보세요. 기본은 **NIGHTWAVE 990**입니다. USB·Bluetooth·iPod에서 재생 중인 음악 신호가 들어오면 미터가 움직입니다. 마지막으로 쓴 데크와 데크별 표시 방식·조명색을 기억합니다.

- 표시창을 짧게 누를 때마다 해당 데크의 다음 표시로 넘어갑니다. v1.20.11의 공통 3가지 표시는 비슷한 패턴 또는 각 데크의 첫 표시로 옮겨집니다.
- [데크마다 다른 표시](docs/CAR_AUDIO.md#표시-바꾸기)를 고릅니다. NIGHTWAVE는 왼쪽에서 10가지 패턴을 바로 고를 수 있고 Kenwood는 S.A Scan으로 자동 전환합니다. McIntosh는 바늘 미터를 유지한 채 아래 창의 곡 정보와 시계를 바꿉니다.

왼쪽 큰 노브 가장자리를 따라 돌리거나 가운데를 위아래로 끌어 순정 미디어 음량을 조절하세요. Kenwood에서는 왼쪽 위·아래 버튼을 씁니다. `VOL --`는 미디어 음량을 읽을 수 없는 상태, **MUTE**는 순정 음소거 상태입니다. 조명색은 표시창을 0.6초 이상 눌렀다가 떼면 바뀝니다. 순정 음량 연동은 실차 검증 전입니다.

### 레트로오디오

**레트로오디오**는 화면 목록의 오디오 그룹에 있습니다. v1.20.10에서는 스타일 그룹에 있습니다. 버튼이나 조절기가 없는 곳에서 **왼쪽으로 밀면 다음 스킨, 오른쪽으로 밀면 이전 스킨**으로 바뀝니다. 곡 목록에서도 좌우로 밀 수 있고, 위아래로 밀면 목록이 스크롤됩니다. **재생기 로고나 제목줄**을 누를 때마다 Winamp(기본) → 거원 제트오디오 → RealPlayer 8 → Windows Media Player → 곰플레이어 순으로 바뀝니다. Winamp에서는 왼쪽 재생기 제목줄을 누르세요. 선택은 다음 실행에도 유지됩니다. 스킨을 바꿔도 음악은 계속 재생됩니다.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/26-audio-1.png" alt="거원 제트오디오" width="100%"><br><b>거원 제트오디오</b></td><td width="50%" valign="top"><img src="docs/images/screens/ko/26-audio-2.png" alt="RealPlayer 8" width="100%"><br><b>RealPlayer 8</b></td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/ko/26-audio-3.png" alt="Windows Media Player" width="100%"><br><b>Windows Media Player</b></td><td width="50%" valign="top"><img src="docs/images/screens/ko/26-audio-4.png" alt="곰플레이어" width="100%"><br><b>곰플레이어</b></td></tr>
</table>


Windows Media Player와 곰플레이어는 **영상 영역**을 누르면 다음 장면으로 넘어갑니다. 마지막 선택을 각각 기억합니다. 계기판에서 직접 그리는 애니메이션이며 음악의 저음, RPM, 속도 신호를 움직임에 반영합니다. 신호가 없어도 기본 속도로 움직입니다.

- Windows Media Player는 1인칭 벽돌 미로 → 플라즈마 → 3D 파이프 → 네온 터널 순입니다.
- 곰플레이어는 심야 고속도로 → 시티팝 해안도로 → 산길 와인딩 → DVD VIDEO 순입니다. DVD 로고는 화면 가장자리에서 튕길 때마다 색이 바뀝니다.

제트오디오는 32밴드 막대형 스펙트럼만 표시합니다. Winamp는 파형을 누르면 흰색 오실로스코프와 스펙트럼이 전환됩니다. Windows Media Player와 곰플레이어는 하단 파형 없이 전체 재생 영역을 영상으로 씁니다. RealPlayer 8은 오른쪽 시각화 영역을 누를 때마다 음악에 반응하는 불꽃(Fire) → 파형 → 막대 순으로 바뀝니다. Winamp에서는 FFT 또는 PL로 막대를 확대합니다. 제트오디오의 PL은 재생 목록을 펼칩니다. 나머지 세 스킨은 EQ로 10밴드 음장 설정, PL로 재생 목록을 표시합니다. 같은 버튼을 다시 누르면 원래 화면으로 돌아옵니다. 시각화 슬라이더는 감도와 하강 속도를 조절합니다. 영상에서는 저음 반응에 적용합니다.

![내 앱에서 ROCK을 선택한 10밴드 음장 설정](docs/images/my-apps-eq-ko.png)

- **Winamp·제트오디오**는 처음부터 31Hz~16kHz의 10밴드 음장 조절기를 표시합니다. Winamp의 EQ 버튼은 확대 스펙트럼과 전환하고 제트오디오의 EQ 버튼은 재생 목록을 닫고 음장 설정으로 돌아옵니다. 다른 세 스킨의 EQ 버튼도 같은 음장 설정을 엽니다. 모든 스킨과 내 앱이 같은 10밴드 곡선을 공유하므로 계기판과 내 앱을 함께 업데이트하세요. **ON**으로 출력을 켜고 끕니다. 켜진 동안에는 슬라이더와 프리셋 변경을 즉시 적용합니다. FLAT은 전 대역을 0dB로 맞추며 PRESETS로 기본 프리셋과 저장한 설정을 순환합니다. 제트오디오는 스펙트럼 아래 녹색 버튼으로도 선택할 수 있습니다. 출력이 지원되지 않으면 NO FX, 제어 중인 다른 앱이 있으면 BUSY가 표시됩니다.
- **내 앱 → EQ → 차량 공통**에서는 순정 AV의 저음·중음·고음(−10~+10)을 따로 조절합니다. 즉시 적용되며 처음 값 복원으로 패널을 열었을 때로 되돌립니다. AUX와 공통 AV 값을 읽을 수 없는 상태에서는 변경하지 않습니다.
- **내 앱 → EQ → 안드로이드 출력**에서 31Hz~16kHz의 10밴드를 ±10dB로 편집합니다. FLAT·ROCK·POP·JAZZ·BASS에서 시작하거나 내 설정을 저장하고 불러옵니다. 편집만 해서는 소리가 바뀌지 않습니다. **출력 적용**을 누르면 내비의 실제 중심 주파수에 맞춰 곡선을 변환하고 확인된 밴드 수를 표시합니다. **출력 해제**로 끕니다. 다른 화면으로 이동해도 서비스가 실행되는 동안 유지되며 재부팅 후 자동으로 켜지지 않습니다. 안드로이드 출력 효과를 쓸 수 없으면 편집과 저장만 가능합니다. 순정 AV 톤과 중복될 수 있고 라디오 등 모든 음원에 적용되는지는 실차에서 확인이 필요합니다.
- 화면 또는 EQ 영역의 ESC, TCS, ABS, BRK, TPMS를 누르면 상태 또는 수치가 보입니다. TPMS는 공기압, 온도, 닫기 순입니다. 온도는 유효한 수신값만 표시합니다. 이 버튼들은 차량 설정을 변경하지 않습니다.
- iPod은 순정 iAP2 서비스에서 받은 재생 목록을 순서대로 표시합니다. 현재 곡을 구분할 수 없으면 위치를 표시하지 않습니다. USB는 내비에 등록된 음악을 제목순으로 보여줍니다. 폴더 선택이나 셔플 순서는 반영되지 않습니다. Bluetooth는 내비에 전달된 최근 재생만 표시합니다.
- 목록을 위아래로 밀거나 스크롤바를 끌어 이동합니다. 곡 수가 나오는 줄을 누르면 현재 곡 위치로 돌아갑니다. 전체 목록이 있을 때 Winamp의 목록 제목 또는 다른 스킨의 목록 왼쪽 위 음원 이름을 누르면 최근 재생과 전체 목록이 전환됩니다. 곡을 누르면 긴 제목이 흐릅니다. 옛 재생기의 창 장식과 파일·라디오 메뉴, 셔플·반복 표시는 장식입니다.
- 레트로오디오는 순정 플레이어가 보낸 음원별 최근 100곡을 메모리에 보관합니다. 휠 미리보기는 이력에 넣지 않습니다. 즐겨찾기에 두면 다른 화면에서도 이력이 이어집니다. 즐겨찾기에서 빼거나 앱을 완전히 종료하면 이력이 사라집니다. 파형 종류, Winamp의 EQ·확대 스펙트럼·PL 배치, 시간 표시와 막대 설정은 다음 실행에도 복원됩니다.
- 파형과 스펙트럼은 카세트·레트로오디오·카오디오 중 하나가 보이는 동안 해당 재생 세션에서 읽습니다. 신호가 없으면 그래프가 비어 있습니다. 블루투스에서는 재생 상태가 늦게 갱신돼도 곡의 재생 시간이 계속 증가하면 신호 수신을 재개합니다.

### 카세트와 택시

**17 카세트**에서 테이프·덮개나 열린 카세트 탭을 누르면 다음 데크로 바뀝니다. 왼쪽으로 밀면 다음, 오른쪽으로 밀면 이전 데크입니다. 처음에는 기존 화면이 열리고 이후에는 마지막 선택을 기억합니다. 새 데크 6종의 하단에는 음원에서 받은 앨범 표지와 곡 정보가 나옵니다.

같은 앨범에서 곡이 바뀌면 릴이 잠시 멈추고 오토리버스 소리와 함께 A/B 표시와 방향이 바뀝니다. 음악은 계속 재생됩니다. 앨범이 바뀌면 새 데크는 덮개를 앞으로 열고 테이프를 꺼냅니다. 새 표지가 준비되면 A면으로 넣고 덮개를 닫습니다. 이 네 동작에 맞춰 교체음이 납니다. 기본 화면은 테이프가 위아래로 움직입니다. **설정 → 사운드 → 효과음 볼륨**에서 소리를 조절하세요. 기본 70%이며 0%는 다른 효과음도 함께 끕니다.

표지에 맞춰 14가지 색 계열에서 테이프 색을 고릅니다. 앨범명이 없으면 표지를 비교하고, 표지를 읽을 수 없으면 기본 테이프를 씁니다.

<table>
<tr><td width="50%"><img src="docs/images/cassette/KD-A7-ko.png" alt="KD-A7" width="100%"><br><b>JVC KD-A7</b></td><td width="50%"><img src="docs/images/cassette/KD-65-ko.png" alt="KD-65" width="100%"><br><b>JVC KD-65</b></td></tr>
<tr><td width="50%"><img src="docs/images/cassette/KD-85-ko.png" alt="KD-85" width="100%"><br><b>JVC KD-85</b></td><td width="50%"><img src="docs/images/cassette/KD-D4-ko.png" alt="KD-D4" width="100%"><br><b>JVC KD-D4</b></td></tr>
<tr><td width="50%"><img src="docs/images/cassette/TC-RX80ES-ko.png" alt="TC-RX80ES" width="100%"><br><b>Sony TC-RX80ES</b></td><td width="50%"><img src="docs/images/cassette/KX-W602-ko.png" alt="KX-W602" width="100%"><br><b>Yamaha KX-W602</b></td></tr>
</table>

기본 화면 오른쪽에는 32밴드 스펙트럼과 두 개의 바늘이 있습니다. USB·Bluetooth·iPod의 재생 신호를 받을 때 왼쪽 바늘은 평균 레벨(RMS), 오른쪽은 피크를 0.1초간 유지해 보여 줍니다. 피크 미터의 오른쪽 절반은 −6~0 dB 구간입니다. 빨간 램프는 RMS −6 dB, 피크 −1 dB부터 켜집니다. dB는 내비에서 받은 단일 파형을 기준으로 한 상대값입니다. 파형이 없으면 두 미터에 `— dB`가 표시됩니다.

**택시**를 즐겨찾기에 두면 앱 실행과 함께 미터기가 켜집니다. 내비를 끈 뒤 **1시간이 되기 전에** 미터기를 다시 켜면 이전 요금·거리·운행 시간과 지불·예약·휴무 상태를 이어갑니다. 꺼진 시간은 요금에 더하지 않습니다. 1시간이 지나면 새 운행으로 시작합니다. 운행 중에는 10초마다 내비에 임시 저장하므로 전원이 갑자기 끊기면 마지막 몇 초가 빠질 수 있습니다.

자동 운행을 끄려면 **설정 → 화면**에서 택시를 즐겨찾기 줄 아래로 옮기거나 숨기세요. 미터기와 요금 구역 조회가 멈춥니다. 서킷이나 휴대폰의 실시간 서킷 화면도 사용하지 않으면 계기판 앱의 GPS 수신도 중단됩니다. 즐겨찾기 밖에서 택시를 열었다가 다른 화면으로 이동하면 해당 운행이 끝납니다. 한 번 출발하면 한국의 출발 지역 요금과 일본 도쿄 요금을 함께 계산합니다. KR과 JP를 바꿔도 거리·시간·요금이 이어집니다. 지불하면 양쪽 요금이 확정되고, 빈차나 취소를 누르면 둘 다 초기화됩니다. 한국형은 1990년대 전자식 미터기를 참고했습니다. 하단의 다섯 번째 키로 일본형으로 전환합니다. 색상 키와 바로 위 글자 중 어느 쪽을 눌러도 됩니다. N Performance 아래에 영수증과 같은 기준으로 기본요금과 추가요금이 표시됩니다. 한국형 미터의 말은 차량 속도에 맞춰 다섯 자세로 달립니다. 꺼진 다리와 발굽, 꼬리의 선도 희미하게 남습니다. 요금은 참고용입니다.

한국형 미터 상단 중앙의 도트 표시등을 누를 때마다 빨간색 **빈차** → 파란색 **예약** → 초록색 **휴무** 순으로 바뀝니다. 하단 **빈차** 키를 누르면 바로 빈차로 돌아갑니다. 예약과 휴무 중에는 이동해도 요금이 오르지 않습니다. 승객이 타면 **주행**을 눌러 요금 계산을 시작하세요. 주행과 지불 중에는 표시등이 꺼집니다.

### 플로팅 창과 내비 안내

**설정 → 플로팅 → 추천 → 음악만**을 고르면 음악 전용 창이 열립니다. 음악 창은 네 가지 크기 중 하나를 선택할 수 있고, 계기와 별도로 크기를 기억합니다. 계기 창에서는 N 스타일과 주행·온도·타이어·내 구성을 고릅니다. 다른 앱 위의 창을 끌어 놓고 5초 안에 크기나 구성을 바꿀 수 있습니다. 한 번 누르면 계기판, 길게 누르면 내 앱이 열립니다.

계기판 안의 **내비 안내 카드**는 끌어 놓은 위치를 화면별로 기억합니다. 짧게 누르면 현재 회전 안내만 사라지고 차선과 단속 정보는 남습니다. 큰 화살표 옆에 다음 회전까지의 거리가 나옵니다. 핀 옆에는 목적지까지 남은 거리, 시계 옆에는 예상 도착 시각이 표시됩니다. [DF게이지](docs/images/guidance-df-ko.png)에서는 안내가 기본으로 게이지 아래에 가로로 놓입니다. 실시간 안내에는 기존 내비 패치가 필요합니다. 네온 드라이브에서는 회전 지점 300 m 이내에 상단 픽셀 안내가 나옵니다.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/floating-ko.png" alt="플로팅 창 크기와 표시 항목" width="100%"><br>플로팅 창 크기와 표시 항목</td><td width="50%" valign="top"><img src="docs/images/guidance-ko.png" alt="현재 화면의 회전 안내와 단속 정보" width="100%"><br>현재 화면의 회전 안내와 단속 정보</td></tr>
</table>

## 호환성

설치기는 **국내 벨로스터 N JSN**의 product `jsn_kr`와 **API 17**을 확인합니다. 실차 시험 환경은 Android 4.2.2, `eng.vmadmin.20250902.081552` (`250902`, `STD_H`)입니다. 빌드 번호가 다르면 경고 후 계속합니다. 계기판 실행에는 순정 `automotive` 라이브러리가 필요합니다. 다른 차종·지역·펌웨어·일반 Android 기기의 호환성은 확인하지 않았습니다.

**v1.19.2**는 실차에서 설치, 시동 후 재연결, iPhone·Android의 N Drive 연결, 누적 거리와 목적지 입력, 차량별 백업과 복원, OTA 다운로드와 검증을 확인했습니다. **v1.19.4**는 6MT 실차에서 N CUSTOM 적용(배기음)과 ESC OFF 거절을 확인했습니다. 백그라운드 다운로드와 OTA 설치, GPS 랩 계측, DCT 차량은 실차 확인이 남아 있습니다. [버전별 확인 범위](docs/STATUS.md#한국어)

## 설치

정차·시동 켠 상태에서 합니다. Windows·맥 컴퓨터, 리눅스 PC·라즈베리파이, 또는 OTG 어댑터를 쓸 수 있는 안드로이드 폰·태블릿 중 하나가 있으면 됩니다. 설치기마다 두 앱이 들어 있어 차에서 인터넷이 없어도 됩니다.

1. [v1.20.10 설치판](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10)에서 기기에 맞는 설치기를 **받습니다**.

   | 기기 | 파일 | 실행 |
   | --- | --- | --- |
   | Windows | `vn-installer-windows.zip` | 압축을 풀고 `N계기판설치.cmd` 더블클릭 → 창에서 **[설치]** |
   | 맥 | `vn-installer-mac.zip` | 압축을 풀고 `N 계기판 설치.app` 실행(처음 한 번: 시스템 설정 → 개인정보 보호 및 보안 → [그래도 열기]) |
   | 안드로이드 폰·태블릿 | `vn-installer-android.apk` | 설치 후 OTG 어댑터(USB-C → USB-A 암) + A-A 케이블로 차에 연결(차 – A to C 젠더 – C to A 케이블 – A to C 젠더 – 폰 구성으로도 연결된 사례가 있음), **[설치]** |
   | 리눅스·라즈베리파이 | `vn-installer-linux.zip` | `unzip vn-installer-linux.zip -d vn && cd vn && bash install.sh` |

2. 차에서 **엔지니어링 모드**: 설정 → **SW 정보/업데이트**에서 업데이트 버튼 줄의 왼쪽 숨은 영역을 **5번**, 오른쪽 숨은 영역을 **1번**, 10초 안에 누릅니다. 암호는 2026년 `0567`, 2027년 `1278`입니다.
3. **USB 디버깅 켜기**: 엔지니어링 모드 → **Diagnosis → Factory Test**에서 아래 세 줄을 한 줄씩 입력하고 매번 [SEND]를 누릅니다.

   ```
   0A 01
   65 01
   0A 02
   ```

   '내 앱'이나 N 계기판 1.11.0 이상이 이미 있으면 **'내 앱' → USB 디버깅 → ON** 또는 **N 계기판 설정 → 정보 → USB 디버깅 ON**으로 대신할 수 있습니다.
4. 차 USB 포트와 컴퓨터를 **연결**하고(충전 전용이 아닌 데이터 케이블) 설치를 시작합니다. 설치기가 `jsn_kr`·API 17인지 확인한 뒤(빌드 번호가 다르면 경고만 함) 두 앱을 설치하고 차 화면에 '내 앱'을 엽니다.
5. **USB 디버깅은 시동을 껐다 켜면 저절로 꺼집니다.**

**내 앱 → N 계기판**을 여세요. 설정 복원 질문이 있으면 답한 뒤 첫 설치 안내가 한 번 표시됩니다. **설정 → 정보 → 첫 설치 후 안내** 또는 **휴대폰 연결 → 사용 안내**에서 다시 열 수 있습니다. 작은 화면에서는 내용을 위아래로 스크롤하세요.

<img src="docs/images/setup-guide-1-ko.png" alt="블루투스 패치" width="32%"> <img src="docs/images/setup-guide-2-ko.png" alt="휴대폰 연결" width="32%"> <img src="docs/images/setup-guide-3-ko.png" alt="앱 업데이트" width="32%">

_안내문 전체를 보여 주기 위해 이 세 장은 에뮬레이터 높이를 624픽셀로 늘려 촬영했습니다._

1. 계기판 상단 **휴대폰 아이콘 → 연결 설정 → 블루투스 패치 → 설치 시작**. 내비의 블루투스를 먼저 켜세요. 약 2~3분 동안 통화와 음악이 잠시 끊기며, 끝날 때까지 시동을 켜 두세요. 이미 패치가 설치되어 있으면 다음 단계로 갑니다.
2. 순정 블루투스 설정에서 휴대폰을 페어링하고, iPhone은 **설정 → 개인용 핫스팟 → 다른 사람의 연결 허용**, Android는 **블루투스 테더링**을 켭니다. 계기판의 **연결 설정**에서 휴대폰을 선택한 뒤 **인터넷 연결됨**을 확인하세요. 선택한 휴대폰은 시동 때 자동 연결하며, 연결 설정에서 끌 수 있습니다. 데이터 요금이 발생할 수 있습니다.
3. **연결 설정 → 앱 업데이트**에서 새 버전과 변경 내역을 확인하고 **다운로드**합니다. 다 받으면 정차·시동 켠 상태에서 **지금 설치**를 누르세요. 자동 받기를 켜도 설치는 직접 선택해야 합니다. 인터넷을 쓸 수 없으면 **내 앱 → USB 업데이트**로 업데이트할 수 있습니다.

v1.15.0 이상은 **내 앱 → USB 업데이트**에서 [오프라인 업데이트](docs/USB_UPDATE.md)도 할 수 있습니다. Windows·맥 USB 도구는 [전체 설치판](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10)에 있습니다. 직접 준비하려면 [v1.20.12](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.12)의 세 파일 중 `vn-usb-update.zip`만 받으세요. `vn-release-notes.bin`은 차량용 업데이트 안내이고 `SHA256SUMS.txt`는 파일 검증용입니다.

지우기, 진단 기록, 안 될 때: [차주용 설치 안내](INSTALL.md) · [ADB 연결](docs/ADB.md) · [설치기 자세히](installer/README.md)

## 문서

| 순서 | 한국어 | English |
| --- | --- | --- |
| 01 · 호환성·검증 | [확인 범위](docs/STATUS.md#한국어) | [Status](docs/STATUS.md) |
| 02 · ADB·USB 연결 | [ADB 연결](docs/ADB.md) | [ADB](docs/ADB_EN.md) |
| 03 · 설치·업데이트·복귀 | [설치](docs/INSTALL.md) | [Install](docs/INSTALL_EN.md) |
| 04 · 내 앱·바로가기 | [내 앱](docs/MY_APPS_ko.md) · [바로가기](docs/QUICK_ENTRY_ko.md) | [My Apps](docs/MY_APPS.md) · [Quick entry](docs/QUICK_ENTRY.md) |
| 05 · 언어 설정 | [언어](docs/LANGUAGES.md#한국어) | [Languages](docs/LANGUAGES.md) |
| 06 · 개발·연구 | [개발·연구 색인](docs/README.md#development-and-research) | [Documentation index](docs/README.md#development-and-research) |

## 개발

[`apps/`](apps/)는 두 앱, [`shared/`](shared/)는 계기판 UI·데이터 처리 소스입니다. [`compile-stubs/`](compile-stubs/)는 빌드 전용 OEM 선언이고, [`scripts/`](scripts/)·[`tests/`](tests/)는 빌드·무결성·호스트 검사 도구입니다. [`installer/`](installer/README.md)는 차주용 설치기(Windows·macOS·리눅스)입니다.

[빌드·테스트](docs/BUILD.md) · [개발 과정](docs/RESEARCH_ko.md)

자체 코드·문서는 [MIT](LICENSE)입니다. [의존성·서명 안내](NOTICE.md)를 참고하세요. 공개 AOSP 시험 인증서는 독점 배포자 신원이나 OTA 키가 아닙니다. 소스 빌드 결과는 서명 전 APK입니다. 제조사 펌웨어·APK, 개인 로그·식별자·개인키는 배포하지 않습니다. 제조사와 무관한 비공식 프로젝트입니다.
