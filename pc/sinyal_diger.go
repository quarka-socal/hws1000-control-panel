//go:build !linux

package main

// Windows (ve diger sistemler): bagli BLE cihazinin sinyal gucunu bildiren
// bir arayuz yoktur. WinRT'de RSSI yalnizca reklam paketlerinden gelir
// (BluetoothLEAdvertisementWatcher); HWS1000 bagliyken reklam yayini yapmadigi
// icin o yol da deger vermez. Arayuz bu durumda "bu sistem bildirmiyor" der;
// taramadaki sinyal cubuklari yine gorunur.
func baglantiSinyali(adres string) (int, error) {
	return 0, errSinyalDesteklenmiyor
}
