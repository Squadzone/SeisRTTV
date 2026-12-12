# Chapter 2: SeedLink Protocol & MiniSEED Decoding
## Bab 2: Protokol SeedLink & Dekode MiniSEED

---

### 2.1 SeedLink Connection Handshake & Commands
**[EN]** SeedLink is a standardized TCP protocol built on top of ArcLink/FDSN for real-time seismic data streaming. SeisRTTV establishes a TCP socket connection (default port 18000), executes the `HELLO` handshake, retrieves station inventories via `INFO STREAMS`, and issues `SELECT` and `DATA` or `TIME` commands to initiate data delivery.

**[ID]** SeedLink adalah protokol TCP standar di atas ArcLink/FDSN untuk streaming data seismik real-time. SeisRTTV membangun koneksi soket TCP (port default 18000), melakukan jabat tangan `HELLO`, mengambil inventori stasiun via `INFO STREAMS`, serta mengirimkan perintah `SELECT` dan `DATA` atau `TIME` untuk memulai pengiriman data.

---

### 2.2 MiniSEED Binary Record Parsing
**[EN]** MiniSEED records consist of 512-byte (or 4096-byte) blocks containing a Fixed Header (Sequence number, Record type indicator, Station identifier, Location, Channel code, Network code, Start time, Number of samples, Sample rate factor) followed by encoded data samples (Steim-1, Steim-2, or ASCII/Int). `MiniSeedDecoder.kt` parses these raw bytes into floating-point amplitude arrays.

**[ID]** Rekaman MiniSEED terdiri dari blok 512-byte (atau 4096-byte) yang berisi Header Tetap (Nomor sekuens, Indikator tipe rekaman, ID stasiun, Lokasi, Kode channel, Kode jaringan, Waktu mulai, Jumlah sampel, Faktor laju sampel) diikuti oleh sampel data terenkode (Steim-1, Steim-2, atau ASCII/Int). `MiniSeedDecoder.kt` mem-parsing byte mentah ini menjadi array amplitudo floating-point.

---

### 2.3 Signal Quality Diagnostics (`SignalQualityAnalyzer.kt`)
**[EN]** SeisRTTV evaluates real-time sensor health using `SignalQualityAnalyzer`. It computes:
- **RMS Amplitude & Peak-to-Peak**: Measures seismic energy and background noise.
- **Data Gap Ratio**: Detects missing packets or network dropouts.
- **Flatline Detection**: Identifies malfunctioning sensors or disconnected cables when signal variance drops to zero.

**[ID]** SeisRTTV mengevaluasi kesehatan sensor secara real-time menggunakan `SignalQualityAnalyzer`. Analisis mencakup:
- **Amplitudo RMS & Puncak-ke-Puncak**: Mengukur energi seismik dan noise latar belakang.
- **Rasio Keterlambatan/Celah Data**: Mendeteksi paket yang hilang atau putusnya jaringan.
- **Deteksi Flatline**: Mengidentifikasi sensor rusak atau kabel terlepas ketika varians sinyal bernilai nol.

---

### 2.4 Raw MiniSEED Rolling Disk Cache & Synchronized 3-in-1 Export (`RawMiniSeedDiskCache.kt`)
**[EN]** To support exporting raw MiniSEED data without memory overhead or Out-Of-Memory (OOM) risks on Android devices, SeisRTTV employs a streaming disk cache:
- **Zero-RAM Footprint**: Raw 512-byte binary payload packets received from the SeedLink socket are appended directly to per-channel rolling files in `cacheDir/mseed_cache/`.
- **Custom-Duration Slicing**: When an operator requests an export (e.g. 15m, 30m, or custom duration), records within the specified time window are sliced based on fixed header start times.
- **Chronological 3-in-1 Merging**: In 3-component mode, records for channels Z, N, and E are merged and sorted chronologically, generating a single multi-channel `.mseed` file directly importable into ObsPy (`read("station_3C.mseed")`), SeisComP, and SAC.

**[ID]** Untuk mendukung ekspor data MiniSEED mentah tanpa membebani memori RAM atau risiko Out-Of-Memory (OOM) pada perangkat Android, SeisRTTV menggunakan cache disk berputar (*rolling disk cache*):
- **Bebas Beban RAM (Zero-RAM)**: Paket payload biner 512-byte mentah dari soket SeedLink langsung ditulis ke berkas rolling per-channel di dalam `cacheDir/mseed_cache/`.
- **Pemotongan Durasi Kustom**: Ketika operator meminta ekspor (misal 15 menit, 30 menit, atau durasi custom), rekaman dalam rentang waktu yang diminta dipotong berdasarkan waktu mulai pada header tetap.
- **Penggabungan Kronologis 3-in-1**: Pada mode 3 komponen, rekaman untuk channel Z, N, dan E digabungkan dan diurutkan secara kronologis menjadi satu berkas `.mseed` multi-channel tunggal yang langsung dapat dibaca oleh ObsPy (`read("station_3C.mseed")`), SeisComP, dan SAC.

