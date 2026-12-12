package com.example.seisrttv

import com.example.seisrttv.data.dsp.SignalHealthStatus
import com.example.seisrttv.data.dsp.SignalIssueCategory
import com.example.seisrttv.data.dsp.SignalQualityAnalyzer
import com.example.seisrttv.data.dsp.TraceChannelBuffer
import com.example.seisrttv.data.miniseed.MiniSeedRecord
import com.example.seisrttv.data.model.FilterPreset
import com.example.seisrttv.data.model.GainMode
import com.example.seisrttv.data.model.StreamKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class SignalQualityAnalyzerTest {

    @Test
    fun healthySignal_returnsGoodStatusAndOkBadge() {
        val samples = List(400) { i ->
            (350.0 * sin(2.0 * PI * i / 18.0) + 120.0 * sin(2.0 * PI * i / 7.0)).roundToInt()
        }
        val stats = SignalQualityAnalyzer.computeRawStats(
            samples = samples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 100,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val report = SignalQualityAnalyzer.analyze(
            packetCount = 10L,
            feedLatencyMs = 1_500L,
            stats = stats
        )

        assertEquals(SignalHealthStatus.GOOD, report.status)
        assertEquals("OK", report.shortBadge)
        assertTrue(report.issues.isEmpty())
    }

    @Test
    fun smoothEarthquakeWaveform_doesNotTriggerFalseSpikeWarning() {
        // High-amplitude smooth seismic wave (1 Hz @ 20 Hz sampling rate, peak 450,000 counts)
        val samples = List(600) { i ->
            val envelope = if (i in 150..450) 450_000.0 else 600.0
            (envelope * sin(2.0 * PI * i / 20.0)).roundToInt()
        }
        val stats = SignalQualityAnalyzer.computeRawStats(
            samples = samples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 120,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val report = SignalQualityAnalyzer.analyze(
            packetCount = 12L,
            feedLatencyMs = 2_000L,
            stats = stats
        )

        assertEquals(0, stats.spikeCount)
        assertEquals(SignalHealthStatus.GOOD, report.status)
        assertEquals("OK", report.shortBadge)
    }

    @Test
    fun deadSensorFlatline_returnsCriticalFlatBadge() {
        val samples = List(200) { 42 }
        val stats = SignalQualityAnalyzer.computeRawStats(
            samples = samples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 50,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val report = SignalQualityAnalyzer.analyze(
            packetCount = 5L,
            feedLatencyMs = 1_000L,
            stats = stats
        )

        assertEquals(SignalHealthStatus.CRITICAL, report.status)
        assertEquals("FLAT", report.shortBadge)
        assertTrue(report.issues.any { it.category == SignalIssueCategory.SENSOR })
    }

    @Test
    fun adc24BitClipping_returnsCriticalClipBadge() {
        val samples = MutableList(300) { i ->
            (300_000.0 * sin(2.0 * PI * i / 25.0)).roundToInt()
        }
        // Flat-top saturated samples near 24-bit ADC limit
        for (i in 100..108) {
            samples[i] = 8_388_607
        }
        val stats = SignalQualityAnalyzer.computeRawStats(
            samples = samples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 80,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val report = SignalQualityAnalyzer.analyze(
            packetCount = 8L,
            feedLatencyMs = 2_000L,
            stats = stats
        )

        assertEquals(SignalHealthStatus.CRITICAL, report.status)
        assertEquals("CLIP", report.shortBadge)
        assertTrue(stats.clippedSamples >= 3)
    }

    @Test
    fun extremeAndWarningDcOffset_diagnosesDcBadge() {
        val warnSamples = List(200) { i -> 2_000_000 + (i % 5) * 40 }
        val warnStats = SignalQualityAnalyzer.computeRawStats(
            samples = warnSamples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 40,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val warnReport = SignalQualityAnalyzer.analyze(5L, 1_000L, warnStats)
        assertEquals(SignalHealthStatus.WARNING, warnReport.status)
        assertEquals("DC↑", warnReport.shortBadge)

        val critSamples = List(200) { i -> -4_200_000 + (i % 5) * 40 }
        val critStats = SignalQualityAnalyzer.computeRawStats(
            samples = critSamples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 40,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val critReport = SignalQualityAnalyzer.analyze(5L, 1_000L, critStats)
        assertEquals(SignalHealthStatus.CRITICAL, critReport.status)
        assertEquals("DC↑", critReport.shortBadge)
    }

    @Test
    fun isolatedElectronicSpikes_diagnosesSpikeWarningAndCritical() {
        val samples = MutableList(300) { i -> (200.0 * sin(2.0 * PI * i / 15.0)).roundToInt() }
        // Inject 3 sharp single-sample glitches
        samples[50] = 55_000
        samples[130] = -60_000
        samples[220] = 50_000

        val warnStats = SignalQualityAnalyzer.computeRawStats(
            samples = samples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 60,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val warnReport = SignalQualityAnalyzer.analyze(6L, 1_200L, warnStats)
        assertEquals(SignalHealthStatus.WARNING, warnReport.status)
        assertEquals("SPIKE", warnReport.shortBadge)
        assertTrue(warnStats.spikeCount >= 3)

        // Inject 3 more spikes -> CRITICAL
        samples[70] = -58_000
        samples[170] = 62_000
        samples[260] = -54_000
        val critStats = SignalQualityAnalyzer.computeRawStats(
            samples = samples,
            completenessPct = 100f,
            internalGapPct = 0f,
            expectedBuckets = 60,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )
        val critReport = SignalQualityAnalyzer.analyze(6L, 1_200L, critStats)
        assertEquals(SignalHealthStatus.CRITICAL, critReport.status)
        assertEquals("SPIKE", critReport.shortBadge)
    }

    @Test
    fun staleFeedAndTelemetryGap_returnsCriticalStaleOrGap() {
        val samples = List(200) { i -> (250.0 * sin(2.0 * PI * i / 12.0)).roundToInt() }
        val gapStats = SignalQualityAnalyzer.computeRawStats(
            samples = samples,
            completenessPct = 65f,
            internalGapPct = 35f,
            expectedBuckets = 60,
            hasCalibrationFlag = false,
            hasAmpSaturationFlag = false,
            hasDigitizerClipFlag = false,
            hasSpikeOrGlitchFlag = false,
            hasTelemetrySyncFlag = false,
            hasTimeQuestionableFlag = false
        )

        val gapReport = SignalQualityAnalyzer.analyze(4L, 2_000L, gapStats)
        assertEquals(SignalHealthStatus.CRITICAL, gapReport.status)
        assertEquals("GAP", gapReport.shortBadge)

        val staleReport = SignalQualityAnalyzer.analyze(4L, 75_000L, gapStats)
        assertEquals(SignalHealthStatus.CRITICAL, staleReport.status)
        assertEquals("STALE", staleReport.shortBadge)
    }

    @Test
    fun traceChannelBuffer_populatesQualityReportFromRawSamplesAndSeedFlags() {
        val stream = StreamKey("IA", "BBJI", "", "BHZ")
        val buffer = TraceChannelBuffer(stream, FilterPreset.RMHP_BW_BP)
        val baseTime = 1_700_000_000_000L

        // Bandpass filter removes DC offset visually, yet raw quality diagnostics must still catch high DC offset & SEED clock flag
        buffer.appendRecord(
            MiniSeedRecord(
                sequenceNumber = "000010",
                quality = 'D',
                streamKey = stream,
                startTimeMs = baseTime,
                sampleRateHz = 20.0,
                numSamples = 120,
                encoding = 10,
                samples = IntArray(120) { i -> 4_000_000 + (i % 6) * 80 },
                activityFlags = 0x01,       // Calibration active
                ioAndClockFlags = 0,
                dataQualityFlags = 0x80     // Time tag questionable
            )
        )

        val state = buffer.buildRenderState(
            windowStartMs = baseTime,
            windowEndMs = baseTime + 10_000L,
            nowUtcMs = baseTime + 7_000L,
            gainMode = GainMode.AUTO,
            numBuckets = 40
        )

        assertEquals(SignalHealthStatus.CRITICAL, state.qualityReport.status)
        assertEquals("DC↑", state.qualityReport.shortBadge)
        assertTrue(state.qualityReport.stats.hasCalibrationFlag)
        assertTrue(state.qualityReport.stats.hasTimeQuestionableFlag)
        assertTrue(state.qualityReport.issues.any { it.title.contains("Kalibrasi") })
        assertTrue(state.qualityReport.issues.any { it.title.contains("GPS") })
    }
}
