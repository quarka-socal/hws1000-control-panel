package main

import (
	"errors"
	"fmt"
	"strings"
	"sync"
	"time"

	"tinygo.org/x/bluetooth"
)

// HWS1000 Bluetooth 4.0 (BLE) tarafi: saydam seri port profili.
// Android surumundeki degerlerle birebir aynidir
// (MainActivity.UUID_SERVER / UUID_NOTIFY ve writedate'teki ffe2):
//
//	servis           0000ffe0-...  (BleService uzerinden bulunur)
//	bildirim (oku)   0000ffe1-...  cihaz olcum cercevelerini buradan yollar
//	yazma (komut)    0000ffe2-...  AT komutlari buraya yazilir
//
// Cihaz ayni zamanda klasik Bluetooth SPP de destekler (Kilavuz Bolum 5,
// eslestirme sifresi "1234"); o yol PC'de sanal seri port olarak gorunur ve
// seri tasiyiciyla kullanilir (bkz. seri.go ve OKUBENI.md).
const (
	bleServisS      = "0000ffe0-0000-1000-8000-00805f9b34fb"
	bleBildirimS    = "0000ffe1-0000-1000-8000-00805f9b34fb"
	bleYazmaS       = "0000ffe2-0000-1000-8000-00805f9b34fb"
	bleAdOnEki      = "HWS"
	bleTaramaSuresi = 15 * time.Second
	bleIlkYeniden   = 5 * time.Second
	bleEnGecYeniden = 30 * time.Second
	bleSaglikAralik = 10 * time.Second
)

// BleHedef: taramada bulunan bir cihaz.
type BleHedef struct {
	Ad        string   `json:"ad"`
	Adres     string   `json:"adres"`
	RSSI      int      `json:"rssi"`
	Uygun     bool     `json:"uygun"`     // adi HWS... ya da ffe0 servisini reklam ediyor
	Servisler []string `json:"servisler"` // reklamda bildirilen servisler (varsa)
}

// BleLink: BLE merkez (central) tarafi. Seri tasiyicidan bagimsizdir.
type BleLink struct {
	onBytes func([]byte)
	onLog   func(string)
	onState func()

	servisUUID   bluetooth.UUID
	bildirimUUID bluetooth.UUID
	yazmaUUID    bluetooth.UUID

	mu           sync.Mutex
	adapter      *bluetooth.Adapter
	acildi       bool
	denendi      bool
	acilmaHatasi string
	sonHata      string
	durum        Durum
	istenen      bool
	otoBaglan    bool
	taraniyor    bool
	sonuclar     map[string]BleHedef
	cihaz        *bluetooth.Device
	yazKar       *bluetooth.DeviceCharacteristic
	okuKar       *bluetooth.DeviceCharacteristic
	sonAdres     string
	sonAd        string
	nesil        int

	// acMu: iki "Baglan" istegi ayni anda gelirse (kullanici cift tiklarsa,
	// gozcu ayni anda devreye girerse) iki baglanti kurulmasin.
	acMu     sync.Mutex
	aciliyor bool
}

func NewBleLink(onBytes func([]byte), onLog func(string), onState func()) *BleLink {
	su, _ := bluetooth.ParseUUID(bleServisS)
	bu, _ := bluetooth.ParseUUID(bleBildirimS)
	yu, _ := bluetooth.ParseUUID(bleYazmaS)
	l := &BleLink{
		onBytes: onBytes, onLog: onLog, onState: onState,
		servisUUID: su, bildirimUUID: bu, yazmaUUID: yu,
		otoBaglan: true,
		sonuclar:  map[string]BleHedef{},
	}
	go l.gozcu()
	go l.sagligiIzle()
	return l
}

// hazirla: adaptor ilk kullanimda acilir. Bilgisayarda Bluetooth yoksa ya da
// kapaliysa hata metni saklanir ve arayuzde yazi olarak gosterilir; program
// bu yuzden calismayi birakmaz (seri baglanti bagimsizdir).
func (l *BleLink) hazirla() error {
	l.mu.Lock()
	if l.acildi {
		l.mu.Unlock()
		return nil
	}
	l.mu.Unlock()

	adapter := bluetooth.DefaultAdapter
	err := adapter.Enable()
	l.mu.Lock()
	defer l.mu.Unlock()
	l.denendi = true
	if err != nil {
		l.acilmaHatasi = err.Error()
		return err
	}
	adapter.SetConnectHandler(func(d bluetooth.Device, connected bool) {
		if connected {
			return
		}
		l.mu.Lock()
		bagliydi := l.cihaz != nil
		l.cihaz = nil
		l.yazKar = nil
		istenen := l.istenen
		l.mu.Unlock()
		if bagliydi {
			l.setDurum(Kopuk)
			if istenen {
				l.onLog("BLE baglantisi koptu.")
			}
		}
	})
	l.adapter = adapter
	l.acildi = true
	l.acilmaHatasi = ""
	return nil
}

// Kullanilabilir: durum sorgusu Bluetooth yiginini ACMAZ (yan etkisizdir).
func (l *BleLink) Kullanilabilir() (bool, string) {
	l.mu.Lock()
	defer l.mu.Unlock()
	if l.acildi {
		return true, ""
	}
	if l.denendi {
		return false, l.acilmaHatasi
	}
	return true, ""
}

func (l *BleLink) Yokla() { _ = l.hazirla() }

func (l *BleLink) Hata() string {
	l.mu.Lock()
	defer l.mu.Unlock()
	if l.denendi && !l.acildi {
		return l.acilmaHatasi
	}
	return l.sonHata
}

func (l *BleLink) hataKur(mesaj string) {
	l.mu.Lock()
	degisti := l.sonHata != mesaj
	l.sonHata = mesaj
	l.mu.Unlock()
	if degisti && l.onState != nil {
		l.onState()
	}
}

func (l *BleLink) Durum() Durum {
	l.mu.Lock()
	defer l.mu.Unlock()
	return l.durum
}

func (l *BleLink) Taraniyor() bool {
	l.mu.Lock()
	defer l.mu.Unlock()
	return l.taraniyor
}

func (l *BleLink) Istenen() bool {
	l.mu.Lock()
	defer l.mu.Unlock()
	return l.istenen
}

func (l *BleLink) SetOtoBaglan(v bool) {
	l.mu.Lock()
	l.otoBaglan = v
	l.mu.Unlock()
}

func (l *BleLink) SonAdres() string {
	l.mu.Lock()
	defer l.mu.Unlock()
	return l.sonAdres
}

func (l *BleLink) SonAd() string {
	l.mu.Lock()
	defer l.mu.Unlock()
	return l.sonAd
}

// Sonuclar: taramada bulunanlar. Uygun cihazlar (HWS... / ffe0) basta,
// sonra sinyal gucune gore.
func (l *BleLink) Sonuclar() []BleHedef {
	l.mu.Lock()
	defer l.mu.Unlock()
	out := make([]BleHedef, 0, len(l.sonuclar))
	for _, v := range l.sonuclar {
		out = append(out, v)
	}
	for i := 0; i < len(out); i++ {
		for j := i + 1; j < len(out); j++ {
			oncelik := func(h BleHedef) int {
				if h.Uygun {
					return 1
				}
				return 0
			}
			if oncelik(out[j]) > oncelik(out[i]) ||
				(oncelik(out[j]) == oncelik(out[i]) && out[j].RSSI > out[i].RSSI) {
				out[i], out[j] = out[j], out[i]
			}
		}
	}
	return out
}

func (l *BleLink) setDurum(d Durum) {
	l.mu.Lock()
	degisti := l.durum != d
	l.durum = d
	l.mu.Unlock()
	if degisti && l.onState != nil {
		l.onState()
	}
}

// Tara: 15 saniye reklam dinler. Cihazin adi bilinmeyen bir surumde farkli
// olabilir; bu yuzden adi olan TUM cihazlar listelenir, HWS ile baslayanlar
// ya da ffe0 servisini reklam edenler "uygun" isaretlenir.
func (l *BleLink) Tara() {
	if err := l.hazirla(); err != nil {
		l.onLog("Bluetooth kullanilamiyor: " + err.Error())
		return
	}
	l.mu.Lock()
	if l.taraniyor {
		l.mu.Unlock()
		return
	}
	l.taraniyor = true
	l.sonuclar = map[string]BleHedef{}
	adapter := l.adapter
	l.mu.Unlock()
	if l.onState != nil {
		l.onState()
	}
	l.hataKur("")
	l.onLog("BLE taramasi basladi.")

	bitti := make(chan struct{})
	go func() {
		select {
		case <-time.After(bleTaramaSuresi):
			l.TaramayiDurdur()
		case <-bitti:
		}
	}()
	go func() {
		defer close(bitti)
		err := adapter.Scan(func(a *bluetooth.Adapter, sonuc bluetooth.ScanResult) {
			ad := sonuc.LocalName()
			uygun := strings.HasPrefix(strings.ToUpper(ad), bleAdOnEki) ||
				sonuc.HasServiceUUID(l.servisUUID)
			if ad == "" && !uygun {
				return
			}
			if ad == "" {
				ad = "(adsiz)"
			}
			servisler := []string{}
			for _, u := range sonuc.ServiceUUIDs() {
				servisler = append(servisler, kisaUUID(u.String()))
			}
			l.mu.Lock()
			_, gorulmus := l.sonuclar[sonuc.Address.String()]
			l.sonuclar[sonuc.Address.String()] = BleHedef{
				Ad: ad, Adres: sonuc.Address.String(), RSSI: int(sonuc.RSSI),
				Uygun: uygun, Servisler: servisler,
			}
			l.mu.Unlock()
			// Aday cihazin reklamda bildirdigi servisler gunluge yazilir:
			// ffe0 reklamda yoksa bu, servis adresinin farkli oldugunun ilk
			// isaretidir.
			if uygun && !gorulmus {
				liste := "reklamda servis bildirilmiyor"
				if len(servisler) > 0 {
					liste = strings.Join(servisler, ", ")
				}
				l.onLog("Bulundu: " + ad + " (" + sonuc.Address.String() + ") -> " + liste)
			}
			if l.onState != nil {
				l.onState()
			}
		})
		l.mu.Lock()
		l.taraniyor = false
		l.mu.Unlock()
		if err != nil {
			l.hataKur(err.Error())
			l.onLog("Tarama hatasi: " + err.Error())
		}
		if l.onState != nil {
			l.onState()
		}
	}()
}

func (l *BleLink) TaramayiDurdur() {
	l.mu.Lock()
	taraniyor := l.taraniyor
	adapter := l.adapter
	l.mu.Unlock()
	if !taraniyor || adapter == nil {
		return
	}
	_ = adapter.StopScan()
}

// Baglan: adres ile baglanir, servis/karakteristikler bulunur ve bildirim
// aboneligi acilir. Baglanti ancak bildirimler acildiginda "hazir" sayilir —
// Android surumundeki CCCD onayinin karsiligi.
func (l *BleLink) Baglan(adres, ad string) error {
	if err := l.hazirla(); err != nil {
		l.onLog("Bluetooth kullanilamiyor: " + err.Error())
		return err
	}
	l.TaramayiDurdur()
	l.mu.Lock()
	l.istenen = true
	l.sonAdres = adres
	if ad != "" {
		l.sonAd = ad
	}
	l.mu.Unlock()
	return l.ac(adres)
}

func (l *BleLink) ac(adres string) error {
	l.acMu.Lock()
	if l.aciliyor {
		l.acMu.Unlock()
		return errors.New("baglanma islemi suruyor")
	}
	l.aciliyor = true
	l.acMu.Unlock()
	defer func() {
		l.acMu.Lock()
		l.aciliyor = false
		l.acMu.Unlock()
	}()

	l.setDurum(Baglaniyor)
	l.onLog("BLE baglaniliyor: " + adres)

	mac, err := bluetooth.ParseMAC(strings.ToUpper(adres))
	if err != nil {
		l.setDurum(Kopuk)
		l.onLog("Gecersiz BLE adresi: " + adres)
		return err
	}
	hedef := bluetooth.Address{MACAddress: bluetooth.MACAddress{MAC: mac}}

	l.mu.Lock()
	adapter := l.adapter
	l.mu.Unlock()
	if adapter == nil {
		return errors.New("bluetooth adaptoru yok")
	}

	cihaz, err := adapter.Connect(hedef, bluetooth.ConnectionParams{})
	if err != nil {
		// Isletim sistemi cihazi henuz tanimiyorsa once gormesi gerekir:
		// kisa bir tarama yapip yeniden denenir.
		if l.taramaIleBul(adres) {
			cihaz, err = adapter.Connect(hedef, bluetooth.ConnectionParams{})
		}
	}
	if err != nil {
		l.setDurum(Kopuk)
		l.hataKur(err.Error())
		l.onLog("BLE baglantisi kurulamadi: " + err.Error())
		return err
	}

	// Cihazin TUM GATT tablosu okunur ve gunluge yazilir. Yalnizca ffe0
	// istenirse (Android surumunun yaptigi gibi) eksik servis "bulunamadi"
	// diye doner ve nedeni gorunmez; burada once liste cikarilir, sonra
	// uygun kanal secilir.
	servisler, err := cihaz.DiscoverServices(nil)
	if err != nil || len(servisler) == 0 {
		mesaj := "servis listesi okunamadi"
		if err != nil {
			mesaj = err.Error()
		}
		_ = cihaz.Disconnect()
		l.setDurum(Kopuk)
		l.hataKur(mesaj)
		l.onLog("GATT servisleri okunamadi: " + mesaj)
		l.onLog("Ipucu: cihaz baska bir cihaza (telefona) bagliysa ikinci " +
			"baglantiyi kabul etmez. Sorun surerse eslesme onbellegini " +
			"temizleyin: bluetoothctl remove " + adres)
		return errors.New("servis yok")
	}

	bildirim, yazma, servisAdi := l.kanalBul(cihaz, servisler)
	if bildirim == nil {
		_ = cihaz.Disconnect()
		l.setDurum(Kopuk)
		l.hataKur("veri karakteristigi bulunamadi")
		l.onLog("Cihazda bildirim gonderebilen bir karakteristik bulunamadi.")
		return errors.New("karakteristik yok")
	}

	l.mu.Lock()
	l.cihaz = &cihaz
	l.yazKar = yazma
	l.okuKar = bildirim
	l.sonAdres = adres
	l.mu.Unlock()
	l.hataKur("")
	l.setDurum(Bagli)
	if yazma == nil {
		l.onLog("Veri akisi acildi (servis " + servisAdi + "); yazma kanali yok, komut gonderilemez.")
	} else {
		l.onLog("Veri akisi acildi, BLE baglantisi hazir (servis " + servisAdi + ").")
	}
	return nil
}

// Genel BLE servisleri: cihaz bilgisi, pil, DFU gibi standart servisler veri
// kanali olamaz, aramada atlanirlar.
var genelServisler = map[string]bool{
	"00001800-0000-1000-8000-00805f9b34fb": true, // Generic Access
	"00001801-0000-1000-8000-00805f9b34fb": true, // Generic Attribute
	"00001804-0000-1000-8000-00805f9b34fb": true, // Tx Power
	"0000180a-0000-1000-8000-00805f9b34fb": true, // Device Information
	"0000180f-0000-1000-8000-00805f9b34fb": true, // Battery
	"00001805-0000-1000-8000-00805f9b34fb": true, // Current Time
	"0000fe59-0000-1000-8000-00805f9b34fb": true, // Nordic DFU
}

// Bilinen bildirim (veri) kanallari: once bunlar denenir, boylece ayni
// servisteki baska karakteristiklere gereksiz abonelik acilmaz.
//
//	ffe1 : HM-10 tipi moduller (Android surumunun bekledigi kanal)
//	fec8 : Telink fee7 profili — HWS1000 HW 2.11 / FW 1.40 bu kanali kullanir
var bilinenBildirimUUID = []string{
	"0000ffe1-0000-1000-8000-00805f9b34fb",
	"0000fec8-0000-1000-8000-00805f9b34fb",
	"0000fff1-0000-1000-8000-00805f9b34fb",
	"6e400003-b5a3-f393-e0a9-e50e24dcca9e", // Nordic UART TX
	"49535343-1e4d-4bd9-ba61-23c647249616", // Microchip saydam UART
}

// Bilinen saydam seri (UART) kanallari. Once HWS1000'in Android surumunde
// kullanilan ffe0/ffe1/ffe2 denenir; cihaz baska bir modul kullaniyorsa
// yaygin diger kanallara bakilir.
var bilinenYazmaUUID = []string{
	"0000ffe2-0000-1000-8000-00805f9b34fb",
	"0000fec7-0000-1000-8000-00805f9b34fb", // Telink fee7 profili: komut kanali
	"0000ffe1-0000-1000-8000-00805f9b34fb", // HM-10: ayni karakteristik hem okur hem yazar
	"0000fff2-0000-1000-8000-00805f9b34fb",
	"6e400002-b5a3-f393-e0a9-e50e24dcca9e", // Nordic UART RX
	"49535343-8841-43f4-a8d4-ecbe34729bb3", // Microchip saydam UART
}

// kanalBul: veri (bildirim) ve komut (yazma) karakteristiklerini bulur.
//
// Karakteristigin bildirim destekleyip desteklemedigi kutuphane uzerinden
// sorulamadigi icin dogrudan abonelik denenir: desteklemeyen karakteristik
// hata dondurur, acilan abonelik ise zaten kullanmak istedigimiz kanaldir.
// Cihaza hicbir sey YAZILMAZ; yazma kanali yalnizca UUID'sine gore secilir.
func (l *BleLink) kanalBul(cihaz bluetooth.Device, servisler []bluetooth.DeviceService) (
	*bluetooth.DeviceCharacteristic, *bluetooth.DeviceCharacteristic, string) {

	l.mu.Lock()
	l.nesil++
	nesil := l.nesil
	l.mu.Unlock()

	bildirimIsleyici := func(buf []byte) {
		l.mu.Lock()
		gecerli := l.nesil == nesil
		l.mu.Unlock()
		if !gecerli {
			return
		}
		cp := make([]byte, len(buf))
		copy(cp, buf)
		l.onBytes(cp)
	}

	// Servis sirasi: once bilinen seri profilleri (ffe0, fee7), sonra genel
	// olmayan digerleri. Cihaz hangi modulu kullaniyorsa ona denk gelir.
	bilinenServisler := []string{
		l.servisUUID.String(),                  // ffe0 (Android surumunun bekledigi)
		"0000fee7-0000-1000-8000-00805f9b34fb", // Telink: HWS1000 HW 2.11 / FW 1.40
		"0000fff0-0000-1000-8000-00805f9b34fb",
		"6e400001-b5a3-f393-e0a9-e50e24dcca9e", // Nordic UART
	}
	sirali := make([]bluetooth.DeviceService, 0, len(servisler))
	eklendi := map[string]bool{}
	for _, hedef := range bilinenServisler {
		for _, srv := range servisler {
			if srv.UUID().String() == hedef && !eklendi[hedef] {
				sirali = append(sirali, srv)
				eklendi[hedef] = true
			}
		}
	}
	for _, srv := range servisler {
		u := srv.UUID().String()
		if eklendi[u] || genelServisler[u] {
			continue
		}
		sirali = append(sirali, srv)
	}
	l.onLog(fmt.Sprintf("GATT: %d servis bulundu.", len(servisler)))

	for _, srv := range sirali {
		servisAdi := kisaUUID(srv.UUID().String())
		karakterler, err := srv.DiscoverCharacteristics(nil)
		if err != nil {
			l.onLog("GATT: servis " + servisAdi + " karakteristikleri okunamadi: " + err.Error())
			continue
		}
		adlar := make([]string, 0, len(karakterler))
		for i := range karakterler {
			adlar = append(adlar, kisaUUID(karakterler[i].UUID().String()))
		}
		l.onLog("GATT: servis " + servisAdi + " -> " + strings.Join(adlar, ", "))

		// Bildirim kanali: once bilinen kanallar, sonra sirayla hepsi denenir.
		sira := make([]int, 0, len(karakterler))
		secildi := map[int]bool{}
		for _, hedef := range bilinenBildirimUUID {
			for i := range karakterler {
				if karakterler[i].UUID().String() == hedef && !secildi[i] {
					sira = append(sira, i)
					secildi[i] = true
				}
			}
		}
		for i := range karakterler {
			if !secildi[i] {
				sira = append(sira, i)
			}
		}
		for _, i := range sira {
			kar := karakterler[i]
			if err := kar.EnableNotifications(bildirimIsleyici); err != nil {
				continue // bu karakteristik bildirim gondermiyor
			}
			secilen := &karakterler[i]
			l.onLog("GATT: veri kanali " + kisaUUID(kar.UUID().String()) +
				" (servis " + servisAdi + ")")
			return secilen, yazmaKanali(karakterler, secilen), servisAdi
		}
	}
	return nil, nil, ""
}

// yazmaKanali: komutlarin yazilacagi karakteristik. Bilinen UUID'ler
// sirayla aranir; hicbiri yoksa ayni servisteki baska bir karakteristik
// kullanilir (HM-10 tipi modullerde okuma ve yazma ayni karakteristiktir).
func yazmaKanali(karakterler []bluetooth.DeviceCharacteristic,
	bildirim *bluetooth.DeviceCharacteristic) *bluetooth.DeviceCharacteristic {

	for _, hedef := range bilinenYazmaUUID {
		for i := range karakterler {
			if karakterler[i].UUID().String() == hedef {
				return &karakterler[i]
			}
		}
	}
	for i := range karakterler {
		if karakterler[i].UUID().String() != bildirim.UUID().String() {
			return &karakterler[i]
		}
	}
	return bildirim
}

// kisaUUID: 16 bitlik standart UUID'leri kisa yazar (0000ffe1-... -> ffe1);
// gunluk okunur kalsin.
func kisaUUID(u string) string {
	if strings.HasPrefix(u, "0000") && strings.HasSuffix(u, "-0000-1000-8000-00805f9b34fb") {
		return strings.TrimPrefix(u[:8], "0000")
	}
	return u
}

// taramaIleBul: isletim sisteminin cihazi gormesi icin kisa tarama.
func (l *BleLink) taramaIleBul(adres string) bool {
	l.mu.Lock()
	adapter := l.adapter
	l.mu.Unlock()
	if adapter == nil {
		return false
	}
	bulundu := false
	bitti := make(chan struct{})
	go func() {
		select {
		case <-time.After(8 * time.Second):
			_ = adapter.StopScan()
		case <-bitti:
		}
	}()
	_ = adapter.Scan(func(a *bluetooth.Adapter, sonuc bluetooth.ScanResult) {
		if strings.EqualFold(sonuc.Address.String(), adres) {
			bulundu = true
			_ = a.StopScan()
		}
	})
	close(bitti)
	return bulundu
}

func (l *BleLink) Kes(unut bool) {
	l.mu.Lock()
	cihaz := l.cihaz
	l.cihaz = nil
	l.yazKar = nil
	l.okuKar = nil
	l.nesil++
	if unut {
		l.istenen = false
	}
	l.mu.Unlock()
	if cihaz != nil {
		if err := cihaz.Disconnect(); err != nil {
			// Baglanti isletim sistemi tarafinda kapanmadiysa kullanici
			// bunu bilmeli: cihaz hala bagli gorunur ve yeni oturum
			// kabul etmeyebilir.
			l.onLog("BLE baglantisi kapatilamadi: " + err.Error())
		}
	}
	l.setDurum(Kopuk)
	if unut {
		l.onLog("BLE baglantisi kullanici tarafindan kesildi.")
	}
}

// Gonder: AT komutunu ffe2'ye yazar. BLE paketi 20 bayttan uzun olamayacagi
// icin komut parcalara bolunur.
func (l *BleLink) Gonder(b []byte) bool {
	l.mu.Lock()
	kar := l.yazKar
	l.mu.Unlock()
	if kar == nil {
		return false
	}
	for i := 0; i < len(b); i += 20 {
		son := i + 20
		if son > len(b) {
			son = len(b)
		}
		parca := b[i:son]
		if _, err := kar.WriteWithoutResponse(parca); err != nil {
			if _, err2 := kar.Write(parca); err2 != nil {
				l.onLog(fmt.Sprintf("BLE yazma hatasi: %v", err2))
				// Yazma basarisizsa baglanti fiilen yoktur: "bagli"
				// gorunmeye devam etmesin, gozcu yeniden kursun.
				l.kopukIsaretle("yazma basarisiz")
				return false
			}
		}
	}
	return true
}

// kopukIsaretle: baglantiyi kopuk sayar ve temizler. "istenen" bayragina
// dokunmaz; gozcu otomatik olarak yeniden baglanir.
func (l *BleLink) kopukIsaretle(neden string) {
	l.mu.Lock()
	cihaz := l.cihaz
	zatenKopuk := l.cihaz == nil && l.durum == Kopuk
	l.cihaz = nil
	l.yazKar = nil
	l.okuKar = nil
	l.nesil++
	l.mu.Unlock()
	if zatenKopuk {
		return
	}
	if cihaz != nil {
		go func() { _ = cihaz.Disconnect() }()
	}
	l.hataKur(neden)
	l.setDurum(Kopuk)
}

// sagligiIzle: BLE baglantisini yan etkisiz yoklar.
//
// BlueZ, baglanti kopunca cihaz nesnesini bazen "Connected" ozelligi icin
// bir degisiklik sinyali yaymadan tumden siliyor. O durumda kutuphanenin
// kopma geri cagrisi HIC gelmiyor: program "bagli" gostermeye devam ediyor,
// ama ne veri geliyor ne komut gidiyor. Burada karakteristigin MTU ozelligi
// okunur (cihaza hicbir sey yazmaz); nesne yoksa hata doner ve baglanti
// kopuk sayilir.
func (l *BleLink) sagligiIzle() {
	for {
		time.Sleep(bleSaglikAralik)
		l.mu.Lock()
		durum := l.durum
		kar := l.okuKar
		if kar == nil {
			kar = l.yazKar
		}
		l.mu.Unlock()
		if durum != Bagli || kar == nil {
			continue
		}
		if _, err := kar.GetMTU(); err != nil {
			l.onLog("BLE baglantisi yanit vermiyor (" + err.Error() + "); kopuk sayiliyor.")
			l.kopukIsaretle("baglanti yanit vermiyor")
		}
	}
}

// gozcu: kopan ama hala istenen baglantiyi yeniden kurar. Bekleme suresi
// ard arda basarisizlikta iki katina cikar (en cok 30 sn).
func (l *BleLink) gozcu() {
	bekleme := bleIlkYeniden
	for {
		time.Sleep(bekleme)
		l.mu.Lock()
		durum, istenen, oto, adres, acildi := l.durum, l.istenen, l.otoBaglan, l.sonAdres, l.acildi
		l.mu.Unlock()
		if !acildi || !istenen || !oto || adres == "" {
			continue
		}
		if durum != Kopuk {
			bekleme = bleIlkYeniden
			continue
		}
		l.onLog("BLE yeniden baglanma deneniyor...")
		if err := l.ac(adres); err == nil {
			bekleme = bleIlkYeniden
		} else if bekleme < bleEnGecYeniden {
			bekleme *= 2
			if bekleme > bleEnGecYeniden {
				bekleme = bleEnGecYeniden
			}
		}
	}
}
