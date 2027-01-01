"""Prints the newest stable version of each Google Maven artifact we use. Run on CI or any machine."""
import re, sys, urllib.request
BASE = "https://dl.google.com/dl/android/maven2/"
ARTS = """com.android.application:com.android.application.gradle.plugin
androidx.compose:compose-bom
androidx.activity:activity-compose
androidx.core:core-ktx
androidx.core:core-splashscreen
androidx.lifecycle:lifecycle-runtime-compose
androidx.lifecycle:lifecycle-viewmodel-compose
androidx.navigation:navigation-compose
androidx.hilt:hilt-navigation-compose
androidx.hilt:hilt-lifecycle-viewmodel-compose
androidx.room:room-runtime
androidx.datastore:datastore-preferences
androidx.datastore:datastore
androidx.camera:camera-core
androidx.camera:camera-compose
androidx.exifinterface:exifinterface
androidx.compose.material3:material3
androidx.compose.material3.adaptive:adaptive
androidx.window:window
androidx.appcompat:appcompat
androidx.profileinstaller:profileinstaller
androidx.benchmark:benchmark-macro-junit4
androidx.baselineprofile:androidx.baselineprofile.gradle.plugin
androidx.test:core
androidx.test:runner
androidx.test:rules
androidx.test.ext:junit
androidx.test.espresso:espresso-core
androidx.test.uiautomator:uiautomator
com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk
com.google.android.ump:user-messaging-platform
com.google.android.play:review
com.google.android.play:review-ktx
com.google.firebase:firebase-bom
com.google.gms:google-services
com.google.firebase:firebase-crashlytics-gradle""".split()
bad = re.compile(r"alpha|beta|rc|dev|snapshot|-m\d", re.I)
for a in ARTS:
    g, n = a.split(":")
    try:
        x = urllib.request.urlopen(BASE + g.replace(".", "/") + "/" + n + "/maven-metadata.xml", timeout=30).read().decode()
        v = [s for s in re.findall(r"<version>([^<]+)", x) if not bad.search(s)]
        print(f"{a}  {v[-1] if v else '-'}   ({', '.join(v[-4:])})")
    except Exception as e:
        print(a, "ERROR", e)
