<?php
declare(strict_types=1);
// Finds the navi on a phone's tethering link without asking the user.
// The navi posts its private IPv4 address through the phone with a random key of its own;
// a web app that once connected keeps the key and asks with it. Kept for 30 minutes.
// Without a key (first visit), an IPv6 phone gets the navis recently seen in its /48:
// Korean carriers route tethering over a separate APN, so the phone's own /64 differs.
ini_set('display_errors', '0');
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: private, no-store, max-age=0');
header('X-Content-Type-Options: nosniff');

const FRESH = 1800;

function reply(int $status, array $payload): never {
    http_response_code($status);
    echo json_encode($payload);
    exit;
}

function private4(string $s): bool {
    $ip = @inet_pton($s);
    if ($ip === false || strlen($ip) !== 4 || inet_ntop($ip) !== $s) return false;
    [$a, $b] = [ord($ip[0]), ord($ip[1])];
    return $a === 10 || ($a === 172 && $b >= 16 && $b <= 31) || ($a === 192 && $b === 168);
}

// First 48 bits of an IPv6 address as 12 hex digits, or null.
function pool(string $raw): ?string {
    $ip = @inet_pton($raw);
    return $ip !== false && strlen($ip) === 16 ? bin2hex(substr($ip, 0, 6)) : null;
}

// Global write budget; no addresses are kept in it.
function budget(string $dir): bool {
    $handle = @fopen($dir . '/where-counts.json', 'c+');
    if (!$handle || !flock($handle, LOCK_EX)) return false;
    try {
        $minute = intdiv(time(), 60);
        $state = json_decode(stream_get_contents($handle, 64) ?: '[]', true) ?: [];
        $count = ($state[0] ?? null) === $minute ? (int)$state[1] : 0;
        if ($count >= 120) return false;
        $next = json_encode([$minute, $count + 1]);
        return rewind($handle) && ftruncate($handle, 0) && fwrite($handle, $next) === strlen($next);
    } finally {
        flock($handle, LOCK_UN);
        fclose($handle);
    }
}

// Records are {ip: unix time}; only fresh private addresses are returned, newest first.
function load(string $path): array {
    $data = @json_decode((string)@file_get_contents($path), true);
    $out = [];
    foreach (is_array($data) ? $data : [] as $ip => $t) {
        if (is_string($ip) && private4($ip) && is_int($t) && $t >= time() - FRESH) $out[$ip] = $t;
    }
    arsort($out);
    return $out;
}

$dir = realpath(getenv('NWEB_SEARCH_DIR') ?: '__SEARCH_DIRECTORY__');
$root = realpath($_SERVER['DOCUMENT_ROOT'] ?? '');
if (!$dir || !$root || str_starts_with($dir . '/', $root . '/')) reply(503, ['error' => 'setup']);
$store = $dir . '/where';
if (!is_dir($store) && !@mkdir($store, 0700)) reply(503, ['error' => 'setup']);
$file = fn(string $key): string => $store . '/' . hash('sha256', $key) . '.json';
$client = $_SERVER['HTTP_CF_CONNECTING_IP'] ?? $_SERVER['REMOTE_ADDR'] ?? '';

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $key = (string)($_GET['t'] ?? '');
    if ($key !== '') {
        if (!preg_match('~^[0-9a-f]{32}$~D', $key)) reply(400, ['error' => 'key']);
        reply(200, ['ips' => array_slice(array_keys(load($file('t' . $key))), 0, 1)]);
    }
    $near = pool($client);
    reply(200, ['ips' => $near === null ? [] : array_slice(array_keys(load($file('w' . $near))), 0, 4)]);
}
if ($_SERVER['REQUEST_METHOD'] !== 'POST') reply(405, ['error' => 'method']);

// "v2 <private IPv4> <IPv6 /64 the phone advertises, 16 hex, or -> <navi key, 32 hex>"
$body = (string)file_get_contents('php://input', false, null, 0, 160);
if (!preg_match('~^v2 ([0-9.]{7,15}) ([0-9a-f]{16}|-) ([0-9a-f]{32})\n?$~D', $body, $m) || !private4($m[1]))
    reply(400, ['error' => 'body']);
if (!budget($dir)) reply(429, ['error' => 'busy']);
file_put_contents($file('t' . $m[3]), json_encode([$m[1] => time()]), LOCK_EX);
// Global unicast prefixes only (2000::/3).
if ($m[2] !== '-' && (hexdec($m[2][0]) & 0xe) === 2) {
    $path = $file('w' . substr($m[2], 0, 12));
    $handle = fopen($path, 'c+');
    if ($handle && flock($handle, LOCK_EX)) {
        $seen = load($path);
        $seen[$m[1]] = time();
        arsort($seen);
        $next = json_encode(array_slice($seen, 0, 16, true));
        ftruncate($handle, 0); rewind($handle); fwrite($handle, $next);
        flock($handle, LOCK_UN);
    }
    if ($handle) fclose($handle);
}
if (random_int(0, 49) === 0) {
    foreach (glob($store . '/*.json') ?: [] as $old) if (@filemtime($old) < time() - 86400) @unlink($old);
}
reply(200, ['ok' => true]);
