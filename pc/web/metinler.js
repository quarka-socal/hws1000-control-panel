// Iki dilli arayuz metinleri (Android: ui/Metinler.kt).
//
// Android surumuyle AYNI anahtarlari ve ayni metinleri tasir; iki arayuz ayni
// seyi ayni sozcuklerle soyler. PC'ye ozgu olanlar (bilgisayar saati, kayit
// klasoru, pencere, programi kapat) ayni bolumlerin icindedir. Metin
// degisiklikleri iki tarafta birlikte yapilir.
//
// Yazim ilkeleri: olcu adlari ve dugme metinleri kisadir; aciklamalar tam
// cumlelerle, resmi ve nesnel bir dille yazilir, ne yapildigini ve NEDEN
// yapildigini soyler, kullaniciya emir vermez. Cihazdan gelen konsol
// satirlari ve programin konsol notlari CEVRILMEZ.
//
// Arayuzde bu dosya disinda gomulu metin yoktur; araclar/arayuz_denetimi.py
// kullanilmayan alanlari ve eksik anahtarlari raporlar.

export const METINLER = {
  tr: {
    // ---------------------------------------------------------- genel ve menuler
    MENU: "Bağlantı menüsü",
    SECENEKLER: "Seçenekler",
    ACIKLAMA: "Açıklama",
    TEMA: "Tema",
    TEMA_ACIK: "Açık",
    TEMA_KOYU: "Koyu",
    DIL: "Dil",
    HAKKINDA: "Hakkında",
    TAMAM: "Tamam",
    KAPAT: "Kapat",
    VAZGEC: "Vazgeç",
    PANEL: "Panel",
    GRAFIK: "Grafik",
    KAYIT: "Kayıt",
    TERMINAL: "Terminal",
    KAYIT_ROZETI: "KAYIT",
    BAGLANTI_YOK: "Bağlantı yok",
    SUNUCU_YOK: "Program yanıt vermiyor; bağlantı bekleniyor…",
    // ---------------------------------------------------------- hakkinda
    GELISTIRICI: "Geliştirici",
    SURUM: "Sürüm",
    CIHAZ_YAZILIMI: "Uyumlu cihaz yazılımı",
    LISANS: "Lisans",
    LISANS_OZETI:
      "Bu uygulama MIT Lisansı ile açık kaynak olarak sunulur. Yazılımı kullanma, kopyalama, " +
      "değiştirme, birleştirme, yayımlama, dağıtma, alt lisanslama ve satma hakkı; telif hakkı " +
      "bildiriminin ve lisans metninin korunması koşuluyla serbesttir. Yazılım, açık veya zımni " +
      "hiçbir garanti verilmeksizin \"olduğu gibi\" sunulur.",
    TELIF: "Telif hakkı",
    // ---------------------------------------------------------- baglanti
    BAGLANTI: "Bağlantı",
    BAGLANTI_ACIKLAMA:
      "Ölçüm akışı bilgisayara yalnızca Bluetooth (BLE) üzerinden ulaşır. Cihaz aynı anda tek " +
      "bağlantı kabul eder; telefon bağlıyken bilgisayarın bağlantısı kurulamaz. Cihaz reklam " +
      "yayınında servis bildirmediği için adından tanınır ve adı HWS ile başlayan cihazlar " +
      "listenin başında yer alır; \"Tüm cihazları göster\" seçeneği adı farklı yazılmış bir " +
      "cihazın da görünmesini sağlar. Listede her cihazın yanındaki çubuklar taramada alınan " +
      "sinyalin gücünü gösterir; cihaz bağlıyken reklam yayını yapmadığı için bağlı cihazın " +
      "sinyali bağlantının kendisinden ayrıca ölçülür. Son bağlanılan cihaz hatırlanır ve " +
      "program yeniden açıldığında bağlantı kendiliğinden kurulur.",
    BLE_BOLUM: "Bluetooth (BLE)",
    CIHAZ_ARA: "Cihaz Ara",
    TARAMAYI_DURDUR: "Taramayı Durdur",
    BAGLAN: "Bağlan",
    BAGLANTIYI_KES: "Bağlantıyı Kes",
    BAGLI: "Bağlı",
    BAGLANIYOR: "Bağlanıyor…",
    KESILIYOR: "Kesiliyor…",
    TARANIYOR: "Taranıyor…",
    TUM_CIHAZLAR: "Tüm cihazları göster",
    SON_CIHAZ: "Son cihaz",
    SON_BAGLANILAN: "son bağlanılan cihaz",
    CIHAZ_LISTESI_BOS: "Cihaz listesi boş; tarama yapıldığında yakındaki cihazlar burada listelenir.",
    CERCEVE_SAYISI: (n) => n + " çerçeve",
    SON_CERCEVE_YASI: (n) => "son çerçeve " + n + " sn önce",
    ALINDI: (b) => b + " alındı",
    VERI_BEKLENIYOR: "veri bekleniyor",
    SON_HATA: "Son hata",
    BT_YOK: "Bu bilgisayarda Bluetooth kullanılamıyor.",
    BT_KAPALI: "Bluetooth kapalı. Tarama ve bağlantı için açılması gereklidir.",
    OTOMATIK_YENIDEN_BAGLAN: "Otomatik yeniden bağlan",
    OTOMATIK_YENIDEN_BAGLAN_ACIKLAMA:
      "Bağlantı kendiliğinden koptuğunda program, beş saniyeden başlayıp otuz saniyeye kadar " +
      "uzayan aralıklarla yeniden bağlanmayı dener. Bağlantı elle kesildiğinde yeniden deneme " +
      "yapılmaz.",
    AKIS_BASLAT: "Bağlanınca ölçüm akışını başlat",
    AKIS_BASLAT_ACIKLAMA:
      "Cihazın bu yazılım sürümü (FW 1.40), yeni bir bağlantıda ölçüm göndermeyi kendiliğinden " +
      "sürdürmez. Bu nedenle bağlantı kurulunca cihaza AT+AutoSend komutu yazılır; ölçüm " +
      "gelmezse komut en çok üç kez yinelenir. Gönderme aralığı Terminal ekranından değiştirilir.",
    PROGRAMI_KAPAT: "Programı Kapat",
    PENCERE_BILGI:
      "Bu pencere yalnızca arayüzdür: sekme kapatıldığında program arka planda çalışmayı ve " +
      "kaydetmeyi sürdürür. Programı Kapat düğmesi ise açık kayıtları kapatır, Bluetooth " +
      "bağlantısını keser ve programı durdurur. Kayıt dosyaları silinmez.",
    KAPATILSIN_MI: "Program kapatılsın mı?",
    KAPATMA_ONAY:
      "Açık kayıtlar kapatılır, Bluetooth bağlantısı kesilir ve program durur. Kayıt dosyaları silinmez.",
    KAPANDI: "Program kapatıldı. Bu sekme kapatılabilir.",
    // ---------------------------------------------------------- sinyal
    SINYAL: "Sinyal",
    SINYAL_COK_GUCLU: "Çok güçlü",
    SINYAL_GUCLU: "Güçlü",
    SINYAL_ORTA: "Orta",
    SINYAL_ZAYIF: "Zayıf",
    SINYAL_COK_ZAYIF: "Çok zayıf",
    SINYAL_OLCULUYOR: "ölçülüyor…",
    SINYAL_OKUNAMIYOR: "Bu sistem bağlı cihazın sinyal gücünü bildirmiyor.",
    UZAKLIK_COK_YAKIN: "Cihaz çok yakın.",
    UZAKLIK_YAKIN: "Cihaz yakın.",
    UZAKLIK_ORTA: "Cihaz orta uzaklıkta.",
    UZAKLIK_UZAK: "Cihaz uzak; bağlantı kopabilir.",
    UZAKLIK_SINIR: "Cihaz menzil sınırında; bağlantı kopmak üzere.",
    SINYAL_ACIKLAMA:
      "Sinyal gücü (RSSI), bilgisayarın cihazdan aldığı radyo sinyalinin düzeyidir ve dBm ile " +
      "ölçülür; sıfıra yakın değer daha güçlü sinyal demektir. Bağlantı sürerken iki saniyede bir " +
      "Bluetooth denetleyicisinden okunur; tek okuma birkaç dB oynadığı için son okumaların " +
      "ortalaması gösterilir. Uzaklık bu değerden yalnızca kabaca çıkarılabilir: açık alanda " +
      "−60 dBm ve üstü genellikle bir iki metreyi, −70 dBm birkaç metreyi, −80 dBm on metre " +
      "kadarını gösterir; −90 dBm'nin altında bağlantı kopabilir. Duvar, araç gövdesi ya da insan " +
      "vücudu sinyali 10–20 dB zayıflatabildiği için aynı uzaklıkta farklı değerler okunabilir. " +
      "Cihaz taşınırken değerin artması bilgisayara yaklaşıldığını, azalması uzaklaşıldığını " +
      "gösterir. Windows bağlı cihazın sinyal gücünü bildirmediği için bu ölçüm yalnızca " +
      "Linux'ta yapılır.",
    // ---------------------------------------------------------- BLE hata nedenleri
    HATA_SERVIS_YOK: "Cihazın servis listesi okunamadı",
    HATA_KANAL_YOK: "Veri kanalı bulunamadı",
    HATA_YAZILAMADI: "Cihaza yazılamadı",
    HATA_YANITSIZ: "Bağlantı yanıt vermiyor",
    // ---------------------------------------------------------- panel
    OLCUM_BOLUM: "Ölçüm",
    PANEL_ACIKLAMA:
      "Değerler cihazdan geldiği gibi gösterilir: birim çevrilmez, yuvarlama yapılmaz; 51.70 " +
      "değeri 51.7'ye kısaltılmaz. Birim etiketleri, cihazın her çerçevede bildirdiği birim " +
      "kodlarına (U_T, U_RH, U_P, U_S, U_I) göre yazılır. Cihazın göndermediği ölçüler \"---\" " +
      "ile gösterilir; donanım ve yazılım sürümüne göre bazı alanlar hiç gelmeyebilir.",
    ILK_OLCUM_BEKLENIYOR: "Cihaz bağlı; ilk ölçüm bekleniyor.",
    OLCUM_YOK: "Henüz ölçüm yok. Bağlantı, sol üstteki menüden kurulur.",
    BAGLANTI_MENUSUNU_AC: "Bağlantı menüsünü aç",
    KAYIT_HATASI: "Kayıt hatası",
    SESSIZ_HIC: "BLE bağlı ancak henüz ölçüm gelmedi.",
    SESSIZ: (n) => "BLE bağlı ancak " + n + " saniyedir ölçüm gelmiyor.",
    AKISI_BASLAT: (n) => "Akışı başlat (AT+AutoSend=" + n + ")",
    WIFI_IPUCU:
      "Cihazın bu yazılım sürümü (FW 1.40) WiFi kapalıyken ölçüm göndermez; bu nedenle cihazda " +
      "Setting → Communication → WiFi açık olmalıdır.",
    WIFI_KAPALI_UYARISI:
      "Cihazın WiFi'si kapatıldı. Cihazın bu yazılım sürümü (FW 1.40) WiFi kapalıyken ölçüm " +
      "göndermez; Bluetooth bağlantısı ve komutlar çalışmaya devam eder. Ölçüm, cihazda " +
      "Setting → Communication → WiFi açıldığında kendiliğinden yeniden gelir.",
    KOMUT_GONDERILDI: "Komut gönderildi.",
    KOMUT_GONDERILEMEDI: "Komut gönderilemedi.",
    CIHAZ_BOLUM: "Cihaz",
    CIHAZ_ACIKLAMA:
      "Panelde kutusu bulunmayan alanlar (konum, referans yükseklikleri, pil gerilimi gibi) bu " +
      "listede yer alır. Kılavuzda tanımlı olmayan alanların adı bilinmediği için anahtarlarıyla " +
      "ve değiştirilmeden gösterilir; bu alanlar kayıt dosyasında diger_alanlar kolonuna yazılır.",
    CIHAZ_KIMLIGI: "Cihaz kimliği",
    CIHAZ_SAATI: "Cihaz saati",
    BILGISAYAR_SAATI: "Bilgisayar saati",
    KAYNAK: "Kaynak",
    EK_ALAN_NOTU: "cihazın ek alanı",
    SON_CERCEVE: "Son çerçeve",
    ALAN_ADLARI: {
      T: "Sıcaklık", RH: "Bağıl nem", CDP: "Çiy noktası", HUMI: "Mutlak nem",
      AP: "Hava basıncı", WS: "Rüzgâr hızı", WD: "Rüzgâr yönü", LIGHT: "Işık şiddeti",
      UV: "Morötesi", IRT: "Kızılötesi sıcaklık", MAG: "Pusula", ALT: "Yükseklik",
      RAIN: "Yağış", BAT: "Pil", BATV: "Pil gerilimi", HQNH: "QNH referans yüksekliği",
      HQFE: "QFE referans yüksekliği", LATI: "Enlem", LONGI: "Boylam", RTC: "Cihaz saati"
    },
    ALAN_KISALARI: {
      T: "Sıcaklık", RH: "Bağıl nem", CDP: "Çiy nok.", HUMI: "Mutlak nem",
      AP: "Basınç", WS: "Rüzgâr hızı", WD: "Rüzgâr yönü", LIGHT: "Işık",
      UV: "Morötesi", IRT: "Kızılötesi", MAG: "Pusula", ALT: "Yükseklik",
      RAIN: "Yağış", BAT: "Pil", BATV: "Pil gerilimi", HQNH: "hQNH",
      HQFE: "hQFE", LATI: "Enlem", LONGI: "Boylam", RTC: "Cihaz saati"
    },
    // ---------------------------------------------------------- grafik
    OLCU: "Ölçü",
    ARALIK_15: "15 dk",
    ARALIK_60: "60 dk",
    ARALIK_TUMU: "Tümü",
    SON_15_DAKIKA: "Son 15 dakika",
    SON_60_DAKIKA: "Son 60 dakika",
    OLCU_GELMIYOR: "gelmiyor",
    EN_DUSUK: "En düşük",
    EN_YUKSEK: "En yüksek",
    ORTALAMA: "Ortalama",
    OLCUM_SAYISI: "Ölçüm",
    OLCU_VERISI_YOK: "Bu ölçü için henüz veri yok.",
    ARALIKTA_OLCUM_YOK: "Bu aralıkta ölçüm yok",
    SON_OLCUM: (s) => "son ölçüm " + s,
    VERI_YOK: "veri yok",
    GRAFIK_ACIKLAMA:
      "Grafikte yalnızca kesintisiz ölçüm dizileri birleştirilir. Bağlantı koptuğunda, iki ölçüm " +
      "arasındaki süre beklenen gönderme aralığının üç katını (en az 20 saniye) aştığında veya " +
      "değer sayı olarak okunamadığında çizgi bölünür; boşluktan düz çizgi geçirilmez. Ölçüm " +
      "gelmeyen süreler taralı alan olarak gösterilir ve çizgi parçalarının uçları noktayla " +
      "işaretlenir. Zaman ekseni şimdiki âna kadar uzar; bu nedenle akış durduğunda son ölçümden " +
      "sonraki boş süre de görünür. Fare grafiğin üzerinde gezdirildiğinde, o noktadaki değer " +
      "cihazın yazdığı biçimde saati ve tarihiyle bir balonda gösterilir. Çizgi ve istatistikler " +
      "sayısal kopyayı kullanır; grafik son 20.000 ölçümü tutar, kayıt dosyası bu sınırdan " +
      "etkilenmez. Listede \"gelmiyor\" ile işaretlenen ölçü, cihazın son çerçevesinde bulunmayan " +
      "ölçüdür.",
    // ---------------------------------------------------------- kayit
    OLCUM_KAYDI: "Ölçüm kaydı (tüm alanlar)",
    OLCUM_KAYDI_ACIKLAMA:
      "Kayıt açıkken her çerçeve tüm alanlarıyla hws1000_….csv dosyasına, cihazdan gelen bütün " +
      "satırlar …_ham.txt dosyasına yazılır. Kayıt aralığı 0 olduğunda her çerçeve yazılır; " +
      "örneğin 60 olduğunda dakikada bir satır yazılır, panel ve grafik ise her çerçeveyle " +
      "tazelenmeye devam eder. Ölçüm kaydı ile GNSS kaydı birbirinden bağımsızdır ve aynı anda " +
      "açık olabilir.",
    KAYIT_SURUYOR: (ad) => "Kayıt sürüyor: " + ad + ".csv",
    KAYIT_KAPALI: "Kayıt kapalı",
    BASLAT: "Başlat",
    DURDUR: "Durdur",
    YAZILAN_OLCUM_SATIRI: "Yazılan ölçüm satırı",
    HAM_KAYIT_SATIRI: "Ham kayıt satırı",
    HATA: "Hata",
    KAYIT_ARALIGI: "Kayıt aralığı (sn, 0 = her çerçeve)",
    KAYIT_ARALIGI_GUNCELLENDI: "Kayıt aralığı güncellendi.",
    GNSS_KAYDI: "GNSS kaydı (saniyede bir, yalnızca konum)",
    GNSS_ACIKLAMA: (n) =>
      "GNSS kaydı saniyede bir yalnızca konum satırı yazar (gnss_….csv) ve dosyada yalnızca " +
      "gerçek fix satırları bulunur. Konum gelmediği sürece satır yazılmaz ve izde boşluk kalır; " +
      "konum geri geldiğinde ilk satırın bosluk_sn kolonu boşluğun süresini bildirir. Konum için " +
      "cihazda Setting → Communication → GPS ON ayarının açık olması ve gökyüzünün görünmesi " +
      "gerekir. Kayıt açıkken cihaz saniyede bir gönderir; kullanıcının gönderme aralığı (" + n +
      " sn) kayıt durunca yeniden uygulanır. cerceve_yasi_sn değerinin 1,0'dan küçük olması, " +
      "satırın o saniyeye ait taze veriden yazıldığını gösterir.",
    GNSS_SURUYOR: (ad) => "GNSS kaydı sürüyor: " + ad + ".csv",
    GNSS_KAPALI: "GNSS kaydı kapalı",
    YAZILAN_FIX_SATIRI: "Yazılan satır (gerçek fix)",
    KONUM_BOSLUGU: "Konum boşluğu",
    BOSLUK_OZETI: (n, sn) => n + " adet, en uzun " + sn + " sn",
    YOK: "yok",
    CIHAZIN_KONUMU: "Cihazın konumu",
    KONUM_GELMIYOR: "gelmiyor",
    KONUM_GELMIYOR_SURE: (n) => "gelmiyor (" + n + " saniyedir)",
    CIHAZIN_EK_ALANLARI: "Cihazın ek alanları",
    KAYDEDILIYOR: "kaydediliyor",
    CIHAZ_GONDERMIYOR: "cihaz göndermiyor",
    KONUM_YOK_UYARISI: "Cihaz konum göndermiyor (GPS kapalı ya da uydu görünmüyor).",
    KLASORU_AC: "Kayıt klasörünü aç",
    LISTEYI_TAZELE: "Listeyi tazele",
    OTURUM_DOSYALARI: "Oturum dosyaları",
    DOSYALAR_ACIKLAMA:
      "Kayıtlar programın yanındaki kayitlar klasöründedir. Dosya adları ve kolonlar Android " +
      "sürümüyle aynıdır; telefonda yazılan dosyalar bu klasöre kopyalandığında burada da açılır. " +
      "Her satır geldiği anda diske yazıldığı için program ya da bilgisayar beklenmedik biçimde " +
      "kapanırsa o ana kadarki veri dosyada kalır ve program yeniden açıldığında kayıt aynı " +
      "dosyadan sürer. CSV, Ham, GPX ve GeoJSON bağlantıları dosyayı indirir; İz düğmesi konum " +
      "izini açar.",
    KAYIT_DOSYASI_YOK: "Henüz kayıt dosyası yok.",
    HAM: "Ham",
    IZ: "İz",
    IZ_OKUNUYOR: "İz okunuyor…",
    IZ_OKUNAMADI: "İz okunamadı",
    IZ_KONUM_KOLONU_YOK: "Bu dosyada konum kolonu yok.",
    IZ_KONUM_SATIRI_YOK: "Dosyada geçerli konum satırı yok; cihazın GPS'i kapalı olabilir.",
    IZ_BASLIK_OKUNAMADI: "Dosya başlığı okunamadı.",
    DOSYA_BULUNAMADI: "Dosya bulunamadı.",
    // ---------------------------------------------------------- terminal
    CIHAZ_KOMUTLARI: "Cihaz komutları",
    TERMINAL_ACIKLAMA:
      "Cihazın tanıdığı komutlar yalnızca üç tanedir ve büyük/küçük harfe duyarlıdır: AT##Info " +
      "(cihaz bilgisi), AT+RTC=yyyy-AA-GG SS:DD:ss (cihaz saati; düğme bilgisayarın saatini " +
      "yazar) ve AT+AutoSend=N (N saniyede bir gönderme; 0 kapatır). Komutlar CR LF ile biter; " +
      "cihaz komutu aynen geri gönderir ve sonuna \"OK!\" ya da \"ERROR!\" ekler. 1–3600 saniye " +
      "arasındaki gönderme aralığı saklanır ve her yeni bağlantıda cihaza yeniden yazılır. " +
      "Konsolda gönderilen satırlar vurgu renginde, programın notları \"*\" işaretiyle soluk " +
      "görünür; konsol satırları çevrilmez.",
    CIHAZ_BILGISI: "Cihaz bilgisi (AT##Info)",
    SAATI_AYARLA: "Cihaz saatini ayarla",
    GONDERME_ARALIGI: "Gönderme aralığı (sn, 0 = kapalı)",
    UYGULA: "Uygula",
    KONSOL: "Konsol",
    KOMUT_IPUCU: "AT komutu (örn. AT##Info)",
    GONDER: "Gönder",
    KOMUT_CIHAZ_YOK: "Komut gönderilemedi: bağlı cihaz yok.",
    SAAT_KOMUTU_GONDERILDI: "Saat komutu gönderildi (bilgisayar saati).",
    GECERLI_SANIYE: "Geçerli bir saniye değeri gereklidir.",
    ARALIK_UYGULANDI: (n) => "AT+AutoSend=" + n + " uygulandı.",
    // ---------------------------------------------------------- GNSS izi
    GNSS_IZI: "GNSS izi",
    NOKTA: "Nokta",
    BASLANGIC_BITIS: "Başlangıç → bitiş",
    SURE: "Süre",
    SN: "sn",
    YOL_UZUNLUGU: "Yol uzunluğu",
    NET_YER_DEGISIMI: "Net yer değişimi",
    ORTALAMA_HIZ: "Ortalama hız",
    EN_YUKSEK_HIZ: "En yüksek hız (5 sn pencere)",
    EN_BUYUK_ADIM: "En büyük tek adım",
    NOKTA_NOKTA_HIZ: (v) => "nokta nokta en yüksek hız " + v + " km/h",
    IZ_BOSLUK: (n, a, b) => n + " adet · en uzun " + a + " sn · toplam " + b + " sn",
    KESINTISIZ_FIX: "yok (kesintisiz fix)",
    YUKSEKLIK_BARO: "Yükseklik (barometrik)",
    IZ_ACIKLAMA:
      "Çizim harita döşemesi kullanmaz; bu nedenle hiçbir konum verisi bilgisayardan dışarı " +
      "gönderilmez. Sokak zemini üzerinde görüntüleme için GPX dosyası gpx.studio, Google Earth, " +
      "QGIS veya GPXSee gibi bir görüntüleyicide açılabilir. Konum gelmeyen aralıklar izde kesik " +
      "çizgiyle gösterilir. Hız cihazdan gelmez, ardışık noktalardan hesaplanır; tek bir hatalı " +
      "fix nokta nokta hızı şişirdiği için beş saniyelik pencere üzerinden hesaplanan değer " +
      "gösterilir. En büyük tek adım ve nokta nokta en yüksek hız GNSS sıçramalarının " +
      "göstergesidir. Yol uzunluğu GNSS gezinmesini de içerir; gerçek yer değişimini net yer " +
      "değişimi gösterir. Yükseklik cihazın barometrik yüksekliğidir ve basınçla birlikte " +
      "gezinir. İze ve GPX dosyasına dokunulmaz, hiçbir nokta silinmez; GPX'teki zaman " +
      "damgaları UTC'dir.",
    KONUM_VERISI_YOK: "Konum verisi yok",
    BASLANGIC: "başlangıç",
    BITIS: "bitiş",
    NEREDEYSE_SABIT: (m) => "cihaz neredeyse sabit (yer değişimi " + m + " m)"
  },

  en: {
    // ---------------------------------------------------------- genel ve menuler
    MENU: "Connection menu",
    SECENEKLER: "Options",
    ACIKLAMA: "Details",
    TEMA: "Theme",
    TEMA_ACIK: "Light",
    TEMA_KOYU: "Dark",
    DIL: "Language",
    HAKKINDA: "About",
    TAMAM: "OK",
    KAPAT: "Close",
    VAZGEC: "Cancel",
    PANEL: "Panel",
    GRAFIK: "Chart",
    KAYIT: "Log",
    TERMINAL: "Terminal",
    KAYIT_ROZETI: "REC",
    BAGLANTI_YOK: "Not connected",
    SUNUCU_YOK: "Program not responding; waiting for connection…",
    // ---------------------------------------------------------- hakkinda
    GELISTIRICI: "Developer",
    SURUM: "Version",
    CIHAZ_YAZILIMI: "Compatible device firmware",
    LISANS: "Licence",
    LISANS_OZETI:
      "This application is released as open source under the MIT Licence. Permission to use, copy, " +
      "modify, merge, publish, distribute, sublicense and sell the software is granted free of " +
      "charge, provided the copyright notice and the licence text are retained. The software is " +
      "provided \"as is\", without warranty of any kind, express or implied.",
    TELIF: "Copyright",
    // ---------------------------------------------------------- baglanti
    BAGLANTI: "Connection",
    BAGLANTI_ACIKLAMA:
      "The measurement stream reaches the computer only over Bluetooth (BLE). The device accepts a " +
      "single connection at a time; while the phone is connected, the computer cannot connect. " +
      "Because the device advertises no service, it is recognised by its name, and devices whose " +
      "names begin with HWS are listed first; the \"Show all devices\" option also lists a device " +
      "whose name is written differently. The bars next to each device show the strength of the " +
      "signal received during the scan; because the device does not advertise while connected, the " +
      "connected device's signal is measured separately from the link itself. The last connected " +
      "device is remembered, and the link is restored on its own when the program is reopened.",
    BLE_BOLUM: "Bluetooth (BLE)",
    CIHAZ_ARA: "Scan",
    TARAMAYI_DURDUR: "Stop scan",
    BAGLAN: "Connect",
    BAGLANTIYI_KES: "Disconnect",
    BAGLI: "Connected",
    BAGLANIYOR: "Connecting…",
    KESILIYOR: "Disconnecting…",
    TARANIYOR: "Scanning…",
    TUM_CIHAZLAR: "Show all devices",
    SON_CIHAZ: "Last device",
    SON_BAGLANILAN: "last connected device",
    CIHAZ_LISTESI_BOS: "The device list is empty; nearby devices are listed here after a scan.",
    CERCEVE_SAYISI: (n) => n + " frames",
    SON_CERCEVE_YASI: (n) => "last frame " + n + " s ago",
    ALINDI: (b) => b + " received",
    VERI_BEKLENIYOR: "waiting for data",
    SON_HATA: "Last error",
    BT_YOK: "Bluetooth is not available on this computer.",
    BT_KAPALI: "Bluetooth is off. It must be on to scan and connect.",
    OTOMATIK_YENIDEN_BAGLAN: "Auto-reconnect",
    OTOMATIK_YENIDEN_BAGLAN_ACIKLAMA:
      "When the link drops on its own, the program tries to reconnect at intervals that start at " +
      "five seconds and grow to thirty seconds. No attempt is made after a manual disconnect.",
    AKIS_BASLAT: "Start the stream on connect",
    AKIS_BASLAT_ACIKLAMA:
      "This firmware (FW 1.40) does not resume sending measurements on a new connection by itself. " +
      "The AT+AutoSend command is therefore written to the device once the link is up; if no " +
      "measurement arrives, the command is repeated up to three times. The send interval is " +
      "changed on the Terminal screen.",
    PROGRAMI_KAPAT: "Quit program",
    PENCERE_BILGI:
      "This window is only the interface: when the tab is closed, the program keeps running and " +
      "recording in the background. The Quit program button, by contrast, closes open recordings, " +
      "ends the Bluetooth link and stops the program. Recording files are kept.",
    KAPATILSIN_MI: "Quit the program?",
    KAPATMA_ONAY:
      "Open recordings are closed, the Bluetooth link is ended and the program stops. Recording files " +
      "are kept.",
    KAPANDI: "The program has stopped. This tab can be closed.",
    // ---------------------------------------------------------- sinyal
    SINYAL: "Signal",
    SINYAL_COK_GUCLU: "Very strong",
    SINYAL_GUCLU: "Strong",
    SINYAL_ORTA: "Moderate",
    SINYAL_ZAYIF: "Weak",
    SINYAL_COK_ZAYIF: "Very weak",
    SINYAL_OLCULUYOR: "measuring…",
    SINYAL_OKUNAMIYOR: "This system does not report the signal strength of the connected device.",
    UZAKLIK_COK_YAKIN: "The device is very close.",
    UZAKLIK_YAKIN: "The device is close.",
    UZAKLIK_ORTA: "The device is at a medium distance.",
    UZAKLIK_UZAK: "The device is far; the link may drop.",
    UZAKLIK_SINIR: "The device is at the edge of range; the link is about to drop.",
    SINYAL_ACIKLAMA:
      "Signal strength (RSSI) is the level of the radio signal the computer receives from the " +
      "device, measured in dBm; values closer to zero mean a stronger signal. While connected, it is " +
      "read from the Bluetooth controller every two seconds; because a single reading varies by a " +
      "few dB, the average of the latest readings is shown. Distance can be inferred from it only " +
      "roughly: in the open, −60 dBm and above usually means a metre or two, −70 dBm a few metres " +
      "and −80 dBm about ten metres; below −90 dBm the link may drop. Walls, vehicle bodies and the " +
      "human body can weaken the signal by 10–20 dB, so different values may be read at the same " +
      "distance. While the device is carried, a rising value means it is approaching the computer " +
      "and a falling one means it is moving away. Because Windows does not report the signal " +
      "strength of a connected device, this measurement is made only on Linux.",
    // ---------------------------------------------------------- BLE hata nedenleri
    HATA_SERVIS_YOK: "The device's service list could not be read",
    HATA_KANAL_YOK: "No data channel was found",
    HATA_YAZILAMADI: "Writing to the device failed",
    HATA_YANITSIZ: "The link is not responding",
    // ---------------------------------------------------------- panel
    OLCUM_BOLUM: "Measurements",
    PANEL_ACIKLAMA:
      "Values are shown exactly as the device sends them: there is no unit conversion and no " +
      "rounding; 51.70 is not shortened to 51.7. Unit labels follow the unit codes (U_T, U_RH, " +
      "U_P, U_S, U_I) that the device reports in every frame. Measurements the device does not " +
      "send are shown as \"---\"; depending on the hardware and firmware, some fields never arrive.",
    ILK_OLCUM_BEKLENIYOR: "Device connected; waiting for the first measurement.",
    OLCUM_YOK: "No measurements yet. The connection is set up from the menu at the top left.",
    BAGLANTI_MENUSUNU_AC: "Open connection menu",
    KAYIT_HATASI: "Recording error",
    SESSIZ_HIC: "BLE is connected but no measurement has arrived yet.",
    SESSIZ: (n) => "BLE is connected but no measurement has arrived for " + n + " s.",
    AKISI_BASLAT: (n) => "Start stream (AT+AutoSend=" + n + ")",
    WIFI_IPUCU:
      "This device firmware (FW 1.40) sends no measurements while WiFi is off; WiFi must therefore " +
      "be on in Setting → Communication on the device.",
    WIFI_KAPALI_UYARISI:
      "The device's WiFi was switched off. This device firmware (FW 1.40) sends no measurements while " +
      "WiFi is off; the Bluetooth link and commands keep working. Measurements resume on their own " +
      "once WiFi is switched on in Setting → Communication on the device.",
    KOMUT_GONDERILDI: "Command sent.",
    KOMUT_GONDERILEMEDI: "The command could not be sent.",
    CIHAZ_BOLUM: "Device",
    CIHAZ_ACIKLAMA:
      "Fields without a box on the panel (such as position, reference heights and battery voltage) " +
      "appear in this list. Fields not defined in the manual are shown with their keys and " +
      "unchanged, because their names are unknown; they are written to the diger_alanlar column " +
      "of the recording file.",
    CIHAZ_KIMLIGI: "Device ID",
    CIHAZ_SAATI: "Device clock",
    BILGISAYAR_SAATI: "Computer clock",
    KAYNAK: "Source",
    EK_ALAN_NOTU: "extra device field",
    SON_CERCEVE: "Last frame",
    ALAN_ADLARI: {
      T: "Temperature", RH: "Relative humidity", CDP: "Dew point", HUMI: "Absolute humidity",
      AP: "Air pressure", WS: "Wind speed", WD: "Wind direction", LIGHT: "Illuminance",
      UV: "Ultraviolet", IRT: "Infrared temperature", MAG: "Compass", ALT: "Altitude",
      RAIN: "Rainfall", BAT: "Battery", BATV: "Battery voltage", HQNH: "QNH reference height",
      HQFE: "QFE reference height", LATI: "Latitude", LONGI: "Longitude", RTC: "Device clock"
    },
    ALAN_KISALARI: {
      T: "Temperature", RH: "Humidity", CDP: "Dew point", HUMI: "Abs. humidity",
      AP: "Pressure", WS: "Wind speed", WD: "Wind dir.", LIGHT: "Light",
      UV: "UV", IRT: "Infrared", MAG: "Compass", ALT: "Altitude",
      RAIN: "Rain", BAT: "Battery", BATV: "Battery V", HQNH: "hQNH",
      HQFE: "hQFE", LATI: "Latitude", LONGI: "Longitude", RTC: "Device clock"
    },
    // ---------------------------------------------------------- grafik
    OLCU: "Measurement",
    ARALIK_15: "15 min",
    ARALIK_60: "60 min",
    ARALIK_TUMU: "All",
    SON_15_DAKIKA: "Last 15 minutes",
    SON_60_DAKIKA: "Last 60 minutes",
    OLCU_GELMIYOR: "not sent",
    EN_DUSUK: "Min",
    EN_YUKSEK: "Max",
    ORTALAMA: "Mean",
    OLCUM_SAYISI: "Samples",
    OLCU_VERISI_YOK: "No data for this measurement yet.",
    ARALIKTA_OLCUM_YOK: "No measurements in this range",
    SON_OLCUM: (s) => "last measurement " + s,
    VERI_YOK: "no data",
    GRAFIK_ACIKLAMA:
      "Only uninterrupted runs of measurements are joined on the chart. The line breaks where the " +
      "link dropped, where the time between two measurements exceeds three times the expected send " +
      "interval (at least 20 seconds), or where a value cannot be read as a number; no straight " +
      "line is drawn across a gap. Periods without measurements are shaded, and the ends of each " +
      "line segment are marked with a dot. The time axis extends to the present moment, so the " +
      "empty period after the last measurement is visible when the stream stops. Moving the mouse " +
      "over the chart shows the value at that point in a bubble, written as the device sent it, " +
      "with its time and date. The line and the statistics use a numeric copy; the chart keeps the " +
      "last 20,000 measurements, while the recording file is not limited. A measurement marked " +
      "\"not sent\" in the list was missing from the device's last frame.",
    // ---------------------------------------------------------- kayit
    OLCUM_KAYDI: "Measurement log (all fields)",
    OLCUM_KAYDI_ACIKLAMA:
      "While recording is on, every frame is written with all its fields to the hws1000_….csv " +
      "file, and every line received from the device to the …_ham.txt file. With a log interval of " +
      "0 every frame is written; with 60, for example, one row is written per minute while the " +
      "panel and the chart keep refreshing with every frame. The measurement log and the GNSS log " +
      "are independent and may run at the same time.",
    KAYIT_SURUYOR: (ad) => "Recording: " + ad + ".csv",
    KAYIT_KAPALI: "Not recording",
    BASLAT: "Start",
    DURDUR: "Stop",
    YAZILAN_OLCUM_SATIRI: "Measurement rows written",
    HAM_KAYIT_SATIRI: "Raw log lines",
    HATA: "Error",
    KAYIT_ARALIGI: "Log interval (s, 0 = every frame)",
    KAYIT_ARALIGI_GUNCELLENDI: "Log interval updated.",
    GNSS_KAYDI: "GNSS log (once per second, position only)",
    GNSS_ACIKLAMA: (n) =>
      "The GNSS log writes a position-only row once per second (gnss_….csv), and the file contains " +
      "only rows with a real fix. While no position arrives, no row is written and the track has a " +
      "gap; when the position returns, the bosluk_sn column of the first row reports the length of " +
      "the gap. A position requires Setting → Communication → GPS ON on the device and a view of " +
      "the sky. While this log is on, the device sends every second; the user's send interval (" +
      n + " s) is applied again when the log stops. A cerceve_yasi_sn value below 1.0 shows that " +
      "the row was written from fresh data of that second.",
    GNSS_SURUYOR: (ad) => "GNSS logging: " + ad + ".csv",
    GNSS_KAPALI: "GNSS log off",
    YAZILAN_FIX_SATIRI: "Rows written (real fix)",
    KONUM_BOSLUGU: "Position gaps",
    BOSLUK_OZETI: (n, sn) => n + ", longest " + sn + " s",
    YOK: "none",
    CIHAZIN_KONUMU: "Device position",
    KONUM_GELMIYOR: "not received",
    KONUM_GELMIYOR_SURE: (n) => "not received (for " + n + " s)",
    CIHAZIN_EK_ALANLARI: "Extra device fields",
    KAYDEDILIYOR: "recorded",
    CIHAZ_GONDERMIYOR: "none sent by the device",
    KONUM_YOK_UYARISI: "The device sends no position (GPS off or no satellites in view).",
    KLASORU_AC: "Open recordings folder",
    LISTEYI_TAZELE: "Refresh list",
    OTURUM_DOSYALARI: "Session files",
    DOSYALAR_ACIKLAMA:
      "Recordings are kept in the kayitlar folder next to the program. File names and columns are " +
      "the same as in the Android version; files written on the phone also open here once copied " +
      "into this folder. Because every row is written to disk as it arrives, data up to an " +
      "unexpected shutdown of the program or the computer stays in the file, and recording resumes " +
      "in the same file when the program is reopened. The CSV, Raw, GPX and GeoJSON links download " +
      "the file; the Track button opens the position track.",
    KAYIT_DOSYASI_YOK: "No recording files yet.",
    HAM: "Raw",
    IZ: "Track",
    IZ_OKUNUYOR: "Reading track…",
    IZ_OKUNAMADI: "The track could not be read",
    IZ_KONUM_KOLONU_YOK: "This file has no position column.",
    IZ_KONUM_SATIRI_YOK: "The file has no valid position row; the device GPS may have been off.",
    IZ_BASLIK_OKUNAMADI: "The file header could not be read.",
    DOSYA_BULUNAMADI: "File not found.",
    // ---------------------------------------------------------- terminal
    CIHAZ_KOMUTLARI: "Device commands",
    TERMINAL_ACIKLAMA:
      "The device recognises only three commands, and they are case-sensitive: AT##Info (device " +
      "information), AT+RTC=yyyy-MM-dd HH:mm:ss (device clock; the button writes the computer's " +
      "time) and AT+AutoSend=N (send every N seconds; 0 turns it off). Commands end with CR LF; the " +
      "device echoes the command and appends \"OK!\" or \"ERROR!\". A send interval between 1 and " +
      "3600 seconds is stored and written to the device again on every new connection. In the " +
      "console, sent lines appear in the accent colour and the program's notes appear faint with a " +
      "\"*\" mark; console lines are not translated.",
    CIHAZ_BILGISI: "Device info (AT##Info)",
    SAATI_AYARLA: "Set device clock",
    GONDERME_ARALIGI: "Send interval (s, 0 = off)",
    UYGULA: "Apply",
    KONSOL: "Console",
    KOMUT_IPUCU: "AT command (e.g. AT##Info)",
    GONDER: "Send",
    KOMUT_CIHAZ_YOK: "Command not sent: no device connected.",
    SAAT_KOMUTU_GONDERILDI: "Clock command sent (computer time).",
    GECERLI_SANIYE: "A valid number of seconds is required.",
    ARALIK_UYGULANDI: (n) => "AT+AutoSend=" + n + " applied.",
    // ---------------------------------------------------------- GNSS izi
    GNSS_IZI: "GNSS track",
    NOKTA: "Points",
    BASLANGIC_BITIS: "Start → end",
    SURE: "Duration",
    SN: "s",
    YOL_UZUNLUGU: "Path length",
    NET_YER_DEGISIMI: "Net displacement",
    ORTALAMA_HIZ: "Average speed",
    EN_YUKSEK_HIZ: "Top speed (5 s window)",
    EN_BUYUK_ADIM: "Largest single step",
    NOKTA_NOKTA_HIZ: (v) => "point-to-point top speed " + v + " km/h",
    IZ_BOSLUK: (n, a, b) => n + " · longest " + a + " s · total " + b + " s",
    KESINTISIZ_FIX: "none (continuous fix)",
    YUKSEKLIK_BARO: "Altitude (barometric)",
    IZ_ACIKLAMA:
      "The drawing uses no map tiles, so no position data leaves the computer. To view the track on " +
      "a street map, the GPX file can be opened in a viewer such as gpx.studio, Google Earth, QGIS " +
      "or GPXSee. Intervals without a position are drawn as a dashed line. Speed is not sent by the " +
      "device but computed from consecutive points; because a single bad fix inflates the " +
      "point-to-point speed, the value computed over a five-second window is shown. The largest " +
      "single step and the point-to-point top speed indicate GNSS jumps. The path length includes " +
      "GNSS wander; the net displacement shows the actual change of position. Altitude is the " +
      "device's barometric altitude and drifts with pressure. The track and the GPX file are left " +
      "untouched and no point is removed; GPX time stamps are in UTC.",
    KONUM_VERISI_YOK: "No position data",
    BASLANGIC: "start",
    BITIS: "end",
    NEREDEYSE_SABIT: (m) => "device nearly stationary (displacement " + m + " m)"
  }
};

/** Dil menusundeki secenekler: her dil kendi adiyla yazilir. */
export const DIL_SECENEKLERI = [["tr", "Türkçe"], ["en", "English"]];

/** Hakkinda penceresinin dile bagli olmayan alanlari (Android ile ayni). */
export const GELISTIRICI_ADI = "S.OCAL";
export const TELIF_YILI = "2026";
/** PROTOKOL.md: HW 2.11, FW 1.40_Mar 3 2022 — akis ve GATT davranisi bu surume gore yazildi. */
export const CIHAZ_YAZILIMI_SURUMU = "HWS1000 FW 1.40";
