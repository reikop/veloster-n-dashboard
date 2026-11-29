package selfupdate

import (
	"crypto/sha256"
	"encoding/hex"
)

func sum(b []byte) string { d := sha256.Sum256(b); return hex.EncodeToString(d[:]) }
