<?php
declare(strict_types=1);
// Serve the published receipt reader files to the vehicle page with CORS.
// Same folder as the static files. Fixed names only; no other path is readable.
ini_set('display_errors', '0');
header('X-Content-Type-Options: nosniff');
header('Vary: Origin');

function allowed(string $origin): bool {
    if ($origin === 'http://veloster.local:8787') return true;
    if (!preg_match('~^http://([0-9.]+):8787$~D', $origin, $m)) return false;
    $ip = @inet_pton($m[1]);
    if ($ip === false || strlen($ip) !== 4) return false;
    [$a, $b] = [ord($ip[0]), ord($ip[1])];
    return $a === 10 || ($a === 172 && $b >= 16 && $b <= 31) || ($a === 192 && $b === 168);
}

$origin = $_SERVER['HTTP_ORIGIN'] ?? '';
if (allowed($origin)) header('Access-Control-Allow-Origin: ' . $origin);
$method = $_SERVER['REQUEST_METHOD'] ?? '';
if ($method === 'OPTIONS') {
    header('Access-Control-Allow-Methods: GET');
    http_response_code(204);
    exit;
}
$name = $_GET['f'] ?? '';
if ($method !== 'GET' || !is_string($name) || !preg_match('~^paddle-[1-9]\.bin$~D', $name)) {
    http_response_code(404);
    exit;
}
$path = __DIR__ . '/' . $name;
if (!is_file($path) || is_link($path)) {
    http_response_code(404);
    exit;
}
// The client verifies every byte against the hash built into the vehicle page.
header('Content-Type: application/octet-stream');
header('Content-Length: ' . filesize($path));
header('Cache-Control: public, max-age=86400');
readfile($path);
