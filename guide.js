'use strict';
const byId = (id) => document.getElementById(id);
const icons = {
  github:
    '<path fill="currentColor" stroke="none" d="M12 1a11 11 0 0 0-3.48 21.44c.55.1.75-.23.75-.53v-2.06c-3.06.66-3.71-1.3-3.71-1.3-.5-1.27-1.22-1.61-1.22-1.61-1-.68.08-.67.08-.67 1.1.08 1.68 1.13 1.68 1.13.98 1.68 2.57 1.2 3.2.91.1-.71.39-1.2.7-1.47-2.45-.28-5.02-1.22-5.02-5.44 0-1.2.43-2.18 1.13-2.95-.11-.28-.49-1.4.11-2.91 0 0 .92-.3 3.03 1.13a10.5 10.5 0 0 1 5.5 0c2.1-1.42 3.02-1.13 3.02-1.13.6 1.51.23 2.63.12 2.91.7.77 1.13 1.75 1.13 2.95 0 4.23-2.58 5.15-5.03 5.43.4.34.75 1 .75 2.03v3.05c0 .3.2.64.76.53A11 11 0 0 0 12 1Z"/>',
  download: 'M12 3v12m-5-5 5 5 5-5M4 15v4a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-4',
  external: 'M6 18 18 6H7m11 0v11',
  arrow: 'M3 12h17m-7-7 7 7-7 7',
  menu: 'M3 6h18M3 12h18M3 18h18',
  up: 'M12 21V3m-7 7 7-7 7 7',
  down: 'M5 9l7 7 7-7',
  left: 'M15 5l-7 7 7 7',
  right: 'M9 5l7 7-7 7',
  play: '<path fill="currentColor" d="M5 3.8v16.4a1 1 0 0 0 1.5.9L20 12.9a1 1 0 0 0 0-1.8L6.5 2.9a1 1 0 0 0-1.5.9Z"/>',
  pause: '<path stroke-width="4.4" d="M8 5v14M16 5v14"/>',
  expand: 'M9 4H4v5m11-5h5v5M4 15v5h5m6 0h5v-5',
  close: 'M5 5l14 14M5 19 19 5',
  reset: 'M4 4v6h6M4 10a8.3 8.3 0 1 1 1 7',
  meters: 'M3 18a10 10 0 1 1 18 0H3Zm9-4 4-5M5 13h1m1-5 1 1m4-3v1m6 6h1',
  tacho: '<circle cx="12" cy="12" r="9.2"/><path d="M12 17v.5M6 12a6 6 0 0 1 6-6m.1 6 4.4-4.5"/>',
  df: '<circle cx="12" cy="12" r="5.5"/><path d="M6 7a5 5 0 0 0 0 10M18 7a5 5 0 0 1 0 10M12 12l1-2"/>',
  retro: 'M2 6h20v12H2zM6 10h4v4H6zm8 0h4m-4 4h2m2 0h.1',
  pixel: 'M3 11h2V8h2V5h10v3h2v3h2v8h-4v-2H7v2H3zm2 0h14M7 14h1m8 0h1',
  tune: 'M5 3v5m0 4v9m7-18v11m0 4v3m7-18v2m0 4v12M2 8h6v4H2zm7 6h6v4H9zm7-9h6v4h-6z',
  flag: 'M5 21V4c5-4 9 4 15 0v10c-6 4-10-4-15 0',
  turn: 'M12 21V10q0-4 4-4h5m-4-4 4 4-4 4M4 17l3-3-3-3m3 3H2',
  music: 'M9 16V5l12-2v11M9 16a3.5 3 0 1 0 0 .1m12-2a3.5 3 0 1 0 0 .1M9 9l12-2',
  grid: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
  info: '<circle cx="12" cy="12" r="9.5"/><path d="M12 11v6m0-10v.5"/>',
  lock: '<rect x="4" y="10" width="16" height="11" rx="2"/><path d="M7 10V8a5 5 0 1 1 10 0v2m-5 4v3"/>',
  search: '<circle cx="10.5" cy="10.5" r="7.5"/><path d="m16 16 5 5"/>',
  copy: '<rect x="8" y="8" width="13" height="13" rx="2"/><path d="M4 15H3V4a1 1 0 0 1 1-1h11v1"/>',
};
function icon(name) {
  const shape = icons[name];
  return (
    '<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round">' +
    (shape.startsWith('<') ? shape : '<path d="' + shape + '"/>') +
    '</svg>'
  );
}
document.querySelectorAll('[data-icon]').forEach((el) => (el.innerHTML = icon(el.dataset.icon)));

const nav = byId('nav'),
  hamburger = byId('hamburger');
function openNav(open) {
  hamburger.setAttribute('aria-expanded', open);
  hamburger.setAttribute('aria-label', open ? '메뉴 닫기' : '메뉴 열기');
  hamburger.firstElementChild.innerHTML = icon(open ? 'close' : 'menu');
  nav.classList.toggle('open', open);
}
hamburger.onclick = () => openNav(!nav.classList.contains('open'));
document.addEventListener('click', (e) => {
  if (!e.composedPath().includes(hamburger) && nav.classList.contains('open')) openNav(false);
});
document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape' && nav.classList.contains('open')) {
    openNav(false);
    hamburger.focus();
  }
});
const anchors = Array.from(nav.children, (link) => [link, document.querySelector(link.hash)]);
function markSection() {
  let current = anchors[0][0];
  for (const [link, section] of anchors) if (section.getBoundingClientRect().top <= 120) current = link;
  if (innerHeight + scrollY >= document.documentElement.scrollHeight - 5) current = anchors.at(-1)[0];
  if (!current.hasAttribute('aria-current')) {
    nav.querySelector('[aria-current]').removeAttribute('aria-current');
    current.setAttribute('aria-current', 'location');
  }
}
addEventListener('scroll', markSection, { passive: true });
markSection();

function activate(parent, index) {
  Array.from(parent.children).forEach((b, i) => b.setAttribute('aria-pressed', index === i));
}
function bindChoice(id, choose) {
  const group = byId(id);
  Array.from(group.children).forEach((b, i) => {
    b.onclick = () => {
      activate(group, i);
      choose(i);
    };
  });
}

// Public numbers and categories follow DashboardPage.number() and group(), not asset IDs.
const groups = ['전체', '주행 데이터', '레이스', '스타일', '기록·택시', '내 차·네온', '오디오'];
const tapes = [
  ['기본', 'default'],
  ['JVC KD-A7', 'a7'],
  ['JVC KD-65', '65'],
  ['JVC KD-85', '85'],
  ['JVC KD-D4', 'd4'],
  ['Sony TC-RX80ES', 'sony'],
  ['Yamaha KX-W602', 'yamaha'],
];
const decks = [
  ['NIGHTWAVE 990', 'night', '왼쪽 목록으로 10가지 패턴을 고르고 SPEC으로 분석창을 끄거나 켭니다. 조명색은 ILLUM으로 바꾸세요. 하단 SRC와 SPEC 사이의 세 버튼으로 재생을 제어합니다.'],
  ['Pioneer DEH-P940', 'pioneer', 'DISP로 5가지 화면을 전환합니다. 오른쪽 노브 가운데를 길게 눌렀다 떼면 조명색이 바뀝니다. 왼쪽·가운데·오른쪽을 짧게 누르면 이전 곡·재생 또는 일시정지·다음 곡입니다.'],
  ['Alpine CDA-9887R', 'alpine', 'TITLE로 LIVE·곡명·가수·앨범·시계·상단 끄기를 고릅니다. FUNC./SETUP을 짧게 눌러 조명색을 바꾸세요. 파란 버튼 맨 아래 두 개로 곡을 넘기고 노브 왼쪽 위에서 재생·일시정지합니다.'],
  ['Kenwood DPX-MP4030', 'kenwood', 'DSP/DISP로 패턴을 고르세요. S.A Scan은 5초마다 바뀝니다. 음량은 왼쪽 위·아래 버튼으로, 조명색은 DOLBY B NR 옆 둥근 버튼으로 조절하세요. SRC 오른쪽 두 개로 곡을 넘깁니다.'],
  ['McIntosh MPM4000 / MX406', 'mcintosh', '바늘은 유지됩니다. 하단 표시를 누르면 곡 정보와 시계가 바뀝니다. 오른쪽 노브의 왼쪽·가운데·오른쪽을 눌러 이전 곡·재생 또는 일시정지·다음 곡을 선택하세요.'],
  ['Blaupunkt Bremen SQR 46 DAB', 'bremen', 'DIS로 경과 시간·전체 길이·시계·전체 정보를 고릅니다. 데크 선택은 위쪽 번호를 사용하세요. ILLUM이나 MENU로 조명색을 바꾸고 MEDIA 덮개 아래 두 개로 곡을 넘깁니다. 아래쪽 2번이 재생·일시정지입니다.'],
];
const screens = [
  [
    '전체 조망',
    1,
    '01-overview',
    '속도와 기어, 온도와 배터리, 바퀴별 정보를 한눈에 봅니다. 받은 적이 없는 값은 대시로 표시합니다. 수신이 끊기면 마지막 표시가 실제 상태와 다를 수 있습니다.',
  ],
  [
    'F1',
    2,
    '02-f1',
    '하단 로고나 팀 이름을 눌러 핸들 12종 중 하나를 고르세요. 작은 계기를 누르면 항목이 바뀌고, 위쪽 − / + 버튼으로 목표 RPM을 100씩 조절합니다. 왼쪽 아래의 곡 정보를 눌러 음악을 펼치세요.',
    { '핸들 선택': 'f1-wheels-ko', 음악: 'f1-media-ko' },
  ],
  [
    '게이지',
    1,
    '03-gauges',
    '칸을 누르고 분류와 표시 항목을 선택하세요. 원형·막대·숫자 모양을 미리 보고 위치를 바꿀 수 있습니다. 기본값으로 되돌리기는 선택한 칸만 초기화합니다.',
    { '표시 항목': 'gauge-reading-ko', '모양 선택': 'gauge-style-ko' },
  ],
  [
    '그래프',
    1,
    '04-graphs',
    '표시할 신호를 길게 눌러 바꾸세요. 같은 시점에 RPM과 가속 페달, 온도가 어떻게 변했는지 선의 흐름을 따라 비교할 수 있습니다.',
  ],
  [
    '퍼포먼스',
    1,
    '05-performance',
    '회전계와 속도계 사이에 현재 기어가 표시됩니다. 오른쪽 차량 그림에서 네 바퀴의 공기압을, 아래에서 온도와 스로틀, G 포스를 확인하세요.',
  ],
  [
    '택시',
    4,
    '06-taxi',
    '종료 후 1시간 미만에 다시 켜면 이전 요금이 이어집니다. 즐겨찾기에 등록한 택시는 플로팅 창만 켜도 집계를 시작합니다. 계기판 홈을 눌러도 플로팅 창이 남아 있으면 계속 집계합니다. 등록하지 않으면 직접 열 때마다 새 운행으로 시작합니다. 도트 표시등을 누르면 빈차·예약·휴무 순으로 바뀝니다. 아래 다섯 번째 키로 일본형과 전환해도 거리와 시간은 이어집니다. 한국 출발 지역과 도쿄 요금을 함께 계산하며 요금은 참고용입니다.',
    { 일본형: '06-taxi-jp' },
  ],
  [
    '기록',
    4,
    '07-records',
    '0→100, 60→100, 80→120 km/h 가속 시간과 최고값을 살펴보세요. 상위 기록 5개를 날짜와 함께 보관합니다. 측정은 허가된 폐쇄 코스에서만 하세요.',
  ],
  [
    '레이스',
    2,
    '08-race',
    '변속 표시와 공기압, G볼, 조향각을 함께 봅니다. 작은 칸을 길게 눌러 값을 바꾸세요. 오른쪽 위 속도 칸을 누르면 음악 제어가 열리고, 다시 누르면 타이어와 조향 정보가 돌아옵니다.',
  ],
  [
    '람다',
    2,
    '09-lambda',
    'Λ 모양 눈금이 엔진 회전수를 나타냅니다. 중앙 속도와 기어를 보면서 RPM이 변하는 흐름을 읽으세요.',
  ],
  [
    '타코',
    2,
    '10-tacho',
    '원형 회전계 중심에서 기어와 RPM을, 아래에서 속도를 읽습니다. 바깥쪽에는 부스트와 흡기·냉각수·오일 온도, 페달과 다운시프트 정보가 표시됩니다.',
  ],
  [
    '네온 드라이브',
    5,
    '11-neon',
    '속도와 변속을 픽셀 아트 속 차량으로 보여 줍니다. 화면을 누르면 설정과 돌아가기 버튼이 나타납니다. 내비 안내 사용 시 회전 지점 300 m 안에서 픽셀 안내가 표시됩니다.',
  ],
  [
    '나이트',
    3,
    '12-night',
    '밤에 필요한 정보만 크게 남긴 화면입니다. 속도 숫자 주위의 빛이 엔진 회전수에 따라 달라집니다.',
  ],
  [
    'HUD',
    3,
    '14-hud',
    '전투기 HUD를 닮은 눈금으로 속도와 회전수, 기어를 확인합니다. 내비 화면 안에서 동작합니다.',
  ],
  [
    'G 원',
    2,
    '15-gcircle',
    '점의 가로 위치는 좌우 가속도, 세로 위치는 앞뒤 가속도를 나타냅니다. 점이 지나간 꼬리를 따라 가속과 제동, 코너의 변화를 읽으세요.',
  ],
  [
    '워프',
    3,
    '16-warp',
    '우주선 조종석처럼 펼쳐지는 시각 효과와 함께 주행 값을 표시합니다. 상단의 다른 탭이나 전체 목록에서 화면을 전환하세요.',
  ],
  [
    '드래그',
    2,
    '17-drag',
    '폐쇄 코스에서 정차 후 측정 준비를 누르고 안전 안내를 확인하세요. 브레이크를 밟고 가속 페달에서 발을 뗀 채 1.5초 정차하세요. 녹색 신호 뒤 브레이크를 놓고 가속 페달을 밟을 때부터 12초간 속도와 RPM을 기록합니다. 종목별 순위는 참여 동의 없이도 볼 수 있습니다.',
    { '변속 기록': 'trace-ko', '종목별 순위': '17-drag-rank' },
  ],
  [
    '카세트',
    6,
    '18-cassette',
    '테이프·덮개나 열린 카세트 탭을 누르면 다음 데크로 넘어갑니다. 좌우로 밀어도 됩니다. 같은 앨범에서는 릴이 멈췄다가 오토리버스 소리와 함께 반대로 감깁니다. 새 데크 6종은 하단에 표지를 보여 주며 앨범이 바뀌면 덮개가 열리고 새 테이프가 들어갑니다.',
    Object.fromEntries(tapes.slice(1).map(([name, id]) => [name, '18-cassette-' + id])),
  ],
  [
    '쇼',
    2,
    '19-show',
    '출력 곡선과 부스트, G 원을 한 화면에 표시합니다. 출력과 부스트는 차량 신호에서 계산한 참고값입니다.',
  ],
  [
    '서킷',
    2,
    '20-circuit',
    '기본 서킷 6곳은 내 기록이 없어도 랩·섹터 순위를 볼 수 있습니다. 직접 만든 코스에는 순위가 없습니다. 와인딩은 6개 코스에서 방향별 통과 횟수를 비교합니다. 가상 주행은 인제 스피디움 예시입니다.',
    { '랩·섹터 순위': '20-circuit-rank' },
  ],
  [
    '내 차',
    5,
    '21-car3d',
    '시작할 때 로딩 화면에 멈추던 문제를 고쳤습니다. 상단에서 색상·배경·번호판과 시점을 바꾸세요. 자동은 시속 4 km부터 여섯 시점을 순회합니다. 모형 조작으로 문이나 램프를 바꿔도 화면 속 모델에만 반영됩니다.',
    { '도어·후드': '21-car3d-doors', 트렁크: '21-car3d-hatch' },
  ],
  [
    '레트로',
    3,
    '22-retro-1',
    '화면 오른쪽은 다음, 왼쪽은 이전 디자인으로 전환합니다. 첫 화면에서 왼쪽을 누르면 VFD가 나옵니다. 레인보우·원근 도로·VFD에는 브라운관 시작 효과가 있습니다.',
    {
      '그린 아크': '22-retro-2',
      '곡선 타코': '22-retro-3',
      'LED 매트릭스': '22-retro-4',
      레인보우: '22-retro-5',
      '원근 도로': '22-retro-6',
      '앰버 트리플': '22-retro-7',
      '트윈 서클': '22-retro-8',
      VFD: '22-retro-9',
    },
  ],
  [
    'N 에이펙스',
    1,
    '23-apex-corner',
    '왼쪽은 속도·기어·RPM으로 고정됩니다. 오른쪽을 전환해 코너의 2초 G 궤적, 엔진의 10초 부스트 그래프, 네 타이어의 공기압과 휠 속도를 확인하세요.',
    { 엔진: '23-apex-engine', 타이어: '23-apex-tyres' },
  ],
  [
    'DF게이지',
    3,
    '24-racer',
    '전체 화면을 한 번 누르고 +와 ×로 1~3개를 배치하세요. 게이지를 누르면 BF·A1·RS II·N2+ 스타일과 조명, 시작·종료 연출과 표시 항목을 고를 수 있습니다. 터보는 계산한 양압만 표시합니다.',
    { 편집: '24-racer-editor', 길안내: 'guidance-df-ko' },
  ],
  [
    'ECO',
    1,
    '25-eco',
    '원 안은 순간 연비, 테두리는 평균 대비 효율입니다. 5 km/h 미만에서는 시간당 소비량으로 바뀝니다. 목표 연비와 단가(기본 1,650원/L)를 조절하고 아래에서 최근 2분이나 엔진 그래프를 확인하세요. 즐겨찾기에 두면 플로팅 창으로 시작해도 연비를 집계합니다.',
  ],
  [
    '레트로오디오',
    6,
    '26-namp',
    '재생기 본문을 왼쪽으로 밀면 다음 스킨, 오른쪽으로 밀면 이전 스킨이 열립니다. 로고나 제목줄을 눌러도 됩니다. Winamp와 제트오디오는 처음부터 10밴드 EQ를 보여 줍니다. 다른 스킨에서는 EQ로 같은 설정을 여세요. RealPlayer 8의 오른쪽을 누르면 불꽃·파형·막대를 전환합니다. Windows Media Player와 곰플레이어는 영상 부분을 누르면 각각 4개 장면이 바뀝니다.',
    { '제트오디오': '26-audio-1', 'RealPlayer 8': '26-audio-2', 'Windows Media Player': '26-audio-3', '곰플레이어': '26-audio-4' },
  ],
  [
    '카오디오',
    6,
    'car-audio-' + decks[0][1],
    '카오디오 탭을 다시 누르면 다음 데크로 바뀝니다. 좌우로 밀거나 1~6번으로 골라도 됩니다. 표시창을 짧게 누르면 데크별 표시가, 0.6초 이상 눌렀다 떼면 조명색이 바뀝니다.',
    Object.fromEntries(decks.slice(1).map(([name, id]) => [name, 'car-audio-' + id])),
  ],
  [
    'N 콕핏',
    3,
    '28-cockpit-road',
    '가운데를 누르면 로드 → 내비 → GT3로 바뀝니다. 로드와 내비의 아래쪽을 누르면 네 바퀴의 온도와 공기압이 나옵니다. 내비의 전방 도로는 순정 내비 패치가 신호를 보낼 때 표시되며 목적지 경로와 다를 수 있습니다.',
    { 내비: '28-cockpit-nav', GT3: '28-cockpit-gt3' },
  ],
];
const imagePath = (name) => 'assets/screens/' + name + '.webp?v=2.0.0';
const two = (n) => String(n).padStart(2, '0');
const gallery = byId('gallery'),
  more = byId('more'),
  viewer = byId('viewer');
let filtered = [],
  expanded = false,
  currentScreen = 1,
  sequence = [];
function drawTiles() {
  gallery.replaceChildren();
  for (const number of filtered.slice(0, expanded ? undefined : 6)) {
    const [name, , image] = screens[number - 1];
    const tile = document.createElement('button');
    tile.className = 'tile';
    tile.innerHTML =
      '<img src="' +
      imagePath(image) +
      '" alt="" loading="lazy" width="800" height="480"><strong><span>' +
      two(number) +
      '</span>' +
      name +
      '<i data-icon="expand">' +
      icon('expand') +
      '</i></strong>';
    tile.onclick = () => showScreen(number, filtered);
    gallery.append(tile);
  }
  more.hidden = filtered.length !== screens.length;
  more.setAttribute('aria-expanded', expanded);
  more.firstChild.textContent = expanded ? '목록 접기' : filtered.length + '개 모두 펼치기';
}
function filter(group) {
  filtered = screens.map((_, i) => i + 1).filter((n) => !group || screens[n - 1][1] === group);
  expanded = group !== 0;
  drawTiles();
}
byId('filters').innerHTML = groups.map((n) => '<button>' + n + '</button>').join('');
bindChoice('filters', filter);
byId('filters').firstChild.click();
more.onclick = () => {
  expanded = !expanded;
  drawTiles();
  if (!expanded) byId('screens').scrollIntoView();
  else gallery.children[6].focus({ preventScroll: true });
};

document.querySelector('a[href="#screens"]').onclick = () => {
  byId('filters').firstChild.click();
  expanded = true;
  drawTiles();
};
function showScreen(number, order = screens.map((_, i) => i + 1)) {
  currentScreen = number;
  sequence = order;
  const [name, group, image, info, extra] = screens[number - 1];
  const variants = byId('variants');
  variants.replaceChildren();
  byId('path').textContent = '전체 목록  ›  ' + groups[group] + '  ›  ' + two(number) + ' ' + name;
  byId('view-title').textContent = two(number) + '  ' + name;
  byId('page-count').textContent = two(order.indexOf(number) + 1) + ' / ' + two(order.length);
  const first = { 6: '한국형', 17: tapes[0][0], 21: '트윈 포드', 22: '코너', 25: 'Winamp', 26: decks[0][0], 27: '로드' }[number] || '기본 화면';
  const images = Object.entries({ [first]: image, ...extra });
  function select(i) {
    activate(variants, i);
    byId('detail').textContent = number === 26 ? info + ' ' + decks[i][2] : info;
    byId('view-image').alt = name + ' ' + images[i][0] + ' 모의 데이터 예시';
    byId('view-image').src = imagePath(images[i][1]);
  }
  if (extra) {
    variants.innerHTML = images.map(([name]) => '<button>' + name + '</button>').join('');
    bindChoice('variants', select);
  }
  select(0);
  if (!viewer.open) viewer.showModal();
  viewer.scrollTop = 0;
}
function stepScreen(delta) {
  const next = (sequence.indexOf(currentScreen) + delta + sequence.length) % sequence.length;
  showScreen(sequence[next], sequence);
}
byId('previous').onclick = () => stepScreen(-1);
byId('next').onclick = () => stepScreen(1);
byId('close').onclick = () => viewer.close();
viewer.onkeydown = (e) => {
  if (e.key === 'ArrowLeft') stepScreen(-1);
  if (e.key === 'ArrowRight') stepScreen(1);
};
viewer.onclick = (e) => {
  if (e.target !== viewer) return;
  const box = viewer.getBoundingClientRect();
  if (e.clientX < box.left || e.clientX > box.right || e.clientY < box.top || e.clientY > box.bottom)
    viewer.close();
};

const desktopConnection =
  '차와 컴퓨터를 연결하고 창 설치기에서 설치를 누르세요. 최대 5분 동안 차를 기다립니다. ADB가 없으면 Google 플랫폼 도구를 받는 안내가 나옵니다. 콘솔 설치기는 USB를 연결한 뒤 안내에 따라 Enter를 누르세요.';
const installers = [
  {
    file: 'windows.zip',
    launch:
      'ZIP을 모두 풀고 N계기판설치.cmd를 더블클릭하세요. 창이 열리지 않으면 같은 폴더의 설치.cmd를 실행하세요.',
    connection: desktopConnection,
    help: 'Windows 장치 관리자에 ‘알 수 없는 장치’가 보이면 설치기의 Google USB 드라이버 안내를 따르세요. android_winusb.inf에서 Android ADB Interface를 지정합니다.',
    hash: 'certutil -hashfile vn-installer-windows.zip SHA256',
  },
  {
    file: 'mac.zip',
    launch:
      '압축을 풀고 N 계기판 설치.app을 엽니다. 임시 서명 앱이라 경고가 뜰 수 있습니다. 출처와 체크섬을 확인하세요. 콘솔 설치기는 설치.command입니다.',
    connection: desktopConnection,
    help: 'Mac의 시스템 정보 → USB에서 장치를 확인하세요. Telechips / DiPO로 표시된 사례가 있습니다. 장치가 없다면 케이블과 어댑터부터 확인하세요.',
    hash: 'shasum -a 256 vn-installer-mac.zip',
  },
  {
    file: 'linux.zip',
    launch:
      'ZIP을 풀고 해당 폴더의 터미널에서 bash install.sh를 실행하세요. ADB가 없으면 설치 안내가 나옵니다. 라즈베리파이에서도 사용할 수 있습니다.',
    connection:
      '차와 컴퓨터를 연결하고 터미널에 USB 연결 안내가 나오면 Enter를 누르세요. 연결 확인과 두 앱 설치가 순서대로 진행됩니다.',
    help: 'no permissions가 뜨면 설치기가 제안하는 차량 전용 USB 권한 규칙(udev)을 확인하세요. 규칙을 적용한 뒤 안내에 따라 케이블을 뺐다가 다시 꽂으세요.',
    hash: 'sha256sum vn-installer-linux.zip',
  },
  {
    file: 'android.apk',
    launch:
      'Android 8.0 이상 폰이나 태블릿에 APK를 설치하세요. OTG 어댑터를 준비하고 기기에 OTG 설정이 있으면 켜세요. v2.0.0 Android 설치기로 실차 설치는 미확인입니다.',
    connection:
      '폰에서 N 계기판 설치 앱을 열고 설치를 누르세요. 안내에 맞춰 폰에 OTG 어댑터를 꽂고 차량과 데이터 케이블로 연결합니다. 폰의 USB 접근 요청을 확인한 뒤 허용하세요.',
    help: '폰에 USB 접근 요청이 떴는지 확인하세요. 요청이 없으면 폰의 USB 호스트(OTG) 지원 여부와 어댑터, 데이터 케이블을 확인하세요.',
  },
];
bindChoice('tasks', (index) => {
  document.querySelectorAll('.task').forEach((node, i) => (node.hidden = i !== index));
});
const platforms = byId('platforms');
bindChoice('platforms', (index) => {
  const { file, launch, connection, help, hash } = installers[index];
  const name = 'vn-installer-' + file;
  byId('filename').textContent = name;
  byId('launch').textContent = launch;
  byId('download').href = 'https://github.com/reikop/veloster-n-dashboard/releases/download/v2.0.0/' + name;
  byId('device-label').textContent = platforms.children[index].textContent;
  byId('connection').textContent = connection;
  byId('device-help').textContent = help;
  byId('hash-command').hidden = !hash;
  byId('hash-command').textContent = hash || '';
  byId('hash-how').textContent = hash
    ? '다운로드 폴더에서 ' +
      (index === 0 ? '명령 프롬프트' : '터미널') +
      '를 열고 아래 명령의 결과와 비교하세요.'
    : '파일 관리 앱에서 APK의 SHA-256을 확인할 수 있다면 표시된 값과 비교하세요.';
});
platforms.firstElementChild.click();

// Keep direct links usable when the update or uninstall instructions are selected.
function showInstallStep(hash) {
  const target = byId(hash.slice(1));
  if (!target?.closest('#first-install')) return;
  if (byId('first-install').hidden) byId('tasks').firstElementChild.click();
  if (target.tagName === 'DETAILS') target.open = true;
}
document.addEventListener('click', (event) => {
  const link = event.target.closest('a[href^="#"]');
  if (link) showInstallStep(link.hash);
});
addEventListener('hashchange', () => showInstallStep(location.hash));
showInstallStep(location.hash);
// Avoid animating a deep link while the gallery and web fonts are still loading.
window.addEventListener('load', async () => {
  await document.fonts.ready;
  document.documentElement.classList.add('can-scroll');
});
bindChoice('hub-focus', (i) => document.querySelector('.hub-preview').classList.toggle('show-usb', i === 1));

const setupSteps = ['블루투스 패치', '휴대폰 연결', 'OTA 업데이트'];
bindChoice('setup-stages', (index) => {
  const preview = byId('setup-preview');
  preview.src = imagePath('setup-guide-' + (index + 1) + '-ko');
  preview.alt = '첫 설치 후 안내 ' + (index + 1) + '단계 · ' + setupSteps[index];
});

// A short illustration only. No input is sent to a vehicle.
const touchMap = document.querySelector('.touch-map');
function showTapOrder() {
  touchMap.classList.remove('show-order');
  void touchMap.offsetWidth;
  touchMap.classList.add('show-order');
}
byId('repeat-taps').onclick = showTapOrder;
new IntersectionObserver(
  ([entry], observer) => {
    if (entry.isIntersecting) {
      showTapOrder();
      observer.disconnect();
    }
  },
  { threshold: 0.85 },
).observe(touchMap);

const guideData = [
  [
    '01-overview',
    'N 계기판 · 전체 조망',
    [
      [
        '5:5 화면',
        '시계 → 5:5를 누르고 상단에서 바꿀 쪽을 고른 뒤 계기판이나 오른쪽 아래의 지도를 선택하세요. 지도가 떠 있을 때 다시 지도를 누르면 반대쪽으로 옮겨갑니다. 한쪽만 보려면 왼쪽 또는 오른쪽 전체 화면을 누르세요. 지도에는 순정 내비 서비스가 필요합니다.',
        'split-pair',
        'N 콕핏과 카오디오를 함께 표시한 화면 · 모의 주행',
      ],
      [
        '상단 바와 전체 목록',
        '시계나 점 9개를 누르면 27개 화면과 5:5, 연결 상태, 설정, 후방 보기, 홈이 나옵니다. 즐겨찾기 편집에서 별을 켠 화면은 상단 탭에 고정됩니다. 사용법에서 단계별 예시를 보고 12시간과 24시간 표시를 바꾸세요. 화면 순서를 바꿔도 번호는 유지됩니다.',
        'all-screens',
        'N 계기판 · 전체 목록',
      ],
      [
        '조합 · 내 계기판',
        '시계 → 5:5 → 조합 · 내 계기판에서 화면 조합을 12개까지 저장하고 게이지와 그래프의 항목, 모양, 위치, 테마를 바꿉니다. .vnlook 파일로 디자인을 공유할 수 있습니다.',
        'split-picker',
        '5:5 화면 선택',
      ],
      [
        '언어와 홈',
        '시계 → 설정 → Language에서 언어를 바꿉니다. 집 모양 버튼을 누르면 계기판을 뒤로 보냅니다.',
      ],
      [
        '계기별 표시 항목',
        '게이지, 그래프, F1과 레이스의 작은 정보 칸을 길게 누르세요. 항목을 선택하면 현재 값과 단위를 확인할 수 있습니다. 게이지에서는 스타일도 바꿀 수 있습니다.',
        'gauge-reading-ko',
        '게이지 · 표시 항목',
      ],
      [
        '변속 알림과 음악',
        'F1 상단의 − / + 로 목표 회전수를 조절하세요. 핸들 아래의 곡 정보를 누르면 음악 패널이 열립니다. 레이스에서는 속도 칸을 눌러 전환하세요.',
        'f1-media-ko',
        'F1 · 음악',
      ],
      [
        '카세트 덮개와 테이프',
        '점 9개 → 17 카세트에서 덮개나 테이프를 눌러 모델을 바꿉니다. 새 데크에서는 덮개가 열리고 테이프가 앞으로 빠집니다. 교체음과 오토리버스 소리는 설정 → 사운드 → 효과음 볼륨으로 조절합니다.',
        '18-cassette-yamaha',
        '카세트 · Yamaha KX-W602',
      ],
      [
        '카오디오 데크와 음량',
        '점 9개 → 26 카오디오에서 상단 탭을 다시 누르거나 화면을 좌우로 밀어 데크를 고르세요. 왼쪽 노브의 가장자리를 따라 돌리거나 가운데를 위아래로 드래그하세요. 왼쪽이나 오른쪽 절반을 짧게 누르면 한 칸씩 줄거나 커집니다. Kenwood는 왼쪽 위·아래 버튼으로 조절하세요.',
        'car-audio-night',
        '카오디오 · NIGHTWAVE 990',
      ],
      [
        '음악만 띄우기',
        '설정 → 플로팅 → 추천 → 음악만을 선택하세요. 창을 끌어 놓으면 크기를 네 가지 중에서 고를 수 있습니다.',
        'float-player-ko',
        '플로팅 · 음악 전용 창',
      ],
      [
        'DF게이지 편집',
        '점 9개 → 23 DF게이지에서 화면을 한 번 누르세요. +와 ×로 개수를 바꾸고 게이지를 눌러 스타일과 표시 항목을 고릅니다. 스타일 탭의 ‘세레모니’에서 연출을 선택하고 오프닝과 엔딩을 눌러 미리 볼 수 있습니다. 왼쪽 아래에서 전체 화면을 끝냅니다.',
        '24-racer-editor',
        'DF게이지 · 스타일과 표시 항목',
      ],
      [
        '길안내 카드',
        '카드를 끌어 화면마다 위치를 정하세요. 짧게 누르면 현재 회전 안내만 사라지고 차선과 단속 정보는 남습니다. DF게이지에서는 안내를 위나 아래에 놓으면 게이지가 남은 공간에 맞춰집니다.',
        'guidance-df-ko',
        'DF게이지 · 하단 길안내',
      ],
      [
        '연결 상태',
        '시계 → 연결 상태를 누르세요. 연결 설정에서 페어링한 기기 한 대를 선택하세요. 연결 상태, 인터넷 사용량 추정치, N Drive QR과 앱 업데이트를 확인할 수 있습니다. 휴대폰 연결 → 사용 안내에서 블루투스 패치, 테더링, 업데이트 순서를 다시 볼 수 있습니다.',
      ],
    ],
  ],
  [
    'floating-ko',
    '설정 → 플로팅 예시',
    [
      [
        '화면',
        '설정 → 화면에서 각 화면의 표시 여부와 순서를 바꾸세요. 구분선 위에 보이는 화면만 상단 탭에 등록되고 앱 시작과 주행 모드 자동 전환에 쓰입니다. 모두 숨기면 전체 목록으로 시작합니다.',
        '01-overview',
        '즐겨찾기가 보이는 전체 조망',
      ],
      [
        '차속',
        '기본은 화면별 기존 방식입니다. 순정 차속이나 뒷바퀴 평균을 고르면 속도 표시, 택시 거리, ECO와 주행 기록에 적용됩니다. 진행 중인 가속 측정은 취소됩니다. 뒷바퀴 한쪽이라도 신호가 없거나 1.5초 이상 지나면 유효한 순정 차속을 우선합니다.',
        'speed-source-ko',
        '차속 기준 선택',
      ],
      [
        '테마',
        'N, 레드, 아이스, 그라파이트, 모노 등 20개 색상 중 하나를 고릅니다. 모드에 따라 색이 바뀐다면 주행 모드의 색상 연동 설정도 확인하세요.',
      ],
      [
        '플로팅',
        '기본·가로형·소형·레이스·음악만 중 하나를 고르세요. 다른 앱 위에 뜬 창을 끌어서 이동하고, 놓은 뒤 5초 안에 크기와 구성을 바꿀 수 있습니다. 누르면 계기판, 길게 누르면 내 앱이 열립니다. 즐겨찾기의 택시·ECO·주행 기록은 플로팅 창이 먼저 시작돼도 집계합니다.',
      ],
      [
        '주행 모드',
        '주행 모드의 색상 연동과 화면 전환을 개별로 선택하세요. 각 모드에서 열 계기판도 지정할 수 있습니다.',
      ],
      [
        '사운드',
        '엔진음과 배기음, 변속 알림음과 볼륨, 과속 차임 기준, 효과음 볼륨을 조절합니다. 안내나 통화 중 소리를 줄이거나 멈추는 옵션도 있습니다.',
      ],
      [
        '기록',
        '기록실에서 가속 시간과 최고값을 확인합니다. 기록을 지우기 전 필요한 값을 따로 보관하세요.',
        '07-records',
        '기록 · 가속과 최고값',
      ],
      [
        '백업',
        '계기판 설정을 내비에 저장하거나 저장한 설정을 복원합니다. N Drive의 차계부 백업과는 별도이며 설정 백업 파일은 공개하지 마세요.',
      ],
      [
        '글꼴',
        '순정 글꼴과 포함 글꼴 10종 등을 미리 볼 수 있습니다. 적용은 관리자 권한으로 내비 시스템 글꼴을 변경하고 재부팅이 필요합니다. 돌아가려면 순정 글꼴(Mobis · Roboto)을 선택해 적용하세요.',
      ],
      [
        '내비',
        '안내 카드, 앞길 지도, 제한속도·카메라, 순정 알림과 투명도를 설정합니다. 실시간 안내에는 별도 패치가 필요합니다. 내비 패치 설치와 원래대로는 관리자 권한으로 순정 내비 앱에 변경을 가하므로 먼저 패치 상태와 호환 여부를 확인하세요.',
        'guidance-ko',
        '길안내 · 회전과 추천 차선',
      ],
      [
        '정보',
        '버전과 제작 정보를 확인하고 첫 설치 후 안내를 다시 열 수 있습니다. USB 디버깅도 여기서 켜고 끌 수 있습니다. OFF를 선택하면 연결 중인 컴퓨터와의 통신이 끊어질 수 있습니다.',
      ],
    ],
  ],
  [
    'my-apps-ko',
    '내 앱 · 실행 도우미',
    [
      [
        'N 계기판과 앱 실행',
        '왼쪽 N 계기판 카드로 앱을 엽니다. 오른쪽 목록에는 바로 실행할 수 있는 앱이 한 페이지에 네 개씩 표시됩니다.',
      ],
      [
        '목록 편집',
        '표시할 앱을 선택해 저장하세요. 목록에서 숨겨도 설치된 앱은 유지됩니다.',
        'my-apps-editor-ko',
        '내 앱 · 목록 편집',
      ],
      [
        '바로가기 버튼',
        '버튼 + 알림, 알림만, 끄기 중 하나를 선택하고 저장하세요. 기본형·가로형·소형을 고를 수 있습니다. 버튼을 좌우 가장자리로 끌어 옮깁니다.',
      ],
      [
        '별 버튼으로 계기판 열기',
        '켜면 핸들이나 센터페시아의 ☆ 버튼을 짧게 눌러 계기판을 엽니다. 길게 눌러 순정 설정에 들어가면 연결이 풀릴 수 있습니다. 내 앱에서 다시 켜고, 삭제 전에는 끄세요.',
      ],
      [
        '10밴드 EQ',
        '안드로이드 출력에서 프리셋과 슬라이더로 곡선을 편집한 뒤 출력 적용을 누르세요. 레트로오디오의 다섯 스킨도 같은 곡선을 사용합니다. 차량 공통에서는 순정 AV 저음·중음·고음을 조절합니다.',
        'my-apps-eq-ko',
        '내 앱 · 음장 설정',
      ],
      [
        '화면 밝기',
        '기본은 순정 설정입니다. 대낮·낮에 미등 켬·야간에 쓸 값을 정하고 상황별 밝기 → 적용을 누르세요. 내비 전체에 적용됩니다. 순정 설정을 누르면 복원됩니다.',
        'my-apps-brightness-ko',
        '내 앱 · 화면 밝기',
      ],
      [
        'USB 업데이트',
        '지원 버전에서 업데이트 메모리를 꽂고 이 메뉴에서 설치 파일을 확인하세요. 설치 → 지금 설치를 눌러 진행합니다.',
      ],
      [
        '블루투스 연결 설정과 연결 점검',
        '주변 기기를 검색하고 선택해 페어링합니다. 연결 점검은 상태 확인과 시험용 도구입니다. 일반적인 휴대폰 인터넷 연결은 N 계기판의 시계 → 연결 상태에서 합니다.',
      ],
      [
        '안드로이드 기본앱',
        '설정, 앱 관리, 저장공간과 기본 앱 등 기기에서 실행할 수 있는 항목을 엽니다. 항목은 기기에 따라 다릅니다.',
      ],
      [
        'USB 디버깅과 엔지니어링 모드',
        'USB 통신 모드를 바꾸거나 순정에서 허용하는 경우 엔지니어링 모드를 엽니다. 설치·진단을 마치면 디버깅을 꺼 주세요.',
      ],
      [
        '강제 재시작과 닫기',
        '강제 재시작은 확인 후 내비 재시작을 요청합니다. 단순히 이전 화면으로 돌아가려면 ×를 누르세요.',
      ],
    ],
  ],
  [
    'nweb-gauges',
    'N Drive · 웹 계기판',
    [
      [
        '처음 연결하기',
        '차량에서 블루투스 패치를 처음 사용한다면 시계 → 연결 상태 → 연결 설정 → 블루투스 패치에서 설치하세요. 순정 블루투스에 페어링한 다음 iPhone은 개인용 핫스팟의 다른 사람의 연결 허용, Android는 블루투스 테더링을 켜세요. 계기판의 연결 상태 → 연결 설정에서 기기를 고르고 N Drive QR을 스캔하세요. 별도 비밀번호 없이 열리므로 신뢰하는 휴대폰만 사용하세요.',
      ],
      [
        '홈 화면에 추가',
        'iPhone은 Safari 공유 → 홈 화면에 추가, Android는 Chrome 메뉴에서 설치 또는 홈 화면에 추가를 선택하세요. 아이콘으로 열고 설정 → 휴대폰 저장 상태를 확인하세요. Android는 로컬 네트워크 접근 허용이 필요할 수 있습니다.',
      ],
      [
        '네비',
        '집·사무실·즐겨찾기에서 고르거나 카카오맵 검색으로 목적지를 보내세요. 차량과 연결되지 않았다면 1건을 24시간 예약할 수 있습니다. 연결 후 예약한 웹앱을 다시 열고 차량에서 결과를 확인하세요.',
      ],
      [
        '게이지',
        '9종 중 원하는 계기판을 고르고 가로·세로 방향을 바꿔 보세요. 실시간 데이터는 테더링을 제공하는 기기에서 받습니다.',
      ],
      [
        '서킷',
        '내 랩에서 날짜별 기록을 내보내고 같은 서킷의 랩을 비교하세요. 순위에서는 랩·섹터별 상위 20명과 내 기록을 봅니다. 와인딩에서 지도를 누르면 전방 200 m를 확대합니다. 랭킹 참여를 누르면 서킷·와인딩·드래그가 함께 공개됩니다.',
        'nweb-laps',
        'N Drive · 서킷과 랩 기록',
      ],
      [
        '차계부',
        '시작 누적 거리를 입력하고 주유·정비 등 지출을 추가하세요. 주유 영수증 인식 결과는 저장 전에 확인하세요. CSV와 JSON 내보내기 파일은 평문이므로 보관에 주의하세요.',
      ],
      [
        '설정과 백업',
        '선택한 휴대폰으로 테더링하고 동의하면 차량별 암호화 백업을 켤 수 있습니다. 사진은 백업에서 제외됩니다. 브라우저 저장소를 지우기 전에 기록을 별도로 보관하세요.',
      ],
      [
        'N CUSTOM',
        '차량 사양별 주행 모드 조합을 확인하고 편집합니다. 연결 방식에 따라 저장이 제한되며 HTTPS 웹앱의 WebRTC 채널에서는 차량에 설정을 쓰지 않습니다.',
        'nweb-custom',
        'N Drive · N CUSTOM 예시',
      ],
    ],
  ],
];
function disclosure(title, body) {
  const d = document.createElement('details'),
    head = document.createElement('summary'),
    p = document.createElement('p');
  head.textContent = title;
  p.textContent = body;
  d.append(head, p);
  return d;
}
function changeGuide(index) {
  const [base, caption, items] = guideData[index],
    list = byId('guide-list');
  list.replaceChildren();
  for (const [title, body, image, alt] of items) {
    const d = disclosure(title, body);
    d.name = 'guide';
    d.addEventListener('toggle', () => {
      if (!d.open) return;
      byId('guide-image').src = imagePath(image || base);
      byId('guide-image').alt = alt || caption;
      byId('guide-caption').textContent = (alt || caption) + ' · 샘플 데이터';
    });
    list.append(d);
  }
  list.firstChild.open = true;
}
bindChoice('guides', changeGuide);
changeGuide(0);
document.querySelector('[data-guide]').onclick = (e) =>
  byId('guides').children[e.currentTarget.dataset.guide].click();

const faq = [
  [
    '베타 업데이트는 어떻게 받거나 중단하나요?',
    '베타는 기본으로 꺼져 있습니다. 시계 → 연결 상태 → 앱 업데이트에서 베타 끔을 누르고 베타 켜기를 선택하세요. 중단하려면 베타 켬을 누르고 베타 끄기를 고르세요. 설치한 버전은 유지하고 더 높은 정식판을 기다립니다.',
  ],
  [
    '주행 중에도 후방 영상을 볼 수 있나요?',
    '네. 계기판 상단의 룸미러를 누르세요. 주행 중에도 열 수 있고 출발하거나 전진 변속해도 유지됩니다. 같은 버튼으로 세 가지 크기를 고르고 창을 끌어 옮기세요. 영상을 한 번 누르면 닫힙니다. 후진 시 순정 카메라가 우선합니다. 주차선은 유지되고 영상은 저장하거나 전송하지 않습니다. 웹 데모에서는 가상 주행과 함께 창 크기와 조작을 체험할 수 있습니다.',
  ],
  [
    '업데이트 뒤에도 순정 지도가 같은데 어떻게 적용하나요?',
    '계기판 설정 → 내비에서 패치 업데이트 또는 내비 패치 설치를 직접 진행하세요. 지원되는 내비에서는 v4에 전체 지도 갱신 간격 자동 조절이 표시됩니다. 3D 화질을 유지하고 CPU 사용량이 늘 수 있습니다. 홈 위젯·후방 화면·긴급 통화 중에는 순정 간격을 유지합니다.',
  ],
  [
    '잠시 시동을 껐다가 택시 운행을 이어갈 수 있나요?',
    '1시간 미만에 택시 미터가 다시 시작되면 저장된 한·일 요금과 운행 상태를 이어갑니다. 전원이 꺼진 동안은 더하지 않습니다. 1시간 이상이면 새로 시작합니다.',
  ],
  [
    '무료로 쓸 수 있나요? 다른 차에 설치해 주고 돈을 받아도 되나요?',
    '내 차에서 개인적으로 쓰는 것은 무료이고, 혼자 쓰려고 고치는 것도 괜찮습니다. v2.0.0부터 판매, 유료 설치, 재배포는 할 수 없습니다. 필요한 분에게는 이 페이지를 알려 주세요. 이전에 MIT로 공개한 버전과 다른 분들이 만든 코드에는 기존 허가가 유지됩니다.',
  ],
  [
    '카오디오의 표시 방식과 조명색은 어떻게 바꾸나요?',
    '표시창을 짧게 눌러 해당 데크의 다음 표시를 고르세요. NIGHTWAVE 10개, Pioneer 5개, Alpine 6개, Kenwood 12개, McIntosh 2개, Blaupunkt 4개로 총 39가지입니다. 0.6초 이상 눌렀다 떼면 조명색 5가지가 순환합니다. 데크별 설정과 마지막 선택을 기억합니다.',
  ],
  [
    '카오디오 노브를 돌려도 VOL -- 또는 MUTE가 떠요.',
    '순정 내비가 미디어 음량을 알려 줄 때만 노브가 해당 값에 맞춰 돌아갑니다. 다른 종류의 음량이 활성화됐거나 값을 읽지 못하면 VOL --가 표시됩니다. MUTE는 순정 음소거 상태입니다. 두 경우 모두 앱에서 음량 변경을 보내지 않습니다. 순정 음량 연동은 실차 검증 전입니다.',
  ],
  [
    '내 앱에서 내비 키보드 버튼이 사라졌어요.',
    '내 앱의 키보드 메뉴와 설정 전송 기능을 제거했습니다. 기존 순정 내비 자판 설정은 바뀌지 않습니다.',
  ],
  [
    '플로팅 창만 켜도 택시와 연비가 집계되나요?',
    '설정 → 화면에서 택시·ECO·기록을 즐겨찾기 구분선 위에 두면 플로팅 창이 켜지는 시점부터 해당 항목을 집계합니다. 계기판에서 홈으로 나와 플로팅 창만 남아도 운행 기록이 이어집니다. 택시는 GPS로 영업 구역을 확인하며, ECO 연비는 연료 신호가 있어야 계산됩니다.',
  ],
  [
    '첫 설치 후 안내를 닫았어요. 다시 볼 수 있나요?',
    '설정 → 정보 → 첫 설치 후 안내 또는 휴대폰 연결 → 사용 안내에서 여세요. 첫 실행 때 한 번 나타납니다. 패치가 이미 설치됐다면 휴대폰 연결 단계로 넘어가세요.',
  ],
  [
    '차속을 뒷바퀴 평균으로 바꾸면 기존 기록도 바뀌나요?',
    '설정 → 차속에서 선택한 뒤부터 반영됩니다. 기존 기록은 유지되고 진행 중인 가속 측정은 취소됩니다. 뒷바퀴 신호가 없으면 순정 차속을 사용합니다. 순정 계기판의 속도 표시는 바뀌지 않습니다.',
  ],
  [
    '레트로오디오의 토크 게이지가 사라졌어요. 스킨은 어떻게 바꾸나요?',
    '차량 게이지 자리에 내 앱과 공유하는 10밴드 EQ를 표시합니다. 버튼과 조절기를 피해 왼쪽으로 밀면 다음 스킨, 오른쪽으로 밀면 이전 스킨이 열립니다. 곡 목록은 위아래로 스크롤하세요.',
  ],
  [
    'EQ를 움직여도 소리가 그대로예요. 어디에서 켜나요?',
    '계기판과 내 앱을 모두 v2.0.0으로 업데이트하세요. Winamp와 제트오디오에서는 10밴드 EQ의 ON을 켜세요. 내 앱 → EQ → 안드로이드 출력에서는 출력 적용을 누릅니다. 실제 대역 수는 내비에 따라 다릅니다. NO FX는 효과를 사용할 수 없는 상태, BUSY는 다른 앱이 제어하는 상태입니다. 순정 AV의 저음·중음·고음은 차량 공통에서 별도로 조절하세요.',
  ],
  [
    '낮에 미등을 켰을 때만 밝기를 바꿀 수 있나요?',
    '내 앱 → 화면 밝기에서 대낮, 낮에 미등 켬, 야간을 따로 맞추고 상황별 밝기를 선택하세요. 기본은 순정 설정입니다. 야간은 1~100, 나머지는 10~100을 순정 0~100 눈금에 맞게 전달합니다. 적용하면 내 앱을 닫아도 내비 전체에 유지됩니다. 서울의 월별 일출·일몰표로 야간을 추정하며 위치를 수집하지 않습니다. 원래 모드로 돌아가려면 순정 설정을 누르세요.',
  ],
  [
    '카세트 테이프 교체음은 어디서 조절하나요?',
    '설정 → 사운드 → 효과음 볼륨을 조절하세요. 기본 70%이고 0%로 설정하면 다른 효과음도 함께 꺼집니다. 새 데크 6종에서 앨범이 바뀌면 덮개와 테이프 동작에 맞춰 소리가 납니다. 오토리버스 소리는 기본 데크에서도 들립니다. 이 페이지의 영상은 무음입니다.',
  ],
  [
    '카세트 바늘에 — dB가 나오거나 테이프가 바뀌지 않아요.',
    'USB·Bluetooth·iPod의 재생 파형이 없으면 숫자 대신 — dB가 나옵니다. 같은 앨범에서 곡을 넘기면 테이프를 그대로 두고 A/B 표시와 릴 방향만 바꿉니다. 이 오토리버스 효과는 음악 재생을 멈추지 않습니다. 앨범명이 없으면 표지를 비교하므로 같은 그림을 쓰는 두 앨범은 구분하지 못할 수 있습니다.',
  ],
  [
    '택시나 ECO를 자동으로 시작하지 않으려면 어떻게 하나요?',
    '설정 → 화면에서 즐겨찾기 구분선 아래로 옮기거나 숨기세요. 목록에서 직접 열어 둔 동안만 동작하고, 떠나면 임시 집계를 지웁니다. 다른 기능이 GPS를 쓰고 있으면 그 기능의 수신은 유지됩니다.',
  ],
  [
    '타이어 온도를 어디서 보나요?',
    '설정 → 주행 모드 → 타이어 온도에서 확인합니다. v1.20.6부터 펌웨어 번호에 관계없이 조회합니다. 기본은 켜짐이며 직접 끈 설정은 유지됩니다. 공기압을 받으면 BCM에 온도를 조회합니다. 전체 조망에서 공기압 숫자를 누르면 센서 주변 온도와 전환됩니다.',
  ],
  [
    '카세트·레트로오디오·카오디오에 오디오 녹음 권한이 필요한 이유는 무엇인가요?',
    '화면이 보일 때 선택한 순정 음악 재생 세션의 파형과 스펙트럼을 읽습니다. 마이크를 켜거나 소리를 저장·전송하지 않습니다. 음원에 따라 신호가 없으면 비어 있을 수 있습니다.',
  ],
  [
    '기록 공유를 켜야 드래그와 서킷 순위가 보이나요?',
    '동의 없이도 볼 수 있습니다. 휴대폰 인터넷을 연결하고 드래그 또는 기본 서킷의 순위를 여세요. 앱 업데이트 확인을 기다리지 않고 조회합니다. 등록된 기록이 없으면 빈 목록을 안내하고, 조회에 실패하면 창을 열어 둔 동안 30초 후 재시도합니다.',
  ],
  [
    '순위에 참여하면 어떤 정보가 공개되나요?',
    'N Drive에서 순위 → 랭킹 참여 → 동의하고 참여를 선택하면 닉네임과 서킷 최고 랩·섹터 시간, 와인딩 통과 횟수, 드래그 최고 기록과 RPM·속도·변속 요약이 함께 공개됩니다. 등록·닉네임 변경 시 차대번호를 HTTPS로 보내고 서버는 키를 적용한 해시로 차량을 구분합니다. 공유 중지를 누르면 이후 전송이 멈추며 이미 공개한 기록은 남습니다.',
  ],
  [
    '다른 차종이나 8단 DCT 차량에도 설치할 수 있나요?',
    '대상은 국내 벨로스터 N JSN의 순정 내비입니다. 확인한 소프트웨어는 JSN.KOR.SOP.V141.250902.STD_H입니다. 다른 차종·해외 사양·다른 펌웨어·DCT의 호환성은 확인되지 않았습니다. 내비의 SW 정보와 설치기 경고를 확인하세요.',
  ],
  [
    '순정 N 모드가 사라지나요?',
    'N 계기판과 내 앱은 독립적으로 설치되어 순정 N 모드와 홈 화면이 유지됩니다. 내비 패치와 시스템 글꼴 변경은 별도 선택이며 관리자 권한이 필요합니다.',
  ],
  [
    '인터넷이나 OBD 장치가 계속 필요한가요?',
    '기본 계기판은 순정 내비에서 받는 차량 신호를 사용합니다. 별도의 OBD 동글이나 PC 연결이 필요하지 않습니다. 설치용 ADB를 처음 받을 때, N Drive 최초 준비, 온라인 검색·백업·업데이트에는 인터넷이 필요할 수 있습니다.',
  ],
  [
    'Android 설치 앱에서 자동 업데이트에 실패했어요.',
    '예전 Android 설치기는 최신 릴리스에 설치기 파일이 없으면 자동 업데이트에 실패할 수 있습니다. 처음 설치 → Android에서 v2.0.0 APK를 직접 받으세요. 두 앱이 이미 차에 설치돼 있다면 차에서 OTA 또는 USB로 업데이트하세요.',
  ],
  [
    '설치기에 차량이 보이지 않아요.',
    '충전 전용 케이블인지 확인하고 데이터 케이블과 USB 포트를 점검하세요. 내비에서 USB 디버깅을 켰는지 확인하세요. unauthorized는 차량 화면의 허용 요청을 확인하고, Windows에서 알 수 없는 장치로 보이면 설치기의 USB 드라이버 안내를 따르세요.',
  ],
  [
    '설치 후 홈 화면에서 내 앱을 찾을 수 없어요.',
    '순정 홈에 아이콘이 자동으로 추가되지는 않습니다. 가장자리 바로가기나 플로팅 창을 길게 누르세요. 지원 버전에서는 USB 최상위에 빈 vn-myapps 폴더를 만들어 꽂거나 설치기를 다시 실행해 내 앱을 열 수 있습니다.',
  ],
  [
    '☆ 버튼을 누르면 순정 기능만 열려요.',
    '☆를 길게 눌러 순정 설정을 열면 연결이 풀릴 수 있습니다. 내 앱 → 별 버튼으로 계기판 열기를 다시 켜고 짧게 눌러 확인하세요.',
  ],
  [
    '계기판에 숫자 대신 대시(—)가 표시돼요.',
    '처음 받지 못했거나 무효 신호가 들어왔을 때, 연결을 초기화한 뒤에는 새 값이 필요합니다. v1.20.5부터 일반 수치는 1분이 지나도 마지막 값을 보여 줍니다. 수신이 끊기면 실제 상태와 다를 수 있습니다. 타이어 온도는 30초, 제어 상태와 경고등은 2초가 지나도 마지막 상태를 유지합니다. 배기온과 e-LSD 작동률은 지원하지 않습니다.',
  ],
  [
    '업데이트했는데 길안내가 보이지 않아요.',
    '설정 → 내비에서 패치 상태와 안내 카드 설정을 확인하세요. v2.0.0 업데이트에는 별도 내비 패치 설치가 포함되지 않습니다. 순정 내비가 길안내 중이고 데이터를 보낼 때만 회전 거리와 도착 시각 등이 나타납니다.',
  ],
  [
    'iPhone으로 설치하거나 N Drive를 쓸 수 있나요?',
    '차량 최초 설치에는 Windows, macOS, Linux 또는 Android 8.0 이상이 필요합니다. iPhone은 설치 후 N Drive에 연결할 수 있습니다. Safari로 계기판의 QR을 열고 공유 → 홈 화면에 추가를 선택하세요.',
  ],
  [
    '통화와 음악은 되는데 N Drive가 연결되지 않아요.',
    '내비가 블루투스 인터넷 공유(PAN)를 지원해야 합니다. 시계 → 연결 상태 → 연결 설정에서 블루투스 패치 상태를 먼저 확인하세요. 테더링을 제공하는 휴대폰에서 연결하고 연결 상태 → 다시 확인을 이용하세요. Android의 로컬 네트워크 접근 권한도 확인하세요.',
  ],
  [
    '자동 업데이트로 데이터가 소모되나요?',
    '자동 받기를 켜면 휴대폰 인터넷으로 새 버전을 다운로드합니다. 휴대폰 데이터 요금이 발생할 수 있습니다. 연결 상태에서 인터넷 사용량 추정치를 보고 자동 받기를 조정하세요. 설치하려면 직접 확인해야 합니다. USB 메모리로도 업데이트할 수 있습니다.',
  ],
  [
    '영수증 사진이나 위치는 어디에 저장되나요?',
    '영수증 인식은 휴대폰 안에서 처리하며 사진은 서버 백업 대상에서 제외됩니다. 동의한 거리순 검색은 반올림한 위치를 검색 서버에 전송합니다. 일부 Android 연결을 위해 내비가 테더링 내부 주소를 서버에 알립니다. 자세한 내용은 하단 권한과 보안을 확인하세요.',
  ],
  [
    '무선 CarPlay나 블루투스 앨범 표지도 지원하나요?',
    '무선 CarPlay를 제공하지 않습니다. 블루투스 표지 수신 여부는 휴대폰에 따라 다르고 음악 정보와 제어 범위는 재생 소스에 따라 다릅니다.',
  ],
  [
    '설치 도중 오류가 나면 어떻게 하나요?',
    '두 앱 중 하나만 업데이트됐을 수 있습니다. 기존 앱이나 설정을 지우지 말고 오류 문구와 두 앱의 버전을 기록하세요. 설치기의 진단 기록을 확인한 뒤 아래 오류 제보 양식을 사용하세요.',
  ],
];
const questions = byId('questions');
for (const pair of faq) {
  const item = disclosure(...pair);
  if (pair[0] === '설치기에 차량이 보이지 않아요.') {
    const guide = document.createElement('a');
    guide.href = '#usb-help';
    guide.textContent = '연결 상태별 해결 방법';
    item.querySelector('p').append(' ', guide);
  }
  questions.append(item);
}
const normalize = (text) => text.toLowerCase().replace(/\s+/g, '');
byId('query').oninput = (e) => {
  const key = normalize(e.target.value);
  for (const d of questions.children) d.hidden = !normalize(d.textContent).includes(key);
  byId('no-results').hidden = !!questions.querySelector('details:not([hidden])');
};
const template = byId('template').textContent.replaceAll('\n', '\n\n') + '\n';
byId('new-issue').href += '?' + new URLSearchParams({ title: '[오류] ', body: template });
byId('copy').onclick = async () => {
  let message = '양식을 복사했습니다.';
  try {
    await navigator.clipboard.writeText(template);
  } catch {
    const selection = getSelection();
    selection.selectAllChildren(byId('template'));
    message = '양식을 선택했습니다. 기기의 복사 기능을 사용하세요.';
  }
  byId('copy-result').textContent = message;
};
