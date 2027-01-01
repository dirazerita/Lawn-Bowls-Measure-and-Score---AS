#!/bin/bash
# Checks the release APK and bundle: no sample ad IDs, signed, 16 KB pages, sizes.
set -e
APK=app/build/outputs/apk/release/app-release.apk
AAB=app/build/outputs/bundle/release/app-release.aab
BT=$ANDROID_HOME/build-tools/$(ls "$ANDROID_HOME/build-tools" | sort -V | tail -1)
ls -l "$APK" "$AAB"
for f in "$APK" "$AAB"; do
  d=$(mktemp -d); unzip -q "$f" -d "$d"
  # Plain text in dex and bundle files, UTF-16 in the APK's binary manifest.
  if grep -rlaE "3940256099942544" "$d" || grep -rlaP "3\x009\x004\x000\x002\x005\x006\x000\x009\x009\x009\x004\x002\x005\x004\x004" "$d"; then echo "ERROR sample ad ID in $f"; exit 1; fi
  echo "RESULT no sample ad ID in $(basename "$f")"
  grep -rlaE "1111111111111111" "$d" | sed "s|$d/|  release ad ID in |"
  for so in $(find "$d" -name '*.so' -path '*64*'); do
    a=$(readelf -lW "$so" | awk '$1=="LOAD"{print $NF}' | sort -u | tr '\n' ' ')
    echo "  $(echo "$so" | sed "s|$d/||") LOAD align $a"
    for x in $a; do [ $((x)) -ge 16384 ] || { echo "ERROR $so is not aligned for 16 KB pages"; exit 1; }; done
  done
done
"$BT/apksigner" verify --print-certs "$APK" | head -2
"$BT/zipalign" -c -P 16 4 "$APK" && echo "RESULT zip alignment for 16 KB pages is fine"
"$BT/aapt2" dump badging "$APK" | grep -E "^package|sdkVersion|targetSdk|uses-permission|application-label:|locales"
