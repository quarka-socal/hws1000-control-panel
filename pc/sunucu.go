package main

import (
	"compress/gzip"
	"embed"
	"encoding/json"
	"fmt"
	"io"
	"io/fs"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"time"
)

//go:embed web
var arayuzFS embed.FS

// yonlendirici: arayuz dosyalari + JSON ucu. Sunucu YALNIZCA 127.0.0.1'i
// dinler (main.go), yani disaridan erisilemez ve aga hicbir sey gondermez.
// deneme: --deneme ile acildiysa cihazsiz deneme ucu (/api/deneme) eklenir.
func yonlendirici(m *Merkez, kapat func(), deneme bool) http.Handler {
	mux := http.NewServeMux()
	icerik, _ := fs.Sub(arayuzFS, "web")
	mux.Handle("/", onbelleksiz(http.FileServer(http.FS(icerik))))

	// Tema ve dil, sayfa ilk kez boyanmadan ONCE uygulanir (index.html'de
	// <head> icindeki bloklayan betik): acik tema secildiyse sayfa acilirken
	// bir an bile koyu gorunmez, dil de ilk karede dogrudur.
	mux.HandleFunc("/tema.js", func(w http.ResponseWriter, r *http.Request) {
		a := m.ayar.Oku()
		w.Header().Set("Content-Type", "text/javascript; charset=utf-8")
		w.Header().Set("Cache-Control", "no-store")
		fmt.Fprintf(w, "document.documentElement.classList.toggle(\"acik-tema\", %t);\n"+
			"document.documentElement.lang = %q;\n", a.Tema == "acik", a.Dil)
	})

	mux.HandleFunc("/api/imza", func(w http.ResponseWriter, r *http.Request) {
		io.WriteString(w, imzaStr+" "+surum)
	})

	mux.HandleFunc("/api/durum", func(w http.ResponseWriter, r *http.Request) {
		json_(w, m.Durum())
	})

	mux.HandleFunc("/api/gecmis", func(w http.ResponseWriter, r *http.Request) {
		gzipJSON(w, r, m.Gecmis())
	})

	mux.HandleFunc("/api/gunluk", func(w http.ResponseWriter, r *http.Request) {
		gzipJSON(w, r, m.Gunluk())
	})

	// Canli akis. Tarayici baglantiyi kendisi geri kurar (EventSource);
	// pencere kapansa bile sunucu calismaya ve kaydetmeye devam eder.
	mux.HandleFunc("/api/akis", func(w http.ResponseWriter, r *http.Request) {
		bosaltici, ok := w.(http.Flusher)
		if !ok {
			http.Error(w, "akis desteklenmiyor", http.StatusInternalServerError)
			return
		}
		w.Header().Set("Content-Type", "text/event-stream")
		w.Header().Set("Cache-Control", "no-cache")
		w.Header().Set("Connection", "keep-alive")
		w.WriteHeader(http.StatusOK)

		ilk, _ := json.Marshal(m.Durum())
		w.Write([]byte("event: durum\ndata: "))
		w.Write(ilk)
		w.Write([]byte("\n\n"))
		bosaltici.Flush()

		ch := m.Abone()
		defer m.AboneligiBirak(ch)
		nabiz := time.NewTicker(20 * time.Second)
		defer nabiz.Stop()
		for {
			select {
			case <-r.Context().Done():
				return
			case paket, acik := <-ch:
				if !acik {
					return
				}
				if _, err := w.Write(paket); err != nil {
					return
				}
				bosaltici.Flush()
			case <-nabiz.C:
				if _, err := w.Write([]byte(": nabiz\n\n")); err != nil {
					return
				}
				bosaltici.Flush()
			}
		}
	})

	mux.HandleFunc("/api/komut", func(w http.ResponseWriter, r *http.Request) {
		var g struct {
			Komut string `json:"komut"`
		}
		if !govdeOku(w, r, &g) {
			return
		}
		json_(w, map[string]bool{"tamam": m.Komut(g.Komut)})
	})

	mux.HandleFunc("/api/saat", func(w http.ResponseWriter, r *http.Request) {
		if !govdeOku(w, r, &struct{}{}) {
			return
		}
		json_(w, map[string]bool{"tamam": m.SaatiAyarla()})
	})

	mux.HandleFunc("/api/bilgi", func(w http.ResponseWriter, r *http.Request) {
		if !govdeOku(w, r, &struct{}{}) {
			return
		}
		json_(w, map[string]bool{"tamam": m.CihazBilgisi()})
	})

	mux.HandleFunc("/api/gonderme", func(w http.ResponseWriter, r *http.Request) {
		var g struct {
			Saniye int `json:"saniye"`
		}
		if !govdeOku(w, r, &g) {
			return
		}
		json_(w, map[string]bool{"tamam": m.GondermeAraligi(g.Saniye)})
	})

	mux.HandleFunc("/api/ble/tara", func(w http.ResponseWriter, r *http.Request) {
		var g struct {
			Ac bool `json:"ac"`
		}
		if !govdeOku(w, r, &g) {
			return
		}
		if g.Ac {
			m.ble.Tara()
		} else {
			m.ble.TaramayiDurdur()
		}
		json_(w, map[string]bool{"tamam": true})
	})

	mux.HandleFunc("/api/ble/baglan", func(w http.ResponseWriter, r *http.Request) {
		var g struct {
			Adres string `json:"adres"`
			Ad    string `json:"ad"`
		}
		if !govdeOku(w, r, &g) {
			return
		}
		m.BleBaglan(g.Adres, g.Ad)
		json_(w, map[string]bool{"tamam": true})
	})

	mux.HandleFunc("/api/ble/kes", func(w http.ResponseWriter, r *http.Request) {
		m.BleKes()
		json_(w, map[string]bool{"tamam": true})
	})

	mux.HandleFunc("/api/ayar", func(w http.ResponseWriter, r *http.Request) {
		var g struct {
			OtoBaglan         *bool   `json:"otoBaglan"`
			KayitAraligi      *int    `json:"kayitAraligi"`
			GondermeAraligi   *int    `json:"gondermeAraligi"`
			AkisKendiliginden *bool   `json:"akisKendiliginden"`
			Tema              *string `json:"tema"`
			Dil               *string `json:"dil"`
			GrafikAlani       *string `json:"grafikAlani"`
			GrafikAraligi     *int    `json:"grafikAraligi"`
			TumCihazlar       *bool   `json:"tumCihazlar"`
		}
		if !govdeOku(w, r, &g) {
			return
		}
		if g.OtoBaglan != nil {
			m.OtoBaglanKur(*g.OtoBaglan)
		}
		// Gecersiz degerler (bilinmeyen tema/dil, aralik disi sayi) ayarlarin
		// duzeltme kurallarina takilir; dosyaya hicbir zaman bozuk deger yazilmaz.
		m.ayar.Degistir(func(a *AyarDegerleri) {
			if g.KayitAraligi != nil && *g.KayitAraligi >= 0 {
				a.KayitAraligi = *g.KayitAraligi
			}
			if g.GondermeAraligi != nil && *g.GondermeAraligi >= 1 && *g.GondermeAraligi <= 3600 {
				a.GondermeAraligi = *g.GondermeAraligi
			}
			if g.AkisKendiliginden != nil {
				a.AkisKendiliginden = *g.AkisKendiliginden
			}
			if g.Tema != nil {
				a.Tema = *g.Tema
			}
			if g.Dil != nil {
				a.Dil = *g.Dil
			}
			if g.GrafikAlani != nil && *g.GrafikAlani != "" && len(*g.GrafikAlani) <= 16 {
				a.GrafikAlani = *g.GrafikAlani
			}
			if g.GrafikAraligi != nil {
				a.GrafikAraligi = *g.GrafikAraligi
			}
			if g.TumCihazlar != nil {
				a.TumCihazlar = *g.TumCihazlar
			}
		})
		m.durumYayinla()
		json_(w, map[string]bool{"tamam": true})
	})

	if deneme {
		// Cihazsiz deneme: cerceve BLE bildirimi gibi 20 baytlik parcalar
		// halinde verilir; "bagli" arayuzun bagli gorunumunu acar/kapatir;
		// "hedefler" tarama listesini (sinyal cubuklari) doldurur; "rssi" bagli
		// baglantinin sinyal okumasini, "sinyalOkunamiyor" sistemin sinyali
		// bildirmedigi durumu canlandirir.
		mux.HandleFunc("/api/deneme", func(w http.ResponseWriter, r *http.Request) {
			var g struct {
				Ham              string      `json:"ham"`
				Bagli            *bool       `json:"bagli"`
				Hedefler         *[]BleHedef `json:"hedefler"`
				Rssi             *int        `json:"rssi"`
				SinyalOkunamiyor bool        `json:"sinyalOkunamiyor"`
			}
			if !govdeOku(w, r, &g) {
				return
			}
			if g.Bagli != nil {
				m.DenemeBaglantisi(*g.Bagli)
			}
			if g.Hedefler != nil {
				m.DenemeHedefleri(*g.Hedefler)
			}
			if g.Rssi != nil || g.SinyalOkunamiyor {
				m.DenemeSinyali(g.Rssi, g.SinyalOkunamiyor)
			}
			if g.Ham != "" {
				b := []byte(g.Ham + "\r\n")
				for i := 0; i < len(b); i += 20 {
					m.DenemeBaytlari(b[i:min(i+20, len(b))])
				}
			}
			json_(w, map[string]bool{"tamam": true})
		})
	}

	mux.HandleFunc("/api/kayit", func(w http.ResponseWriter, r *http.Request) {
		var g struct {
			Ac bool `json:"ac"`
		}
		if !govdeOku(w, r, &g) {
			return
		}
		tamam := true
		if g.Ac {
			tamam = m.KayitBaslat()
		} else {
			m.KayitDurdur()
		}
		json_(w, map[string]bool{"tamam": tamam})
	})

	// GNSS kaydi: yalnizca konum, saniyede bir. Olcum kaydindan bagimsiz
	// acilip kapanir; ikisi ayni anda acik olabilir.
	mux.HandleFunc("/api/gnsskayit", func(w http.ResponseWriter, r *http.Request) {
		var g struct {
			Ac bool `json:"ac"`
		}
		if !govdeOku(w, r, &g) {
			return
		}
		tamam := true
		if g.Ac {
			tamam = m.GnssBaslat()
		} else {
			m.GnssDurdur()
		}
		json_(w, map[string]bool{"tamam": tamam})
	})

	// --- GNSS izi: kayit dosyasindan iz okuma ve GPX/GeoJSON'a cevirme.
	// Dosya adi /api/dosya ile ayni kurala tabi: yalnizca kayit klasorundeki
	// .csv dosyalari.
	izDosyasi := func(w http.ResponseWriter, r *http.Request, jsonHata bool) (*Iz, bool) {
		ad := filepath.Base(filepath.Clean("/" + r.URL.Query().Get("ad")))
		if ad == "." || ad == string(filepath.Separator) || !strings.HasSuffix(ad, ".csv") {
			http.Error(w, "gecersiz dosya", http.StatusBadRequest)
			return nil, false
		}
		// Acik kayit dosyasi da eksiksiz okunsun.
		m.kayit.Drain()
		iz, err := IzOku(filepath.Join(m.kayit.Folder(), ad), strings.TrimSuffix(ad, ".csv"))
		if err != nil {
			// Arayuz /api/iz icin JSON bekler; indirme uclarinda ise duz
			// hata donmeli — yoksa tarayici hata metnini .gpx diye kaydeder.
			if jsonHata {
				json_(w, IzCevap{Ad: ad, Hata: err.Error()})
			} else {
				http.Error(w, err.Error(), http.StatusBadRequest)
			}
			return nil, false
		}
		return iz, true
	}

	mux.HandleFunc("/api/iz", func(w http.ResponseWriter, r *http.Request) {
		if iz, ok := izDosyasi(w, r, true); ok {
			gzipJSON(w, r, iz.Cevap())
		}
	})

	mux.HandleFunc("/api/gpx", func(w http.ResponseWriter, r *http.Request) {
		iz, ok := izDosyasi(w, r, false)
		if !ok {
			return
		}
		w.Header().Set("Content-Type", "application/gpx+xml; charset=utf-8")
		w.Header().Set("Content-Disposition", "attachment; filename=\""+iz.Ad+".gpx\"")
		io.WriteString(w, iz.GPX())
	})

	mux.HandleFunc("/api/geojson", func(w http.ResponseWriter, r *http.Request) {
		iz, ok := izDosyasi(w, r, false)
		if !ok {
			return
		}
		w.Header().Set("Content-Type", "application/geo+json; charset=utf-8")
		w.Header().Set("Content-Disposition", "attachment; filename=\""+iz.Ad+".geojson\"")
		io.WriteString(w, iz.GeoJSON())
	})

	mux.HandleFunc("/api/oturumlar", func(w http.ResponseWriter, r *http.Request) {
		json_(w, m.kayit.Sessions())
	})

	// Kayit dosyasini indirir. Yalnizca kayit klasorundeki dosyalar verilir:
	// istek yolu temizlenir ve klasor disina cikan her sey reddedilir.
	mux.HandleFunc("/api/dosya", func(w http.ResponseWriter, r *http.Request) {
		ad := filepath.Base(filepath.Clean("/" + r.URL.Query().Get("ad")))
		if ad == "." || ad == string(filepath.Separator) ||
			(!strings.HasSuffix(ad, ".csv") && !strings.HasSuffix(ad, ".txt")) {
			http.Error(w, "gecersiz dosya", http.StatusBadRequest)
			return
		}
		yol := filepath.Join(m.kayit.Folder(), ad)
		f, err := os.Open(yol)
		if err != nil {
			http.Error(w, "dosya yok", http.StatusNotFound)
			return
		}
		defer f.Close()
		// Acik kayit dosyasi da eksiksiz insin: once kuyruk bosaltilir.
		m.kayit.Drain()
		w.Header().Set("Content-Type", "text/plain; charset=utf-8")
		w.Header().Set("Content-Disposition", "attachment; filename=\""+ad+"\"")
		io.Copy(w, f)
	})

	mux.HandleFunc("/api/klasor", func(w http.ResponseWriter, r *http.Request) {
		klasoruAc(m.kayit.Folder())
		json_(w, map[string]bool{"tamam": true})
	})

	mux.HandleFunc("/api/cikis", func(w http.ResponseWriter, r *http.Request) {
		json_(w, map[string]bool{"tamam": true})
		go func() {
			time.Sleep(250 * time.Millisecond)
			kapat()
		}()
	})

	return mux
}

// onbelleksiz: arayuz dosyalari programla birlikte gomulu geldiginden,
// tarayicinin eski bir surumu onbellekten sunmasi istenmez.
func onbelleksiz(h http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Cache-Control", "no-store")
		h.ServeHTTP(w, r)
	})
}

func json_(w http.ResponseWriter, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	_ = json.NewEncoder(w).Encode(v)
}

// gzipJSON: gecmis uzun oturumlarda buyur; sikistirma arayuzun ilk acilisini
// hizlandirir.
func gzipJSON(w http.ResponseWriter, r *http.Request, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	if !strings.Contains(r.Header.Get("Accept-Encoding"), "gzip") {
		_ = json.NewEncoder(w).Encode(v)
		return
	}
	w.Header().Set("Content-Encoding", "gzip")
	gz := gzip.NewWriter(w)
	defer gz.Close()
	_ = json.NewEncoder(gz).Encode(v)
}

func govdeOku(w http.ResponseWriter, r *http.Request, hedef any) bool {
	if r.Method != http.MethodPost {
		http.Error(w, "POST bekleniyor", http.StatusMethodNotAllowed)
		return false
	}
	if err := json.NewDecoder(io.LimitReader(r.Body, 1<<16)).Decode(hedef); err != nil && err != io.EOF {
		http.Error(w, "gecersiz istek", http.StatusBadRequest)
		return false
	}
	return true
}
