// Package testbundle makes signed USB update bundles with a throwaway key, for tests only.
package testbundle

import (
	"archive/zip"
	"crypto"
	"crypto/rand"
	"crypto/rsa"
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"os"
	"path/filepath"
	"sync"
)

var (
	once sync.Once
	key  *rsa.PrivateKey
)

// Key is one throwaway RSA 2048 key per test binary.
func Key() *rsa.PrivateKey {
	once.Do(func() {
		var err error
		if key, err = rsa.GenerateKey(rand.Reader, 2048); err != nil {
			panic(err)
		}
	})
	return key
}

// Files returns a bundle's files: manifest.txt, manifest.sig, dashboard.apk, hub.apk.
func Files(release string, dashCode, hubCode int) map[string][]byte {
	dash := []byte("PK dashboard " + release)
	hub := []byte("PK hub " + release)
	line := func(pkg string, code int, data []byte, name string) string {
		d := sha256.Sum256(data)
		return fmt.Sprintf("app=%s,%d,%d,%s,%s\n", pkg, code, len(data), hex.EncodeToString(d[:]), name)
	}
	m := "VNUSB1\nrelease=" + release + "\nproduct=jsn_kr\nsdk=17\nsigner=" + fmt.Sprintf("%064x", 7) + "\n" +
		line("com.veloster.dashboard", dashCode, dash, "dashboard.apk") + line("com.veloster.carplayhub", hubCode, hub, "hub.apk")
	return map[string][]byte{"manifest.txt": []byte(m), "manifest.sig": Sign([]byte(m)), "dashboard.apk": dash, "hub.apk": hub}
}

// Sign signs data with Key.
func Sign(data []byte) []byte {
	d := sha256.Sum256(data)
	s, err := rsa.SignPKCS1v15(rand.Reader, Key(), crypto.SHA256, d[:])
	if err != nil {
		panic(err)
	}
	return s
}

// WriteDir writes files into dir/vn-update.
func WriteDir(dir string, files map[string][]byte) {
	d := filepath.Join(dir, "vn-update")
	if err := os.MkdirAll(d, 0o755); err != nil {
		panic(err)
	}
	for n, b := range files {
		if err := os.WriteFile(filepath.Join(d, n), b, 0o644); err != nil {
			panic(err)
		}
	}
}

// WriteZip writes files as vn-usb-update.zip (vn-update/ inside) and returns its path.
func WriteZip(dir string, files map[string][]byte) string {
	p := filepath.Join(dir, "vn-usb-update.zip")
	f, err := os.Create(p)
	if err != nil {
		panic(err)
	}
	z := zip.NewWriter(f)
	for _, n := range []string{"manifest.txt", "manifest.sig", "dashboard.apk", "hub.apk"} {
		w, _ := z.Create("vn-update/" + n)
		w.Write(files[n])
	}
	z.Close()
	f.Close()
	return p
}
