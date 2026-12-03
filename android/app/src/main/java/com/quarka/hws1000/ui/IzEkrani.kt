package com.quarka.hws1000.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.DisaTur
import com.quarka.hws1000.iz.IzCevap
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.veri.goJsonSayi
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * GNSS izi (PC: izSayfasi). Cizim harita dosemesi kullanmaz: hicbir konum
 * verisi telefondan cikmaz. Sokak zemini icin GPX bir goruntuleyicide acilir.
 * Istatistikler ve GPX ciktisi eskisi gibidir; yalnizca bicim uygulamanin
 * geri kalaniyla aynidir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IzEkrani(iz: IzCevap, disa: DisaAktarici, kapat: () -> Unit) {
    BackHandler(onBack = kapat)
    val s = LocalMetinler.current
    val i = iz.istatistik
    val dosyaAdi = iz.ad + ".csv"
    Column(
        Modifier
            .fillMaxSize()
            .background(Renk.zemin)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(s.GNSS_IZI, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Renk.murekkep)
                Text(
                    iz.ad + if (iz.cihazId.isNotEmpty()) "  ·  " + iz.cihazId else "",
                    fontSize = 12.5.sp, color = Renk.murekkep3,
                )
            }
            Dugme(s.KAPAT, kucuk = true, tikla = kapat)
        }

        val sekil = RoundedCornerShape(12.dp)
        Box(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .clip(sekil)
                .background(Renk.yuzey)
                .border(1.dp, Renk.cizgi, sekil)
                .padding(10.dp),
        ) {
            IzCizimi(iz, Modifier.fillMaxWidth().height(300.dp))
        }

        Satirlar(Modifier.padding(top = 10.dp)) {
            BilgiSatiri(s.NOKTA, i.nokta.toString())
            BilgiSatiri(s.BASLANGIC_BITIS, i.baslangic + "  →  " + i.bitis)
            BilgiSatiri(s.SURE, sabitOndalik(i.sureSn, 0) + " " + s.SN)
            BilgiSatiri(s.YOL_UZUNLUGU, mesafeMetni(i.uzunlukM))
            BilgiSatiri(s.NET_YER_DEGISIMI, mesafeMetni(i.netMesafeM))
            BilgiSatiri(s.ORTALAMA_HIZ, sabitOndalik(i.ortHizKmh, 2) + " km/h")
            BilgiSatiri(s.EN_YUKSEK_HIZ, sabitOndalik(i.enHiz5snKmh, 2) + " km/h")
            BilgiSatiri(
                s.EN_BUYUK_ADIM, sabitOndalik(i.enBuyukAdimM, 1) + " m",
                not = s.NOKTA_NOKTA_HIZ(sabitOndalik(i.enHizKmh, 1)),
            )
            BilgiSatiri(
                s.KONUM_BOSLUGU,
                if (i.bosluk > 0) {
                    s.IZ_BOSLUK(i.bosluk, Math.round(i.enUzunBoslukSn), Math.round(i.toplamBoslukSn))
                } else s.KESINTISIZ_FIX,
            )
            if (i.yukVar) {
                BilgiSatiri(s.YUKSEKLIK_BARO, sabitOndalik(i.yukEnAz, 1) + " – " + sabitOndalik(i.yukEnCok, 1) + " m")
            }
        }

        FlowRow(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DisaDugmesi("GPX", dosyaAdi, DisaTur.GPX, disa, vurgulu = true)
            DisaDugmesi("GeoJSON", dosyaAdi, DisaTur.GEOJSON, disa, vurgulu = true)
            DisaDugmesi("CSV", dosyaAdi, DisaTur.CSV, disa)
        }

        AciklamaNotu(s.IZ_ACIKLAMA, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Izin metre cinsinden koordinatlari (orta noktaya gore) ve konumsuz aralik esigi. */
private class IzGeometrisi(iz: IzCevap) {
    val xs: DoubleArray
    val ys: DoubleArray
    /** Bundan uzun ara konum gelmemis demektir: olagan adimin 2,5 kati, en az 1,5 sn. */
    val boslukEsigiMs: Double

    init {
        val n = iz.noktalar
        val enlemOrta = iz.istatistik.enlemOrta
        val boylamOrta = iz.istatistik.boylamOrta
        val mBoylam = 111320.0 * cos(enlemOrta * PI / 180)
        xs = DoubleArray(n.size) { (n[it].boylam - boylamOrta) * mBoylam }
        ys = DoubleArray(n.size) { -(n[it].enlem - enlemOrta) * 111320.0 }
        // Olagan adim (ortanca): GNSS kaydinda 1 sn, olcum kaydinda gonderme araligi.
        val adimlar = LongArray(max(0, n.size - 1)) { n[it + 1].ms - n[it].ms }.sorted()
        val olagan = if (adimlar.isEmpty()) 1_000L else adimlar[adimlar.size / 2]
        boslukEsigiMs = max(1_500.0, olagan * 2.5)
    }
}

private fun mesafeMetni(m: Double): String =
    if (m >= 1000) sabitOndalik(m / 1000, 2) + " km" else sabitOndalik(m, 1) + " m"

/**
 * Izi dosemesiz cizer. Enlem/boylam orta enlemin kosinusuyle olceklenir
 * (sekil bozulmaz). Cihaz neredeyse sabitse gorus alani en az 20 m'ye
 * genisletilir; yoksa santimetrelik gurultu tum alani doldururdu.
 *
 * Konum gelmeyen aralik (izin olagan adiminin 2,5 katindan, en az 1,5 sn'den
 * uzun ara) duz cizgiyle BIRLESTIRILMEZ: iki uc soluk kesik cizgiyle
 * baglanir, boylece ara olculmemis bir yol olarak okunur. Baslangic ve bitis
 * yesil/kirmizi degildir (o renkler yalnizca baglanti durumunu anlatir):
 * baslangic bos, bitis dolu bir vurgu halkasidir.
 */
@Composable
private fun IzCizimi(iz: IzCevap, modifier: Modifier) {
    val s = LocalMetinler.current
    val olcer = rememberTextMeasurer()
    val cVurgu = Renk.vurgu
    val cSoluk = Renk.murekkep3
    val cYazi = Renk.murekkep2
    val cYuzey = Renk.yuzey
    val yazi = TextStyle(color = cYazi, fontSize = 11.sp)
    val soluk = TextStyle(color = cSoluk, fontSize = 11.sp)
    // Metre cinsinden koordinatlar ve konumsuz araligin esigi iz basina bir kez
    // hesaplanir; cizim (kaydirmada her karede) yalnizca olcekler.
    val geometri = remember(iz) { IzGeometrisi(iz) }
    Canvas(modifier) {
        val n = iz.noktalar
        if (n.isEmpty()) {
            val t = olcer.measure(s.KONUM_VERISI_YOK, soluk)
            drawText(t, topLeft = Offset((size.width - t.size.width) / 2, (size.height - t.size.height) / 2))
            return@Canvas
        }
        val pay = 26.dp.toPx()
        val xs = geometri.xs
        val ys = geometri.ys
        val enAzAcik = 20.0
        val genis = max(xs.max() - xs.min(), enAzAcik)
        val yuksek = max(ys.max() - ys.min(), enAzAcik)
        val olcek = min((size.width - 2 * pay) / genis, (size.height - 2 * pay) / yuksek)
        val ortaX = (xs.min() + xs.max()) / 2
        val ortaY = (ys.min() + ys.max()) / 2
        fun px(i: Int) = (size.width / 2 + (xs[i] - ortaX) * olcek).toFloat()
        fun py(i: Int) = (size.height / 2 + (ys[i] - ortaY) * olcek).toFloat()

        val boslukEsigi = geometri.boslukEsigiMs

        val yol = Path()
        val kesik = Path()
        for (i in n.indices) {
            if (i == 0 || n[i].ms - n[i - 1].ms > boslukEsigi) {
                if (i > 0) {
                    kesik.moveTo(px(i - 1), py(i - 1))
                    kesik.lineTo(px(i), py(i))
                }
                yol.moveTo(px(i), py(i))
            } else {
                yol.lineTo(px(i), py(i))
            }
        }
        drawPath(
            kesik, cSoluk,
            style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
        )
        drawPath(yol, cVurgu, style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
        // Seyrek izde noktalar da gorunsun.
        if (n.size <= 400) {
            for (i in n.indices) drawCircle(cVurgu.copy(alpha = 0.55f), 1.5.dp.toPx(), Offset(px(i), py(i)))
        }
        // Baslangic: bos halka; bitis: dolu nokta.
        val son = n.size - 1
        drawCircle(cYuzey, 4.5.dp.toPx(), Offset(px(0), py(0)))
        drawCircle(cVurgu, 4.5.dp.toPx(), Offset(px(0), py(0)), style = Stroke(width = 1.6.dp.toPx()))
        drawCircle(cVurgu, 4.5.dp.toPx(), Offset(px(son), py(son)))
        drawText(olcer.measure(s.BASLANGIC, yazi), topLeft = Offset(px(0) + 7.dp.toPx(), py(0) - 18.dp.toPx()))
        drawText(olcer.measure(s.BITIS, yazi), topLeft = Offset(px(son) + 7.dp.toPx(), py(son) + 2.dp.toPx()))

        // Olcek cubugu: yuvarlak bir metre degeri secilir.
        val hedefPiksel = min(140.dp.toPx(), size.width * 0.33f)
        val kabaMetre = hedefPiksel / olcek
        val basamak = 10.0.pow(floor(log10(kabaMetre)))
        val carpan = listOf(1.0, 2.0, 5.0, 10.0).firstOrNull { kabaMetre / basamak <= it } ?: 10.0
        val metre = basamak * carpan
        val uzunluk = (metre * olcek).toFloat()
        val sx = 14.dp.toPx()
        val sy = size.height - 14.dp.toPx()
        val kalem = 1.5.dp.toPx()
        drawLine(cYazi, Offset(sx, sy), Offset(sx + uzunluk, sy), kalem)
        drawLine(cYazi, Offset(sx, sy - 4.dp.toPx()), Offset(sx, sy + 4.dp.toPx()), kalem)
        drawLine(cYazi, Offset(sx + uzunluk, sy - 4.dp.toPx()), Offset(sx + uzunluk, sy + 4.dp.toPx()), kalem)
        val etiket = if (metre >= 1000) goJsonSayi(metre / 1000) + " km" else goJsonSayi(metre) + " m"
        val et = olcer.measure(etiket, yazi)
        drawText(et, topLeft = Offset(sx + uzunluk + 6.dp.toPx(), sy - et.size.height / 2))

        if (iz.istatistik.uzunlukM < enAzAcik) {
            val t = olcer.measure(s.NEREDEYSE_SABIT(sabitOndalik(iz.istatistik.uzunlukM, 1)), soluk)
            drawText(t, topLeft = Offset(size.width - t.size.width - 12.dp.toPx(), 6.dp.toPx()))
        }
    }
}
