#!/usr/bin/env bash
#
# HWS1000 Control Panel — PC surumu icin yapim betigi.
#
# Cikti: her isletim sistemi icin TEK dosya. Kurulum, calisma zamani,
# kutuphane gerekmez; arayuz dosyalari ikilinin icine gomulur.
#
#   ./yap.sh              -> linux + windows (64 bit)
#   ./yap.sh linux        -> yalnizca linux
#   ./yap.sh windows      -> yalnizca windows
#
# Surum numarasi elle yazilmaz: PC surumu Android'inkini izler
# (ARAYUZ_YONERGESI 4.4). Deger ../android/app/build.gradle.kts icindeki
# versionName'den okunur ve -ldflags ile programa yazilir.
#
set -euo pipefail
cd "$(dirname "$0")"

GO=${GO:-go}
command -v "$GO" >/dev/null 2>&1 || GO="$HOME/.local/go/bin/go"
command -v "$GO" >/dev/null 2>&1 || { echo "Go bulunamadi (GO=... ile yol verebilirsiniz)."; exit 1; }

AD="ZOGLAB-HWS1000-Panel"
CIKTI="cikti"
HEDEFLER=("${@:-linux windows}")
HEDEFLER=(${HEDEFLER[@]})

GRADLE="../android/app/build.gradle.kts"
SURUM=""
if [[ -f "$GRADLE" ]]; then
  SURUM=$(sed -n 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"\([^"]*\)".*/\1/p' "$GRADLE" | head -n 1)
fi
[[ -n "$SURUM" ]] || { echo "Surum okunamadi: $GRADLE icinde versionName yok." >&2; exit 1; }
echo "surum $SURUM (android versionName)"

# CGO kapali: tam durgun (static) ikili, hicbir sistem kutuphanesine
# bagimli degil. -s -w hata ayiklama tablolarini atar (~%30 kucuk dosya).
export CGO_ENABLED=0
BAYRAKLAR="-s -w -X main.surum=$SURUM"

"$GO" vet ./... && echo "go vet temiz"
"$GO" test ./... >/dev/null && echo "testler gecti"

for hedef in "${HEDEFLER[@]}"; do
  case "$hedef" in
    linux)
      echo "linux/amd64 derleniyor..."
      mkdir -p "$CIKTI/linux"
      GOOS=linux GOARCH=amd64 "$GO" build -trimpath -ldflags "$BAYRAKLAR" \
        -o "$CIKTI/linux/$AD" .
      chmod +x "$CIKTI/linux/$AD"
      cp OKUBENI.md "$CIKTI/linux/OKUBENI.txt"
      # Kisayol adi Ingilizcedir (ARAYUZ_YONERGESI 3.3); aciklamanin Turkcesi
      # Turkce masaustlerinde gorunur.
      cat > "$CIKTI/linux/$AD.desktop" <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=HWS1000 Control Panel
Comment=Control panel for the ZOGLAB HWS1000 handheld weather station
Comment[tr]=ZOGLAB HWS1000 el tipi meteoroloji istasyonu kontrol paneli
Terminal=false
Categories=Utility;
Icon=utilities-system-monitor
# %k = bu .desktop dosyasinin yolu. Konum bagimsizligi icin program,
# masaustu dosyasinin bulundugu klasorden calistirilir; yol bir arguman
# olarak gecirilir, boylece bosluklu klasor adlari da bozulmaz.
Exec=bash -c "cd \\"\\$(dirname \\"\\$1\\")\\" && exec ./ZOGLAB-HWS1000-Panel" hws1000 %k
DESKTOP
      chmod +x "$CIKTI/linux/$AD.desktop"
      ;;
    windows)
      echo "windows/amd64 derleniyor..."
      mkdir -p "$CIKTI/windows"
      # -H=windowsgui: cift tiklandiginda arkada siyah konsol penceresi
      # acilmaz. Acilis hatalari bunun yerine bir sistem penceresiyle
      # bildirilir (bkz. hata_windows.go).
      GOOS=windows GOARCH=amd64 "$GO" build -trimpath -ldflags "$BAYRAKLAR -H=windowsgui" \
        -o "$CIKTI/windows/$AD.exe" .
      cp OKUBENI.md "$CIKTI/windows/OKUBENI.txt"
      ;;
    *)
      echo "bilinmeyen hedef: $hedef" >&2
      exit 1
      ;;
  esac
done

echo
echo "Hazir:"
find "$CIKTI" -maxdepth 2 -type f \( -name "$AD*" -o -name "OKUBENI.txt" \) -printf "  %-52p %8s bayt\n" | sort
