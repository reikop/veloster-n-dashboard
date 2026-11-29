// Package job holds what the tool does to a stick: read the bundle on it, write a verified bundle onto it.
package job

import (
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"strings"

	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/bundle"
)

// Key is the update key bundles must be signed with (tests swap it).
var Key = bundle.PublicKey()

// OnStick describes the vn-update folder on a mounted stick.
type OnStick struct {
	State    string           `json:"state"` // none, ok, bad
	Release  string           `json:"release,omitempty"`
	Manifest *bundle.Manifest `json:"manifest,omitempty"`
	Problem  string           `json:"problem,omitempty"`
}

// ReadStick checks the bundle on the stick mounted at mount, every APK hash included.
func ReadStick(mount string) OnStick {
	if mount == "" {
		return OnStick{State: "none"}
	}
	dir := filepath.Join(mount, bundle.Folder)
	if st, err := os.Stat(dir); err != nil || !st.IsDir() {
		return OnStick{State: "none"}
	}
	m, err := bundle.Check(bundle.DirOpener(dir), Key)
	if err != nil {
		return OnStick{State: "bad", Problem: err.Error()}
	}
	return OnStick{State: "ok", Release: m.Release, Manifest: m}
}

// Write puts the bundle from the release ZIP zipPath onto the stick at mount and reads it back.
//
// The ZIP is checked first (signature, APK hashes) so a bad download never touches the stick. The files go into
// vn-update.part/ (APKs first, manifest last), the old vn-update/ is removed, the new folder renamed in, and the
// result checked again from the stick itself. log gets one Korean line per step, progress (may be nil) the fraction of
// bytes copied.
func Write(zipPath, mount string, log func(string), progress func(float64)) (*bundle.Manifest, error) {
	z, err := bundle.OpenZip(zipPath)
	if err != nil {
		return nil, err
	}
	defer z.Close()
	m, err := bundle.Check(z.Open, Key)
	if err != nil {
		return nil, fmt.Errorf("받은 번들이 올바르지 않아 USB에 쓰지 않았습니다: %w", err)
	}
	log(fmt.Sprintf("번들 %s 서명·해시 확인", m.Release))
	part := filepath.Join(mount, bundle.Folder+".part")
	final := filepath.Join(mount, bundle.Folder)
	if err := os.RemoveAll(part); err != nil {
		return nil, err
	}
	if err := os.Mkdir(part, 0o755); err != nil {
		return nil, fmt.Errorf("USB에 폴더를 만들 수 없습니다: %w", err)
	}
	var total, done int64
	for _, a := range m.Apps {
		total += a.Bytes
	}
	report := func(n int64) {
		done += n
		if progress != nil && total > 0 {
			progress(float64(done) / float64(total))
		}
	}
	for _, name := range m.Files() {
		if err := copyOut(z, name, filepath.Join(part, name), report); err != nil {
			os.RemoveAll(part)
			return nil, fmt.Errorf("USB에 %s를 쓰지 못했습니다: %w", name, err)
		}
		log(name + " 씀")
	}
	if err := os.RemoveAll(final); err != nil {
		return nil, fmt.Errorf("USB의 이전 vn-update를 지우지 못했습니다: %w", err)
	}
	if err := os.Rename(part, final); err != nil {
		return nil, fmt.Errorf("USB 폴더 이름을 바꾸지 못했습니다: %w", err)
	}
	removeAppleDouble(mount, final)
	got := ReadStick(mount)
	if got.State != "ok" || got.Release != m.Release {
		return nil, errors.New("USB에서 다시 읽은 번들이 맞지 않습니다: " + got.Problem)
	}
	log("USB에서 다시 읽어 확인")
	return m, nil
}

func copyOut(z *bundle.Zip, name, dst string, report func(int64)) error {
	src, err := z.Open(name)
	if err != nil {
		return err
	}
	defer src.Close()
	f, err := os.Create(dst)
	if err != nil {
		return err
	}
	buf := make([]byte, 1<<20)
	for {
		n, rerr := src.Read(buf)
		if n > 0 {
			if _, err := f.Write(buf[:n]); err != nil {
				f.Close()
				return err
			}
			if strings.HasSuffix(name, ".apk") {
				report(int64(n))
			}
		}
		if rerr == io.EOF {
			break
		}
		if rerr != nil {
			f.Close()
			return rerr
		}
	}
	if err := f.Sync(); err != nil {
		f.Close()
		return err
	}
	return f.Close()
}

// removeAppleDouble deletes the "._name" files macOS writes beside files on FAT to hold extended attributes (it tags
// files a program writes); the head unit does not need them and people wonder what they are.
func removeAppleDouble(mount, dir string) {
	os.Remove(filepath.Join(mount, "._"+bundle.Folder))
	entries, _ := os.ReadDir(dir)
	for _, e := range entries {
		if strings.HasPrefix(e.Name(), "._") {
			os.Remove(filepath.Join(dir, e.Name()))
		}
	}
}
