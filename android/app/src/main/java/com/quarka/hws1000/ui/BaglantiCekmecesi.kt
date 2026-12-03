package com.quarka.hws1000.ui

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.DurumOzeti
import com.quarka.hws1000.MerkezViewModel
import com.quarka.hws1000.ble.BagDurum
import com.quarka.hws1000.ble.BleEngel
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik

/**
 * Baglanti cekmecesi (SCD41 ConnectionPanel): sol ustteki menu dugmesiyle
 * acilir; baglanti koptugunda kendiliginden acilir, kurulunca kapanir.
 *
 * Icerik yalnizca BAGLANTIYLA ilgili kararlardan olusur: Bluetooth (BLE)
 * tasiyicisi, otomatik yeniden baglanma ve baglaninca akisin baslatilmasi.
 * Tema, dil ve Hakkinda sag ustteki menudedir; gonderme araligi cihaz komutu
 * oldugu icin Terminal'de, arka plan ayarlari Kayit'tadir — ayni ayar iki
 * yerde durmaz. Uzun aciklamalar "Aciklama" notlarinin arkasindadir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BaglantiCekmecesi(
    d: DurumOzeti,
    vm: MerkezViewModel,
    izinVar: Boolean,
    izinReddedildi: Boolean,
    izinIste: () -> Unit,
    uygulamayiKapat: () -> Unit,
) {
    val s = LocalMetinler.current
    val baglam = LocalContext.current
    val tumu by vm.tercih.tumCihazlar.collectAsState()
    var kapatOnayi by rememberSaveable { mutableStateOf(false) }
    val engel = d.ble.engel

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
    ) {
        Text(s.BAGLANTI, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Renk.murekkep)
        AciklamaNotu(s.BAGLANTI_ACIKLAMA, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))

        when {
            !izinVar -> Uyari(s.BT_IZIN_GEREKLI) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dugme(s.IZIN_VER, DugmeTuru.VURGU, kucuk = true, tikla = izinIste)
                    if (izinReddedildi) Dugme(s.UYGULAMA_AYARLARI, kucuk = true) { uygulamaBilgisiniAc(baglam) }
                }
            }
            engel != null -> Uyari(s.engelMetni(engel)) {
                if (engel == BleEngel.KAPALI) Dugme(s.BT_AC, DugmeTuru.VURGU, kucuk = true) { bluetoothuAc(baglam) }
            }
        }

        // ------------------------------------------------------------ BLE
        Row(Modifier.padding(top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Baslik(s.BLE_BOLUM, Modifier.weight(1f))
            Rozet(
                when (d.ble.durum) {
                    BagDurum.BAGLI -> s.BAGLI
                    BagDurum.BAGLANIYOR -> s.BAGLANIYOR
                    BagDurum.KOPUK -> s.BAGLANTI_YOK
                },
                d.ble.durum,
            )
        }
        if (d.ble.durum == BagDurum.BAGLI) {
            SinyalSatiri(d.ble.sinyal, Modifier.padding(bottom = 2.dp))
            AciklamaNotu(s.SINYAL_ACIKLAMA, modifier = Modifier.padding(bottom = 6.dp))
        }
        baglantiOzeti(d, s)?.let { ozet ->
            Text(ozet, color = Renk.murekkep2, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 8.dp))
        }
        if (d.ble.hata.isNotEmpty() && !engelHatasiMi(d.ble.hata)) {
            Text(
                "${s.SON_HATA}: ${s.bleHataMetni(d.ble.hata)}",
                color = Renk.kotu, fontSize = 12.sp, lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            // Dugme ne yaptigini soyler: tarama surerken ayni dugme taramayi durdurur.
            Dugme(
                if (d.ble.taraniyor) s.TARAMAYI_DURDUR else s.CIHAZ_ARA,
                DugmeTuru.VURGU,
                etkin = engel == null || engel == BleEngel.IZIN,
            ) {
                if (!izinVar) izinIste() else vm.bleTara(!d.ble.taraniyor)
            }
            if (d.ble.durum != BagDurum.KOPUK || d.ble.istenen) {
                Dugme(s.BAGLANTIYI_KES, DugmeTuru.TEHLIKE) { vm.bleKes() }
            }
        }
        Row(
            Modifier
                .padding(top = 6.dp)
                .clickable(role = Role.Checkbox) { vm.tercih.tumCihazlarSec(!tumu) }
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = tumu,
                onCheckedChange = { vm.tercih.tumCihazlarSec(it) },
                colors = CheckboxDefaults.colors(
                    checkedColor = Renk.vurgu, uncheckedColor = Renk.murekkep3, checkmarkColor = Renk.vurguUstu,
                ),
            )
            Text(s.TUM_CIHAZLAR, color = Renk.murekkep2, fontSize = 13.sp)
        }

        val hedefler = d.ble.hedefler.filter { tumu || it.uygun }
        Satirlar(Modifier.padding(top = 4.dp)) {
            if (hedefler.isEmpty()) {
                Satir {
                    Text(
                        if (d.ble.taraniyor) s.TARANIYOR else s.CIHAZ_LISTESI_BOS,
                        color = Renk.murekkep2, fontSize = 13.sp, lineHeight = 18.sp,
                    )
                }
            } else {
                hedefler.forEach { h ->
                    Satir {
                        Column(Modifier.weight(1f)) {
                            Text(h.ad, fontFamily = TekAralik, fontSize = 13.5.sp, color = Renk.murekkep)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SinyalSimgesi(sinyalSeviyesi(h.rssi), boyut = 11.dp)
                                Text(
                                    "${h.adres} · ${dbmMetni(h.rssi)}" + if (h.uygun) " · HWS" else "",
                                    fontSize = 11.5.sp, color = Renk.murekkep3,
                                )
                            }
                        }
                        CihazDugmesi(d, h.adres, h.ad, vm)
                    }
                }
            }
        }
        // Son baglanilan cihaz listede yoksa (tarama yapilmadan) dogrudan baglanilabilsin.
        if (d.ble.adres.isNotEmpty() && hedefler.none { it.adres.equals(d.ble.adres, ignoreCase = true) }) {
            Satirlar(Modifier.padding(top = 10.dp)) {
                Satir {
                    Column(Modifier.weight(1f)) {
                        Text(d.ble.ad.ifEmpty { s.SON_CIHAZ }, fontFamily = TekAralik, fontSize = 13.5.sp, color = Renk.murekkep)
                        Text("${d.ble.adres} · ${s.SON_BAGLANILAN}", fontSize = 11.5.sp, color = Renk.murekkep3)
                    }
                    CihazDugmesi(d, d.ble.adres, d.ble.ad, vm)
                }
            }
        }

        // ------------------------------------------------------------ baglanti kararlari
        Satirlar(Modifier.padding(top = 16.dp)) {
            SecimSatiri(s.OTOMATIK_YENIDEN_BAGLAN, d.ayar.otoBaglan) { vm.ayarGuncelle(otoBaglan = it) }
        }
        AciklamaNotu(s.OTOMATIK_YENIDEN_BAGLAN_ACIKLAMA)
        Satirlar(Modifier.padding(top = 8.dp)) {
            SecimSatiri(s.AKIS_BASLAT, d.ayar.akisKendiliginden) { vm.ayarGuncelle(akisKendiliginden = it) }
        }
        AciklamaNotu(s.AKIS_BASLAT_ACIKLAMA)

        // Pencere/arka plan davranisi eylemin yanindadir: aciklama dugmenin dibinde.
        Row(Modifier.padding(top = 18.dp)) {
            Dugme(s.UYGULAMAYI_KAPAT, DugmeTuru.TEHLIKE) { kapatOnayi = true }
        }
        AciklamaNotu(s.UYGULAMAYI_KAPAT_ACIKLAMA, modifier = Modifier.padding(top = 4.dp))
    }

    if (kapatOnayi) {
        AlertDialog(
            onDismissRequest = { kapatOnayi = false },
            containerColor = Renk.yuzey,
            title = { Text(s.KAPATILSIN_MI, color = Renk.murekkep) },
            text = { Text(s.KAPAT_ONAY_METNI, color = Renk.murekkep2) },
            confirmButton = {
                TextButton(onClick = { kapatOnayi = false; uygulamayiKapat() }) { Text(s.KAPAT, color = Renk.kotu) }
            },
            dismissButton = {
                TextButton(onClick = { kapatOnayi = false }) { Text(s.VAZGEC, color = Renk.murekkep2) }
            },
        )
    }
}

/**
 * Bagli baglantinin tek satirlik ozeti: cihaz, cerceve sayisi, son cercevenin
 * yasi, alinan veri. "0 B alindi" gorunuyorsa baglanti kurulmus ama cihaz
 * hicbir sey gondermiyor demektir — teshiste ilk bakilan yer.
 */
private fun baglantiOzeti(d: DurumOzeti, s: Metinler): String? {
    if (d.ble.durum != BagDurum.BAGLI) return null
    val p = mutableListOf<String>()
    if (d.cihazId.isNotEmpty()) p += d.cihazId
    // Cihaz adi cogu firmware'de seri numarasinin aynisi; iki kez yazilmasin.
    if (d.ble.ad.isNotEmpty() && d.ble.ad != d.cihazId) p += d.ble.ad
    if (d.cerceveSay > 0) {
        p += s.CERCEVE_SAYISI(d.cerceveSay)
        if (d.sonYas >= 0) p += s.SON_CERCEVE_YASI(d.sonYas)
    } else {
        p += s.VERI_BEKLENIYOR
    }
    p += s.ALINDI(boyutMetni(d.baytBle))
    return p.joinToString(" · ")
}

@Composable
private fun CihazDugmesi(d: DurumOzeti, adres: String, ad: String, vm: MerkezViewModel) {
    val s = LocalMetinler.current
    val buCihaz = d.ble.adres.equals(adres, ignoreCase = true)
    val bagli = buCihaz && d.ble.durum == BagDurum.BAGLI
    val bekliyor = buCihaz && d.ble.durum == BagDurum.BAGLANIYOR
    Dugme(
        when {
            bagli -> s.BAGLI
            bekliyor -> s.BAGLANIYOR
            else -> s.BAGLAN
        },
        if (bagli || bekliyor) DugmeTuru.NORMAL else DugmeTuru.VURGU,
        kucuk = true,
        etkin = !bagli && !bekliyor,
    ) { vm.bleBaglan(adres, ad) }
}

private fun bluetoothuAc(baglam: Context) {
    runCatching {
        @Suppress("MissingPermission")
        baglam.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
    }
}
