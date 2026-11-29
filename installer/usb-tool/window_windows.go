package main

import (
	"os"
	"path/filepath"
	"syscall"
	"unsafe"

	"github.com/jchv/go-webview2"
)

const hasWindow = true

var (
	user32          = syscall.NewLazyDLL("user32.dll")
	procSetWndLong  = user32.NewProc("SetWindowLongPtrW")
	procCallWndProc = user32.NewProc("CallWindowProcW")
	procMessageBox  = user32.NewProc("MessageBoxW")
	procLoadImage   = user32.NewProc("LoadImageW")
	procSendMessage = user32.NewProc("SendMessageW")
	procGetModule   = syscall.NewLazyDLL("kernel32.dll").NewProc("GetModuleHandleW")
	oldWndProc      uintptr
	canClose        func() bool
	current         webview2.WebView
)

const (
	gwlpWndProc = ^uintptr(3) // GWLP_WNDPROC (-4)
	wmClose     = 0x0010
	wmSetIcon   = 0x0080
)

// runWindow shows url in the program's own window (WebView2, built into Windows 10/11) and returns when it closes.
// errNoWindow means the WebView2 runtime is missing; the caller then uses the browser.
func runWindow(url, title string, ok func() bool) error {
	dir, _ := os.UserCacheDir()
	w := webview2.NewWithOptions(webview2.WebViewOptions{
		AutoFocus:     true,
		DataPath:      filepath.Join(dir, "vn-usb-tool", "webview2"),
		WindowOptions: webview2.WindowOptions{Title: title, Width: 820, Height: 760, Center: true},
	})
	if w == nil {
		return errNoWindow
	}
	current = w
	defer w.Destroy()
	hwnd := uintptr(w.Window())
	setIcon(hwnd)
	canClose = ok
	oldWndProc, _, _ = procSetWndLong.Call(hwnd, gwlpWndProc, syscall.NewCallback(wndProc))
	w.Navigate(url)
	w.Run()
	return nil
}

// wndProc keeps the window open while a format or write runs.
func wndProc(h, msg, wp, lp uintptr) uintptr {
	if msg == wmClose && canClose != nil && !canClose() {
		t, _ := syscall.UTF16PtrFromString("작업 중입니다")
		m, _ := syscall.UTF16PtrFromString("포맷이나 쓰기가 끝난 뒤에 닫으세요. 도중에 끝내면 USB가 망가질 수 있습니다.")
		procMessageBox.Call(h, uintptr(unsafe.Pointer(m)), uintptr(unsafe.Pointer(t)), 0x30) // MB_ICONWARNING
		return 0
	}
	r, _, _ := procCallWndProc.Call(oldWndProc, h, msg, wp, lp)
	return r
}

// setIcon gives the window the .exe's icon (resource #1, scripts/build_usb_tool.sh embeds it).
func setIcon(hwnd uintptr) {
	inst, _, _ := procGetModule.Call(0)
	for kind, size := range []uintptr{16, 32} { // ICON_SMALL (0) at 16 px, ICON_BIG (1) at 32 px
		icon, _, _ := procLoadImage.Call(inst, 1, 1 /* IMAGE_ICON */, size, size, 0)
		if icon != 0 {
			procSendMessage.Call(hwnd, wmSetIcon, uintptr(kind), icon)
		}
	}
}

// closeWindow ends the window from another goroutine (the page's [종료]).
func closeWindow() {
	if current != nil {
		current.Dispatch(func() { current.Terminate() })
	}
}
