# SeisRTTV: Real-Time Seismic Telemetry Viewer
## Buku Dokumentasi Resmi & Panduan Pengembang (Official Documentation & Developer Handbook)

---

### Welcome / Selamat Datang

**[EN]** Welcome to the official documentation book for **SeisRTTV**, a high-performance, production-grade real-time seismic monitoring client built for Android using Kotlin and Jetpack Compose. SeisRTTV connects directly to SeedLink servers (such as GEOFON, IRIS, and USGS), decodes MiniSEED binary telemetry streams in real time, supports automatic single-station 3-component (triaxial Z, N, E) monitoring, per-channel signal quality diagnostics, custom-duration raw MiniSEED (.mseed) 3-in-1 export, network-aware auto-reconnection with precise per-station timestamp resume, and full bilingual support (Indonesian & English).

**[ID]** Selamat datang di buku dokumentasi resmi untuk **SeisRTTV**, aplikasi klien pemantauan seismik real-time berperforma tinggi untuk Android yang dibangun menggunakan Kotlin dan Jetpack Compose. SeisRTTV terhubung langsung ke server SeedLink (seperti GEOFON, IRIS, dan USGS), mendekode data biner telemetri MiniSEED secara real-time, mendukung mode otomatis 1 stasiun 3 komponen (triaksial Z, N, E), diagnosis kualitas sinyal per komponen, ekspor berkas MiniSEED mentah (.mseed) 3-in-1 durasi kustom, auto-reconnect sadar-jaringan dengan resume waktu presisi per stasiun, serta dilengkapi dukungan dwibahasa penuh (Bahasa Indonesia & English).

---

## 📚 Table of Contents / Daftar Isi

1. [Chapter 1: Introduction & Architecture (Pengantar & Arsitektur)](docs/book/01_introduction_architecture.md)
2. [Chapter 2: SeedLink Protocol & MiniSEED Decoding (Protokol SeedLink & MiniSEED)](docs/book/02_seedlink_miniseed_protocol.md)
3. [Chapter 3: User Manual & Operations (Panduan Pengguna & Operasional)](docs/book/03_user_manual_operations.md)
4. [Chapter 4: Localization & Material 3 UI (Lokalisasi & Antarmuka)](docs/book/04_localization_and_ui.md)
5. [Chapter 5: Developer Guide & Testing (Panduan Pengembang & Pengujian)](docs/book/05_developer_guide_testing.md)
6. [Appendix: PDF Export Guide (Panduan Ekspor PDF)](docs/book/pdf_export_guide.md)

---

### 🌐 Repository & Downloads
- **Source Code**: Hosted in AI Studio Android Workspace.
- **Export Formats**: Available as Markdown (`docs/book/`) and exportable to PDF.
