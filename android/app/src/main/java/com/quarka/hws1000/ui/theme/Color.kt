package com.quarka.hws1000.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Uygulamanin TUM renkleri yalnizca bu dosyada tanimlidir (SCD41 uygulamasinin
 * biciminde). Baska hicbir Kotlin dosyasinda sabit renk degeri yoktur; ekranlar
 * renkleri [Renk] uzerinden etkin paletten okur (grafik ve iz cizimi dahil).
 *
 * Iki palet vardir: koyu ve acik. Ikisi de AYNI rol kumesini doldurur; boylece
 * ekranlar tema farkini bilmeden calisir. Sistem kipini izleyen ucuncu bir
 * secenek yoktur (bkz. TemaKipi).
 *
 * Yesil/sari/kirmizi yalnizca BAGLANTI DURUMUNU anlatir; hicbir dugme, sekme
 * ya da uygulama durumu (kayit, GNSS) bu renkleri kullanmaz. Olcum degerleri
 * renk yorumu almaz (cihazin kendi ekraniyla ayni tarafsizlikta okunur).
 */

/** Bir temanin renk rolleri. */
class Palet(
    /** Tek vurgu rengi: secili ogeler, cizgi, KAYIT/GNSS rozetleri. */
    val vurgu: Color,
    /** Vurgulu dugme ve secili ogelerin zemini. */
    val vurguKap: Color,
    /** Vurgu dolgusu uzerindeki yazi. */
    val vurguUstu: Color,
    /** Pencere zemini. */
    val zemin: Color,
    /** Kart ve satir kutusu yuzeyi. */
    val yuzey: Color,
    /** Kabarik yuzey: dugme, secim kutusu, balon. */
    val yuzey2: Color,
    /** Gomuk yuzey: giris alanlari, secili sekme. */
    val yuzey3: Color,
    val murekkep: Color,
    val murekkep2: Color,
    val murekkep3: Color,
    val cizgi: Color,
    /** Baglanti durumu: bagli. */
    val iyi: Color,
    /** Baglanti durumu: baglaniyor / dikkat. */
    val izle: Color,
    /** Hata, tehlikeli eylem. */
    val kotu: Color,
    /** Kirmizi uyari kutusundaki yazi. */
    val uyariMetni: Color,
    /** Grafikte olcum gelmeyen surenin taramasi. */
    val bosluk: Color,
    // ---- Material 3 semasinin geri kalan rolleri (bilesenler bunlari kullanir)
    val tersVurgu: Color,
    val tersYuzey: Color,
    val tersMurekkep: Color,
    val hataKap: Color,
    val hataKapUstu: Color,
    val perde: Color,
    val yuzeyParlak: Color,
    val yuzeyLos: Color,
    val kapEnAlt: Color,
    val kapAlt: Color,
    val kap: Color,
    val kapUst: Color,
    val kapEnUst: Color,
)

// ------------------------------------------------------------------ koyu tema
// PC panelinin paleti (pc/web/stil.css): notr koyu zemin, tek vurgu rengi.
val KoyuPalet = Palet(
    vurgu = Color(0xFF6FD3C7),
    vurguKap = Color(0xFF15302E),
    vurguUstu = Color(0xFF0A0F13),
    zemin = Color(0xFF0A0F13),
    yuzey = Color(0xFF131B21),
    yuzey2 = Color(0xFF202C35),
    yuzey3 = Color(0xFF161F26),
    murekkep = Color(0xFFE6EEF3),
    murekkep2 = Color(0xFFA0B1BC),
    murekkep3 = Color(0xFF6F8290),
    cizgi = Color(0xFF26343E),
    iyi = Color(0xFF4CAF50),
    izle = Color(0xFFFFC534),
    kotu = Color(0xFFEF5350),
    uyariMetni = Color(0xFFFFB3B1),
    bosluk = Color(0x1FA0B1BC),
    tersVurgu = Color(0xFF1E6F66),
    tersYuzey = Color(0xFFE6EEF3),
    tersMurekkep = Color(0xFF0A0F13),
    hataKap = Color(0xFF3A1615),
    hataKapUstu = Color(0xFFF5C6C4),
    perde = Color(0xFF050809),
    yuzeyParlak = Color(0xFF2A363E),
    yuzeyLos = Color(0xFF0A0F13),
    kapEnAlt = Color(0xFF070C0F),
    kapAlt = Color(0xFF111920),
    kap = Color(0xFF161F26),
    kapUst = Color(0xFF1B252C),
    kapEnUst = Color(0xFF212C34),
)

// ------------------------------------------------------------------ acik tema
// Vurgu, murekkep ve durum tonlari acik zeminde okunacak kadar koyulastirilmistir:
// koyu temanin acik turkuazi ve parlak sarisi beyaz uzerinde okunmaz.
val AcikPalet = Palet(
    vurgu = Color(0xFF00695C),
    vurguKap = Color(0xFFD5EFEB),
    vurguUstu = Color(0xFFFFFFFF),
    zemin = Color(0xFFF2F6F9),
    yuzey = Color(0xFFFFFFFF),
    yuzey2 = Color(0xFFE6EDF2),
    yuzey3 = Color(0xFFF1F5F8),
    murekkep = Color(0xFF101A20),
    murekkep2 = Color(0xFF44535E),
    murekkep3 = Color(0xFF6B7A86),
    cizgi = Color(0xFFCBD8E1),
    iyi = Color(0xFF2E7D32),
    izle = Color(0xFF9A6200),
    kotu = Color(0xFFC62828),
    uyariMetni = Color(0xFF8E1F1B),
    bosluk = Color(0x1A44535E),
    tersVurgu = Color(0xFF6FD3C7),
    tersYuzey = Color(0xFF1B252C),
    tersMurekkep = Color(0xFFF0F4F7),
    hataKap = Color(0xFFFBE2E1),
    hataKapUstu = Color(0xFF6E1512),
    perde = Color(0xFF000000),
    yuzeyParlak = Color(0xFFFFFFFF),
    yuzeyLos = Color(0xFFDDE5EB),
    kapEnAlt = Color(0xFFFFFFFF),
    kapAlt = Color(0xFFF8FBFD),
    kap = Color(0xFFF1F5F8),
    kapUst = Color(0xFFEAF0F4),
    kapEnUst = Color(0xFFE3EAEF),
)

/**
 * Konsol HER IKI temada da koyudur: oradaki metin cihazin kendi ciktisidir,
 * uygulamanin yuzeyi degil (seri terminal gelenegi de koyu zemindir).
 */
object KonsolRenk {
    val zemin = Color(0xFF0B1116)
    val cizgi = Color(0xFF26343E)
    val murekkep = Color(0xFFC8D6E0)
    val soluk = Color(0xFF6F8290)
    val gonderilen = Color(0xFF6FD3C7)
}
