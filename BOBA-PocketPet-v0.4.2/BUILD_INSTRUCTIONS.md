# Build
Android Studio: buka folder ini, tunggu sync, lalu Build > Build APK(s).
Terminal (JDK 17, Android SDK 35, Gradle 8.9): `gradle wrapper --gradle-version 8.9 && ./gradlew assembleDebug`
APK: app/build/outputs/apk/debug/app-debug.apk

`gradle-wrapper.jar` dan skrip `gradlew` belum disertakan; perintah di atas membuatnya.

## GitHub (unggah ZIP apa adanya)
Buat `.github/workflows/apk.yml` di akar repositori:

```yaml
name: Build APK
on: [push, workflow_dispatch]
jobs:
  apk:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - run: unzip -o BOBA-PocketPet-v0.4.2.zip
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: 17 }
      - uses: gradle/actions/setup-gradle@v4
        with: { gradle-version: "8.9" }
      - run: gradle -p BOBA-PocketPet-v0.4.2 testDebugUnitTest assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: boba-apk
          path: BOBA-PocketPet-v0.4.2/app/build/outputs/apk/debug/app-debug.apk
```

## Pasang dan uji di ponsel
1. Unduh artefak boba-apk, ekstrak, pasang app-debug.apk (izinkan sumber tersebut).
2. Hapus versi debug lama dulu jika pemasangan ditolak (kunci tanda tangan CI berbeda tiap build).
3. Beri izin overlay, nyalakan BOBA. Jika diblokir: Info aplikasi > titik tiga > Izinkan setelan terbatas.
4. Uji: ketuk, dua kali, tekan lama, usap pendek, geser, rotasi, kunci/buka layar, cabut izin.
5. Biarkan 30 menit lalu cek memori di Setelan atau Android Studio Profiler.
