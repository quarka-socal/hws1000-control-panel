package com.quarka.hws1000.ui

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarka.hws1000.DurumOzeti
import com.quarka.hws1000.ble.BagDurum
import com.quarka.hws1000.ui.theme.Renk
import com.quarka.hws1000.ui.theme.TekAralik
import com.quarka.hws1000.ui.theme.TemaKipi

/**
 * Her ekranda duran ust serit (SCD41 TopBar bicimi).
 *
 * Soldan saga: menu dugmesi, etkin rozetler, son olcum saati, secenek dugmesi.
 *  - SOL dugme (uc yatay cizgi) baglanti cekmecesini acar; baglantiyla ilgili
 *    her karar oradadir. Baglanti bir sekme degildir.
 *  - Rozetler ETKIN OLAN HER SEYI gosterir: BLE (bagli yesil, baglaniyor
 *    sari; bagliyken yaninda sinyal cubuklari), olcum kaydi (KAYIT) ve GNSS
 *    kaydi. Hicbir baglanti yoksa tek bir
 *    "baglanti yok" rozeti kalir. Her rozet bir dugmedir: BLE rozeti
 *    cekmeceyi, KAYIT ve GNSS rozetleri kayit ekranini acar. KAYIT ve GNSS
 *    VURGU rengindedir; yesil/sari/kirmizi yalnizca baglantinin durumunu
 *    anlatir, uygulamanin kendi durumunu asla.
 *  - Saat yalnizca gercekten olcum geldiyse yazilir (son cercevenin telefon
 *    saati); "--:--:--" bilgi vermeden yer kaplardi.
 *  - SAG dugme (alt alta uc nokta) tema, dil ve Hakkinda secimlerini acar.
 *
 * Serit TEK kok ogedir (Surface): Scaffold'un ust cubuk yuvasina birden fazla
 * oge konursa hepsi ayni noktaya yerlestirilir ve ayirac cizgisi seridin
 * altina degil ustune duserdi.
 */
@Composable
fun UstSerit(
    d: DurumOzeti,
    temaKodu: String,
    dilKodu: String,
    baglantiyiAc: () -> Unit,
    kaydiAc: () -> Unit,
    temaSec: (String) -> Unit,
    dilSec: (String) -> Unit,
    hakkindaAc: () -> Unit,
) {
    val s = LocalMetinler.current
    Surface(color = Renk.yuzey, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                IconButton(onClick = baglantiyiAc, modifier = Modifier.semantics { contentDescription = s.MENU }) {
                    MenuSimgesi(Renk.murekkep2)
                }
                // Dar ekranda uc rozet saate ve dugmelere yer birakmayabilir;
                // rozet sirasi kendi icinde yatay kayar, hicbir sey kirpilmaz.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 2.dp),
                ) {
                    if (d.ble.durum != BagDurum.KOPUK) {
                        val sinyal = d.ble.sinyal
                        Rozet(
                            "BLE", d.ble.durum,
                            sonEk = if (d.ble.durum == BagDurum.BAGLI) {
                                { SinyalSimgesi(sinyal?.let { sinyalSeviyesi(it) }, boyut = 12.dp) }
                            } else null,
                            tikla = baglantiyiAc,
                        )
                    } else {
                        Rozet(s.BAGLANTI_YOK, BagDurum.KOPUK, tikla = baglantiyiAc)
                    }
                    if (d.kayit.acik) {
                        Rozet(s.KAYIT_ROZETI, BagDurum.BAGLI, ton = Renk.vurgu, tikla = kaydiAc)
                    }
                    if (d.gnss.acik) {
                        Rozet("GNSS", BagDurum.BAGLI, ton = Renk.vurgu, soluk = !d.gnss.konumVar, tikla = kaydiAc)
                    }
                }
                d.son?.let { o ->
                    Text(
                        o.saat,
                        fontFamily = TekAralik,
                        fontSize = 12.sp,
                        color = Renk.murekkep3,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                }
                SecenekMenusu(temaKodu, dilKodu, temaSec, dilSec, hakkindaAc)
            }
            HorizontalDivider(color = Renk.cizgi)
        }
    }
}

/**
 * Sag ustteki secenek menusu: tema, dil ve Hakkinda. Ucu de arayuzun
 * kendisiyle ilgilidir ve olcume dokunmaz; baglantiyla ilgili her sey sol
 * cekmecededir, ayni ayar iki yerde durmaz. Etkin secimin onunde onay isareti
 * vardir. Menu zemini uygulamanin temasindan gelir.
 */
@Composable
private fun SecenekMenusu(
    temaKodu: String,
    dilKodu: String,
    temaSec: (String) -> Unit,
    dilSec: (String) -> Unit,
    hakkindaAc: () -> Unit,
) {
    var acik by remember { mutableStateOf(false) }
    val s = LocalMetinler.current
    val tema = TemaKipi.of(temaKodu)
    Box {
        IconButton(onClick = { acik = true }, modifier = Modifier.semantics { contentDescription = s.SECENEKLER }) {
            SecenekSimgesi(Renk.murekkep2)
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }, modifier = Modifier.width(232.dp)) {
            MenuBasligi(s.TEMA)
            TemaKipi.entries.forEach { k ->
                MenuSecenegi(if (k == TemaKipi.ACIK) s.TEMA_ACIK else s.TEMA_KOYU, k == tema) {
                    temaSec(k.kod)
                    acik = false
                }
            }
            HorizontalDivider(color = Renk.cizgi, modifier = Modifier.padding(vertical = 4.dp))
            MenuBasligi(s.DIL)
            DIL_SECENEKLERI.forEach { (kod, ad) ->
                MenuSecenegi(ad, kod == dilKodu) {
                    dilSec(kod)
                    acik = false
                }
            }
            HorizontalDivider(color = Renk.cizgi, modifier = Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = { Text(s.HAKKINDA, color = Renk.murekkep) },
                leadingIcon = { Spacer(Modifier.size(16.dp)) },
                onClick = {
                    acik = false
                    hakkindaAc()
                },
            )
        }
    }
}

@Composable
private fun MenuBasligi(metin: String) {
    Baslik(metin, Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp))
}

@Composable
private fun MenuSecenegi(metin: String, secili: Boolean, tikla: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                metin,
                fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal,
                color = if (secili) Renk.vurgu else Renk.murekkep,
            )
        },
        leadingIcon = { if (secili) OnaySimgesi(Renk.vurgu) else Spacer(Modifier.size(16.dp)) },
        onClick = tikla,
    )
}

/**
 * Hakkinda penceresi: gelistirici, surum, uyumlu cihaz yazilimi ve lisans.
 * Surum elle yazilmaz, paket yoneticisinden okunur: derlemede degistiginde
 * burada da kendiliginden dogru gorunur.
 */
@Composable
fun HakkindaPenceresi(kapat: () -> Unit) {
    val s = LocalMetinler.current
    val baglam = LocalContext.current
    val surum = remember(baglam) { uygulamaSurumu(baglam) }
    AlertDialog(
        onDismissRequest = kapat,
        containerColor = Renk.yuzey,
        confirmButton = { TextButton(onClick = kapat) { Text(s.TAMAM, color = Renk.vurgu) } },
        title = { Text(s.HAKKINDA, color = Renk.murekkep) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                HakkindaSatiri(s.GELISTIRICI, GELISTIRICI_ADI)
                HakkindaSatiri(s.SURUM, surum)
                HakkindaSatiri(s.CIHAZ_YAZILIMI, CIHAZ_YAZILIMI_SURUMU)
                HakkindaSatiri(s.LISANS, "MIT")
                HorizontalDivider(color = Renk.cizgi)
                Text(s.LISANS_OZETI, color = Renk.murekkep2, fontSize = 12.5.sp, lineHeight = 18.sp)
                Text(
                    "${s.TELIF} © $TELIF_YILI $GELISTIRICI_ADI",
                    fontFamily = TekAralik,
                    fontSize = 12.sp,
                    color = Renk.murekkep3,
                )
            }
        },
    )
}

/** Hakkinda penceresinde tek satir: solda alan adi, saginda degeri. */
@Composable
private fun HakkindaSatiri(ad: String, deger: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(ad, color = Renk.murekkep3, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Text(deger, color = Renk.murekkep, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun uygulamaSurumu(baglam: Context): String = runCatching {
    val bilgi = baglam.packageManager.getPackageInfo(baglam.packageName, 0)
    "${bilgi.versionName} (${bilgi.longVersionCode})"
}.getOrElse { "—" }
