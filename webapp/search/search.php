<?php
declare(strict_types=1);
// Deploy this endpoint alone. The REST key and the quota counters live outside the web root.
ini_set('display_errors', '0');
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: private, no-store, max-age=0');
header('X-Content-Type-Options: nosniff');
header('Vary: Origin');

function reply(int $status, array $payload): never {
    http_response_code($status);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);
    exit;
}

function allowed(string $origin): bool {
    if ($origin === 'https://reikop.io' || $origin === 'http://veloster.local:8787') return true;
    if (!preg_match('~^http://([0-9.]+):8787$~D', $origin, $m)) return false;
    $ip = @inet_pton($m[1]);
    if ($ip === false || strlen($ip) !== 4) return false;
    [$a, $b] = [ord($ip[0]), ord($ip[1])];
    return $a === 10 || ($a === 172 && $b >= 16 && $b <= 31) || ($a === 192 && $b === 168);
}

// A shared budget also bounds traffic from non-browser callers. No request contents or IPs.
function consume(string $dir): bool {
    $handle = @fopen($dir . '/search-counts.json', 'c+');
    if (!$handle || !flock($handle, LOCK_EX)) throw new RuntimeException();
    try {
        $stored = stream_get_contents($handle, 160);
        $state = $stored === '' ? [] : json_decode($stored, true, 4, JSON_THROW_ON_ERROR);
        $minute = intdiv(time(), 60);
        $day = intdiv($minute + 540, 1440);
        $short = ($state[0] ?? null) === $minute ? $state[1] : 0;
        $long = ($state[2] ?? null) === $day ? $state[3] : 0;
        if ($short >= 60 || $long >= 10000) return false;
        $next = json_encode([$minute, $short + 1, $day, $long + 1]);
        if (!rewind($handle) || !ftruncate($handle, 0) || fwrite($handle, $next) !== strlen($next)
            || !fflush($handle)) throw new RuntimeException();
        return true;
    } finally {
        flock($handle, LOCK_UN);
        fclose($handle);
    }
}

function lookup(string $type, string $query, string $key, ?array $near): array {
    $path = $type === 'address' ? 'address' : 'keyword';
    $url = 'https://dapi.kakao.com/v2/local/search/' . $path . '.json?query=' . rawurlencode($query) . '&size=15';
    if ($type === 'keyword' && $near !== null) {
        $url .= '&sort=distance&x=' . $near['lon'] . '&y=' . $near['lat'];
    }
    $curl = curl_init($url);
    $body = '';
    curl_setopt_array($curl, [
        CURLOPT_HTTPHEADER => ['Authorization: KakaoAK ' . $key, 'Accept: application/json'],
        CURLOPT_CONNECTTIMEOUT_MS => 1500,
        CURLOPT_TIMEOUT_MS => 3500,
        CURLOPT_FOLLOWLOCATION => false,
        CURLOPT_SSL_VERIFYPEER => true,
        CURLOPT_SSL_VERIFYHOST => 2,
        CURLOPT_WRITEFUNCTION => static function ($curl, $chunk) use (&$body) {
            if (strlen($body) + strlen($chunk) > 262144) return 0;
            $body .= $chunk;
            return strlen($chunk);
        },
    ]);
    if (curl_exec($curl) === false) throw new RuntimeException();
    $status = curl_getinfo($curl, CURLINFO_RESPONSE_CODE);
    if ($status === 429) reply(429, ['error'=>'busy']);
    if ($status === 401 || $status === 403) reply(503, ['error'=>'setup']);
    if ($status !== 200) throw new RuntimeException();
    $data = json_decode($body, true, 16, JSON_THROW_ON_ERROR);
    if (!is_array($data['documents'] ?? null)) throw new RuntimeException();
    return $data['documents'];
}

function candidates(string $type, array $documents): array {
    $results = [];
    foreach (array_slice($documents, 0, 15) as $p) {
        if (!is_array($p) || !is_numeric($p['x'] ?? null) || !is_numeric($p['y'] ?? null)) continue;
        $lon = (float)$p['x'];
        $lat = (float)$p['y'];
        if ($lon < 124 || $lon > 132 || $lat < 33 || $lat > 39) continue;
        if ($type === 'address') {
            // The coordinates of a whole region or street are not a destination.
            if (!in_array($p['address_type'] ?? '', ['ROAD_ADDR', 'REGION_ADDR'], true)) continue;
            $road = $p['road_address'] ?? [];
            $addr = $road['address_name'] ?? $p['address_name'] ?? '';
            $name = ($road['building_name'] ?? '') ?: $addr;
        } else {
            $name = $p['place_name'] ?? '';
            $addr = ($p['road_address_name'] ?? '') ?: ($p['address_name'] ?? '');
        }
        if (!is_string($name) || !is_string($addr) || trim($name) === '') continue;
        $results[] = ['name'=>$name, 'addr'=>$name === $addr ? '' : $addr, 'lat'=>$lat, 'lon'=>$lon];
    }
    return $results;
}

$origin = $_SERVER['HTTP_ORIGIN'] ?? '';
if (!allowed($origin)) reply(403, ['error'=>'origin']);
header('Access-Control-Allow-Origin: ' . $origin);
header('Access-Control-Allow-Methods: POST');
header('Access-Control-Allow-Headers: Content-Type');
$method = $_SERVER['REQUEST_METHOD'] ?? '';
if ($method === 'OPTIONS') {
    http_response_code(204);
    exit;
}
if ($method !== 'POST') reply(405, ['error'=>'method']);
if (!preg_match('~^application/json(?:\s*;|$)~i', $_SERVER['CONTENT_TYPE'] ?? '')) reply(415, ['error'=>'format']);
$raw = file_get_contents('php://input', false, null, 0, 1025);
if ($raw === false || strlen($raw) > 1024) reply(413, ['error'=>'size']);
$input = json_decode($raw, true, 3);
$q = is_string($input['q'] ?? null) ? trim($input['q']) : '';
if (!preg_match('/^[^\p{C}]{1,100}$/uD', $q) || preg_match('~https?://~i', $q) || array_diff_key($input, ['q'=>1,'near'=>1]))
    reply(400, ['error'=>'query']);
$near = null;
if (array_key_exists('near', $input)) {
    $near = $input['near'];
    if (!is_array($near) || count($near) !== 2) reply(400, ['error'=>'location']);
    foreach (['lat'=>[33,39], 'lon'=>[124,132]] as $axis => [$min,$max]) {
        $value = $near[$axis] ?? null;
        if ((!is_float($value) && !is_int($value)) || $value < $min || $value > $max)
            reply(400, ['error'=>'location']);
        $near[$axis] = round($value, 3);
    }
}

try {
    $dir = realpath(getenv('NWEB_SEARCH_DIR') ?: '__SEARCH_DIRECTORY__');
    $root = realpath($_SERVER['DOCUMENT_ROOT'] ?? '');
    if (!$dir || !$root || str_starts_with($dir . '/', $root . '/') || !function_exists('curl_init'))
        reply(503, ['error'=>'setup']);
    $keyFile = $dir . '/kakao.key';
    if (is_link($keyFile)) reply(503, ['error'=>'setup']);
    $key = trim((string)@file_get_contents($keyFile, false, null, 0, 160));
    if (!preg_match('/^[a-zA-Z0-9_-]{16,128}$/D', $key)) reply(503, ['error'=>'setup']);
    if (!consume($dir)) reply(429, ['error'=>'busy']);
    $address = preg_match('/[가-힣0-9](로|길|동|리|가|면|읍)\s*(?:산|지하)?\s*\d+(?:-\d+)?(?:번지)?$/uD', $q);
    foreach ($address ? ['address','keyword'] : ['keyword','address'] as $type) {
        $items = candidates($type, lookup($type, $q, $key, $near));
        if ($items) break;
    }
    reply(200, ['items'=>$items]);
} catch (Throwable $error) {
    reply(502, ['error'=>'unavailable']);
}
