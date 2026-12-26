#!/usr/bin/env bash
# Vérifie que les bibliothèques natives 64 bits d'un bundle (.aab) ou d'un APK acceptent les pages
# mémoire de 16 Ko, exigées par Google Play pour les applis qui ciblent Android 15 ou plus.
# Usage : tools/check_16k.sh chemin/vers/app.aab
set -euo pipefail
archive="$1"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
unzip -q -o "$archive" '*/arm64-v8a/*.so' '*/x86_64/*.so' -d "$work" 2>/dev/null || true
bad=0
count=0
while IFS= read -r -d '' lib; do
    count=$((count + 1))
    # Chaque segment LOAD doit être aligné sur au moins 0x4000 (16 Ko).
    while read -r align; do
        if (( align < 16384 )); then
            echo "NON CONFORME : ${lib#"$work"/} (alignement $align)"
            bad=1
            break
        fi
    done < <(readelf -lW "$lib" | awk '$1 == "LOAD" { print strtonum($NF) }')
done < <(find "$work" -name '*.so' -print0)
echo "$count bibliothèques natives 64 bits vérifiées."
if (( bad )); then
    echo "Des bibliothèques refusent les pages de 16 Ko : Google Play rejettera ce bundle."
    exit 1
fi
echo "Toutes acceptent les pages de 16 Ko."
