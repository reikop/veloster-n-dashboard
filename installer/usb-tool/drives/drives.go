// Package drives lists USB sticks, checks them for the head unit and formats them FAT32.
//
// Only removable USB disks are listed (macOS: external physical disks on the USB bus; Windows: Get-Disk BusType USB,
// never the boot or system disk). For tests, VN_USB_TOOL_ALLOW_IMAGE names one disk image (macOS disk5, Windows a
// virtual disk's number) that is listed too; nothing else is ever listed.
package drives

import (
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"time"
)

// Label is the volume name a format gives (FAT32: at most 11 upper-case characters).
const Label = "VNUPDATE"

// Drive is one USB stick and the volume the tool works with (its first mounted partition).
type Drive struct {
	ID         string `json:"id"`         // macOS: disk4; Windows: the disk number
	Volume     string `json:"volume"`     // macOS: disk4s1; Windows: the drive letter
	Mount      string `json:"mount"`      // /Volumes/VNUPDATE or E:\ ("" when nothing is mounted)
	Name       string `json:"name"`       // volume label
	Model      string `json:"model"`      // the stick's product name
	FS         string `json:"fs"`         // FAT32, FAT16, exFAT, NTFS, APFS, HFS+, or ""
	Size       int64  `json:"size"`       // whole disk, bytes
	VolSize    int64  `json:"volSize"`    // the volume, bytes
	Free       int64  `json:"free"`       // free bytes on the volume
	Scheme     string `json:"scheme"`     // MBR, GPT or RAW
	Partitions int    `json:"partitions"` // partitions on the disk
	Image      bool   `json:"image"`      // a disk image (tests only)
}

// allowedImage is the one disk image tests may use, or "".
func allowedImage() string { return os.Getenv("VN_USB_TOOL_ALLOW_IMAGE") }

// Status of one check.
const (
	OK   = "ok"
	Warn = "warn"
	Fail = "fail"
)

// Finding is one line of a check.
type Finding struct {
	Item    string `json:"item"`
	Status  string `json:"status"`
	Message string `json:"message"`
}

// Need is the room a bundle needs on the stick, with margin.
const Need = 64 << 20

// Check looks at what the head unit needs: a mounted FAT32 volume in an MBR partition table, one partition, room for the
// bundle, and a file that writes and reads back. It does not change anything but a small test file it removes.
func Check(d Drive) []Finding {
	var out []Finding
	add := func(item, status, format string, a ...any) {
		out = append(out, Finding{item, status, fmt.Sprintf(format, a...)})
	}
	switch d.FS {
	case "FAT32":
		add("파일 시스템", OK, "FAT32")
	case "":
		add("파일 시스템", Fail, "읽을 수 있는 파일 시스템이 없습니다. FAT32로 포맷하세요.")
	default:
		add("파일 시스템", Fail, "%s입니다. 헤드유닛은 FAT32만 확실히 읽습니다. FAT32로 포맷하세요.", d.FS)
	}
	switch d.Scheme {
	case "MBR":
		add("파티션 방식", OK, "MBR")
	case "GPT":
		add("파티션 방식", Warn, "GPT입니다. Android 4.2 헤드유닛은 MBR만 읽을 수 있습니다. 포맷하면 MBR로 바뀝니다.")
	default:
		add("파티션 방식", Warn, "파티션 표가 없습니다(%s). 포맷하면 MBR로 바뀝니다.", d.Scheme)
	}
	if d.Partitions > 1 {
		add("파티션 수", Warn, "파티션이 %d개입니다. 헤드유닛은 첫 번째만 읽을 수 있습니다.", d.Partitions)
	} else {
		add("파티션 수", OK, "%d개", d.Partitions)
	}
	if d.Mount == "" {
		add("연결", Fail, "볼륨이 마운트되지 않았습니다.")
		return out
	}
	if d.Free < Need {
		add("남은 공간", Fail, "%s 남음. 최소 %s가 필요합니다.", Bytes(d.Free), Bytes(Need))
	} else {
		add("남은 공간", OK, "%s 남음", Bytes(d.Free))
	}
	if err := writeTest(d.Mount); err != nil {
		add("쓰기·읽기", Fail, "실패: %v (쓰기 금지 스위치나 손상을 확인하세요)", err)
	} else {
		add("쓰기·읽기", OK, "시험 파일을 쓰고 읽고 지웠습니다")
	}
	return out
}

func writeTest(mount string) error {
	p := filepath.Join(mount, fmt.Sprintf(".vn-write-test-%d", time.Now().UnixNano()))
	want := []byte("veloster n usb write test\n")
	if err := os.WriteFile(p, want, 0o644); err != nil {
		return err
	}
	defer os.Remove(p)
	got, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	if string(got) != string(want) {
		return errors.New("읽은 내용이 다릅니다")
	}
	return os.Remove(p)
}

// Find returns the listed drive with id, so every destructive step works on a freshly listed stick.
func Find(id string) (Drive, error) {
	list, err := List()
	if err != nil {
		return Drive{}, err
	}
	for _, d := range list {
		if d.ID == id {
			return d, nil
		}
	}
	return Drive{}, fmt.Errorf("USB %s를 찾지 못했습니다 (빠졌거나 바뀌었습니다)", id)
}

// MaxFormat is the largest disk the tool formats: USB hard disks and SSDs are on the USB bus too, and a stick for the
// head unit does not need more.
const MaxFormat = 256 << 30

// Formattable says why a listed disk may not be formatted ("" when it may).
func Formattable(d Drive) string {
	if d.Size > MaxFormat {
		return fmt.Sprintf("%s는 USB 메모리로 보기에 너무 큽니다(외장 하드·SSD일 수 있음). %s 이하만 포맷합니다.", Bytes(d.Size), Bytes(MaxFormat))
	}
	return ""
}

// Progress gets a fraction (0..1) and a Korean line for the step a long operation is on.
type Progress func(fraction float64, step string)

// formatSteps maps what the system formatter prints to how far along it is. diskutil and Format-Volume report steps,
// not percentages, so the bar moves by step.
var formatSteps = []struct {
	marker   string
	fraction float64
	step     string
}{
	{"Started erase", 0.05, "포맷 시작"},
	{"Unmounting", 0.15, "USB 연결 해제"},
	{"Creating the partition map", 0.30, "MBR 파티션 표 만드는 중"},
	{"Waiting for partitions", 0.45, "파티션 준비 중"},
	{"Formatting", 0.60, "FAT32로 포맷하는 중"},
	{"Mounting", 0.90, "다시 연결하는 중"},
	{"Finished erase", 1, "포맷 완료"},
	{"VNSTEP clear", 0.10, "기존 파티션 지우는 중"},
	{"VNSTEP init", 0.25, "MBR 파티션 표 만드는 중"},
	{"VNSTEP partition", 0.40, "파티션 만드는 중"},
	{"VNSTEP format", 0.55, "FAT32로 포맷하는 중"},
	{"VNSTEP letter", 0.90, "드라이브 문자 붙이는 중"},
	{"VNSTEP done", 1, "포맷 완료"},
}

// formatLine reports the step a formatter output line marks, if any.
func formatLine(line string, p Progress) {
	if p == nil {
		return
	}
	for _, f := range formatSteps {
		if strings.Contains(line, f.marker) {
			p(f.fraction, f.step)
			return
		}
	}
}

// FormatChecked formats the stick id after checking it is still the same USB disk (same size) the user confirmed.
func FormatChecked(id string, size int64) error { return FormatWithProgress(id, size, nil) }

// FormatWithProgress is FormatChecked reporting each step.
func FormatWithProgress(id string, size int64, p Progress) error {
	d, err := Find(id)
	if err != nil {
		return err
	}
	if d.Size != size {
		return fmt.Errorf("USB %s의 크기가 확인할 때와 다릅니다. 다시 선택하세요", id)
	}
	if why := Formattable(d); why != "" {
		return errors.New(why)
	}
	return format(d, p)
}

// Bytes formats a size for people.
func Bytes(n int64) string {
	switch {
	case n >= 1<<30:
		return fmt.Sprintf("%.1f GB", float64(n)/(1<<30))
	case n >= 1<<20:
		return fmt.Sprintf("%.1f MB", float64(n)/(1<<20))
	default:
		return fmt.Sprintf("%d KB", n>>10)
	}
}

func fsName(s string) string {
	l := strings.ToLower(s)
	switch {
	case strings.Contains(l, "fat32"):
		return "FAT32"
	case strings.Contains(l, "fat16"):
		return "FAT16"
	case strings.Contains(l, "fat12"):
		return "FAT12"
	case strings.Contains(l, "exfat"):
		return "exFAT"
	case strings.Contains(l, "ntfs"):
		return "NTFS"
	case strings.Contains(l, "apfs"):
		return "APFS"
	case strings.Contains(l, "mac os extended"), strings.Contains(l, "hfs"):
		return "HFS+"
	case l == "fat", l == "msdos":
		return "FAT"
	}
	return s
}
