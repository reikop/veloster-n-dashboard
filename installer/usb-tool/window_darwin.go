//go:build darwin && cgo

package main

/*
#cgo CFLAGS: -x objective-c -fobjc-arc
#cgo LDFLAGS: -framework Cocoa -framework WebKit
#include <stdlib.h>
void vnRunWindow(const char *url, const char *title);
void vnQuit(void);
*/
import "C"

import (
	"runtime"
	"unsafe"
)

// Cocoa runs on the main thread: keep main on it.
func init() { runtime.LockOSThread() }

var canQuit = func() bool { return true }

//export goCanQuit
func goCanQuit() C.int {
	if canQuit() {
		return 1
	}
	return 0
}

// hasWindow: this build shows its own window.
const hasWindow = true

// runWindow shows url in the program's own window (WKWebView) and returns when the window closes. ok reports whether
// closing is allowed now (no format or write running).
func runWindow(url, title string, ok func() bool) error {
	canQuit = ok
	u, t := C.CString(url), C.CString(title)
	defer C.free(unsafe.Pointer(u))
	defer C.free(unsafe.Pointer(t))
	C.vnRunWindow(u, t)
	return nil
}

// closeWindow ends the window from another goroutine (the page's [종료]).
func closeWindow() { C.vnQuit() }
