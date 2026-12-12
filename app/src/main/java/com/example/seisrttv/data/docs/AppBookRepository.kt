package com.example.seisrttv.data.docs

import com.example.seisrttv.data.model.AppLanguage

data class BookSection(
    val heading: String,
    val paragraphs: List<String>,
    val bullets: List<String> = emptyList()
)

data class BookChapter(
    val id: String,
    val number: Int,
    val title: String,
    val subtitle: String,
    val sections: List<BookSection>
)

data class AppBook(
    val title: String,
    val subtitle: String,
    val versionLabel: String,
    val authorLine: String,
    val copyrightLine: String,
    val chapters: List<BookChapter>
)

object AppBookRepository {

    fun getBook(language: AppLanguage, versionName: String = "1.0"): AppBook {
        return when (language) {
            AppLanguage.INDONESIAN -> buildIndonesianBook(versionName)
            AppLanguage.ENGLISH -> buildEnglishBook(versionName)
        }
    }

    private fun buildIndonesianBook(versionName: String): AppBook {
        return AppBook(
            title = "SeisRTTV: Panduan Resmi & Buku Teknis",
            subtitle = "Real-Time Seismic Waveform Observatory Client untuk Android, Tablet & Desktop",
            versionLabel = "Versi $versionName",
            authorLine = "Dibuat oleh Yanuar Harry",
            copyrightLine = "© Tahun 2026 • Dokumentasi Resmi Aplikasi",
            chapters = listOf(
                BookChapter(
                    id = "intro",
                    number = 1,
                    title = "Pengantar & Arsitektur Sistem",
                    subtitle = "Arsitektur observatorium portabel berbasis Kotlin & Jetpack Compose",
                    sections = listOf(
                        BookSection(
                            heading = "1.1 Tentang SeisRTTV",
                            paragraphs = listOf(
                                "SeisRTTV adalah klien pemantauan telemetri seismik real-time untuk Android yang terhubung langsung ke server SeedLink melalui soket TCP dan mendekode paket biner MiniSEED 2.4 secara langsung di perangkat.",
                                "Aplikasi ini dirancang untuk operator observatorium, peneliti geofisika, dan pemantau aktivitas gempa yang membutuhkan tampilan osiloskop multi-stasiun hingga 60 stream aktif dengan latensi rendah."
                            )
                        ),
                        BookSection(
                            heading = "1.2 Arsitektur Teknis",
                            paragraphs = listOf(
                                "Pipeline internal SeisRTTV memisahkan proses jaringan, dekode biner, pemrosesan sinyal digital (DSP), dan rendering antarmuka agar tetap mulus pada 60 fps:"
                            ),
                            bullets = listOf(
                                "SeedLinkClient: Mengelola soket TCP persisten, handshake HELLO/INFO STREAMS, serta pemulihan koneksi otomatis.",
                                "MiniSeedDecoder: Mem-parsing header tetap 48-byte, blockette 1000/1001, flags kualitas SEED, dan kompresi Steim-1/Steim-2.",
                                "TraceChannelBuffer: Ring buffer 35 menit berkapasitas tetap dengan penyisipan terurut kronologis tanpa alokasi berlebih.",
                                "SignalQualityAnalyzer: Mengevaluasi kesehatan sensor setiap 1,5 detik tanpa menghambat frame rendering."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "setup",
                    number = 2,
                    title = "Konfigurasi Server, Katalog & XML",
                    subtitle = "Menambahkan hingga 60 stasiun tanpa input manual yang rumit",
                    sections = listOf(
                        BookSection(
                            heading = "2.1 Katalog Langsung dari Server (Tanpa XML)",
                            paragraphs = listOf(
                                "Anda dapat memasukkan nama domain atau IP server SeedLink publik seperti geofon.gfz-potsdam.de pada tab Server (port standar 18000)."
                            ),
                            bullets = listOf(
                                "Tekan 'Generate Stasiun dari Server' untuk mengirim perintah INFO STREAMS.",
                                "Buka tab Katalog untuk mencari kode stasiun, memfilter berdasarkan jaringan (mis. GE, IA, IU), mencentang stasiun, dan memilih channel spesifik (mis. SHZ, BHZ, HHZ).",
                                "Gunakan tombol 'Kosongkan' di tab Katalog untuk membersihkan daftar hasil server tanpa menghapus stream yang sudah aktif."
                            )
                        ),
                        BookSection(
                            heading = "2.2 Impor File Inventori XML (SC3ML / StationXML)",
                            paragraphs = listOf(
                                "Jika Anda memiliki file metadata stasiun XML lokal, gunakan tombol Import File Stasiun XML pada tab Server. Aplikasi mendukung pemilihan banyak file sekaligus."
                            ),
                            bullets = listOf(
                                "Secara otomatis memilih channel SHZ sebagai default, atau fallback ke komponen vertikal Z lain yang tersedia.",
                                "Anda tetap dapat mengganti channel per stasiun kapan saja melalui tab Aktif.",
                                "Kapasitas maksimum stream aktif mendukung hingga 60 stasiun secara bersamaan."
                            )
                        ),
                        BookSection(
                            heading = "2.3 Mode 1 Stasiun 3 Komponen (Triaksial Otomatis)",
                            paragraphs = listOf(
                                "Ketika Anda hanya memilih 1 stasiun dari tab Katalog server atau hanya mengimpor 1 file stasiun XML, SeisRTTV secara otomatis mengaktifkan mode 3 komponen (triaksial Z, N, E).",
                                "Sistem memprioritaskan channel short-period SH? (SHZ, SHN, SHE), dan jika tidak tersedia akan otomatis melakukan fallback berjenjang ke broad-band BH?, high-broadband HH?, atau extremely-short-period EH?."
                            ),
                            bullets = listOf(
                                "Ketiga komponen langsung ditampilkan bersamaan pada layar utama osiloskop.",
                                "Memudahkan pemantauan polarisasi gelombang P (vertikal Z) dan gelombang S/Surface (horizontal N dan E) secara real-time.",
                                "Jika stasiun kedua ditambahkan, sistem kembali ke mode multi-stasiun 1 komponen per stasiun secara cerdas."
                            )
                        ),
                        BookSection(
                            heading = "2.4 Ekspor MiniSEED (.mseed) Durasi Kustom (3-in-1)",
                            paragraphs = listOf(
                                "SeisRTTV menyediakan fitur unduh data mentah MiniSEED 2.4 berstandar seismologi internasional langsung dari panel detail stasiun.",
                                "Semua paket biner 512-byte mentah dari server SeedLink disimpan ke rolling cache penyimpanan internal perangkat, sehingga tidak membebani memori RAM Android dan bebas risiko kehabisan memori (Zero RAM OOM)."
                            ),
                            bullets = listOf(
                                "Pilihan Durasi Fleksibel: Tersedia opsi durasi cepat (5m, 15m, 30m, 1 jam, 3 jam) serta input menit kustom manual.",
                                "Penggabungan 3 Komponen (3-in-1): Untuk stasiun dalam mode 3 komponen, ketiga channel (Z, N, E) digabungkan menjadi satu berkas .mseed tunggal tersinkronisasi kronologis.",
                                "Integrasi SAF Android: Disimpan langsung ke direktori Download atau folder pilihan Anda via Storage Access Framework, langsung siap dianalisis di ObsPy, SeisComP, SAC, atau Geopsy."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "protocol",
                    number = 3,
                    title = "Protokol SeedLink & Reconnect Presisi",
                    subtitle = "Streaming mulus dan penyambungan ulang tepat dari paket terakhir",
                    sections = listOf(
                        BookSection(
                            heading = "3.1 Auto-Reconnect Sadar-Jaringan",
                            paragraphs = listOf(
                                "SeisRTTV memantau status konektivitas Android secara real-time melalui ConnectivityManager. Ketika jaringan ponsel atau Wi-Fi terputus, aplikasi langsung memasuki status menunggu jaringan."
                            ),
                            bullets = listOf(
                                "Begitu internet pulih, aplikasi langsung membangunkan loop koneksi tanpa menunggu backoff panjang.",
                                "Untuk setiap stasiun, aplikasi menghitung waktu data akhir terakhir dan mengirim perintah SeedLink TIME dengan overlap aman 1 detik.",
                                "Jika server menolak perintah TIME, klien otomatis melakukan fallback ke perintah DATA agar stream tetap berjalan."
                            )
                        ),
                        BookSection(
                            heading = "3.2 Anti-Lag Saat Catch-Up Data",
                            paragraphs = listOf(
                                "Untuk mencegah antarmuka tersendat ketika paket backfill datang beruntun setelah koneksi pulih, SeisRTTV membatasi jendela catch-up (maksimal 3 menit terakhir), menjaga ritme render 180 ms, dan memakai penyisipan ring buffer yang efisien."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "dsp",
                    number = 4,
                    title = "Kontrol Gelombang, DSP & Kualitas Sinyal",
                    subtitle = "Analisis real-time waktu UTC, filter bandpass, dan kesehatan sensor",
                    sections = listOf(
                        BookSection(
                            heading = "4.1 Kontrol Operator & Navigasi Waktu",
                            paragraphs = listOf(
                                "Gunakan bilah kontrol untuk mengatur jendela waktu (1m, 5m, 15m, 30m), mode penguatan sinyal (Auto, 1x, 5x, 20x), serta preset filter DSP Butterworth (Raw, 0.5–5 Hz, 0.7–2 Hz, 1–10 Hz, dan Highpass >1 Hz)."
                            ),
                            bullets = listOf(
                                "Geser waveform ke kiri atau kanan untuk memeriksa rekaman historis 30 menit terakhir.",
                                "Tekan tombol 'KEMBALI KE LIVE' untuk mengunci kembali sumbu waktu ke waktu UTC saat ini.",
                                "Ketuk baris stasiun mana saja untuk membuka inspektor gelombang presisi dan menggeser kursor pembacaan amplitudo/UTC."
                            )
                        ),
                        BookSection(
                            heading = "4.2 Diagnosis Kesehatan Sensor",
                            paragraphs = listOf(
                                "Setiap baris stasiun menampilkan lencana status sinyal (BAIK, PERINGATAN, KRITIS) berdasarkan metrik kualitas MiniSEED dan analisis statistik jendela aktif:"
                            ),
                            bullets = listOf(
                                "Deteksi Flatline: Mengenali sinyal datar akibat sensor terlepas atau macet.",
                                "Clipping ADC & Spike Elektronik: Mendeteksi kejenuhan digitizer atau lonjakan noise sesaat.",
                                "DC Offset & Kelengkapan Paket: Mengukur pergeseran baseline dan persentase celah data (gap)."
                            )
                        ),
                        BookSection(
                            heading = "4.3 Analisis Sinyal per Komponen Triaksial",
                            paragraphs = listOf(
                                "Pada panel detail stasiun yang memiliki mode 3 komponen, disediakan chip switcher komponen (Z, N, E) untuk beralih inspeksi secara instan.",
                                "Setiap komponen dianalisis secara terpisah sehingga operator dapat memeriksa rasio Signal-to-Noise (SNR), offset DC, dan kejernihan sinyal pada sumbu horizontal dan vertikal secara independen."
                            ),
                            bullets = listOf(
                                "Komponen Z (Vertikal): Ideal untuk mendeteksi onset kedatangan gelombang kompresi P awal dan estimasi waktu tiba.",
                                "Komponen N & E (Horizontal): Sensitif terhadap gelombang geser S dan gelombang permukaan Love/Rayleigh untuk penentuan arah polarisasi.",
                                "Metrik Kualitas Lengkap: Memberikan pembacaan puncak amplitudo, RMS count, deteksi clipping, dan status kesehatan masing-masing komponen."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "desktop",
                    number = 5,
                    title = "Tablet, Android Desktop & Pintasan",
                    subtitle = "Tata letak multi-panel adaptif untuk layar lebar dan keyboard fisik",
                    sections = listOf(
                        BookSection(
                            heading = "5.1 Mode Tata Letak Adaptif",
                            paragraphs = listOf(
                                "SeisRTTV menyesuaikan tata letak secara otomatis ketika jendela diubah ukurannya pada Tablet, mode split-screen, Chromebook, maupun Android Desktop tanpa memutus koneksi live:"
                            ),
                            bullets = listOf(
                                "Panel Samping Inspektor: Pada lebar >= 840dp, detail stasiun tampil berdampingan di sisi kanan layar.",
                                "Mode Grid 2-Kolom: Pada layar lebar (>= 960dp), aktifkan tombol Grid di bilah kontrol untuk memantau puluhan stasiun dalam dua kolom sejajar.",
                                "Dialog Terpusat & Bilah Ringkas: Pada jendela pendek atau desktop, menu konfigurasi dan About tampil sebagai dialog berproporsi lebar agar mudah dibaca dengan mouse."
                            )
                        ),
                        BookSection(
                            heading = "5.2 Pintasan Keyboard (Android Desktop)",
                            paragraphs = listOf(
                                "Saat menggunakan keyboard fisik pada tablet atau perangkat Android Desktop, Anda dapat memakai pintasan cepat berikut:"
                            ),
                            bullets = listOf(
                                "Spasi (Spacebar): Mulai atau hentikan streaming real-time.",
                                "Panah Kiri / Kanan: Geser sumbu waktu UTC ke belakang atau maju.",
                                "Escape (Esc): Tutup panel inspektor, konfigurasi server, atau menu About.",
                                "F1: Buka jendela About & Buku Panduan."
                            )
                        )
                    )
                )
            )
        )
    }

    private fun buildEnglishBook(versionName: String): AppBook {
        return AppBook(
            title = "SeisRTTV: Official User & Technical Handbook",
            subtitle = "Real-Time Seismic Waveform Observatory Client for Android, Tablet & Desktop",
            versionLabel = "Version $versionName",
            authorLine = "Created by Yanuar Harry",
            copyrightLine = "© 2026 • Official Application Documentation",
            chapters = listOf(
                BookChapter(
                    id = "intro",
                    number = 1,
                    title = "Introduction & System Architecture",
                    subtitle = "Portable seismic observatory architecture built with Kotlin & Jetpack Compose",
                    sections = listOf(
                        BookSection(
                            heading = "1.1 About SeisRTTV",
                            paragraphs = listOf(
                                "SeisRTTV is a real-time seismic telemetry client for Android that connects directly to SeedLink servers over TCP sockets and decodes binary MiniSEED 2.4 packets directly on device.",
                                "Designed for observatory operators, geophysicists, and earthquake monitoring teams, SeisRTTV renders up to 60 concurrent waveform streams with low latency and smooth 60fps interactivity."
                            )
                        ),
                        BookSection(
                            heading = "1.2 Core Technical Pipeline",
                            paragraphs = listOf(
                                "The internal architecture cleanly separates network I/O, binary decoding, digital signal processing (DSP), and UI rendering:"
                            ),
                            bullets = listOf(
                                "SeedLinkClient: Manages persistent TCP sockets, HELLO/INFO STREAMS handshakes, and automatic network recovery.",
                                "MiniSeedDecoder: Parses 48-byte fixed headers, blockettes 1000/1001, SEED quality flags, and Steim-1/Steim-2 compression.",
                                "TraceChannelBuffer: 35-minute fixed-capacity ring buffer with chronological insertion and minimal allocations.",
                                "SignalQualityAnalyzer: Evaluates sensor health on a 1.5s cadence without stalling UI frames."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "setup",
                    number = 2,
                    title = "Server Setup, Catalog & XML Import",
                    subtitle = "Discover and manage up to 60 stations effortlessly",
                    sections = listOf(
                        BookSection(
                            heading = "2.1 Live Server Discovery (No XML Required)",
                            paragraphs = listOf(
                                "Enter a public SeedLink hostname or IP such as geofon.gfz-potsdam.de in the Server tab (standard port 18000)."
                            ),
                            bullets = listOf(
                                "Tap 'Generate Stations from Server' to query INFO STREAMS.",
                                "Open the Catalog tab to search stations, filter by network (e.g., GE, IA, IU), select stations, and pick exact channels (e.g., SHZ, BHZ, HHZ).",
                                "Use the 'Clear' button in the Catalog tab to purge server discovery results without removing active streams."
                            )
                        ),
                        BookSection(
                            heading = "2.2 Importing StationXML / SC3ML Files",
                            paragraphs = listOf(
                                "You can import one or multiple local StationXML / SC3ML inventory files from the Server tab."
                            ),
                            bullets = listOf(
                                "Automatically selects channel SHZ by default, or falls back to any available vertical (*Z) channel.",
                                "Switch any station's channel at any time from the Active tab.",
                                "Supports up to 60 concurrent active station streams."
                            )
                        ),
                        BookSection(
                            heading = "2.3 Single-Station 3-Component Mode (Automatic Triaxial)",
                            paragraphs = listOf(
                                "When selecting only one station from the server Catalog or importing a single XML station inventory, SeisRTTV automatically switches into 3-component triaxial mode (Z, N, E).",
                                "The engine prioritizes short-period SH? channels (SHZ, SHN, SHE), with seamless fallback to broad-band BH?, high-broadband HH?, or extremely-short-period EH? channels."
                            ),
                            bullets = listOf(
                                "All three orthogonal components are rendered simultaneously on the main oscilloscope viewport.",
                                "Facilitates real-time analysis of P-wave polarization (vertical Z) versus S-wave / Surface-wave arrivals (horizontal N and E).",
                                "Adding a second station automatically adapts the display back to multi-station single-channel monitoring."
                            )
                        ),
                        BookSection(
                            heading = "2.4 Custom-Duration MiniSEED (.mseed) Export (3-in-1)",
                            paragraphs = listOf(
                                "SeisRTTV provides built-in raw MiniSEED 2.4 data export directly from the station detail inspector.",
                                "Raw 512-byte binary records received from the SeedLink stream are cached to a dedicated rolling local disk ring, eliminating RAM footprint and avoiding Out-Of-Memory (OOM) conditions."
                            ),
                            bullets = listOf(
                                "Flexible Duration Options: Choose quick presets (5m, 15m, 30m, 1h, 3h) or input an exact custom duration in minutes.",
                                "Synchronized 3-in-1 Merging: For 3-component stations, all three channels (Z, N, E) are merged chronologically into a single synchronized .mseed file.",
                                "Android SAF Integration: Saves directly to device storage via Android Storage Access Framework, fully compatible with ObsPy, SeisComP, SAC, and Geopsy."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "protocol",
                    number = 3,
                    title = "SeedLink Protocol & Precision Reconnect",
                    subtitle = "Smooth streaming and exact per-station timestamp recovery",
                    sections = listOf(
                        BookSection(
                            heading = "3.1 Network-Aware Auto-Reconnect",
                            paragraphs = listOf(
                                "SeisRTTV monitors Android network availability via ConnectivityManager. When connectivity drops, the client transitions gracefully into waiting mode."
                            ),
                            bullets = listOf(
                                "As soon as internet connectivity is restored, the reconnect loop wakes up immediately.",
                                "Per-station last packet timestamps are tracked so the client issues SeedLink TIME commands with a safe 1-second overlap.",
                                "If a server rejects TIME commands, the client automatically falls back to standard DATA streaming."
                            )
                        ),
                        BookSection(
                            heading = "3.2 Lag-Free Catch-Up Buffering",
                            paragraphs = listOf(
                                "To prevent UI stuttering during high-speed backfill bursts after reconnection, SeisRTTV caps catch-up windows (up to the most recent 3 minutes), throttles waveform rendering to a steady 180 ms cadence, and maintains ordered ring buffers."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "dsp",
                    number = 4,
                    title = "Waveform Controls, DSP & Signal Quality",
                    subtitle = "Real-time UTC inspection, Butterworth filtering, and sensor diagnostics",
                    sections = listOf(
                        BookSection(
                            heading = "4.1 Operator Controls & Time Navigation",
                            paragraphs = listOf(
                                "Use the control dock to adjust the visible UTC window (1m, 5m, 15m, 30m), trace gain (Auto, 1x, 5x, 20x), and Butterworth DSP filter presets (Raw, 0.5–5 Hz, 0.7–2 Hz, 1–10 Hz, and Highpass >1 Hz)."
                            ),
                            bullets = listOf(
                                "Drag horizontally across the trace list to inspect up to 30 minutes of historical waveforms.",
                                "Tap 'BACK TO LIVE' to lock the viewport back to real-time UTC.",
                                "Tap any station row to open the waveform inspector and scrub across individual UTC timestamps and amplitudes."
                            )
                        ),
                        BookSection(
                            heading = "4.2 Sensor Health Diagnostics",
                            paragraphs = listOf(
                                "Each trace displays an inline health badge (GOOD, WARNING, CRITICAL) powered by MiniSEED flags and statistical window checks:"
                            ),
                            bullets = listOf(
                                "Flatline Detection: Flags zero-variance traces from disconnected or stalled sensors.",
                                "ADC Clipping & Spikes: Identifies digitizer saturation and electronic transients.",
                                "DC Offset & Completeness: Monitors baseline drift and packet gap percentages."
                            )
                        ),
                        BookSection(
                            heading = "4.3 Triaxial Per-Component Signal Inspection",
                            paragraphs = listOf(
                                "In 3-component mode, the station detail sheet features interactive component switcher chips (Z, N, E) to toggle between channels seamlessly.",
                                "Each component is evaluated independently, providing targeted metrics for signal-to-noise ratio, baseline stability, and digitizer clipping."
                            ),
                            bullets = listOf(
                                "Z Component: Optimized for initial P-wave arrival detection and onset phase timing.",
                                "N & E Components: Essential for transverse and radial motion analysis, S-wave arrivals, and Rayleigh/Love surface wave dispersion.",
                                "Comprehensive Metrics: Displays peak amplitude, RMS count, clipping indicators, and signal health per channel."
                            )
                        )
                    )
                ),
                BookChapter(
                    id = "desktop",
                    number = 5,
                    title = "Tablet, Android Desktop & Shortcuts",
                    subtitle = "Flexible multi-pane workspace for large screens, mouse, and keyboard",
                    sections = listOf(
                        BookSection(
                            heading = "5.1 Adaptive Workspace Modes",
                            paragraphs = listOf(
                                "SeisRTTV dynamically adapts when resized on tablets, foldables, Chromebooks, and Android Desktop windows without interrupting live TCP streams:"
                            ),
                            bullets = listOf(
                                "Side-by-Side Inspector Pane: At width >= 840dp, tapping a station opens the waveform inspector and signal diagnostics side by side.",
                                "2-Column Trace Grid: On wide screens (>= 960dp), toggle Grid mode in the control dock to view up to 60 stations with less scrolling.",
                                "Desktop-Friendly Dialogs & Compact HUD: Server setup and About windows open as centered, scrollable dialogs, while short desktop windows automatically use a slim header."
                            )
                        ),
                        BookSection(
                            heading = "5.2 Keyboard Shortcuts (Android Desktop)",
                            paragraphs = listOf(
                                "When operating with a physical keyboard on Tablet or Android Desktop, use these quick shortcuts:"
                            ),
                            bullets = listOf(
                                "Spacebar: Start or stop live streaming.",
                                "Left / Right Arrow: Pan the UTC time axis backward or forward.",
                                "Escape: Dismiss the active inspector pane, server setup, or About dialog.",
                                "F1: Open the About & Handbook window."
                            )
                        )
                    )
                )
            )
        )
    }
}
