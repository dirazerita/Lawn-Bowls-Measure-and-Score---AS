#!/usr/bin/env bash
# Prints the public API of library classes that this project calls. Runs on CI, where Google Maven is reachable.
set -euo pipefail
base=https://dl.google.com/dl/android/maven2
dump() { # group artifact version classes-regex
  local path="${1//.//}/$2/$3/$2-$3" dir; dir=$(mktemp -d)
  if curl -sfo "$dir/a.aar" "$base/$path.aar"; then unzip -qo "$dir/a.aar" classes.jar -d "$dir"; else curl -sfo "$dir/classes.jar" "$base/$path.jar"; fi
  echo "##### $1:$2:$3"
  for c in $(unzip -l "$dir/classes.jar" | awk '{print $4}' | grep -E "$4" | grep -v '\$[0-9]' | sed 's/\.class$//'); do
    javap -public -cp "$dir/classes.jar" "${c//\//.}" | grep -v '^Compiled'
  done
}
ads=com.google.android.libraries.ads.mobile.sdk
dump $ads ads-mobile-sdk 1.7.0 'sdk/(MobileAds|initialization/Init[A-Za-z$]*|banner/(AdSize|AdView|BannerAd|BannerAdRequest\$Builder|BannerAdEventCallback)|common/(AdRequest\$Builder|AdLoadCallback|LoadAdError|FullScreenContentError)|interstitial/(InterstitialAd[A-Za-z$]*)|rewarded/[A-Za-z$]*|nativead/(NativeAd|NativeAdView|NativeAdLoader[A-Za-z$]*|NativeAdRequest\$Builder|NativeAdEventCallback|MediaView))\.class'
dump androidx.camera camera-camera2 1.7.0 'interop/[A-Za-z0-9$]*\.class'
dump androidx.camera camera-compose 1.7.0 'CameraXViewfinder[A-Za-z$]*\.class'
