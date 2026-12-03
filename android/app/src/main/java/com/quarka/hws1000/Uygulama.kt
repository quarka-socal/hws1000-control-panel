package com.quarka.hws1000

import android.app.Application

/**
 * Surec her dogdugunda (kullanici acti, nobetci alarmi, yapiskan servis,
 * telefon acilisi) merkez kurulur: yarim kalan kayit AYNI dosyadan surer ve
 * baglanti geri kurulur. Surec habersiz olebildigi icin (onDestroy
 * cagrilmadan) butun durum diskten okunur.
 */
class Uygulama : Application() {
    override fun onCreate() {
        super.onCreate()
        Merkez.al(this)
    }
}
