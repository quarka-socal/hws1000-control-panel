package com.quarka.hws1000

import com.quarka.hws1000.iz.Iz
import com.quarka.hws1000.iz.IzNoktasi
import com.quarka.hws1000.iz.cevap
import com.quarka.hws1000.kayit.GnssKaydi
import com.quarka.hws1000.veri.Cozumleyici
import com.quarka.hws1000.veri.Olcum
import com.quarka.hws1000.veri.alanListesi
import com.quarka.hws1000.veri.bilinenAnahtar
import com.quarka.hws1000.veri.ekAlanMetni
import com.quarka.hws1000.veri.ekAlanlar
import com.quarka.hws1000.veri.izKoordinat
import com.quarka.hws1000.veri.konumVar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * PC surumundeki 15 testin (pc/cerceve_test.go) birebir karsiligi. Senaryolar,
 * girdiler ve beklenen ciktilar aynidir; boylece iki surumun ayni dosyalari
 * urettigi ve ayni cerceveleri ayni okudugu sinanir.
 */
class CerceveTest {

    @get:Rule
    val gecici = TemporaryFolder()

    companion object {
        /**
         * Kilavuz Bolum 5'teki ornek mesaj. "id" degerinin TIRNAKSIZ olduguna
         * dikkat: cercevenin tamami gecerli JSON degildir.
         */
        const val ORNEK_CERCEVE =
            "{\"id\":HWS1000S202006300001,\"params\":{\"T\":22.3,\"RH\":52.2,\"AP\":1016.7," +
                "\"WS\":0.0,\"WD\":0,\"LIGHT\":295,\"UV\":0.0,\"ALT\":-8.4,\"CDP\":12.0,\"HUMI\":10.4," +
                "\"IRT\":22.5,\"MAG\":200.0,\"U_T\":0,\"U_RH\":0,\"U_P\":0,\"U_S\":0,\"U_I\":0," +
                "\"hQNH\":0.0,\"hQFE\":0.0,\"LONGI\":0.000000,\"LATI\":0.000000,\"BAT\":55," +
                "\"RTC\":\"2021-04-14 11:44:13\"},\"method\":\"thing.event.property.post\"}" + "\r\n"

        fun an(y: Int, ay: Int, g: Int, s: Int, d: Int, sn: Int): Long =
            LocalDateTime.of(y, ay, g, s, d, sn).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        fun simdi() = System.currentTimeMillis()
    }

    /** BLE bildirimi en cok 20 bayt tasir; parcalar tek olcum uretmelidir. */
    @Test
    fun jsonCercevesiParcaParca() {
        val c = Cozumleyici("ble")
        val b = ORNEK_CERCEVE.toByteArray()
        val olcumler = mutableListOf<Olcum>()
        var i = 0
        while (i < b.size) {
            olcumler += c.ekle(b.copyOfRange(i, minOf(i + 20, b.size)), simdi())
            i += 20
        }
        assertEquals(1, olcumler.size)
        val o = olcumler[0]
        val bekle = mapOf(
            "T" to "22.3", "RH" to "52.2", "AP" to "1016.7", "WS" to "0.0", "WD" to "0",
            "LIGHT" to "295", "UV" to "0.0", "ALT" to "-8.4", "CDP" to "12.0", "HUMI" to "10.4",
            "IRT" to "22.5", "MAG" to "200.0", "BAT" to "55", "HQNH" to "0.0", "HQFE" to "0.0",
            "LONGI" to "0.000000", "LATI" to "0.000000", "RTC" to "2021-04-14 11:44:13",
        )
        for ((k, v) in bekle) assertEquals(k, v, o.deger[k])
        assertEquals("HWS1000S202006300001", o.cihazId)
        assertEquals("ble", o.kaynak)
    }

    /** "22.30" yuvarlanmaz, "0.0" sifira dusmez, "1016.70" ondaligini kaybetmez. */
    @Test
    fun degerMetniDegismez() {
        val c = Cozumleyici("usb")
        val ham = "{\"id\":X,\"params\":{\"T\":22.30,\"RH\":52.20,\"AP\":1016.70,\"WD\":000}" +
            ",\"method\":\"thing.event.property.post\"}" + "\r\n"
        val olcumler = c.ekle(ham.toByteArray(), simdi())
        assertEquals(1, olcumler.size)
        for ((k, v) in mapOf("T" to "22.30", "RH" to "52.20", "AP" to "1016.70", "WD" to "000")) {
            assertEquals(k, v, olcumler[0].deger[k])
        }
    }

    /** Ard arda gelen iki cerceve tek bildirimde gelebilir; ikisi de okunmalidir. */
    @Test
    fun arkaArkayaIkiCerceve() {
        val c = Cozumleyici("ble")
        assertEquals(2, c.ekle((ORNEK_CERCEVE + ORNEK_CERCEVE).toByteArray(), simdi()).size)
    }

    /** Bozuk/yarim cerceveden sonra gelen saglam cerceve okunabilmelidir. */
    @Test
    fun bozukCercevedenSonraToparlanir() {
        val c = Cozumleyici("ble")
        c.ekle("{\"id\":X,\"params\":{\"T\":1.0,\"RH\":".toByteArray(), simdi())
        val olcumler = c.ekle(ORNEK_CERCEVE.toByteArray(), simdi())
        assertTrue("saglam cerceve okunamadi", olcumler.isNotEmpty())
        assertEquals("22.3", olcumler.last().deger["T"])
    }

    /** Cerceve sonundaki "{" cozumleyiciyi cokertmemelidir (ureticinin uygulamasi coker). */
    @Test
    fun sondaAcikParantezCokmez() {
        val c = Cozumleyici("ble")
        assertEquals(1, c.ekle((ORNEK_CERCEVE + "{").toByteArray(), simdi()).size)
        // Sonraki cerceve yine okunabilmelidir.
        assertEquals(1, c.ekle(ORNEK_CERCEVE.removePrefix("{").toByteArray(), simdi()).size)
    }

    /** HWS3000 ailesinin sabit genislikli ASCII cercevesi (DataUtil araliklari). */
    @Test
    fun asciiCercevesi() {
        val cerceve = "$+22.3" + "052.2" + "00.0" + "000" + "200.0" + "1016.7" + "0000.00" + "4.05" + "%\r\n"
        val olcumler = Cozumleyici("usb").ekle(cerceve.toByteArray(), simdi())
        assertEquals(1, olcumler.size)
        val o = olcumler[0]
        for ((k, v) in mapOf(
            "T" to "+22.3", "RH" to "052.2", "WS" to "00.0", "WD" to "000",
            "MAG" to "200.0", "AP" to "1016.7", "RAIN" to "0000.00", "BATV" to "4.05",
        )) assertEquals(k, v, o.deger[k])
    }

    /** "/" ile dolu alan (cihaz o olcuyu bildirmiyor) hic yazilmaz; panelde "---". */
    @Test
    fun asciiEksikAlan() {
        val cerceve = "$+22.3" + "/////" + "00.0" + "000" + "200.0" + "1016.7" + "///////" + "4.05" + "%\r\n"
        val olcumler = Cozumleyici("usb").ekle(cerceve.toByteArray(), simdi())
        assertEquals(1, olcumler.size)
        assertFalse("RH gelmemeliydi", olcumler[0].deger.containsKey("RH"))
        assertFalse("RAIN gelmemeliydi", olcumler[0].deger.containsKey("RAIN"))
    }

    /** Birim etiketi cihazin bildirdigi koda gore yazilir; kod yoksa kilavuzdaki varsayilan. */
    @Test
    fun birimKodlari() {
        val o = Olcum("", "", "", "", mapOf("U_T" to "1", "U_P" to "4", "U_S" to "1", "U_I" to "2", "U_RH" to "3"), "")
        val kontrol = mapOf("T" to "℉", "AP" to "Pa", "WS" to "km/h", "UV" to "µW/cm²", "RH" to "g/m³")
        for (a in alanListesi(o)) kontrol[a.anahtar]?.let { assertEquals(a.anahtar, it, a.birim) }
        for (a in alanListesi(Olcum("", "", "", "", emptyMap(), ""))) {
            if (a.anahtar == "T") assertEquals("℃", a.birim)
            if (a.anahtar == "AP") assertEquals("hPa", a.birim)
        }
    }

    /** Kilavuzda sayilmayan alanlar dusurulmez: olcumde kalir, diger_alanlar'a yazilir. */
    @Test
    fun tanimsizAlanlarKorunur() {
        val ham = "{\"id\":\"HWS1000P1\",\"params\":{\"T\":22.3,\"LATI\":39.925533,\"LONGI\":32.866287," +
            "\"ALT\":850.2,\"SOG\":2.9,\"COG\":63.0,\"SAT\":12,\"RTC\":\"2026-11-12 10:00:00\"}" +
            ",\"method\":\"thing.event.property.post\"}" + "\r\n"
        val olcumler = Cozumleyici("ble").ekle(ham.toByteArray(), simdi())
        assertEquals(1, olcumler.size)
        val o = olcumler[0]
        for ((k, v) in mapOf("T" to "22.3", "LATI" to "39.925533", "LONGI" to "32.866287", "ALT" to "850.2")) {
            assertEquals(k, v, o.deger[k])
        }
        assertEquals(3, ekAlanlar(o).size)
        val metin = ekAlanMetni(o)
        for (bekle in listOf("COG=63.0", "SAT=12", "SOG=2.9")) {
            assertTrue("ek alan metninde $bekle yok: $metin", metin.contains(bekle))
        }
        assertTrue(!bilinenAnahtar("SOG") && bilinenAnahtar("LATI") && bilinenAnahtar("U_T"))
    }

    /** GNSS kaydi: konum alanlari ve cihazin ek alanlari ayni satira yazilmalidir. */
    @Test
    fun gnssSatiriEkAlanlariYazar() {
        val dizin = gecici.newFolder()
        val g = GnssKaydi(dizin)
        val ad = g.baslat()
        val o = Olcum(
            "", "", "HWS1000P1", "ble",
            mapOf(
                "LATI" to "39.925533", "LONGI" to "32.866287", "ALT" to "850.2",
                "RTC" to "2026-11-12 10:00:00", "SOG" to "2.9", "SAT" to "12",
            ), ""
        )
        g.yaz(o, an(2026, 11, 12, 10, 0, 0), 400)
        g.durdur()
        val satirlar = File(dizin, "$ad.csv").readText().trim().split("\n")
        assertEquals(2, satirlar.size)
        assertTrue(
            satirlar[0],
            satirlar[0].startsWith("tarih_saat,cihaz_id,enlem,boylam,yukseklik,cihaz_saati,cerceve_yasi_sn,bosluk_sn")
        )
        // Ilk satirda bosluk_sn bostur (oncesinde satir yok).
        assertEquals(
            "2026-11-12 10:00:00,HWS1000P1,39.925533,32.866287,850.2," +
                "2026-11-12 10:00:00,0.4,,SAT=12; SOG=2.9",
            satirlar[1]
        )
    }

    /** Yarimkure harfi yalnizca basta/sonda aranir; bilimsel gosterim bozulmaz. */
    @Test
    fun izKoordinatBicimleri() {
        val gecerli = mapOf(
            "N41.008240" to 41.008240, "E28.978359" to 28.978359, "S33.9" to -33.9,
            "W18.42" to -18.42, "41.008240N" to 41.008240, "-12.5" to -12.5,
            " N 40.5 " to 40.5, "0" to 0.0,
        )
        for ((metin, bekle) in gecerli) {
            val v = izKoordinat(metin)
            assertNotNull("$metin okunamadi", v)
            assertTrue("$metin: $bekle bekleniyordu, $v geldi", abs(v!! - bekle) <= 1e-9)
        }
        val bilimsel = izKoordinat("1.5E2")
        assertTrue("1.5E2: 150 bekleniyordu, $bilimsel geldi", bilimsel != null && abs(bilimsel - 150) <= 1e-9)
        for (metin in listOf("", "   ", "abc", "N", "999", "N200.5", "4 0.5")) {
            assertNull("$metin gecersiz sayilmaliydi", izKoordinat(metin))
        }
    }

    /** Seyreltme son noktayi iki kez eklememeli ve her zaman son noktayi icermeli. */
    @Test
    fun izSeyreltmeSonNokta() {
        fun yap(adet: Int): Iz {
            val iz = Iz("deneme")
            val t0 = an(2026, 11, 12, 10, 0, 0)
            for (i in 0 until adet) {
                iz.noktalar += IzNoktasi(t0 + i * 1000L, 40 + i * 1e-5, 29.0, 0.0, false)
            }
            return iz
        }
        for (adet in listOf(1, 2, 1000, 20001, 40003)) {
            val c = yap(adet).cevap()
            val n = c.noktalar.size
            if (n < 2 && adet > 1) fail("$adet nokta: cok az nokta dondu ($n)")
            if (n >= 2) assertNotEquals("$adet nokta: son nokta iki kez eklenmis", c.noktalar[n - 2], c.noktalar[n - 1])
            assertEquals("$adet nokta: son nokta ize girmemis", yap(adet).noktalar[adet - 1].enlem, c.noktalar[n - 1].enlem, 0.0)
            assertTrue("$adet nokta: seyreltme calismamis ($n)", n <= 20002)
        }
    }

    /**
     * Uydu gorunmuyorsa SATIR YAZILMAZ; konum geri gelince yazilan satir
     * aradaki boslugu "bosluk_sn" kolonunda bildirir.
     */
    @Test
    fun gnssKonumYoksaSatirYazilmaz() {
        val dizin = gecici.newFolder()
        val g = GnssKaydi(dizin)
        val ad = g.baslat()
        val t0 = an(2026, 11, 12, 10, 0, 0)
        fun konumlu(en: String, boy: String) = Olcum(
            "", "", "HWS1000P1", "ble",
            mapOf("LATI" to en, "LONGI" to boy, "ALT" to "100.0", "RTC" to "2026-11-12 10:00:00"), ""
        )
        assertTrue("gecerli konum yazilmadi", g.yaz(konumlu("N40.1", "E29.1"), t0, 500))
        val bos = Olcum("", "", "HWS1000P1", "ble", mapOf("ALT" to "100.0"), "")
        for (i in 1..30) assertFalse("konumsuz olcum yazildi", g.yaz(bos, t0 + i * 1000L, 500))
        assertFalse("sifir konum yazildi", g.yaz(konumlu("N0.000000", "E0.000000"), t0 + 31_000, 0))
        assertTrue("konum geri geldiginde yazilmadi", g.yaz(konumlu("N40.2", "E29.2"), t0 + 32_000, 500))
        g.durdur()

        val satirlar = File(dizin, "$ad.csv").readText().trim().split("\n")
        assertEquals(satirlar.toString(), 3, satirlar.size)   // baslik + 2 fix
        val sutun = satirlar[0].split(",").indexOf("bosluk_sn")
        assertTrue("bosluk_sn kolonu yok", sutun >= 0)
        assertEquals("", satirlar[1].split(",")[sutun])
        assertEquals("32.0", satirlar[2].split(",")[sutun])
        val (adet, enUzun) = g.bosluklar()
        assertEquals(1, adet)
        assertEquals(32.0, enUzun, 0.0)
    }

    /** Hangi degerler "fix yok" sayilir. */
    @Test
    fun konumVarAyrimi() {
        fun yap(en: String, boy: String): Olcum {
            val d = mutableMapOf<String, String>()
            if (en.isNotEmpty()) d["LATI"] = en
            if (boy.isNotEmpty()) d["LONGI"] = boy
            return Olcum("", "", "", "", d, "")
        }
        assertTrue("gecerli konum reddedildi", konumVar(yap("N41.008240", "E28.978359")))
        for ((en, boy) in listOf(
            "" to "", "N40.1" to "", "" to "E29.1", "  " to "  ",
            "0.000000" to "0.000000", "N0.000000" to "E0.000000", "abc" to "def",
        )) assertFalse("$en/$boy konum sayilmamaliydi", konumVar(yap(en, boy)))
        assertFalse("bos olcum konum sayildi", konumVar(null))
    }

    /**
     * Eski bicimli dosya surdurulurken onun KENDI basligi kullanilmali; yoksa
     * satirlar basliktan uzun olur ve dosya bozulur.
     */
    @Test
    fun gnssEskiBicimliDosyayiSurdurur() {
        val dizin = gecici.newFolder()
        val yol = File(dizin, "gnss_eski.csv")
        yol.writeText(
            "tarih_saat,cihaz_id,enlem,boylam,yukseklik,cihaz_saati,cerceve_yasi_sn,diger_alanlar\n" +
                "2026-11-12 09:59:59,HWS1000P1,N40.1,E29.1,100.0,2026-11-12 09:59:59,0.5,\n"
        )
        val g = GnssKaydi(dizin)
        g.surdur("gnss_eski")
        val o = Olcum(
            "", "", "HWS1000P1", "ble",
            mapOf("LATI" to "N40.2", "LONGI" to "E29.2", "ALT" to "101.0", "RTC" to "2026-11-12 10:00:09"), ""
        )
        assertTrue("satir yazilmadi", g.yaz(o, an(2026, 11, 12, 10, 0, 9), 500))
        g.durdur()

        val satirlar = yol.readText().trim().split("\n")
        assertEquals(3, satirlar.size)
        val basKolon = satirlar[0].split(",").size
        satirlar.drop(1).forEachIndexed { i, s ->
            assertEquals("${i + 1}. satirda hucre sayisi", basKolon, s.split(",").size)
        }
        // Eski dosyada bosluk_sn kolonu yok; sayac yine de 10 sn'lik boslugu bilmeli.
        val (adet, enUzun) = g.bosluklar()
        assertEquals(1, adet)
        assertEquals(10.0, enUzun, 0.0)
    }
}
