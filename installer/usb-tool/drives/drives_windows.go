package drives

import (
	"bufio"
	"bytes"
	"encoding/base64"
	"encoding/json"
	"errors"
	"fmt"
	"os/exec"
	"strconv"
	"strings"
	"syscall"
	"unicode/utf16"
)

const createNoWindow = 0x08000000

// powershell runs a script (Windows PowerShell 5.1, every Windows 10/11 has it) without a console window and returns
// its UTF-8 output. The tool runs elevated (main relaunches itself), which Get-Disk, Format-Volume and chkdsk need.
func powershell(script string) ([]byte, error) { return powershellLines(script, nil) }

// psErrMarker starts the line a failed script prints its error on. PowerShell writes errors to a redirected stderr as
// CLIXML, which hides the message, so the script catches the error and prints it as plain text on stdout instead.
const psErrMarker = "VNERROR "

// powershellLines is powershell handing each output line to line as it comes (nil: just collect).
func powershellLines(script string, line func(string)) ([]byte, error) {
	script = "$ErrorActionPreference='Stop'\n$ProgressPreference='SilentlyContinue'\n[Console]::OutputEncoding=[Text.Encoding]::UTF8\n" +
		"try {\n" + script + "\n} catch { Write-Output ('" + psErrMarker + "' + ($_.Exception.Message -replace '\\s+', ' ')); exit 1 }\n"
	u := utf16.Encode([]rune(script))
	b := make([]byte, 2*len(u))
	for i, r := range u {
		b[2*i], b[2*i+1] = byte(r), byte(r>>8)
	}
	c := exec.Command("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
		"-EncodedCommand", base64.StdEncoding.EncodeToString(b))
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: createNoWindow}
	var out, errb bytes.Buffer
	c.Stderr = &errb
	pipe, err := c.StdoutPipe()
	if err != nil {
		return nil, err
	}
	if err := c.Start(); err != nil {
		return nil, err
	}
	sc := bufio.NewScanner(pipe)
	sc.Buffer(make([]byte, 64<<10), 4<<20)
	var psErr string
	for sc.Scan() {
		if t := strings.TrimPrefix(sc.Text(), "\xef\xbb\xbf"); strings.HasPrefix(t, psErrMarker) {
			psErr = strings.TrimSpace(strings.TrimPrefix(t, psErrMarker))
			continue
		}
		out.Write(sc.Bytes())
		out.WriteByte('\n')
		if line != nil {
			line(sc.Text())
		}
	}
	if err := c.Wait(); err != nil {
		if psErr != "" {
			return out.Bytes(), errors.New(psErr)
		}
		return out.Bytes(), fmt.Errorf("%v: %s", err, cleanPSError(errb.String()))
	}
	return out.Bytes(), nil
}

func cleanPSError(s string) string {
	s = strings.TrimSpace(s)
	if i := strings.Index(s, "\n"); i > 0 {
		s = s[:i]
	}
	if strings.HasPrefix(s, "#< CLIXML") {
		return "PowerShell 오류"
	}
	return s
}

// usbFilter is the PowerShell condition for a disk the tool may touch.
func usbFilter() string {
	f := "($_.BusType -eq 'USB' -and -not $_.IsBoot -and -not $_.IsSystem)"
	if img := allowedImage(); img != "" {
		if _, err := strconv.Atoi(img); err == nil {
			f = "(" + f + " -or ($_.BusType -eq 'File Backed Virtual' -and $_.Number -eq " + img + " -and -not $_.IsBoot -and -not $_.IsSystem))"
		}
	}
	return f
}

const listScript = `
$out = @()
foreach ($d in @(Get-Disk | Where-Object { FILTER })) {
  $parts = @(Get-Partition -DiskNumber $d.Number -ErrorAction SilentlyContinue | Where-Object { $_.Type -ne 'Reserved' -and $_.GptType -ne '{e3c9e316-0b5c-4db8-817d-f92df00215ae}' })
  $vol = $null; $letter = ''
  foreach ($p in $parts) { if ($p.DriveLetter -and [int]$p.DriveLetter -ne 0) { $letter = [string]$p.DriveLetter; $vol = Get-Volume -DriveLetter $p.DriveLetter -ErrorAction SilentlyContinue; break } }
  $out += [pscustomobject]@{
    Number = [int]$d.Number; Model = [string]$d.FriendlyName; Size = [int64]$d.Size; Style = [string]$d.PartitionStyle
    BusType = [string]$d.BusType; Parts = $parts.Count; Letter = $letter
    Label = $(if ($vol) { [string]$vol.FileSystemLabel } else { '' }); FS = $(if ($vol) { [string]$vol.FileSystem } else { '' })
    VolSize = $(if ($vol) { [int64]$vol.Size } else { 0 }); Free = $(if ($vol) { [int64]$vol.SizeRemaining } else { 0 })
  }
}
ConvertTo-Json -InputObject @($out) -Compress -Depth 3
`

type psDisk struct {
	Number        int
	Model, Style  string
	BusType       string
	Size, VolSize int64
	Free          int64
	Parts         int
	Letter, Label string
	FS            string
}

// List returns the USB sticks attached now.
func List() ([]Drive, error) {
	b, err := powershell(strings.Replace(listScript, "FILTER", usbFilter(), 1))
	if err != nil {
		return nil, fmt.Errorf("USB 목록: %v", err)
	}
	b = bytes.TrimSpace(bytes.TrimPrefix(b, []byte("\xef\xbb\xbf")))
	var disks []psDisk
	if len(b) > 0 {
		if err := json.Unmarshal(b, &disks); err != nil {
			return nil, fmt.Errorf("USB 목록 해석: %v", err)
		}
	}
	var out []Drive
	for _, x := range disks {
		d := Drive{ID: strconv.Itoa(x.Number), Model: x.Model, Size: x.Size, Partitions: x.Parts, Name: x.Label,
			FS: fsName(x.FS), VolSize: x.VolSize, Free: x.Free, Image: x.BusType != "USB"}
		switch x.Style {
		case "MBR":
			d.Scheme = "MBR"
		case "GPT":
			d.Scheme = "GPT"
		default:
			d.Scheme = "RAW"
		}
		if x.Letter != "" {
			d.Volume = x.Letter
			d.Mount = x.Letter + `:\`
		}
		out = append(out, d)
	}
	return out, nil
}

// format erases the stick: MBR, one FAT32 partition (Windows' own Format-Volume, which stops at 32 GB: a bigger stick
// gets a 32000 MB partition, plenty for the bundle). The drive letter is added after formatting, so Explorer does not
// pop up its own "format this disk" dialog in between.
const formatScript = `
$d = Get-Disk -Number NUM
if (-not ($d | Where-Object { FILTER })) { throw 'USB 디스크가 아닙니다' }
if ([int64]$d.Size -ne SIZE) { throw '디스크가 바뀌었습니다' }
if ($d.IsOffline) { Set-Disk -Number NUM -IsOffline $false }
if ($d.IsReadOnly) { Set-Disk -Number NUM -IsReadOnly $false }
Write-Output 'VNSTEP clear'
if ([string]$d.PartitionStyle -ne 'RAW') { Clear-Disk -Number NUM -RemoveData -RemoveOEM -Confirm:$false }
Write-Output 'VNSTEP init'
# Clear-Disk leaves a removable stick MBR (Windows cannot make removable media RAW) and Initialize-Disk refuses a disk
# that is already initialized, so look again: initialize a RAW disk, convert a GPT one, keep an (empty) MBR one.
$style = [string](Get-Disk -Number NUM).PartitionStyle
if ($style -eq 'RAW') { Initialize-Disk -Number NUM -PartitionStyle MBR }
elseif ($style -ne 'MBR') { Set-Disk -Number NUM -PartitionStyle MBR }
Write-Output 'VNSTEP partition'
if ([int64]$d.Size -gt 32000MB) { $p = New-Partition -DiskNumber NUM -Size 32000MB -MbrType FAT32 }
else { $p = New-Partition -DiskNumber NUM -UseMaximumSize -MbrType FAT32 }
Write-Output 'VNSTEP format'
Format-Volume -Partition $p -FileSystem FAT32 -NewFileSystemLabel 'LABEL' -Confirm:$false -Force | Out-Null
Write-Output 'VNSTEP letter'
$p | Add-PartitionAccessPath -AssignDriveLetter
Write-Output 'VNSTEP done'
`

func format(d Drive, p Progress) error {
	s := strings.NewReplacer("NUM", d.ID, "SIZE", strconv.FormatInt(d.Size, 10), "LABEL", Label, "FILTER", usbFilter()).Replace(formatScript)
	_, err := powershellLines(s, func(line string) { formatLine(line, p) })
	return err
}

// Eject asks Explorer to eject the drive letter (the same as "꺼내기" in Explorer).
func Eject(d Drive) error {
	if d.Volume == "" {
		return fmt.Errorf("드라이브 문자가 없습니다")
	}
	_, err := powershell(`(New-Object -ComObject Shell.Application).Namespace(17).ParseName('` + d.Volume + `:').InvokeVerb('Eject')`)
	return err
}

// Verify runs chkdsk read-only (no /f) on the drive letter.
func Verify(d Drive) (string, error) {
	if d.Volume == "" {
		return "", fmt.Errorf("검사할 볼륨이 없습니다")
	}
	c := exec.Command("cmd.exe", "/d", "/c", "chcp 65001 >nul & chkdsk "+d.Volume+":")
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: createNoWindow}
	out, err := c.CombinedOutput()
	return strings.TrimSpace(string(out)), err
}
