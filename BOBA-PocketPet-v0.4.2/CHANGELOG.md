# 0.4.2
- Bug kritis: cache gradien tetap tumbuh tanpa batas (napas, telinga, kaki), meski 0.4/0.4.1 menyatakan sudah diperbaiki. Kini satu gradien per pasangan warna.
- Gestur: usapan diputuskan saat jari diangkat, jadi geser tidak lagi memicu reaksi elus.
- Lifecycle: animasi dan polling berhenti di layar kunci; lanjut saat dibuka.
- Izin notifikasi hanya diminta jika belum diberikan.
- Build: unit test aturan gestur; workflow menjalankannya.

## Batasan
- gradle-wrapper.jar dan gradlew tidak disertakan (dibuat oleh workflow).
- Keyboard dan tombol aplikasi lain tidak dideteksi.
- Deteksi aplikasi memakai polling 3 detik (UsageStats tidak menyediakan event).
- Ketuk tunggal tertunda sekitar 0,3 detik untuk membedakan ketuk ganda.
- Sistem bisa menolak restart service otomatis pada Android baru.
- Perubahan kepadatan layar butuh BOBA dinyalakan ulang.

# 0.4.1
## Bug ditemukan dan diperbaiki
1. Izin overlay dicabut saat berjalan tidak ditangani: service kini berhenti (dicek tiap 3 detik saat layar aktif).
2. Layar terkunci di tengah sentuhan bisa membekukan perpindahan otomatis.
3. Rotasi layar bisa menggeser posisi pilihan pengguna.
4. removeView/updateViewLayout/unregisterReceiver bisa crash: kini diamankan.
5. Sakelar ON/OFF basi setelah "Sembunyikan" dari notifikasi.
6. Layar utama tidak bisa digulir (kontrol bisa terpotong di layar pendek).
7. Alokasi string dan list di setiap frame animasi.
8. Launcher dicari ulang tiap 3 detik; data aplikasi lama tersisa setelah akses dicabut.
9. API AppOps usang di Android 10+.
10. Memori Gradle untuk CI dinaikkan.

## Belum diselesaikan
- Keyboard tidak terdeteksi.
- Usapan yang panjang dianggap geser dan mematikan pindah otomatis.
- Animasi tetap berjalan di layar kunci (layar menyala, overlay tersembunyi).
- Tidak ada unit test dan ikon launcher.
- gradle-wrapper.jar tidak disertakan.

## Hasil build dan uji
- gradle assembleDebug: gagal, exit 127 (Gradle dan Android SDK tidak tersedia). Tidak ada APK.
- Kompilasi Kotlin, unit test, uji perangkat: tidak dijalankan.
- Keseimbangan kurung, parsing XML/YAML: lolos.
