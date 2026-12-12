# Chapter 3: User Manual & Operations
## Bab 3: Panduan Pengguna & Operasional

---

### 3.1 Server Configuration & Auto-Discovery (`geofon.gfz-potsdam.de`)
**[EN]** Users can connect to public SeedLink servers such as `geofon.gfz-potsdam.de` simply by entering the domain name without IP addresses. The app automatically fetches available stations using `INFO STREAMS`, allowing operators to search, filter by network, and select up to 60 stations with specific channels.

**[ID]** Pengguna dapat terhubung ke server SeedLink publik seperti `geofon.gfz-potsdam.de` hanya dengan memasukkan nama domain tanpa alamat IP. Aplikasi secara otomatis mengambil stasiun yang tersedia melalui `INFO STREAMS`, memungkinkan operator untuk mencari, memfilter berdasarkan jaringan, dan memilih hingga 60 stasiun dengan channel spesifik.

---

### 3.2 XML StationXML Import & Channel Picker
**[EN]** When importing a StationXML file, SeisRTTV parses station metadata and automatically defaults each station to channel `SHZ`. If `SHZ` is unavailable, it intelligently falls back to any available vertical component (`*Z`). Users can also manually change channels via the station configuration sheet.

**[ID]** Saat mengimpor file StationXML, SeisRTTV mem-parsing metadata stasiun dan secara otomatis menetapkan default channel `SHZ` untuk setiap stasiun. Jika `SHZ` tidak tersedia, aplikasi secara cerdas beralih (fallback) ke komponen vertikal lain yang tersedia (`*Z`). Pengguna juga dapat mengubah channel secara manual melalui sheet konfigurasi stasiun.

---

### 3.3 3-Tab Configuration Sheet & Catalog Management
**[EN]** The configuration interface is divided into three intuitive tabs to prevent clutter when managing up to 60 active stations:
1. **Server Tab**: Hostname, port, connect/disconnect, and server status.
2. **Active Tab**: List of active streams, channel selectors, and gain toggles.
3. **Catalog Tab**: Server and XML station discovery lists with search, filter, and a **Clear Catalog** (`Kosongkan`) button to purge server results without affecting active streams.

**[ID]** Antarmuka konfigurasi dibagi menjadi tiga tab intuitif untuk mencegah kerumitan saat mengelola hingga 60 stasiun aktif:
1. **Tab Server**: Hostname, port, tombol hubungkan/putus, dan status server.
2. **Tab Aktif**: Daftar stream aktif, pemilih channel, dan pengatur gain.
3. **Tab Katalog**: Daftar penemuan stasiun server dan XML dengan pencarian, filter, dan tombol **Kosongkan** (`Clear`) untuk menghapus hasil katalog server tanpa mengganggu stream aktif.

---

### 3.4 Smart Reconnection & Resume
**[EN]** When network connectivity is lost, SeisRTTV listens via `ConnectivityManager` and instantly triggers reconnection attempts once internet access returns. It computes the exact end timestamp (`lastEndTimeMs`) for each station and resumes streaming from the exact point of interruption using SeedLink `TIME` commands, ensuring seamless data recovery without lag.

**[ID]** Ketika koneksi jaringan terputus, SeisRTTV mendengarkan via `ConnectivityManager` dan langsung memicu upaya penyambungan ulang begitu akses internet kembali. Aplikasi menghitung stempel waktu akhir (`lastEndTimeMs`) yang tepat untuk setiap stasiun dan melanjutkan streaming tepat dari titik interupsi menggunakan perintah `TIME` SeedLink, memastikan pemulihan data mulus tanpa lag.

---

### 3.5 Single-Station 3-Component Mode & Component Inspection
**[EN]** When only 1 station is selected in the server catalog or a single StationXML file is imported, SeisRTTV automatically switches into 3-component triaxial mode:
- Priority order: `SH?` (`SHZ, SHN, SHE`) -> `BH?` -> `HH?` -> `EH?`.
- In the station detail sheet, interactive component switcher chips (`Z`, `N`, `E`) allow operators to inspect signal quality, amplitude, baseline DC offset, and clipping for each channel individually.

**[ID]** Ketika hanya 1 stasiun yang dipilih dari katalog server atau hanya 1 file StationXML yang diimpor, SeisRTTV otomatis mengaktifkan mode 1 stasiun 3 komponen (triaksial):
- Urutan prioritas: `SH?` (`SHZ, SHN, SHE`) -> `BH?` -> `HH?` -> `EH?`.
- Pada panel detail stasiun, chip switcher komponen (`Z`, `N`, `E`) memungkinkan operator menginspeksi kualitas sinyal, amplitudo puncak, offset DC baseline, dan clipping untuk tiap komponen secara mandiri.

---

### 3.6 Custom-Duration MiniSEED File Download (3-in-1 Export)
**[EN]** Operators can download raw MiniSEED (`.mseed`) files from the station detail inspector:
- Quick duration presets: 5 min, 15 min, 30 min, 1 hr, 3 hr, plus manual custom minute input.
- For 3-component stations, all three channels (`Z`, `N`, `E`) are merged chronologically into a single `.mseed` file (e.g. `GE_WLF_3C.mseed`).
- Uses Android Storage Access Framework (`CreateDocument`) to allow direct saving to the Downloads folder or SD card without broad storage permissions.

**[ID]** Operator dapat mengunduh berkas MiniSEED mentah (`.mseed`) langsung dari panel detail stasiun:
- Opsi durasi cepat: 5 menit, 15 menit, 30 menit, 1 jam, 3 jam, serta input menit kustom manual.
- Untuk stasiun 3 komponen, ketiga channel (`Z`, `N`, `E`) digabungkan secara kronologis menjadi satu berkas `.mseed` tunggal (contoh: `GE_WLF_3C.mseed`).
- Menggunakan Android Storage Access Framework (`CreateDocument`) untuk menyimpan berkas langsung ke folder Download atau penyimpanan eksternal tanpa memerlukan izin penyimpanan berbahaya.

