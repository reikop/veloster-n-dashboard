# N Drive

[English](#english) · [계기판 점검표](../docs/WEB_GAUGE_AUDIT_ko.md) · [데이터와 권한](../SECURITY_ko.md)

계기판을 설치하고 한 번 실행하세요. 이후 부팅·업데이트·실행 시 내장 서비스가 자동 시작합니다. 브라우저를 닫아도 서버는 대기합니다. Android가 앱을 강제 종료한 경우 계기판을 다시 여세요.

1. 테더링 기기를 내비와 Bluetooth **PAN**으로 연결합니다. 통화와 음악 페어링만 지원하는 순정 장치에서는 별도의 PAN 환경이 필요합니다. 자동 연결과 앱 업데이트는 [PAN 연결 설정](../pan/README.md)을 참고하세요.
2. 계기판 상단 휴대폰 아이콘을 누르고 **차량 화면 QR**을 휴대폰 카메라로 스캔합니다. 테더링 중인 휴대폰에서 `http://veloster.local:8787/`이 바로 열립니다. 이름 주소가 응답하지 않을 때만 숫자 주소를 씁니다. 처음 한 번은 화면 파일을 내비에서 받고, 이후에는 저장된 화면으로 열립니다. 다른 웹 공유가 같은 포트를 사용 중이면 해당 공유를 종료합니다.
3. 태블릿에서 보려면 태블릿이 테더링을 제공해야 합니다. 같은 Wi-Fi에 연결된 다른 기기는 접속할 수 없습니다. 테더링 제공 기기에서 별도 비밀번호 없이 열리므로 신뢰하는 기기만 사용하세요.

## 목적지 검색

- **집 · 사무실 · 자주 가는 곳**에서 빈 칸을 눌러 장소와 별명을 입력하거나 즐겨찾기·최근 검색에서 고릅니다. **편집**을 누르면 바로가기를 바꾸거나 해제하고 최근 검색을 지울 수 있습니다. **즐겨찾기 → + 추가**로 다른 장소도 등록할 수 있습니다.
- 최근 검색은 이 브라우저에 최대 20개 보관합니다. 즐겨찾기는 최대 30개입니다. 검색창에 글자나 한글 초성을 입력하면 두 목록에서 바로 추천합니다. 최근 검색과 실시간 추천 설정은 백업 대상에서 제외합니다.
- 돋보기나 키보드 검색을 누르거나 저장한 검색어를 누르면 [카카오맵](https://developers.kakao.com/docs/ko/kakaomap/rest-api)에서 검색합니다. **실시간 추천**은 기본으로 꺼져 있습니다. 켜면 두 글자 이상 입력하고 잠시 멈출 때 검색 버튼을 누르기 전에도 입력 중인 글자가 카카오맵에 전달됩니다.
- 카카오맵 결과의 별을 누르면 입력한 검색어만 저장됩니다. 이 검색어를 다시 누르면 최신 결과를 불러옵니다. 직접 입력한 좌표와 기존 저장 장소는 목적지 확인 화면으로 열립니다.
- **정확도순**이 기본입니다. 공백과 영문 대소문자를 무시하고 장소명이나 주소가 일치하는 결과를 먼저 보여 줍니다. 나머지는 카카오맵 순서를 따릅니다.
- **거리순**을 누르고 위치 사용을 허용하면 가까운 장소부터 직선거리와 함께 표시합니다. 휴대폰 위치는 검색할 때만 확인합니다. 검색 서버와 카카오맵에는 위경도를 소수점 셋째 자리까지 반올림해서 보냅니다. 입력 중 추천에는 위치를 사용하지 않습니다. 주소 검색은 주소 후보 안에서 거리를 비교합니다.
- 차량 연결 화면은 거리순 검색 시 보안 창을 열어 위치 사용을 확인합니다. 검색한 장소와 직선거리만 원래 창으로 전달합니다. 위치를 확인하지 못하거나 창을 열 수 없으면 정확도순으로 검색합니다.
- 내비에 연결하면 설치한 앱에서 **내비에서 검색 → 검색어 전송**으로 순정 내비에 직접 검색을 요청할 수 있습니다. 실시간 추천을 끈 상태에서 이 기능을 쓰거나 좌표를 직접 입력하면 카카오맵 검색 요청이 발생하지 않습니다. 연결 전에는 예약 또는 복사를 선택할 수 있습니다.

### 집에서 다음 목적지 예약

1. 휴대폰용 N Drive에서 **네비**를 열고 목적지나 검색어를 확인한 뒤 **전송 예약**을 누릅니다. 휴대폰이 한 건을 24시간 보관합니다. 다른 목적지를 선택하면 **예약 교체**, 네비 탭에서는 **예약 취소**가 가능합니다.
2. 테더링을 연결한 뒤 예약한 홈 화면 앱을 다시 엽니다. 자동 연결을 지원하는 계기판에서 새로 만든 예약은 내비가 준비되면 한 번 보냅니다. 예전 버전의 예약은 **예약 전송**을 누르세요. 일반 브라우저에서 예약했다면 같은 브라우저의 **차량 화면 열기**를 사용합니다. 차량 QR로 따로 열면 휴대폰의 예약에 접근할 수 없습니다.
3. 내비 연결이 확인되면 내비에 한 번 요청합니다. 이 버전의 계기판은 주행 중에도 목적지와 검색어를 받을 수 있습니다. 주행 중 조작은 동승자에게 맡겨 주세요. 후방 카메라 사용 중에는 요청을 보류하며 순정 내비가 경로를 처리하는 방식은 그대로입니다. 카카오맵 장소는 인터넷으로 다시 조회해 같은 결과일 때만 전송합니다. 직접 입력한 좌표는 재조회하지 않습니다. 검색어만 보냈다면 내비에서 결과를 선택하세요. 경로 탐색으로 기존 경로가 바뀔 수 있습니다.
4. 전송 결과를 차량에서 확인하세요. 응답이 불분명하면 자동으로 재전송하지 않습니다. 팝업이나 앱 사이의 창 연결을 지원하지 않는 환경에서는 복사를 이용하세요.

거리순으로 예약하면 처음 검색한 위치를 소수점 셋째 자리까지 함께 저장하고 같은 위치를 기준으로 다시 조회합니다. 예약 데이터는 이 브라우저에만 보관하고 백업과 CSV에서 제외합니다. 카카오맵 결과는 입력한 검색어와 재조회 결과를 비교할 검증값으로 구분합니다. 장소명·주소·좌표를 카카오맵 응답에서 따로 저장하지 않습니다.

<a id="install"></a>
## 휴대폰 홈 화면에 추가

<img src="assets/n-web-192.png" width="80" alt="파란 계기판과 흰색 N 심벌">

차 밖에서도 사용하려면 [N Drive](https://reikop.io/n-web/)를 홈 화면에 추가하세요. 처음에는 인터넷에 연결한 상태로 **홈 화면 아이콘**을 열어 **설정 → 휴대폰 저장 상태 → 오프라인 준비 완료**를 확인합니다. **설치 내역**에서 N Drive와 차량 화면, 한국어 영수증 인식기가 함께 저장됐는지 확인할 수 있습니다. 총 약 25.3 MB이며 모바일 데이터 요금이 발생할 수 있습니다. 설치 중 연결이 끊기면 인터넷에 연결하고 다시 시도하세요. 이미 검증된 파일은 재사용합니다. 이후에는 내비와 인터넷이 모두 끊겨도 차계부와 저장한 즐겨찾기를 볼 수 있습니다. 카카오맵에서 새 결과를 가져오거나 서버에 백업하려면 인터넷이 필요합니다.

iPhone에서는 홈 화면 앱을 실행해도 내비에 자동 접속하지 않습니다. 앱 안에서 자동 연결을 지원하는 안드로이드 기기는 연결 후 게이지와 서킷을 볼 수 있습니다. 이때 앱을 백그라운드로 보내면 실시간 통신을 멈추고 다시 열 때 연결을 시도합니다.

N Drive의 차계부 조회, 목적지 전송과 백업·복구는 차량 속도 신호를 기다리지 않습니다. 후방 카메라가 켜지면 이 요청을 보류합니다. 내비 앱 설치에는 기존 정차 확인을 유지합니다.

- **iPhone**에서는 내비와 블루투스 테더링으로 연결한 뒤 오른쪽 위 **차량 화면 열기**를 누르세요. Safari에서 실시간 계기판이 열립니다. 아이폰에 인증서를 설치할 필요가 없습니다. 예약한 목적지를 보내려면 네비 탭에서 **예약 전송**을 선택하세요. 안드로이드에서는 필요할 때 **설정 → 직접 연결**을 누르세요.
- **내비 전용 바로가기**는 Safari에서 `http://veloster.local:8787/`을 열어 등록합니다. 내비의 고정 주소나 숫자 QR로 접속하면 처음부터 인터넷 없이 내비에서 화면을 받습니다. 내비 연결이 끊기면 이 바로가기로 새로 열 수 없습니다.
- 내비의 고정 주소가 열리지 않으면 **차량 연결** QR을 이용하세요. 숫자 주소는 연결할 때마다 달라질 수 있습니다. 주소와 브라우저별로 기록을 따로 보관합니다.

| 실행 방법 | 연결이 필요할 때 | 사용할 수 있는 기능 |
|---|---|---|
| 내비의 QR 또는 `http://veloster.local:8787`에서 만든 바로가기 | 앱을 열 때마다 내비에 연결 | 실시간 계기판·랩 기록, 목적지 전송, 차량 설정 백업과 복구 |
| 설치용 N Drive | 설치·업데이트와 새 장소 검색에 인터넷 필요 | 차량 연결 시 게이지·서킷·목적지 전송, 연결 없이 차계부·한국어 영수증 정밀 인식·즐겨찾기·서킷 지도·N CUSTOM 초안 사용 |

- **아이폰 · 아이패드** — Safari에 공유 버튼이 보이면 누르세요. 보이지 않으면 주소 막대를 길게 눌러 **공유**를 찾거나, 주소 막대 옆 **더 보기(⋯)** 또는 **페이지 메뉴**에서 **공유**를 누르세요. 목록을 내려 **홈 화면에 추가**를 선택하세요. **웹 앱으로 열기**가 보이면 켜고 **추가**를 누르세요. 항목이 없으면 공유 목록 맨 아래의 **동작 편집**을 확인하세요. [Apple 안내](https://support.apple.com/ko-kr/guide/iphone/iphea86e5236/ios)
- **안드로이드** — Chrome에서 **N Drive 설치 → 앱 설치**가 표시되면 눌러 진행하세요. 직접 등록하려면 **⋮ → 설치 및 바로가기 만들기** 또는 **홈 화면에 추가**를 여세요. 설치용 페이지는 **설치**, 내비 주소는 **바로가기 만들기 → 추가**를 선택하세요. [Google 설치 안내](https://support.google.com/chrome/answer/9658361?co=GENIE.Platform%3DAndroid&hl=ko) · [바로가기 안내](https://support.google.com/chrome/answer/15085120?co=GENIE.Platform%3DAndroid&hl=ko)
- 휴대폰이 사이트 데이터를 정리하면 오프라인 저장을 다시 해야 합니다. 로컬 미리보기 HTML과 배포 ZIP은 설치 주소가 아닙니다.
- 실시간 RPM과 서킷 위치, 차량 누적 거리는 내비 연결이 필요합니다. 차량 화면은 로컬 주소에서 직접 열리며 외부 서버에 주행 데이터를 중계하지 않습니다.
- 차계부와 사진은 각 주소 및 브라우저의 저장 공간에 보관됩니다. [Apple 기기의 홈 화면 웹앱](https://web.dev/learn/pwa/installation/)도 별도 저장 공간을 사용할 수 있습니다. 기존 기록이 자동으로 옮겨지지 않으니 같은 아이콘으로 기록하세요.

### 연결 시 전송되는 파일

- 자동 연결을 지원하는 기기에서는 내비의 `http://veloster.local:8787/app-link`를 사용합니다. 차량 세션은 내비에서 제공한 프레임에만 유지됩니다. 계기판 설정 복원은 차량 화면에서만 가능합니다.
- 자동 연결이 되지 않을 때 여는 별도 창에는 다음 캐시가 사용됩니다.

- 설치형 앱은 차량 화면 코드와 이미지·글꼴을 각각 `car-view.bin`, `car-art.bin`으로 저장합니다. 업데이트할 때는 파일별로 SHA-256을 확인해 같은 파일을 재사용합니다. 게시할 때 두 파일을 먼저 올리고 `index.html`과 `sw.js`를 교체합니다.
- 계기판은 접속할 때마다 현재 연결 정보와 파일 검증값이 담긴 작은 시작 페이지를 보냅니다. 차량 창은 자체 저장소, 앱에서 연 창 사이의 파일 전달, 계기판의 압축본 순서로 누락된 파일을 찾습니다. 파일 길이와 SHA-256을 계기판이 지정한 값과 대조한 후 사용합니다. 세션 값은 파일에 저장하지 않습니다.
- 휴대폰에서 두 창이 분리되거나 계기판과 설치형 앱의 버전이 다르면 첫 연결에 시간이 더 걸릴 수 있습니다. 브라우저에서 저장을 허용하면 다시 연결할 때 같은 파일을 재사용합니다. 차량 신호는 계속 휴대폰과 계기판 사이에서 직접 전달합니다.

<img src="../docs/images/nweb-phone.png" width="260" alt="휴대폰 내비 미리보기">

<a id="records"></a>
## 기록 이동과 차량별 백업

- **설정 → 내 기록**에서 파일로 저장하고, 다른 화면에서 파일 가져오기를 선택합니다. 파일에는 차계부, 메모, 즐겨찾기 이름·별명·바로가기·주소·좌표, 누적 거리와 확인 시각, 선택한 차량 ID가 평문으로 담깁니다. 영수증 사진은 원래 기기에 남습니다. 이동한 파일은 안전하게 보관하거나 삭제하세요.
- 차계부와 내 기록에서 차량 인증을 요청하지 않습니다. 누적 주행거리는 차계부에서 자동 조회하거나 직접 입력할 수 있습니다. 백업을 켠 경우에만 내비가 차대번호로 내부 식별값을 만듭니다. 원문은 저장하거나 전송하지 않습니다.
- **내 데이터 목록 · CSV 받기**에서 전체, 차계부, 즐겨찾기, 주행거리를 선택할 수 있습니다. 선택 항목의 모든 페이지가 한글 UTF-8 CSV에 들어갑니다. 주행거리는 거리와 측정 시각만 포함합니다. 주소와 메모는 평문입니다. 기기 사이의 파일 복원에는 JSON을 사용합니다.
- [설치용 N Drive](https://reikop.io/n-web/)의 **설정 → 내 기록 · 백업**에서 저장 항목과 보관 기간을 읽고 선택 동의합니다. 계기판에 선택해 둔 휴대폰으로 블루투스 테더링을 켜세요. 계기판이 해당 휴대폰 한 대와 테더링 중이면 **자동 백업 켜기**로 연결이 끝납니다. 한 대용 시험 서비스로 최초 차량 등록은 운영자가 별도로 확인합니다. 사용자는 키 파일을 받거나 공유하지 않습니다. 미동의 시 기기 저장을 유지합니다.
- 등록 후에는 앱을 열거나 기기에 새 차계부·장소를 저장할 때 자동으로 서버 사본에 추가합니다. 오프라인에서 추가한 기록은 인터넷 재연결 또는 다음 실행 때 다시 시도합니다. 등록한 차량과 자동 연결되면 서명을 확인해 같은 차의 누적 거리를 갱신합니다. 차량 화면에서 따로 저장한 차계부·장소는 JSON으로 옮깁니다. 차량 연결 창이 열리지 않으면 팝업 설정과 테더링을 확인합니다.
- 새 휴대폰이나 브라우저에서는 같은 방법으로 백업에 동의한 뒤 **보관함 열기 · 복원 → 이 기기에 복원 → 확인하고 합치기**를 누릅니다. 차량이 다르거나 같은 내역이 다르게 수정되면 자동으로 합치지 않습니다. 수정·삭제한 기록은 자동으로 서버에서 지워지지 않습니다. **백업 데이터 목록 · CSV 받기**로 내용을 확인하고, 필요할 때만 **사본 교체**를 사용하세요.
- **동의 관리 → 동의 철회**는 해당 브라우저의 접근을 중단합니다. 기존 사본까지 지우려면 **보관함 열기 → 서버 사본 삭제 → 삭제하고 동의 철회**를 선택하세요. 휴대폰의 기록과 사진은 남습니다. [서버 구성 및 검증](backup/README.md)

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

- 차량에 연결한 상태에서 오늘의 새 기록을 작성하면 빈 거리 칸에 누적 km가 자동으로 들어갑니다. 업데이트가 늦을 수 있으니 계기판을 확인하고 수정하세요. 조회할 수 없으면 직접 입력합니다. 사진 없이 직접 입력해도 됩니다.
- 처음 **차계부**를 열면 **차계부 시작하기**가 나타납니다. 내비에 연결되면 누적 주행거리를 자동 조회합니다. 수기로 입력한 값은 유지합니다. 계기판과 일치하는지 확인하고 **시작 거리 저장**을 누르세요. 값을 읽지 못하면 직접 입력하거나 **건너뛰기**로 계속할 수 있습니다. 차대번호 조회나 서버 백업 동의는 필요하지 않습니다.
- **이달의 지출** 오른쪽에서 누적 거리를 확인하고 눌러서 다시 조회할 수 있습니다. **차량 누적 거리**는 내비에서 받은 값이고, **최근 저장 거리**는 차량에 연결할 수 없을 때 보여주는 기존 기록입니다.
- 자동 연결이 안 되면 차계부에서 **차량에서 조회**를 누르세요. 차량 창에서 거리만 읽어 기존 차계부에 전달합니다. 브라우저가 두 창의 통신을 차단하면 새 창에 표시된 km를 원래 차계부에 입력하세요. 거리 조회 자체는 계정이나 서버 백업이 필요 없습니다.
- 시작 거리는 지출로 집계하지 않습니다. 오늘 첫 내역에 자동으로 채우고, 날짜를 바꾸면 그 값은 지웁니다. 주유는 날짜와 누적 거리, 금액·주유량·단가 중 두 가지가 필요합니다. 정비 등 다른 지출은 날짜·항목·금액만 있어도 됩니다. 이미 기록이 있으면 월별 차계부가 바로 열립니다.
- **차계부 → 주유 기록 → 촬영**을 누르고 네 모서리를 화면에 맞추세요. 브라우저가 카메라를 직접 사용할 수 있으면 화면이 잠시 안정된 뒤 자동으로 촬영합니다. 내비의 HTTP 주소에서는 휴대폰 기본 카메라로 찍어 주세요. 촬영이 끝나거나 **앨범**에서 사진을 고르면 즉시 읽습니다.
- 숫자가 빠지거나 영수증 방향이 잘못됐을 때만 **영역 수정**을 여세요. 네 점을 끌거나 회전하고 **완료**를 누르면 선택한 부분만 다시 읽습니다.
- 영수증 인식은 한국어 PaddleOCR(20.5 MB) 하나만 사용합니다. **QR로 연 차량 화면**은 인터넷이 연결된 첫 접속 때 `reikop.io`에서 한 번 받아 휴대폰에 저장하고, 이후에는 다시 받지 않습니다. 진행 상태는 **차계부 → 주유 기록 → 인식 설정**에서 확인합니다. 인터넷이 없으면 배포 파일 `vn-receipt-ko.html`을 **파일로 설치**에서 선택하세요. **인식 파일 삭제**를 해도 차계부와 사진은 남습니다. 지원하지 않는 브라우저(iOS 16.3 이하 등)에서는 직접 입력하세요.
- 사진은 외부로 보내지 않습니다. 인식 파일을 저장해 두면 내비 연결이 끊겨도 열린 탭에서 계속 읽을 수 있습니다. 내비 주소로 탭을 새로 열 때에는 내비 연결이 필요합니다. 브라우저가 사이트 데이터를 삭제하면 다시 받습니다.
- 내비 없이 읽으려면 로컬 HTML을 실행할 수 있는 브라우저에서 **vn-receipt-ko.html**을 직접 여세요. **판독 결과 저장**으로 받은 JSON에는 인식한 숫자와 날짜만 들어갑니다. 나중에 **인식 설정 → 오프라인 판독 결과 불러오기**에서 선택하면 검토할 수 있습니다. 파일 미리보기에서 스크립트가 실행되지 않는 기기는 N Drive 탭을 열어 두세요.
- **인식값 사용**을 누른 다음 영수증과 숫자·날짜를 대조하고, 누적 거리와 가득 주유 여부를 확인해 저장하세요. **인식값으로 교체**는 금액·주유량·단가 세 칸을 교체합니다. 읽지 못한 칸은 비워 둡니다. 흐리거나 기울어진 사진, 할인·분할 결제, 지원하지 않는 사진 형식에서는 직접 입력하거나 다시 찍으세요. 정비·기타는 수기 입력과 사진 보관을 지원합니다.
- 차계부와 사진은 해당 브라우저의 IndexedDB에 보관합니다. 숫자 주소와 이름 주소는 저장 공간이 다릅니다. 같은 주소를 사용하세요. 브라우저 데이터를 지우면 기록도 지워집니다.
- 계기판 설정 백업은 계기판 내부 저장소에 최대 64개를 보관합니다. **내비에서 계기판을 열고** 설정에서 백업이나 복구를 선택하세요. 복구는 30초 안에 내비에서 승인해야 하며 현재 설정도 먼저 백업합니다. 후방 카메라가 켜지거나 계기판을 벗어나면 승인창이 닫힙니다. 앱 삭제 시 이 백업도 지워집니다. 주행 기록·순정 내비·차계부·시스템 글꼴은 포함하지 않습니다.

## English

On the **네비** tab, tap a shortcut to assign Home, Office or a frequent destination. Tap **편집** to change shortcuts or remove recent searches. The browser keeps the last 20 searches locally and suggests matches from history and favorites. **실시간 추천** is off by default. When enabled, it sends partial queries to Kakao Maps after a pause. Selecting a saved phrase runs a new search. Only your own search terms are saved from Kakao results. Recent searches and the suggestion preference are excluded from exports and backups.

**정확도순** prioritizes exact place and address matches. **거리순** uses the phone location with permission. The app rounds coordinates to three decimal places for the search service and Kakao Maps. The vehicle page opens an HTTPS window for consent and receives only the results and their straight-line distances. Autocomplete does not send location. A distance-based reservation retains the rounded search centre locally to repeat the lookup.

To send a single destination later, select **전송 예약** on your phone. Reopen the same installed app while tethered. New reservations made in standalone mode send once when the head unit is ready. Use **예약 전송** for older reservations or **차량 화면 열기** from a regular browser. Passengers can send destinations and search terms in motion with the updated dashboard. Requests pause when the rear camera is active. The ledger, navigation and backups work independently of speed updates. Opening a separate QR link will not transfer a reservation. Both pages need this feature and a browser that keeps the two windows connected. The reservation expires after 24 hours and stays out of backups and CSV exports. Kakao results are matched against a fresh search. Check the route on the head unit, especially if the delivery result is unknown.

The dashboard QR opens the vehicle page at `http://veloster.local:8787/` (a numeric address only if the name does not answer). In **설정 → 내 기록** choose **CSV 받기** for a readable copy, or JSON to merge data between the two sites. The mileage view and CSV omit vehicle identifiers. Both formats include unencrypted personal information. Photos stay local. Private automatic backup is limited to one operator-enrolled car. Use the paired phone selected for Bluetooth tethering on the dashboard. With that phone as the only active tether, opt in on each browser to link it automatically. The installation remembers this browser without a key file. New records are added on save, reopening or reconnection. Reconnect to refresh the signed mileage. Review edits and deletions before replacing a backup. Restore explicitly on a new phone. Withdraw consent to remove this browser's credentials or use **서버 사본 삭제** first to delete the encrypted copy.

For use away from the car, add [N Drive](https://reikop.io/n-web/) to your home screen. Open the installed icon online once and wait for **오프라인 준비 완료** under Settings. The ledger and saved favorites then work even with no car or internet. New Kakao searches and server backups need internet access.

In Safari, open Share from the address bar or page menu. Choose Add to Home Screen, enable Open as Web App if available, then tap Add. In Chrome, use the install or shortcut action. On iPhone the app does not automatically connect to the car. Tap **차량 화면 열기** to open live gauges in Safari over Bluetooth tethering. This requires no certificate installation. For a pending destination use **예약 전송** in the navigation tab.

A shortcut to `http://veloster.local:8787/` requires the car each time it starts. It loads the dashboard directly even on first use without internet. The launcher checks the layout and artwork against the dashboard’s SHA-256 hashes and downloads missing files from the car. The session stays in memory. The phone app and vehicle address have separate storage.


N Drive is embedded in N Dashboard and starts at boot, package replacement and launch. It requires an existing Bluetooth PAN. See [PAN setup and temporary routes](../pan/README.md#english) for automatic connection and app updates. Open the dashboard once after installation. On the device providing tethering, scan the QR from the phone icon or open `http://veloster.local:8787`. The server remains available while the browser is closed. It follows the PAN address and accepts the gateway device only. See [security and data handling](../SECURITY.md).

The Korean UI has five tabs for navigation, gauges, circuit, expenses and settings. **게이지** offers eight instrument layouts. On phones and tablets, **서킷** shows the course map, current position and lap times on one fixed screen. Tap the map for a forward view of up to 200 m. Tap again for the whole course. Tap 최대 횡G to compare absolute peak lateral G for each bend against the previous completed lap. 지난 랩 compares the last two completed laps in this session. The app numbers bends from the shape of the bundled centreline. Official turn numbers may differ. Without a fix, the forward view previews the start line and hides the vehicle arrow.

The table shows the current lap, the session best and the last five completed laps with three sector times in seconds. KIC full-course splits are estimates based on the [2013 FIA map](https://www.fia.com/sites/default/files/external_archive/node4128/14-korea-circuit-print.pdf). The other five layouts use virtual thirds. The amber marker on the RPM bar indicates the last sample before a detected gear change.

At 600 × 500 CSS pixels or larger, the circuit tab also shows N CUSTOM. Smaller screens offer it under 설정. Green values are experimental feedback. Blue selections are drafts. Saving stores the selected draft, never a command to the car. Only the relevant transmission options apply. This working tree shares lap and sector timing and progress along a known course with the tethering device on the circuit page. This reveals approximate position on that course. Raw GPS coordinates stay on the head unit. A five-second gap in fixes or leaving the 30 m course corridor invalidates the current lap. Fuel receipt recognition runs on the phone. The camera captures a steady document automatically where the browser allows live video. On the head unit's HTTP site, take a photo with the system camera. Reading starts as soon as the photo is available. The browser saves the basic Tesseract reader on demand. For optional PaddleOCR, select the downloaded `vn-receipt-ko.html` under 차계부 → 주유 기록 → 인식 설정. An open tab works offline with a saved reader. The same file also works independently in browsers that run local HTML. Its exported JSON can be reviewed in the logbook. Confirm the values before saving. No receipt is uploaded. Other expense categories retain manual entry and photo storage. Keep using the same browser and address to retain local records. To restore a snapshot, open the dashboard and confirm there within 30 seconds. The dashboard retains the latest 64 snapshots, including a snapshot before each restore. Removing the app deletes these snapshots.

## Local checks

Run from the repository root with JDK 17, Python 3 and Node.js. The preview uses simulated readings and omits vehicle transport. Online place search uses the [Kakao Maps gateway](search/README.md) from the published site and a tethered dashboard. The preview does not have a production origin.

```sh
python3 webapp/build.py
node webapp/tests/receipt.cjs
node webapp/tests/offline.cjs
node webapp/tests/expenses.cjs
node webapp/tests/gauges.cjs
node webapp/tests/circuit.cjs
```

The generated preview is `build/webapp/vn-web-preview.html`. The dashboard build embeds a separate live HTML bundle in `assets/nweb/index.html`. See [build instructions](../docs/BUILD.md).

### Build the installable site

See [WebDAV deployment](DEPLOY.md) for Mac setup, local verification and version tag publishing.

Prepare the Korean reader using the commands below, then run `python3 webapp/pwa.py` from the repository root. Serve the contents of `build/webapp/n-web/` or its equivalent `build/webapp/vn-web-pwa.zip` in a dedicated directory on a trusted HTTPS origin. Keep the directory URL stable, serve `sw.js` as JavaScript with revalidation, and preserve the file bytes. A loopback origin works for local testing. Opening the HTML from disk cannot register a [service worker](https://developer.mozilla.org/en-US/docs/Web/API/ServiceWorkerContainer/register).

The worker checks the SHA-256 of every static file before activating an update. Its offline cache excludes location queries, session pages, vehicle telemetry, commands and receipts. An update takes effect after closing the previous app windows. The phone build includes the dashboard HTML, JavaScript and artwork, basic OCR and a Korean PaddleOCR pack. The install downloads about 25.3 MB. The worker verifies the five model parts and reuses them across UI updates. After setup, the phone can scan receipts offline. The vehicle page accepts matching UI files when the browser keeps the windows connected. Otherwise it tries its own local storage, then downloads the missing parts from the head unit. It needs no vehicle credentials. Vehicle functions use the direct Bluetooth link and never go through the HTTPS site.

The master icon is `apps/dashboard/art/n-dashboard.svg`. The checked-in PNGs can be re-exported with `apps/dashboard/art/export-icon.cjs` and `@resvg/resvg-js` 2.6.2. The normal build needs no image tools.

### Korean reader for the PWA and standalone file

The normal dashboard and preview builds need no additional network or Node packages. Before building the PWA or running the deployment tests, use Node 24 and run these commands at the repository root.

```sh
npm ci --prefix webapp/ocr --ignore-scripts --no-audit --no-fund
python3 webapp/ocr/package_reader.py --download
```

The output is `build/receipt/vn-receipt-ko.html`. Omit `--download` to reuse the verified model and notice files in that directory. The release workflow packages this file separately. Keep the large generated files outside the source tree.

The reader uses PaddleOCR.js 0.4.2, PP-OCRv5 mobile detection, Korean PP-OCRv5 mobile recognition and single-threaded ONNX Runtime Web. The pinned OpenCV.js bindings are adapted at build time to avoid generating JavaScript at runtime. The standalone file contains third-party notices and denies network connections. N Drive imports only the compressed payload after checking its size and SHA-256 against `webapp/ocr/pack.json`. It rechecks the bytes when loading from IndexedDB. The verifier also works on HTTP. Changes to the worker or dependencies require reviewing the generated manifest and verifier, rerunning receipt checks, and updating the corresponding pins.
