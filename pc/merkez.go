package main

import (
	"encoding/json"
	"fmt"
	"math"
	"regexp"
	"strconv"
	"strings"
	"sync"
	"time"
)

// Merkez: BLE tasiyicisini, cozumleyiciyi, kaydi ve arayuzu birbirine
// baglayan tek nokta. Arayuz kapali olsa da burasi calismaya ve kaydetmeye
// devam eder.
//
// Program YALNIZCA Bluetooth (BLE) uzerinden calisir: HWS1000 FW 1.40 olcum
// cercevelerini yalnizca BLE baglantisina gonderiyor (USB'de yalnizca AT
// komutlari yanit veriyor, ayrintili olcum PROTOKOL.md Bolum 6'da).
const (
	gecmisSiniri = 20000 // grafikte tutulan en fazla olcum
	gunlukSiniri = 1000  // konsolda tutulan en fazla satir
)

// GunlukSatiri: konsol kaydi; her satir PC saatiyle damgalanir.
type GunlukSatiri struct {
	Saat string `json:"saat"`
	Text string `json:"text"`
	IsTx bool   `json:"tx"`
}

type Merkez struct {
	ble   *BleLink
	kayit *SessionRecorder
	gnss  *GnssKayit // saniyelik konum kaydi (olcum kaydindan bagimsiz)
	ayar  *Settings
	coz   *Cozumleyici

	mu         sync.Mutex
	son        *Olcum
	cerceveSay int
	sonCerceve time.Time
	cihazID    string
	cihazSaati string
	gunluk     []GunlukSatiri
	gecmisMS   []int64
	gecmisSeri map[string][]float64
	// gecmisBasamak / gecmisOzel: grafik balonunun degeri cihazin yazdigi
	// metinle ("51.70", "51.7" degil) gosterebilmesi icin (bkz. metinBasamagi).
	gecmisBasamak   map[string][]int8
	gecmisOzel      map[string]map[int]string
	gecmisKopuk     []bool           // bu olcumden once akis kesildi mi (grafik cizgiyi boler)
	gecmisSinir     int              // tutulan en fazla olcum (gecmisSiniri; testler kisaltir)
	kopukluk        KopuklukIzleyici // grafikteki kopukluklar (kayit dosyasina dokunmaz)
	sinyal          SinyalOlcer      // bagli baglantinin sinyal gucu (bkz. sinyal.go)
	cihazWifiKapali bool             // cihaz "@HF!AT+WIFI=DOWN" bildirdi; cerceve ya da UP gelince silinir (bkz. wifi.go)
	denemeBagli     bool             // yalnizca --deneme: arayuz "bagli" gorunumu
	denemeHedef     []BleHedef       // yalnizca --deneme: taramada gorunen cihazlar
	sonKayitAni     time.Time
	satir           string          // yarim kalan satir tamponu
	bayt            int64           // gelen toplam bayt
	sonBayt         time.Time       // son bayt ani
	sonDurum        Durum           // en son yayinlanan baglanti durumu
	sonKick         time.Time       // akis baslatma komutunun son yazildigi an
	gorulenEk       map[string]bool // daha once gunluge yazilmis tanimsiz alanlar
	konumsuzdan     time.Time       // konumun kaybedildigi an (sifir: konum var)
	kickSayisi      int             // bu baglantida kac kez akis baslatma denendi
	cerceveVar      bool            // bu baglantidan hic olcum cercevesi geldi mi

	aboneMu sync.Mutex
	abone   map[chan []byte]struct{}
}

func NewMerkez(kayitKlasoru string, ayar *Settings) *Merkez {
	m := &Merkez{
		kayit:         NewSessionRecorder(kayitKlasoru),
		gnss:          NewGnssKayit(kayitKlasoru),
		ayar:          ayar,
		coz:           NewCozumleyici("ble"),
		gecmisSeri:    map[string][]float64{},
		gecmisBasamak: map[string][]int8{},
		gecmisOzel:    map[string]map[int]string{},
		gecmisSinir:   gecmisSiniri,
		sinyal:        yeniSinyalOlcer(),
		gorulenEk:     map[string]bool{},
		abone:         map[chan []byte]struct{}{},
		sonDurum:      Kopuk,
	}
	m.ble = NewBleLink(
		func(b []byte) { m.baytGeldi(b) },
		func(s string) { m.sistemGunlugu(s) },
		func() { m.durumDegisti() },
	)
	m.ble.SetOtoBaglan(ayar.Oku().OtoBaglan)
	return m
}

// Basla: diskte kalan duruma geri doner — yarim kalan kayit surdurulur,
// son kullanilan cihaza yeniden baglanilir. (Android surumunde uygulama
// yeniden acildiginda son cihaza baglanmasinin karsiligi.)
func (m *Merkez) Basla() {
	a := m.ayar.Oku()
	if a.KayitAcik && a.KayitAdi != "" {
		if ad, err := m.kayit.Resume(a.KayitAdi); err == nil {
			m.sistemGunlugu("Yarim kalan kayit surduruluyor: " + ad)
		} else if ad, err := m.kayit.Start(); err == nil {
			m.ayar.Degistir(func(x *AyarDegerleri) { x.KayitAdi = ad })
			m.sistemGunlugu("Yeni kayit dosyasi acildi: " + ad)
		}
	}
	go m.ble.Yokla()
	if a.OtoBaglan && a.BleIsteniyor && a.BleAdres != "" {
		go func() {
			time.Sleep(700 * time.Millisecond)
			_ = m.ble.Baglan(a.BleAdres, a.BleAd)
		}()
	}
	if a.GnssAcik && a.GnssAdi != "" {
		if ad, err := m.gnss.Surdur(a.GnssAdi); err == nil {
			m.sistemGunlugu("Yarim kalan GNSS kaydi surduruluyor: " + ad + ".csv")
		} else if ad, err := m.gnss.Baslat(); err == nil {
			m.ayar.Degistir(func(x *AyarDegerleri) { x.GnssAdi = ad })
			m.sistemGunlugu("Yeni GNSS kayit dosyasi acildi: " + ad + ".csv")
		}
	}
	go m.saatDongusu()
	go m.veriBekcisi()
	go m.gnssDongusu()
	go m.sinyalDongusu()
}

func (m *Merkez) Kapat() {
	m.kayit.Drain()
	m.kayit.Stop()
	m.gnss.Durdur()
	m.ble.Kes(false)
}

// veriBekcisi: baglanti ayakta ama veri akmiyorsa akisi yeniden baslatir.
//
// Cihaz (FW 1.40) akisi kendiliginden kesebiliyor; ayrica BLE baglantisi
// sessizce olmus olabilir. Komut yazmak iki sorunu da cozer: akis yeniden
// baslar, baglanti olmusse yazma basarisiz olur ve tasiyici kendini kopuk
// isaretler (gozcu yeniden baglanir).
func (m *Merkez) veriBekcisi() {
	const yoklamaAraligi = 10 * time.Second
	for {
		time.Sleep(yoklamaAraligi)
		if !m.ayar.Oku().AkisKendiliginden {
			continue
		}
		esik := time.Duration(5*m.etkinGondermeAraligi()) * time.Second
		if esik < 25*time.Second {
			esik = 25 * time.Second
		}
		simdi := time.Now()
		// Olcut BAYT degil CERCEVE yasidir: komut yanitlari ("OK!") bayt
		// sayacini tazeler, ama olcum akmiyorsa akis yine durmustur.
		m.mu.Lock()
		sonCerceve := m.sonCerceve
		m.mu.Unlock()
		if !sonCerceve.IsZero() && simdi.Sub(sonCerceve) < esik {
			continue
		}
		if m.ble.Durum() != Bagli {
			continue
		}
		m.mu.Lock()
		sonKick := m.sonKick
		deneme := m.kickSayisi
		gorduMu := m.cerceveVar
		m.mu.Unlock()
		// Bu baglantida hic cerceve gelmediyse ucuncu denemeden sonra
		// vazgecilir: sonsuz komut yazmak yalnizca konsolu doldurur.
		// Baglanti yenilenince sayac sifirlanir.
		if !gorduMu && deneme >= 3 {
			continue
		}
		if !sonKick.IsZero() && simdi.Sub(sonKick) < esik {
			continue // ard arda komut yazilmasin
		}
		aralik := m.etkinGondermeAraligi()
		m.mu.Lock()
		m.sonKick = simdi
		m.kickSayisi++
		kalanDeneme := 3 - m.kickSayisi
		m.mu.Unlock()
		m.sistemGunlugu(fmt.Sprintf(
			"Veri akmiyor, akis yeniden baslatiliyor (AT+AutoSend=%d).", aralik))
		m.Komut(fmt.Sprintf("AT+AutoSend=%d", aralik))
		if !gorduMu && kalanDeneme <= 0 {
			m.sistemGunlugu("Bu baglantidan hic olcum cercevesi gelmedi; " +
				"akis denemeleri durduruldu. Cihaz uykuda ya da olcum ekraninin " +
				"disinda olabilir.")
		}
	}
}

// saatDongusu: arayuzdeki saat ve "son cerceve" yasi her saniye tazelenir.
func (m *Merkez) saatDongusu() {
	for {
		time.Sleep(time.Second)
		m.durumYayinla()
	}
}

// durumDegisti: tasiyici durum degistirdiginde cagrilir. Gecise bakar:
//
//   - Bagli oldu  -> tamponlar sifirlanir (yarim kalmis cerceve atilir) ve
//     cihazin akisi yeniden baslatilir. Cihaz (FW 1.40) yeni oturumda akisi
//     kendiliginden surdurmuyor; komut yazilmazsa baglanti "bagli" gorunur
//     ama veri gelmez.
//   - Koptu       -> tamponlar sifirlanir, boylece bir sonraki oturumda eski
//     yarim cerceve yeni veriye karismaz.
//
// Her iki durumda arayuze hemen durum itilir.
func (m *Merkez) durumDegisti() {
	yeni := m.ble.Durum()
	m.mu.Lock()
	onceki := m.sonDurum
	m.sonDurum = yeni
	m.mu.Unlock()

	if yeni != onceki {
		m.tamponSifirla()
		m.mu.Lock()
		// Akan veri kesildi: grafikte bir sonraki olcum yeni parcanin basidir.
		if onceki == Bagli {
			m.kopukluk.BaglantiKoptu()
		}
		// Yeni baglantida cihaza aralik yeniden yazilir; ogrenilen aralik gecersizdir.
		if yeni == Bagli {
			m.kopukluk.AralikDegisti()
		}
		// Sinyal ortalamasi baglanti basinadir: kopunca ya da yeniden
		// kurulunca bastan olculur.
		m.sinyal.Sifirla()
		m.kickSayisi = 0
		m.cerceveVar = false
		m.sonKick = time.Time{}
		m.mu.Unlock()
		if yeni == Bagli {
			go m.tasiyiciHazir()
		}
	}
	m.durumYayinla()
}

// tamponSifirla: cozumleyici ve satir tamponu bosaltilir.
func (m *Merkez) tamponSifirla() {
	m.mu.Lock()
	m.satir = ""
	m.mu.Unlock()
	m.coz.Sifirla()
}

// tasiyiciHazir: baglanti kurulduktan sonra cihazin akisini baslatir.
func (m *Merkez) tasiyiciHazir() {
	if !m.ayar.Oku().AkisKendiliginden {
		return
	}
	// Cihazin yeni oturumu oturmasi icin kisa bir bekleme; hemen yazilan
	// komut bazen yutuluyor.
	time.Sleep(600 * time.Millisecond)
	aralik := m.etkinGondermeAraligi()
	// Bekci de ayni komutu yaziyor; burada zamani isaretleyerek hemen
	// ardindan ikinci bir komut gonderilmesi onlenir.
	m.mu.Lock()
	m.sonKick = time.Now()
	m.mu.Unlock()
	m.Komut(fmt.Sprintf("AT+AutoSend=%d", aralik))
}

// ---------------------------------------------------------------- veri yolu

func (m *Merkez) baytGeldi(b []byte) {
	simdi := time.Now()
	// Bayt sayaci: cihazdan HIC veri gelmiyor mu, geliyor da cerceve mi
	// cikmiyor — arayuzde bu ayrim gorunsun diye tutulur.
	m.mu.Lock()
	ilk := m.bayt == 0
	m.bayt += int64(len(b))
	sonBayt := m.sonBayt
	m.sonBayt = simdi
	m.mu.Unlock()
	// Bir cercevenin parcalari milisaniyeler icinde gelir. Aradan saniyeler
	// gectiyse tamponda kalan sey yarim kalmis (ve artik tamamlanmayacak)
	// bir cercevedir; yeni veriye karismasin diye atilir.
	if !sonBayt.IsZero() && simdi.Sub(sonBayt) > 3*time.Second {
		m.tamponSifirla()
	}
	if ilk {
		m.sistemGunlugu(fmt.Sprintf("Cihazdan ilk veri geldi (%d bayt).", len(b)))
	}
	olcumler := m.coz.Ekle(b, simdi)
	// Cerceve olmayan metinler (AT yanitlari: "OK!", "AT##Info" dokumu)
	// konsola yazilir; cihazla konusurken tek goruntu buradir.
	m.satirlariAyikla(b, simdi)

	for _, o := range olcumler {
		m.olcumGeldi(o, simdi)
	}
	if len(olcumler) > 0 {
		m.durumYayinla()
	}
}

// satirlariAyikla: gelen baytlari satirlara bolup konsola yazar.
func (m *Merkez) satirlariAyikla(b []byte, simdi time.Time) {
	m.mu.Lock()
	tampon := m.satir + string(b)
	var satirlar []string
	for {
		i := strings.IndexAny(tampon, "\r\n")
		if i < 0 {
			break
		}
		satir := strings.TrimSpace(tampon[:i])
		tampon = tampon[i+1:]
		if satir != "" {
			satirlar = append(satirlar, satir)
		}
	}
	// Satir sonu hic gelmezse tampon sinirsiz buyumesin.
	if len(tampon) > 4096 {
		tampon = tampon[len(tampon)-1024:]
	}
	m.satir = tampon
	m.mu.Unlock()

	for _, s := range satirlar {
		m.gunlugeYaz(GunlukSatiri{Saat: simdi.Format("15:04:05"), Text: s})
		if kapali, bulundu := wifiBildirimi(s); bulundu {
			m.wifiDurumu(kapali)
		}
	}
}

func (m *Merkez) olcumGeldi(o *Olcum, simdi time.Time) {
	beklenen := m.etkinGondermeAraligi()
	m.mu.Lock()
	kopuk := m.kopukluk.Olcum(simdi, beklenen)
	m.son = o
	m.cerceveSay++
	m.sonCerceve = simdi
	m.cerceveVar = true
	m.kickSayisi = 0
	// Bu firmware WiFi kapaliyken cerceve gondermez: cerceve geldiyse WiFi
	// aciktir (cihaz acilisini bildirmeden acilmis olabilir).
	m.cihazWifiKapali = false
	if o.CihazID != "" {
		m.cihazID = o.CihazID
	}
	if v, ok := o.Deger["RTC"]; ok && v != "" {
		m.cihazSaati = v
	}
	// Cihaz, kilavuzda sayilmayan bir alan gonderiyorsa bu bir kez gunluge
	// yazilir. GNSS hizi/yonu/uydu sayisi gibi degerler cihaz ekraninda var;
	// cerceveye girip girmedikleri belgelenmemis. Boylece ilk geldigi anda
	// gorulur — ve kayitta da (diger_alanlar kolonunda) durur.
	var yeniEk []EkAlan
	for _, e := range EkAlanlar(o) {
		if !m.gorulenEk[e.Anahtar] {
			m.gorulenEk[e.Anahtar] = true
			yeniEk = append(yeniEk, e)
		}
	}
	// Gecmis: yalnizca sayisal kopya (grafik/istatistik icin).
	m.gecmisMS = append(m.gecmisMS, simdi.UnixMilli())
	m.gecmisKopuk = append(m.gecmisKopuk, kopuk)
	for _, a := range ALANLAR {
		dizi := m.gecmisSeri[a.Anahtar]
		bas := m.gecmisBasamak[a.Anahtar]
		// Yeni alan ilk kez geldiyse dizisi gecmisin boyuna kadar
		// bosluklarla doldurulur; sutunlar hizali kalir.
		for len(dizi) < len(m.gecmisMS)-1 {
			dizi = append(dizi, math.NaN())
		}
		for len(bas) < len(m.gecmisMS)-1 {
			bas = append(bas, -1)
		}
		if v, ok := o.Sayi(a.Anahtar); ok {
			dizi = append(dizi, v)
			b := metinBasamagi(o.Deger[a.Anahtar], v)
			if b == -2 {
				oz := m.gecmisOzel[a.Anahtar]
				if oz == nil {
					oz = map[int]string{}
					m.gecmisOzel[a.Anahtar] = oz
				}
				oz[len(dizi)-1] = o.Deger[a.Anahtar]
			}
			bas = append(bas, b)
		} else {
			dizi = append(dizi, math.NaN())
			bas = append(bas, -1)
		}
		m.gecmisSeri[a.Anahtar] = dizi
		m.gecmisBasamak[a.Anahtar] = bas
	}
	if len(m.gecmisMS) > m.gecmisSinir {
		fazla := len(m.gecmisMS) - m.gecmisSinir
		m.gecmisMS = append([]int64{}, m.gecmisMS[fazla:]...)
		m.gecmisKopuk = append([]bool{}, m.gecmisKopuk[fazla:]...)
		for k, dizi := range m.gecmisSeri {
			if len(dizi) > fazla {
				m.gecmisSeri[k] = append([]float64{}, dizi[fazla:]...)
			}
		}
		for k, bas := range m.gecmisBasamak {
			if len(bas) > fazla {
				m.gecmisBasamak[k] = append([]int8{}, bas[fazla:]...)
			}
		}
		// Ozel metinlerin sirasi da kayar; dusen olcumlerinki silinir.
		for k, oz := range m.gecmisOzel {
			yeni := map[int]string{}
			for i, metin := range oz {
				if i >= fazla {
					yeni[i-fazla] = metin
				}
			}
			if len(yeni) == 0 {
				delete(m.gecmisOzel, k)
			} else {
				m.gecmisOzel[k] = yeni
			}
		}
	}
	aralik := m.ayar.Oku().KayitAraligi
	yaz := true
	if aralik > 0 && !m.sonKayitAni.IsZero() &&
		simdi.Sub(m.sonKayitAni) < time.Duration(aralik)*time.Second {
		yaz = false
	}
	if yaz {
		m.sonKayitAni = simdi
	}
	m.mu.Unlock()

	for _, e := range yeniEk {
		m.sistemGunlugu(fmt.Sprintf(
			"Cihaz, kilavuzda tanimli olmayan bir alan gonderiyor: %s = %s "+
				"(kayitta diger_alanlar kolonuna yazilir).", e.Anahtar, e.Deger))
	}
	if yaz {
		m.kayit.AppendOlcum(o)
	}
	// Arayuze yalnizca YENI olcum itilir; tarayici tum gecmisi yeniden
	// cekmek zorunda kalmaz (uzun oturumda bu, her cercevede megabaytlarca
	// veri demekti ve arayuz donuyordu).
	m.olcumYayinla(o, simdi, kopuk)
}

// OlcumPaketi: canli akista arayuze giden tek olcum.
type OlcumPaketi struct {
	Olcum   *Olcum             `json:"olcum"`
	MS      int64              `json:"ms"`
	Sayi    map[string]float64 `json:"sayi"`    // grafik icin sayisal kopya
	Basamak map[string]int8    `json:"basamak"` // bkz. metinBasamagi
	Kopuk   bool               `json:"kopuk"`   // bu olcumden once akis kesildi
}

func (m *Merkez) olcumYayinla(o *Olcum, simdi time.Time, kopuk bool) {
	sayi := map[string]float64{}
	basamak := map[string]int8{}
	for _, a := range ALANLAR {
		if v, ok := o.Sayi(a.Anahtar); ok {
			sayi[a.Anahtar] = v
			basamak[a.Anahtar] = metinBasamagi(o.Deger[a.Anahtar], v)
		}
	}
	m.yayinla("olcum", OlcumPaketi{Olcum: o, MS: simdi.UnixMilli(), Sayi: sayi, Basamak: basamak, Kopuk: kopuk})
}

// duzOndalik: cihaz metni sade bir ondalik sayi mi ("-12", "51.70")?
var duzOndalik = regexp.MustCompile(`^-?[0-9]+(?:\.([0-9]+))?$`)

// metinBasamagi: grafik balonu degeri cihazin yazdigi metinle gosterir
// (Android: Gecmis.ekle). Gecmiste her deger sayisal kopyasiyla ve metni geri
// kurmaya yeten ondalik basamak sayisiyla tutulur; arayuz metni JS toFixed
// ile yeniden yazar. Bu kurala uymayan nadir metinler ("021.5", "+22.3",
// "-0.0") -2 doner ve oldugu gibi ayrica saklanir.
func metinBasamagi(metin string, v float64) int8 {
	e := duzOndalik.FindStringSubmatch(metin)
	if e == nil || len(e[1]) > 20 || math.Abs(v) >= 1e21 || (v == 0 && math.Signbit(v)) {
		return -2
	}
	b := len(e[1])
	if strconv.FormatFloat(v, 'f', b, 64) != metin {
		return -2
	}
	return int8(b)
}

func (m *Merkez) gunlugeYaz(g GunlukSatiri) {
	m.mu.Lock()
	m.gunluk = append(m.gunluk, g)
	if len(m.gunluk) > gunlukSiniri {
		m.gunluk = append([]GunlukSatiri{}, m.gunluk[len(m.gunluk)-gunlukSiniri:]...)
	}
	m.mu.Unlock()
	m.kayit.AppendRaw(g.Saat, g.Text, g.IsTx)
	m.satirYayinla(g)
}

func (m *Merkez) sistemGunlugu(s string) {
	m.gunlugeYaz(GunlukSatiri{Saat: time.Now().Format("15:04:05"), Text: "* " + s})
}

// ---------------------------------------------------------------- komutlar

// Komut: AT komutunu cihaza yazar. Kilavuz Bolum 5: komutlar "AT" ile
// baslar, CR LF ile biter; cihaz komutu geri yollar ve sonuna "OK!" /
// "ERROR!" ekler.
func (m *Merkez) Komut(metin string) bool {
	metin = strings.TrimSpace(metin)
	if metin == "" {
		return false
	}
	gonderildi := false
	if m.ble.Durum() == Bagli {
		gonderildi = m.ble.Gonder([]byte(metin + "\r\n"))
	}
	saat := time.Now().Format("15:04:05")
	if gonderildi {
		m.gunlugeYaz(GunlukSatiri{Saat: saat, Text: metin, IsTx: true})
	} else {
		m.sistemGunlugu("Komut gonderilemedi (bagli cihaz yok): " + metin)
	}
	return gonderildi
}

// SaatiAyarla: cihaz saatini bilgisayarin saatine ayarlar.
// Bicim kilavuzdaki ornekle ayni: AT+RTC=2020-02-26 15:16:30
func (m *Merkez) SaatiAyarla() bool {
	return m.Komut("AT+RTC=" + time.Now().Format("2006-01-02 15:04:05"))
}

// GondermeAraligi: cihazin kendiliginden veri gonderme araligi (saniye).
// 0 = otomatik gonderme kapali.
func (m *Merkez) GondermeAraligi(sn int) bool {
	if sn < 0 {
		sn = 0
	}
	if sn >= 1 && sn <= 3600 {
		// Ayar saklanir: yeniden baglanildiginda ayni aralik kullanilir.
		m.ayar.Degistir(func(x *AyarDegerleri) { x.GondermeAraligi = sn })
	}
	// Grafikte ogrenilen aralik artik gecersiz (bkz. kopukluk.go).
	m.mu.Lock()
	m.kopukluk.AralikDegisti()
	m.mu.Unlock()
	// GNSS kaydi acikken cihaz saniyede bir gondermek zorundadir; kullanici
	// ayari saklanir ama cihaza yazilmaz (kayit durdurulunca uygulanir).
	if m.gnss.Aktif() && sn != 1 {
		m.sistemGunlugu(fmt.Sprintf(
			"Gonderme araligi %d sn olarak saklandi; GNSS kaydi acik oldugu icin "+
				"cihaz 1 sn'de kalmaya devam ediyor.", sn))
		m.durumYayinla()
		return true
	}
	return m.Komut(fmt.Sprintf("AT+AutoSend=%d", sn))
}

// etkinGondermeAraligi: cihaza yazilan gercek aralik. GNSS kaydi saniyede bir
// satir yazdigi icin acikken 1 saniyedir; kapaliyken kullanicinin ayaridir.
// Hem baglanti sonrasi komut hem veri bekcisi bu tek kaynagi kullanir, boylece
// ikisi birbiriyle cakismaz.
func (m *Merkez) etkinGondermeAraligi() int {
	if m.gnss.Aktif() {
		return 1
	}
	aralik := m.ayar.Oku().GondermeAraligi
	if aralik < 1 || aralik > 3600 {
		aralik = 2
	}
	return aralik
}

// gnssDongusu: GNSS kaydi acikken saniyede bir satir yazar.
//
// Cihaz o saniye icinde yeni cerceve gondermediyse en son cerceve yazilir ve
// satirdaki yas alani bunu gosterir; boylece iz duzenli araliklarla akar ama
// hangi satirin tekrar oldugu gizlenmez.
//
// Baglanti koparsa yazim DURUR (gnssEnEskiCerceve'den eski veri yazilmaz):
// yoksa cihaz kapsamadan ciktiktan sonra saatlerce ayni konum tekrarlanir ve
// izde duran bir cihaz varmis gibi gorunurdu. Dogrusu izde bosluk birakmaktir.
const gnssEnEskiCerceve = 10 * time.Second

func (m *Merkez) gnssDongusu() {
	vurus := time.NewTicker(time.Second)
	defer vurus.Stop()
	veriBekliyor := false  // cihazdan hic cerceve gelmiyor (baglanti)
	konumBekliyor := false // cerceve geliyor ama konum yok (uydu)
	var konumsuzdan time.Time
	for simdi := range vurus.C {
		if !m.gnss.Aktif() {
			veriBekliyor, konumBekliyor = false, false
			m.konumsuzAniKur(time.Time{})
			continue
		}
		m.mu.Lock()
		son := m.son
		sonCerceve := m.sonCerceve
		m.mu.Unlock()
		if son == nil || sonCerceve.IsZero() {
			continue // henuz cerceve gelmedi
		}
		yas := simdi.Sub(sonCerceve)
		if yas > gnssEnEskiCerceve {
			if !veriBekliyor {
				veriBekliyor = true
				m.sistemGunlugu(fmt.Sprintf(
					"GNSS kaydi: %d saniyedir cihazdan cerceve gelmiyor (baglanti), "+
						"ize bosluk birakiliyor.", int(yas.Seconds())))
			}
			continue
		}
		if veriBekliyor {
			veriBekliyor = false
			m.sistemGunlugu("GNSS kaydi: cihaz verisi geri geldi.")
		}

		// Konum yoksa SATIR YAZILMAZ: cihaz uyduyu goremedigi surece
		// LATI/LONGI gondermiyor. Bos konumlu satir yazmak yerine ize
		// bosluk birakilir; dosyadaki her satir gercek bir fix olur.
		if !KonumVar(son) {
			if !konumBekliyor {
				konumBekliyor = true
				konumsuzdan = simdi
				m.konumsuzAniKur(simdi)
				m.sistemGunlugu("GNSS kaydi: cihaz konum gondermiyor (uydu " +
					"gorunmuyor); satir yazilmiyor, ize bosluk birakiliyor.")
			}
			continue
		}
		if konumBekliyor {
			konumBekliyor = false
			m.sistemGunlugu(fmt.Sprintf(
				"GNSS kaydi: konum geri geldi (%s); %d saniyelik bosluktan sonra "+
					"yazim surduruluyor.", KonumMetni(son), int(simdi.Sub(konumsuzdan).Seconds())))
			m.konumsuzAniKur(time.Time{})
		}
		m.gnss.Yaz(son, simdi, yas)
	}
}

// konumsuzAniKur: konumun kaybedildigi an (arayuzde "kac saniyedir konum
// yok" yazmak icin). Sifir deger "konum var" demektir.
func (m *Merkez) konumsuzAniKur(t time.Time) {
	m.mu.Lock()
	m.konumsuzdan = t
	m.mu.Unlock()
}

// GnssBaslat: saniyelik konum kaydini acar ve cihazi 1 sn'ye alir.
func (m *Merkez) GnssBaslat() bool {
	ad, err := m.gnss.Baslat()
	if err != nil {
		m.sistemGunlugu("GNSS kaydi baslatilamadi: " + err.Error())
		m.durumYayinla()
		return false
	}
	m.ayar.Degistir(func(x *AyarDegerleri) {
		x.GnssAcik = true
		x.GnssAdi = ad
	})
	m.sistemGunlugu("GNSS kaydi basladi (saniyede bir): " + ad + ".csv")
	m.mu.Lock()
	son := m.son
	m.kopukluk.AralikDegisti()
	m.mu.Unlock()
	if !KonumVar(son) {
		m.sistemGunlugu("Uyari: cihaz konum alani (LATI/LONGI) gondermiyor. " +
			"Cihazda Setting -> Communication -> GPS ON yapin; konum gecerli " +
			"olana kadar satirlarda enlem/boylam bos kalir.")
	}
	// Saniyelik kayit icin cihazin da saniyede bir gondermesi gerekir.
	if m.ble.Durum() == Bagli {
		m.Komut("AT+AutoSend=1")
	}
	m.durumYayinla()
	return true
}

// GnssDurdur: kaydi kapatir ve cihazi kullanicinin ayarina dondurur.
func (m *Merkez) GnssDurdur() {
	ad := m.gnss.Ad()
	m.gnss.Durdur()
	m.ayar.Degistir(func(x *AyarDegerleri) { x.GnssAcik = false })
	if ad != "" {
		m.sistemGunlugu("GNSS kaydi durduruldu: " + ad + ".csv")
	}
	m.mu.Lock()
	m.kopukluk.AralikDegisti()
	m.mu.Unlock()
	if m.ble.Durum() == Bagli {
		m.Komut(fmt.Sprintf("AT+AutoSend=%d", m.etkinGondermeAraligi()))
	}
	m.durumYayinla()
}

func (m *Merkez) CihazBilgisi() bool { return m.Komut("AT##Info") }

// ---------------------------------------------------------------- baglanti

func (m *Merkez) BleBaglan(adres, ad string) {
	m.ayar.Degistir(func(x *AyarDegerleri) {
		x.BleAdres = adres
		x.BleAd = ad
		x.BleIsteniyor = true
	})
	m.tamponSifirla()
	go func() { _ = m.ble.Baglan(adres, ad) }()
}

func (m *Merkez) BleKes() {
	m.ayar.Degistir(func(x *AyarDegerleri) { x.BleIsteniyor = false })
	m.ble.Kes(true)
	m.durumYayinla()
}

func (m *Merkez) OtoBaglanKur(v bool) {
	m.ayar.Degistir(func(x *AyarDegerleri) { x.OtoBaglan = v })
	m.ble.SetOtoBaglan(v)
}

// ---------------------------------------------------------------- kayit

func (m *Merkez) KayitBaslat() bool {
	ad, err := m.kayit.Start()
	if err != nil {
		m.sistemGunlugu("Kayit baslatilamadi: " + err.Error())
		m.durumYayinla()
		return false
	}
	m.ayar.Degistir(func(x *AyarDegerleri) {
		x.KayitAcik = true
		x.KayitAdi = ad
	})
	// Kayit araligi penceresi sifirlanir: ilk satir, "Baslat"a basildiktan
	// sonra gelen ILK cerceveyle yazilsin (yoksa kayit kapaliyken islemis
	// pencere yuzunden ilk satir bir aralik kadar gecikebiliyordu).
	m.mu.Lock()
	m.sonKayitAni = time.Time{}
	m.mu.Unlock()
	m.sistemGunlugu("Kayit basladi: " + ad + ".csv")
	m.durumYayinla()
	return true
}

func (m *Merkez) KayitDurdur() {
	ad := m.kayit.Name()
	m.kayit.Drain()
	m.kayit.Stop()
	m.ayar.Degistir(func(x *AyarDegerleri) { x.KayitAcik = false })
	if ad != "" {
		m.sistemGunlugu("Kayit durduruldu: " + ad + ".csv")
	}
	m.durumYayinla()
}

// ---------------------------------------------------------------- durum

type BaglantiOzeti struct {
	Durum string `json:"durum"`
	// Sinyal: bagli baglantinin sinyal gucu (dBm, son okumalarin ortalamasi);
	// nil: olculuyor ya da bagli degil. SinyalOkunamiyor: sistem bildirmiyor.
	Sinyal           *int       `json:"sinyal"`
	SinyalOkunamiyor bool       `json:"sinyalOkunamiyor"`
	Istenen          bool       `json:"istenen"`
	Hata             string     `json:"hata"`
	Taraniyor        bool       `json:"taraniyor"`
	Hedefler         []BleHedef `json:"hedefler,omitempty"`
	Adres            string     `json:"adres"`
	Ad               string     `json:"ad"`
	Kullanilabilir   bool       `json:"kullanilabilir"`
}

type KayitOzeti struct {
	Acik   bool   `json:"acik"`
	Ad     string `json:"ad"`
	Satir  int    `json:"satir"`
	Satirr int    `json:"hamSatir"`
	Hata   string `json:"hata"`
}

type DurumOzeti struct {
	Surum      string        `json:"surum"`
	Saat       string        `json:"saat"`
	Ble        BaglantiOzeti `json:"ble"`
	Son        *Olcum        `json:"son"`
	Alanlar    []AlanBilgi   `json:"alanlar"`
	Kayit      KayitOzeti    `json:"kayit"`
	Gnss       GnssOzeti     `json:"gnss"`
	Ek         []EkAlan      `json:"ek"` // cihazin gonderdigi tanimsiz alanlar
	CihazID    string        `json:"cihazId"`
	CihazSaati string        `json:"cihazSaati"`
	CerceveSay int           `json:"cerceveSay"`
	BaytBle    int64         `json:"baytBle"`
	VeriYasBle int           `json:"veriYasBle"` // son bayttan bu yana saniye (-1: hic)
	SonYas     int           `json:"sonYas"`     // son cerceveden bu yana gecen saniye (-1: hic)
	Ayar       struct {
		OtoBaglan            bool   `json:"otoBaglan"`
		KayitAraligi         int    `json:"kayitAraligi"`
		GondermeAraligi      int    `json:"gondermeAraligi"`
		EtkinGondermeAraligi int    `json:"etkinGondermeAraligi"`
		AkisKendiliginden    bool   `json:"akisKendiliginden"`
		Tema                 string `json:"tema"`
		Dil                  string `json:"dil"`
		GrafikAlani          string `json:"grafikAlani"`
		GrafikAraligi        int    `json:"grafikAraligi"`
		TumCihazlar          bool   `json:"tumCihazlar"`
	} `json:"ayar"`
	// KopuklukEsigiMs: grafikte kopukluk sayilan sessizlik (ms). Son olcumden
	// sonraki bos sure buna gore taranir (bkz. kopukluk.go).
	KopuklukEsigiMs int64 `json:"kopuklukEsigiMs"`
	// CihazWifiKapali: cihaz WiFi'nin kapatildigini bildirdi ve o zamandan beri
	// cerceve gelmedi (bkz. wifi.go). Arayuz olcum gelmeyisinin nedenini soyler.
	CihazWifiKapali bool `json:"cihazWifiKapali"`
}

// bleDurumu: arayuze yazilan baglanti durumu. --deneme ile acilan programda
// "bagli" gorunumu denenebilir (gercek tasiyicinin durumu degismez).
func bleDurumu(d Durum, denemeBagli bool) string {
	if denemeBagli {
		return Bagli.String()
	}
	return d.String()
}

// DenemeBaytlari / DenemeBaglantisi: YALNIZCA --deneme ile acilan programin
// /api/deneme ucu kullanir. Cihaz olmadan veri yolunu ve arayuzu denemek
// icindir; bayt yolu gercek BLE bildirimiyle aynidir.
func (m *Merkez) DenemeBaytlari(b []byte) { m.baytGeldi(b) }

// DenemeHedefleri: --deneme ile acilan programda tarama listesinin (sinyal
// cubuklari dahil) Bluetooth donanimi olmadan denenmesi icindir.
func (m *Merkez) DenemeHedefleri(h []BleHedef) {
	m.mu.Lock()
	m.denemeHedef = h
	m.mu.Unlock()
	m.durumYayinla()
}

// taramaSonuclari: deneme listesi verildiyse gercek tarama sonuclarinin yerini alir.
func taramaSonuclari(gercek, deneme []BleHedef) []BleHedef {
	if deneme != nil {
		return deneme
	}
	return gercek
}

func (m *Merkez) DenemeBaglantisi(bagli bool) {
	m.mu.Lock()
	m.denemeBagli = bagli
	if !bagli {
		m.sinyal.Sifirla()
	}
	m.mu.Unlock()
	m.durumYayinla()
}

// DenemeSinyali: --deneme ile bagli gorunumde sinyal okumasi (dBm) ya da
// "sistem bildirmiyor" durumu verilir; deger gercek okumalar gibi ortalanir.
func (m *Merkez) DenemeSinyali(dbm *int, okunamiyor bool) {
	m.mu.Lock()
	if dbm != nil {
		m.sinyal.Isle(*dbm)
	}
	if okunamiyor {
		m.sinyal.Hata(true)
	}
	m.mu.Unlock()
	m.durumYayinla()
}

func (m *Merkez) Durum() DurumOzeti {
	m.mu.Lock()
	son := m.son
	sayi := m.cerceveSay
	cihazID := m.cihazID
	cihazSaati := m.cihazSaati
	sonCerceve := m.sonCerceve
	baytBle := m.bayt
	sonBaytBle := m.sonBayt
	konumsuzdan := m.konumsuzdan
	denemeBagli := m.denemeBagli
	denemeHedef := m.denemeHedef
	sinyal := m.sinyal.Deger()
	sinyalOkunamiyor := m.sinyal.Okunamiyor()
	cihazWifiKapali := m.cihazWifiKapali
	m.mu.Unlock()
	konumsuzSn := 0
	if !konumsuzdan.IsZero() {
		konumsuzSn = int(time.Since(konumsuzdan).Seconds())
	}
	bosluk, enUzunBosluk := m.gnss.Bosluklar()

	veriYas := func(t time.Time) int {
		if t.IsZero() {
			return -1
		}
		return int(time.Since(t).Seconds())
	}

	bleVar, bleAcilmaHatasi := m.ble.Kullanilabilir()
	bleHata := m.ble.Hata()
	if bleHata == "" {
		bleHata = bleAcilmaHatasi
	}

	yas := -1
	if !sonCerceve.IsZero() {
		yas = int(time.Since(sonCerceve).Seconds())
	}
	satir, hamSatir := m.kayit.Counts()

	d := DurumOzeti{
		Surum: surum,
		Saat:  time.Now().Format("15:04:05"),
		Ble: BaglantiOzeti{
			Durum: bleDurumu(m.ble.Durum(), denemeBagli), Istenen: m.ble.Istenen(),
			Hata: bleHata, Taraniyor: m.ble.Taraniyor(),
			Hedefler: taramaSonuclari(m.ble.Sonuclar(), denemeHedef), Adres: m.ble.SonAdres(),
			Ad: m.ble.SonAd(), Kullanilabilir: bleVar,
		},
		Son:     son,
		Alanlar: alanListesi(son),
		Kayit: KayitOzeti{Acik: m.kayit.Active(), Ad: m.kayit.Name(),
			Satir: satir, Satirr: hamSatir, Hata: m.kayit.Err()},
		Gnss: GnssOzeti{Acik: m.gnss.Aktif(), Ad: m.gnss.Ad(), Satir: m.gnss.Satir(),
			Hata: m.gnss.Hata(), KonumVar: KonumVar(son), SonKonum: KonumMetni(son),
			KonumsuzSn: konumsuzSn, Bosluk: bosluk, EnUzunBosluk: enUzunBosluk},
		Ek:         EkAlanlar(son),
		CihazID:    cihazID,
		CihazSaati: cihazSaati,
		CerceveSay: sayi,
		BaytBle:    baytBle,
		VeriYasBle: veriYas(sonBaytBle),
		SonYas:     yas,
	}
	if d.Ble.Durum == Bagli.String() {
		d.Ble.Sinyal = sinyal
		d.Ble.SinyalOkunamiyor = sinyalOkunamiyor
	}
	d.CihazWifiKapali = cihazWifiKapali
	a := m.ayar.Oku()
	d.Ayar.OtoBaglan = a.OtoBaglan
	d.Ayar.KayitAraligi = a.KayitAraligi
	d.Ayar.GondermeAraligi = a.GondermeAraligi
	d.Ayar.EtkinGondermeAraligi = m.etkinGondermeAraligi()
	d.Ayar.AkisKendiliginden = a.AkisKendiliginden
	d.Ayar.Tema = a.Tema
	d.Ayar.Dil = a.Dil
	d.Ayar.GrafikAlani = a.GrafikAlani
	d.Ayar.GrafikAraligi = a.GrafikAraligi
	d.Ayar.TumCihazlar = a.TumCihazlar
	m.mu.Lock()
	d.KopuklukEsigiMs = m.kopukluk.Esik(d.Ayar.EtkinGondermeAraligi).Milliseconds()
	m.mu.Unlock()
	return d
}

// GecmisOzeti: grafik icin sutunlu gecmis. Eksik olcumler null gelir;
// Kopuk[i] true ise i. olcumden once akis kesilmistir (grafik cizgiyi boler).
//
// Basamak[k][i]: degerin cihaz metnindeki ondalik basamak sayisi (-1: deger
// yok, -2: metin Ozel[k][i]'de oldugu gibi durur; bkz. metinBasamagi).
type GecmisOzeti struct {
	MS      []int64                   `json:"ms"`
	Seri    map[string][]*float64     `json:"seri"`
	Basamak map[string][]int8         `json:"basamak"`
	Ozel    map[string]map[int]string `json:"ozel"`
	Kopuk   []bool                    `json:"kopuk"`
}

func (m *Merkez) Gecmis() GecmisOzeti {
	m.mu.Lock()
	defer m.mu.Unlock()
	g := GecmisOzeti{
		MS:      append([]int64{}, m.gecmisMS...),
		Seri:    map[string][]*float64{},
		Basamak: map[string][]int8{},
		Ozel:    map[string]map[int]string{},
		Kopuk:   append([]bool{}, m.gecmisKopuk...),
	}
	for k, bas := range m.gecmisBasamak {
		g.Basamak[k] = append([]int8{}, bas...)
	}
	for k, oz := range m.gecmisOzel {
		kopya := make(map[int]string, len(oz))
		for i, metin := range oz {
			kopya[i] = metin
		}
		g.Ozel[k] = kopya
	}
	for k, dizi := range m.gecmisSeri {
		out := make([]*float64, len(dizi))
		for i, v := range dizi {
			if !math.IsNaN(v) {
				kopya := v
				out[i] = &kopya
			}
		}
		g.Seri[k] = out
	}
	return g
}

func (m *Merkez) Gunluk() []GunlukSatiri {
	m.mu.Lock()
	defer m.mu.Unlock()
	return append([]GunlukSatiri{}, m.gunluk...)
}

// ---------------------------------------------------------------- yayin (SSE)

func (m *Merkez) Abone() chan []byte {
	ch := make(chan []byte, 32)
	m.aboneMu.Lock()
	m.abone[ch] = struct{}{}
	m.aboneMu.Unlock()
	return ch
}

func (m *Merkez) AboneligiBirak(ch chan []byte) {
	m.aboneMu.Lock()
	if _, ok := m.abone[ch]; ok {
		delete(m.abone, ch)
		close(ch)
	}
	m.aboneMu.Unlock()
}

func (m *Merkez) yayinla(olay string, v any) {
	govde, err := json.Marshal(v)
	if err != nil {
		return
	}
	paket := append([]byte("event: "+olay+"\ndata: "), govde...)
	paket = append(paket, '\n', '\n')
	m.aboneMu.Lock()
	for ch := range m.abone {
		select {
		case ch <- paket:
		default: // yavas istemci: paket atlanir, akis tikanmaz
		}
	}
	m.aboneMu.Unlock()
}

func (m *Merkez) durumYayinla()               { m.yayinla("durum", m.Durum()) }
func (m *Merkez) satirYayinla(g GunlukSatiri) { m.yayinla("gunluk", g) }
