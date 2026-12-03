package main

import (
	"bufio"
	"errors"

	"os"
	"path/filepath"
	"sort"
	"strings"
	"sync"
	"time"
)

// SessionRecorder: kayipsiz oturum kaydi.
//
// Panel ve grafik icin bellekte tutulan gecmis sinirlidir (halka tampon);
// kayit acikken her olcum ve her konsol satiri GELDIGI ANDA diske yazilir ve
// hemen bosaltilir. Boylece kayit ne tampon sinirindan ne de programin
// beklenmedik sekilde sonlanmasindan etkilenir — gece boyu suren bir
// kayitta onemli olan tek sey budur.
//
// Yazma islemleri genis tamponlu bir kuyruk uzerinden tek bir arka plan
// gorevinde sirayla yapilir: okuma dongusu diski beklemez.
type SessionRecorder struct {
	dir string

	mu         sync.Mutex
	active     bool
	name       string
	csvPath    string
	rawPath    string
	rows       int
	lines      int
	lastErr    string
	digerKolon bool // dosyanin basliginda diger_alanlar kolonu var mi
	ops        chan recOp
}

type recOp struct {
	kind    int // 0=ac 1=csv satiri 2=ham satir 3=kapat 4=bariyer
	csv     *bufio.Writer
	raw     *bufio.Writer
	csvFile *os.File
	rawFile *os.File
	text    string
	done    chan struct{}
}

// csvBasligi: kolon sirasi alanlar.go'daki sabit siradir. Son kolon
// (diger_alanlar) cihazin gonderdigi ama tanimli kolonu olmayan alanlari
// tasir; boylece bilmedigimiz bir alan kayitta kaybolmaz.
func csvBasligi() string {
	return "tarih_saat,kaynak,cihaz_id," + strings.Join(csvAnahtarlari(), ",") +
		",diger_alanlar\n"
}

// digerKolonluMu: var olan bir dosyaya eklemeye devam ederken, o dosyanin
// basliginda diger_alanlar kolonu var mi. Eski bir oturum surduruluyorsa
// kolon eklenmez; yoksa satirlar basliktan bir hucre uzun olurdu.
func digerKolonluMu(yol string) bool {
	f, err := os.Open(yol)
	if err != nil {
		return false
	}
	defer f.Close()
	okuyucu := bufio.NewReader(f)
	satir, err := okuyucu.ReadString('\n')
	if err != nil && satir == "" {
		return false
	}
	return strings.Contains(satir, "diger_alanlar")
}

func NewSessionRecorder(dir string) *SessionRecorder {
	r := &SessionRecorder{dir: dir, ops: make(chan recOp, 4096)}
	go r.loop()
	return r
}

// loop: dosya tanitici sahipligi YALNIZCA bu gorevdedir.
func (r *SessionRecorder) loop() {
	var csv, raw *bufio.Writer
	var csvF, rawF *os.File
	closeAll := func() {
		if csv != nil {
			csv.Flush()
		}
		if raw != nil {
			raw.Flush()
		}
		if csvF != nil {
			csvF.Close()
		}
		if rawF != nil {
			rawF.Close()
		}
		csv, raw, csvF, rawF = nil, nil, nil, nil
	}
	write := func(w *bufio.Writer, s string) {
		if w == nil {
			return
		}
		if _, err := w.WriteString(s); err != nil {
			r.setErr(err)
			return
		}
		if err := w.Flush(); err != nil {
			r.setErr(err)
		}
	}
	for op := range r.ops {
		switch op.kind {
		case 0:
			closeAll()
			csv, raw, csvF, rawF = op.csv, op.raw, op.csvFile, op.rawFile
		case 1:
			write(csv, op.text)
		case 2:
			write(raw, op.text)
		case 3:
			closeAll()
		case 4:
			if csv != nil {
				csv.Flush()
			}
			if raw != nil {
				raw.Flush()
			}
			close(op.done)
		}
	}
	closeAll()
}

func (r *SessionRecorder) setErr(err error) {
	r.mu.Lock()
	r.lastErr = err.Error()
	r.mu.Unlock()
}

func (r *SessionRecorder) Folder() string { return r.dir }

func (r *SessionRecorder) Start() (string, error) {
	r.mu.Lock()
	if r.active {
		name := r.name
		r.mu.Unlock()
		return name, nil
	}
	r.mu.Unlock()
	return r.open("hws1000_"+time.Now().Format("20060102_150405"), true)
}

// Resume: yarim kalmis bir oturumu SURDURUR; dosyalar ekleme kipinde acilir,
// baslik tekrar yazilmaz. Program (veya bilgisayar) beklenmedik sekilde
// kapanip yeniden acildiginda cagrilir.
func (r *SessionRecorder) Resume(name string) (string, error) {
	r.mu.Lock()
	if r.active {
		n := r.name
		r.mu.Unlock()
		return n, nil
	}
	r.mu.Unlock()
	if _, err := os.Stat(filepath.Join(r.dir, name+".csv")); err != nil {
		return "", errors.New("kayit dosyasi bulunamadi")
	}
	return r.open(name, false)
}

func (r *SessionRecorder) open(name string, fresh bool) (string, error) {
	if err := os.MkdirAll(r.dir, 0o755); err != nil {
		r.setErr(err)
		return "", err
	}
	csvPath := filepath.Join(r.dir, name+".csv")
	rawPath := filepath.Join(r.dir, name+"_ham.txt")
	csvF, err := os.OpenFile(csvPath, os.O_CREATE|os.O_WRONLY|os.O_APPEND, 0o644)
	if err != nil {
		r.setErr(err)
		return "", err
	}
	rawF, err := os.OpenFile(rawPath, os.O_CREATE|os.O_WRONLY|os.O_APPEND, 0o644)
	if err != nil {
		csvF.Close()
		r.setErr(err)
		return "", err
	}
	cw := bufio.NewWriter(csvF)
	rw := bufio.NewWriter(rawF)
	digerKolon := true
	if fresh {
		cw.WriteString(csvBasligi())
		cw.Flush()
	} else {
		digerKolon = digerKolonluMu(csvPath)
	}
	r.ops <- recOp{kind: 0, csv: cw, raw: rw, csvFile: csvF, rawFile: rawF}
	r.mu.Lock()
	r.active = true
	r.name = name
	r.csvPath = csvPath
	r.rawPath = rawPath
	r.rows = 0
	r.lines = 0
	r.lastErr = ""
	r.digerKolon = digerKolon
	r.mu.Unlock()
	return name, nil
}

func (r *SessionRecorder) Stop() {
	r.mu.Lock()
	if !r.active {
		r.mu.Unlock()
		return
	}
	r.active = false
	r.mu.Unlock()
	r.ops <- recOp{kind: 3}
}

func (r *SessionRecorder) Active() bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.active
}

func (r *SessionRecorder) Name() string {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.name
}

func (r *SessionRecorder) Counts() (int, int) {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.rows, r.lines
}

func (r *SessionRecorder) Err() string {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.lastErr
}

func (r *SessionRecorder) CsvPath() string {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.csvPath
}

// AppendOlcum: bir olcumu CSV'ye yazar. Degerler cihazdan geldigi gibidir;
// gelmeyen alan bos kalir.
func (r *SessionRecorder) AppendOlcum(o *Olcum) {
	r.mu.Lock()
	if !r.active {
		r.mu.Unlock()
		return
	}
	r.rows++
	digerKolon := r.digerKolon
	r.mu.Unlock()
	alanlar := csvAnahtarlari()
	hucreler := make([]string, 0, len(alanlar)+4)
	hucreler = append(hucreler, o.Tarih, o.Kaynak, csvKacir(o.CihazID))
	for _, k := range alanlar {
		hucreler = append(hucreler, csvKacir(o.Deger[k]))
	}
	if digerKolon {
		hucreler = append(hucreler, csvKacir(EkAlanMetni(o)))
	}
	r.ops <- recOp{kind: 1, text: strings.Join(hucreler, ",") + "\n"}
}

// csvKacir: cihaz saati gibi bosluk/virgul icerebilen metinler tirnaklanir.
func csvKacir(s string) string {
	if s == "" {
		return ""
	}
	if strings.ContainsAny(s, ",\"\n") {
		return "\"" + strings.ReplaceAll(s, "\"", "\"\"") + "\""
	}
	return s
}

// AppendRaw: olcum olsun olmasin TUM satirlar ham kayda gider.
func (r *SessionRecorder) AppendRaw(saat, text string, isTx bool) {
	r.mu.Lock()
	if !r.active {
		r.mu.Unlock()
		return
	}
	r.lines++
	r.mu.Unlock()
	sep := " "
	if isTx {
		sep = " > "
	}
	r.ops <- recOp{kind: 2, text: saat + sep + text + "\n"}
}

// Drain: kuyrukta bekleyen tum yazmalar diske inene kadar bekler.
func (r *SessionRecorder) Drain() {
	done := make(chan struct{})
	select {
	case r.ops <- recOp{kind: 4, done: done}:
		<-done
	case <-time.After(3 * time.Second):
	}
}

type SessionFile struct {
	Ad    string `json:"ad"`
	Boyut int64  `json:"boyut"`
	Ham   string `json:"ham"`
	Tarih string `json:"tarih"`
}

// Sessions: klasordeki tum oturum CSV'leri, yenisi basta.
func (r *SessionRecorder) Sessions() []SessionFile {
	entries, err := os.ReadDir(r.dir)
	if err != nil {
		return []SessionFile{}
	}
	out := []SessionFile{}
	for _, e := range entries {
		if e.IsDir() || !strings.HasSuffix(e.Name(), ".csv") {
			continue
		}
		info, err := e.Info()
		if err != nil {
			continue
		}
		ham := strings.TrimSuffix(e.Name(), ".csv") + "_ham.txt"
		if _, err := os.Stat(filepath.Join(r.dir, ham)); err != nil {
			ham = ""
		}
		out = append(out, SessionFile{
			Ad: e.Name(), Boyut: info.Size(), Ham: ham,
			Tarih: info.ModTime().Format("2006-01-02 15:04"),
		})
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Ad > out[j].Ad })
	return out
}
