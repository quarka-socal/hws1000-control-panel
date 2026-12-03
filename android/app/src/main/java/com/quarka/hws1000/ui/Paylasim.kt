package com.quarka.hws1000.ui

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.quarka.hws1000.DisaTur
import com.quarka.hws1000.MerkezViewModel
import com.quarka.hws1000.ui.theme.Renk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** ACTION_CREATE_DOCUMENT: girdi (dosya adi, MIME turu). */
class BelgeOlustur : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.second)
            .putExtra(Intent.EXTRA_TITLE, input.first)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}

/**
 * Disa aktarma: dosya hazirlanir (GPX/GeoJSON uretilir, acik kayit once
 * diske bosaltilir), sonra Android'in paylasma penceresi (ACTION_SEND) ya da
 * "farkli kaydet" (ACTION_CREATE_DOCUMENT) acilir. Konum verisi telefondan
 * yalnizca kullanici bir hedef secerse cikar.
 */
class DisaAktarici(
    private val baglam: Context,
    private val vm: MerkezViewModel,
    private val kapsam: CoroutineScope,
    private val bildir: (String) -> Unit,
    /** Etkin dilin metinleri (dil degisirse yenisi okunur). */
    private val metinler: () -> Metinler,
    private val kaydetBaslat: (File, DisaTur) -> Unit,
) {
    fun paylas(ad: String, tur: DisaTur) {
        kapsam.launch {
            vm.disaDosyasi(ad, tur)
                .onSuccess { dosyaPaylas(baglam, it, tur.mime, metinler().PAYLAS_BASLIK(it.name)) }
                .onFailure { hata(it) }
        }
    }

    fun kaydet(ad: String, tur: DisaTur) {
        kapsam.launch {
            vm.disaDosyasi(ad, tur)
                .onSuccess { kaydetBaslat(it, tur) }
                .onFailure { hata(it) }
        }
    }

    private fun hata(e: Throwable) {
        val s = metinler()
        val neden = e.message
        bildir(if (neden == null) s.HAZIRLANAMADI else "${s.HAZIRLANAMADI}: ${s.izHataMetni(neden)}")
    }
}

@Composable
fun rememberDisaAktarici(vm: MerkezViewModel, bildir: (String) -> Unit): DisaAktarici {
    val baglam = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val metinler by rememberUpdatedState(LocalMetinler.current)
    var bekleyen by remember { mutableStateOf<File?>(null) }
    val belge = rememberLauncherForActivityResult(BelgeOlustur()) { uri ->
        val dosya = bekleyen
        bekleyen = null
        if (uri == null || dosya == null) return@rememberLauncherForActivityResult
        kapsam.launch {
            val tamam = withContext(Dispatchers.IO) {
                runCatching {
                    val akis = checkNotNull(baglam.contentResolver.openOutputStream(uri))
                    akis.use { out -> dosya.inputStream().use { it.copyTo(out) } }
                }.isSuccess
            }
            bildir(if (tamam) metinler.KAYDEDILDI(dosya.name) else metinler.KAYDEDILEMEDI(dosya.name))
        }
    }
    return remember(vm) {
        DisaAktarici(baglam, vm, kapsam, bildir, { metinler }) { dosya, tur ->
            bekleyen = dosya
            runCatching { belge.launch(dosya.name to tur.mime) }
                .onFailure { bildir(metinler.KAYDETME_EKRANI_ACILAMADI) }
        }
    }
}

fun dosyaPaylas(baglam: Context, dosya: File, mime: String, baslik: String) {
    val uri = FileProvider.getUriForFile(baglam, baglam.packageName + ".dosyalar", dosya)
    val gonder = Intent(Intent.ACTION_SEND)
        .setType(mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, dosya.name)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    gonder.clipData = ClipData.newRawUri(dosya.name, uri)
    runCatching { baglam.startActivity(Intent.createChooser(gonder, baslik)) }
}

/** Dokununca "Paylaş / Farklı kaydet" menusu acilan dugme. */
@Composable
fun DisaDugmesi(etiket: String, ad: String, tur: DisaTur, disa: DisaAktarici, vurgulu: Boolean = false) {
    var acik by remember { mutableStateOf(false) }
    val s = LocalMetinler.current
    Box {
        Dugme(etiket, if (vurgulu) DugmeTuru.VURGU else DugmeTuru.NORMAL, kucuk = true) { acik = true }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }, containerColor = Renk.yuzey2) {
            DropdownMenuItem(text = { Text(s.PAYLAS, color = Renk.murekkep) }, onClick = { acik = false; disa.paylas(ad, tur) })
            DropdownMenuItem(text = { Text(s.FARKLI_KAYDET, color = Renk.murekkep) }, onClick = { acik = false; disa.kaydet(ad, tur) })
        }
    }
}
