import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Imzalama bilgileri depoya girmesin diye keystore.properties'ten okunur.
// Dosya yoksa release bu makinenin debug anahtariyla imzalanir: telefondaki
// onceki (debug imzali) kurulumun uzerine veri kaybetmeden kurulur. Baska bir
// anahtara gecmek telefonda bir kez kaldirmayi (ve kayitlarin kopyalanmasini)
// gerektirir.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.quarka.hws1000"
    // Derleme bu makinede kurulu tek platformla (36.1) yapilir; davranis
    // hedefi Android 15'tir (targetSdk 35).
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.quarka.hws1000"
        // Android 12: yeni BLE izin modeli (BLUETOOTH_SCAN/CONNECT,
        // neverForLocation). Daha eski surumlerin konum izni yollari hic
        // gerekmez. Yalnizca Android 15 istenirse burasi 35 yapilir.
        minSdk = 31
        targetSdk = 35
        // 1.3: arayuz SCD41 bicimine getirildi (ARAYUZ_YONERGESI): acik/koyu
        //      tema, Turkce/Ingilizce (varsayilan Ingilizce, kisayol adi "HWS1000
        //      Control Panel"), sol ustte baglanti cekmecesi, sag ustte tema/dil/
        //      Hakkinda menusu, dokununca acilan aciklamalar; grafikte ince cizgi,
        //      kopuklukta bolunen cizgi ve taranan "veri yok" sureleri.
        // 1.4: BLE baglantisinda sinyal gucu (cubuklar, dBm ve kabaca uzaklik)
        //      gosterilir; son gozden gecirmede ekran kapaliyken bosuna calisan
        //      donguler durduruldu ve izinler ekran dondurmede yeniden sorulmuyor.
        // 1.5: cihaz WiFi kapaliyken olcum gondermedigi icin (FW 1.40, olculdu)
        //      "olcum gelmiyor" uyarisi bu nedeni soyler; cihaz WiFi'nin
        //      kapatildigini bildirince uyari hemen ve kesin dille cikar.
        // 1.6: arka plan ayarlari markadan bagimsiz anlatilir; Honor/MagicOS
        //      yalnizca ornek olarak gecer (uygulama her marka telefonda calisir).
        versionCode = 7
        versionName = "1.6"
    }

    signingConfigs {
        if (keystoreProps.containsKey("storeFile")) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    testImplementation(libs.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
