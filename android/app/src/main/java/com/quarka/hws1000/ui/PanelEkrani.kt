package com.quarka.hws1000.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.DurumOzeti
import com.quarka.hws1000.ble.BagDurum
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik
import com.quarka.hws1000.veri.AlanBilgi

/**
 * Panel (PC: panelSayfasi): olcum kutulari, cihaz bilgileri, tanimsiz ek
 * alanlar ve son cercevenin ham metni. Degerler cihazdan GELDIGI GIBI
 * gosterilir; gelmeyen alan "---". Kisa durum satirlari (Bluetooth kapali,
 * kayit hatasi, olcum gelmiyor) aciklama degildir, gorunur kalir.
 */
@Composable
fun PanelEkrani(d: DurumOzeti, akisiBaslat: () -> Unit, baglantiyiAc: () -> Unit) {
    val s = LocalMetinler.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        d.ble.engel?.let { e ->
            Uyari(s.engelMetni(e)) {
                Dugme(s.BAGLANTI_MENUSUNU_AC, kucuk = true, tikla = baglantiyiAc)
            }
        }
        if (d.kayit.hata.isNotEmpty()) Uyari("${s.KAYIT_HATASI}: ${s.kayitHataMetni(d.kayit.hata)}")
        // Cihaz WiFi'nin kapatildigini bildirdiyse neden kesindir ve hemen
        // soylenir; akis komutu ise yaramayacagi icin dugme gosterilmez. Aksi
        // halde olcum gelmeyince bu firmware'in WiFi kosulu olasi neden olarak yazar.
        if (d.ble.durum == BagDurum.BAGLI && d.cihazWifiKapali) {
            Uyari(s.WIFI_KAPALI_UYARISI)
        } else {
            sessizTasiyici(d, s)?.let { mesaj ->
                Uyari(mesaj) {
                    Text(s.WIFI_IPUCU, color = Renk.uyariMetni, fontSize = 12.5.sp, lineHeight = 17.sp)
                    Dugme(s.AKISI_BASLAT(d.ayar.etkinGondermeAraligi), kucuk = true, tikla = akisiBaslat)
                }
            }
        }

        val son = d.son
        Baslik(s.OLCUM_BOLUM, Modifier.padding(top = 2.dp))
        AciklamaNotu(s.PANEL_ACIKLAMA, modifier = Modifier.padding(bottom = 6.dp))
        if (son == null) {
            Satirlar {
                Satir {
                    Text(
                        if (d.ble.durum == BagDurum.BAGLI) s.ILK_OLCUM_BEKLENIYOR else s.OLCUM_YOK,
                        color = Renk.murekkep2,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        } else {
            OlcumIzgarasi(d.alanlar.filter { it.panelde }, son.deger)

            // Panelde kutusu olmayan alanlar (konum, referans yukseklikler, ...) listede.
            Baslik(s.CIHAZ_BOLUM)
            Satirlar {
                BilgiSatiri(s.CIHAZ_KIMLIGI, d.cihazId.ifEmpty { "---" })
                BilgiSatiri(s.CIHAZ_SAATI, d.cihazSaati.ifEmpty { "---" })
                BilgiSatiri(s.TELEFON_SAATI, son.tarih)
                BilgiSatiri(s.KAYNAK, s.BLE_BOLUM)
                if (d.ble.durum == BagDurum.BAGLI) SinyalBilgiSatiri(d.ble.sinyal)
                d.alanlar.filter { !it.panelde && it.geldi && it.anahtar != "RTC" }.forEach { a ->
                    BilgiSatiri(
                        s.alanAdi(a.anahtar),
                        (son.deger[a.anahtar] ?: "") + if (a.birim.isNotEmpty()) " " + a.birim else "",
                    )
                }
                // Kilavuzda tanimli olmayan alanlar: adlari bilinmedigi icin oldugu gibi.
                d.ek.forEach { e -> BilgiSatiri(e.anahtar, e.deger, not = s.EK_ALAN_NOTU) }
            }
            AciklamaNotu(s.CIHAZ_ACIKLAMA, modifier = Modifier.padding(top = 4.dp))

            Baslik(s.SON_CERCEVE)
            Satirlar {
                Satir {
                    SelectionContainer {
                        Text(son.ham, fontFamily = TekAralik, fontSize = 11.5.sp, color = Renk.murekkep3, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
}

/**
 * Bagli oldugu halde olcum gondermeyen tasiyici. Olcut CERCEVE yasidir: komut
 * yanitlari bayt sayacini tazeler ama olcum akmiyorsa durum degismez. Yeni
 * kurulan baglantida ilk cerceve beklenirken uyari verilmez.
 */
fun sessizTasiyici(d: DurumOzeti, s: Metinler): String? {
    if (d.ble.durum != BagDurum.BAGLI) return null
    val esik = maxOf(20, 4 * d.ayar.etkinGondermeAraligi)
    if (d.ble.bagliSn in 0..esik) return null
    val yas = d.sonYas
    if (yas in 0..esik) return null
    return if (yas < 0) s.SESSIZ_HIC else s.SESSIZ(yas)
}

/** Telefonda iki, genis ekranda daha fazla sutun (PC: minmax(165px, 1fr)). */
@Composable
private fun OlcumIzgarasi(alanlar: List<AlanBilgi>, degerler: Map<String, String>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sutun = maxOf(2, (maxWidth / 165.dp).toInt())
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            alanlar.chunked(sutun).forEach { sira ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    sira.forEach { a ->
                        OlcumKutusu(a, degerler[a.anahtar], Modifier.weight(1f).fillMaxHeight())
                    }
                    repeat(sutun - sira.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun OlcumKutusu(a: AlanBilgi, deger: String?, modifier: Modifier) {
    val s = LocalMetinler.current
    val sekil = RoundedCornerShape(12.dp)
    val soluk = Renk.murekkep3
    val birimRengi = Renk.murekkep2
    Column(
        modifier
            .heightIn(min = 92.dp)
            .clip(sekil)
            .background(Renk.yuzey)
            .border(1.dp, Renk.cizgi, sekil)
            .padding(start = 13.dp, end = 13.dp, top = 11.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            s.alanAdi(a.anahtar).uppercase(LocalDilYereli.current),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = soluk,
            lineHeight = 13.sp,
        )
        Text(
            buildAnnotatedString {
                if (deger == null) {
                    withStyle(SpanStyle(color = soluk)) { append("---") }
                } else {
                    append(deger)
                    if (a.birim.isNotEmpty()) {
                        withStyle(SpanStyle(fontSize = 13.sp, color = birimRengi, fontFamily = FontFamily.Default)) {
                            append(" " + a.birim)
                        }
                    }
                }
            },
            fontFamily = TekAralik,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            color = Renk.murekkep,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(a.anahtar, fontFamily = TekAralik, fontSize = 10.sp, color = soluk, modifier = Modifier.padding(top = 4.dp))
    }
}
