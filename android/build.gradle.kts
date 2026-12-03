// Ust duzey derleme dosyasi: eklentiler yalnizca burada tanimlanir.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
