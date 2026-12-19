<?php
declare(strict_types=1);
// 블루투스 진단 (DiagReport.java). With the phone's internet the navi posts the whole deflated report
// itself (X-N-Diag: v1 <id>, no Origin). Without it the navi shows QR pages whose fragment holds
// "<id>.<page>.<pages>.<base64url deflate>": GET is the page the phone's camera opens; it keeps the
// pages in this browser and posts them once all were scanned, from this origin only. The fragment
// never reaches the server. Reports are kept gzip'd 60 days, at most 500, with no client address.
ini_set('display_errors', '0');
header('X-Content-Type-Options: nosniff');
header('Referrer-Policy: no-referrer');
header('Cache-Control: private, no-store, max-age=0');

const ORIGIN = 'https://reikop.io';
const MAX_BODY = 16384;      // four pages of version 30-L
const MAX_NAVI = 2097152;    // the navi's own upload (DiagReport.DIRECT)
const MAX_TEXT = 33554432;   // inflated
const KEEP_DAYS = 60;
const MAX_FILES = 500;

function reply(int $status, array $payload): never {
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($payload);
    exit;
}

function budget(string $dir): bool {
    $handle = @fopen($dir . '/diag-counts.json', 'c+');
    if (!$handle || !flock($handle, LOCK_EX)) return false;
    try {
        $minute = intdiv(time(), 60);
        $state = json_decode(stream_get_contents($handle, 64) ?: '[]', true) ?: [];
        $count = ($state[0] ?? null) === $minute ? (int)$state[1] : 0;
        if ($count >= 20) return false;
        $next = json_encode([$minute, $count + 1]);
        return rewind($handle) && ftruncate($handle, 0) && fwrite($handle, $next) === strlen($next);
    } finally {
        flock($handle, LOCK_UN);
        fclose($handle);
    }
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $navi = $_SERVER['HTTP_X_N_DIAG'] ?? null;
    if ($navi !== null) {
        // the head unit: no browser sends this header without a preflight, which is refused
        if (isset($_SERVER['HTTP_ORIGIN'])) reply(403, ['error' => 'origin']);
        if (!preg_match('~^v1 ([a-hj-km-np-z2-9]{8})$~D', $navi, $m)) reply(400, ['error' => 'id']);
        if (($_SERVER['CONTENT_TYPE'] ?? '') !== 'application/octet-stream') reply(415, ['error' => 'type']);
        $raw = (string)file_get_contents('php://input', false, null, 0, MAX_NAVI + 1);
        if (strlen($raw) > MAX_NAVI) reply(413, ['error' => 'size']);
        $id = $m[1];
    } else {
        if (($_SERVER['HTTP_ORIGIN'] ?? '') !== ORIGIN) reply(403, ['error' => 'origin']);
        $body = (string)file_get_contents('php://input', false, null, 0, MAX_BODY + 1);
        if (strlen($body) > MAX_BODY || !preg_match('~^v1 ([a-hj-km-np-z2-9]{8})\n([A-Za-z0-9_-]{4,})$~D', $body, $m))
            reply(400, ['error' => 'body']);
        $raw = base64_decode(strtr($m[2], '-_', '+/'), true);
        $id = $m[1];
    }
    $dir = realpath(getenv('NWEB_SEARCH_DIR') ?: '__SEARCH_DIRECTORY__');
    $root = realpath($_SERVER['DOCUMENT_ROOT'] ?? '');
    if (!$dir || !$root || str_starts_with($dir . '/', $root . '/')) reply(503, ['error' => 'setup']);
    $store = $dir . '/diag';
    if (!is_dir($store) && !@mkdir($store, 0700)) reply(503, ['error' => 'setup']);
    $text = $raw === false || $raw === '' ? false : @gzinflate($raw, MAX_TEXT);
    if ($text === false || !str_starts_with($text, 'VNDIAG1 ') || !preg_match('//u', $text))
        reply(400, ['error' => 'report']);
    if (glob($store . '/*-' . $id . '.txt.gz')) reply(200, ['ok' => true, 'id' => $id, 'again' => true]);
    if (!budget($dir)) reply(429, ['error' => 'busy']);
    $files = glob($store . '/*.txt.gz') ?: [];
    if (count($files) >= MAX_FILES) {
        sort($files);
        foreach (array_slice($files, 0, count($files) - MAX_FILES + 1) as $f) @unlink($f);
    }
    $path = $store . '/' . gmdate('Ymd-His') . '-' . $id . '.txt.gz';
    if (file_put_contents($path, gzencode($text, 6), LOCK_EX) === false) reply(503, ['error' => 'store']);
    @chmod($path, 0600);
    if (random_int(0, 19) === 0) {
        foreach ($files as $f) if (@filemtime($f) < time() - KEEP_DAYS * 86400) @unlink($f);
    }
    reply(200, ['ok' => true, 'id' => $id]);
}
if ($_SERVER['REQUEST_METHOD'] !== 'GET' && $_SERVER['REQUEST_METHOD'] !== 'HEAD') reply(405, ['error' => 'method']);

$nonce = base64_encode(random_bytes(16));
header('Content-Type: text/html; charset=utf-8');
header("Content-Security-Policy: default-src 'none'; script-src 'nonce-$nonce'; style-src 'nonce-$nonce'; "
    . "connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'");
?><!doctype html>
<html lang="ko"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>N Drive 블루투스 진단</title>
<style nonce="<?= $nonce ?>">
body{margin:0;font:16px/1.5 -apple-system,system-ui,sans-serif;background:#080f18;color:#f2f7ff}
main{max-width:30rem;margin:0 auto;padding:1.6rem 1.2rem}
h1{font-size:1.3rem;margin:0 0 1rem}
#state{font-size:1.15rem;font-weight:700;color:#9adaff}
#id{font:700 1.8rem ui-monospace,monospace;color:#84ebc2;letter-spacing:.08em}
.dots{display:flex;flex-wrap:wrap;gap:.35rem;margin:1rem 0}
.dots span{width:2rem;height:2rem;border-radius:.4rem;background:#1b2a38;display:grid;place-items:center;font-size:.85rem}
.dots span.ok{background:#84ebc2;color:#080f18}
p{color:#b7c7d8}
button{font:inherit;padding:.6rem 1rem;border-radius:.5rem;border:0;background:#9adaff;color:#080f18;font-weight:700}
</style></head>
<body><main>
<h1>N Drive 블루투스 진단</h1>
<div id="state">QR을 확인하는 중…</div>
<div class="dots" id="dots"></div>
<p id="note"></p>
<div id="done" hidden><p>진단 번호</p><div id="id"></div><p>이 번호를 개발자에게 알려 주세요.</p></div>
<button id="retry" hidden>다시 보내기</button>
</main>
<script nonce="<?= $nonce ?>">
(()=>{
 const $=id=>document.getElementById(id),PREFIX='vn-diag-';
 const say=(state,note)=>{$('state').textContent=state;$('note').textContent=note||''};
 const m=/^#([a-hj-km-np-z2-9]{8})\.([1-9][0-9]?)\.([1-9][0-9]?)\.([A-Za-z0-9_-]+)$/.exec(location.hash);
 let id=null;
 if(m){
  history.replaceState(null,'',location.pathname);   // the report stays out of the history
  id=m[1];const page=+m[2],pages=+m[3];
  if(page<=pages){
   let saved={};try{saved=JSON.parse(localStorage.getItem(PREFIX+id)||'{}')}catch(e){}
   if(saved.pages!==pages)saved={pages,parts:{}};
   saved.parts[page]=m[4];saved.at=Date.now();
   try{localStorage.setItem(PREFIX+id,JSON.stringify(saved))}catch(e){}
   sessionStorage.setItem('vn-diag-last',id);
  }
 }else id=sessionStorage.getItem('vn-diag-last');
 // older reports this browser never finished
 for(let i=localStorage.length-1;i>=0;i--){
  const k=localStorage.key(i);
  if(!k||!k.startsWith(PREFIX))continue;
  try{if(Date.now()-JSON.parse(localStorage.getItem(k)).at>86400000)localStorage.removeItem(k)}catch(e){localStorage.removeItem(k)}
 }
 let saved=null;try{saved=id&&JSON.parse(localStorage.getItem(PREFIX+id))}catch(e){}
 if(!saved){say('내비의 진단 QR을 휴대폰 카메라로 찍어 주세요.','내비: 휴대폰 연결 → 블루투스 패치 → 진단 보내기');return}
 const dots=$('dots'),missing=[];
 for(let i=1;i<=saved.pages;i++){
  const d=document.createElement('span');d.textContent=i;
  if(saved.parts[i])d.className='ok';else missing.push(i);
  dots.append(d);
 }
 if(missing.length){
  say(`${saved.pages-missing.length} / ${saved.pages}장 받음`,`내비에서 '다음'을 눌러 ${missing.join(', ')}번 QR도 찍어 주세요. 찍을 때마다 이 화면이 다시 열립니다.`);
  return;
 }
 const send=async()=>{
  $('retry').hidden=true;say('보내는 중…');
  let data='';for(let i=1;i<=saved.pages;i++)data+=saved.parts[i];
  try{
   const r=await fetch('diag.php',{method:'POST',headers:{'Content-Type':'text/plain'},body:`v1 ${id}\n${data}`,credentials:'omit',cache:'no-store'});
   const j=await r.json().catch(()=>({}));
   if(!r.ok||!j.ok)throw new Error(j.error||r.status);
   localStorage.removeItem(PREFIX+id);
   say('보냈습니다. 고맙습니다.');$('id').textContent=id;$('done').hidden=false;
  }catch(e){
   say('보내지 못했습니다',`휴대폰 인터넷을 확인한 뒤 다시 보내 주세요. (${e.message})`);$('retry').hidden=false;
  }
 };
 $('retry').onclick=send;send();
})();
</script></body></html>
