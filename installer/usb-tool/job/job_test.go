package job

import (
	"os"
	"path/filepath"
	"strings"
	"testing"

	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/internal/testbundle"
)

func init() { Key = &testbundle.Key().PublicKey }

func TestWriteReplacesOldBundle(t *testing.T) {
	mount := t.TempDir()
	testbundle.WriteDir(mount, testbundle.Files("1.15.0", 35, 21))
	os.WriteFile(filepath.Join(mount, "vn-update", "stale.txt"), []byte("x"), 0o644)
	os.WriteFile(filepath.Join(mount, "keep.mp3"), []byte("music"), 0o644)
	os.WriteFile(filepath.Join(mount, "._vn-update"), []byte("appledouble"), 0o644)
	if st := ReadStick(mount); st.State != "ok" || st.Release != "1.15.0" {
		t.Fatalf("%+v", st)
	}
	zip := testbundle.WriteZip(t.TempDir(), testbundle.Files("1.16.0", 36, 22))
	var log []string
	var last float64
	m, err := Write(zip, mount, func(s string) { log = append(log, s) }, func(f float64) { last = f })
	if err != nil {
		t.Fatal(err)
	}
	if m.Release != "1.16.0" || ReadStick(mount).Release != "1.16.0" {
		t.Fatal("not replaced")
	}
	if _, err := os.Stat(filepath.Join(mount, "vn-update", "stale.txt")); err == nil {
		t.Fatal("old folder content kept")
	}
	if _, err := os.Stat(filepath.Join(mount, "._vn-update")); err == nil {
		t.Fatal("AppleDouble file left")
	}
	if _, err := os.Stat(filepath.Join(mount, "vn-update.part")); err == nil {
		t.Fatal("part folder left")
	}
	if b, _ := os.ReadFile(filepath.Join(mount, "keep.mp3")); string(b) != "music" {
		t.Fatal("other files touched")
	}
	if last != 1 {
		t.Fatalf("copy progress ended at %v", last)
	}
	if !strings.Contains(strings.Join(log, "\n"), "다시 읽어 확인") {
		t.Fatal(log)
	}
}

func TestWriteRefusesBadZipWithoutTouchingStick(t *testing.T) {
	mount := t.TempDir()
	testbundle.WriteDir(mount, testbundle.Files("1.15.0", 35, 21))
	files := testbundle.Files("1.16.0", 36, 22)
	files["dashboard.apk"] = append(files["dashboard.apk"], 'x')
	zip := testbundle.WriteZip(t.TempDir(), files)
	if _, err := Write(zip, mount, func(string) {}, nil); err == nil || !strings.Contains(err.Error(), "쓰지 않았습니다") {
		t.Fatal(err)
	}
	if st := ReadStick(mount); st.Release != "1.15.0" {
		t.Fatalf("stick changed: %+v", st)
	}
}

func TestReadStickStates(t *testing.T) {
	if ReadStick(t.TempDir()).State != "none" || ReadStick("").State != "none" {
		t.Fatal("none")
	}
	mount := t.TempDir()
	files := testbundle.Files("1.16.0", 36, 22)
	delete(files, "hub.apk")
	testbundle.WriteDir(mount, files)
	if st := ReadStick(mount); st.State != "bad" || !strings.Contains(st.Problem, "hub.apk") {
		t.Fatalf("%+v", st)
	}
}
