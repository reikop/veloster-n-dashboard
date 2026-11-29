// Command vn-usb-tool prepares a USB stick for the N Dashboard's USB update (My Apps → USB 업데이트).
//
// Run without arguments it opens its own window (macOS WKWebView, Windows WebView2): it lists USB sticks, reads the update files on them and
// compares their version with the latest GitHub release, checks the stick for the head unit (FAT32, MBR, room,
// write/read), formats it FAT32 and writes the latest bundle after checking its signature and hashes. At start it
// updates itself from the latest release (--no-update skips that).
//
//	vn-usb-tool [--no-update] [--browser | --no-browser]
//	vn-usb-tool list | check ID | write ID [--zip FILE] | format ID --size BYTES --yes | eject ID | version
package main

import (
	"context"
	"errors"
	"flag"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"time"

	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/drives"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/job"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/release"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/selfupdate"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/ui"
)

// version is set at release build time (-ldflags "-X main.version=1.16.0"); "dev" never self-updates.
var version = "dev"

func main() {
	attachConsole()
	if err := run(os.Args[1:]); err != nil {
		fmt.Fprintln(os.Stderr, "오류:", err)
		os.Exit(1)
	}
}

func run(args []string) error {
	fs := flag.NewFlagSet("vn-usb-tool", flag.ContinueOnError)
	noUpdate := fs.Bool("no-update", false, "시작할 때 자기 업데이트를 하지 않음")
	browser := fs.Bool("browser", false, "자체 창 대신 기본 브라우저에서 열기")
	noBrowser := fs.Bool("no-browser", false, "창도 브라우저도 열지 않고 주소만 출력")
	zipFile := fs.String("zip", "", "write: 받아 둔 vn-usb-update.zip을 사용")
	yes := fs.Bool("yes", false, "format: 확인 없이 포맷")
	size := fs.Int64("size", 0, "format: list가 보여 준 그 디스크의 바이트 크기 (디스크 번호는 다시 꽂으면 다른 USB에 붙을 수 있음)")
	cmd := ""
	if len(args) > 0 && args[0] != "" && args[0][0] != '-' {
		cmd, args = args[0], args[1:]
	}
	var id string
	if len(args) > 0 && args[0] != "" && args[0][0] != '-' {
		id, args = args[0], args[1:]
	}
	if err := fs.Parse(args); err != nil {
		return err
	}
	switch cmd {
	case "version":
		fmt.Println(version)
		return nil
	case "list":
		list, err := drives.List()
		if err != nil {
			return err
		}
		for _, d := range list {
			st := job.ReadStick(d.Mount)
			fmt.Printf("%s\t%s\t%s\t%s\t%s\tUSB의 업데이트: %s %s\tsize=%d\n", d.ID, d.Mount, d.FS, drives.Bytes(d.Size), d.Model, st.State, st.Release+st.Problem, d.Size)
		}
		return nil
	case "check":
		d, err := drives.Find(id)
		if err != nil {
			return err
		}
		fail := false
		for _, f := range drives.Check(d) {
			fmt.Printf("[%s] %s: %s\n", f.Status, f.Item, f.Message)
			fail = fail || f.Status == drives.Fail
		}
		st := job.ReadStick(d.Mount)
		fmt.Printf("업데이트 파일: %s %s%s\n", st.State, st.Release, st.Problem)
		if fail {
			return fmt.Errorf("문제가 있습니다")
		}
		return nil
	case "write":
		d, err := drives.Find(id)
		if err != nil {
			return err
		}
		if d.Mount == "" || d.FS != "FAT32" {
			return fmt.Errorf("FAT32로 마운트된 USB가 아닙니다 (%s)", d.FS)
		}
		z := *zipFile
		if z == "" {
			ctx, cancel := context.WithTimeout(context.Background(), 30*time.Minute)
			defer cancel()
			rel, err := release.Latest(ctx)
			if err != nil {
				return err
			}
			if z, err = rel.Fetch(ctx, "vn-usb-update.zip", filepath.Join(os.TempDir(), "vn-usb-tool", rel.Version), nil); err != nil {
				return err
			}
		}
		_, err = job.Write(z, d.Mount, func(s string) { fmt.Println(s) }, nil)
		return err
	case "format":
		if !*yes || *size <= 0 {
			return fmt.Errorf("포맷은 USB의 모든 파일을 지웁니다. list로 디스크를 확인하고 그 크기를 --size로, 그리고 --yes를 붙이세요")
		}
		d, err := drives.Find(id)
		if err != nil {
			return err
		}
		fmt.Printf("포맷: %s %s %s (%s)\n", d.ID, d.Model, d.Name, drives.Bytes(d.Size))
		// FormatWithProgress refuses unless the disk still has the size the caller saw (a re-plugged stick can take the id)
		if err := drives.FormatWithProgress(d.ID, *size, func(_ float64, step string) { fmt.Println(step) }); err != nil {
			return err
		}
		fmt.Println("FAT32 포맷 완료:", d.ID)
		return nil
	case "eject":
		d, err := drives.Find(id)
		if err != nil {
			return err
		}
		return drives.Eject(d)
	case "":
	default:
		return fmt.Errorf("모르는 명령: %s", cmd)
	}

	if !elevated() {
		return relaunchElevated(os.Args[1:])
	}
	note := ""
	if exe, err := selfupdate.Executable(); err == nil {
		selfupdate.Cleanup(exe)
		if !*noUpdate {
			if n, restart := selfUpdate(exe); restart {
				return start(exe, os.Args[1:])
			} else {
				note = n
			}
		}
	}
	open := openBrowser
	if *noBrowser {
		open = nil
	}
	srv := ui.New(ui.Options{Version: version, Update: note, Open: open})
	if *browser || *noBrowser || !hasWindow {
		return srv.Serve()
	}
	url, err := srv.Start()
	if err != nil {
		return err
	}
	go func() { <-srv.Quit(); closeWindow() }()
	if err := runWindow(url, "N 계기판 USB 업데이트", func() bool { return !srv.Busy() }); err == errNoWindow {
		return srv.Browse(url) // Windows without the WebView2 runtime
	} else if err != nil {
		return err
	}
	srv.Close()
	return nil
}

var errNoWindow = errors.New("이 컴퓨터에서는 자체 창을 열 수 없습니다 (WebView2 런타임 없음)")

// selfUpdate replaces the program with a newer release build; restart says to start the new one.
func selfUpdate(exe string) (string, bool) {
	ctx, cancel := context.WithTimeout(context.Background(), 2*time.Minute)
	defer cancel()
	rel, err := selfupdate.Newer(ctx, version)
	if err != nil {
		return "자기 업데이트 확인 실패: " + err.Error(), false
	}
	if rel == nil {
		return "", false
	}
	fmt.Println("새 버전", rel.Version, "으로 업데이트합니다…")
	if _, err := selfupdate.Apply(ctx, rel, exe); err != nil {
		return "새 버전 " + rel.Version + " 업데이트 실패: " + err.Error(), false
	}
	return "", true
}

func start(exe string, args []string) error {
	c := exec.Command(exe, append(args, "--no-update")...)
	c.Stdout, c.Stderr = os.Stdout, os.Stderr
	return c.Start()
}

func openBrowser(url string) error {
	switch runtime.GOOS {
	case "darwin":
		return exec.Command("open", url).Start()
	case "windows":
		return exec.Command("rundll32", "url.dll,FileProtocolHandler", url).Start()
	}
	return exec.Command("xdg-open", url).Start()
}
