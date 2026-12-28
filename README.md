<div align="center">
  <img src="./app/src/main/res/drawable/ic_launcher_logo.png" width="120" alt="Logo Zero Frame" />

  <h1>Zero Frame</h1>
  <p>Game booster Android ringan, dibuat dengan Kotlin dan Jetpack Compose.</p>

  <p>
    <img src="https://img.shields.io/badge/versi-2.0.0-0078FF?style=flat-square" alt="Versi 2.0.0" />
    <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
  </p>
</div>

## Fitur baru di 2.0.0

### Jendela mengambang
- Tombol **+** di panel mengambang untuk membuka aplikasi lain (misalnya WhatsApp) saat main game.

### Pembersih sampah
- Memindai dan menghapus file `.tmp` dan `.log`, cache thumbnail, folder kosong, unduhan tidak selesai, dan file APK.
- Membersihkan cache semua aplikasi lewat ADB.
- Konfirmasi sebelum menghapus.

### ADB
- Port pairing terdeteksi otomatis.
- Tombol tes koneksi dan peringatan saat Debug Nirkabel mati.

### Profil per game
- Kunci refresh rate.
- Boost ADB saat game dibuka, termasuk force-stop aplikasi latar dan compile speed profile.

### Rekam layar
- Jeda, lanjut, dan hitung mundur sebelum mulai.

### Pembaruan
- APK diunduh langsung dari GitHub Releases, hanya lewat HTTPS.

## Instalasi

1. Unduh APK terbaru dari halaman **Releases**.
2. Pasang di HP dengan Android 7.0 atau lebih baru.
3. Beri izin sesuai fitur yang dipakai.

## Catatan

- Jendela mengambang perlu opsi **Aktifkan jendela berformat bebas** di Opsi Pengembang, lalu restart HP. Sebagian HP tetap membukanya layar penuh.
- Pembersih sampah perlu izin **akses semua file**.
- Update dari 1.0.0 akan mereset data di database, misalnya daftar game.

## Build

Jalankan workflow **Build Zero Frame APK** secara manual di tab Actions.

## Developer

**Hanz Dev Official**

[Telegram](https://t.me/hanzdevoffc) · [Traktir kopi](https://saweria.co/hanzreally)
