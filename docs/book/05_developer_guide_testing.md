# Chapter 5: Developer Guide & Testing
## Bab 5: Panduan Pengembang & Pengujian

---

### 5.1 Project Setup & Build Instructions
**[EN]** SeisRTTV uses Gradle Kotlin DSL (`build.gradle.kts`) and the Android Gradle Plugin. To build and run the project:
1. Open the project folder in Android Studio.
2. Ensure Android SDK (compileSdk 34+) is installed.
3. Run `compile_applet` or `./gradlew assembleDebug` to compile and verify.

**[ID]** SeisRTTV menggunakan Gradle Kotlin DSL (`build.gradle.kts`) dan Android Gradle Plugin. Untuk membangun dan menjalankan proyek:
1. Buka folder proyek di Android Studio.
2. Pastikan Android SDK (compileSdk 34+) terinstal.
3. Jalankan `compile_applet` atau `./gradlew assembleDebug` untuk mengompilasi dan memverifikasi.

---

### 5.2 Unit & Robolectric Testing
**[EN]** The codebase includes comprehensive local JVM tests (`LocalizationAndReconnectTest.kt`, `SignalQualityAnalyzerTest.kt`) verifying localization strings, reconnection logic, time resume calculations, and sensor health metrics without requiring an emulator. Run tests via `./gradlew :app:testDebugUnitTest`.

**[ID]** Basis kode mencakup pengujian unit lokal JVM yang komprehensif (`LocalizationAndReconnectTest.kt`, `SignalQualityAnalyzerTest.kt`) untuk memverifikasi string lokalisasi, logika penyambungan ulang, perhitungan resume waktu, dan metrik kesehatan sensor tanpa memerlukan emulator. Jalankan pengujian via `./gradlew :app:testDebugUnitTest`.
