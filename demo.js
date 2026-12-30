'use strict';
(() => {
  const player = byId('player'),
    video = byId('cluster'),
    slider = byId('seek');
  const picker = byId('screen-picker'),
    modes = player.querySelector('.modes');
  const pause = byId('pause'),
    expand = byId('expand');
  const scenes = byId('scenes'),
    phases = byId('phases'),
    styles = byId('df-styles');
  const retro = byId('retro-picker'),
    apex = byId('apex-options'),
    deck = byId('deck-picker');
  const motion = matchMedia('(prefers-reduced-motion: reduce)');
  const params = new URLSearchParams(location.search);
  // Public screen order. Each file is a capture of the corresponding app renderer.
  const clips = [
    ['overview', '속도와 엔진 회전수, 온도와 타이어를 비교하세요. 주행 중에도 룸미러로 후방 창을 여세요. 데모는 창 크기와 조작을 보여 줍니다.'],
    ['f1', '목표 RPM에 다가가면 핸들 위쪽의 변속 표시등이 차례로 켜집니다.'],
    ['gauges', '엔진 회전수와 속도, 배터리 전압을 세 개의 원형 게이지로 읽어 보세요.'],
    [
      'graph',
      '위에서부터 엔진 회전수, 속도, 조향각입니다. 변속 직후 두 그래프가 어떻게 달라지는지 살펴보세요.',
    ],
    [
      'performance',
      '회전계와 속도계 사이에 현재 기어가 표시됩니다. 가속할 때 하단의 스로틀과 G 포스도 함께 움직입니다.',
    ],
    ['taxi', '한국형 미터기입니다. 요금은 참고용입니다. 내비가 꺼진 뒤 1시간 미만에 미터를 다시 시작하면 운행이 이어집니다.'],
    ['records', '가속 구간별 소요 시간과 이번 주행의 최고 RPM, 최고 속도를 기록합니다.'],
    ['race', '변속 표시등, 조향각과 G볼을 함께 보며 코너를 지날 때의 움직임을 확인하세요.'],
    ['lambda', 'Λ 모양으로 펼쳐진 두 눈금에서 엔진 회전수와 속도 변화를 비교하세요.'],
    ['tacho', '기어가 올라갈 때 회전계의 바늘이 떨어지고, 다시 가속하면 RPM도 함께 올라갑니다.'],
    ['neon', '픽셀 아트 속 벨로스터 N과 함께 낮부터 다음 날 아침까지 달려 보세요.'],
    ['night', '속도계 가장자리의 빛이 엔진 회전수에 따라 달라지는 야간 화면입니다.'],
    ['hud', '전투기 HUD를 닮은 눈금으로 속도와 엔진 회전수, 기어를 읽어 보세요.'],
    [
      'gcircle',
      '가속과 제동은 위아래로, 코너에서 느끼는 힘은 좌우로 표시됩니다. 점이 지나간 궤적을 따라가 보세요.',
    ],
    ['warp', '우주선 조종석을 닮은 계기판에서 속도가 오를 때의 효과를 확인하세요.'],
    ['drag', '드래그 측정 화면입니다. 가속 기록과 변속 그래프는 조작법 보기에서 확인하세요.'],
    ['cassette', '7종에서 골라 릴 방향과 덮개 동작을 보세요. 차에서는 교체음을 음악과 섞어 재생합니다. 데모는 무음입니다.'],
    ['show', '출력 곡선과 부스트, G 원의 움직임을 함께 보세요. 출력과 부스트는 계산한 값입니다.'],
    ['circuit', '인제 스피디움 코스를 따라 가상 GPS 위치가 움직입니다. 실제 GPS 랩 계측은 실차 검증 전입니다.'],
    ['car', '앱의 자동 카메라가 앞바퀴, 운전석, 후면 등 여섯 시점을 따라 움직입니다.'],
    [
      'retro',
      '아홉 가지 디지털 계기판을 골라 보세요. 레인보우, 원근 도로, VFD에는 브라운관 시작 효과가 있습니다.',
    ],
    [
      'apex',
      '왼쪽 속도계는 그대로 두고 오른쪽 패널에서 코너의 G 궤적, 부스트, 타이어 정보를 바꿔 볼 수 있습니다.',
    ],
    ['df', '오프닝과 엔딩을 눌러 바늘의 움직임과 조명이 켜지는 순서를 비교해 보세요.'],
    ['eco', '원형 게이지의 12시 방향이 평균입니다. 왼쪽은 연료 절약, 오른쪽은 소비 증가를 뜻합니다. 오른쪽 위에서 예상 연료비를 확인하세요.'],
    ['namp', 'Winamp와 5초부터 나오는 제트오디오에서 10밴드 EQ를 확인하세요. 설정값과 출력 상태는 예시입니다. RealPlayer 8에 이어 11초부터 미디어 플레이어와 곰플레이어의 영상 8종이 나옵니다.'],
    ['car-audio', '5초마다 데크가 바뀝니다. 두 가지 표시와 노브를 살펴보세요. 차량에서는 6종 모두 미터 반응이 빨라졌습니다.'],
    ['cockpit', '로드 → 내비 → GT3 순서로 10초씩 보여 줍니다. 차에서는 가운데를 눌러 바꿉니다. 내비의 전방 도로는 내비 패치가 필요합니다.'],
  ];
  // RacerGauges.Tracks. Each ending finishes 0.5 seconds before the loop restarts.
  const track = byId('track');
  const timings = {
    a: { opening: 2.88, ending: 27.58 },
    b: { opening: 3.88, ending: 26.35 },
    flash: { opening: 2.56, ending: 27.55 },
  };
  const products = [
    { a: 'df', b: 'df-b' },
    { a: 'df-a1-a', b: 'df-a1' },
    { a: 'df-rs-a', b: 'df-rs' },
    { flash: 'df-n2' },
  ];
  const effects = ['a', 'b', 'b', 'flash'];
  function selectTrack() {
    const labels = { a: 'A · SIMPLE', b: style === 0 ? 'B · HANABI' : 'B · SPECIAL', flash: 'FLASH' };
    track.replaceChildren(...Object.keys(products[style]).map((id) => new Option(labels[id], id)));
    track.value = effects[style];
    track.disabled = track.length === 1;
  }
  let style = Math.max(
    0,
    Array.from(styles.children).findIndex((b) => b.dataset.style === params.get('style')),
  );
  const effect = params.get('effect');
  if (Object.hasOwn(products[style], effect)) effects[style] = effect;
  selectTrack();
  let panel = 0,
    mode = 5,
    playing = !motion.matches,
    visible = false,
    seeking = false;
  let pending = null,
    frame = 0;
  const clock = () => pending ?? video.currentTime;
  const format = new Intl.NumberFormat('ko-KR');
  const note = byId('demo-note'),
    normalNote = note.textContent;
  screens.forEach(([name], i) => picker.add(new Option(two(i + 1) + '　' + name, i + 1)));
  ['트윈 포드', ...Object.keys(screens[20][4])].forEach((name, i) => retro.add(new Option(name, i + 1)));
  retro.value = '9';
  const deckSeconds = 30 / decks.length;
  const tapeSeconds = 4;
  function configureDeckPicker() {
    const labels = mode === 17 ? tapes.map(([name]) => name) : decks.map(([name]) => name.split(' ')[0]);
    deck.replaceChildren(...labels.map((name, i) => new Option((i + 1) + ' · ' + name, i)));
  }

  function mark(group, index) {
    if (group.children[index].getAttribute('aria-pressed') !== 'true') activate(group, index);
  }
  function update() {
    const t = Math.min(30, clock());
    const time = '00:' + two(Math.floor(t));
    if (mode === 17 || mode === 26) {
      const index = Math.min(deck.options.length - 1, Math.floor(t / (mode === 17 ? tapeSeconds : deckSeconds)));
      if (deck.selectedIndex !== index) deck.selectedIndex = index;
    }
    if (mode === 11) mark(scenes, t < 7 || t >= 28 ? 0 : t < 14 ? 1 : t < 22 ? 2 : 3);
    if (mode === 23) {
      const { opening, ending } = timings[effects[style]];
      mark(phases, t < opening ? 0 : t < ending ? 1 : 2);
    }
    if (byId('time').value !== time) byId('time').value = time;
    slider.value = t;
    slider.style.setProperty('--progress', (t / 30) * 100 + '%');
    const { speed, rpm, gear } = sampleDrive(Math.floor(t * 30) / 30);
    for (const [id, value] of [
      ['speed', speed],
      ['rpm', rpm],
      ['gear', gear],
    ]) {
      const el = byId(id),
        text = format.format(value);
      if (el.textContent !== text) el.textContent = text;
    }
    slider.setAttribute('aria-valuetext', time + ' 시속 ' + speed + ' km, ' + gear + '단, ' + rpm + ' rpm');
  }
  function tick() {
    update();
    if (!video.paused) frame = requestAnimationFrame(tick);
  }
  // The video is an older synthetic drive. Show the current right-hand controls
  // only on layouts that have a header. The size example never opens a camera.
  const rear = byId('rear-demo'), mirror = byId('demo-mirror'), rearWindow = byId('demo-window');
  const rearToggle = byId('demo-rear-toggle');
  let rearSize = 0, drag = null;
  function alignRear() {
    const w = Math.min(video.clientWidth, video.clientHeight * 5 / 3);
    const h = w * 3 / 5;
    rear.style.width = w + 'px';
    rear.style.height = h + 'px';
    rear.style.left = video.offsetLeft + (video.clientWidth - w) / 2 + 'px';
    rear.style.top = video.offsetTop + (video.clientHeight - h) / 2 + 'px';
  }
  new ResizeObserver(alignRear).observe(video);
  function showRear(size) {
    rearSize = size;
    drag = null;
    rearWindow.hidden = !size;
    mirror.setAttribute('aria-expanded', String(!!size));
    rearToggle.textContent = size ? '다음 크기 · ' + size + ' / 3' : '후방 창 크기 체험';
    if (size) {
      const width = [280, 360, 480][size - 1];
      byId('rear-size').textContent = size + ' / 3';
      rearWindow.style.width = (width + 4) / 8 + '%';
      rearWindow.style.height = (width * 0.6 + 42) / 4.8 + '%';
      rearWindow.style.left = (800 - width - 14) / 8 + '%';
      rearWindow.style.top = (480 - width * 0.6 - 52) / 4.8 + '%';
    }
    sync();
  }
  rearToggle.onclick = mirror.onclick = () => showRear(rearSize % 3 + 1);
  rearWindow.onpointerdown = (e) => {
    if (!e.isPrimary || e.button !== 0) return;
    const rect = rearWindow.getBoundingClientRect();
    drag = { x: e.clientX, y: e.clientY, dx: e.clientX - rect.left, dy: e.clientY - rect.top, moved: false };
    rearWindow.setPointerCapture(e.pointerId);
  };
  rearWindow.onpointermove = (e) => {
    if (!drag || !rearWindow.hasPointerCapture(e.pointerId)) return;
    if (!drag.moved && Math.hypot(e.clientX - drag.x, e.clientY - drag.y) < 5) return;
    drag.moved = true;
    const rect = rear.getBoundingClientRect();
    const x = (e.clientX - rect.left - drag.dx) / rect.width;
    const y = (e.clientY - rect.top - drag.dy) / rect.height;
    rearWindow.style.left = Math.max(0.0125, Math.min(0.9875 - rearWindow.offsetWidth / rect.width, x)) * 100 + '%';
    rearWindow.style.top = Math.max(62 / 480, Math.min(470 / 480 - rearWindow.offsetHeight / rect.height, y)) * 100 + '%';
  };
  rearWindow.onpointercancel = () => { drag = null; };
  rearWindow.onclick = (e) => {
    if (drag?.moved && e.detail) { drag = null; return; }
    showRear(0);
    mirror.focus({ preventScroll: true });
  };
  function sync() {
    const running = playing && !seeking && visible && !document.hidden && !viewer.open;
    if (running) {
      video.play().catch((error) => {
        if (error.name !== 'AbortError') {
          playing = false;
          sync();
        }
      });
    } else video.pause();
    player.classList.toggle('paused', !playing);
    pause.title = playing ? '일시정지' : '재생';
    pause.setAttribute('aria-label', pause.title);
    pause.firstElementChild.innerHTML = icon(playing ? 'pause' : 'play');
  }
  video.onplaying = () => {
    cancelAnimationFrame(frame);
    tick();
  };
  video.onpause = () => {
    cancelAnimationFrame(frame);
    update();
  };
  video.onloadedmetadata = () => {
    if (pending !== null) video.currentTime = pending;
    pending = null;
    update();
  };
  video.onerror = () => {
    note.textContent = '영상을 불러오지 못했습니다. 조작법 보기에서 앱 예시 화면을 확인하세요.';
    playing = false;
    sync();
  };
  function seek(t, play = false) {
    if (video.readyState >= 1) video.currentTime = t;
    else pending = t;
    update();
    if (play) {
      playing = true;
      sync();
    }
  }
  function choose(number, start) {
    if (rearSize) showRear(0);
    mode = number;
    rear.hidden = rearToggle.hidden = [11, 20, 23].includes(mode);
    requestAnimationFrame(alignRear);
    const [name, , poster] = screens[mode - 1];
    const [base, info] = clips[mode - 1];
    let clip = base;
    if (mode === 23) clip = products[style][effects[style]];
    if (mode === 21 && retro.value !== '9') clip = 'retro-' + retro.value;
    if (mode === 22) clip = ['apex', 'apex-engine', 'apex-tyres'][panel];
    // Preserve a shared point in the drive, except for ignition sequences.
    const t = start ?? (mode === 23 ? (playing ? 0 : 5) : clock());
    picker.value = mode;
    activate(
      modes,
      Array.from(modes.children).findIndex((b) => Number(b.dataset.mode) === mode),
    );
    activate(styles, style);
    activate(apex, panel);
    byId('sample-info').textContent = info;
    // The cockpit clip is its own drive, so the shared readout would not match it.
    document.querySelector('.readings').hidden = mode === 27;
    byId('ceremony').hidden = mode !== 23;
    byId('retro-options').hidden = mode !== 21;
    byId('deck-options').hidden = mode !== 17 && mode !== 26;
    if (mode === 17 || mode === 26) configureDeckPicker();
    byId('car-credit').hidden = mode !== 20;
    scenes.hidden = mode !== 11;
    apex.hidden = mode !== 22;
    note.textContent = normalNote;
    const source = 'assets/' + clip + '.mp4' + (clip === 'cassette' || clip === 'car-audio' ? '?v=1.20.16' : clip === 'cockpit' ? '?v=2.0.0' : clip === 'namp' ? '?v=1.20.10' : '');
    if (video.getAttribute('src') !== source) {
      cancelAnimationFrame(frame);
      pending = t;
      video.poster = imagePath(mode === 21 ? '22-retro-' + retro.value : poster);
      video.setAttribute('aria-label', name + ' 계기판 가상 주행');
      video.src = source;
      video.load();
      update();
    } else seek(t);
    sync();
  }

  function setExpanded(on) {
    player.classList.toggle('expanded', on);
    expand.title = on ? '닫기' : '크게 보기';
    expand.setAttribute('aria-label', expand.title);
    expand.firstElementChild.innerHTML = icon(on ? 'close' : 'expand');
    for (const el of document.querySelectorAll(
      'header,footer,main>section:not(#demo),.skip,#demo>:not(#player)',
    ))
      el.inert = on;
    if (!on) expand.focus({ preventScroll: true });
  }
  pause.onclick = () => {
    playing = !playing;
    sync();
  };
  expand.onclick = () => setExpanded(!player.classList.contains('expanded'));
  document.addEventListener('keydown', (e) => {
    if (!viewer.open && e.key === 'Escape' && rearSize) { showRear(0); return; }
    if (!viewer.open && e.key === 'Escape' && player.classList.contains('expanded')) setExpanded(false);
  });
  byId('reset').onclick = () => seek(0);
  slider.oninput = () => seek(Number(slider.value));
  slider.onpointerdown = () => {
    seeking = true;
    sync();
  };
  for (const e of ['pointerup', 'pointercancel'])
    addEventListener(e, () => {
      if (seeking) {
        seeking = false;
        sync();
      }
    });
  byId('original').onclick = () => {
    showScreen(mode);
    const variant = { 17: deck.selectedIndex, 21: retro.selectedIndex, 22: panel, 26: deck.selectedIndex }[mode];
    if (variant !== undefined) byId('variants').children[variant].click();
    sync();
  };
  viewer.addEventListener('close', sync);
  byId('view-play').onclick = () => {
    const buttons = Array.from(byId('variants').children);
    const variant = buttons.findIndex((b) => b.getAttribute('aria-pressed') === 'true');
    if (currentScreen === 21) retro.selectedIndex = variant;
    if (currentScreen === 22) panel = variant;
    viewer.close();
    playing = true;
    choose(currentScreen, currentScreen === 17 ? variant * tapeSeconds : currentScreen === 26 ? variant * deckSeconds : 0);
    if (!player.classList.contains('expanded')) player.scrollIntoView({ behavior: 'instant', block: 'center' });
    pause.focus({ preventScroll: true });
  };
  for (const button of modes.children) button.onclick = () => choose(Number(button.dataset.mode));
  picker.onchange = () => choose(Number(picker.value));
  retro.onchange = () => choose(21, playing ? 0 : 5);
  deck.onchange = () => seek(deck.selectedIndex * (mode === 17 ? tapeSeconds : deckSeconds));
  bindChoice('apex-options', (i) => {
    panel = i;
    choose(22);
  });
  bindChoice('df-styles', (i) => {
    style = i;
    selectTrack();
    choose(23);
  });
  track.onchange = () => {
    effects[style] = track.value;
    // Explicitly choosing an effect plays it, as do the opening and ending buttons.
    playing = true;
    choose(23, 0);
  };
  for (const [i, button] of Array.from(phases.children).entries())
    button.onclick = () => seek([0, 5, timings[effects[style]].ending - 0.35][i], true);
  for (const button of scenes.children) button.onclick = () => seek(Number(button.dataset.time));
  new IntersectionObserver(([entry]) => {
    visible = entry.isIntersecting;
    sync();
  }).observe(video);
  document.addEventListener('visibilitychange', sync);
  motion.addEventListener('change', () => {
    if (motion.matches) {
      playing = false;
      sync();
    }
  });
  const selected = Number(params.get('mode')),
    time = Number(params.get('t'));
  choose(
    Number.isInteger(selected) && selected >= 1 && selected <= screens.length ? selected : 5,
    params.has('t') && time >= 0 && time < 30 ? time : playing ? 0 : 5,
  );
})();
