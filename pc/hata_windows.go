//go:build windows

package main

import (
	"fmt"
	"syscall"
	"unsafe"
)

// olumcul: Windows'ta program konsolsuz baslatildigi icin (cift tiklamada
// siyah pencere acilmasin diye -H=windowsgui ile derlenir) hata metni
// gorunmez. Bu yuzden acilis hatalari bir sistem penceresiyle bildirilir.
func olumcul(mesaj string) {
	fmt.Println(mesaj)
	user32 := syscall.NewLazyDLL("user32.dll")
	mesajKutusu := user32.NewProc("MessageBoxW")
	baslik, _ := syscall.UTF16PtrFromString(imzaStr)
	metin, _ := syscall.UTF16PtrFromString(mesaj)
	mesajKutusu.Call(0,
		uintptr(unsafe.Pointer(metin)),
		uintptr(unsafe.Pointer(baslik)),
		0x00000010) // MB_ICONERROR
}
