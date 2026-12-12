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
