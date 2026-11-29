package bundle

import (
	"crypto/sha256"
	"encoding/hex"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"testing"

	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/internal/testbundle"
)

func TestKeyMatchesMyApps(t *testing.T) {
	src, err := os.ReadFile("../../../apps/hub/src/com/veloster/carplayhub/usb/UsbUpdateKey.java")
	if err != nil {
		t.Fatal(err)
	}
	m := regexp.MustCompile(`DER = "([0-9a-f]+)"`).FindSubmatch(src)
	if m == nil || string(m[1]) != KeyDER {
		t.Fatal("KeyDER differs from UsbUpdateKey.java")
	}
	der, _ := hex.DecodeString(KeyDER)
	if d := sha256.Sum256(der); hex.EncodeToString(d[:]) != "c84deb8eac276793293c5d897beb6b333ade6c8f7a7c6a0a269270466da95b39" {
		t.Fatal("KeyDER hash")
	}
	if PublicKey().N.BitLen() != 2048 {
		t.Fatal("not RSA 2048")
	}
}

func TestCheckAcceptsAndOrders(t *testing.T) {
	dir := t.TempDir()
	files := testbundle.Files("1.16.0", 36, 22)
	testbundle.WriteDir(dir, files)
	m, err := Check(DirOpener(filepath.Join(dir, Folder)), &testbundle.Key().PublicKey)
	if err != nil {
		t.Fatal(err)
	}
	if m.Release != "1.16.0" || m.Apps[0].Package != Dashboard || m.App(Hub).Version != 22 {
		t.Fatalf("%+v", m)
	}
	z, err := OpenZip(testbundle.WriteZip(t.TempDir(), files))
	if err != nil {
		t.Fatal(err)
	}
	defer z.Close()
	if _, err := Check(z.Open, &testbundle.Key().PublicKey); err != nil {
		t.Fatal(err)
	}
}

func TestCheckRefuses(t *testing.T) {
	key := &testbundle.Key().PublicKey
	cases := map[string]func(f map[string][]byte){
		"서명":   func(f map[string][]byte) { f["manifest.sig"][0] ^= 1 },
		"손상":   func(f map[string][]byte) { f["hub.apk"] = append(f["hub.apk"], 'x') },
		"없습니다": func(f map[string][]byte) { delete(f, "dashboard.apk") },
		"다른 기기": func(f map[string][]byte) {
			m := strings.Replace(string(f["manifest.txt"]), "jsn_kr", "other", 1)
			f["manifest.txt"], f["manifest.sig"] = []byte(m), testbundle.Sign([]byte(m))
		},
		"형식": func(f map[string][]byte) {
			m := strings.Replace(string(f["manifest.txt"]), "VNUSB1", "VNUSB2", 1)
			f["manifest.txt"], f["manifest.sig"] = []byte(m), testbundle.Sign([]byte(m))
		},
		"모르는 앱": func(f map[string][]byte) {
			m := strings.Replace(string(f["manifest.txt"]), "com.veloster.carplayhub", "com.evil.app", 1)
			f["manifest.txt"], f["manifest.sig"] = []byte(m), testbundle.Sign([]byte(m))
		},
		"app 항목 값": func(f map[string][]byte) {
			m := strings.Replace(string(f["manifest.txt"]), "hub.apk", "../hub.apk", 1)
			f["manifest.txt"], f["manifest.sig"] = []byte(m), testbundle.Sign([]byte(m))
		},
	}
	for want, change := range cases {
		files := testbundle.Files("1.16.0", 36, 22)
		change(files)
		dir := t.TempDir()
		testbundle.WriteDir(dir, files)
		_, err := Check(DirOpener(filepath.Join(dir, Folder)), key)
		if err == nil || !strings.Contains(err.Error(), want) {
			t.Errorf("%s: got %v", want, err)
		}
	}
	// The real update key refuses a bundle signed with another key.
	dir := t.TempDir()
	testbundle.WriteDir(dir, testbundle.Files("1.16.0", 36, 22))
	if _, err := Check(DirOpener(filepath.Join(dir, Folder)), PublicKey()); err == nil {
		t.Fatal("foreign key accepted")
	}
}

func TestCompareRelease(t *testing.T) {
	for _, c := range []struct {
		a, b string
		want int
	}{{"1.16.0", "1.15.9", 1}, {"1.9.0", "1.11.0", -1}, {"v1.2.3", "1.2.3", 0}, {"dev", "0.0.1", -1}} {
		if got := CompareRelease(c.a, c.b); got != c.want {
			t.Errorf("%s vs %s = %d", c.a, c.b, got)
		}
	}
}
