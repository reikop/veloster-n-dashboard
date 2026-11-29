//go:build !windows && !(darwin && cgo)

package main

// No window of its own in this build (Linux, or macOS built without cgo): the page opens in the browser.
const hasWindow = false

func runWindow(url, title string, ok func() bool) error { return errNoWindow }
func closeWindow()                                      {}
