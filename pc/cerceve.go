package main

import (
	"bytes"
	"encoding/json"
	"strconv"
	"strings"
	"time"
)

// Cihaz cercevesi (HWS1000 Kullanim Kilavuzu, Bolum 5 "Frame format"):
//
//	{"id":HWS1000S202006300001,"params":{"T":22.3,"RH":52.2,"AP":1016.7,
//	 "WS":0.0,"WD":0,"LIGHT":295,"UV":0.0,"ALT":-8.4,"CDP":12.0,"HUMI":10.4,
//	 "IRT":22.5,"MAG":200.0,"U_T":0,"U_RH":0,"U_P":0,"U_S":0,"U_I":0,
//	 "hQNH":0.0,"hQFE":0.0,"LONGI":0.000000,"LATI":0.000000,"BAT":55,
//	 "RTC":"2021-04-14 11:44:13"},"method":"thing.event.property.post"}
//
// Dikkat: "id" degeri TIRNAKSIZ gelir; cercevenin TAMAMI gecerli JSON
// degildir. Android surumu de bu yuzden yalnizca icteki params nesnesini
// kesip ayristirir (MainActivity$2.onReceive). Burada ayni sey yapilir,
// yalnizca cerceve sinirlari daha saglam bulunur: "params":{ ... } sayac ile
// eslenir, artan bayt kuyrukta kalir (Android artani atiyor).
//
// Ikinci bicim, HWS3000 ailesinin sabit genislikli ASCII cercevesidir:
//
//	$ttttthhhhhwwwwdddnnnnnppppppRRRRRRRvvvv%\r\n
//
// Android surumunde DataUtil bunu karakter araliklariyla okur; birebir ayni
// araliklar burada da kullanilir.

const (
	cerceveSiniri = 8192 // kuyruk bu boyutu gecerse bastan kirpilir
	paramsAnahtar = `"params":`
	kuyrukEki     = `,"method":"thing.event.property.post"}`
)

// Olcum: bir cerceveden cikan tek olcum.
//
// Degerler cihazdan GELDIGI GIBI metin olarak saklanir; program hicbir
// donusum (birim, yuvarlama, duzeltme) yapmaz. Sayisal kopya yalnizca
// grafik ve istatistik icin uretilir.
type Olcum struct {
	Tarih   string            `json:"tarih"` // PC saati 2006-01-02 15:04:05
	Saat    string            `json:"saat"`  // PC saati 15:04:05
	CihazID string            `json:"cihazId"`
	Kaynak  string            `json:"kaynak"` // ble / usb
	Deger   map[string]string `json:"deger"`  // ANAHTAR -> cihazdan geldigi gibi
	Ham     string            `json:"ham"`    // kesilen cerceve (konsol/kayit icin)
}

// Sayi: grafik/istatistik icin sayisal kopya. Deger yoksa ya da sayi
// degilse ikinci donus false olur.
func (o *Olcum) Sayi(anahtar string) (float64, bool) {
	m, ok := o.Deger[anahtar]
	if !ok {
		return 0, false
	}
	v, err := strconv.ParseFloat(strings.TrimSpace(m), 64)
	if err != nil {
		return 0, false
	}
	return v, true
}

// Cozumleyici: tasiyicidan (BLE bildirimi ya da seri port) gelen baytlari
// biriktirir, tam cerceveleri ayirir. Tasiyicidan bagimsizdir.
type Cozumleyici struct {
	kuyruk []byte
	kaynak string
}

func NewCozumleyici(kaynak string) *Cozumleyici {
	return &Cozumleyici{kaynak: kaynak}
}

func (c *Cozumleyici) Sifirla() { c.kuyruk = c.kuyruk[:0] }

// Ekle: gelen baytlari isler ve cikan olcumleri dondurur. Bir bildirimde
// birden fazla cerceve tamamlanabilir (cihaz hizli gonderiyorsa).
func (c *Cozumleyici) Ekle(b []byte, simdi time.Time) []*Olcum {
	c.kuyruk = append(c.kuyruk, b...)
	if len(c.kuyruk) > cerceveSiniri {
		c.kuyruk = c.kuyruk[len(c.kuyruk)-cerceveSiniri:]
	}
	var cikti []*Olcum
	for {
		o, tuketilen := c.birCerceve(simdi)
		if tuketilen == 0 {
			break
		}
		c.kuyruk = c.kuyruk[tuketilen:]
		if o != nil {
			cikti = append(cikti, o)
		}
	}
	return cikti
}

// birCerceve: kuyrugun basindan bir cerceve okumayi dener. Donen sayi
// kuyruktan atilacak bayt sayisidir (0 = henuz tam cerceve yok).
func (c *Cozumleyici) birCerceve(simdi time.Time) (*Olcum, int) {
	s := string(c.kuyruk)

	// --- JSON cercevesi (HWS1000) -------------------------------------
	if i := strings.Index(s, paramsAnahtar); i >= 0 {
		basla := strings.Index(s[i:], "{")
		if basla < 0 {
			return nil, 0
		}
		basla += i
		govde, bitis := kuseliEsle(s, basla)
		if bitis < 0 {
			// Cerceve ya henuz tamamlanmadi ya da bozuk. Kuyrukta DAHA
			// SONRA baslayan bir cerceve varsa bozuk kisim atilir ve
			// oradan devam edilir; boylece tek bozuk cerceve akisi
			// kilitlemez. (Android surumu bu durumda tamponun tamamini
			// atar, yani saglam veriyi de kaybeder.)
			if k := sonrakiCerceveBasi(s, i+1); k > 0 {
				return nil, k
			}
			return nil, 0
		}
		// Ham cerceve metni kuyrugun basindan degil, cercevenin KENDI
		// basindan baslar; yoksa panelde onceki cercevenin kuyrugu gorunur.
		cerceveBasi := 0
		if p := strings.LastIndex(s[:basla], `{"id"`); p >= 0 {
			cerceveBasi = p
		} else {
			cerceveBasi = basla
		}
		o := c.jsonOlcumu(govde, s[cerceveBasi:bitis], simdi)
		if o == nil {
			// Govde ayristirilamadi: bu cerceve atilir.
			return nil, bitis
		}
		// Kuyruk eki varsa onu da tuket (cercevenin dis suslu parantezi).
		tuketilen := bitis
		if j := strings.Index(s[bitis:], "}"); j >= 0 && j < 64 {
			tuketilen = bitis + j + 1
		}
		return o, tuketilen
	}

	// --- Sabit genislikli ASCII cerceve (HWS3000) ---------------------
	if i := strings.IndexByte(s, '$'); i >= 0 {
		if j := strings.IndexByte(s[i:], '%'); j >= 0 {
			cerceve := s[i : i+j+1]
			tuketilen := i + j + 1
			for tuketilen < len(s) && (s[tuketilen] == '\r' || s[tuketilen] == '\n') {
				tuketilen++
			}
			return c.asciiOlcumu(cerceve, simdi), tuketilen
		}
	}

	// Ne JSON ne ASCII cercevesi yok: kuyrukta ise yaramayan on kismi at.
	if len(s) > 2048 && !strings.Contains(s, "{") && !strings.Contains(s, "$") {
		return nil, len(s) - 64
	}
	return nil, 0
}

// kuseliEsle: basla konumundaki "{" ile eslesen "}" bulunur. Donen ikinci
// deger kapanis parantezinden SONRAKI konumdur (-1 = eslesme yok).
func kuseliEsle(s string, basla int) (string, int) {
	derinlik := 0
	tirnak := false
	for i := basla; i < len(s); i++ {
		ch := s[i]
		if tirnak {
			if ch == '\\' {
				i++
			} else if ch == '"' {
				tirnak = false
			}
			continue
		}
		switch ch {
		case '"':
			tirnak = true
		case '{':
			derinlik++
		case '}':
			derinlik--
			if derinlik == 0 {
				return s[basla : i+1], i + 1
			}
		}
	}
	return "", -1
}

// jsonOlcumu: params nesnesini ayristirir. Sayilar json.Number olarak
// alinir; boylece cihazin yazdigi metin (orn. "22.30") degismeden kalir.
// Cerceve JSON kurallarina tam uymuyorsa gevsek tarayiciya dusulur.
func (c *Cozumleyici) jsonOlcumu(govde, tamCerceve string, simdi time.Time) *Olcum {
	degerler := map[string]string{}
	dec := json.NewDecoder(bytes.NewReader([]byte(govde)))
	dec.UseNumber()
	var ham map[string]any
	if err := dec.Decode(&ham); err == nil {
		for k, v := range ham {
			switch t := v.(type) {
			case json.Number:
				degerler[strings.ToUpper(k)] = t.String()
			case string:
				degerler[strings.ToUpper(k)] = t
			case bool:
				degerler[strings.ToUpper(k)] = strconv.FormatBool(t)
			case nil:
				// deger yok: alan hic gelmemis sayilir
			default:
				b, _ := json.Marshal(t)
				degerler[strings.ToUpper(k)] = string(b)
			}
		}
	} else {
		degerler = gevsekAyristir(govde)
	}
	if len(degerler) == 0 {
		return nil
	}
	return &Olcum{
		Tarih:  simdi.Format("2006-01-02 15:04:05"),
		Saat:   simdi.Format("15:04:05"),
		Kaynak: c.kaynak,
		Deger:  degerler,
		Ham:    strings.TrimSpace(tamCerceve),
		// Cihaz kimligi cercevenin dis kisminda ("id":HWS1000S...) tirnaksiz
		// gelir; JSON ayristiricisi onu goremez, elle okunur.
		CihazID: cihazKimligi(tamCerceve),
	}
}

func cihazKimligi(s string) string {
	i := strings.Index(s, `"id"`)
	if i < 0 {
		return ""
	}
	j := strings.IndexByte(s[i:], ':')
	if j < 0 {
		return ""
	}
	deger := s[i+j+1:]
	if k := strings.IndexAny(deger, ",}"); k >= 0 {
		deger = deger[:k]
	}
	return strings.Trim(strings.TrimSpace(deger), `"`)
}

// asciiOlcumu: HWS3000 sabit genislikli cercevesi. Alan araliklari Android
// surumundeki DataUtil ile birebir aynidir; "/" ile dolu alan "deger yok"
// anlamina gelir ve hic yazilmaz.
func (c *Cozumleyici) asciiOlcumu(cerceve string, simdi time.Time) *Olcum {
	alanlar := []struct {
		anahtar  string
		bas, son int
	}{
		{"T", 1, 6},
		{"RH", 6, 11},
		{"WS", 11, 15},
		{"WD", 15, 18},
		{"MAG", 18, 23},
		{"AP", 23, 29},
		{"RAIN", 29, 36},
		{"BATV", 36, 40},
	}
	o := &Olcum{
		Tarih:  simdi.Format("2006-01-02 15:04:05"),
		Saat:   simdi.Format("15:04:05"),
		Kaynak: c.kaynak,
		Deger:  map[string]string{},
		Ham:    strings.TrimSpace(cerceve),
	}
	for _, a := range alanlar {
		if len(cerceve) < a.son {
			continue
		}
		m := cerceve[a.bas:a.son]
		if strings.Trim(m, "/") == "" {
			continue
		}
		o.Deger[a.anahtar] = strings.TrimSpace(m)
	}
	if len(o.Deger) == 0 {
		return nil
	}
	return o
}

// sonrakiCerceveBasi: [from] konumundan sonra baslayan bir cercevenin
// kuyruktaki yeri. Cerceve kimligiyle ("id") birlikte korunabilsin diye
// params anahtarindan once gelen {"id" aranir.
func sonrakiCerceveBasi(s string, from int) int {
	if from >= len(s) {
		return -1
	}
	j := strings.Index(s[from:], paramsAnahtar)
	if j < 0 {
		return -1
	}
	k := from + j
	if p := strings.LastIndex(s[:k], `{"id"`); p >= from {
		return p
	}
	return k
}

// gevsekAyristir: JSON ayristiricisinin kabul etmedigi cerceveler icin
// (orn. "WD":000 gibi basinda sifir olan sayilar) basit anahtar:deger
// tarayicisi. Android surumundeki fastjson bu tur cerceveleri kabul
// ettigi icin burada da kabul edilir; deger metni yine degistirilmez.
func gevsekAyristir(govde string) map[string]string {
	govde = strings.TrimSpace(govde)
	govde = strings.TrimPrefix(govde, "{")
	govde = strings.TrimSuffix(govde, "}")
	out := map[string]string{}
	derinlik := 0
	tirnak := false
	parca := strings.Builder{}
	parcalar := []string{}
	for i := 0; i < len(govde); i++ {
		ch := govde[i]
		if tirnak {
			parca.WriteByte(ch)
			if ch == '\\' && i+1 < len(govde) {
				i++
				parca.WriteByte(govde[i])
			} else if ch == '"' {
				tirnak = false
			}
			continue
		}
		switch ch {
		case '"':
			tirnak = true
			parca.WriteByte(ch)
		case '{', '[':
			derinlik++
			parca.WriteByte(ch)
		case '}', ']':
			derinlik--
			parca.WriteByte(ch)
		case ',':
			if derinlik == 0 {
				parcalar = append(parcalar, parca.String())
				parca.Reset()
			} else {
				parca.WriteByte(ch)
			}
		default:
			parca.WriteByte(ch)
		}
	}
	if parca.Len() > 0 {
		parcalar = append(parcalar, parca.String())
	}
	for _, p := range parcalar {
		anahtar, deger, ok := ikiyeBol(p)
		if !ok {
			continue
		}
		anahtar = strings.Trim(strings.TrimSpace(anahtar), `"`)
		deger = strings.TrimSpace(deger)
		if len(deger) >= 2 && deger[0] == '"' && deger[len(deger)-1] == '"' {
			deger = deger[1 : len(deger)-1]
		}
		if anahtar == "" || deger == "" {
			continue
		}
		out[strings.ToUpper(anahtar)] = deger
	}
	return out
}

// ikiyeBol: parcayi tirnak icinde olmayan ilk ":" karakterinden boler.
func ikiyeBol(p string) (string, string, bool) {
	tirnak := false
	for i := 0; i < len(p); i++ {
		switch p[i] {
		case '"':
			tirnak = !tirnak
		case ':':
			if !tirnak {
				return p[:i], p[i+1:], true
			}
		}
	}
	return "", "", false
}
