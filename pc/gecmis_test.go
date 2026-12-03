package main

import (
	"math"
	"path/filepath"
	"strconv"
	"testing"
	"time"
)

// Grafik balonu degeri cihazin yazdigi metinle gosterir (Android: Gecmis).
// Arayuz metni JS toFixed ile yeniden kurar; kurala uymayan metin ayrica
// saklanir.
func TestMetinBasamagi(t *testing.T) {
	durumlar := []struct {
		metin string
		v     float64
		b     int8
	}{
		{"51.70", 51.7, 2},
		{"21.5", 21.5, 1},
		{"-12", -12, 0},
		{"0", 0, 0},
		{"1005.9", 1005.9, 1},
		{"021.5", 21.5, -2},
		{"+22.3", 22.3, -2},
		{"-0.0", math.Copysign(0, -1), -2},
		{"1e3", 1000, -2},
		{" 21.5", 21.5, -2},
	}
	for _, d := range durumlar {
		if got := metinBasamagi(d.metin, d.v); got != d.b {
			t.Errorf("metinBasamagi(%q) = %d, beklenen %d", d.metin, got, d.b)
		}
	}
}

// Gecmis sinira ulasip bastan kirpildiginda ondalik bilgisi ve ozel
// metinler olcumlerle hizali kalir.
func TestGecmisKirpilincaMetinlerHizaliKalir(t *testing.T) {
	klasor := t.TempDir()
	m := NewMerkez(filepath.Join(klasor, "kayitlar"), LoadSettings(klasor))
	defer m.Kapat()
	m.gecmisSinir = 4
	metinler := []string{"+1.0", "2.50", "3", "+4.0", "5.00", "6.1"}
	t0 := time.Now()
	for i, metin := range metinler {
		o := &Olcum{Deger: map[string]string{"T": metin}, Tarih: "-", Saat: "-"}
		m.olcumGeldi(o, t0.Add(time.Duration(i)*2*time.Second))
	}
	g := m.Gecmis()
	if len(g.MS) != 4 || len(g.Basamak["T"]) != 4 || len(g.Seri["T"]) != 4 {
		t.Fatalf("boyutlar: ms %d, basamak %d, seri %d", len(g.MS), len(g.Basamak["T"]), len(g.Seri["T"]))
	}
	// Kalanlar: "3", "+4.0", "5.00", "6.1"
	istenen := []int8{0, -2, 2, 1}
	for i, b := range istenen {
		if g.Basamak["T"][i] != b {
			t.Fatalf("basamak[%d] = %d, beklenen %d", i, g.Basamak["T"][i], b)
		}
	}
	if len(g.Ozel["T"]) != 1 || g.Ozel["T"][1] != "+4.0" {
		t.Fatalf("ozel metinler kaymadi: %v", g.Ozel["T"])
	}
	// Metin geri kurulabiliyor: sayisal kopya + basamak = cihaz metni.
	if s := strconv.FormatFloat(*g.Seri["T"][2], 'f', int(g.Basamak["T"][2]), 64); s != "5.00" {
		t.Fatalf("geri kurulan metin %q", s)
	}
	// Gelmeyen alanin basamagi -1'dir.
	if g.Basamak["RH"][0] != -1 || g.Seri["RH"][0] != nil {
		t.Fatalf("gelmeyen alan: %v %v", g.Basamak["RH"][0], g.Seri["RH"][0])
	}
}
