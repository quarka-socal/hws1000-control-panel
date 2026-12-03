# HWS1000 Control Panel — PC Sürümü (1.6)

ZOGLAB HWS1000 el tipi meteoroloji istasyonunun bilgisayar paneli; HWS1000
Android uygulamasıyla (`com.quarka.hws1000`) aynı arayüz biçimini ve aynı
sözcükleri kullanır. Sürüm numarası
Android'inkini izler.
**Kurulum gerektirmez**: tek bir dosyadır, çift tıklayınca çalışır, kendi
arayüzünü varsayılan tarayıcınızda açar. Ayarlar ve kayıtlar programın
yanındaki klasörde durur — klasörü bir USB belleğe kopyalayıp başka
bilgisayarda çalıştırabilirsiniz.

Program cihaza **yalnızca Bluetooth (BLE) ile** bağlanır. Nedeni ölçümdür:
HWS1000 (FW `1.40_Mar 3 2022`) ölçüm çerçevelerini yalnızca BLE bağlantısına
gönderiyor; USB'de AT komutları yanıt veriyor ama tek bir ölçüm çerçevesi
gelmiyor. Ayrıntılı ölçüm ve kanıtlar: [PROTOKOL.md](PROTOKOL.md) Bölüm 6.

Ölçüm mantığı Android sürümüyle aynıdır: **cihazdan gelen değerler olduğu
gibi gösterilir**; program hiçbir dönüşüm (birim çevirme, yuvarlama, ondalık
doldurma) yapmaz. Tek fark iyileştirme yönündedir: birim etiketi, cihazın
çerçevede bildirdiği birim kodlarından (`U_T`, `U_RH`, `U_P`, `U_S`, `U_I`)
okunur; Android sürümü etiketleri sabit yazar, yani cihazın birimi
değiştirilmişse orada yanlış etiket görünür.

---

## Çalıştırma

### Linux

```bash
./ZOGLAB-HWS1000-Panel
```

Çift tıklamayla çalıştırmak için yanındaki `.desktop` dosyasına sağ tıklayıp
**"Çalıştırmaya İzin Ver" / "Allow Launching"** deyin; sonra ona çift
tıklayın.

### Windows

`ZOGLAB-HWS1000-Panel.exe` dosyasına **çift tıklayın**. Arayüz varsayılan
tarayıcıda açılır, siyah konsol penceresi açılmaz.

> İlk açılışta Windows SmartScreen "bilinmeyen yayıncı" uyarısı verebilir
> (imzalı olmayan her program için verir): *Ek bilgi → Yine de çalıştır*.

### Ortak

* Program **yalnızca 127.0.0.1**'i dinler; dışarıdan erişilemez, ağa hiçbir
  şey göndermez.
* İkinci kez çalıştırırsanız yeni kopya açılmaz, var olan arayüz tarayıcıda
  açılır.
* Tarayıcı sekmesini kapatmak programı durdurmaz — **kayıt arka planda
  sürer**. Tümüyle durdurmak için bağlantı çekmecesindeki (sol üstteki ≡
  düğmesi) **"Programı Kapat"** düğmesi kullanılır; program onay ister,
  açık kayıtları kapatır ve durur (ya da terminalde Ctrl+C).

Komut satırı seçenekleri:

```
ZOGLAB-HWS1000-Panel                 arayüzü varsayılan tarayıcıda açar
ZOGLAB-HWS1000-Panel --tarayicisiz   tarayıcıyı açmaz, yalnızca adresi yazar
ZOGLAB-HWS1000-Panel --surum         sürüm bilgisi
```

---

## Arayüz

Biçim Android sürümüyle aynıdır:

* **Üst şerit** (tek satır, altında ince çizgi): solda **≡** bağlantı
  çekmecesini açar; ortada etkin olan her şeyin rozeti durur — **BLE**
  (bağlı yeşil, bağlanıyor sarı; bağlıyken yanında canlı sinyal çubukları),
  **KAYIT** ve **GNSS** (vurgu renginde;
  dokununca Kayıt ekranına götürür), bağlantı yoksa "Bağlantı yok". Saat
  yalnızca gerçekten ölçüm geldiyse yazılır. Sağdaki **⋮** menüsünde tema
  (Açık/Koyu), dil (Türkçe/English) ve **Hakkında** vardır.
* **Bağlantı çekmecesi**: yalnızca bağlantıyla ilgili kararlar (Bluetooth
  taraması ve bağlantı, otomatik yeniden bağlanma, akışın başlatılması,
  programı kapatma). Bağlantı yokken açık başlar, bağlantı koptuğunda
  kendiliğinden açılır, kurulunca kapanır.
* **Tema**: Açık ve Koyu (varsayılan koyu); sistem kipini izleyen üçüncü
  seçenek yoktur. Tüm renkler `web/stil.css` içindeki iki palettedir
  (Android `Color.kt` ile aynı değerler); grafik ve iz çizimi de renkleri
  oradan okur. Konsol her iki temada koyudur. Seçim sayfa boyanmadan önce
  uygulanır (`/tema.js`), açık temada açılışta koyu parlama olmaz.
* **Dil**: İngilizce (varsayılan) ve Türkçe. Metinlerin tamamı
  `web/metinler.js`'tedir; cihazdan gelen konsol satırları çevrilmez.
* **Açıklamalar**: uzun yardım metinleri ekranda sürekli durmaz, her biri
  **ⓘ Açıklama** satırının arkasındadır; tıklayınca açılır, yeniden
  tıklayınca kapanır.
* **Kalıcı seçimler**: tema, dil, grafikte seçili ölçü ve aralık, "Tüm
  cihazları göster" programın yanındaki `ayarlar.json`'a yazılır; program
  yeniden açıldığında aynı seçimlerle açılır.
* **Hakkında**: geliştirici (S.OCAL), sürüm (derlemede Android
  `versionName`'den yazılır), uyumlu cihaz yazılımı (HWS1000 FW 1.40), MIT
  lisansı özeti ve telif satırı.

---

## Bağlantı

Cihazda Bluetooth'un açık olduğundan emin olun (cihaz menüsü:
*Setting → Communication → Bluetooth ON*). BLE için eşleştirme gerekmez.

Sol üstteki **≡** düğmesi (ya da şeritteki BLE / "Bağlantı yok" rozeti)
bağlantı çekmecesini açar: **Cihaz Ara** taramayı başlatır (tarama sürerken
aynı düğme **Taramayı Durdur** der), listeden cihaz seçilip **Bağlan**'a
basılır. Cihaz adı `HWS...` ile başlamıyorsa **"Tüm cihazları göster"**
işaretlenir. Listede her cihazın yanında **sinyal çubukları** ve dBm değeri
durur (taramada alınan sinyal: −60 ve üstü çok güçlü, −70'e kadar güçlü,
−80'e kadar orta, −90'a kadar zayıf, altı çok zayıf).

### Sinyal gücü (bağlıyken)

Bağlı cihazın sinyali Android sürümündeki gibi canlı gösterilir: şeritteki
BLE rozetinin yanında çubuklar, çekmecede "−63 dBm · Güçlü" ve uzaklığı
kabaca anlatan cümle ("Cihaz yakın.", "Cihaz uzak; bağlantı kopabilir." …),
panelin *Cihaz* listesinde **Sinyal** satırı. Kademe ve renkler Android ile
aynıdır; metre yazılmaz (duvar, araç gövdesi, insan vücudu sinyali 10–20 dB
zayıflatır).

* Cihaz bağlıyken reklam yayını yapmaz (ölçüldü), bu yüzden taramadaki
  değer bağlı cihaz için tazelenmez. Değer **bağlantının kendisinden**
  okunur: Linux'ta iki saniyede bir Bluetooth denetleyicisine HCI *Read RSSI*
  komutu yazılır (Android'in `readRemoteRssi` çağrısıyla aynı komut). Root
  gerekmez; çekirdek bu salt okunur komuta her kullanıcının erişmesine izin
  verir. Okuma bağlantıyı ve akışı etkilemez (ölçüldü: ~3 ms).
* Tek okuma birkaç dB oynadığı için son okumaların ortalaması gösterilir
  (Android ile aynı: her okumada ortalama = (ortalama + yeni) / 2). Yeni
  bağlantıda ortalama baştan başlar; ilk okumaya kadar "ölçülüyor…" yazar.
* **Windows** bağlı cihazın sinyal gücünü bildiren bir arayüz sunmaz; orada
  "Bu sistem bağlı cihazın sinyal gücünü bildirmiyor." yazar. Taramadaki
  çubuklar Windows'ta da görünür.

Son bağlanılan cihaz ayarlara yazılır: program kapanıp açıldığında ona
kendiliğinden geri döner.

Program cihazın GATT tablosunu bağlandıktan sonra okur ve veri kanalını
kendisi seçer; seçtiği servis/karakteristik Terminal sekmesindeki konsola
yazılır. (Elimizdeki cihaz Telink tipi `fee7`/`fec8`/`fec7` kullanıyor; Android
uygulaması yalnızca `ffe0`/`ffe1` aradığı için o cihazda çöküyor —
bkz. [PROTOKOL.md](PROTOKOL.md) Bölüm 5.)

### Bağlantı dayanıklılığı

Program bağlantıyı "kur ve umut et" mantığıyla bırakmaz; şunları kendisi yapar:

* **Akışı başlatır.** Cihaz yeni bir oturumda ölçüm akışını kendiliğinden
  sürdürmüyor: bağlantı kurulur, komutlara yanıt verir, ama çerçeve
  göndermez. Bu yüzden program her bağlantıdan sonra `AT+AutoSend=<aralık>`
  yazar. (Bağlantı çekmecesindeki *"Bağlanınca ölçüm akışını başlat"*
  anahtarıyla kapatılabilir.)
* **Veriyi gözler.** Bağlantı ayakta olduğu hâlde ölçüm çerçevesi gelmiyorsa
  komutu yeniden yazar ve konsola not eder. Üç denemede de çerçeve gelmezse
  boşa komut yazmayı bırakır (cihaz uykuda ya da ölçüm ekranının dışında
  olabilir).
* **Ölü bağlantıyı yakalar.** BLE bağlantısı bazen işletim sistemi tarafında
  düşer ama kütüphaneye haber gelmez; program "bağlı" görünür, veri gelmez.
  Panel bunu 10 saniyede bir yan etkisiz bir yoklamayla (karakteristik MTU
  özelliği) ve her yazma hatasında saptar, bağlantıyı kopuk sayar ve yeniden
  kurar. Ölçüldü: dışarıdan koparıldığında 4 saniyede fark edip ~8 saniyede
  geri bağlanıyor ve akış sürüyor.
* **Yarım çerçeveyi atar.** Bağlantı kopup geri geldiğinde ya da iki veri
  parçası arasında 3 saniyeden uzun boşluk olduğunda tampondaki yarım
  çerçeve silinir; eski veri yenisine karışmaz.
* **Durumu anında gösterir.** "Bağlan"/"Bağlantıyı Kes" düğmesine
  basıldığında arayüz beklemeden *bağlanıyor/kesiliyor* durumuna geçer ve
  düğme kilitlenir; sunucu durumu geldiğinde yerine oturur.

---

## Ekranlar

**Panel** — Tüm ölçümler kutu kutu: sıcaklık, bağıl nem, çiy noktası, mutlak
nem (su buharı), hava basıncı, rüzgâr hızı/yönü, ışık, morötesi, kızılötesi
sıcaklık, pusula, yükseklik, pil. Cihazın göndermediği alan `---` görünür
(donanım/yazılım sürümüne göre bazı alanlar hiç gelmez; elimizdeki cihazda
`RAIN` ve GPS alanları gelmiyor). Altta cihaz kimliği, cihaz saati, konum
bilgileri ve **son çerçevenin ham metni** durur.

**Grafik** — Altındaki iki seçim kutusuyla bir ölçü ve aralık (son 15
dakika / son 60 dakika / tümü) seçilir; altta en düşük, en yüksek, ortalama
ve ölçüm sayısı durur. Android'deki grafikle aynı kurallar:
* Yalnızca kesintisiz ölçüm dizileri birleştirilir. Bağlantı koptuğunda, iki
  ölçüm arası süre beklenen gönderme aralığının üç katını (en az 20 sn)
  aştığında ya da değer sayı olarak okunamadığında çizgi bölünür; ölçüm
  gelmeyen süre taranır ve genişse "veri yok" yazar, çizgi uçları noktayla
  işaretlenir.
* Zaman ekseni şimdiki âna kadar uzar: akış durduğunda son ölçümden sonraki
  boşluk da görünür.
* Eksen adımı yazılan değerin çözünürlüğünden küçük değildir (tam sayılarda
  en az 1, ondalıklılarda en az 0,1); aynı etiket üst üste yazılmaz.
* Fare grafiğin üzerindeyken en yakın ölçümün değeri **cihazın yazdığı
  biçimde** ("51.70", "51.7" değil), saati ve tarihiyle bir balonda görünür;
  boşlukta balon "veri yok" der.
Grafik yalnızca sayısal kopyayı kullanır; panelde ve kayıtta değer cihazın
yazdığı metindir.

**Kayıt** — İki ayrı kayıt vardır; biri diğerini etkilemez, ikisi aynı anda
açık olabilir:
* **Ölçüm kaydı (tüm alanlar)** — her çerçeveyi (ya da seçtiğiniz aralıkta
  birini) tüm alanlarıyla yazar.
* **GNSS kaydı (saniyede bir, yalnızca konum)** — yalnızca konum alanlarını
  saniyede bir yazar.

Sayfa ayrıca kayıt aralığını ayarlar, oturum dosyalarını listeler ve
indirir.

**Terminal** — Cihazla konuşma penceresi: gelen her satır ve gönderilen her
komut burada görünür. Hazır düğmeler: *Cihaz bilgisi* (`AT##Info`), *Cihaz
saatini ayarla* (`AT+RTC=...`), *Gönderme aralığı* (`AT+AutoSend=<saniye>`).
Alttaki satıra elle AT komutu da yazabilirsiniz. Cihazın tanıdığı komutlar
yalnızca bu üçüdür (büyük/küçük harfe duyarlı).

---

## Kayıt dosyaları

Kayıtlar programın yanındaki `kayitlar` klasörüne yazılır:

| Dosya | İçerik |
|---|---|
| `hws1000_YYYYAAGG_SSDDss.csv` | ölçüm tablosu (Excel/LibreOffice ile açılır) |
| `hws1000_YYYYAAGG_SSDDss_ham.txt` | cihazdan gelen bütün satırlar, saat damgalı |
| `gnss_YYYYAAGG_SSDDss.csv` | GNSS izi: saniyede bir konum satırı |

Her iki CSV'nin son kolonu **`diger_alanlar`**: cihaz, kılavuzda sayılmayan bir
alan gönderirse (adı bu programda tanımlı olmayan her anahtar) o alan
`ANAHTAR=değer` biçiminde bu kolona yazılır. Böylece bilmediğimiz bir alan
kayıtta kaybolmaz; panelin "Cihaz" bölümünde de "(cihazın ek alanı)" etiketiyle
görünür ve ilk geldiği anda konsola not düşer.

CSV kolonları sabittir: `tarih_saat, kaynak, cihaz_id` ve ardından ölçüm
alanları (`T, RH, CDP, HUMI, AP, WS, WD, LIGHT, UV, IRT, MAG, ALT, RAIN,
BAT, BATV, HQNH, HQFE, LATI, LONGI, RTC`). Gelmeyen alan **boş** kalır;
böylece oturum ortasında cihaz bir alanı göndermeyi bırakırsa kolonlar
kaymaz. Hücrelerdeki sayılar cihazın yazdığı metindir — `10.40`, `10.4`
olarak kısaltılmaz.

**Gece boyu kayıt:** her ölçüm geldiği anda yazılır ve dosya hemen boşaltılır.
Program (ya da bilgisayar) beklenmedik şekilde kapanırsa o ana kadarki veri
dosyada kalır; program yeniden açıldığında **yarım kalan kayıt aynı dosyadan
sürer** (yeni dosya açılmaz).

**Kayıt aralığı** (Kayıt sekmesi): `0` ise gelen her çerçeve yazılır. Örneğin
`60` yazarsanız dakikada bir satır yazılır — panel ve grafik yine her
çerçeveyle tazelenir. Bu ayar yalnızca **ölçüm kaydını** etkiler.

### GNSS kaydı (saniyede bir)

Kayıt sekmesindeki ikinci blok. Ölçüm kaydından bağımsızdır: ayrı dosyaya
yazar, ayrı açılıp kapanır, ikisi aynı anda çalışabilir.

Kolonlar:

```
tarih_saat,cihaz_id,enlem,boylam,yukseklik,cihaz_saati,cerceve_yasi_sn
2026-11-12 18:04:09,HWS1000P2026XXXXXXXX,,,86.8,2026-11-12 23:12:40,0.1
```

* **Dosyada yalnızca gerçek fix satırları vardır.** Cihaz uyduları
  görmediğinde `LATI`/`LONGI` alanlarını hiç göndermez (ölçüldü) ya da bazı
  sürümlerde `0.000000` gönderir (kılavuzdaki örnek çerçeve); her iki durumda
  da **satır yazılmaz**, ize boşluk bırakılır.
* `bosluk_sn` — o satırla bir önceki satır arasında geçen süre. Kesintisiz
  kayıtta `1.0`; **1'den büyük her değer orada konum olmadığını** gösterir
  (uydu kaybı ya da bağlantı kesintisi). Excel'de `bosluk_sn > 1` filtresi
  doğrudan kesintileri listeler. İlk satırda boştur.
* `enlem` / `boylam` — cihazın `LATI` / `LONGI` alanları, geldiği gibi.
  Kılavuzun çerçeve belgesinde (Bölüm 5) **GNSS olarak tanımlı tek veri bu
  ikisidir**. Cihazın kendi ekranında bunların yanında hız (knots), yön
  (*Course*) ve uydu sayıları (*In Total / Available*) ile GPS/BDS/GLONASS
  yıldız haritası da vardır (kılavuz s. 23); bu değerlerin çerçeveye girip
  girmediği belgelenmemiştir. Cihaz bunlardan birini gönderirse program onu
  **otomatik olarak** `diger_alanlar` kolonuna yazar ve panelde gösterir —
  isim uydurulmaz, geldiği gibi saklanır.
  **Kılavuza göre bu alanlar ancak cihazda GPS açıkken ve konum geçerliyken
  gelir** (cihaz menüsü: *Setting → Communication → GPS ON*). Konum
  gelmiyorsa kayıt yine çalışır, bu iki hücre boş kalır; panel de "Cihazın
  konumu: gelmiyor" uyarısını gösterir.
* `yukseklik` — cihazın `ALT` alanı. Dikkat: bu, cihazın **barometrik**
  yüksekliğidir, GNSS yüksekliği değildir.
* `cihaz_saati` — cihazın kendi saati (`RTC`).
* Kesintiyi **zaman etiketinden** de görebilirsiniz: satırlar saniyelik
  olduğu için `tarih_saat` dizisindeki her atlama bir boşluktur. Panel bunu
  hazır hesaplar: Kayıt sekmesinde "Konum boşluğu" (adet + en uzun),
  **İz** sayfasında ayrıca toplam boşluk süresi. Konsolda da her geçiş
  saat damgasıyla yazılır: *"cihaz konum göndermiyor (uydu görünmüyor)"* ve
  *"konum geri geldi … N saniyelik boşluktan sonra"*.
* Cihaz açıkken ama fix yokken ne olduğunu görmek isterseniz **ölçüm kaydına**
  (`hws1000_*.csv`) bakın: orada her çerçeve yazılır, `LATI`/`LONGI` hücreleri
  boş kalır. Yani "cihaz çalışıyordu ama uydu yoktu" ile "cihaz/bağlantı
  yoktu" ayrımı bu iki dosya karşılaştırılarak kesin yapılır.
* `diger_alanlar` — cihazın tanımsız ek alanları (varsa), `ANAHTAR=değer`
  biçiminde; yoksa boş. GNSS kaydı açıkken panelde "Cihazın ek alanları"
  satırı hangi alanların geldiğini gösterir.
* `cerceve_yasi_sn` — satırın hangi tazelikte veriye dayandığı. Satırlar sabit
  bir saniye aralığıyla yazılır; cihaz o saniye içinde yeni çerçeve
  göndermediyse en son çerçeve kullanılır ve bu alan bunu açıkça gösterir.
  **1.0'dan küçük yaş, o saniyeye ait taze veri demektir.**

### İz, GPX ve GeoJSON

Kayıt sekmesindeki oturum listesinde her dosyanın yanında üç düğme vardır:

* **İz** — izi panelde açar: döşemesiz bir çizim (başlangıç yeşil, bitiş
  kırmızı, ölçek çubuğu), nokta sayısı, süre, yol uzunluğu, ortalama/en yüksek
  hız ve barometrik yükseklik aralığı. **Hiçbir konum verisi makineden
  çıkmaz** — harita döşemesi indirilmez.
* **GPX** — GPX 1.1 dosyası indirir (`<trkpt lat lon><ele><time>`). Sokak
  zemini üzerinde görmek için bu dosyayı bir görüntüleyicide açın:
  [gpx.studio](https://gpx.studio), Google Earth, QGIS, GPXSee.
* **GeoJSON** — tek `LineString`; birçok araç ve kütüphane doğrudan okur
  (nokta zamanları `coordTimes` alanında).

Kaynak olarak hem `gnss_*.csv` hem ölçüm kaydı (`hws1000_*.csv`, konum
kolonları onda da var) kullanılabilir.

Dönüştürmede bilinmesi gerekenler:

* Cihaz konumu `N41.008240` / `E28.978359` biçiminde (yarımküre harfi +
  ondalık derece) gönderir; dönüştürücü bunu işaretli ondalık dereceye
  çevirir (`S`/`W` → negatif).
* **Zaman damgası bilgisayar saatinden UTC'ye** çevrilir. Cihazın kendi saati
  (RTC) elle ayarlanmadıkça sapmış olabilir (ölçüldü: +5 saat). Oturum öncesi
  Terminal sekmesindeki **"Cihaz saatini ayarla"** düğmesine basmak iyi bir
  alışkanlıktır.
* **`<ele>` barometrik yüksekliktir** (cihazın `ALT` alanı), GNSS yüksekliği
  değildir; hava basıncıyla gezinir.
* **Hız cihazdan gelmez**, ardışık noktalardan hesaplanır. GNSS gezinmesinin
  hızı şişirmemesi için en yüksek hız hesabına yalnızca 1 metreden büyük yer
  değişimleri katılır.
* Cihaz hız, yön, uydu sayısı, HDOP ve fix kalitesi **göndermez** (fix
  varken de ölçüldü); bu yüzden GPX'te doğruluk/uydu üstverisi yoktur.

**Gönderme aralığı:** saniyelik kaydın gerçek veriye dayanması için cihazın da
saniyede bir göndermesi gerekir. Bu yüzden GNSS kaydı açılırken program cihaza
`AT+AutoSend=1` yazar; kayıt durdurulunca sizin ayarınıza geri döner. Kayıt
açıkken gönderme aralığını değiştirirseniz değer saklanır ama cihaz 1 saniyede
kalır (durum konsola yazılır).

Ölçüldü: cihaz `AT+AutoSend=1` ile tam 1 Hz gönderiyor, dosyaya saniyede bir
satır düşüyor ve her satırın cihaz saati bir saniye ilerliyor.

---

## Sorun giderme

| Belirti | Sebep / çözüm |
|---|---|
| "Bu bilgisayarda Bluetooth kullanılamıyor." | Adaptör yok ya da açılamadı; nedeni çekmecedeki "Son hata" satırında yazar. Linux'ta `bluetoothctl show` ile denetlenir. |
| "Bluetooth kapalı. Tarama ve bağlantı için açılması gereklidir." | Bilgisayarın Bluetooth'u kapalı (Linux'ta `rfkill list bluetooth` "Soft blocked: yes" der). Sistem ayarlarından açılır. |
| Tarama boş dönüyor | Cihaz kapalı/uzak olabilir; cihazın Bluetooth'u menüden kapatılmış olabilir (*Setting → Communication → Bluetooth ON*). |
| "GATT servisleri okunamadı" | Cihaz başka bir cihaza (telefona) bağlı olabilir — BLE'de aynı anda tek bağlantı olur. Sürerse: `bluetoothctl remove <cihaz adresi>` ile eşleşme önbelleğini temizleyip yeniden tarayın. |
| "Cihazda bildirim gönderebilen bir karakteristik bulunamadı" | Bağlanılan cihaz HWS1000 değil; doğru cihazı seçin. |
| "Cihazın WiFi'si kapatıldı…" | Cihazın bu yazılım sürümü (FW 1.40) WiFi kapalıyken ölçüm göndermez (ölçüldü, bkz. [PROTOKOL.md](PROTOKOL.md) sonu). Cihazda *Setting → Communication → WiFi* açılınca akış kendiliğinden döner; bir ağa bağlanması gerekmez. Sorun programdan değil cihazdandır. |
| Bağlı, ölçüm gelmiyor | Önce cihazda WiFi'nin açık olduğuna bakılır (yukarıdaki satır; WiFi bağlanmadan önce kapatıldıysa cihaz bunu bildirmez, uyarı bu nedeni olası neden olarak yazar). Program akışı kendiliğinden yeniden başlatır; panelde uyarı ve tek tuşla "Akışı başlat" düğmesi çıkar. Sürerse cihaz uykuda ya da ölçüm ekranının dışında olabilir. |
| Çekmecedeki özette "… B alındı" artıyor ama çerçeve sayısı artmıyor | Gelen veri ölçüm çerçevesi değil (komut yanıtı). Terminal sekmesinde ham satırlar görünür. |
| Panelde hep `---` | Cihaz o ölçüyü göndermiyor; "Son çerçeve" satırından hangi alanların geldiğini görebilirsiniz. |
| GNSS dosyasında satır yok / seyrek | Cihaz o sürede uyduları görmüyordu; yalnızca gerçek fix satırları yazılır. Kesintiler `bosluk_sn > 1` ile bulunur, konsolda da saatiyle yazar. *Setting → Communication → GPS ON* ve açık alan gerekir. |
| Cihaz içindeki kaydı indirmek | Bu firmware'de BLE/USB üzerinden mümkün değil; cihazın komut kümesinde kayıt okuma komutu yok. Kılavuzun gösterdiği yol cihazın kendi WiFi web arayüzüdür (SSID = seri numarası, `http://10.10.100.254`, admin/admin → *Data Logging and data derive*). |

---

## Yeniden derleme

Go 1.26+ ile:

```bash
./yap.sh
```

Linux ve Windows için tek dosyalık çıktılar `cikti/` klasörüne yazılır
(arayüz dosyaları ikilinin içine gömülür, kurulum/çalışma zamanı gerekmez).
Betik sürüm numarasını `../android/app/build.gradle.kts` içindeki
`versionName`'den okuyup programa yazar, derlemeden önce `go vet` ve
`go test` çalıştırır. `cikti/linux` içindeki `ayarlar.json` ve `kayitlar/`
derlemeden etkilenmez.

Kaynak dosyalar: `main.go` (açılış, tek kopya, tarayıcı), `ble.go` (BLE
taşıyıcısı), `cerceve.go` (çerçeve çözümleyici + testler), `alanlar.go`
(ölçüm alanları ve birimler), `merkez.go` (durum, geçmiş, bekçi, yayın),
`kopukluk.go` (grafikteki kopukluk kuralı, Android `Kopukluk.kt` ile aynı),
`sinyal.go` + `sinyal_linux.go` / `sinyal_diger.go` (bağlı cihazın sinyal gücü),
`wifi.go` (cihazın WiFi bildirimi; WiFi kapalıyken ölçüm gelmez),
`kayit.go` (ölçüm CSV kaydı), `gnss.go` (saniyelik GNSS kaydı), `iz.go`
(iz, GPX, GeoJSON), `ayarlar.go` (tek kilitli ayarlar), `sunucu.go` +
`web/` (arayüz: `index.html`, `stil.css` renkler, `metinler.js` TR/EN
metinler, `uygulama.js` ekranlar, `grafik.js` grafik, `hatalar.js` teknik
iletilerin eşlenmesi).

Denetimler:

```bash
gofmt -l .                                 # çıktı boş olmalı
go vet ./...
go test -race ./...                        # yük altında yarış testi dahil
python3 -I araclar/arayuz_denetimi.py      # metin anahtarları, gömülü metin, sabit renk
```

Cihaz olmadan arayüzü denemek için program `--deneme` ile açılır; bu
durumda `POST /api/deneme` ucu çalışır: `{"ham": "<çerçeve>"}` çerçeveyi BLE
bildirimi gibi 20 baytlık parçalarla verir, `{"bagli": true|false}` bağlı
görünümünü açar/kapatır, `{"hedefler": [...]}` tarama listesini (sinyal
çubukları) doldurur, `{"rssi": -67}` bağlı bağlantının sinyal okumasını,
`{"sinyalOkunamiyor": true}` sistemin sinyali bildirmediği durumu
canlandırır. Bu uç normal çalıştırmada yoktur.

---

## Sürüm geçmişi (PC)

* **1.6** — PC'de değişiklik yok; sürüm numarası Android'i izler (Android'de
  arka plan ayarları markadan bağımsız anlatıldı).

* **1.5** — Cihazın bu yazılım sürümü WiFi kapalıyken ölçüm göndermediği için
  (ölçüldü) panel bunu söyler: cihaz `@HF!AT+WIFI=DOWN` bildirince uyarı hemen
  ve kesin dille çıkar, `…=UP` ya da ilk çerçeve gelince kalkar; ölçüm
  gelmeyince genel uyarı WiFi koşulunu olası neden olarak yazar (`wifi.go`).

* **1.4** — Arayüz Android 1.4 biçimine
  getirildi: tek satırlık üst şerit ve ⋮ menüsü, bağlantı çekmecesi
  (koptuğunda kendiliğinden açılır), Açık/Koyu tema, Türkçe/İngilizce
  (varsayılan İngilizce), gizlenebilir açıklamalar, Hakkında penceresi,
  kopukluğu gösteren grafik ve değer balonu, tarama listesinde sinyal
  çubukları, bağlı cihazın canlı sinyal gücü ve uzaklık kademesi (Linux:
  HCI Read RSSI, iki saniyede bir; Windows bildirmez), kalıcı seçimler,
  uygulama içi kapatma onayı. Pencere ve
  kısayol adı "HWS1000 Control Panel". BLE protokolü, çerçeve çözümleme,
  değer gösterimi, kayıt dosyası biçimi ve GNSS/iz davranışı değişmedi.
