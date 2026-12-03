package com.quarka.hws1000.veri

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Grafik icin olcum akisindaki kopukluklari belirler: kopuklugun ARDINDAN
 * gelen ilk olcum yeni bir cizgi parcasinin basidir, aradaki bosluktan duz
 * cizgi gecirilmez. Kayit dosyasina hicbir sey yazmaz; dosya bicimi degismez.
 *
 * Kopukluk sayilanlar:
 *  - baglanti koptu ([baglantiKoptu]); yeniden baglanilinca gelen ilk olcum
 *    yeni parcadir,
 *  - iki olcum arasindaki sure beklenen araligin 3 katini (en az 20 sn) asti:
 *    baglanti "bagli" gorunurken cihaz susmus olabilir.
 *
 * Beklenen aralik, cihaza yazilan gonderme araligidir. Cihaz baska bir
 * aralikla gonderiyorsa (akis baslatma kapali, aralik cihazdan ayarlanmis)
 * ust uste benzer iki uzun aralik gorulunce o aralik ogrenilir; yoksa
 * 60 sn'lik akista her olcum kopuk sayilirdi.
 *
 * Zaman tekduze saattir (elapsedRealtime): telefonun saati ileri geri
 * alinsa da sure dogru olculur. Tek is parcacigindan (merkez) kullanilir.
 */
class KopuklukIzleyici {

    companion object {
        /** Esik hicbir zaman bundan kisa olmaz: BLE'nin kisa takilmalari kopukluk sayilmaz. */
        const val EN_KISA_ESIK_MS = 20_000L
    }

    private var sonMono = 0L
    private var oncekiFarkMs = 0L
    private var ogrenilenMs = 0L
    private var bekleyen = false

    /** Kopukluk esigi (ms); [beklenenSn]: cihaza yazilan gonderme araligi. */
    fun esikMs(beklenenSn: Int): Long =
        max(EN_KISA_ESIK_MS, max(3_000L * beklenenSn, 3 * ogrenilenMs))

    /** Baglanti koptu: bir sonraki olcum yeni parcanin basidir. */
    fun baglantiKoptu() {
        bekleyen = true
    }

    /**
     * Gonderme araligi degisti ya da yeni baglanti kuruldu (cihaza yeni aralik
     * yazildi): ogrenilen aralik gecersizdir.
     */
    fun aralikDegisti() {
        ogrenilenMs = 0L
        oncekiFarkMs = 0L
    }

    /** Yeni olcum geldi; bu olcumden ONCE kopukluk varsa true. */
    fun olcum(mono: Long, beklenenSn: Int): Boolean {
        val onceki = sonMono
        sonMono = mono
        if (onceki == 0L) {
            bekleyen = false
            return false
        }
        val fark = mono - onceki
        if (bekleyen) {
            // Kopus suresi bir gonderme araligi ornegi degildir.
            oncekiFarkMs = 0L
            bekleyen = false
            return true
        }
        val esikOnce = esikMs(beklenenSn)
        if (fark > esikOnce && oncekiFarkMs > esikOnce &&
            abs(fark - oncekiFarkMs) <= max(fark, oncekiFarkMs) / 4
        ) {
            ogrenilenMs = min(fark, oncekiFarkMs)
        }
        oncekiFarkMs = fark
        return fark > esikMs(beklenenSn)
    }
}
