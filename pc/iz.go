package main

import (
	"encoding/csv"
	"encoding/json"
	"fmt"
	"io"
	"math"
	"os"
	"strconv"
	"strings"
	"time"
)

// Kayit dosyalarindan GNSS izi okur; GPX / GeoJSON uretir ve arayuzdeki
// cevrimdisi iz cizimi icin sayisal veri doner.
//
// Cihazin konum bicimi (olculdu): yarimkure harfi + ondalik derece,
// 6 haneli — "N41.008240", "E28.978359". Guney/bati icin "S"/"W" harfleri
// isaret olarak okunur. Cihaz hiz, yon, uydu sayisi ve GNSS yuksekligi
// GONDERMEZ (bkz. PROTOKOL.md Bolum 6); bu yuzden:
//
//   - hiz ardisik noktalardan hesaplanir (olculmus deger degil, turetilmistir)
//   - GPX'teki <ele> cihazin BAROMETRIK yuksekligidir, GNSS yuksekligi degil;
//     bu, uretilen dosyanin aciklamasina da yazilir
//   - zaman damgasi olarak BILGISAYAR saati kullanilir: cihazin kendi saati
//     (RTC) elle ayarlanmadigi surece sapik olabilir (olculdu: +5 sa)

// IzNoktasi: tek bir konum noktasi.
type IzNoktasi struct {
	Zaman     time.Time
	Enlem     float64
	Boylam    float64
	Yukseklik float64
	YukVar    bool
}

// Iz: bir kayit dosyasindan cikan iz.
type Iz struct {
	Ad       string
	CihazID  string
	Noktalar []IzNoktasi
}

// IzIstatistik: arayuzde gosterilen ozet.
type IzIstatistik struct {
	Nokta          int     `json:"nokta"`
	Baslangic      string  `json:"baslangic"`
	Bitis          string  `json:"bitis"`
	SureSn         float64 `json:"sureSn"`
	UzunlukM       float64 `json:"uzunlukM"`
	OrtHizKmh      float64 `json:"ortHizKmh"`
	EnHizKmh       float64 `json:"enHizKmh"`       // noktadan noktaya (sicramaya duyarli)
	EnHiz5snKmh    float64 `json:"enHiz5snKmh"`    // en az 5 sn'lik pencere uzerinden
	EnBuyukAdimM   float64 `json:"enBuyukAdimM"`   // tek adimda en buyuk atlama
	NetMesafeM     float64 `json:"netMesafeM"`     // baslangic-bitis duz cizgi
	Bosluk         int     `json:"bosluk"`         // 1.5 sn'den uzun aralik (konum yok)
	EnUzunBoslukSn float64 `json:"enUzunBoslukSn"` // en uzun bosluk, saniye
	ToplamBoslukSn float64 `json:"toplamBoslukSn"` // bosluklarin toplami, saniye
	YukEnAz        float64 `json:"yukEnAz"`
	YukEnCok       float64 `json:"yukEnCok"`
	YukVar         bool    `json:"yukVar"`
	SabitMi        bool    `json:"sabitMi"` // tum noktalar ayni yerde mi
	EnlemOrta      float64 `json:"enlemOrta"`
	BoylamOrta     float64 `json:"boylamOrta"`
}

// IzCevap: /api/iz yaniti. Noktalar arayuzde cizilir.
type IzCevap struct {
	Ad         string       `json:"ad"`
	CihazID    string       `json:"cihazId"`
	Istatistik IzIstatistik `json:"istatistik"`
	Noktalar   [][4]float64 `json:"noktalar"` // [unix ms, enlem, boylam, yukseklik]
	Hata       string       `json:"hata,omitempty"`
}

// izKoordinat: "N41.008240" / "E28.978359" / "-12.5" bicimlerini ondalik
// dereceye cevirir. Yarimkure harfi yalnizca metnin BASINDA ya da SONUNDA
// aranir; ortadaki harfler sayinin parcasi sayilir ve sayi olarak
// ayristirilamazsa deger gecersiz kabul edilir. (Harfleri nerede olursa olsun
// silen eski surum, "1.5E2" gibi bilimsel gosterimi sessizce "1.52" yapardi.)
func izKoordinat(m string) (float64, bool) {
	m = strings.TrimSpace(m)
	if m == "" {
		return 0, false
	}
	isaret := 1.0
	yarimkure := func(ch byte) (bool, float64) {
		switch ch {
		case 'N', 'n', 'E', 'e':
			return true, 1
		case 'S', 's', 'W', 'w':
			return true, -1
		}
		return false, 0
	}
	// Bastaki harf: "N41.00" — 'e'/'E' yalnizca basta yarimkure olabilir,
	// bilimsel gosterim bir harfle baslamaz.
	if ok, i := yarimkure(m[0]); ok {
		isaret, m = i, strings.TrimSpace(m[1:])
	} else if ok, i := yarimkure(m[len(m)-1]); ok {
		// Sondaki harf: "41.00N". Bilimsel gosterim de harfle bitmez.
		isaret, m = i, strings.TrimSpace(m[:len(m)-1])
	}
	if m == "" {
		return 0, false
	}
	v, err := strconv.ParseFloat(m, 64)
	if err != nil {
		return 0, false
	}
	// Mantikli aralik disindaki degerler (bozuk satir) alinmaz.
	if math.IsNaN(v) || math.IsInf(v, 0) || math.Abs(v) > 180 {
		return 0, false
	}
	return isaret * v, true
}

// IzOku: kayit CSV'sinden iz cikarir. Hem GNSS dosyasini (enlem/boylam
// kolonlari) hem olcum dosyasini (LATI/LONGI kolonlari) okur.
func IzOku(yol, ad string) (*Iz, error) {
	f, err := os.Open(yol)
	if err != nil {
		return nil, err
	}
	defer f.Close()

	r := csv.NewReader(f)
	r.FieldsPerRecord = -1
	basliklar, err := r.Read()
	if err != nil {
		return nil, fmt.Errorf("dosya basligi okunamadi: %w", err)
	}
	sutun := map[string]int{}
	for i, b := range basliklar {
		sutun[strings.TrimSpace(b)] = i
	}
	bul := func(adlar ...string) int {
		for _, a := range adlar {
			if i, ok := sutun[a]; ok {
				return i
			}
		}
		return -1
	}
	iZaman := bul("tarih_saat")
	iEnlem := bul("enlem", "LATI")
	iBoylam := bul("boylam", "LONGI")
	iYuk := bul("yukseklik", "ALT")
	iCihaz := bul("cihaz_id")
	if iZaman < 0 || iEnlem < 0 || iBoylam < 0 {
		return nil, fmt.Errorf("bu dosyada konum kolonu yok")
	}

	iz := &Iz{Ad: ad}
	for {
		satir, err := r.Read()
		if err == io.EOF {
			break
		}
		if err != nil {
			continue // bozuk satir atlanir; kalan iz okunur
		}
		al := func(i int) string {
			if i < 0 || i >= len(satir) {
				return ""
			}
			return satir[i]
		}
		enlem, okEn := izKoordinat(al(iEnlem))
		boylam, okBoy := izKoordinat(al(iBoylam))
		if !okEn || !okBoy {
			continue // o saniyede konum gelmemis
		}
		// 0.000000 / 0.000000: fix yokken bazi surumlerin gonderdigi deger
		// (kilavuzdaki ornek cerceve). Ize alinmaz.
		if math.Abs(enlem) < 1e-4 && math.Abs(boylam) < 1e-4 {
			continue
		}
		zaman, err := time.ParseInLocation("2006-01-02 15:04:05", strings.TrimSpace(al(iZaman)), time.Local)
		if err != nil {
			continue
		}
		n := IzNoktasi{Zaman: zaman, Enlem: enlem, Boylam: boylam}
		if v, err := strconv.ParseFloat(strings.TrimSpace(al(iYuk)), 64); err == nil {
			n.Yukseklik, n.YukVar = v, true
		}
		iz.Noktalar = append(iz.Noktalar, n)
		if iz.CihazID == "" {
			iz.CihazID = strings.TrimSpace(al(iCihaz))
		}
	}
	if len(iz.Noktalar) == 0 {
		return nil, fmt.Errorf("dosyada gecerli konum satiri yok (cihaz GPS'i kapali olabilir)")
	}
	return iz, nil
}

// mesafe: iki nokta arasi yer yuzeyi mesafesi (metre, haversine).
func mesafe(a, b IzNoktasi) float64 {
	const R = 6371008.8 // ortalama Dunya yaricapi (m)
	f1 := a.Enlem * math.Pi / 180
	f2 := b.Enlem * math.Pi / 180
	df := f2 - f1
	dl := (b.Boylam - a.Boylam) * math.Pi / 180
	h := math.Sin(df/2)*math.Sin(df/2) +
		math.Cos(f1)*math.Cos(f2)*math.Sin(dl/2)*math.Sin(dl/2)
	return 2 * R * math.Asin(math.Min(1, math.Sqrt(h)))
}

// Istatistik: iz ozeti. Hiz cihazdan GELMEDIGI icin ardisik noktalardan
// turetilir; cok kisa araliklarda GNSS gezinmesi hizi sismis gosterebilir,
// bu yuzden en az 1 metre yer degisimi olan araliklar hesaba katilir.
func (iz *Iz) Istatistik() IzIstatistik {
	ist := IzIstatistik{Nokta: len(iz.Noktalar)}
	if len(iz.Noktalar) == 0 {
		return ist
	}
	ilk, son := iz.Noktalar[0], iz.Noktalar[len(iz.Noktalar)-1]
	ist.Baslangic = ilk.Zaman.Format("2006-01-02 15:04:05")
	ist.Bitis = son.Zaman.Format("2006-01-02 15:04:05")
	ist.SureSn = son.Zaman.Sub(ilk.Zaman).Seconds()

	enAzEn, enCokEn := ilk.Enlem, ilk.Enlem
	enAzBoy, enCokBoy := ilk.Boylam, ilk.Boylam
	ilkYuk := true
	for i, n := range iz.Noktalar {
		enAzEn = math.Min(enAzEn, n.Enlem)
		enCokEn = math.Max(enCokEn, n.Enlem)
		enAzBoy = math.Min(enAzBoy, n.Boylam)
		enCokBoy = math.Max(enCokBoy, n.Boylam)
		if n.YukVar {
			if ilkYuk {
				ist.YukEnAz, ist.YukEnCok, ist.YukVar, ilkYuk = n.Yukseklik, n.Yukseklik, true, false
			} else {
				ist.YukEnAz = math.Min(ist.YukEnAz, n.Yukseklik)
				ist.YukEnCok = math.Max(ist.YukEnCok, n.Yukseklik)
			}
		}
		if i == 0 {
			continue
		}
		onceki := iz.Noktalar[i-1]
		// Iki fix arasi 1.5 saniyeden uzunsa orada konum yoktu (uydu
		// gorunmedi ya da baglanti koptu): bosluk sayilir.
		if ara := n.Zaman.Sub(onceki.Zaman).Seconds(); ara > 1.5 {
			ist.Bosluk++
			ist.ToplamBoslukSn += ara
			if ara > ist.EnUzunBoslukSn {
				ist.EnUzunBoslukSn = ara
			}
		}
		d := mesafe(onceki, n)
		ist.UzunlukM += d
		if d > ist.EnBuyukAdimM {
			ist.EnBuyukAdimM = d
		}
		dt := n.Zaman.Sub(onceki.Zaman).Seconds()
		if dt > 0 && d >= 1 {
			if kmh := d / dt * 3.6; kmh > ist.EnHizKmh {
				ist.EnHizKmh = kmh
			}
		}
	}
	if ist.SureSn > 0 {
		ist.OrtHizKmh = ist.UzunlukM / ist.SureSn * 3.6
	}
	ist.NetMesafeM = mesafe(ilk, son)

	// En yuksek hiz iki bicimde hesaplanir:
	//
	//   EnHizKmh     — ardisik iki nokta arasi. TEK bir kotu fix bunu
	//                  sisirir: olculen gercek bir izde, cogu zaman duran
	//                  bir cihazda 12 m'lik tek sicrama 45 km/h gosterdi.
	//   EnHiz5snKmh  — en az 5 saniyelik pencere uzerinden yer degistirme.
	//                  Tek sicrama burada seyreldigi icin arayuzde bu
	//                  gosterilir; ham deger de JSON'da durur.
	//
	// Iz ve GPX'e DOKUNULMAZ: hicbir nokta silinmez ya da duzeltilmez,
	// yalnizca istatistik dayanikli hesaplanir.
	j := 0
	for i := 1; i < len(iz.Noktalar); i++ {
		for j+1 < i && iz.Noktalar[i].Zaman.Sub(iz.Noktalar[j+1].Zaman) >= 5*time.Second {
			j++
		}
		dt := iz.Noktalar[i].Zaman.Sub(iz.Noktalar[j].Zaman).Seconds()
		if dt < 5 {
			continue
		}
		if kmh := mesafe(iz.Noktalar[j], iz.Noktalar[i]) / dt * 3.6; kmh > ist.EnHiz5snKmh {
			ist.EnHiz5snKmh = kmh
		}
	}
	ist.EnlemOrta = (enAzEn + enCokEn) / 2
	ist.BoylamOrta = (enAzBoy + enCokBoy) / 2
	ist.SabitMi = (enCokEn-enAzEn) < 1e-6 && (enCokBoy-enAzBoy) < 1e-6
	return ist
}

// Cevap: arayuzun cizdigi veri. Cok uzun izler seyreltilir (cizimde fark
// etmez, tarayiciyi bosuna yormaz).
func (iz *Iz) Cevap() IzCevap {
	const enFazlaNokta = 20000
	adim := 1
	if len(iz.Noktalar) > enFazlaNokta {
		adim = len(iz.Noktalar)/enFazlaNokta + 1
	}
	c := IzCevap{Ad: iz.Ad, CihazID: iz.CihazID, Istatistik: iz.Istatistik()}
	ekle := func(n IzNoktasi) {
		yuk := 0.0
		if n.YukVar {
			yuk = n.Yukseklik
		}
		c.Noktalar = append(c.Noktalar, [4]float64{
			float64(n.Zaman.UnixMilli()), n.Enlem, n.Boylam, yuk,
		})
	}
	sonIndeks := len(iz.Noktalar) - 1
	eklenenSon := -1
	for i := 0; i < len(iz.Noktalar); i += adim {
		ekle(iz.Noktalar[i])
		eklenenSon = i
	}
	// Son nokta her zaman bulunsun — ama seyreltme zaten ona denk geldiyse
	// iki kez eklenmesin (izin sonunda sifir uzunlukta bir parca olusurdu).
	if eklenenSon != sonIndeks {
		ekle(iz.Noktalar[sonIndeks])
	}
	return c
}

// GPX: GPX 1.1 belgesi. Zaman damgalari UTC'dir (GPX kurali).
func (iz *Iz) GPX() string {
	var b strings.Builder
	ist := iz.Istatistik()
	b.WriteString(`<?xml version="1.0" encoding="UTF-8"?>` + "\n")
	b.WriteString(`<gpx version="1.1" creator="ZOGLAB-HWS1000-Panel" ` +
		`xmlns="http://www.topografix.com/GPX/1/1">` + "\n")
	b.WriteString("  <metadata>\n")
	b.WriteString("    <name>" + xmlKacir(iz.Ad) + "</name>\n")
	b.WriteString("    <desc>" + xmlKacir(fmt.Sprintf(
		"ZOGLAB HWS1000 (%s) GNSS izi, saniyede bir nokta. Yukseklik (ele) "+
			"cihazin BAROMETRIK yuksekligidir, GNSS yuksekligi degildir. "+
			"Zaman damgasi bilgisayar saatinden UTC'ye cevrilmistir. "+
			"Nokta: %d, uzunluk: %.0f m.",
		iz.CihazID, ist.Nokta, ist.UzunlukM)) + "</desc>\n")
	if len(iz.Noktalar) > 0 {
		b.WriteString("    <time>" + iz.Noktalar[0].Zaman.UTC().Format(time.RFC3339) + "</time>\n")
	}
	b.WriteString("  </metadata>\n")
	b.WriteString("  <trk>\n    <name>" + xmlKacir(iz.Ad) + "</name>\n    <trkseg>\n")
	for _, n := range iz.Noktalar {
		b.WriteString(fmt.Sprintf("      <trkpt lat=\"%.7f\" lon=\"%.7f\">\n", n.Enlem, n.Boylam))
		if n.YukVar {
			b.WriteString(fmt.Sprintf("        <ele>%.1f</ele>\n", n.Yukseklik))
		}
		b.WriteString("        <time>" + n.Zaman.UTC().Format(time.RFC3339) + "</time>\n")
		b.WriteString("      </trkpt>\n")
	}
	b.WriteString("    </trkseg>\n  </trk>\n</gpx>\n")
	return b.String()
}

// GeoJSON: tek LineString. coordTimes alani (Leaflet/Mapbox gelenegi) her
// noktanin zamanini tasir; GeoJSON'un kendisinde nokta basina zaman yoktur.
func (iz *Iz) GeoJSON() string {
	ist := iz.Istatistik()
	koor := make([][]float64, 0, len(iz.Noktalar))
	zamanlar := make([]string, 0, len(iz.Noktalar))
	for _, n := range iz.Noktalar {
		if n.YukVar {
			koor = append(koor, []float64{n.Boylam, n.Enlem, n.Yukseklik})
		} else {
			koor = append(koor, []float64{n.Boylam, n.Enlem})
		}
		zamanlar = append(zamanlar, n.Zaman.UTC().Format(time.RFC3339))
	}
	belge := map[string]any{
		"type": "FeatureCollection",
		"features": []any{map[string]any{
			"type": "Feature",
			"properties": map[string]any{
				"ad":              iz.Ad,
				"cihaz":           iz.CihazID,
				"nokta":           ist.Nokta,
				"baslangic":       ist.Baslangic,
				"bitis":           ist.Bitis,
				"uzunluk_m":       math.Round(ist.UzunlukM*10) / 10,
				"net_mesafe_m":    math.Round(ist.NetMesafeM*10) / 10,
				"ort_hiz_kmh":     math.Round(ist.OrtHizKmh*10) / 10,
				"en_hiz_5sn_kmh":  math.Round(ist.EnHiz5snKmh*10) / 10,
				"en_buyuk_adim_m": math.Round(ist.EnBuyukAdimM*10) / 10,
				"not": "Yukseklik barometriktir (GNSS yuksekligi degil); " +
					"zaman damgalari UTC.",
				"coordTimes": zamanlar,
			},
			"geometry": map[string]any{"type": "LineString", "coordinates": koor},
		}},
	}
	govde, err := json.MarshalIndent(belge, "", "  ")
	if err != nil {
		return "{}"
	}
	return string(govde) + "\n"
}

func xmlKacir(s string) string {
	s = strings.ReplaceAll(s, "&", "&amp;")
	s = strings.ReplaceAll(s, "<", "&lt;")
	s = strings.ReplaceAll(s, ">", "&gt;")
	s = strings.ReplaceAll(s, "\"", "&quot;")
	return s
}
