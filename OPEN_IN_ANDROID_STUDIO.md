# Membuka proyek ini di Android Studio

Panduan ini untuk Windows. Semua langkah juga berlaku di macOS dan Linux.

## Yang dibutuhkan

| Hal | Versi |
|---|---|
| Android Studio | **Rabbit 3 (2026.2.3)** atau yang lebih baru. Versi terlama yang bisa: Quail 4. |
| Android SDK Platform | **Android 37.1** (`platforms;android-37.1`) |
| SDK Build-Tools | **36.0.0** |
| JDK | Bawaan Android Studio. Tidak perlu memasang JDK lain. |
| Gradle | 9.6.0. Terunduh sendiri lewat wrapper. |
| Android Gradle Plugin | 9.5.3. Terunduh sendiri. |

Cara memasang paket SDK: **Tools > SDK Manager**.

1. Tab **SDK Platforms**: centang **Show Package Details**, lalu pilih **Android SDK Platform 37.1**.
2. Tab **SDK Tools**: centang **Show Package Details**, lalu pilih **36.0.0** di bawah Android SDK Build-Tools.
3. Klik **Apply**.

Biasanya Android Studio menawarkan paket yang kurang saat sync pertama. Cukup klik tautannya.

## Membuka proyek

1. Clone repo. Pilih folder dengan path pendek, misalnya `C:\dev\bowls`.
   ```
   git clone https://github.com/dirazerita/Lawn-Bowls-Measure-and-Score---AS.git C:\dev\bowls
   ```
2. Di Android Studio pilih **File > Open**, lalu pilih folder yang berisi `settings.gradle.kts`. Jangan pilih folder `app`.
3. Tunggu sampai sync selesai. Sync pertama mengunduh semua library, jadi butuh internet.
4. Android Studio membuat `local.properties` dengan `sdk.dir` secara otomatis. Untuk debug tidak ada isian lain.

## Menjalankan aplikasi

1. Pilih konfigurasi **app** di toolbar. Konfigurasi ini muncul sendiri setelah sync.
2. Pilih HP atau emulator dengan Android 8.0 (API 26) ke atas.
3. Klik tombol **Run** yang hijau.

Build debug memakai ID iklan contoh dari Google, jadi aman untuk diklik.

Mengukur butuh HP asli dengan kamera belakang dan sensor kemiringan. Di emulator, kamera dan papan skor tetap bisa dicoba. Agar emulator dianggap datar, jalankan `adb emu sensor set acceleration 0:0:9.81`.

Untuk melihat layar tanpa menjalankan aplikasi, buka `app/src/debug/kotlin/com/jodmdia/bowlsmeasure/preview/ScreenPreviews.kt`, lalu pilih **Split** atau **Design**. Preview komponen ada di `core/ui`.

## ID iklan dan keystore untuk rilis

Tulis nilai ini di `local.properties` di folder utama. File ini tidak ikut ke Git. Nama yang sama juga bisa dipakai sebagai environment variable.

```properties
ADMOB_APP_ID=ca-app-pub-...~...
ADMOB_BANNER_ID=ca-app-pub-.../...
ADMOB_INTERSTITIAL_ID=ca-app-pub-.../...
ADMOB_NATIVE_ID=ca-app-pub-.../...
ADMOB_REWARDED_ID=ca-app-pub-.../...

RELEASE_STORE_FILE=C:/kunci/bowls.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

Pakai garis miring `/` pada path, bukan `\`.

Belum punya keystore? Buat lewat **Build > Generate Signed App Bundle or APK > Android App Bundle > Create new**. Simpan file dan kata sandinya di tempat aman di luar folder proyek.

Kalau ada yang kosong, atau ID iklan masih contoh dari Google, build rilis berhenti dan menyebut nama yang kurang. Build debug tidak terpengaruh.

Firebase (Analytics dan Crashlytics) aktif kalau `google-services.json` ada di folder `app`. Ambil file itu dari Firebase Console untuk paket `com.jodmdia.bowlsmeasure`. Tanpa file itu aplikasi tetap jalan, hanya tanpa statistik.

## Membuat App Bundle yang sudah ditandatangani

Buka **Terminal** di Android Studio:

```
.\gradlew.bat :app:bundleRelease
```

Hasilnya: `app\build\outputs\bundle\release\app-release.aab`. File inilah yang diunggah ke Play Console.

Naikkan `versionCode` di `app/build.gradle.kts` untuk setiap unggahan baru.

## Lima galat sync yang paling mungkin

**1. `Failed to find target with hash string 'android-37.1'` atau `failed to find Build Tools revision 36.0.0`**
Paket SDK belum terpasang. Klik tautan pemasangan di panel Build, atau pasang lewat SDK Manager seperti di atas.

**2. `The project is using an incompatible version (AGP 9.5.3) of the Android Gradle plugin`**
Android Studio terlalu lama. Perbarui lewat **Help > Check for Updates** ke Rabbit 3 atau yang lebih baru. Jangan menurunkan versi AGP, karena library lain membutuhkannya.

**3. `SDK location not found`**
`local.properties` belum ada. Buat file itu di folder utama dengan satu baris, sesuai lokasi SDK di komputer Anda:
```properties
sdk.dir=C\:\\Users\\NAMA\\AppData\\Local\\Android\\Sdk
```

**4. `Could not resolve ...`, `Connection timed out`, atau `Received status code 429`**
Unduhan library gagal. Periksa internet, VPN, dan proxy (**Settings > Appearance & Behavior > System Settings > HTTP Proxy**), dan pastikan **Offline Mode** di panel Gradle mati. Lalu klik **Sync** lagi.

**5. `Unsupported class file major version` atau `Incompatible Gradle JVM`**
Gradle memakai JDK yang salah. Buka **Settings > Build, Execution, Deployment > Build Tools > Gradle**, lalu pilih **jbr** bawaan Android Studio di **Gradle JDK**.

Kalau masih gagal setelah salah satu langkah di atas: **File > Invalidate Caches > Invalidate and Restart**.
