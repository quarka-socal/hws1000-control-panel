package com.quarka.hws1000

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.quarka.hws1000.ble.BagDurum
import com.quarka.hws1000.ui.Metinler
import com.quarka.hws1000.ui.metinler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * On plan servisi (connectedDevice): BLE baglantisi istenirken ya da kayit
 * acikken calisir ve sureci "kullanicinin gordugu" duzeyde tutar; Android
 * onu dondurmaz. Kalici bildirim canli ozet gosterir.
 *
 * Kayit acikken PARTIAL_WAKE_LOCK tutar: ekran kapaliyken islemci uyumaz,
 * saniyelik GNSS satiri ve BLE okuma kesintisiz surer. Kayit kapaninca
 * kilit birakilir.
 *
 * START_STICKY: sistem oldururse geri getirir; surec tumden olurse nobetci
 * ([Nobetci]) geri getirir. Asil is [Merkez]'dedir; bu sinif yalnizca
 * sureci ayakta tutar.
 */
class MerkezServisi : Service() {

    companion object {
        private const val ETIKET = "HWS1000-Servis"
        private const val KANAL = "canli_kayit"
        private const val BILDIRIM_NO = 4201
        private const val KILIT_ETIKETI = "hws1000:kayit"

        fun baslat(baglam: Context) {
            runCatching {
                ContextCompat.startForegroundService(baglam, Intent(baglam, MerkezServisi::class.java))
            }.onFailure {
                // Arka plandan baslatma reddedilebilir (pil istisnasi yoksa);
                // uygulama one gelince ya da nobetci calisinca yeniden denenir.
                Log.w(ETIKET, "servis baslatilamadi: ${it.message}")
            }
        }

        fun durdur(baglam: Context) {
            runCatching { baglam.stopService(Intent(baglam, MerkezServisi::class.java)) }
        }
    }

    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var kilit: PowerManager.WakeLock? = null
    private var izleniyor = false
    private var onPlanda = false
    private var sonAnahtar = ""
    private var sonGuncellemeMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        kanalOlustur()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val merkez = Merkez.al(applicationContext)
        // Her baslatma isteginde yeniden on plana cikilir (Android 5 sn icinde bekler).
        if (!onPlanaCik(bildirimOlustur(merkez.durum.value))) {
            // connectedDevice on kosulu saglanamadi (Bluetooth izni geri alinmis):
            // cokmek yerine geri cekilinir; uygulama calismaya devam eder.
            stopSelf()
            return START_NOT_STICKY
        }
        onPlanda = true
        if (!izleniyor) {
            izleniyor = true
            kapsam.launch {
                merkez.durum.collect { d ->
                    kilitAyarla(d.kayit.acik || d.gnss.acik)
                    bildirimTazele(d)
                }
            }
        }
        Nobetci.kur(this)
        return START_STICKY
    }

    /**
     * Kullanici uygulamayi gorev listesinden kaldirdi: servis surer. Ureticinin
     * guc yoneticisi sureci yine de olduruse nobetci kisa surede geri getirir.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (Ayarlar.isIsteniyor(this)) Nobetci.kur(this, Nobetci.HIZLI_MS)
    }

    override fun onDestroy() {
        kapsam.cancel()
        kilitBirak()
        // Is hala istenirken oluyorsak (sistem durdurdu) kisa sure sonra geri gelinir.
        if (onPlanda && Ayarlar.isIsteniyor(this)) Nobetci.kur(this, Nobetci.HIZLI_MS)
        super.onDestroy()
    }

    private fun onPlanaCik(b: Notification): Boolean = try {
        startForeground(BILDIRIM_NO, b, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        true
    } catch (e: Exception) {
        Log.w(ETIKET, "on plana cikilamadi: ${e.message}")
        false
    }

    // ------------------------------------------------ uyanik tutma

    /**
     * Zaman asimi verilmez: kilidin omru kaydin omrudur ve kayit kapaninca
     * (ya da servis olunce) mutlaka birakilir. Sabit bir zaman asimi gece boyu
     * suren kaydi ortasinda keserdi.
     */
    @SuppressLint("WakelockTimeout")
    private fun kilitAyarla(gerekli: Boolean) {
        if (!gerekli) {
            kilitBirak()
            return
        }
        if (kilit?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        kilit = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, KILIT_ETIKETI).apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
    }

    private fun kilitBirak() {
        kilit?.let { k -> runCatching { if (k.isHeld) k.release() } }
        kilit = null
    }

    // ------------------------------------------------ bildirim

    /** Bildirim metinleri arayuzle ayni dilde (kullanicinin secimi). */
    private fun metin(): Metinler = metinler(Tercihler.al(applicationContext).dil.value)

    /**
     * Kanal her servis acilisinda yeniden bildirilir: ayni kimlikle cagri,
     * kanalin adini ve aciklamasini etkin dile gunceller (onemi degismez).
     */
    private fun kanalOlustur() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val s = metin()
        nm.createNotificationChannel(
            NotificationChannel(KANAL, s.BILDIRIM_KANALI, NotificationManager.IMPORTANCE_LOW).apply {
                description = s.BILDIRIM_KANALI_ACIKLAMA
                setShowBadge(false)
            }
        )
    }

    /** Durum degisince hemen, sayaclar icin en cok 5 sn'de bir tazelenir. */
    private fun bildirimTazele(d: DurumOzeti) {
        val simdi = SystemClock.elapsedRealtime()
        val anahtar = "${d.ble.durum}|${d.ble.istenen}|${d.kayit.acik}|${d.gnss.acik}|${d.gnss.konumVar}|" +
            Tercihler.al(applicationContext).dil.value
        if (anahtar == sonAnahtar && simdi - sonGuncellemeMs < 5_000) return
        sonAnahtar = anahtar
        sonGuncellemeMs = simdi
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(BILDIRIM_NO, bildirimOlustur(d)) }
    }

    private fun bildirimOlustur(d: DurumOzeti): Notification {
        val s = metin()
        val baglanti = when (d.ble.durum) {
            BagDurum.BAGLI -> s.BILDIRIM_BLE_BAGLI
            BagDurum.BAGLANIYOR -> s.BILDIRIM_BAGLANIYOR
            BagDurum.KOPUK -> if (d.ble.istenen) s.BILDIRIM_KOPTU else s.BILDIRIM_BAGLANTI_YOK
        }
        val parcalar = mutableListOf<String>()
        parcalar += if (d.cerceveSay > 0) s.CERCEVE_SAYISI(d.cerceveSay) else s.VERI_BEKLENIYOR
        if (d.kayit.acik) parcalar += s.BILDIRIM_KAYIT(d.kayit.satir)
        if (d.gnss.acik) parcalar += s.BILDIRIM_GNSS(d.gnss.satir, d.gnss.konumVar)
        val ac = PendingIntent.getActivity(
            this, 0,
            Intent(this, AnaEtkinlik::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle("HWS1000 · $baglanti")
            .setContentText(parcalar.joinToString(" · "))
            .setContentIntent(ac)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
