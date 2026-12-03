package com.quarka.hws1000.kayit

import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.Reader
import java.io.RandomAccessFile

/**
 * Hucre kacisi (PC: kayit.go csvKacir): virgul, tirnak ya da satir sonu
 * iceren metin tirnaklanir; digerleri oldugu gibi yazilir.
 */
fun csvKacir(s: String): String {
    if (s.isEmpty()) return ""
    if (s.any { it == ',' || it == '"' || it == '\n' }) {
        return "\"" + s.replace("\"", "\"\"") + "\""
    }
    return s
}

/**
 * Satir satir, her satiri ANINDA diske indiren yazici.
 *
 * yaz -> flush -> fd.sync: surec oldurulse (ya da telefon kapansa) bile o ana
 * kadar yazilan satir dosyadadir. Satir tek bir write cagrisiyla yazilir.
 */
class SatirYazici(dosya: File) : Closeable {
    private val akis = FileOutputStream(dosya, true)

    fun yaz(metin: String) {
        akis.write(metin.toByteArray(Charsets.UTF_8))
        akis.flush()
        akis.fd.sync()
    }

    override fun close() {
        runCatching { akis.fd.sync() }
        akis.close()
    }
}

/**
 * Surdurulecek dosya yarim bir satirla bitiyorsa (surec yazma sirasinda
 * olduruldu) once satir sonu eklenir: yeni satirlar onun ucuna yapismasin.
 * Bos dosyada false doner (baslik yazilmamis demektir).
 */
fun satirSonunuTamamla(dosya: File): Boolean {
    if (!dosya.exists() || dosya.length() == 0L) return false
    RandomAccessFile(dosya, "r").use { f ->
        f.seek(f.length() - 1)
        if (f.read() != '\n'.code) {
            SatirYazici(dosya).use { it.yaz("\n") }
        }
    }
    return true
}

/**
 * Dosyanin ilk satiri ve SON dolu satiri, buyuk dosyayi bellege almadan.
 *
 * PC (gnss.go dosyaBasligiVeSonAn) ile ayni anlam: sondaki \r ve \n
 * karakterleri atilir, kalan metin \n ile bolunur; tek satir varsa son satir
 * yoktur (null).
 */
fun ilkVeSonSatir(dosya: File): Pair<String, String?> {
    RandomAccessFile(dosya, "r").use { f ->
        val uzunluk = f.length()
        if (uzunluk == 0L) return "" to null
        // Ilk satir
        val ilkTampon = ByteArray(minOf(uzunluk, 65536L).toInt())
        f.seek(0)
        f.readFully(ilkTampon)
        val ilkSon = ilkTampon.indexOf('\n'.code.toByte())
        val ilk = String(ilkTampon, 0, if (ilkSon >= 0) ilkSon else ilkTampon.size, Charsets.UTF_8)
        // Son satir: sondan geriye bir parca okunur.
        var son = uzunluk
        val parca = ByteArray(minOf(uzunluk, 65536L).toInt())
        f.seek(uzunluk - parca.size)
        f.readFully(parca)
        var bit = parca.size
        while (bit > 0 && (parca[bit - 1] == '\n'.code.toByte() || parca[bit - 1] == '\r'.code.toByte())) {
            bit--
        }
        if (bit == 0) return ilk to null
        val oncekiSatirSonu = (bit - 1 downTo 0).firstOrNull { parca[it] == '\n'.code.toByte() }
        if (oncekiSatirSonu == null) {
            // Parcada hic satir sonu yok: dosya tek satirsa son satir yoktur.
            son = uzunluk - parca.size
            return ilk to if (son == 0L) null else String(parca, 0, bit, Charsets.UTF_8)
        }
        return ilk to String(parca, oncekiSatirSonu + 1, bit - oncekiSatirSonu - 1, Charsets.UTF_8)
    }
}

/**
 * Go encoding/csv okuyucusunun kurallari (FieldsPerRecord = -1, LazyQuotes
 * kapali): tirnakli hucreler, "" kacisi, cok satirli hucre, bos satirlar
 * atlanir, \r\n -> \n. Bozuk kayit [Kayit.Bozuk] olarak doner; okumaya
 * sonraki satirdan devam edilir (PC'deki iz okuyucu bozuk satiri atlar).
 */
class CsvOkuyucu(kaynak: Reader) : Closeable {
    sealed interface Kayit {
        data class Tamam(val hucreler: List<String>) : Kayit
        data class Bozuk(val neden: String) : Kayit
    }

    private val okuyucu = kaynak.buffered(65536)

    /** Sonraki kayit; dosya bittiyse null. */
    fun oku(): Kayit? {
        var satir: String
        while (true) {
            satir = satirOku() ?: return null
            if (satir.isNotEmpty() && satir != "\n") break   // bos satirlar atlanir
        }
        val hucreler = mutableListOf<String>()
        var kalan = satir
        alan@ while (true) {
            if (kalan.isEmpty() || kalan[0] != '"') {
                // Tirnaksiz hucre
                val i = kalan.indexOf(',')
                var hucre = if (i >= 0) kalan.substring(0, i) else kalan
                if (i < 0 && hucre.endsWith("\n")) hucre = hucre.dropLast(1)
                if (hucre.contains('"')) return Kayit.Bozuk("tırnak işareti tırnaksız hücrede")
                hucreler += hucre
                if (i >= 0) {
                    kalan = kalan.substring(i + 1)
                    continue@alan
                }
                break@alan
            } else {
                // Tirnakli hucre
                kalan = kalan.substring(1)
                val hucre = StringBuilder()
                while (true) {
                    val i = kalan.indexOf('"')
                    if (i >= 0) {
                        hucre.append(kalan, 0, i)
                        kalan = kalan.substring(i + 1)
                        when {
                            kalan.startsWith("\"") -> {
                                hucre.append('"')
                                kalan = kalan.substring(1)
                            }
                            kalan.startsWith(",") -> {
                                kalan = kalan.substring(1)
                                hucreler += hucre.toString()
                                continue@alan
                            }
                            kalan.isEmpty() || kalan == "\n" -> {
                                hucreler += hucre.toString()
                                break@alan
                            }
                            else -> return Kayit.Bozuk("tırnaklı hücrede fazladan tırnak")
                        }
                    } else if (kalan.isNotEmpty()) {
                        // Satir sonu tirnak icinde: hucre sonraki satirda surer.
                        hucre.append(kalan)
                        kalan = satirOku() ?: run {
                            return Kayit.Bozuk("dosya tırnak içinde bitti")
                        }
                    } else {
                        return Kayit.Bozuk("dosya tırnak içinde bitti")
                    }
                }
            }
        }
        return Kayit.Tamam(hucreler)
    }

    /**
     * Satiri sonundaki \n ile birlikte doner (\r\n -> \n). Dosyanin son
     * satiri satir sonuyla bitmiyorsa sondaki \r atilir (Go ile ayni).
     */
    private fun satirOku(): String? {
        val sb = StringBuilder()
        while (true) {
            val c = okuyucu.read()
            if (c < 0) {
                if (sb.isEmpty()) return null
                if (sb.endsWith("\r")) sb.setLength(sb.length - 1)
                return sb.toString()
            }
            sb.append(c.toChar())
            if (c == '\n'.code) {
                if (sb.length >= 2 && sb[sb.length - 2] == '\r') {
                    sb.setLength(sb.length - 2)
                    sb.append('\n')
                }
                return sb.toString()
            }
        }
    }

    override fun close() = okuyucu.close()
}
