# HWS1000 Control Panel — Android sürümü

PC panelinin (`../pc`) Android karşılığı: Kotlin + Jetpack Compose, yalnızca
BLE. Dosya adları ve CSV kolonları PC sürümüyle aynıdır; telefonda yazılan
kayıtlar PC panelinde açılır. Arayüz biçimi geliştiricinin SCD41 hava
kalitesi uygulamasından alınmıştır (sürüm 1.3;
1.4'te BLE sinyal gücü göstergesi, 1.5'te cihazın WiFi koşulunu söyleyen
uyarı eklendi; 1.6'da arka plan ayarları markadan bağımsız anlatılır).

Uygulama her marka Android telefonda (Android 12 ve üstü) çalışır. Telefona
özgü tek konu arka plan ayarlarıdır: bazı üreticilerin sistemleri arka
plandaki uygulamaları kendi güç yöneticileriyle kapatabilir. Uygulamadaki
**Arka plan ayarları** rehberi bunu genel olarak anlatır ve adımları örnek
olarak Honor/MagicOS'tan verir (uygulama Honor 400'de denendi).

## Derleme ve kurulum

Derleme için JDK 17 veya üstü gerekir; Android Studio ile gelen JDK da
kullanılabilir:

```bash
cd android
export JAVA_HOME=<Android Studio klasörü>/jbr
./gradlew -Porg.gradle.java.installations.paths=$JAVA_HOME :app:assembleDebug :app:testDebugUnitTest
```

Telefona giden sürüm `:app:assembleRelease` ile üretilir
(`app/build/outputs/apk/release/app-release.apk`, hata ayıklanamaz, deneme
alıcısı içermez). Kök klasörde `keystore.properties` yoksa bu makinenin debug
anahtarıyla imzalanır: telefondaki önceki kurulumun üzerine **veri
kaybetmeden** kurulur. Başka bir anahtara geçmek, telefondaki uygulamanın bir
kez kaldırılmasını gerektirir; kaldırma, uygulama klasöründeki kayıtları da
siler (önce bilgisayara kopyalanmalıdır). Teslim kopyası depo köküne
`ZOGLAB-HWS1000-YYYYAAGG.apk` adıyla konur.

APK telefona kopyalanıp telefondan kurulabilir. USB hata ayıklama açık bir
cihazda:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

Sürüm hedefi: `minSdk 31` (Android 12), `targetSdk 35` (Android 15),
`compileSdk 36.1` (bu makinede kurulu platform). Paket: `com.quarka.hws1000`.
Kısayol adı her dilde **HWS1000 Control Panel**'dir.

## Telefonda ilk açılış (denenen telefon: Honor 400)

1. **Yakındaki cihazlar** ve **bildirim** izinleri istenir. Konum izni
   istenmez.
2. Bağlantı yokken sol taraftaki **bağlantı çekmecesi** açık gelir:
   **Cihaz Ara** → `HWS...` → **Bağlan**. PC paneli cihaza bağlıysa telefon
   bağlanamaz (cihaz tek bağlantı kabul eder).
3. İlk kayıt başlatılınca "Arka planda çalışmaya izin ver" penceresi gelir.
4. Kayıt sekmesi → **Arka plan ayarları**: rehber, ayarların adı ve yerinin
   markaya göre değiştiğini söyler ve örnek olarak Honor/MagicOS'taki
   ayarları anlatır: "Uygulama başlatma"da elle yönetim (otomatik başlatma,
   ikincil başlatma, arka planda çalış açık), son uygulamalarda kartın
   kilitlenmesi. Başka markalarda benzer ayarlar genellikle Ayarlar →
   Uygulamalar ya da Pil altındadır. Bunlar programla açılamaz; bir kez elle
   yapılır.

## Arayüz (sürüm 1.3)

| Öğe | Davranış | Dosya |
|---|---|---|
| Üst şerit | ☰ (bağlantı çekmecesi) → rozetler → son ölçüm saati → ⋮. Tek kök öğe (`Surface { Column }`), ayırıcı şeridin altında | `ui/UstSerit.kt` |
| Rozetler | BLE (bağlı yeşil, bağlanıyor sarı) ya da "Bağlantı yok"; KAYIT ve GNSS **vurgu renginde** (GNSS'te konum yokken nokta soluk). BLE çekmeceyi, KAYIT/GNSS Kayıt sekmesini açar | `ui/UstSerit.kt`, `ui/Ortak.kt` `Rozet` |
| Bağlantı çekmecesi | Yalnızca bağlantı kararları: Cihaz Ara / Taramayı Durdur, Bağlantıyı Kes, tüm cihazlar, otomatik yeniden bağlanma, akışı başlatma, Uygulamayı Kapat (arka plan davranışı açıklaması düğmenin dibinde). Bağlantı koptuğunda kendiliğinden açılır, kurulunca kapanır | `ui/BaglantiCekmecesi.kt`, `ui/AnaEkran.kt` |
| ⋮ menüsü | Tema (Açık/Koyu), Dil (Türkçe/English), Hakkında | `ui/UstSerit.kt` |
| Hakkında | Geliştirici S.OCAL, sürüm (paket yöneticisinden), uyumlu cihaz yazılımı HWS1000 FW 1.40, MIT + özet + telif satırı; lisans metni depo kökünde `LICENSE` | `ui/UstSerit.kt` |
| Tema | İki palet tek dosyada; sistem kipini izleyen seçenek yok; varsayılan koyu. Pencere zemini ve Android 13+ açılış ekranı seçimi izler (`values-night` yok). Konsol iki temada da koyu | `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `AnaEtkinlik.kt` |
| Dil | `Metinler` sınıfı, iki örnek, `CompositionLocal`; varsayılan İngilizce; büyük harf etkin dilin yerel ayarıyla. Konsol satırları çevrilmez; alt katmanların teknik iletileri arayüzde eşlenir | `ui/Metinler.kt`, `ui/HataMetinleri.kt` |
| Açıklamalar | Her açıklama kendi ⓘ **Açıklama** satırının arkasında; varsayılan kapalı, ekran döndürmede açık kalır. Kısa durum satırları (Bluetooth kapalı, ölçüm gelmiyor, konum yok) görünür kalır | `ui/Ortak.kt` `AciklamaNotu` |
| Seçimler | Tema, dil, grafik ölçüsü ve aralığı, "tüm cihazlar" kalıcıdır | `Tercihler.kt` |

## Sinyal gücü (sürüm 1.4)

Bağlıyken telefonun cihazdan aldığı sinyalin düzeyi (RSSI, dBm) gösterilir:

| Yer | Gösterim |
|---|---|
| Üst şerit | BLE rozetinin yanında dört çubuk |
| Bağlantı çekmecesi | Çubuklar, `−63 dBm · Güçlü` ve uzaklığı anlatan cümle ("Cihaz yakın."); "Açıklama" notunda dBm'nin uzaklıkla ilişkisi |
| Panel → Cihaz | "Sinyal" satırı (çubuk, dBm, kademe, uzaklık) |
| Cihaz listesi (tarama) | Her cihazın yanında reklam sinyalinin çubukları |

Kademeler (`ui/Sinyal.kt`): −60 dBm ve üstü çok güçlü (cihaz çok yakın),
−60…−70 güçlü (yakın), −70…−80 orta, −80…−90 zayıf (uzak, bağlantı
kopabilir), −90 altı çok zayıf (menzil sınırı). Renk bağlantı durumunu
anlatır: yeşil, sarı, kırmızı. Uzaklık metre olarak yazılmaz: engel ve vücut
sinyali 10–20 dB zayıflattığı için yalnızca kabaca çıkarılabilir.

Okuma: mevcut 10 sn'lik bağlantı yoklaması (`readRemoteRssi`) değişmedi; her
başarılı okuma ortalamaya katılır. Ek olarak uygulama **ekrandayken** iki
saniyede bir ayrı bir okuma yapılır; bu okuma başarısız olsa da bağlantı
kopuk sayılmaz (o karar yalnızca yoklamanındır). Ekran kapalıyken ek okuma
yapılmaz. Cihaza hiçbir şey yazılmaz (`ble/BleTasiyici.kt` `sinyalOku`).

Emülatörde gerçek BLE yoktur; debug derlemesinde bağlı görünüm ve sinyal
denenebilir:

```bash
adb shell am broadcast -a com.quarka.hws1000.DENEME -n com.quarka.hws1000/.DenemeAlicisi --ez bagli true --ei rssi -67
adb shell am broadcast -a com.quarka.hws1000.DENEME -n com.quarka.hws1000/.DenemeAlicisi --ez bagli false
```

Gönderme aralığı cihaz komutu olduğu için yalnızca Terminal'de, arka plan
ayarları yalnızca Kayıt'ta durur: aynı ayar iki yerde yoktur.

Denetim betiği kullanılmayan metin alanlarını, iki dilde eksik anahtarları,
arayüzde `Metinler` dışında kalan metni ve `ui/theme/Color.kt` dışındaki sabit
renkleri raporlar:

```bash
python3 -I araclar/arayuz_denetimi.py
```

## Cihazın WiFi koşulu (sürüm 1.5)

Ölçüldü (2 Aralık 2026, ayrıntı `../pc/PROTOKOL.md` sonunda): cihazın bu
yazılım sürümü (FW 1.40) **WiFi kapalıyken ölçüm göndermez**. BLE bağlantısı
kurulur, `AT##Info` ve `AT+AutoSend` yanıtlanır, ama çerceve gelmez; cihazda
*Setting → Communication → WiFi* açılınca akış ~1 sn içinde kendiliğinden
döner. Sorun uygulamadan değil cihazdandır; çözüm cihazda WiFi'yi açık
tutmaktır (bir ağa bağlanması gerekmez).

Uygulama bunu şöyle söyler (`ui/PanelEkrani.kt`, `veri/Wifi.kt`):

* WiFi menüden kapatılınca cihaz BLE'ye kendi modül komutunu yazar
  (`@HF!AT+WIFI=DOWN`). Uygulama bu satırı görünce panelde hemen kesin bir
  uyarı gösterir ("Cihazın WiFi'si kapatıldı…"); akış komutu işe yaramadığı
  için düğme yoktur. `@HF!AT+WIFI=UP` ya da ilk çerçeve gelince uyarı kalkar.
* Cihaz WiFi'si zaten kapalıyken bağlanılmışsa bu satır gelmez; o durumda
  "ölçüm gelmiyor" uyarısı bu firmware'in WiFi koşulunu olası neden olarak
  yazar ve "Akışı başlat" düğmesini korur.
* Konsola bir kez not düşülür (çevrilmez).

## Grafik ekranı

En üstte çizim; altında iki seçim kutusu — **ölçü** (listede tam ad ve birim;
cihazın son çerçevede göndermediği ölçü "gelmiyor" diye belirtilir) ve
**zaman aralığı** (son 15 dk / son 60 dk / tümü) — ve "Açıklama" notu. Altta
en düşük / en yüksek / ortalama / ölçüm sayısı.

* Çizgi 1 dp'dir.
* **Kopukluk:** bağlantı koptuğunda, iki ölçüm arası beklenen gönderme
  aralığının 3 katını (en az 20 sn) aştığında ya da değer sayı olarak
  okunamadığında çizgi bölünür; boşluktan çizgi geçmez. Cihaz farklı bir
  aralıkla gönderiyorsa benzer iki uzun aralıktan sonra o aralık öğrenilir
  (`veri/Kopukluk.kt`). Kayıt dosyasına bir şey eklenmez.
* **Veri yok:** ölçüm gelmeyen süre taranır, genişse "veri yok" yazar;
  boşluğa bakan çizgi uçları noktalıdır. Zaman ekseni şimdiki âna uzar:
  akış durunca son ölçümden sonraki süre de taranır; aralıkta hiç ölçüm
  yoksa son ölçümün zamanı yazılır.
* Eksen adımı yazılan değerin çözünürlüğünden küçük değildir (tam sayıda 1,
  ondalıkta 0,1); zaman etiketleri tekrar etmez (`ui/GrafikOlcek.kt`).
* Parmak yana kaydırılınca ya da basılı tutulunca balonda değer (cihazın
  yazdığı gibi, ör. `51.70`), saat ve tarih görünür; boşluk üzerinde balon
  "veri yok" der.

GNSS izinde de konum gelmeyen aralık düz çizgiyle birleştirilmez: soluk
kesik çizgiyle gösterilir. Başlangıç boş halka, bitiş dolu noktadır.

Yalnızca **debug** derlemesinde bir deneme alıcısı vardır (`src/debug`):
cihaz yokken veri yolunu denemek için çerçeve, BLE bildirimi gibi 20 baytlık
parçalar hâlinde verilir:

```bash
adb shell am broadcast -a com.quarka.hws1000.DENEME -n com.quarka.hws1000/.DenemeAlicisi \
  --es ham '{"id":"HWS1","params":{"T":24.6,"U_P":1,"AP":1005.9}},"method":"thing.event.property.post"}'
```

## Kesintisiz kayıt — neler yapıldı

| Önlem | Nerede |
|---|---|
| Ön plan servisi `connectedDevice`, `START_STICKY`, canlı bildirim (arayüz dilinde) | `MerkezServisi.kt` |
| `PARTIAL_WAKE_LOCK` yalnızca kayıt açıkken | `MerkezServisi.kilitAyarla` |
| Pil optimizasyonu istisnası: kayıt başlarken istenir, verilmediyse kırmızı uyarı | `ui/ArkaPlan.kt`, `ui/KayitEkrani.kt` |
| Arka plan ayarları rehberi (örnek: Honor/MagicOS) + "Uygulama başlatma" ekranına geçiş | `ui/ArkaPlan.kt` |
| Her satır `write → flush → fd.sync()` | `kayit/Csv.kt` `SatirYazici` |
| Açılışta aynı dosyadan sürdürme (başlık tekrarlanmaz, eski kolonlar korunur, yarım son satır onarılır) | `Merkez.basla`, `kayit/*` |
| Nöbetçi: 10 dk'da bir tam zamanlı alarm, servis ölünce 30 sn; telefon açılışı (ayara bağlı) ve uygulama güncellemesi | `Nobetci.kt` |
| BLE: tüm GATT'ı keşfet, kanalı kendisi seç (fee7/fec8/fec7), 5→30 sn yeniden bağlanma, 10 sn RSSI yoklaması, yazma hatasında kopuk sayma, veri bekçisi (AT+AutoSend, 3 deneme) | `ble/BleTasiyici.kt`, `Merkez.kt` |

## Kabul ölçütleri — durum

Emülatörde (Android 15) ve JVM testleriyle doğrulananlar:

| Ölçüt | Durum |
|---|---|
| `testDebugUnitTest` | 39 test geçiyor (28 eski + 11 yeni; 1.5'te WiFi satırının tanınması eklendi). |
| Derleme uyarısız; gömülü metin ve tema dışı renk yok | Kotlin uyarısı yok; `araclar/arayuz_denetimi.py` temiz (231 alan, iki dil). Lint: hata yok; kalan 8 uyarı bilinçli (hedef SDK 35, çevrimdışı bağımlılık sürümleri, yalnızca debug'daki deneme alıcısı, dokunulmayan `Ayarlar.kt`). |
| İki temada beş ekran | Panel, Grafik, Kayıt, Terminal, İz ve çekmece iki temada çizildi; yinelenen başlık yok. |
| Menüde yalnızca Açık/Koyu; menü uygulamayla aynı kipte | Doğrulandı. |
| Açık temada yeniden başlatmada koyu parlama yok | Açılış ekranı ve pencere zemini açık (kare kare ölçüldü). Emülatörde açılış ekranından uygulamaya geçişte iki temada da ara sıra birkaç siyah kare görülüyor (yazılım GPU'su); telefonda bakılacak. |
| Temiz kurulumda İngilizce, kısayol adı İngilizce | Doğrulandı. |
| Hakkında dört alan + MIT özeti | Doğrulandı (sürüm `1.3 (4)` paket yöneticisinden). |
| Açıklamalar varsayılan kapalı, dokununca açılır, dönmede açık kalır | Doğrulandı. |
| KAYIT rozeti kayıt sürerken görünür, Kayıt'a götürür | Doğrulandı. |
| Sinyal göstergesi (1.4) | Debug kancasıyla −58/−66/−76/−88 dBm: çubuk sayısı, renk ve metin doğru; bağlantı "kopunca" çekmece kendiliğinden açıldı, sinyal satırı kalktı. Telefonda gerçek cihazla da sorunsuz çalıştı (kullanıcı, 1 Aralık 2026). |
| Kayıt açıkken `kill -9` → aynı dosya | Doğrulandı: servis ~4 sn'de geri geldi, aynı dosya, tek başlık; emülatör kapanıp açılınca da sürdü. |
| Kopukluk, GNSS boşluğu, GPX/iz eskisi gibi | 30 sn sessizlik grafikte bölündü; GNSS `bosluk_sn` 32.0; dosya kolonları değişmedi. |
| PC paneli Android dosyalarını okur | Dosya biçimi değişmedi (1.2'de doğrulandı). |
| BLE bağlantısı (gerçek cihaz) | 1.4, Honor 400'de HWS1000 ile denendi; kullanıcı sorunsuz çalıştığını bildirdi (1 Aralık 2026). |
| WiFi uyarısı (1.5) | Emülatörde debug kancasıyla cihazın gerçek satırları verildi: `@HF!AT+WIFI=DOWN` → kesin uyarı hemen göründü; `@HF!AT+WIFI=UP` → kalktı, ölçüm 20 sn'den uzun gelmeyince WiFi ipucunu içeren genel uyarı ve "Akışı başlat" düğmesi çıktı. |
| Arka plan ayarları (1.6) | Emülatörde iki dilde: Kayıt sekmesindeki satır "Arka plan ayarları" / "Background settings"; rehber markadan bağımsız giriş yapar, adımları örnek olarak Honor/MagicOS'tan verir. Pil uyarısındaki düğme de aynı adı taşır. |
| 30 dk ekran kapalı kayıt, MagicOS | Ayrıca bildirilmedi. Deneme: kayıt başlatılıp ekran kapatılır, 30 dk sonra Kayıt sekmesindeki satır sayısı süreyle karşılaştırılır. |

## Testler

`app/src/test`: 39 JVM testi — PC'deki 15 testin birebir karşılığı
(`CerceveTest.kt`), Android'e özgü 13 test (`AndroidEkTest.kt`: Türkçe yerel
ayarda biçim, kaydı sürdürme, yarım satır, boş dosya, geçerli GPX, GeoJSON,
Go CSV kuralları, grafik geçmişi, cihaz metninin korunması) ve arayüz
yönergesinin 10 testi (`ArayuzTest.kt`: kopukluk eşiği ve öğrenilen aralık,
grafik penceresinin bölünmesi ve şimdiye göre ölçülmesi, eksen adımı, zaman
etiketleri, sinyal kademeleri, varsayılan dil, iki dilin eksiksizliği) ve
1.5'te cihazın WiFi satırlarının tanınması.

## Dosya eşlemesi (PC → Android)

| PC | Android |
|---|---|
| `cerceve.go` | `veri/Cozumleyici.kt`, `veri/Json.kt`, `veri/GoBicim.kt` |
| `alanlar.go` | `veri/Alanlar.kt` (adların iki dilli karşılığı `ui/Metinler.kt`) |
| `ble.go` | `ble/BleTasiyici.kt` |
| `merkez.go` | `Merkez.kt` (+ `MerkezServisi.kt`, `MerkezViewModel.kt`, `Nobetci.kt`, `veri/Kopukluk.kt`) |
| `kayit.go` | `kayit/OlcumKaydi.kt`, `kayit/Csv.kt` |
| `gnss.go` | `kayit/GnssKaydi.kt`, `veri/Konum.kt` |
| `iz.go` | `iz/Iz.kt` |
| `ayarlar.go` | `Ayarlar.kt` (+ arayüz tercihleri `Tercihler.kt`) |
| `web/uygulama.js` | `ui/*.kt` |
| `web/stil.css` | `ui/theme/Color.kt`, `ui/theme/Theme.kt` |
| `cerceve_test.go` | `src/test/.../CerceveTest.kt` |

PC tarafı henüz bu arayüz biçimine getirilmedi (yönerge bölüm 4, adım 3):
`web/metinler.js`, açık/koyu tema, çekmece ve grafik kopuklukları orada da
aynı sözcüklerle uygulanmalı.
