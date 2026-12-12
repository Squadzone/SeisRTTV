# Chapter 1: Introduction & System Architecture
## Bab 1: Pengantar & Arsitektur Sistem

---

### 1.1 Overview / Gambaran Umum

**[EN]** SeisRTTV is designed to provide seismologists, researchers, and earthquake enthusiasts with a reliable, responsive, and mobile-native real-time seismic monitoring station client. Built with modern Android architecture guidelines (Kotlin, Jetpack Compose, Coroutines Flow, MVVM), SeisRTTV eliminates the need for desktop-bound telemetry software, enabling portable earthquake wave observation directly from Android smartphones and tablets.

**[ID]** SeisRTTV dirancang untuk memberikan para seismolog, peneliti, dan pengamat gempa bumi sebuah klien pemantauan stasiun seismik real-time yang andal, responsif, dan berbasis seluler untuk Android. Dibangun dengan pedoman arsitektur Android modern (Kotlin, Jetpack Compose, Coroutines Flow, MVVM), SeisRTTV menghilangkan ketergantungan pada software telemetri desktop, memungkinkan pengamatan gelombang gempa portabel langsung dari smartphone dan tablet Android.

---

### 1.2 Core Architectural Principles / Prinsip Arsitektur Utama

**[EN]**
- **MVVM Pattern**: Separation of concerns between UI (`ScrttvScreen`, `TraceCanvas`) and business logic (`ScrttvViewModel`, `SeedLinkClient`).
- **Reactive Data Streams**: Kotlin Coroutines `SharedFlow` and `StateFlow` propagate MiniSEED packets efficiently to rendering buffers.
- **Lock-Free / Optimized Ring Buffers**: `TraceChannelBuffer` uses fixed-capacity arrays with zero-allocation insertion to maintain smooth 60fps rendering during heavy network bursts.
- **Robust Network Lifecycle**: Integrated with Android `ConnectivityManager` to detect network loss and restoration instantly.

**[ID]**
- **Pola MVVM**: Pemisahan tugas yang jelas antara antarmuka (`ScrttvScreen`, `TraceCanvas`) dan logika bisnis (`ScrttvViewModel`, `SeedLinkClient`).
- **Aliran Data Reaktif**: `SharedFlow` dan `StateFlow` Kotlin Coroutines menyebarkan paket MiniSEED secara efisien ke buffer rendering.
- **Ring Buffer Teroptimasi**: `TraceChannelBuffer` menggunakan array berkapasitas tetap dengan penyisipan bebas alokasi (zero-allocation) untuk menjaga rendering tetap mulus 60fps saat lonjakan jaringan.
- **Siklus Hidup Jaringan Handal**: Terintegrasi dengan `ConnectivityManager` Android untuk mendeteksi kehilangan dan pemulihan jaringan secara instan.

---

### 1.3 System Component Diagram / Diagram Komponen Sistem

```
 ┌─────────────────────────────────────────────────────────┐
 │                        UI Layer                         │
 │  (Jetpack Compose, ScrttvScreen, TraceCanvas, Dialogs)  │
 └────────────────────────────▲────────────────────────────┘
                              │ collectAsState()
 ┌────────────────────────────┴────────────────────────────┐
 │                     ScrttvViewModel                     │
 │  (State Management, Bilingual AppStrings, Station State)│
 └──────┬─────────────────────┬─────────────────────┬──────┘
        │                     │                     │
        ▼                     ▼                     ▼
 ┌──────────────┐     ┌──────────────┐     ┌──────────────┐
 │ SeedLinkClient│    │MiniSeedDecoder│    │SignalQuality │
 │ (TCP Sockets)│     │(Binary Parse)│     │  Analyzer    │
 └──────────────┘     └──────────────┘     └──────────────┘
```
