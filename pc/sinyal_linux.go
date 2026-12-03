//go:build linux

package main

import (
	"encoding/binary"
	"errors"
	"fmt"
	"strconv"
	"strings"
	"syscall"
	"time"
	"unsafe"
)

// Linux: bagli BLE baglantisinin sinyal gucu denetleyiciden HCI "Read RSSI"
// komutuyla okunur. Android'in BluetoothGatt.readRemoteRssi() cagrisi da ayni
// komutu kullanir; deger baglantida alinan son paketin gucudur (dBm).
//
// BlueZ'in D-Bus arayuzu bagli cihazin RSSI'sini bildirmez (Device1.RSSI
// yalnizca taramada dolar) ve cihaz bagliyken reklam yayini yapmaz. Bu yuzden
// ham HCI soketi kullanilir. Ayricalik gerekmez: cekirdegin HCI guvenlik
// suzgeci (net/bluetooth/hci_sock.c, hci_sec_filter) salt-okunur durum
// komutlarina — Read RSSI dahil — her kullanicinin erismesine izin verir.
// Komut baglantiyi, akisi ve BlueZ'i etkilemez.

const (
	btprotoHCI     = 1
	solHCI         = 0
	hciFilterOpt   = 2
	hciChannelRaw  = 0
	hciGetConnList = 0x800448d4 // _IOR('H', 212, int)
	hciKomutPaketi = 0x01
	hciOlayPaketi  = 0x04
	olayKomutTamam = 0x0e
	olayKomutDurum = 0x0f
	readRSSIKodu   = 0x1405 // OGF 0x05 (durum parametreleri), OCF 0x0005
	enCokBaglanti  = 16
	enCokAdaptor   = 8
)

// bdaddr: "12:34:56:78:9A:BC" -> cekirdegin ters sirali bdaddr_t'si.
func bdaddr(adres string) ([6]byte, error) {
	var b [6]byte
	p := strings.Split(adres, ":")
	if len(p) != 6 {
		return b, fmt.Errorf("gecersiz BLE adresi: %q", adres)
	}
	for i, s := range p {
		v, err := strconv.ParseUint(s, 16, 8)
		if err != nil {
			return b, fmt.Errorf("gecersiz BLE adresi: %q", adres)
		}
		b[5-i] = byte(v)
	}
	return b, nil
}

// rssiYaniti: Read RSSI'nin "komut tamamlandi" olayini cozer. Paket bu
// komuta ait degilse tamam=false doner.
func rssiYaniti(p []byte, tutamac uint16) (dbm int, tamam bool, err error) {
	if len(p) < 7 || p[0] != hciOlayPaketi {
		return 0, false, nil
	}
	switch p[1] {
	case olayKomutTamam:
		// 04 0e uz | izin(1) kod(2) durum(1) tutamac(2) rssi(1)
		if len(p) < 10 || binary.LittleEndian.Uint16(p[4:]) != readRSSIKodu {
			return 0, false, nil
		}
		if p[6] != 0 {
			return 0, true, fmt.Errorf("Read RSSI durum kodu 0x%02x", p[6])
		}
		if binary.LittleEndian.Uint16(p[7:])&0x0fff != tutamac {
			return 0, false, nil
		}
		return int(int8(p[9])), true, nil
	case olayKomutDurum:
		// 04 0f uz | durum(1) izin(1) kod(2): yalnizca hata bildirir
		if binary.LittleEndian.Uint16(p[5:]) == readRSSIKodu && p[3] != 0 {
			return 0, true, fmt.Errorf("Read RSSI reddedildi: durum 0x%02x", p[3])
		}
	}
	return 0, false, nil
}

// baglantiTutamaci: adresi verilen cihazin baglanti tutamaci ve adaptor sirasi.
func baglantiTutamaci(fd int, hedef [6]byte) (adaptor int, tutamac uint16, err error) {
	for d := 0; d < enCokAdaptor; d++ {
		buf := make([]byte, 4+16*enCokBaglanti)
		binary.LittleEndian.PutUint16(buf[0:], uint16(d))
		binary.LittleEndian.PutUint16(buf[2:], enCokBaglanti)
		if _, _, e := syscall.Syscall(syscall.SYS_IOCTL, uintptr(fd), hciGetConnList,
			uintptr(unsafe.Pointer(&buf[0]))); e != 0 {
			continue // bu sirada adaptor yok
		}
		n := int(binary.LittleEndian.Uint16(buf[2:]))
		for i := 0; i < n && i < enCokBaglanti; i++ {
			// hci_conn_info: tutamac(2) bdaddr(6) tur(1) giden(1) durum(2) kip(4)
			c := buf[4+16*i : 4+16*(i+1)]
			var a [6]byte
			copy(a[:], c[2:8])
			if a == hedef {
				return d, binary.LittleEndian.Uint16(c[0:]), nil
			}
		}
	}
	return 0, 0, errors.New("baglanti listesinde cihaz yok")
}

// baglantiSinyali: bagli cihazin sinyal gucu (dBm).
func baglantiSinyali(adres string) (int, error) {
	hedef, err := bdaddr(adres)
	if err != nil {
		return 0, err
	}
	fd, err := syscall.Socket(syscall.AF_BLUETOOTH, syscall.SOCK_RAW|syscall.SOCK_CLOEXEC, btprotoHCI)
	if err != nil {
		// Cekirdekte Bluetooth yok ya da ham HCI soketi kapali.
		return 0, fmt.Errorf("%w: %v", errSinyalDesteklenmiyor, err)
	}
	defer syscall.Close(fd)

	adaptor, tutamac, err := baglantiTutamaci(fd, hedef)
	if err != nil {
		return 0, err
	}
	// sockaddr_hci: aile(2) adaptor(2) kanal(2)
	var sa [6]byte
	binary.LittleEndian.PutUint16(sa[0:], syscall.AF_BLUETOOTH)
	binary.LittleEndian.PutUint16(sa[2:], uint16(adaptor))
	binary.LittleEndian.PutUint16(sa[4:], hciChannelRaw)
	if _, _, e := syscall.Syscall(syscall.SYS_BIND, uintptr(fd), uintptr(unsafe.Pointer(&sa[0])),
		uintptr(len(sa))); e != 0 {
		return 0, fmt.Errorf("HCI soketi baglanamadi: %v", e)
	}
	// Suzgec: yalnizca olay paketleri; "komut tamamlandi" ve "komut durumu",
	// yalnizca Read RSSI icin (hci_ufilter: tur(4) olay(4+4) kod(2)).
	suzgec := make([]byte, 16)
	binary.LittleEndian.PutUint32(suzgec[0:], 1<<hciOlayPaketi)
	binary.LittleEndian.PutUint32(suzgec[4:], 1<<olayKomutTamam|1<<olayKomutDurum)
	binary.LittleEndian.PutUint16(suzgec[12:], readRSSIKodu)
	if err := syscall.SetsockoptString(fd, solHCI, hciFilterOpt, string(suzgec)); err != nil {
		return 0, fmt.Errorf("HCI suzgeci kurulamadi: %v", err)
	}
	bekleme := syscall.Timeval{Usec: 300000}
	_ = syscall.SetsockoptTimeval(fd, syscall.SOL_SOCKET, syscall.SO_RCVTIMEO, &bekleme)

	komut := []byte{hciKomutPaketi, byte(readRSSIKodu & 0xff), byte(readRSSIKodu >> 8), 2,
		byte(tutamac), byte(tutamac >> 8)}
	if _, err := syscall.Write(fd, komut); err != nil {
		if errors.Is(err, syscall.EPERM) || errors.Is(err, syscall.EACCES) {
			return 0, fmt.Errorf("%w: %v", errSinyalDesteklenmiyor, err)
		}
		return 0, fmt.Errorf("Read RSSI yazilamadi: %v", err)
	}
	son := time.Now().Add(time.Second)
	yanit := make([]byte, 260)
	for time.Now().Before(son) {
		n, err := syscall.Read(fd, yanit)
		if err != nil {
			if errors.Is(err, syscall.EAGAIN) || errors.Is(err, syscall.EINTR) {
				continue
			}
			return 0, fmt.Errorf("Read RSSI yaniti okunamadi: %v", err)
		}
		if dbm, tamam, err := rssiYaniti(yanit[:n], tutamac); tamam {
			return dbm, err
		}
	}
	return 0, errors.New("Read RSSI yaniti gelmedi")
}
