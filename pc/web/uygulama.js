// ZOGLAB HWS1000 — PC arayuzu (ARAYUZ_YONERGESI; Android 1.4 ile ayni bicim).
//
// Ekranlar Android surumundekilerin karsiligidir: ust serit (UstSerit),
// baglanti cekmecesi (BaglantiCekmecesi), Panel, Grafik, Kayit, Terminal,
// GNSS izi ve Hakkinda. Iki arayuz ayni seyi ayni sozcuklerle soyler:
// metinler metinler.js'tedir, burada gomulu arayuz metni yoktur; renkler
// stil.css'tedir, burada sabit renk yoktur (araclar/arayuz_denetimi.py).
//
// TEMEL KURAL: cihazdan gelen deger OLDUGU GIBI basilir. Arayuz hicbir
// donusum (birim cevirme, yuvarlama, ondalik doldurma) yapmaz; sayisal kopya
// yalnizca grafik ve istatistik icin uretilir. Birim etiketi cihazin
// cercevede bildirdigi birim koduna (U_T, U_RH, U_P, U_S, U_I) gore yazilir.

import { METINLER, DIL_SECENEKLERI, GELISTIRICI_ADI, TELIF_YILI, CIHAZ_YAZILIMI_SURUMU } from "./metinler.js";
import { grafikCiz, pencere, temaRenkleri, renkleriTazele, kisaSayi, sabitOndalik } from "./grafik.js";
import { bleHataMetni, btKapaliMi, engelHatasiMi, izHataMetni } from "./hatalar.js";

// ---------------------------------------------------------------- durum

const SEKME_PANEL = 0, SEKME_GRAFIK = 1, SEKME_KAYIT = 2, SEKME_TERMINAL = 3;
const GECMIS_SINIRI = 20000;   // merkez.go gecmisSiniri ile ayni
const GUNLUK_SINIRI = 1000;

const D = {
  sunucu: null,          // son durum ozeti (/api/durum ve "durum" olayi)
  sunucuYok: false,      // canli akis koptu (program kapali ya da yanit vermiyor)
  kapandi: false,        // program bu arayuzden kapatildi
  gecmis: bosGecmis(),   // grafik icin sayisal gecmis
  gecmisYukleniyor: false,
  bekleyenOlcumler: [],  // gecmis yuklenirken gelen olcumler
  gunluk: [],
  oturumlar: [],
  sekme: SEKME_PANEL,
  cekmeceAcik: false,
  islenenDurum: null,    // cekmecenin son isledigi baglanti durumu
  bagliAn: null,         // baglantinin bu arayuzde "bagli" goruldugu an
  hakkindaAcik: false,
  kapatmaOnayi: false,
  iz: null,              // acik GNSS izi (/api/iz yaniti)
  imlecX: null,          // grafikte imlecin yatay konumu
  // Kullanici bir baglan/kes dugmesine bastiginda sunucunun yaniti
  // beklenmeden arayuz degissin diye tutulan istek; sunucu hedef duruma
  // geldiginde (ya da 10 sn sonra) silinir.
  istek: null,
  // Degistirilen ayar sunucudan geri gelene kadar ekranda eski degere donmesin.
  bekleyenAyar: {},
  komutTaslak: "",
  aralikTaslak: null,
  imza: ""               // acik sayfanin son cizildigi durumun ozeti
};

function bosGecmis() { return { ms: [], seri: {}, basamak: {}, ozel: {}, kopuk: [] }; }

// Dil: varsayilan Ingilizce. Sunucu yanit vermezken sayfanin acilista
// aldigi dil (tema.js) kullanilir.
const dil = () => ((D.sunucu?.ayar?.dil ?? document.documentElement.lang) === "tr" ? "tr" : "en");
const S = () => METINLER[dil()];
const yerel = () => (dil() === "tr" ? "tr-TR" : "en-US");
// Buyuk harfe cevirme AKTIF DILIN yerel ayariyla yapilir (Turkce'de i -> İ).
const buyuk = (m) => m.toLocaleUpperCase(yerel());
const alanAdi = (k) => S().ALAN_ADLARI[k] ?? k;
const alanlar = () => D.sunucu?.alanlar || [];
const alanKisa = (k) => S().ALAN_KISALARI[k] ?? alanAdi(k);

// ---------------------------------------------------------------- yardimci

function el(etiket, sinif, metin) {
  const e = document.createElement(etiket);
  if (sinif) e.className = sinif;
  if (metin != null) e.textContent = metin;
  return e;
}

function simge(svg) {
  const s = el("span", "simge");
  s.innerHTML = svg;
  return s;
}

function dugme(metin, tur, tikla, kucuk) {
  const b = el("button", "dugme" + (tur ? " " + tur : "") + (kucuk ? " kucuk" : ""), metin);
  b.type = "button";
  b.onclick = (e) => { e.stopPropagation(); tikla(e); };
  return b;
}

function indirme(metin, adres, tur) {
  const a = el("a", "dugme kucuk" + (tur ? " " + tur : ""), metin);
  a.href = adres;
  a.setAttribute("download", "");
  return a;
}

function ustDugme(ikon, baslik, tikla) {
  const b = el("button", "ust-dugme");
  b.type = "button";
  b.innerHTML = ikon;
  b.title = baslik;
  b.setAttribute("aria-label", baslik);
  b.onclick = (e) => { e.stopPropagation(); tikla(e); };
  return b;
}

function baslik(metin, ek) {
  return el("div", "baslik" + (ek ? " " + ek : ""), buyuk(metin));
}

function satirlar(ek) {
  return el("div", "satirlar" + (ek ? " " + ek : ""));
}

function bilgiSatiri(ad, veri, not) {
  const s = el("div", "satir");
  const sol = el("div", "ad", ad);
  if (not) sol.append(el("span", "not", not));
  s.append(sol, el("div", "veri", veri));
  return s;
}

function bosSatir(metin) {
  const s = el("div", "satir");
  s.append(el("div", "bos-metin", metin));
  return s;
}

/**
 * Kisa durum satiri (aciklama degildir, gorunur kalir). [ekler]: metinler
 * ayri paragraf, ogeler (dugmeler) alttaki sirada durur.
 */
function uyari(metin, ...ekler) {
  const u = el("div", "uyari");
  u.append(el("div", null, metin));
  ekler.filter((e) => typeof e === "string").forEach((m) => u.append(el("div", null, m)));
  const dugmeler = ekler.filter((e) => typeof e !== "string");
  if (dugmeler.length) {
    const d = el("div", "dugmeler");
    d.append(...dugmeler);
    u.append(d);
  }
  return u;
}

async function gonder(yol, govde) {
  try {
    const y = await fetch(yol, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(govde || {})
    });
    return await y.json();
  } catch (e) {
    return null;
  }
}

let bildirimZamani = null;
function bildir(metin) {
  const b = document.getElementById("bildirim");
  b.textContent = metin;
  b.classList.remove("gizli");
  clearTimeout(bildirimZamani);
  bildirimZamani = setTimeout(() => b.classList.add("gizli"), 3200);
}

function bildirimiKapat() {
  clearTimeout(bildirimZamani);
  document.getElementById("bildirim").classList.add("gizli");
}

function boyutMetni(bayt) {
  if (bayt < 1024) return bayt + " B";
  if (bayt < 1024 * 1024) return sabitOndalik(bayt / 1024, 1) + " KB";
  return sabitOndalik(bayt / 1024 / 1024, 1) + " MB";
}

// ---------------------------------------------------------------- simgeler

// Tek renkli cizgi simgeler (Android: ui/Simgeler.kt); rengi CSS'ten alir.
const IKON = {
  menu: `<svg width="22" height="22" viewBox="0 0 22 22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6.6H18M4 11H18M4 15.4H18"/></svg>`,
  secenek: `<svg width="22" height="22" viewBox="0 0 22 22" fill="currentColor"><circle cx="11" cy="5.7" r="1.65"/><circle cx="11" cy="11" r="1.65"/><circle cx="11" cy="16.3" r="1.65"/></svg>`,
  kapat: `<svg width="20" height="20" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"><path d="M5 5 15 15M15 5 5 15"/></svg>`,
  onay: `<svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M3.2 8.3 6.7 11.8 12.8 4.2"/></svg>`,
  isaret: `<svg width="12" height="12" viewBox="0 0 12 12" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M2.4 6.3 4.9 8.8 9.6 3.4"/></svg>`,
  bilgi: `<svg width="14" height="14" viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"><circle cx="7" cy="7" r="6.3"/><circle cx="7" cy="4.1" r="0.8" fill="currentColor" stroke="none"/><path d="M7 6.2V10.1"/></svg>`,
  ok: (yukari) => `<svg width="12" height="12" viewBox="0 0 12 12" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="${yukari ? "M2.6 7.4 6 4.8 9.4 7.4" : "M2.6 4.8 6 7.4 9.4 4.8"}"/></svg>`,
  grafik: (boy) => `<svg width="${boy}" height="${boy}" viewBox="0 0 22 22" fill="none" stroke="currentColor" stroke-width="1.98" stroke-linecap="round" stroke-linejoin="round"><path d="M2.6 16.3 7.9 9.7 12.3 13.2 19.4 5.3"/></svg>`,
  saat: `<svg width="15" height="15" viewBox="0 0 15 15" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"><circle cx="7.5" cy="7.5" r="6.4"/><path d="M7.5 4V7.8L10.5 9.3"/></svg>`,
  panel: `<svg width="22" height="22" viewBox="0 0 22 22" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"><path d="M2.2 13.6a8.8 8.8 0 0 1 17.6 0"/><path d="M11 13.6 15 8.8"/></svg>`,
  kayit: `<svg width="22" height="22" viewBox="0 0 22 22" fill="none" stroke="currentColor" stroke-width="1.9"><circle cx="11" cy="11" r="7.9"/><circle cx="11" cy="11" r="3.7" fill="currentColor" stroke="none"/></svg>`,
  terminal: `<svg width="22" height="22" viewBox="0 0 22 22" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M4 6.2 9.2 11 4 15.8"/><path d="M11.4 15.8H18.5"/></svg>`
};

// ---------------------------------------------------------------- sinyal

/**
 * RSSI (dBm) kademesi (Android: ui/Sinyal.kt). -60 ve ustu cok guclu,
 * -60…-70 guclu, -70…-80 orta, -80…-90 zayif, -90 alti menzil siniri. Renk
 * baglantinin durumunu anlatir (yesil/sari/kirmizi).
 */
function sinyalSeviyesi(dbm) {
  const cubuk = dbm >= -60 ? 4 : dbm >= -70 ? 3 : dbm >= -80 ? 2 : dbm >= -90 ? 1 : 0;
  const ad = [S().SINYAL_COK_ZAYIF, S().SINYAL_ZAYIF, S().SINYAL_ORTA, S().SINYAL_GUCLU, S().SINYAL_COK_GUCLU][cubuk];
  // Uzaklik ancak kabaca cikarilabilir (engel ve vucut 10-20 dB zayiflatir):
  // metre degil kademe yazilir.
  const uzaklik = [S().UZAKLIK_SINIR, S().UZAKLIK_UZAK, S().UZAKLIK_ORTA, S().UZAKLIK_YAKIN, S().UZAKLIK_COK_YAKIN][cubuk];
  return { cubuk, ad, uzaklik, sinif: cubuk >= 3 ? "iyi" : cubuk === 2 ? "izle" : "kotu" };
}

/** "-63 dBm": eksi isareti tipografik eksiyle yazilir. */
const dbmMetni = (dbm) => (dbm < 0 ? "−" + -dbm : String(dbm)) + " dBm";

/**
 * Dort cubuklu sinyal simgesi: dolu cubuk sayisi kademeyi, rengi niteligi
 * gosterir. [dbm] null ise (olculuyor) butun cubuklar bos ve soluktur.
 */
function sinyalSimgesi(dbm, boy = 11) {
  const sv = dbm == null ? { cubuk: 0, ad: S().SINYAL_OLCULUYOR, sinif: "" } : sinyalSeviyesi(dbm);
  const g = boy * 0.18, ara = (boy - g * 4) / 3, r = g * 0.3;
  let cubuklar = "";
  for (let i = 0; i < 4; i++) {
    const h = boy * (0.35 + (0.65 * i) / 3);
    cubuklar += `<rect class="${i < sv.cubuk ? "dolu" : "bos"}" x="${(i * (g + ara)).toFixed(2)}" ` +
      `y="${(boy - h).toFixed(2)}" width="${g.toFixed(2)}" height="${h.toFixed(2)}" rx="${r.toFixed(2)}"/>`;
  }
  const s = el("span", "sinyal " + sv.sinif);
  s.innerHTML = `<svg width="${boy}" height="${boy}" viewBox="0 0 ${boy} ${boy}" role="img"><title></title>${cubuklar}</svg>`;
  s.querySelector("title").textContent = S().SINYAL + ": " + sv.ad;
  return s;
}

// ---------------------------------------------------------------- ortak ogeler

/**
 * Rozet: BLE / KAYIT / GNSS / "baglanti yok". Baglanti rozetinin rengi
 * durumunu anlatir (bagli yesil, baglaniyor sari, digerleri notr); KAYIT ve
 * GNSS VURGU rengindedir — yesil/sari/kirmizi uygulamanin kendi durumunu
 * asla anlatmaz. [tikla] verilirse rozet bir dugmedir.
 */
function rozet(metin, durum, { ton, soluk, tikla, sonEk } = {}) {
  const sinif = ton === "vurgu" ? " vurgu"
    : durum === "bagli" ? " bagli"
    : durum === "baglaniyor" || durum === "kesiliyor" ? " baglaniyor"
    : durum === "hata" ? " hata" : "";
  const r = el(tikla ? "button" : "span", "rozet" + sinif + (soluk ? " soluk" : ""));
  r.append(el("span", "nokta"), el("span", null, metin));
  if (sonEk) r.append(sonEk);
  if (tikla) {
    r.type = "button";
    r.onclick = (e) => { e.stopPropagation(); tikla(); };
  }
  return r;
}

/**
 * Gizlenebilir aciklama (Android: AciklamaNotu). Uzun yardim metni ekranda
 * surekli durmaz: "Aciklama" satirina tiklayinca acilir, tekrar tiklayinca
 * kapanir. Varsayilan kapalidir; acik kalan notlar [anahtar] ile hatirlanir,
 * yeniden cizimde kapanmaz.
 */
const acikNotlar = new Set();
function bilgiNotu(anahtar, ...metinler) {
  const kok = el("div", "bilgi-notu");
  const acik = acikNotlar.has(anahtar);
  const b = el("button", "bilgi-dugmesi");
  b.type = "button";
  b.setAttribute("aria-expanded", String(acik));
  b.append(simge(IKON.bilgi), el("span", null, S().ACIKLAMA), simge(IKON.ok(acik)));
  b.onclick = (e) => {
    e.stopPropagation();
    if (acik) acikNotlar.delete(anahtar); else acikNotlar.add(anahtar);
    ciz();
  };
  kok.append(b);
  if (acik) {
    const govde = el("div", "bilgi-govde");
    metinler.forEach((m) => govde.append(el("div", null, m)));
    kok.append(govde);
  }
  return kok;
}

/** Acma/kapama satiri (Android: SecimSatiri). */
function anahtarSatiri(ad, acik, degis) {
  const r = el("div", "satir tiklanir");
  r.append(el("div", "ad", ad));
  const a = el("button", "anahtar-dugme" + (acik ? " acik" : ""));
  a.type = "button";
  a.setAttribute("role", "switch");
  a.setAttribute("aria-checked", String(!!acik));
  a.setAttribute("aria-label", ad);
  r.append(a);
  r.onclick = (e) => { e.stopPropagation(); degis(!acik); };
  return r;
}

/**
 * Sayi girisi (Android: SayiGirisi): Enter'a basilinca ya da odak
 * kaybolunca onaylanir; gecersiz girdi eski degere doner.
 */
function sayiGirisi(id, deger, enAz, onayla) {
  const g = el("input", "giris sayi");
  g.id = id;
  g.type = "text";
  g.inputMode = "numeric";
  g.maxLength = 5;
  g.value = String(deger);
  g.addEventListener("input", () => { g.value = g.value.replace(/[^0-9]/g, ""); });
  g.addEventListener("change", () => {
    // Sayfa yeniden kurulurken kaldirilan eski giris yarim degeri uygulamasin.
    if (!g.isConnected) return;
    const v = parseInt(g.value, 10);
    if (Number.isInteger(v) && v >= enAz) {
      if (v !== deger) onayla(v);
    } else {
      g.value = String(deger);
    }
  });
  g.addEventListener("keydown", (e) => { if (e.key === "Enter") g.blur(); });
  return g;
}

/**
 * Tek tiklamayla acilan secim kutusu (Android: SecimKutusu): ustunde secili
 * olan yazar, liste yalnizca tiklayinca acilir. [ekler] secenegin yanina
 * soluk yazilan kisa bilgidir (birim, "gelmiyor").
 */
function secimKutusu(metin, secenekler, ekler, secili, sec, ikon) {
  const b = el("button", "secim-kutusu");
  b.type = "button";
  b.setAttribute("aria-haspopup", "listbox");
  const sm = el("span", "simge");
  sm.innerHTML = ikon;
  const ok = el("span", "ok");
  ok.innerHTML = IKON.ok(false);
  b.append(sm, el("span", "metin", metin), ok);
  b.onclick = (e) => {
    e.stopPropagation();
    menuAc(b, secenekler.map((ad, i) => ({ ad, ek: ekler[i], secili: i === secili, sec: () => sec(i) })));
  };
  return b;
}

/**
 * Acilir menu. Ogeler: {baslik}, {ayirac}, {ad, ek, secili, sec, isaretYeri}.
 * isaretYeri: secili ogenin onunde onay isareti durur (secenek menusu).
 */
function menuAc(capa, ogeler, sagaYasla, ekSinif) {
  menuKapat();
  const m = el("div", "menu" + (ekSinif ? " " + ekSinif : ""));
  m.id = "acik-menu";
  m.setAttribute("role", "menu");
  m.onclick = (e) => e.stopPropagation();
  for (const o of ogeler) {
    if (o.ayirac) { m.append(el("div", "ayirac")); continue; }
    if (o.baslik) {
      const b = el("div", "menu-baslik");
      b.append(baslik(o.baslik));
      m.append(b);
      continue;
    }
    const b = el("button", o.secili ? "secili" : null);
    b.type = "button";
    b.setAttribute("role", "menuitem");
    if (o.isaretYeri) {
      const i = el("span", "isaret-yeri");
      if (o.secili) i.innerHTML = IKON.onay;
      b.append(i);
    }
    b.append(el("span", null, o.ad));
    if (o.ek) b.append(el("span", "ek", o.ek));
    b.onclick = () => { menuKapat(); o.sec(); };
    m.append(b);
  }
  document.body.append(m);
  const k = capa.getBoundingClientRect();
  const yuk = m.offsetHeight;
  let ust = k.bottom + 4;
  if (ust + yuk > window.innerHeight - 8) ust = Math.max(8, k.top - yuk - 4);
  m.style.top = ust + "px";
  const sol = sagaYasla ? k.right - m.offsetWidth : k.left;
  m.style.left = Math.max(8, Math.min(sol, window.innerWidth - m.offsetWidth - 8)) + "px";
}

function menuKapat() {
  document.getElementById("acik-menu")?.remove();
}

// ---------------------------------------------------------------- ayarlar

/**
 * Kullanicinin yaptigi HER secim kalicidir (ARAYUZ_YONERGESI 6.8): degisiklik
 * once ekranda uygulanir, sonra programa (ayarlar.json) yazilir.
 */
function ayarDegistir(degisiklik) {
  if (!D.sunucu) return;
  const simdi = Date.now();
  for (const [k, v] of Object.entries(degisiklik)) D.bekleyenAyar[k] = { v, ts: simdi };
  D.sunucu.ayar = { ...D.sunucu.ayar, ...degisiklik };
  ciz();
  gonder("/api/ayar", degisiklik);
}

/** Yolda olan degisiklik sunucudan donene kadar (en cok 3 sn) ekranda kalir. */
function bekleyenAyarlariUygula(s) {
  const simdi = Date.now();
  for (const [k, b] of Object.entries(D.bekleyenAyar)) {
    if (s.ayar[k] === b.v || simdi - b.ts > 3000) delete D.bekleyenAyar[k];
    else s.ayar[k] = b.v;
  }
}

/**
 * Tema: iki secenek, acik ve koyu (varsayilan koyu). Acik tema tek bir
 * sinifla acilir (stil.css ".acik-tema"); sayfa acilirken tema.js ayni
 * sinifi ilk boyamadan once koyar.
 */
function temaUygula() {
  const tema = D.sunucu?.ayar?.tema ?? (document.documentElement.classList.contains("acik-tema") ? "acik" : "koyu");
  const acik = tema === "acik";
  if (acik !== document.documentElement.classList.contains("acik-tema")) {
    document.documentElement.classList.toggle("acik-tema", acik);
    renkleriTazele();
  }
}

// ---------------------------------------------------------------- baglanti durumu

/**
 * Sunucu durumu ile bekleyen kullanici istegini birlestirir: dugmeye basilir
 * basilmaz "kesiliyor"/"baglaniyor" gorunur; sunucu hedefe ulasinca istek
 * silinir.
 */
function gosterilenDurum() {
  const durum = D.sunucu?.ble?.durum || "kopuk";
  const istek = D.istek;
  if (!istek) return durum;
  if (Date.now() - istek.ts > 10000) { D.istek = null; return durum; }
  if (istek.hedef === "kes") {
    if (durum === "kopuk") { D.istek = null; return "kopuk"; }
    return "kesiliyor";
  }
  if (durum === "bagli") { D.istek = null; return "bagli"; }
  return "baglaniyor";
}

function istekKur(hedef) { D.istek = { hedef, ts: Date.now() }; }

/**
 * Cekmece baglanti yokken acik baslar; baglanti KOPTUGUNDA kendiliginden
 * acilir, kurulunca kapanir. Basarisiz bir yeniden baglanma denemesi
 * (baglaniyor -> kopuk) cekmeceyi yeniden acmaz: kullanici kapattiysa her
 * denemede ekrana gelmesin (Android: AnaEkran).
 */
function cekmeceKurali(s) {
  const yeni = s.ble.durum;
  const onceki = D.islenenDurum;
  if (onceki === yeni) return;
  D.islenenDurum = yeni;
  if (onceki === null) D.cekmeceAcik = yeni !== "bagli";
  else if (yeni === "bagli") D.cekmeceAcik = false;
  else if (yeni === "kopuk" && onceki === "bagli") D.cekmeceAcik = true;
  D.bagliAn = yeni === "bagli" && onceki !== null ? Date.now() : yeni === "bagli" ? D.bagliAn : null;
}

/**
 * Bagli oldugu halde olcum gondermeyen tasiyici (Android: sessizTasiyici).
 * Olcut CERCEVE yasidir: komut yanitlari bayt sayacini tazeler ama olcum
 * akmiyorsa durum degismez. Yeni kurulan baglantida ilk cerceve beklenirken
 * uyari verilmez.
 */
function sessizMetni(s) {
  if (s.ble.durum !== "bagli") return null;
  const esik = Math.max(20, 4 * s.ayar.etkinGondermeAraligi);
  const bagliSn = D.bagliAn ? Math.floor((Date.now() - D.bagliAn) / 1000) : -1;
  if (bagliSn >= 0 && bagliSn <= esik) return null;
  const yas = s.sonYas;
  if (yas >= 0 && yas <= esik) return null;
  return yas < 0 ? S().SESSIZ_HIC : S().SESSIZ(yas);
}

/** Bluetooth'un kullanilamama nedeni (kisa durum satiri); yoksa null. */
function engelMetni(ble) {
  if (!ble.kullanilabilir) return S().BT_YOK;
  if (btKapaliMi(ble.hata)) return S().BT_KAPALI;
  return null;
}

// ---------------------------------------------------------------- ust serit

/**
 * Ust serit (Android: UstSerit). Soldan saga: menu dugmesi (baglanti
 * cekmecesi), etkin rozetler (BLE, KAYIT, GNSS), son olcum saati, secenek
 * dugmesi (tema, dil, Hakkinda). Serit TEK kok ogedir (#serit).
 */
function seridiCiz() {
  const kap = document.getElementById("serit-ic");
  kap.textContent = "";
  const s = D.sunucu;
  if (!s || D.sunucuYok) {
    // Ilk durum gelene kadar serit bos kalir; akis koptuysa bu soylenir.
    if (D.sunucuYok) {
      const serit = el("div", "rozet-serit");
      serit.append(rozet(S().SUNUCU_YOK, "hata"));
      kap.append(serit);
    }
    return;
  }
  kap.append(ustDugme(IKON.menu, S().MENU, () => cekmeceyiAc(true)));
  const serit = el("div", "rozet-serit");
  const durum = gosterilenDurum();
  if (durum !== "kopuk") {
    // Bagliyken rozetin yaninda canli sinyal cubuklari durur (sistem
    // bildirmiyorsa cubuk cizilmez).
    const cubuklar = durum === "bagli" && s.ble.durum === "bagli" && !s.ble.sinyalOkunamiyor
      ? sinyalSimgesi(s.ble.sinyal ?? null, 12) : null;
    serit.append(rozet("BLE", durum, { tikla: () => cekmeceyiAc(true), sonEk: cubuklar }));
  }
  else serit.append(rozet(S().BAGLANTI_YOK, "kopuk", { tikla: () => cekmeceyiAc(true) }));
  if (s.kayit.acik) serit.append(rozet(S().KAYIT_ROZETI, null, { ton: "vurgu", tikla: () => sekmeSec(SEKME_KAYIT) }));
  if (s.gnss.acik) {
    serit.append(rozet("GNSS", null, { ton: "vurgu", soluk: !s.gnss.konumVar, tikla: () => sekmeSec(SEKME_KAYIT) }));
  }
  kap.append(serit);
  // Saat yalnizca gercekten olcum geldiyse yazilir.
  if (s.son) {
    const saat = el("span", null, s.son.saat);
    saat.id = "serit-saat";
    kap.append(saat);
  }
  kap.append(ustDugme(IKON.secenek, S().SECENEKLER, (e) => secenekMenusu(e.currentTarget)));
}

/**
 * Sag ustteki secenek menusu: tema, dil ve Hakkinda. Ucu de arayuzun
 * kendisiyle ilgilidir; baglantiyla ilgili her sey sol cekmecededir.
 */
function secenekMenusu(capa) {
  const a = D.sunucu.ayar;
  menuAc(capa, [
    { baslik: S().TEMA },
    { ad: S().TEMA_ACIK, secili: a.tema === "acik", isaretYeri: true, sec: () => ayarDegistir({ tema: "acik" }) },
    { ad: S().TEMA_KOYU, secili: a.tema !== "acik", isaretYeri: true, sec: () => ayarDegistir({ tema: "koyu" }) },
    { ayirac: true },
    { baslik: S().DIL },
    ...DIL_SECENEKLERI.map(([kod, ad]) => ({
      ad, secili: dil() === kod, isaretYeri: true, sec: () => ayarDegistir({ dil: kod })
    })),
    { ayirac: true },
    { ad: S().HAKKINDA, isaretYeri: true, sec: () => { D.hakkindaAcik = true; ciz(); } }
  ], true, "secenek");
}

// ---------------------------------------------------------------- baglanti cekmecesi

function cekmeceyiAc(acik) {
  D.cekmeceAcik = acik;
  ciz();
}

/**
 * Baglanti cekmecesi (Android: BaglantiCekmecesi). Icinde yalnizca
 * BAGLANTIYLA ilgili kararlar bulunur. Tema, dil ve Hakkinda sag ustteki
 * menudedir; gonderme araligi cihaz komutu oldugu icin Terminal'dedir.
 */
function cekmeceyiCiz() {
  const ortu = document.getElementById("ortu");
  const kap = document.getElementById("cekmece");
  if (!D.cekmeceAcik || !D.sunucu) {
    ortu.classList.add("gizli");
    kap.textContent = "";
    return;
  }
  const kaydirma = kap.scrollTop;
  kap.textContent = "";
  ortu.classList.remove("gizli");
  const s = D.sunucu, ble = s.ble;
  const durum = gosterilenDurum();

  const ust = el("div", "cekmece-ust");
  ust.append(el("h2", null, S().BAGLANTI), ustDugme(IKON.kapat, S().KAPAT, () => cekmeceyiAc(false)));
  kap.append(ust, bilgiNotu("baglanti", S().BAGLANTI_ACIKLAMA));

  const engel = engelMetni(ble);
  if (engel) kap.append(uyari(engel));

  // ------------------------------------------------------------ BLE
  const bolum = el("div", "bolum-ust");
  bolum.append(baslik(S().BLE_BOLUM), rozet(
    durum === "bagli" ? S().BAGLI
      : durum === "baglaniyor" ? S().BAGLANIYOR
      : durum === "kesiliyor" ? S().KESILIYOR
      : S().BAGLANTI_YOK, durum));
  kap.append(bolum);
  if (ble.durum === "bagli") kap.append(sinyalSatiri(ble), bilgiNotu("sinyal", S().SINYAL_ACIKLAMA));
  const ozet = baglantiOzeti(s);
  if (ozet) kap.append(el("div", "ozet-metin", ozet));
  // Isletim sisteminin iletisi: Bluetooth kullanilamiyorsa nedeni burada durur.
  if (ble.hata && !engelHatasiMi(ble.hata)) {
    kap.append(el("div", "hata-metni", S().SON_HATA + ": " + bleHataMetni(S(), ble.hata)));
  }

  const dgm = el("div", "dugmeler");
  // Dugme ne yaptigini soyler: tarama surerken ayni dugme taramayi durdurur.
  const tara = dugme(ble.taraniyor ? S().TARAMAYI_DURDUR : S().CIHAZ_ARA, "vurgu",
    () => gonder("/api/ble/tara", { ac: !ble.taraniyor }));
  tara.disabled = !ble.kullanilabilir;
  dgm.append(tara);
  if (durum !== "kopuk" || ble.istenen) {
    const kes = dugme(durum === "kesiliyor" ? S().KESILIYOR : S().BAGLANTIYI_KES, "tehlike", () => {
      istekKur("kes");
      ciz();
      gonder("/api/ble/kes");
    });
    kes.disabled = durum === "kesiliyor";
    dgm.append(kes);
  }
  kap.append(dgm);

  const tumu = !!s.ayar.tumCihazlar;
  const isaret = el("button", "isaret ust-4" + (tumu ? " secili" : ""));
  isaret.type = "button";
  isaret.setAttribute("role", "checkbox");
  isaret.setAttribute("aria-checked", String(tumu));
  const kutucuk = el("span", "kutucuk");
  if (tumu) kutucuk.innerHTML = IKON.isaret;
  isaret.append(kutucuk, el("span", null, S().TUM_CIHAZLAR));
  isaret.onclick = (e) => { e.stopPropagation(); ayarDegistir({ tumCihazlar: !tumu }); };
  kap.append(isaret);

  const hedefler = (ble.hedefler || []).filter((h) => tumu || h.uygun);
  const liste = satirlar("ust-4");
  if (!hedefler.length) {
    liste.append(bosSatir(ble.taraniyor ? S().TARANIYOR : S().CIHAZ_LISTESI_BOS));
  } else {
    for (const h of hedefler) {
      liste.append(cihazSatiri(h.ad, [sinyalSimgesi(h.rssi),
        h.adres + " · " + dbmMetni(h.rssi) + (h.uygun ? " · HWS" : "")], h.adres, h.ad, durum));
    }
  }
  kap.append(liste);
  // Son baglanilan cihaz listede yoksa (tarama yapilmadan) dogrudan baglanilabilsin.
  if (ble.adres && !hedefler.some((h) => h.adres.toLowerCase() === ble.adres.toLowerCase())) {
    const son = satirlar("ust-10");
    son.append(cihazSatiri(ble.ad || S().SON_CIHAZ, [ble.adres + " · " + S().SON_BAGLANILAN],
      ble.adres, ble.ad, durum));
    kap.append(son);
  }

  // ------------------------------------------------------------ baglanti kararlari
  const oto = satirlar("ust-16");
  oto.append(anahtarSatiri(S().OTOMATIK_YENIDEN_BAGLAN, s.ayar.otoBaglan, (v) => ayarDegistir({ otoBaglan: v })));
  kap.append(oto, bilgiNotu("oto", S().OTOMATIK_YENIDEN_BAGLAN_ACIKLAMA));
  const akis = satirlar("ust-8");
  akis.append(anahtarSatiri(S().AKIS_BASLAT, s.ayar.akisKendiliginden, (v) => ayarDegistir({ akisKendiliginden: v })));
  kap.append(akis, bilgiNotu("akis", S().AKIS_BASLAT_ACIKLAMA));

  // Pencere/arka plan davranisi eylemin yanindadir: aciklama dugmenin dibinde.
  const kd = el("div", "dugmeler ust-18");
  kd.append(dugme(S().PROGRAMI_KAPAT, "tehlike", () => { D.kapatmaOnayi = true; ciz(); }));
  kap.append(kd, bilgiNotu("pencere", S().PENCERE_BILGI));
  kap.scrollTop = kaydirma;
}

/**
 * Bagli baglantinin tek satirlik ozeti: cihaz, cerceve sayisi, son cercevenin
 * yasi, alinan veri. "0 B alindi" gorunuyorsa baglanti kurulmus ama cihaz
 * hicbir sey gondermiyor demektir — teshiste ilk bakilan yer.
 */
function baglantiOzeti(s) {
  if (s.ble.durum !== "bagli") return null;
  const p = [];
  if (s.cihazId) p.push(s.cihazId);
  // Cihaz adi cogu firmware'de seri numarasinin aynisi; iki kez yazilmasin.
  if (s.ble.ad && s.ble.ad !== s.cihazId) p.push(s.ble.ad);
  if (s.cerceveSay > 0) {
    p.push(S().CERCEVE_SAYISI(s.cerceveSay));
    if (s.sonYas >= 0) p.push(S().SON_CERCEVE_YASI(s.sonYas));
  } else {
    p.push(S().VERI_BEKLENIYOR);
  }
  p.push(S().ALINDI(boyutMetni(s.baytBle)));
  return p.join(" · ");
}

/**
 * Bagli baglantinin sinyal satiri (Android: SinyalSatiri): cubuklar, dBm ve
 * uzakligi kabaca anlatan kademe. Henuz okuma yoksa "olculuyor" yazar.
 */
function sinyalSatiri(ble) {
  const r = el("div", "sinyal-satiri");
  if (ble.sinyalOkunamiyor) {
    r.append(el("div", "bos-metin", S().SINYAL_OKUNAMIYOR));
    return r;
  }
  const dbm = ble.sinyal ?? null;
  const yazi = el("div");
  if (dbm == null) {
    yazi.append(el("div", "sinyal-deger", S().SINYAL_OLCULUYOR));
  } else {
    const sv = sinyalSeviyesi(dbm);
    yazi.append(el("div", "sinyal-deger", dbmMetni(dbm) + " · " + sv.ad), el("div", "uzaklik " + sv.sinif, sv.uzaklik));
  }
  r.append(sinyalSimgesi(dbm, 22), yazi);
  return r;
}

/** Panelin "Cihaz" listesindeki sinyal satiri (Android: SinyalBilgiSatiri). */
function sinyalBilgiSatiri(ble) {
  const r = el("div", "satir");
  const sol = el("div", "ad", S().SINYAL);
  const sag = el("div", "sinyal-sag");
  if (ble.sinyalOkunamiyor) {
    sag.append(el("span", "veri-cumle", S().SINYAL_OKUNAMIYOR));
  } else {
    const dbm = ble.sinyal ?? null;
    const sv = dbm == null ? null : sinyalSeviyesi(dbm);
    if (sv) sol.append(el("span", "not uzaklik " + sv.sinif, sv.uzaklik));
    sag.append(sinyalSimgesi(dbm, 16), el("span", "veri", sv ? dbmMetni(dbm) + " · " + sv.ad : S().SINYAL_OLCULUYOR));
  }
  r.append(sol, sag);
  return r;
}

function cihazSatiri(ad, alt, adres, cihazAdi, durum) {
  const r = el("div", "satir");
  const sol = el("div", "ad");
  sol.append(el("div", "cihaz-adi", ad));
  const a = el("div", "cihaz-alt");
  a.append(...alt.map((x) => (typeof x === "string" ? el("span", null, x) : x)));
  sol.append(a);
  r.append(sol);
  const buCihaz = (D.sunucu.ble.adres || "").toLowerCase() === adres.toLowerCase();
  const bagli = buCihaz && durum === "bagli";
  const bekliyor = buCihaz && durum === "baglaniyor";
  const b = dugme(bagli ? S().BAGLI : bekliyor ? S().BAGLANIYOR : S().BAGLAN, bagli || bekliyor ? null : "vurgu", () => {
    istekKur("bagla");
    ciz();
    gonder("/api/ble/baglan", { adres, ad: cihazAdi });
  }, true);
  b.disabled = bagli || bekliyor;
  r.append(b);
  return r;
}

// ---------------------------------------------------------------- panel

/**
 * Panel (Android: PanelEkrani): olcum kutulari, cihaz bilgileri, tanimsiz ek
 * alanlar ve son cercevenin ham metni. Gelmeyen alan "---".
 */
function panelSayfasi() {
  const k = el("div", "sayfa");
  const s = D.sunucu;
  const engel = engelMetni(s.ble);
  if (engel) k.append(uyari(engel, dugme(S().BAGLANTI_MENUSUNU_AC, null, () => cekmeceyiAc(true), true)));
  if (s.kayit.hata) k.append(uyari(S().KAYIT_HATASI + ": " + s.kayit.hata));
  // Cihaz WiFi'nin kapatildigini bildirdiyse neden kesindir ve hemen
  // soylenir; akis komutu ise yaramayacagi icin dugme gosterilmez. Aksi
  // halde olcum gelmeyince bu firmware'in WiFi kosulu olasi neden olarak yazar.
  const sessiz = sessizMetni(s);
  if (s.ble.durum === "bagli" && s.cihazWifiKapali) {
    k.append(uyari(S().WIFI_KAPALI_UYARISI));
  } else if (sessiz) {
    const n = s.ayar.etkinGondermeAraligi;
    k.append(uyari(sessiz, S().WIFI_IPUCU, dugme(S().AKISI_BASLAT(n), null, async () => {
      const y = await gonder("/api/komut", { komut: "AT+AutoSend=" + n });
      bildir(y?.tamam ? S().KOMUT_GONDERILDI : S().KOMUT_GONDERILEMEDI);
    }, true)));
  }

  k.append(baslik(S().OLCUM_BOLUM, "ilk"), bilgiNotu("panel", S().PANEL_ACIKLAMA));
  if (!s.son) {
    const l = satirlar();
    l.append(bosSatir(s.ble.durum === "bagli" ? S().ILK_OLCUM_BEKLENIYOR : S().OLCUM_YOK));
    k.append(l);
    return k;
  }
  const izgara = el("div", "izgara");
  alanlar().filter((a) => a.panelde).forEach((a) => izgara.append(olcumKutusu(a, s.son.deger[a.anahtar])));
  k.append(izgara);

  // Panelde kutusu olmayan alanlar (konum, referans yukseklikler, ...) listede.
  k.append(baslik(S().CIHAZ_BOLUM));
  const l = satirlar();
  l.append(bilgiSatiri(S().CIHAZ_KIMLIGI, s.cihazId || "---"));
  l.append(bilgiSatiri(S().CIHAZ_SAATI, s.cihazSaati || "---"));
  l.append(bilgiSatiri(S().BILGISAYAR_SAATI, s.son.tarih));
  l.append(bilgiSatiri(S().KAYNAK, S().BLE_BOLUM));
  if (s.ble.durum === "bagli") l.append(sinyalBilgiSatiri(s.ble));
  alanlar().filter((a) => !a.panelde && a.var && a.anahtar !== "RTC").forEach((a) => {
    l.append(bilgiSatiri(alanAdi(a.anahtar), (s.son.deger[a.anahtar] ?? "") + (a.birim ? " " + a.birim : "")));
  });
  // Kilavuzda tanimli olmayan alanlar: adlari bilinmedigi icin oldugu gibi.
  (s.ek || []).forEach((e) => l.append(bilgiSatiri(e.anahtar, e.deger, S().EK_ALAN_NOTU)));
  k.append(l, bilgiNotu("cihaz", S().CIHAZ_ACIKLAMA));

  k.append(baslik(S().SON_CERCEVE));
  const h = satirlar();
  const hs = el("div", "satir");
  hs.append(el("div", "ham", s.son.ham));
  h.append(hs);
  k.append(h);
  return k;
}

function olcumKutusu(a, m) {
  const kutu = el("div", "kutu");
  kutu.append(el("div", "etiket", buyuk(alanAdi(a.anahtar))));
  const d = el("div", "deger" + (m == null ? " yok" : ""));
  if (m == null) {
    d.textContent = "---";
  } else {
    d.append(document.createTextNode(m));
    if (a.birim) d.append(el("span", "birim", " " + a.birim));
  }
  kutu.append(d, el("div", "anahtar", a.anahtar));
  return kutu;
}

// ---------------------------------------------------------------- grafik

const ARALIK_MS = [15 * 60000, 60 * 60000, null];

/**
 * Grafik (Android: GrafikEkrani). Once cizim; altinda iki secim kutusu (olcu
 * ve zaman araligi) ve "Aciklama" notu; altta istatistik. Secimler
 * kalicidir. Her yeni olcumde tuval yerinde tazelenir; zaman ekseni saniyede
 * bir simdiye uzatilir.
 */
function grafikSayfasi() {
  const k = el("div", "sayfa");
  const s = D.sunucu;
  const olculer = alanlar().filter((a) => a.grafik);
  const anahtar = s.ayar.grafikAlani;
  const a = olculer.find((x) => x.anahtar === anahtar);
  const aralik = s.ayar.grafikAraligi;

  const kart = el("div", "kart");
  const sarici = el("div");
  sarici.id = "grafik-sarici";
  const tuval = el("canvas");
  tuval.id = "grafik";
  sarici.append(tuval);
  kart.append(sarici);
  imleciBagla(tuval);

  const secimler = el("div", "secimler");
  // Kutuda kisa ad ve birim, listede tam ad; son cercevede gelmeyen olcu
  // listede "gelmiyor" diye belirtilir.
  secimler.append(secimKutusu(
    a ? alanKisa(a.anahtar) + (a.birim ? " (" + a.birim + ")" : "") : S().OLCU,
    olculer.map((x) => alanAdi(x.anahtar)),
    olculer.map((x) => (x.var ? x.birim : S().OLCU_GELMIYOR)),
    olculer.findIndex((x) => x.anahtar === anahtar),
    (i) => { D.imlecX = null; ayarDegistir({ grafikAlani: olculer[i].anahtar }); },
    IKON.grafik(16)));
  secimler.append(secimKutusu(
    [S().ARALIK_15, S().ARALIK_60, S().ARALIK_TUMU][aralik],
    [S().SON_15_DAKIKA, S().SON_60_DAKIKA, S().ARALIK_TUMU],
    [], aralik,
    (i) => { D.imlecX = null; ayarDegistir({ grafikAraligi: i }); },
    IKON.saat));
  kart.append(secimler, bilgiNotu("grafik", S().GRAFIK_ACIKLAMA));
  k.append(kart);

  const ist = el("div", "istatistik");
  ist.id = "grafik-istatistik";
  k.append(ist);
  return k;
}

/** Imlec: fare grafigin uzerindeyken; dokunmatikte parmak basiliyken. */
function imleciBagla(tuval) {
  const konum = (e) => e.clientX - tuval.getBoundingClientRect().left;
  tuval.addEventListener("pointermove", (e) => {
    if (e.pointerType === "mouse" || tuval.hasPointerCapture(e.pointerId)) {
      D.imlecX = konum(e);
      grafigiCiz();
    }
  });
  tuval.addEventListener("pointerdown", (e) => {
    if (e.pointerType === "mouse") return;
    tuval.setPointerCapture(e.pointerId);
    D.imlecX = konum(e);
    grafigiCiz();
  });
  const birak = (e) => {
    if (e.pointerType === "mouse") return;
    D.imlecX = null;
    grafigiCiz();
  };
  tuval.addEventListener("pointerup", birak);
  tuval.addEventListener("pointercancel", birak);
  tuval.addEventListener("pointerleave", (e) => {
    if (e.pointerType !== "mouse") return;
    D.imlecX = null;
    grafigiCiz();
  });
}

function grafigiCiz() {
  const tuval = document.getElementById("grafik");
  if (!tuval || !D.sunucu) return;
  const s = D.sunucu;
  const pencereMs = ARALIK_MS[s.ayar.grafikAraligi] ?? null;
  const simdi = Date.now();
  // Pencere SIMDIYE gore olculur: akis durdugunda pencere bosalir.
  const veri = pencere(D.gecmis, s.ayar.grafikAlani, pencereMs, pencereMs != null ? simdi : null);
  const a = alanlar().find((x) => x.anahtar === s.ayar.grafikAlani);
  grafikCiz(tuval, {
    veri,
    birim: a?.birim || "",
    simdi,
    esikMs: s.kopuklukEsigiMs || 20000,
    yerel: yerel(),
    imlecX: D.imlecX,
    S: S()
  });
  istatistigiDoldur(veri.ys);
}

/** Dort esit sutun; birim secim kutusunda yazdigi icin burada tekrarlanmaz. */
function istatistigiDoldur(ys) {
  const kap = document.getElementById("grafik-istatistik");
  if (!kap) return;
  kap.textContent = "";
  // Bos pencerede grafik zaten "olcum yok" yazar; ayni bilgi iki kez durmaz.
  if (!ys.length) return;
  let en = Infinity, eb = -Infinity, top = 0;
  for (const v of ys) {
    if (v < en) en = v;
    if (v > eb) eb = v;
    top += v;
  }
  [[S().EN_DUSUK, kisaSayi(en)], [S().EN_YUKSEK, kisaSayi(eb)], [S().ORTALAMA, kisaSayi(top / ys.length)],
    [S().OLCUM_SAYISI, String(ys.length)]].forEach(([ad, deger]) => {
    const d = el("div");
    d.append(el("div", "deger", deger), el("div", "ad", ad));
    kap.append(d);
  });
}

// ---------------------------------------------------------------- kayit

/**
 * Kayit (Android: KayitEkrani). Iki bagimsiz kayit: olcum (tum alanlar) ve
 * GNSS (saniyede bir, yalnizca gercek fix); ikisi ayni anda acik olabilir.
 * Ust seritteki KAYIT ve GNSS rozetleri buraya getirir.
 */
function kayitSayfasi() {
  const k = el("div", "sayfa");
  const s = D.sunucu, kayit = s.kayit, gnss = s.gnss;

  // ------------------------------------------------------------ olcum kaydi
  k.append(baslik(S().OLCUM_KAYDI, "ilk"));
  const l = satirlar();
  l.append(durumSatiri(kayit.acik ? S().KAYIT_SURUYOR(kayit.ad) : S().KAYIT_KAPALI, kayit.acik, "/api/kayit"));
  if (kayit.acik) {
    l.append(bilgiSatiri(S().YAZILAN_OLCUM_SATIRI, String(kayit.satir)));
    l.append(bilgiSatiri(S().HAM_KAYIT_SATIRI, String(kayit.hamSatir)));
  }
  if (kayit.hata) l.append(bilgiSatiri(S().HATA, kayit.hata));
  const ar = el("div", "satir");
  ar.append(el("div", "ad", S().KAYIT_ARALIGI), sayiGirisi("kayit-araligi", s.ayar.kayitAraligi, 0, (v) => {
    ayarDegistir({ kayitAraligi: v });
    bildir(S().KAYIT_ARALIGI_GUNCELLENDI);
  }));
  l.append(ar);
  k.append(l, bilgiNotu("olcum-kaydi", S().OLCUM_KAYDI_ACIKLAMA));

  // ------------------------------------------------------------ GNSS kaydi
  k.append(baslik(S().GNSS_KAYDI));
  const g = satirlar();
  g.append(durumSatiri(gnss.acik ? S().GNSS_SURUYOR(gnss.ad) : S().GNSS_KAPALI, gnss.acik, "/api/gnsskayit"));
  if (gnss.acik) {
    g.append(bilgiSatiri(S().YAZILAN_FIX_SATIRI, String(gnss.satir)));
    g.append(bilgiSatiri(S().KONUM_BOSLUGU,
      gnss.bosluk > 0 ? S().BOSLUK_OZETI(gnss.bosluk, Math.round(gnss.enUzunBosluk)) : S().YOK));
  }
  g.append(bilgiSatiri(S().CIHAZIN_KONUMU, gnss.konumVar ? gnss.sonKonum
    : gnss.konumsuzSn > 0 ? S().KONUM_GELMIYOR_SURE(gnss.konumsuzSn) : S().KONUM_GELMIYOR));
  const ek = s.ek || [];
  g.append(bilgiSatiri(S().CIHAZIN_EK_ALANLARI, ek.length
    ? ek.map((e) => e.anahtar).join(", ") + " (" + S().KAYDEDILIYOR + ")"
    : S().CIHAZ_GONDERMIYOR));
  if (gnss.hata) g.append(bilgiSatiri(S().HATA, gnss.hata));
  k.append(g);
  if (!gnss.konumVar) {
    const u = uyari(S().KONUM_YOK_UYARISI);
    u.classList.add("ust-bosluk");
    k.append(u);
  }
  k.append(bilgiNotu("gnss", S().GNSS_ACIKLAMA(s.ayar.gondermeAraligi)));

  // ------------------------------------------------------------ oturum dosyalari
  const bs = el("div", "baslik-satiri");
  const bd = el("div", "dugmeler");
  bd.append(dugme(S().KLASORU_AC, null, () => gonder("/api/klasor"), true),
    dugme(S().LISTEYI_TAZELE, null, oturumlariYukle, true));
  bs.append(baslik(S().OTURUM_DOSYALARI), bd);
  k.append(bs);
  const o = satirlar();
  if (!D.oturumlar.length) o.append(bosSatir(S().KAYIT_DOSYASI_YOK));
  else D.oturumlar.forEach((x) => o.append(oturumSatiri(x)));
  k.append(o, bilgiNotu("dosyalar", S().DOSYALAR_ACIKLAMA));
  return k;
}

function durumSatiri(metin, acik, yol) {
  const r = el("div", "satir");
  r.append(el("div", "ad", metin));
  r.append(acik
    ? dugme(S().DURDUR, "tehlike", async () => { await gonder(yol, { ac: false }); oturumlariYukle(); }, true)
    : dugme(S().BASLAT, "vurgu", async () => { await gonder(yol, { ac: true }); oturumlariYukle(); }, true));
  return r;
}

function oturumSatiri(o) {
  const r = el("div", "satir dikey");
  r.append(el("div", "cihaz-adi", o.ad));
  r.append(el("div", "soluk-kucuk",
    (o.ad.startsWith("gnss_") ? S().GNSS_IZI + " · " : "") + o.tarih + " · " + boyutMetni(o.boyut)));
  const d = el("div", "dugmeler ust-8");
  const ad = encodeURIComponent(o.ad);
  d.append(indirme("CSV", "/api/dosya?ad=" + ad));
  if (o.ham) d.append(indirme(S().HAM, "/api/dosya?ad=" + encodeURIComponent(o.ham)));
  // Hem gnss_ dosyalarinda hem olcum kaydinda konum kolonu vardir.
  d.append(dugme(S().IZ, "vurgu", () => izAc(o.ad), true));
  d.append(indirme("GPX", "/api/gpx?ad=" + ad), indirme("GeoJSON", "/api/geojson?ad=" + ad));
  r.append(d);
  return r;
}

/** Kayit sayfasinda gorunen her seyin ozeti: degismediyse sayfa yeniden kurulmaz. */
function kayitImzasi(s) {
  return JSON.stringify([s.kayit, s.gnss, s.ayar.kayitAraligi, s.ayar.gondermeAraligi,
    (s.ek || []).map((e) => e.anahtar), D.oturumlar]);
}

// ---------------------------------------------------------------- terminal

/**
 * Terminal (Android: TerminalEkrani): gelen ve giden her satir, hazir
 * komutlar, gonderme araligi ve elle AT komutu. Konsol HER IKI temada da
 * koyudur ve satirlari cevrilmez.
 */
function terminalSayfasi() {
  const k = el("div", "sayfa terminal");
  const s = D.sunucu;
  k.append(baslik(S().CIHAZ_KOMUTLARI, "ilk"));
  const dgm = el("div", "dugmeler");
  dgm.append(dugme(S().CIHAZ_BILGISI, null, async () => {
    const y = await gonder("/api/bilgi");
    if (!y?.tamam) bildir(S().KOMUT_CIHAZ_YOK);
  }, true));
  dgm.append(dugme(S().SAATI_AYARLA, null, async () => {
    const y = await gonder("/api/saat");
    bildir(y?.tamam ? S().SAAT_KOMUTU_GONDERILDI : S().KOMUT_CIHAZ_YOK);
  }, true));
  k.append(dgm);

  const l = satirlar("ust-10");
  const r = el("div", "satir");
  const giris = el("input", "giris sayi");
  giris.id = "gonderme-araligi";
  giris.type = "text";
  giris.inputMode = "numeric";
  giris.maxLength = 5;
  giris.value = D.aralikTaslak ?? String(s.ayar.gondermeAraligi);
  giris.addEventListener("input", () => {
    giris.value = giris.value.replace(/[^0-9]/g, "");
    D.aralikTaslak = giris.value;
  });
  const uygula = async () => {
    const v = parseInt(giris.value.trim(), 10);
    if (!Number.isInteger(v) || v < 0) { bildir(S().GECERLI_SANIYE); return; }
    D.aralikTaslak = null;
    const y = await gonder("/api/gonderme", { saniye: v });
    bildir(y?.tamam ? S().ARALIK_UYGULANDI(v) : S().KOMUT_CIHAZ_YOK);
  };
  giris.addEventListener("keydown", (e) => { if (e.key === "Enter") uygula(); });
  r.append(el("div", "ad", S().GONDERME_ARALIGI), giris, dugme(S().UYGULA, null, uygula, true));
  l.append(r);
  k.append(l, bilgiNotu("terminal", S().TERMINAL_ACIKLAMA));

  k.append(baslik(S().KONSOL));
  const konsol = el("div");
  konsol.id = "konsol";
  D.gunluk.forEach((g) => konsol.append(konsolSatiri(g)));
  k.append(konsol);

  const ks = el("div", "komut-satiri");
  const kg = el("input", "giris");
  kg.id = "komut-girisi";
  kg.type = "text";
  kg.placeholder = S().KOMUT_IPUCU;
  kg.autocomplete = "off";
  kg.spellcheck = false;
  kg.value = D.komutTaslak;
  kg.addEventListener("input", () => { D.komutTaslak = kg.value; });
  const yolla = async () => {
    const m = kg.value.trim();
    if (!m) return;
    kg.value = "";
    D.komutTaslak = "";
    const y = await gonder("/api/komut", { komut: m });
    if (!y?.tamam) bildir(S().KOMUT_CIHAZ_YOK);
  };
  kg.addEventListener("keydown", (e) => { if (e.key === "Enter") yolla(); });
  ks.append(kg, dugme(S().GONDER, "vurgu", yolla));
  k.append(ks);
  return k;
}

/** Konsol satiri: gonderilen vurgu renginde, programin notlari ("* ") soluk. */
function konsolSatiri(g) {
  const sinif = g.tx ? "tx" : g.text.startsWith("* ") ? "sis" : null;
  return el("div", sinif, g.saat + (g.tx ? " > " : " ") + g.text);
}

function konsoluDibeIndir() {
  const k = document.getElementById("konsol");
  if (k) k.scrollTop = k.scrollHeight;
}

// ---------------------------------------------------------------- GNSS izi

async function izAc(ad) {
  bildir(S().IZ_OKUNUYOR);
  try {
    const y = await (await fetch("/api/iz?ad=" + encodeURIComponent(ad))).json();
    if (y.hata) {
      bildir(S().IZ_OKUNAMADI + ": " + izHataMetni(S(), y.hata));
      return;
    }
    D.iz = y;
    bildirimiKapat();
    ciz();
  } catch (e) {
    bildir(S().IZ_OKUNAMADI);
  }
}

function izKapat() {
  D.iz = null;
  ciz();
}

const mesafeMetni = (m) => (m >= 1000 ? sabitOndalik(m / 1000, 2) + " km" : sabitOndalik(m, 1) + " m");

/**
 * GNSS izi (Android: IzEkrani). Cizim harita dosemesi kullanmaz: hicbir
 * konum verisi bilgisayardan cikmaz. Istatistikler ve GPX ciktisi eskisi
 * gibidir; yalnizca bicim uygulamanin geri kalaniyla aynidir.
 */
function iziCiz() {
  const ortu = document.getElementById("iz-ortu");
  if (!D.iz) {
    ortu.classList.add("gizli");
    ortu.textContent = "";
    return;
  }
  const kaydirma = ortu.querySelector(".iz-sayfa")?.scrollTop ?? 0;
  ortu.textContent = "";
  ortu.classList.remove("gizli");
  const iz = D.iz, i = iz.istatistik;
  const kap = el("div", "iz-sayfa");
  const k = el("div", "sayfa");

  const ust = el("div", "iz-ust");
  const bas = el("div", "genis");
  bas.append(el("h2", null, S().GNSS_IZI), el("div", "alt", iz.ad + (iz.cihazId ? "  ·  " + iz.cihazId : "")));
  ust.append(bas, dugme(S().KAPAT, null, izKapat, true));
  k.append(ust);

  const kart = el("div", "kart ust-10");
  const tuval = el("canvas");
  tuval.id = "iz-tuval";
  kart.append(tuval);
  k.append(kart);

  const l = satirlar("ust-10");
  l.append(bilgiSatiri(S().NOKTA, String(i.nokta)));
  l.append(bilgiSatiri(S().BASLANGIC_BITIS, i.baslangic + "  →  " + i.bitis));
  l.append(bilgiSatiri(S().SURE, sabitOndalik(i.sureSn, 0) + " " + S().SN));
  l.append(bilgiSatiri(S().YOL_UZUNLUGU, mesafeMetni(i.uzunlukM)));
  l.append(bilgiSatiri(S().NET_YER_DEGISIMI, mesafeMetni(i.netMesafeM)));
  l.append(bilgiSatiri(S().ORTALAMA_HIZ, sabitOndalik(i.ortHizKmh, 2) + " km/h"));
  l.append(bilgiSatiri(S().EN_YUKSEK_HIZ, sabitOndalik(i.enHiz5snKmh, 2) + " km/h"));
  l.append(bilgiSatiri(S().EN_BUYUK_ADIM, sabitOndalik(i.enBuyukAdimM, 1) + " m",
    S().NOKTA_NOKTA_HIZ(sabitOndalik(i.enHizKmh, 1))));
  l.append(bilgiSatiri(S().KONUM_BOSLUGU, i.bosluk > 0
    ? S().IZ_BOSLUK(i.bosluk, Math.round(i.enUzunBoslukSn), Math.round(i.toplamBoslukSn))
    : S().KESINTISIZ_FIX));
  if (i.yukVar) {
    l.append(bilgiSatiri(S().YUKSEKLIK_BARO, sabitOndalik(i.yukEnAz, 1) + " – " + sabitOndalik(i.yukEnCok, 1) + " m"));
  }
  k.append(l);

  const d = el("div", "dugmeler ust-10");
  const ad = encodeURIComponent(iz.ad + ".csv");
  d.append(indirme("GPX", "/api/gpx?ad=" + ad, "vurgu"), indirme("GeoJSON", "/api/geojson?ad=" + ad, "vurgu"),
    indirme("CSV", "/api/dosya?ad=" + ad));
  k.append(d, bilgiNotu("iz", S().IZ_ACIKLAMA));

  kap.append(k);
  ortu.append(kap);
  kap.scrollTop = kaydirma;
  izTuvaliniCiz();
}

/**
 * Izi dosemesiz cizer (Android: IzCizimi). Enlem/boylam orta enlemin
 * kosinusuyle olceklenir; cihaz neredeyse sabitse gorus alani en az 20 m'ye
 * genisletilir. Konum gelmeyen aralik (olagan adimin 2,5 katindan, en az
 * 1,5 sn'den uzun ara) duz cizgiyle BIRLESTIRILMEZ: iki uc soluk kesik
 * cizgiyle baglanir. Baslangic bos, bitis dolu bir vurgu halkasidir
 * (yesil/kirmizi yalnizca baglanti durumunu anlatir).
 */
function izTuvaliniCiz() {
  const tuval = document.getElementById("iz-tuval");
  const iz = D.iz;
  if (!tuval || !iz) return;
  const oran = window.devicePixelRatio || 1;
  const G = tuval.clientWidth, Y = tuval.clientHeight;
  if (G < 10 || Y < 10) return;
  tuval.width = Math.round(G * oran);
  tuval.height = Math.round(Y * oran);
  const c = tuval.getContext("2d");
  c.setTransform(oran, 0, 0, oran, 0, 0);
  c.clearRect(0, 0, G, Y);
  const R = temaRenkleri();
  const yazi = "11px " + R.yazi;
  const n = iz.noktalar || [];
  c.font = yazi;
  c.textBaseline = "top";
  if (!n.length) {
    c.fillStyle = R.soluk;
    c.textAlign = "center";
    c.fillText(S().KONUM_VERISI_YOK, G / 2, Y / 2 - 6);
    return;
  }
  const enlemOrta = iz.istatistik.enlemOrta, boylamOrta = iz.istatistik.boylamOrta;
  const mBoylam = 111320 * Math.cos((enlemOrta * Math.PI) / 180);
  const xs = n.map((p) => (p[2] - boylamOrta) * mBoylam);
  const ys = n.map((p) => -(p[1] - enlemOrta) * 111320);
  // Olagan adim (ortanca): GNSS kaydinda 1 sn, olcum kaydinda gonderme araligi.
  const adimlar = [];
  for (let i = 1; i < n.length; i++) adimlar.push(n[i][0] - n[i - 1][0]);
  adimlar.sort((a, b) => a - b);
  const olagan = adimlar.length ? adimlar[Math.floor(adimlar.length / 2)] : 1000;
  const boslukEsigi = Math.max(1500, olagan * 2.5);

  const pay = 26, enAzAcik = 20;
  let xEn = Infinity, xEb = -Infinity, yEn = Infinity, yEb = -Infinity;
  for (let i = 0; i < n.length; i++) {
    xEn = Math.min(xEn, xs[i]); xEb = Math.max(xEb, xs[i]);
    yEn = Math.min(yEn, ys[i]); yEb = Math.max(yEb, ys[i]);
  }
  const olcek = Math.min((G - 2 * pay) / Math.max(xEb - xEn, enAzAcik), (Y - 2 * pay) / Math.max(yEb - yEn, enAzAcik));
  const ortaX = (xEn + xEb) / 2, ortaY = (yEn + yEb) / 2;
  const px = (i) => G / 2 + (xs[i] - ortaX) * olcek;
  const py = (i) => Y / 2 + (ys[i] - ortaY) * olcek;

  // Konumsuz araliklar: soluk kesik cizgi.
  c.strokeStyle = R.soluk;
  c.lineWidth = 1;
  c.setLineDash([6, 5]);
  c.beginPath();
  for (let i = 1; i < n.length; i++) {
    if (n[i][0] - n[i - 1][0] > boslukEsigi) { c.moveTo(px(i - 1), py(i - 1)); c.lineTo(px(i), py(i)); }
  }
  c.stroke();
  c.setLineDash([]);
  // Iz.
  c.strokeStyle = R.vurgu;
  c.lineWidth = 1.4;
  c.lineJoin = "round";
  c.beginPath();
  for (let i = 0; i < n.length; i++) {
    if (i === 0 || n[i][0] - n[i - 1][0] > boslukEsigi) c.moveTo(px(i), py(i)); else c.lineTo(px(i), py(i));
  }
  c.stroke();
  // Seyrek izde noktalar da gorunsun.
  const nokta = (x, y, r) => { c.beginPath(); c.arc(x, y, r, 0, Math.PI * 2); c.fill(); };
  if (n.length <= 400) {
    c.fillStyle = R.vurgu;
    c.globalAlpha = 0.55;
    for (let i = 0; i < n.length; i++) nokta(px(i), py(i), 1.5);
    c.globalAlpha = 1;
  }
  // Baslangic: bos halka; bitis: dolu nokta.
  const son = n.length - 1;
  c.fillStyle = R.yuzey;
  nokta(px(0), py(0), 4.5);
  c.strokeStyle = R.vurgu;
  c.lineWidth = 1.6;
  c.beginPath(); c.arc(px(0), py(0), 4.5, 0, Math.PI * 2); c.stroke();
  c.fillStyle = R.vurgu;
  nokta(px(son), py(son), 4.5);
  c.fillStyle = R.murekkep2;
  c.textAlign = "left";
  c.fillText(S().BASLANGIC, px(0) + 7, py(0) - 18);
  c.fillText(S().BITIS, px(son) + 7, py(son) + 2);

  // Olcek cubugu: yuvarlak bir metre degeri secilir.
  const kabaMetre = Math.min(140, G * 0.33) / olcek;
  const basamak = Math.pow(10, Math.floor(Math.log10(kabaMetre)));
  const carpan = [1, 2, 5, 10].find((v) => kabaMetre / basamak <= v) || 10;
  const metre = basamak * carpan;
  const uzunluk = metre * olcek;
  const sx = 14, sy = Y - 14;
  c.strokeStyle = R.murekkep2;
  c.lineWidth = 1.5;
  c.beginPath();
  c.moveTo(sx, sy); c.lineTo(sx + uzunluk, sy);
  c.moveTo(sx, sy - 4); c.lineTo(sx, sy + 4);
  c.moveTo(sx + uzunluk, sy - 4); c.lineTo(sx + uzunluk, sy + 4);
  c.stroke();
  c.textBaseline = "middle";
  c.fillText(metre >= 1000 ? +(metre / 1000).toPrecision(6) + " km" : +metre.toPrecision(6) + " m", sx + uzunluk + 6, sy);

  if (iz.istatistik.uzunlukM < enAzAcik) {
    c.textAlign = "right";
    c.textBaseline = "top";
    c.fillStyle = R.soluk;
    c.fillText(S().NEREDEYSE_SABIT(sabitOndalik(iz.istatistik.uzunlukM, 1)), G - 12, 6);
  }
}

// ---------------------------------------------------------------- pencereler

/** Hakkinda ve kapatma onayi ayni perdeyi kullanir. */
function pencereleriCiz() {
  const ortu = document.getElementById("pencere-ortu");
  ortu.textContent = "";
  const p = D.kapatmaOnayi ? kapatmaPenceresi() : D.hakkindaAcik ? hakkindaPenceresi() : null;
  if (!p) { ortu.classList.add("gizli"); return; }
  ortu.classList.remove("gizli");
  ortu.append(p);
}

function pencereleriKapat() {
  D.hakkindaAcik = false;
  D.kapatmaOnayi = false;
  ciz();
}

/**
 * Hakkinda: gelistirici, surum, uyumlu cihaz yazilimi ve lisans. Surum elle
 * yazilmaz: programa derlemede verilir (yap.sh, Android versionName).
 */
function hakkindaPenceresi() {
  const p = el("div", "pencere");
  p.setAttribute("role", "dialog");
  p.onclick = (e) => e.stopPropagation();
  p.append(el("h2", null, S().HAKKINDA));
  const satir = (ad, deger) => {
    const r = el("div", "hakkinda-satir");
    r.append(el("span", "ad", ad), el("span", "deger", deger));
    p.append(r);
  };
  satir(S().GELISTIRICI, GELISTIRICI_ADI);
  satir(S().SURUM, D.sunucu?.surum || "-");
  satir(S().CIHAZ_YAZILIMI, CIHAZ_YAZILIMI_SURUMU);
  satir(S().LISANS, "MIT");
  p.append(el("div", "ayirac-cizgi"), el("div", "lisans", S().LISANS_OZETI));
  p.append(el("div", "telif", S().TELIF + " © " + TELIF_YILI + " " + GELISTIRICI_ADI));
  const alt = el("div", "pencere-alt");
  const tamam = el("button", "yazi-dugme", S().TAMAM);
  tamam.type = "button";
  tamam.onclick = pencereleriKapat;
  alt.append(tamam);
  p.append(alt);
  return p;
}

function kapatmaPenceresi() {
  const p = el("div", "pencere");
  p.setAttribute("role", "alertdialog");
  p.onclick = (e) => e.stopPropagation();
  p.append(el("h2", null, S().KAPATILSIN_MI), el("div", "govde", S().KAPATMA_ONAY));
  const alt = el("div", "pencere-alt");
  const vazgec = el("button", "yazi-dugme notr", S().VAZGEC);
  vazgec.type = "button";
  vazgec.onclick = pencereleriKapat;
  const kapat = el("button", "yazi-dugme tehlike", S().PROGRAMI_KAPAT);
  kapat.type = "button";
  kapat.onclick = programiKapat;
  alt.append(vazgec, kapat);
  p.append(alt);
  return p;
}

let akis = null;

async function programiKapat() {
  D.kapatmaOnayi = false;
  D.kapandi = true;
  akis?.close();
  await gonder("/api/cikis");
  const k = document.getElementById("kapandi");
  k.textContent = S().KAPANDI;
  k.classList.remove("gizli");
}

// ---------------------------------------------------------------- cizim

function sekmeleriCiz() {
  const n = document.getElementById("sekmeler");
  n.textContent = "";
  if (!D.sunucu) { n.classList.add("gizli"); return; }
  n.classList.remove("gizli");
  [[S().PANEL, IKON.panel], [S().GRAFIK, IKON.grafik(22)], [S().KAYIT, IKON.kayit], [S().TERMINAL, IKON.terminal]]
    .forEach(([ad, ikon], i) => {
      const b = el("button", i === D.sekme ? "secili" : null);
      b.type = "button";
      b.append(simge(ikon), el("span", null, ad));
      b.onclick = () => sekmeSec(i);
      n.append(b);
    });
}

function sekmeSec(i) {
  if (D.sekme !== i) document.getElementById("icerik").scrollTop = 0;
  D.sekme = i;
  D.imlecX = null;
  if (i === SEKME_KAYIT) oturumlariYukle();
  ciz();
}

/** Acik sayfanin cizildigi durumun ozeti; degismediyse sayfa yeniden kurulmaz. */
function sayfaImzasi() {
  const s = D.sunucu;
  if (!s) return "";
  const ortak = [dil(), D.sekme];
  switch (D.sekme) {
    case SEKME_PANEL:
      return JSON.stringify([ortak, s.son?.ham, s.son?.tarih, s.ble.durum, s.ble.kullanilabilir, s.ble.hata,
        s.ble.sinyal, s.ble.sinyalOkunamiyor, s.cihazWifiKapali,
        s.kayit.hata, sessizMetni(s), s.cihazId, s.cihazSaati, s.ek, s.alanlar]);
    case SEKME_GRAFIK:
      return JSON.stringify([ortak, alanlar().map((a) => [a.anahtar, a.var, a.birim, a.grafik]),
        s.ayar.grafikAlani, s.ayar.grafikAraligi]);
    case SEKME_KAYIT:
      return JSON.stringify([ortak, kayitImzasi(s)]);
    default:
      return JSON.stringify([ortak, s.ayar.gondermeAraligi]);
  }
}

// Sayfa yeniden kurulurken kullanici bir alana yaziyorsa yazdigi metin, odak
// ve imlec konumu korunur.
function odakDurumu() {
  const e = document.activeElement;
  if (!e || e.tagName !== "INPUT" || !e.id) return null;
  return { id: e.id, deger: e.value, bas: e.selectionStart, son: e.selectionEnd };
}

function odakGeriYukle(d) {
  if (!d) return;
  const e = document.getElementById(d.id);
  if (!e) return;
  e.value = d.deger;
  e.focus();
  try { e.setSelectionRange(d.bas, d.son); } catch (_) { /* bazi giris turleri desteklemez */ }
}

function sayfayiKur() {
  const icerik = document.getElementById("icerik");
  const kaydirma = icerik.scrollTop;
  const odak = odakDurumu();
  icerik.textContent = "";
  if (D.sunucu) {
    icerik.append([panelSayfasi, grafikSayfasi, kayitSayfasi, terminalSayfasi][D.sekme]());
  }
  D.imza = sayfaImzasi();
  icerik.scrollTop = kaydirma;
  odakGeriYukle(odak);
  if (D.sekme === SEKME_GRAFIK) grafigiCiz();
  if (D.sekme === SEKME_TERMINAL) konsoluDibeIndir();
}

/** Her seyi bastan cizer (sekme, dil, tema degisimi, not acma/kapama). */
function ciz() {
  temaUygula();
  document.documentElement.lang = dil();
  menuKapat();
  seridiCiz();
  sekmeleriCiz();
  sayfayiKur();
  cekmeceyiCiz();
  pencereleriCiz();
  iziCiz();
}

// Sayfa yeniden kurulurken fare basiliysa mousedown ile mouseup farkli DOM
// dugumlerine duser ve tiklama hic olusmaz. Basili tutuldugu surece yeniden
// kurma ertelenir; birakilinca bir sonraki guncelleme isler.
let fareBasili = false;
let fareZamani = null;
document.addEventListener("mousedown", () => {
  fareBasili = true;
  // mouseup kacarsa (dugme pencere disinda birakilirsa) bayrak takili kalmasin.
  clearTimeout(fareZamani);
  fareZamani = setTimeout(() => { fareBasili = false; }, 2000);
});
const fareBirakildi = () => { fareBasili = false; clearTimeout(fareZamani); };
document.addEventListener("mouseup", fareBirakildi);
window.addEventListener("blur", fareBirakildi);

/** Yeni durum ya da olcum: yalnizca degisen yerler tazelenir. */
function tazele() {
  seridiCiz();
  if (fareBasili) return;
  if (sayfaImzasi() !== D.imza) sayfayiKur();
  else if (D.sekme === SEKME_GRAFIK) grafigiCiz();
  if (D.cekmeceAcik) cekmeceyiCiz();
}

// ---------------------------------------------------------------- veri yolu

function gecmiseEkle(p) {
  const g = D.gecmis;
  const n = g.ms.length;
  g.ms.push(p.ms);
  g.kopuk.push(!!p.kopuk);
  const anahtarlar = new Set([...Object.keys(g.seri), ...Object.keys(p.sayi || {})]);
  for (const k of anahtarlar) {
    const seri = g.seri[k] || (g.seri[k] = []);
    const bas = g.basamak[k] || (g.basamak[k] = []);
    const oz = g.ozel[k] || (g.ozel[k] = []);
    while (seri.length < n) seri.push(null);
    while (bas.length < n) bas.push(-1);
    const v = p.sayi?.[k];
    if (v === undefined) {
      seri.push(null);
      bas.push(-1);
    } else {
      seri.push(v);
      const b = p.basamak?.[k] ?? -1;
      bas.push(b);
      if (b === -2) oz[n] = p.olcum?.deger?.[k];
    }
  }
  const fazla = g.ms.length - GECMIS_SINIRI;
  if (fazla > 0) {
    g.ms.splice(0, fazla);
    g.kopuk.splice(0, fazla);
    for (const d of [g.seri, g.basamak, g.ozel]) for (const k of Object.keys(d)) d[k].splice(0, fazla);
  }
}

async function gecmisiYukle() {
  D.gecmisYukleniyor = true;
  D.bekleyenOlcumler = [];
  try {
    const y = await (await fetch("/api/gecmis")).json();
    // Seyrek ozel metinler ({sira: metin}) diziye cevrilir.
    const ozel = {};
    for (const [k, harita] of Object.entries(y.ozel || {})) {
      const a = [];
      for (const [i, m] of Object.entries(harita)) a[Number(i)] = m;
      ozel[k] = a;
    }
    D.gecmis = { ms: y.ms || [], seri: y.seri || {}, basamak: y.basamak || {}, ozel, kopuk: y.kopuk || [] };
    // Yukleme surerken gelen olcumlerden gecmiste olmayanlar eklenir.
    const sonMs = D.gecmis.ms.length ? D.gecmis.ms[D.gecmis.ms.length - 1] : -Infinity;
    D.bekleyenOlcumler.filter((p) => p.ms > sonMs).forEach(gecmiseEkle);
  } catch (e) { /* program yanit vermiyor: akis yeniden baglaninca tazelenir */ }
  D.gecmisYukleniyor = false;
  D.bekleyenOlcumler = [];
}

async function gunluguYukle() {
  try {
    D.gunluk = (await (await fetch("/api/gunluk")).json()) || [];
  } catch (e) { /* akis yeniden baglaninca tazelenir */ }
}

async function oturumlariYukle() {
  try {
    D.oturumlar = (await (await fetch("/api/oturumlar")).json()) || [];
    if (D.sekme === SEKME_KAYIT) tazele();
  } catch (e) { /* akis yeniden baglaninca tazelenir */ }
}

function akisiKur() {
  akis = new EventSource("/api/akis");
  akis.onopen = () => {
    // Program yeniden baslatilmis olabilir: gecmis, gunluk ve dosya listesi
    // bir kez yeniden okunur.
    Promise.all([gecmisiYukle(), gunluguYukle(), oturumlariYukle()]).then(ciz);
  };

  akis.addEventListener("durum", (e) => {
    const s = JSON.parse(e.data);
    const ilk = !D.sunucu || D.sunucuYok;
    bekleyenAyarlariUygula(s);
    D.sunucu = s;
    D.sunucuYok = false;
    const acikti = D.cekmeceAcik;
    cekmeceKurali(s);
    if (ilk || acikti !== D.cekmeceAcik || dil() !== document.documentElement.lang) ciz();
    else tazele();
  });

  // Yeni olcum: gecmis sunucudan yeniden CEKILMEZ, yerel diziye eklenir.
  akis.addEventListener("olcum", (e) => {
    const p = JSON.parse(e.data);
    if (D.gecmisYukleniyor) D.bekleyenOlcumler.push(p);
    else gecmiseEkle(p);
    if (D.sunucu) D.sunucu.son = p.olcum;
    tazele();
  });

  akis.addEventListener("gunluk", (e) => {
    const g = JSON.parse(e.data);
    D.gunluk.push(g);
    if (D.gunluk.length > GUNLUK_SINIRI) D.gunluk.shift();
    const konsol = document.getElementById("konsol");
    if (!konsol) return;
    // Kullanici son satiri goruyorduysa en alta inilir; yukari kaydirip eski
    // satirlari okuyorsa konumu korunur.
    const dipte = konsol.scrollTop + konsol.clientHeight >= konsol.scrollHeight - 30;
    konsol.append(konsolSatiri(g));
    while (konsol.childElementCount > GUNLUK_SINIRI) konsol.firstChild.remove();
    if (dipte) konsol.scrollTop = konsol.scrollHeight;
  });

  akis.onerror = () => {
    if (D.kapandi) { akis.close(); return; }
    // EventSource kendisi yeniden baglanir; serit bu arada durumu soyler.
    D.sunucuYok = true;
    seridiCiz();
  };
}

// ---------------------------------------------------------------- olaylar

document.addEventListener("click", menuKapat);
document.getElementById("ortu").addEventListener("click", (e) => {
  if (e.target.id === "ortu") cekmeceyiAc(false);
});
document.getElementById("pencere-ortu").addEventListener("click", (e) => {
  if (e.target.id === "pencere-ortu") pencereleriKapat();
});
document.addEventListener("keydown", (e) => {
  if (e.key !== "Escape") return;
  if (document.getElementById("acik-menu")) menuKapat();
  else if (D.kapatmaOnayi || D.hakkindaAcik) pencereleriKapat();
  else if (D.iz) izKapat();
  else if (D.cekmeceAcik) cekmeceyiAc(false);
});
window.addEventListener("resize", () => {
  menuKapat();
  if (D.sekme === SEKME_GRAFIK) grafigiCiz();
  if (D.iz) izTuvaliniCiz();
});

// Zaman ekseni simdiye uzar: grafik saniyede bir tazelenir (yalnizca
// gorunurken). Kayit sayfasindaki dosya listesi bes saniyede bir okunur.
setInterval(() => {
  if (!document.hidden && D.sekme === SEKME_GRAFIK && !fareBasili) grafigiCiz();
}, 1000);
setInterval(() => {
  if (!document.hidden && D.sekme === SEKME_KAYIT) oturumlariYukle();
}, 5000);

ciz();
akisiKur();
