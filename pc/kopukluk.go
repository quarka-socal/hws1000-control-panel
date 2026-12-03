package main

import "time"

// KopuklukIzleyici: grafik icin olcum akisindaki kopukluklari belirler
// (Android: veri/Kopukluk.kt — kurallar ve esikler birebir aynidir).
// Kopuklugun ARDINDAN gelen ilk olcum yeni bir cizgi parcasinin basidir,
// aradaki bosluktan duz cizgi gecirilmez. Kayit dosyasina hicbir sey yazmaz.
//
// Kopukluk sayilanlar:
//   - baglanti koptu (BaglantiKoptu); yeniden baglanilinca gelen ilk olcum
//     yeni parcadir,
//   - iki olcum arasindaki sure beklenen araligin 3 katini (en az 20 sn)
//     asti: baglanti "bagli" gorunurken cihaz susmus olabilir.
//
// Beklenen aralik cihaza yazilan gonderme araligidir. Cihaz baska bir
// aralikla gonderiyorsa ust uste benzer iki uzun aralik gorulunce o aralik
// ogrenilir; yoksa 60 sn'lik akista her olcum kopuk sayilirdi.
//
// Zaman olarak time.Now() kullanilir; Go bu degerde tekduze saati de tasir,
// bilgisayarin saati ileri geri alinsa da sure dogru olculur. Kilitleme
// cagiranin isidir (Merkez.mu).
type KopuklukIzleyici struct {
	son        time.Time
	oncekiFark time.Duration
	ogrenilen  time.Duration
	bekleyen   bool
}

// enKisaKopuklukEsigi: BLE'nin kisa takilmalari kopukluk sayilmaz.
const enKisaKopuklukEsigi = 20 * time.Second

// Esik: kopukluk sayilan sessizlik; beklenenSn cihaza yazilan gonderme araligi.
func (k *KopuklukIzleyici) Esik(beklenenSn int) time.Duration {
	e := enKisaKopuklukEsigi
	if d := 3 * time.Duration(beklenenSn) * time.Second; d > e {
		e = d
	}
	if d := 3 * k.ogrenilen; d > e {
		e = d
	}
	return e
}

// BaglantiKoptu: bir sonraki olcum yeni parcanin basidir.
func (k *KopuklukIzleyici) BaglantiKoptu() { k.bekleyen = true }

// AralikDegisti: gonderme araligi degisti ya da yeni baglanti kuruldu (cihaza
// yeni aralik yazildi); ogrenilen aralik gecersizdir.
func (k *KopuklukIzleyici) AralikDegisti() {
	k.ogrenilen = 0
	k.oncekiFark = 0
}

// Olcum: yeni olcum geldi; bu olcumden ONCE kopukluk varsa true.
func (k *KopuklukIzleyici) Olcum(t time.Time, beklenenSn int) bool {
	onceki := k.son
	k.son = t
	if onceki.IsZero() {
		k.bekleyen = false
		return false
	}
	fark := t.Sub(onceki)
	if k.bekleyen {
		// Kopus suresi bir gonderme araligi ornegi degildir.
		k.oncekiFark = 0
		k.bekleyen = false
		return true
	}
	esikOnce := k.Esik(beklenenSn)
	if fark > esikOnce && k.oncekiFark > esikOnce && mutlak(fark-k.oncekiFark) <= enBuyuk(fark, k.oncekiFark)/4 {
		k.ogrenilen = enKucuk(fark, k.oncekiFark)
	}
	k.oncekiFark = fark
	return fark > k.Esik(beklenenSn)
}

func mutlak(d time.Duration) time.Duration {
	if d < 0 {
		return -d
	}
	return d
}

func enBuyuk(a, b time.Duration) time.Duration {
	if a > b {
		return a
	}
	return b
}

func enKucuk(a, b time.Duration) time.Duration {
	if a < b {
		return a
	}
	return b
}
