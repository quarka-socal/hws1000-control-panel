package com.quarka.hws1000.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quarka.hws1000.MerkezViewModel
import com.quarka.hws1000.ble.BagDurum
import com.quarka.hws1000.iz.IzCevap
import com.quarka.hws1000.ui.theme.Renk
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private fun istenecekIzinler(): Array<String> = buildList {
    add(Manifest.permission.BLUETOOTH_SCAN)
    add(Manifest.permission.BLUETOOTH_CONNECT)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

private fun izinVar(baglam: Context, izin: String) =
    ContextCompat.checkSelfPermission(baglam, izin) == PackageManager.PERMISSION_GRANTED

private fun bleIzinleriVar(baglam: Context) =
    izinVar(baglam, Manifest.permission.BLUETOOTH_SCAN) && izinVar(baglam, Manifest.permission.BLUETOOTH_CONNECT)

/** Alt sekmeler. Kayit sekmesinin sirasi KAYIT rozetinin hedefidir. */
private const val SEKME_KAYIT = 2

/**
 * Kok ekran (SCD41 MainActivity/AppRoot kurgusu). Dil burada saglanir; tema
 * AnaEtkinlik'te cozulur.
 */
@Composable
fun AnaEkran(vm: MerkezViewModel = viewModel()) {
    val dilKodu by vm.tercih.dil.collectAsState()
    val temaKodu by vm.tercih.tema.collectAsState()
    CompositionLocalProvider(
        LocalMetinler provides metinler(dilKodu),
        LocalDilYereli provides Locale.forLanguageTag(dilKodu),
    ) {
        Kabuk(vm, dilKodu, temaKodu)
    }
}

/**
 * Ust serit + alt sekmeler (Panel / Grafik / Kayit / Terminal). Baglanti bir
 * sekme degil, SOL USTTEKI menu dugmesiyle acilan cekmecedir; baglanti
 * koptugunda kendiliginden acilir, kurulunca kapanir. Tema, dil ve Hakkinda
 * SAG USTTEKI secenek menusundedir. GNSS izi Kayit'taki "Iz" dugmesiyle acilir.
 */
@Composable
private fun Kabuk(vm: MerkezViewModel, dilKodu: String, temaKodu: String) {
    val s = LocalMetinler.current
    val d by vm.durum.collectAsState()
    val onPlan by vm.onPlanSurum.collectAsState()
    val baglam = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val bildirim = remember { SnackbarHostState() }
    val bildir: (String) -> Unit = { m ->
        kapsam.launch {
            bildirim.currentSnackbarData?.dismiss()
            bildirim.showSnackbar(m)
        }
    }
    val disa = rememberDisaAktarici(vm, bildir)

    var sekme by rememberSaveable { mutableIntStateOf(0) }
    var iz by remember { mutableStateOf<IzCevap?>(null) }
    var hakkinda by rememberSaveable { mutableStateOf(false) }

    // Izin sistem ayarlarindan da verilebilir: uygulama her one geldiginde
    // (onPlan) durum yeniden okunur, yoksa uyari ekranda bayat kalirdi.
    var izinSurum by remember { mutableIntStateOf(0) }
    var izinReddedildi by rememberSaveable { mutableStateOf(false) }
    val izinler = remember(onPlan, izinSurum) { bleIzinleriVar(baglam) }
    val izinIstegi = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        izinSurum++
        if (bleIzinleriVar(baglam)) {
            izinReddedildi = false
            vm.merkez.onPlanaGeldi()
        } else {
            izinReddedildi = true
            bildir(s.IZIN_YOK_BILDIRIM)
        }
    }
    // Izinler acilista BIR KEZ istenir: ekran dondurmede yeniden sorulmaz (reddedildiyse
    // cekmecedeki uyari "Izin Ver" ve "Uygulama ayarlari" ile yeniden ister).
    var izinSoruldu by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!izinSoruldu && istenecekIzinler().any { !izinVar(baglam, it) }) {
            izinSoruldu = true
            izinIstegi.launch(istenecekIzinler())
        }
    }

    // Sinyal gostergesi: bagliyken ve uygulama EKRANDAYKEN iki saniyede bir
    // okunur. Arka planda (ekran kapali) yalnizca 10 sn'lik baglanti yoklamasi
    // okur; boylece pil harcanmaz.
    val yasam = LocalLifecycleOwner.current
    val bleBagli = d.ble.durum == BagDurum.BAGLI
    LaunchedEffect(bleBagli) {
        if (!bleBagli) return@LaunchedEffect
        yasam.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.sinyalOku()
                delay(2_000)
            }
        }
    }

    // Cekmece: baglanti yokken acik baslar; baglanti KOPTUGUNDA kendiliginden
    // acilir, kurulunca kapanir. Basarisiz bir yeniden baglanma denemesi
    // (baglaniyor -> kopuk) cekmeceyi yeniden acmaz: kullanici kapattiysa her
    // denemede ekrana gelmesin. Islenen son durum ekran dondurmede korunur.
    val cekmece = rememberDrawerState(if (d.ble.durum == BagDurum.BAGLI) DrawerValue.Closed else DrawerValue.Open)
    var islenenDurum by rememberSaveable { mutableStateOf<BagDurum?>(null) }
    LaunchedEffect(d.ble.durum) {
        val onceki = islenenDurum
        val yeni = d.ble.durum
        if (onceki == yeni) return@LaunchedEffect
        islenenDurum = yeni
        when {
            yeni == BagDurum.BAGLI -> cekmece.close()
            yeni == BagDurum.KOPUK && (onceki == null || onceki == BagDurum.BAGLI) -> cekmece.open()
        }
    }

    ModalNavigationDrawer(
        drawerState = cekmece,
        gesturesEnabled = iz == null || cekmece.isOpen,
        drawerContent = {
            ModalDrawerSheet(drawerState = cekmece) {
                BaglantiCekmecesi(
                    d, vm,
                    izinVar = izinler,
                    izinReddedildi = izinReddedildi,
                    izinIste = { izinIstegi.launch(istenecekIzinler()) },
                    uygulamayiKapat = {
                        kapsam.launch {
                            vm.hepsiniDurdur()
                            (baglam as? Activity)?.finishAndRemoveTask()
                        }
                    },
                )
            }
        },
    ) {
        Box(Modifier.fillMaxSize().background(Renk.zemin)) {
            Scaffold(
                containerColor = Renk.zemin,
                topBar = {
                    UstSerit(
                        d, temaKodu, dilKodu,
                        baglantiyiAc = { kapsam.launch { cekmece.open() } },
                        kaydiAc = { sekme = SEKME_KAYIT },
                        temaSec = { vm.tercih.temaSec(it) },
                        dilSec = { vm.tercih.dilSec(it) },
                        hakkindaAc = { hakkinda = true },
                    )
                },
                bottomBar = { SekmeCubugu(sekme) { sekme = it } },
                snackbarHost = { SnackbarHost(bildirim) },
            ) { ic ->
                Box(
                    Modifier
                        .padding(ic)
                        .consumeWindowInsets(ic)
                        .imePadding()
                        .fillMaxSize(),
                ) {
                    when (sekme) {
                        0 -> PanelEkrani(
                            d,
                            akisiBaslat = {
                                kapsam.launch {
                                    val tamam = vm.komut("AT+AutoSend=${d.ayar.etkinGondermeAraligi}")
                                    bildir(if (tamam) s.KOMUT_GONDERILDI else s.KOMUT_GONDERILEMEDI)
                                }
                            },
                            baglantiyiAc = { kapsam.launch { cekmece.open() } },
                        )
                        1 -> GrafikEkrani(d, vm)
                        SEKME_KAYIT -> KayitEkrani(
                            d, vm, disa,
                            izAc = { ad ->
                                kapsam.launch {
                                    bildir(s.IZ_OKUNUYOR)
                                    vm.izAc(ad)
                                        .onSuccess {
                                            bildirim.currentSnackbarData?.dismiss()
                                            iz = it
                                        }
                                        .onFailure { e ->
                                            val neden = e.message
                                            bildir(if (neden == null) s.IZ_OKUNAMADI else "${s.IZ_OKUNAMADI}: ${s.izHataMetni(neden)}")
                                        }
                                }
                            },
                            bildir = bildir,
                        )
                        else -> TerminalEkrani(d, vm, bildir)
                    }
                }
            }

            iz?.let { acik -> IzEkrani(acik, disa) { iz = null } }
        }
    }

    if (hakkinda) HakkindaPenceresi { hakkinda = false }
}

/**
 * Alt sekme cubugu. Cubuk ve ustundeki ayirac tek kok ogenin (Column)
 * icindedir: Scaffold yuvasina iki kardes oge konursa ust uste dusuyordu.
 */
@Composable
private fun SekmeCubugu(secili: Int, sec: (Int) -> Unit) {
    val s = LocalMetinler.current
    val adlar = listOf(s.PANEL, s.GRAFIK, s.KAYIT, s.TERMINAL)
    Column {
        HorizontalDivider(color = Renk.cizgi)
        NavigationBar(containerColor = Renk.yuzey, tonalElevation = 0.dp) {
            adlar.forEachIndexed { i, ad ->
                val etkin = i == secili
                val renk: Color = if (etkin) Renk.vurgu else Renk.murekkep3
                NavigationBarItem(
                    selected = etkin,
                    onClick = { sec(i) },
                    icon = {
                        when (i) {
                            0 -> PanelSimgesi(renk)
                            1 -> GrafikSimgesi(renk, boyut = 22.dp)
                            SEKME_KAYIT -> KayitSimgesi(renk)
                            else -> TerminalSimgesi(renk)
                        }
                    },
                    label = { Text(ad, maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Renk.vurgu,
                        selectedTextColor = Renk.vurgu,
                        indicatorColor = Renk.vurguKap,
                        unselectedIconColor = Renk.murekkep3,
                        unselectedTextColor = Renk.murekkep3,
                    ),
                )
            }
        }
    }
}
