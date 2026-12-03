package main

import "testing"

// Android BleTasiyici.sinyalIsle ile ayni: ortalama = (ortalama + yeni) / 2,
// tam sayiya yarim yukari yuvarlanir (Kotlin roundToInt).
func TestSinyalOrtalamasiAndroidIleAyni(t *testing.T) {
	s := yeniSinyalOlcer()
	if s.Deger() != nil || s.Okunamiyor() {
		t.Fatal("bos olcer deger vermemeli")
	}
	for i, d := range []struct{ okuma, beklenen int }{
		{-60, -60},
		{-70, -65},
		{-80, -72}, // -72.5 -> -72 (yarim yukari)
		{-41, -57}, // -56.75 -> -57
	} {
		s.Isle(d.okuma)
		if got := *s.Deger(); got != d.beklenen {
			t.Fatalf("%d. okuma: %d, beklenen %d", i, got, d.beklenen)
		}
	}
	s.Sifirla()
	if s.Deger() != nil {
		t.Fatal("sifirlaninca deger kalmamali")
	}
}

func TestSinyalOkunamiyor(t *testing.T) {
	s := yeniSinyalOlcer()
	for i := 1; i < sinyalHataSiniri; i++ {
		s.Hata(false)
		if s.Okunamiyor() {
			t.Fatalf("%d hatada okunamiyor denmemeli", i)
		}
	}
	s.Hata(false)
	if !s.Okunamiyor() {
		t.Fatal("hic okunamadan sinira ulasinca okunamiyor denmeli")
	}
	s.Isle(-50)
	if s.Okunamiyor() || *s.Deger() != -50 {
		t.Fatal("basarili okuma durumu duzeltmeli")
	}
	// Okuma varken gecici hatalar son ortalamayi silmez.
	for i := 0; i < 5; i++ {
		s.Hata(false)
	}
	if s.Okunamiyor() || *s.Deger() != -50 {
		t.Fatal("gecici hata son degeri korumali")
	}
	// Sistem desteklemiyorsa hemen soylenir.
	d := yeniSinyalOlcer()
	d.Hata(true)
	if !d.Okunamiyor() {
		t.Fatal("desteklenmeyen sistem hemen okunamiyor demeli")
	}
}
