// Tek olcunun cizgi grafigi. Android surumundeki ui/GrafikEkrani.kt (Grafik)
// ve ui/GrafikOlcek.kt'nin karsiligidir; iki arayuz ayni yerde boler, ayni
// ekseni ve ayni balonu cizer.
//
//  - Kesintisiz her olcum dizisi AYRI bir cizgidir. Baglanti koptugu, iki
//    olcum arasindaki sure esigi astigi ya da deger sayi olarak okunamadigi
//    yerde cizgi biter; bosluktan duz cizgi gecirilmez. Olcum gelmeyen sure
//    taranir, genis bosluga "veri yok" yazilir, bosluga bakan uclar noktayla
//    isaretlenir.
//  - Zaman ekseni SIMDIYE kadar uzar: akis durdugunda son olcumden sonraki
//    bos sure de gorunur (esigi astiginda o da taranir).
//  - Eksen adimi yazilan degerin cozunurlugunden kucuk olamaz (tam sayi
//    serilerde en az 1, ondaliklilarda en az 0,1): olcum neredeyse duz
//    oldugunda ayni sayi ust uste yazilmaz.
//  - Cizgi ince (1 px). Piksel sutunu basina en kucuk ve en buyuk deger
//    cizilir: 20.000 nokta da akici kalir, tek bir sicrama bile kaybolmaz.
//  - Imlec: fare grafigin uzerindeyken (dokunmatikte basili tutulurken) en
//    yakin olcume dikey kilavuz iner; balon degeri CIHAZIN YAZDIGI BICIMDE
//    ("51.70"), saati ve tarihiyle yazar. Imlec bosluktaysa "veri yok" der.
//  - Son noktanin ic dolgusu kartin yuzey rengidir (sabit beyaz acik temada
//    gorunmezdi).
//
// Renkler stil.css'teki tema degiskenlerinden okunur; burada sabit renk yoktur.

let renkOnbellek = null;

/** Etkin temanin cizim renkleri (onbellekli; tema degisince tazelenir). */
export function temaRenkleri() {
  if (renkOnbellek) return renkOnbellek;
  const s = getComputedStyle(document.documentElement);
  const v = (ad) => s.getPropertyValue(ad).trim();
  renkOnbellek = {
    vurgu: v("--vurgu"),
    cizgi: v("--cizgi"),
    soluk: v("--murekkep-3"),
    murekkep: v("--murekkep"),
    murekkep2: v("--murekkep-2"),
    yuzey: v("--yuzey"),
    yuzey2: v("--yuzey-2"),
    bosluk: v("--bosluk"),
    tek: v("--tek"),
    yazi: getComputedStyle(document.body).fontFamily
  };
  return renkOnbellek;
}

/** Tema degistiginde cagrilir. */
export function renkleriTazele() { renkOnbellek = null; }

// ---------------------------------------------------------------- bicimler

/** Sabit ondalikli yazim (Android: sabitOndalik — JS toFixed karsiligi). */
export function sabitOndalik(v, basamak) {
  return Number.isFinite(v) ? v.toFixed(basamak) : "-";
}

/** Istatistikler icin kisa sayi (Android: kisaSayi). */
export function kisaSayi(v) {
  if (!Number.isFinite(v)) return "---";
  const m = Math.abs(v);
  let s;
  if (m >= 1000) s = v.toFixed(1);
  else if (m >= 10) s = v.toFixed(2);
  else s = v.toFixed(3).replace(/0+$/, "").replace(/\.$/, "");
  return s === "-0" ? "0" : s;
}

const iki = (n) => String(n).padStart(2, "0");

/** "14:05:09" */
export function saatMetni(ms) {
  const d = new Date(ms);
  return iki(d.getHours()) + ":" + iki(d.getMinutes()) + ":" + iki(d.getSeconds());
}

function saatDakika(ms) {
  const d = new Date(ms);
  return iki(d.getHours()) + ":" + iki(d.getMinutes());
}

const ayBicimleri = new Map();
function ayAdi(ms, yerel, tur) {
  const k = yerel + tur;
  if (!ayBicimleri.has(k)) ayBicimleri.set(k, new Intl.DateTimeFormat(yerel, { month: tur }));
  return ayBicimleri.get(k).format(new Date(ms));
}

/** "1 Ara 14:05" (Android: "d MMM HH:mm"). */
function gunSaat(ms, yerel) {
  return new Date(ms).getDate() + " " + ayAdi(ms, yerel, "short") + " " + saatDakika(ms);
}

/** "1 Aralık 2026" (Android: "d MMMM yyyy"). */
function tarihUzun(ms, yerel) {
  const d = new Date(ms);
  return d.getDate() + " " + ayAdi(ms, yerel, "long") + " " + d.getFullYear();
}

function ayniGun(a, b) {
  const x = new Date(a), y = new Date(b);
  return x.getFullYear() === y.getFullYear() && x.getMonth() === y.getMonth() && x.getDate() === y.getDate();
}

/** Bugunse yalnizca saat, degilse gun de yazilir. */
export function kisaZaman(ms, simdi, yerel) {
  return ayniGun(ms, simdi) ? saatMetni(ms) : gunSaat(ms, yerel);
}

// ---------------------------------------------------------------- olcek

/** 1-2-5 adimli "guzel" adim: aralik yaklasik [hedef] parcaya bolunur. */
function guzelAdim(aralik, hedef = 4) {
  if (!(aralik > 0) || !Number.isFinite(aralik)) return 1;
  const kaba = aralik / hedef;
  const buyukluk = Math.pow(10, Math.floor(Math.log10(kaba)));
  const n = kaba / buyukluk;
  return (n < 1.5 ? 1 : n < 3 ? 2 : n < 7 ? 5 : 10) * buyukluk;
}

/** Yazilan degerin cozunurlugu: tam sayi serilerde 1, ondaliklilarda 0.1. */
const cozunurluk = (enCokBasamak) => (enCokBasamak > 0 ? 0.1 : 1);

/**
 * [enAz]..[enCok] veri araligi icin olcek (Android: eksenOlcegi). Adim
 * cozunurlukten KUCUK OLAMAZ; duz seri cozunurlugun birkac kati kadar
 * genisletilir; ust ve altta kucuk bir pay birakilir.
 */
export function eksenOlcegi(enAz, enCok, coz) {
  let alt = enAz, ust = enCok;
  if (ust - alt < coz) {
    const orta = (alt + ust) / 2;
    alt = orta - coz * 3;
    ust = orta + coz * 3;
  }
  const pay = (ust - alt) * 0.08;
  alt -= pay;
  ust += pay;
  // Kayan nokta gurultusu (0.30000000000000004) adimi bozmasin.
  const adim = Math.max(coz, Math.max(1, Math.round(guzelAdim(ust - alt) / coz)) * coz);
  const basamak = adim >= 1 - 1e-9 ? 0 : Math.ceil(-Math.log10(adim) - 1e-9);
  return { alt, ust, adim, basamak };
}

/** Izgara degerleri: adimin katlari, alt..ust icinde. */
function olcekDegerleri(o) {
  const k0 = Math.ceil(o.alt / o.adim - 1e-9);
  const k1 = Math.floor(o.ust / o.adim + 1e-9);
  const sonuc = [];
  for (let k = k0; k <= k1; k++) sonuc.push(k * o.adim);
  return sonuc;
}

/** 3 dakikadan kisa aralikta saniye, 24 saatten uzunda gun de yazilir. */
function zamanBicimi(aralikMs) {
  return aralikMs < 180000 ? "saniye" : aralikMs < 86400000 ? "dakika" : "gun";
}

// ---------------------------------------------------------------- pencere

/**
 * Secili olcunun noktalari (Android: Gecmis.pencere). Pencere [bitisMs]'ye
 * gore olculur (grafik SIMDIYI verir: akis durduysa pencere bosalir ve bu
 * grafikten anlasilir); null ise son ornege gore; [pencereMs] null ise tumu.
 *
 * Sayi olmayan ya da gelmeyen degerler cizilmez ama cizgiyi BOLER: sonraki
 * gecerli nokta yeni parcanin basidir. Kayitli kopukluk da ayni etkiyi yapar.
 */
export function pencere(g, anahtar, pencereMs, bitisMs) {
  const xs = [], ys = [], bs = [], oz = [], pb = [];
  const seri = g.seri[anahtar];
  const n = g.ms.length;
  let sonGecerli = -1;
  if (seri && n > 0) {
    const bas = g.basamak[anahtar] || [];
    const ozel = g.ozel[anahtar] || [];
    const dayanak = bitisMs ?? g.ms[n - 1];
    let kir = true;
    for (let j = 0; j < n; j++) {
      const v = seri[j];
      const gecerli = v != null && Number.isFinite(v);
      if (gecerli) sonGecerli = g.ms[j];
      if (pencereMs != null && dayanak - g.ms[j] > pencereMs) continue;
      if (g.kopuk[j]) kir = true;
      if (!gecerli) { kir = true; continue; }
      xs.push(g.ms[j]);
      ys.push(v);
      bs.push(bas[j] ?? -1);
      oz.push(ozel[j]);
      pb.push(kir);
      kir = false;
    }
  }
  return {
    xs, ys, pb,
    sonGecerliMs: sonGecerli,
    /** i. noktanin cihazdaki metni ("51.70" — "51.7" degil). */
    metin(i) {
      if (oz[i] != null) return oz[i];
      return bs[i] >= 0 ? ys[i].toFixed(bs[i]) : String(ys[i]);
    },
    /** i. degerin ondalik basamak sayisi (eksen cozunurlugu icin); bilinmiyorsa -1. */
    basamak(i) {
      if (bs[i] >= 0) return bs[i];
      const m = oz[i];
      if (m == null) return -1;
      const nokta = m.indexOf(".");
      return nokta < 0 ? 0 : m.length - nokta - 1;
    }
  };
}

/** Zamani [t]'ye en yakin noktanin sirasi (xs artan sirali). */
function enYakin(xs, t) {
  let alt = 0, ust = xs.length - 1;
  while (alt < ust) {
    const orta = (alt + ust) >>> 1;
    if (xs[orta] < t) alt = orta + 1; else ust = orta;
  }
  return alt > 0 && Math.abs(xs[alt - 1] - t) <= Math.abs(xs[alt] - t) ? alt - 1 : alt;
}

// ---------------------------------------------------------------- cizim

/** Tek olcumle acilan grafikte zaman ekseninin en kisa boyu. */
const EN_KISA_ARALIK_MS = 10000;

/**
 * @param {HTMLCanvasElement} tuval
 * @param {{veri: ReturnType<typeof pencere>, birim: string, simdi: number,
 *          esikMs: number, yerel: string, imlecX: number|null, S: object}} d
 */
export function grafikCiz(tuval, d) {
  const oran = window.devicePixelRatio || 1;
  const gEn = tuval.clientWidth;
  const gBoy = tuval.clientHeight;
  if (gEn < 10 || gBoy < 10) return;
  if (tuval.width !== Math.round(gEn * oran) || tuval.height !== Math.round(gBoy * oran)) {
    tuval.width = Math.round(gEn * oran);
    tuval.height = Math.round(gBoy * oran);
  }
  const R = temaRenkleri();
  const c = tuval.getContext("2d");
  c.setTransform(oran, 0, 0, oran, 0, 0);
  c.clearRect(0, 0, gEn, gBoy);
  const yazi = (boy, kalin, tek) => `${kalin ? "600 " : ""}${boy}px ${tek ? R.tek : R.yazi}`;
  c.textBaseline = "top";

  const { veri, simdi, S } = d;
  const xs = veri.xs, ys = veri.ys, n = xs.length;

  if (n === 0) {
    // Pencerede olcum yok: bu da bir bilgidir, acikca yazilir.
    c.textAlign = "center";
    const ust = veri.sonGecerliMs < 0 ? S.OLCU_VERISI_YOK : S.ARALIKTA_OLCUM_YOK;
    const altVar = veri.sonGecerliMs >= 0;
    let y = (gBoy - 16 - (altVar ? 20 : 0)) / 2;
    c.font = yazi(13);
    c.fillStyle = R.murekkep2;
    c.fillText(ust, gEn / 2, y);
    if (altVar) {
      c.font = yazi(12, false, true);
      c.fillStyle = R.soluk;
      c.fillText(S.SON_OLCUM(kisaZaman(veri.sonGecerliMs, simdi, d.yerel)), gEn / 2, y + 20);
    }
    return;
  }

  const sol = 54, sag = 10, ust = 10, alt = 26;
  const gen = gEn - sol - sag;
  const yuk = gBoy - ust - alt;

  let enAz = Infinity, enCok = -Infinity, enCokBasamak = 0;
  for (let i = 0; i < n; i++) {
    if (ys[i] < enAz) enAz = ys[i];
    if (ys[i] > enCok) enCok = ys[i];
    enCokBasamak = Math.max(enCokBasamak, veri.basamak(i));
  }
  const olcek = eksenOlcegi(enAz, enCok, cozunurluk(enCokBasamak));
  const x1 = Math.max(xs[n - 1], simdi);
  const x0 = Math.min(xs[0], x1 - EN_KISA_ARALIK_MS);
  const px = (t) => sol + ((t - x0) / (x1 - x0)) * gen;
  const py = (v) => ust + (1 - (v - olcek.alt) / (olcek.ust - olcek.alt)) * yuk;

  // Olcum gelmeyen sureler: parcalar arasi ve son olcumden simdiye.
  const bosluklar = [];
  for (let i = 1; i < n; i++) if (veri.pb[i]) bosluklar.push([xs[i - 1], xs[i]]);
  if (simdi - xs[n - 1] > d.esikMs) bosluklar.push([xs[n - 1], x1]);
  c.fillStyle = R.bosluk;
  for (const [b, e] of bosluklar) {
    const bx = px(b);
    c.fillRect(bx, ust, Math.max(px(e) - bx, 1), yuk);
  }

  // Izgara ve y etiketleri: adim yazilan degerin cozunurlugunden kucuk olmaz.
  c.lineWidth = 1;
  c.strokeStyle = R.cizgi;
  c.fillStyle = R.soluk;
  c.font = yazi(11, false, true);
  c.textAlign = "right";
  c.textBaseline = "middle";
  for (const v of olcekDegerleri(olcek)) {
    const y = Math.round(py(v)) + 0.5;
    c.beginPath(); c.moveTo(sol, y); c.lineTo(gEn - sag, y); c.stroke();
    c.fillText(v.toFixed(olcek.basamak), sol - 7, y);
  }
  c.textBaseline = "top";

  // Zaman etiketleri; ayni yazilacak olanlar tek birakilir.
  const bicim = zamanBicimi(x1 - x0);
  const adet = bicim === "gun" ? 3 : 4;
  let onceki = null;
  c.textAlign = "left";
  for (let i = 0; i < adet; i++) {
    const z = x0 + ((x1 - x0) * i) / (adet - 1);
    const metin = bicim === "saniye" ? saatMetni(z) : bicim === "dakika" ? saatDakika(z) : gunSaat(z, d.yerel);
    if (metin === onceki) continue;
    onceki = metin;
    const w = c.measureText(metin).width;
    c.fillText(metin, Math.min(Math.max(px(z) - w / 2, 0), gEn - w), gBoy - alt + 7);
  }

  // Yeterince genis bosluga "veri yok" yazilir.
  c.font = yazi(10.5);
  const bosG = c.measureText(S.VERI_YOK).width;
  for (const [b, e] of bosluklar) {
    const bx = px(b), ex = px(e);
    if (ex - bx >= bosG + 8) c.fillText(S.VERI_YOK, (bx + ex - bosG) / 2, ust + 4);
  }

  // Cizgi: her parca ayri yol; tek noktali parca nokta olarak.
  c.strokeStyle = R.vurgu;
  c.fillStyle = R.vurgu;
  c.lineWidth = 1;
  c.lineJoin = "round";
  c.lineCap = "round";
  const nokta = (x, y, r) => { c.beginPath(); c.arc(x, y, r, 0, Math.PI * 2); c.fill(); };
  let bas = 0;
  while (bas < n) {
    let son = bas;
    while (son + 1 < n && !veri.pb[son + 1]) son++;
    if (son === bas) {
      nokta(px(xs[bas]), py(ys[bas]), 1.8);
    } else {
      parcaCiz(c, xs, ys, bas, son, px, py);
    }
    bas = son + 1;
  }
  // Bosluga bakan uclar: bosluk cizim hatasi degil "veri yok" olarak okunur.
  for (let i = 1; i < n; i++) {
    if (!veri.pb[i]) continue;
    nokta(px(xs[i - 1]), py(ys[i - 1]), 1.8);
    nokta(px(xs[i]), py(ys[i]), 1.8);
  }
  // Son nokta; ic dolgusu kartin yuzeyi.
  const sx = px(xs[n - 1]), sy = py(ys[n - 1]);
  nokta(sx, sy, 3.2);
  c.fillStyle = R.yuzey;
  nokta(sx, sy, 1.4);

  // Imlec: farenin yatay konumu (dikey konum aranmaz; cizgiyi tam
  // tutturmak gerekmez). Imlec bosluktaysa olcume degil bosluga bakilir.
  if (d.imlecX == null) return;
  const fx = d.imlecX;
  const oranX = Math.min(Math.max((fx - sol) / gen, 0), 1);
  const tf = x0 + (x1 - x0) * oranX;
  const i = enYakin(xs, tf);
  const nx = px(xs[i]);
  const bosta = bosluklar.some(([b, e]) => tf > b && tf < e) && Math.abs(nx - fx) > 12;
  const kx = bosta ? Math.min(Math.max(fx, sol), sol + gen) : nx;
  c.save();
  c.globalAlpha = 0.6;
  c.strokeStyle = R.murekkep2;
  c.beginPath(); c.moveTo(Math.round(kx) + 0.5, ust); c.lineTo(Math.round(kx) + 0.5, ust + yuk); c.stroke();
  c.restore();
  const ny = py(ys[i]);
  let satirlar;
  if (bosta) {
    satirlar = [
      { metin: S.VERI_YOK, yazi: yazi(14, true), renk: R.murekkep2, boy: 18 },
      { metin: saatMetni(tf), yazi: yazi(12, false, true), renk: R.murekkep, boy: 16 },
      { metin: tarihUzun(tf, d.yerel), yazi: yazi(11), renk: R.soluk, boy: 14 }
    ];
  } else {
    c.fillStyle = R.yuzey2;
    nokta(nx, ny, 4.5);
    c.strokeStyle = R.vurgu;
    c.lineWidth = 1.4;
    c.beginPath(); c.arc(nx, ny, 4.5, 0, Math.PI * 2); c.stroke();
    c.lineWidth = 1;
    satirlar = [
      { metin: veri.metin(i) + (d.birim ? " " + d.birim : ""), yazi: yazi(15, true, true), renk: R.vurgu, boy: 19 },
      { metin: saatMetni(xs[i]), yazi: yazi(12, false, true), renk: R.murekkep, boy: 16 },
      { metin: tarihUzun(xs[i], d.yerel), yazi: yazi(11), renk: R.soluk, boy: 14 }
    ];
  }
  const icX = 10, icY = 6, ara = 1;
  let kutuG = 0;
  for (const s of satirlar) { c.font = s.yazi; kutuG = Math.max(kutuG, c.measureText(s.metin).width); }
  kutuG += icX * 2;
  const kutuY = satirlar.reduce((t, s) => t + s.boy, 0) + ara * 2 + icY * 2;
  // Balon imlecin altinda kalmasin: grafigin ust seridine, nokta
  // yukaridaysa alt seridine konur.
  const bx = Math.min(Math.max(kx - kutuG / 2, sol), Math.max(sol, gEn - kutuG));
  const by = !bosta && ny < ust + yuk / 2 ? ust + yuk - kutuY : ust;
  c.fillStyle = R.yuzey2;
  c.strokeStyle = R.cizgi;
  yuvarlakDikdortgen(c, bx, by, kutuG, kutuY, 8);
  c.fill();
  c.stroke();
  let ty = by + icY;
  c.textAlign = "center";
  for (const s of satirlar) {
    c.font = s.yazi;
    c.fillStyle = s.renk;
    c.fillText(s.metin, bx + kutuG / 2, ty + 1);
    ty += s.boy + ara;
  }
}

/**
 * Bir cizgi parcasi. Ekran genisliginden fazla nokta varsa her piksel
 * sutununda en kucuk ve en buyuk deger cizilir (yumusatma degildir: uc
 * degerler korunur, yalnizca ayni piksele dusen ara noktalar atlanir).
 */
function parcaCiz(c, xs, ys, bas, son, px, py) {
  c.beginPath();
  if (son - bas + 1 <= (px(xs[son]) - px(xs[bas]) + 1) * 2) {
    for (let i = bas; i <= son; i++) {
      if (i === bas) c.moveTo(px(xs[i]), py(ys[i])); else c.lineTo(px(xs[i]), py(ys[i]));
    }
    c.stroke();
    return;
  }
  let kova = null, kEn = 0, kEb = 0, ilk = true;
  const bosalt = () => {
    if (kova === null) return;
    if (ilk) { c.moveTo(kova, py(kEn)); ilk = false; } else c.lineTo(kova, py(kEn));
    c.lineTo(kova, py(kEb));
  };
  for (let i = bas; i <= son; i++) {
    const k = Math.trunc(px(xs[i]));
    if (k !== kova) {
      bosalt();
      kova = k; kEn = ys[i]; kEb = ys[i];
    } else {
      if (ys[i] < kEn) kEn = ys[i];
      if (ys[i] > kEb) kEb = ys[i];
    }
  }
  bosalt();
  c.stroke();
}

function yuvarlakDikdortgen(c, x, y, w, h, r) {
  c.beginPath();
  c.moveTo(x + r, y);
  c.arcTo(x + w, y, x + w, y + h, r);
  c.arcTo(x + w, y + h, x, y + h, r);
  c.arcTo(x, y + h, x, y, r);
  c.arcTo(x, y, x + w, y, r);
  c.closePath();
}
