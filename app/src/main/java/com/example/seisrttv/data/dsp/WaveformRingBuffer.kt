package com.example.seisrttv.data.dsp

import com.example.seisrttv.data.miniseed.MiniSeedRecord
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.data.model.FilterPreset
import com.example.seisrttv.data.model.GainMode
import com.example.seisrttv.data.model.StreamKey
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class WaveSegment(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val sampleRateHz: Double,
    val rawSamples: IntArray,
    var filteredSamples: FloatArray,
    val activityFlags: Int = 0,
    val ioAndClockFlags: Int = 0,
    val dataQualityFlags: Int = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WaveSegment) return false
        return startTimeMs == other.startTimeMs && rawSamples.size == other.rawSamples.size
    }

    override fun hashCode(): Int {
        var result = startTimeMs.hashCode()
        result = 31 * result + rawSamples.size
        return result
    }
}

/**
 * Pre-decimated pixel-envelope snapshot ready for zero-allocation Canvas drawing.
 */
data class TraceRenderState(
    val streamKey: StreamKey,
    val sampleRateHz: Double,
    val bucketMins: FloatArray,
    val bucketMaxs: FloatArray,
    val bucketHasData: BooleanArray,
    val windowMean: Float,
    val halfRange: Float,
    val peakCounts: Long,
    val lastDataEndTimeMs: Long,
    val feedLatencyMs: Long,
    val staLtaRatio: Float,
    val isTriggered: Boolean,
    val packetCount: Long,
    val lastSequence: String,
    val qualityReport: StationQualityReport = StationQualityReport()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TraceRenderState) return false
        return streamKey == other.streamKey &&
            lastDataEndTimeMs == other.lastDataEndTimeMs &&
            packetCount == other.packetCount &&
            halfRange == other.halfRange &&
            qualityReport.status == other.qualityReport.status &&
            qualityReport.shortBadge == other.qualityReport.shortBadge &&
            qualityReport.summary == other.qualityReport.summary &&
            bucketMins.contentEquals(other.bucketMins)
    }

    override fun hashCode(): Int {
        var result = streamKey.hashCode()
        result = 31 * result + lastDataEndTimeMs.hashCode()
        result = 31 * result + packetCount.hashCode()
        return result
    }
}

/**
 * Thread-safe per-channel ring buffer storing up to 35 minutes of waveform segments,
 * maintaining continuous IIR filter state across contiguous MiniSEED packets,
 * and computing fast min-max pixel envelopes + STA/LTA trigger metrics.
 */
class TraceChannelBuffer(
    val streamKey: StreamKey,
    initialFilter: FilterPreset = FilterPreset.NO_FILTER
) {
    companion object {
        private const val RETENTION_MS = 35 * 60_000L
        private const val DEFAULT_BUCKETS = 360
        private const val QUALITY_RECOMPUTE_INTERVAL_MS = 1_500L
    }

    private val lock = Any()
    private val segments = ArrayList<WaveSegment>(256)
    private var activeFilter: FilterPreset = initialFilter
    private var filterChain: SeismicFilterChain? = null
    private var sampleRateHz: Double = 0.0
    private var lastEndTimeMs: Long = 0L
    private var lastSequence: String = "---"
    private var packetCount: Long = 0L

    private var cachedQualityReport: StationQualityReport? = null
    private var lastQualityEvalTimeMs: Long = 0L
    private var lastQualityEvalLanguage: AppLanguage? = null
    private var lastQualityPacketCount: Long = -1L

    fun appendRecord(record: MiniSeedRecord) {
        if (record.numSamples <= 0 || record.sampleRateHz <= 0.0) return
        synchronized(lock) {
            val sr = record.sampleRateHz
            if (filterChain == null || sampleRateHz != sr) {
                sampleRateHz = sr
                filterChain = SeismicFilterChain(activeFilter, sr).apply {
                    reset(record.samples[0].toDouble())
                }
            } else if (lastEndTimeMs > 0L) {
                val periodMs = 1000.0 / sr
                val gapMs = abs(record.startTimeMs - (lastEndTimeMs + periodMs))
                if (gapMs > max(200.0, periodMs * 3.0)) {
                    filterChain?.reset(record.samples[0].toDouble())
                }
            }

            // Avoid duplicate records arriving on reconnect overlap (scan recent tail)
            for (i in segments.lastIndex downTo max(0, segments.size - 16)) {
                val existing = segments[i]
                if (existing.startTimeMs == record.startTimeMs && existing.endTimeMs == record.endTimeMs) {
                    return
                }
                if (record.startTimeMs >= existing.startTimeMs && record.endTimeMs <= existing.endTimeMs) {
                    return
                }
                if (existing.endTimeMs < record.startTimeMs) break
            }

            val filtered = filterChain?.processInto(record.samples)
                ?: FloatArray(record.samples.size) { record.samples[it].toFloat() }

            val seg = WaveSegment(
                startTimeMs = record.startTimeMs,
                endTimeMs = record.endTimeMs,
                sampleRateHz = sr,
                rawSamples = record.samples,
                filteredSamples = filtered,
                activityFlags = record.activityFlags,
                ioAndClockFlags = record.ioAndClockFlags,
                dataQualityFlags = record.dataQualityFlags
            )

            // Maintain chronological order via O(k) reverse scan instead of full copy+sort
            if (segments.isEmpty() || record.startTimeMs >= segments.last().startTimeMs) {
                segments.add(seg)
            } else {
                var insertIdx = segments.size
                while (insertIdx > 0 && segments[insertIdx - 1].startTimeMs > record.startTimeMs) {
                    insertIdx--
                }
                segments.add(insertIdx, seg)
            }

            lastEndTimeMs = max(lastEndTimeMs, record.endTimeMs)
            lastSequence = record.sequenceNumber
            packetCount++

            val cutoff = lastEndTimeMs - RETENTION_MS
            var pruneCount = 0
            while (pruneCount < segments.size && segments[pruneCount].endTimeMs < cutoff) {
                pruneCount++
            }
            if (pruneCount > 0) {
                segments.subList(0, pruneCount).clear()
            }
        }
    }

    fun setFilterPreset(preset: FilterPreset) {
        synchronized(lock) {
            if (activeFilter == preset) return
            activeFilter = preset
            cachedQualityReport = null
            if (sampleRateHz <= 0.0) return

            val chain = SeismicFilterChain(preset, sampleRateHz)
            filterChain = chain

            var prevEnd = 0L
            for (seg in segments) {
                if (seg.rawSamples.isEmpty()) continue
                val periodMs = 1000.0 / seg.sampleRateHz
                if (prevEnd == 0L || abs(seg.startTimeMs - (prevEnd + periodMs)) > max(200.0, periodMs * 3.0)) {
                    chain.reset(seg.rawSamples[0].toDouble())
                }
                seg.filteredSamples = chain.processInto(seg.rawSamples)
                prevEnd = seg.endTimeMs
            }
        }
    }

    val currentLastEndTimeMs: Long
        get() = synchronized(lock) { lastEndTimeMs }

    fun buildRenderState(
        windowStartMs: Long,
        windowEndMs: Long,
        nowUtcMs: Long,
        gainMode: GainMode,
        numBuckets: Int = DEFAULT_BUCKETS,
        language: AppLanguage = AppLanguage.INDONESIAN
    ): TraceRenderState {
        synchronized(lock) {
            val mins = FloatArray(numBuckets) { Float.POSITIVE_INFINITY }
            val maxs = FloatArray(numBuckets) { Float.NEGATIVE_INFINITY }
            val hasData = BooleanArray(numBuckets)
            val spanMs = max(1L, windowEndMs - windowStartMs).toDouble()

            var sum = 0.0
            var totalCount = 0L

            // STA/LTA accumulators over the latest 30s of data
            val staWindowStart = max(windowStartMs, windowEndMs - 1_500L)
            val ltaWindowStart = max(windowStartMs, windowEndMs - 30_000L)
            var staSum = 0.0
            var staCount = 0
            var ltaSum = 0.0
            var ltaCount = 0

            // First pass: accumulate min/max buckets + window mean
            for (seg in segments) {
                if (seg.endTimeMs < windowStartMs || seg.startTimeMs > windowEndMs) continue
                val sr = seg.sampleRateHz
                if (sr <= 0.0) continue
                val stepMs = 1000.0 / sr
                val samples = seg.filteredSamples
                val n = samples.size

                val firstIdx = if (seg.startTimeMs < windowStartMs) {
                    ((windowStartMs - seg.startTimeMs) / stepMs).toInt().coerceIn(0, n)
                } else 0
                val lastIdx = if (seg.endTimeMs > windowEndMs) {
                    (((windowEndMs - seg.startTimeMs) / stepMs).toInt() + 1).coerceIn(0, n)
                } else n

                for (i in firstIdx until lastIdx) {
                    val tMs = seg.startTimeMs + i * stepMs
                    if (tMs < windowStartMs || tMs > windowEndMs) continue
                    val b = (((tMs - windowStartMs) / spanMs) * numBuckets).toInt().coerceIn(0, numBuckets - 1)
                    val v = samples[i]
                    if (v < mins[b]) mins[b] = v
                    if (v > maxs[b]) maxs[b] = v
                    hasData[b] = true
                    sum += v
                    totalCount++
                }
            }

            val mean = if (totalCount > 0L) (sum / totalCount).toFloat() else 0f

            // Compute centered peak & STA/LTA
            var globalPeak = 0f
            for (b in 0 until numBuckets) {
                if (hasData[b]) {
                    mins[b] -= mean
                    maxs[b] -= mean
                    val p = max(abs(mins[b]), abs(maxs[b]))
                    if (p > globalPeak) globalPeak = p
                } else {
                    mins[b] = 0f
                    maxs[b] = 0f
                }
            }

            // Lightweight STA/LTA over last 30s
            for (seg in segments) {
                if (seg.endTimeMs < ltaWindowStart || seg.startTimeMs > windowEndMs) continue
                val sr = seg.sampleRateHz
                if (sr <= 0.0) continue
                val stepMs = 1000.0 / sr
                val samples = seg.filteredSamples
                for (i in samples.indices) {
                    val tMs = (seg.startTimeMs + i * stepMs).toLong()
                    if (tMs in ltaWindowStart..windowEndMs) {
                        val amp = abs(samples[i] - mean).toDouble()
                        ltaSum += amp
                        ltaCount++
                        if (tMs >= staWindowStart) {
                            staSum += amp
                            staCount++
                        }
                    }
                }
            }

            val staAvg = if (staCount > 0) staSum / staCount else 0.0
            val ltaAvg = if (ltaCount > 0) ltaSum / ltaCount else 0.0
            val staLta = if (ltaAvg > 1e-3) (staAvg / ltaAvg).toFloat() else 1.0f

            val baseHalfRange = max(10f, globalPeak * 1.15f)
            val halfRange = when (gainMode) {
                GainMode.AUTO -> baseHalfRange
                else -> max(1f, baseHalfRange / gainMode.multiplier)
            }

            val latency = if (lastEndTimeMs > 0L) max(0L, nowUtcMs - lastEndTimeMs) else -1L

            val needQualityRecompute = cachedQualityReport == null ||
                lastQualityEvalLanguage != language ||
                (packetCount > 0L) != (lastQualityPacketCount > 0L) ||
                (nowUtcMs - lastQualityEvalTimeMs) >= QUALITY_RECOMPUTE_INTERVAL_MS

            val qualityReport = if (!needQualityRecompute) {
                cachedQualityReport!!
            } else {
                // Compute gap completeness and raw sensor/signal quality diagnostics
                var firstBucket = -1
                var lastBucket = -1
                var validBuckets = 0
                for (b in 0 until numBuckets) {
                    if (hasData[b]) {
                        if (firstBucket == -1) firstBucket = b
                        lastBucket = b
                        validBuckets++
                    }
                }
                val expectedBuckets = if (firstBucket != -1 && lastBucket >= firstBucket) {
                    lastBucket - firstBucket + 1
                } else 0
                val completenessPct = if (expectedBuckets > 0) {
                    (validBuckets * 100f) / expectedBuckets.toFloat()
                } else 0f
                val internalGapPct = if (expectedBuckets > 0) {
                    ((expectedBuckets - validBuckets) * 100f) / expectedBuckets.toFloat()
                } else 0f

                val recentRawSamples = ArrayList<Int>(2048)
                var hasCalibrationFlag = false
                var hasAmpSatFlag = false
                var hasDigitizerClipFlag = false
                var hasSpikeOrGlitchFlag = false
                var hasTelemetrySyncFlag = false
                var hasTimeQuestionableFlag = false

                // Inspect up to latest ~3000 raw samples in the current window
                val diagWindowStart = max(windowStartMs, windowEndMs - 60_000L)
                val maxDiagSamples = 3_000
                for (idx in segments.indices.reversed()) {
                    val seg = segments[idx]
                    if (seg.endTimeMs < diagWindowStart && recentRawSamples.isNotEmpty()) break
                    if (seg.startTimeMs > windowEndMs) continue

                    if ((seg.activityFlags and 0x01) != 0) hasCalibrationFlag = true
                    if ((seg.dataQualityFlags and 0x01) != 0) hasAmpSatFlag = true
                    if ((seg.dataQualityFlags and 0x02) != 0) hasDigitizerClipFlag = true
                    if ((seg.dataQualityFlags and 0x0C) != 0) hasSpikeOrGlitchFlag = true
                    if ((seg.dataQualityFlags and 0x20) != 0) hasTelemetrySyncFlag = true
                    if ((seg.dataQualityFlags and 0x80) != 0) hasTimeQuestionableFlag = true

                    val raw = seg.rawSamples
                    val remaining = maxDiagSamples - recentRawSamples.size
                    if (remaining > 0 && raw.isNotEmpty()) {
                        val takeStart = max(0, raw.size - remaining)
                        for (j in raw.lastIndex downTo takeStart) {
                            recentRawSamples.add(raw[j])
                        }
                    }
                    if (recentRawSamples.size >= maxDiagSamples && seg.startTimeMs < diagWindowStart) break
                }
                recentRawSamples.reverse()

                val rawStats = SignalQualityAnalyzer.computeRawStats(
                    samples = recentRawSamples,
                    completenessPct = completenessPct,
                    internalGapPct = internalGapPct,
                    expectedBuckets = expectedBuckets,
                    hasCalibrationFlag = hasCalibrationFlag,
                    hasAmpSaturationFlag = hasAmpSatFlag,
                    hasDigitizerClipFlag = hasDigitizerClipFlag,
                    hasSpikeOrGlitchFlag = hasSpikeOrGlitchFlag,
                    hasTelemetrySyncFlag = hasTelemetrySyncFlag,
                    hasTimeQuestionableFlag = hasTimeQuestionableFlag
                )
                SignalQualityAnalyzer.analyze(
                    packetCount = packetCount,
                    feedLatencyMs = latency,
                    stats = rawStats,
                    language = language
                ).also {
                    cachedQualityReport = it
                    lastQualityEvalTimeMs = nowUtcMs
                    lastQualityEvalLanguage = language
                    lastQualityPacketCount = packetCount
                }
            }

            return TraceRenderState(
                streamKey = streamKey,
                sampleRateHz = sampleRateHz,
                bucketMins = mins,
                bucketMaxs = maxs,
                bucketHasData = hasData,
                windowMean = mean,
                halfRange = halfRange,
                peakCounts = globalPeak.toLong(),
                lastDataEndTimeMs = lastEndTimeMs,
                feedLatencyMs = latency,
                staLtaRatio = staLta,
                isTriggered = staLta >= 3.2f && globalPeak > 25f,
                packetCount = packetCount,
                lastSequence = lastSequence,
                qualityReport = qualityReport
            )
        }
    }

    /**
     * Extracts raw demeaned points for high-resolution single-trace inspection.
     */
    fun extractRawPoints(windowStartMs: Long, windowEndMs: Long, maxPoints: Int = 1800): List<Pair<Long, Float>> {
        synchronized(lock) {
            val collected = ArrayList<Pair<Long, Float>>(maxPoints)
            var sum = 0.0
            for (seg in segments) {
                if (seg.endTimeMs < windowStartMs || seg.startTimeMs > windowEndMs) continue
                val stepMs = if (seg.sampleRateHz > 0.0) 1000.0 / seg.sampleRateHz else continue
                val samples = seg.filteredSamples
                for (i in samples.indices) {
                    val t = (seg.startTimeMs + i * stepMs).toLong()
                    if (t in windowStartMs..windowEndMs) {
                        val v = samples[i]
                        collected.add(t to v)
                        sum += v
                    }
                }
            }
            if (collected.isEmpty()) return emptyList()
            val mean = (sum / collected.size).toFloat()
            val stride = max(1, collected.size / maxPoints)
            val out = ArrayList<Pair<Long, Float>>(min(maxPoints, collected.size))
            var idx = 0
            while (idx < collected.size) {
                val (t, v) = collected[idx]
                out.add(t to (v - mean))
                idx += stride
            }
            return out
        }
    }
}
