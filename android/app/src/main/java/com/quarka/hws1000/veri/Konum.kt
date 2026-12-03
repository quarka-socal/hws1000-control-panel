package com.quarka.hws1000.veri

import kotlin.math.abs

/**
 * Cihazin konum metnini ondalik dereceye cevirir (PC: iz.go izKoordinat).
 *
 * Olculen bicim: yarimkure harfi + ondalik derece, 6 hane — "N41.008240",
 * "E28.978359". "S"/"W" negatiftir. Yarimkure harfi yalnizca metnin BASINDA
 * ya da SONUNDA aranir: ortadaki harfleri silen bir ayiklama bilimsel
 * gosterimi ("1.5E2") sessizce "1.52" yapardi. Aralik disi (|v| > 180),
 * bos ya da bozuk metin gecersizdir (null).
 */
fun izKoordinat(metin: String): Double? {
    var m = metin.trim()
    if (m.isEmpty()) return null
    var isaret = 1.0
    val bas = yarimkure(m[0])
    if (bas != null) {
        isaret = bas
        m = m.substring(1).trim()
    } else {
        val son = yarimkure(m[m.length - 1])
        if (son != null) {
            isaret = son
            m = m.substring(0, m.length - 1).trim()
        }
    }
    if (m.isEmpty()) return null
    val v = goSayi(m) ?: return null
    if (v.isNaN() || v.isInfinite() || abs(v) > 180) return null
    return isaret * v
}

private fun yarimkure(ch: Char): Double? = when (ch) {
    'N', 'n', 'E', 'e' -> 1.0
    'S', 's', 'W', 'w' -> -1.0
    else -> null
}

/**
 * Cercevede GECERLI bir konum var mi (PC: gnss.go KonumVar). Uc durum "yok"
 * sayilir:
 *  - alanlar hic gelmemis (cihaz uyduyu gormuyor — olculen davranis),
 *  - bos ya da sayiya cevrilemeyen metin,
 *  - 0.000000 / 0.000000 (kilavuz ornegi fix yokken boyle; Gine
 *    Korfezi'ndeki bu nokta gercek bir olcum olamaz).
 */
fun konumVar(o: Olcum?): Boolean {
    if (o == null) return false
    val en = izKoordinat(o.deger["LATI"] ?: "") ?: return false
    val boy = izKoordinat(o.deger["LONGI"] ?: "") ?: return false
    return abs(en) >= 1e-4 || abs(boy) >= 1e-4
}

/** Arayuzde gosterilecek "enlem, boylam" (cihazdan geldigi gibi). */
fun konumMetni(o: Olcum?): String {
    if (o == null || !konumVar(o)) return ""
    return (o.deger["LATI"] ?: "") + ", " + (o.deger["LONGI"] ?: "")
}
