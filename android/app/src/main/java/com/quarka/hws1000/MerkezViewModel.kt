package com.quarka.hws1000

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.quarka.hws1000.iz.IzCevap
import com.quarka.hws1000.iz.cevap
import com.quarka.hws1000.iz.geoJson
import com.quarka.hws1000.iz.gpx
import com.quarka.hws1000.kayit.OturumDosyasi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Disa aktarilabilen dosya turleri (dugme adlari arayuzde, Metinler'dedir). */
enum class DisaTur(val uzanti: String, val mime: String) {
    CSV(".csv", "text/csv"),
    HAM(".txt", "text/plain"),
    GPX(".gpx", "application/gpx+xml"),
    GEOJSON(".geojson", "application/geo+json"),
}

/**
 * Ince arayuz katmani: butun durum [Merkez]'dedir (surec basina tek), burasi
 * yalnizca akislari ve islemleri ekrana acar.
 */
class MerkezViewModel(uygulama: Application) : AndroidViewModel(uygulama) {
    val merkez = Merkez.al(uygulama)
    /** Tema, dil ve ekran secimleri (kalici). */
    val tercih = Tercihler.al(uygulama)
    val durum = merkez.durum
    val gunluk = merkez.gunluk
    val gecmisSurum = merkez.gecmisSurum
    val onPlanSurum = merkez.onPlanSurum

    private val _oturumlar = MutableStateFlow<List<OturumDosyasi>>(emptyList())
    val oturumlar: StateFlow<List<OturumDosyasi>> = _oturumlar.asStateFlow()

    fun oturumlariYukle() {
        viewModelScope.launch(Dispatchers.IO) { _oturumlar.value = merkez.oturumlar() }
    }

    suspend fun komut(metin: String) = merkez.komut(metin)
    suspend fun saatiAyarla() = merkez.saatiAyarla()
    suspend fun cihazBilgisi() = merkez.cihazBilgisi()
    suspend fun gondermeAraligi(sn: Int) = merkez.gondermeAraligi(sn)

    fun bleTara(ac: Boolean) = merkez.bleTara(ac)
    fun bleBaglan(adres: String, ad: String) = merkez.bleBaglan(adres, ad)
    fun bleKes() = merkez.bleKes()
    fun sinyalOku() = merkez.sinyalOku()

    fun ayarGuncelle(
        otoBaglan: Boolean? = null,
        kayitAraligi: Int? = null,
        gondermeAraligi: Int? = null,
        akisKendiliginden: Boolean? = null,
        bootSurdur: Boolean? = null,
    ) = merkez.ayarGuncelle(otoBaglan, kayitAraligi, gondermeAraligi, akisKendiliginden, bootSurdur)

    suspend fun kayitBaslat() = merkez.kayitBaslat()
    suspend fun kayitDurdur() = merkez.kayitDurdur()
    suspend fun gnssBaslat() = merkez.gnssBaslat()
    suspend fun gnssDurdur() = merkez.gnssDurdur()
    suspend fun hepsiniDurdur() = merkez.hepsiniDurdur()

    /** Kayit dosyasindan iz (cizim + istatistik). */
    suspend fun izAc(ad: String): Result<IzCevap> = withContext(Dispatchers.IO) {
        runCatching { merkez.izOku(ad).cevap() }
    }

    /**
     * Paylasilacak/kaydedilecek dosyayi hazirlar. CSV ve ham dosya dogrudan
     * kayit klasorunden verilir; GPX/GeoJSON onbellekte uretilir.
     */
    suspend fun disaDosyasi(ad: String, tur: DisaTur): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            when (tur) {
                DisaTur.CSV, DisaTur.HAM -> merkez.dosya(ad) ?: error("dosya bulunamadı: $ad")
                DisaTur.GPX, DisaTur.GEOJSON -> {
                    val iz = merkez.izOku(ad)
                    val klasor = File(getApplication<Application>().cacheDir, "disa").apply { mkdirs() }
                    File(klasor, iz.ad + tur.uzanti).apply {
                        writeText(if (tur == DisaTur.GPX) iz.gpx() else iz.geoJson(), Charsets.UTF_8)
                    }
                }
            }
        }
    }
}
