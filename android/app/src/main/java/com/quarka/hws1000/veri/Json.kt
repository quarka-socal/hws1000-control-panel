package com.quarka.hws1000.veri

/*
 * Kucuk, kati bir JSON okuyucu/yazici.
 *
 * Neden kendi okuyucumuz: Android'in org.json'u sayilari Double'a cevirir
 * ("22.30" -> 22.3), yani cihazin yazdigi metni bozar. PC surumu Go'nun
 * json.Decoder'ini UseNumber ile kullanir: sayi metni oldugu gibi kalir.
 * Buradaki okuyucu da sayiyi KAYNAK METNIYLE saklar ve Go ile ayni kurallari
 * uygular (bastaki sifir, sondaki virgul, tirnaksiz anahtar hatadir); kati
 * okuma basarisiz olursa cagiran gevsek tarayiciya duser (bkz. Cozumleyici).
 *
 * Yazici, Go'nun json.Marshal / MarshalIndent ciktisini uretir (nesne
 * anahtarlari sirali, HTML karakterleri kacirilmis) — GeoJSON icin.
 */
sealed interface JsonDeger {
    /** Sayi, kaynaktaki metniyle (Go: json.Number). */
    data class Sayi(val metin: String) : JsonDeger
    data class Metin(val deger: String) : JsonDeger
    data class Mantik(val deger: Boolean) : JsonDeger
    data object Bos : JsonDeger
    /** Alanlar kaynak sirasiyla; yazarken anahtar sirasina dizilir (Go map). */
    data class Nesne(val alanlar: List<Pair<String, JsonDeger>>) : JsonDeger
    data class Dizi(val ogeler: List<JsonDeger>) : JsonDeger
}

class JsonHatasi(mesaj: String) : Exception(mesaj)

object Json {

    /** Metnin basindaki ilk JSON degerini okur (Go: Decoder.Decode). */
    fun oku(s: String): JsonDeger = Okuyucu(s).deger()

    /** Go json.Marshal: sikisik yazim. */
    fun sikisik(d: JsonDeger): String = StringBuilder().also { yaz(it, d, null, 0) }.toString()

    /** Go json.MarshalIndent(v, "", "  "). */
    fun girintili(d: JsonDeger): String = StringBuilder().also { yaz(it, d, "  ", 0) }.toString()

    private fun yaz(sb: StringBuilder, d: JsonDeger, girinti: String?, derinlik: Int) {
        when (d) {
            is JsonDeger.Sayi -> sb.append(d.metin)
            is JsonDeger.Metin -> sb.append(goJsonMetin(d.deger))
            is JsonDeger.Mantik -> sb.append(if (d.deger) "true" else "false")
            JsonDeger.Bos -> sb.append("null")
            is JsonDeger.Nesne -> {
                // Go map'i: ayni anahtar birden fazlaysa sonuncusu kalir, sira anahtar sirasi.
                val alanlar = LinkedHashMap<String, JsonDeger>()
                d.alanlar.forEach { (k, v) -> alanlar[k] = v }
                val sirali = alanlar.entries.sortedBy { it.key }
                if (sirali.isEmpty()) { sb.append("{}"); return }
                sb.append('{')
                sirali.forEachIndexed { i, (k, v) ->
                    if (i > 0) sb.append(',')
                    satirBasi(sb, girinti, derinlik + 1)
                    sb.append(goJsonMetin(k)).append(':')
                    if (girinti != null) sb.append(' ')
                    yaz(sb, v, girinti, derinlik + 1)
                }
                satirBasi(sb, girinti, derinlik)
                sb.append('}')
            }
            is JsonDeger.Dizi -> {
                if (d.ogeler.isEmpty()) { sb.append("[]"); return }
                sb.append('[')
                d.ogeler.forEachIndexed { i, v ->
                    if (i > 0) sb.append(',')
                    satirBasi(sb, girinti, derinlik + 1)
                    yaz(sb, v, girinti, derinlik + 1)
                }
                satirBasi(sb, girinti, derinlik)
                sb.append(']')
            }
        }
    }

    private fun satirBasi(sb: StringBuilder, girinti: String?, derinlik: Int) {
        if (girinti == null) return
        sb.append('\n')
        repeat(derinlik) { sb.append(girinti) }
    }

    private class Okuyucu(private val s: String) {
        private var i = 0

        fun deger(): JsonDeger {
            bosluk()
            if (i >= s.length) throw JsonHatasi("beklenmedik son")
            return when (val ch = s[i]) {
                '{' -> nesne()
                '[' -> dizi()
                '"' -> JsonDeger.Metin(metin())
                't' -> sabit("true", JsonDeger.Mantik(true))
                'f' -> sabit("false", JsonDeger.Mantik(false))
                'n' -> sabit("null", JsonDeger.Bos)
                else -> if (ch == '-' || ch in '0'..'9') sayi()
                else throw JsonHatasi("beklenmedik karakter '$ch' ($i)")
            }
        }

        private fun bosluk() {
            while (i < s.length && (s[i] == ' ' || s[i] == '\t' || s[i] == '\n' || s[i] == '\r')) i++
        }

        private fun sabit(kelime: String, d: JsonDeger): JsonDeger {
            if (!s.startsWith(kelime, i)) throw JsonHatasi("gecersiz deger ($i)")
            i += kelime.length
            return d
        }

        private fun nesne(): JsonDeger {
            i++ // {
            val alanlar = mutableListOf<Pair<String, JsonDeger>>()
            bosluk()
            if (i < s.length && s[i] == '}') { i++; return JsonDeger.Nesne(alanlar) }
            while (true) {
                bosluk()
                if (i >= s.length || s[i] != '"') throw JsonHatasi("anahtar bekleniyordu ($i)")
                val k = metin()
                bosluk()
                if (i >= s.length || s[i] != ':') throw JsonHatasi("':' bekleniyordu ($i)")
                i++
                alanlar += k to deger()
                bosluk()
                if (i >= s.length) throw JsonHatasi("beklenmedik son")
                when (s[i]) {
                    ',' -> i++
                    '}' -> { i++; return JsonDeger.Nesne(alanlar) }
                    else -> throw JsonHatasi("',' ya da '}' bekleniyordu ($i)")
                }
            }
        }

        private fun dizi(): JsonDeger {
            i++ // [
            val ogeler = mutableListOf<JsonDeger>()
            bosluk()
            if (i < s.length && s[i] == ']') { i++; return JsonDeger.Dizi(ogeler) }
            while (true) {
                ogeler += deger()
                bosluk()
                if (i >= s.length) throw JsonHatasi("beklenmedik son")
                when (s[i]) {
                    ',' -> i++
                    ']' -> { i++; return JsonDeger.Dizi(ogeler) }
                    else -> throw JsonHatasi("',' ya da ']' bekleniyordu ($i)")
                }
            }
        }

        /** JSON sayi dilbilgisi: -?(0|[1-9]\d*)(\.\d+)?([eE][+-]?\d+)? */
        private fun sayi(): JsonDeger {
            val bas = i
            if (s[i] == '-') i++
            if (i >= s.length) throw JsonHatasi("eksik sayi")
            if (s[i] == '0') {
                i++
            } else if (s[i] in '1'..'9') {
                while (i < s.length && s[i] in '0'..'9') i++
            } else throw JsonHatasi("gecersiz sayi ($bas)")
            if (i < s.length && s[i] == '.') {
                i++
                if (i >= s.length || s[i] !in '0'..'9') throw JsonHatasi("gecersiz sayi ($bas)")
                while (i < s.length && s[i] in '0'..'9') i++
            }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                i++
                if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                if (i >= s.length || s[i] !in '0'..'9') throw JsonHatasi("gecersiz sayi ($bas)")
                while (i < s.length && s[i] in '0'..'9') i++
            }
            // Sayidan hemen sonra rakam gelirse ("000" gibi) Go bunu hata sayar.
            if (i < s.length && s[i] in '0'..'9') throw JsonHatasi("gecersiz sayi ($bas)")
            return JsonDeger.Sayi(s.substring(bas, i))
        }

        private fun metin(): String {
            i++ // "
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw JsonHatasi("kapanmayan metin")
                val ch = s[i++]
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (i >= s.length) throw JsonHatasi("kapanmayan metin")
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000c')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > s.length) throw JsonHatasi("eksik \\u")
                                val kod = s.substring(i, i + 4).toIntOrNull(16)
                                    ?: throw JsonHatasi("gecersiz \\u")
                                i += 4
                                sb.append(kod.toChar())
                            }
                            else -> throw JsonHatasi("gecersiz kacis '\\$e'")
                        }
                    }
                    ch < ' ' -> throw JsonHatasi("metinde kontrol karakteri")
                    else -> sb.append(ch)
                }
            }
        }
    }
}
