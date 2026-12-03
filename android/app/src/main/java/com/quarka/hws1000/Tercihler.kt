package com.quarka.hws1000

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Arayuz tercihleri: tema, dil ve ekranlardaki secimler. Kullanicinin yaptigi
 * HER secim kalicidir (SCD41'de sicaklik bandi secimi kaydedilmedigi icin gece
 * olcumunde sessizce sifirlanmisti); uygulama yeniden acildiginda ya da surec
 * olduruldugunde ayni secimle acilir.
 *
 * Olcum ve kayit durumu [Ayarlar]'dadir; burasi yalnizca gorunumle ilgilidir.
 * Ikisi ayni tercih dosyasini paylasir, anahtarlar cakismaz.
 */
class Tercihler private constructor(baglam: Context) {

    companion object {
        /** Ayarlar ile ayni dosya (anahtarlar farkli). */
        private const val DOSYA = "ayarlar"

        @SuppressLint("StaticFieldLeak")
        @Volatile private var ornek: Tercihler? = null

        fun al(baglam: Context): Tercihler = ornek ?: synchronized(this) {
            ornek ?: Tercihler(baglam.applicationContext).also { ornek = it }
        }

        /** Varsayilan dil Ingilizcedir (kisayol adi da Ingilizce). */
        const val VARSAYILAN_DIL = "en"
    }

    private val p = baglam.getSharedPreferences(DOSYA, Context.MODE_PRIVATE)

    private val _tema = MutableStateFlow(p.getString("tema", null) ?: "koyu")
    /** "koyu" ya da "acik" (bkz. ui.theme.TemaKipi). */
    val tema: StateFlow<String> = _tema.asStateFlow()

    private val _dil = MutableStateFlow(p.getString("dil", null) ?: VARSAYILAN_DIL)
    /** "en" ya da "tr". */
    val dil: StateFlow<String> = _dil.asStateFlow()

    private val _grafikAlani = MutableStateFlow(p.getString("grafikAlani", null) ?: "T")
    /** Grafikte secili olcunun anahtari. */
    val grafikAlani: StateFlow<String> = _grafikAlani.asStateFlow()

    private val _grafikAraligi = MutableStateFlow(p.getInt("grafikAraligi", 1).coerceIn(0, 2))
    /** 0: son 15 dk, 1: son 60 dk, 2: tumu. */
    val grafikAraligi: StateFlow<Int> = _grafikAraligi.asStateFlow()

    private val _tumCihazlar = MutableStateFlow(p.getBoolean("tumCihazlar", false))
    /** Baglanti listesinde adi HWS ile baslamayan cihazlar da gosterilsin mi. */
    val tumCihazlar: StateFlow<Boolean> = _tumCihazlar.asStateFlow()

    fun temaSec(kod: String) {
        _tema.value = kod
        p.edit { putString("tema", kod) }
    }

    fun dilSec(kod: String) {
        _dil.value = kod
        p.edit { putString("dil", kod) }
    }

    fun grafikAlaniSec(anahtar: String) {
        _grafikAlani.value = anahtar
        p.edit { putString("grafikAlani", anahtar) }
    }

    fun grafikAraligiSec(aralik: Int) {
        _grafikAraligi.value = aralik
        p.edit { putInt("grafikAraligi", aralik) }
    }

    fun tumCihazlarSec(ac: Boolean) {
        _tumCihazlar.value = ac
        p.edit { putBoolean("tumCihazlar", ac) }
    }
}
