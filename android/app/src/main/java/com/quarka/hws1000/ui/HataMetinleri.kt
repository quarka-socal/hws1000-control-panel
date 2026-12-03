package com.quarka.hws1000.ui

import com.quarka.hws1000.ble.BleEngel

/*
 * Alt katmanlarin (BLE tasiyicisi, iz okuyucu, kayit) TEKNIK iletileri bu
 * dosyada etkin dilin metnine esler. O katmanlar iletileri konsol notu olarak
 * da yazar ve davranislari degistirilmez (bkz. ARAYUZ_YONERGESI bolum 2);
 * bu yuzden esleme arayuz tarafinda yapilir. Buradaki Turkce dizgiler esleme
 * ANAHTARIDIR, ekranda gorunmez; tanınmayan ileti oldugu gibi gosterilir.
 * android/araclar/arayuz_denetimi.py bu dosyayi gomulu metin denetiminin
 * disinda tutar.
 */

/** Bluetooth'un kullanilamama nedeni. */
fun Metinler.engelMetni(e: BleEngel): String = when (e) {
    BleEngel.YOK -> BT_YOK
    BleEngel.IZIN -> BT_IZIN_GEREKLI
    BleEngel.KAPALI -> BT_KAPALI
}

private val TARAMA_KODU = Regex("""tarama hatası \(kod (-?\d+)\)""")
private val GATT_DURUMU = Regex("""durum (-?\d+)""")

/** BLE tasiyicisinin son hatasi (BleTasiyici.sonHata). */
fun Metinler.bleHataMetni(ham: String): String {
    TARAMA_KODU.matchEntire(ham)?.let { return HATA_TARAMA(it.groupValues[1]) }
    GATT_DURUMU.matchEntire(ham)?.let { return HATA_GATT_DURUMU(it.groupValues[1]) }
    return when {
        ham == "geçersiz adres" -> HATA_GECERSIZ_ADRES
        ham == "connectGatt başarısız" -> HATA_BAGLANTI_BASLATILAMADI
        ham.startsWith("zaman aşımı") -> HATA_ZAMAN_ASIMI
        ham == "iptal edildi" -> HATA_IPTAL
        ham == "cihaz bağlantıyı kapattı" -> HATA_CIHAZ_KAPATTI
        ham == "yanıt gelmedi" -> HATA_KESIF_YANITSIZ
        ham == "servis listesi boş" -> HATA_SERVIS_YOK
        ham == "veri karakteristiği bulunamadı" -> HATA_KANAL_YOK
        ham == "bağlantı kurulum sırasında koptu" -> HATA_KURULUMDA_KOPTU
        ham == "yazma başarısız" -> HATA_YAZILAMADI
        ham == "bağlantı yanıt vermiyor" -> HATA_YANITSIZ
        else -> ham
    }
}

/** Son hata, Bluetooth'un kullanilamamasindan mi kaynaklaniyor (o durum ayrica yazilir). */
fun engelHatasiMi(ham: String): Boolean =
    ham == "Bu telefonda Bluetooth yok." || ham == "Bluetooth izni verilmedi." || ham == "Bluetooth kapalı."

/** Iz okunamadiginda verilen neden (iz/Iz.kt IzHatasi, Merkez.izOku). */
fun Metinler.izHataMetni(ham: String): String = when {
    ham == "bu dosyada konum kolonu yok" -> IZ_KONUM_KOLONU_YOK
    ham.startsWith("dosyada geçerli konum satırı yok") -> IZ_KONUM_SATIRI_YOK
    ham.startsWith("dosya başlığı okunamadı") -> IZ_BASLIK_OKUNAMADI
    ham.startsWith("dosya bulunamadı") -> DOSYA_BULUNAMADI
    else -> ham
}

/**
 * Kayit katmaninin hata metni: cogunlukla sistemin G/C iletisidir ve oldugu
 * gibi kalir; uygulamanin kendi yedek iletileri cevrilir.
 */
fun Metinler.kayitHataMetni(ham: String): String = when (ham) {
    "yazma hatası" -> YAZMA_HATASI
    "dosya açılamadı" -> DOSYA_ACILAMADI
    else -> ham
}
