package main

import (
	"fmt"
	"net/http/httptest"
	"path/filepath"
	"strings"
	"sync"
	"testing"
)

// TestYukAltindaYarisYok: ARAYUZ_YONERGESI bolum 5 — "-race altinda yuk
// testinde yaris yok". `go test -race` ile calistirildiginda anlamlidir.
//
// Gercek kullanimdaki eszamanlilik canlandirilir: cerceveler akarken
// arayuz durumu, gecmisi ve gunlugu okur, canli akis abonesi olaylari
// tuketir, kullanici ayarlari (HTTP ucu uzerinden) degistirir ve kayit
// acilip kapanir. BLE donanimina dokunulmaz (Basla cagrilmaz).
func TestYukAltindaYarisYok(t *testing.T) {
	klasor := t.TempDir()
	m := NewMerkez(filepath.Join(klasor, "kayitlar"), LoadSettings(klasor))
	h := yonlendirici(m, func() {}, true)

	bitti := make(chan struct{})
	var wg sync.WaitGroup
	calistir := func(is func(i int)) {
		wg.Add(1)
		go func() {
			defer wg.Done()
			for i := 0; ; i++ {
				select {
				case <-bitti:
					return
				default:
				}
				is(i)
			}
		}()
	}

	// Canli akis abonesi (tarayici sekmesi): olaylari tuketir, arada birakip
	// yeniden abone olur.
	calistir(func(i int) {
		ch := m.Abone()
		for j := 0; j < 50; j++ {
			select {
			case <-ch:
			case <-bitti:
				m.AboneligiBirak(ch)
				return
			}
		}
		m.AboneligiBirak(ch)
	})
	// Arayuz okumalari.
	for k := 0; k < 3; k++ {
		calistir(func(i int) {
			_ = m.Durum()
			_ = m.Gecmis()
			_ = m.Gunluk()
		})
	}
	// Ayar degisiklikleri (HTTP ucu) ve tema betigi.
	calistir(func(i int) {
		govde := fmt.Sprintf(`{"kayitAraligi":%d,"gondermeAraligi":%d,"tema":%q,"dil":%q,"grafikAraligi":%d,"tumCihazlar":%t}`,
			i%3, 1+i%5, []string{"acik", "koyu"}[i%2], []string{"tr", "en"}[i%2], i%3, i%2 == 0)
		h.ServeHTTP(httptest.NewRecorder(), httptest.NewRequest("POST", "/api/ayar", strings.NewReader(govde)))
		h.ServeHTTP(httptest.NewRecorder(), httptest.NewRequest("GET", "/tema.js", nil))
		h.ServeHTTP(httptest.NewRecorder(), httptest.NewRequest("GET", "/api/durum", nil))
	})
	// Kayit ac/kapa ve "bagli" gorunumu.
	calistir(func(i int) {
		if i%2 == 0 {
			m.KayitBaslat()
		} else {
			m.KayitDurdur()
		}
		m.DenemeBaglantisi(i%3 == 0)
		dbm := -40 - i%60
		m.DenemeSinyali(&dbm, i%17 == 0)
	})

	// Cerceve akisi (tek kaynak: BLE bildirimleri sirayla gelir).
	for i := 0; i < 1000; i++ {
		ham := fmt.Sprintf(`{"id":"HWS1","params":{"T":%d.%d,"RH":51.%02d,"U_P":1,"AP":1005.9}},"method":"thing.event.property.post"}`,
			20+i%5, i%10, i%100)
		b := []byte(ham + "\r\n")
		for j := 0; j < len(b); j += 20 {
			m.DenemeBaytlari(b[j:min(j+20, len(b))])
		}
	}
	close(bitti)
	wg.Wait()
	m.Kapat()

	if g := m.Gecmis(); len(g.MS) == 0 || len(g.Kopuk) != len(g.MS) || len(g.Basamak["T"]) != len(g.MS) {
		t.Fatalf("gecmis tutarsiz: %d olcum, %d kopukluk isareti, %d basamak",
			len(g.MS), len(g.Kopuk), len(g.Basamak["T"]))
	}
}
