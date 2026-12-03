#!/usr/bin/env python3
"""PC arayuz denetimi (ARAYUZ_YONERGESI 3.2, 3.3 ve 5).

Android'deki android/araclar/arayuz_denetimi.py'nin web karsiligi.

Raporlananlar:
  1. metinler.js'te tanimli olup hicbir yerde kullanilmayan anahtarlar ve
     kodda kullanilip tanimli olmayan anahtarlar.
  2. Iki dilde (tr, en) eksik, fazla ya da iki kez tanimli anahtarlar.
  3. Arayuz kodunda (uygulama.js, grafik.js) metinler.js disinda gomulu metin.
  4. stil.css'in tema bloklari (:root, .acik-tema) disinda sabit renk; JS ve
     HTML'de sabit renk (index.html'deki favicon veri adresi haric).

Calistirma (pc klasorunden):  python3 -I araclar/arayuz_denetimi.py
Sorun yoksa 0, varsa 1 ile cikar.
"""

import re
import sys
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
WEB = KOK / "web"
METINLER = WEB / "metinler.js"
STIL = WEB / "stil.css"
HTML = WEB / "index.html"

# Anahtar kullaniminin arandigi dosyalar.
KOD = [WEB / "uygulama.js", WEB / "grafik.js", WEB / "hatalar.js"]
# Gomulu metin denetiminin kapsami. Disarida tutulanlar:
#   metinler.js  metinlerin kendisi
#   hatalar.js   alt katmanlarin teknik iletilerini metinlere esler; oradaki
#                dizgiler esleme anahtaridir, ekranda gorunmez
METIN_KAPSAMI = [WEB / "uygulama.js", WEB / "grafik.js"]

# Dile bagli olmayan teknik sozcukler (kisaltmalar, birimler). Buyuk harfli
# kisaltmalar (BLE, GNSS, CSV, GPX, HWS, MIT) ayrica serbesttir.
SERBEST_SOZCUK = {"GeoJSON", "dBm", "km", "h", "m", "KB", "MB", "B"}
# Kodda gecen ama arayuz metni olmayan buyuk harfli sozcukler: HTTP basligi,
# klavye tuslari.
TEKNIK_SOZCUK = {"Content", "Type", "Escape", "Enter"}
SERBEST_KALIPLAR = [
    re.compile(r"^AT[#+]"),          # cihaz komutlari (AT##Info, AT+AutoSend=)
    re.compile(r"^\s*<"),            # SVG/HTML parcasi (simgeler)
]
SOZCUK = re.compile(r"[^\W\d_]+", re.UNICODE)
BUYUK_SOZCUK = re.compile(r"\b[A-Z][a-z]{2,}\b")
ASCII_DISI_HARF = re.compile(r"[^\x00-\x7f]")
HARF = re.compile(r"[^\W\d_]", re.UNICODE)

# Metnin arayuze gittigi yerler: bu cagrilarin/atamalarin metin argumani
# hicbir zaman gomulu olamaz. (bilgiNotu'nun ilk argumani notun kimligidir,
# metinleri S()'ten gelir.)
ARAYUZ_YERLERI = [
    re.compile(r"\bel\(\s*(?:\"[^\"]*\"|'[^']*'|`[^`]*`)\s*,\s*[^,()]*,\s*$"),  # el(etiket, sinif, METIN
    re.compile(r"\b(?:dugme|rozet|bildir|uyari|baslik|bilgiSatiri|bosSatir|indirme|anahtarSatiri|"
               r"secimKutusu|fillText)\(\s*$"),
    re.compile(r"\.(?:textContent|title|placeholder|innerText)\s*=\s*$"),
]


def js_dizgileri(kaynak):
    """(satir, metin, onceki_kod) listesi. Yorumlar ve duzenli ifadeler atlanir;
    sablon dizgilerinde ${...} ifadeleri \\x00 ile degistirilir, icindeki
    dizgiler ayrica listelenir."""
    sonuc = []
    n = len(kaynak)

    def satir(i):
        return kaynak.count("\n", 0, i) + 1

    def onceki(i):
        bas = kaynak.rfind("\n", 0, i) + 1
        return kaynak[bas:i]

    def duz(i, tirnak):
        bas = i
        tampon = []
        while i < n:
            c = kaynak[i]
            if c == "\\":
                tampon.append(kaynak[i:i + 2])
                i += 2
                continue
            if c == tirnak:
                sonuc.append((satir(bas), "".join(tampon), onceki(bas - 1)))
                return i + 1
            tampon.append(c)
            i += 1
        return i

    def sablon(i):
        bas = i
        tampon = []
        while i < n:
            c = kaynak[i]
            if c == "\\":
                tampon.append(kaynak[i:i + 2])
                i += 2
                continue
            if c == "`":
                sonuc.append((satir(bas), "".join(tampon), onceki(bas - 1)))
                return i + 1
            if c == "$" and i + 1 < n and kaynak[i + 1] == "{":
                i = ifade(i + 2)
                tampon.append("\x00")
                continue
            tampon.append(c)
            i += 1
        return i

    def ifade(i):
        derinlik = 1
        while i < n:
            c = kaynak[i]
            if c in "\"'":
                i = duz(i + 1, c)
                continue
            if c == "`":
                i = sablon(i + 1)
                continue
            if c == "{":
                derinlik += 1
            elif c == "}":
                derinlik -= 1
                if derinlik == 0:
                    return i + 1
            i += 1
        return i

    def duzenli_ifade_mi(i):
        j = i - 1
        while j >= 0 and kaynak[j] in " \t":
            j -= 1
        return j < 0 or kaynak[j] in "(,=:[!&|?{};\n" or kaynak[max(0, j - 5):j + 1].endswith("return")

    def duzenli_ifade(i):
        sinif = False
        i += 1
        while i < n:
            c = kaynak[i]
            if c == "\\":
                i += 2
                continue
            if c == "[":
                sinif = True
            elif c == "]":
                sinif = False
            elif c == "/" and not sinif:
                i += 1
                while i < n and kaynak[i].isalpha():
                    i += 1
                return i
            elif c == "\n":
                return i
            i += 1
        return i

    i = 0
    while i < n:
        if kaynak.startswith("//", i):
            j = kaynak.find("\n", i)
            i = n if j < 0 else j
            continue
        if kaynak.startswith("/*", i):
            j = kaynak.find("*/", i + 2)
            i = n if j < 0 else j + 2
            continue
        c = kaynak[i]
        if c in "\"'":
            i = duz(i + 1, c)
            continue
        if c == "`":
            i = sablon(i + 1)
            continue
        if c == "/" and duzenli_ifade_mi(i):
            i = duzenli_ifade(i)
            continue
        i += 1
    return sonuc


def teknik_mi(yalin):
    if any(k.match(yalin) for k in SERBEST_KALIPLAR):
        return True
    return all(w in SERBEST_SOZCUK or w.isupper() for w in SOZCUK.findall(yalin))


def dil_anahtarlari(kaynak, dil):
    """Dil blogundaki ust duzey anahtarlar (sirasiyla, tekrarlar dahil)."""
    bas = re.search(r"^  %s: \{$" % dil, kaynak, re.M)
    if not bas:
        return None
    son = re.search(r"^  \}", kaynak[bas.end():], re.M)
    blok = kaynak[bas.end(): bas.end() + (son.start() if son else len(kaynak))]
    return re.findall(r"^    ([A-Z][A-Z0-9_]*):", blok, re.M)


def main():
    sorunlar = []
    metin = METINLER.read_text(encoding="utf-8")

    # ---------------------------------------------------------- 2. iki dil
    tr = dil_anahtarlari(metin, "tr")
    en = dil_anahtarlari(metin, "en")
    if tr is None or en is None:
        print("metinler.js'te tr ve en bloklari bulunamadi.")
        return 1
    for ad, liste in (("tr", tr), ("en", en)):
        for k in sorted({k for k in liste if liste.count(k) > 1}):
            sorunlar.append(f"metinler.js [{ad}]: {k} iki kez tanimli")
    for k in sorted(set(tr) - set(en)):
        sorunlar.append(f"metinler.js: {k} Ingilizce blokta yok")
    for k in sorted(set(en) - set(tr)):
        sorunlar.append(f"metinler.js: {k} Turkce blokta yok")

    # ---------------------------------------------------------- 1. kullanim
    kullanilan = {}
    for dosya in KOD:
        for no, satir in enumerate(dosya.read_text(encoding="utf-8").splitlines(), 1):
            for k in re.findall(r"\bS(?:\(\))?\.([A-Z][A-Z0-9_]*)", satir):
                kullanilan.setdefault(k, f"{dosya.name}:{no}")
    for k in sorted(set(tr) - set(kullanilan)):
        sorunlar.append(f"metinler.js: {k} hicbir yerde kullanilmiyor")
    for k in sorted(set(kullanilan) - set(tr)):
        sorunlar.append(f"{kullanilan[k]}: {k} metinler.js'te tanimli degil")

    # ---------------------------------------------------------- 3. gomulu metin
    for dosya in METIN_KAPSAMI:
        for no, yalin, once in js_dizgileri(dosya.read_text(encoding="utf-8")):
            yalin_bos = yalin.replace("\x00", " ")
            if not HARF.search(yalin_bos) or teknik_mi(yalin_bos):
                continue
            neden = None
            if ASCII_DISI_HARF.search(yalin_bos):
                neden = "ASCII disi harf"
            elif any(w not in TEKNIK_SOZCUK for w in BUYUK_SOZCUK.findall(yalin_bos)):
                neden = "buyuk harfle baslayan sozcuk"
            elif any(y.search(once) for y in ARAYUZ_YERLERI):
                neden = "arayuze giden yerde"
            if neden:
                sorunlar.append(f"{dosya.name}:{no}: gomulu metin ({neden}): \"{yalin_bos}\"")

    # ---------------------------------------------------------- 4. renk
    # Adla verilen renkler: "white-space" gibi ozellik adlari renk sayilmaz.
    renk = re.compile(r"#[0-9a-fA-F]{3,8}\b|\brgba?\(|\bhsla?\(|(?<![-\w])(?:white|black|red|green|blue|yellow|"
                      r"gray|grey|orange|purple|pink|cyan|magenta)(?![-\w])")
    for dosya in KOD + [METINLER]:
        for no, yalin, _ in js_dizgileri(dosya.read_text(encoding="utf-8")):
            if renk.search(yalin):
                sorunlar.append(f"{dosya.name}:{no}: sabit renk: \"{yalin[:60]}\"")
    for no, satir in enumerate(HTML.read_text(encoding="utf-8").splitlines(), 1):
        if 'rel="icon"' in satir:
            continue  # favicon: kendi basina bir resim, tema rengi degil
        if renk.search(satir):
            sorunlar.append(f"index.html:{no}: sabit renk")
    # stil.css: renk degerleri yalnizca :root ve .acik-tema bloklarinda.
    css = re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), STIL.read_text(encoding="utf-8"), flags=re.S)
    blok_ici = None
    for no, satir in enumerate(css.splitlines(), 1):
        if blok_ici is None and re.match(r"^\s*(:root|\.acik-tema)\s*\{", satir):
            blok_ici = True
            continue
        if blok_ici and satir.strip().startswith("}"):
            blok_ici = None
            continue
        if blok_ici:
            continue
        if renk.search(satir):
            sorunlar.append(f"stil.css:{no}: tema bloklari disinda sabit renk: {satir.strip()}")

    if sorunlar:
        print("\n".join(sorunlar))
        print(f"\n{len(sorunlar)} sorun.")
        return 1
    print(f"Sorun yok: {len(tr)} anahtar iki dilde tanimli ve kullaniliyor; gomulu metin ve sabit renk yok.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
