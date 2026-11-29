# Windows end to end on a VHD (never a real disk): list, format FAT32 (Get-Disk / Format-Volume, elevated runner),
# write a real release bundle, check.   usage: test\windows.ps1 TOOL.exe vn-usb-update.zip
param([Parameter(Mandatory)] [string]$Tool, [Parameter(Mandatory)] [string]$Zip)
$ErrorActionPreference = 'Stop'
function Fail($m) { Write-Error "FAIL: $m"; exit 1 }
function Run([string[]]$a) { $o = & $Tool @a 2>&1 | Out-String; $script:code = $LASTEXITCODE; Write-Host $o; return $o }
$vhd = Join-Path $env:RUNNER_TEMP 'vn-usb-test.vhd'
$dp = Join-Path $env:RUNNER_TEMP 'dp.txt'
"create vdisk file=`"$vhd`" maximum=200 type=fixed`r`nselect vdisk file=`"$vhd`"`r`nattach vdisk" | Set-Content $dp -Encoding ascii
diskpart /s $dp | Out-Null
try {
  $disk = Get-Disk | Where-Object { $_.BusType -eq 'File Backed Virtual' -and $_.Location -like '*vn-usb-test.vhd' }
  if (-not $disk) { Fail 'VHD not attached' }
  $o = Run @('list'); if ($o -match "^$($disk.Number)\s") { Fail 'VHD listed without VN_USB_TOOL_ALLOW_IMAGE' }
  $env:VN_USB_TOOL_ALLOW_IMAGE = "$($disk.Number)"
  $o = Run @('list'); if ($o -notmatch "(?m)^$($disk.Number)\t") { Fail "list: $o" }
  $size = "$([int64]$disk.Size)"
  $o = Run @('format', "$($disk.Number)"); if ($code -eq 0) { Fail 'formatted without --yes' }
  $o = Run @('format', "$($disk.Number)", '--yes'); if ($code -eq 0) { Fail 'formatted without --size' }
  $o = Run @('format', "$($disk.Number)", '--yes', '--size', '12345'); if ($code -eq 0) { Fail 'formatted with a wrong size' }
  $o = Run @('format', "$($disk.Number)", '--yes', '--size', $size); if ($code -ne 0) { Fail "format: $o" }
  $o = Run @('list'); if ($o -notmatch "(?m)^$($disk.Number)\t[A-Z]:\\\tFAT32\t") { Fail "after format: $o" }
  $o = Run @('write', "$($disk.Number)", '--zip', $Zip); if ($code -ne 0) { Fail "write: $o" }
  $o = Run @('check', "$($disk.Number)"); if ($code -ne 0) { Fail "check: $o" }
  $letter = (Get-Partition -DiskNumber $disk.Number | Where-Object DriveLetter | Select-Object -First 1).DriveLetter
  if (-not (Test-Path "${letter}:\vn-update\manifest.txt")) { Fail 'no manifest' }
  if ((Get-Volume -DriveLetter $letter).FileSystem -ne 'FAT32') { Fail 'not FAT32' }
  Write-Host 'PASS: Windows USB tool on a VHD'
} finally {
  "select vdisk file=`"$vhd`"`r`ndetach vdisk" | Set-Content $dp -Encoding ascii
  diskpart /s $dp | Out-Null
}
