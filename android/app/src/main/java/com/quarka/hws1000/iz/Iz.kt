package com.quarka.hws1000.iz

import com.quarka.hws1000.kayit.CsvOkuyucu
import com.quarka.hws1000.veri.Json
import com.quarka.hws1000.veri.JsonDeger
import com.quarka.hws1000.veri.goJsonSayi
import com.quarka.hws1000.veri.goSayi
import com.quarka.hws1000.veri.goYuvarla
import com.quarka.hws1000.veri.izKoordinat
import com.quarka.hws1000.veri.ondalik
import com.quarka.hws1000.veri.rfc3339Utc
import com.quarka.hws1000.veri.tarihSaat
import com.quarka.hws1000.veri.tarihSaatOku
import java.io.File
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Kayit dosyalarindan GNSS izi okur; GPX / GeoJSON uretir ve iz ekranindaki
 * cevrimdisi cizim icin veri doner (PC: iz.go — hesaplar birebir aynidir).
 *
 * Cihaz hiz, yon, uydu sayisi ve GNSS yuksekligi GONDERMEZ (PROTOKOL.md
 * Bolum 6); bu yuzden:
 *  - hiz ardisik noktalardan hesaplanir (olculmus deger degil, turetilmistir)
 *  - GPX'teki <ele> cihazin BAROMETRIK yuksekligidir; aciklamada yazilir
 *  - zaman damgasi TELEFON saatidir: cihazin RTC'si sapik olabilir (+5 sa
 *    olculdu)
 */

data class IzNoktasi(
    val zamanMs: Long,
    val enlem: Double,
    val boylam: Double,
    val yukseklik: Double,
    val yukVar: Boolean,
)

class Iz(val ad: String, var cihazId: String = "", val noktalar: MutableList<IzNoktasi> = mutableListOf())

data class IzIstatistik(
    val nokta: Int = 0,
    val baslangic: String = "",
    val bitis: String = "",
    val sureSn: Double = 0.0,
    val uzunlukM: Double = 0.0,
    val ortHizKmh: Double = 0.0,
    /** Noktadan noktaya (tek bir kotu fix'e duyarli). */
    val enHizKmh: Double = 0.0,
    /** En az 5 sn'lik pencere uzerinden (arayuzde gosterilen). */
    val enHiz5snKmh: Double = 0.0,
    /** Tek adimda en buyuk atlama (GNSS sicramasi gostergesi). */
    val enBuyukAdimM: Double = 0.0,
    /** Baslangic-bitis duz cizgi. */
    val netMesafeM: Double = 0.0,
    /** 1.5 sn'den uzun aralik (konum yok). */
    val bosluk: Int = 0,
    val enUzunBoslukSn: Double = 0.0,
    val toplamBoslukSn: Double = 0.0,
    val yukEnAz: Double = 0.0,
    val yukEnCok: Double = 0.0,
    val yukVar: Boolean = false,
    /** Tum noktalar ayni yerde mi. */
    val sabitMi: Boolean = false,
    val enlemOrta: Double = 0.0,
    val boylamOrta: Double = 0.0,
)

/** Cizim icin tek nokta: [ms, enlem, boylam, yukseklik] (PC: IzCevap.Noktalar). */
data class CizimNoktasi(val ms: Long, val enlem: Double, val boylam: Double, val yukseklik: Double)

data class IzCevap(
    val ad: String,
    val cihazId: String,
    val istatistik: IzIstatistik,
    val noktalar: List<CizimNoktasi>,
)

class IzHatasi(mesaj: String) : Exception(mesaj)

/**
 * Kayit CSV'sinden iz cikarir. Hem GNSS dosyasini (enlem/boylam) hem olcum
 * dosyasini (LATI/LONGI) okur. Bozuk satir atlanir, kalan iz okunur.
 */
@Throws(IzHatasi::class)
fun izOku(dosya: File, ad: String): Iz {
    val okuyucu = try {
        CsvOkuyucu(dosya.reader(Charsets.UTF_8))
    } catch (e: Exception) {
        throw IzHatasi(e.message ?: "dosya açılamadı")
    }
    okuyucu.use { r ->
        val baslik = when (val k = r.oku()) {
            is CsvOkuyucu.Kayit.Tamam -> k.hucreler
            is CsvOkuyucu.Kayit.Bozuk -> throw IzHatasi("dosya başlığı okunamadı: ${k.neden}")
            null -> throw IzHatasi("dosya başlığı okunamadı: dosya boş")
        }
        val sutun = HashMap<String, Int>()
        baslik.forEachIndexed { i, b -> sutun[b.trim()] = i }
        fun bul(vararg adlar: String): Int = adlar.firstNotNullOfOrNull { sutun[it] } ?: -1
        val iZaman = bul("tarih_saat")
        val iEnlem = bul("enlem", "LATI")
        val iBoylam = bul("boylam", "LONGI")
        val iYuk = bul("yukseklik", "ALT")
        val iCihaz = bul("cihaz_id")
        if (iZaman < 0 || iEnlem < 0 || iBoylam < 0) throw IzHatasi("bu dosyada konum kolonu yok")

        val iz = Iz(ad)
        while (true) {
            val kayit = r.oku() ?: break
            val satir = (kayit as? CsvOkuyucu.Kayit.Tamam)?.hucreler ?: continue
            fun al(i: Int) = if (i < 0 || i >= satir.size) "" else satir[i]
            val enlem = izKoordinat(al(iEnlem)) ?: continue      // o saniyede konum yok
            val boylam = izKoordinat(al(iBoylam)) ?: continue
            // 0.000000 / 0.000000: fix yokken bazi surumlerin gonderdigi deger.
            if (abs(enlem) < 1e-4 && abs(boylam) < 1e-4) continue
            val zaman = tarihSaatOku(al(iZaman).trim()) ?: continue
            val yuk = goSayi(al(iYuk).trim())?.takeIf { !it.isNaN() && !it.isInfinite() }
            iz.noktalar += IzNoktasi(zaman, enlem, boylam, yuk ?: 0.0, yuk != null)
            if (iz.cihazId.isEmpty()) iz.cihazId = al(iCihaz).trim()
        }
        if (iz.noktalar.isEmpty()) {
            throw IzHatasi("dosyada geçerli konum satırı yok (cihaz GPS'i kapalı olabilir)")
        }
        return iz
    }
}

/** Iki nokta arasi yer yuzeyi mesafesi (metre, haversine). */
fun mesafe(a: IzNoktasi, b: IzNoktasi): Double {
    val r = 6371008.8   // ortalama Dunya yaricapi (m)
    val f1 = a.enlem * Math.PI / 180
    val f2 = b.enlem * Math.PI / 180
    val df = f2 - f1
    val dl = (b.boylam - a.boylam) * Math.PI / 180
    val h = sin(df / 2) * sin(df / 2) + cos(f1) * cos(f2) * sin(dl / 2) * sin(dl / 2)
    return 2 * r * asin(min(1.0, sqrt(h)))
}

/**
 * Iz ozeti. Hiz cihazdan GELMEDIGI icin ardisik noktalardan turetilir; GNSS
 * gezinmesi hizi sisirmesin diye yalnizca en az 1 m yer degisimi olan
 * araliklar en yuksek hiza katilir.
 */
fun Iz.istatistik(): IzIstatistik {
    val n = noktalar
    if (n.isEmpty()) return IzIstatistik()
    val ilk = n.first()
    val son = n.last()
    var enAzEn = ilk.enlem; var enCokEn = ilk.enlem
    var enAzBoy = ilk.boylam; var enCokBoy = ilk.boylam
    var yukEnAz = 0.0; var yukEnCok = 0.0; var yukVar = false
    var bosluk = 0; var toplamBosluk = 0.0; var enUzunBosluk = 0.0
    var uzunluk = 0.0; var enBuyukAdim = 0.0; var enHiz = 0.0
    for (i in n.indices) {
        val p = n[i]
        enAzEn = min(enAzEn, p.enlem); enCokEn = max(enCokEn, p.enlem)
        enAzBoy = min(enAzBoy, p.boylam); enCokBoy = max(enCokBoy, p.boylam)
        if (p.yukVar) {
            if (!yukVar) {
                yukEnAz = p.yukseklik; yukEnCok = p.yukseklik; yukVar = true
            } else {
                yukEnAz = min(yukEnAz, p.yukseklik); yukEnCok = max(yukEnCok, p.yukseklik)
            }
        }
        if (i == 0) continue
        val onceki = n[i - 1]
        // Iki fix arasi 1.5 sn'den uzunsa orada konum yoktu: bosluk sayilir.
        val ara = (p.zamanMs - onceki.zamanMs) / 1000.0
        if (ara > 1.5) {
            bosluk++
            toplamBosluk += ara
            if (ara > enUzunBosluk) enUzunBosluk = ara
        }
        val d = mesafe(onceki, p)
        uzunluk += d
        if (d > enBuyukAdim) enBuyukAdim = d
        if (ara > 0 && d >= 1) {
            val kmh = d / ara * 3.6
            if (kmh > enHiz) enHiz = kmh
        }
    }
    val sure = (son.zamanMs - ilk.zamanMs) / 1000.0
    // En yuksek hiz ayrica en az 5 sn'lik pencere uzerinden: tek bir sicrama
    // (olculen izde 12 m'lik tek adim 45 km/h gosterdi) burada seyrelir.
    var enHiz5 = 0.0
    var j = 0
    for (i in 1 until n.size) {
        while (j + 1 < i && n[i].zamanMs - n[j + 1].zamanMs >= 5000) j++
        val dt = (n[i].zamanMs - n[j].zamanMs) / 1000.0
        if (dt < 5) continue
        val kmh = mesafe(n[j], n[i]) / dt * 3.6
        if (kmh > enHiz5) enHiz5 = kmh
    }
    return IzIstatistik(
        nokta = n.size,
        baslangic = tarihSaat(ilk.zamanMs),
        bitis = tarihSaat(son.zamanMs),
        sureSn = sure,
        uzunlukM = uzunluk,
        ortHizKmh = if (sure > 0) uzunluk / sure * 3.6 else 0.0,
        enHizKmh = enHiz,
        enHiz5snKmh = enHiz5,
        enBuyukAdimM = enBuyukAdim,
        netMesafeM = mesafe(ilk, son),
        bosluk = bosluk,
        enUzunBoslukSn = enUzunBosluk,
        toplamBoslukSn = toplamBosluk,
        yukEnAz = yukEnAz,
        yukEnCok = yukEnCok,
        yukVar = yukVar,
        sabitMi = (enCokEn - enAzEn) < 1e-6 && (enCokBoy - enAzBoy) < 1e-6,
        enlemOrta = (enAzEn + enCokEn) / 2,
        boylamOrta = (enAzBoy + enCokBoy) / 2,
    )
}

/** Cizim verisi. Cok uzun izler seyreltilir; son nokta her zaman bulunur, iki kez eklenmez. */
fun Iz.cevap(): IzCevap {
    val enFazla = 20000
    val adim = if (noktalar.size > enFazla) noktalar.size / enFazla + 1 else 1
    val liste = ArrayList<CizimNoktasi>(min(noktalar.size, enFazla + 2))
    fun ekle(p: IzNoktasi) =
        liste.add(CizimNoktasi(p.zamanMs, p.enlem, p.boylam, if (p.yukVar) p.yukseklik else 0.0))
    var eklenenSon = -1
    var i = 0
    while (i < noktalar.size) {
        ekle(noktalar[i]); eklenenSon = i; i += adim
    }
    if (eklenenSon != noktalar.size - 1) ekle(noktalar.last())
    return IzCevap(ad, cihazId, istatistik(), liste)
}

private fun xmlKacir(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** GPX 1.1 belgesi. Zaman damgalari UTC'dir (GPX kurali). */
fun Iz.gpx(): String {
    val ist = istatistik()
    val b = StringBuilder()
    b.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    b.append("<gpx version=\"1.1\" creator=\"ZOGLAB-HWS1000-Android\" ")
        .append("xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
    b.append("  <metadata>\n")
    b.append("    <name>").append(xmlKacir(ad)).append("</name>\n")
    b.append("    <desc>").append(
        xmlKacir(
            "ZOGLAB HWS1000 ($cihazId) GNSS izi, saniyede bir nokta. Yükseklik (ele) " +
                "cihazın BAROMETRİK yüksekliğidir, GNSS yüksekliği değildir. " +
                "Zaman damgası telefon saatinden UTC'ye çevrilmiştir. " +
                "Nokta: ${ist.nokta}, uzunluk: ${ondalik(ist.uzunlukM, 0)} m."
        )
    ).append("</desc>\n")
    if (noktalar.isNotEmpty()) {
        b.append("    <time>").append(rfc3339Utc(noktalar[0].zamanMs)).append("</time>\n")
    }
    b.append("  </metadata>\n")
    b.append("  <trk>\n    <name>").append(xmlKacir(ad)).append("</name>\n    <trkseg>\n")
    for (p in noktalar) {
        b.append("      <trkpt lat=\"").append(ondalik(p.enlem, 7))
            .append("\" lon=\"").append(ondalik(p.boylam, 7)).append("\">\n")
        if (p.yukVar) b.append("        <ele>").append(ondalik(p.yukseklik, 1)).append("</ele>\n")
        b.append("        <time>").append(rfc3339Utc(p.zamanMs)).append("</time>\n")
        b.append("      </trkpt>\n")
    }
    b.append("    </trkseg>\n  </trk>\n</gpx>\n")
    return b.toString()
}

/**
 * Tek LineString. coordTimes alani (Leaflet/Mapbox gelenegi) her noktanin
 * zamanini tasir; GeoJSON'un kendisinde nokta basina zaman yoktur.
 */
fun Iz.geoJson(): String {
    val ist = istatistik()
    fun sayi(x: Double) = JsonDeger.Sayi(goJsonSayi(x))
    fun yuvarla1(x: Double) = sayi(goYuvarla(x * 10) / 10)
    val koordinatlar = noktalar.map { p ->
        JsonDeger.Dizi(
            if (p.yukVar) listOf(sayi(p.boylam), sayi(p.enlem), sayi(p.yukseklik))
            else listOf(sayi(p.boylam), sayi(p.enlem))
        )
    }
    val zamanlar = noktalar.map { JsonDeger.Metin(rfc3339Utc(it.zamanMs)) }
    val belge = JsonDeger.Nesne(
        listOf(
            "type" to JsonDeger.Metin("FeatureCollection"),
            "features" to JsonDeger.Dizi(
                listOf(
                    JsonDeger.Nesne(
                        listOf(
                            "type" to JsonDeger.Metin("Feature"),
                            "properties" to JsonDeger.Nesne(
                                listOf(
                                    "ad" to JsonDeger.Metin(ad),
                                    "cihaz" to JsonDeger.Metin(cihazId),
                                    "nokta" to JsonDeger.Sayi(ist.nokta.toString()),
                                    "baslangic" to JsonDeger.Metin(ist.baslangic),
                                    "bitis" to JsonDeger.Metin(ist.bitis),
                                    "uzunluk_m" to yuvarla1(ist.uzunlukM),
                                    "net_mesafe_m" to yuvarla1(ist.netMesafeM),
                                    "ort_hiz_kmh" to yuvarla1(ist.ortHizKmh),
                                    "en_hiz_5sn_kmh" to yuvarla1(ist.enHiz5snKmh),
                                    "en_buyuk_adim_m" to yuvarla1(ist.enBuyukAdimM),
                                    "not" to JsonDeger.Metin(
                                        "Yükseklik barometriktir (GNSS yüksekliği değil); " +
                                            "zaman damgaları UTC."
                                    ),
                                    "coordTimes" to JsonDeger.Dizi(zamanlar),
                                )
                            ),
                            "geometry" to JsonDeger.Nesne(
                                listOf(
                                    "type" to JsonDeger.Metin("LineString"),
                                    "coordinates" to JsonDeger.Dizi(koordinatlar),
                                )
                            ),
                        )
                    )
                )
            ),
        )
    )
    return Json.girintili(belge) + "\n"
}
