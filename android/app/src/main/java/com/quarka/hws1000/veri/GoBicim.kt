package com.quarka.hws1000.veri

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * PC surumuyle (Go) ayni metni ureten bicim yardimcilari.
 *
 * Neden ayri: Android'in kendi bicimleyicileri telefonun YEREL AYARINA
 * uyar. Turkce yerel ayarda String.format("%.1f", 0.4) "0,4" yazar — bu bir
 * CSV hucresinin ortasina virgul koymak, yani dosyayi bozmak demektir; ayni
 * sekilde "id".uppercase(tr) "İD" olur. Bu dosyadaki her islev yerel ayardan
 * bagimsizdir ve Go'nun fmt/strconv/time ciktisinin aynisini uretir; boylece
 * telefonda yazilan dosyalar PC panelinde de ayni okunur.
 */

/** Tarih/saat bicimleri (Go: "2006-01-02 15:04:05", "15:04:05", "20060102_150405"). */
private val TARIH_SAAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
private val SAAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
private val DOSYA_DAMGASI: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.ROOT)
private val DAKIKA: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)
private val RFC3339_UTC: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC)

private fun yerel(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())

fun tarihSaat(ms: Long): String = TARIH_SAAT.format(yerel(ms))
fun saatMetni(ms: Long): String = SAAT.format(yerel(ms))
fun dosyaDamgasi(ms: Long): String = DOSYA_DAMGASI.format(yerel(ms))
fun dakikaMetni(ms: Long): String = DAKIKA.format(yerel(ms))

/** GPX/GeoJSON zamani: UTC, RFC 3339 (Go: time.RFC3339, UTC). */
fun rfc3339Utc(ms: Long): String = RFC3339_UTC.format(Instant.ofEpochMilli(ms))

/**
 * "yyyy-MM-dd HH:mm:ss" metnini YEREL saat dilimine gore okur
 * (Go: time.ParseInLocation(..., time.Local)). Okunamazsa null.
 */
fun tarihSaatOku(metin: String): Long? = try {
    LocalDateTime.parse(metin, TARIH_SAAT).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
} catch (_: Exception) {
    null
}

/**
 * Go'nun fmt.Sprintf("%.Nf", x) ciktisi. Ikili degerin TAM ondalik acilimi
 * yarida-cifte kuraliyla yuvarlanir (Go/strconv boyle yapar; Java'nin
 * bicimleyicisi kisa ondalik gosterimi yarida-yukari yuvarlar ve ornegin
 * 0.25 icin "0.3" yazar, Go "0.2" yazar).
 */
fun ondalik(x: Double, basamak: Int): String {
    if (x.isNaN()) return "NaN"
    if (x.isInfinite()) return if (x > 0) "+Inf" else "-Inf"
    val metin = BigDecimal(x).setScale(basamak, RoundingMode.HALF_EVEN).toPlainString()
    // Go negatif sifiri isaretiyle yazar ("-0.0"); BigDecimal'de -0 yoktur.
    val negatif = x < 0 || (x == 0.0 && 1.0 / x < 0)
    return if (negatif && !metin.startsWith("-")) "-$metin" else metin
}

/** Go math.Round: yarida sifirdan uzaga (tam ikili deger uzerinden). */
fun goYuvarla(x: Double): Double {
    if (x.isNaN() || x.isInfinite()) return x
    return BigDecimal(x).setScale(0, RoundingMode.HALF_UP).toDouble()
}

private val ONDALIK_SAYI = Regex("""[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?""")

/**
 * Go strconv.ParseFloat(s, 64) karsiligi (ondalik bicim + inf/nan).
 *
 * Kotlin'in toDouble'i Go'nun reddettigi bicimleri de kabul eder ("1.5f",
 * "0x1p3", "Infinity") ve tasmayi hata saymaz; bu islev Go ile ayni sinirlari
 * uygular. Bastaki/sondaki bosluk ATILMAZ: cagiran kirpar (Go'daki gibi).
 */
fun goSayi(s: String): Double? {
    if (ONDALIK_SAYI.matches(s)) {
        val v = s.toDoubleOrNull() ?: return null
        return if (v.isInfinite()) null else v   // Go: ErrRange
    }
    return when (s.lowercase(Locale.ROOT)) {
        "inf", "+inf", "infinity", "+infinity" -> Double.POSITIVE_INFINITY
        "-inf", "-infinity" -> Double.NEGATIVE_INFINITY
        "nan" -> Double.NaN
        else -> null
    }
}

/**
 * Go encoding/json'un float64 yazimi: en kisa geri donuslu basamaklar,
 * 1e-6 <= |x| < 1e21 araliginda duz ondalik ("61.2", "100"), disinda ustel
 * ("1e-7", "1e+21").
 */
fun goJsonSayi(x: Double): String {
    require(!x.isNaN() && !x.isInfinite()) { "JSON sayi olamaz: $x" }
    if (x == 0.0) return if (1.0 / x < 0) "-0" else "0"
    val bd = BigDecimal(x.toString())   // en kisa geri donuslu ondalik
    val mutlak = Math.abs(x)
    if (mutlak >= 1e-6 && mutlak < 1e21) {
        return bd.stripTrailingZeros().toPlainString()
    }
    val sade = bd.stripTrailingZeros()
    val basamaklar = sade.unscaledValue().abs().toString()
    val us = basamaklar.length - 1 - sade.scale()
    val govde = if (basamaklar.length > 1) basamaklar[0] + "." + basamaklar.substring(1)
    else basamaklar
    val isaret = if (x < 0) "-" else ""
    // Go: en az iki haneli us ("e-07"), json bunu "e-7"ye kisaltir.
    val usMetni = if (us < 0) "e-" + (-us).toString() else "e+" + us.toString().padStart(2, '0')
    return isaret + govde + usMetni
}

/**
 * Go json.Marshal'in metin kacisi (escapeHTML acik): <, >, & ve kontrol
 * karakterleri \u00XX, U+2028/U+2029 kacirilir; diger Unicode oldugu gibi.
 */
fun goJsonMetin(s: String): String {
    val sb = StringBuilder(s.length + 2)
    sb.append('"')
    for (ch in s) {
        when {
            ch == '"' -> sb.append("\\\"")
            ch == '\\' -> sb.append("\\\\")
            ch == '\n' -> sb.append("\\n")
            ch == '\r' -> sb.append("\\r")
            ch == '\t' -> sb.append("\\t")
            ch == '\b' -> sb.append("\\b")
            ch == '\u000c' -> sb.append("\\f")
            ch < ' ' || ch == '<' || ch == '>' || ch == '&' ->
                sb.append("\\u00").append(HEX[ch.code shr 4]).append(HEX[ch.code and 0xF])
            ch == ' ' -> sb.append("\\u2028")
            ch == ' ' -> sb.append("\\u2029")
            else -> sb.append(ch)
        }
    }
    sb.append('"')
    return sb.toString()
}

private const val HEX = "0123456789abcdef"

/**
 * Bayt sirasini koruyan cozumleme: ISO-8859-1'de her bayt tek karakterdir.
 * Cerceve sinirlari (ASCII isaretler) Go'daki bayt konumlarinin aynisiyla
 * bulunur; metin alanlari sonra UTF-8 olarak geri cozulur.
 */
fun latin1denUtf8(s: String): String = String(s.toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8)
