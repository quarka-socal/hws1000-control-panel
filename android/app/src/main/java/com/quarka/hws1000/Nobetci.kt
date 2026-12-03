package com.quarka.hws1000

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Nobetci: oldurulen sureci geri getirir.
 *
 * On plan servisi + uyanik tutma kilidi kisa oturumlarda yetiyor; ama Honor/
 * MagicOS'un kendi guc yoneticisi telefon uzun sure kullanilmayinca sureci
 * TUMDEN oldurebiliyor (SCD41 uygulamasinda gece boyu yasandi). Sistemin alarm
 * saati uygulamadan bagimsizdir: kayit acikken 10 dakikada bir (servis
 * beklenmedik sekilde olunce 30 sn sonra) alarm kurulur; alarm surec olmusse
 * yeni bir surec baslatir, [Merkez] yarim kalan kaydi AYNI dosyadan surdurur ve
 * baglantiyi geri kurar.
 *
 * Tam zamanli alarm (USE_EXACT_ALARM) kullanilir: Doze'da da calisir ve arka
 * plandan on plan servisi baslatma hakki verir. Izin yoksa yaklasik alarma
 * dusulur (o zaman pil istisnasi gerekir).
 *
 * Ayrica: telefon acilisi (kullanici "telefon yeniden baslarsa surdur"
 * dediyse) ve uygulama guncellemesi (kayit acikken yeni surum kurulursa) ayni
 * yoldan surdurulur.
 */
class Nobetci : BroadcastReceiver() {

    companion object {
        const val EYLEM = "com.quarka.hws1000.NOBET"
        private const val ISTEK_KODU = 7401
        const val ARALIK_MS = 10 * 60_000L
        const val HIZLI_MS = 30_000L

        private fun bekleyen(baglam: Context): PendingIntent = PendingIntent.getBroadcast(
            baglam, ISTEK_KODU,
            Intent(baglam, Nobetci::class.java).setAction(EYLEM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        /** Bir sonraki nobeti kurar (varsa oncekinin yerine gecer). */
        fun kur(baglam: Context, gecikmeMs: Long = ARALIK_MS) {
            val am = baglam.getSystemService(AlarmManager::class.java) ?: return
            val zaman = System.currentTimeMillis() + gecikmeMs
            runCatching {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, bekleyen(baglam))
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, bekleyen(baglam))
                }
            }.onFailure { Log.w("HWS1000-Nobet", "alarm kurulamadi: ${it.message}") }
        }

        fun iptal(baglam: Context) {
            val am = baglam.getSystemService(AlarmManager::class.java) ?: return
            runCatching { am.cancel(bekleyen(baglam)) }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && !Ayarlar.bootSurdur(app)) return
        if (!Ayarlar.isIsteniyor(app)) {
            iptal(app)
            return
        }
        Log.i("HWS1000-Nobet", "nobet (${intent.action}): servis denetleniyor")
        // Surec yeni dogduysa Merkez burada kurulur: kayit ayni dosyadan surer.
        Merkez.al(app)
        MerkezServisi.baslat(app)
        kur(app)
    }
}
