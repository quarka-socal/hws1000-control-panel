package com.quarka.hws1000.veri

/**
 * Bir cerceveden cikan tek olcum (PC: cerceve.go, Olcum).
 *
 * Degerler cihazdan GELDIGI GIBI metin olarak saklanir: "10.40", "10.4"
 * olarak kisaltilmaz, "000" sifira dusurulmez. Program hicbir donusum
 * (birim, yuvarlama, duzeltme) yapmaz; sayisal kopya yalnizca grafik ve
 * istatistik icin [sayi] ile uretilir.
 */
data class Olcum(
    /** Telefon saati, "yyyy-MM-dd HH:mm:ss". */
    val tarih: String,
    /** Telefon saati, "HH:mm:ss". */
    val saat: String,
    val cihazId: String,
    /** Tasiyici: "ble". */
    val kaynak: String,
    /** ANAHTAR (buyuk harf) -> cihazdan geldigi gibi metin. */
    val deger: Map<String, String>,
    /** Kesilen cerceve metni (panel ve konsol icin). */
    val ham: String,
) {
    /** Grafik/istatistik icin sayisal kopya; deger yoksa ya da sayi degilse null. */
    fun sayi(anahtar: String): Double? = deger[anahtar]?.let { goSayi(it.trim()) }
}
