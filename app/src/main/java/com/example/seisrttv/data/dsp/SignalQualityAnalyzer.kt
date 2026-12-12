package com.example.seisrttv.data.dsp

import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.ui.components.UtcTimeFormatter
import java.util.Locale
import kotlin.math.abs

enum class SignalHealthStatus(val label: String, val labelEn: String) {
    GOOD("BAIK", "GOOD"),
    WARNING("PERLU CEK", "CHECK"),
    CRITICAL("BERMASALAH", "FAULT"),
    NO_DATA("MENUNGGU", "WAITING");

    fun localizedLabel(language: AppLanguage): String =
        if (language == AppLanguage.ENGLISH) labelEn else label
}

enum class SignalIssueCategory(val label: String, val labelEn: String) {
    SENSOR("Sensor Fisik", "Physical Sensor"),
    NOISE("Noise / Spike", "Noise / Spike"),
    TELEMETRY("Telemetri & Waktu", "Telemetry & Timing"),
    INFO("Status Alat", "Device Status");

    fun localizedLabel(language: AppLanguage): String =
        if (language == AppLanguage.ENGLISH) labelEn else label
}

data class SignalIssue(
    val category: SignalIssueCategory,
    val severity: SignalHealthStatus,
    val title: String,
    val detail: String,
    val recommendation: String
)

data class RawSignalStats(
    val sampleCount: Int = 0,
    val dcOffsetCounts: Double = 0.0,
    val rmsCounts: Double = 0.0,
    val peakToPeakCounts: Long = 0L,
    val maxAbsCounts: Long = 0L,
    val zeroDiffRatio: Float = 0f,
    val spikeCount: Int = 0,
    val clippedSamples: Int = 0,
    val flatTopRun: Int = 0,
    val completenessPct: Float = 0f,
    val internalGapPct: Float = 0f,
    val expectedBuckets: Int = 0,
    val hasCalibrationFlag: Boolean = false,
    val hasAmpSaturationFlag: Boolean = false,
    val hasDigitizerClipFlag: Boolean = false,
    val hasSpikeOrGlitchFlag: Boolean = false,
    val hasTelemetrySyncFlag: Boolean = false,
    val hasTimeQuestionableFlag: Boolean = false
)

data class StationQualityReport(
    val status: SignalHealthStatus = SignalHealthStatus.NO_DATA,
    val shortBadge: String = "WAIT",
    val summary: String = "Menunggu paket MiniSEED dari server",
    val issues: List<SignalIssue> = emptyList(),
    val stats: RawSignalStats = RawSignalStats()
)

/**
 * Evaluates raw seismic waveform statistics, packet completeness, latency, and SEED 2.4 flags
 * to diagnose sensor faults, electronic interference, or telemetry dropouts.
 */
object SignalQualityAnalyzer {

    private const val ADC_24BIT_CLIP_THRESHOLD = 8_000_000L
    private const val DC_OFFSET_WARN_COUNTS = 1_500_000.0
    private const val DC_OFFSET_CRIT_COUNTS = 3_500_000.0
    private const val STALE_LATENCY_MS = 60_000L
    private const val HIGH_LATENCY_MS = 15_000L

    fun analyze(
        packetCount: Long,
        feedLatencyMs: Long,
        stats: RawSignalStats,
        language: AppLanguage = AppLanguage.INDONESIAN
    ): StationQualityReport {
        val en = language == AppLanguage.ENGLISH

        if (packetCount <= 0L || stats.sampleCount <= 0) {
            return StationQualityReport(
                status = SignalHealthStatus.NO_DATA,
                shortBadge = "WAIT",
                summary = if (en) {
                    "Waiting for incoming MiniSEED packets from SeedLink."
                } else {
                    "Menunggu paket data MiniSEED masuk dari SeedLink."
                },
                issues = emptyList(),
                stats = stats
            )
        }

        val issues = mutableListOf<SignalIssue>()
        var badgeCandidate: Pair<Int, String>? = null

        fun considerBadge(priority: Int, code: String) {
            val current = badgeCandidate
            if (current == null || priority > current.first) {
                badgeCandidate = priority to code
            }
        }

        // 1. Sensor Mati / Flatline (sampel tidak berubah sama sekali atau nyaris konstan)
        if (stats.sampleCount >= 40 && stats.peakToPeakCounts <= 2L) {
            issues += SignalIssue(
                category = SignalIssueCategory.SENSOR,
                severity = SignalHealthStatus.CRITICAL,
                title = if (en) "Flatline Signal" else "Sinyal Datar (Flatline)",
                detail = if (en) {
                    "Peak-to-peak amplitude is only ${stats.peakToPeakCounts} counts across the last ${stats.sampleCount} samples."
                } else {
                    "Amplitudo puncak-ke-puncak hanya ${stats.peakToPeakCounts} counts pada ${stats.sampleCount} sampel terakhir."
                },
                recommendation = if (en) {
                    "Check sensor cable, seismometer power supply, or channel status on the digitizer."
                } else {
                    "Periksa kabel sensor, catu daya seismometer, atau status channel pada digitizer."
                }
            )
            considerBadge(100, "FLAT")
        } else if (stats.sampleCount >= 100 && stats.zeroDiffRatio >= 0.92f && stats.peakToPeakCounts <= 20L) {
            issues += SignalIssue(
                category = SignalIssueCategory.SENSOR,
                severity = SignalHealthStatus.WARNING,
                title = if (en) "Very Low Signal Variation" else "Variasi Sinyal Sangat Rendah",
                detail = if (en) {
                    "${(stats.zeroDiffRatio * 100).toInt()}% consecutive samples are identical (Δmax ${stats.peakToPeakCounts} cnt)."
                } else {
                    "${(stats.zeroDiffRatio * 100).toInt()}% sampel berturut-turut bernilai identik (Δmax ${stats.peakToPeakCounts} cnt)."
                },
                recommendation = if (en) {
                    "Ensure the sensor mass is unlocked and the digitizer is not stuck."
                } else {
                    "Pastikan sensor tidak terkunci (locked) atau digitizer tidak macet."
                }
            )
            considerBadge(65, "FLAT")
        }

        // 2. Clipping / Saturasi ADC & Preamp
        val hasClippingSignal = stats.clippedSamples >= 3 ||
            stats.flatTopRun >= 5 ||
            stats.hasAmpSaturationFlag ||
            stats.hasDigitizerClipFlag

        if (hasClippingSignal) {
            val reasons = buildList {
                if (stats.clippedSamples >= 3) {
                    add(if (en) "${stats.clippedSamples} samples near ±8.3M cnt limit" else "${stats.clippedSamples} sampel mendekati batas ±8.3M cnt")
                }
                if (stats.flatTopRun >= 5) {
                    add(if (en) "flat-top clipped (${stats.flatTopRun} extreme samples)" else "terpotong datar (${stats.flatTopRun} sampel ekstrem)")
                }
                if (stats.hasAmpSaturationFlag) {
                    add(if (en) "SEED amplifier saturation flag" else "flag SEED saturasi amplifier")
                }
                if (stats.hasDigitizerClipFlag) {
                    add(if (en) "SEED digitizer clipping flag" else "flag SEED clipping digitizer")
                }
            }.joinToString(", ")

            issues += SignalIssue(
                category = SignalIssueCategory.SENSOR,
                severity = SignalHealthStatus.CRITICAL,
                title = if (en) "Signal Saturation / Clipping" else "Saturasi / Clipping Sinyal",
                detail = if (en) "Amplitude clipping detected ($reasons)." else "Terdeteksi pemotongan amplitudo ($reasons).",
                recommendation = if (en) {
                    "Check preamp gain, sensor mass tilt, or saturation from strong nearby shaking."
                } else {
                    "Periksa gain preamp, kemiringan massa sensor, atau saturasi akibat getaran kuat dekat stasiun."
                }
            )
            considerBadge(95, "CLIP")
        }

        // 3. DC Offset Ekstrem (Massa Seismometer Tidak Terpusat / Tilt)
        val absDc = abs(stats.dcOffsetCounts)
        if (absDc >= DC_OFFSET_CRIT_COUNTS) {
            issues += SignalIssue(
                category = SignalIssueCategory.SENSOR,
                severity = SignalHealthStatus.CRITICAL,
                title = if (en) "Extreme DC Offset" else "DC Offset Ekstrem",
                detail = if (en) {
                    "Raw baseline mean reached ${formatCounts(stats.dcOffsetCounts)} cnt (near 24-bit ADC limit)."
                } else {
                    "Rata-rata baseline mentah mencapai ${formatCounts(stats.dcOffsetCounts)} cnt (mendekati batas ADC 24-bit)."
                },
                recommendation = if (en) {
                    "Perform mass re-centering and inspect seismometer base leveling."
                } else {
                    "Lakukan mass re-centering dan periksa leveling/kemiringan dudukan seismometer."
                }
            )
            considerBadge(90, "DC↑")
        } else if (absDc >= DC_OFFSET_WARN_COUNTS) {
            issues += SignalIssue(
                category = SignalIssueCategory.SENSOR,
                severity = SignalHealthStatus.WARNING,
                title = if (en) "Elevated DC Offset" else "DC Offset Meningkat",
                detail = if (en) {
                    "Raw baseline drifted to ${formatCounts(stats.dcOffsetCounts)} cnt."
                } else {
                    "Baseline mentah bergeser ke ${formatCounts(stats.dcOffsetCounts)} cnt."
                },
                recommendation = if (en) {
                    "Monitor sensor mass stability and schedule mass centering if drift continues."
                } else {
                    "Pantau kestabilan massa sensor dan jadwalkan mass centering jika terus naik."
                }
            )
            considerBadge(60, "DC↑")
        }

        // 4. Spike / Glitch Elektronik
        if (stats.spikeCount >= 2 || stats.hasSpikeOrGlitchFlag) {
            val spikeSeverity = if (stats.spikeCount >= 5) SignalHealthStatus.CRITICAL else SignalHealthStatus.WARNING
            val detailParts = buildList {
                if (stats.spikeCount > 0) {
                    add(if (en) "${stats.spikeCount} isolated impulsive spikes" else "${stats.spikeCount} lonjakan impulsif terisolasi")
                }
                if (stats.hasSpikeOrGlitchFlag) {
                    add(if (en) "SEED spike/glitch flag active" else "flag SEED spike/glitch aktif")
                }
            }.joinToString(" • ")

            issues += SignalIssue(
                category = SignalIssueCategory.NOISE,
                severity = spikeSeverity,
                title = if (en) "Electronic Spike / Glitch" else "Spike / Gangguan Elektronik",
                detail = if (en) "Non-seismic sharp interference detected ($detailParts)." else "Terdeteksi gangguan tajam non-seismik ($detailParts).",
                recommendation = if (en) {
                    "Inspect sensor cable connectors, lightning grounding, and shelter electrical interference."
                } else {
                    "Periksa konektor kabel sensor, grounding penangkal petir, dan sumber interferensi listrik di shelter."
                }
            )
            considerBadge(if (spikeSeverity == SignalHealthStatus.CRITICAL) 82 else 55, "SPIKE")
        }

        // 5. Kalibrasi Aktif
        if (stats.hasCalibrationFlag) {
            issues += SignalIssue(
                category = SignalIssueCategory.INFO,
                severity = SignalHealthStatus.WARNING,
                title = if (en) "Sensor Calibration Active" else "Kalibrasi Sensor Aktif",
                detail = if (en) {
                    "SEED activity flag indicates calibration signals are being injected."
                } else {
                    "Flag SEED aktivitas menunjukkan sinyal kalibrasi sedang diinjeksikan ke sensor."
                },
                recommendation = if (en) {
                    "Current waveform reflects calibration pulses rather than pure ground motion."
                } else {
                    "Bentuk gelombang saat ini mencerminkan pulsa kalibrasi, bukan getaran tanah murni."
                }
            )
            considerBadge(45, "CAL")
        }

        // 6. Aliran Data Terhenti / Latensi Tinggi
        if (feedLatencyMs > STALE_LATENCY_MS) {
            issues += SignalIssue(
                category = SignalIssueCategory.TELEMETRY,
                severity = SignalHealthStatus.CRITICAL,
                title = if (en) "Data Feed Stale" else "Aliran Data Terhenti (Stale)",
                detail = if (en) {
                    "No new packets received for ${UtcTimeFormatter.formatLatency(feedLatencyMs)}."
                } else {
                    "Tidak ada data baru selama ${UtcTimeFormatter.formatLatency(feedLatencyMs)}."
                },
                recommendation = if (en) {
                    "Check station VSAT/cellular link, modem power, or SeedLink server status."
                } else {
                    "Periksa koneksi VSAT/seluler stasiun, daya modem, atau status server SeedLink."
                }
            )
            considerBadge(88, "STALE")
        } else if (feedLatencyMs > HIGH_LATENCY_MS) {
            issues += SignalIssue(
                category = SignalIssueCategory.TELEMETRY,
                severity = SignalHealthStatus.WARNING,
                title = if (en) "High Feed Latency" else "Latensi Feed Tinggi",
                detail = if (en) {
                    "Data delay reached ${UtcTimeFormatter.formatLatency(feedLatencyMs)}."
                } else {
                    "Keterlambatan data mencapai ${UtcTimeFormatter.formatLatency(feedLatencyMs)}."
                },
                recommendation = if (en) {
                    "Check communication link stability between field station and SeedLink server."
                } else {
                    "Periksa kestabilan jaringan komunikasi antara stasiun lapangan dan server SeedLink."
                }
            )
            considerBadge(50, "LAG")
        }

        // 7. Data Gap / Packet Loss
        if (stats.expectedBuckets >= 10) {
            if (stats.internalGapPct >= 20f) {
                issues += SignalIssue(
                    category = SignalIssueCategory.TELEMETRY,
                    severity = SignalHealthStatus.CRITICAL,
                    title = if (en) "Major Data Gap / Packet Loss" else "Data Hilang / Gap Besar",
                    detail = if (en) {
                        "${stats.internalGapPct.toInt()}% time segments are missing between received packets."
                    } else {
                        "${stats.internalGapPct.toInt()}% segmen waktu kosong di antara paket yang diterima."
                    },
                    recommendation = if (en) {
                        "Indicates heavy telemetry packet loss or digitizer ring buffer issue."
                    } else {
                        "Indikasi packet loss berat pada jalur telemetri atau buffer ring digitizer bermasalah."
                    }
                )
                considerBadge(85, "GAP")
            } else if (stats.internalGapPct >= 5f) {
                issues += SignalIssue(
                    category = SignalIssueCategory.TELEMETRY,
                    severity = SignalHealthStatus.WARNING,
                    title = if (en) "Packet Gaps Detected" else "Terdapat Gap Paket",
                    detail = if (en) {
                        "Detected ${stats.internalGapPct.toInt()}% data gaps within the display window."
                    } else {
                        "Terdeteksi ${stats.internalGapPct.toInt()}% celah data dalam jendela pantauan."
                    },
                    recommendation = if (en) {
                        "Check station communication link quality (SNR/ping)."
                    } else {
                        "Periksa kualitas link komunikasi stasiun (SNR/ping)."
                    }
                )
                considerBadge(48, "GAP")
            }
        }

        // 8. Sinkronisasi Waktu / Telemetri (SEED Data Quality Flags)
        if (stats.hasTelemetrySyncFlag || stats.hasTimeQuestionableFlag) {
            val flagDesc = buildList {
                if (stats.hasTelemetrySyncFlag) add(if (en) "telemetry sync error" else "error sinkronisasi telemetri")
                if (stats.hasTimeQuestionableFlag) add(if (en) "questionable timestamp (GPS)" else "stem waktu (GPS) diragukan")
            }.joinToString(" & ")
            issues += SignalIssue(
                category = SignalIssueCategory.TELEMETRY,
                severity = SignalHealthStatus.WARNING,
                title = if (en) "Clock Sync / GPS Issue" else "Sinkronisasi / GPS Bermasalah",
                detail = if (en) {
                    "MiniSEED header reported $flagDesc."
                } else {
                    "Header MiniSEED melaporkan $flagDesc."
                },
                recommendation = if (en) {
                    "Inspect GPS antenna and timing lock status on the field digitizer."
                } else {
                    "Periksa antena GPS dan status lock waktu pada digitizer di stasiun."
                }
            )
            considerBadge(52, "SYNC")
        }

        val overallStatus = when {
            issues.any { it.severity == SignalHealthStatus.CRITICAL } -> SignalHealthStatus.CRITICAL
            issues.any { it.severity == SignalHealthStatus.WARNING } -> SignalHealthStatus.WARNING
            else -> SignalHealthStatus.GOOD
        }

        val badge = when (overallStatus) {
            SignalHealthStatus.GOOD -> "OK"
            SignalHealthStatus.NO_DATA -> "WAIT"
            else -> badgeCandidate?.second ?: if (en) "CHK" else "CEK"
        }

        val summary = when (overallStatus) {
            SignalHealthStatus.GOOD -> if (en) {
                "Station sensor and data stream are in good condition."
            } else {
                "Sensor dan aliran data stasiun dalam kondisi baik."
            }
            SignalHealthStatus.NO_DATA -> if (en) {
                "Waiting for incoming data from server."
            } else {
                "Menunggu data masuk dari server."
            }
            else -> issues.firstOrNull()?.title ?: if (en) "Signal anomaly detected." else "Terdeteksi anomali pada sinyal."
        }

        return StationQualityReport(
            status = overallStatus,
            shortBadge = badge,
            summary = summary,
            issues = issues.sortedByDescending { it.severity.ordinal },
            stats = stats
        )
    }

    fun computeRawStats(
        samples: List<Int>,
        completenessPct: Float,
        internalGapPct: Float,
        expectedBuckets: Int,
        hasCalibrationFlag: Boolean,
        hasAmpSaturationFlag: Boolean,
        hasDigitizerClipFlag: Boolean,
        hasSpikeOrGlitchFlag: Boolean,
        hasTelemetrySyncFlag: Boolean,
        hasTimeQuestionableFlag: Boolean
    ): RawSignalStats {
        if (samples.isEmpty()) {
            return RawSignalStats(
                completenessPct = completenessPct,
                internalGapPct = internalGapPct,
                expectedBuckets = expectedBuckets,
                hasCalibrationFlag = hasCalibrationFlag,
                hasAmpSaturationFlag = hasAmpSaturationFlag,
                hasDigitizerClipFlag = hasDigitizerClipFlag,
                hasSpikeOrGlitchFlag = hasSpikeOrGlitchFlag,
                hasTelemetrySyncFlag = hasTelemetrySyncFlag,
                hasTimeQuestionableFlag = hasTimeQuestionableFlag
            )
        }

        val n = samples.size
        var sum = 0.0
        var minVal = Long.MAX_VALUE
        var maxVal = Long.MIN_VALUE
        var maxAbs = 0L
        var clippedCount = 0

        for (i in 0 until n) {
            val v = samples[i].toLong()
            sum += v
            if (v < minVal) minVal = v
            if (v > maxVal) maxVal = v
            val a = abs(v)
            if (a > maxAbs) maxAbs = a
            if (a >= ADC_24BIT_CLIP_THRESHOLD) clippedCount++
        }

        val mean = sum / n.toDouble()
        var sqSum = 0.0
        var diffSum = 0.0
        var zeroDiffs = 0
        var maxFlatTopRun = 0
        var currentExtremeRun = 0
        val extremeThreshold = maxOf(50_000L, (maxAbs * 0.98).toLong())

        for (i in 0 until n) {
            val v = samples[i].toLong()
            val centered = v - mean
            sqSum += centered * centered

            if (i > 0) {
                val prev = samples[i - 1].toLong()
                val diff = abs(v - prev)
                diffSum += diff
                if (diff == 0L) zeroDiffs++

                if (abs(v) >= extremeThreshold && v == prev && maxAbs >= 50_000L) {
                    currentExtremeRun++
                    if (currentExtremeRun > maxFlatTopRun) maxFlatTopRun = currentExtremeRun
                } else {
                    currentExtremeRun = 1
                }
            } else {
                currentExtremeRun = 1
            }
        }

        val rms = kotlin.math.sqrt(sqSum / n.toDouble())
        val meanAbsDiff = if (n > 1) diffSum / (n - 1).toDouble() else 0.0

        // Isolated electronic spike check via 2nd-difference deviation vs local mean step
        var spikeCount = 0
        if (n >= 10) {
            val spikeThreshold = maxOf(2_500.0, meanAbsDiff * 14.0, rms * 5.5)
            for (i in 1 until n - 1) {
                val interp = 0.5 * (samples[i - 1].toDouble() + samples[i + 1].toDouble())
                val dev = abs(samples[i].toDouble() - interp)
                val neighborSpan = abs(samples[i + 1].toDouble() - samples[i - 1].toDouble())
                // True 1-sample spike jumps away from both neighbors sharply
                if (dev > spikeThreshold && dev > neighborSpan * 3.0) {
                    spikeCount++
                }
            }
        }

        return RawSignalStats(
            sampleCount = n,
            dcOffsetCounts = mean,
            rmsCounts = rms,
            peakToPeakCounts = (maxVal - minVal).coerceAtLeast(0L),
            maxAbsCounts = maxAbs,
            zeroDiffRatio = if (n > 1) zeroDiffs.toFloat() / (n - 1).toFloat() else 0f,
            spikeCount = spikeCount,
            clippedSamples = clippedCount,
            flatTopRun = maxFlatTopRun,
            completenessPct = completenessPct,
            internalGapPct = internalGapPct,
            expectedBuckets = expectedBuckets,
            hasCalibrationFlag = hasCalibrationFlag,
            hasAmpSaturationFlag = hasAmpSaturationFlag,
            hasDigitizerClipFlag = hasDigitizerClipFlag,
            hasSpikeOrGlitchFlag = hasSpikeOrGlitchFlag,
            hasTelemetrySyncFlag = hasTelemetrySyncFlag,
            hasTimeQuestionableFlag = hasTimeQuestionableFlag
        )
    }

    fun formatCounts(value: Double): String {
        val absVal = abs(value)
        val sign = if (value < 0) "-" else if (value > 0) "+" else ""
        return when {
            absVal >= 1_000_000.0 -> String.format(Locale.US, "%s%.2fM", sign, absVal / 1_000_000.0)
            absVal >= 1_000.0 -> String.format(Locale.US, "%s%.1fk", sign, absVal / 1_000.0)
            else -> String.format(Locale.US, "%s%.0f", sign, absVal)
        }
    }
}
