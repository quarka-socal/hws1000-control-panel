package com.quarka.hws1000.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.DisaTur
import com.quarka.hws1000.DurumOzeti
import com.quarka.hws1000.MerkezViewModel
import com.quarka.hws1000.kayit.OturumDosyasi
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Kayit (PC: kayitSayfasi). Iki bagimsiz kayit: olcum (tum alanlar) ve GNSS
 * (saniyede bir, yalnizca gercek fix). Ikisi ayni anda acik olabilir. Ust
 * seritteki KAYIT ve GNSS rozetleri buraya getirir. Her bolumun aciklamasi
 * kendi "Aciklama" notunun arkasindadir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KayitEkrani(
    d: DurumOzeti,
    vm: MerkezViewModel,
    disa: DisaAktarici,
    izAc: (String) -> Unit,
    bildir: (String) -> Unit,
) {
    val s = LocalMetinler.current
    val baglam = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val oturumlar by vm.oturumlar.collectAsState()
    val onPlan by vm.onPlanSurum.collectAsState()
    // Pil istisnasi sistem ayarlarindan verilebilir: uygulama one gelince yeniden okunur.
    val pilMuaf = remember(onPlan) { pilMuafMi(baglam) }
    var rehber by rememberSaveable { mutableStateOf(false) }

    // Dosya listesi ve boyutlari yalnizca ekran gorunurken tazelenir.
    val yasam = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        yasam.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.oturumlariYukle()
                delay(5_000)
            }
        }
    }
    LaunchedEffect(d.kayit.acik, d.gnss.acik) { vm.oturumlariYukle() }

    fun baslat(islem: suspend () -> Boolean) {
        kapsam.launch {
            if (islem()) {
                vm.oturumlariYukle()
                // Kayit arka planda surecek: pil istisnasi yoksa simdi istenir.
                if (!pilMuafMi(baglam)) pilMuafiyetiIste(baglam)
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        if (!pilMuaf) {
            Uyari(s.PIL_UYARISI) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dugme(s.MUAFIYET_ISTE, DugmeTuru.VURGU, kucuk = true) { pilMuafiyetiIste(baglam) }
                    Dugme(s.ARKA_PLAN_AYARLARI, kucuk = true) { rehber = true }
                }
            }
        }

        // ------------------------------------------------------------ olcum kaydi
        Baslik(s.OLCUM_KAYDI, Modifier.padding(top = 2.dp, bottom = 8.dp))
        Satirlar {
            Satir {
                Text(
                    if (d.kayit.acik) s.KAYIT_SURUYOR(d.kayit.ad) else s.KAYIT_KAPALI,
                    color = Renk.murekkep2, fontSize = 13.5.sp, modifier = Modifier.weight(1f),
                )
                if (d.kayit.acik) {
                    Dugme(s.DURDUR, DugmeTuru.TEHLIKE, kucuk = true) {
                        kapsam.launch { vm.kayitDurdur(); vm.oturumlariYukle() }
                    }
                } else {
                    Dugme(s.BASLAT, DugmeTuru.VURGU, kucuk = true) { baslat { vm.kayitBaslat() } }
                }
            }
            if (d.kayit.acik) {
                BilgiSatiri(s.YAZILAN_OLCUM_SATIRI, d.kayit.satir.toString())
                BilgiSatiri(s.HAM_KAYIT_SATIRI, d.kayit.hamSatir.toString())
            }
            if (d.kayit.hata.isNotEmpty()) BilgiSatiri(s.HATA, s.kayitHataMetni(d.kayit.hata))
            Satir {
                Text(s.KAYIT_ARALIGI, color = Renk.murekkep2, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                SayiGirisi(d.ayar.kayitAraligi, enAz = 0) { v ->
                    vm.ayarGuncelle(kayitAraligi = v)
                    bildir(s.KAYIT_ARALIGI_GUNCELLENDI)
                }
            }
        }
        AciklamaNotu(s.OLCUM_KAYDI_ACIKLAMA, modifier = Modifier.padding(top = 4.dp))

        // ------------------------------------------------------------ GNSS kaydi
        Baslik(s.GNSS_KAYDI)
        Satirlar {
            Satir {
                Text(
                    if (d.gnss.acik) s.GNSS_SURUYOR(d.gnss.ad) else s.GNSS_KAPALI,
                    color = Renk.murekkep2, fontSize = 13.5.sp, modifier = Modifier.weight(1f),
                )
                if (d.gnss.acik) {
                    Dugme(s.DURDUR, DugmeTuru.TEHLIKE, kucuk = true) {
                        kapsam.launch { vm.gnssDurdur(); vm.oturumlariYukle() }
                    }
                } else {
                    Dugme(s.BASLAT, DugmeTuru.VURGU, kucuk = true) { baslat { vm.gnssBaslat() } }
                }
            }
            if (d.gnss.acik) {
                BilgiSatiri(s.YAZILAN_FIX_SATIRI, d.gnss.satir.toString())
                BilgiSatiri(
                    s.KONUM_BOSLUGU,
                    if (d.gnss.bosluk > 0) s.BOSLUK_OZETI(d.gnss.bosluk, Math.round(d.gnss.enUzunBosluk)) else s.YOK,
                )
            }
            BilgiSatiri(
                s.CIHAZIN_KONUMU,
                when {
                    d.gnss.konumVar -> d.gnss.sonKonum
                    d.gnss.konumsuzSn > 0 -> s.KONUM_GELMIYOR_SURE(d.gnss.konumsuzSn)
                    else -> s.KONUM_GELMIYOR
                },
            )
            BilgiSatiri(
                s.CIHAZIN_EK_ALANLARI,
                if (d.ek.isNotEmpty()) d.ek.joinToString(", ") { it.anahtar } + " (${s.KAYDEDILIYOR})" else s.CIHAZ_GONDERMIYOR,
            )
            if (d.gnss.hata.isNotEmpty()) BilgiSatiri(s.HATA, s.kayitHataMetni(d.gnss.hata))
        }
        if (!d.gnss.konumVar) {
            Uyari(s.KONUM_YOK_UYARISI, Modifier.padding(top = 10.dp))
        }
        AciklamaNotu(s.GNSS_ACIKLAMA(d.ayar.gondermeAraligi), modifier = Modifier.padding(top = 4.dp))

        // ------------------------------------------------------------ arka plan
        Baslik(s.ARKA_PLAN)
        Satirlar {
            SecimSatiri(s.BOOT_SURDUR, d.ayar.bootSurdur) { vm.ayarGuncelle(bootSurdur = it) }
            BilgiSatiri(s.PIL_OPTIMIZASYONU, if (pilMuaf) s.PIL_MUAF else s.PIL_ACIK)
            Satir(Modifier.clickable(role = Role.Button) { rehber = true }) {
                Text(s.ARKA_PLAN_AYARLARI, color = Renk.murekkep2, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                Text("›", color = Renk.murekkep3, fontSize = 20.sp)
            }
        }
        AciklamaNotu(s.ARKA_PLAN_ACIKLAMA, modifier = Modifier.padding(top = 4.dp))

        // ------------------------------------------------------------ oturum dosyalari
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp)) {
            Baslik(s.OTURUM_DOSYALARI, Modifier.weight(1f).padding(top = 10.dp))
            Dugme(s.LISTEYI_TAZELE, kucuk = true) { vm.oturumlariYukle() }
        }
        Satirlar {
            if (oturumlar.isEmpty()) {
                Satir { Text(s.KAYIT_DOSYASI_YOK, color = Renk.murekkep2, fontSize = 13.5.sp) }
            } else {
                oturumlar.forEach { o -> OturumSatiri(o, disa, izAc) }
            }
        }
        AciklamaNotu(s.DOSYALAR_ACIKLAMA(baglam.packageName), modifier = Modifier.padding(top = 4.dp))
    }
    if (rehber) ArkaPlanRehberi { rehber = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OturumSatiri(o: OturumDosyasi, disa: DisaAktarici, izAc: (String) -> Unit) {
    val s = LocalMetinler.current
    val cizgi = Renk.cizgi
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawLine(cizgi, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(horizontal = 13.dp, vertical = 10.dp),
    ) {
        Text(o.ad, fontFamily = TekAralik, fontSize = 13.sp, color = Renk.murekkep)
        Text(
            (if (o.ad.startsWith("gnss_")) s.GNSS_IZI + " · " else "") + o.tarih + " · " + boyutMetni(o.boyut),
            fontSize = 11.5.sp, color = Renk.murekkep3,
        )
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DisaDugmesi("CSV", o.ad, DisaTur.CSV, disa)
            if (o.ham.isNotEmpty()) DisaDugmesi(s.HAM, o.ham, DisaTur.HAM, disa)
            // Hem gnss_ dosyalarinda hem olcum kaydinda konum kolonu vardir.
            Dugme(s.IZ, DugmeTuru.VURGU, kucuk = true) { izAc(o.ad) }
            DisaDugmesi("GPX", o.ad, DisaTur.GPX, disa)
            DisaDugmesi("GeoJSON", o.ad, DisaTur.GEOJSON, disa)
        }
    }
}
