package main

import (
	"context"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"os"
	"os/exec"
	"os/signal"
	"path/filepath"
	"runtime"
	"strings"
	"syscall"
	"time"
)

const (
	imzaStr = "ZOGLAB-HWS1000-Panel"
	ilkPort = 8761
	sonPort = 8790
)

// surum: PC surum numarasi Android'inkini izler. Elle iki yerde yazilmaz:
// yap.sh degeri android/app/build.gradle.kts icindeki versionName'den okuyup
// -ldflags ile buraya yazar; buradaki deger yalnizca "go run" icindir.
var surum = "1.6"

func main() {
	tarayiciyiAcma := false
	deneme := false
	for _, a := range os.Args[1:] {
		switch a {
		case "--tarayicisiz", "--no-browser":
			tarayiciyiAcma = true
		case "--deneme":
			// Cihazsiz deneme ucu (/api/deneme); yalnizca gelistirme icindir.
			deneme = true
		case "--surum", "--version":
			fmt.Println(imzaStr, surum)
			return
		case "--yardim", "--help", "-h":
			fmt.Printf("%s %s\n\n"+
				"  (secenek yok)     arayuzu varsayilan tarayicida acar\n"+
				"  --tarayicisiz     tarayiciyi acmaz, yalnizca adresi yazar\n"+
				"  --surum           surum bilgisi\n", imzaStr, surum)
			return
		}
	}

	klasor := calismaKlasoru()
	ayar := LoadSettings(klasor)

	// Program zaten calisiyorsa ikinci bir kopya acilmaz: var olan
	// pencerenin adresi tarayicida acilir. (Kullanici simgeye iki kez
	// tiklarsa iki ayri kayit dosyasi olusmasin.)
	if port, varMi := calisanKopya(); varMi {
		adres := fmt.Sprintf("http://127.0.0.1:%d/", port)
		fmt.Println("Program zaten calisiyor:", adres)
		if !tarayiciyiAcma {
			tarayiciyiAc(adres)
		}
		return
	}

	dinleyici, port, err := portBul()
	if err != nil {
		olumcul("Yerel baglanti noktasi acilamadi: " + err.Error())
		return
	}

	merkez := NewMerkez(filepath.Join(klasor, "kayitlar"), ayar)
	merkez.Basla()
	merkez.sistemGunlugu(fmt.Sprintf("%s %s baslatildi (%s/%s).",
		imzaStr, surum, runtime.GOOS, runtime.GOARCH))
	merkez.sistemGunlugu("Kayit klasoru: " + filepath.Join(klasor, "kayitlar"))

	kapat := make(chan struct{})
	sunucu := &http.Server{Handler: yonlendirici(merkez, func() { close(kapat) }, deneme)}

	go func() {
		if err := sunucu.Serve(dinleyici); err != nil && !errors.Is(err, http.ErrServerClosed) {
			olumcul("Sunucu hatasi: " + err.Error())
		}
	}()

	adres := fmt.Sprintf("http://127.0.0.1:%d/", port)
	fmt.Println(imzaStr, surum)
	fmt.Println("Arayuz:", adres)
	fmt.Println("Kapatmak icin arayuzdeki \"Programi kapat\" dugmesini kullanin (ya da Ctrl+C).")
	if !tarayiciyiAcma {
		tarayiciyiAc(adres)
	}

	isaret := make(chan os.Signal, 1)
	signal.Notify(isaret, os.Interrupt, syscall.SIGTERM)
	select {
	case <-isaret:
	case <-kapat:
	}

	fmt.Println("Kapatiliyor...")
	ctx, iptal := context.WithTimeout(context.Background(), 3*time.Second)
	defer iptal()
	_ = sunucu.Shutdown(ctx)
	merkez.Kapat()
}

// calismaKlasoru: tasinabilirlik kurali — ayarlar ve kayitlar programin
// yaninda durur, boylece klasoru bir USB bellege kopyalamak yeter. Program
// yazilamayan bir yerdeyse (Program Files, salt okunur medya) kullanicinin
// ev klasorune dusulur.
func calismaKlasoru() string {
	exe, err := os.Executable()
	if err == nil {
		dir := filepath.Dir(exe)
		if yazilabilir(dir) {
			return dir
		}
	}
	ev, err := os.UserHomeDir()
	if err != nil {
		return "."
	}
	yedek := filepath.Join(ev, "ZOGLAB-HWS1000-Panel")
	_ = os.MkdirAll(yedek, 0o755)
	return yedek
}

func yazilabilir(dir string) bool {
	f, err := os.CreateTemp(dir, ".yazma-denemesi-*")
	if err != nil {
		return false
	}
	ad := f.Name()
	f.Close()
	os.Remove(ad)
	return true
}

// calisanKopya: 8761..8790 araliginda bizim imzamizi veren bir sunucu var mi.
func calisanKopya() (int, bool) {
	istemci := &http.Client{Timeout: 400 * time.Millisecond}
	for p := ilkPort; p <= sonPort; p++ {
		conn, err := net.DialTimeout("tcp", fmt.Sprintf("127.0.0.1:%d", p), 150*time.Millisecond)
		if err != nil {
			continue
		}
		conn.Close()
		yanit, err := istemci.Get(fmt.Sprintf("http://127.0.0.1:%d/api/imza", p))
		if err != nil {
			continue
		}
		govde, _ := io.ReadAll(io.LimitReader(yanit.Body, 128))
		yanit.Body.Close()
		if strings.HasPrefix(string(govde), imzaStr) {
			return p, true
		}
	}
	return 0, false
}

func portBul() (net.Listener, int, error) {
	for p := ilkPort; p <= sonPort; p++ {
		l, err := net.Listen("tcp", fmt.Sprintf("127.0.0.1:%d", p))
		if err == nil {
			return l, p, nil
		}
	}
	// Sabit araligin tamami doluysa isletim sistemi bos bir tane versin.
	l, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		return nil, 0, err
	}
	return l, l.Addr().(*net.TCPAddr).Port, nil
}

// tarayiciyiAc: arayuz kullanicinin varsayilan tarayicisinda acilir.
func tarayiciyiAc(adres string) {
	var cmd *exec.Cmd
	switch runtime.GOOS {
	case "windows":
		cmd = exec.Command("rundll32", "url.dll,FileProtocolHandler", adres)
	case "darwin":
		cmd = exec.Command("open", adres)
	default:
		cmd = exec.Command("xdg-open", adres)
	}
	if err := cmd.Start(); err != nil {
		fmt.Println("Tarayici acilamadi; adresi elle acin:", adres)
		return
	}
	go func() { _ = cmd.Wait() }()
}

// klasoruAc: kayit klasorunu isletim sisteminin dosya yoneticisinde acar.
func klasoruAc(yol string) {
	var cmd *exec.Cmd
	switch runtime.GOOS {
	case "windows":
		cmd = exec.Command("explorer", yol)
	case "darwin":
		cmd = exec.Command("open", yol)
	default:
		cmd = exec.Command("xdg-open", yol)
	}
	if err := cmd.Start(); err == nil {
		go func() { _ = cmd.Wait() }()
	}
}
