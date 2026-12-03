package com.quarka.hws1000.veri

/*
 * Olcum alanlari ve birimleri (HWS1000 Kullanim Kilavuzu, Bolum 5).
 * PC: alanlar.go — siralama, adlar ve birim kodlari birebir aynidir.
 *
 * Cihaz degerleri KENDI ayar birimiyle gonderir ve cercevede hangi birimi
 * kullandigini U_* alanlariyla bildirir. Bu yuzden deger hic degistirilmez,
 * yalnizca BIRIM ETIKETI cihazin bildirdigi koda gore yazilir. (Ureticinin
 * Android uygulamasi etiketi sabit yazar; cihaz basinci mbar gonderirken
 * "hPa" gosterir.)
 */

data class Alan(
    /** Cercevedeki anahtar (buyuk harf). */
    val anahtar: String,
    /** Panelde gorunen ad. */
    val ad: String,
    /** Grafik ve kisa basliklar. */
    val kisa: String,
    /** Sabit birim ("" ise [kod]'dan okunur). */
    val birim: String = "",
    /** U_T / U_RH / U_P / U_S / U_I. */
    val kod: String = "",
    /** Ana panelde kutu olarak gorunur mu. */
    val panelde: Boolean,
    /** Grafikte secilebilir mi. */
    val grafik: Boolean,
)

val ALANLAR: List<Alan> = listOf(
    Alan("T", "Sıcaklık", "Sıcaklık", kod = "U_T", panelde = true, grafik = true),
    Alan("RH", "Bağıl nem", "Bağıl nem", kod = "U_RH", panelde = true, grafik = true),
    Alan("CDP", "Çiy noktası", "Çiy nok.", kod = "U_T", panelde = true, grafik = true),
    Alan("HUMI", "Mutlak nem", "Mutlak nem", birim = "g/m³", panelde = true, grafik = true),
    Alan("AP", "Hava basıncı", "Basınç", kod = "U_P", panelde = true, grafik = true),
    Alan("WS", "Rüzgâr hızı", "Rüzgâr hızı", kod = "U_S", panelde = true, grafik = true),
    Alan("WD", "Rüzgâr yönü", "Rüzgâr yönü", birim = "°", panelde = true, grafik = true),
    Alan("LIGHT", "Işık şiddeti", "Işık", birim = "Lux", panelde = true, grafik = true),
    Alan("UV", "Morötesi", "Morötesi", kod = "U_I", panelde = true, grafik = true),
    Alan("IRT", "Kızılötesi sıcaklık", "Kızılötesi", kod = "U_T", panelde = true, grafik = true),
    Alan("MAG", "Pusula", "Pusula", birim = "°", panelde = true, grafik = true),
    Alan("ALT", "Yükseklik", "Yükseklik", birim = "m", panelde = true, grafik = true),
    Alan("RAIN", "Yağış", "Yağış", birim = "mm", panelde = false, grafik = true),
    Alan("BAT", "Pil", "Pil", birim = "%", panelde = true, grafik = true),
    Alan("BATV", "Pil gerilimi", "Pil gerilimi", birim = "V", panelde = false, grafik = true),
    Alan("HQNH", "QNH referans yüksekliği", "hQNH", birim = "m", panelde = false, grafik = false),
    Alan("HQFE", "QFE referans yüksekliği", "hQFE", birim = "m", panelde = false, grafik = false),
    Alan("LATI", "Enlem", "Enlem", birim = "°", panelde = false, grafik = false),
    Alan("LONGI", "Boylam", "Boylam", birim = "°", panelde = false, grafik = false),
    Alan("RTC", "Cihaz saati", "Cihaz saati", panelde = false, grafik = false),
)

/** Birim kodlari (Kilavuz Bolum 5, [U_T]...[U_I] satirlari). */
val BIRIM_KODLARI: Map<String, List<String>> = mapOf(
    "U_T" to listOf("℃", "℉"),
    "U_RH" to listOf("%RH", "℃dp", "℉dp", "g/m³"),
    "U_P" to listOf(
        "hPa", "mbar", "bar", "psi", "Pa", "kPa", "mmHg", "inHg", "mmH2O", "inH2O", "atm", "torr"
    ),
    "U_S" to listOf("m/s", "km/h", "ft/s", "mph", "knot"),
    "U_I" to listOf("W/m²", "mW/cm²", "µW/cm²"),
)

/** Arayuze giden alan tanimi; birim o anki cerceveye gore. */
data class AlanBilgi(
    val anahtar: String,
    val ad: String,
    val kisa: String,
    val birim: String,
    val panelde: Boolean,
    val grafik: Boolean,
    /** Bu alan son cercevede geldi mi. */
    val geldi: Boolean,
)

/** Cihazin bildirdigi birim kodu varsa onun etiketi, yoksa kilavuzdaki varsayilan. */
fun alanBirimi(a: Alan, o: Olcum?): String {
    if (a.birim.isNotEmpty()) return a.birim
    if (a.kod.isEmpty()) return ""
    val etiketler = BIRIM_KODLARI[a.kod] ?: return ""
    if (o != null) {
        o.deger[a.kod]?.let { m ->
            val i = kodSayisi(m)
            if (i >= 0 && i < etiketler.size) return etiketler[i]
        }
    }
    return etiketler.firstOrNull() ?: ""
}

fun kodSayisi(s: String): Int {
    val t = s.trim()
    if (t.isEmpty()) return -1
    var n = 0
    for (ch in t) {
        if (ch < '0' || ch > '9') return -1
        n = n * 10 + (ch - '0')
    }
    return n
}

/**
 * Arayuz icin alan tanimlari. Cihazin gondermedigi alanlar da listede kalir
 * ("---" gosterilir): donanim/yazilim surumune gore bazi alanlar hic gelmez.
 */
fun alanListesi(o: Olcum?): List<AlanBilgi> = ALANLAR.map { a ->
    AlanBilgi(
        anahtar = a.anahtar, ad = a.ad, kisa = a.kisa, birim = alanBirimi(a, o),
        panelde = a.panelde, grafik = a.grafik, geldi = o?.deger?.containsKey(a.anahtar) == true,
    )
}

/**
 * Kayit dosyasindaki kolon sirasi. Sabittir: oturum ortasinda cihaz bir
 * alani gondermeyi birakirsa kolonlar kaymaz.
 */
fun csvAnahtarlari(): List<String> = ALANLAR.map { it.anahtar }

/**
 * Cerceve ustyapisina ait, olcum olmayan anahtarlar. Birim kodlari (U_*)
 * etiketlerde kullanilir, ayri kolon olarak yazilmaz.
 */
val YAPI_ANAHTARLARI: Set<String> =
    setOf("U_T", "U_RH", "U_P", "U_S", "U_I", "ID", "METHOD", "VERSION")

private val ALAN_ANAHTARLARI: Set<String> = ALANLAR.map { it.anahtar }.toSet()

/** Anahtarin kendi kolonu var mi (ya da bilinen bir yapi alani mi). */
fun bilinenAnahtar(anahtar: String): Boolean =
    anahtar in YAPI_ANAHTARLARI || anahtar in ALAN_ANAHTARLARI

/**
 * Cihazin gonderdigi ama bu programda tanimli kolonu olmayan alan.
 *
 * Kilavuz "cihaza gore bazi icerikler bulunmayabilir" der ama eklenen
 * alanlardan hic soz etmez; cihaz ekraninda GNSS hizi/yonu/uydu sayisi var,
 * cerceveye girip girmedigi belgelenmemis. Bu yuzden taninmayan her anahtar
 * OLDUGU GIBI saklanir: ne kayitta ne arayuzde sessizce dusurulur.
 */
data class EkAlan(val anahtar: String, val deger: String)

/** Olcumdeki tanimsiz anahtarlar, anahtara gore sirali. */
fun ekAlanlar(o: Olcum?): List<EkAlan> {
    if (o == null) return emptyList()
    return o.deger.entries
        .filter { !bilinenAnahtar(it.key) }
        .map { EkAlan(it.key, it.value) }
        .sortedBy { it.anahtar }
}

/** Kayit dosyasindaki tek hucre ("SOG=2.9; SAT=12"); degerler geldigi gibi. */
fun ekAlanMetni(o: Olcum?): String =
    ekAlanlar(o).joinToString("; ") { it.anahtar + "=" + it.deger }
