# SeisRTTV — Real-Time Seismic Telemetry Viewer
> **Observatorium Pemantauan Telemetri Seismik Real-Time Berperforma Tinggi untuk Android, Tablet & Desktop**  
> *Dibuat oleh Yanuar Harry © 2026*

---

[![Android CI](https://img.shields.io/badge/Android%20CI-Release%20Build-emerald?logo=github-actions)](.github/workflows/android.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0+-purple?logo=kotlin)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue?logo=android)](https://developer.android.com/jetpack/compose)
[![SeedLink Protocol](https://img.shields.io/badge/SeedLink-TCP%2018000-orange)](docs/book/02_seedlink_miniseed_protocol.md)
[![MiniSEED](https://img.shields.io/badge/MiniSEED-2.4%20Standard-cyan)](docs/book/02_seedlink_miniseed_protocol.md)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Documentation](https://img.shields.io/badge/Docs-Official%20Handbook-teal)](BOOK.md)

---

## 📖 Ringkasan / Overview

**SeisRTTV** adalah aplikasi klien observatorium seismik profesional untuk perangkat Android, Tablet, dan Android Desktop. Aplikasi ini terhubung langsung ke server SeedLink global maupun lokal (seperti GEOFON GFZ Potsdam, IRIS, USGS, atau BMKG) melalui soket jaringan TCP port 18000 dan mendekode rekaman biner **MiniSEED 2.4** (kompresi Steim-1 dan Steim-2) secara langsung di perangkat secara *real-time*.

Dirancang khusus untuk operator observatorium, seismolog, peneliti kebumian, dan tim tanggap bencana yang membutuhkan osiloskop pemantauan gelombang seismik multi-stasiun berkecepatan tinggi, latensi rendah, dan hemat konsumsi baterai.

---

## ⚡ Fitur Utama (Key Features)

### 1. Mode 1 Stasiun 3 Komponen (Triaksial Otomatis)
- Saat operator hanya memilih 1 stasiun dari katalog server atau hanya mengimpor 1 file inventori XML stasiun, SeisRTTV secara otomatis mengaktifkan pemantauan 3 komponen (**Z**, **N**, **E**).
- Prioritas cerdas berjenjang: `SH?` (`SHZ, SHN, SHE`) default $\rightarrow$ fallback ke `BH?` (Broadband) $\rightarrow$ `HH?` (High-rate Broadband) $\rightarrow$ `EH?` (Extremely Short-period).
- Memungkinkan analisis polarisasi tiba gelombang gempa (gelombang P vertikal vs. gelombang S/Surface horizontal) secara simultan.

### 2. Ekspor Berkas MiniSEED (.mseed) Durasi Kustom (3-in-1)
- **Zero-RAM Footprint**: Menyimpan paket biner 512-byte mentah dari server SeedLink ke *rolling cache* penyimpanan internal (`RawMiniSeedDiskCache`), bebas dari risiko kehabisan memori (*Zero OOM*).
- **Durasi Kustom & Preset**: Pilihan durasi cepat (5m, 15m, 30m, 1 jam, 3 jam) dan input menit kustom manual.
- **Penggabungan Sinkron 3-in-1**: Pada mode 3 komponen, ketiga channel (**Z**, **N**, **E**) digabungkan dan diurutkan secara kronologis menjadi satu file `.mseed` tunggal.
- **Standar Seismologi Internasional**: Berkas hasil unduhan kompatibel langsung dengan piranti lunak standar seperti **ObsPy** (`read("station_3C.mseed")`), **SeisComP**, **SAC**, dan **Geopsy**.
- Disimpan menggunakan Android Storage Access Framework (`CreateDocument`) ke folder Download tanpa memerlukan izin penyimpanan berbahaya.

### 3. Pemantauan Hingga 60 Stasiun Simultan
- Mampu merender hingga 60 channel aktif secara bersamaan pada 60 fps stabil.
- Buffer ring kronologis 35 menit per stasiun dengan manajemen memori efisien.

### 4. Katalog Server Langsung & Impor SC3ML / StationXML
- **Katalog Tanpa XML**: Masukkan domain/IP server (mis. `geofon.gfz-potsdam.de`) dan tekan *Generate Stasiun dari Server* untuk mengambil ribuan stasiun via perintah `INFO STREAMS`.
- Pencarian dan filter jaringan (mis. GE, IA, IU), pemilihan stasiun, dan penggantian channel individual.
- Tombol **Kosongkan** (*Clear*) untuk membersihkan daftar katalog server tanpa menghapus stream aktif.
- **Impor XML Inventori**: Mendukung multi-file SC3ML dan FDSN StationXML lokal.

### 5. Auto-Reconnect Sadar-Jaringan dengan Resume Waktu Presisi
- Terintegrasi dengan Android `ConnectivityManager` untuk mendeteksi perubahan status jaringan seketika.
- Saat internet pulih, aplikasi secara otomatis meminta paket lanjutan dari stempel waktu terakhir (`lastEndTimeMs`) menggunakan perintah SeedLink `TIME` dengan overlap aman 1 detik, mencegah celah (*data gap*) dan lonjakan lag.

### 6. Filter DSP Seismik & Diagnosis Kualitas Sinyal
- **Preset Filter Butterworth**: Raw (tanpa filter), 0.5–5.0 Hz, 0.7–2.0 Hz, 1.0–10.0 Hz, dan Highpass >1.0 Hz.
- **Diagnosis Kesehatan Sensor per Komponen**: Inspeksi status kesehatan (BAIK, PERINGATAN, KRITIS), pembacaan amplitudo RMS, deteksi sinyal datar (*flatline*), kejenuhan digitizer (*clipping*), lonjakan elektronik (*spike*), dan pergeseran baseline DC offset.
- **Switcher Chip Komponen**: Berpindah inspeksi antar channel Z, N, dan E dengan satu ketukan.

### 7. Tata Letak Adaptif & Dukungan Android Desktop
- **Responsif**: Tampilan osiloskop vertikal untuk ponsel, panel samping (*side-by-side*) untuk tablet (lebar $\ge$ 840dp), dan mode Grid 2-kolom untuk layar lebar.
- **Pintasan Keyboard Fisik**:
  - `Spasi` (`Spacebar`): Mulai / Hentikan streaming.
  - `Panah Kiri` / `Panah Kanan`: Geser riwayat waktu UTC ke belakang atau maju.
  - `Esc`: Tutup dialog, panel samping inspektor, atau sheet konfigurasi.
  - `F1`: Buka jendela About & Buku Panduan Teknis.

### 8. Buku Panduan Lengkap & Ekspor PDF
- Dilengkapi buku panduan interaktif in-app 5 bab dalam dwibahasa (Bahasa Indonesia & English).
- Fitur ekspor buku resmi ke berkas PDF A4 siap cetak dengan tata letak profesional.

---

## 🏗️ Arsitektur & Struktur Proyek

```
app/src/main/java/com/example/seisrttv/
├── data/
│   ├── dsp/            # Ring buffer kronologis, filter DSP Butterworth, penganalisis kualitas sinyal
│   ├── docs/           # Repositori buku teknis & generator ekspor PDF A4
│   ├── miniseed/       # Dekoder biner MiniSEED 2.4 (Steim-1/2) & RawMiniSeedDiskCache
│   ├── model/          # Model data (SeismicTrace, StreamKey, TimeWindow, QualityReport)
│   ├── prefs/          # Persistensi preferensi (DataStore)
│   ├── seedlink/       # Klien soket TCP SeedLink, handshake HELLO, INFO STREAMS, perintah TIME/DATA
│   └── xml/            # Parser SC3ML / StationXML lokal
└── ui/
    ├── components/     # Komponen UI Compose (Osiloskop, TopBar, Dock, DetailSheet, AboutDialog)
    ├── i18n/           # Kamus dwibahasa lokal (Bahasa Indonesia & English)
    ├── screens/        # Layar utama SeisRTTV & Splash screen
    ├── theme/          # Palet warna observatorium geofisika Material 3 (Dark/Light mode)
    └── ScrttvViewModel.kt # State management reaktif (StateFlow & Coroutines)
```

---

## 🛠️ Kompilasi & Menjalankan Aplikasi

### Persyaratan Lingkungan
- **JDK**: Java Development Kit 21 (Temurin atau OpenJDK)
- **Android SDK**: `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`
- **Gradle**: Gradle 9.9.3 (atau menggunakan `./gradlew` pembungkus)

### Perintah Gradle
```bash
# Memberikan izin eksekusi gradlew
chmod +x gradlew

# Menjalankan seluruh pengujian unit
./gradlew testDebugUnitTest

# Membangun file APK Debug
./gradlew assembleDebug

# Membangun file APK Release yang telah ditandatangani
./gradlew assembleRelease
```

### Konfigurasi GitHub Actions CI/CD
Alur kerja otomatisasi di `.github/workflows/android.yml` menggunakan standar terkini:
- `actions/checkout@v6`
- `actions/setup-java@v5` (JDK 21)
- `gradle/actions/setup-gradle@v5` (Gradle 9.9.3)

---

## 📚 Buku Dokumentasi & Panduan Lengkap

Dokumentasi teknis lengkap tersedia dalam repositori ini:
- [📘 BOOK.md — Halaman Utama Buku Dokumentasi](BOOK.md)
- [Bab 1: Pengantar & Arsitektur Sistem](docs/book/01_introduction_architecture.md)
- [Bab 2: Protokol SeedLink & Dekode MiniSEED](docs/book/02_seedlink_miniseed_protocol.md)
- [Bab 3: Panduan Pengguna & Operasional Observatorium](docs/book/03_user_manual_operations.md)
- [Bab 4: Lokalisasi & Desain Antarmuka Material 3](docs/book/04_localization_and_ui.md)
- [Bab 5: Panduan Pengembang & Pengujian Perangkat Lunak](docs/book/05_developer_guide_testing.md)
- [Lampiran: Panduan Ekspor Buku PDF A4](docs/book/pdf_export_guide.md)

---

## 📄 Lisensi & Hak Cipta

Perangkat lunak ini bersifat open-source di bawah lisensi **GNU General Public License v3.0 (GPLv3)**.  
Dibuat dan dikembangkan oleh **Yanuar Harry** © 2026.  
Lihat berkas [LICENSE](LICENSE) untuk detail ketentuan lisensi.
