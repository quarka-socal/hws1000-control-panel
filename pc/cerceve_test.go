package main

import (
	"math"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

// Kilavuz Bolum 5'teki ornek mesaj (bosluklar/satir sonlari kaldirilmis
// haliyle). "id" degerinin TIRNAKSIZ olduguna dikkat: cercevenin tamami
// gecerli JSON degildir.
const ornekCerceve = `{"id":HWS1000S202006300001,"params":{"T":22.3,"RH":52.2,"AP":1016.7,` +
	`"WS":0.0,"WD":0,"LIGHT":295,"UV":0.0,"ALT":-8.4,"CDP":12.0,"HUMI":10.4,` +
	`"IRT":22.5,"MAG":200.0,"U_T":0,"U_RH":0,"U_P":0,"U_S":0,"U_I":0,` +
	`"hQNH":0.0,"hQFE":0.0,"LONGI":0.000000,"LATI":0.000000,"BAT":55,` +
	`"RTC":"2021-04-14 11:44:13"},"method":"thing.event.property.post"}` + "\r\n"

// BLE bildirimi en cok 20 bayt tasir; cerceve parca parca gelir. Cozumleyici
// parcalari birlestirip tek olcum uretmelidir.
func TestJsonCercevesiParcaParca(t *testing.T) {
	c := NewCozumleyici("ble")
	var olcumler []*Olcum
	for i := 0; i < len(ornekCerceve); i += 20 {
		son := i + 20
		if son > len(ornekCerceve) {
			son = len(ornekCerceve)
		}
		olcumler = append(olcumler, c.Ekle([]byte(ornekCerceve[i:son]), time.Now())...)
	}
	if len(olcumler) != 1 {
		t.Fatalf("1 olcum bekleniyordu, %d geldi", len(olcumler))
	}
	o := olcumler[0]
	bekle := map[string]string{
		"T": "22.3", "RH": "52.2", "AP": "1016.7", "WS": "0.0", "WD": "0",
		"LIGHT": "295", "UV": "0.0", "ALT": "-8.4", "CDP": "12.0", "HUMI": "10.4",
		"IRT": "22.5", "MAG": "200.0", "BAT": "55", "HQNH": "0.0", "HQFE": "0.0",
		"LONGI": "0.000000", "LATI": "0.000000", "RTC": "2021-04-14 11:44:13",
	}
	for k, v := range bekle {
		if o.Deger[k] != v {
			t.Errorf("%s: %q bekleniyordu, %q geldi", k, v, o.Deger[k])
		}
	}
	if o.CihazID != "HWS1000S202006300001" {
		t.Errorf("cihaz kimligi: %q", o.CihazID)
	}
	if o.Kaynak != "ble" {
		t.Errorf("kaynak: %q", o.Kaynak)
	}
}

// Degerler cihazin yazdigi METIN olarak kalmalidir: "22.30" yuvarlanmaz,
// "0.0" sifira dusurulmez, "1016.70" ondaligini kaybetmez.
func TestDegerMetniDegismez(t *testing.T) {
	c := NewCozumleyici("usb")
	ham := `{"id":X,"params":{"T":22.30,"RH":52.20,"AP":1016.70,"WD":000}` +
		`,"method":"thing.event.property.post"}` + "\r\n"
	olcumler := c.Ekle([]byte(ham), time.Now())
	if len(olcumler) != 1 {
		t.Fatalf("1 olcum bekleniyordu, %d geldi", len(olcumler))
	}
	for k, v := range map[string]string{"T": "22.30", "RH": "52.20", "AP": "1016.70", "WD": "000"} {
		if olcumler[0].Deger[k] != v {
			t.Errorf("%s: %q bekleniyordu, %q geldi", k, v, olcumler[0].Deger[k])
		}
	}
}

// Ard arda gelen iki cerceve tek bildirimde gelebilir; ikisi de okunmalidir.
func TestArkaArkayaIkiCerceve(t *testing.T) {
	c := NewCozumleyici("ble")
	olcumler := c.Ekle([]byte(ornekCerceve+ornekCerceve), time.Now())
	if len(olcumler) != 2 {
		t.Fatalf("2 olcum bekleniyordu, %d geldi", len(olcumler))
	}
}

// Bozuk/yarim cerceveden sonra gelen saglam cerceve okunabilmelidir
// (Android surumu bu durumda tamponu bosaltip veriyi kaybediyor).
func TestBozukCercevedenSonraToparlanir(t *testing.T) {
	c := NewCozumleyici("ble")
	c.Ekle([]byte(`{"id":X,"params":{"T":1.0,"RH":`), time.Now())
	olcumler := c.Ekle([]byte(ornekCerceve), time.Now())
	if len(olcumler) == 0 {
		t.Fatal("saglam cerceve okunamadi")
	}
	if olcumler[len(olcumler)-1].Deger["T"] != "22.3" {
		t.Errorf("T: %q", olcumler[len(olcumler)-1].Deger["T"])
	}
}

// Cerceve sonundaki "{" cozumleyiciyi cokertmemelidir. (Android surumunde
// ayni durum StringIndexOutOfBoundsException ureten tarama dongusune
// girer: MainActivity$2.onReceive, charAt(i+1)/charAt(i+2).)
func TestSondaAcikParantezCokmez(t *testing.T) {
	c := NewCozumleyici("ble")
	olcumler := c.Ekle([]byte(ornekCerceve+`{`), time.Now())
	if len(olcumler) != 1 {
		t.Fatalf("1 olcum bekleniyordu, %d geldi", len(olcumler))
	}
	// Sonraki cerceve yine okunabilmelidir.
	olcumler = c.Ekle([]byte(strings.TrimPrefix(ornekCerceve, "{")), time.Now())
	if len(olcumler) != 1 {
		t.Fatalf("ikinci cerceve okunamadi (%d olcum)", len(olcumler))
	}
}

// HWS3000 ailesinin sabit genislikli ASCII cercevesi (DataUtil araliklari).
func TestAsciiCercevesi(t *testing.T) {
	// 1-6 sicaklik, 6-11 bagil nem, 11-15 ruzgar hizi, 15-18 yon,
	// 18-23 pusula, 23-29 basinc, 29-36 yagis, 36-40 pil gerilimi
	cerceve := "$+22.3" + "052.2" + "00.0" + "000" + "200.0" + "1016.7" + "0000.00" + "4.05" + "%\r\n"
	c := NewCozumleyici("usb")
	olcumler := c.Ekle([]byte(cerceve), time.Now())
	if len(olcumler) != 1 {
		t.Fatalf("1 olcum bekleniyordu, %d geldi", len(olcumler))
	}
	o := olcumler[0]
	for k, v := range map[string]string{
		"T": "+22.3", "RH": "052.2", "WS": "00.0", "WD": "000",
		"MAG": "200.0", "AP": "1016.7", "RAIN": "0000.00", "BATV": "4.05",
	} {
		if o.Deger[k] != v {
			t.Errorf("%s: %q bekleniyordu, %q geldi", k, v, o.Deger[k])
		}
	}
}

// Bir alan "/" ile dolu gelirse (cihaz o olcuyu bildirmiyor) deger hic
// yazilmaz; panelde "---" gorunur.
func TestAsciiEksikAlan(t *testing.T) {
	cerceve := "$+22.3" + "/////" + "00.0" + "000" + "200.0" + "1016.7" + "///////" + "4.05" + "%\r\n"
	c := NewCozumleyici("usb")
	olcumler := c.Ekle([]byte(cerceve), time.Now())
	if len(olcumler) != 1 {
		t.Fatalf("1 olcum bekleniyordu, %d geldi", len(olcumler))
	}
	if _, var1 := olcumler[0].Deger["RH"]; var1 {
		t.Error("RH gelmemeliydi")
	}
	if _, var2 := olcumler[0].Deger["RAIN"]; var2 {
		t.Error("RAIN gelmemeliydi")
	}
}

// Birim etiketi cihazin bildirdigi koda gore yazilir: U_T=1 ise sicaklik
// Fahrenheit, U_P=4 ise basinc Pa'dir. (Android surumu etiketi sabit yazar.)
func TestBirimKodlari(t *testing.T) {
	o := &Olcum{Deger: map[string]string{"U_T": "1", "U_P": "4", "U_S": "1", "U_I": "2", "U_RH": "3"}}
	kontrol := map[string]string{"T": "℉", "AP": "Pa", "WS": "km/h", "UV": "µW/cm²", "RH": "g/m³"}
	for _, a := range alanListesi(o) {
		if bekle, ok := kontrol[a.Anahtar]; ok && a.Birim != bekle {
			t.Errorf("%s birimi: %q bekleniyordu, %q geldi", a.Anahtar, bekle, a.Birim)
		}
	}
	// Kod gelmezse kilavuzdaki varsayilan birim kullanilir.
	for _, a := range alanListesi(&Olcum{Deger: map[string]string{}}) {
		if a.Anahtar == "T" && a.Birim != "℃" {
			t.Errorf("varsayilan sicaklik birimi: %q", a.Birim)
		}
		if a.Anahtar == "AP" && a.Birim != "hPa" {
			t.Errorf("varsayilan basinc birimi: %q", a.Birim)
		}
	}
}

// Cihaz, kilavuzda sayilmayan bir alan gonderirse (orn. GNSS hizi, yonu,
// uydu sayisi — bunlar cihaz ekraninda var, cerceve belgesinde yok) hicbiri
// dusurulmemelidir: olcumde yer alir, kayitta diger_alanlar kolonuna yazilir.
func TestTanimsizAlanlarKorunur(t *testing.T) {
	ham := `{"id":"HWS1000P1","params":{"T":22.3,"LATI":39.925533,"LONGI":32.866287,` +
		`"ALT":850.2,"SOG":2.9,"COG":63.0,"SAT":12,"RTC":"2026-11-12 10:00:00"}` +
		`,"method":"thing.event.property.post"}` + "\r\n"
	olcumler := NewCozumleyici("ble").Ekle([]byte(ham), time.Now())
	if len(olcumler) != 1 {
		t.Fatalf("1 olcum bekleniyordu, %d geldi", len(olcumler))
	}
	o := olcumler[0]

	// Bilinen alanlar kendi kolonlarinda kalir.
	for k, v := range map[string]string{
		"T": "22.3", "LATI": "39.925533", "LONGI": "32.866287", "ALT": "850.2",
	} {
		if o.Deger[k] != v {
			t.Errorf("%s: %q bekleniyordu, %q geldi", k, v, o.Deger[k])
		}
	}
	// Tanimsiz olanlar ek alan sayilir (U_* gibi yapi alanlari sayilmaz).
	ek := EkAlanlar(o)
	if len(ek) != 3 {
		t.Fatalf("3 ek alan bekleniyordu, %d geldi: %v", len(ek), ek)
	}
	metin := EkAlanMetni(o)
	for _, bekle := range []string{"COG=63.0", "SAT=12", "SOG=2.9"} {
		if !strings.Contains(metin, bekle) {
			t.Errorf("ek alan metninde %q yok: %q", bekle, metin)
		}
	}
	if BilinenAnahtar("SOG") || !BilinenAnahtar("LATI") || !BilinenAnahtar("U_T") {
		t.Error("BilinenAnahtar ayrimi hatali")
	}
}

// GNSS kaydi: konum alanlari ve cihazin ek alanlari ayni satira yazilmalidir.
func TestGnssSatiriEkAlanlariYazar(t *testing.T) {
	dizin := t.TempDir()
	g := NewGnssKayit(dizin)
	ad, err := g.Baslat()
	if err != nil {
		t.Fatalf("GNSS kaydi acilamadi: %v", err)
	}
	o := &Olcum{
		CihazID: "HWS1000P1",
		Deger: map[string]string{
			"LATI": "39.925533", "LONGI": "32.866287", "ALT": "850.2",
			"RTC": "2026-11-12 10:00:00", "SOG": "2.9", "SAT": "12",
		},
	}
	g.Yaz(o, time.Date(2026, 11, 12, 10, 0, 0, 0, time.Local), 400*time.Millisecond)
	g.Durdur()

	govde, err := os.ReadFile(filepath.Join(dizin, ad+".csv"))
	if err != nil {
		t.Fatalf("dosya okunamadi: %v", err)
	}
	satirlar := strings.Split(strings.TrimSpace(string(govde)), "\n")
	if len(satirlar) != 2 {
		t.Fatalf("baslik + 1 satir bekleniyordu, %d satir geldi", len(satirlar))
	}
	if !strings.HasPrefix(satirlar[0], "tarih_saat,cihaz_id,enlem,boylam,yukseklik,cihaz_saati,cerceve_yasi_sn,bosluk_sn") {
		t.Errorf("baslik beklenmedik: %q", satirlar[0])
	}
	// Bosluk CSV'de tirnak gerektirmez; yalnizca virgul/tirnak/satir sonu
	// iceren hucreler tirnaklanir (bkz. csvKacir). Ilk satirda bosluk_sn
	// bostur (oncesinde satir yok).
	bekle := `2026-11-12 10:00:00,HWS1000P1,39.925533,32.866287,850.2,` +
		`2026-11-12 10:00:00,0.4,,SAT=12; SOG=2.9`
	if satirlar[1] != bekle {
		t.Errorf("satir beklenmedik:\n  geldi : %q\n  bekle : %q", satirlar[1], bekle)
	}
}

// Yarimkure harfi yalnizca basta/sonda aranmalidir: ortadaki harfleri silen
// bir ayiklama, bilimsel gosterimi ("1.5E2") sessizce bozar.
func TestIzKoordinatBicimleri(t *testing.T) {
	gecerli := map[string]float64{
		"N41.008240": 41.008240,
		"E28.978359": 28.978359,
		"S33.9":      -33.9,
		"W18.42":     -18.42,
		"41.008240N": 41.008240,
		"-12.5":      -12.5,
		" N 40.5 ":   40.5,
		"0":          0,
	}
	for metin, bekle := range gecerli {
		v, ok := izKoordinat(metin)
		if !ok {
			t.Errorf("%q okunamadi", metin)
			continue
		}
		if math.Abs(v-bekle) > 1e-9 {
			t.Errorf("%q: %v bekleniyordu, %v geldi", metin, bekle, v)
		}
	}
	// Bilimsel gosterim bozulmadan okunmali.
	if v, ok := izKoordinat("1.5E2"); !ok || math.Abs(v-150) > 1e-9 {
		t.Errorf("1.5E2: 150 bekleniyordu, %v (ok=%v) geldi", v, ok)
	}
	// Gecersizler reddedilmeli (bos hucre, bozuk metin, aralik disi).
	for _, metin := range []string{"", "   ", "abc", "N", "999", "N200.5", "4 0.5"} {
		if v, ok := izKoordinat(metin); ok {
			t.Errorf("%q gecersiz sayilmaliydi, %v dondu", metin, v)
		}
	}
}

// Seyreltme son noktayi iki kez eklememeli (izin sonunda sifir uzunlukta
// parca olusurdu) ve her zaman son noktayi icermeli.
func TestIzSeyreltmeSonNokta(t *testing.T) {
	yap := func(adet int) *Iz {
		iz := &Iz{Ad: "deneme"}
		t0 := time.Date(2026, 11, 12, 10, 0, 0, 0, time.Local)
		for i := 0; i < adet; i++ {
			iz.Noktalar = append(iz.Noktalar, IzNoktasi{
				Zaman:  t0.Add(time.Duration(i) * time.Second),
				Enlem:  40 + float64(i)*1e-5,
				Boylam: 29,
			})
		}
		return iz
	}
	for _, adet := range []int{1, 2, 1000, 20001, 40003} {
		c := yap(adet).Cevap()
		n := len(c.Noktalar)
		if n < 2 && adet > 1 {
			t.Errorf("%d nokta: cok az nokta dondu (%d)", adet, n)
		}
		if n >= 2 {
			son := c.Noktalar[n-1]
			oncekiSon := c.Noktalar[n-2]
			if son == oncekiSon {
				t.Errorf("%d nokta: son nokta iki kez eklenmis", adet)
			}
		}
		bekle := yap(adet).Noktalar[adet-1]
		if c.Noktalar[n-1][1] != bekle.Enlem {
			t.Errorf("%d nokta: son nokta ize girmemis", adet)
		}
		if n > 20002 {
			t.Errorf("%d nokta: seyreltme calismamis (%d nokta dondu)", adet, n)
		}
	}
}

// Uydu gorunmuyorsa SATIR YAZILMAMALI: cihaz LATI/LONGI gondermedigi (ya da
// 0.000000 gonderdigi) surece ize bosluk birakilir. Konum geri gelince
// yazilan satir, aradaki bosluğu "bosluk_sn" kolonunda bildirir.
func TestGnssKonumYoksaSatirYazilmaz(t *testing.T) {
	dizin := t.TempDir()
	g := NewGnssKayit(dizin)
	ad, err := g.Baslat()
	if err != nil {
		t.Fatalf("kayit acilamadi: %v", err)
	}
	t0 := time.Date(2026, 11, 12, 10, 0, 0, 0, time.Local)
	konumlu := func(en, boy string) *Olcum {
		return &Olcum{CihazID: "HWS1000P1", Deger: map[string]string{
			"LATI": en, "LONGI": boy, "ALT": "100.0", "RTC": "2026-11-12 10:00:00"}}
	}
	// 1) Gecerli fix -> yazilir
	if !g.Yaz(konumlu("N40.1", "E29.1"), t0, 500*time.Millisecond) {
		t.Error("gecerli konum yazilmadi")
	}
	// 2) Alanlar hic yok (uydu gorunmuyor) -> yazilmaz
	bos := &Olcum{CihazID: "HWS1000P1", Deger: map[string]string{"ALT": "100.0"}}
	for i := 1; i <= 30; i++ {
		if g.Yaz(bos, t0.Add(time.Duration(i)*time.Second), 500*time.Millisecond) {
			t.Fatal("konumsuz olcum yazildi")
		}
	}
	// 3) 0.000000 / 0.000000 (fix yok) -> yazilmaz
	if g.Yaz(konumlu("N0.000000", "E0.000000"), t0.Add(31*time.Second), 0) {
		t.Error("sifir konum yazildi")
	}
	// 4) Konum geri geldi -> yazilir, bosluk bildirilir
	if !g.Yaz(konumlu("N40.2", "E29.2"), t0.Add(32*time.Second), 500*time.Millisecond) {
		t.Error("konum geri geldiginde yazilmadi")
	}
	g.Durdur()

	govde, err := os.ReadFile(filepath.Join(dizin, ad+".csv"))
	if err != nil {
		t.Fatalf("dosya okunamadi: %v", err)
	}
	satirlar := strings.Split(strings.TrimSpace(string(govde)), "\n")
	if len(satirlar) != 3 { // baslik + 2 fix
		t.Fatalf("baslik + 2 satir bekleniyordu, %d satir: %q", len(satirlar), satirlar)
	}
	kolon := strings.Split(satirlar[0], ",")
	boslukSutun := -1
	for i, k := range kolon {
		if k == "bosluk_sn" {
			boslukSutun = i
		}
	}
	if boslukSutun < 0 {
		t.Fatal("bosluk_sn kolonu yok")
	}
	ilk := strings.Split(satirlar[1], ",")
	son := strings.Split(satirlar[2], ",")
	if ilk[boslukSutun] != "" {
		t.Errorf("ilk satirda bosluk_sn bos olmaliydi: %q", ilk[boslukSutun])
	}
	if son[boslukSutun] != "32.0" {
		t.Errorf("bosluk_sn 32.0 bekleniyordu, %q geldi", son[boslukSutun])
	}
	if adet, enUzun := g.Bosluklar(); adet != 1 || enUzun != 32 {
		t.Errorf("bosluk sayaci: 1/32 bekleniyordu, %d/%v geldi", adet, enUzun)
	}
}

// KonumVar: hangi degerler "fix yok" sayilir.
func TestKonumVarAyrimi(t *testing.T) {
	yap := func(en, boy string) *Olcum {
		d := map[string]string{}
		if en != "" {
			d["LATI"] = en
		}
		if boy != "" {
			d["LONGI"] = boy
		}
		return &Olcum{Deger: d}
	}
	if !KonumVar(yap("N41.008240", "E28.978359")) {
		t.Error("gecerli konum reddedildi")
	}
	for _, c := range [][2]string{
		{"", ""}, {"N40.1", ""}, {"", "E29.1"}, {"  ", "  "},
		{"0.000000", "0.000000"}, {"N0.000000", "E0.000000"}, {"abc", "def"},
	} {
		if KonumVar(yap(c[0], c[1])) {
			t.Errorf("%q/%q konum sayilmamaliydi", c[0], c[1])
		}
	}
	if KonumVar(nil) {
		t.Error("nil olcum konum sayildi")
	}
}

// Eski bicimli bir dosya surdurulurken onun KENDI basligi kullanilmali:
// yoksa satirlar basliktan uzun olur ve dosya bozulur. (Bugune kadar yazilan
// kayitlarda bosluk_sn kolonu yok.)
func TestGnssEskiBicimliDosyayiSurdurur(t *testing.T) {
	dizin := t.TempDir()
	eskiBaslik := "tarih_saat,cihaz_id,enlem,boylam,yukseklik,cihaz_saati,cerceve_yasi_sn,diger_alanlar\n"
	eskiSatir := "2026-11-12 09:59:59,HWS1000P1,N40.1,E29.1,100.0,2026-11-12 09:59:59,0.5,\n"
	yol := filepath.Join(dizin, "gnss_eski.csv")
	if err := os.WriteFile(yol, []byte(eskiBaslik+eskiSatir), 0o644); err != nil {
		t.Fatal(err)
	}
	g := NewGnssKayit(dizin)
	if _, err := g.Surdur("gnss_eski"); err != nil {
		t.Fatalf("surdurulemedi: %v", err)
	}
	o := &Olcum{CihazID: "HWS1000P1", Deger: map[string]string{
		"LATI": "N40.2", "LONGI": "E29.2", "ALT": "101.0", "RTC": "2026-11-12 10:00:09"}}
	if !g.Yaz(o, time.Date(2026, 11, 12, 10, 0, 9, 0, time.Local), 500*time.Millisecond) {
		t.Fatal("satir yazilmadi")
	}
	g.Durdur()

	govde, _ := os.ReadFile(yol)
	satirlar := strings.Split(strings.TrimSpace(string(govde)), "\n")
	if len(satirlar) != 3 {
		t.Fatalf("3 satir bekleniyordu, %d geldi", len(satirlar))
	}
	basKolon := len(strings.Split(satirlar[0], ","))
	for i, satir := range satirlar[1:] {
		if n := len(strings.Split(satir, ",")); n != basKolon {
			t.Errorf("%d. satirda %d hucre var, baslikta %d", i+1, n, basKolon)
		}
	}
	// Eski dosyada bosluk_sn kolonu olmadigi icin 10 saniyelik bosluk
	// dosyaya yazilamaz; yine de sayac bunu bilmeli (arayuzde gorunur).
	if adet, enUzun := g.Bosluklar(); adet != 1 || enUzun != 10 {
		t.Errorf("bosluk sayaci 1/10 bekleniyordu, %d/%v geldi", adet, enUzun)
	}
}
