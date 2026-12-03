#!/usr/bin/env python3
"""Arayuz denetimi (ARAYUZ_YONERGESI 3.2, 3.3 ve 5).

Raporlananlar:
  1. Metinler sinifinda tanimli olup hicbir yerde kullanilmayan alanlar.
  2. Iki dil orneginde (MetinlerTr, MetinlerEn) eksik ya da fazla anahtarlar.
  3. Arayuz dosyalarinda Metinler disinda gomulu metin.
  4. ui/theme/Color.kt disinda sabit renk (Color(0x...), Color.White ...).

Calistirma (android klasorunden):  python3 -I araclar/arayuz_denetimi.py
Sorun yoksa 0, varsa 1 ile cikar.
"""

import re
import sys
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
KAYNAK = KOK / "app/src/main/java/com/quarka/hws1000"
METINLER = KAYNAK / "ui/Metinler.kt"
RENKLER = KAYNAK / "ui/theme/Color.kt"

# Gomulu metin denetiminin kapsami: arayuz dosyalari ve arayuze metin veren
# servis/etkinlik. Disarida tutulanlar:
#   Metinler.kt      metinlerin kendisi
#   HataMetinleri.kt alt katmanlarin teknik iletilerini Metinler'e esler;
#                    oradaki Turkce dizgiler esleme anahtaridir, ekranda gorunmez
#   theme/           renk ve tema tanimlari
METIN_KAPSAMI = [p for p in sorted((KAYNAK / "ui").glob("*.kt"))
                 if p.name not in ("Metinler.kt", "HataMetinleri.kt")]
METIN_KAPSAMI += [KAYNAK / "MerkezServisi.kt", KAYNAK / "AnaEtkinlik.kt"]

# Dile bagli olmayan teknik sozcukler (kisaltmalar, birimler). Buyuk harfli
# kisaltmalar (BLE, GNSS, CSV, GPX, HWS) ayrica serbesttir.
SERBEST_SOZCUK = {"GeoJSON", "dBm", "km", "h", "m", "KB", "MB", "B", "package"}
SERBEST_KALIPLAR = [
    re.compile(r"^AT[#+]"),                           # cihaz komutlari (AT##Info, AT+AutoSend=)
    re.compile(r"^[dMyHms :.]+$"),                    # tarih/saat kalibi
    re.compile(r"^[a-z]+(\.[A-Za-z0-9_]+)+$"),        # paket ve sinif adlari
    re.compile(r"^[a-z]+/[a-z0-9.+\-]+$"),            # MIME turu
    re.compile(r"^\.[a-z]+$"),                        # dosya uzantisi
    re.compile(r"^[A-Za-z0-9]+([_:\-][A-Za-z0-9]+)+$"),  # kimlik: kanal, kilit, gunluk etiketi
    re.compile(r"^[a-z]+_$"),                         # dosya adi oneki (gnss_)
]
# Bu satirlardaki dizgiler arayuze gitmez: lint bastirma adlari, logcat.
ATLANAN_SATIR = re.compile(r"@Suppress|@SuppressLint|\bLog\.[a-z]\(")
HARF2 = re.compile(r"[^\W\d_]{2,}", re.UNICODE)
SOZCUK = re.compile(r"[^\W\d_]+", re.UNICODE)


def teknik_mi(yalin: str) -> bool:
    if any(k.match(yalin) for k in SERBEST_KALIPLAR):
        return True
    sozcukler = SOZCUK.findall(yalin)
    return all(w in SERBEST_SOZCUK or w.isupper() for w in sozcukler)


def kotlin_dizgileri(kaynak: str):
    """(satir, metin) listesi. Sablon ifadeleri (${...}, $ad) \\x00 ile degistirilir;
    sablon icindeki ic dizgiler de ayrica listelenir. Yorumlar ve ham (\"\"\") dizgiler atlanir."""
    sonuc = []
    n = len(kaynak)

    def satir(i):
        return kaynak.count("\n", 0, i) + 1

    def dizgi(i):
        """i: acilis tirnaginin hemen sonrasi. (metin, kapanistan sonraki konum)."""
        bas = i
        tampon = []
        while i < n:
            c = kaynak[i]
            if c == "\\":
                tampon.append(kaynak[i:i + 2])
                i += 2
                continue
            if c == '"':
                sonuc.append((satir(bas), "".join(tampon)))
                return i + 1
            if c == "$" and i + 1 < n and kaynak[i + 1] == "{":
                i = ifade(i + 2)
                tampon.append("\x00")
                continue
            if c == "$" and i + 1 < n and (kaynak[i + 1].isalpha() or kaynak[i + 1] == "_"):
                j = i + 1
                while j < n and (kaynak[j].isalnum() or kaynak[j] == "_"):
                    j += 1
                tampon.append("\x00")
                i = j
                continue
            tampon.append(c)
            i += 1
        return i

    def ifade(i):
        derinlik = 1
        while i < n:
            c = kaynak[i]
            if kaynak.startswith('"""', i):
                i = kaynak.index('"""', i + 3) + 3
                continue
            if c == '"':
                i = dizgi(i + 1)
                continue
            if c == "'":
                i = karakter(i)
                continue
            if c == "{":
                derinlik += 1
            elif c == "}":
                derinlik -= 1
                if derinlik == 0:
                    return i + 1
            i += 1
        return i

    def karakter(i):
        # 'x' ya da '\x' ya da '\uXXXX'
        j = i + 1
        if j < n and kaynak[j] == "\\":
            j += 2
            while j < n and kaynak[j] != "'":
                j += 1
        else:
            j += 1
        return j + 1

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
        if kaynak.startswith('"""', i):
            j = kaynak.find('"""', i + 3)
            i = n if j < 0 else j + 3
            continue
        c = kaynak[i]
        if c == '"':
            i = dizgi(i + 1)
            continue
        if c == "'":
            i = karakter(i)
            continue
        i += 1
    return sonuc


def eslesen_parantez(metin: str, ac: int) -> int:
    """metin[ac] == '(' icin eslesen ')' konumu (dizgiler hesaba katilir)."""
    derinlik = 0
    i = ac
    dizgide = False
    while i < len(metin):
        c = metin[i]
        if dizgide:
            if c == "\\":
                i += 2
                continue
            if c == '"':
                dizgide = False
        else:
            if c == '"':
                dizgide = True
            elif c == "(":
                derinlik += 1
            elif c == ")":
                derinlik -= 1
                if derinlik == 0:
                    return i
        i += 1
    raise ValueError("eslesen parantez yok")


def metin_alanlari(kaynak: str):
    bas = kaynak.index("class Metinler(")
    son = eslesen_parantez(kaynak, bas + len("class Metinler"))
    return re.findall(r"^\s+val ([A-Z0-9_]+)\s*:", kaynak[bas:son], re.M)


def ornek_anahtarlari(kaynak: str, ad: str):
    bas = kaynak.index(f"val {ad} = Metinler(")
    ac = kaynak.index("(", bas + len(f"val {ad} = Metinler"))
    son = eslesen_parantez(kaynak, ac)
    return re.findall(r"^ {4}([A-Z0-9_]+)\s*=", kaynak[ac:son], re.M)


def main() -> int:
    sorunlar = []
    mkaynak = METINLER.read_text(encoding="utf-8")
    alanlar = metin_alanlari(mkaynak)
    alan_kumesi = set(alanlar)

    # 2. eksik / fazla anahtar
    for ad in ("MetinlerTr", "MetinlerEn"):
        anahtarlar = ornek_anahtarlari(mkaynak, ad)
        kume = set(anahtarlar)
        for a in sorted(alan_kumesi - kume):
            sorunlar.append(f"eksik anahtar: {ad}.{a}")
        for a in sorted(kume - alan_kumesi):
            sorunlar.append(f"fazla anahtar: {ad}.{a}")
        for a in sorted({x for x in anahtarlar if anahtarlar.count(x) > 1}):
            sorunlar.append(f"yinelenen anahtar: {ad}.{a}")

    # 1. kullanilmayan alan
    diger = [p.read_text(encoding="utf-8") for p in KAYNAK.rglob("*.kt") if p != METINLER]
    birlesik = "\n".join(diger)
    for a in alanlar:
        if not re.search(rf"\b{a}\b", birlesik):
            sorunlar.append(f"kullanilmayan alan: Metinler.{a}")

    # 3. gomulu metin
    for p in METIN_KAPSAMI:
        icerik = p.read_text(encoding="utf-8")
        satirlar = icerik.splitlines()
        for sat, metin in kotlin_dizgileri(icerik):
            yalin = metin.replace("\x00", " ").strip()
            if not HARF2.search(yalin) or teknik_mi(yalin):
                continue
            if ATLANAN_SATIR.search(satirlar[sat - 1]):
                continue
            sorunlar.append(f"gomulu metin: {p.relative_to(KOK)}:{sat}: \"{metin.replace(chr(0), '…')}\"")

    # 4. sabit renk
    renk = re.compile(r"Color\(0x|Color\.(White|Black|Red|Green|Blue|Yellow|Gray|Grey|Cyan|Magenta|LightGray|DarkGray)\b|parseColor\(")
    for p in sorted(KOK.glob("app/src/**/*.kt")):
        if p == RENKLER:
            continue
        for sat, s in enumerate(p.read_text(encoding="utf-8").splitlines(), 1):
            if renk.search(s.split("//")[0]):
                sorunlar.append(f"sabit renk: {p.relative_to(KOK)}:{sat}: {s.strip()}")

    print(f"Metinler: {len(alanlar)} alan, iki dil")
    print(f"Taranan arayuz dosyasi: {len(METIN_KAPSAMI)}")
    if sorunlar:
        print(f"\n{len(sorunlar)} sorun:")
        for s in sorunlar:
            print("  " + s)
        return 1
    print("Sorun yok: kullanilmayan alan, eksik anahtar, gomulu metin ve tema disi renk bulunmadi.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
