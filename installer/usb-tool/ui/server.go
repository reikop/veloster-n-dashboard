// Package ui is the tool's window: a page on 127.0.0.1 opened in the default browser.
//
// Only this computer can reach it (127.0.0.1, Host checked) and only with the random token in the URL; changes are
// POSTs with a JSON body, which a page from another site cannot send without the token. The program ends when the
// page stops sending heartbeats (tab closed) or [종료] is pressed.
package ui

import (
	"context"
	"crypto/rand"
	_ "embed"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"

	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/bundle"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/drives"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/job"
	"github.com/reikop/veloster-n-dashboard/installer/usb-tool/release"
)

//go:embed index.html
var page []byte

// Options configure the window.
type Options struct {
	Version string
	Update  string                         // a line about the self-update at start ("" = nothing to say)
	Open    func(url string) error         // opens the browser; nil prints the URL only
	List    func() ([]drives.Drive, error) // drives.List (tests swap it)
	Latest  func(context.Context) (*release.Release, error)
	Format  func(id string, size int64, p drives.Progress) error // drives.FormatWithProgress
	Eject   func(drives.Drive) error
	Verify  func(drives.Drive) (string, error)
	Cache   string // where downloads go
	Idle    time.Duration
}

// Job is the one operation running or last finished.
type Job struct {
	Kind     string           `json:"kind"`
	Drive    string           `json:"drive"`
	Running  bool             `json:"running"`
	Log      []string         `json:"log"`
	Error    string           `json:"error,omitempty"`
	Findings []drives.Finding `json:"findings,omitempty"`
	Progress float64          `json:"progress"` // 0..1 of the current step; 0 = no measure (the page shows a moving bar)
	Step     string           `json:"step,omitempty"`
	Started  time.Time        `json:"started"`
	mu       *sync.Mutex
}

type latest struct {
	Version   string `json:"version,omitempty"`
	HasBundle bool   `json:"hasBundle"`
	Error     string `json:"error,omitempty"`
	Checking  bool   `json:"checking"`
}

type driveState struct {
	drives.Drive
	Stick    job.OnStick `json:"stick"`
	NoFormat string      `json:"noFormat,omitempty"`
}

type stickKey struct {
	mount string
	stamp string
}

// Server serves the page and runs jobs.
type Server struct {
	opt   Options
	token string

	mu       sync.Mutex
	job      *Job
	rel      *release.Release
	latest   latest
	lastPing time.Time
	sticks   map[stickKey]job.OnStick
	quit     chan struct{}

	srv      *http.Server
	quitOnce sync.Once
	listAt   time.Time // the page polls every 2 s; Windows lists through PowerShell, so a listing is reused briefly
	listed   []drives.Drive
	listErr  error
}

// cachedList is the drive list for the page (at most 2.5 s old). Destructive steps use find, which always lists anew.
func (s *Server) cachedList() ([]drives.Drive, error) {
	s.mu.Lock()
	if time.Since(s.listAt) < 2500*time.Millisecond {
		l, e := s.listed, s.listErr
		s.mu.Unlock()
		return l, e
	}
	s.mu.Unlock()
	l, e := s.opt.List()
	s.mu.Lock()
	s.listed, s.listErr, s.listAt = l, e, time.Now()
	s.mu.Unlock()
	return l, e
}

// New makes a server; Serve runs it.
func New(opt Options) *Server {
	b := make([]byte, 16)
	rand.Read(b)
	if opt.List == nil {
		opt.List = drives.List
	}
	if opt.Latest == nil {
		opt.Latest = release.Latest
	}
	if opt.Format == nil {
		opt.Format = drives.FormatWithProgress
	}
	if opt.Eject == nil {
		opt.Eject = drives.Eject
	}
	if opt.Verify == nil {
		opt.Verify = drives.Verify
	}
	if opt.Idle == 0 {
		opt.Idle = 45 * time.Second
	}
	if opt.Cache == "" {
		opt.Cache = filepath.Join(os.TempDir(), "vn-usb-tool")
	}
	return &Server{opt: opt, token: hex.EncodeToString(b), sticks: map[stickKey]job.OnStick{}, quit: make(chan struct{}), lastPing: time.Now()}
}

// Start listens on 127.0.0.1 (a free port) and returns the page's address. The program's own window shows it.
func (s *Server) Start() (string, error) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		return "", err
	}
	host := ln.Addr().String()
	s.srv = &http.Server{Handler: s.Handler(host), ReadHeaderTimeout: 10 * time.Second}
	go s.srv.Serve(ln)
	go s.refreshLatest()
	return "http://" + host + "/" + s.token + "/", nil
}

// Busy says a job (format, write, check) is running; the window may not close then.
func (s *Server) Busy() bool {
	s.mu.Lock()
	defer s.mu.Unlock()
	return s.job != nil && s.job.Running
}

// Quit is closed when the page's [종료] is pressed.
func (s *Server) Quit() <-chan struct{} { return s.quit }

// Close waits for a running job and stops the server.
func (s *Server) Close() {
	for s.Busy() {
		time.Sleep(200 * time.Millisecond)
	}
	if s.srv != nil {
		s.srv.Close()
	}
}

// Serve is the browser fallback (--browser, or no window support): open the page in the default browser and return
// when [종료] is pressed or the page stops sending heartbeats (tab closed).
func (s *Server) Serve() error {
	url, err := s.Start()
	if err != nil {
		return err
	}
	return s.Browse(url)
}

// Browse opens an already started page in the browser and waits like Serve.
func (s *Server) Browse(url string) error {
	s.ping()
	fmt.Println("N 계기판 USB 도구:", url)
	if s.opt.Open != nil {
		if err := s.opt.Open(url); err != nil {
			fmt.Println("브라우저를 열지 못했습니다. 위 주소를 브라우저에 붙여 넣으세요.")
		}
	}
	tick := time.NewTicker(2 * time.Second)
	defer tick.Stop()
	for {
		select {
		case <-s.quit:
			s.Close()
			return nil
		case <-tick.C:
			s.mu.Lock()
			idle := time.Since(s.lastPing) > s.opt.Idle && (s.job == nil || !s.job.Running)
			s.mu.Unlock()
			if idle {
				s.Close()
				return nil
			}
		}
	}
}

// Handler is the HTTP handler; host is the only Host header accepted.
func (s *Server) Handler(host string) http.Handler {
	mux := http.NewServeMux()
	p := "/" + s.token + "/"
	mux.HandleFunc("GET "+p+"{$}", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		w.Header().Set("Content-Security-Policy", "default-src 'self'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'")
		w.Write(page)
	})
	mux.HandleFunc("GET "+p+"api/state", s.state)
	mux.HandleFunc("POST "+p+"api/ping", func(w http.ResponseWriter, r *http.Request) { s.ping(); reply(w, nil, nil) })
	mux.HandleFunc("POST "+p+"api/quit", func(w http.ResponseWriter, r *http.Request) {
		s.mu.Lock()
		busy := s.job != nil && s.job.Running
		s.mu.Unlock()
		if busy {
			reply(w, nil, fmt.Errorf("작업 중에는 끝낼 수 없습니다"))
			return
		}
		reply(w, nil, nil)
		go func() { time.Sleep(200 * time.Millisecond); s.quitOnce.Do(func() { close(s.quit) }) }()
	})
	mux.HandleFunc("POST "+p+"api/latest", func(w http.ResponseWriter, r *http.Request) { go s.refreshLatest(); reply(w, nil, nil) })
	mux.HandleFunc("POST "+p+"api/{action}", s.action)
	return guard(host, mux)
}

func guard(host string, next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Host != host {
			http.Error(w, "forbidden", http.StatusForbidden)
			return
		}
		if r.Method == http.MethodPost && !strings.HasPrefix(r.Header.Get("Content-Type"), "application/json") {
			http.Error(w, "json only", http.StatusUnsupportedMediaType)
			return
		}
		w.Header().Set("Cache-Control", "no-store")
		w.Header().Set("X-Frame-Options", "DENY")
		next.ServeHTTP(w, r)
	})
}

func reply(w http.ResponseWriter, v any, err error) {
	w.Header().Set("Content-Type", "application/json")
	if err != nil {
		w.WriteHeader(http.StatusConflict)
		json.NewEncoder(w).Encode(map[string]string{"error": err.Error()})
		return
	}
	if v == nil {
		v = map[string]bool{"ok": true}
	}
	json.NewEncoder(w).Encode(v)
}

func (s *Server) ping() {
	s.mu.Lock()
	s.lastPing = time.Now()
	s.mu.Unlock()
}

func (s *Server) refreshLatest() {
	s.mu.Lock()
	if s.latest.Checking {
		s.mu.Unlock()
		return
	}
	s.latest.Checking = true
	s.mu.Unlock()
	ctx, cancel := context.WithTimeout(context.Background(), 20*time.Second)
	defer cancel()
	r, err := s.opt.Latest(ctx)
	s.mu.Lock()
	defer s.mu.Unlock()
	s.latest = latest{}
	if err != nil {
		s.latest.Error = err.Error()
		return
	}
	s.rel = r
	s.latest.Version = r.Version
	s.latest.HasBundle = r.Has("vn-usb-update.zip")
}

// stick reads the bundle on a mounted stick, cached until its manifest or APKs change.
func (s *Server) stick(mount string) job.OnStick {
	if mount == "" {
		return job.OnStick{State: "none"}
	}
	dir := filepath.Join(mount, bundle.Folder)
	var stamp strings.Builder
	entries, err := os.ReadDir(dir)
	if err != nil {
		return job.OnStick{State: "none"}
	}
	for _, e := range entries {
		if fi, err := e.Info(); err == nil {
			fmt.Fprintf(&stamp, "%s:%d:%d;", e.Name(), fi.Size(), fi.ModTime().UnixNano())
		}
	}
	k := stickKey{mount, stamp.String()}
	s.mu.Lock()
	v, ok := s.sticks[k]
	s.mu.Unlock()
	if ok {
		return v
	}
	v = job.ReadStick(mount)
	s.mu.Lock()
	s.sticks[k] = v
	s.mu.Unlock()
	return v
}

func (s *Server) state(w http.ResponseWriter, r *http.Request) {
	s.ping()
	list, err := s.cachedList()
	out := struct {
		Version string       `json:"version"`
		Update  string       `json:"update,omitempty"`
		Latest  latest       `json:"latest"`
		Drives  []driveState `json:"drives"`
		Error   string       `json:"error,omitempty"`
		Job     *Job         `json:"job,omitempty"`
	}{Version: s.opt.Version, Update: s.opt.Update, Drives: []driveState{}}
	if err != nil {
		out.Error = err.Error()
	}
	s.mu.Lock()
	busy := s.job != nil && s.job.Running
	s.mu.Unlock()
	for _, d := range list {
		ds := driveState{Drive: d, NoFormat: drives.Formattable(d)}
		if busy {
			ds.Stick = job.OnStick{State: "busy"}
		} else {
			ds.Stick = s.stick(d.Mount)
		}
		out.Drives = append(out.Drives, ds)
	}
	s.mu.Lock()
	out.Latest = s.latest
	if s.job != nil {
		j := *s.job
		j.Log = append([]string(nil), s.job.Log...)
		out.Job = &j
	}
	s.mu.Unlock()
	reply(w, out, nil)
}

type request struct {
	ID      string `json:"id"`
	Size    int64  `json:"size"`
	Confirm string `json:"confirm"`
	Deep    bool   `json:"deep"`
}

func (s *Server) action(w http.ResponseWriter, r *http.Request) {
	var req request
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req); err != nil {
		reply(w, nil, fmt.Errorf("잘못된 요청"))
		return
	}
	kind := r.PathValue("action")
	var run func(j *Job, d drives.Drive) error
	switch kind {
	case "check":
		run = func(j *Job, d drives.Drive) error { return s.check(j, d, req.Deep) }
	case "write":
		run = s.write
	case "format":
		if req.Confirm != "포맷" {
			reply(w, nil, fmt.Errorf("확인 문구가 맞지 않습니다"))
			return
		}
		run = func(j *Job, d drives.Drive) error { return s.format(j, d, req.Size) }
	case "eject":
		run = func(j *Job, d drives.Drive) error {
			if err := s.opt.Eject(d); err != nil {
				return err
			}
			j.add("USB를 꺼냈습니다. 이제 뽑아도 됩니다.")
			return nil
		}
	default:
		http.NotFound(w, r)
		return
	}
	s.mu.Lock()
	if s.job != nil && s.job.Running {
		s.mu.Unlock()
		reply(w, nil, fmt.Errorf("다른 작업이 진행 중입니다"))
		return
	}
	j := &Job{Kind: kind, Drive: req.ID, Running: true, Started: time.Now(), Log: []string{}}
	j.mu = &s.mu
	s.job = j
	s.mu.Unlock()
	go func() {
		err := func() error {
			d, err := s.find(req.ID)
			if err != nil {
				return err
			}
			return run(j, d)
		}()
		s.mu.Lock()
		j.Running = false
		if err != nil {
			j.Error = err.Error()
		}
		s.sticks = map[stickKey]job.OnStick{}
		s.listAt = time.Time{}
		s.mu.Unlock()
	}()
	reply(w, nil, nil)
}

func (s *Server) find(id string) (drives.Drive, error) {
	list, err := s.opt.List()
	if err != nil {
		return drives.Drive{}, err
	}
	for _, d := range list {
		if d.ID == id {
			return d, nil
		}
	}
	return drives.Drive{}, fmt.Errorf("USB를 찾지 못했습니다 (빠졌거나 바뀌었습니다)")
}

func (s *Server) check(j *Job, d drives.Drive, deep bool) error {
	f := drives.Check(d)
	st := s.stick(d.Mount)
	switch st.State {
	case "ok":
		f = append(f, drives.Finding{Item: "업데이트 파일", Status: drives.OK, Message: "버전 " + st.Release + ", 서명·해시 정상"})
	case "bad":
		f = append(f, drives.Finding{Item: "업데이트 파일", Status: drives.Fail, Message: st.Problem})
	default:
		f = append(f, drives.Finding{Item: "업데이트 파일", Status: drives.Warn, Message: "아직 없습니다"})
	}
	s.mu.Lock()
	j.Findings = f
	s.mu.Unlock()
	if deep && d.Mount != "" {
		j.add("디스크 오류 검사 중… (몇 분 걸릴 수 있습니다)")
		j.set(0, "디스크 오류 검사 중")
		out, err := s.opt.Verify(d)
		if out != "" {
			j.add(tail(out, 12))
		}
		if err != nil {
			return fmt.Errorf("디스크 오류 검사에서 문제가 나왔습니다: %v", err)
		}
		j.add("디스크 오류 검사: 이상 없음")
	}
	return nil
}

func tail(s string, n int) string {
	lines := strings.Split(strings.TrimSpace(s), "\n")
	if len(lines) > n {
		lines = lines[len(lines)-n:]
	}
	return strings.Join(lines, "\n")
}

func (s *Server) write(j *Job, d drives.Drive) error {
	if d.Mount == "" {
		return fmt.Errorf("USB가 마운트되지 않았습니다")
	}
	if d.FS != "FAT32" {
		return fmt.Errorf("USB가 %s입니다. 먼저 FAT32로 포맷하세요", d.FS)
	}
	j.add("최신 릴리스 확인")
	ctx, cancel := context.WithTimeout(context.Background(), 30*time.Minute)
	defer cancel()
	rel, err := s.opt.Latest(ctx)
	if err != nil {
		return err
	}
	if !rel.Has("vn-usb-update.zip") {
		return fmt.Errorf("릴리스 %s에 USB 업데이트 파일이 없습니다", rel.Tag)
	}
	j.add("릴리스 " + rel.Version + " 받는 중")
	zip, err := rel.Fetch(ctx, "vn-usb-update.zip", filepath.Join(s.opt.Cache, rel.Version), func(done, total int64) {
		if total > 0 {
			s.mu.Lock()
			j.Progress, j.Step = float64(done)/float64(total), "받는 중"
			s.mu.Unlock()
		}
	})
	if err != nil {
		return err
	}
	j.add("SHA256SUMS.txt와 일치")
	j.set(0, "USB에 쓰는 중")
	m, err := job.Write(zip, d.Mount, j.add, func(f float64) { j.set(f, "USB에 쓰는 중") })
	if err != nil {
		return err
	}
	j.add(fmt.Sprintf("완료: USB에 버전 %s 파일을 넣었습니다. [꺼내기]를 누른 뒤 차에 꽂으세요.", m.Release))
	return nil
}

func (s *Server) format(j *Job, d drives.Drive, size int64) error {
	if size != d.Size {
		return fmt.Errorf("USB 크기가 확인할 때와 다릅니다. 다시 선택하세요")
	}
	if why := drives.Formattable(d); why != "" {
		return errors.New(why)
	}
	j.add("포맷 중… USB의 모든 파일이 지워집니다")
	j.set(0, "포맷 준비")
	if err := s.opt.Format(d.ID, size, func(f float64, step string) { j.set(f, step); j.add(step) }); err != nil {
		return fmt.Errorf("포맷 실패: %v", err)
	}
	j.add("FAT32(MBR) 포맷 완료, 이름 " + drives.Label)
	// The new volume mounts a moment later.
	j.set(1, "새 볼륨 확인")
	for i := 0; i < 20; i++ {
		if nd, err := s.find(d.ID); err == nil && nd.Mount != "" {
			j.add("마운트됨: " + nd.Mount)
			return nil
		}
		time.Sleep(500 * time.Millisecond)
	}
	j.add("새 볼륨이 아직 보이지 않습니다. 잠시 뒤 목록을 확인하세요.")
	return nil
}

// set updates the progress bar (safe while the page reads the job).
func (j *Job) set(fraction float64, step string) {
	j.mu.Lock()
	j.Progress, j.Step = fraction, step
	j.mu.Unlock()
}

// add appends a log line (safe while the page reads the job).
func (j *Job) add(line string) {
	j.mu.Lock()
	j.Log = append(j.Log, line)
	j.mu.Unlock()
}
