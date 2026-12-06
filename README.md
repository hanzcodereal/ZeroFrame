# Zero Frame

Aplikasi Android untuk memantau dan mengoptimasi perangkat saat bermain game, dibuat oleh **Hanz Dev Official**.

- Dashboard telemetri: CPU, RAM, suhu, dan baterai
- Boost dan focus mode, overlay mengambang, serta quick chat
- Perekam layar dan screenshot
- Daftar profil game, widget, dan tile quick settings
- Cek update lewat GitHub Releases

## Developer

- Telegram: https://t.me/hanzdevoffc
- Dukung pengembangan: https://saweria.co/hanzreally

## Build APK di GitHub

1. Push kode ke repo GitHub. Nama repo bawaan: `hanzcodereal/ZeroFrame`.
2. Buka tab **Actions**, pilih **Build Zero Frame APK**, lalu klik **Run workflow**. Workflow ini hanya jalan manual.
3. Hasil build (`ZeroFrame-1.0.0.apk`) dipublish di **Releases** dengan tag `v1.0.0`.

Saat dijalankan di GitHub Actions, nama repo diambil otomatis dari `GITHUB_REPOSITORY`, sehingga cek update selalu mengarah ke repo tempat build dijalankan. Repo juga bisa diganti dari pengaturan Update di dalam aplikasi.

## Build lokal

```
./gradlew :app:assembleRelease
```

Release APK ditandatangani dengan `zeroframe.keystore` di root proyek. Jika file itu tidak ada, Gradle memakai `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD` dari environment.

Catatan: keystore rilis saat ini tertanam di `.github/workflows/build-apk.yml`. Sebelum repo dibuka untuk publik, pindahkan ke GitHub Secrets dan ganti kuncinya.
