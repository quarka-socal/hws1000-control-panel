package main

import "strings"

// Cihazin WiFi durumu (PROTOKOL.md, "Wi-Fi kapalıyken BLE ölçüm akışı durur").
//
// HWS1000 (FW 1.40) WiFi'yi ve BLE'yi ayni modul uzerinden yonetir; WiFi
// cihaz menusunden kapatilip acildiginda islemci modulune verdigi komutlari
// BLE'ye de yazar: "@HF!AT+WIFI=DOWN" / "@HF!AT+WIFI=UP". Bu firmware WiFi
// kapaliyken olcum cercevesi GONDERMEZ; BLE baglantisi ve komutlar calismaya
// devam eder. Program bu satirlari gorunce nedeni arayuzde acikca soyler.
//
// Satir bazen onundeki yarim kalmis cercevenin kuyruguyla birlikte gelir; bu
// yuzden esitlik degil icerme aranir.

// wifiBildirimi: satirda cihazin WiFi komutu var mi; varsa WiFi kapatildi mi.
func wifiBildirimi(satir string) (kapali bool, bulundu bool) {
	switch {
	case strings.Contains(satir, "@HF!AT+WIFI=DOWN"):
		return true, true
	case strings.Contains(satir, "@HF!AT+WIFI=UP"):
		return false, true
	}
	return false, false
}

// wifiDurumu: cihazin bildirdigi WiFi durumunu isler; degistiyse konsola not
// dusulur ve arayuz tazelenir.
func (m *Merkez) wifiDurumu(kapali bool) {
	m.mu.Lock()
	degisti := m.cihazWifiKapali != kapali
	m.cihazWifiKapali = kapali
	m.mu.Unlock()
	if !degisti {
		return
	}
	if kapali {
		m.sistemGunlugu("Cihaz WiFi'nin kapatildigini bildirdi; bu yazilim surumu (FW 1.40) " +
			"WiFi kapaliyken olcum gondermez.")
	} else {
		m.sistemGunlugu("Cihaz WiFi'nin acildigini bildirdi.")
	}
	m.durumYayinla()
}
