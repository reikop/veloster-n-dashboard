# 권리 및 외부 의존성

주유 영수증 인식은 PaddleOCR 한국어 모델과 ONNX Runtime Web 묶음을 사용합니다. APK에는 포함하지 않으며, 차량 화면이 처음 한 번 `https://reikop.io/n-web/`에서 받아 고정 해시로 검증한 뒤 휴대폰에 저장합니다. 묶음의 원본과 라이선스는 `webapp/ocr/package_reader.py`가 생성하는 `paddle-notices.txt`(공개 사이트의 `receipt-notices.txt`, 릴리스의 `vn-receipt-ko.html`)를 참고하세요.

계기판의 ARMv7 HTTPS 실행 파일과 CA 묶음은 [별도 고지문](third_party/vnnet/THIRD_PARTY_NOTICES.txt)의 curl, OpenSSL, c-ares, Mozilla 인증서 조건을 따릅니다. 이 고지문을 APK에도 넣습니다.

reikop이 작성한 코드와 문서에는 2026년 12월 30일 전환한 이 버전부터 [프로젝트 라이선스](LICENSE)(PolyForm Strict 1.0.0과 개인 수정 허용)를 적용합니다. 개인 사용은 무료이며 판매, 유료 설치, 재배포는 허용하지 않습니다. 이전에 MIT로 공개한 버전의 허가는 유지됩니다. sung9155 님을 비롯한 다른 기여자의 MIT 코드에는 [MIT 허가문](LICENSE-MIT.txt)이 계속 적용되고, 아래에 따로 적은 자료는 각자의 조건을 따릅니다. `compile-stubs/`는 호환성 컴파일을 위해 작성한 최소 클래스·메서드 선언이며 제조사 구현을 제공하지 않습니다. 기존 배포 APK의 정의된 클래스는 `com.veloster` 네임스페이스에 한정됩니다. 새 무선 수신기 preview에는 아래 JmDNS 클래스도 포함됩니다.

[연구 과정](docs/RESEARCH_ko.md)에 소개한 외부 도구 `nudl`은 GPL-3.0-only이며 별도로 설치합니다. 해당 도구 소스를 이 프로젝트로 복사하거나 라이선스를 변경해 배포하지 않습니다. 다운로더가 오픈소스라는 것과 내려받은 제조사 펌웨어의 권리는 구분합니다.

차량에 이미 설치된 OEM `automotive` 프레임워크와 Android 시스템, Android SDK/JDK/D8/AAPT2 등 외부 도구의 권리는 각 권리자에게 있습니다. 이 프로젝트의 라이선스는 해당 소프트웨어·펌웨어를 재배포할 권한을 부여하지 않습니다. 외부 SDK·도구·DBC 데이터베이스와 제조사 구현은 이 폴더에 배포하지 않습니다.

배포 APK에는 호환성을 위해 공개 AOSP platform 테스트 인증서의 서명이 들어 있습니다. 개인키 파일은 포함하지 않습니다. 공개 테스트 인증서는 비밀인 배포자 신원 증명이 아니며, OTA 업데이트 서명 권한을 의미하지 않습니다. 기존 설치본과의 서명 일치는 확인하되 신뢰할 수 있는 배포 경로와 파일 해시도 확인해야 합니다.

Hyundai, Veloster N, Android, CarPlay 등 명칭은 기기·호환 대상 설명에 사용합니다. 해당 회사의 공식 앱이나 승인된 제품이라는 뜻이 아닙니다. `com.veloster.carplayhub`는 초기 실험에서 남은 패키지 이름이며, 무선 CarPlay 기능 제공을 뜻하지 않습니다.

계기판 시작 화면의 N 윤곽은 [현대 N 로고](https://www.hyundai-n.com/inc/images/img/img_logo.svg)를 바탕으로 만들었습니다. Veloster 레터링은 [순정 후면 엠블럼 86310-J3000](https://shop.ahw-shop.de/original-hyundai-veloster-schriftzug-aufkleber-heckklappe-emblem-logo-chrom-86310j3000)을 참고해 다시 그렸습니다. 로고와 상표에 대한 권리는 각 권리자에게 있으며 프로젝트 라이선스에 포함되지 않습니다.

선택형 `menu-entry/`에는 직접 작성한 메뉴 연결 helper, 컴파일 선언, 원본 식별 해시만 제공합니다. 빌드 스크립트는 사용자가 제공한 정확한 OEM 원본을 로컬에서 재구성합니다. 생성 APK와 디컴파일 트리는 제조사 코드를 포함하므로 이 프로젝트 산출물로 재배포하지 않습니다. `prepare_menu_tools.py`가 받는 외부 JAR·공개 AOSP 테스트 키·인증서는 출처별 권리가 적용되며 저장소/릴리스에 번들하지 않습니다.

## i30 PD 포팅에서 가져온 부분

ECO 화면의 순간 연비, 주행 연료비 계기와 2분 막대그래프는 [sung9155의 i30 PD EcoCluster](https://github.com/sung9155/i30-pd-dashboard/blob/aa371f30e503e04a8329d33fd20cce7ac0549bec/shared/src/com/veloster/vehicle/EcoCluster.java)(MIT)를 바탕으로 JSN에 맞게 다시 그렸습니다. 벨로스터의 수신 신호로 계산하고 엔진 그래프를 별도 보기로 제공합니다.

N 계기판의 플로팅 창(`FloatPanel`·`FloatSkin`·`FloatLayouts`·`FloatMusic`·`FloatService`), 설정 백업(`SettingsBackup`), 기록실(`Records`·`RecordsDialog`·`DriveStats`), 레이스·람다·타코 화면(`RaceRenderer`·`LambdaCluster`·`TachoCluster`·`ClusterKit`·`RevMatch`·`ShiftCoach`·`GearRatios`·`MilLamp`), 환영 화면, 주행 모드 화면 전환(`DriveModes`), 소리(`EngineSound`·`EngineSynth`·`SoundYield`·`ShiftBeep`·`SpeedChime`), 도형 재사용(`KeyPath`), 테마(`Theme`·`ThemeShapes`), 화면 목록 개념, 상단 바(시계 `HeaderClock`·즐겨찾기 탭·전체 목록·집 버튼), 주야간 판단(`DayNight`·`DayPhase`), 신호 목록(`Tiles`·`TilePicker`), 소유자용 설치기(`installer/`)는 [sung9155/i30-pd-dashboard](https://github.com/sung9155/i30-pd-dashboard)(이 저장소의 i30 PD 포크, MIT)에서 가져와 벨로스터 N JSN에 맞게 고쳤습니다. `LICENSE`의 두 저작권 표시는 MIT 조건이므로 지우지 마세요.

엔진 사운드 12종과 배기 4종, 미리듣기, 소리 조절, 변속음·차임과 플로팅 재생은 [i30 PD 공개판 ce8e254b](https://github.com/sung9155/i30-pd-dashboard/tree/ce8e254b23accdbe0002b6c0c14fcd4342bae3af)(MIT)에서 가져와 벨로스터 N의 신호와 오디오 출력에 맞췄습니다. ‘차분한 순정+’의 내장 소리 조각(`apps/dashboard/assets/engineexhaust`)은 `scripts/exhaust_loop_pack.py`로 점화 펄스와 배기관을 모델링해 만든 것입니다.

`LoopEngine`의 루프 재생 방식과 `SoundYield`의 채널 관리·음량 조절은 [jihoon-seo/de22ev-ves](https://github.com/jihoon-seo/de22ev-ves)의 `PackVoice`, `AudioPolicy`, `SharedChannel`, `GainEnvelope`를 바탕으로 합니다. Copyright (c) 2026 Jihoon Seo. [MIT 허가문](third_party/de22ev-ves/LICENSE.txt)이 적용됩니다.

안드로이드 휴대폰 설치 앱(`installer/android/`: `Adb`·`Flow`·`MainActivity`·`DiagProvider`, 가짜 adbd 시험)도 같은 포크의 `i30pd_port/installer/android/`(MIT)에서 가져와 벨로스터 N(`jsn_kr`·검증 빌드·이 저장소 릴리스)에 맞게 고쳤습니다. 주행 기록과 ☆ 버튼 변경은 넣지 않았습니다.

'내 앱'의 화면 모양(`Look`, `HubActivity` 2단 카드 배치), 가장자리 버튼 얼굴(`DashBadge`), 아이콘(`ic_launcher.png`), USB 업데이트 화면(`UsbUpdateActivity`)과 진행 표시·1회 표시·사본 정리(`UsbInstaller`·`UsbUpdateDone`)도 같은 포크(MIT, 2026-11-29 `0cfc806`)에서 가져와 `vn-update`·versionCode 비교에 맞게 고쳤습니다.

나이트·VFD·HUD·G 원·워프·드래그·카세트·쇼·서킷 화면(`NightCluster`·`VfdCluster`·`HudCluster`·`GCircleCluster`·`WarpCluster`·`DragCluster`·`CassetteCluster`·`ShowRenderer`·`CircuitCluster`·`Circuits`·`CircuitLap`·`LapTimer`·`TrackPath`, `scripts/circuits.py`)도 같은 포크 v1.17.7(MIT)에서 그대로 가져왔습니다.

와인딩 6개 구간의 도로 선형과 양 끝점은 © [OpenStreetMap 기여자](https://www.openstreetmap.org/copyright) 자료입니다. [Geofabrik 대한민국 추출본](https://download.geofabrik.de/asia/south-korea.html)으로 생성한 [DriveData.java](shared/src/com/veloster/vehicle/DriveData.java) 및 웹앱에 포함한 동일한 도로 데이터는 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/)으로 제공합니다. [생성 스크립트](scripts/drives.py)에 구간별 도로 ID와 기준점이 있습니다.

서킷 화면의 국내 서킷 6곳(인제 스피디움, 코리아 인터내셔널 서킷 풀코스·상설, 태백 스피드웨이, AMG 스피드웨이, 포천 레이스웨이) 트랙 선은 © [OpenStreetMap](https://www.openstreetmap.org/copyright) 기여자 자료이며 ODbL 1.0을 따릅니다. 이 자료로 만든 `shared/src/com/veloster/vehicle/CircuitData.java`(`scripts/circuits.py`로 생성, i30 PD 포크에서 가져옴)는 이 저장소의 다른 파일과 달리 ODbL로 배포합니다. 출발선 위치는 포크의 기록대로 인제·태백·AMG는 공식 서킷맵, KIC 풀코스는 OSM 결승선, 나머지는 피트 옆 직선 가운데로 추정한 것입니다. GPS 위치는 화면의 지도와 랩 계산에만 쓰고 앱 밖으로 보내지 않습니다.

택시 미터기의 시·도별 중형 요금(`TaxiTariff`)은 i30 PD 포팅에서 가져왔고, 그 숫자는 전국개인택시운송사업조합연합회 [시, 도별 개인택시 요금현황](https://gntx.kr/information/information_02_1.php)(2026-11-04에 읽음)에서 옮긴 것입니다. 사업구역 경계(`TaxiZoneData`, `scripts/taxi_zones.py`로 생성)는 통계청 통계지리정보서비스(SGIS, https://sgis.kostat.go.kr)가 공공누리 제1유형으로 개방한 행정구역 경계를 [vuski/admdongkor](https://github.com/vuski/admdongkor)가 가공한 것(CC BY 4.0, `sgg_20261001`)을 시·군 단위로 합치고 200 m로 단순화한 것입니다. GPS 위치는 요금 지역 판정에만 쓰고 앱 밖으로 보내거나 기록하지 않습니다(로그에는 1분마다 수신 개수·정확도·요금표 이름만 남김). 참고용 표시이며 검정받은 미터기가 아닙니다.

플로팅 창 글자는 Chakra Petch(Medium·Bold)로 그립니다. Copyright 2018 The Chakra Petch Project Authors (https://github.com/m4rc1e/Chakra-Petch), SIL Open Font License 1.1. 글꼴 파일은 고치지 않고 `apps/dashboard/res/raw/`에 넣었고, 라이선스 전문은 [`third_party/chakra-petch/OFL.txt`](third_party/chakra-petch/OFL.txt)에 있습니다.

설정 → 글꼴의 앱 포함 글꼴(`apps/dashboard/assets/fonts/`, 글꼴 데이터는 고치지 않음): SIL Open Font License 1.1(전문은 같은 폴더의 `OFL-*.txt`) — Asta Sans, Copyright 2024 The Asta Sans Project Authors([42dot/Asta-Sans](https://github.com/42dot/Asta-Sans) `fonts/ttf/`, 커밋 `69ecccd`); 프리텐다드, Copyright (c) 2021 Kil Hyung-jin, Reserved Font Name Pretendard([orioncactus/pretendard](https://github.com/orioncactus/pretendard), npm 1.3.9); 나눔스퀘어 네오, Copyright 2022 NAVER Corp.([네이버 글꼴 모음](https://hangeul.naver.com/font) 배포 zip); 나눔손글씨 펜·붓, Copyright (c) 2010 NHN Corporation, Reserved Font Name Nanum 외([google/fonts](https://github.com/google/fonts) `ofl/`); 서툰이야기(Poor Story), Copyright (c) YoonDesign Inc.(google/fonts `ofl/poorstory`). 그 밖의 조건(원문은 `LICENSE-*.txt`) — 부산단디고딕·명조·손글씨, Copyright © Busan Metropolitan City([부산시 누리집](https://www.busan.go.kr/bhbusan), 부산시 전용서체 조건: 무료 사용, 판매·배포 대가 청구 금지); 이서윤체, Copyright (c) 2021 Heungkuk Life Insurance Co., Ltd.([산돌구름](https://www.sandollcloud.com/free-font/17229/LeeSeoyun), 무료·상업 사용 가능, 판매·수정 재배포 금지). 이 두 조건은 앱에 함께 넣는 무료 배포를 명시적으로 다루지 않으며, 파일은 이름만 영문으로 바꿨습니다.

내비 알림의 네온 드라이브·LED 매트릭스 모양 글자는 갈무리(Galmuri11 Bold 2.40.3)로 그립니다. Copyright © 2019–2025 Lee Minseo ([quiple/galmuri](https://github.com/quiple/galmuri), npm `galmuri`), SIL Open Font License 1.1. 글꼴 파일은 고치지 않고 `apps/dashboard/assets/pixel/`에 넣었으며 전문은 같은 폴더의 `OFL-Galmuri.txt`입니다.

설정 → 내비 → 내비 패치는 차 안에서 순정 내비를 고칠 때 dexlib2 2.5.2(smali 프로젝트, Copyright (c) 2010 Ben Gruver 외, BSD 3-Clause, `third_party/dexlib2/LICENSE-smali.txt`)와 Guava 27.1-android·failureaccess 1.0.1(Copyright Google, Apache License 2.0, `third_party/dexlib2/LICENSE-apache-2.0.txt`)을 씁니다. jar는 고치지 않고 `third_party/dexlib2/`에 넣었으며, 빌드가 쓰는 부분만 계기판에 들어갑니다. 순정 내비 코드는 배포물에 들어가지 않고, 차에 있는 파일로 차 안에서 만듭니다.

`내 차` 화면의 일부 방식도 같은 i30 PD 포크(MIT)를 참고했습니다: 3D 반사 계산의 다항식 근사와 꺼진 램프 빛 생략(포크 v1.20 이후 커밋 9fe1a37·3a16154와 같은 방식), 번호판(포크 v1.20의 `CarPlate`; 한국 번호판 색 5종·태극 띠는 이 저장소에서 추가). 내 차 3D 속도 개선(반사 cube map `CarScene.cubeFace`, 렌더 크기 0.65, HUD 다시 그리기 줄이기; 포크 커밋 195169d·85ff7c7·dc3a405)은 sung9155 님의 실차 측정과 작업에서 가져왔습니다. 상단 바 시계의 자리 고정(12시간 오른쪽 정렬·숫자 같은 폭; 포크 PR #8·#9, 커밋 abc41c0·fef0213)은 Eddie Hyun 님의 작업입니다.

계기판의 회전각 구분, 일시적인 0 m 보정과 도착 시각 표시는 [sung9155/i30-pd-dashboard v1.34.4의 길안내 수정](https://github.com/sung9155/i30-pd-dashboard/commit/516e7b956ee85989ffb3703a369665664a693425)(MIT)을 벨로스터의 내비 메시지 형식에 맞춰 적용했습니다.

좋은 코드를 MIT로 공개해 주신 i30 PD 포팅의 sung9155 님과 Eddie Hyun 님께 감사드립니다.

## 내 차 화면의 3D 모델 (CC BY-NC-SA 4.0)

계기판 `내 차` 화면의 차 모델 `apps/dashboard/assets/car3d/`(`veloster_n.bin`·`motion.idx`·`lamp_base.png`·`lamp_glow.png`)은 "[2022 Hyundai Veloster N](https://sketchfab.com/3d-models/2022-hyundai-veloster-n-d85ea2322d814899ad5905210f2c0e5a)" by [Ddiaz Design](https://sketchfab.com/ddiaz-design), licensed under [CC BY-NC-SA 4.0](http://creativecommons.org/licenses/by-nc-sa/4.0/)을 `scripts/car3d_model.py`로 변환한 2차 저작물입니다(엔진룸 크게 축소, 폴리곤 축소(도장 면 제외), 텍스처를 정점 색으로 굽기, 바퀴 분리, 문·후드·트렁크·미러 분리, 번호판 추가, 램프 분류). 이 파일들은 프로젝트 라이선스가 아니라 같은 CC BY-NC-SA 4.0을 따르며(저작자 표시, 비영리, 동일 조건 변경 허락), 조건은 같은 폴더의 `LICENSE.txt`에 있습니다. 변환 스크립트에는 프로젝트 라이선스가 적용됩니다. 비공식 모델이며 현대자동차가 만들거나 승인한 것이 아닙니다. 주행 시 사용하는 삼각형 목록 `motion.idx`는 `scripts/car3d_motion.mjs`와 meshoptimizer로 같은 모델에서 제작했으며 모델과 동일한 이용 조건을 따릅니다.

## 계기판 차량 일러스트와 배경

공기압 화면의 `apps/dashboard/assets/tyres/side.png`·`top.png`와 ‘내 차’의 360도 배경 `apps/dashboard/assets/car3d/bg_*.jpg`와 서킷 노면 `apps/dashboard/assets/car3d/asphalt.jpg`는 OpenAI 이미지 생성 도구로 별도 제작한 비공식 이미지입니다. 실제 차량이나 장소를 촬영한 사진이 아니며 현대자동차의 공식 자료가 아닙니다. 배경은 차량 모델과 독립된 이미지이며 앱의 수평 반복과 반사에 맞춰 변환했습니다. `bg_*.cube`는 `scripts/BakeCarScenes.java`로 각 배경에서 미리 계산한 차체 반사용 이미지입니다.

## 레트로 계기판

레트로 9종의 대시보드 바탕(`apps/dashboard/assets/retro/`)은 1980년대 자동차의 내장재에서 영감을 받아 OpenAI 이미지 생성 도구로 제작했습니다. 계기판 테두리와 표시창, 눈금, 수치, 경고등은 앱에서 그립니다.

## 택시 미터기

한국형 미터기 본체와 키캡(`apps/dashboard/assets/taxi/kr.png`)은 [1991년 9월 4일 MBC 뉴스데스크](https://imnews.imbc.com/replay/1991/nwdesk/article/1851755_30445.html)에 나온 국내 전자식 미터기의 표시창과 다섯 키 배치를 참고해 [BakeTaxiFace.java](scripts/BakeTaxiFace.java)로 그렸습니다. 일본형 본체와 키캡(`apps/dashboard/assets/taxi/jp.png`)은 OpenAI 이미지 생성 도구로 제작했습니다. 표시창의 숫자와 키 문자는 앱이 그립니다. 한국형 오른쪽 명판의 N Performance는 [현대자동차 N 퍼포먼스 Shop](https://nperformanceshop.com/)의 [로고 원본](https://nperformanceshop.com/_mupe/logo-wh.png)을 사용했습니다. 원본 `apps/dashboard/art/n-performance.png`는 본체 이미지를 만들 때 사용하며 APK에는 본체에 표시한 크기로만 포함합니다.

한국형 말은 사용자가 제공한 [중앙산전 Pro-1 작동 GIF](https://mblogthumb-phinf.pstatic.net/MjAyMTEyMDVfMTcx/MDAxNjM4NjgxMjcxMzQ0.EXwRQOAokCkHcuZ47A5JyNqVBYbP40VsGmgpnWn0goYg.DizY9FjHPc7jJZA6gMXqSOdP-y0LtNyNxH6nONiE7U4g.GIF.you_are_noob/KFASA.gif?type=w966)의 다섯 자세를 따라 그린 벡터입니다. `TaxiHorse.java`에서 머리와 몸통은 계속 켜 두고 다리·발굽·꼬리의 점등 위치를 원본 순서대로 바꿉니다. 꺼진 선은 유리판에 희미하게 남습니다. 차속에 따라 100~400ms 간격으로 전환하며 정차하면 마지막 자세를 유지합니다. 원본의 (216, 236)에서 72×54픽셀씩 잘라 모은 `apps/dashboard/art/pro1.png`는 모양을 대조하는 테스트에만 사용합니다. 원본 GIF의 SHA-256은 `9c5c271324711989061f087e0afc78a96735e25aafc8efc4895a6e3ead3e4db6`입니다.

## 카세트 덱

카세트 몸체, 빈 데크 내부, VU 미터 배경, 금속 키, 재생 표시창(`apps/dashboard/assets/deck/`)은 OpenAI 이미지 생성 도구로 제작했습니다. 릴과 테이프, 눈금과 바늘, 버튼 기호, 곡 정보와 시간 표시는 앱이 그립니다. 설명서의 카세트 예시 화면에 쓰인 앨범 표지도 같은 도구로 만든 시연용 그림입니다. 앱에서는 재생 소스가 제공하는 표지를 표시합니다.

## F1 핸들

핸들 본체와 미리보기(`apps/dashboard/assets/formula/*.jpg`, `thumb/`)는 OpenAI 이미지 생성 도구로 제작한 비공식 디자인입니다. 계기와 변속등, 버튼 기호는 앱에서 그립니다. `marks/`의 팀 로고 11개는 [Formula 1의 2026년 팀 목록](https://www.formula1.com/en/teams)에 실린 흰색 로고를 구형 Android에서 표시하도록 PNG로 변환했습니다. 각 로고의 원본은 [Ferrari 예시](https://media.formula1.com/image/upload/c_lfill,w_128/q_auto/v1740000001/common/f1/2026/ferrari/2026ferrarilogowhite.webp)에서 두 곳의 `ferrari`를 해당 PNG의 확장자를 뺀 파일명으로 바꾸면 됩니다. 팀 로고의 권리는 각 권리자에게 있으며 프로젝트 라이선스에 포함되지 않습니다. Formula 1이나 각 팀이 후원하거나 승인한 앱이 아닙니다.

## Optional native HTTPS build

