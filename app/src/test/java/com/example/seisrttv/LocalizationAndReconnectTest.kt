package com.example.seisrttv

import com.example.seisrttv.data.dsp.SignalHealthStatus
import com.example.seisrttv.data.dsp.SignalIssueCategory
import com.example.seisrttv.data.dsp.SignalQualityAnalyzer
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.data.seedlink.SeedLinkClient
import com.example.seisrttv.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalizationAndReconnectTest {

    @Test
    fun appLanguageDefaultIsIndonesianAndStringsSwitchCleanly() {
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.DEFAULT)

        val idStrings = stringsFor(AppLanguage.INDONESIAN)
        val enStrings = stringsFor(AppLanguage.ENGLISH)

        assertEquals("MEMUAT SISTEM", idStrings.splashLoadingSystem)
        assertEquals("LOADING SYSTEM", enStrings.splashLoadingSystem)
        assertEquals("Kosongkan", idStrings.clearCatalogBtn)
        assertEquals("Clear", enStrings.clearCatalogBtn)
        assertEquals("START STREAM", enStrings.startStreamBtn)
        assertEquals("MULAI STREAM", idStrings.startStreamBtn)
    }

    @Test
    fun signalQualityAnalyzerSupportsEnglishDiagnosticsAndLabels() {
        val flatSamples = List(200) { 100 }
        val stats = SignalQualityAnalyzer.computeRawStats(
            samples = flatSamples,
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

        val reportEn = SignalQualityAnalyzer.analyze(
            packetCount = 5L,
            feedLatencyMs = 1_000L,
            stats = stats,
            language = AppLanguage.ENGLISH
        )

        assertEquals(SignalHealthStatus.CRITICAL, reportEn.status)
        assertEquals("FLAT", reportEn.shortBadge)
        assertEquals("FAULT", reportEn.status.localizedLabel(AppLanguage.ENGLISH))
        assertEquals("Physical Sensor", SignalIssueCategory.SENSOR.localizedLabel(AppLanguage.ENGLISH))
        assertTrue(reportEn.summary.contains("Flatline", ignoreCase = true))
        assertTrue(reportEn.issues.any { it.title.contains("Flatline", ignoreCase = true) })
        assertTrue(reportEn.issues.none { it.detail.contains("sampel", ignoreCase = true) })
    }

    @Test
    fun streamKeyMergeWithMaxLimitReturnsEnglishWarningWhenRequested() {
        val existing = (1..StreamKey.MAX_ACTIVE_STREAMS).map { idx ->
            StreamKey("GE", "STA$idx", "", "BHZ")
        }
        val incoming = listOf(StreamKey("GE", "EXTRA", "", "SHZ"))

        val result = StreamKey.mergeWithMaxLimit(
            existing = existing,
            incoming = incoming,
            maxLimit = StreamKey.MAX_ACTIVE_STREAMS,
            language = AppLanguage.ENGLISH
        )

        assertTrue(result.addedStreams.isEmpty())
        assertTrue(result.warningMessage?.contains("Maximum limit") == true)
    }

    @Test
    fun seedLinkComputeResumeTimeMsResumesFromExactLastStationEndWithSmoothCap() {
        val client = SeedLinkClient()
        val nowMs = 1_700_000_300_000L
        val recentEndMs = nowMs - 20_000L

        // Short outage (20s): resumes seamlessly from last station packet with 500ms overlap
        val exactResume = client.computeResumeTimeMs(
            stationLastEndMs = recentEndMs,
            nowMs = nowMs,
            backfillSeconds = 300,
            stationCount = 4
        )
        assertEquals(recentEndMs - 500L, exactResume)

        // Long outage (10 minutes) with many stations: capped to 15s catch-up so live stream doesn't lag
        val longOutageEndMs = nowMs - 600_000L
        val cappedResume = client.computeResumeTimeMs(
            stationLastEndMs = longOutageEndMs,
            nowMs = nowMs,
            backfillSeconds = 300,
            stationCount = 40
        )
        assertEquals(nowMs - 15_000L, cappedResume)

        val initialBackfill = client.computeResumeTimeMs(
            stationLastEndMs = 0L,
            nowMs = nowMs,
            backfillSeconds = 180,
            stationCount = 4
        )
        assertEquals(nowMs - 180_000L, initialBackfill)

        val liveOnly = client.computeResumeTimeMs(
            stationLastEndMs = 0L,
            nowMs = nowMs,
            backfillSeconds = 0,
            stationCount = 4
        )
        assertNull(liveOnly)
    }
}
