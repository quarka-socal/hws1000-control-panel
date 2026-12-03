package main

import (
	"bufio"
	"errors"
	"fmt"
	"math"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

// GnssKayit: yalnizca konum alanlarini SANIYEDE BIR yazan ikinci kayit.
//
// Olcum kaydindan (bkz. kayit.go) bagimsizdir: ikisi ayni anda acik olabilir,
// her birinin kendi dosyasi ve kendi sayaci vardir.
//
// Cihazin konum alanlari (HWS1000 Kullanim Kilavuzu Bolum 5):
//
//	LATI  : kuzey enlem, derece — yalnizca GPS acik ve konum gecerliyken gelir
//	LONGI : dogu boylam, derece — ayni kosul
//	ALT   : yukseklik, m — cihazin BAROMETRIK yuksekligi (GNSS yuksekligi degil)
//	RTC   : cihaz saati
//
// Degerler cihazdan geldigi gibi yazilir; program hicbir donusum yapmaz.
//
// Satirlar sabit 1 saniye araliyla yazilir. Cihaz o saniye icinde yeni
// cerceve gondermediyse en son cerceve kullanilir; satirdaki
// "cerceve_yasi_sn" alani bunu acikca gosterir (<= 1.0 ise o saniyeye ait
// taze veri). Boylece hem duzenli bir iz (track) elde edilir hem de hangi
// satirin tekrar oldugu belli olur.
// Son kolon (diger_alanlar) cihazin gonderdigi ama bu programda tanimli
// kolonu olmayan alanlari tasir. Cihaz ekraninda GNSS icin hiz, yon ve uydu
// sayilari gorunuyor (kilavuz s. 23); bunlarin cerceveye girip girmedigi
// belgelenmemistir. Cihaz boyle bir alan gonderirse bu kolonda OLDUGU GIBI
// yazilir, hicbir sey dusurulmez.
// gnssKolonlari: yeni dosyalarin kolon sirasi. Var olan bir dosya
// surduruluyorsa onun kendi basligi kullanilir (eski kayitlarda bosluk_sn
// kolonu yoktur; satirlar basliktan uzun olmasin).
var gnssKolonlari = []string{
	"tarih_saat", "cihaz_id", "enlem", "boylam", "yukseklik",
	"cihaz_saati", "cerceve_yasi_sn", "bosluk_sn", "diger_alanlar",
}

func gnssBasligi() string { return strings.Join(gnssKolonlari, ",") + "\n" }

type GnssKayit struct {
	dir string

	mu           sync.Mutex
	aktif        bool
	ad           string
	yol          string
	satir        int
	hata         string
	kolonlar     []string  // dosyanin baslik satirindaki kolonlar
	sonSatirAni  time.Time // son yazilan satirin ani (bosluk hesabi)
	bosluk       int       // 1.5 sn'den uzun aralik sayisi (konum kaybi)
	enUzunBosluk float64   // en uzun aralik, saniye
	f            *os.File
	w            *bufio.Writer
}

// GnssOzeti: arayuze giden durum.
type GnssOzeti struct {
	Acik         bool    `json:"acik"`
	Ad           string  `json:"ad"`
	Satir        int     `json:"satir"`
	Hata         string  `json:"hata"`
	KonumVar     bool    `json:"konumVar"`     // son cercevede gecerli konum var mi
	SonKonum     string  `json:"sonKonum"`     // "enlem, boylam" (bilgi amacli)
	KonumsuzSn   int     `json:"konumsuzSn"`   // kac saniyedir konum yok (0: var)
	Bosluk       int     `json:"bosluk"`       // bu oturumda kac konum boslugu olustu
	EnUzunBosluk float64 `json:"enUzunBosluk"` // en uzun bosluk, saniye
}

func NewGnssKayit(dir string) *GnssKayit { return &GnssKayit{dir: dir} }

func (g *GnssKayit) Aktif() bool {
	g.mu.Lock()
	defer g.mu.Unlock()
	return g.aktif
}

func (g *GnssKayit) Ad() string {
	g.mu.Lock()
	defer g.mu.Unlock()
	return g.ad
}

func (g *GnssKayit) Satir() int {
	g.mu.Lock()
	defer g.mu.Unlock()
	return g.satir
}

func (g *GnssKayit) Hata() string {
	g.mu.Lock()
	defer g.mu.Unlock()
	return g.hata
}

// Baslat: yeni bir GNSS dosyasi acar.
func (g *GnssKayit) Baslat() (string, error) {
	g.mu.Lock()
	if g.aktif {
		ad := g.ad
		g.mu.Unlock()
		return ad, nil
	}
	g.mu.Unlock()
	return g.ac("gnss_"+time.Now().Format("20060102_150405"), true)
}

// Surdur: yarim kalmis bir GNSS dosyasina ekleme kipinde devam eder; baslik
// tekrar yazilmaz. Program (ya da bilgisayar) beklenmedik sekilde kapanip
// yeniden acildiginda cagrilir.
func (g *GnssKayit) Surdur(ad string) (string, error) {
	g.mu.Lock()
	if g.aktif {
		n := g.ad
		g.mu.Unlock()
		return n, nil
	}
	g.mu.Unlock()
	if _, err := os.Stat(filepath.Join(g.dir, ad+".csv")); err != nil {
		return "", errors.New("GNSS kayit dosyasi bulunamadi")
	}
	return g.ac(ad, false)
}

func (g *GnssKayit) ac(ad string, yeni bool) (string, error) {
	if err := os.MkdirAll(g.dir, 0o755); err != nil {
		g.hataKur(err)
		return "", err
	}
	yol := filepath.Join(g.dir, ad+".csv")
	f, err := os.OpenFile(yol, os.O_CREATE|os.O_WRONLY|os.O_APPEND, 0o644)
	if err != nil {
		g.hataKur(err)
		return "", err
	}
	w := bufio.NewWriter(f)
	kolonlar := gnssKolonlari
	var sonAn time.Time
	if yeni {
		if _, err := w.WriteString(gnssBasligi()); err != nil {
			f.Close()
			g.hataKur(err)
			return "", err
		}
		if err := w.Flush(); err != nil {
			f.Close()
			g.hataKur(err)
			return "", err
		}
	} else {
		// Surdurulen dosyanin kendi kolonlari ve son satirinin ani okunur:
		// boylece eski bicimli dosyalar bozulmaz ve yeniden baslatmanin
		// olusturdugu bosluk da bosluk_sn kolonunda gorunur.
		kolonlar, sonAn = dosyaBasligiVeSonAn(yol)
		if len(kolonlar) == 0 {
			kolonlar = gnssKolonlari
		}
	}
	g.mu.Lock()
	g.f, g.w = f, w
	g.aktif = true
	g.ad, g.yol = ad, yol
	g.satir = 0
	g.hata = ""
	g.kolonlar = kolonlar
	g.sonSatirAni = sonAn
	g.bosluk = 0
	g.enUzunBosluk = 0
	g.mu.Unlock()
	return ad, nil
}

func (g *GnssKayit) Durdur() {
	g.mu.Lock()
	defer g.mu.Unlock()
	if !g.aktif {
		return
	}
	g.aktif = false
	if g.w != nil {
		g.w.Flush()
	}
	if g.f != nil {
		g.f.Close()
	}
	g.w, g.f = nil, nil
}

func (g *GnssKayit) hataKur(err error) {
	g.mu.Lock()
	g.hata = err.Error()
	g.mu.Unlock()
}

// Yaz: bir saniyelik satiri yazar. [yas] son cercevenin yasidir.
//
// KONUM YOKSA SATIR YAZILMAZ. Cihaz uyduyu goremedigi surece LATI/LONGI
// alanlarini hic gondermiyor (olculdu) ya da bazi surumlerde 0.000000
// gonderiyor (kilavuzdaki ornek cerceve); her iki durumda da "konum yok"
// sayilir ve ize bosluk birakilir. Boylece dosyadaki her satir gercek bir
// fix'tir; iki satir arasindaki sure "bosluk_sn" kolonunda yazar.
//
// Her satirdan sonra dosya bosaltilir: program beklenmedik sekilde
// sonlanirsa o ana kadarki iz dosyada kalir.
func (g *GnssKayit) Yaz(o *Olcum, simdi time.Time, yas time.Duration) bool {
	if o == nil || !KonumVar(o) {
		return false
	}
	g.mu.Lock()
	defer g.mu.Unlock()
	if !g.aktif || g.w == nil {
		return false
	}
	boslukSn := 0.0
	if !g.sonSatirAni.IsZero() {
		boslukSn = simdi.Sub(g.sonSatirAni).Seconds()
	}
	deger := func(kolon string) string {
		switch kolon {
		case "tarih_saat":
			return simdi.Format("2006-01-02 15:04:05")
		case "cihaz_id":
			return csvKacir(o.CihazID)
		case "enlem":
			return csvKacir(o.Deger["LATI"])
		case "boylam":
			return csvKacir(o.Deger["LONGI"])
		case "yukseklik":
			return csvKacir(o.Deger["ALT"])
		case "cihaz_saati":
			return csvKacir(o.Deger["RTC"])
		case "cerceve_yasi_sn":
			return fmt.Sprintf("%.1f", yas.Seconds())
		case "bosluk_sn":
			if boslukSn <= 0 {
				return "" // dosyanin ilk satiri
			}
			return fmt.Sprintf("%.1f", boslukSn)
		case "diger_alanlar":
			return csvKacir(EkAlanMetni(o))
		}
		return ""
	}
	hucreler := make([]string, 0, len(g.kolonlar))
	for _, k := range g.kolonlar {
		hucreler = append(hucreler, deger(k))
	}
	if _, err := g.w.WriteString(strings.Join(hucreler, ",") + "\n"); err != nil {
		g.hata = err.Error()
		return false
	}
	if err := g.w.Flush(); err != nil {
		g.hata = err.Error()
		return false
	}
	g.satir++
	if boslukSn > 1.5 {
		g.bosluk++
		if boslukSn > g.enUzunBosluk {
			g.enUzunBosluk = boslukSn
		}
	}
	g.sonSatirAni = simdi
	return true
}

// Bosluklar: kayit sirasinda olusan konum bosluklarinin sayisi ve en uzunu.
func (g *GnssKayit) Bosluklar() (int, float64) {
	g.mu.Lock()
	defer g.mu.Unlock()
	return g.bosluk, g.enUzunBosluk
}

// dosyaBasligiVeSonAn: surdurulecek dosyanin kolonlari ve son satirinin ani.
func dosyaBasligiVeSonAn(yol string) ([]string, time.Time) {
	govde, err := os.ReadFile(yol)
	if err != nil {
		return nil, time.Time{}
	}
	satirlar := strings.Split(strings.TrimRight(string(govde), "\r\n"), "\n")
	if len(satirlar) == 0 {
		return nil, time.Time{}
	}
	kolonlar := strings.Split(strings.TrimSpace(satirlar[0]), ",")
	var sonAn time.Time
	if len(satirlar) > 1 {
		son := strings.Split(satirlar[len(satirlar)-1], ",")
		if len(son) > 0 {
			if t, err := time.ParseInLocation("2006-01-02 15:04:05",
				strings.TrimSpace(son[0]), time.Local); err == nil {
				sonAn = t
			}
		}
	}
	return kolonlar, sonAn
}

// KonumVar: cercevede GECERLI bir konum var mi.
//
// Uc durum "yok" sayilir:
//   - alanlar hic gelmemis (cihaz uyduyu gormuyor — olculen davranis),
//   - bos ya da sayiya cevrilemeyen metin,
//   - 0.000000 / 0.000000 (kilavuzdaki ornek cerceve fix yokken boyle; Gine
//     Korfezi'ndeki bu nokta gercek bir olcum olamaz).
func KonumVar(o *Olcum) bool {
	if o == nil {
		return false
	}
	en, okEn := izKoordinat(o.Deger["LATI"])
	boy, okBoy := izKoordinat(o.Deger["LONGI"])
	if !okEn || !okBoy {
		return false
	}
	return math.Abs(en) >= 1e-4 || math.Abs(boy) >= 1e-4
}

// KonumMetni: arayuzde gosterilecek "enlem, boylam" (cihazdan geldigi gibi).
func KonumMetni(o *Olcum) string {
	if !KonumVar(o) {
		return ""
	}
	return o.Deger["LATI"] + ", " + o.Deger["LONGI"]
}
