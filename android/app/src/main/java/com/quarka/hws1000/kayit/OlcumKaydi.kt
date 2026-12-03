package com.quarka.hws1000.kayit

import com.quarka.hws1000.veri.Olcum
import com.quarka.hws1000.veri.csvAnahtarlari
import com.quarka.hws1000.veri.dakikaMetni
import com.quarka.hws1000.veri.dosyaDamgasi
import com.quarka.hws1000.veri.ekAlanMetni
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Kayit klasorundeki bir oturum dosyasi (PC: SessionFile). */
data class OturumDosyasi(
    val ad: String,
    val boyut: Long,
    /** Yanindaki ham dosyanin adi; yoksa "". */
    val ham: String,
    /** Son degisiklik, "yyyy-MM-dd HH:mm". */
    val tarih: String,
)

/**
 * Kayipsiz olcum kaydi (PC: kayit.go SessionRecorder).
 *
 * Dosyalar PC surumuyle birebir aynidir:
 *  - hws1000_YYYYAAGG_SSDDss.csv     — olcum tablosu
 *  - hws1000_YYYYAAGG_SSDDss_ham.txt — cihazdan gelen butun satirlar
 *
 * Her satir GELDIGI ANDA yazilir ve diske indirilir (flush + fsync); surec
 * beklenmedik sekilde olurse o ana kadarki veri dosyada kalir. Yazmalar tek
 * bir arka plan is parcaciginda sirayla yapilir: BLE okuma yolu diski
 * beklemez.
 */
class OlcumKaydi(val klasor: File) {

    companion object {
        /**
         * Kolon sirasi PC ile aynidir: tarih_saat,kaynak,cihaz_id, alanlar,
         * diger_alanlar. Son kolon tanimsiz alanlari tasir.
         */
        fun csvBasligi(): String =
            "tarih_saat,kaynak,cihaz_id," + csvAnahtarlari().joinToString(",") + ",diger_alanlar\n"
    }

    private sealed interface Islem {
        class Ac(val csv: SatirYazici, val ham: SatirYazici) : Islem
        class CsvSatiri(val metin: String) : Islem
        class HamSatir(val metin: String) : Islem
        data object Kapat : Islem
        class Bariyer(val bitti: CountDownLatch) : Islem
    }

    private val kuyruk = LinkedBlockingQueue<Islem>()
    private val kilit = Any()

    @Volatile var aktif = false; private set
    @Volatile var ad = ""; private set
    @Volatile var satir = 0; private set
    @Volatile var hamSatir = 0; private set
    @Volatile var sonHata = ""; private set

    /** Dosyanin basliginda diger_alanlar kolonu var mi (eski oturum surduruluyorsa). */
    @Volatile private var digerKolon = true

    init {
        // Dosya tanitici sahipligi YALNIZCA bu is parcacigindadir.
        Thread({ dongu() }, "hws-olcum-kaydi").apply { isDaemon = true; start() }
    }

    private fun dongu() {
        var csv: SatirYazici? = null
        var ham: SatirYazici? = null
        fun kapat() {
            runCatching { csv?.close() }
            runCatching { ham?.close() }
            csv = null
            ham = null
        }
        fun yaz(y: SatirYazici?, metin: String) {
            if (y == null) return
            try {
                y.yaz(metin)
            } catch (e: IOException) {
                sonHata = e.message ?: "yazma hatası"
            }
        }
        while (true) {
            when (val op = kuyruk.take()) {
                is Islem.Ac -> { kapat(); csv = op.csv; ham = op.ham }
                is Islem.CsvSatiri -> yaz(csv, op.metin)
                is Islem.HamSatir -> yaz(ham, op.metin)
                Islem.Kapat -> kapat()
                is Islem.Bariyer -> op.bitti.countDown()
            }
        }
    }

    fun csvDosyasi(): File? = if (ad.isEmpty()) null else File(klasor, "$ad.csv")

    /** Yeni oturum dosyasi acar; zaten kayit varsa onun adini doner. */
    @Throws(IOException::class)
    fun baslat(simdiMs: Long = System.currentTimeMillis()): String {
        synchronized(kilit) {
            if (aktif) return ad
            return ac("hws1000_" + dosyaDamgasi(simdiMs), yeni = true)
        }
    }

    /**
     * Yarim kalmis oturumu SURDURUR: dosyalar ekleme kipinde acilir, baslik
     * tekrar yazilmaz; eski bicimli dosyanin kendi kolonlari korunur.
     */
    @Throws(IOException::class)
    fun surdur(oturumAdi: String): String {
        synchronized(kilit) {
            if (aktif) return ad
            if (!File(klasor, "$oturumAdi.csv").exists()) throw IOException("kayıt dosyası bulunamadı")
            return ac(oturumAdi, yeni = false)
        }
    }

    private fun ac(oturumAdi: String, yeni: Boolean): String {
        try {
            if (!klasor.isDirectory && !klasor.mkdirs()) throw IOException("kayıt klasörü açılamadı: $klasor")
            val csvYolu = File(klasor, "$oturumAdi.csv")
            val hamYolu = File(klasor, "${oturumAdi}_ham.txt")
            var dk = true
            var basligiYaz = yeni
            if (!yeni) {
                // Yarim satirla biten dosya once tamamlanir; bos dosyaya
                // (baslik yazilamadan olunmus) baslik yazilir.
                if (satirSonunuTamamla(csvYolu)) {
                    dk = ilkVeSonSatir(csvYolu).first.contains("diger_alanlar")
                } else {
                    basligiYaz = true
                }
                satirSonunuTamamla(hamYolu)
            }
            val csv = SatirYazici(csvYolu)
            val ham = try {
                SatirYazici(hamYolu)
            } catch (e: IOException) {
                csv.close(); throw e
            }
            if (basligiYaz) {
                try {
                    csv.yaz(csvBasligi())
                } catch (e: IOException) {
                    csv.close(); ham.close(); throw e
                }
            }
            kuyruk.put(Islem.Ac(csv, ham))
            ad = oturumAdi
            satir = 0
            hamSatir = 0
            sonHata = ""
            digerKolon = dk
            aktif = true
            return oturumAdi
        } catch (e: IOException) {
            sonHata = e.message ?: "dosya açılamadı"
            throw e
        }
    }

    fun durdur() {
        synchronized(kilit) {
            if (!aktif) return
            aktif = false
            kuyruk.put(Islem.Kapat)
        }
    }

    /** Bir olcumu CSV'ye yazar; degerler geldigi gibi, gelmeyen alan bos. */
    fun olcumEkle(o: Olcum) {
        synchronized(kilit) {
            if (!aktif) return
            satir++
            val hucreler = ArrayList<String>(26)
            hucreler += o.tarih
            hucreler += o.kaynak
            hucreler += csvKacir(o.cihazId)
            for (k in csvAnahtarlari()) hucreler += csvKacir(o.deger[k] ?: "")
            if (digerKolon) hucreler += csvKacir(ekAlanMetni(o))
            kuyruk.put(Islem.CsvSatiri(hucreler.joinToString(",") + "\n"))
        }
    }

    /** Olcum olsun olmasin TUM satirlar ham kayda gider. */
    fun hamEkle(saat: String, metin: String, gonderilen: Boolean) {
        synchronized(kilit) {
            if (!aktif) return
            hamSatir++
            kuyruk.put(Islem.HamSatir(saat + (if (gonderilen) " > " else " ") + metin + "\n"))
        }
    }

    /** Kuyrukta bekleyen tum yazmalar diske inene kadar bekler (en cok 3 sn). */
    fun bosalt() {
        val bitti = CountDownLatch(1)
        kuyruk.put(Islem.Bariyer(bitti))
        bitti.await(3, TimeUnit.SECONDS)
    }

    /** Klasordeki tum oturum CSV'leri (olcum ve GNSS), yenisi basta. */
    fun oturumlar(): List<OturumDosyasi> {
        val dosyalar = klasor.listFiles() ?: return emptyList()
        return dosyalar
            .filter { it.isFile && it.name.endsWith(".csv") }
            .map { f ->
                val ham = f.name.removeSuffix(".csv") + "_ham.txt"
                OturumDosyasi(
                    ad = f.name,
                    boyut = f.length(),
                    ham = if (File(klasor, ham).exists()) ham else "",
                    tarih = dakikaMetni(f.lastModified()),
                )
            }
            .sortedByDescending { it.ad }
    }
}
