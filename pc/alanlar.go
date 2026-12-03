package main

import (
	"sort"
	"strings"
)

// Olcum alanlari ve birimleri (HWS1000 Kullanim Kilavuzu, Bolum 5).
//
// Cihaz degerleri KENDI ayar birimiyle gonderir ve cercevede hangi birimi
// kullandigini U_* alanlariyla bildirir. Bu yuzden deger hic degistirilmez,
// yalnizca BIRIM ETIKETI cihazin bildirdigi koda gore yazilir. (Android
// surumu birim etiketini sabit yazar; cihazin birimi degistirilmisse orada
// yanlis etiket gorunur.)

type Alan struct {
	Anahtar string // cercevedeki anahtar
	Ad      string // panelde gorunen ad
	Kisa    string // grafik/CSV basligi
	Birim   string // sabit birim ("" ise birimKodu'ndan okunur)
	Kod     string // U_T / U_RH / U_P / U_S / U_I
	Panelde bool   // ana panelde kutu olarak gorunur mu
	Grafik  bool   // grafikte secilebilir mi
}

var ALANLAR = []Alan{
	{Anahtar: "T", Ad: "Sıcaklık", Kisa: "Sıcaklık", Kod: "U_T", Panelde: true, Grafik: true},
	{Anahtar: "RH", Ad: "Bağıl nem", Kisa: "Bağıl nem", Kod: "U_RH", Panelde: true, Grafik: true},
	{Anahtar: "CDP", Ad: "Çiy noktası", Kisa: "Çiy nok.", Kod: "U_T", Panelde: true, Grafik: true},
	{Anahtar: "HUMI", Ad: "Mutlak nem", Kisa: "Mutlak nem", Birim: "g/m³", Panelde: true, Grafik: true},
	{Anahtar: "AP", Ad: "Hava basıncı", Kisa: "Basınç", Kod: "U_P", Panelde: true, Grafik: true},
	{Anahtar: "WS", Ad: "Rüzgâr hızı", Kisa: "Rüzgâr hızı", Kod: "U_S", Panelde: true, Grafik: true},
	{Anahtar: "WD", Ad: "Rüzgâr yönü", Kisa: "Rüzgâr yönü", Birim: "°", Panelde: true, Grafik: true},
	{Anahtar: "LIGHT", Ad: "Işık şiddeti", Kisa: "Işık", Birim: "Lux", Panelde: true, Grafik: true},
	{Anahtar: "UV", Ad: "Morötesi", Kisa: "Morötesi", Kod: "U_I", Panelde: true, Grafik: true},
	{Anahtar: "IRT", Ad: "Kızılötesi sıcaklık", Kisa: "Kızılötesi", Kod: "U_T", Panelde: true, Grafik: true},
	{Anahtar: "MAG", Ad: "Pusula", Kisa: "Pusula", Birim: "°", Panelde: true, Grafik: true},
	{Anahtar: "ALT", Ad: "Yükseklik", Kisa: "Yükseklik", Birim: "m", Panelde: true, Grafik: true},
	{Anahtar: "RAIN", Ad: "Yağış", Kisa: "Yağış", Birim: "mm", Panelde: false, Grafik: true},
	{Anahtar: "BAT", Ad: "Pil", Kisa: "Pil", Birim: "%", Panelde: true, Grafik: true},
	{Anahtar: "BATV", Ad: "Pil gerilimi", Kisa: "Pil gerilimi", Birim: "V", Panelde: false, Grafik: true},
	{Anahtar: "HQNH", Ad: "QNH referans yüksekliği", Kisa: "hQNH", Birim: "m", Panelde: false, Grafik: false},
	{Anahtar: "HQFE", Ad: "QFE referans yüksekliği", Kisa: "hQFE", Birim: "m", Panelde: false, Grafik: false},
	{Anahtar: "LATI", Ad: "Enlem", Kisa: "Enlem", Birim: "°", Panelde: false, Grafik: false},
	{Anahtar: "LONGI", Ad: "Boylam", Kisa: "Boylam", Birim: "°", Panelde: false, Grafik: false},
	{Anahtar: "RTC", Ad: "Cihaz saati", Kisa: "Cihaz saati", Panelde: false, Grafik: false},
}

// Birim kodlari (Kilavuz Bolum 5, [U_T]...[U_I] satirlari).
var birimKodlari = map[string][]string{
	"U_T":  {"℃", "℉"},
	"U_RH": {"%RH", "℃dp", "℉dp", "g/m³"},
	"U_P":  {"hPa", "mbar", "bar", "psi", "Pa", "kPa", "mmHg", "inHg", "mmH2O", "inH2O", "atm", "torr"},
	"U_S":  {"m/s", "km/h", "ft/s", "mph", "knot"},
	"U_I":  {"W/m²", "mW/cm²", "µW/cm²"},
}

// AlanBilgi: arayuze gonderilen alan tanimi (birim o anki cerceveye gore).
type AlanBilgi struct {
	Anahtar string `json:"anahtar"`
	Ad      string `json:"ad"`
	Kisa    string `json:"kisa"`
	Birim   string `json:"birim"`
	Panelde bool   `json:"panelde"`
	Grafik  bool   `json:"grafik"`
	Var     bool   `json:"var"` // bu alan son cercevede geldi mi
}

// alanBirimi: cihazin bildirdigi birim kodu varsa onun etiketi, yoksa
// kilavuzdaki varsayilan etiket.
func alanBirimi(a Alan, o *Olcum) string {
	if a.Birim != "" {
		return a.Birim
	}
	if a.Kod == "" {
		return ""
	}
	etiketler := birimKodlari[a.Kod]
	if o != nil {
		if m, ok := o.Deger[a.Kod]; ok {
			if i := kodSayisi(m); i >= 0 && i < len(etiketler) {
				return etiketler[i]
			}
		}
	}
	if len(etiketler) > 0 {
		return etiketler[0]
	}
	return ""
}

func kodSayisi(s string) int {
	s = strings.TrimSpace(s)
	n := 0
	if s == "" {
		return -1
	}
	for _, ch := range s {
		if ch < '0' || ch > '9' {
			return -1
		}
		n = n*10 + int(ch-'0')
	}
	return n
}

// alanListesi: arayuz icin alan tanimlari. Cihazin gondermedigi alanlar da
// listede kalir ("---" gosterilir), cunku donanim/yazilim surumune gore bazi
// alanlar hic gelmez (Kilavuz Bolum 5 notu).
func alanListesi(o *Olcum) []AlanBilgi {
	out := make([]AlanBilgi, 0, len(ALANLAR))
	for _, a := range ALANLAR {
		bilgi := AlanBilgi{
			Anahtar: a.Anahtar, Ad: a.Ad, Kisa: a.Kisa,
			Birim: alanBirimi(a, o), Panelde: a.Panelde, Grafik: a.Grafik,
		}
		if o != nil {
			_, bilgi.Var = o.Deger[a.Anahtar]
		}
		out = append(out, bilgi)
	}
	return out
}

// csvAnahtarlari: kayit dosyasindaki kolon sirasi. Sabittir: oturum
// ortasinda cihaz bir alani gondermeyi birakirsa kolonlar kaymaz.
func csvAnahtarlari() []string {
	out := make([]string, 0, len(ALANLAR))
	for _, a := range ALANLAR {
		out = append(out, a.Anahtar)
	}
	return out
}

// ---------------------------------------------------------------- ek alanlar

// Cerceve ustyapisina ait, olcum olmayan anahtarlar. Birim kodlari (U_*)
// etiketlerde kullanilir, ayri kolon olarak yazilmaz.
var yapiAnahtarlari = map[string]bool{
	"U_T": true, "U_RH": true, "U_P": true, "U_S": true, "U_I": true,
	"ID": true, "METHOD": true, "VERSION": true,
}

// BilinenAnahtar: anahtarin kendi kolonu var mi (ya da bilinen bir yapi
// alani mi).
func BilinenAnahtar(anahtar string) bool {
	if yapiAnahtarlari[anahtar] {
		return true
	}
	for _, a := range ALANLAR {
		if a.Anahtar == anahtar {
			return true
		}
	}
	return false
}

// EkAlan: cihazin gonderdigi ama bu programda tanimli kolonu olmayan alan.
//
// Kilavuz Bolum 5 cerceve alanlarini sayar ama "cihaza (donanim ve yazilim
// surumune) gore bazi icerikler bulunmayabilir" der; eklenen alanlardan hic
// soz etmez. Cihaz ekraninda ise kilavuzun 23. sayfasinda GNSS icin hiz
// (knots), yon (Course) ve uydu sayilari gorunur — bunlarin cerceveye girip
// girmedigi belgelenmemistir. Bu yuzden tanimadigimiz her anahtar OLDUGU GIBI
// saklanir: ne kayitta ne arayuzde sessizce dusurulur.
type EkAlan struct {
	Anahtar string `json:"anahtar"`
	Deger   string `json:"deger"`
}

// EkAlanlar: olcumdeki tanimsiz anahtarlar, anahtara gore sirali.
func EkAlanlar(o *Olcum) []EkAlan {
	if o == nil {
		return nil
	}
	out := []EkAlan{}
	for k, v := range o.Deger {
		if BilinenAnahtar(k) {
			continue
		}
		out = append(out, EkAlan{Anahtar: k, Deger: v})
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Anahtar < out[j].Anahtar })
	return out
}

// EkAlanMetni: kayit dosyasindaki tek hucre ("SOG=2.9; SAT=12"). Degerler
// cihazdan geldigi gibidir; hucre icindeki ayirici noktali virguldur.
func EkAlanMetni(o *Olcum) string {
	ek := EkAlanlar(o)
	if len(ek) == 0 {
		return ""
	}
	parcalar := make([]string, 0, len(ek))
	for _, e := range ek {
		parcalar = append(parcalar, e.Anahtar+"="+e.Deger)
	}
	return strings.Join(parcalar, "; ")
}
