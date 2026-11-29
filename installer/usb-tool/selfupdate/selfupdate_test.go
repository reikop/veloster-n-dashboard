package selfupdate

import (
	"archive/zip"
	"bytes"
	"context"
	"io"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"testing"

	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/release"
)

func TestReplaceKeepsOldOnFailureAndCleansUp(t *testing.T) {
	dir := t.TempDir()
	exe := filepath.Join(dir, "tool")
	os.WriteFile(exe, []byte("old"), 0o755)
	if err := Replace(exe, func() (io.ReadCloser, error) { return io.NopCloser(strings.NewReader("new")), nil }); err != nil {
		t.Fatal(err)
	}
	if b, _ := os.ReadFile(exe); string(b) != "new" {
		t.Fatal("not replaced")
	}
	Cleanup(exe)
	if _, err := os.Stat(exe + ".old"); err == nil {
		t.Fatal("old left")
	}
	if err := Replace(exe, func() (io.ReadCloser, error) { return nil, os.ErrNotExist }); err == nil {
		t.Fatal("error lost")
	}
	if b, _ := os.ReadFile(exe); string(b) != "new" {
		t.Fatal("exe damaged by a failed update")
	}
}

func TestNewerAndApply(t *testing.T) {
	var zbuf bytes.Buffer
	z := zip.NewWriter(&zbuf)
	w, _ := z.Create(Entry())
	w.Write([]byte("new build"))
	z.Close()
	files := map[string][]byte{Asset(): zbuf.Bytes()}
	var srv *httptest.Server
	srv = httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		switch r.URL.Path {
		case "/repos/" + release.Repo + "/releases/latest":
			w.Write([]byte(`{"tag_name":"v1.16.0","assets":[{"name":"` + Asset() + `","browser_download_url":"` + srv.URL + `/a"},{"name":"SHA256SUMS.txt","browser_download_url":"` + srv.URL + `/s"}]}`))
		case "/a":
			w.Write(files[Asset()])
		case "/s":
			w.Write([]byte(sum(files[Asset()]) + "  " + Asset() + "\n"))
		}
	}))
	defer srv.Close()
	release.API = srv.URL
	ctx := context.Background()
	for _, cur := range []string{"1.16.0", "1.17.0", "dev"} {
		if r, err := Newer(ctx, cur); err != nil || r != nil {
			t.Fatalf("%s: %v %v", cur, r, err)
		}
	}
	r, err := Newer(ctx, "1.15.0")
	if err != nil || r == nil {
		t.Fatal(r, err)
	}
	exe := filepath.Join(t.TempDir(), "tool")
	os.WriteFile(exe, []byte("old"), 0o755)
	if _, err := Apply(ctx, r, exe); err != nil {
		t.Fatal(err)
	}
	if b, _ := os.ReadFile(exe); string(b) != "new build" {
		t.Fatal("not applied")
	}
}
