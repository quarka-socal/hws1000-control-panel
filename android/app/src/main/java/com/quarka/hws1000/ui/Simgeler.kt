package com.quarka.hws1000.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Arayuzun simgeleri (SCD41 ui/Icons.kt bicimi). Emoji ya da simge yazi tipi
 * yerine tek renkli cizgi simgeler: her cihazda ayni cizilir, rengi temadan
 * alir ve ek bagimlilik gerektirmez. 0..1 oranli koordinatlarla cizildikleri
 * icin her boyutta keskin kalirlar.
 */

/** Sol ustteki menu dugmesi: baglanti cekmecesini acar (uc yatay cizgi). */
@Composable
fun MenuSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 22.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        listOf(0.3f, 0.5f, 0.7f).forEach { y ->
            drawLine(renk, Offset(w * 0.18f, w * y), Offset(w * 0.82f, w * y), w * 0.09f, StrokeCap.Round)
        }
    }
}

/** Sag ustteki secenek dugmesi: alt alta uc nokta. */
@Composable
fun SecenekSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 22.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        listOf(0.26f, 0.5f, 0.74f).forEach { y -> drawCircle(renk, w * 0.075f, Offset(w * 0.5f, w * y)) }
    }
}

/** Secenek menusunde etkin secimi isaretler. */
@Composable
fun OnaySimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 16.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        val k = w * 0.13f
        drawLine(renk, Offset(w * 0.2f, w * 0.52f), Offset(w * 0.42f, w * 0.74f), k, StrokeCap.Round)
        drawLine(renk, Offset(w * 0.42f, w * 0.74f), Offset(w * 0.8f, w * 0.26f), k, StrokeCap.Round)
    }
}

/** Gizlenebilir aciklamalarin basindaki bilgi simgesi. */
@Composable
fun BilgiSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 14.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        val k = w * 0.1f
        drawCircle(renk, w * 0.45f, Offset(w / 2f, w / 2f), style = Stroke(width = k))
        drawCircle(renk, w * 0.055f, Offset(w * 0.5f, w * 0.29f))
        drawLine(renk, Offset(w * 0.5f, w * 0.44f), Offset(w * 0.5f, w * 0.72f), k, StrokeCap.Round)
    }
}

/** Acilir kutularin ve katlanan bolumlerin oku; [yukari] iken bolum aciktir. */
@Composable
fun OkSimgesi(renk: Color, modifier: Modifier = Modifier, yukari: Boolean = false, boyut: Dp = 12.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        val k = w * 0.13f
        val yKenar = if (yukari) w * 0.62f else w * 0.4f
        val yUc = if (yukari) w * 0.4f else w * 0.62f
        drawLine(renk, Offset(w * 0.22f, yKenar), Offset(w * 0.5f, yUc), k, StrokeCap.Round)
        drawLine(renk, Offset(w * 0.5f, yUc), Offset(w * 0.78f, yKenar), k, StrokeCap.Round)
    }
}

@Composable
fun GrafikSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 16.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        val yol = Path().apply {
            moveTo(w * 0.12f, w * 0.74f)
            lineTo(w * 0.36f, w * 0.44f)
            lineTo(w * 0.56f, w * 0.6f)
            lineTo(w * 0.88f, w * 0.24f)
        }
        drawPath(yol, renk, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Grafik araligi kutusunda: secimin zamanla ilgili oldugunu soyler. */
@Composable
fun SaatSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 15.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        val k = w * 0.11f
        drawCircle(renk, w * 0.43f, Offset(w / 2f, w / 2f), style = Stroke(width = k))
        drawLine(renk, Offset(w * 0.5f, w * 0.27f), Offset(w * 0.5f, w * 0.52f), k, StrokeCap.Round)
        drawLine(renk, Offset(w * 0.5f, w * 0.52f), Offset(w * 0.7f, w * 0.62f), k, StrokeCap.Round)
    }
}

/** Panel sekmesi: gosterge yayi ve ibre. */
@Composable
fun PanelSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 22.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        val k = w * 0.085f
        drawArc(
            renk, startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(w * 0.1f, w * 0.22f), size = Size(w * 0.8f, w * 0.8f),
            style = Stroke(width = k, cap = StrokeCap.Round),
        )
        drawLine(renk, Offset(w * 0.5f, w * 0.62f), Offset(w * 0.68f, w * 0.4f), k, StrokeCap.Round)
    }
}

/** Kayit sekmesi: kayit dugmesi (halka ve ortada dolu nokta). */
@Composable
fun KayitSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 22.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        drawCircle(renk, w * 0.36f, Offset(w / 2f, w / 2f), style = Stroke(width = w * 0.085f))
        drawCircle(renk, w * 0.17f, Offset(w / 2f, w / 2f))
    }
}

/** Terminal sekmesi: istem isareti ve imlec. */
@Composable
fun TerminalSimgesi(renk: Color, modifier: Modifier = Modifier, boyut: Dp = 22.dp) {
    Canvas(modifier.size(boyut)) {
        val w = size.width
        val k = w * 0.085f
        drawLine(renk, Offset(w * 0.18f, w * 0.28f), Offset(w * 0.42f, w * 0.5f), k, StrokeCap.Round)
        drawLine(renk, Offset(w * 0.42f, w * 0.5f), Offset(w * 0.18f, w * 0.72f), k, StrokeCap.Round)
        drawLine(renk, Offset(w * 0.52f, w * 0.72f), Offset(w * 0.84f, w * 0.72f), k, StrokeCap.Round)
    }
}
