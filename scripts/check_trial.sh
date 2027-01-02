#!/bin/bash
# Checks a trial APK: name, version, signature, 16 KB pages, and that it holds only Google's sample ad IDs.
# usage: check_trial.sh file.apk
set -e
APK=$1
BT=$ANDROID_HOME/build-tools/$(ls "$ANDROID_HOME/build-tools" | sort -V | tail -1)
echo "RESULT file $(basename "$APK") $(stat -c %s "$APK") bytes, sha256 $(sha256sum "$APK" | cut -d' ' -f1)"
"$BT/aapt2" dump badging "$APK" | grep -E "^package|^sdkVersion|^minSdk|targetSdk|application-label:|debuggable|native-code" | sed 's/^/RESULT /'
"$BT/aapt2" dump badging "$APK" | grep -q "name='com.jodmdia.bowlsmeasure.trial'"
if "$BT/aapt2" dump badging "$APK" | grep -q debuggable; then echo "ERROR debuggable"; exit 1; fi
"$BT/apksigner" verify --verbose --print-certs "$APK" | grep -E "^Verif|scheme|DN|SHA-256 digest" | sed 's/^/RESULT /'
d=$(mktemp -d); unzip -q "$APK" -d "$d"
ls -l "$d/assets/dexopt/baseline.prof"
echo "RESULT ad units in the code: $(grep -rhaoE "ca-app-pub-[0-9]{16}[/~][0-9]{10}" "$d" | sort -u | tr '\n' ' ')"
# The one with only zeros is an example in an error text of the ads library.
if grep -rhaoE "ca-app-pub-[0-9]{16}" "$d" | grep -vE "3940256099942544|0000000000000000"; then echo "ERROR an ad ID that is not Google's sample"; exit 1; fi
if find "$d" -name '*.jks' -o -name '*.keystore' -o -name 'local.properties' | grep .; then echo "ERROR a secret file"; exit 1; fi
for so in $(find "$d" -name '*.so' -path '*64*'); do
  for x in $(readelf -lW "$so" | awk '$1=="LOAD"{print $NF}' | sort -u); do [ $((x)) -ge 16384 ] || { echo "ERROR $so 16 KB"; exit 1; }; done
done
"$BT/zipalign" -c -P 16 4 "$APK" && echo "RESULT 16 KB pages fine"
