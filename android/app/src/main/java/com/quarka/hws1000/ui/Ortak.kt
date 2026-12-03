package com.quarka.hws1000.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.ble.BagDurum
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

// ------------------------------------------------------------ metin yardimcilari

/** JS toFixed karsiligi (PC arayuzu sayilari boyle yazar): tam ikili deger, yarida yukari. */
fun sabitOndalik(v: Double, basamak: Int): String =
    if (v.isNaN() || v.isInfinite()) "-" else BigDecimal(v).setScale(basamak, RoundingMode.HALF_UP).toPlainString()

/** Istatistikler icin kisa sayi (PC: kisaSayi). */
fun kisaSayi(v: Double): String {
    if (v.isNaN() || v.isInfinite()) return "---"
    val m = abs(v)
    return when {
        m >= 1000 -> sabitOndalik(v, 1)
        m >= 10 -> sabitOndalik(v, 2)
        else -> sabitOndalik(v, 3).trimEnd('0').trimEnd('.')
    }
}

fun boyutMetni(bayt: Long): String = when {
    bayt < 1024 -> "$bayt B"
    bayt < 1024 * 1024 -> sabitOndalik(bayt / 1024.0, 1) + " KB"
    else -> sabitOndalik(bayt / 1024.0 / 1024.0, 1) + " MB"
}

private val SAAT_DAKIKA = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
fun saatDakika(ms: Long): String = SAAT_DAKIKA.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

/** Olcu adi etkin dilde; tanimsizsa anahtarin kendisi. */
fun Metinler.alanAdi(anahtar: String): String = ALAN_ADLARI[anahtar] ?: anahtar

fun Metinler.alanKisa(anahtar: String): String = ALAN_KISALARI[anahtar] ?: alanAdi(anahtar)

// ------------------------------------------------------------ bilesenler

/**
 * Bolum basligi: kucuk, buyuk harf, soluk. Buyuk harfe cevirme ETKIN DILIN
 * yerel ayariyla yapilir: Turkce'de "Cihaz" -> "CİHAZ" olmalidir, Ingilizce'de
 * "Device" -> "DEVICE"; sabit bir yerel ayar ikisinden birini yanlis yazardi.
 */
@Composable
fun Baslik(metin: String, modifier: Modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)) {
    Text(
        metin.uppercase(LocalDilYereli.current),
        color = Renk.murekkep3,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        modifier = modifier,
    )
}

/** Satir listesi kutusu (PC: .satirlar). */
@Composable
fun Satirlar(modifier: Modifier = Modifier, icerik: @Composable ColumnScope.() -> Unit) {
    val sekil = RoundedCornerShape(12.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(sekil)
            .background(Renk.yuzey)
            .border(1.dp, Renk.cizgi, sekil),
        content = icerik,
    )
}

/**
 * Tek satir (PC: .satir). Ustunde ince ayrac cizilir; ilk satirin ayraci
 * kutunun kenariyla ust uste duser.
 */
@Composable
fun Satir(modifier: Modifier = Modifier, icerik: @Composable RowScope.() -> Unit) {
    val cizgi = Renk.cizgi
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind { drawLine(cizgi, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .heightIn(min = 44.dp)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = icerik,
    )
}

/** Ad + deger satiri; [not] adin altinda soluk yazilir. */
@Composable
fun BilgiSatiri(ad: String, veri: String, not: String? = null) {
    Satir {
        Column(Modifier.weight(1f)) {
            Text(ad, color = Renk.murekkep2, fontSize = 13.5.sp)
            if (not != null) Text(not, color = Renk.murekkep3, fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        Text(
            veri,
            fontFamily = TekAralik,
            fontSize = 13.sp,
            color = Renk.murekkep,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 230.dp),
        )
    }
}

enum class DugmeTuru { NORMAL, VURGU, TEHLIKE }

@Composable
fun Dugme(
    metin: String,
    tur: DugmeTuru = DugmeTuru.NORMAL,
    kucuk: Boolean = false,
    etkin: Boolean = true,
    modifier: Modifier = Modifier,
    tikla: () -> Unit,
) {
    val (zemin, kenar, yazi) = when (tur) {
        DugmeTuru.NORMAL -> Triple(Renk.yuzey2, Renk.cizgi, Renk.murekkep)
        DugmeTuru.VURGU -> Triple(Renk.vurguKap, Renk.vurgu, Renk.vurgu)
        DugmeTuru.TEHLIKE -> Triple(Renk.yuzey2, Renk.kotu.copy(alpha = 0.45f), Renk.kotu)
    }
    val sekil = RoundedCornerShape(9.dp)
    Box(
        modifier
            .alpha(if (etkin) 1f else 0.45f)
            .heightIn(min = if (kucuk) 34.dp else 40.dp)
            .clip(sekil)
            .background(zemin)
            .border(1.dp, kenar, sekil)
            .clickable(enabled = etkin, role = Role.Button, onClick = tikla)
            .padding(horizontal = if (kucuk) 10.dp else 14.dp, vertical = if (kucuk) 6.dp else 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(metin, color = yazi, fontSize = if (kucuk) 12.5.sp else 13.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Kirmizi uyari kutusu; altina dugmeler eklenebilir. Kisa durum satiridir, aciklama degil. */
@Composable
fun Uyari(metin: String, modifier: Modifier = Modifier, icerik: (@Composable ColumnScope.() -> Unit)? = null) {
    val sekil = RoundedCornerShape(10.dp)
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(sekil)
            .background(Renk.kotu.copy(alpha = 0.1f))
            .border(1.dp, Renk.kotu.copy(alpha = 0.35f), sekil)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(metin, color = Renk.uyariMetni, fontSize = 12.5.sp, lineHeight = 17.sp)
        icerik?.invoke(this)
    }
}

/** Soluk kisa not (ornegin bos liste). */
@Composable
fun Not(metin: String, modifier: Modifier = Modifier) {
    Text(
        metin,
        color = Renk.murekkep3,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        modifier = modifier.padding(top = 8.dp),
    )
}

/**
 * Gizlenebilir aciklama (SCD41: InfoNote).
 *
 * Surekli duran uzun yardim metinleri ekrani doldurur ve asil isi — olcumu
 * okumak — golgeler. Bu yuzden her aciklama kendi "Aciklama" satirinin
 * arkasinda durur: dokununca acilir, tekrar dokununca kapanir. Varsayilan
 * kapalidir; acik kalan not ekran dondurmede korunur. [metinler] birden fazla
 * paragraf alir, hepsi birlikte acilir.
 */
@Composable
fun AciklamaNotu(
    vararg metinler: String,
    modifier: Modifier = Modifier,
    icerik: (@Composable () -> Unit)? = null,
) {
    var acik by rememberSaveable { mutableStateOf(false) }
    val s = LocalMetinler.current
    val vurgu = Renk.vurgu
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(role = Role.Button) { acik = !acik }
                .heightIn(min = 34.dp)
                .padding(horizontal = 6.dp),
        ) {
            BilgiSimgesi(vurgu)
            Text(s.ACIKLAMA, color = vurgu, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            OkSimgesi(vurgu, yukari = acik)
        }
        AnimatedVisibility(
            visible = acik,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(
                Modifier.padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                metinler.forEach { metin ->
                    Text(metin, color = Renk.murekkep2, fontSize = 12.5.sp, lineHeight = 18.sp)
                }
                icerik?.invoke()
            }
        }
    }
}

/**
 * Rozet: BLE / KAYIT / GNSS / "baglanti yok". Baglanti rozetinin rengi
 * durumunu anlatir (bagli yesil, baglaniyor sari, digerleri notr); kayit ve
 * GNSS rozetleri [ton] ile VURGU rengindedir — yesil/sari/kirmizi uygulamanin
 * kendi durumunu asla anlatmaz. Durum yalnizca renkle degil yaziyla da
 * okunur. [soluk] noktayi soldurur (GNSS: konum henuz yok). [sonEk] yazinin
 * ardina cizilir (BLE rozetinde sinyal cubuklari).
 *
 * [tikla] verilirse rozet bir dugmedir: tasiyici rozeti cekmeceyi, KAYIT ve
 * GNSS rozetleri kayit ekranini acar.
 */
@Composable
fun Rozet(
    metin: String,
    durum: BagDurum?,
    modifier: Modifier = Modifier,
    ton: Color? = null,
    soluk: Boolean = false,
    sonEk: (@Composable () -> Unit)? = null,
    tikla: (() -> Unit)? = null,
) {
    val canli = durum == BagDurum.BAGLI
    val mesgul = durum == BagDurum.BAGLANIYOR
    val renk = ton ?: when {
        canli -> Renk.iyi
        mesgul -> Renk.izle
        else -> Renk.murekkep2
    }
    val vurgulu = canli || mesgul || ton != null
    val kenar = if (vurgulu) renk.copy(alpha = 0.45f) else Renk.cizgi
    val sekil = RoundedCornerShape(50)
    Row(
        modifier
            .clip(sekil)
            .then(if (tikla != null) Modifier.clickable(role = Role.Button, onClick = tikla) else Modifier)
            .background(if (vurgulu) renk.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, kenar, sekil)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(Modifier.size(6.dp)) { drawCircle(if (soluk) renk.copy(alpha = 0.35f) else renk) }
        Text(metin, color = renk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        sonEk?.invoke()
    }
}

/**
 * Sayi girisi: klavyede "Tamam"a basilinca ya da odak kaybolunca onaylanir
 * (PC: change olayi). Gecersiz girdi eski degere doner.
 */
@Composable
fun SayiGirisi(deger: Int, enAz: Int, genislik: Dp = 90.dp, onayla: (Int) -> Unit) {
    var metin by remember(deger) { mutableStateOf(deger.toString()) }
    var odakta by remember { mutableStateOf(false) }
    val odak = LocalFocusManager.current
    fun bitir() {
        val v = metin.trim().toIntOrNull()
        if (v != null && v >= enAz) {
            if (v != deger) onayla(v)
        } else {
            metin = deger.toString()
        }
    }
    val sekil = RoundedCornerShape(9.dp)
    BasicTextField(
        value = metin,
        onValueChange = { y -> if (y.length <= 5 && y.all { it.isDigit() }) metin = y },
        singleLine = true,
        textStyle = TextStyle(color = Renk.murekkep, fontSize = 14.sp, fontFamily = TekAralik),
        cursorBrush = SolidColor(Renk.vurgu),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { bitir(); odak.clearFocus() }),
        modifier = Modifier
            .width(genislik)
            .onFocusChanged { f ->
                if (odakta && !f.isFocused) bitir()
                odakta = f.isFocused
            }
            .clip(sekil)
            .background(Renk.yuzey3)
            .border(1.dp, if (odakta) Renk.vurgu else Renk.cizgi, sekil)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    )
}

/**
 * Tek dokunusla acilan secim kutusu (SCD41 PickerBox): ustunde secili olan
 * yazar, liste yalnizca dokununca acilir. [ekler] her secenegin yanina soluk
 * yazilan kisa bilgidir (birim, "gelmiyor").
 */
@Composable
fun SecimKutusu(
    metin: String,
    secenekler: List<String>,
    secili: Int,
    sec: (Int) -> Unit,
    modifier: Modifier = Modifier,
    ekler: List<String> = emptyList(),
    simge: @Composable (Color) -> Unit,
) {
    var acik by remember { mutableStateOf(false) }
    val sekil = RoundedCornerShape(50)
    Box(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(sekil)
                .background(Renk.yuzey2)
                .border(1.dp, Renk.cizgi, sekil)
                .clickable(role = Role.DropdownList) { acik = true }
                .padding(start = 12.dp, end = 11.dp),
        ) {
            simge(Renk.vurgu)
            Text(
                metin,
                color = Renk.murekkep,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            OkSimgesi(Renk.murekkep2, yukari = acik)
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }, containerColor = Renk.yuzey2) {
            secenekler.forEachIndexed { i, ad ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                ad,
                                color = if (i == secili) Renk.vurgu else Renk.murekkep,
                                fontWeight = if (i == secili) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp,
                            )
                            ekler.getOrNull(i)?.takeIf { it.isNotEmpty() }?.let { ek ->
                                Text("  $ek", color = Renk.murekkep3, fontSize = 12.5.sp)
                            }
                        }
                    },
                    onClick = {
                        sec(i)
                        acik = false
                    },
                )
            }
        }
    }
}

/** Acma/kapama satiri; [not] adin altinda soluk yazilir. */
@Composable
fun SecimSatiri(ad: String, isaretli: Boolean, not: String? = null, degis: (Boolean) -> Unit) {
    Satir(Modifier.clickable(role = Role.Switch) { degis(!isaretli) }) {
        Column(Modifier.weight(1f)) {
            Text(ad, color = Renk.murekkep2, fontSize = 13.5.sp)
            if (not != null) Text(not, color = Renk.murekkep3, fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        Switch(
            checked = isaretli,
            onCheckedChange = degis,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Renk.vurguUstu,
                checkedTrackColor = Renk.vurgu,
                checkedBorderColor = Renk.vurgu,
                uncheckedThumbColor = Renk.murekkep3,
                uncheckedTrackColor = Renk.yuzey3,
                uncheckedBorderColor = Renk.cizgi,
            ),
        )
    }
}
