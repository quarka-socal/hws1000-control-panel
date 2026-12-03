# HWS1000 haberleşme protokolü — APK incelemesinden çıkan notlar

Kaynaklar:

* `ZOGLAB+HWS_3.1.0_APKPure.apk` (paket `com.zoglab.hws3000en`, sürüm 3.1.0,
  `minSdk 18`, `targetSdk 29`) — `classes.dex`, Android Studio'nun kendi
  `smali-baksmali` / `dexdump` araçlarıyla sökülerek incelendi.
* `hws1000 users manual_en.pdf` — Bölüm 5 "Communication protocol".

APK iki cihaz ailesini aynı ekranlarda kullanır ve bunları **çerçevenin ilk
karakterine** göre ayırır (`MainActivity.updateDateWithFrequency`,
`MainActivity.updateDb`, `MainActivity.updateAllData`):

| Aile | Taşıyıcı | Çerçeve | APK'daki ayrıştırıcı |
|---|---|---|---|
| **HWS1000** | Bluetooth 4.0 / BLE, saydam seri profil | JSON | `model/hws1000` (fastjson) |
| HWS3000 | Klasik Bluetooth SPP (`00001101-0000-1000-8000-00805F9B34FB`) | `$...%\r\n` sabit genişlikli ASCII | `model/DataUtil` (karakter aralıkları) |

Kullanıcının cihazı **HWS1000**, yani BLE + JSON yolu.

---

## 1. BLE tarafı

`MainActivity` sabitleri ve `MainActivity.writedate` içinden, **APK'nın
beklediği** UUID'ler:

| Rol | UUID |
|---|---|
| Servis | `0000ffe0-0000-1000-8000-00805f9b34fb` |
| Bildirim (cihaz → uygulama) | `0000ffe1-0000-1000-8000-00805f9b34fb` |
| Yazma (uygulama → cihaz) | `0000ffe2-0000-1000-8000-00805f9b34fb` |

> **Eldeki cihazda bu servis YOK.** `HWS1000P2026XXXXXXXX`
> (HW 2.11, FW `1.40_Mar 3 2022`) GATT tablosunda yalnızca iki servis
> bildiriyor; veri Telink tipi **`fee7`** profilinden akıyor:
>
> | Rol | UUID | Not |
> |---|---|---|
> | Servis | `0000fee7-...` | tek veri servisi |
> | Bildirim | `0000fec8-...` | ölçüm çerçeveleri buradan gelir |
> | Yazma | `0000fec7-...` | AT komutları buraya yazılır |
> | Diğer | `0000fed6-...`, `0000fed5-...` | kullanılmıyor |
>
> Cihaz reklamda (advertisement) hiçbir servis UUID'si bildirmiyor; yani
> hangi profili kullandığı ancak bağlandıktan sonra GATT tablosu okunarak
> anlaşılıyor. PC sürümü bu yüzden tüm servisleri listeler, bilinen seri
> profillerini (ffe0, fee7, fff0, Nordic UART) sırayla dener, hiçbiri yoksa
> bildirim gönderebilen ilk karakteristiği kullanır ve seçtiği kanalı
> günlüğe yazar.
>
> Bu firmware `"id"` değerini **tırnaklı** gönderiyor
> (`{"id":"HWS1000P...","params":{...}}`), kılavuzdaki örnekte tırnaksızdı;
> PC çözümleyicisi iki biçimi de kabul eder.

Akış: `BleService.connect()` → servis keşfi → `displayGattServices` ffe0/ffe1
çiftini bulur → `setCharacteristicNotification(...)` → gelen her bildirim
`com.example.bluetooth.le.ACTION_DATA_AVAILABLE` yayınıyla `MainActivity$2`
alıcısına düşer.

Cihaz aynı zamanda **klasik SPP** de sunar (kılavuz Bölüm 5: "supports SPP
bluetooth serial port protocol, works in slave mode, default connection
password 1234") ve **USB'den sanal seri port** olarak görünür. PC sürümü bu
üç yolun hepsini destekler: BLE doğrudan, SPP ve USB ise seri port olarak.

Seri haberleşme ayarları (kılavuz tablosu): **115200 bps, 8N1, akış denetimi
yok.**

---

## 2. Çerçeve biçimi

Kılavuz Bölüm 5'teki örnek mesaj:

```
{"id":HWS1000S202006300001,"params":{"T":22.3,"RH":52.2,"AP":1016.7,"WS":0.0,
"WD":0,"LIGHT":295,"UV":0.0,"ALT":-8.4,"CDP":12.0,"HUMI":10.4,"IRT":22.5,
"MAG":200.0,"U_T":0,"U_RH":0,"U_P":0,"U_S":0,"U_I":0,"hQNH":0.0,"hQFE":0.0,
"LONGI":0.000000,"LATI":0.000000,"BAT":55,"RTC":"2021-04-14 11:44:13"},
"method":"thing.event.property.post"}
```

**Dikkat edilecek nokta:** `"id"` değeri **tırnaksız** gelir, yani çerçevenin
tamamı geçerli JSON değildir. APK de bu yüzden tamamını ayrıştırmaz: içteki
`params` nesnesini kesip `,"method":"thing.event.property.post"}` kuyruğunu
atar ve yalnızca kalan parçayı fastjson'a verir
(`MainActivity$2.onReceive`, `MainActivity.java` 294–317. satırlar).

### Alanlar ve birimler (kılavuz Bölüm 5)

| Anahtar | Ölçü | Birim |
|---|---|---|
| `T` | sıcaklık | ℃ |
| `RH` | **bağıl nem** | %RH |
| `HUMI` | **mutlak nem** (su buharı içeriği) | g/m³ |
| `CDP` | çiy noktası | ℃ |
| `AP` | hava basıncı | hPa |
| `WS` | rüzgâr hızı | m/s |
| `WD` | rüzgâr yönü | ° |
| `MAG` | elektronik pusula | ° |
| `LIGHT` | ışık şiddeti | Lux |
| `UV` | morötesi şiddeti | W/m² |
| `IRT` | kızılötesi sıcaklık | ℃ |
| `ALT` | yükseklik | m |
| `hQNH`, `hQFE` | basınç referans yükseklikleri | m |
| `LONGI`, `LATI` | boylam, enlem (GPS açıkken) | ° |
| `BAT` | pil doluluğu | % |
| `RTC` | cihaz saati | `yyyy-MM-dd HH:mm:ss` |
| `U_T`, `U_RH`, `U_P`, `U_S`, `U_I` | **cihazın kullandığı birim kodları** | — |

Birim kodları: `U_T` 0=℃ 1=℉ · `U_RH` 0=%RH 1=℃dp 2=℉dp 3=g/m³ ·
`U_P` 0=hPa 1=mbar 2=bar 3=psi 4=Pa 5=kPa 6=mmHg 7=inHg 8=mmH2O 9=inH2O
10=atm 11=torr · `U_S` 0=m/s 1=km/h 2=ft/s 3=mph 4=knot ·
`U_I` 0=W/m² 1=mW/cm² 2=µW/cm².

> **Adlandırma tuzağı:** APK'da `getHeat()` adlı okuyucu `"RH"` anahtarını,
> yani **bağıl nemi** okur (`model/hws1000`); HWS3000 tarafında da aynı
> okuyucu çerçevenin 6–11 karakterlerini, yani nem alanını alır
> (`model/DataUtil.getHeat`). "Heat" sözcüğü ısı indeksi değil nemdir.
> Mutlak nem ayrı bir alandır (`HUMI`).

### HWS3000 sabit genişlikli çerçevesi

`DataUtil` karakter aralıkları: `[1,6)` sıcaklık, `[6,11)` nem, `[11,15)`
rüzgâr hızı, `[15,18)` yön, `[18,23)` pusula, `[23,29)` basınç, `[29,36)`
yağış, `[36,40)` pil gerilimi. Tamamı `/` olan alan "değer yok" demektir.
PC sürümü bu aralıkları birebir uygular.

---

## 3. AT komutları (kılavuz Bölüm 5)

Komutlar `AT` ile başlar, **CR LF** ile biter; cihaz komutu aynen geri yollar
ve sonuna `OK!` ya da `ERROR!` ekler. Cihaz, komutu işlerken (en çok 500 ms)
gelen başka komutları yok sayar. Satır sonu gelmese de karakterler arası
100 ms'lik boşluk komutun bittiğini gösterir.

| Komut | İş |
|---|---|
| `AT##Info` | cihaz kimliği, üretici, sürüm, RTC |
| `AT+RTC=<yıl>-<ay>-<gün> <saat>:<dakika>:<saniye>` | cihaz saatini ayarlar |
| `AT+AutoSend=<saniye>` | kendiliğinden gönderme aralığı; `0` kapatır |

APK'da yalnızca `AT+RTC=` kullanılır (`MainActivity$8.onClick`): cihaz adı
`HWS1000` ile başlıyorsa dört haneli yıl, HWS3000 ise iki haneli yıl
gönderilir. APK komutu **satır sonu eklemeden** yazar, yani cihazın 100 ms
kuralına güvenir; PC sürümü kılavuza uyup `\r\n` ekler.

---

## 4. Gösterim ve kayıt kuralları (APK'daki karşılıkları)

* **Değer hiç biçimlendirilmez.** `updateDateWithFrequency` her alanı
  `StringBuilder.append(double)` ile yazar; ondalık biçim, yuvarlama, birim
  dönüşümü yoktur. PC sürümü bir adım daha ileri gider: sayıya hiç
  çevirmeden cihazın yazdığı metni basar (`10.40` → `10.40`), sayısal kopyayı
  yalnızca grafik ve istatistik için üretir.
* **Eksik değer**: okuyucular alan yoksa `Double.MAX_VALUE` döner, arayüz
  `---` (ışık alanında `------`) yazar. PC sürümünde eksik alan `---` görünür
  ve kayıt dosyasında boş kalır.
* **Rüzgâr yönü**: `WS == 0` ise yön `---` gösterilir (`MainActivity.java`
  944. satır).
* **Kayıt periyodu**: `SavePeriodPreference.getSavePeriod()` varsayılan `5`.
  Sayaç çerçeve başına **iki kez** artırılır (`MainActivity.java` 318–319:
  aynı `mSavePeriod++` iki satır) — yani varsayılan ayarda her 3. çerçeve
  veritabanına yazılır. PC sürümünde kayıt aralığı saniye cinsindendir ve
  varsayılan olarak her çerçeve yazılır.
* **Veritabanı**: Android sürümü SQLite kullanır (`hws3000.db`,
  `Env_info(Time, Tem, Pasca, Heat, Rain, WindD, WindS, Humi, Light, Uv, Cdp,
  GX, GY, GZ)` + ölçü başına birer tablo; `GX/GY/GZ` enlem/boylam/yükseklik).
  PC sürümü yerine düz CSV yazar: taşınabilir, Excel ile doğrudan açılır ve
  yarıda kesilse de okunabilir kalır.

---

## 5. Android sürümünün çökme nedeni

Belirti: Honor 400 / MagicOS'ta uygulama açılıyor, cihaza bağlanıyor, sonra
ekran birden kapanıyor (süreç ölüyor).

### Birincil neden: beklenen servis bulunamayınca null karakteristik kullanılıyor

Eldeki cihazda `ffe0` servisi yok (yukarıya bakın). APK'nın servis keşfi
mantığı (`MainActivity.displayGattServices`) `ffe0` + `ffe1` çiftini
bulamazsa `mNotifyCharacteristic` alanını **null** bırakır — ama hemen
ardından, hiçbir denetim yapmadan onu kullanır (`MainActivity.java`
1267–1268): önce bu karakteristik için bildirim açılır, ardından karakteristik
okunur; iki çağrıda da karakteristiğin null olup olmadığına bakılmaz.

`BleService.setCharacteristicNotification` içinde yalnızca `mAdapter` ve
`mBluetoothGatt` null denetlenir; karakteristiğin kendisi denetlenmez ve
`characteristic.getUuid()` çağrılır → **NullPointerException**.

Bu kod `ACTION_GATT_SERVICES_DISCOVERED` yayınını işleyen
`MainActivity$2.onReceive` içinde çalışır. `BroadcastReceiver` içindeki
yakalanmamış istisna süreci öldürür: **bağlandıktan hemen sonra ekran
kapanır.** Bu, Android sürümünden bağımsızdır; 2021 tarihli APK yalnızca eski
`ffe0` modülünü tanıdığı için bu firmware'de (FW 1.40, Telink `fee7`) her
durumda çöker. Honor 400'ün suçu yoktur.

### İkincil neden: çerçeve tarama döngüsündeki dizin taşması

Cihazda `ffe0` olsaydı bile şu hata beklerdi. `MainActivity$2.onReceive`
içinde, tamponda `.post"}` görüldüğünde ya da tampon 1000 karakteri geçtiğinde
bir döngü çalışır (`MainActivity.java` 302–305): tampon sondan başa
taranır ve her konumda o karakterle birlikte kendisinden sonraki iki karakter
okunarak `{"T` dizisi aranır.

`i`, dizinin **son karakterinden** başlar. Son karakter `{` ise
`charAt(i + 1)` dizi dışına taşar → `StringIndexOutOfBoundsException`, yine
yakalanmamış, yine süreç ölür. BLE bildirimi bir seferde ~20 bayt taşıdığı ve
çerçeve ~350 bayt olduğu için, çerçeveyi tamamlayan parçanın sonraki
çerçevenin `{` karakteriyle bitmesi yeterlidir.

PC sürümü iki durumu da çözümleyicide sınar: `{` ile eşleşen `}` sayaçla
bulunur, eşleşme yoksa veri beklenir, bozuk çerçevede yalnızca bozuk kısım
atılır. `TestSondaAcikParantezCokmez` ve `TestBozukCercevedenSonraToparlanir`
testleri tam bu iki durumu kapsar.

### Üçüncül: eski platform hedefi

APK `targetSdk 29` (Android 10) ile derlenmiş, `requestLegacyExternalStorage`
kullanıyor ve yalnızca eski `BLUETOOTH`/`BLUETOOTH_ADMIN` izinlerini istiyor.
Android 11'den sonra eski depolama kipi yok sayılır; Excel'e aktarma gibi
dosya yazan yollar (`FileSaveUtils`, `ExcelUtils`) Android 15'te başarısız
olur. Bu, bağlantı sonrası çökmeyi açıklamaz ama uygulamanın başka
yerlerinde sorun çıkarır.

### Doğrulama

Telefon USB ile bağlıyken:

```bash
adb logcat -v time | grep -iE "AndroidRuntime|FATAL|zoglab"
```

Birincil neden doğruysa izde `java.lang.NullPointerException` ve
`com.zoglab.hws3000en.main.MainActivity.displayGattServices` görünür.

---

## 6. Eldeki cihazdan ölçülenler (12 Kasım 2026 denemesi)

* `AT##Info` yanıtı kılavuzdakinden farklı, daha kısa biçimde geliyor:

  ```
  SN:HWS1000P2026XXXXXXXX
  HW:2.11
  FW:1.40_Mar  3 2022
  RTC:2026-11-12 03:45:55
  OK!
  ```

* **BLE bağlıyken cihaz çerçeveleri kendiliğinden gönderiyor** (yaklaşık 2
  saniyede bir, ~200 baytlık bildirimler hâlinde); `AT+AutoSend` göndermek
  gerekmiyor.
### USB çıkışı: firmware'de yok (ayrıntılı ölçüm)

> Bu bulgu nedeniyle PC sürümü **yalnızca BLE** taşıyıcısıyla çalışır; USB ve
> WiFi bağlantıları programdan çıkarılmıştır. Aşağıdaki ölçüm, bu kararın
> gerekçesidir.

12 Kasım 2026'da cihaz **yeniden başlatıldıktan** sonra, ekranda USB simgesi
ve *Measure* yazarken, panel devre dışı bırakılıp **ham port üzerinde** (Python,
termios) sınandı:

| Deneme | Sonuç |
|---|---|
| USB aygıt kimliği | `0483:5740` STMicroelectronics Virtual COM Port; tek CDC veri arayüzü (`/dev/ttyACM0`) |
| Hiç yazmadan 8 sn dinleme; DTR/RTS'in **dört** kombinasyonu | her birinde **0 bayt** |
| `AT##Info` | 95 bayt tam yanıt (`SN/HW/FW/RTC/OK!`) — bağlantı sağlam |
| `AT+AutoSend=2` + 25 sn dinleme (BLE kapalı) | yalnızca yankı + `OK!` (22 bayt), **çerçeve yok** |
| Komut kümesi taraması (25+ aday) | yalnızca `AT##Info`, `AT+RTC=`, `AT+RTC?`, `AT+AutoSend=`, `AT+AutoSend?` tanınıyor; veri okuma ya da çıkış arayüzü seçme komutu **yok** |
| Harf duyarlılığı | `AT##INFO` ve `at##info` yok sayılıyor → eşleşme büyük/küçük harfe duyarlı (`AT##Info` doğru yazım) |
| Cihaz menüsü (kılavuz Bölüm 3, *Communication*) | yalnızca RF Silent / Bluetooth / WiFi / GPS anahtarları; USB çıkışı ayarı yok |

Sonuç: kılavuzun "veri USB, Bluetooth ve WiFi'den alınabilir" ifadesi bu
firmware sürümünde (FW `1.40_Mar 3 2022`) geçerli değil. USB sorgu/yanıt için
çalışır; sürekli ölçüm akışı yalnızca BLE bağlantısından gelir. PC sürümü bu
yüzden bir bağlantıda üç denemeden sonra akış başlatmayı bırakır ve arayüzde
durumu açıklar.

* **USB'de** (`/dev/ttyACM0`, 115200 8N1) AT komutları çalışıyor —
  `AT##Info`, `AT+AutoSend=2/5` hepsi `OK!` dönüyor — ama çerçeveler USB'den
  akmıyor. `AT+AutoSend` **aralığı gerçekten ayarlıyor**, çıktıyı yalnızca
  Bluetooth bağlantısına veriyor: `=2` sonrası BLE'de ~2 saniyede bir, `=5`
  sonrası ~5 saniyede bir çerçeve geldi. Yani USB sorgu/yanıt için
  (cihaz bilgisi, saat ayarı, gönderme aralığı) güvenilir; sürekli ölçüm
  akışı BLE'den gelir.
* Bu cihazda gelmeyen alanlar: `RAIN` (yağış ölçer yok), `LONGI`/`LATI` (GPS
  kapalı). Panelde `---` görünürler. Kılavuz Bölüm 5: `LONGI`/`LATI` "yalnızca
  GPS açıkken ve konum bilgisi geçerliyken" çerçeveye girer; cihaz menüsünde
  *Setting → Communication → GPS* anahtarı vardır. PC sürümündeki saniyelik
  GNSS kaydı bu iki alanı yazar; alanlar gelmediğinde satırlar yazılmaya devam
  eder, konum hücreleri boş kalır.
* **GNSS alanlari:** cerceve belgesinde (Bolum 5) GNSS olarak yalnizca
  `LONGI` ve `LATI` tanimli; `ALT` barometrik yuksekliktir. Buna karsin cihazin
  kendi ekraninda (kilavuz s. 23, *Moving track / GPS*) hiz (`Speed: 2.9
  knots`), yon (`Course: 63.0°`), uydu sayilari (`In Total: 14 / Available:
  12`) ve GPS/BDS/GLONASS yildiz haritalari var. Bu degerlerin cerceveye girip
  girmedigi belgelenmemis ve elimizdeki cihazda GPS kapali oldugu icin
  gozlenemedi. PC surumu bu yuzden isim uydurmaz: tanimadigi her cerceve
  anahtarini oldugu gibi saklar (her iki CSV'de `diger_alanlar` kolonu),
  arayuzde gosterir ve ilk gorulduğunde konsola yazar. Alan adlari bir kez
  gozlenince kendi kolonlarina tasinabilir.
* **Konum biçimi (fix alinmis cihazda olculdu):** `LATI` = `N41.008240`,
  `LONGI` = `E28.978359` — yarimkure harfi + **ondalik derece, 6 hane**
  (~11 cm cozunurluk), 6. hanede dogal GNSS gezinmesi gorunuyor. NMEA'nin
  `ddmm.mmmm` bicimi DEGIL; cihaz ekranindaki derece-dakika-saniye gosterimi
  yalnizca ekran bicimi. Fix varken de cerceveye hiz, yon, uydu sayisi, HDOP
  ya da fix kalitesi EKLENMIYOR (`diger_alanlar` bos kaldi): GNSS verisi
  tam olarak `LATI` + `LONGI`. Yukseklik yalnizca barometrik `ALT`.
  PC surumu bu dosyalardan GPX 1.1 ve GeoJSON uretir; hizi ardisik
  noktalardan turetir, zaman damgasi olarak PC saatini UTC'ye cevirir
  (cihaz RTC'si +5 saat sapik olculdu).
* `AT+AutoSend=1` kabul ediliyor ve cihaz tam 1 Hz gönderiyor (10 saniyede 10
  çerçeve ölçüldü). Saniyelik GNSS kaydı bu yüzden gerçek cihaz verisine
  dayanır; kayıt açılırken program bu komutu yazar.
* Cihaz basıncı **mbar** biriminde bildiriyor (`U_P:1`). Android sürümü
  etiketi sabit `hPa` yazar; PC sürümü birim koduna uyar.
* **Cihaz yeni oturumda akışı sürdürmüyor.** Bağlantı kurulduktan sonra
  komutlara yanıt veriyor (`AT##Info` → tam yanıt) ama ölçüm çerçevesi
  göndermiyor; `AT+AutoSend=<n>` yeniden yazılınca akış hemen başlıyor. PC
  sürümü bu yüzden her bağlantıdan sonra bu komutu yazar ve çerçeve akmazsa
  (aralığın ~4 katı süre) yeniden dener.
* **BlueZ "ölü bağlantı" davranışı.** Gözlenen bir durumda bağlantı işletim
  sistemi tarafında düştü, `/org/bluez/hci0/dev_.../` nesnesi tümden silindi,
  ama `Connected` için bir `PropertiesChanged` sinyali yayılmadı: tinygo
  bluetooth'un kopma geri çağrısı hiç gelmedi, program "bağlı" göstermeye
  devam etti, yazma denemesi `WriteValue ... doesn't exist` ile başarısız oldu.
  PC sürümü bunu iki yolla saptar: (1) 10 saniyede bir karakteristiğin MTU
  özelliğini okur (cihaza hiçbir şey yazmaz; nesne yoksa hata döner),
  (2) her yazma hatasını kopma sayar. Her iki durumda bağlantı kopuk
  işaretlenir ve gözcü yeniden kurar — dışarıdan `bluetoothctl disconnect`
  ile koparıldığında panel 4 saniyede fark edip bağlantıyı geri kurdu ve veri
  akışı sürdü.
* Cihaz saati PC saatinden ~5 saat ileri (`RTC:2026-11-12 03:45` ↔ PC
  22:37). Terminal sekmesindeki **"Cihaz saatini ayarla"** düğmesi
  `AT+RTC=<PC saati>` gönderir.

### Wi-Fi kapalıyken BLE ölçüm akışı durur (2 Aralık 2026, ölçüldü)

Kullanıcı gözlemi: cihazda *Setting → Communication* altında yalnızca
Bluetooth açıkken BLE bağlantısı kuruluyor ama ölçüm gelmiyor; Bluetooth ve
WiFi birlikte açıkken çerçeveler BLE'den akıyor. Aynı cihazla
(`HWS1000P2026XXXXXXXX`, HW 2.11, FW `1.40_Mar 3 2022`), bağlantı hiç
kesilmeden, PC paneli bağlıyken ölçüldü:

| An | Cihazdan BLE'ye gelen | Ölçüm çerçevesi |
|---|---|---|
| WiFi açık (temel) | çerçeveler | 6 sn'de 6 (1 Hz, ~300 B) |
| 19:05:59 WiFi kapatıldı | yarım kalan son çerçeve, ardından cihazın kendi modül komutları `@HF!AT+BLE=on`, `@HF!AT+WIFI=DOWN` | **kesildi** |
| WiFi kapalı, ölçüm ekranında, ~3 dk | `AT+AutoSend=1` (6 kez) → yankı + `OK!`; `AT##Info` → tam yanıt (SN/HW/FW/RTC/OK!) | **0** |
| WiFi kapalı, ikinci kanal `fed6` (indicate) dinlendi | yalnızca komut yanıtlarının kopyası (`AT+AutoSend=1` / `OK!`) | **0** |
| 19:09:28 WiFi açıldı (panel hiçbir şey yapmadı) | `@HF!AT+WIFI=UP`, `@HF!AT+BLE=on` | ~1 sn sonra yeniden 1 Hz |

Sonuç: **cihaz kaynaklı** (firmware/modül davranışı). Cihazın işlemcisi WiFi
ve BLE'yi aynı High-Flying modülü üzerinden `@HF!AT+...` komutlarıyla yönetiyor;
WiFi kapatılınca otomatik gönderme (AutoSend) duruyor, oysa BLE bağlantısı iki
yönde çalışmaya devam ediyor ve komutlar kabul ediliyor. Kılavuz (Bölüm 5,
*Bluetooth wireless communication*) Bluetooth'tan çerçeve almak için WiFi şartı
koymuyor; bu firmware kılavuzla uyuşmuyor. Programın yapabileceği bir şey yok:
komut kümesinde tek ölçüm isteyen bir komut bulunmuyor (bkz. "USB çıkışı").
Pratik çözüm: cihazda WiFi açık kalmalıdır (bir ağa bağlanması gerekmez);
bunun pil tüketimini artırdığı bilinmelidir.

GATT tablosu (BlueZ'den okundu): `fec7` write-without-response (komut),
`fec8` read+notify (veri), `fed6` indicate (aynı akışın kopyası), `fed5`
write, ayrıca standart `2a05` (Service Changed).
