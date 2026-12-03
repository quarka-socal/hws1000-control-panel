// Alt katmanlarin (BLE tasiyicisi, iz okuyucu) TEKNIK iletilerini etkin dilin
// metnine esler (Android: ui/HataMetinleri.kt). O katmanlar iletileri konsol
// notu olarak da yazar ve davranislari degistirilmez (ARAYUZ_YONERGESI
// bolum 2); bu yuzden esleme arayuz tarafinda yapilir. Buradaki dizgiler
// esleme ANAHTARIDIR, ekranda gorunmez; taninmayan ileti oldugu gibi
// gosterilir. araclar/arayuz_denetimi.py bu dosyayi gomulu metin
// denetiminin disinda tutar.

/** Isletim sisteminin iletisi Bluetooth'un kapali oldugunu mu soyluyor? */
export function btKapaliMi(ham) {
  return /not powered|powered off|not ready|radio is off|turned off/i.test(ham || "");
}

/** Son hata, Bluetooth'un kullanilamamasindan mi kaynaklaniyor (o durum ayrica yazilir)? */
export function engelHatasiMi(ham) {
  return ham === "bluetooth adaptoru yok" || btKapaliMi(ham);
}

/** BLE tasiyicisinin son hatasi (ble.go: hataKur / kopukIsaretle). */
export function bleHataMetni(S, ham) {
  switch (ham) {
    case "servis listesi okunamadi": return S.HATA_SERVIS_YOK;
    case "veri karakteristigi bulunamadi": return S.HATA_KANAL_YOK;
    case "yazma basarisiz": return S.HATA_YAZILAMADI;
    case "baglanti yanit vermiyor": return S.HATA_YANITSIZ;
    default: return btKapaliMi(ham) ? S.BT_KAPALI : ham;
  }
}

/** Iz okunamadiginda verilen neden (iz.go: IzOku). */
export function izHataMetni(S, ham) {
  if (ham === "bu dosyada konum kolonu yok") return S.IZ_KONUM_KOLONU_YOK;
  if (ham.startsWith("dosyada gecerli konum satiri yok")) return S.IZ_KONUM_SATIRI_YOK;
  if (ham.startsWith("dosya basligi okunamadi")) return S.IZ_BASLIK_OKUNAMADI;
  if (/no such file|cannot find|bulunamadi/i.test(ham)) return S.DOSYA_BULUNAMADI;
  return ham;
}
