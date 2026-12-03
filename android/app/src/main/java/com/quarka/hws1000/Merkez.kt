package com.quarka.hws1000

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import com.quarka.hws1000.ble.BagDurum
import com.quarka.hws1000.ble.BleEngel
import com.quarka.hws1000.ble.BleHedef
import com.quarka.hws1000.ble.BleTasiyici
import com.quarka.hws1000.iz.Iz
import com.quarka.hws1000.iz.IzHatasi
import com.quarka.hws1000.iz.izOku
import com.quarka.hws1000.kayit.GnssKaydi
import com.quarka.hws1000.kayit.OlcumKaydi
import com.quarka.hws1000.kayit.OturumDosyasi
import com.quarka.hws1000.veri.ALANLAR
import com.quarka.hws1000.veri.AlanBilgi
import com.quarka.hws1000.veri.Cozumleyici
import com.quarka.hws1000.veri.EkAlan
import com.quarka.hws1000.veri.KopuklukIzleyici
import com.quarka.hws1000.veri.Olcum
import com.quarka.hws1000.veri.alanListesi
import com.quarka.hws1000.veri.ekAlanlar
import com.quarka.hws1000.veri.konumMetni
import com.quarka.hws1000.veri.konumVar
import com.quarka.hws1000.veri.saatMetni
import com.quarka.hws1000.veri.tarihSaat
import com.quarka.hws1000.veri.wifiBildirimi
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Konsol satiri; her satir telefon saatiyle damgalanir. */
data class GunlukSatiri(val saat: String, val metin: String, val gonderilen: Boolean = false)

data class BaglantiOzeti(
    val durum: BagDurum = BagDurum.KOPUK,
    val istenen: Boolean = false,
    val hata: String = "",
    val taraniyor: Boolean = false,
    val hedefler: List<BleHedef> = emptyList(),
    val adres: String = "",
    val ad: String = "",
    /** null: Bluetooth kullanilabilir; degilse nedeni (metni arayuz dile gore secer). */
    val engel: BleEngel? = null,
    /** Baglanti kurulali kac saniye oldu (-1: bagli degil). */
    val bagliSn: Int = -1,
    /** Bagli baglantinin sinyal gucu (dBm, ortalama); bagli degilken null. */
    val sinyal: Int? = null,
)

data class KayitOzeti(
    val acik: Boolean = false,
    val ad: String = "",
    val satir: Int = 0,
    val hamSatir: Int = 0,
    val hata: String = "",
)

data class GnssOzeti(
    val acik: Boolean = false,
    val ad: String = "",
    val satir: Int = 0,
    val hata: String = "",
    val konumVar: Boolean = false,
    val sonKonum: String = "",
    val konumsuzSn: Int = 0,
    val bosluk: Int = 0,
    val enUzunBosluk: Double = 0.0,
)

data class AyarOzeti(
    val otoBaglan: Boolean = true,
    val kayitAraligi: Int = 0,
    val gondermeAraligi: Int = 2,
    val etkinGondermeAraligi: Int = 2,
    val akisKendiliginden: Boolean = true,
    val bootSurdur: Boolean = false,
)

/** Arayuze giden anlik durum (PC: DurumOzeti). Saniyede bir ve her cercevede yenilenir. */
data class DurumOzeti(
    val saat: String = "",
    val ble: BaglantiOzeti = BaglantiOzeti(),
    val son: Olcum? = null,
    val alanlar: List<AlanBilgi> = alanListesi(null),
    val kayit: KayitOzeti = KayitOzeti(),
    val gnss: GnssOzeti = GnssOzeti(),
    val ek: List<EkAlan> = emptyList(),
    val cihazId: String = "",
    val cihazSaati: String = "",
    val cerceveSay: Int = 0,
    val baytBle: Long = 0,
    /** Son bayttan bu yana saniye (-1: hic). */
    val veriYasBle: Int = -1,
    /** Son cerceveden bu yana saniye (-1: hic). */
    val sonYas: Int = -1,
    val ayar: AyarOzeti = AyarOzeti(),
    /** Grafikte kopukluk sayilan sessizlik (ms): son olcumden sonraki bos sure buna gore taranir. */
    val kopuklukEsigiMs: Long = KopuklukIzleyici.EN_KISA_ESIK_MS,
    /**
     * Cihaz WiFi'nin kapatildigini bildirdi ve o zamandan beri cerceve gelmedi
     * (bkz. veri/Wifi.kt): bu firmware WiFi kapaliyken olcum gondermez.
     */
    val cihazWifiKapali: Boolean = false,
)

/**
 * Grafigin bir penceresi: zamanlar, sayisal kopyalar ve her noktanin cihazdan
 * geldigi gibi metni ([metin]). Metin yalnizca dokunulan nokta icin kurulur.
 *
 * [parcaBasi] true olan nokta yeni bir cizgi parcasini baslatir: oncesinde
 * kopukluk (baglanti koptu, uzun sessizlik) ya da sayi olarak okunamayan
 * deger vardir. Grafik o bosluktan cizgi gecirmez.
 */
class SeriPencere(
    val xs: LongArray,
    val ys: DoubleArray,
    private val basamak: ByteArray,
    private val ozel: Map<Int, String>,
    val parcaBasi: BooleanArray,
    /** Bu olcunun gecmisteki son gecerli degerinin zamani (pencere disinda da olabilir); -1: hic. */
    val sonGecerliMs: Long,
) {
    val boyut: Int get() = xs.size

    /** i. noktanin cihazdaki metni ("51.70" — "51.7" degil). */
    fun metin(i: Int): String = ozel[i] ?: ondalikMetni(ys[i], basamak[i].toInt())

    /** i. degerin ondalik basamak sayisi (eksen cozunurlugu icin); bilinmiyorsa -1. */
    fun basamak(i: Int): Int {
        val b = basamak[i].toInt()
        if (b >= 0) return b
        val m = ozel[i] ?: return -1
        val nokta = m.indexOf('.')
        return if (nokta < 0) 0 else m.length - nokta - 1
    }

    companion object {
        val BOS = SeriPencere(LongArray(0), DoubleArray(0), ByteArray(0), emptyMap(), BooleanArray(0), -1L)
    }
}

private val DUZ_ONDALIK = Regex("""-?\d+(?:\.(\d+))?""")

/** Sayiyi verilen basamakla yazar: 51.7 + 2 -> "51.70" (en kisa gosterimden, yuvarlamasiz). */
private fun ondalikMetni(v: Double, basamak: Int): String =
    BigDecimal.valueOf(v).setScale(basamak, RoundingMode.HALF_EVEN).toPlainString()

/**
 * Grafik icin gecmis: sabit boyutlu halka (en cok [sinir] olcum). Kayit
 * dosyasi bu sinirdan etkilenmez; dosyaya her olcum ayrica yazilir.
 *
 * Her deger sayisal kopyasiyla ve cihaz metnini geri kurmaya yeten ondalik
 * basamak sayisiyla (1 bayt) tutulur: dokunulan noktada deger, panelde oldugu
 * gibi cihazin yazdigi metinle gorunur ("51.70", "0.0"). Bu kurala uymayan
 * nadir metinler ("000", "+22.3") oldugu gibi ayrica saklanir.
 */
class Gecmis(private val sinir: Int) {
    private val anahtarlar = ALANLAR.map { it.anahtar }
    private val dizin = anahtarlar.withIndex().associate { it.value to it.index }
    private val ms = LongArray(sinir)
    private val seri = Array(anahtarlar.size) { DoubleArray(sinir) }
    /** Ondalik basamak; -1: deger yok, -2: metin [ozel]'de. */
    private val basamak = Array(anahtarlar.size) { ByteArray(sinir) }
    private val ozel = Array(anahtarlar.size) { HashMap<Int, String>() }
    /** Bu olcumden once akis kesildi mi (bkz. KopuklukIzleyici). */
    private val kopuk = BooleanArray(sinir)
    private var bas = 0
    private var adet = 0

    /** [kopukOnce]: bu olcumden once akis kesildi; grafik cizgiyi burada boler. */
    @Synchronized
    fun ekle(zamanMs: Long, o: Olcum, kopukOnce: Boolean = false) {
        val konum: Int
        if (adet < sinir) {
            konum = (bas + adet) % sinir
            adet++
        } else {
            konum = bas
            bas = (bas + 1) % sinir
        }
        ms[konum] = zamanMs
        kopuk[konum] = kopukOnce
        for (i in anahtarlar.indices) {
            ozel[i].remove(konum)
            val metin = o.deger[anahtarlar[i]]
            val v = o.sayi(anahtarlar[i]) ?: Double.NaN
            seri[i][konum] = v
            basamak[i][konum] = when {
                metin == null || v.isNaN() || v.isInfinite() -> -1
                else -> {
                    val b = DUZ_ONDALIK.matchEntire(metin)?.let { it.groupValues[1].length } ?: -1
                    if (b in 0..100 && ondalikMetni(v, b) == metin) {
                        b.toByte()
                    } else {
                        ozel[i][konum] = metin
                        -2
                    }
                }
            }
        }
    }

    /**
     * Secili olcunun noktalari. Pencere [bitisMs]'ye gore olculur (grafik
     * SIMDIYI verir: akis durduysa pencere bosalir ve bu ekrandan anlasilir);
     * null ise son ornege gore. [pencereMs] null ise tumu.
     *
     * Sayi olmayan ya da gelmeyen degerler cizilmez ama cizgiyi BOLER: sonraki
     * gecerli nokta yeni parcanin basidir. Kayitli kopukluk da ayni etkiyi yapar.
     */
    @Synchronized
    fun pencere(anahtar: String, pencereMs: Long?, bitisMs: Long? = null): SeriPencere {
        val k = dizin[anahtar]
        if (k == null || adet == 0) return SeriPencere.BOS
        val dayanak = bitisMs ?: ms[(bas + adet - 1) % sinir]
        val xs = LongArray(adet)
        val ys = DoubleArray(adet)
        val bs = ByteArray(adet)
        val pb = BooleanArray(adet)
        val oz = HashMap<Int, String>()
        var n = 0
        var kir = true
        var sonGecerli = -1L
        for (j in 0 until adet) {
            val p = (bas + j) % sinir
            val v = seri[k][p]
            val gecerli = !v.isNaN() && !v.isInfinite()
            if (gecerli) sonGecerli = ms[p]
            if (pencereMs != null && dayanak - ms[p] > pencereMs) continue
            if (kopuk[p]) kir = true
            if (!gecerli) {
                kir = true
                continue
            }
            xs[n] = ms[p]
            ys[n] = v
            bs[n] = basamak[k][p]
            pb[n] = kir
            kir = false
            if (bs[n].toInt() == -2) ozel[k][p]?.let { oz[n] = it }
            n++
        }
        return SeriPencere(xs.copyOf(n), ys.copyOf(n), bs.copyOf(n), oz, pb.copyOf(n), sonGecerli)
    }
}

/**
 * BLE tasiyicisini, cozumleyiciyi, kayitlari ve arayuzu birbirine baglayan
 * tek nokta (PC: merkez.go). Surec basina tek ornek: arayuz kapali olsa da
 * calismaya ve kaydetmeye devam eder.
 *
 * Surec ([Uygulama] acilisinda) her dogdugunda diskteki duruma geri doner:
 * yarim kalan kayitlar AYNI dosyadan surer, son cihaza yeniden baglanilir.
 * Butun durum tek bir is parcacigina ("hws-merkez") aittir; disk yazimlari
 * ayri is parcaciklarinda yapilir.
 */
class Merkez private constructor(baglam: Context) {

    companion object {
        private const val ETIKET = "HWS1000"
        /** Grafikte tutulan en fazla olcum (1 Hz'de ~5,5 saat). */
        private const val GECMIS_SINIRI = 20_000
        /** Konsolda tutulan en fazla satir. */
        private const val GUNLUK_SINIRI = 1000
        /**
         * GNSS kaydi bu yastan eski cerceveyi yazmaz: baglanti koptuktan sonra
         * ayni konum saatlerce tekrarlanip izde "duran cihaz" gorunmesin.
         */
        private const val GNSS_EN_ESKI_CERCEVE_MS = 10_000L

        // Yalnizca uygulama baglamini tutar (Activity degil): sizinti olusmaz.
        @SuppressLint("StaticFieldLeak")
        @Volatile private var ornek: Merkez? = null

        fun al(baglam: Context): Merkez = ornek ?: synchronized(this) {
            ornek ?: Merkez(baglam.applicationContext).also {
                ornek = it
                it.basla()
            }
        }
    }

    private val baglam: Context = baglam.applicationContext
    val ayar = Ayarlar(this.baglam)

    /** getExternalFilesDir/kayitlar: izin gerekmez, telefon USB ile baglaninca gorunur. */
    val kayitKlasoru: File = File(this.baglam.getExternalFilesDir(null) ?: this.baglam.filesDir, "kayitlar")
    val kayit = OlcumKaydi(kayitKlasoru)
    val gnss = GnssKaydi(kayitKlasoru)
    val gecmis = Gecmis(GECMIS_SINIRI)
    private val coz = Cozumleyici("ble")
    /** Grafikteki cizgi kopukluklari (yalnizca grafik; kayit dosyasina dokunmaz). */
    private val kopukluk = KopuklukIzleyici()

    private val iplik = HandlerThread("hws-merkez").apply { start() }
    private val isleyici = Handler(iplik.looper)
    private val dagitici = isleyici.asCoroutineDispatcher("hws-merkez")
    private val kapsam = CoroutineScope(
        SupervisorJob() + dagitici + CoroutineExceptionHandler { _, e ->
            Log.e(ETIKET, "merkez ic hatasi", e)
        }
    )

    // ------------------------------------------------ merkez is parcacigina ait durum
    private var son: Olcum? = null
    private var cerceveSay = 0
    private var sonCerceveMono = 0L        // elapsedRealtime; 0 = hic
    private var cihazId = ""
    private var cihazSaati = ""
    private var sonKayitAniMono = 0L
    private var satirBayt = ByteArray(0)   // yarim kalan konsol satiri
    private var bayt = 0L
    private var sonBaytMono = 0L
    private var sonDurum = BagDurum.KOPUK
    private var bagliOlduMono = 0L
    private var sonKickMono = 0L
    private val gorulenEk = HashSet<String>()
    private var konumsuzdanMono = 0L
    private var kickSayisi = 0
    private var cerceveVar = false
    /** Cihaz "@HF!AT+WIFI=DOWN" bildirdi; cerceve ya da "=UP" gelince silinir. */
    private var cihazWifiKapali = false
    private val gunlukListesi = ArrayDeque<GunlukSatiri>()

    // ------------------------------------------------ arayuze acik akislar
    private val _durum = MutableStateFlow(DurumOzeti())
    val durum: StateFlow<DurumOzeti> = _durum.asStateFlow()

    private val _gunluk = MutableStateFlow<List<GunlukSatiri>>(emptyList())
    val gunluk: StateFlow<List<GunlukSatiri>> = _gunluk.asStateFlow()

    /** Her yeni olcumde artar: grafik kendini tazeler. */
    private val _gecmisSurum = MutableStateFlow(0L)
    val gecmisSurum: StateFlow<Long> = _gecmisSurum.asStateFlow()

    /** Ekran one geldikce artar: pil/izin durumu gibi sistem bilgileri yeniden okunur. */
    private val _onPlanSurum = MutableStateFlow(0)
    val onPlanSurum: StateFlow<Int> = _onPlanSurum.asStateFlow()

    /** On plan servisi gerekli mi (kayit acik ya da baglanti isteniyor). */
    private val _isGerekli = MutableStateFlow(Ayarlar.isIsteniyor(this.baglam))

    /** Tasiyici en son kurulur: geri cagrilari yukaridaki alanlari kullanir. */
    val ble = BleTasiyici(this.baglam, isleyici, ::baytGeldi, ::sistemGunlugu, ::durumDegisti)

    // ------------------------------------------------ acilis

    /**
     * Diskte kalan duruma geri doner: yarim kalan kayit surdurulur, son
     * kullanilan cihaza yeniden baglanilir (PC: Merkez.Basla).
     */
    private fun basla() {
        kapsam.launch {
            sistemGunlugu("HWS1000 Control Panel ${surumAdi()} başlatıldı (Android ${Build.VERSION.RELEASE}).")
            sistemGunlugu("Kayıt klasörü: ${kayitKlasoru.absolutePath}")
            if (ayar.kayitAcik && ayar.kayitAdi.isNotEmpty()) {
                try {
                    kayit.surdur(ayar.kayitAdi)
                    sistemGunlugu("Yarım kalan kayıt sürdürülüyor: ${ayar.kayitAdi}.csv")
                } catch (e: IOException) {
                    try {
                        val ad = kayit.baslat()
                        ayar.kayitAdi = ad
                        ayar.kaydet()
                        sistemGunlugu("Önceki kayıt dosyası açılamadı (${e.message}); yeni dosya açıldı: $ad.csv")
                    } catch (e2: IOException) {
                        sistemGunlugu("Kayıt sürdürülemedi: ${e2.message}")
                    }
                }
            }
            if (ayar.gnssAcik && ayar.gnssAdi.isNotEmpty()) {
                try {
                    gnss.surdur(ayar.gnssAdi)
                    sistemGunlugu("Yarım kalan GNSS kaydı sürdürülüyor: ${ayar.gnssAdi}.csv")
                } catch (e: IOException) {
                    try {
                        val ad = gnss.baslat()
                        ayar.gnssAdi = ad
                        ayar.kaydet()
                        sistemGunlugu("Önceki GNSS dosyası açılamadı (${e.message}); yeni dosya açıldı: $ad.csv")
                    } catch (e2: IOException) {
                        sistemGunlugu("GNSS kaydı sürdürülemedi: ${e2.message}")
                    }
                }
            }
            ble.otoBaglan = ayar.otoBaglan
            if (ayar.bleAdres.isNotEmpty()) ble.hatirla(ayar.bleAdres, ayar.bleAd)
            launch { saatDongusu() }
            launch { veriBekcisi() }
            launch { gnssDongusu() }
            durumYayinla()
            // Servis izleyicisi geri yuklemeden SONRA baslar: yoksa ilk ("hicbir
            // sey istenmiyor") degeri, nobetcinin yeni baslattigi servisi kapatirdi.
            launch { isGerekliIzle() }
            if (ayar.otoBaglan && ayar.bleIsteniyor && ayar.bleAdres.isNotEmpty()) {
                delay(700)
                ble.baglan(ayar.bleAdres, ayar.bleAd)
            }
        }
    }

    /** Surum elle yazilmaz: paket yoneticisinden okunur (build.gradle.kts versionName). */
    private fun surumAdi(): String =
        runCatching { baglam.packageManager.getPackageInfo(baglam.packageName, 0).versionName }
            .getOrNull() ?: "?"

    private suspend fun isGerekliIzle() {
        _isGerekli.collect { gerekli ->
            if (gerekli) {
                MerkezServisi.baslat(baglam)
                Nobetci.kur(baglam)
            } else {
                MerkezServisi.durdur(baglam)
                Nobetci.iptal(baglam)
            }
        }
    }

    /** Uygulama one geldi: sistem durumu tazelenir, gerekiyorsa servis yeniden istenir. */
    fun onPlanaGeldi() {
        _onPlanSurum.value = _onPlanSurum.value + 1
        // Arka planda servis baslatma reddedilmis olabilir (izin/pil); on plandayken tekrar denenir.
        if (_isGerekli.value) MerkezServisi.baslat(baglam)
        kapsam.launch { durumYayinla() }
    }

    // ------------------------------------------------ donguler

    private suspend fun saatDongusu() {
        while (true) {
            delay(1_000)
            try {
                durumYayinla()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(ETIKET, "saat dongusu", e)
            }
        }
    }

    /**
     * Baglanti ayakta ama olcum akmiyorsa akisi yeniden baslatir (PC: veriBekcisi).
     * Olcut BAYT degil CERCEVE yasidir: komut yanitlari bayt sayacini tazeler.
     * Bu baglantida hic cerceve gelmediyse ucuncu denemeden sonra vazgecilir.
     */
    private suspend fun veriBekcisi() {
        while (true) {
            delay(10_000)
            try {
                veriBekcisiTuru()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(ETIKET, "veri bekcisi", e)
            }
        }
    }

    private suspend fun veriBekcisiTuru() {
        if (!ayar.akisKendiliginden) return
        val esik = maxOf(5_000L * etkinGondermeAraligi(), 25_000L)
        val simdi = SystemClock.elapsedRealtime()
        if (sonCerceveMono != 0L && simdi - sonCerceveMono < esik) return
        if (ble.durum != BagDurum.BAGLI) return
        if (!cerceveVar && kickSayisi >= 3) return
        if (sonKickMono != 0L && simdi - sonKickMono < esik) return   // ard arda yazilmasin
        val aralik = etkinGondermeAraligi()
        val gordu = cerceveVar
        sonKickMono = simdi
        kickSayisi++
        val kalan = 3 - kickSayisi
        sistemGunlugu("Veri akmıyor, akış yeniden başlatılıyor (AT+AutoSend=$aralik).")
        komut("AT+AutoSend=$aralik")
        if (!gordu && kalan <= 0) {
            sistemGunlugu(
                "Bu bağlantıdan hiç ölçüm çerçevesi gelmedi; akış denemeleri durduruldu. " +
                    "Cihaz uykuda ya da ölçüm ekranının dışında olabilir."
            )
        }
    }

    /**
     * GNSS kaydi acikken saniyede bir satir yazar (PC: gnssDongusu).
     *
     * Uyanma ani her saniyenin ORTASINA (x.500) hizalanir: satir zaman damgasi
     * saniye cozunurluklu oldugu icin, kucuk zamanlama titremesi bir saniyeyi
     * atlatip digerini iki kez yazamaz — dosyada her saniyeye tek satir duser.
     */
    private suspend fun gnssDongusu() {
        var veriBekliyor = false     // cihazdan hic cerceve gelmiyor (baglanti)
        var konumBekliyor = false    // cerceve geliyor ama konum yok (uydu)
        var konumsuzdanMs = 0L
        while (true) {
            val hedef = (System.currentTimeMillis() / 1000) * 1000 + 1500
            delay((hedef - System.currentTimeMillis()).coerceAtLeast(1))
            try {
                val simdi = System.currentTimeMillis()
                val simdiMono = SystemClock.elapsedRealtime()
                if (!gnss.aktif) {
                    veriBekliyor = false
                    konumBekliyor = false
                    konumsuzdanMono = 0L
                    continue
                }
                val o = son
                if (o == null || sonCerceveMono == 0L) continue   // henuz cerceve gelmedi
                val yasMs = simdiMono - sonCerceveMono
                if (yasMs > GNSS_EN_ESKI_CERCEVE_MS) {
                    if (!veriBekliyor) {
                        veriBekliyor = true
                        sistemGunlugu(
                            "GNSS kaydı: ${yasMs / 1000} saniyedir cihazdan çerçeve gelmiyor " +
                                "(bağlantı), ize boşluk bırakılıyor."
                        )
                    }
                    continue
                }
                if (veriBekliyor) {
                    veriBekliyor = false
                    sistemGunlugu("GNSS kaydı: cihaz verisi geri geldi.")
                }
                // Konum yoksa SATIR YAZILMAZ: ize bosluk birakilir.
                if (!konumVar(o)) {
                    if (!konumBekliyor) {
                        konumBekliyor = true
                        konumsuzdanMs = simdi
                        konumsuzdanMono = simdiMono
                        sistemGunlugu(
                            "GNSS kaydı: cihaz konum göndermiyor (uydu görünmüyor); " +
                                "satır yazılmıyor, ize boşluk bırakılıyor."
                        )
                    }
                    continue
                }
                if (konumBekliyor) {
                    konumBekliyor = false
                    konumsuzdanMono = 0L
                    sistemGunlugu(
                        "GNSS kaydı: konum geri geldi (${konumMetni(o)}); " +
                            "${(simdi - konumsuzdanMs) / 1000} saniyelik boşluktan sonra yazım sürdürülüyor."
                    )
                }
                withContext(Dispatchers.IO) { gnss.yaz(o, simdi, yasMs) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(ETIKET, "gnss dongusu", e)
            }
        }
    }

    // ------------------------------------------------ tasiyici olaylari

    /**
     * Tasiyici durum degistirdi. Gecis varsa tamponlar sifirlanir (yarim
     * cerceve yeni veriye karismasin); baglanti kurulduysa cihazin akisi
     * baslatilir — FW 1.40 yeni oturumda akisi kendiliginden surdurmuyor.
     */
    private fun durumDegisti() {
        val yeni = ble.durum
        val onceki = sonDurum
        sonDurum = yeni
        if (yeni != onceki) {
            // Akan veri kesildi: grafikte bir sonraki olcum yeni parcanin basidir.
            if (onceki == BagDurum.BAGLI) kopukluk.baglantiKoptu()
            // Yeni baglantida cihaza aralik yeniden yazilir; ogrenilen aralik gecersizdir.
            if (yeni == BagDurum.BAGLI) kopukluk.aralikDegisti()
            tamponSifirla()
            kickSayisi = 0
            cerceveVar = false
            sonKickMono = 0L
            bagliOlduMono = if (yeni == BagDurum.BAGLI) SystemClock.elapsedRealtime() else 0L
            if (yeni == BagDurum.BAGLI) kapsam.launch { tasiyiciHazir() }
        }
        durumYayinla()
    }

    private fun tamponSifirla() {
        satirBayt = ByteArray(0)
        coz.sifirla()
    }

    private suspend fun tasiyiciHazir() {
        if (!ayar.akisKendiliginden) return
        // Cihazin yeni oturumu oturmasi icin kisa bekleme; hemen yazilan komut bazen yutuluyor.
        delay(600)
        if (ble.durum != BagDurum.BAGLI) return
        val aralik = etkinGondermeAraligi()
        // Bekci de ayni komutu yazar; zaman isaretlenerek hemen ardindan ikincisi onlenir.
        sonKickMono = SystemClock.elapsedRealtime()
        komut("AT+AutoSend=$aralik")
    }

    private fun baytGeldi(b: ByteArray) {
        val simdiMs = System.currentTimeMillis()
        val simdiMono = SystemClock.elapsedRealtime()
        val ilk = bayt == 0L
        bayt += b.size
        val onceki = sonBaytMono
        sonBaytMono = simdiMono
        // Bir cercevenin parcalari milisaniyeler icinde gelir; aradan 3 sn
        // gectiyse tamponda kalan sey artik tamamlanmayacak yarim cercevedir.
        if (onceki != 0L && simdiMono - onceki > 3_000) tamponSifirla()
        if (ilk) sistemGunlugu("Cihazdan ilk veri geldi (${b.size} bayt).")
        val olcumler = coz.ekle(b, simdiMs)
        // Cerceve olmayan metinler (AT yanitlari) konsola yazilir.
        satirlariAyikla(b, simdiMs)
        for (o in olcumler) olcumGeldi(o, simdiMs, simdiMono)
        if (olcumler.isNotEmpty()) durumYayinla()
    }

    /**
     * Yalnizca debug derlemesindeki deneme alicisi kullanir (src/debug): BLE
     * bildirimi gibi bayt verir; cozumleyiciden itibaren yol gercek veriyle aynidir.
     */
    internal fun denemeBaytlari(b: ByteArray) {
        isleyici.post { baytGeldi(b) }
    }

    // Yalnizca debug deneme alicisi: emulatorde gercek BLE yoktur; sinyal
    // gostergesi ve "bagli" gorunumu bu degerlerle denenir. Gercek tasiyicinin
    // durumuna ve kayitlara dokunmaz, yalnizca arayuze giden ozeti degistirir.
    private var denemeBagli = false
    private var denemeSinyal: Int? = null

    internal fun denemeBaglantisi(bagli: Boolean, sinyal: Int?) {
        isleyici.post {
            denemeBagli = bagli
            denemeSinyal = sinyal
            durumYayinla()
        }
    }

    /** Gelen baytlari satirlara boler (bayt duzeyinde: bolunmus UTF-8 karakter bozulmaz). */
    private fun satirlariAyikla(b: ByteArray, simdiMs: Long) {
        var tampon = satirBayt + b
        val satirlar = mutableListOf<String>()
        while (true) {
            val i = tampon.indexOfFirst { it == '\r'.code.toByte() || it == '\n'.code.toByte() }
            if (i < 0) break
            val satir = String(tampon, 0, i, Charsets.UTF_8).trim()
            tampon = tampon.copyOfRange(i + 1, tampon.size)
            if (satir.isNotEmpty()) satirlar += satir
        }
        // Satir sonu hic gelmezse tampon sinirsiz buyumesin.
        if (tampon.size > 4096) tampon = tampon.copyOfRange(tampon.size - 1024, tampon.size)
        satirBayt = tampon
        val saat = saatMetni(simdiMs)
        for (s in satirlar) {
            gunlugeYaz(GunlukSatiri(saat, s))
            wifiBildirimi(s)?.let { wifiDurumu(it) }
        }
    }

    /** Cihazin bildirdigi WiFi durumu; degistiyse konsola not dusulur ve arayuz tazelenir. */
    private fun wifiDurumu(kapali: Boolean) {
        if (cihazWifiKapali == kapali) return
        cihazWifiKapali = kapali
        sistemGunlugu(
            if (kapali) {
                "Cihaz WiFi'nin kapatıldığını bildirdi; bu yazılım sürümü (FW 1.40) WiFi kapalıyken ölçüm göndermez."
            } else {
                "Cihaz WiFi'nin açıldığını bildirdi."
            }
        )
        durumYayinla()
    }

    private fun olcumGeldi(o: Olcum, simdiMs: Long, simdiMono: Long) {
        val kopukOnce = kopukluk.olcum(simdiMono, etkinGondermeAraligi())
        son = o
        cerceveSay++
        sonCerceveMono = simdiMono
        cerceveVar = true
        kickSayisi = 0
        // Bu firmware WiFi kapaliyken cerceve gondermez: cerceve geldiyse WiFi
        // aciktir (cihaz acilisini bildirmeden acilmis olabilir).
        cihazWifiKapali = false
        if (o.cihazId.isNotEmpty()) cihazId = o.cihazId
        o.deger["RTC"]?.takeIf { it.isNotEmpty() }?.let { cihazSaati = it }
        // Kilavuzda sayilmayan alan ilk geldiginde bir kez gunluge yazilir.
        val yeniEk = ekAlanlar(o).filter { gorulenEk.add(it.anahtar) }
        gecmis.ekle(simdiMs, o, kopukOnce)
        val aralik = ayar.kayitAraligi
        var yaz = true
        if (aralik > 0 && sonKayitAniMono != 0L && simdiMono - sonKayitAniMono < aralik * 1000L) yaz = false
        if (yaz) sonKayitAniMono = simdiMono
        for (e in yeniEk) {
            sistemGunlugu(
                "Cihaz, kılavuzda tanımlı olmayan bir alan gönderiyor: ${e.anahtar} = ${e.deger} " +
                    "(kayıtta diger_alanlar kolonuna yazılır)."
            )
        }
        if (yaz) kayit.olcumEkle(o)
        _gecmisSurum.value = _gecmisSurum.value + 1
    }

    private fun gunlugeYaz(g: GunlukSatiri) {
        synchronized(gunlukListesi) {
            gunlukListesi.addLast(g)
            while (gunlukListesi.size > GUNLUK_SINIRI) gunlukListesi.removeFirst()
            _gunluk.value = gunlukListesi.toList()
        }
        kayit.hamEkle(g.saat, g.metin, g.gonderilen)
        Log.i(ETIKET, (if (g.gonderilen) "> " else "") + g.metin)
    }

    fun sistemGunlugu(s: String) = gunlugeYaz(GunlukSatiri(saatMetni(System.currentTimeMillis()), "* $s"))

    // ------------------------------------------------ komutlar

    /**
     * AT komutunu cihaza yazar. Komutlar CR LF ile biter; cihaz komutu geri
     * yollar ve sonuna "OK!" / "ERROR!" ekler.
     */
    suspend fun komut(metin: String): Boolean = withContext(dagitici) {
        val m = metin.trim()
        if (m.isEmpty()) return@withContext false
        if (ble.durum != BagDurum.BAGLI) {
            sistemGunlugu("Komut gönderilemedi (bağlı cihaz yok): $m")
            return@withContext false
        }
        // Once yazilir ki cihazin yankisi konsolda komutun ardindan gorunsun.
        gunlugeYaz(GunlukSatiri(saatMetni(System.currentTimeMillis()), m, gonderilen = true))
        val gonderildi = ble.gonder((m + "\r\n").toByteArray(Charsets.UTF_8))
        if (!gonderildi) sistemGunlugu("Komut cihaza yazılamadı: $m")
        gonderildi
    }

    /** Cihaz saatini telefonun saatine ayarlar (kilavuz bicimi: AT+RTC=2020-02-26 15:16:30). */
    suspend fun saatiAyarla(): Boolean = komut("AT+RTC=" + tarihSaat(System.currentTimeMillis()))

    suspend fun cihazBilgisi(): Boolean = komut("AT##Info")

    /** Gonderme araligi (sn); 0 = kendiliginden gonderme kapali. */
    suspend fun gondermeAraligi(sn: Int): Boolean = withContext(dagitici) {
        val s = sn.coerceAtLeast(0)
        kopukluk.aralikDegisti()
        if (s in 1..3600) {
            // Saklanir: yeniden baglanildiginda ayni aralik kullanilir.
            ayar.gondermeAraligi = s
            ayar.kaydet()
        }
        // GNSS kaydi acikken cihaz saniyede bir gondermek zorundadir.
        if (gnss.aktif && s != 1) {
            sistemGunlugu(
                "Gönderme aralığı $s sn olarak saklandı; GNSS kaydı açık olduğu için " +
                    "cihaz 1 sn'de kalmaya devam ediyor."
            )
            durumYayinla()
            return@withContext true
        }
        val tamam = komut("AT+AutoSend=$s")
        durumYayinla()
        tamam
    }

    /**
     * Cihaza yazilan gercek aralik: GNSS kaydi acikken 1 sn, degilse kullanicinin
     * ayari. Baglanti sonrasi komut ve veri bekcisi bu tek kaynagi kullanir.
     */
    private fun etkinGondermeAraligi(): Int {
        if (gnss.aktif) return 1
        val a = ayar.gondermeAraligi
        return if (a < 1 || a > 3600) 2 else a
    }

    // ------------------------------------------------ baglanti

    fun bleTara(ac: Boolean) = if (ac) ble.tara() else ble.taramayiDurdur()

    /** Arayuz ekrandayken sinyal gostergesi icin sik okuma (bkz. BleTasiyici.sinyalOku). */
    fun sinyalOku() = ble.sinyalOku()

    fun bleBaglan(adres: String, ad: String) {
        kapsam.launch {
            ayar.bleAdres = adres
            ayar.bleAd = ad
            ayar.bleIsteniyor = true
            ayar.kaydet()
            tamponSifirla()
            ble.baglan(adres, ad)
            durumYayinla()
        }
    }

    fun bleKes() {
        kapsam.launch {
            ayar.bleIsteniyor = false
            ayar.kaydet()
            ble.kes(unut = true)
            durumYayinla()
        }
    }

    /** PC: /api/ayar. Yalnizca verilen alanlar degisir. */
    fun ayarGuncelle(
        otoBaglan: Boolean? = null,
        kayitAraligi: Int? = null,
        gondermeAraligi: Int? = null,
        akisKendiliginden: Boolean? = null,
        bootSurdur: Boolean? = null,
    ) {
        kapsam.launch {
            otoBaglan?.let { ayar.otoBaglan = it; ble.otoBaglan = it }
            kayitAraligi?.takeIf { it >= 0 }?.let { ayar.kayitAraligi = it }
            gondermeAraligi?.takeIf { it in 1..3600 }?.let { ayar.gondermeAraligi = it }
            akisKendiliginden?.let { ayar.akisKendiliginden = it }
            bootSurdur?.let { ayar.bootSurdur = it }
            ayar.kaydet()
            durumYayinla()
        }
    }

    // ------------------------------------------------ kayit

    suspend fun kayitBaslat(): Boolean = withContext(dagitici) {
        val ad = try {
            kayit.baslat()
        } catch (e: IOException) {
            sistemGunlugu("Kayıt başlatılamadı: ${e.message}")
            durumYayinla()
            return@withContext false
        }
        ayar.kayitAcik = true
        ayar.kayitAdi = ad
        ayar.kaydet()
        // Ilk satir "Baslat"tan sonra gelen ILK cerceveyle yazilsin.
        sonKayitAniMono = 0L
        sistemGunlugu("Kayıt başladı: $ad.csv")
        durumYayinla()
        true
    }

    suspend fun kayitDurdur() = withContext(dagitici) {
        val ad = kayit.ad
        withContext(Dispatchers.IO) { kayit.bosalt() }
        kayit.durdur()
        ayar.kayitAcik = false
        ayar.kaydet()
        if (ad.isNotEmpty()) sistemGunlugu("Kayıt durduruldu: $ad.csv")
        durumYayinla()
    }

    /** Saniyelik konum kaydini acar ve cihazi 1 sn'ye alir. */
    suspend fun gnssBaslat(): Boolean = withContext(dagitici) {
        val ad = try {
            gnss.baslat()
        } catch (e: IOException) {
            sistemGunlugu("GNSS kaydı başlatılamadı: ${e.message}")
            durumYayinla()
            return@withContext false
        }
        ayar.gnssAcik = true
        ayar.gnssAdi = ad
        ayar.kaydet()
        sistemGunlugu("GNSS kaydı başladı (saniyede bir): $ad.csv")
        kopukluk.aralikDegisti()
        if (!konumVar(son)) {
            sistemGunlugu(
                "Uyarı: cihaz konum alanı (LATI/LONGI) göndermiyor. Cihazda Setting → " +
                    "Communication → GPS ON yapın; konum gelene kadar satır yazılmaz, " +
                    "ize boşluk bırakılır."
            )
        }
        if (ble.durum == BagDurum.BAGLI) komut("AT+AutoSend=1")
        durumYayinla()
        true
    }

    /** Kaydi kapatir ve cihazi kullanicinin ayarina dondurur. */
    suspend fun gnssDurdur() = withContext(dagitici) {
        val ad = gnss.ad
        withContext(Dispatchers.IO) { gnss.durdur() }
        ayar.gnssAcik = false
        ayar.kaydet()
        if (ad.isNotEmpty()) sistemGunlugu("GNSS kaydı durduruldu: $ad.csv")
        kopukluk.aralikDegisti()
        if (ble.durum == BagDurum.BAGLI) komut("AT+AutoSend=${etkinGondermeAraligi()}")
        durumYayinla()
    }

    /** "Uygulamayi kapat": kayitlar durur, baglanti kesilir; servis kendiliginden kapanir. */
    suspend fun hepsiniDurdur() = withContext(dagitici) {
        if (kayit.aktif) kayitDurdur()
        if (gnss.aktif) gnssDurdur()
        ayar.bleIsteniyor = false
        ayar.kaydet()
        ble.taramayiDurdur()
        ble.kes(unut = true)
        durumYayinla()
    }

    // ------------------------------------------------ dosyalar (IO is parcaciginda cagrilir)

    fun oturumlar(): List<OturumDosyasi> = kayit.oturumlar()

    /** Yalnizca kayit klasorundeki .csv/.txt dosyalari verilir. */
    fun dosya(ad: String): File? {
        val f = File(kayitKlasoru, File(ad).name)
        if (!f.name.endsWith(".csv") && !f.name.endsWith(".txt")) return null
        // Acik kayit dosyasi da eksiksiz okunsun: once kuyruk bosaltilir.
        kayit.bosalt()
        return if (f.isFile) f else null
    }

    @Throws(IzHatasi::class)
    fun izOku(ad: String): Iz {
        val f = dosya(ad) ?: throw IzHatasi("dosya bulunamadı: $ad")
        return izOku(f, f.name.removeSuffix(".csv"))
    }

    // ------------------------------------------------ durum yayini

    private fun durumYayinla() {
        val simdiMono = SystemClock.elapsedRealtime()
        val (bosluk, enUzun) = gnss.bosluklar()
        val o = son
        _durum.value = DurumOzeti(
            saat = saatMetni(System.currentTimeMillis()),
            ble = BaglantiOzeti(
                durum = if (denemeBagli) BagDurum.BAGLI else ble.durum,
                istenen = ble.istenen,
                hata = ble.sonHata,
                taraniyor = ble.taraniyor,
                hedefler = ble.sonuclar(),
                adres = ble.sonAdres,
                ad = ble.sonAd,
                engel = ble.engel(),
                bagliSn = if (bagliOlduMono == 0L) -1 else ((simdiMono - bagliOlduMono) / 1000).toInt(),
                sinyal = if (denemeBagli) denemeSinyal else ble.sinyal,
            ),
            son = o,
            alanlar = alanListesi(o),
            kayit = KayitOzeti(kayit.aktif, kayit.ad, kayit.satir, kayit.hamSatir, kayit.sonHata),
            gnss = GnssOzeti(
                acik = gnss.aktif,
                ad = gnss.ad,
                satir = gnss.satir,
                hata = gnss.hata,
                konumVar = konumVar(o),
                sonKonum = konumMetni(o),
                konumsuzSn = if (konumsuzdanMono == 0L) 0 else ((simdiMono - konumsuzdanMono) / 1000).toInt(),
                bosluk = bosluk,
                enUzunBosluk = enUzun,
            ),
            ek = ekAlanlar(o),
            cihazId = cihazId,
            cihazSaati = cihazSaati,
            cerceveSay = cerceveSay,
            baytBle = bayt,
            veriYasBle = if (sonBaytMono == 0L) -1 else ((simdiMono - sonBaytMono) / 1000).toInt(),
            sonYas = if (sonCerceveMono == 0L) -1 else ((simdiMono - sonCerceveMono) / 1000).toInt(),
            ayar = AyarOzeti(
                otoBaglan = ayar.otoBaglan,
                kayitAraligi = ayar.kayitAraligi,
                gondermeAraligi = ayar.gondermeAraligi,
                etkinGondermeAraligi = etkinGondermeAraligi(),
                akisKendiliginden = ayar.akisKendiliginden,
                bootSurdur = ayar.bootSurdur,
            ),
            kopuklukEsigiMs = kopukluk.esikMs(etkinGondermeAraligi()),
            cihazWifiKapali = cihazWifiKapali,
        )
        // Olcut ayarlardaki istektir (Ayarlar.isIsteniyor ile ayni): acilista
        // baglanti 700 ms sonra kurulur; bellekteki "istenen" o ana kadar false
        // oldugu icin ona bakilsaydi servis bir an durdurulup yeniden istenirdi
        // — arka planda dogan surecte bu ikinci istek reddedilebilir.
        _isGerekli.value = kayit.aktif || gnss.aktif ||
            (ayar.bleIsteniyor && (ble.durum != BagDurum.KOPUK || ayar.otoBaglan))
    }
}
