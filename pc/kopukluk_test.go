package main

import (
	"testing"
	"time"
)

// Android: ArayuzTest.kt ile ayni senaryolar; iki surum ayni yerde boler.

func zamanMs(ms int64) time.Time { return time.Unix(0, 0).Add(time.Duration(ms) * time.Millisecond) }

func TestKesintisizAkistaKopuklukYok(t *testing.T) {
	var k KopuklukIzleyici
	ms := int64(1_000)
	for i := 0; i < 50; i++ {
		if k.Olcum(zamanMs(ms), 2) {
			t.Fatalf("%d. olcumde beklenmeyen kopukluk", i)
		}
		ms += 2_000
	}
	if k.Esik(2) != 20*time.Second || k.Esik(60) != 180*time.Second {
		t.Fatalf("esik: %v %v", k.Esik(2), k.Esik(60))
	}
}

func TestUzunSessizlikVeBaglantiKopmasiCizgiyiBoler(t *testing.T) {
	var k KopuklukIzleyici
	adimlar := []struct {
		ms    int64
		kopuk bool
		once  func()
	}{
		{1_000, false, nil},
		{3_000, false, nil},
		{28_000, true, nil}, // 25 sn ses yok
		{30_000, false, nil},
		{32_000, true, k.BaglantiKoptu}, // kopma: sure kisa olsa da kopukluk
		{34_000, false, nil},
	}
	for i, a := range adimlar {
		if a.once != nil {
			a.once()
		}
		if got := k.Olcum(zamanMs(a.ms), 2); got != a.kopuk {
			t.Fatalf("%d. adim: kopuk=%v, beklenen %v", i, got, a.kopuk)
		}
	}
}

func TestCihazinKendiAraligiOgrenilir(t *testing.T) {
	var k KopuklukIzleyici
	if k.Olcum(zamanMs(1_000), 2) {
		t.Fatal("ilk olcum kopuk olamaz")
	}
	if !k.Olcum(zamanMs(61_000), 2) {
		t.Fatal("ilk uzun aralik beklenmedik: kopukluk olmali")
	}
	if k.Olcum(zamanMs(121_000), 2) {
		t.Fatal("ikinci benzer aralik ogrenilmeliydi")
	}
	if k.Olcum(zamanMs(181_000), 2) {
		t.Fatal("ogrenilmis aralikta kopukluk olmamali")
	}
	if k.Esik(2) != 180*time.Second {
		t.Fatalf("ogrenilen esik: %v", k.Esik(2))
	}
	k.AralikDegisti()
	if k.Esik(2) != 20*time.Second {
		t.Fatalf("aralik degisince esik: %v", k.Esik(2))
	}
}
