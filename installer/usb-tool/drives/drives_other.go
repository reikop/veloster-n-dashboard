//go:build !darwin && !windows

package drives

import "errors"

var errUnsupported = errors.New("이 운영체제는 지원하지 않습니다 (macOS·Windows)")

func List() ([]Drive, error)       { return nil, errUnsupported }
func format(Drive, Progress) error { return errUnsupported }
func Eject(Drive) error            { return errUnsupported }
func Verify(Drive) (string, error) { return "", errUnsupported }
