package drives

import (
	"strings"
	"testing"
)

func TestParsePlist(t *testing.T) {
	v, err := parsePlist([]byte(`<?xml version="1.0"?><plist version="1.0"><dict>
<key>AllDisksAndPartitions</key><array><dict><key>Content</key><string>FDisk_partition_scheme</string>
<key>DeviceIdentifier</key><string>disk5</string><key>Partitions</key><array><dict><key>Content</key><string>DOS_FAT_32</string>
<key>MountPoint</key><string>/Volumes/VN &amp; 1</string><key>Size</key><integer>104857088</integer></dict></array>
<key>Size</key><integer>104857600</integer></dict></array><key>Internal</key><false/><key>WholeDisks</key><array/></dict></plist>`))
	if err != nil {
		t.Fatal(err)
	}
	top := v.(map[string]any)
	disk := pList(top, "AllDisksAndPartitions")[0].(map[string]any)
	part := pList(disk, "Partitions")[0].(map[string]any)
	if pStr(disk, "DeviceIdentifier") != "disk5" || pInt(disk, "Size") != 104857600 || pStr(part, "MountPoint") != "/Volumes/VN & 1" || pBool(top, "Internal") {
		t.Fatalf("%#v", top)
	}
	if len(pList(top, "WholeDisks")) != 0 {
		t.Fatal("empty array")
	}
}

func TestFsName(t *testing.T) {
	for in, want := range map[string]string{"MS-DOS (FAT32)": "FAT32", "MS-DOS (FAT16)": "FAT16", "ExFAT": "exFAT", "FAT32": "FAT32",
		"exFAT": "exFAT", "NTFS": "NTFS", "Mac OS Extended (Journaled)": "HFS+", "APFS": "APFS", "": ""} {
		if got := fsName(in); got != want {
			t.Errorf("%q -> %q", in, got)
		}
	}
}

func status(f []Finding, item string) string {
	for _, x := range f {
		if x.Item == item {
			return x.Status
		}
	}
	return ""
}

func TestCheck(t *testing.T) {
	good := Drive{FS: "FAT32", Scheme: "MBR", Partitions: 1, Mount: t.TempDir(), Free: 1 << 30}
	f := Check(good)
	for _, x := range f {
		if x.Status != OK {
			t.Errorf("%+v", x)
		}
	}
	bad := Check(Drive{FS: "exFAT", Scheme: "GPT", Partitions: 2, Mount: t.TempDir(), Free: 1 << 20})
	if status(bad, "파일 시스템") != Fail || status(bad, "파티션 방식") != Warn || status(bad, "파티션 수") != Warn || status(bad, "남은 공간") != Fail {
		t.Errorf("%+v", bad)
	}
	if !strings.Contains(bad[0].Message, "exFAT") {
		t.Error(bad[0].Message)
	}
	unmounted := Check(Drive{FS: "FAT32", Scheme: "MBR", Partitions: 1})
	if status(unmounted, "연결") != Fail {
		t.Errorf("%+v", unmounted)
	}
	ro := Check(Drive{FS: "FAT32", Scheme: "MBR", Partitions: 1, Mount: "/nonexistent-vn-test", Free: 1 << 30})
	if status(ro, "쓰기·읽기") != Fail {
		t.Errorf("%+v", ro)
	}
}

func TestFormatSteps(t *testing.T) {
	// diskutil eraseDisk output (macOS 26) and the Windows script's markers
	out := []string{"Started erase on disk5", "Unmounting disk", "Creating the partition map", "Waiting for partitions to activate",
		"Formatting disk5s1 as MS-DOS (FAT32) with name VNUPDATE", "512 bytes per physical sector", "Mounting disk", "Finished erase on disk5",
		"VNSTEP clear", "VNSTEP init", "VNSTEP partition", "VNSTEP format", "VNSTEP letter", "VNSTEP done"}
	var got []float64
	var steps []string
	for _, l := range out {
		formatLine(l, func(f float64, s string) { got = append(got, f); steps = append(steps, s) })
	}
	if len(got) != 13 || got[6] != 1 || got[12] != 1 || steps[4] != "FAT32로 포맷하는 중" || steps[5] != "다시 연결하는 중" {
		t.Fatal(got, steps)
	}
	for i := 1; i < 7; i++ {
		if got[i] <= got[i-1] {
			t.Fatal("macOS steps must only move forward", got)
		}
	}
	formatLine("Formatting", nil) // no callback: no panic
}
