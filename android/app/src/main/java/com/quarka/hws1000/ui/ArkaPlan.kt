package com.quarka.hws1000.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.quarka.hws1000.ui.theme.Renk

/*
 * Arka planda kesintisiz kayit icin telefon tarafi.
 *
 * Bazi ureticilerin sistemleri (ornegin Honor/MagicOS) Android'in pil
 * optimizasyonundan bagimsiz KENDI guc yoneticisini calistirir: telefon uzun
 * sure kullanilmayinca uygulamanin surecini tumden oldurebilir (SCD41
 * uygulamasinda Honor 400'de gece boyu yasandi). On plan servisi ve pil
 * istisnasi gerekli ama yeterli degil; ureticinin "uygulama baslatma" benzeri
 * listesinde elle izin verilmesi gerekir. Bu ayarlar programla acilamaz:
 * ekranda adim adim anlatilir (uygulama her marka telefonda calisir; rehber
 * ornek olarak Honor/MagicOS'taki ayarlari verir) ve ilgili sayfaya gidilir.
 */

fun pilMuafMi(baglam: Context): Boolean =
    baglam.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(baglam.packageName) ?: true

/** Sistem penceresiyle pil optimizasyonu istisnasi istenir; olmazsa liste ekrani acilir. */
@SuppressLint("BatteryLife")
fun pilMuafiyetiIste(baglam: Context) {
    val istek = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        ("package:" + baglam.packageName).toUri()
    )
    if (runCatching { baglam.startActivity(istek) }.isFailure) {
        runCatching { baglam.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
}

fun uygulamaBilgisiniAc(baglam: Context) {
    runCatching {
        baglam.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", baglam.packageName, null))
        )
    }
}

/** Honor/MagicOS "uygulama baslatma" ekrani; bulunamazsa uygulama bilgisi acilir. */
fun uygulamaBaslatmaAyariniAc(baglam: Context) {
    val adaylar = listOf(
        "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
    )
    for ((paket, sinif) in adaylar) {
        if (runCatching { baglam.startActivity(Intent().setClassName(paket, sinif)) }.isSuccess) return
    }
    uygulamaBilgisiniAc(baglam)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArkaPlanRehberi(kapat: () -> Unit) {
    val baglam = LocalContext.current
    val s = LocalMetinler.current
    AlertDialog(
        onDismissRequest = kapat,
        containerColor = Renk.yuzey,
        title = { Text(s.REHBER_BASLIK, fontSize = 17.sp, color = Renk.murekkep) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(s.REHBER_GIRIS, color = Renk.murekkep2, fontSize = 13.sp, lineHeight = 18.sp)
                Adim(s.ADIM1_BASLIK, s.ADIM1) {
                    Dugme(s.UYGULAMA_BASLATMA_AC, kucuk = true) { uygulamaBaslatmaAyariniAc(baglam) }
                }
                Adim(s.ADIM2_BASLIK, s.ADIM2(pilMuafMi(baglam))) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Dugme(s.MUAFIYET_ISTE, DugmeTuru.VURGU, kucuk = true) { pilMuafiyetiIste(baglam) }
                        Dugme(s.UYGULAMA_BILGISI, kucuk = true) { uygulamaBilgisiniAc(baglam) }
                    }
                }
                Adim(s.ADIM3_BASLIK, s.ADIM3)
                Adim(s.ADIM4_BASLIK, s.ADIM4)
                Text(s.REHBER_DENEME, color = Renk.murekkep3, fontSize = 12.sp, lineHeight = 17.sp)
            }
        },
        confirmButton = { TextButton(onClick = kapat) { Text(s.TAMAM, color = Renk.vurgu) } },
    )
}

@Composable
private fun Adim(baslik: String, metin: String, dugmeler: (@Composable () -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(baslik, color = Renk.murekkep, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(metin, color = Renk.murekkep2, fontSize = 13.sp, lineHeight = 18.sp)
        dugmeler?.invoke()
    }
}
