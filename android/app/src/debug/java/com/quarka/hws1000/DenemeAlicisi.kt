package com.quarka.hws1000

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * YALNIZCA debug derlemesi. Cihaz olmadan veri yolunu ve arayuzu denemek icin:
 *
 *   Cerceve (BLE bildirimi gibi 20 baytlik parcalar halinde merkeze verilir):
 *     adb shell am broadcast -a com.quarka.hws1000.DENEME -n com.quarka.hws1000/.DenemeAlicisi --es ham '<cerceve>'
 *
 *   "Bagli" gorunumu ve sinyal gucu (emulatorde gercek BLE yoktur):
 *     ... --ez bagli true --ei rssi -67      (bagli, -67 dBm)
 *     ... --ez bagli false                   (gercek duruma don)
 */
class DenemeAlicisi : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val merkez = Merkez.al(context)
        if (intent.hasExtra("bagli")) {
            val bagli = intent.getBooleanExtra("bagli", false)
            val sinyal = if (intent.hasExtra("rssi")) intent.getIntExtra("rssi", 0) else null
            merkez.denemeBaglantisi(bagli, sinyal)
        }
        val ham = intent.getStringExtra("ham") ?: return
        val baytlar = (ham + "\r\n").toByteArray(Charsets.UTF_8)
        var i = 0
        while (i < baytlar.size) {
            merkez.denemeBaytlari(baytlar.copyOfRange(i, minOf(i + 20, baytlar.size)))
            i += 20
        }
    }
}
