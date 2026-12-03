package com.quarka.hws1000.veri

/**
 * Cerceve cozumleyici (PC: cerceve.go — mantik birebir aynidir).
 *
 * Cihaz cercevesi (HWS1000, FW 1.40, olculdu):
 *
 *     {"id":"HWS1000P2026XXXXXXXX","params":{"T":24.6,"RH":51.7,...,
 *      "RTC":"2026-11-12 03:45:55"}},"method":"thing.event.property.post"}
 *
 * Kilavuzun orneginde "id" TIRNAKSIZDIR; yani cercevenin tamami gecerli JSON
 * olmayabilir. Bu yuzden yalnizca icteki params nesnesi kesilip ayristirilir:
 * "params":{ ... } suslu parantez sayaciyla eslenir, artan bayt kuyrukta
 * kalir. BLE bildirimi 20 bayt tasidigi icin cerceve parca parca gelir;
 * parcalar burada birikir.
 *
 * Ureticinin Android uygulamasindaki iki cokme nedeni burada olusamaz:
 * sondaki "{" dizin tasirmaz, bozuk cerceve yalnizca kendi parcasini
 * kaybettirir (bkz. PROTOKOL.md Bolum 5).
 *
 * Ikinci bicim HWS3000 ailesinin sabit genislikli ASCII cercevesidir
 * ($...%\r\n); ayni karakter araliklariyla okunur.
 *
 * Konumlar Go'daki BAYT konumlariyla aynidir: tampon ISO-8859-1 ile metne
 * cevrilir (her bayt tek karakter), metin alanlari sonra UTF-8 olarak geri
 * cozulur. Boylece bildirim sinirinda bolunen cok baytli bir karakter de
 * bozulmaz.
 */
class Cozumleyici(private val kaynak: String) {

    companion object {
        /** Kuyruk bu boyutu gecerse bastan kirpilir. */
        const val CERCEVE_SINIRI = 8192
        private const val PARAMS_ANAHTAR = "\"params\":"
        private const val ID_BASI = "{\"id\""
    }

    private var kuyruk = ByteArray(0)

    fun sifirla() {
        kuyruk = ByteArray(0)
    }

    /**
     * Gelen baytlari isler ve cikan olcumleri dondurur. Bir bildirimde
     * birden fazla cerceve tamamlanabilir.
     */
    fun ekle(b: ByteArray, simdiMs: Long): List<Olcum> {
        kuyruk += b
        if (kuyruk.size > CERCEVE_SINIRI) {
            kuyruk = kuyruk.copyOfRange(kuyruk.size - CERCEVE_SINIRI, kuyruk.size)
        }
        val cikti = mutableListOf<Olcum>()
        while (true) {
            val (o, tuketilen) = birCerceve(simdiMs)
            if (tuketilen == 0) break
            kuyruk = kuyruk.copyOfRange(tuketilen, kuyruk.size)
            if (o != null) cikti += o
        }
        return cikti
    }

    /**
     * Kuyrugun basindan bir cerceve okumayi dener. Donen sayi kuyruktan
     * atilacak bayt sayisidir (0 = henuz tam cerceve yok).
     */
    private fun birCerceve(simdiMs: Long): Pair<Olcum?, Int> {
        val s = String(kuyruk, Charsets.ISO_8859_1)

        // --- JSON cercevesi (HWS1000) -----------------------------------
        val i = s.indexOf(PARAMS_ANAHTAR)
        if (i >= 0) {
            val basla = s.indexOf('{', i)
            if (basla < 0) return null to 0
            val (govde, bitis) = kuseliEsle(s, basla)
            if (bitis < 0) {
                // Cerceve ya henuz tamamlanmadi ya da bozuk. Kuyrukta DAHA
                // SONRA baslayan bir cerceve varsa bozuk kisim atilir ve
                // oradan devam edilir; tek bozuk cerceve akisi kilitlemez.
                val k = sonrakiCerceveBasi(s, i + 1)
                if (k > 0) return null to k
                return null to 0
            }
            // Ham metin cercevenin KENDI basindan baslar; yoksa panelde
            // onceki cercevenin kuyrugu gorunur.
            val p = s.substring(0, basla).lastIndexOf(ID_BASI)
            val cerceveBasi = if (p >= 0) p else basla
            val o = jsonOlcumu(govde, s.substring(cerceveBasi, bitis), simdiMs)
                ?: return null to bitis   // govde ayristirilamadi: cerceve atilir
            // Kuyruk eki varsa onu da tuket (cercevenin dis suslu parantezi).
            var tuketilen = bitis
            val j = s.indexOf('}', bitis)
            if (j >= 0 && j - bitis < 64) tuketilen = j + 1
            return o to tuketilen
        }

        // --- Sabit genislikli ASCII cerceve (HWS3000) ---------------------
        val d = s.indexOf('$')
        if (d >= 0) {
            val y = s.indexOf('%', d)
            if (y >= 0) {
                val cerceve = s.substring(d, y + 1)
                var tuketilen = y + 1
                while (tuketilen < s.length && (s[tuketilen] == '\r' || s[tuketilen] == '\n')) {
                    tuketilen++
                }
                return asciiOlcumu(cerceve, simdiMs) to tuketilen
            }
        }

        // Ne JSON ne ASCII cercevesi yok: kuyrukta ise yaramayan on kismi at.
        if (s.length > 2048 && !s.contains('{') && !s.contains('$')) {
            return null to (s.length - 64)
        }
        return null to 0
    }

    /**
     * Ham govdeyi ayristirir. Once kati JSON (sayilar metniyle); cerceve JSON
     * kurallarina tam uymuyorsa ("WD":000 gibi) gevsek tarayiciya dusulur —
     * ureticinin uygulamasindaki fastjson da bunlari kabul eder.
     */
    private fun jsonOlcumu(govdeLatin1: String, tamLatin1: String, simdiMs: Long): Olcum? {
        val govde = latin1denUtf8(govdeLatin1)
        val tam = latin1denUtf8(tamLatin1)
        var degerler: MutableMap<String, String> = LinkedHashMap()
        val ayrisan = try {
            Json.oku(govde)
        } catch (_: JsonHatasi) {
            null
        }
        if (ayrisan is JsonDeger.Nesne) {
            for ((k, v) in ayrisan.alanlar) {
                val anahtar = k.uppercase()   // yerel ayardan bagimsiz (Locale.ROOT)
                when (v) {
                    is JsonDeger.Sayi -> degerler[anahtar] = v.metin
                    is JsonDeger.Metin -> degerler[anahtar] = v.deger
                    is JsonDeger.Mantik -> degerler[anahtar] = v.deger.toString()
                    JsonDeger.Bos -> Unit   // deger yok: alan hic gelmemis sayilir
                    is JsonDeger.Nesne, is JsonDeger.Dizi -> degerler[anahtar] = Json.sikisik(v)
                }
            }
        } else {
            degerler = gevsekAyristir(govde)
        }
        if (degerler.isEmpty()) return null
        return Olcum(
            tarih = tarihSaat(simdiMs),
            saat = saatMetni(simdiMs),
            cihazId = cihazKimligi(tam),
            kaynak = kaynak,
            deger = degerler,
            ham = tam.trim(),
        )
    }

    /**
     * HWS3000 sabit genislikli cercevesi. Alan araliklari ureticinin
     * uygulamasindaki DataUtil ile birebir aynidir; "/" ile dolu alan
     * "deger yok" anlamina gelir ve hic yazilmaz.
     */
    private fun asciiOlcumu(cerceveLatin1: String, simdiMs: Long): Olcum? {
        val araliklar = listOf(
            Triple("T", 1, 6),
            Triple("RH", 6, 11),
            Triple("WS", 11, 15),
            Triple("WD", 15, 18),
            Triple("MAG", 18, 23),
            Triple("AP", 23, 29),
            Triple("RAIN", 29, 36),
            Triple("BATV", 36, 40),
        )
        val degerler = LinkedHashMap<String, String>()
        for ((anahtar, bas, son) in araliklar) {
            if (cerceveLatin1.length < son) continue
            val m = cerceveLatin1.substring(bas, son)
            if (m.trim('/').isEmpty()) continue
            degerler[anahtar] = latin1denUtf8(m).trim()
        }
        if (degerler.isEmpty()) return null
        return Olcum(
            tarih = tarihSaat(simdiMs),
            saat = saatMetni(simdiMs),
            cihazId = "",
            kaynak = kaynak,
            deger = degerler,
            ham = latin1denUtf8(cerceveLatin1).trim(),
        )
    }
}

/**
 * [basla] konumundaki "{" ile eslesen "}" bulunur. Donen ikinci deger kapanis
 * parantezinden SONRAKI konumdur (-1 = eslesme yok). Tirnak icindeki
 * parantezler ve kacisli tirnaklar sayilmaz.
 */
internal fun kuseliEsle(s: String, basla: Int): Pair<String, Int> {
    var derinlik = 0
    var tirnak = false
    var i = basla
    while (i < s.length) {
        val ch = s[i]
        if (tirnak) {
            if (ch == '\\') i++
            else if (ch == '"') tirnak = false
            i++
            continue
        }
        when (ch) {
            '"' -> tirnak = true
            '{' -> derinlik++
            '}' -> {
                derinlik--
                if (derinlik == 0) return s.substring(basla, i + 1) to i + 1
            }
        }
        i++
    }
    return "" to -1
}

/**
 * Cihaz kimligi cercevenin dis kisminda gelir ("id":HWS1000S... — bazen
 * tirnaksiz); JSON ayristiricisi onu goremez, elle okunur.
 */
internal fun cihazKimligi(s: String): String {
    val i = s.indexOf("\"id\"")
    if (i < 0) return ""
    val j = s.indexOf(':', i)
    if (j < 0) return ""
    var deger = s.substring(j + 1)
    val k = deger.indexOfFirst { it == ',' || it == '}' }
    if (k >= 0) deger = deger.substring(0, k)
    return deger.trim().trim('"')
}

/**
 * [from] konumundan sonra baslayan bir cercevenin kuyruktaki yeri. Cerceve
 * kimligiyle birlikte korunabilsin diye params anahtarindan once gelen
 * {"id" aranir.
 */
private fun sonrakiCerceveBasi(s: String, from: Int): Int {
    if (from >= s.length) return -1
    val j = s.indexOf("\"params\":", from)
    if (j < 0) return -1
    val p = s.substring(0, j).lastIndexOf("{\"id\"")
    return if (p >= from) p else j
}

/**
 * Kati JSON'un kabul etmedigi govdeler icin basit anahtar:deger tarayicisi
 * (orn. basinda sifir olan "WD":000). Deger metni yine degistirilmez.
 */
internal fun gevsekAyristir(govdeHam: String): MutableMap<String, String> {
    var govde = govdeHam.trim()
    govde = govde.removePrefix("{")
    govde = govde.removeSuffix("}")
    val out = LinkedHashMap<String, String>()
    var derinlik = 0
    var tirnak = false
    val parca = StringBuilder()
    val parcalar = mutableListOf<String>()
    var i = 0
    while (i < govde.length) {
        val ch = govde[i]
        if (tirnak) {
            parca.append(ch)
            if (ch == '\\' && i + 1 < govde.length) {
                i++
                parca.append(govde[i])
            } else if (ch == '"') {
                tirnak = false
            }
            i++
            continue
        }
        when (ch) {
            '"' -> { tirnak = true; parca.append(ch) }
            '{', '[' -> { derinlik++; parca.append(ch) }
            '}', ']' -> { derinlik--; parca.append(ch) }
            ',' -> if (derinlik == 0) {
                parcalar += parca.toString()
                parca.setLength(0)
            } else parca.append(ch)
            else -> parca.append(ch)
        }
        i++
    }
    if (parca.isNotEmpty()) parcalar += parca.toString()
    for (p in parcalar) {
        val (anahtarHam, degerHam) = ikiyeBol(p) ?: continue
        val anahtar = anahtarHam.trim().trim('"')
        var deger = degerHam.trim()
        if (deger.length >= 2 && deger.first() == '"' && deger.last() == '"') {
            deger = deger.substring(1, deger.length - 1)
        }
        if (anahtar.isEmpty() || deger.isEmpty()) continue
        out[anahtar.uppercase()] = deger
    }
    return out
}

/** Parcayi tirnak icinde olmayan ilk ":" karakterinden boler. */
private fun ikiyeBol(p: String): Pair<String, String>? {
    var tirnak = false
    for (i in p.indices) {
        when (p[i]) {
            '"' -> tirnak = !tirnak
            ':' -> if (!tirnak) return p.substring(0, i) to p.substring(i + 1)
        }
    }
    return null
}
