package com.quarka.hws1000.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/**
 * Tema tercihi: acik ya da koyu. Secim kalicidir ve kod olarak saklanir
 * ([com.quarka.hws1000.Tercihler]).
 *
 * Sistem ayarini izleyen ucuncu bir secenek YOKTUR: tema isletim sisteminin
 * kipiyle kendiliginden donerse uygulamanin kendi yuzeyleri ile sistemin
 * cizdigi ogeler (acilir menu zemini, metin secim tutamaklari) farkli
 * kiplerde kalabiliyordu. Varsayilan KOYU'dur: alan calismasinda ve
 * karanlikta okunurluk icin.
 */
enum class TemaKipi(val kod: String) {
    ACIK("acik"),
    KOYU("koyu");

    companion object {
        /** Bilinmeyen ya da bos kod koyu temaya duser. */
        fun of(kod: String?): TemaKipi = entries.firstOrNull { it.kod == kod } ?: KOYU
    }
}

/** Etkin palet; [HwsTema] saglar. */
val LocalPalet = staticCompositionLocalOf { KoyuPalet }

/** O an koyu tema mi etkin (sistem cubugu simgeleri ve gerekirse ton secimi icin). */
val LocalKoyuTema = staticCompositionLocalOf { true }

// M3'te doldurulmayan her rol varsayilan mor semaya duser (cekmece, menu,
// pencere zeminleri oradan gelir); bu yuzden rollerin TAMAMI paletten verilir.
private fun sema(p: Palet, koyu: Boolean): ColorScheme =
    if (koyu) {
        darkColorScheme(
            primary = p.vurgu, onPrimary = p.vurguUstu,
            primaryContainer = p.vurguKap, onPrimaryContainer = p.vurgu,
            inversePrimary = p.tersVurgu,
            secondary = p.vurgu, onSecondary = p.vurguUstu,
            secondaryContainer = p.vurguKap, onSecondaryContainer = p.vurgu,
            tertiary = p.murekkep2, onTertiary = p.zemin,
            tertiaryContainer = p.yuzey2, onTertiaryContainer = p.murekkep,
            background = p.zemin, onBackground = p.murekkep,
            surface = p.yuzey, onSurface = p.murekkep,
            surfaceVariant = p.yuzey2, onSurfaceVariant = p.murekkep2,
            surfaceTint = p.vurgu,
            inverseSurface = p.tersYuzey, inverseOnSurface = p.tersMurekkep,
            error = p.kotu, onError = p.zemin,
            errorContainer = p.hataKap, onErrorContainer = p.hataKapUstu,
            outline = p.murekkep3, outlineVariant = p.cizgi,
            scrim = p.perde,
            surfaceBright = p.yuzeyParlak, surfaceDim = p.yuzeyLos,
            surfaceContainerLowest = p.kapEnAlt, surfaceContainerLow = p.kapAlt,
            surfaceContainer = p.kap, surfaceContainerHigh = p.kapUst,
            surfaceContainerHighest = p.kapEnUst,
        )
    } else {
        lightColorScheme(
            primary = p.vurgu, onPrimary = p.vurguUstu,
            primaryContainer = p.vurguKap, onPrimaryContainer = p.vurgu,
            inversePrimary = p.tersVurgu,
            secondary = p.vurgu, onSecondary = p.vurguUstu,
            secondaryContainer = p.vurguKap, onSecondaryContainer = p.vurgu,
            tertiary = p.murekkep2, onTertiary = p.yuzey,
            tertiaryContainer = p.yuzey2, onTertiaryContainer = p.murekkep,
            background = p.zemin, onBackground = p.murekkep,
            surface = p.yuzey, onSurface = p.murekkep,
            surfaceVariant = p.yuzey2, onSurfaceVariant = p.murekkep2,
            surfaceTint = p.vurgu,
            inverseSurface = p.tersYuzey, inverseOnSurface = p.tersMurekkep,
            error = p.kotu, onError = p.yuzey,
            errorContainer = p.hataKap, onErrorContainer = p.hataKapUstu,
            outline = p.murekkep3, outlineVariant = p.cizgi,
            scrim = p.perde,
            surfaceBright = p.yuzeyParlak, surfaceDim = p.yuzeyLos,
            surfaceContainerLowest = p.kapEnAlt, surfaceContainerLow = p.kapAlt,
            surfaceContainer = p.kap, surfaceContainerHigh = p.kapUst,
            surfaceContainerHighest = p.kapEnUst,
        )
    }

private val KOYU_SEMA = sema(KoyuPalet, koyu = true)
private val ACIK_SEMA = sema(AcikPalet, koyu = false)

/**
 * Tema kabugu. [koyu] cagiran tarafta (kullanici tercihi) cozulur; boylece
 * sistem cubugu simgelerini ayarlayan AnaEtkinlik ile arayuz her zaman ayni
 * kipte olur.
 */
@Composable
fun HwsTema(koyu: Boolean, icerik: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPalet provides (if (koyu) KoyuPalet else AcikPalet),
        LocalKoyuTema provides koyu,
    ) {
        MaterialTheme(colorScheme = if (koyu) KOYU_SEMA else ACIK_SEMA, content = icerik)
    }
}

/**
 * Ekranlarin renge eristigi tek yol: etkin paletin rolleri. Ciziciler
 * (Canvas, drawBehind) renkleri cizimden ONCE, bilesen icinde okur.
 */
object Renk {
    val vurgu: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.vurgu
    val vurguKap: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.vurguKap
    val vurguUstu: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.vurguUstu
    val zemin: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.zemin
    val yuzey: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.yuzey
    val yuzey2: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.yuzey2
    val yuzey3: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.yuzey3
    val murekkep: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.murekkep
    val murekkep2: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.murekkep2
    val murekkep3: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.murekkep3
    val cizgi: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.cizgi
    val iyi: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.iyi
    val izle: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.izle
    val kotu: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.kotu
    val uyariMetni: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.uyariMetni
    val bosluk: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.bosluk
}

/** Olcum degerleri ve konsol tek aralikli yazilir. */
val TekAralik: FontFamily = FontFamily.Monospace
