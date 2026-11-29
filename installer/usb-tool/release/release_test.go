package release

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
)

// Server is a fake GitHub with one release (tag v<version>) carrying files and their SHA256SUMS.txt.
func Server(t *testing.T, version string, files map[string][]byte, badSum string) *httptest.Server {
	var srv *httptest.Server
	srv = httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path == "/repos/"+Repo+"/releases/latest" {
			var assets []string
			for n := range files {
				assets = append(assets, fmt.Sprintf(`{"name":%q,"browser_download_url":%q}`, n, srv.URL+"/dl/"+n))
			}
			assets = append(assets, fmt.Sprintf(`{"name":"SHA256SUMS.txt","browser_download_url":%q}`, srv.URL+"/dl/SHA256SUMS.txt"))
			fmt.Fprintf(w, `{"tag_name":"v%s","assets":[%s]}`, version, strings.Join(assets, ","))
			return
		}
		name := strings.TrimPrefix(r.URL.Path, "/dl/")
		if name == "SHA256SUMS.txt" {
			for n, b := range files {
				d := sha256.Sum256(b)
				h := hex.EncodeToString(d[:])
				if n == badSum {
					h = strings.Repeat("0", 64)
				}
				fmt.Fprintf(w, "%s  %s\n", h, n)
			}
			return
		}
		if b, ok := files[name]; ok {
			w.Write(b)
			return
		}
		http.NotFound(w, r)
	}))
	API = srv.URL
	t.Cleanup(srv.Close)
	return srv
}

func TestLatestAndFetch(t *testing.T) {
	Server(t, "1.16.0", map[string][]byte{"vn-usb-update.zip": []byte("zipdata")}, "")
	r, err := Latest(context.Background())
	if err != nil {
		t.Fatal(err)
	}
	if r.Version != "1.16.0" || !r.Has("vn-usb-update.zip") {
		t.Fatalf("%+v", r)
	}
	var last int64
	p, err := r.Fetch(context.Background(), "vn-usb-update.zip", t.TempDir(), func(d, _ int64) { last = d })
	if err != nil {
		t.Fatal(err)
	}
	if b, _ := os.ReadFile(p); string(b) != "zipdata" || last != 7 {
		t.Fatal("content/progress")
	}
	if _, err := r.Fetch(context.Background(), "missing.zip", t.TempDir(), nil); err == nil {
		t.Fatal("missing accepted")
	}
}

func TestFetchRefusesWrongHash(t *testing.T) {
	Server(t, "1.16.0", map[string][]byte{"vn-usb-update.zip": []byte("zipdata")}, "vn-usb-update.zip")
	r, _ := Latest(context.Background())
	dir := t.TempDir()
	if _, err := r.Fetch(context.Background(), "vn-usb-update.zip", dir, nil); err == nil || !strings.Contains(err.Error(), "SHA-256") {
		t.Fatal(err)
	}
	if entries, _ := os.ReadDir(dir); len(entries) != 0 {
		t.Fatal("bad download left behind")
	}
}
