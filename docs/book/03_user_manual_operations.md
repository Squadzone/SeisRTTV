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
