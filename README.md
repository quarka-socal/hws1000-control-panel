# HWS1000 Control Panel

ZOGLAB HWS1000 el tipi meteoroloji istasyonu için Bluetooth Low Energy (BLE)
üzerinden çalışan, açık kaynaklı Android ve masaüstü (Linux, Windows) kontrol
paneli.

*Open-source Android and desktop (Linux, Windows) control panel for the ZOGLAB
HWS1000 handheld weather station, working over Bluetooth Low Energy (BLE).
English below.*

> **Önemli açıklama.** Bu proje bağımsız bir açık kaynak çalışmasıdır. ZOGLAB
> ile herhangi bir ticari ilişkisi, ortaklığı, sponsorluğu veya onayı
> bulunmamaktadır; ZOGLAB tarafından geliştirilmemiş, denetlenmemiş ve
> desteklenmemektedir. ZOGLAB ve HWS1000 adları ilgili hak sahiplerine aittir
> ve bu depoda yalnızca uyumluluğu belirtmek amacıyla kullanılmaktadır.
>
> **Disclaimer.** This is an independent open-source project. It has no
> commercial relationship, partnership, sponsorship or endorsement with
> ZOGLAB, and it is not developed, reviewed or supported by ZOGLAB. The names
> ZOGLAB and HWS1000 belong to their respective owners and are used in this
> repository solely to indicate compatibility.

---

## Türkçe

### Genel bakış

Proje iki uygulamadan oluşur. Her ikisi de cihaza yalnızca Bluetooth (BLE)
üzerinden bağlanır, aynı arayüz biçimini ve aynı metinleri kullanır; kayıt
dosyalarının adları ve sütunları iki uygulamada aynıdır.

| Klasör | İçerik |
|---|---|
| `android/` | Android uygulaması (Kotlin, Jetpack Compose), Android 12 ve üstü |
| `pc/` | Masaüstü uygulaması (Go ve yerel web arayüzü), Linux ve Windows |

Başlıca özellikler:

* Ölçüm değerleri cihazdan geldiği biçimde gösterilir; birim çevirisi veya
  yuvarlama yapılmaz. Birim etiketleri cihazın bildirdiği birim kodlarına
  göre yazılır.
* Grafikte kesintisiz ölçüm dizileri birleştirilir; bağlantı kopması ve uzun
  sessizlikler çizgiyi böler ve ölçüm gelmeyen süreler işaretlenir.
* Ölçüm kaydı (tüm alanlar, CSV ve ham kayıt) ile saniyelik GNSS kaydı;
  konum izi, GPX ve GeoJSON çıktısı. Kayıt, uygulama beklenmedik biçimde
  kapandığında aynı dosyadan sürdürülür.
* Cihaz komutları için terminal (`AT##Info`, `AT+RTC=`, `AT+AutoSend=`).
* Bağlı cihazın sinyal gücü ve kabaca uzaklık kademesi (Android; masaüstünde
  Linux).
* Türkçe ve İngilizce arayüz (varsayılan İngilizce), açık ve koyu tema.

### Uyumluluk ve bilinen cihaz davranışları

* Denenen cihaz: HWS1000, donanım 2.11, yazılım `1.40_Mar 3 2022`.
* Cihazın bu yazılım sürümü **WiFi kapalıyken ölçüm göndermez**: BLE
  bağlantısı kurulur ve komutlar yanıtlanır, ancak ölçüm çerçevesi gelmez.
  Ölçüm için cihazda *Setting → Communication → WiFi* açık olmalıdır; bir
  ağa bağlanması gerekmez. Uygulamalar bu durumu ekranda belirtir.
* Ölçüm akışı USB bağlantısından gelmez; USB yalnızca komutlara yanıt verir.
* Cihaz aynı anda tek bir BLE bağlantısı kabul eder.

Ölçümler ve protokol ayrıntıları `pc/PROTOKOL.md` dosyasındadır.

### Kurulum

Hazır dosyalar GitHub'daki **Releases** bölümünde yayımlanır:

* **Android:** `.apk` dosyası telefona indirilip kurulur. APK, geliştirme
  (debug) anahtarıyla imzalanmıştır; aynı anahtarla imzalanmış önceki
  sürümlerin üzerine kayıtlar silinmeden kurulur.
* **Linux (amd64):** arşiv açılır ve `ZOGLAB-HWS1000-Panel` çalıştırılır;
  arayüz varsayılan tarayıcıda açılır. Bağlı cihazın sinyal gücü okunur.
* **Windows (amd64):** arşiv açılır ve `ZOGLAB-HWS1000-Panel.exe`
  çalıştırılır. İmzasız programlar için Windows SmartScreen uyarı
  verebilir.

Masaüstü uygulaması kurulum gerektirmez; ayarlar ve kayıtlar programın
yanındaki klasörde tutulur. Ayrıntılı kullanım bilgisi `pc/OKUBENI.md` ve
`android/OKUBENI.md` dosyalarındadır.

### Kaynaktan derleme

* **Android:** JDK 17 veya üstü ve Android SDK gerekir.
  `cd android && ./gradlew :app:assembleRelease :app:testDebugUnitTest`
* **Masaüstü:** Go 1.26 veya üstü gerekir. `cd pc && ./yap.sh`
  (Linux ve Windows çıktıları `pc/cikti/` klasörüne yazılır; derlemeden önce
  `go vet` ve testler çalıştırılır).

Kod yorumlarında geçen "ARAYUZ_YONERGESI" ve "Android planı" ifadeleri,
geliştirme sırasında kullanılan iç belgelere atıftır; bu belgeler depoya dahil
değildir.

### Gizlilik

Uygulamalar internete veri göndermez. Masaüstü uygulaması yalnızca
`127.0.0.1` adresini dinler; konum izi harita döşemesi kullanılmadan çizilir.
Ölçüm ve konum kayıtları yalnızca kullanıcının cihazında tutulur.

### Lisans

Bu yazılım [MIT Lisansı](LICENSE) ile sunulmaktadır. Yazılım, açık veya zımni
hiçbir garanti verilmeksizin "olduğu gibi" sağlanır; kullanımından doğan
sorumluluk kullanıcıya aittir.

Telif hakkı © 2026 S.OCAL

---

## English

### Overview

The project consists of two applications. Both connect to the device only over
Bluetooth (BLE), share the same interface layout and wording, and write
recording files with identical names and columns.

| Folder | Contents |
|---|---|
| `android/` | Android application (Kotlin, Jetpack Compose), Android 12 or later |
| `pc/` | Desktop application (Go with a local web interface), Linux and Windows |

Main features:

* Measurement values are shown exactly as the device sends them, without unit
  conversion or rounding; unit labels follow the unit codes reported by the
  device.
* The chart joins only uninterrupted runs of measurements; link drops and long
  silences break the line, and periods without measurements are marked.
* Measurement logging (all fields, CSV and raw log) and a once-per-second GNSS
  log; position track with GPX and GeoJSON export. Recording resumes in the
  same file after an unexpected shutdown.
* Terminal for device commands (`AT##Info`, `AT+RTC=`, `AT+AutoSend=`).
* Signal strength of the connected device with a rough distance level
  (Android; on the desktop, Linux).
* Turkish and English interface (English by default), light and dark themes.

### Compatibility and known device behaviour

* Tested device: HWS1000, hardware 2.11, firmware `1.40_Mar 3 2022`.
* This firmware **sends no measurements while WiFi is off**: the BLE link is
  established and commands are answered, but no measurement frames arrive.
  WiFi must be on in *Setting → Communication → WiFi* on the device; it does
  not need to join a network. Both applications report this condition.
* The measurement stream is not available over USB; USB answers commands only.
* The device accepts a single BLE connection at a time.

Measurements and protocol details are documented in `pc/PROTOKOL.md`
(Turkish).

### Installation

Ready-made files are published in the **Releases** section on GitHub:

* **Android:** download and install the `.apk` file. The APK is signed with a
  development (debug) key and installs over earlier builds signed with the
  same key without deleting recordings.
* **Linux (amd64):** extract the archive and run `ZOGLAB-HWS1000-Panel`; the
  interface opens in the default browser. The signal strength of the
  connected device is read.
* **Windows (amd64):** extract the archive and run `ZOGLAB-HWS1000-Panel.exe`.
  Windows SmartScreen may warn about unsigned programs.

The desktop application needs no installation; settings and recordings are
kept in the folder next to the program. Detailed usage notes are in
`pc/OKUBENI.md` and `android/OKUBENI.md` (Turkish).

### Building from source

* **Android:** requires JDK 17 or later and the Android SDK.
  `cd android && ./gradlew :app:assembleRelease :app:testDebugUnitTest`
* **Desktop:** requires Go 1.26 or later. `cd pc && ./yap.sh`
  (Linux and Windows outputs are written to `pc/cikti/`; `go vet` and the tests
  run before the build).

References to "ARAYUZ_YONERGESI" and the "Android plan" in code comments refer
to internal documents used during development; they are not part of this
repository.

### Privacy

The applications send no data to the internet. The desktop application
listens on `127.0.0.1` only, and the position track is drawn without map
tiles. Measurement and position recordings are kept on the user's device only.

### Licence

This software is provided under the [MIT Licence](LICENSE), "as is", without
warranty of any kind, express or implied; the user bears the responsibility
arising from its use.

Copyright © 2026 S.OCAL
