# N Web

[English](#english) · [릴리스](../docs/releases/v1.19.0.md) · [데이터와 권한](../SECURITY_ko.md)

계기판을 설치하고 한 번 실행하세요. 이후 부팅·업데이트·실행 시 내장 서비스가 자동 시작합니다. 브라우저를 닫아도 서버는 대기합니다. Android가 앱을 강제 종료한 경우 계기판을 다시 여세요.

1. 테더링 기기를 내비와 Bluetooth **PAN**으로 연결합니다. 통화와 음악 페어링만 지원하는 순정 장치에서는 별도의 PAN 환경이 필요합니다. 이 앱은 Bluetooth 구성이나 인터넷 라우팅을 수정하지 않습니다.
2. 계기판 상단 휴대폰 아이콘을 누릅니다. 해당 테더링 기기로 QR을 스캔하거나 `http://veloster.local:8787`을 엽니다. QR은 숫자 주소를 사용합니다. 이름 해석이 안 되면 QR을 사용하세요. 기존에 같은 포트로 다른 웹 공유가 실행 중이면 해당 공유를 종료합니다.
3. 태블릿에서 보려면 태블릿이 테더링을 제공해야 합니다. 같은 Wi-Fi에 연결된 다른 기기는 접속할 수 없습니다. 테더링 제공 기기에서 별도 비밀번호 없이 열리므로 신뢰하는 기기만 사용하세요.

<img src="../docs/images/nweb-phone.png" width="260" alt="휴대폰 내비 미리보기">

## 게이지와 N CUSTOM

너비 600px, 높이 500px 이상에서 **게이지 → 서킷**으로 코스와 계기를 봅니다. 코스 이름을 누르면 다른 코스를 선택할 수 있습니다. 차량의 현재 위치나 랩타임을 추정하지 않습니다. GPS는 웹으로 전송하지 않습니다.

![서킷과 N CUSTOM](../docs/images/nweb-custom.png)

| 탭 | 표시·편집 항목 |
|---|---|
| 주요 설정 | 엔진, 배기음, 서스펜션 |
| 조향 · e-LSD · ESC | 스티어링, e-LSD, ESC |
| 6MT | 레브 매칭 |
| DCT | 변속기, 크리프 |

녹색 글씨가 순정 피드백이고 하늘색 버튼이 편집 중인 값입니다. 사양별 메뉴는 직접 선택합니다. 실제 미장착 항목에도 편집 버튼이 보일 수 있습니다. 신호가 없거나 해석할 수 없는 값은 —로 표시합니다. **차량값 복사**는 확인된 항목만 현재 슬롯에 복사합니다. A·B·C는 브라우저에 보관합니다. **조합 저장**은 마지막으로 보낸 조합 하나를 계기판 앱에 저장합니다. 실차에 값을 쓰거나 나중에 자동 적용하지 않습니다. 휴대폰에서는 설정에서 같은 패널을 엽니다.

## 기록과 백업

- 오늘의 새 기록은 정차 후 누적 km를 먼저 조회합니다. 업데이트가 늦을 수 있으니 계기판을 확인하고 수정하세요. 조회할 수 없으면 직접 입력합니다. 영수증은 선택 사항이고 AI 인식 서버는 연결되지 않았습니다.
- 차계부와 사진은 해당 브라우저의 IndexedDB에 보관합니다. 숫자 주소와 이름 주소는 저장 공간이 다릅니다. 같은 주소를 사용하세요. 브라우저 데이터를 지우면 기록도 지워집니다.
- 계기판 설정 백업은 계기판 내부 저장소에 최대 64개를 보관합니다. **정차한 상태에서 계기판을 띄우고** 설정에서 백업이나 복구를 선택하세요. 복구는 30초 안에 내비에서 승인해야 하며 현재 설정도 먼저 백업합니다. 그 사이 차량이 움직이거나 속도 신호가 끊기면 승인창이 닫힙니다. 앱 삭제 시 이 백업도 지워집니다. 주행 기록·순정 내비·차계부·시스템 글꼴은 포함하지 않습니다.

## English

N Web is embedded in N Dashboard and starts at boot, package replacement and launch. It requires an existing Bluetooth PAN. It does not change the Bluetooth stack or routes. Open the dashboard once after installation. On the device providing tethering, scan the QR from the phone icon or open `http://veloster.local:8787`. The server remains available while the browser is closed. It follows the PAN address and accepts the gateway device only. See [security and data handling](../SECURITY.md).

The Korean web UI offers address search, eight instrument layouts, a local expense log and dashboard settings snapshots. Tablets at least 600 × 500 CSS pixels also show a circuit diagram, instruments and an N CUSTOM comparison panel. Green values are experimental feedback. Blue selections are drafts. Saving stores the selected draft, never a command to the car. Only the relevant transmission options apply. Neither GPS tracking nor receipt AI is enabled. Keep using the same browser and address to retain local records. To restore a snapshot, park, open the dashboard and confirm there within 30 seconds. The dashboard retains the latest 64 snapshots, including a snapshot before each restore. Removing the app deletes these snapshots.

## Local checks

Run from the repository root with JDK 17, Python 3 and Node.js. The preview uses simulated readings and omits vehicle transport. Online place search still uses Photon.

```sh
python3 webapp/build.py
node webapp/tests/expenses.cjs
```

The generated preview is `build/webapp/vn-web-preview.html`. The dashboard build embeds a separate live HTML bundle in `assets/nweb/index.html`. See [build instructions](../docs/BUILD.md).
