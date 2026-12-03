package com.quarka.hws1000

import android.annotation.SuppressLint
import android.content.Context

/**
 * Surec oldurulup yeniden dogdugunda kaldigi yerden devam edebilmek icin
 * diskte tutulanlar (PC: ayarlar.go Settings — alanlar ve varsayilanlar ayni).
 *
 * Yazim [kaydet] ile ve EŞZAMANLI (commit) yapilir: kayit acilir acilmaz
 * surec olurse "kayit acikti, su dosyaya yaziyordu" bilgisi diskte olmalidir.
 */
class Ayarlar(baglam: Context) {

    companion object {
        private const val DOSYA = "ayarlar"

        private fun prefs(baglam: Context) =
            baglam.getSharedPreferences(DOSYA, Context.MODE_PRIVATE)

        /**
         * Arka plan isinin surmesi gerekiyor mu: kayit acik ya da kendiliginden
         * yeniden kurulacak bir baglanti isteniyor. Nobetci ve servis yeni dogmus
         * bir surecte calisir, bellekteki duruma guvenemez; bu yuzden diskten okur.
         */
        fun isIsteniyor(baglam: Context): Boolean = prefs(baglam).let {
            it.getBoolean("kayitAcik", false) || it.getBoolean("gnssAcik", false) ||
                (it.getBoolean("bleIsteniyor", false) && it.getBoolean("otoBaglan", true))
        }

        /** Telefon acilinca yarim kalan kayit kendiliginden surdurulsun mu (kullanici secer). */
        fun bootSurdur(baglam: Context): Boolean = prefs(baglam).getBoolean("bootSurdur", false)
    }

    private val p = prefs(baglam)

    @Volatile var otoBaglan: Boolean = p.getBoolean("otoBaglan", true)
    @Volatile var bleAdres: String = p.getString("bleAdres", "") ?: ""
    @Volatile var bleAd: String = p.getString("bleAd", "") ?: ""
    @Volatile var bleIsteniyor: Boolean = p.getBoolean("bleIsteniyor", false)

    @Volatile var kayitAcik: Boolean = p.getBoolean("kayitAcik", false)
    @Volatile var kayitAdi: String = p.getString("kayitAdi", "") ?: ""

    /** Saniyelik konum kaydi; olcum kaydindan bagimsizdir. */
    @Volatile var gnssAcik: Boolean = p.getBoolean("gnssAcik", false)
    @Volatile var gnssAdi: String = p.getString("gnssAdi", "") ?: ""

    /** Kac saniyede bir olcum satiri yazilir; 0 = gelen her cerceve. */
    @Volatile var kayitAraligi: Int = p.getInt("kayitAraligi", 0).coerceAtLeast(0)

    /**
     * Cihazin kendiliginden gonderme araligi (sn). Baglanti kurulunca cihaza
     * AT+AutoSend=<bu deger> yazilir: FW 1.40 yeni oturumda akisi kendiliginden
     * surdurmuyor.
     */
    @Volatile var gondermeAraligi: Int =
        p.getInt("gondermeAraligi", 2).let { if (it < 1 || it > 3600) 2 else it }

    /** Baglanti kurulunca akis baslatma komutu gonderilsin mi. */
    @Volatile var akisKendiliginden: Boolean = p.getBoolean("akisKendiliginden", true)

    /** Telefon yeniden baslarsa acik kayit kendiliginden surdurulsun mu. */
    @Volatile var bootSurdur: Boolean = p.getBoolean("bootSurdur", false)

    /** Yalnizca merkez is parcacigindan cagrilir (ana is parcacigini bekletmez). */
    @SuppressLint("ApplySharedPref")
    @Synchronized
    fun kaydet() {
        p.edit()
            .putBoolean("otoBaglan", otoBaglan)
            .putString("bleAdres", bleAdres)
            .putString("bleAd", bleAd)
            .putBoolean("bleIsteniyor", bleIsteniyor)
            .putBoolean("kayitAcik", kayitAcik)
            .putString("kayitAdi", kayitAdi)
            .putBoolean("gnssAcik", gnssAcik)
            .putString("gnssAdi", gnssAdi)
            .putInt("kayitAraligi", kayitAraligi)
            .putInt("gondermeAraligi", gondermeAraligi)
            .putBoolean("akisKendiliginden", akisKendiliginden)
            .putBoolean("bootSurdur", bootSurdur)
            .commit()
    }
}
