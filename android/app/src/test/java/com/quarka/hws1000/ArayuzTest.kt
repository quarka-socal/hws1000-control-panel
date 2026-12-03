package com.quarka.hws1000

import com.quarka.hws1000.ui.Metinler
import com.quarka.hws1000.ui.MetinlerEn
import com.quarka.hws1000.ui.MetinlerTr
import com.quarka.hws1000.ui.SinyalSeviyesi
import com.quarka.hws1000.ui.ZamanBicimi
import com.quarka.hws1000.ui.ardisikTekil
import com.quarka.hws1000.ui.cozunurluk
import com.quarka.hws1000.ui.dbmMetni
import com.quarka.hws1000.ui.eksenOlcegi
import com.quarka.hws1000.ui.metinler
import com.quarka.hws1000.ui.sinyalSeviyesi
import com.quarka.hws1000.ui.zamanBicimi
import com.quarka.hws1000.veri.ALANLAR
import com.quarka.hws1000.veri.KopuklukIzleyici
import com.quarka.hws1000.veri.Olcum
import com.quarka.hws1000.veri.wifiBildirimi
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Arayuz yonergesiyle (ARAYUZ_YONERGESI) gelen davranislar: grafikteki
 * kopukluklar, eksen adimi ve iki dilli metin katmani. Kayit ve cerceve
 * davranisi CerceveTest/AndroidEkTest'te, degismeden denetlenir.
 */
class ArayuzTest {

    private fun olcum(deger: Map<String, String>) =
        Olcum("2026-11-28 12:00:00", "12:00:00", "HWS1000P1", "ble", deger, "")

    // ------------------------------------------------------------ kopukluk

    @Test
    fun kesintisizAkistaKopuklukYok() {
        val k = KopuklukIzleyici()
        var t = 1_000L
        repeat(50) {
            assertFalse(k.olcum(t, 2))
            t += 2_000
        }
        // Esik: 3 x 2 sn = 6 sn, ama en az 20 sn.
        assertEquals(20_000L, k.esikMs(2))
        assertEquals(180_000L, k.esikMs(60))
    }

    @Test
    fun uzunSessizlikVeBaglantiKopmasiCizgiyiBoler() {
        val k = KopuklukIzleyici()
        assertFalse(k.olcum(1_000, 2))
        assertFalse(k.olcum(3_000, 2))
        // 25 sn ses yok: kopukluk.
        assertTrue(k.olcum(28_000, 2))
        assertFalse(k.olcum(30_000, 2))
        // Baglanti koptu ve 2 sn sonra geri geldi: sure kisa olsa da kopukluk.
        k.baglantiKoptu()
        assertTrue(k.olcum(32_000, 2))
        assertFalse(k.olcum(34_000, 2))
    }

    @Test
    fun cihazinKendiAraligiOgrenilir() {
        // Cihaz 60 sn'de bir gonderiyor, uygulamanin bildigi aralik 2 sn.
        val k = KopuklukIzleyici()
        assertFalse(k.olcum(1_000, 2))
        assertTrue(k.olcum(61_000, 2))      // ilk uzun aralik: gercekten beklenmedik
        assertFalse(k.olcum(121_000, 2))    // ikinci benzer aralik: ogrenildi
        assertFalse(k.olcum(181_000, 2))
        assertEquals(180_000L, k.esikMs(2))
        // Aralik degisti: ogrenilen gecersiz.
        k.aralikDegisti()
        assertEquals(20_000L, k.esikMs(2))
    }

    @Test
    fun grafikPenceresiKopuklukVeTanimsizDegerdeBolunur() {
        val g = Gecmis(20)
        g.ekle(0, olcum(mapOf("T" to "20.0")))
        g.ekle(1_000, olcum(mapOf("T" to "20.1")))
        g.ekle(2_000, olcum(mapOf("T" to "20.2")))
        g.ekle(30_000, olcum(mapOf("T" to "20.3")), kopukOnce = true)   // baglanti koptu
        g.ekle(31_000, olcum(mapOf("T" to "---")))                       // sayi degil
        g.ekle(32_000, olcum(mapOf("RH" to "50")))                       // T gelmedi
        g.ekle(33_000, olcum(mapOf("T" to "20.5")))
        g.ekle(34_000, olcum(mapOf("T" to "20.6")))
        val p = g.pencere("T", null)
        assertArrayEquals(longArrayOf(0, 1_000, 2_000, 30_000, 33_000, 34_000), p.xs)
        assertArrayEquals(booleanArrayOf(true, false, false, true, true, false), p.parcaBasi)
        assertEquals(34_000L, p.sonGecerliMs)
        assertEquals(1, p.basamak(0))
    }

    @Test
    fun grafikPenceresiSimdiyeGoreOlculur() {
        val g = Gecmis(10)
        g.ekle(0, olcum(mapOf("T" to "1")))
        g.ekle(60_000, olcum(mapOf("T" to "2")))
        // Son ornege gore 15 dk: ikisi de pencerede.
        assertEquals(2, g.pencere("T", 15 * 60_000L).boyut)
        // Simdiye gore (akis 20 dk once durdu): pencere bos, son olcumun zamani bilinir.
        val bos = g.pencere("T", 15 * 60_000L, bitisMs = 60_000L + 20 * 60_000L)
        assertEquals(0, bos.boyut)
        assertEquals(60_000L, bos.sonGecerliMs)
        // Olcunun hic degeri yoksa son zaman da yoktur.
        assertEquals(-1L, g.pencere("UV", null).sonGecerliMs)
    }

    // ------------------------------------------------------------ eksen

    @Test
    fun eksenAdimiCozunurluktenKucukOlmaz() {
        // Neredeyse duz tam sayi seri (1005-1006): adim en az 1, etiketler tekrar etmez.
        val tam = eksenOlcegi(1005.0, 1006.0, cozunurluk(0))
        assertTrue(tam.adim >= 1.0)
        assertEquals(0, tam.basamak)
        assertEquals(tam.etiketler().size, tam.etiketler().toSet().size)
        assertTrue(tam.etiketler().size >= 2)
        // Duz ondalikli seri (24.6 sabit): adim en az 0.1, tek basamak.
        val duz = eksenOlcegi(24.6, 24.6, cozunurluk(1))
        assertTrue(duz.adim >= 0.1 - 1e-12)
        assertEquals(1, duz.basamak)
        assertEquals(duz.etiketler().size, duz.etiketler().toSet().size)
        assertTrue(duz.etiketler().size >= 2)
        // Iki basamakli deger (51.70) de ondaliklidir: adim 0.1'in altina inmez.
        val nem = eksenOlcegi(51.70, 51.72, cozunurluk(2))
        assertTrue(nem.adim >= 0.1 - 1e-12)
        assertEquals(nem.etiketler().size, nem.etiketler().toSet().size)
        // Genis aralik: 1-2-5 adimi, kayan nokta gurultusu etikete girmez.
        val genis = eksenOlcegi(0.0, 47.3, cozunurluk(1))
        assertEquals(10.0, genis.adim, 1e-9)
        assertTrue(genis.etiketler().all { !it.contains("0000") })
        // Etiketler alt..ust icinde.
        genis.degerler().forEach { assertTrue(it >= genis.alt - 1e-9 && it <= genis.ust + 1e-9) }
    }

    @Test
    fun zamanEtiketleriTekrarEtmez() {
        assertEquals(ZamanBicimi.SAAT_SANIYE, zamanBicimi(60_000))
        assertEquals(ZamanBicimi.SAAT_DAKIKA, zamanBicimi(3_600_000))
        assertEquals(ZamanBicimi.GUN_SAAT, zamanBicimi(2 * 86_400_000L))
        val liste = listOf(0L to "12:00", 1L to "12:00", 2L to "12:01", 3L to "12:01")
        assertEquals(listOf(0L to "12:00", 2L to "12:01"), ardisikTekil(liste))
    }

    // ------------------------------------------------------------ sinyal

    /** RSSI kademeleri: -60/-70/-80/-90 dBm sinirlari ve cubuk sayilari. */
    @Test
    fun sinyalKademeleri() {
        assertEquals(SinyalSeviyesi.COK_GUCLU, sinyalSeviyesi(-45))
        assertEquals(SinyalSeviyesi.COK_GUCLU, sinyalSeviyesi(-60))
        assertEquals(SinyalSeviyesi.GUCLU, sinyalSeviyesi(-61))
        assertEquals(SinyalSeviyesi.GUCLU, sinyalSeviyesi(-70))
        assertEquals(SinyalSeviyesi.ORTA, sinyalSeviyesi(-71))
        assertEquals(SinyalSeviyesi.ORTA, sinyalSeviyesi(-80))
        assertEquals(SinyalSeviyesi.ZAYIF, sinyalSeviyesi(-81))
        assertEquals(SinyalSeviyesi.ZAYIF, sinyalSeviyesi(-90))
        assertEquals(SinyalSeviyesi.COK_ZAYIF, sinyalSeviyesi(-91))
        assertEquals(listOf(4, 3, 2, 1, 0), SinyalSeviyesi.entries.map { it.cubuk })
        assertEquals("−67 dBm", dbmMetni(-67))
        assertEquals("0 dBm", dbmMetni(0))
    }

    // ------------------------------------------------------------ metinler

    @Test
    fun varsayilanDilIngilizce() {
        assertEquals("en", Tercihler.VARSAYILAN_DIL)
        assertSame(MetinlerEn, metinler(Tercihler.VARSAYILAN_DIL))
        assertSame(MetinlerTr, metinler("tr"))
        assertSame(MetinlerEn, metinler("??"))
    }

    /** Her metin alani iki dilde de dolu; olcu adlari tum alanlari kapsar. */
    @Test
    fun ikiDilEksiksiz() {
        for (m in listOf(MetinlerTr, MetinlerEn)) {
            for (f in Metinler::class.java.declaredFields) {
                f.isAccessible = true
                val v = f.get(m)
                if (v is String) assertTrue("${f.name} bos", v.isNotBlank())
            }
            ALANLAR.forEach { a ->
                assertTrue("ALAN_ADLARI ${a.anahtar}", m.ALAN_ADLARI[a.anahtar]?.isNotBlank() == true)
                assertTrue("ALAN_KISALARI ${a.anahtar}", m.ALAN_KISALARI[a.anahtar]?.isNotBlank() == true)
            }
        }
        assertEquals(MetinlerTr.ALAN_ADLARI.keys, MetinlerEn.ALAN_ADLARI.keys)
        // Degiskenli metinler degeri yazar.
        assertTrue(MetinlerTr.KAYIT_SURUYOR("hws1000_x").contains("hws1000_x.csv"))
        assertTrue(MetinlerEn.SESSIZ(42).contains("42"))
        assertTrue(MetinlerEn.BILDIRIM_GNSS(3, false).contains("no fix"))
    }

    /**
     * Cihaz WiFi menuden kapatilip acilinca BLE'ye kendi modul komutlarini
     * yazar (2 Aralik 2026'da olculdu, pc/PROTOKOL.md). Satirin onunde yarim
     * kalmis cercevenin kuyrugu olabilir.
     */
    @Test
    fun wifiBildirimiTaninir() {
        assertEquals(true, wifiBildirimi("@HF!AT+WIFI=DOWN"))
        assertEquals(false, wifiBildirimi("@HF!AT+WIFI=UP"))
        assertEquals(true, wifiBildirimi("\"BAT\":62,\"RTC\":\"2026-12@HF!AT+WIFI=DOWN"))
        assertEquals(null, wifiBildirimi("@HF!AT+BLE=on"))
        assertEquals(null, wifiBildirimi("OK!"))
    }
}
