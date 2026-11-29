// Package release finds the latest GitHub release and downloads its files, each checked against the release's
// SHA256SUMS.txt.
package release

import (
	"bufio"
	"context"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"time"
)

// Repo is where releases come from; API is GitHub's REST API (tests point it at a local server).
var (
	Repo = "reikop/veloster-n-dashboard"
	API  = "https://api.github.com"
)

// Sums is the checksum list every release carries.
const Sums = "SHA256SUMS.txt"

// Release is one published release.
type Release struct {
	Tag     string            `json:"tag"`
	Version string            `json:"version"` // the tag without its v
	Assets  map[string]string `json:"-"`       // file name -> download URL
}

var client = &http.Client{Timeout: 10 * time.Minute}

func get(ctx context.Context, url string) (*http.Response, error) {
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("User-Agent", "vn-usb-tool")
	resp, err := client.Do(req)
	if err != nil {
		return nil, err
	}
	if resp.StatusCode != http.StatusOK {
		resp.Body.Close()
		return nil, fmt.Errorf("%s: HTTP %d", url, resp.StatusCode)
	}
	return resp, nil
}

// Latest is the newest non-pre-release release.
func Latest(ctx context.Context) (*Release, error) {
	resp, err := get(ctx, API+"/repos/"+Repo+"/releases/latest")
	if err != nil {
		return nil, fmt.Errorf("최신 릴리스 확인 실패 (인터넷 연결을 확인하세요): %w", err)
	}
	defer resp.Body.Close()
	var body struct {
		Tag    string `json:"tag_name"`
		Assets []struct {
			Name string `json:"name"`
			URL  string `json:"browser_download_url"`
		} `json:"assets"`
	}
	if err := json.NewDecoder(io.LimitReader(resp.Body, 4<<20)).Decode(&body); err != nil {
		return nil, fmt.Errorf("릴리스 정보 해석: %w", err)
	}
	r := &Release{Tag: body.Tag, Version: strings.TrimPrefix(body.Tag, "v"), Assets: map[string]string{}}
	for _, a := range body.Assets {
		r.Assets[a.Name] = a.URL
	}
	return r, nil
}

// Has reports whether the release carries a file.
func (r *Release) Has(name string) bool { return r.Assets[name] != "" }

// sums reads the release's SHA256SUMS.txt.
func (r *Release) sums(ctx context.Context) (map[string]string, error) {
	if !r.Has(Sums) {
		return nil, fmt.Errorf("릴리스 %s에 %s가 없습니다", r.Tag, Sums)
	}
	resp, err := get(ctx, r.Assets[Sums])
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	out := map[string]string{}
	s := bufio.NewScanner(io.LimitReader(resp.Body, 1<<20))
	for s.Scan() {
		f := strings.Fields(s.Text())
		if len(f) == 2 && len(f[0]) == 64 {
			out[strings.TrimPrefix(f[1], "*")] = strings.ToLower(f[0])
		}
	}
	return out, s.Err()
}

// Fetch downloads one release file into dir and checks it against SHA256SUMS.txt; progress gets bytes so far.
func (r *Release) Fetch(ctx context.Context, name, dir string, progress func(done, total int64)) (string, error) {
	if !r.Has(name) {
		return "", fmt.Errorf("릴리스 %s에 %s가 없습니다", r.Tag, name)
	}
	sums, err := r.sums(ctx)
	if err != nil {
		return "", err
	}
	want := sums[name]
	if want == "" {
		return "", fmt.Errorf("%s에 %s가 없습니다", Sums, name)
	}
	resp, err := get(ctx, r.Assets[name])
	if err != nil {
		return "", fmt.Errorf("%s 받기 실패: %w", name, err)
	}
	defer resp.Body.Close()
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return "", err
	}
	dst := filepath.Join(dir, name)
	f, err := os.Create(dst + ".part")
	if err != nil {
		return "", err
	}
	h := sha256.New()
	pr := &progressReader{r: resp.Body, total: resp.ContentLength, fn: progress}
	_, err = io.Copy(io.MultiWriter(f, h), pr)
	if cerr := f.Close(); err == nil {
		err = cerr
	}
	if err != nil {
		os.Remove(dst + ".part")
		return "", fmt.Errorf("%s 받기 실패: %w", name, err)
	}
	if got := hex.EncodeToString(h.Sum(nil)); got != want {
		os.Remove(dst + ".part")
		return "", fmt.Errorf("%s의 SHA-256이 %s와 다릅니다", name, Sums)
	}
	return dst, os.Rename(dst+".part", dst)
}

type progressReader struct {
	r     io.Reader
	done  int64
	total int64
	fn    func(done, total int64)
}

func (p *progressReader) Read(b []byte) (int, error) {
	n, err := p.r.Read(b)
	p.done += int64(n)
	if p.fn != nil {
		p.fn(p.done, p.total)
	}
	return n, err
}
