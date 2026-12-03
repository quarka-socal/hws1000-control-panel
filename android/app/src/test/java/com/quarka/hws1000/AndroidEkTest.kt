package com.quarka.hws1000

import com.quarka.hws1000.iz.Iz
import com.quarka.hws1000.iz.IzNoktasi
import com.quarka.hws1000.iz.geoJson
import com.quarka.hws1000.iz.gpx
import com.quarka.hws1000.iz.izOku
import com.quarka.hws1000.kayit.CsvOkuyucu
import com.quarka.hws1000.kayit.GnssKaydi
import com.quarka.hws1000.kayit.OlcumKaydi
import com.quarka.hws1000.veri.Cozumleyici
import com.quarka.hws1000.veri.Json
import com.quarka.hws1000.veri.JsonDeger
import com.quarka.hws1000.veri.Olcum
import com.quarka.hws1000.veri.goJsonSayi
import com.quarka.hws1000.veri.ondalik
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.StringReader
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * PC testlerinde olmayan, Android surumune ozgu durumlar: telefonun Turkce
 * yerel ayari, surec olunce kaydin surdurulmesi, PC ile ayni dosya bicimi.
 */
class AndroidEkTest {

    @get:Rule
    val gecici = TemporaryFolder()

    private fun an(s: Int, d: Int, sn: Int): Long =
        LocalDateTime.of(2026, 11, 12, s, d, sn).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun olcum(deger: Map<String, String>, tarih: String = "2026-11-12 10:00:00") =
        Olcum(tarih, tarih.substring(11), "HWS1000P1", "ble", deger, "")

    /** CSV basligi PC'dekiyle (OKUBENI.md) harfi harfine ayni olmali: PC paneli ayni dosyayi okur. */
    @Test
    fun olcumKaydiBasligiPcIleAyni() {
        assertEquals(
            "tarih_saat,kaynak,cihaz_id,T,RH,CDP,HUMI,AP,WS,WD,LIGHT,UV,IRT,MAG,ALT,RAIN,BAT,BATV," +
                "HQNH,HQFE,LATI,LONGI,RTC,diger_alanlar\n",
            OlcumKaydi.csvBasligi()
        )
        assertEquals(
            "tarih_saat,cihaz_id,enlem,boylam,yukseklik,cihaz_saati,cerceve_yasi_sn,bosluk_sn,diger_alanlar\n",
            GnssKaydi.gnssBasligi()
        )
    }

    /** Surec olup yeniden acilinca kayit AYNI dosyadan surer, baslik tekrarlanmaz. */
    @Test
    fun olcumKaydiSurdurunceBaslikTekrarlanmaz() {
        val dizin = gecici.newFolder()
        val k1 = OlcumKaydi(dizin)
        val ad = k1.baslat()
        k1.olcumEkle(olcum(mapOf("T" to "22.30", "AP" to "1005.9", "SAT" to "12")))
        k1.olcumEkle(olcum(mapOf("T" to "22.4", "RTC" to "2026-11-12 03:45:55")))
        k1.bosalt()
        // Surec "olur": kapatilmadan yeni bir kaydedici ayni dosyayi surdurur.
        val k2 = OlcumKaydi(dizin)
        k2.surdur(ad)
        k2.olcumEkle(olcum(mapOf("T" to "22.5")))
        k2.durdur()
        k2.bosalt()

        val satirlar = File(dizin, "$ad.csv").readText().trimEnd('\n').split("\n")
        assertEquals(4, satirlar.size)
        assertEquals(1, satirlar.count { it.startsWith("tarih_saat,") })
        val kolon = satirlar[0].split(",").size
        satirlar.forEach { assertEquals(it, kolon, it.split(",").size) }
        // Deger metni korunur ("22.30"), gelmeyen alan bos, tanimsiz alan son kolonda.
        val ilk = satirlar[1].split(",")
        assertEquals("ble", ilk[1])
        assertEquals("22.30", ilk[3])
        assertEquals("", ilk[4])
        assertEquals("1005.9", ilk[7])
        assertEquals("SAT=12", ilk.last())
        assertTrue(File(dizin, "${ad}_ham.txt").exists())
    }

    /** diger_alanlar kolonu olmayan eski bir dosya surduruluyorsa satirlar baslik kadar uzun kalir. */
    @Test
    fun eskiOlcumDosyasiKendiKolonlariylaSurer() {
        val dizin = gecici.newFolder()
        val eskiBaslik = OlcumKaydi.csvBasligi().replace(",diger_alanlar", "")
        File(dizin, "hws1000_eski.csv").writeText(eskiBaslik)
        val k = OlcumKaydi(dizin)
        k.surdur("hws1000_eski")
        k.olcumEkle(olcum(mapOf("T" to "1", "SOG" to "2.9")))
        k.durdur()
        k.bosalt()
        val satirlar = File(dizin, "hws1000_eski.csv").readText().trimEnd('\n').split("\n")
        assertEquals(2, satirlar.size)
        assertEquals(satirlar[0].split(",").size, satirlar[1].split(",").size)
    }

    /** Yazma sirasinda olen surecin yarim biraktigi satir, yeni satiri bozmamali. */
    @Test
    fun yarimSatirlaBitenGnssDosyasiSurdurulur() {
        val dizin = gecici.newFolder()
        val yol = File(dizin, "gnss_yarim.csv")
        yol.writeText(
            GnssKaydi.gnssBasligi() +
                "2026-11-12 09:59:59,HWS1000P1,N40.1,E29.1,100.0,2026-11-12 09:59:59,0.5,,\n" +
                "2026-11-12 10:00:00,HWS10"
        )
        val g = GnssKaydi(dizin)
        g.surdur("gnss_yarim")
        val o = olcum(mapOf("LATI" to "N40.2", "LONGI" to "E29.2", "ALT" to "101.0", "RTC" to "x"))
        assertTrue(g.yaz(o, an(10, 0, 9), 300))
        g.durdur()
        val satirlar = yol.readText().trimEnd('\n').split("\n")
        assertEquals(4, satirlar.size)
        assertEquals("2026-11-12 10:00:09,HWS1000P1,N40.2,E29.2,101.0,x,0.3,9.0,", satirlar[3])
    }

    /** Bos dosya (baslik yazilamadan olunmus) surdurulunce once baslik yazilir. */
    @Test
    fun bosGnssDosyasinaBaslikYazilir() {
        val dizin = gecici.newFolder()
        File(dizin, "gnss_bos.csv").writeText("")
        val g = GnssKaydi(dizin)
        g.surdur("gnss_bos")
        g.yaz(olcum(mapOf("LATI" to "N40.2", "LONGI" to "E29.2")), an(10, 0, 0), 0)
        g.durdur()
        val satirlar = File(dizin, "gnss_bos.csv").readText().trimEnd('\n').split("\n")
        assertEquals(GnssKaydi.gnssBasligi().trimEnd('\n'), satirlar[0])
        assertEquals(2, satirlar.size)
    }

    /**
     * Turkce yerel ayarda: "lati".uppercase(tr) "LATİ", "%.1f" "0,4" verir —
     * ikisi de dosyayi bozar. Cozumleyici ve kayit yerel ayardan bagimsiz olmali.
     */
    @Test
    fun turkceYerelAyardaBicimBozulmaz() {
        val onceki = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        try {
            val ham = "{\"id\":\"HWS1\",\"params\":{\"lati\":\"N40.5\",\"longi\":\"E29.5\",\"id\":\"7\"," +
                "\"hQNH\":0.0,\"mag\":262.5}},\"method\":\"thing.event.property.post\"}\r\n"
            val o = Cozumleyici("ble").ekle(ham.toByteArray(), System.currentTimeMillis()).single()
            assertEquals(setOf("LATI", "LONGI", "ID", "HQNH", "MAG"), o.deger.keys)
            assertEquals("", com.quarka.hws1000.veri.ekAlanMetni(o))   // "ID" yapi alanidir
            assertEquals("0.4", ondalik(0.4, 1))

            val dizin = gecici.newFolder()
            val g = GnssKaydi(dizin)
            val ad = g.baslat()
            g.yaz(o, an(10, 0, 0), 400)
            g.yaz(o, an(10, 0, 1), 1250)
            g.durdur()
            val satirlar = File(dizin, "$ad.csv").readText().trimEnd('\n').split("\n")
            assertEquals("2026-11-12 10:00:01,HWS1,N40.5,E29.5,,,1.2,1.0,", satirlar[2])
        } finally {
            Locale.setDefault(onceki)
        }
    }

    /** Go fmt/strconv ile ayni sayi metni. */
    @Test
    fun sayiBicimiGoIleAyni() {
        assertEquals("0.2", ondalik(0.25, 1))       // yarida cifte (Go), Java "0.3" yazardi
        assertEquals("0.3", ondalik(0.35, 1))
        assertEquals("2", ondalik(2.5, 0))
        assertEquals("28.9783590", ondalik(28.978359, 7))
        assertEquals("-0.0", ondalik(-0.04, 1))
        assertEquals("32.0", ondalik(32.0, 1))
        assertEquals("100", goJsonSayi(100.0))
        assertEquals("61.2", goJsonSayi(61.2))
        assertEquals("0", goJsonSayi(0.0))
        assertEquals("1e-7", goJsonSayi(1e-7))
        assertEquals("1e+21", goJsonSayi(1e21))
        assertEquals("123456789", goJsonSayi(123456789.0))
    }

    /** Go encoding/csv kurallari: tirnak, "" kacisi, bos satir, cok satirli hucre, bozuk kayit. */
    @Test
    fun csvOkuyucuGoKurallari() {
        val metin = "a,b,c\r\n" +
            "1,\"x,y\",3\r\n" +
            "\r\n" +
            "2,\"dedi ki \"\"merhaba\"\"\",4\n" +
            "3,bo\"zuk,5\n" +
            "4,\"iki\nsatir\",6\n" +
            "5,\"kapanmayan"
        val r = CsvOkuyucu(StringReader(metin))
        assertEquals(listOf("a", "b", "c"), (r.oku() as CsvOkuyucu.Kayit.Tamam).hucreler)
        assertEquals(listOf("1", "x,y", "3"), (r.oku() as CsvOkuyucu.Kayit.Tamam).hucreler)
        assertEquals(listOf("2", "dedi ki \"merhaba\"", "4"), (r.oku() as CsvOkuyucu.Kayit.Tamam).hucreler)
        assertTrue(r.oku() is CsvOkuyucu.Kayit.Bozuk)
        assertEquals(listOf("4", "iki\nsatir", "6"), (r.oku() as CsvOkuyucu.Kayit.Tamam).hucreler)
        assertTrue(r.oku() is CsvOkuyucu.Kayit.Bozuk)
        assertNull(r.oku())
    }

    private fun ornekIz(): Iz {
        val iz = Iz("gnss_deneme", "HWS1000P1")
        val t0 = an(10, 0, 0)
        for (i in 0 until 30) {
            iz.noktalar += IzNoktasi(t0 + i * 1000L, 41.008240 + i * 1e-5, 28.978359, 61.2 + i * 0.1, true)
        }
        iz.noktalar += IzNoktasi(t0 + 40_000L, 41.009, 28.979, 0.0, false)
        return iz
    }

    /** GPX gecerli XML olmali (gpx.studio / Google Earth acar); zaman UTC, ele barometrik. */
    @Test
    fun gpxGecerliXml() {
        val gpx = ornekIz().gpx()
        val belge = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(gpx.byteInputStream())
        val kok = belge.documentElement
        assertEquals("gpx", kok.localName)
        assertEquals("http://www.topografix.com/GPX/1/1", kok.namespaceURI)
        assertEquals("1.1", kok.getAttribute("version"))
        val noktalar = belge.getElementsByTagNameNS("http://www.topografix.com/GPX/1/1", "trkpt")
        assertEquals(31, noktalar.length)
        val ilk = noktalar.item(0) as org.w3c.dom.Element
        assertEquals("41.0082400", ilk.getAttribute("lat"))
        assertEquals("28.9783590", ilk.getAttribute("lon"))
        assertTrue(ilk.getElementsByTagNameNS("*", "time").item(0).textContent.endsWith("Z"))
        // Yuksekligi olmayan noktada <ele> yazilmaz.
        val son = noktalar.item(30) as org.w3c.dom.Element
        assertEquals(0, son.getElementsByTagNameNS("*", "ele").length)
        assertTrue(gpx.contains("BAROMETRİK"))
    }

    /** GeoJSON: Go MarshalIndent bicimi (anahtarlar sirali), [boylam, enlem, yukseklik]. */
    @Test
    fun geoJsonBicimi() {
        val metin = ornekIz().geoJson()
        assertTrue(metin.startsWith("{\n  \"features\": [\n    {\n      \"geometry\": {"))
        val kok = Json.oku(metin) as JsonDeger.Nesne
        val alan = kok.alanlar.toMap()
        assertEquals(JsonDeger.Metin("FeatureCollection"), alan["type"])
        val oz = ((alan["features"] as JsonDeger.Dizi).ogeler[0] as JsonDeger.Nesne).alanlar.toMap()
        val geo = (oz["geometry"] as JsonDeger.Nesne).alanlar.toMap()
        val koor = (geo["coordinates"] as JsonDeger.Dizi).ogeler
        assertEquals(31, koor.size)
        assertEquals(
            listOf("28.978359", "41.00824", "61.2"),
            (koor[0] as JsonDeger.Dizi).ogeler.map { (it as JsonDeger.Sayi).metin }
        )
        assertEquals(2, (koor[30] as JsonDeger.Dizi).ogeler.size)
        val ozellik = (oz["properties"] as JsonDeger.Nesne).alanlar.toMap()
        assertEquals(31, (ozellik["coordTimes"] as JsonDeger.Dizi).ogeler.size)
        assertEquals(JsonDeger.Sayi("31"), ozellik["nokta"])
    }

    /** Uretilen dosyadan iz geri okunabilmeli (GNSS dosyasi ve olcum dosyasi). */
    @Test
    fun kayitDosyasindanIzOkunur() {
        val dizin = gecici.newFolder()
        val g = GnssKaydi(dizin)
        val ad = g.baslat()
        for (i in 0 until 5) {
            g.yaz(olcum(mapOf("LATI" to "N41.00824$i", "LONGI" to "E28.978359", "ALT" to "61.$i")), an(10, 0, i), 200)
        }
        g.durdur()
        val iz = izOku(File(dizin, "$ad.csv"), ad)
        assertEquals(5, iz.noktalar.size)
        assertEquals("HWS1000P1", iz.cihazId)
        assertEquals(61.4, iz.noktalar.last().yukseklik, 1e-9)
    }

    /** Grafik gecmisi: halka dolunca en eski duser; pencere son ornege gore; eksik deger atlanir. */
    @Test
    fun gecmisPenceresi() {
        val g = Gecmis(3)
        g.ekle(0, olcum(mapOf("T" to "1")))
        g.ekle(1_000, olcum(mapOf("T" to "2")))
        g.ekle(2_000, olcum(mapOf("RH" to "50")))
        g.ekle(3_000, olcum(mapOf("T" to "4")))
        val p = g.pencere("T", null)
        assertArrayEquals(longArrayOf(1_000, 3_000), p.xs)
        assertEquals(listOf(2.0, 4.0), p.ys.toList())
        assertArrayEquals(longArrayOf(3_000), g.pencere("T", 1_000).xs)
        assertEquals(0, g.pencere("YOK", null).boyut)
    }

    /** Grafikte dokunulan noktanin degeri cihazin yazdigi metinle gorunur ("51.70", "0.0", "000"). */
    @Test
    fun gecmisCihazMetniniKorur() {
        val g = Gecmis(10)
        val metinler = listOf("51.70", "0.0", "1005.9", "000", "+22.3", "-0.0", "-8.4", "295", "14.00", " 7.5")
        metinler.forEachIndexed { i, m -> g.ekle(i * 1_000L, olcum(mapOf("RH" to m))) }
        val p = g.pencere("RH", null)
        assertEquals(metinler, (0 until p.boyut).map { p.metin(it) })
        // Halka dolup eski konumun ustune yazilinca o konumun ozel metni karismaz.
        val g2 = Gecmis(2)
        g2.ekle(0, olcum(mapOf("RH" to "000")))
        g2.ekle(1_000, olcum(mapOf("RH" to "1.50")))
        g2.ekle(2_000, olcum(mapOf("RH" to "2.0")))
        val p2 = g2.pencere("RH", null)
        assertEquals(listOf("1.50", "2.0"), (0 until p2.boyut).map { p2.metin(it) })
    }
}
