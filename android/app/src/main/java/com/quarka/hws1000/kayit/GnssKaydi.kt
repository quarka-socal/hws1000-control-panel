package com.quarka.hws1000.kayit

import com.quarka.hws1000.veri.Olcum
import com.quarka.hws1000.veri.dosyaDamgasi
import com.quarka.hws1000.veri.ekAlanMetni
import com.quarka.hws1000.veri.konumVar
import com.quarka.hws1000.veri.ondalik
import com.quarka.hws1000.veri.tarihSaat
import com.quarka.hws1000.veri.tarihSaatOku
import java.io.File
import java.io.IOException

/**
 * Yalnizca konum alanlarini SANIYEDE BIR yazan ikinci kayit (PC: gnss.go).
 *
 * Olcum kaydindan bagimsizdir: ikisi ayni anda acik olabilir, her birinin
 * kendi dosyasi ve sayaci vardir. Dosya: gnss_YYYYAAGG_SSDDss.csv
 *
 * DOSYADA YALNIZCA GERCEK FIX SATIRLARI VARDIR. Cihaz uyduyu goremedigi
 * surece LATI/LONGI gondermiyor (olculdu) ya da 0.000000 gonderiyor; o
 * saniyelerde satir yazilmaz, ize bosluk birakilir. Iki satir arasindaki
 * sure "bosluk_sn" kolonundadir (kesintisiz kayitta 1.0).
 *
 * Her satir yazildigi anda diske indirilir (fsync).
 */
class GnssKaydi(val klasor: File) {

    companion object {
        /**
         * Yeni dosyalarin kolon sirasi. Surdurulen dosyanin kendi basligi
         * kullanilir (eski kayitlarda bosluk_sn yoktur).
         */
        val GNSS_KOLONLARI = listOf(
            "tarih_saat", "cihaz_id", "enlem", "boylam", "yukseklik",
            "cihaz_saati", "cerceve_yasi_sn", "bosluk_sn", "diger_alanlar",
        )

        fun gnssBasligi(): String = GNSS_KOLONLARI.joinToString(",") + "\n"
    }

    private var aktifMi = false
    private var adi = ""
    private var satirSayisi = 0
    private var hataMetni = ""
    private var kolonlar: List<String> = GNSS_KOLONLARI
    /** Son yazilan satirin ani (epoch ms); null = henuz yok. */
    private var sonSatirAni: Long? = null
    /** 1.5 sn'den uzun aralik sayisi (konum kaybi) ve en uzunu (sn). */
    private var bosluk = 0
    private var enUzunBosluk = 0.0
    private var yazici: SatirYazici? = null

    @get:Synchronized val aktif: Boolean get() = aktifMi
    @get:Synchronized val ad: String get() = adi
    @get:Synchronized val satir: Int get() = satirSayisi
    @get:Synchronized val hata: String get() = hataMetni

    /** Yeni bir GNSS dosyasi acar. */
    @Synchronized
    @Throws(IOException::class)
    fun baslat(simdiMs: Long = System.currentTimeMillis()): String {
        if (aktifMi) return adi
        return ac("gnss_" + dosyaDamgasi(simdiMs), yeni = true)
    }

    /** Yarim kalmis GNSS dosyasina ekleme kipinde devam eder; baslik tekrarlanmaz. */
    @Synchronized
    @Throws(IOException::class)
    fun surdur(oturumAdi: String): String {
        if (aktifMi) return adi
        if (!File(klasor, "$oturumAdi.csv").exists()) throw IOException("GNSS kayıt dosyası bulunamadı")
        return ac(oturumAdi, yeni = false)
    }

    private fun ac(oturumAdi: String, yeni: Boolean): String {
        try {
            if (!klasor.isDirectory && !klasor.mkdirs()) throw IOException("kayıt klasörü açılamadı: $klasor")
            val yol = File(klasor, "$oturumAdi.csv")
            var k = GNSS_KOLONLARI
            var sonAn: Long? = null
            var basligiYaz = yeni
            if (!yeni) {
                // Surdurulen dosyanin kendi kolonlari ve son satirinin ani
                // okunur: eski bicimli dosyalar bozulmaz ve yeniden baslatmanin
                // olusturdugu bosluk da bosluk_sn kolonunda gorunur.
                if (satirSonunuTamamla(yol)) {
                    val (ilk, son) = ilkVeSonSatir(yol)
                    val baslik = ilk.trim().split(",")
                    if (baslik.isNotEmpty() && baslik != listOf("")) k = baslik
                    if (son != null) sonAn = tarihSaatOku(son.split(",")[0].trim())
                } else {
                    basligiYaz = true   // bos dosya: baslik yazilamadan olunmus
                }
            }
            val y = SatirYazici(yol)
            if (basligiYaz) {
                try {
                    y.yaz(gnssBasligi())
                } catch (e: IOException) {
                    y.close(); throw e
                }
            }
            yazici = y
            aktifMi = true
            adi = oturumAdi
            satirSayisi = 0
            hataMetni = ""
            kolonlar = k
            sonSatirAni = sonAn
            bosluk = 0
            enUzunBosluk = 0.0
            return oturumAdi
        } catch (e: IOException) {
            hataMetni = e.message ?: "dosya açılamadı"
            throw e
        }
    }

    @Synchronized
    fun durdur() {
        if (!aktifMi) return
        aktifMi = false
        runCatching { yazici?.close() }
        yazici = null
    }

    /**
     * Bir saniyelik satiri yazar. [yasMs] son cercevenin yasidir.
     * KONUM YOKSA SATIR YAZILMAZ (false doner).
     */
    @Synchronized
    fun yaz(o: Olcum?, simdiMs: Long, yasMs: Long): Boolean {
        if (o == null || !konumVar(o)) return false
        val y = yazici
        if (!aktifMi || y == null) return false
        val oncekiAn = sonSatirAni
        val boslukSn = if (oncekiAn != null) (simdiMs - oncekiAn) / 1000.0 else 0.0
        val hucreler = kolonlar.map { kolon ->
            when (kolon) {
                "tarih_saat" -> tarihSaat(simdiMs)
                "cihaz_id" -> csvKacir(o.cihazId)
                "enlem" -> csvKacir(o.deger["LATI"] ?: "")
                "boylam" -> csvKacir(o.deger["LONGI"] ?: "")
                "yukseklik" -> csvKacir(o.deger["ALT"] ?: "")
                "cihaz_saati" -> csvKacir(o.deger["RTC"] ?: "")
                "cerceve_yasi_sn" -> ondalik(yasMs / 1000.0, 1)
                "bosluk_sn" -> if (boslukSn <= 0) "" else ondalik(boslukSn, 1)   // ilk satirda bos
                "diger_alanlar" -> csvKacir(ekAlanMetni(o))
                else -> ""
            }
        }
        try {
            y.yaz(hucreler.joinToString(",") + "\n")
        } catch (e: IOException) {
            hataMetni = e.message ?: "yazma hatası"
            return false
        }
        satirSayisi++
        if (boslukSn > 1.5) {
            bosluk++
            if (boslukSn > enUzunBosluk) enUzunBosluk = boslukSn
        }
        sonSatirAni = simdiMs
        return true
    }

    /** Kayit sirasinda olusan konum bosluklarinin sayisi ve en uzunu (sn). */
    @Synchronized
    fun bosluklar(): Pair<Int, Double> = bosluk to enUzunBosluk
}
