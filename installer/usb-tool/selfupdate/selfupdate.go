// Package selfupdate replaces the running tool with the latest release's build.
//
// At start the tool asks GitHub for the latest release. When it is newer than this build and carries this OS's tool
// ZIP, the ZIP is downloaded, checked against the release's SHA256SUMS.txt, the executable inside replaces the running
// one (the old file is renamed aside first, which Windows allows for a running .exe) and the new one is started.
package selfupdate

import (
	"archive/zip"
	"context"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"runtime"
	"strings"

	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/bundle"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/release"
)

// Asset and Entry name this OS's release ZIP and the executable inside it.
func Asset() string {
	if runtime.GOOS == "windows" {
		return "vn-usb-tool-windows.zip"
	}
	return "vn-usb-tool-mac.zip"
}

// Entry is the executable's path inside Asset.
func Entry() string {
	if runtime.GOOS == "windows" {
		return WindowsExe
	}
	return MacApp + "/Contents/MacOS/" + MacExe
}

// Release file names (scripts/build_usb_tool.sh makes them).
const (
	WindowsExe = "N계기판USB.exe"
	MacApp     = "N 계기판 USB.app"
	MacExe     = "vn-usb-tool"
)

// Newer is the latest release when it is newer than current and has a build for this OS, else nil.
func Newer(ctx context.Context, current string) (*release.Release, error) {
	if current == "" || current == "dev" {
		return nil, nil
	}
	r, err := release.Latest(ctx)
	if err != nil {
		return nil, err
	}
	if bundle.CompareRelease(r.Version, current) <= 0 || !r.Has(Asset()) {
		return nil, nil
	}
	return r, nil
}

// Apply downloads r's build for this OS and puts it in place of exe. It returns the path to start.
func Apply(ctx context.Context, r *release.Release, exe string) (string, error) {
	dir, err := os.MkdirTemp("", "vn-usb-tool-update-")
	if err != nil {
		return "", err
	}
	defer os.RemoveAll(dir)
	zipPath, err := r.Fetch(ctx, Asset(), dir, nil)
	if err != nil {
		return "", err
	}
	z, err := zip.OpenReader(zipPath)
	if err != nil {
		return "", err
	}
	defer z.Close()
	var entry *zip.File
	for _, f := range z.File {
		if f.Name == Entry() {
			entry = f
		}
	}
	if entry == nil {
		return "", fmt.Errorf("%s 안에 %s가 없습니다", Asset(), Entry())
	}
	return exe, Replace(exe, entry.Open)
}

// Replace writes the new executable over exe: write exe.new, move exe aside to exe.old, move exe.new in, remove
// exe.old where the OS allows. On failure the old one is put back.
func Replace(exe string, open func() (io.ReadCloser, error)) error {
	src, err := open()
	if err != nil {
		return err
	}
	defer src.Close()
	tmp := exe + ".new"
	f, err := os.OpenFile(tmp, os.O_CREATE|os.O_TRUNC|os.O_WRONLY, 0o755)
	if err != nil {
		return fmt.Errorf("새 실행 파일을 쓸 수 없습니다: %w", err)
	}
	_, err = io.Copy(f, io.LimitReader(src, 256<<20))
	if cerr := f.Close(); err == nil {
		err = cerr
	}
	if err != nil {
		os.Remove(tmp)
		return err
	}
	old := exe + ".old"
	os.Remove(old)
	if err := os.Rename(exe, old); err != nil {
		os.Remove(tmp)
		return fmt.Errorf("실행 파일을 바꿀 수 없습니다: %w", err)
	}
	if err := os.Rename(tmp, exe); err != nil {
		os.Rename(old, exe)
		return fmt.Errorf("실행 파일을 바꿀 수 없습니다: %w", err)
	}
	// macOS can delete the running file at once (an extra file inside the .app breaks its seal); Windows cannot, so
	// Cleanup removes it on the next start.
	os.Remove(old)
	return nil
}

// Cleanup removes what a previous update left (exe.old; on Windows it could not be removed while running).
func Cleanup(exe string) {
	os.Remove(exe + ".old")
	os.Remove(exe + ".new")
}

// Executable is the running program's real path (symlinks resolved).
func Executable() (string, error) {
	exe, err := os.Executable()
	if err != nil {
		return "", err
	}
	if r, err := filepath.EvalSymlinks(exe); err == nil {
		exe = r
	}
	if strings.HasSuffix(exe, ".old") {
		return "", fmt.Errorf("이전 실행 파일에서 시작했습니다: %s", exe)
	}
	return exe, nil
}
