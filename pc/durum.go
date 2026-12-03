package main

// Durum: bir tasiyicinin (BLE ya da seri port) baglanti durumu.
type Durum int

const (
	Kopuk Durum = iota
	Baglaniyor
	Bagli
)

func (d Durum) String() string {
	switch d {
	case Baglaniyor:
		return "baglaniyor"
	case Bagli:
		return "bagli"
	default:
		return "kopuk"
	}
}
