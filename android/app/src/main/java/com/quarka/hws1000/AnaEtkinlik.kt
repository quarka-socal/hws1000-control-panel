package com.quarka.hws1000

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.quarka.hws1000.ui.AnaEkran
import com.quarka.hws1000.ui.theme.HwsTema
import com.quarka.hws1000.ui.theme.TemaKipi

class AnaEtkinlik : ComponentActivity() {

    /**
     * Pencere zemini Compose ilk kareyi cizene kadar gorunur. Kullanici acik
     * temayi sectiyse pencere de acik boyanmalidir; yoksa her acilista kisa bir
     * koyu parlama olurdu. Bu yuzden values-night kullanilmaz: tercih
     * super.onCreate'ten ONCE okunur ve pencere bicimi buna gore secilir.
     */
    private fun koyuMu(): Boolean = TemaKipi.of(Tercihler.al(this).tema.value) == TemaKipi.KOYU

    override fun onCreate(savedInstanceState: Bundle?) {
        val koyu = koyuMu()
        if (!koyu) setTheme(R.style.Tema_HWS1000_Acik)
        super.onCreate(savedInstanceState)
        cubuklariAyarla(koyu)
        setContent {
            // Arayuz semasi ve sistem cubugu simgeleri AYNI karardan beslenir;
            // yoksa acik temada durum cubugu simgeleri okunmaz kalirdi.
            val temaKodu by Tercihler.al(this).tema.collectAsState()
            val koyuTema = TemaKipi.of(temaKodu) == TemaKipi.KOYU
            LaunchedEffect(koyuTema) {
                cubuklariAyarla(koyuTema)
                acilisEkraniniAyarla(koyuTema)
            }
            HwsTema(koyu = koyuTema) { AnaEkran() }
        }
    }

    /** Kenardan kenara cizim; cubuklar saydamdir, simge rengi temaya gore secilir. */
    private fun cubuklariAyarla(koyu: Boolean) {
        val saydam = Color.TRANSPARENT
        if (koyu) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(saydam),
                navigationBarStyle = SystemBarStyle.dark(saydam),
            )
        } else {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(saydam, saydam),
                navigationBarStyle = SystemBarStyle.light(saydam, saydam),
            )
        }
    }

    /**
     * Android 13+: sistemin acilis ekrani (soguk baslangicta uygulama hic
     * cizmeden once gorunen ekran) manifestteki koyu temayi degil kullanicinin
     * secimini kullansin. Sistem secimi BIR SONRAKI acilis icin saklar; bu
     * yuzden tema her degistiginde ve her acilista yeniden bildirilir.
     * Cagri ilk kareden sonra yapilir: onCreate icinde etkinlik sistemde henuz
     * kayitli olmadigindan cagri sessizce yok sayiliyor (emulatorde olculdu).
     */
    private fun acilisEkraniniAyarla(koyu: Boolean) {
        if (Build.VERSION.SDK_INT < 33) return
        runCatching {
            splashScreen.setSplashScreenTheme(if (koyu) R.style.Tema_HWS1000 else R.style.Tema_HWS1000_Acik)
        }
    }

    /** Ayarlardan donuldugunde (pil istisnasi, izin, Bluetooth) durum tazelenir. */
    override fun onResume() {
        super.onResume()
        Merkez.al(this).onPlanaGeldi()
    }
}
