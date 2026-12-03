package com.quarka.hws1000.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/**
 * Iki dilli arayuz metinleri (SCD41 uygulamasindaki Strings.kt kalibi: tek
 * sinif, iki ornek, CompositionLocal ile saglanir).
 *
 * Yazim ilkeleri:
 *  - Dugme ve olcu adlari kisadir.
 *  - Aciklamalar tam cumlelerle, resmi ve nesnel bir dille yazilir; ne
 *    yapildigini ve NEDEN yapildigini soyler, kullaniciya emir vermez.
 *  - Cihazdan gelen konsol satirlari ve uygulamanin konsol notlari
 *    CEVRILMEZ; bu dosya yalnizca arayuzun kendi metinlerini tasir.
 *  - Arayuzde bu dosya disinda gomulu metin yoktur; android/araclar/
 *    arayuz_denetimi.py kullanilmayan alanlari ve eksik anahtarlari raporlar.
 *
 * Uzun aciklamalar arayuzde surekli durmaz: [AciklamaNotu] ile "Aciklama"
 * satirinin arkasindadir ve dokununca acilir.
 */
class Metinler(
    // ------------------------------------------------------------ genel ve menuler
    val MENU: String,
    val SECENEKLER: String,
    val ACIKLAMA: String,
    val TEMA: String,
    val TEMA_ACIK: String,
    val TEMA_KOYU: String,
    val DIL: String,
    val HAKKINDA: String,
    val TAMAM: String,
    val KAPAT: String,
    val VAZGEC: String,
    val PANEL: String,
    val GRAFIK: String,
    val KAYIT: String,
    val TERMINAL: String,
    val KAYIT_ROZETI: String,
    val BAGLANTI_YOK: String,
    // ------------------------------------------------------------ hakkinda
    val GELISTIRICI: String,
    val SURUM: String,
    val CIHAZ_YAZILIMI: String,
    val LISANS: String,
    val LISANS_OZETI: String,
    val TELIF: String,
    // ------------------------------------------------------------ baglanti
    val BAGLANTI: String,
    val BAGLANTI_ACIKLAMA: String,
    val BLE_BOLUM: String,
    val CIHAZ_ARA: String,
    val TARAMAYI_DURDUR: String,
    val BAGLAN: String,
    val BAGLANTIYI_KES: String,
    val BAGLI: String,
    val BAGLANIYOR: String,
    val TARANIYOR: String,
    val TUM_CIHAZLAR: String,
    val CIHAZ_LISTESI_BOS: String,
    val SON_CIHAZ: String,
    val SON_BAGLANILAN: String,
    val CERCEVE_SAYISI: (Int) -> String,
    val SON_CERCEVE_YASI: (Int) -> String,
    val ALINDI: (String) -> String,
    val VERI_BEKLENIYOR: String,
    val SON_HATA: String,
    val SINYAL: String,
    val SINYAL_COK_GUCLU: String,
    val SINYAL_GUCLU: String,
    val SINYAL_ORTA: String,
    val SINYAL_ZAYIF: String,
    val SINYAL_COK_ZAYIF: String,
    val UZAKLIK_COK_YAKIN: String,
    val UZAKLIK_YAKIN: String,
    val UZAKLIK_ORTA: String,
    val UZAKLIK_UZAK: String,
    val UZAKLIK_SINIR: String,
    val SINYAL_OLCULUYOR: String,
    val SINYAL_ACIKLAMA: String,
    val BT_IZIN_GEREKLI: String,
    val IZIN_VER: String,
    val UYGULAMA_AYARLARI: String,
    val BT_KAPALI: String,
    val BT_AC: String,
    val BT_YOK: String,
    val IZIN_YOK_BILDIRIM: String,
    val OTOMATIK_YENIDEN_BAGLAN: String,
    val OTOMATIK_YENIDEN_BAGLAN_ACIKLAMA: String,
    val AKIS_BASLAT: String,
    val AKIS_BASLAT_ACIKLAMA: String,
    val UYGULAMAYI_KAPAT: String,
    val UYGULAMAYI_KAPAT_ACIKLAMA: String,
    val KAPATILSIN_MI: String,
    val KAPAT_ONAY_METNI: String,
    // ------------------------------------------------------------ BLE hata nedenleri
    val HATA_TARAMA: (String) -> String,
    val HATA_GECERSIZ_ADRES: String,
    val HATA_BAGLANTI_BASLATILAMADI: String,
    val HATA_ZAMAN_ASIMI: String,
    val HATA_IPTAL: String,
    val HATA_CIHAZ_KAPATTI: String,
    val HATA_GATT_DURUMU: (String) -> String,
    val HATA_KESIF_YANITSIZ: String,
    val HATA_SERVIS_YOK: String,
    val HATA_KANAL_YOK: String,
    val HATA_KURULUMDA_KOPTU: String,
    val HATA_YAZILAMADI: String,
    val HATA_YANITSIZ: String,
    // ------------------------------------------------------------ panel
    val OLCUM_BOLUM: String,
    val PANEL_ACIKLAMA: String,
    val ILK_OLCUM_BEKLENIYOR: String,
    val OLCUM_YOK: String,
    val BAGLANTI_MENUSUNU_AC: String,
    val KAYIT_HATASI: String,
    val SESSIZ_HIC: String,
    val SESSIZ: (Int) -> String,
    val AKISI_BASLAT: (Int) -> String,
    val WIFI_IPUCU: String,
    val WIFI_KAPALI_UYARISI: String,
    val KOMUT_GONDERILDI: String,
    val KOMUT_GONDERILEMEDI: String,
    val CIHAZ_BOLUM: String,
    val CIHAZ_ACIKLAMA: String,
    val CIHAZ_KIMLIGI: String,
    val CIHAZ_SAATI: String,
    val TELEFON_SAATI: String,
    val KAYNAK: String,
    val EK_ALAN_NOTU: String,
    val SON_CERCEVE: String,
    /** Olcu adlari, cercevedeki anahtara gore (veri/Alanlar.kt ile ayni anahtarlar). */
    val ALAN_ADLARI: Map<String, String>,
    /** Grafik secim kutusundaki kisa adlar. */
    val ALAN_KISALARI: Map<String, String>,
    // ------------------------------------------------------------ grafik
    val OLCU: String,
    val ARALIK_15: String,
    val ARALIK_60: String,
    val ARALIK_TUMU: String,
    val SON_15_DAKIKA: String,
    val SON_60_DAKIKA: String,
    val OLCU_GELMIYOR: String,
    val EN_DUSUK: String,
    val EN_YUKSEK: String,
    val ORTALAMA: String,
    val OLCUM_SAYISI: String,
    val OLCU_VERISI_YOK: String,
    val ARALIKTA_OLCUM_YOK: String,
    val SON_OLCUM: (String) -> String,
    val VERI_YOK: String,
    val GRAFIK_ACIKLAMA: String,
    // ------------------------------------------------------------ kayit
    val PIL_UYARISI: String,
    val MUAFIYET_ISTE: String,
    val OLCUM_KAYDI: String,
    val OLCUM_KAYDI_ACIKLAMA: String,
    val KAYIT_SURUYOR: (String) -> String,
    val KAYIT_KAPALI: String,
    val BASLAT: String,
    val DURDUR: String,
    val YAZILAN_OLCUM_SATIRI: String,
    val HAM_KAYIT_SATIRI: String,
    val HATA: String,
    val KAYIT_ARALIGI: String,
    val KAYIT_ARALIGI_GUNCELLENDI: String,
    val GNSS_KAYDI: String,
    val GNSS_ACIKLAMA: (Int) -> String,
    val GNSS_SURUYOR: (String) -> String,
    val GNSS_KAPALI: String,
    val YAZILAN_FIX_SATIRI: String,
    val KONUM_BOSLUGU: String,
    val BOSLUK_OZETI: (Int, Long) -> String,
    val YOK: String,
    val CIHAZIN_KONUMU: String,
    val KONUM_GELMIYOR: String,
    val KONUM_GELMIYOR_SURE: (Int) -> String,
    val CIHAZIN_EK_ALANLARI: String,
    val KAYDEDILIYOR: String,
    val CIHAZ_GONDERMIYOR: String,
    val KONUM_YOK_UYARISI: String,
    val ARKA_PLAN: String,
    val ARKA_PLAN_ACIKLAMA: String,
    val BOOT_SURDUR: String,
    val PIL_OPTIMIZASYONU: String,
    val PIL_MUAF: String,
    val PIL_ACIK: String,
    val ARKA_PLAN_AYARLARI: String,
    val LISTEYI_TAZELE: String,
    val OTURUM_DOSYALARI: String,
    val DOSYALAR_ACIKLAMA: (String) -> String,
    val KAYIT_DOSYASI_YOK: String,
    val HAM: String,
    val IZ: String,
    val PAYLAS: String,
    val FARKLI_KAYDET: String,
    val IZ_OKUNUYOR: String,
    val IZ_OKUNAMADI: String,
    val IZ_KONUM_KOLONU_YOK: String,
    val IZ_KONUM_SATIRI_YOK: String,
    val IZ_BASLIK_OKUNAMADI: String,
    val DOSYA_BULUNAMADI: String,
    val YAZMA_HATASI: String,
    val DOSYA_ACILAMADI: String,
    // ------------------------------------------------------------ terminal
    val CIHAZ_KOMUTLARI: String,
    val TERMINAL_ACIKLAMA: String,
    val CIHAZ_BILGISI: String,
    val SAATI_AYARLA: String,
    val GONDERME_ARALIGI: String,
    val UYGULA: String,
    val KONSOL: String,
    val KOMUT_IPUCU: String,
    val GONDER: String,
    val KOMUT_CIHAZ_YOK: String,
    val SAAT_KOMUTU_GONDERILDI: String,
    val GECERLI_SANIYE: String,
    val ARALIK_UYGULANDI: (Int) -> String,
    // ------------------------------------------------------------ GNSS izi
    val GNSS_IZI: String,
    val NOKTA: String,
    val BASLANGIC_BITIS: String,
    val SURE: String,
    val SN: String,
    val YOL_UZUNLUGU: String,
    val NET_YER_DEGISIMI: String,
    val ORTALAMA_HIZ: String,
    val EN_YUKSEK_HIZ: String,
    val EN_BUYUK_ADIM: String,
    val NOKTA_NOKTA_HIZ: (String) -> String,
    val IZ_BOSLUK: (Int, Long, Long) -> String,
    val KESINTISIZ_FIX: String,
    val YUKSEKLIK_BARO: String,
    val IZ_ACIKLAMA: String,
    val KONUM_VERISI_YOK: String,
    val BASLANGIC: String,
    val BITIS: String,
    val NEREDEYSE_SABIT: (String) -> String,
    // ------------------------------------------------------------ arka plan rehberi
    val REHBER_BASLIK: String,
    val REHBER_GIRIS: String,
    val ADIM1_BASLIK: String,
    val ADIM1: String,
    val UYGULAMA_BASLATMA_AC: String,
    val ADIM2_BASLIK: String,
    val ADIM2: (Boolean) -> String,
    val UYGULAMA_BILGISI: String,
    val ADIM3_BASLIK: String,
    val ADIM3: String,
    val ADIM4_BASLIK: String,
    val ADIM4: String,
    val REHBER_DENEME: String,
    // ------------------------------------------------------------ paylasma
    val HAZIRLANAMADI: String,
    val KAYDEDILDI: (String) -> String,
    val KAYDEDILEMEDI: (String) -> String,
    val KAYDETME_EKRANI_ACILAMADI: String,
    val PAYLAS_BASLIK: (String) -> String,
    // ------------------------------------------------------------ bildirim (arka plan servisi)
    val BILDIRIM_KANALI: String,
    val BILDIRIM_KANALI_ACIKLAMA: String,
    val BILDIRIM_BLE_BAGLI: String,
    val BILDIRIM_BAGLANIYOR: String,
    val BILDIRIM_KOPTU: String,
    val BILDIRIM_BAGLANTI_YOK: String,
    val BILDIRIM_KAYIT: (Int) -> String,
    val BILDIRIM_GNSS: (Int, Boolean) -> String,
)

val MetinlerTr = Metinler(
    MENU = "Bağlantı menüsü",
    SECENEKLER = "Seçenekler",
    ACIKLAMA = "Açıklama",
    TEMA = "Tema",
    TEMA_ACIK = "Açık",
    TEMA_KOYU = "Koyu",
    DIL = "Dil",
    HAKKINDA = "Hakkında",
    TAMAM = "Tamam",
    KAPAT = "Kapat",
    VAZGEC = "Vazgeç",
    PANEL = "Panel",
    GRAFIK = "Grafik",
    KAYIT = "Kayıt",
    TERMINAL = "Terminal",
    KAYIT_ROZETI = "KAYIT",
    BAGLANTI_YOK = "Bağlantı yok",

    GELISTIRICI = "Geliştirici",
    SURUM = "Sürüm",
    CIHAZ_YAZILIMI = "Uyumlu cihaz yazılımı",
    LISANS = "Lisans",
    LISANS_OZETI =
        "Bu uygulama MIT Lisansı ile açık kaynak olarak sunulur. Yazılımı kullanma, kopyalama, " +
            "değiştirme, birleştirme, yayımlama, dağıtma, alt lisanslama ve satma hakkı; telif hakkı " +
            "bildiriminin ve lisans metninin korunması koşuluyla serbesttir. Yazılım, açık veya zımni " +
            "hiçbir garanti verilmeksizin \"olduğu gibi\" sunulur.",
    TELIF = "Telif hakkı",

    BAGLANTI = "Bağlantı",
    BAGLANTI_ACIKLAMA =
        "Ölçüm akışı telefona yalnızca Bluetooth (BLE) üzerinden ulaşır. Cihaz aynı anda tek bağlantı " +
            "kabul eder; PC paneli bağlıyken telefonun bağlantısı kurulamaz. Cihaz reklam yayınında " +
            "servis bildirmediği için adından tanınır ve adı HWS ile başlayan cihazlar listenin başında " +
            "yer alır; \"Tüm cihazları göster\" seçeneği adı farklı yazılmış bir cihazın da görünmesini " +
            "sağlar. Son bağlanılan cihaz hatırlanır ve uygulama yeniden açıldığında bağlantı " +
            "kendiliğinden kurulur.",
    BLE_BOLUM = "Bluetooth (BLE)",
    CIHAZ_ARA = "Cihaz Ara",
    TARAMAYI_DURDUR = "Taramayı Durdur",
    BAGLAN = "Bağlan",
    BAGLANTIYI_KES = "Bağlantıyı Kes",
    BAGLI = "Bağlı",
    BAGLANIYOR = "Bağlanıyor…",
    TARANIYOR = "Taranıyor…",
    TUM_CIHAZLAR = "Tüm cihazları göster",
    CIHAZ_LISTESI_BOS = "Cihaz listesi boş; tarama yapıldığında yakındaki cihazlar burada listelenir.",
    SON_CIHAZ = "Son cihaz",
    SON_BAGLANILAN = "son bağlanılan cihaz",
    CERCEVE_SAYISI = { "$it çerçeve" },
    SON_CERCEVE_YASI = { "son çerçeve $it sn önce" },
    ALINDI = { "$it alındı" },
    VERI_BEKLENIYOR = "veri bekleniyor",
    SON_HATA = "Son hata",
    SINYAL = "Sinyal",
    SINYAL_COK_GUCLU = "Çok güçlü",
    SINYAL_GUCLU = "Güçlü",
    SINYAL_ORTA = "Orta",
    SINYAL_ZAYIF = "Zayıf",
    SINYAL_COK_ZAYIF = "Çok zayıf",
    UZAKLIK_COK_YAKIN = "Cihaz çok yakın.",
    UZAKLIK_YAKIN = "Cihaz yakın.",
    UZAKLIK_ORTA = "Cihaz orta uzaklıkta.",
    UZAKLIK_UZAK = "Cihaz uzak; bağlantı kopabilir.",
    UZAKLIK_SINIR = "Cihaz menzil sınırında; bağlantı kopmak üzere.",
    SINYAL_OLCULUYOR = "ölçülüyor…",
    SINYAL_ACIKLAMA =
        "Sinyal gücü (RSSI), telefonun cihazdan aldığı radyo sinyalinin düzeyidir ve dBm ile ölçülür; " +
            "sıfıra yakın değer daha güçlü sinyal demektir. Bağlantı sürerken ekran açıkken iki saniyede " +
            "bir, ekran kapalıyken bağlantı yoklamasıyla on saniyede bir okunur; tek okuma birkaç dB " +
            "oynadığı için son okumaların ortalaması gösterilir. Uzaklık bu değerden yalnızca kabaca " +
            "çıkarılabilir: açık alanda −60 dBm ve üstü genellikle bir iki metreyi, −70 dBm birkaç metreyi, " +
            "−80 dBm on metre kadarını gösterir; −90 dBm'nin altında bağlantı kopabilir. Duvar, araç " +
            "gövdesi ya da insan vücudu sinyali 10–20 dB zayıflatabildiği için aynı uzaklıkta farklı " +
            "değerler okunabilir. Yürürken değerin artması cihaza yaklaşıldığını, azalması uzaklaşıldığını " +
            "gösterir.",
    BT_IZIN_GEREKLI = "Bluetooth izni verilmedi. Cihazı bulmak ve bağlanmak için bu izin gereklidir.",
    IZIN_VER = "İzin Ver",
    UYGULAMA_AYARLARI = "Uygulama ayarları",
    BT_KAPALI = "Telefonun Bluetooth'u kapalı. Tarama ve bağlantı için açılması gereklidir.",
    BT_AC = "Bluetooth'u Aç",
    BT_YOK = "Bu telefonda Bluetooth desteklenmiyor.",
    IZIN_YOK_BILDIRIM = "Bluetooth izni verilmeden cihaza bağlanılamaz.",
    OTOMATIK_YENIDEN_BAGLAN = "Otomatik yeniden bağlan",
    OTOMATIK_YENIDEN_BAGLAN_ACIKLAMA =
        "Bağlantı kendiliğinden koptuğunda uygulama, beş saniyeden başlayıp otuz saniyeye kadar uzayan " +
            "aralıklarla yeniden bağlanmayı dener. Bağlantı elle kesildiğinde yeniden deneme yapılmaz.",
    AKIS_BASLAT = "Bağlanınca ölçüm akışını başlat",
    AKIS_BASLAT_ACIKLAMA =
        "Cihazın bu yazılım sürümü (FW 1.40), yeni bir bağlantıda ölçüm göndermeyi kendiliğinden " +
            "sürdürmez. Bu nedenle bağlantı kurulunca cihaza AT+AutoSend komutu yazılır; ölçüm gelmezse " +
            "komut en çok üç kez yinelenir. Gönderme aralığı Terminal ekranından değiştirilir.",
    UYGULAMAYI_KAPAT = "Uygulamayı Kapat",
    UYGULAMAYI_KAPAT_ACIKLAMA =
        "Ekran kapandığında veya başka bir uygulamaya geçildiğinde bağlantı ve kayıt arka planda sürer; " +
            "bildirim alanındaki kalıcı bildirim bunun göstergesidir. Bu düğme ise açık kayıtları " +
            "durdurur, Bluetooth bağlantısını keser ve arka plan servisini kapatır. Kayıt dosyaları silinmez.",
    KAPATILSIN_MI = "Uygulama kapatılsın mı?",
    KAPAT_ONAY_METNI =
        "Açık kayıtlar durdurulur, Bluetooth bağlantısı kesilir ve arka plan servisi kapanır. " +
            "Kayıt dosyaları silinmez.",

    HATA_TARAMA = { "Tarama hatası (kod $it)" },
    HATA_GECERSIZ_ADRES = "Geçersiz adres",
    HATA_BAGLANTI_BASLATILAMADI = "Bağlantı başlatılamadı",
    HATA_ZAMAN_ASIMI = "Zaman aşımı: cihaz kapsama alanında değil, kapalı ya da başka bir cihaza bağlı",
    HATA_IPTAL = "İptal edildi",
    HATA_CIHAZ_KAPATTI = "Cihaz bağlantıyı kapattı",
    HATA_GATT_DURUMU = { "GATT durumu $it" },
    HATA_KESIF_YANITSIZ = "Cihaz servis listesine yanıt vermedi",
    HATA_SERVIS_YOK = "Cihazın servis listesi boş",
    HATA_KANAL_YOK = "Veri kanalı bulunamadı",
    HATA_KURULUMDA_KOPTU = "Bağlantı kurulurken koptu",
    HATA_YAZILAMADI = "Cihaza yazılamadı",
    HATA_YANITSIZ = "Bağlantı yanıt vermiyor",

    OLCUM_BOLUM = "Ölçüm",
    PANEL_ACIKLAMA =
        "Değerler cihazdan geldiği gibi gösterilir: birim çevrilmez, yuvarlama yapılmaz; 51.70 değeri " +
            "51.7'ye kısaltılmaz. Birim etiketleri, cihazın her çerçevede bildirdiği birim kodlarına " +
            "(U_T, U_RH, U_P, U_S, U_I) göre yazılır. Cihazın göndermediği ölçüler \"---\" ile " +
            "gösterilir; donanım ve yazılım sürümüne göre bazı alanlar hiç gelmeyebilir.",
    ILK_OLCUM_BEKLENIYOR = "Cihaz bağlı; ilk ölçüm bekleniyor.",
    OLCUM_YOK = "Henüz ölçüm yok. Bağlantı, sol üstteki menüden kurulur.",
    BAGLANTI_MENUSUNU_AC = "Bağlantı menüsünü aç",
    KAYIT_HATASI = "Kayıt hatası",
    SESSIZ_HIC = "BLE bağlı ancak henüz ölçüm gelmedi.",
    SESSIZ = { "BLE bağlı ancak $it saniyedir ölçüm gelmiyor." },
    AKISI_BASLAT = { "Akışı başlat (AT+AutoSend=$it)" },
    WIFI_IPUCU =
        "Cihazın bu yazılım sürümü (FW 1.40) WiFi kapalıyken ölçüm göndermez; bu nedenle cihazda " +
            "Setting → Communication → WiFi açık olmalıdır.",
    WIFI_KAPALI_UYARISI =
        "Cihazın WiFi'si kapatıldı. Cihazın bu yazılım sürümü (FW 1.40) WiFi kapalıyken ölçüm " +
            "göndermez; Bluetooth bağlantısı ve komutlar çalışmaya devam eder. Ölçüm, cihazda " +
            "Setting → Communication → WiFi açıldığında kendiliğinden yeniden gelir.",
    KOMUT_GONDERILDI = "Komut gönderildi.",
    KOMUT_GONDERILEMEDI = "Komut gönderilemedi.",
    CIHAZ_BOLUM = "Cihaz",
    CIHAZ_ACIKLAMA =
        "Panelde kutusu bulunmayan alanlar (konum, referans yükseklikleri, pil gerilimi gibi) bu " +
            "listede yer alır. Kılavuzda tanımlı olmayan alanların adı bilinmediği için anahtarlarıyla " +
            "ve değiştirilmeden gösterilir; bu alanlar kayıt dosyasında diger_alanlar kolonuna yazılır.",
    CIHAZ_KIMLIGI = "Cihaz kimliği",
    CIHAZ_SAATI = "Cihaz saati",
    TELEFON_SAATI = "Telefon saati",
    KAYNAK = "Kaynak",
    EK_ALAN_NOTU = "cihazın ek alanı",
    SON_CERCEVE = "Son çerçeve",
    ALAN_ADLARI = mapOf(
        "T" to "Sıcaklık", "RH" to "Bağıl nem", "CDP" to "Çiy noktası", "HUMI" to "Mutlak nem",
        "AP" to "Hava basıncı", "WS" to "Rüzgâr hızı", "WD" to "Rüzgâr yönü", "LIGHT" to "Işık şiddeti",
        "UV" to "Morötesi", "IRT" to "Kızılötesi sıcaklık", "MAG" to "Pusula", "ALT" to "Yükseklik",
        "RAIN" to "Yağış", "BAT" to "Pil", "BATV" to "Pil gerilimi", "HQNH" to "QNH referans yüksekliği",
        "HQFE" to "QFE referans yüksekliği", "LATI" to "Enlem", "LONGI" to "Boylam", "RTC" to "Cihaz saati",
    ),
    ALAN_KISALARI = mapOf(
        "T" to "Sıcaklık", "RH" to "Bağıl nem", "CDP" to "Çiy nok.", "HUMI" to "Mutlak nem",
        "AP" to "Basınç", "WS" to "Rüzgâr hızı", "WD" to "Rüzgâr yönü", "LIGHT" to "Işık",
        "UV" to "Morötesi", "IRT" to "Kızılötesi", "MAG" to "Pusula", "ALT" to "Yükseklik",
        "RAIN" to "Yağış", "BAT" to "Pil", "BATV" to "Pil gerilimi", "HQNH" to "hQNH",
        "HQFE" to "hQFE", "LATI" to "Enlem", "LONGI" to "Boylam", "RTC" to "Cihaz saati",
    ),

    OLCU = "Ölçü",
    ARALIK_15 = "15 dk",
    ARALIK_60 = "60 dk",
    ARALIK_TUMU = "Tümü",
    SON_15_DAKIKA = "Son 15 dakika",
    SON_60_DAKIKA = "Son 60 dakika",
    OLCU_GELMIYOR = "gelmiyor",
    EN_DUSUK = "En düşük",
    EN_YUKSEK = "En yüksek",
    ORTALAMA = "Ortalama",
    OLCUM_SAYISI = "Ölçüm",
    OLCU_VERISI_YOK = "Bu ölçü için henüz veri yok.",
    ARALIKTA_OLCUM_YOK = "Bu aralıkta ölçüm yok",
    SON_OLCUM = { "son ölçüm $it" },
    VERI_YOK = "veri yok",
    GRAFIK_ACIKLAMA =
        "Grafikte yalnızca kesintisiz ölçüm dizileri birleştirilir. Bağlantı koptuğunda, iki ölçüm " +
            "arasındaki süre beklenen gönderme aralığının üç katını (en az 20 saniye) aştığında veya " +
            "değer sayı olarak okunamadığında çizgi bölünür; boşluktan düz çizgi geçirilmez. Ölçüm " +
            "gelmeyen süreler taralı alan olarak gösterilir ve çizgi parçalarının uçları noktayla " +
            "işaretlenir. Zaman ekseni şimdiki âna kadar uzar; bu nedenle akış durduğunda son ölçümden " +
            "sonraki boş süre de görünür. Parmak grafiğin üzerinde yatay kaydırıldığında veya basılı " +
            "tutulduğunda, o noktadaki değer cihazın yazdığı biçimde saati ve tarihiyle bir balonda " +
            "gösterilir. Çizgi ve istatistikler sayısal kopyayı kullanır; grafik son 20.000 ölçümü " +
            "tutar, kayıt dosyası bu sınırdan etkilenmez. Listede \"gelmiyor\" ile işaretlenen ölçü, " +
            "cihazın son çerçevesinde bulunmayan ölçüdür.",

    PIL_UYARISI = "Pil optimizasyonu açık: ekran kapalıyken kayıt kesilebilir.",
    MUAFIYET_ISTE = "Muafiyet iste",
    OLCUM_KAYDI = "Ölçüm kaydı (tüm alanlar)",
    OLCUM_KAYDI_ACIKLAMA =
        "Kayıt açıkken her çerçeve tüm alanlarıyla hws1000_….csv dosyasına, cihazdan gelen bütün " +
            "satırlar …_ham.txt dosyasına yazılır. Kayıt aralığı 0 olduğunda her çerçeve yazılır; " +
            "örneğin 60 olduğunda dakikada bir satır yazılır, panel ve grafik ise her çerçeveyle " +
            "tazelenmeye devam eder. Ölçüm kaydı ile GNSS kaydı birbirinden bağımsızdır ve aynı anda " +
            "açık olabilir.",
    KAYIT_SURUYOR = { "Kayıt sürüyor: $it.csv" },
    KAYIT_KAPALI = "Kayıt kapalı",
    BASLAT = "Başlat",
    DURDUR = "Durdur",
    YAZILAN_OLCUM_SATIRI = "Yazılan ölçüm satırı",
    HAM_KAYIT_SATIRI = "Ham kayıt satırı",
    HATA = "Hata",
    KAYIT_ARALIGI = "Kayıt aralığı (sn, 0 = her çerçeve)",
    KAYIT_ARALIGI_GUNCELLENDI = "Kayıt aralığı güncellendi.",
    GNSS_KAYDI = "GNSS kaydı (saniyede bir, yalnızca konum)",
    GNSS_ACIKLAMA = { n ->
        "GNSS kaydı saniyede bir yalnızca konum satırı yazar (gnss_….csv) ve dosyada yalnızca gerçek " +
            "fix satırları bulunur. Konum gelmediği sürece satır yazılmaz ve izde boşluk kalır; konum " +
            "geri geldiğinde ilk satırın bosluk_sn kolonu boşluğun süresini bildirir. Konum için " +
            "cihazda Setting → Communication → GPS ON ayarının açık olması ve gökyüzünün görünmesi " +
            "gerekir. Kayıt açıkken cihaz saniyede bir gönderir; kullanıcının gönderme aralığı " +
            "($n sn) kayıt durunca yeniden uygulanır. cerceve_yasi_sn değerinin 1,0'dan küçük olması, " +
            "satırın o saniyeye ait taze veriden yazıldığını gösterir."
    },
    GNSS_SURUYOR = { "GNSS kaydı sürüyor: $it.csv" },
    GNSS_KAPALI = "GNSS kaydı kapalı",
    YAZILAN_FIX_SATIRI = "Yazılan satır (gerçek fix)",
    KONUM_BOSLUGU = "Konum boşluğu",
    BOSLUK_OZETI = { n, sn -> "$n adet, en uzun $sn sn" },
    YOK = "yok",
    CIHAZIN_KONUMU = "Cihazın konumu",
    KONUM_GELMIYOR = "gelmiyor",
    KONUM_GELMIYOR_SURE = { "gelmiyor ($it saniyedir)" },
    CIHAZIN_EK_ALANLARI = "Cihazın ek alanları",
    KAYDEDILIYOR = "kaydediliyor",
    CIHAZ_GONDERMIYOR = "cihaz göndermiyor",
    KONUM_YOK_UYARISI = "Cihaz konum göndermiyor (GPS kapalı ya da uydu görünmüyor).",
    ARKA_PLAN = "Arka plan",
    ARKA_PLAN_ACIKLAMA =
        "Bu seçenek açıkken telefon kayıt sürerken yeniden başlarsa uygulama kendiliğinden açılır ve " +
            "kayda aynı dosyadan devam eder. Pil optimizasyonu açık kaldığında Android, ekran kapalıyken " +
            "uygulamayı uyutabilir; bazı üreticilerin sistemleri (örneğin Honor/MagicOS) kendi güç " +
            "yöneticileriyle uygulamayı ayrıca kapatabilir. Elle yapılması gereken ayarlar Arka plan " +
            "ayarları satırında anlatılır.",
    BOOT_SURDUR = "Telefon yeniden başlarsa kaydı sürdür",
    PIL_OPTIMIZASYONU = "Pil optimizasyonu",
    PIL_MUAF = "muaf",
    PIL_ACIK = "açık (kayıt kesilebilir)",
    ARKA_PLAN_AYARLARI = "Arka plan ayarları",
    LISTEYI_TAZELE = "Listeyi tazele",
    OTURUM_DOSYALARI = "Oturum dosyaları",
    DOSYALAR_ACIKLAMA = { paket ->
        "Kayıt klasörü Android/data/$paket/files/kayitlar yoludur ve telefon USB ile bilgisayara " +
            "bağlandığında görünür. Dosya adları ve kolonlar PC sürümüyle aynıdır; dosyalar PC panelinde " +
            "açılabilir. Her satır geldiği anda diske yazıldığı için uygulama beklenmedik biçimde " +
            "kapanırsa o ana kadarki veri dosyada kalır ve uygulama yeniden açıldığında kayıt aynı " +
            "dosyadan sürer. CSV, Ham, GPX ve GeoJSON düğmeleri dosyayı paylaşma ya da farklı kaydetme " +
            "seçeneklerini sunar; İz düğmesi konum izini açar."
    },
    KAYIT_DOSYASI_YOK = "Henüz kayıt dosyası yok.",
    HAM = "Ham",
    IZ = "İz",
    PAYLAS = "Paylaş",
    FARKLI_KAYDET = "Farklı kaydet…",
    IZ_OKUNUYOR = "İz okunuyor…",
    IZ_OKUNAMADI = "İz okunamadı",
    IZ_KONUM_KOLONU_YOK = "Bu dosyada konum kolonu yok.",
    IZ_KONUM_SATIRI_YOK = "Dosyada geçerli konum satırı yok; cihazın GPS'i kapalı olabilir.",
    IZ_BASLIK_OKUNAMADI = "Dosya başlığı okunamadı.",
    DOSYA_BULUNAMADI = "Dosya bulunamadı.",
    YAZMA_HATASI = "yazma hatası",
    DOSYA_ACILAMADI = "dosya açılamadı",

    CIHAZ_KOMUTLARI = "Cihaz komutları",
    TERMINAL_ACIKLAMA =
        "Cihazın tanıdığı komutlar yalnızca üç tanedir ve büyük/küçük harfe duyarlıdır: AT##Info " +
            "(cihaz bilgisi), AT+RTC=yyyy-AA-GG SS:DD:ss (cihaz saati; düğme telefonun saatini yazar) " +
            "ve AT+AutoSend=N (N saniyede bir gönderme; 0 kapatır). Komutlar CR LF ile biter; cihaz " +
            "komutu aynen geri gönderir ve sonuna \"OK!\" ya da \"ERROR!\" ekler. 1–3600 saniye " +
            "arasındaki gönderme aralığı saklanır ve her yeni bağlantıda cihaza yeniden yazılır. " +
            "Konsolda gönderilen satırlar vurgu renginde, uygulamanın notları \"*\" işaretiyle soluk " +
            "görünür; konsol satırları çevrilmez.",
    CIHAZ_BILGISI = "Cihaz bilgisi (AT##Info)",
    SAATI_AYARLA = "Cihaz saatini ayarla",
    GONDERME_ARALIGI = "Gönderme aralığı (sn, 0 = kapalı)",
    UYGULA = "Uygula",
    KONSOL = "Konsol",
    KOMUT_IPUCU = "AT komutu (örn. AT##Info)",
    GONDER = "Gönder",
    KOMUT_CIHAZ_YOK = "Komut gönderilemedi: bağlı cihaz yok.",
    SAAT_KOMUTU_GONDERILDI = "Saat komutu gönderildi (telefon saati).",
    GECERLI_SANIYE = "Geçerli bir saniye değeri gereklidir.",
    ARALIK_UYGULANDI = { "AT+AutoSend=$it uygulandı." },

    GNSS_IZI = "GNSS izi",
    NOKTA = "Nokta",
    BASLANGIC_BITIS = "Başlangıç → bitiş",
    SURE = "Süre",
    SN = "sn",
    YOL_UZUNLUGU = "Yol uzunluğu",
    NET_YER_DEGISIMI = "Net yer değişimi",
    ORTALAMA_HIZ = "Ortalama hız",
    EN_YUKSEK_HIZ = "En yüksek hız (5 sn pencere)",
    EN_BUYUK_ADIM = "En büyük tek adım",
    NOKTA_NOKTA_HIZ = { "nokta nokta en yüksek hız $it km/h" },
    IZ_BOSLUK = { n, a, b -> "$n adet · en uzun $a sn · toplam $b sn" },
    KESINTISIZ_FIX = "yok (kesintisiz fix)",
    YUKSEKLIK_BARO = "Yükseklik (barometrik)",
    IZ_ACIKLAMA =
        "Çizim harita döşemesi kullanmaz; bu nedenle hiçbir konum verisi telefondan dışarı " +
            "gönderilmez. Sokak zemini üzerinde görüntüleme için GPX dosyası gpx.studio, Google Earth, " +
            "QGIS veya GPXSee gibi bir görüntüleyicide açılabilir. Konum gelmeyen aralıklar izde kesik " +
            "çizgiyle gösterilir. Hız cihazdan gelmez, ardışık noktalardan hesaplanır; tek bir hatalı " +
            "fix nokta nokta hızı şişirdiği için beş saniyelik pencere üzerinden hesaplanan değer " +
            "gösterilir. En büyük tek adım ve nokta nokta en yüksek hız GNSS sıçramalarının " +
            "göstergesidir. Yol uzunluğu GNSS gezinmesini de içerir; gerçek yer değişimini net yer " +
            "değişimi gösterir. Yükseklik cihazın barometrik yüksekliğidir ve basınçla birlikte " +
            "gezinir. İze ve GPX dosyasına dokunulmaz, hiçbir nokta silinmez; GPX'teki zaman " +
            "damgaları UTC'dir.",
    KONUM_VERISI_YOK = "Konum verisi yok",
    BASLANGIC = "başlangıç",
    BITIS = "bitiş",
    NEREDEYSE_SABIT = { "cihaz neredeyse sabit (yer değişimi $it m)" },

    REHBER_BASLIK = "Kesintisiz kayıt için telefon ayarları",
    REHBER_GIRIS =
        "Bazı telefon üreticileri, Android'in pil ayarından bağımsız kendi güç yöneticileriyle arka " +
            "plandaki uygulamaları kapatabilir; bu nedenle Android'in pil ayarı tek başına yeterli " +
            "olmayabilir. Bu ayarlar uygulama tarafından değiştirilemez ve bir kez elle yapılır. " +
            "Ayarların adı ve yeri markaya ve sistem sürümüne göre değişir; aşağıdaki adımlar örnek " +
            "olarak Honor/MagicOS'taki ayarları anlatır. Başka markalarda benzer ayarlar genellikle " +
            "Ayarlar altındaki Uygulamalar ya da Pil bölümünde bulunur.",
    ADIM1_BASLIK = "1. Uygulama başlatma: elle yönetim",
    ADIM1 =
        "Honor/MagicOS'ta Ayarlar → Uygulamalar → Uygulama başlatma (bazı sürümlerde Pil → Uygulama " +
            "başlatma) ekranında HWS1000 Control Panel için \"Otomatik yönet\" kapatılır; açılan " +
            "pencerede \"Otomatik başlatma\", \"İkincil başlatma\" ve \"Arka planda çalış\" açık " +
            "bırakılır. Başka markalarda benzer bir ayar farklı bir adla bulunabilir; bu ekran " +
            "bulunamazsa düğme uygulama bilgisini açar.",
    UYGULAMA_BASLATMA_AC = "Uygulama başlatma ekranını aç",
    ADIM2_BASLIK = "2. Pil kullanımı: sınırsız",
    ADIM2 = { muaf ->
        "Uygulama pil optimizasyonundan muaf tutulur; uygulama bilgisindeki Pil bölümünde " +
            "\"Sınırsız\" seçeneği varsa o seçilir. Şu anki durum: " +
            if (muaf) "muaf." else "MUAF DEĞİL."
    },
    UYGULAMA_BILGISI = "Uygulama bilgisi",
    ADIM3_BASLIK = "3. Son uygulamalarda kilit",
    ADIM3 =
        "Honor/MagicOS'ta son uygulamalar (görev listesi) ekranında HWS1000 Control Panel kartı " +
            "aşağı çekildiğinde kilit simgesi görünür. Kilitli uygulama \"tümünü temizle\" işleminde " +
            "ve ekran kilitlendiğinde yapılan temizlikte kapatılmaz.",
    ADIM4_BASLIK = "4. Kalıcı bildirim",
    ADIM4 =
        "Bağlantı ya da kayıt sürerken bildirim çubuğunda \"HWS1000\" bildirimi durur; bu bildirim " +
            "arka plan servisinin göstergesidir. Bildirim izni kapalıysa bildirim görünmez, servis " +
            "yine çalışır.",
    REHBER_DENEME =
        "Doğrulama için kayıt başlatılıp ekran kapatılabilir; 30 dakika sonra Kayıt sekmesindeki " +
            "satır sayısı geçen süreyle karşılaştırılır (GNSS kaydında saniyede bir satır yazılır). " +
            "Uygulama yine de kapatılırsa, yeniden açıldığında kayıt aynı dosyadan sürer.",

    HAZIRLANAMADI = "Dosya hazırlanamadı",
    KAYDEDILDI = { "Kaydedildi: $it" },
    KAYDEDILEMEDI = { "Kaydedilemedi: $it" },
    KAYDETME_EKRANI_ACILAMADI = "Dosya kaydetme ekranı açılamadı.",
    PAYLAS_BASLIK = { "Paylaş: $it" },

    BILDIRIM_KANALI = "Canlı bağlantı ve kayıt",
    BILDIRIM_KANALI_ACIKLAMA = "Uygulama arka plandayken ve ekran kapalıyken bağlantıyı ve kaydı sürdürür.",
    BILDIRIM_BLE_BAGLI = "BLE bağlı",
    BILDIRIM_BAGLANIYOR = "bağlanıyor",
    BILDIRIM_KOPTU = "bağlantı koptu, yeniden deneniyor",
    BILDIRIM_BAGLANTI_YOK = "bağlantı yok",
    BILDIRIM_KAYIT = { "kayıt: $it satır" },
    BILDIRIM_GNSS = { n, fix -> "GNSS: $n satır, " + if (fix) "fix var" else "fix yok" },
)

val MetinlerEn = Metinler(
    MENU = "Connection menu",
    SECENEKLER = "Options",
    ACIKLAMA = "Details",
    TEMA = "Theme",
    TEMA_ACIK = "Light",
    TEMA_KOYU = "Dark",
    DIL = "Language",
    HAKKINDA = "About",
    TAMAM = "OK",
    KAPAT = "Close",
    VAZGEC = "Cancel",
    PANEL = "Panel",
    GRAFIK = "Chart",
    KAYIT = "Log",
    TERMINAL = "Terminal",
    KAYIT_ROZETI = "REC",
    BAGLANTI_YOK = "Not connected",

    GELISTIRICI = "Developer",
    SURUM = "Version",
    CIHAZ_YAZILIMI = "Compatible device firmware",
    LISANS = "Licence",
    LISANS_OZETI =
        "This application is released as open source under the MIT Licence. Permission to use, copy, " +
            "modify, merge, publish, distribute, sublicense and sell the software is granted free of " +
            "charge, provided the copyright notice and the licence text are retained. The software is " +
            "provided \"as is\", without warranty of any kind, express or implied.",
    TELIF = "Copyright",

    BAGLANTI = "Connection",
    BAGLANTI_ACIKLAMA =
        "The measurement stream reaches the phone only over Bluetooth (BLE). The device accepts a single " +
            "connection at a time; while the PC panel is connected, the phone cannot connect. Because the " +
            "device advertises no service, it is recognised by its name, and devices whose names begin " +
            "with HWS are listed first; the \"Show all devices\" option also lists a device whose name is " +
            "written differently. The last connected device is remembered, and the link is restored on " +
            "its own when the application is reopened.",
    BLE_BOLUM = "Bluetooth (BLE)",
    CIHAZ_ARA = "Scan",
    TARAMAYI_DURDUR = "Stop scan",
    BAGLAN = "Connect",
    BAGLANTIYI_KES = "Disconnect",
    BAGLI = "Connected",
    BAGLANIYOR = "Connecting…",
    TARANIYOR = "Scanning…",
    TUM_CIHAZLAR = "Show all devices",
    CIHAZ_LISTESI_BOS = "The device list is empty; nearby devices are listed here after a scan.",
    SON_CIHAZ = "Last device",
    SON_BAGLANILAN = "last connected device",
    CERCEVE_SAYISI = { "$it frames" },
    SON_CERCEVE_YASI = { "last frame $it s ago" },
    ALINDI = { "$it received" },
    VERI_BEKLENIYOR = "waiting for data",
    SON_HATA = "Last error",
    SINYAL = "Signal",
    SINYAL_COK_GUCLU = "Very strong",
    SINYAL_GUCLU = "Strong",
    SINYAL_ORTA = "Moderate",
    SINYAL_ZAYIF = "Weak",
    SINYAL_COK_ZAYIF = "Very weak",
    UZAKLIK_COK_YAKIN = "The device is very close.",
    UZAKLIK_YAKIN = "The device is close.",
    UZAKLIK_ORTA = "The device is at a medium distance.",
    UZAKLIK_UZAK = "The device is far; the link may drop.",
    UZAKLIK_SINIR = "The device is at the edge of range; the link is about to drop.",
    SINYAL_OLCULUYOR = "measuring…",
    SINYAL_ACIKLAMA =
        "Signal strength (RSSI) is the level of the radio signal the phone receives from the device, " +
            "measured in dBm; values closer to zero mean a stronger signal. While connected, it is read " +
            "every two seconds when the screen is on and every ten seconds by the link check when the " +
            "screen is off; because a single reading varies by a few dB, the average of the latest " +
            "readings is shown. Distance can be inferred from it only roughly: in the open, −60 dBm and " +
            "above usually means a metre or two, −70 dBm a few metres and −80 dBm about ten metres; below " +
            "−90 dBm the link may drop. Walls, vehicle bodies and the human body can weaken the signal by " +
            "10–20 dB, so different values may be read at the same distance. While walking, a rising " +
            "value means approaching the device and a falling one means moving away.",
    BT_IZIN_GEREKLI = "Bluetooth permission was not granted. It is required to find and connect to the device.",
    IZIN_VER = "Grant permission",
    UYGULAMA_AYARLARI = "App settings",
    BT_KAPALI = "The phone's Bluetooth is off. It must be on to scan and connect.",
    BT_AC = "Turn on Bluetooth",
    BT_YOK = "Bluetooth is not supported on this phone.",
    IZIN_YOK_BILDIRIM = "The device cannot be connected without Bluetooth permission.",
    OTOMATIK_YENIDEN_BAGLAN = "Auto-reconnect",
    OTOMATIK_YENIDEN_BAGLAN_ACIKLAMA =
        "When the link drops on its own, the application tries to reconnect at intervals that start at " +
            "five seconds and grow to thirty seconds. No attempt is made after a manual disconnect.",
    AKIS_BASLAT = "Start the stream on connect",
    AKIS_BASLAT_ACIKLAMA =
        "This firmware (FW 1.40) does not resume sending measurements on a new connection by itself. " +
            "The AT+AutoSend command is therefore written to the device once the link is up; if no " +
            "measurement arrives, the command is repeated up to three times. The send interval is " +
            "changed on the Terminal screen.",
    UYGULAMAYI_KAPAT = "Close the app",
    UYGULAMAYI_KAPAT_ACIKLAMA =
        "When the screen turns off or another application is opened, the link and recording continue " +
            "in the background; the persistent notification indicates this. This button, by contrast, " +
            "stops open recordings, closes the Bluetooth link and shuts down the background service. " +
            "Recording files are kept.",
    KAPATILSIN_MI = "Close the application?",
    KAPAT_ONAY_METNI =
        "Open recordings stop, the Bluetooth link is closed and the background service shuts down. " +
            "Recording files are kept.",

    HATA_TARAMA = { "Scan failed (code $it)" },
    HATA_GECERSIZ_ADRES = "Invalid address",
    HATA_BAGLANTI_BASLATILAMADI = "The connection could not be started",
    HATA_ZAMAN_ASIMI = "Timed out: the device is out of range, switched off or connected to another device",
    HATA_IPTAL = "Cancelled",
    HATA_CIHAZ_KAPATTI = "The device closed the connection",
    HATA_GATT_DURUMU = { "GATT status $it" },
    HATA_KESIF_YANITSIZ = "The device did not answer service discovery",
    HATA_SERVIS_YOK = "The device reported no services",
    HATA_KANAL_YOK = "No data channel was found",
    HATA_KURULUMDA_KOPTU = "The link dropped during setup",
    HATA_YAZILAMADI = "Writing to the device failed",
    HATA_YANITSIZ = "The link is not responding",

    OLCUM_BOLUM = "Measurements",
    PANEL_ACIKLAMA =
        "Values are shown exactly as the device sends them: there is no unit conversion and no " +
            "rounding; 51.70 is not shortened to 51.7. Unit labels follow the unit codes (U_T, U_RH, " +
            "U_P, U_S, U_I) that the device reports in every frame. Measurements the device does not " +
            "send are shown as \"---\"; depending on the hardware and firmware, some fields never arrive.",
    ILK_OLCUM_BEKLENIYOR = "Device connected; waiting for the first measurement.",
    OLCUM_YOK = "No measurements yet. The connection is set up from the menu at the top left.",
    BAGLANTI_MENUSUNU_AC = "Open connection menu",
    KAYIT_HATASI = "Recording error",
    SESSIZ_HIC = "BLE is connected but no measurement has arrived yet.",
    SESSIZ = { "BLE is connected but no measurement has arrived for $it s." },
    AKISI_BASLAT = { "Start stream (AT+AutoSend=$it)" },
    WIFI_IPUCU =
        "This device firmware (FW 1.40) sends no measurements while WiFi is off; WiFi must therefore " +
            "be on in Setting → Communication on the device.",
    WIFI_KAPALI_UYARISI =
        "The device's WiFi was switched off. This device firmware (FW 1.40) sends no measurements while " +
            "WiFi is off; the Bluetooth link and commands keep working. Measurements resume on their own " +
            "once WiFi is switched on in Setting → Communication on the device.",
    KOMUT_GONDERILDI = "Command sent.",
    KOMUT_GONDERILEMEDI = "The command could not be sent.",
    CIHAZ_BOLUM = "Device",
    CIHAZ_ACIKLAMA =
        "Fields without a box on the panel (such as position, reference heights and battery voltage) " +
            "appear in this list. Fields not defined in the manual are shown with their keys and " +
            "unchanged, because their names are unknown; they are written to the diger_alanlar column " +
            "of the recording file.",
    CIHAZ_KIMLIGI = "Device ID",
    CIHAZ_SAATI = "Device clock",
    TELEFON_SAATI = "Phone clock",
    KAYNAK = "Source",
    EK_ALAN_NOTU = "extra device field",
    SON_CERCEVE = "Last frame",
    ALAN_ADLARI = mapOf(
        "T" to "Temperature", "RH" to "Relative humidity", "CDP" to "Dew point",
        "HUMI" to "Absolute humidity", "AP" to "Air pressure", "WS" to "Wind speed",
        "WD" to "Wind direction", "LIGHT" to "Illuminance", "UV" to "Ultraviolet",
        "IRT" to "Infrared temperature", "MAG" to "Compass", "ALT" to "Altitude", "RAIN" to "Rainfall",
        "BAT" to "Battery", "BATV" to "Battery voltage", "HQNH" to "QNH reference height",
        "HQFE" to "QFE reference height", "LATI" to "Latitude", "LONGI" to "Longitude",
        "RTC" to "Device clock",
    ),
    ALAN_KISALARI = mapOf(
        "T" to "Temperature", "RH" to "Humidity", "CDP" to "Dew point", "HUMI" to "Abs. humidity",
        "AP" to "Pressure", "WS" to "Wind speed", "WD" to "Wind dir.", "LIGHT" to "Light",
        "UV" to "UV", "IRT" to "Infrared", "MAG" to "Compass", "ALT" to "Altitude",
        "RAIN" to "Rain", "BAT" to "Battery", "BATV" to "Battery V", "HQNH" to "hQNH",
        "HQFE" to "hQFE", "LATI" to "Latitude", "LONGI" to "Longitude", "RTC" to "Device clock",
    ),

    OLCU = "Measurement",
    ARALIK_15 = "15 min",
    ARALIK_60 = "60 min",
    ARALIK_TUMU = "All",
    SON_15_DAKIKA = "Last 15 minutes",
    SON_60_DAKIKA = "Last 60 minutes",
    OLCU_GELMIYOR = "not sent",
    EN_DUSUK = "Min",
    EN_YUKSEK = "Max",
    ORTALAMA = "Mean",
    OLCUM_SAYISI = "Samples",
    OLCU_VERISI_YOK = "No data for this measurement yet.",
    ARALIKTA_OLCUM_YOK = "No measurements in this range",
    SON_OLCUM = { "last measurement $it" },
    VERI_YOK = "no data",
    GRAFIK_ACIKLAMA =
        "Only uninterrupted runs of measurements are joined on the chart. The line breaks where the " +
            "link dropped, where the time between two measurements exceeds three times the expected send " +
            "interval (at least 20 seconds), or where a value cannot be read as a number; no straight " +
            "line is drawn across a gap. Periods without measurements are shaded, and the ends of each " +
            "line segment are marked with a dot. The time axis extends to the present moment, so the " +
            "empty period after the last measurement is visible when the stream stops. Sliding a finger " +
            "horizontally over the chart, or holding it still, shows the value at that point in a " +
            "bubble, written as the device sent it, with its time and date. The line and the statistics " +
            "use a numeric copy; the chart keeps the last 20,000 measurements, while the recording file " +
            "is not limited. A measurement marked \"not sent\" in the list was missing from the " +
            "device's last frame.",

    PIL_UYARISI = "Battery optimisation is on: recording may stop while the screen is off.",
    MUAFIYET_ISTE = "Request exemption",
    OLCUM_KAYDI = "Measurement log (all fields)",
    OLCUM_KAYDI_ACIKLAMA =
        "While recording is on, every frame is written with all its fields to the hws1000_….csv file, " +
            "and every line received from the device to the …_ham.txt file. With a log interval of 0 " +
            "every frame is written; with 60, for example, one row is written per minute while the " +
            "panel and the chart keep refreshing with every frame. The measurement log and the GNSS log " +
            "are independent and may run at the same time.",
    KAYIT_SURUYOR = { "Recording: $it.csv" },
    KAYIT_KAPALI = "Not recording",
    BASLAT = "Start",
    DURDUR = "Stop",
    YAZILAN_OLCUM_SATIRI = "Measurement rows written",
    HAM_KAYIT_SATIRI = "Raw log lines",
    HATA = "Error",
    KAYIT_ARALIGI = "Log interval (s, 0 = every frame)",
    KAYIT_ARALIGI_GUNCELLENDI = "Log interval updated.",
    GNSS_KAYDI = "GNSS log (once per second, position only)",
    GNSS_ACIKLAMA = { n ->
        "The GNSS log writes a position-only row once per second (gnss_….csv), and the file contains " +
            "only rows with a real fix. While no position arrives, no row is written and the track has " +
            "a gap; when the position returns, the bosluk_sn column of the first row reports the length " +
            "of the gap. A position requires Setting → Communication → GPS ON on the device and a view " +
            "of the sky. While this log is on, the device sends every second; the user's send interval " +
            "($n s) is applied again when the log stops. A cerceve_yasi_sn value below 1.0 shows that " +
            "the row was written from fresh data of that second."
    },
    GNSS_SURUYOR = { "GNSS logging: $it.csv" },
    GNSS_KAPALI = "GNSS log off",
    YAZILAN_FIX_SATIRI = "Rows written (real fix)",
    KONUM_BOSLUGU = "Position gaps",
    BOSLUK_OZETI = { n, sn -> "$n, longest $sn s" },
    YOK = "none",
    CIHAZIN_KONUMU = "Device position",
    KONUM_GELMIYOR = "not received",
    KONUM_GELMIYOR_SURE = { "not received (for $it s)" },
    CIHAZIN_EK_ALANLARI = "Extra device fields",
    KAYDEDILIYOR = "recorded",
    CIHAZ_GONDERMIYOR = "none sent by the device",
    KONUM_YOK_UYARISI = "The device sends no position (GPS off or no satellites in view).",
    ARKA_PLAN = "Background",
    ARKA_PLAN_ACIKLAMA =
        "With this option on, if the phone restarts while recording, the application starts on its own " +
            "and continues in the same file. While battery optimisation is on, Android may put the " +
            "application to sleep when the screen is off; some manufacturers' systems (for example " +
            "Honor/MagicOS) can additionally close it with their own power manager. The settings that " +
            "have to be made by hand are described under Background settings.",
    BOOT_SURDUR = "Resume recording after a phone restart",
    PIL_OPTIMIZASYONU = "Battery optimisation",
    PIL_MUAF = "exempt",
    PIL_ACIK = "on (recording may stop)",
    ARKA_PLAN_AYARLARI = "Background settings",
    LISTEYI_TAZELE = "Refresh list",
    OTURUM_DOSYALARI = "Session files",
    DOSYALAR_ACIKLAMA = { paket ->
        "The recording folder is Android/data/$paket/files/kayitlar and becomes visible when the phone " +
            "is connected to a computer over USB. File names and columns are the same as in the PC " +
            "version, so the files open in the PC panel. Because every row is written to disk as it " +
            "arrives, data up to an unexpected shutdown stays in the file, and recording resumes in the " +
            "same file when the application is reopened. The CSV, Raw, GPX and GeoJSON buttons offer to " +
            "share the file or save it elsewhere; the Track button opens the position track."
    },
    KAYIT_DOSYASI_YOK = "No recording files yet.",
    HAM = "Raw",
    IZ = "Track",
    PAYLAS = "Share",
    FARKLI_KAYDET = "Save as…",
    IZ_OKUNUYOR = "Reading track…",
    IZ_OKUNAMADI = "The track could not be read",
    IZ_KONUM_KOLONU_YOK = "This file has no position column.",
    IZ_KONUM_SATIRI_YOK = "The file has no valid position row; the device GPS may have been off.",
    IZ_BASLIK_OKUNAMADI = "The file header could not be read.",
    DOSYA_BULUNAMADI = "File not found.",
    YAZMA_HATASI = "write error",
    DOSYA_ACILAMADI = "the file could not be opened",

    CIHAZ_KOMUTLARI = "Device commands",
    TERMINAL_ACIKLAMA =
        "The device recognises only three commands, and they are case-sensitive: AT##Info (device " +
            "information), AT+RTC=yyyy-MM-dd HH:mm:ss (device clock; the button writes the phone's time) " +
            "and AT+AutoSend=N (send every N seconds; 0 turns it off). Commands end with CR LF; the " +
            "device echoes the command and appends \"OK!\" or \"ERROR!\". A send interval between 1 and " +
            "3600 seconds is stored and written to the device again on every new connection. In the " +
            "console, sent lines appear in the accent colour and the application's notes appear faint " +
            "with a \"*\" mark; console lines are not translated.",
    CIHAZ_BILGISI = "Device info (AT##Info)",
    SAATI_AYARLA = "Set device clock",
    GONDERME_ARALIGI = "Send interval (s, 0 = off)",
    UYGULA = "Apply",
    KONSOL = "Console",
    KOMUT_IPUCU = "AT command (e.g. AT##Info)",
    GONDER = "Send",
    KOMUT_CIHAZ_YOK = "Command not sent: no device connected.",
    SAAT_KOMUTU_GONDERILDI = "Clock command sent (phone time).",
    GECERLI_SANIYE = "A valid number of seconds is required.",
    ARALIK_UYGULANDI = { "AT+AutoSend=$it applied." },

    GNSS_IZI = "GNSS track",
    NOKTA = "Points",
    BASLANGIC_BITIS = "Start → end",
    SURE = "Duration",
    SN = "s",
    YOL_UZUNLUGU = "Path length",
    NET_YER_DEGISIMI = "Net displacement",
    ORTALAMA_HIZ = "Average speed",
    EN_YUKSEK_HIZ = "Top speed (5 s window)",
    EN_BUYUK_ADIM = "Largest single step",
    NOKTA_NOKTA_HIZ = { "point-to-point top speed $it km/h" },
    IZ_BOSLUK = { n, a, b -> "$n · longest $a s · total $b s" },
    KESINTISIZ_FIX = "none (continuous fix)",
    YUKSEKLIK_BARO = "Altitude (barometric)",
    IZ_ACIKLAMA =
        "The drawing uses no map tiles, so no position data leaves the phone. To view the track on a " +
            "street map, the GPX file can be opened in a viewer such as gpx.studio, Google Earth, QGIS " +
            "or GPXSee. Intervals without a position are drawn as a dashed line. Speed is not sent by " +
            "the device but computed from consecutive points; because a single bad fix inflates the " +
            "point-to-point speed, the value computed over a five-second window is shown. The largest " +
            "single step and the point-to-point top speed indicate GNSS jumps. The path length includes " +
            "GNSS wander; the net displacement shows the actual change of position. Altitude is the " +
            "device's barometric altitude and drifts with pressure. The track and the GPX file are left " +
            "untouched and no point is removed; GPX time stamps are in UTC.",
    KONUM_VERISI_YOK = "No position data",
    BASLANGIC = "start",
    BITIS = "end",
    NEREDEYSE_SABIT = { "device nearly stationary (displacement $it m)" },

    REHBER_BASLIK = "Phone settings for uninterrupted recording",
    REHBER_GIRIS =
        "Some phone manufacturers close background applications with their own power manager, " +
            "independently of Android's battery setting, so Android's battery setting alone may not be " +
            "enough. These settings cannot be changed by the application and are made once by hand. " +
            "Their names and locations differ between brands and system versions; the steps below " +
            "describe the settings on Honor/MagicOS as an example. On other brands, similar settings " +
            "are usually found under Apps or Battery in Settings.",
    ADIM1_BASLIK = "1. App launch: manual management",
    ADIM1 =
        "On Honor/MagicOS, in Settings → Apps → App launch (Battery → App launch on some versions), " +
            "\"Manage automatically\" is turned off for HWS1000 Control Panel; in the window that opens, " +
            "\"Auto-launch\", \"Secondary launch\" and \"Run in background\" are left on. Other brands " +
            "may offer a similar setting under another name; if this screen is not found, the button " +
            "opens the app info.",
    UYGULAMA_BASLATMA_AC = "Open app launch settings",
    ADIM2_BASLIK = "2. Battery usage: unrestricted",
    ADIM2 = { muaf ->
        "The application is exempted from battery optimisation; if the Battery section of the app info " +
            "offers \"Unrestricted\", that option is chosen. Current state: " +
            if (muaf) "exempt." else "NOT EXEMPT."
    },
    UYGULAMA_BILGISI = "App info",
    ADIM3_BASLIK = "3. Lock in recent apps",
    ADIM3 =
        "On Honor/MagicOS, pulling the HWS1000 Control Panel card down on the recent apps (task list) " +
            "screen shows a lock icon. A locked application is not closed by \"clear all\" or by the " +
            "clean-up made when the screen locks.",
    ADIM4_BASLIK = "4. Persistent notification",
    ADIM4 =
        "While the link or a recording is active, an \"HWS1000\" notification stays in the notification " +
            "bar; it indicates the background service. With notification permission off, the " +
            "notification is not shown but the service still runs.",
    REHBER_DENEME =
        "To verify, a recording can be started and the screen turned off; after 30 minutes the row " +
            "count on the Log tab is compared with the elapsed time (the GNSS log writes one row per " +
            "second). Should the application still be closed, recording resumes in the same file when " +
            "it is reopened.",

    HAZIRLANAMADI = "The file could not be prepared",
    KAYDEDILDI = { "Saved: $it" },
    KAYDEDILEMEDI = { "Could not save: $it" },
    KAYDETME_EKRANI_ACILAMADI = "The save dialog could not be opened.",
    PAYLAS_BASLIK = { "Share: $it" },

    BILDIRIM_KANALI = "Live connection and recording",
    BILDIRIM_KANALI_ACIKLAMA =
        "Keeps the connection and recording running while the app is in the background and the screen is off.",
    BILDIRIM_BLE_BAGLI = "BLE connected",
    BILDIRIM_BAGLANIYOR = "connecting",
    BILDIRIM_KOPTU = "link lost, retrying",
    BILDIRIM_BAGLANTI_YOK = "not connected",
    BILDIRIM_KAYIT = { "log: $it rows" },
    BILDIRIM_GNSS = { n, fix -> "GNSS: $n rows, " + if (fix) "fix" else "no fix" },
)

/** Dil koduna gore metinler; bilinmeyen kod varsayilan dile (Ingilizce) duser. */
fun metinler(dilKodu: String): Metinler = if (dilKodu == "tr") MetinlerTr else MetinlerEn

/** Dil menusundeki secenekler: her dil kendi adiyla yazilir. */
val DIL_SECENEKLERI: List<Pair<String, String>> = listOf("tr" to "Türkçe", "en" to "English")

// Hakkinda penceresinin dile bagli olmayan alanlari.
const val GELISTIRICI_ADI = "S.OCAL"
const val TELIF_YILI = "2026"

/** PROTOKOL.md: HW 2.11, FW 1.40_Mar 3 2022 — akis ve GATT davranisi bu surume gore yazildi. */
const val CIHAZ_YAZILIMI_SURUMU = "HWS1000 FW 1.40"

/**
 * Aktif dil metinleri; AnaEkran'da CompositionLocalProvider ile saglanir.
 * Buradaki varsayilan yalnizca saglayici yokken (on izleme) gecerlidir ve
 * uygulamanin varsayilan diliyle aynidir: Ingilizce.
 */
val LocalMetinler = staticCompositionLocalOf { MetinlerEn }

/**
 * Aktif dilin yerel ayari. Buyuk harfe cevirme dile baglidir (Turkce'de
 * i -> İ, Ingilizce'de i -> I); [LocalMetinler] ile birlikte saglanir.
 */
val LocalDilYereli = staticCompositionLocalOf { Locale.forLanguageTag("en") }
