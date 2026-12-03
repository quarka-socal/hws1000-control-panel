package com.quarka.hws1000.ui

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToLong

/*
 * Grafik olceginin saf hesaplari (Android'e bagli degil; JVM testleriyle
 * denetlenir).
 */

/** Y ekseni olcegi: gorunen alt/ust sinir, izgara adimi ve etiket basamagi. */
data class EksenOlcegi(val alt: Double, val ust: Double, val adim: Double, val basamak: Int) {
    /** Izgara degerleri: adimin katlari, [alt]..[ust] icinde, kucukten buyuge. */
    fun degerler(): List<Double> {
        val k0 = ceil(alt / adim - 1e-9).toLong()
        val k1 = floor(ust / adim + 1e-9).toLong()
        if (k1 < k0) return emptyList()
        return (k0..k1).map { it * adim }
    }

    /** Izgara etiketleri; ardisik etiketler hicbir zaman ayni yazilmaz. */
    fun etiketler(): List<String> = degerler().map { sabitOndalik(it, basamak) }
}

/** 1-2-5 adimli "guzel" adim: [aralik] yaklasik [hedef] parcaya bolunur. */
fun guzelAdim(aralik: Double, hedef: Int = 4): Double {
    if (aralik <= 0.0 || aralik.isNaN() || aralik.isInfinite()) return 1.0
    val kaba = aralik / hedef
    val buyukluk = 10.0.pow(floor(log10(kaba)))
    val n = kaba / buyukluk
    return when {
        n < 1.5 -> 1.0
        n < 3.0 -> 2.0
        n < 7.0 -> 5.0
        else -> 10.0
    } * buyukluk
}

/**
 * Yazilan degerin cozunurlugu: tam sayi serilerde 1, ondaliklilarda 0.1
 * (ARAYUZ_YONERGESI 3.7). [enCokBasamak] serideki degerlerin en buyuk ondalik
 * basamak sayisidir.
 */
fun cozunurluk(enCokBasamak: Int): Double = if (enCokBasamak > 0) 0.1 else 1.0

/**
 * [enAz]..[enCok] veri araligi icin olcek. Adim [cozunurluk]'ten KUCUK
 * OLAMAZ: olcum neredeyse duz oldugunda (ornegin 1005.9–1006.0) daha kucuk
 * bir adim ayni sayiyi ust uste birkac kez yazdirirdi. Duz seri cozunurlugun
 * birkac kati kadar genisletilir; ust ve altta kucuk bir pay birakilir.
 */
fun eksenOlcegi(enAz: Double, enCok: Double, cozunurluk: Double): EksenOlcegi {
    var alt = enAz
    var ust = enCok
    if (ust - alt < cozunurluk) {
        val orta = (alt + ust) / 2
        alt = orta - cozunurluk * 3
        ust = orta + cozunurluk * 3
    }
    val pay = (ust - alt) * 0.08
    alt -= pay
    ust += pay
    // Kayan nokta gurultusu (0.30000000000000004) adimi bozmasin.
    val adim = max(cozunurluk, (guzelAdim(ust - alt) / cozunurluk).roundToLong().coerceAtLeast(1) * cozunurluk)
    val basamak = if (adim >= 1.0 - 1e-9) 0 else ceil(-log10(adim) - 1e-9).toInt()
    return EksenOlcegi(alt, ust, adim, basamak)
}

/** Zaman ekseni etiketinin bicimi: aralik kisaldikca ayrinti artar. */
enum class ZamanBicimi { SAAT_SANIYE, SAAT_DAKIKA, GUN_SAAT }

/** 3 dakikadan kisa aralikta saniye yazilir, 24 saatten uzunda gun de yazilir. */
fun zamanBicimi(aralikMs: Long): ZamanBicimi = when {
    aralikMs < 180_000L -> ZamanBicimi.SAAT_SANIYE
    aralikMs < 86_400_000L -> ZamanBicimi.SAAT_DAKIKA
    else -> ZamanBicimi.GUN_SAAT
}

/** Ardisik ayni etiketleri tek birakir (cok kisa araliklarda tekrar olmasin). */
fun <T> ardisikTekil(liste: List<Pair<T, String>>): List<Pair<T, String>> =
    liste.filterIndexed { i, p -> i == 0 || p.second != liste[i - 1].second }
