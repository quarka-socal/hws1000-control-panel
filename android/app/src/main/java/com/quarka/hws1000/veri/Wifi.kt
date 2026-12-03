package com.quarka.hws1000.veri

/**
 * Cihazin WiFi durumu (PC: wifi.go; ayrinti pc/PROTOKOL.md, "Wi-Fi kapalıyken
 * BLE ölçüm akışı durur").
 *
 * HWS1000 (FW 1.40) WiFi'yi ve BLE'yi ayni modul uzerinden yonetir; WiFi cihaz
 * menusunden kapatilip acildiginda islemci modulune verdigi komutlari BLE'ye
 * de yazar: "@HF!AT+WIFI=DOWN" / "@HF!AT+WIFI=UP". Bu firmware WiFi kapaliyken
 * olcum cercevesi GONDERMEZ; BLE baglantisi ve komutlar calismaya devam eder.
 * Uygulama bu satirlari gorunce nedeni arayuzde acikca soyler.
 *
 * Satir bazen onundeki yarim kalmis cercevenin kuyruguyla birlikte gelir; bu
 * yuzden esitlik degil icerme aranir.
 *
 * Donus: true = WiFi kapatildi, false = WiFi acildi, null = satirda WiFi
 * bildirimi yok.
 */
fun wifiBildirimi(satir: String): Boolean? = when {
    "@HF!AT+WIFI=DOWN" in satir -> true
    "@HF!AT+WIFI=UP" in satir -> false
    else -> null
}
