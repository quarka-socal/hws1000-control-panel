package main

import (
	"errors"
	"math"
	"time"
)

// Bagli BLE baglantisinin sinyal gucu (RSSI, dBm). Android surumundeki
// BleTasiyici.sinyal'in karsiligidir: deger son okumalarin ustel ortalamasidir
// ve uzakligi kabaca anlatan kademeyle gosterilir.
//
// Cihaz bagliyken reklam yayini yapmaz (olculdu: bagli HWS1000 taramada hic
// gorunmuyor); bu yuzden taramadaki sinyal bagli cihaz icin tazelenmez. Deger
// baglantinin kendisinden okunur: Linux'ta denetleyiciye HCI "Read RSSI"
// komutu yazilir (sinyal_linux.go). Windows bagli cihazin sinyal gucunu
// bildiren bir arayuz sunmaz (sinyal_diger.go).

// errSinyalDesteklenmiyor: isletim sistemi bagli baglantinin sinyal gucunu
// bildirmiyor ya da okumaya izin vermiyor.
var errSinyalDesteklenmiyor = errors.New("sinyal gucu bu sistemde okunamiyor")

// sinyalAraligi: bagli baglantinin sinyali bu aralikla okunur (Android: ekran
// acikken iki saniye).
const sinyalAraligi = 2 * time.Second

// sinyalHataSiniri: bu baglantida hic okunamadan art arda bu kadar okuma
// basarisiz olursa arayuz "olculuyor"da kalmaz, "okunamiyor" der.
const sinyalHataSiniri = 3

// SinyalOlcer: son okumalarin ustel ortalamasi. Tek okuma birkac dB oynar;
// her yeni okuma ortalamayla yari yariya karistirilir (Android:
// sinyalIsle — ortalama = (ortalama + yeni) / 2). Kilitleme cagiranin isidir
// (Merkez.mu).
type SinyalOlcer struct {
	ortalama   float64 // NaN: bu baglantida henuz okuma yok
	hata       int     // art arda basarisiz okuma
	okunamiyor bool
}

func yeniSinyalOlcer() SinyalOlcer { return SinyalOlcer{ortalama: math.NaN()} }

// Isle: yeni okuma.
func (s *SinyalOlcer) Isle(dbm int) {
	if math.IsNaN(s.ortalama) {
		s.ortalama = float64(dbm)
	} else {
		s.ortalama = (s.ortalama + float64(dbm)) / 2
	}
	s.hata = 0
	s.okunamiyor = false
}

// Hata: okuma basarisiz. Basarisiz okuma baglantinin koptugu anlamina gelmez
// (baglanti sagligi ayrica yoklanir); son ortalama korunur.
func (s *SinyalOlcer) Hata(destekYok bool) {
	s.hata++
	if destekYok || (math.IsNaN(s.ortalama) && s.hata >= sinyalHataSiniri) {
		s.okunamiyor = true
	}
}

// Sifirla: baglanti koptu ya da yeni baglanti kuruldu.
func (s *SinyalOlcer) Sifirla() { *s = yeniSinyalOlcer() }

// Deger: ortalamanin tam sayi karsiligi (Kotlin roundToInt gibi: yarim
// yukari); okuma yoksa nil.
func (s *SinyalOlcer) Deger() *int {
	if math.IsNaN(s.ortalama) {
		return nil
	}
	v := int(math.Floor(s.ortalama + 0.5))
	return &v
}

// Okunamiyor: sistem sinyal gucunu bildirmiyor ya da hic okunamadi.
func (s *SinyalOlcer) Okunamiyor() bool { return s.okunamiyor }

// sinyalDongusu: baglanti surerken sinyal gucunu iki saniyede bir okur.
// Okuma baglantiya, akisa ve BlueZ'e dokunmaz; yalnizca denetleyiciden bir
// deger alinir.
func (m *Merkez) sinyalDongusu() {
	for {
		time.Sleep(sinyalAraligi)
		m.mu.Lock()
		deneme := m.denemeBagli
		m.mu.Unlock()
		if deneme {
			continue // --deneme: sinyal /api/deneme ile verilir
		}
		if m.ble.Durum() != Bagli {
			m.mu.Lock()
			m.sinyal.Sifirla()
			m.mu.Unlock()
			continue
		}
		dbm, err := baglantiSinyali(m.ble.SonAdres())
		m.mu.Lock()
		if err == nil {
			m.sinyal.Isle(dbm)
		} else {
			m.sinyal.Hata(errors.Is(err, errSinyalDesteklenmiyor))
		}
		m.mu.Unlock()
	}
}
