package com.quarka.hws1000.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.DurumOzeti
import com.quarka.hws1000.GunlukSatiri
import com.quarka.hws1000.MerkezViewModel
import com.quarka.hws1000.ui.theme.KonsolRenk
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik
import kotlinx.coroutines.launch

/**
 * Terminal (PC: terminalSayfasi): gelen ve giden her satir, hazir komutlar,
 * gonderme araligi ve elle AT komutu. Cihazin tanidigi komutlar yalnizca uc
 * tanedir ve buyuk/kucuk harfe duyarlidir: AT##Info, AT+RTC=..., AT+AutoSend=...
 *
 * Konsol HER IKI temada da koyudur (cihazin ciktisidir) ve satirlari cevrilmez.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TerminalEkrani(d: DurumOzeti, vm: MerkezViewModel, bildir: (String) -> Unit) {
    val s = LocalMetinler.current
    val gunluk by vm.gunluk.collectAsState()
    val kapsam = rememberCoroutineScope()
    var komut by rememberSaveable { mutableStateOf("") }
    var aralik by rememberSaveable(d.ayar.gondermeAraligi) { mutableStateOf(d.ayar.gondermeAraligi.toString()) }
    // Konsol en alttan (en yeni satirdan) acilir.
    val liste = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, gunluk.size - 1))
    // Yeni satir geldiginde, kullanici bir onceki son satiri goruyorduysa en alta
    // inilir; yukari kaydirip eski satirlari okuyorsa konumu korunur (PC ile ayni).
    var oncekiBoyut by remember { mutableIntStateOf(gunluk.size) }
    LaunchedEffect(gunluk.size, gunluk.lastOrNull()) {
        val sonGorunen = liste.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        val dipteydi = sonGorunen >= oncekiBoyut - 2
        oncekiBoyut = gunluk.size
        if (dipteydi && gunluk.isNotEmpty()) liste.scrollToItem(gunluk.size - 1)
    }

    fun gonder() {
        val m = komut.trim()
        if (m.isEmpty()) return
        komut = ""
        kapsam.launch { if (!vm.komut(m)) bildir(s.KOMUT_CIHAZ_YOK) }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Baslik(s.CIHAZ_KOMUTLARI, Modifier.padding(bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Dugme(s.CIHAZ_BILGISI, kucuk = true) {
                kapsam.launch { if (!vm.cihazBilgisi()) bildir(s.KOMUT_CIHAZ_YOK) }
            }
            Dugme(s.SAATI_AYARLA, kucuk = true) {
                kapsam.launch { bildir(if (vm.saatiAyarla()) s.SAAT_KOMUTU_GONDERILDI else s.KOMUT_CIHAZ_YOK) }
            }
        }
        Satirlar(Modifier.padding(top = 10.dp)) {
            Satir {
                Text(s.GONDERME_ARALIGI, color = Renk.murekkep2, fontSize = 13.sp, modifier = Modifier.weight(1f))
                SayiAlani(aralik, { aralik = it }, Modifier.width(70.dp))
                Dugme(s.UYGULA, kucuk = true) {
                    val v = aralik.trim().toIntOrNull()
                    if (v == null || v < 0) {
                        bildir(s.GECERLI_SANIYE)
                    } else {
                        kapsam.launch { bildir(if (vm.gondermeAraligi(v)) s.ARALIK_UYGULANDI(v) else s.KOMUT_CIHAZ_YOK) }
                    }
                }
            }
        }
        AciklamaNotu(s.TERMINAL_ACIKLAMA, modifier = Modifier.padding(top = 4.dp))

        Baslik(s.KONSOL, Modifier.padding(top = 10.dp, bottom = 8.dp))
        val sekil = RoundedCornerShape(12.dp)
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(sekil)
                .background(KonsolRenk.zemin)
                .border(1.dp, KonsolRenk.cizgi, sekil),
        ) {
            SelectionContainer {
                LazyColumn(state = liste, modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
                    items(gunluk.size) { i -> KonsolSatiri(gunluk[i]) }
                }
            }
        }

        Row(
            Modifier.padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val kutu = RoundedCornerShape(9.dp)
            val ipucuRengi = Renk.murekkep3
            BasicTextField(
                value = komut,
                onValueChange = { komut = it },
                singleLine = true,
                textStyle = TextStyle(color = Renk.murekkep, fontSize = 14.sp, fontFamily = TekAralik),
                cursorBrush = SolidColor(Renk.vurgu),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(onSend = { gonder() }),
                decorationBox = { ic ->
                    Box {
                        if (komut.isEmpty()) {
                            Text(s.KOMUT_IPUCU, color = ipucuRengi, fontSize = 14.sp, fontFamily = TekAralik)
                        }
                        ic()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .clip(kutu)
                    .background(Renk.yuzey3)
                    .border(1.dp, Renk.cizgi, kutu)
                    .padding(horizontal = 10.dp, vertical = 11.dp),
            )
            Dugme(s.GONDER, DugmeTuru.VURGU) { gonder() }
        }
    }
}

/** Konsol satiri: gonderilen vurgu renginde, uygulamanin notlari ("* ") soluk. */
@Composable
private fun KonsolSatiri(g: GunlukSatiri) {
    val renk = when {
        g.gonderilen -> KonsolRenk.gonderilen
        g.metin.startsWith("* ") -> KonsolRenk.soluk
        else -> KonsolRenk.murekkep
    }
    Text(
        g.saat + (if (g.gonderilen) " > " else " ") + g.metin,
        fontFamily = TekAralik,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        color = renk,
    )
}

/** Durumsuz sayi alani (deger disarida tutulur). */
@Composable
fun SayiAlani(metin: String, degis: (String) -> Unit, modifier: Modifier = Modifier) {
    val sekil = RoundedCornerShape(9.dp)
    BasicTextField(
        value = metin,
        onValueChange = { y -> if (y.length <= 5 && y.all { it.isDigit() }) degis(y) },
        singleLine = true,
        textStyle = TextStyle(color = Renk.murekkep, fontSize = 14.sp, fontFamily = TekAralik),
        cursorBrush = SolidColor(Renk.vurgu),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = modifier
            .clip(sekil)
            .background(Renk.yuzey3)
            .border(1.dp, Renk.cizgi, sekil)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    )
}
