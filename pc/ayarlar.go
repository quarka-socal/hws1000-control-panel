package main

import (
	"encoding/json"
	"os"
	"path/filepath"
	"sync"
)

// AyarDegerleri: program kapanip acildiginda kaldigi yerden devam edebilmesi
// icin diskte tutulanlar. Android surumunde bunlar SharedPreferences'tadir;
// burada calisma klasorundeki "ayarlar.json" dosyasidir (tasinabilirlik:
// program nereye kopyalanirsa ayarlari da yaninda gider).
type AyarDegerleri struct {
	OtoBaglan bool `json:"otoBaglan"`

	BleAdres     string `json:"bleAdres"`
	BleAd        string `json:"bleAd"`
	BleIsteniyor bool   `json:"bleIsteniyor"`

	KayitAcik bool   `json:"kayitAcik"`
	KayitAdi  string `json:"kayitAdi"`

	// GnssAcik / GnssAdi: saniyelik konum kaydi. Olcum kaydindan bagimsizdir;
	// program yeniden acildiginda yarim kalan dosyadan surer.
	GnssAcik bool   `json:"gnssAcik"`
	GnssAdi  string `json:"gnssAdi"`

	// KayitAraligi: kac saniyede bir kayit satiri yazilir. 0 = gelen her
	// cerceve yazilir.
	KayitAraligi int `json:"kayitAraligi"`

	// GondermeAraligi: cihazin kendiliginden veri gonderme araligi (saniye).
	// Baglanti kurulunca cihaza AT+AutoSend=<bu deger> yazilir.
	//
	// Bunun gerekli olmasinin nedeni cihazin davranisidir: HWS1000 (FW 1.40)
	// yeni bir BLE oturumunda akisi KENDILIGINDEN surdurmuyor — baglanti
	// kuruluyor, komutlara yanit veriyor, ama olcum cercevesi gondermiyor.
	// Komut yeniden yazilinca akis basliyor.
	GondermeAraligi int `json:"gondermeAraligi"`

	// AkisKendiliginden: baglanti kurulunca yukaridaki komut otomatik
	// gonderilsin mi. Kapatilirsa cihaza hicbir sey yazilmaz.
	AkisKendiliginden bool `json:"akisKendiliginden"`

	// Arayuz tercihleri (Android: Tercihler). Kullanicinin yaptigi HER secim
	// kalicidir: program yeniden acildiginda ayni tema, dil ve grafik
	// secimiyle acilir.
	Tema          string `json:"tema"`          // "koyu" (varsayilan) | "acik"
	Dil           string `json:"dil"`           // "en" (varsayilan) | "tr"
	GrafikAlani   string `json:"grafikAlani"`   // grafikte secili olcunun anahtari
	GrafikAraligi int    `json:"grafikAraligi"` // 0: son 15 dk, 1: son 60 dk, 2: tumu
	TumCihazlar   bool   `json:"tumCihazlar"`   // taramada adi HWS olmayanlar da
}

// Settings: ayarlarin kilitli kabi. Degerler birden fazla is parcacigindan
// (BLE geri cagrilari, HTTP istekleri, zamanlayicilar) okunup yazildigi icin
// hepsi TEK kilidin arkasindadir: okuma [Oku] ile bir kopya alir, yazma
// [Degistir] ile yapilir ve ayni kilit altinda diske kaydedilir (iki eszamanli
// degisiklik dosyaya ters sirayla yazilamaz).
type Settings struct {
	mu   sync.Mutex
	d    AyarDegerleri
	path string
}

func LoadSettings(dir string) *Settings {
	s := &Settings{
		d: AyarDegerleri{
			OtoBaglan:         true,
			KayitAraligi:      0,
			GondermeAraligi:   2,
			AkisKendiliginden: true,
			Tema:              "koyu",
			Dil:               "en",
			GrafikAlani:       "T",
			GrafikAraligi:     1,
		},
		path: filepath.Join(dir, "ayarlar.json"),
	}
	if data, err := os.ReadFile(s.path); err == nil {
		_ = json.Unmarshal(data, &s.d)
	}
	s.d.duzelt()
	return s
}

// duzelt: dosyadan gelen gecersiz degerler varsayilana doner.
func (a *AyarDegerleri) duzelt() {
	if a.KayitAraligi < 0 {
		a.KayitAraligi = 0
	}
	if a.GondermeAraligi < 1 || a.GondermeAraligi > 3600 {
		a.GondermeAraligi = 2
	}
	if a.Tema != "acik" {
		a.Tema = "koyu"
	}
	if a.Dil != "tr" {
		a.Dil = "en"
	}
	if a.GrafikAlani == "" {
		a.GrafikAlani = "T"
	}
	if a.GrafikAraligi < 0 || a.GrafikAraligi > 2 {
		a.GrafikAraligi = 1
	}
}

// Oku: ayarlarin o anki kopyasi.
func (s *Settings) Oku() AyarDegerleri {
	s.mu.Lock()
	defer s.mu.Unlock()
	return s.d
}

// Degistir: degisikligi uygular ve diske kaydeder. Once gecici dosyaya yazip
// yerine tasir; yarim yazilmis bir ayar dosyasi yuzunden program acilista
// takilmasin.
func (s *Settings) Degistir(f func(*AyarDegerleri)) {
	s.mu.Lock()
	defer s.mu.Unlock()
	f(&s.d)
	s.d.duzelt()
	data, err := json.MarshalIndent(s.d, "", "  ")
	if err != nil {
		return
	}
	tmp := s.path + ".tmp"
	if err := os.WriteFile(tmp, data, 0o644); err != nil {
		return
	}
	_ = os.Rename(tmp, s.path)
}
