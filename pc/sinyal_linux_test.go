//go:build linux

package main

import "testing"

func TestBdaddrTersSirali(t *testing.T) {
	b, err := bdaddr("12:34:56:78:9A:BC")
	if err != nil || b != [6]byte{0xBC, 0x9A, 0x78, 0x56, 0x34, 0x12} {
		t.Fatalf("bdaddr: %X %v", b, err)
	}
	if _, err := bdaddr("12:34:56"); err == nil {
		t.Fatal("eksik adres reddedilmeli")
	}
}

// Gercek denetleyiciden alinan yanitlar (2 Aralik 2026, HWS1000 bagliyken).
func TestReadRSSIYanitiCozulur(t *testing.T) {
	// 04 0e 07 | 01 05 14 | 00 | 05 00 | e0  -> tutamac 5, -32 dBm
	dbm, tamam, err := rssiYaniti([]byte{0x04, 0x0e, 0x07, 0x01, 0x05, 0x14, 0x00, 0x05, 0x00, 0xe0}, 5)
	if !tamam || err != nil || dbm != -32 {
		t.Fatalf("yanit: %d %v %v", dbm, tamam, err)
	}
	// Baska tutamacin yaniti bizim degil.
	if _, tamam, _ := rssiYaniti([]byte{0x04, 0x0e, 0x07, 0x01, 0x05, 0x14, 0x00, 0x06, 0x00, 0xe0}, 5); tamam {
		t.Fatal("baska tutamac kabul edilmemeli")
	}
	// Baska komutun yaniti bizim degil.
	if _, tamam, _ := rssiYaniti([]byte{0x04, 0x0e, 0x07, 0x01, 0x03, 0x0c, 0x00, 0x05, 0x00, 0xe0}, 5); tamam {
		t.Fatal("baska komut kabul edilmemeli")
	}
	// Denetleyici hata kodu (0x02: bilinmeyen baglanti).
	if _, tamam, err := rssiYaniti([]byte{0x04, 0x0e, 0x07, 0x01, 0x05, 0x14, 0x02, 0x05, 0x00, 0x00}, 5); !tamam || err == nil {
		t.Fatal("hata kodu bildirilmeli")
	}
	// Komut durumu olayi ile ret.
	if _, tamam, err := rssiYaniti([]byte{0x04, 0x0f, 0x04, 0x01, 0x01, 0x05, 0x14}, 5); !tamam || err == nil {
		t.Fatal("komut durumu reddi bildirilmeli")
	}
}
