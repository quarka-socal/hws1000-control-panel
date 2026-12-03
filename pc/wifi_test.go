package main

import (
	"path/filepath"
	"testing"
)

func TestWifiBildirimi(t *testing.T) {
	for _, d := range []struct {
		satir           string
		kapali, bulundu bool
	}{
		{"@HF!AT+WIFI=DOWN", true, true},
		{"@HF!AT+WIFI=UP", false, true},
		// Onunde yarim kalmis cercevenin kuyrugu olabilir.
		{`"BAT":62,"RTC":"2026-12@HF!AT+WIFI=DOWN`, true, true},
		{"@HF!AT+BLE=on", false, false},
		{"OK!", false, false},
	} {
		k, b := wifiBildirimi(d.satir)
		if k != d.kapali || b != d.bulundu {
			t.Errorf("%q: kapali=%v bulundu=%v", d.satir, k, b)
		}
	}
}

// 2 Aralik 2026'da gercek cihazda olculen dizi: WiFi kapatilinca cihaz
// "@HF!AT+WIFI=DOWN" yazar ve cerceve kesilir; WiFi acilinca "...=UP" yazar
// ve cerceveler doner. Ozet nedeni tasir; cerceve gelince kendiliginden silinir.
func TestCihazWifiKapaliOzeti(t *testing.T) {
	klasor := t.TempDir()
	m := NewMerkez(filepath.Join(klasor, "kayitlar"), LoadSettings(klasor))
	defer m.Kapat()
	ver := func(s string) { m.DenemeBaytlari([]byte(s + "\r\n")) }
	cerceve := `{"id":"HWS1000P1","params":{"T":22.3,"RH":52.2},"method":"thing.event.property.post"}`

	ver(cerceve)
	if m.Durum().CihazWifiKapali {
		t.Fatal("baslangicta WiFi kapali sayilmamali")
	}
	ver("@HF!AT+BLE=on")
	ver("@HF!AT+WIFI=DOWN")
	if !m.Durum().CihazWifiKapali {
		t.Fatal("WIFI=DOWN gorulunce kapali sayilmali")
	}
	ver("@HF!AT+WIFI=UP")
	if m.Durum().CihazWifiKapali {
		t.Fatal("WIFI=UP gorulunce acik sayilmali")
	}
	ver("@HF!AT+WIFI=DOWN")
	ver(cerceve)
	if m.Durum().CihazWifiKapali {
		t.Fatal("cerceve gelince kapali durumu silinmeli")
	}
}
