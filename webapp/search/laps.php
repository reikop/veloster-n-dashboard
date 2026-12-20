<?php
declare(strict_types=1);
// N Drive circuit, drag and open-road rankings. One row per car: the car is an HMAC of its VIN with a key kept only on this server, so
// the VIN itself is never stored; the nickname is unique. The head unit claims its car with the VIN once and gets a
// token back; laps are posted with that token. Anyone may read the boards (nicknames with best results or open-road counts).
ini_set('display_errors', '0');
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: private, no-store, max-age=0');
header('X-Content-Type-Options: nosniff');

const TRACKS = ['inje', 'kic', 'kic_permanent', 'taebaek', 'amg', 'pocheon'];
const MAX_CARS = 5000;
const TOP = 20;
// Direction is part of the public key. Slot zero is completions, S1..Sn are physical sectors.
const ROADS = ['jungmi'=>4, 'hangye'=>5, 'guryong'=>5, 'malti'=>3, 'jeongnyeong'=>4, 'jian'=>3];

function reply(int $status, array $payload): never {
    http_response_code($status);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE);
    exit;
}

// The installed app, the car's own page and its private addresses on the phone link may read the boards.
function cors(): void {
    $origin = $_SERVER['HTTP_ORIGIN'] ?? '';
    if ($origin === '') return;
    $ok = $origin === 'https://reikop.io' || $origin === 'http://veloster.local:8787'
        || preg_match('~^http://(10|172\.(1[6-9]|2[0-9]|3[01])|192\.168)(\.[0-9]{1,3}){2,3}:8787$~D', $origin);
    if (!$ok) reply(403, ['error' => 'origin']);
    header('Access-Control-Allow-Origin: ' . $origin);
    header('Vary: Origin');
}

// Global write budget per minute; nothing about the caller is kept in it.
function budget(string $dir, int $limit): bool {
    $handle = @fopen($dir . '/laps-counts.json', 'c+');
    if (!$handle || !flock($handle, LOCK_EX)) return false;
    try {
        $minute = intdiv(time(), 60);
        $state = json_decode(stream_get_contents($handle, 64) ?: '[]', true) ?: [];
        $count = ($state[0] ?? null) === $minute ? (int)$state[1] : 0;
        if ($count >= $limit) return false;
        $next = json_encode([$minute, $count + 1]);
        return rewind($handle) && ftruncate($handle, 0) && fwrite($handle, $next) === strlen($next);
    } finally {
        flock($handle, LOCK_UN);
        fclose($handle);
    }
}

// 2-16 characters: Hangul, letters, digits, single spaces, _ and -. Compared without case.
function nickname(mixed $s): ?string {
    if (!is_string($s) || !mb_check_encoding($s, 'UTF-8') || preg_match('~[\x00-\x1f\x7f]~', $s)) return null;
    $s = trim(preg_replace('~ +~', ' ', $s) ?? '');
    $n = mb_strlen($s, 'UTF-8');
    return $n >= 2 && $n <= 16 && preg_match('~^[\p{Hangul}A-Za-z0-9_\- ]+$~uD', $s) ? $s : null;
}

function vin(mixed $s): ?string {
    if (!is_string($s)) return null;
    $s = strtoupper(trim($s));
    return preg_match('~^[A-HJ-NPR-Z0-9]{17}$~D', $s) && preg_match('~[A-Z]~', $s) && preg_match('~[0-9]~', $s)
        && !preg_match('~^(.)\1{16}$~D', $s) ? $s : null;
}

// Sector layout id: "ac1:" or "est:" and the split points in 1e-5 of a lap (ascending), e.g. "ac1:34120,68100".
function layout(mixed $s): ?string {
    if (!is_string($s) || !preg_match('~^(ac1|est|map):([0-9]{1,5}(,[0-9]{1,5}){0,7})$~D', $s, $m)) return null;
    $last = 0;
    foreach (explode(',', $m[2]) as $p) { if ((int)$p <= $last || (int)$p >= 100000) return null; $last = (int)$p; }
    return $s;
}

$dir = realpath(getenv('NWEB_SEARCH_DIR') ?: '__SEARCH_DIRECTORY__');
$root = realpath($_SERVER['DOCUMENT_ROOT'] ?? '');
if (!$dir || !$root || str_starts_with($dir . '/', $root . '/')) reply(503, ['error' => 'setup']);
cors();
if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    header('Access-Control-Allow-Methods: GET');
    header('Access-Control-Max-Age: 600');
    reply(204, []);
}

// The VIN key: made once, readable only by PHP, never sent. Losing it would split every car from its rankings.
$keyFile = $dir . '/laps.key';
if (!is_file($keyFile)) {
    // Two first requests must never derive different identities for the same car.
    $handle = @fopen($keyFile, 'x');
    if ($handle !== false) {
        @chmod($keyFile, 0600);
        fwrite($handle, bin2hex(random_bytes(32)));
        fclose($handle);
    }
}
$key = trim((string)@file_get_contents($keyFile));
if (!preg_match('~^[0-9a-f]{64}$~D', $key)) reply(503, ['error' => 'setup']);

try {
    $db = new PDO('sqlite:' . $dir . '/laps.sqlite', null, null, [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION]);
    $db->exec('PRAGMA busy_timeout = 3000');
    $db->exec('CREATE TABLE IF NOT EXISTS cars (car TEXT PRIMARY KEY, nick TEXT NOT NULL UNIQUE COLLATE NOCASE,
        token TEXT NOT NULL UNIQUE, created INTEGER NOT NULL, updated INTEGER NOT NULL)');
    $db->exec('CREATE TABLE IF NOT EXISTS drag (car TEXT NOT NULL, slot INTEGER NOT NULL,
        result INTEGER NOT NULL, PRIMARY KEY(car,slot))');
    $db->exec('CREATE TABLE IF NOT EXISTS drag_runs (car TEXT NOT NULL, slot INTEGER NOT NULL,
        summary TEXT NOT NULL, PRIMARY KEY(car,slot))');
    $db->exec('CREATE INDEX IF NOT EXISTS drag_top ON drag(slot,result)');
    $db->exec('CREATE TABLE IF NOT EXISTS drives (car TEXT NOT NULL, road TEXT NOT NULL,
        slot INTEGER NOT NULL, total INTEGER NOT NULL, PRIMARY KEY(car,road,slot))');
    $db->exec('CREATE INDEX IF NOT EXISTS drives_top ON drives(road,slot,total DESC)');
    $db->exec('CREATE TABLE IF NOT EXISTS laps (car TEXT NOT NULL, track TEXT NOT NULL, ms INTEGER NOT NULL,
        at INTEGER NOT NULL, PRIMARY KEY (car, track))');
    $db->exec('CREATE TABLE IF NOT EXISTS sectors (car TEXT NOT NULL, track TEXT NOT NULL, layout TEXT NOT NULL,
        n INTEGER NOT NULL, ms INTEGER NOT NULL, at INTEGER NOT NULL, PRIMARY KEY (car, track, layout, n))');
} catch (Throwable $e) {
    reply(503, ['error' => 'setup']);
}

function one(PDO $db, string $sql, array $args): mixed {
    $q = $db->prepare($sql);
    $q->execute($args);
    return $q->fetchColumn();
}

function rows(PDO $db, string $sql, array $args): array {
    $q = $db->prepare($sql);
    $q->execute($args);
    return $q->fetchAll(PDO::FETCH_NUM);
}

// The board of one track: the best laps, and for the given sector layout the best time of each sector. With the
// caller's own car, its place in each list (1 = first).
function board(PDO $db, string $track, ?string $layout, ?string $car): array {
    $out = ['track' => $track, 'laps' => [], 'sectors' => []];
    foreach (rows($db, 'SELECT c.nick, l.ms, l.at FROM laps l JOIN cars c ON c.car = l.car WHERE l.track = ?
            ORDER BY l.ms, l.at LIMIT ' . TOP, [$track]) as [$nick, $ms, $at]) {
        $out['laps'][] = ['nick' => $nick, 'ms' => (int)$ms, 'at' => (int)$at];
    }
    $count = $layout === null ? 0 : count(explode(',', substr($layout, strpos($layout, ':') + 1))) + 1;
    for ($n = 0; $n < $count; $n++) {
        $list = [];
        foreach (rows($db, 'SELECT c.nick, s.ms FROM sectors s JOIN cars c ON c.car = s.car WHERE s.track = ?
                AND s.layout = ? AND s.n = ? ORDER BY s.ms, s.at LIMIT ' . TOP, [$track, $layout, $n]) as [$nick, $ms]) {
            $list[] = ['nick' => $nick, 'ms' => (int)$ms];
        }
        $out['sectors'][] = $list;
    }
    if ($layout !== null) $out['layout'] = $layout;
    if ($car !== null) {
        $me = ['nick' => one($db, 'SELECT nick FROM cars WHERE car = ?', [$car])];
        $mine = one($db, 'SELECT ms FROM laps WHERE car = ? AND track = ?', [$car, $track]);
        if ($mine !== false) {
            $me['lap'] = ['ms' => (int)$mine,
                'rank' => 1 + (int)one($db, 'SELECT COUNT(*) FROM laps WHERE track = ? AND ms < ?', [$track, $mine])];
        }
        $me['sectors'] = [];
        for ($n = 0; $n < $count; $n++) {
            $s = one($db, 'SELECT ms FROM sectors WHERE car = ? AND track = ? AND layout = ? AND n = ?', [$car, $track, $layout, $n]);
            $me['sectors'][] = $s === false ? null : ['ms' => (int)$s, 'rank' => 1 + (int)one($db,
                'SELECT COUNT(*) FROM sectors WHERE track = ? AND layout = ? AND n = ? AND ms < ?', [$track, $layout, $n, $s])];
        }
        $out['me'] = $me;
    }
    return $out;
}

// Reaction, 0-60, 0-100, 201 m in ms. Only trap speed (km/h) sorts high to low.
function validSplits(array $v): bool {
    [$reaction,$sixty,$hundred,$distance,$trap] = $v;
    return $reaction>=0 && $reaction<=10000 && $sixty>0 && $sixty<=20000 &&
        ($hundred===-1 || ($hundred>$sixty && $hundred<=20000)) &&
        (($distance===-1 && $trap===-1) || ($distance>0 && $distance<=20000 && $trap>0 && $trap<=400));
}

// Each detail belongs to one run. Unavailable RPM and milestones are -1.
function validRun(mixed $csv, int $slot, int $result): bool {
    if (!is_string($csv) || strlen($csv)>300 || !preg_match('~^(?:-1|[0-9]{1,5})(?:,(?:-1|[0-9]{1,5}))*$~D',$csv)) return false;
    $v = array_map('intval',explode(',',$csv));
    $n = count($v);
    if ($n<8 || $n>56 || ($n-8)%6 || $v[$slot]!==$result || !validSplits($v) ||
        $v[5]>$v[6] || $v[6]>16000 || $v[7]<60 || $v[7]>400) return false;
    $time = -1;
    for ($j=8;$j<$n;$j+=6) {
        [$from,$to,$ms,$speed,$before,$after] = array_slice($v,$j,6);
        if ($from<1 || $from>6 || $to<1 || $to>6 || $from===$to || $ms<=$time || $ms>20000 ||
            $speed<0 || $speed>$v[7] || $before>$v[6] || $after>$v[6]) return false;
        $time=$ms;
    }
    return true;
}

function dragBoard(PDO $db, ?string $car): array {
    $out = ['event'=>'drag', 'lists'=>[]];
    for ($i=0; $i<5; $i++) {
        $order = $i===4 ? 'DESC' : 'ASC';
        $better = $i===4 ? '>' : '<';
        $list = [];
        $previous = null;
        foreach (rows($db, "SELECT c.nick,d.result,r.summary FROM drag d JOIN cars c ON d.car=c.car
            LEFT JOIN drag_runs r ON r.car=d.car AND r.slot=d.slot
            WHERE d.slot=? ORDER BY d.result $order,c.nick LIMIT ".TOP, [$i]) as [$nick,$value,$run]) {
            $value = (int)$value;
            if ($value !== $previous) $rank = count($list)+1;
            $list[] = ['nick'=>$nick, 'value'=>$value, 'rank'=>$rank, 'run'=>$run];
            $previous = $value;
        }
        $out['lists'][] = $list;
        if ($car !== null) {
            $mine = one($db, 'SELECT result FROM drag WHERE slot=? AND car=?', [$i,$car]);
            $out['me'][] = $mine === false ? 0 : 1+(int)one($db,
                "SELECT COUNT(*) FROM drag WHERE slot=? AND result $better ?", [$i,$mine]);
        }
    }
    return $out;
}

function roadSlots(mixed $id): int {
    if (!is_string($id) || !preg_match('~^([a-z]+)_(ab|ba)$~D', $id, $m) || !isset(ROADS[$m[1]]))
        reply(400, ['error'=>'road']);
    return ROADS[$m[1]]+1;
}

function driveBoard(PDO $db, string $id, ?string $car): array {
    $size = roadSlots($id);
    $out = ['road'=>$id, 'lists'=>[]];
    for ($n=0; $n<$size; $n++) {
        $list = [];
        $previous = null;
        $rank = 0;
        foreach (rows($db, 'SELECT c.nick,d.total FROM drives d JOIN cars c ON d.car=c.car
            WHERE d.road=? AND d.slot=? ORDER BY d.total DESC,c.nick LIMIT '.TOP, [$id,$n]) as [$nick,$total]) {
            $total = (int)$total;
            if ($total !== $previous) $rank = count($list)+1;
            $list[] = ['nick'=>$nick, 'count'=>$total, 'rank'=>$rank];
            $previous = $total;
        }
        $out['lists'][] = $list;
        if ($car !== null) {
            $mine = one($db, 'SELECT total FROM drives WHERE road=? AND slot=? AND car=?', [$id,$n,$car]);
            $out['me'][] = $mine === false ? 0 : 1+(int)one($db,
                'SELECT COUNT(*) FROM drives WHERE road=? AND slot=? AND total>?', [$id,$n,$mine]);
        }
    }
    return $out;
}

$token = (string)($_SERVER['HTTP_X_N_TOKEN'] ?? '');
$carOf = function (string $token) use ($db): ?string {
    if (!preg_match('~^[0-9a-f]{64}$~D', $token)) return null;
    $car = one($db, 'SELECT car FROM cars WHERE token = ?', [hash('sha256', $token)]);
    return $car === false ? null : (string)$car;
};

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    if (isset($_GET['drag'])) {
        if ($_GET['drag']!=='1') reply(400,['error'=>'event']);
        reply(200,dragBoard($db,null));
    }
    if (isset($_GET['road'])) {
        roadSlots($_GET['road']);
        reply(200, driveBoard($db, $_GET['road'], null));
    }
    $track = (string)($_GET['track'] ?? '');
    if (!in_array($track, TRACKS, true)) reply(400, ['error' => 'track']);
    $layout = isset($_GET['layout']) ? layout($_GET['layout']) : null;
    if (isset($_GET['layout']) && $layout === null) reply(400, ['error' => 'layout']);
    $car = $token === '' ? null : $carOf($token);
    if ($token !== '' && $car === null) reply(403, ['error' => 'token']);
    reply(200, board($db, $track, $layout, $car));
}
if ($_SERVER['REQUEST_METHOD'] !== 'POST') reply(405, ['error' => 'method']);
if (($_SERVER['HTTP_ORIGIN'] ?? '') !== '') reply(403, ['error' => 'origin']);   // only the head unit posts, never a page
if (!str_starts_with((string)($_SERVER['CONTENT_TYPE'] ?? ''), 'application/json')) reply(415, ['error' => 'type']);
$raw = (string)file_get_contents('php://input', false, null, 0, 2049);
if (strlen($raw) > 2048 || (strlen($raw)>1024 && (json_decode($raw,true)['op'] ?? '')!=='drag')) reply(413, ['error' => 'size']);
$body = json_decode($raw, true);
if (!is_array($body)) reply(400, ['error' => 'body']);
if (!budget($dir, 240)) reply(429, ['error' => 'busy']);

$op = $body['op'] ?? '';
$now = time();
if ($op === 'claim') {
    // A car's first claim sets its nickname and returns its token; later claims (to rename) need that token.
    $vin = vin($body['vin'] ?? null);
    $nick = nickname($body['nick'] ?? null);
    if ($vin === null) reply(400, ['error' => 'vin']);
    if ($nick === null) reply(400, ['error' => 'nick']);
    $car = hash_hmac('sha256', 'n-drive/laps/car/v1/' . $vin, $key);
    $db->beginTransaction();
    $known = one($db, 'SELECT token FROM cars WHERE car = ?', [$car]);
    $taken = one($db, 'SELECT car FROM cars WHERE nick = ?', [$nick]);
    if ($taken !== false && $taken !== $car) { $db->rollBack(); reply(409, ['error' => 'nick']); }
    if ($known === false) {
        if ((int)one($db, 'SELECT COUNT(*) FROM cars', []) >= MAX_CARS) { $db->rollBack(); reply(429, ['error' => 'full']); }
        $fresh = bin2hex(random_bytes(32));
        $db->prepare('INSERT INTO cars (car, nick, token, created, updated) VALUES (?, ?, ?, ?, ?)')
            ->execute([$car, $nick, hash('sha256', $fresh), $now, $now]);
        $db->commit();
        reply(200, ['nick' => $nick, 'token' => $fresh]);
    }
    $given = (string)($body['token'] ?? '');
    if (!preg_match('~^[0-9a-f]{64}$~D', $given) || !hash_equals((string)$known, hash('sha256', $given))) {
        $db->rollBack();
        reply(403, ['error' => 'owned']);
    }
    $db->prepare('UPDATE cars SET nick = ?, updated = ? WHERE car = ?')->execute([$nick, $now, $car]);
    $db->commit();
    reply(200, ['nick' => $nick]);
}
if ($op === 'drag') {
    $car = isset($body['token']) ? $carOf((string)$body['token']) : null;
    if (isset($body['token']) && $car === null) reply(403, ['error'=>'token']);
    if (array_key_exists('best', $body)) {
        if ($car === null) reply(403,['error'=>'token']);
        $best = $body['best'];
        if (!is_array($best) || !array_is_list($best) || count($best)!==5) reply(400,['error'=>'best']);
        foreach ($best as $v) if (!is_int($v)) reply(400,['error'=>'best']);
        if (!validSplits($best)) reply(400,['error'=>'best']);
        $runs = $body['runs'] ?? array_fill(0,5,'');
        if (!is_array($runs) || !array_is_list($runs) || count($runs)!==5) reply(400,['error'=>'runs']);
        foreach ($runs as $i=>$run) {
            if ($run!=='' && ($best[$i]<0 || !validRun($run,$i,$best[$i]))) reply(400,['error'=>'run']);
        }
        $db->beginTransaction();
        $put = $db->prepare('INSERT INTO drag(car,slot,result) VALUES(?,?,?)
            ON CONFLICT(car,slot) DO UPDATE SET result=excluded.result
            WHERE (drag.slot<4 AND excluded.result<drag.result) OR (drag.slot=4 AND excluded.result>drag.result)');
        $clear = $db->prepare('DELETE FROM drag_runs WHERE car=? AND slot=?');
        $detail = $db->prepare('INSERT INTO drag_runs(car,slot,summary) VALUES(?,?,?)');
        foreach ($best as $i=>$v) if ($v>=0) {
            $put->execute([$car,$i,$v]);
            if ($put->rowCount()===0) continue;
            $clear->execute([$car,$i]);
            if ($runs[$i]!=='') $detail->execute([$car,$i,$runs[$i]]);
        }
        $db->commit();
    }
    reply(200,dragBoard($db,$car));
}
if ($op === 'drive') {
    $id = $body['road'] ?? null;
    $size = roadSlots($id);
    $car = isset($body['token']) ? $carOf((string)$body['token']) : null;
    if (isset($body['token']) && $car === null) reply(403, ['error'=>'token']);
    if (array_key_exists('counts', $body)) {
        if (!$car) reply(403, ['error'=>'token']);
        $counts = $body['counts'];
        if (!is_array($counts) || !array_is_list($counts) || count($counts)!==$size) reply(400,['error'=>'counts']);
        foreach ($counts as $n) {
            if (!is_int($n) || $n<0 || $n>1000000 || $n<$counts[0]) reply(400,['error'=>'counts']);
        }
        // Absolute counters tolerate retries, lost replies, and snapshots arriving out of order.
        $db->beginTransaction();
        $put = $db->prepare('INSERT INTO drives(car,road,slot,total) VALUES(?,?,?,?)
            ON CONFLICT(car,road,slot) DO UPDATE SET total=excluded.total WHERE excluded.total>drives.total');
        foreach ($counts as $i=>$n) if ($n>0) $put->execute([$car,$id,$i,$n]);
        $db->commit();
    }
    reply(200, driveBoard($db,$id,$car));
}
if ($op === 'lap') {
    // A personal best from the head unit's lap timer: the lap and, for the layout it used, each sector.
    $car = $carOf((string)($body['token'] ?? ''));
    if ($car === null) reply(403, ['error' => 'token']);
    $track = (string)($body['track'] ?? '');
    if (!in_array($track, TRACKS, true)) reply(400, ['error' => 'track']);
    $lap = $body['lap'] ?? null;
    if ($lap !== null && (!is_int($lap) || $lap < 20000 || $lap > 1200000)) reply(400, ['error' => 'lap']);
    $layout = isset($body['layout']) ? layout($body['layout']) : null;
    $sectors = $body['sectors'] ?? [];
    if (isset($body['layout']) && $layout === null) reply(400, ['error' => 'layout']);
    $count = $layout === null ? 0 : count(explode(',', substr($layout, strpos($layout, ':') + 1))) + 1;
    if (!is_array($sectors) || count($sectors) > 8 || ($layout === null && $sectors) || ($layout !== null && count($sectors) !== $count))
        reply(400, ['error' => 'sectors']);
    foreach ($sectors as $s) if ($s !== null && (!is_int($s) || $s < 2000 || $s > 600000)) reply(400, ['error' => 'sectors']);
    $db->beginTransaction();
    if ($lap !== null) {
        $db->prepare('INSERT INTO laps (car, track, ms, at) VALUES (?, ?, ?, ?) ON CONFLICT (car, track)
            DO UPDATE SET ms = excluded.ms, at = excluded.at WHERE excluded.ms < laps.ms')->execute([$car, $track, $lap, $now]);
    }
    foreach ($sectors as $n => $s) {
        if ($s === null) continue;
        $db->prepare('INSERT INTO sectors (car, track, layout, n, ms, at) VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (car, track, layout, n)
            DO UPDATE SET ms = excluded.ms, at = excluded.at WHERE excluded.ms < sectors.ms')->execute([$car, $track, $layout, $n, $s, $now]);
    }
    $db->commit();
    reply(200, board($db, $track, $layout, $car));
}
reply(400, ['error' => 'op']);
