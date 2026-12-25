# 카오디오 · Car Audio

[English](#english) · [계기판 안내](../README.md)

**전체 목록 → 오디오 → 26 카오디오**에서 USB·Bluetooth·iPod 음악을 재생해 보세요. 첫 화면은 NIGHTWAVE 990입니다.

**정식판 v1.20.11**에서는 여섯 데크 모두 분석창을 누를 때마다 32밴드 막대 → 상하 대칭 막대 → 바늘 미터 순으로 바뀝니다. NIGHTWAVE의 SPEC과 McIntosh의 A.S/RPT도 같은 동작을 합니다. **아래의 데크별 표시 방식은 개발판에서만 쓸 수 있습니다.**

**왼쪽으로 밀면 다음 데크**, **오른쪽으로 밀면 이전 데크**로 넘어갑니다. 각 데크의 **1~6번** 버튼으로 바로 골라도 됩니다. Blaupunkt에서는 위쪽 번호를 쓰세요. 앱을 다시 열면 마지막 데크와 데크별 표시 방식·조명색을 불러옵니다.

개발판에서는 카오디오 화면이 열린 상태에서 **상단 카오디오 탭을 다시 누르면** 다음 데크로 넘어갑니다. 6번 다음은 1번입니다. 다른 화면에서 카오디오로 돌아오면 마지막으로 선택한 데크가 열립니다.

### 순정 미디어 음량

**VOL**은 순정 내비에서 읽은 미디어 음량입니다. 음량이 바뀌면 화면의 노브도 그 값에 맞춰 돌아갑니다. 미디어 이외의 음량이 활성화됐거나 값을 읽을 수 없으면 `VOL --`로 표시합니다.

- **왼쪽 큰 노브**의 가장자리를 따라 손가락을 돌리거나, 가운데에서 위아래로 드래그하세요. 한 단계씩 조절하려면 노브 왼쪽 절반(−)이나 오른쪽 절반(+)을 짧게 누르세요.
- **Kenwood**는 왼쪽의 위(+)·아래(−) 버튼을 누르세요.

사용자가 조작할 때만 차량에 음량 변경을 요청합니다. 앱이 음량을 따로 저장하거나 시작할 때 복원하지 않습니다. 휴대폰 음량은 직접 조절하지 않습니다. 순정 음소거 중에는 **MUTE**를 표시하며 음량 변경을 보내지 않습니다. 순정 음량 연동은 실차 검증 전입니다.

### 개발판에서 표시 바꾸기

**표시창을 짧게 누르면** 현재 데크에서 다음 표시로 넘어갑니다. 버튼으로 바꿀 때는 아래 표를 참고하세요.

| 데크 | 누르는 곳 | 표시 순서 |
| --- | --- | --- |
| 1 · [NIGHTWAVE 990][night] | 상단 화면을 누르거나 왼쪽 목록에서 직접 선택 | BLUE → ICE → DISC → DIAL → ECHO → FALL → DEPTH → TRI → DIGI → RING |
| 2 · [Pioneer DEH-P940][pioneer-display] | 상단 화면 또는 DISP | SA-1(점 막대) → SA-2(시간에 따라 쌓이는 그물망) → LEVEL METER → LEVEL INDICATOR → ENT CLOCK |
| 3 · [Alpine CDA-9887R][alpine-display] | 상단 화면 또는 TITLE | LIVE(음악에 반응하는 그래프) → SONG → ARTIST → ALBUM → CLOCK → OFF(상단만 끄기) |
| 4 · [Kenwood DPX-MP4030][kenwood-display] | 파란 LCD 또는 DSP / DISP | SPEANA 1~9 → Seashore → S.A Off → S.A Scan |
| 5 · [McIntosh MX406][mx-guide] | 두 미터 중 하나, 하단 화면 또는 BND/MAG | 하단의 곡 정보 ↔ 시계. 위쪽 두 바늘은 그대로 유지됩니다. |
| 6 · [Blaupunkt Bremen SQR 46 DAB][bremen-display] | 상단 화면 또는 DIS | PLAY TIME(재생 경과) → TOTAL TIME(곡 길이) → CLOCK → ALL INFO(곡 정보 스크롤) |

- NIGHTWAVE의 **SPEC**은 상단 분석창을 끕니다. SPEC이나 상단 화면을 다시 누르면 직전 패턴으로 돌아갑니다. **DIAL**의 두 바늘은 저역과 고역, **TRI**의 세 막대는 저역·중역·고역을 나타냅니다.
- Kenwood에서는 14열 × 11행의 LCD에 각 패턴을 그립니다. **Seashore**는 재생 신호로 파도를 표현합니다. **S.A Off**는 분석창만 끕니다. **S.A Scan**은 SPEANA 1부터 Seashore까지 5초마다 자동으로 바꿉니다.
- v1.20.11에서 넘어오면 마지막 데크와 조명색을 유지합니다. 기존 표시와 가장 가까운 패턴이 있으면 그 패턴으로, 없으면 표의 첫 항목으로 시작합니다.
- 원본 앱의 화면과 기기 설명서를 참고해 계기판에 맞춘 구성입니다. NIGHTWAVE의 ICE·RING과 Pioneer의 두 스펙트럼, Kenwood의 개별 패턴은 공개 자료로 세부 모양을 확인하기 어려워 직접 설계했습니다. Kenwood의 5초 간격과 Alpine의 LIVE도 계기판에서 정한 동작입니다.

### 조명과 재생 조작법

어느 데크에서든 **표시창을 0.6초 이상 눌렀다가 떼면** 조명색이 바뀝니다. McIntosh에서는 위쪽 미터를 누르세요. 아래 표에는 계기판의 조명색 5가지와 재생 조작을 위한 단축키를 정리했습니다.

| 데크 | 조명색 | 이전 곡 · 재생/일시정지 · 다음 곡 |
| --- | --- | --- |
| 1 · NIGHTWAVE | ILLUM | 하단 SRC와 SPEC 사이의 세 버튼 |
| 2 · Pioneer | 오른쪽 노브 가운데를 길게 눌렀다 떼기 | 오른쪽 노브의 왼쪽 · 가운데 · 오른쪽을 짧게 누르기 |
| 3 · Alpine | FUNC./SETUP 짧게 누르기 | 곡 이동은 파란 버튼 맨 아래 두 개, 재생/일시정지는 노브 왼쪽 위 ▶/Ⅱ |
| 4 · Kenwood | DOLBY B NR 옆 둥근 버튼 | 곡 이동은 SRC 오른쪽 두 개, 재생/일시정지는 오른쪽 맨 아래 ▶/Ⅱ |
| 5 · McIntosh | 미터를 길게 눌렀다 떼기 | 오른쪽 노브의 왼쪽 · 가운데 · 오른쪽 |
| 6 · Blaupunkt | ILLUM 또는 MENU | 곡 이동은 MEDIA 덮개 아래 두 개, 재생/일시정지는 아래쪽 **2** |

- NIGHTWAVE의 **PEAK**와 Kenwood의 **EQ**는 최고점을 잠깐 남기는 기능을 함께 켜고 끕니다. NIGHTWAVE의 **LEVEL**은 이 데크의 그래프 감도를 0 → +3 → −3 dB 순서로 바꿉니다.
- 재생 버튼은 현재 순정 플레이어에 명령을 보냅니다. 지원 범위는 재생 소스에 따라 달라지며 CarPlay에서는 재생/일시정지를 지원하지 않습니다. 재생 소스와 음장 설정은 이 화면에서 바뀌지 않습니다.
- 음악을 재생 중이어도 내비에서 해당 재생 신호를 받지 못하면 분석창은 멈추고 곡 정보는 유지됩니다. McIntosh의 두 바늘은 같은 신호의 실효값(RMS)과 순간 최고값(피크)을 보여 줍니다. 좌우 채널별 출력, 앰프 전력(W), 실내 음압은 측정하지 않습니다. 추가 권한은 필요 없고 음원은 저장하지 않습니다.

### 원본 앱과 실제 기기의 조명 조작법

아래는 원본 설명서에 나온 조작법입니다. 계기판에서는 위의 단축키를 사용하세요.

| 원본 | 조명 조작 |
| --- | --- |
| [NIGHTWAVE 990 앱][night] | 기본 조명은 녹색입니다. 확장판에서는 FUNC로 7색 중 하나를 고르고, ILLUM으로 색 순환을 멈추거나 재개합니다. POWER는 야간 모드입니다. |
| [Pioneer DEH-P940 127쪽][pioneer-light] | 전원을 끄고 오른쪽 노브를 길게 누릅니다. 돌려서 듀얼 일루미 설정을 고른 뒤 누를 때마다 버튼이 백색과 주황색으로 바뀝니다. |
| [Alpine CDA-9887R 24·27쪽][alpine-guide] | FUNC./SETUP을 2초 이상 누르고 DISPLAY → Illumination에서 TYPE 1~5를 고릅니다. 주요 7개 버튼과 나머지 버튼의 색 조합은 파랑·초록, 초록·초록, 파랑·빨강, 주황·빨강, 빨강·빨강입니다. |
| [Kenwood DPX-MP4030 13~14쪽][kenwood] | COLOR를 누르면 Illumi가 뜹니다. 반복해서 눌러 자동 순환, 고정 12색, 사용자 RGB 중에서 고릅니다. 1초 이상 길게 누르거나 10초간 기다리면 확정됩니다. |
| McIntosh [MPM4000 8쪽][mpm-light] / [MX406][mx-guide] | 전원을 켜면 파란 미터 조명이 켜집니다. 설명서에서 사용자 색 변경 기능은 확인되지 않았습니다. |
| [Blaupunkt Bremen SQR 46 DAB 58쪽][bremen-light] | MENU → DISPLAY → COLOR에서 노브로 R·G·B를 각각 0~8로 조절해 729색을 조합합니다. DIS를 길게 누르면 밝기가 바뀝니다. |

### 데크와 참고 자료

전면 패널은 AI로 생성하고, 곡 정보와 막대·바늘은 앱에서 실시간으로 그립니다. 제조사와 제휴 없이 만든 비공식 디자인입니다. 실제 기기와 글자·버튼 배치가 다를 수 있으며, 위에 안내한 조작만 지원합니다. 아래는 개발판의 800×480 호스트 렌더러에 시험 신호를 넣은 예시입니다.

| 1 · [NIGHTWAVE 990][night] | 2 · [Pioneer carrozzeria DEH-P940][pioneer] |
| --- | --- |
| ![은색 KX-990 분석기와 MX-990 리시버](images/car-audio/night-ko.png) | ![두 개의 금속 노브와 흰색 표시창](images/car-audio/pioneer-ko.png) |
| Android 앱의 은색 2단 구성을 따라 KX-990 분석기와 MX-990 리시버를 녹색 조명으로 꾸몄습니다. | [설명서 8쪽][pioneer-guide]의 두 노브와 흰색 OEL 표시창을 참고했습니다. 상단 분석기는 계기판을 위해 따로 디자인했습니다. |
| **3 · [Alpine CDA-9887R][alpine]** | **4 · [Kenwood DPX-MP4030][kenwood]** |
| ![은색 노브와 파란색 버튼 여섯 개](images/car-audio/alpine-ko.png) | ![파란 표시창과 카세트 도어가 달린 2DIN 데크](images/car-audio/kenwood-ko.png) |
| BioLite 표시창과 [버튼 조명][alpine-guide]을 참고해 파란 버튼을 두 열로 배치했습니다. 상단 분석기는 계기판용으로 추가했습니다. | CD와 카세트가 한 몸체에 들어간 2DIN 모델입니다. 설명서 11쪽의 스펙트럼 전환 기능을 참고해 곡 정보와 분석창을 한 화면에 담았습니다. |
| **5 · McIntosh [MPM4000][mpm] / [MX406][mx]** | **6 · [Blaupunkt Bremen SQR 46 DAB][bremen]** |
| ![파란 쌍미터와 금색 테두리 노브](images/car-audio/mcintosh-ko.png) | ![검은 라디오와 주황색 조명, 상단 표시창](images/car-audio/bremen-ko.png) |
| MPM4000의 푸른 전력계 두 개와 MX406의 금색 테두리 노브를 조합했습니다. 앱의 눈금은 재생 신호의 크기를 나타냅니다. | 검은 패널, MEDIA 덮개와 작은 원형 버튼을 참고했습니다. 주황색 조명의 상단 표시창은 계기판용으로 추가했습니다. |

## English

[Dashboard guide](../README_en.md) · **Screen list → Audio → 26 Car Audio**

Play music over USB, Bluetooth or iPod. The dashboard opens on NIGHTWAVE 990 the first time.

**In the v1.20.11 release**, tapping the analyzer cycles through 32-band bars, mirrored bars and twin meters on all six decks. SPEC on NIGHTWAVE and A.S/RPT on McIntosh do the same. **The deck-specific displays below are available in the development build only.**

**Swipe left for the next deck** or **right for the previous one**. Tap **1–6** to jump directly to a deck. On Blaupunkt, use the upper row of numbers. The dashboard remembers the last deck and each deck’s display mode and lighting color across restarts.

In the development build, **tap the active Car Audio tab again** to switch to the next deck. Deck 6 wraps around to deck 1. Returning to Car Audio from another screen opens the last deck you selected.

### Factory media volume

**VOL** shows the media volume reported by the vehicle’s head unit. The on-screen knob turns to match that reading. `VOL --` appears when another audio channel is active or the reading is unavailable.

- Trace the rim of the **large left knob**, or drag up or down from its center. Tap the left half (−) or right half (+) for a single step.
- On **Kenwood**, use the up (+) and down (−) buttons on the left.

The dashboard sends volume commands only when you operate these controls. It never saves or restores volume and does not control phone volume directly. While the head unit is muted, **MUTE** appears and the controls send no volume changes. In-car verification of volume control is pending.

### Changing displays in the development build

**Tap the display** to advance to the next mode for the current deck. You can also use the buttons listed below.

| Deck | Where to tap | Display order |
| --- | --- | --- |
| 1 · [NIGHTWAVE 990][night] | Tap the upper display or pick a pattern from the list on the left | BLUE → ICE → DISC → DIAL → ECHO → FALL → DEPTH → TRI → DIGI → RING |
| 2 · [Pioneer DEH-P940][pioneer-display] | Upper display or DISP | SA-1 (dotted bars) → SA-2 (wireframe history) → LEVEL METER → LEVEL INDICATOR → ENT CLOCK |
| 3 · [Alpine CDA-9887R][alpine-display] | Upper display or TITLE | LIVE (audio visualization) → SONG → ARTIST → ALBUM → CLOCK → OFF (upper display only) |
| 4 · [Kenwood DPX-MP4030][kenwood-display] | Blue LCD or DSP / DISP | SPEANA 1–9 → Seashore → S.A Off → S.A Scan |
| 5 · [McIntosh MX406][mx-guide] | Either meter, lower display or BND/MAG | Track information ↔ clock on the lower display. Both meters stay in place. |
| 6 · [Blaupunkt Bremen SQR 46 DAB][bremen-display] | Upper display or DIS | PLAY TIME (elapsed) → TOTAL TIME (track duration) → CLOCK → ALL INFO (scrolling track details) |

- On NIGHTWAVE, tap **SPEC** to turn off the upper analyzer. Tap SPEC or the upper display to resume the previous pattern. **DIAL** shows low and high frequencies on two needles. **TRI** splits the signal into bass, midrange and treble.
- Kenwood uses a 14-column, 11-row LCD. **Seashore** draws waves from the playback signal. **S.A Off** turns off only the analyzer. **S.A Scan** starts at SPEANA 1, changes patterns every five seconds and repeats after Seashore.
- When you move from v1.20.11, the dashboard keeps the selected deck and lighting colors. It maps the old display to a similar pattern where available and otherwise uses the first option listed above.
- The layouts adapt the original app and receiver manuals to the dashboard. Public references show limited detail for NIGHTWAVE’s ICE and RING, Pioneer’s two spectrum displays and Kenwood’s individual patterns. The dashboard uses its own interpretations of those graphics, a five-second Kenwood scan interval and a custom LIVE view on Alpine.

### Lighting and playback controls

On any deck, **hold the display for at least 0.6 seconds and release** to change the lighting color. Use an upper meter on McIntosh. The table lists shortcuts for the dashboard’s five lighting colors and playback controls.

| Deck | Lighting | Previous · play/pause · next |
| --- | --- | --- |
| 1 · NIGHTWAVE | ILLUM | Three keys between SRC and SPEC on the bottom row |
| 2 · Pioneer | Hold the center of the right knob and release | Tap the left edge · center · right edge of the right knob |
| 3 · Alpine | Tap FUNC./SETUP | Bottom pair of blue keys to skip, ▶/Ⅱ at the upper left of the knob to play/pause |
| 4 · Kenwood | Round button beside DOLBY B NR | Pair to the right of SRC to skip, ▶/Ⅱ at bottom right to play/pause |
| 5 · McIntosh | Hold a meter and release | Left edge · center · right edge of the right knob |
| 6 · Blaupunkt | ILLUM or MENU | Pair under the MEDIA door to skip, **2** on the lower unit to play/pause |

- **PEAK** on NIGHTWAVE and **EQ** on Kenwood share a setting that briefly holds peak markers. **LEVEL** on NIGHTWAVE cycles the display sensitivity of this deck through 0, +3 and −3 dB.
- Playback keys send commands to the vehicle’s current player. Support varies by source. CarPlay has no play/pause control here. This screen leaves source selection and EQ unchanged.
- If the vehicle stops providing a signal for the current track, the analyzer stops and the track information stays visible. The two McIntosh needles show RMS and peak levels from the same waveform. They do not measure individual stereo channels, amplifier output in watts or cabin sound pressure. The screen requires no additional permissions and saves no audio.

### Lighting on the original app and receivers

These are the original controls described in the manuals. Use the shortcuts above on the dashboard.

| Original | Lighting controls |
| --- | --- |
| [NIGHTWAVE 990 app][night] | The default lighting is green. The upgrade offers seven colors via FUNC. ILLUM pauses or resumes color cycling. POWER activates night mode. |
| [Pioneer DEH-P940, p. 127][pioneer-light] | With power off, hold the right knob. Turn to the dual illumination setting and press to switch the buttons between white and orange. |
| [Alpine CDA-9887R, pp. 24, 27][alpine-guide] | Hold FUNC./SETUP for at least two seconds and select DISPLAY → Illumination. Types 1–5 pair the seven main keys with the other keys in blue/green, green/green, blue/red, amber/red or red/red. |
| [Kenwood DPX-MP4030, pp. 13–14][kenwood] | Press COLOR to display Illumi. Press again to cycle through automatic scanning, 12 fixed colors and custom RGB. Hold for at least one second or wait ten seconds to confirm. |
| McIntosh [MPM4000, p. 8][mpm-light] / [MX406][mx-guide] | The blue meters light up with power. The manuals do not describe a user-selectable color setting. |
| [Blaupunkt Bremen SQR 46 DAB, p. 58][bremen-light] | Open MENU → DISPLAY → COLOR. Turn the knob to set each RGB channel from 0 to 8 for 729 combinations. Hold DIS to change brightness. |

### Decks and design references

The dashboard draws track details, bars and needles live over AI-generated faceplates. These unofficial designs have no manufacturer affiliation. Lettering and button positions may differ from the hardware. Only the controls listed above are active. The screenshots show the development build with a test signal in the 800×480 host renderer.

| 1 · [NIGHTWAVE 990][night] | 2 · [Pioneer carrozzeria DEH-P940][pioneer] |
| --- | --- |
| ![Silver KX-990 analyzer and MX-990 receiver](images/car-audio/night-en.png) | ![Twin metal knobs and a white display](images/car-audio/pioneer-en.png) |
| The silver KX-990 analyzer and MX-990 receiver follow the Android app’s two-piece layout, with green backlighting. | The lower deck borrows the twin knobs and white OEL display from the [original receiver][pioneer-guide]. The upper analyzer is a custom design for this dashboard. |
| **3 · [Alpine CDA-9887R][alpine]** | **4 · [Kenwood DPX-MP4030][kenwood]** |
| ![Silver dial and six blue keys](images/car-audio/alpine-en.png) | ![Double-DIN receiver with a blue display and cassette door](images/car-audio/kenwood-en.png) |
| A BioLite-style display and two columns of [illuminated keys][alpine-guide] sit below a custom analyzer designed for this dashboard. | This double-DIN receiver combines CD and cassette in one unit. The display pairs track details with a switchable analyzer inspired by page 11 of the manual. |
| **5 · McIntosh [MPM4000][mpm] / [MX406][mx]** | **6 · [Blaupunkt Bremen SQR 46 DAB][bremen]** |
| ![Twin blue meters and gold-rimmed knobs](images/car-audio/mcintosh-en.png) | ![Black radio with amber lighting and an upper display](images/car-audio/bremen-en.png) |
| The design pairs the MPM4000’s blue power meters with the MX406’s gold-rimmed knobs. The dashboard scales show playback signal levels. | The lower radio retains the black panel, MEDIA door and small round buttons. The amber-lit upper display is a custom addition for this dashboard. |

[night]: https://play.google.com/store/apps/details?id=jp.midnight.deck
[pioneer]: https://jpn.pioneer/ja/carrozzeria/archives/products/deh_p940/03.html
[pioneer-guide]: https://jpn.pioneer/ja/support/manual/manual_pdf.php?m_id=3834#page=8
[alpine]: https://www.alpine.co.uk/p/Products/SingleView/CDA-9887R
[alpine-guide]: https://www.alpine.co.uk/fileadmin/user_upload/manuals/car_audio_manuals/CDA-9887R/OM_CDA-9887R_EN.pdf#page=29
[kenwood]: https://somanuals.com/html/21/Kenwood-DPX-MP4030-User-Manual.html
[mpm]: https://www.sinergy.us/Mcintosh/MPM4000/MPM4000om.pdf#page=14
[mx]: https://www.sinergy.us/Mcintosh/MPM4000/Carsources.pdf#page=2
[bremen]: https://www.brl.se/bilder/artiklar/pdf/873BREMENSQR46DAB.pdf#page=33
[pioneer-light]: https://jpn.pioneer/ja/support/manual/manual_pdf.php?m_id=3834#page=127
[mpm-light]: https://www.sinergy.us/Mcintosh/MPM4000/MPM4000om.pdf#page=8
[mx-guide]: https://www.notice-facile.com/en/manual/1244443/mcintosh%2Bmx406
[bremen-light]: https://www.brl.se/bilder/artiklar/pdf/873BREMENSQR46DAB.pdf#page=58
[pioneer-display]: https://jpn.pioneer/ja/support/manual/manual_pdf.php?m_id=3834#page=120
[alpine-display]: https://www.alpine.co.uk/fileadmin/user_upload/manuals/car_audio_manuals/CDA-9887R/OM_CDA-9887R_EN.pdf#page=25
[kenwood-display]: https://www.manualslib.com/manual/85968/Kenwood-Dpx-3030.html?page=11
[bremen-display]: https://www.brl.se/bilder/artiklar/pdf/873BREMENSQR46DAB.pdf#page=43
