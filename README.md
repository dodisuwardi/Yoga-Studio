# Yoga Studio — Aplikasi Android Database Siswa Yoga

Aplikasi Android native (Kotlin) untuk mengelola **siswa**, **kelompok kelas**, **jadwal**, dan **pembayaran** studio yoga.
Tidak memakai library tambahan: hanya Android SDK + SQLite bawaan, dan UI dibuat langsung dari kode, tanpa XML layout.

## Fitur

| Tab | Isi |
|---|---|
| 🏠 Beranda | Tanggal hari ini, jumlah siswa aktif, jumlah kelas, total iuran bulan ini, jumlah yang belum lunas, jadwal hari ini, daftar siswa belum lunas (ketuk = catat bayar, tekan lama = kirim pengingat WhatsApp) |
| 🧘 Siswa | Cari nama/telepon, filter aktif/nonaktif & kelas, status bayar bulan ini (Lunas / Kurang Rp x / Belum bayar). Ketuk = detail + riwayat bayar + tombol WhatsApp, tekan lama = edit |
| 👥 Kelas | Kelompok kelas: nama, level, instruktur, kapasitas, biaya/bulan. Kalau kelas sudah penuh, siswa baru tidak bisa dimasukkan |
| 📅 Jadwal | Jadwal mingguan per hari. Ada cek bentrok kelompok, ruang, dan instruktur yang sama |
| 💰 Bayar | Pembayaran per periode (bulan iuran), total per bulan, metode Tunai/Transfer/QRIS/E-wallet. Tekan lama = kirim kwitansi via WhatsApp |
| ⋮ Menu | Nama studio, Backup / Restore database (.db), Export CSV siswa & pembayaran (bisa dibuka Excel) |

## Cara build

1. Buka folder `YogaStudio` di **Android Studio** (Ladybug / Meerkat atau yang lebih baru) lewat *File → Open*.
2. Tunggu Gradle sync selesai. Gradle 8.14.3, AGP 8.10.1, dan Kotlin 2.1.21 akan diunduh otomatis.
   Kalau Android Studio menawarkan upgrade AGP, boleh diterima.
3. Colokkan HP (USB debugging aktif), lalu klik **Run ▶**.
4. Untuk file APK: *Build → Build App Bundle(s)/APK(s) → Build APK(s)*.
   Hasilnya ada di `app/build/outputs/apk/debug/app-debug.apk` dan bisa disalin ke HP lalu di-install.

Lewat command line (dengan Android SDK terpasang dan `ANDROID_HOME` sudah diset):

```
./gradlew assembleDebug
```

Minimal **Android 8.0 (API 26)**.

## Struktur kode

```
app/src/main/java/id/yoga/studio/
├── Db.kt              Model data + SQLiteOpenHelper + semua query (CRUD, cek bentrok, CSV, validasi backup)
├── Ui.kt              Warna, format Rupiah/tanggal, helper Form dialog, RowAdapter, WhatsApp
├── Screen.kt          Kelas dasar layar & ListScreen (filter + list + tombol +)
├── MainActivity.kt    Tab bawah, menu, backup/restore/export
├── DashboardScreen.kt
├── SiswaScreen.kt
├── KelasScreen.kt
├── JadwalScreen.kt
└── BayarScreen.kt     termasuk formBayar() & kwitansi()
```

## Skema database (`yoga.db`)

```
kelompok   (id, nama, level, instruktur, kapasitas, biaya, catatan)
siswa      (id, nama, telepon, email, tgl_lahir, tgl_daftar, kelompok_id → kelompok [SET NULL], aktif, catatan)
jadwal     (id, kelompok_id → kelompok [CASCADE], hari 1..7, jam_mulai, jam_selesai [menit], lokasi)
pembayaran (id, siswa_id → siswa [CASCADE], tanggal, periode 'YYYY-MM', jumlah [Rupiah, integer], metode, keterangan)
```

Catatan desain:
- Uang disimpan sebagai **INTEGER rupiah** (tanpa float), dan jam sebagai **menit** sejak 00:00.
- Status bayar dihitung dari jumlah pembayaran di periode berjalan dibandingkan biaya kelas siswa.
- WAL dimatikan supaya backup cukup menyalin satu file `.db`.
- Kalau nanti skema diubah, naikkan versi di `DbHelper` (`SQLiteOpenHelper(..., 1)`) dan isi `onUpgrade` dengan `ALTER TABLE`.

## Catatan

- Data tersimpan **lokal di HP**. Lakukan *Backup database* secara rutin, lalu simpan filenya di Google Drive atau komputer.
- Build `release` sementara ditandatangani dengan debug key. Buat keystore sendiri (*Build → Generate Signed Bundle/APK*) sebelum aplikasi dibagikan luas.
