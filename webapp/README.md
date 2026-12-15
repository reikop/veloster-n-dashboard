# N Web

[English](#english) · [계기판 점검표](../docs/WEB_GAUGE_AUDIT_ko.md) · [데이터와 권한](../SECURITY_ko.md)

계기판을 설치하고 한 번 실행하세요. 이후 부팅·업데이트·실행 시 내장 서비스가 자동 시작합니다. 브라우저를 닫아도 서버는 대기합니다. Android가 앱을 강제 종료한 경우 계기판을 다시 여세요.

1. 테더링 기기를 내비와 Bluetooth **PAN**으로 연결합니다. 통화와 음악 페어링만 지원하는 순정 장치에서는 별도의 PAN 환경이 필요합니다. 자동 연결과 앱 업데이트는 [PAN 연결 설정](../pan/README.md)을 참고하세요.
2. 계기판 상단 휴대폰 아이콘을 누릅니다. 해당 테더링 기기로 QR을 스캔하거나 `http://veloster.local:8787`을 엽니다. QR은 숫자 주소를 사용합니다. 이름 해석이 안 되면 QR을 사용하세요. 기존에 같은 포트로 다른 웹 공유가 실행 중이면 해당 공유를 종료합니다.
3. 태블릿에서 보려면 태블릿이 테더링을 제공해야 합니다. 같은 Wi-Fi에 연결된 다른 기기는 접속할 수 없습니다. 테더링 제공 기기에서 별도 비밀번호 없이 열리므로 신뢰하는 기기만 사용하세요.

<img src="../docs/images/nweb-phone.png" width="260" alt="휴대폰 내비 미리보기">

## 게이지와 서킷

v1.19.1에서는 휴대폰과 태블릿의 하단 메뉴가 **네비 · 게이지 · 서킷 · 차계부 · 설정** 순입니다.

**게이지**에서 계기판 8종을 고릅니다. 게이지는 6칸과 12칸을 지원합니다. 게이지·그래프의 각 칸이나 F1 하단의 두 칸을 누르면 표시할 값을 바꿀 수 있습니다. 선택은 해당 브라우저에 저장합니다. 부스트·출력·토크는 계산값이며 수신하지 못한 값은 —로 표시합니다.

**서킷**에서는 스크롤 없이 현재 위치와 랩 기록을 한 화면에서 봅니다. 차량이 알려진 코스에 진입하면 내비 계측기와 같은 코스를 표시합니다. 출발선을 지나면 랩이 시작됩니다. 붉은 점은 중심선에 투영한 현재 위치, 녹색 선과 퍼센트는 주행 방향을 기준으로 출발선부터 진행한 구간입니다. 코스 이름을 눌러 다른 지도를 살펴볼 때는 위치와 시간을 숨깁니다. **현재 코스로**를 누르면 차량을 다시 따라갑니다. 계측 코스 변경과 초기화는 내비에서 합니다.

![태블릿의 코스 지도, 랩별 구간 기록과 N CUSTOM](../docs/images/nweb-laps.png)

- **지도를 누르면** 주행 방향으로 최대 약 200m 앞까지 보여줍니다. 코너를 부드럽게 그리도록 화면에 표시하는 곡선만 보정합니다. 랩과 구간 기록에는 원래 코스 좌표를 사용합니다. 다시 누르면 전체 지도로 돌아갑니다. 위치를 모를 때는 차량 화살표를 숨기고 출발선 미리보기를 표시합니다.
- **최대 횡G**는 좌우 횡가속도의 절댓값 중 코너에서 가장 큰 값입니다. 주황색으로 표시한 코너를 빠져나오면 바로 전 랩의 같은 코너와 비교합니다. 예를 들어 0.78G에서 0.84G로 바뀌면 ↑ +0.06으로 표시합니다. 코너를 도는 동안에는 ‘측정 중’, 첫 측정에는 ‘첫 기록’, 신호가 없으면 —로 표시합니다.
- **최대 횡G 줄을 누르면** 각 코너의 기록과 차이가 열립니다. 화살표로 페이지를 넘기고 **지난 랩**으로 직전 두 완료 랩을 비교합니다. **지도**를 누르면 복귀합니다. 이번 랩과 직전 두 완료 랩의 기록은 내비의 계측 세션에 남습니다. 초기화·계측 코스 변경·프로세스 종료 시 지워집니다. C01 등의 번호와 경계는 내장 지도의 굴곡을 기준으로 정한 추정치로, 실제 서킷의 코너 번호와 다를 수 있습니다.
- **기록표**에는 진행 중인 랩, 세션 베스트랩과 최근 완료한 5랩의 S1·S2·S3 기록이 나옵니다. 구간 기록의 단위는 초입니다. 주황색 숫자는 해당 구간의 세션 최고 기록입니다. 직전 랩, 최고 기록 대비 차이, 예상 시간과 구간별 최고 기록 요약은 화면 높이에 따라 생략됩니다. 최근 5랩에서 빠진 베스트랩도 세션이 끝날 때까지 유지합니다.
- **하단 주행 정보**에는 속도, 기어, RPM, 스로틀, 브레이크 압력, 횡·종 G, 오일 온도와 수온이 나옵니다. RPM 막대의 주황색 선은 주행 중 기어 변경이 감지되기 직전의 수신값입니다. 신호 공백이 있으면 변속으로 추정하지 않습니다.
- **구간 경계**는 KIC 풀코스에서 2013년 FIA 도면을 바탕으로 추정했습니다. 나머지 5곳은 가상 3분할입니다. GPS 수신 시점 사이의 통과 시간을 추정하므로 공식 경기 기록과 다를 수 있습니다. [코스별 근거와 한계](../docs/WEB_GAUGE_AUDIT_ko.md#구간-계측-기준)를 참고하세요.

<img src="../docs/images/nweb-approach.png" width="260" alt="휴대폰 전방 보기와 하단 주행 정보">

서킷 탭에서는 PAN 테더링 기기에 코스 번호, 코스 진행률, 랩·구간 기록과 코너별 최대 횡G를 공유합니다. 진행률로 대략적인 위치를 알 수 있습니다. 원본 GPS 위도·경도는 전송하지 않습니다. GPS가 5초 이상 끊기거나 중심선에서 30m를 벗어나면 현재 랩을 중단하며 다음 출발선 통과를 기다립니다. 내비 계기판을 닫고 웹만 사용하는 경우 서킷 탭을 유지해야 연속으로 계측됩니다.

## N CUSTOM

화면 너비가 600px 이상이고 높이가 500px 이상이면 서킷 탭에 N CUSTOM도 함께 표시됩니다. 작은 화면에서는 **설정 → N CUSTOM**으로 엽니다.

| 탭 | 표시·편집 항목 |
|---|---|
| 주요 설정 | 엔진, 배기음, 서스펜션 |
| 조향 · e-LSD · ESC | 스티어링, e-LSD, ESC |
| 6MT | 레브 매칭 |
| DCT | 변속기, 크리프 |

녹색 글씨가 순정 피드백이고 하늘색 버튼이 편집 중인 값입니다. 사양별 메뉴는 직접 선택합니다. 실제 미장착 항목에도 편집 버튼이 보일 수 있습니다. 신호가 없거나 해석할 수 없는 값은 —로 표시합니다. **차량값 복사**는 확인된 항목만 현재 슬롯에 복사합니다. A·B·C는 브라우저에 보관합니다. **조합 저장**은 마지막으로 보낸 조합 하나를 계기판 앱에 저장합니다. 실차에 값을 쓰거나 나중에 자동 적용하지 않습니다. 휴대폰에서는 설정에서 같은 패널을 엽니다.

## 기록과 백업

- 오늘의 새 기록은 정차 후 누적 km를 먼저 조회합니다. 업데이트가 늦을 수 있으니 계기판을 확인하고 수정하세요. 조회할 수 없으면 직접 입력합니다. 사진 없이 직접 입력해도 됩니다.
- **차계부 → 주유 기록 → 촬영 또는 앨범**에서 영수증을 선택하면 휴대폰이 한국어 영수증의 날짜·결제 금액·주유량·리터당 가격을 읽습니다. 처음 인식할 때 내비가 브라우저로 약 2.7 MB의 인식 도구를 보냅니다. 브라우저 캐시 상태에 따라 다시 받을 수 있습니다. 사진과 인식 결과는 휴대폰 안에서 처리하며 인식에 외부 인터넷이나 AI 서버가 필요하지 않습니다.
- **인식값 사용**을 누른 다음 영수증과 숫자·날짜를 대조하고, 누적 거리와 가득 주유 여부를 확인해 저장하세요. **인식값으로 교체**는 금액·주유량·단가 세 칸을 교체합니다. 읽지 못한 칸은 비워 둡니다. 흐리거나 기울어진 사진, 할인·분할 결제, 지원하지 않는 사진 형식에서는 직접 입력하거나 다시 찍으세요. 정비·기타는 수기 입력과 사진 보관을 지원합니다.
- 차계부와 사진은 해당 브라우저의 IndexedDB에 보관합니다. 숫자 주소와 이름 주소는 저장 공간이 다릅니다. 같은 주소를 사용하세요. 브라우저 데이터를 지우면 기록도 지워집니다.
- 계기판 설정 백업은 계기판 내부 저장소에 최대 64개를 보관합니다. **정차한 상태에서 계기판을 띄우고** 설정에서 백업이나 복구를 선택하세요. 복구는 30초 안에 내비에서 승인해야 하며 현재 설정도 먼저 백업합니다. 그 사이 차량이 움직이거나 속도 신호가 끊기면 승인창이 닫힙니다. 앱 삭제 시 이 백업도 지워집니다. 주행 기록·순정 내비·차계부·시스템 글꼴은 포함하지 않습니다.

## English

N Web is embedded in N Dashboard and starts at boot, package replacement and launch. It requires an existing Bluetooth PAN. See [PAN setup and temporary routes](../pan/README.md#english) for automatic connection and app updates. Open the dashboard once after installation. On the device providing tethering, scan the QR from the phone icon or open `http://veloster.local:8787`. The server remains available while the browser is closed. It follows the PAN address and accepts the gateway device only. See [security and data handling](../SECURITY.md).

The Korean UI has five tabs for navigation, gauges, circuit, expenses and settings. **게이지** offers eight instrument layouts. On phones and tablets, **서킷** shows the course map, current position and lap times on one fixed screen. Tap the map for a forward view of up to 200 m. Tap again for the whole course. Tap 최대 횡G to compare absolute peak lateral G for each bend against the previous completed lap. 지난 랩 compares the last two completed laps in this session. The app numbers bends from the shape of the bundled centreline. Official turn numbers may differ. Without a fix, the forward view previews the start line and hides the vehicle arrow.

The table shows the current lap, the session best and the last five completed laps with three sector times in seconds. KIC full-course splits are estimates based on the [2013 FIA map](https://www.fia.com/sites/default/files/external_archive/node4128/14-korea-circuit-print.pdf). The other five layouts use virtual thirds. The amber marker on the RPM bar indicates the last sample before a detected gear change.

At 600 × 500 CSS pixels or larger, the circuit tab also shows N CUSTOM. Smaller screens offer it under 설정. Green values are experimental feedback. Blue selections are drafts. Saving stores the selected draft, never a command to the car. Only the relevant transmission options apply. This working tree shares lap and sector timing and progress along a known course with the tethering device on the circuit page. This reveals approximate position on that course. Raw GPS coordinates stay on the head unit. A five-second gap in fixes or leaving the 30 m course corridor invalidates the current lap. Fuel receipt recognition runs on the phone. On demand, the head unit serves a compressed worker with Tesseract and a Korean model. The browser reads the receipt locally and proposes editable fields. Confirm the values before saving. No receipt is uploaded. Other expense categories retain manual entry and photo storage. Keep using the same browser and address to retain local records. To restore a snapshot, park, open the dashboard and confirm there within 30 seconds. The dashboard retains the latest 64 snapshots, including a snapshot before each restore. Removing the app deletes these snapshots.

## Local checks

Run from the repository root with JDK 17, Python 3 and Node.js. The preview uses simulated readings and omits vehicle transport. Online place search still uses Photon.

```sh
python3 webapp/build.py
node webapp/tests/expenses.cjs
node webapp/tests/gauges.cjs
node webapp/tests/circuit.cjs
```

The generated preview is `build/webapp/vn-web-preview.html`. The dashboard build embeds a separate live HTML bundle in `assets/nweb/index.html`. See [build instructions](../docs/BUILD.md).
