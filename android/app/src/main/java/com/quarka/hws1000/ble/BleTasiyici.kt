package com.quarka.hws1000.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/** Baglanti durumu (PC: durum.go). */
enum class BagDurum { KOPUK, BAGLANIYOR, BAGLI }

/** Bluetooth'un kullanilamama nedeni: telefonda yok, izin verilmedi, kapali. */
enum class BleEngel { YOK, IZIN, KAPALI }

/** Taramada bulunan cihaz. [uygun]: adi HWS... ya da ffe0 servisini reklam ediyor. */
data class BleHedef(
    val ad: String,
    val adres: String,
    val rssi: Int,
    val uygun: Boolean,
    val servisler: List<String>,
)

private fun uuid16(kisa: String): UUID = UUID.fromString("0000$kisa-0000-1000-8000-00805f9b34fb")

/** 16 bitlik standart UUID'ler kisa yazilir (0000fec8-... -> fec8); gunluk okunur kalsin. */
fun kisaUuid(u: UUID): String {
    val s = u.toString()
    return if (s.startsWith("0000") && s.endsWith("-0000-1000-8000-00805f9b34fb")) s.substring(4, 8) else s
}

/**
 * HWS1000 BLE tasiyicisi (PC: ble.go — davranis birebir aynidir).
 *
 * Eldeki cihaz (HW 2.11, FW 1.40) veriyi Telink tipi fee7 servisinden yollar
 * (bildirim fec8, komut fec7); ureticinin uygulamasinin aradigi ffe0 YOKTUR ve
 * o uygulama bu yuzden null karakteristikle coker. Burada once TUM GATT
 * tablosu okunur ve gunluge yazilir, bilinen seri profilleri sirayla denenir,
 * hicbiri yoksa bildirim gonderebilen ilk karakteristik kullanilir; secilen
 * kanal gunluge yazilir.
 *
 * Dayaniklilik (PC'deki gibi):
 *  - gozcu: kopan ama hala istenen baglanti 5 sn'den baslayip 30 sn'ye kadar
 *    artan beklemeyle yeniden kurulur,
 *  - saglik yoklamasi: 10 sn'de bir yan etkisiz readRemoteRssi; yanit
 *    gelmezse baglanti kopuk sayilir (cihaza hicbir sey yazilmaz),
 *  - yazma hatasi baglantiyi kopuk sayar.
 *
 * Butun durum TEK bir is parcacigina (merkezin [isleyici]'si) aittir: GATT
 * geri cagrilari, zamanlayicilar ve disaridan gelen istekler oraya postalanir.
 * GATT islemleri sirayla, her biri kendi geri cagrisini bekleyerek yapilir.
 */
@SuppressLint("MissingPermission")   // her islemden once izin denetlenir (kullanilabilirlik())
class BleTasiyici(
    private val baglam: Context,
    private val isleyici: Handler,
    private val baytGeldi: (ByteArray) -> Unit,
    private val gunluk: (String) -> Unit,
    private val durumDegisti: () -> Unit,
) {
    companion object {
        private const val ETIKET = "HWS1000-BLE"
        val SERVIS_FFE0: UUID = uuid16("ffe0")
        private val CCCD: UUID = uuid16("2902")
        const val AD_ON_EKI = "HWS"
        private const val TARAMA_SURESI_MS = 15_000L
        private const val ILK_YENIDEN_MS = 5_000L
        private const val EN_GEC_YENIDEN_MS = 30_000L
        private const val SAGLIK_ARALIK_MS = 10_000L
        private const val BAGLANTI_ZAMAN_ASIMI_MS = 35_000L
        /** BLE paketi (varsayilan MTU'da) 20 bayt tasir; komutlar parcalanir. */
        private const val PARCA = 20

        /** Standart servisler veri kanali olamaz, aramada atlanir. */
        private val GENEL_SERVISLER = setOf(
            uuid16("1800"), uuid16("1801"), uuid16("1804"), uuid16("180a"),
            uuid16("180f"), uuid16("1805"), uuid16("fe59"),
        )

        /** Once bunlar denenir: ffe0 (ureticinin bekledigi), fee7 (HWS1000 FW 1.40), ... */
        private val BILINEN_SERVISLER = listOf(
            SERVIS_FFE0, uuid16("fee7"), uuid16("fff0"),
            UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"),   // Nordic UART
        )

        private val BILINEN_BILDIRIM = listOf(
            uuid16("ffe1"),                                             // HM-10
            uuid16("fec8"),                                             // Telink fee7: veri
            uuid16("fff1"),
            UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e"),   // Nordic UART TX
            UUID.fromString("49535343-1e4d-4bd9-ba61-23c647249616"),   // Microchip
        )

        private val BILINEN_YAZMA = listOf(
            uuid16("ffe2"),
            uuid16("fec7"),                                             // Telink fee7: komut
            uuid16("ffe1"),                                             // HM-10: ayni karakteristik
            uuid16("fff2"),
            UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e"),   // Nordic UART RX
            UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3"),   // Microchip
        )
    }

    private val dagitici = isleyici.asCoroutineDispatcher("hws-ble")
    private val kapsam = CoroutineScope(
        SupervisorJob() + dagitici + CoroutineExceptionHandler { _, e ->
            Log.e(ETIKET, "BLE ic hatasi", e)
        }
    )
    private val yonetici: BluetoothManager? = baglam.getSystemService(BluetoothManager::class.java)
    private val adaptor: BluetoothAdapter? get() = yonetici?.adapter

    // ---------------------------------------------------------------- durum
    // Yalnizca [isleyici] is parcacigindan yazilir; okuma her yerden.

    @Volatile var durum: BagDurum = BagDurum.KOPUK; private set
    /** Kullanici baglanmak istiyor (gecici kopmada ACIK kalir; gozcu buna bakar). */
    @Volatile var istenen = false; private set
    @Volatile var otoBaglan = true
    @Volatile var taraniyor = false; private set
    @Volatile var sonAdres = ""; private set
    @Volatile var sonAd = ""; private set
    @Volatile var sonHata = ""; private set
    @Volatile var mtu = 23; private set
    /**
     * Bagli baglantinin sinyal gucu (dBm), son okumalarin ustel ortalamasi;
     * bagli degilken null. Tek okuma birkac dB oynadigi icin ortalama gosterilir.
     */
    @Volatile var sinyal: Int? = null; private set
    private var sinyalOrtalama = Double.NaN
    /** Arayuzun istedigi okuma suruyor: istekler ust uste yigilmasin. */
    private var sinyalOkunuyor = false

    private val sonuclar = LinkedHashMap<String, BleHedef>()

    private var gatt: BluetoothGatt? = null
    private var gattBagli = false
    private var okuKar: BluetoothGattCharacteristic? = null
    private var yazKar: BluetoothGattCharacteristic? = null
    private var aciliyor = false
    /** Her baglan/kes isteginde artar: suren eski deneme bunu gorup sessizce biter. */
    private var oturum = 0
    private var sonBaglantiHatasi = ""
    private var taramaIsi: Job? = null

    // ---------------------------------------------------------------- GATT islem sirasi

    private enum class Tur { MTU, KESIF, TANIMLAYICI, YAZMA, RSSI }

    private class Bekleyen(val tur: Tur, val sonuc: CompletableDeferred<Int>)

    private val islemKilidi = Mutex()
    private var bekleyen: Bekleyen? = null
    private var baglantiBekleyen: CompletableDeferred<Int>? = null
    private var adresTaramasi: CompletableDeferred<Boolean>? = null

    /**
     * Tek bir GATT islemi: baslatilir ve geri cagrisi beklenir. Android ayni
     * anda bekleyen ikinci islemi reddettigi icin islemler sirayla yapilir.
     * Donus: durum kodu; baslatilamadiysa ya da zaman asimindaysa null.
     */
    private suspend fun islem(tur: Tur, zamanAsimiMs: Long, baslat: () -> Boolean): Int? =
        islemKilidi.withLock {
            val d = CompletableDeferred<Int>()
            bekleyen = Bekleyen(tur, d)
            try {
                val basladi = try {
                    baslat()
                } catch (e: Exception) {
                    Log.w(ETIKET, "GATT $tur baslatilamadi", e)
                    false
                }
                if (!basladi) null else withTimeoutOrNull(zamanAsimiMs) { d.await() }
            } finally {
                bekleyen = null
            }
        }

    private fun tamamla(tur: Tur, kod: Int) {
        val b = bekleyen ?: return
        if (b.tur == tur) b.sonuc.complete(kod)
    }

    /** Bekleyen her seyi bitirir (-2 = iptal): kesme ya da kopma aninda takili kalinmasin. */
    private fun bekleyenleriIptal() {
        bekleyen?.sonuc?.complete(-2)
        baglantiBekleyen?.complete(-2)
        adresTaramasi?.complete(false)
    }

    private val geriCagri = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (g !== gatt) {
                // Kapatilmis eski bir nesne: kaynagi birakilir, durum etkilenmez.
                if (newState == BluetoothProfile.STATE_DISCONNECTED) runCatching { g.close() }
                return
            }
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                if (status == BluetoothGatt.GATT_SUCCESS) gattBagli = true
                baglantiBekleyen?.complete(status)
                return
            }
            // Kopma ya da baglanamama
            gattBagli = false
            val b = baglantiBekleyen
            if (b != null && !b.isCompleted) {
                b.complete(if (status == BluetoothGatt.GATT_SUCCESS) -1 else status)
                return
            }
            bekleyen?.sonuc?.complete(-2)
            if (aciliyor) return   // kurulum suruyor; ac() hatayi kendisi isler
            kopmaIsle(status)
        }

        override fun onMtuChanged(g: BluetoothGatt, deger: Int, status: Int) {
            if (g !== gatt) return
            if (status == BluetoothGatt.GATT_SUCCESS) mtu = deger
            tamamla(Tur.MTU, status)
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (g === gatt) tamamla(Tur.KESIF, status)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            if (g === gatt) tamamla(Tur.TANIMLAYICI, status)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (g === gatt) tamamla(Tur.YAZMA, status)
        }

        override fun onReadRemoteRssi(g: BluetoothGatt, rssi: Int, status: Int) {
            if (g !== gatt) return
            if (status == BluetoothGatt.GATT_SUCCESS) sinyalIsle(rssi)
            tamamla(Tur.RSSI, status)
        }

        // API 33+
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, deger: ByteArray) {
            veriGeldi(g, c, deger)
        }

        @Deprecated("API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) c.value?.let { veriGeldi(g, c, it.copyOf()) }
        }
    }

    private fun veriGeldi(g: BluetoothGatt, c: BluetoothGattCharacteristic, deger: ByteArray) {
        if (g !== gatt) return
        val k = okuKar ?: return
        if (c.uuid != k.uuid || c.instanceId != k.instanceId) return
        baytGeldi(deger)
    }

    // ---------------------------------------------------------------- Bluetooth acik/kapali

    /**
     * Telefonun Bluetooth anahtari izlenir. Android 14+ yigini kendi
     * surecinden yayin yaptigi icin alici EXPORTED kaydedilir (yayin korumali
     * bir sistem yayinidir; baska uygulama taklit edemez).
     */
    private val btAlici = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                BluetoothAdapter.STATE_TURNING_OFF -> kapanisIsle()
                BluetoothAdapter.STATE_OFF -> {
                    kapanisIsle()
                    gunluk("Bluetooth kapatıldı.")
                    durumDegisti()
                }
                BluetoothAdapter.STATE_ON -> {
                    // "istenen" baglanti duruyor: gozcu kendiliginden yeniden kurar.
                    gunluk("Bluetooth açıldı.")
                    durumDegisti()
                }
            }
        }
    }

    /** Adaptor kapanirken tarama ve GATT zaten sistemce dusurulur; uygulama durumu da temizlenir. */
    private fun kapanisIsle() {
        taramaIsi?.cancel()
        taraniyor = false
        gattKapat()
        setDurum(BagDurum.KOPUK)
    }

    init {
        ContextCompat.registerReceiver(
            baglam, btAlici, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            null, isleyici, ContextCompat.RECEIVER_EXPORTED
        )
        kapsam.launch { gozcu() }
        kapsam.launch { sagligiIzle() }
    }

    // ---------------------------------------------------------------- yardimcilar

    private fun izinVar(izin: String) =
        ContextCompat.checkSelfPermission(baglam, izin) == PackageManager.PERMISSION_GRANTED

    fun izinlerVar(): Boolean =
        izinVar(Manifest.permission.BLUETOOTH_CONNECT) && izinVar(Manifest.permission.BLUETOOTH_SCAN)

    /** null: Bluetooth kullanilabilir; degilse engelin turu (arayuz metni dile gore secer). */
    fun engel(): BleEngel? = when {
        adaptor == null -> BleEngel.YOK
        !izinlerVar() -> BleEngel.IZIN
        adaptor?.isEnabled != true -> BleEngel.KAPALI
        else -> null
    }

    /** null: kullanilabilir; degilse nedeni (konsol notu ve son hata icin). */
    fun kullanilabilirlik(): String? = when (engel()) {
        BleEngel.YOK -> "Bu telefonda Bluetooth yok."
        BleEngel.IZIN -> "Bluetooth izni verilmedi."
        BleEngel.KAPALI -> "Bluetooth kapalı."
        null -> null
    }

    private fun setDurum(d: BagDurum) {
        if (durum == d) return
        durum = d
        durumDegisti()
    }

    private fun hataKur(mesaj: String) {
        if (sonHata == mesaj) return
        sonHata = mesaj
        durumDegisti()
    }

    /** Son kullanilan cihaz (ayarlardan): baglanmadan once de arayuzde gorunsun. */
    fun hatirla(adres: String, ad: String) {
        isleyici.post {
            if (sonAdres.isEmpty()) sonAdres = adres.uppercase(Locale.ROOT)
            if (sonAd.isEmpty()) sonAd = ad
        }
    }

    /** Uygun cihazlar (HWS...) basta, sonra sinyal gucune gore. */
    fun sonuclar(): List<BleHedef> = synchronized(sonuclar) { sonuclar.values.toList() }
        .sortedWith(compareByDescending<BleHedef> { it.uygun }.thenByDescending { it.rssi })

    // ---------------------------------------------------------------- tarama

    private val taramaGeriCagri = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            isleyici.post { sonucIsle(result) }
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            isleyici.post { results.forEach { sonucIsle(it) } }
        }

        override fun onScanFailed(errorCode: Int) {
            isleyici.post {
                taramaIsi?.cancel()
                taraniyor = false
                hataKur("tarama hatası (kod $errorCode)")
                gunluk(
                    "Tarama hatası (kod $errorCode)" +
                        if (errorCode == SCAN_FAILED_APPLICATION_REGISTRATION_FAILED) {
                            ": Android taramayı geçici olarak engelledi; birkaç saniye sonra yeniden deneyin."
                        } else "."
                )
                durumDegisti()
            }
        }
    }

    /**
     * 15 saniye reklam dinler. Cihaz reklamda servis UUID'si bildirmedigi icin
     * filtre kullanilmaz: adi olan TUM cihazlar listelenir, HWS ile baslayanlar
     * ("uygun") basta durur.
     */
    fun tara() {
        kapsam.launch {
            kullanilabilirlik()?.let { neden ->
                gunluk("Bluetooth kullanılamıyor: $neden")
                hataKur(neden)
                return@launch
            }
            if (taraniyor) return@launch
            val tarayici = adaptor?.bluetoothLeScanner ?: run {
                gunluk("Bluetooth tarayıcısı kullanılamıyor.")
                return@launch
            }
            synchronized(sonuclar) { sonuclar.clear() }
            val ayar = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            val sonuc = runCatching { tarayici.startScan(null, ayar, taramaGeriCagri) }
            if (sonuc.isFailure) {
                gunluk("Tarama başlatılamadı: ${sonuc.exceptionOrNull()?.message}")
                return@launch
            }
            taraniyor = true
            hataKur("")
            gunluk("BLE taraması başladı.")
            durumDegisti()
            taramaIsi?.cancel()
            taramaIsi = launch {
                delay(TARAMA_SURESI_MS)
                taramayiDurdurIc()
            }
        }
    }

    fun taramayiDurdur() {
        kapsam.launch { taramayiDurdurIc() }
    }

    private fun taramayiDurdurIc() {
        taramaIsi?.cancel()
        taramaIsi = null
        if (!taraniyor) return
        runCatching { adaptor?.bluetoothLeScanner?.stopScan(taramaGeriCagri) }
        taraniyor = false
        durumDegisti()
    }

    private fun sonucIsle(r: ScanResult) {
        if (!taraniyor) return
        val ad = r.scanRecord?.deviceName ?: runCatching { r.device.name }.getOrNull() ?: ""
        val uuidler = r.scanRecord?.serviceUuids?.map { it.uuid }.orEmpty()
        val uygun = ad.uppercase(Locale.ROOT).startsWith(AD_ON_EKI) || SERVIS_FFE0 in uuidler
        if (ad.isEmpty() && !uygun) return
        val gosterilen = ad.ifEmpty { "(adsız)" }
        val adres = r.device.address
        val servisler = uuidler.map { kisaUuid(it) }
        val gorulmus: Boolean
        synchronized(sonuclar) {
            gorulmus = sonuclar.containsKey(adres)
            sonuclar[adres] = BleHedef(gosterilen, adres, r.rssi, uygun, servisler)
        }
        // Aday cihazin reklamda bildirdigi servisler gunluge yazilir.
        if (uygun && !gorulmus) {
            val liste = if (servisler.isEmpty()) "reklamda servis bildirilmiyor" else servisler.joinToString(", ")
            gunluk("Bulundu: $gosterilen ($adres) -> $liste")
        }
        // Yeni cihaz hemen gorunsun; sinyal gucu degisimleri saniyelik tazelemede gelir.
        if (!gorulmus) durumDegisti()
    }

    // ---------------------------------------------------------------- baglanti

    /**
     * Adrese baglanir; servis/karakteristikler bulunur ve bildirim aboneligi
     * acilir. Baglanti ancak bildirim tanimlayicisi (CCCD) onaylaninca "bagli"
     * sayilir.
     */
    fun baglan(adres: String, ad: String) {
        kapsam.launch {
            oturum++
            bekleyenleriIptal()   // suren bir deneme varsa hemen biter
            taramayiDurdurIc()
            istenen = true
            sonAdres = adres.uppercase(Locale.ROOT)
            if (ad.isNotEmpty()) sonAd = ad
            var bekleme = 0
            while (aciliyor && bekleme < 100) {
                delay(100); bekleme++
            }
            ac(sonAdres)
        }
    }

    /** Baglantiyi keser. [unut]: kullanici kesti, yeniden baglanilmaz. */
    fun kes(unut: Boolean) {
        kapsam.launch {
            oturum++
            if (unut) istenen = false
            gattKapat()
            setDurum(BagDurum.KOPUK)
            if (unut) gunluk("BLE bağlantısı kullanıcı tarafından kesildi.")
        }
    }

    private suspend fun ac(adres: String): Boolean {
        if (aciliyor) return false
        aciliyor = true
        try {
            return acIc(adres, oturum)
        } finally {
            aciliyor = false
        }
    }

    private suspend fun acIc(adres: String, no: Int): Boolean {
        kullanilabilirlik()?.let { neden ->
            setDurum(BagDurum.KOPUK)
            hataKur(neden)
            gunluk("Bluetooth kullanılamıyor: $neden")
            return false
        }
        val a = adaptor ?: return false
        if (!BluetoothAdapter.checkBluetoothAddress(adres)) {
            setDurum(BagDurum.KOPUK)
            gunluk("Geçersiz BLE adresi: $adres")
            return false
        }
        setDurum(BagDurum.BAGLANIYOR)
        gunluk("BLE bağlanılıyor: $adres")

        var g = baglanmayiDene(a, adres, no)
        if (g == null && oturum == no && istenen && sonBaglantiHatasi != "iptal edildi") {
            // Android cihazi henuz tanimiyorsa (onbellekte yoksa) once gormesi
            // gerekir: kisa bir tarama yapilip bir kez daha denenir.
            gunluk("BLE: cihaz görünmüyor, kısa tarama yapılıyor...")
            if (adresiTara(adres) && oturum == no) g = baglanmayiDene(a, adres, no)
        }
        if (oturum != no) return false
        if (g == null) {
            setDurum(BagDurum.KOPUK)
            hataKur(sonBaglantiHatasi)
            gunluk("BLE bağlantısı kurulamadı: $sonBaglantiHatasi")
            return false
        }

        // MTU: daha buyuk bildirim parcalari (cerceve ~18 yerine ~2 parcada gelir).
        // Yanit gelmezse varsayilan 23 ile surulur.
        islem(Tur.MTU, 5_000) { g.requestMtu(247) }
        if (!halaBagli(g, no)) return kurulumKoptu(g, no)

        // Cihazin TUM GATT tablosu okunur.
        val kesif = islem(Tur.KESIF, 20_000) { g.discoverServices() }
        if (!halaBagli(g, no)) return kurulumKoptu(g, no)
        val servisler = g.services.orEmpty()
        if (kesif != BluetoothGatt.GATT_SUCCESS || servisler.isEmpty()) {
            val mesaj = when (kesif) {
                null -> "yanıt gelmedi"
                BluetoothGatt.GATT_SUCCESS -> "servis listesi boş"
                else -> "durum $kesif"
            }
            gattKapat()
            setDurum(BagDurum.KOPUK)
            hataKur(mesaj)
            gunluk("GATT servisleri okunamadı: $mesaj")
            gunluk(
                "İpucu: cihaz başka bir cihaza (PC'ye ya da başka bir telefona) bağlıysa " +
                    "ikinci bağlantıyı kabul etmez."
            )
            return false
        }

        val kanal = kanalBul(g, servisler, no)
        if (!halaBagli(g, no)) return kurulumKoptu(g, no)
        if (kanal == null) {
            gattKapat()
            setDurum(BagDurum.KOPUK)
            hataKur("veri karakteristiği bulunamadı")
            gunluk("Cihazda bildirim gönderebilen bir karakteristik bulunamadı.")
            return false
        }
        val (bildirim, yazma, servisAdi) = kanal
        okuKar = bildirim
        yazKar = yazma
        sonAdres = adres
        hataKur("")
        setDurum(BagDurum.BAGLI)
        gunluk("Veri akışı açıldı, BLE bağlantısı hazır (servis $servisAdi, MTU $mtu).")
        return true
    }

    private fun halaBagli(g: BluetoothGatt, no: Int) = oturum == no && gatt === g && gattBagli

    private fun kurulumKoptu(g: BluetoothGatt, no: Int): Boolean {
        if (gatt === g) gattKapat()
        // Kullanici kesti ya da baska cihaz secti: sessizce biter.
        if (oturum != no || !istenen) return false
        setDurum(BagDurum.KOPUK)
        hataKur("bağlantı kurulum sırasında koptu")
        gunluk("BLE bağlantısı kurulum sırasında koptu.")
        return false
    }

    /**
     * connectGatt + baglanti geri cagrisi. Android'in bilinen 133 hatasi cogu
     * zaman hemen gelir ve ikinci denemede gecer: hizli 133'te iki kez daha
     * denenir.
     */
    private suspend fun baglanmayiDene(a: BluetoothAdapter, adres: String, no: Int): BluetoothGatt? {
        for (deneme in 1..3) {
            if (oturum != no) return null
            gattKapat()
            val cihaz = try {
                a.getRemoteDevice(adres)
            } catch (e: IllegalArgumentException) {
                sonBaglantiHatasi = "geçersiz adres"
                return null
            }
            val bekle = CompletableDeferred<Int>()
            baglantiBekleyen = bekle
            val baslangic = SystemClock.elapsedRealtime()
            val g = try {
                cihaz.connectGatt(
                    baglam, false, geriCagri, BluetoothDevice.TRANSPORT_LE,
                    BluetoothDevice.PHY_LE_1M_MASK, isleyici
                )
            } catch (e: Exception) {
                Log.w(ETIKET, "connectGatt", e)
                null
            }
            if (g == null) {
                baglantiBekleyen = null
                sonBaglantiHatasi = "connectGatt başarısız"
                return null
            }
            gatt = g
            gattBagli = false
            val kod = withTimeoutOrNull(BAGLANTI_ZAMAN_ASIMI_MS) { bekle.await() }
            baglantiBekleyen = null
            if (kod == BluetoothGatt.GATT_SUCCESS && gatt === g && gattBagli) return g
            val sure = SystemClock.elapsedRealtime() - baslangic
            sonBaglantiHatasi = when (kod) {
                null -> "zaman aşımı (cihaz kapsama alanında değil ya da kapalı)"
                -2 -> "iptal edildi"
                -1 -> "cihaz bağlantıyı kapattı"
                else -> "durum $kod"
            }
            if (gatt === g) gattKapat()
            if (kod == -2 || oturum != no || !istenen) return null
            if (kod == 133 && sure < 5_000 && deneme < 3) {
                gunluk("GATT 133 hatası, yeniden deneniyor (${deneme}/2)...")
                delay(600)
                continue
            }
            return null
        }
        return null
    }

    /** Android'in cihazi gormesi icin adres suzgecli kisa tarama (ekran kapaliyken de calisir). */
    private suspend fun adresiTara(adres: String): Boolean {
        if (!izinVar(Manifest.permission.BLUETOOTH_SCAN)) return false
        val tarayici = adaptor?.bluetoothLeScanner ?: return false
        val bulundu = CompletableDeferred<Boolean>()
        adresTaramasi = bulundu
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (result.device.address.equals(adres, ignoreCase = true)) bulundu.complete(true)
            }

            override fun onScanFailed(errorCode: Int) {
                bulundu.complete(false)
            }
        }
        val filtre = listOf(ScanFilter.Builder().setDeviceAddress(adres).build())
        val ayar = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        if (runCatching { tarayici.startScan(filtre, ayar, cb) }.isFailure) {
            adresTaramasi = null
            return false
        }
        val sonuc = withTimeoutOrNull(8_000) { bulundu.await() } ?: false
        runCatching { tarayici.stopScan(cb) }
        adresTaramasi = null
        return sonuc
    }

    /**
     * Veri (bildirim) ve komut (yazma) karakteristiklerini bulur. Servis
     * sirasi: once bilinen seri profilleri, sonra genel olmayan digerleri.
     * Cihaza hicbir sey YAZILMAZ (yalnizca bildirim tanimlayicisi acilir).
     */
    private suspend fun kanalBul(
        g: BluetoothGatt, servisler: List<BluetoothGattService>, no: Int,
    ): Triple<BluetoothGattCharacteristic, BluetoothGattCharacteristic, String>? {
        val sirali = mutableListOf<BluetoothGattService>()
        val eklendi = mutableSetOf<UUID>()
        for (hedef in BILINEN_SERVISLER) {
            for (srv in servisler) if (srv.uuid == hedef && eklendi.add(hedef)) sirali += srv
        }
        for (srv in servisler) {
            if (srv.uuid in eklendi || srv.uuid in GENEL_SERVISLER) continue
            sirali += srv
        }
        gunluk("GATT: ${servisler.size} servis bulundu.")

        for (srv in sirali) {
            val servisAdi = kisaUuid(srv.uuid)
            val karakterler = srv.characteristics.orEmpty()
            gunluk(
                "GATT: servis $servisAdi -> " +
                    karakterler.joinToString(", ") { kisaUuid(it.uuid) + ozellikMetni(it.properties) }
            )
            // Bildirim kanali: once bilinenler, sonra sirayla hepsi.
            val sira = mutableListOf<Int>()
            val secildi = mutableSetOf<Int>()
            for (hedef in BILINEN_BILDIRIM) {
                karakterler.forEachIndexed { i, k -> if (k.uuid == hedef && secildi.add(i)) sira += i }
            }
            for (i in karakterler.indices) if (secildi.add(i)) sira += i
            for (i in sira) {
                if (!halaBagli(g, no)) return null
                val kar = karakterler[i]
                if (!bildirimAc(g, kar)) continue
                val yazma = yazmaKanali(karakterler, kar)
                gunluk(
                    "GATT: veri kanalı ${kisaUuid(kar.uuid)}, komut kanalı " +
                        "${kisaUuid(yazma.uuid)} (servis $servisAdi)"
                )
                return Triple(kar, yazma, servisAdi)
            }
        }
        return null
    }

    private fun ozellikMetni(p: Int): String {
        val ad = mutableListOf<String>()
        if (p and BluetoothGattCharacteristic.PROPERTY_READ != 0) ad += "oku"
        if (p and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) ad += "yaz"
        if (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) ad += "yaz-yanıtsız"
        if (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) ad += "bildir"
        if (p and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) ad += "belirt"
        return if (ad.isEmpty()) "" else " [" + ad.joinToString(", ") + "]"
    }

    /** Bildirim gonderebilen karakteristikte aboneligi acar (CCCD onayi beklenir). */
    private suspend fun bildirimAc(g: BluetoothGatt, kar: BluetoothGattCharacteristic): Boolean {
        val p = kar.properties
        val bildirim = p and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0
        val belirtme = p and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
        if (!bildirim && !belirtme) return false
        if (!runCatching { g.setCharacteristicNotification(kar, true) }.getOrDefault(false)) return false
        // CCCD onayindan once gelen ilk parca da kaybolmasin.
        okuKar = kar
        val cccd = kar.getDescriptor(CCCD)
        if (cccd == null) {
            gunluk("GATT: ${kisaUuid(kar.uuid)} için CCCD yok; yalnızca yerel bildirim kaydı açıldı.")
            return true
        }
        val deger = if (bildirim) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        val sonuc = islem(Tur.TANIMLAYICI, 5_000) { tanimlayiciYaz(g, cccd, deger) }
        if (sonuc != BluetoothGatt.GATT_SUCCESS) {
            okuKar = null
            runCatching { g.setCharacteristicNotification(kar, false) }
            return false
        }
        return true
    }

    private fun tanimlayiciYaz(g: BluetoothGatt, d: BluetoothGattDescriptor, deger: ByteArray): Boolean =
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(d, deger) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            run {
                d.value = deger
                g.writeDescriptor(d)
            }
        }

    /**
     * Komutlarin yazilacagi karakteristik: bilinen UUID'ler sirayla; yoksa ayni
     * servisteki yazilabilir baska bir karakteristik; o da yoksa veri kanalinin
     * kendisi (HM-10 tipi modullerde okuma ve yazma ayni karakteristiktir).
     */
    private fun yazmaKanali(
        karakterler: List<BluetoothGattCharacteristic>, bildirim: BluetoothGattCharacteristic,
    ): BluetoothGattCharacteristic {
        for (hedef in BILINEN_YAZMA) karakterler.firstOrNull { it.uuid == hedef }?.let { return it }
        val yazilabilir = BluetoothGattCharacteristic.PROPERTY_WRITE or
            BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
        karakterler.firstOrNull { it.uuid != bildirim.uuid && it.properties and yazilabilir != 0 }
            ?.let { return it }
        karakterler.firstOrNull { it.uuid != bildirim.uuid }?.let { return it }
        return bildirim
    }

    // ---------------------------------------------------------------- yazma

    /**
     * Komutu komut kanalina yazar; BLE paketi 20 bayttan uzun olamayacagi icin
     * parcalara bolunur. Yazma basarisizsa baglanti fiilen yoktur: kopuk
     * sayilir, gozcu yeniden kurar.
     */
    suspend fun gonder(b: ByteArray): Boolean = withContext(dagitici) {
        val g = gatt
        val kar = yazKar
        if (g == null || kar == null || durum != BagDurum.BAGLI) return@withContext false
        var i = 0
        while (i < b.size) {
            val parca = b.copyOfRange(i, minOf(i + PARCA, b.size))
            val kod = parcaYaz(g, kar, parca)
            if (kod != BluetoothGatt.GATT_SUCCESS) {
                if (gatt === g) {
                    gunluk("BLE yazma hatası (${if (kod == null) "yanıt yok" else "durum $kod"}); bağlantı kopuk sayılıyor.")
                    kopukIsaretle("yazma başarısız")
                }
                return@withContext false
            }
            i += PARCA
        }
        true
    }

    /** Once yanitsiz yazma (fec7 boyle calisir), olmazsa yanitli yazma denenir. */
    private suspend fun parcaYaz(g: BluetoothGatt, kar: BluetoothGattCharacteristic, parca: ByteArray): Int? {
        var son: Int? = null
        for (tur in listOf(
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE,
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
        )) {
            if (gatt !== g) return son
            son = islem(Tur.YAZMA, 3_000) { karakteristikYaz(g, kar, parca, tur) }
            if (son == BluetoothGatt.GATT_SUCCESS) return son
        }
        return son
    }

    private fun karakteristikYaz(
        g: BluetoothGatt, kar: BluetoothGattCharacteristic, deger: ByteArray, tur: Int,
    ): Boolean = if (Build.VERSION.SDK_INT >= 33) {
        g.writeCharacteristic(kar, deger, tur) == BluetoothStatusCodes.SUCCESS
    } else {
        @Suppress("DEPRECATION")
        run {
            kar.writeType = tur
            kar.value = deger
            g.writeCharacteristic(kar)
        }
    }

    // ---------------------------------------------------------------- kopma

    private fun gattKapat() {
        okuKar = null
        yazKar = null
        gattBagli = false
        sinyal = null
        sinyalOrtalama = Double.NaN
        val g = gatt
        gatt = null
        bekleyenleriIptal()
        if (g != null) {
            runCatching { g.disconnect() }
            runCatching { g.close() }
        }
    }

    /** Bagliyken gelen kopma bildirimi. "istenen" degismez; gozcu yeniden kurar. */
    private fun kopmaIsle(status: Int) {
        val bagliydi = durum != BagDurum.KOPUK
        gattKapat()
        if (!bagliydi) return
        setDurum(BagDurum.KOPUK)
        if (istenen) gunluk("BLE bağlantısı koptu" + if (status != 0) " (durum $status)." else ".")
    }

    /** Baglantiyi kopuk sayar ve temizler (yoklama ya da yazma hatasi). */
    private fun kopukIsaretle(neden: String) {
        val zatenKopuk = gatt == null && durum == BagDurum.KOPUK
        gattKapat()
        if (zatenKopuk) return
        hataKur(neden)
        setDurum(BagDurum.KOPUK)
    }

    // ---------------------------------------------------------------- arka plan donguleri

    /**
     * Kopan ama hala istenen baglantiyi yeniden kurar. Bekleme ard arda
     * basarisizlikta iki katina cikar (en cok 30 sn).
     */
    private suspend fun gozcu() {
        var bekleme = ILK_YENIDEN_MS
        while (true) {
            delay(bekleme)
            try {
                if (!istenen || !otoBaglan || sonAdres.isEmpty() || aciliyor) continue
                if (kullanilabilirlik() != null) continue
                if (durum != BagDurum.KOPUK) {
                    bekleme = ILK_YENIDEN_MS
                    continue
                }
                gunluk("BLE yeniden bağlanma deneniyor...")
                bekleme = if (ac(sonAdres)) ILK_YENIDEN_MS
                else minOf(bekleme * 2, EN_GEC_YENIDEN_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(ETIKET, "gozcu", e)
            }
        }
    }

    /** Her basarili RSSI okumasi (yoklama ya da arayuz istegi) ortalamaya katilir. */
    private fun sinyalIsle(rssi: Int) {
        sinyalOrtalama = if (sinyalOrtalama.isNaN()) rssi.toDouble() else (sinyalOrtalama + rssi) / 2
        sinyal = sinyalOrtalama.roundToInt()
    }

    /**
     * Arayuz ekrandayken sinyali sik (2 sn) gormek ister. Saglik yoklamasindan
     * bagimsiz tek bir okumadir: basarisiz olursa baglanti kopuk SAYILMAZ (o
     * karar yalnizca yoklamanindir). Okuma yalnizca Bluetooth denetleyicisine
     * sorulur; cihaza hicbir sey yazilmaz.
     */
    fun sinyalOku() {
        kapsam.launch {
            val g = gatt ?: return@launch
            if (durum != BagDurum.BAGLI || sinyalOkunuyor) return@launch
            sinyalOkunuyor = true
            try {
                islem(Tur.RSSI, 3_000) { g.readRemoteRssi() }
            } finally {
                sinyalOkunuyor = false
            }
        }
    }

    /**
     * Yan etkisiz yoklama: 10 sn'de bir uzak RSSI okunur (yalnizca Bluetooth
     * denetleyicisine sorulur, cihaza hicbir sey yazilmaz). Baglanti olmusse
     * okuma basarisiz olur; bir kez daha denenir, yine olmazsa kopuk sayilir.
     */
    private suspend fun sagligiIzle() {
        while (true) {
            delay(SAGLIK_ARALIK_MS)
            try {
                val g = gatt ?: continue
                if (durum != BagDurum.BAGLI) continue
                var kod = islem(Tur.RSSI, 5_000) { g.readRemoteRssi() }
                if (gatt !== g || durum != BagDurum.BAGLI) continue
                if (kod != BluetoothGatt.GATT_SUCCESS) {
                    delay(500)
                    if (gatt !== g || durum != BagDurum.BAGLI) continue
                    kod = islem(Tur.RSSI, 5_000) { g.readRemoteRssi() }
                    if (gatt !== g || durum != BagDurum.BAGLI) continue
                }
                if (kod != BluetoothGatt.GATT_SUCCESS) {
                    gunluk(
                        "BLE bağlantısı yanıt vermiyor (" +
                            (if (kod == null) "yanıt yok" else "durum $kod") + "); kopuk sayılıyor."
                    )
                    kopukIsaretle("bağlantı yanıt vermiyor")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(ETIKET, "saglik", e)
            }
        }
    }
}
