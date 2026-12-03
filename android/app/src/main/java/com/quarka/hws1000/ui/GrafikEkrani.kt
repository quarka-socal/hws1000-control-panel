package com.quarka.hws1000.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.DurumOzeti
import com.quarka.hws1000.MerkezViewModel
import com.quarka.hws1000.SeriPencere
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik
import com.quarka.hws1000.veri.AlanBilgi
import com.quarka.hws1000.veri.saatMetni
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Tek olcumle acilan grafikte zaman ekseninin en kisa boyu. */
private const val EN_KISA_ARALIK_MS = 10_000L

/**
 * Grafik (PC: grafikSayfasi). Sade duzen: once cizim; altinda iki secim
 * kutusu (olcu ve zaman araligi — liste yalnizca dokununca acilir) ve
 * "Aciklama" notu; altta istatistik. Secimler kalicidir. Her yeni olcumde
 * CANLI tazelenir; zaman ekseni saniyede bir simdiye uzatilir.
 */
@Composable
fun GrafikEkrani(d: DurumOzeti, vm: MerkezViewModel) {
    val s = LocalMetinler.current
    val alan by vm.tercih.grafikAlani.collectAsState()
    val aralik by vm.tercih.grafikAraligi.collectAsState()
    val surum by vm.gecmisSurum.collectAsState()
    // Zaman ekseni SIMDIYE kadar uzar: akis durdugunda son olcumden sonraki
    // bos sure saniye saniye buyur ve grafikten okunur.
    // Saat yalnizca ekran gorunurken ilerler: ekran kapali uzun kayitta bosuna
    // calisip pil harcamasin.
    var simdi by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val yasam = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        yasam.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                simdi = System.currentTimeMillis()
                delay(1_000)
            }
        }
    }
    val pencereMs = when (aralik) {
        0 -> 15 * 60_000L
        1 -> 60 * 60_000L
        else -> null
    }
    // Pencere simdiye gore olculur; yeni olcumde ve (sinirli aralikta) her saniye kurulur.
    val saniye = if (pencereMs != null) simdi / 1000 else 0L
    val veri = remember(surum, alan, aralik, saniye) {
        vm.merkez.gecmis.pencere(alan, pencereMs, if (pencereMs != null) simdi else null)
    }
    val olculer = d.alanlar.filter { it.grafik }
    val a = olculer.firstOrNull { it.anahtar == alan }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        val sekil = RoundedCornerShape(12.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(sekil)
                .background(Renk.yuzey)
                .border(1.dp, Renk.cizgi, sekil)
                .padding(10.dp),
        ) {
            Grafik(veri, a, simdi, d.kopuklukEsigiMs, Modifier.fillMaxWidth().height(300.dp))
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Kutuda kisa ad ve birim, listede tam ad; son cercevede
                // gelmeyen olcu listede "gelmiyor" diye belirtilir.
                SecimKutusu(
                    metin = a?.let { s.alanKisa(it.anahtar) + if (it.birim.isNotEmpty()) " (${it.birim})" else "" } ?: s.OLCU,
                    secenekler = olculer.map { s.alanAdi(it.anahtar) },
                    ekler = olculer.map { if (it.geldi) it.birim else s.OLCU_GELMIYOR },
                    secili = olculer.indexOfFirst { it.anahtar == alan },
                    sec = { vm.tercih.grafikAlaniSec(olculer[it].anahtar) },
                    modifier = Modifier.weight(1f, fill = false),
                ) { renk -> GrafikSimgesi(renk) }
                SecimKutusu(
                    metin = listOf(s.ARALIK_15, s.ARALIK_60, s.ARALIK_TUMU)[aralik],
                    secenekler = listOf(s.SON_15_DAKIKA, s.SON_60_DAKIKA, s.ARALIK_TUMU),
                    secili = aralik,
                    sec = { vm.tercih.grafikAraligiSec(it) },
                ) { renk -> SaatSimgesi(renk) }
            }
            AciklamaNotu(s.GRAFIK_ACIKLAMA, modifier = Modifier.padding(top = 6.dp))
        }
        Istatistik(veri.ys)
    }
}

/** Dort esit sutun; birim secim kutusunda yazdigi icin burada tekrarlanmaz. */
@Composable
private fun Istatistik(ys: DoubleArray) {
    // Bos pencerede grafik zaten "olcum yok" yazar; ayni bilgi iki kez durmaz.
    if (ys.isEmpty()) return
    val s = LocalMetinler.current
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, start = 2.dp)) {
        IstatistikKutusu(s.EN_DUSUK, kisaSayi(ys.min()), Modifier.weight(1f))
        IstatistikKutusu(s.EN_YUKSEK, kisaSayi(ys.max()), Modifier.weight(1f))
        IstatistikKutusu(s.ORTALAMA, kisaSayi(ys.average()), Modifier.weight(1f))
        IstatistikKutusu(s.OLCUM_SAYISI, ys.size.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun IstatistikKutusu(ad: String, deger: String, modifier: Modifier) {
    Column(modifier) {
        Text(deger, fontFamily = TekAralik, fontSize = 15.sp, color = Renk.murekkep, maxLines = 1)
        Text(ad, fontSize = 12.sp, color = Renk.murekkep3)
    }
}

/** Zamani [t]'ye en yakin noktanin sirasi (xs artan sirali). */
private fun enYakin(xs: LongArray, t: Long): Int {
    var alt = 0
    var ust = xs.size - 1
    while (alt < ust) {
        val orta = (alt + ust) ushr 1
        if (xs[orta] < t) alt = orta + 1 else ust = orta
    }
    return if (alt > 0 && abs(xs[alt - 1] - t) <= abs(xs[alt] - t)) alt - 1 else alt
}

/**
 * Cizgi grafik.
 *
 * Kopukluk: her kesintisiz olcum dizisi AYRI bir cizgidir; baglanti koptugu,
 * olcumler arasi sure esigi astigi ya da deger okunamadigi yerde cizgi biter.
 * Olcum gelmeyen sure taranir, genis bosluga "veri yok" yazilir ve bosluga
 * bakan cizgi uclari noktayla isaretlenir; zaman ekseni simdiye uzadigi icin
 * son olcumden sonraki sessizlik de ayni bicimde gorunur.
 *
 * Cizgi ince (1 dp): olcumdeki kucuk dalgalanmalar kalin firca altinda
 * kaybolmasin. Ekran genisliginden fazla nokta olan parcada her piksel
 * sutununda en kucuk ve en buyuk deger cizilir: 20.000 nokta da akici kalir,
 * tek bir sicrama bile kaybolmaz.
 *
 * Dokunma: parmak YANA kayarsa ya da yerinde BASILI tutulursa imlec acilir:
 * en yakin olcume dikey kilavuz iner ve balonda deger (cihazin yazdigi gibi),
 * saat ve tarih yazar; parmak bosluktaysa balon "veri yok" der. Parmak once
 * asagi yukari kayarsa dokunus sayfaya birakilir (sayfa kayar).
 */
@Composable
private fun Grafik(veri: SeriPencere, a: AlanBilgi?, simdi: Long, esikMs: Long, modifier: Modifier) {
    val s = LocalMetinler.current
    val yerel = LocalDilYereli.current
    val olcer = rememberTextMeasurer()
    val cVurgu = Renk.vurgu
    val cCizgi = Renk.cizgi
    val cSoluk = Renk.murekkep3
    val cMurekkep = Renk.murekkep
    val cMurekkep2 = Renk.murekkep2
    val cYuzey = Renk.yuzey
    val cYuzey2 = Renk.yuzey2
    val cBosluk = Renk.bosluk
    val eksen = TextStyle(color = cSoluk, fontSize = 11.sp, fontFamily = TekAralik)
    val boslukYazisi = TextStyle(color = cSoluk, fontSize = 10.5.sp)
    val bosBaslik = TextStyle(color = cMurekkep2, fontSize = 13.sp)
    val bosAlt = TextStyle(color = cSoluk, fontSize = 12.sp, fontFamily = TekAralik)
    val balonDeger = TextStyle(color = cVurgu, fontSize = 15.sp, fontFamily = TekAralik, fontWeight = FontWeight.SemiBold)
    val balonBos = TextStyle(color = cMurekkep2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val balonSaat = TextStyle(color = cMurekkep, fontSize = 12.sp, fontFamily = TekAralik)
    val balonTarih = TextStyle(color = cSoluk, fontSize = 11.sp)
    val tarihUzun = remember(yerel) { DateTimeFormatter.ofPattern("d MMMM yyyy", yerel) }
    val gunSaat = remember(yerel) { DateTimeFormatter.ofPattern("d MMM HH:mm", yerel) }
    val gun = remember { DateTimeFormatter.ofPattern("yyyyMMdd") }
    fun yerelZaman(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    fun zamanYazisi(ms: Long, b: ZamanBicimi): String = when (b) {
        ZamanBicimi.SAAT_SANIYE -> saatMetni(ms)
        ZamanBicimi.SAAT_DAKIKA -> saatDakika(ms)
        ZamanBicimi.GUN_SAAT -> gunSaat.format(yerelZaman(ms))
    }
    /** Bugunse yalnizca saat, degilse gun de yazilir. */
    fun kisaZaman(ms: Long): String =
        if (gun.format(yerelZaman(ms)) == gun.format(yerelZaman(simdi))) saatMetni(ms) else gunSaat.format(yerelZaman(ms))

    var dokunX by remember { mutableStateOf<Float?>(null) }
    val titresim = LocalHapticFeedback.current

    Canvas(
        modifier.pointerInput(Unit) {
            val esik = viewConfiguration.touchSlop
            val uzunBasma = viewConfiguration.longPressTimeoutMillis
            awaitEachGesture {
                val ilk = awaitFirstDown(requireUnconsumed = false)
                var konum = ilk.position
                // true: yana kaydi; false: sayfaya birakildi; null: uzun basildi.
                val karar: Boolean? = withTimeoutOrNull(uzunBasma) {
                    var sonuc: Boolean? = null
                    while (sonuc == null) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == ilk.id }
                        if (c == null || !c.pressed || c.isConsumed) {
                            sonuc = false
                        } else {
                            val fark = c.position - ilk.position
                            if (abs(fark.x) > esik && abs(fark.x) >= abs(fark.y)) {
                                konum = c.position
                                c.consume()
                                sonuc = true
                            } else if (abs(fark.y) > esik) {
                                sonuc = false
                            }
                        }
                    }
                    sonuc
                }
                if (karar == false) return@awaitEachGesture
                if (karar == null) titresim.performHapticFeedback(HapticFeedbackType.LongPress)
                dokunX = konum.x
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == ilk.id } ?: break
                    if (!c.pressed) break
                    dokunX = c.position.x
                    c.consume()
                }
                dokunX = null
            }
        }
    ) {
        val xs = veri.xs
        val ys = veri.ys
        val n = xs.size
        if (n == 0) {
            // Pencerede olcum yok: bu da bir bilgidir, acikca yazilir.
            val ust = olcer.measure(if (veri.sonGecerliMs < 0) s.OLCU_VERISI_YOK else s.ARALIKTA_OLCUM_YOK, bosBaslik)
            val alt = if (veri.sonGecerliMs >= 0) olcer.measure(s.SON_OLCUM(kisaZaman(veri.sonGecerliMs)), bosAlt) else null
            val ara = 4.dp.toPx()
            var y = (size.height - ust.size.height - (alt?.let { it.size.height + ara } ?: 0f)) / 2
            drawText(ust, topLeft = Offset((size.width - ust.size.width) / 2, y))
            if (alt != null) {
                y += ust.size.height + ara
                drawText(alt, topLeft = Offset((size.width - alt.size.width) / 2, y))
            }
            return@Canvas
        }

        val sol = 54.dp.toPx()
        val sag = 10.dp.toPx()
        val ust = 10.dp.toPx()
        val alt = 26.dp.toPx()
        val gen = size.width - sol - sag
        val yuk = size.height - ust - alt

        var enCokBasamak = 0
        for (i in 0 until n) enCokBasamak = max(enCokBasamak, veri.basamak(i))
        val olcek = eksenOlcegi(ys.min(), ys.max(), cozunurluk(enCokBasamak))
        val x1 = max(xs[n - 1], simdi)
        val x0 = min(xs[0], x1 - EN_KISA_ARALIK_MS)
        val xAraligi = (x1 - x0).toFloat()
        fun px(t: Long) = sol + ((t - x0).toFloat() / xAraligi) * gen
        fun py(v: Double) = ust + (1 - ((v - olcek.alt) / (olcek.ust - olcek.alt))).toFloat() * yuk

        // Olcum gelmeyen sureler: parcalar arasi ve son olcumden simdiye.
        val bosluklar = ArrayList<Pair<Long, Long>>()
        for (i in 1 until n) if (veri.parcaBasi[i]) bosluklar += xs[i - 1] to xs[i]
        if (simdi - xs[n - 1] > esikMs) bosluklar += xs[n - 1] to x1
        for ((b, e) in bosluklar) {
            val bx = px(b)
            drawRect(cBosluk, Offset(bx, ust), Size(max(px(e) - bx, 1f), yuk))
        }

        // Izgara ve y etiketleri: adim yazilan degerin cozunurlugunden kucuk olmaz.
        olcek.degerler().forEach { v ->
            val y = py(v)
            drawLine(cCizgi, Offset(sol, y), Offset(size.width - sag, y), 1f)
            val t = olcer.measure(sabitOndalik(v, olcek.basamak), eksen)
            drawText(t, topLeft = Offset(sol - 7.dp.toPx() - t.size.width, y - t.size.height / 2))
        }
        // Zaman etiketleri; ayni yazilacak olanlar tek birakilir.
        val bicim = zamanBicimi(x1 - x0)
        val adet = if (bicim == ZamanBicimi.GUN_SAAT) 3 else 4
        ardisikTekil((0 until adet).map { i -> (x0 + (x1 - x0) * i / (adet - 1)).let { it to zamanYazisi(it, bicim) } })
            .forEach { (z, metin) ->
                val t = olcer.measure(metin, eksen)
                val x = (px(z) - t.size.width / 2).coerceIn(0f, size.width - t.size.width)
                drawText(t, topLeft = Offset(x, size.height - alt + 7.dp.toPx()))
            }
        // Yeterince genis bosluga "veri yok" yazilir.
        val bosEtiket = olcer.measure(s.VERI_YOK, boslukYazisi)
        for ((b, e) in bosluklar) {
            val bx = px(b)
            val ex = px(e)
            if (ex - bx >= bosEtiket.size.width + 8.dp.toPx()) {
                drawText(bosEtiket, topLeft = Offset((bx + ex - bosEtiket.size.width) / 2, ust + 4.dp.toPx()))
            }
        }

        // Cizgi: her parca ayri yol; tek noktali parca nokta olarak.
        val kalem = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
        val nokta = 1.8.dp.toPx()
        fun parcaYolu(bas: Int, son: Int): Path {
            val yol = Path()
            if (son - bas + 1 <= (px(xs[son]) - px(xs[bas]) + 1f) * 2) {
                for (i in bas..son) if (i == bas) yol.moveTo(px(xs[i]), py(ys[i])) else yol.lineTo(px(xs[i]), py(ys[i]))
                return yol
            }
            var kova = Int.MIN_VALUE
            var kEn = 0.0
            var kEb = 0.0
            var ilk = true
            fun bosalt() {
                if (kova == Int.MIN_VALUE) return
                val x = kova.toFloat()
                if (ilk) {
                    yol.moveTo(x, py(kEn)); ilk = false
                } else {
                    yol.lineTo(x, py(kEn))
                }
                yol.lineTo(x, py(kEb))
            }
            for (i in bas..son) {
                val k = px(xs[i]).toInt()
                if (k != kova) {
                    bosalt()
                    kova = k; kEn = ys[i]; kEb = ys[i]
                } else {
                    kEn = min(kEn, ys[i]); kEb = max(kEb, ys[i])
                }
            }
            bosalt()
            return yol
        }
        var bas = 0
        while (bas < n) {
            var son = bas
            while (son + 1 < n && !veri.parcaBasi[son + 1]) son++
            if (son == bas) {
                drawCircle(cVurgu, nokta, Offset(px(xs[bas]), py(ys[bas])))
            } else {
                drawPath(parcaYolu(bas, son), cVurgu, style = kalem)
            }
            bas = son + 1
        }
        // Bosluga bakan uclar: bosluk cizim hatasi degil "veri yok" olarak okunur.
        for (i in 1 until n) {
            if (!veri.parcaBasi[i]) continue
            drawCircle(cVurgu, nokta, Offset(px(xs[i - 1]), py(ys[i - 1])))
            drawCircle(cVurgu, nokta, Offset(px(xs[i]), py(ys[i])))
        }
        // Son nokta; ic dolgusu kartin yuzeyi (sabit beyaz acik temada gorunmezdi).
        val sonNokta = Offset(px(xs[n - 1]), py(ys[n - 1]))
        drawCircle(cVurgu, 3.2.dp.toPx(), sonNokta)
        drawCircle(cYuzey, 1.4.dp.toPx(), sonNokta)

        // Dokunulan an: parmagin yatay konumu (dikey konum aranmaz; cizgiyi tam
        // tutturmak gerekmez). Parmak bosluktaysa olcuma degil bosluga bakilir.
        val fx = dokunX ?: return@Canvas
        val oran = ((fx - sol) / gen).coerceIn(0f, 1f)
        val tf = x0 + ((x1 - x0) * oran).toLong()
        val i = enYakin(xs, tf)
        val nx = px(xs[i])
        val bosta = bosluklar.any { (b, e) -> tf > b && tf < e } && abs(nx - fx) > 12.dp.toPx()
        val kx = if (bosta) fx.coerceIn(sol, sol + gen) else nx
        drawLine(cMurekkep2.copy(alpha = 0.6f), Offset(kx, ust), Offset(kx, ust + yuk), 1.dp.toPx())
        val ny = py(ys[i])
        val satirlar = if (bosta) {
            listOf(
                olcer.measure(s.VERI_YOK, balonBos),
                olcer.measure(saatMetni(tf), balonSaat),
                olcer.measure(tarihUzun.format(yerelZaman(tf)), balonTarih),
            )
        } else {
            drawCircle(cYuzey2, 4.5.dp.toPx(), Offset(nx, ny))
            drawCircle(cVurgu, 4.5.dp.toPx(), Offset(nx, ny), style = Stroke(width = 1.4.dp.toPx()))
            val birim = if (a == null || a.birim.isEmpty()) "" else " " + a.birim
            listOf(
                olcer.measure(veri.metin(i) + birim, balonDeger),
                olcer.measure(saatMetni(xs[i]), balonSaat),
                olcer.measure(tarihUzun.format(yerelZaman(xs[i])), balonTarih),
            )
        }
        val icX = 10.dp.toPx()
        val icY = 6.dp.toPx()
        val aralikY = 1.dp.toPx()
        val kutuG = satirlar.maxOf { it.size.width } + icX * 2
        val kutuY = satirlar.sumOf { it.size.height } + aralikY * 2 + icY * 2
        // Balon parmagin altinda kalmasin: grafigin ust seridine, nokta
        // yukaridaysa alt seridine konur.
        val bx = (kx - kutuG / 2).coerceIn(sol, max(sol, size.width - kutuG))
        val by = if (!bosta && ny < ust + yuk / 2) ust + yuk - kutuY else ust
        val yaricap = CornerRadius(8.dp.toPx())
        drawRoundRect(cYuzey2, Offset(bx, by), Size(kutuG, kutuY), yaricap)
        drawRoundRect(cCizgi, Offset(bx, by), Size(kutuG, kutuY), yaricap, style = Stroke(width = 1.dp.toPx()))
        var ty = by + icY
        for (satir in satirlar) {
            drawText(satir, topLeft = Offset(bx + (kutuG - satir.size.width) / 2, ty))
            ty += satir.size.height + aralikY
        }
    }
}
