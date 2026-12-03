package com.quarka.hws1000.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik

/*
 * BLE sinyal gucu gostergesi. Telefonun cihazdan aldigi sinyalin duzeyi (RSSI,
 * dBm) cubuklarla, sayiyla ve uzakligi kabaca anlatan bir sozcukle yazilir.
 * Renk BAGLANTININ durumunu anlatir (yesil/sari/kirmizi); bu, yonergenin bu
 * renklere izin verdigi tek kullanimdir.
 */

/** Sinyal gucunun bes kademesi; [cubuk] gostergede dolu cubuk sayisi. */
enum class SinyalSeviyesi(val cubuk: Int) { COK_GUCLU(4), GUCLU(3), ORTA(2), ZAYIF(1), COK_ZAYIF(0) }

/**
 * RSSI (dBm) kademesi. Esikler BLE'de yaygin yorumdur: -60 ve ustu cok iyi,
 * -60…-70 iyi, -70…-80 orta, -80…-90 zayif (baglanti kopabilir), -90 alti
 * menzil siniri. Uzaklik ancak kabaca cikarilabilir (engel ve vucut sinyali
 * 10-20 dB zayiflatir); bu yuzden metre degil kademe yazilir.
 */
fun sinyalSeviyesi(dbm: Int): SinyalSeviyesi = when {
    dbm >= -60 -> SinyalSeviyesi.COK_GUCLU
    dbm >= -70 -> SinyalSeviyesi.GUCLU
    dbm >= -80 -> SinyalSeviyesi.ORTA
    dbm >= -90 -> SinyalSeviyesi.ZAYIF
    else -> SinyalSeviyesi.COK_ZAYIF
}

/** "-63 dBm": eksi isareti tipografik eksiyle yazilir. */
fun dbmMetni(dbm: Int): String = (if (dbm < 0) "−" + (-dbm) else dbm.toString()) + " dBm"

fun Metinler.sinyalAdi(sv: SinyalSeviyesi): String = when (sv) {
    SinyalSeviyesi.COK_GUCLU -> SINYAL_COK_GUCLU
    SinyalSeviyesi.GUCLU -> SINYAL_GUCLU
    SinyalSeviyesi.ORTA -> SINYAL_ORTA
    SinyalSeviyesi.ZAYIF -> SINYAL_ZAYIF
    SinyalSeviyesi.COK_ZAYIF -> SINYAL_COK_ZAYIF
}

fun Metinler.sinyalUzakligi(sv: SinyalSeviyesi): String = when (sv) {
    SinyalSeviyesi.COK_GUCLU -> UZAKLIK_COK_YAKIN
    SinyalSeviyesi.GUCLU -> UZAKLIK_YAKIN
    SinyalSeviyesi.ORTA -> UZAKLIK_ORTA
    SinyalSeviyesi.ZAYIF -> UZAKLIK_UZAK
    SinyalSeviyesi.COK_ZAYIF -> UZAKLIK_SINIR
}

/** Kademenin rengi: iyi yesil, orta sari, zayif kirmizi; bilinmiyorsa soluk. */
@Composable
fun sinyalRengi(sv: SinyalSeviyesi?): Color = when (sv) {
    SinyalSeviyesi.COK_GUCLU, SinyalSeviyesi.GUCLU -> Renk.iyi
    SinyalSeviyesi.ORTA -> Renk.izle
    SinyalSeviyesi.ZAYIF, SinyalSeviyesi.COK_ZAYIF -> Renk.kotu
    null -> Renk.murekkep3
}

/**
 * Dort cubuklu sinyal simgesi (telefonlardaki alisilmis gosterim). Dolu cubuk
 * sayisi kademeyi, rengi niteligi gosterir; bos cubuklar soluk cizilir.
 * Ekran okuyucu icin kademe adi aciklama olarak verilir.
 */
@Composable
fun SinyalSimgesi(sv: SinyalSeviyesi?, modifier: Modifier = Modifier, boyut: Dp = 14.dp) {
    val s = LocalMetinler.current
    val dolu = sinyalRengi(sv)
    val bos = Renk.murekkep3.copy(alpha = 0.3f)
    val aciklama = s.SINYAL + ": " + (sv?.let { s.sinyalAdi(it) } ?: s.SINYAL_OLCULUYOR)
    Canvas(modifier.size(boyut).semantics { contentDescription = aciklama }) {
        val w = size.width
        val h = size.height
        val cubukG = w * 0.18f
        val ara = (w - cubukG * 4) / 3
        val yaricap = CornerRadius(cubukG * 0.3f)
        for (i in 0 until 4) {
            val cubukY = h * (0.35f + 0.65f * i / 3f)
            drawRoundRect(
                if (sv != null && i < sv.cubuk) dolu else bos,
                topLeft = Offset(i * (cubukG + ara), h - cubukY),
                size = Size(cubukG, cubukY),
                cornerRadius = yaricap,
            )
        }
    }
}

/**
 * Bagli baglantinin sinyal satiri: cubuklar, dBm ve uzakligi anlatan kademe.
 * Henuz okuma yoksa "olculuyor" yazar.
 */
@Composable
fun SinyalSatiri(dbm: Int?, modifier: Modifier = Modifier) {
    val s = LocalMetinler.current
    val sv = dbm?.let { sinyalSeviyesi(it) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SinyalSimgesi(sv, boyut = 22.dp)
        Column {
            Text(
                if (dbm == null || sv == null) s.SINYAL_OLCULUYOR else dbmMetni(dbm) + " · " + s.sinyalAdi(sv),
                color = Renk.murekkep,
                fontFamily = TekAralik,
                fontSize = 14.sp,
            )
            if (sv != null) {
                Text(s.sinyalUzakligi(sv), color = sinyalRengi(sv), fontSize = 12.5.sp, lineHeight = 16.sp)
            }
        }
    }
}

/** Panelin "Cihaz" listesindeki sinyal satiri: solda ad ve uzaklik, sagda cubuklar ve dBm. */
@Composable
fun SinyalBilgiSatiri(dbm: Int?) {
    val s = LocalMetinler.current
    val sv = dbm?.let { sinyalSeviyesi(it) }
    Satir {
        Column(Modifier.weight(1f)) {
            Text(s.SINYAL, color = Renk.murekkep2, fontSize = 13.5.sp)
            if (sv != null) Text(s.sinyalUzakligi(sv), color = sinyalRengi(sv), fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        SinyalSimgesi(sv, boyut = 16.dp)
        Text(
            if (dbm == null || sv == null) s.SINYAL_OLCULUYOR else dbmMetni(dbm) + " · " + s.sinyalAdi(sv),
            fontFamily = TekAralik,
            fontSize = 13.sp,
            color = Renk.murekkep,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 200.dp),
        )
    }
}
