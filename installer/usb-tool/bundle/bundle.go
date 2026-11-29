// Package bundle reads and checks the USB update bundle: the folder vn-update/ (manifest.txt, manifest.sig and the
// APKs it names) that scripts/usb_update.py makes and My Apps installs from. The rules are the head unit's own
// (apps/hub/src/com/veloster/carplayhub/usb/UsbBundle.java), so a stick this tool accepts is one My Apps accepts.
//
// manifest.txt (ASCII, LF, this order):
//
//	VNUSB1
//	release=1.15.0
//	product=jsn_kr
//	sdk=17
//	signer=<SHA-256 of the APK signing certificate, hex>
//	app=<package>,<versionCode>,<bytes>,<sha256>,<file name>      (one or two)
//
// manifest.sig is RSA 2048 / SHA-256 over manifest.txt with the update key (public half: KeyDER, the same as
// UsbUpdateKey.java). The APK signing key is the public AOSP test key and proves nothing, so the manifest signature
// plus each APK's size and SHA-256 are what make a bundle ours.
package bundle

import (
	"archive/zip"
	"crypto"
	"crypto/rsa"
	"crypto/sha256"
	"crypto/x509"
	"encoding/hex"
	"errors"
	"fmt"
	"io"
	"os"
	"path"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
)

const (
	Folder        = "vn-update"
	ManifestTxt   = "manifest.txt"
	SignatureFile = "manifest.sig"
	Dashboard     = "com.veloster.dashboard"
	Hub           = "com.veloster.carplayhub"
	Product       = "jsn_kr"
	SDK           = 17
	MaxManifest   = 2048
	MaxAPK        = 64 << 20
)

// KeyDER is the update key's public half (X.509 SubjectPublicKeyInfo DER, SHA-256 c84deb8e…), copied from
// UsbUpdateKey.java; a test keeps the two equal.
const KeyDER = "30820122300d06092a864886f70d01010105000382010f003082010a0282010100b8a1e8fa4a2ffb2e11eceb9de27d9734cb57c6be5bb4931eef75806b4464a6e8af463d6114488bbdc6ab9732aa6827f2f188587dc381cfb4f001d6613224fd0f7834344f921d6340b0db45934bfdc85d8d542bb1734eeb3d88867edc9bb352a7919b7f40e9be53a471422ba680ebb8963f99d56a5d729998f7993b8dba6636c50e73261403bfa0725879996c4244262899aa45c1be56d84199c5ea2699a0a8a4d50bce2f46c6498e12b36140881a0fabdfeb84d1d01677200d988085e8c93a7101bcf0160d4209249efeae133ad031235b04bd24b2d5359c8cefff6ef72ed594ab979473242a8ae167a429db84445234e7a68b31112e5fa8d40307476770791f0203010001"

// App is one APK line of the manifest.
type App struct {
	Package string `json:"package"`
	Version int    `json:"versionCode"`
	Bytes   int64  `json:"bytes"`
	SHA256  string `json:"sha256"`
	File    string `json:"file"`
}

// Manifest is a signed, parsed manifest.txt.
type Manifest struct {
	Release string `json:"release"`
	Product string `json:"product"`
	SDK     int    `json:"sdk"`
	Signer  string `json:"signer"`
	Apps    []App  `json:"apps"`
}

// Error says in Korean why a bundle was refused.
type Error struct{ Reason string }

func (e *Error) Error() string { return e.Reason }

func refuse(format string, a ...any) error { return &Error{fmt.Sprintf(format, a...)} }

var (
	releaseRE = regexp.MustCompile(`^[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}$`)
	productRE = regexp.MustCompile(`^[a-z0-9_]{1,32}$`)
	hexRE     = regexp.MustCompile(`^[0-9a-f]{64}$`)
	numberRE  = regexp.MustCompile(`^[1-9][0-9]{0,8}$`)
	fileRE    = regexp.MustCompile(`^[a-z0-9][a-z0-9.-]{0,40}\.apk$`)
)

// PublicKey is the update key from KeyDER.
func PublicKey() *rsa.PublicKey {
	der, err := hex.DecodeString(KeyDER)
	if err != nil {
		panic(err)
	}
	k, err := x509.ParsePKIXPublicKey(der)
	if err != nil {
		panic(err)
	}
	return k.(*rsa.PublicKey)
}

// Parse checks the signature and the format, as UsbBundle.verify does.
func Parse(data, sig []byte, key *rsa.PublicKey) (*Manifest, error) {
	if len(data) == 0 || len(data) > MaxManifest {
		return nil, refuse("manifest.txt 크기가 맞지 않습니다")
	}
	if len(sig) != 256 {
		return nil, refuse("manifest.sig 크기가 맞지 않습니다")
	}
	digest := sha256.Sum256(data)
	if rsa.VerifyPKCS1v15(key, crypto.SHA256, digest[:], sig) != nil {
		return nil, refuse("서명이 맞지 않습니다 (우리 업데이트 키로 만든 파일이 아닙니다)")
	}
	for _, b := range data {
		if b != '\n' && (b < 32 || b > 126) {
			return nil, refuse("manifest.txt 형식 오류 (ASCII 아님)")
		}
	}
	lines := strings.Split(string(data), "\n")
	if len(lines) < 7 || len(lines) > 8 || lines[len(lines)-1] != "" || lines[0] != "VNUSB1" {
		return nil, refuse("manifest.txt 형식 오류")
	}
	var m Manifest
	var err error
	field := func(line, name string) string {
		if err != nil {
			return ""
		}
		if !strings.HasPrefix(line, name+"=") {
			err = refuse("manifest.txt 항목 %s 없음", name)
			return ""
		}
		return line[len(name)+1:]
	}
	m.Release, m.Product = field(lines[1], "release"), field(lines[2], "product")
	sdk, signer := field(lines[3], "sdk"), field(lines[4], "signer")
	if err != nil {
		return nil, err
	}
	if !releaseRE.MatchString(m.Release) || !productRE.MatchString(m.Product) || !hexRE.MatchString(signer) {
		return nil, refuse("manifest.txt 값 오류")
	}
	if m.SDK, err = number(sdk); err != nil {
		return nil, err
	}
	m.Signer = signer
	seen := map[string]bool{}
	for _, line := range lines[5 : len(lines)-1] {
		v := field(line, "app")
		if err != nil {
			return nil, err
		}
		f := strings.Split(v, ",")
		if len(f) != 5 {
			return nil, refuse("app 항목 형식 오류")
		}
		if f[0] != Dashboard && f[0] != Hub {
			return nil, refuse("모르는 앱: %s", f[0])
		}
		if seen[f[0]] {
			return nil, refuse("같은 앱이 두 번 있습니다")
		}
		seen[f[0]] = true
		code, e1 := number(f[1])
		size, e2 := number(f[2])
		if e1 != nil || e2 != nil || size > MaxAPK || !hexRE.MatchString(f[3]) || !fileRE.MatchString(f[4]) {
			return nil, refuse("app 항목 값 오류")
		}
		m.Apps = append(m.Apps, App{f[0], code, int64(size), f[3], f[4]})
	}
	if len(m.Apps) == 0 {
		return nil, refuse("앱이 없습니다")
	}
	if len(m.Apps) == 2 && m.Apps[0].Package == Hub {
		m.Apps[0], m.Apps[1] = m.Apps[1], m.Apps[0]
	}
	return &m, nil
}

func number(s string) (int, error) {
	if !numberRE.MatchString(s) {
		return 0, refuse("숫자 형식 오류")
	}
	return strconv.Atoi(s)
}

// ForThisCar refuses a bundle made for another head unit.
func (m *Manifest) ForThisCar() error {
	if m.Product != Product || m.SDK != SDK {
		return refuse("다른 기기용 번들입니다 (%s / API %d)", m.Product, m.SDK)
	}
	return nil
}

// App returns the manifest line of a package, or nil.
func (m *Manifest) App(pkg string) *App {
	for i := range m.Apps {
		if m.Apps[i].Package == pkg {
			return &m.Apps[i]
		}
	}
	return nil
}

// Opener opens one file of a bundle folder by name.
type Opener func(name string) (io.ReadCloser, error)

func readSmall(open Opener, name string, limit int64) ([]byte, error) {
	r, err := open(name)
	if err != nil {
		return nil, err
	}
	defer r.Close()
	b, err := io.ReadAll(io.LimitReader(r, limit+1))
	if err != nil {
		return nil, err
	}
	if int64(len(b)) > limit {
		return nil, refuse("%s가 너무 큽니다", name)
	}
	return b, nil
}

// Check reads a whole bundle through open: the signed manifest, then every APK's size and SHA-256.
func Check(open Opener, key *rsa.PublicKey) (*Manifest, error) {
	data, err := readSmall(open, ManifestTxt, MaxManifest)
	if err != nil {
		return nil, missing(err, ManifestTxt)
	}
	sig, err := readSmall(open, SignatureFile, 256)
	if err != nil {
		return nil, missing(err, SignatureFile)
	}
	m, err := Parse(data, sig, key)
	if err != nil {
		return nil, err
	}
	if err := m.ForThisCar(); err != nil {
		return nil, err
	}
	for _, a := range m.Apps {
		r, err := open(a.File)
		if err != nil {
			return nil, missing(err, a.File)
		}
		h := sha256.New()
		n, err := io.Copy(h, io.LimitReader(r, MaxAPK+1))
		r.Close()
		if err != nil {
			return nil, refuse("%s를 읽지 못했습니다: %v", a.File, err)
		}
		if n != a.Bytes || hex.EncodeToString(h.Sum(nil)) != a.SHA256 {
			return nil, refuse("%s가 손상됐거나 바뀌었습니다", a.File)
		}
	}
	return m, nil
}

func missing(err error, name string) error {
	if errors.Is(err, os.ErrNotExist) {
		return refuse("%s 파일이 없습니다", name)
	}
	var be *Error
	if errors.As(err, &be) {
		return err
	}
	return refuse("%s를 읽지 못했습니다: %v", name, err)
}

// DirOpener opens files in a vn-update folder on disk.
func DirOpener(dir string) Opener {
	return func(name string) (io.ReadCloser, error) { return os.Open(filepath.Join(dir, name)) }
}

// Zip is an opened vn-usb-update.zip.
type Zip struct {
	*zip.ReadCloser
}

// OpenZip opens a release bundle ZIP (vn-update/ inside).
func OpenZip(file string) (*Zip, error) {
	z, err := zip.OpenReader(file)
	if err != nil {
		return nil, refuse("ZIP을 열지 못했습니다: %v", err)
	}
	return &Zip{z}, nil
}

// Open opens vn-update/<name> in the ZIP.
func (z *Zip) Open(name string) (io.ReadCloser, error) {
	f, err := z.ReadCloser.Open(path.Join(Folder, name))
	if err != nil {
		return nil, os.ErrNotExist
	}
	return f, nil
}

// Files are the bundle's file names in write order: the APKs first, the manifest and signature last, so a stick whose
// copy stopped half way has no valid manifest.
func (m *Manifest) Files() []string {
	var out []string
	for _, a := range m.Apps {
		out = append(out, a.File)
	}
	return append(out, ManifestTxt, SignatureFile)
}

// CompareRelease compares MAJOR.MINOR.PATCH numerically (-1, 0, 1); unparsable sorts lowest.
func CompareRelease(a, b string) int {
	pa, pb := parts(a), parts(b)
	for i := 0; i < 3; i++ {
		if pa[i] != pb[i] {
			if pa[i] < pb[i] {
				return -1
			}
			return 1
		}
	}
	return 0
}

func parts(v string) [3]int {
	v = strings.TrimPrefix(strings.TrimSpace(v), "v")
	var out [3]int
	f := strings.Split(v, ".")
	if len(f) != 3 {
		return [3]int{-1, -1, -1}
	}
	for i, s := range f {
		n, err := strconv.Atoi(s)
		if err != nil || n < 0 {
			return [3]int{-1, -1, -1}
		}
		out[i] = n
	}
	return out
}
