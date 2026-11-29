//go:build !windows

package main

func attachConsole()                       {}
func elevated() bool                       { return true }
func relaunchElevated(args []string) error { return nil }
