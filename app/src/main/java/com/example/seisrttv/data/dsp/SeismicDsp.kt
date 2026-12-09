package com.example.seisrttv.data.dsp

import com.example.seisrttv.data.model.FilterPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * First-order IIR stage used alongside a second-order biquad (Q=1.0) to realize
 * true 3rd-order Butterworth responses (BW(3, ...)).
 */
class FirstOrderStage(
    private val b0: Double,
    private val b1: Double,
    private val a1: Double
) {
    private var x1 = 0.0
    private var y1 = 0.0

    fun reset() {
        x1 = 0.0
        y1 = 0.0
    }

    fun processSample(x: Double): Double {
        val y = b0 * x + b1 * x1 - a1 * y1
        x1 = x
        y1 = y
        return y
    }

    companion object {
        fun highPass(sampleRateHz: Double, cutoffHz: Double): FirstOrderStage? {
            if (sampleRateHz <= 0.0 || cutoffHz <= 0.0 || cutoffHz >= sampleRateHz * 0.45) return null
            val k = tan(PI * cutoffHz / sampleRateHz)
            val norm = 1.0 + k
            return FirstOrderStage(
                b0 = 1.0 / norm,
                b1 = -1.0 / norm,
                a1 = (k - 1.0) / norm
            )
        }

        fun lowPass(sampleRateHz: Double, cutoffHz: Double): FirstOrderStage? {
            if (sampleRateHz <= 0.0 || cutoffHz <= 0.0 || cutoffHz >= sampleRateHz * 0.45) return null
            val k = tan(PI * cutoffHz / sampleRateHz)
            val norm = 1.0 + k
            return FirstOrderStage(
                b0 = k / norm,
                b1 = k / norm,
                a1 = (k - 1.0) / norm
            )
        }
    }
}

/**
 * Second-order Butterworth biquad IIR filter stage.
 */
class BiquadStage(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double
) {
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    fun reset() {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
    }

    fun processSample(x: Double): Double {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1
        x1 = x
        y2 = y1
        y1 = y
        return y
    }

    companion object {
        private const val BUTTERWORTH_2ND_Q = 0.7071067811865476

        fun highPass(
            sampleRateHz: Double,
            cutoffHz: Double,
            q: Double = BUTTERWORTH_2ND_Q
        ): BiquadStage? {
            if (sampleRateHz <= 0.0 || cutoffHz <= 0.0 || cutoffHz >= sampleRateHz * 0.45) return null
            val w0 = 2.0 * PI * cutoffHz / sampleRateHz
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            val b0 = ((1.0 + cosW0) / 2.0) / a0
            val b1 = (-(1.0 + cosW0)) / a0
            val b2 = ((1.0 + cosW0) / 2.0) / a0
            val a1 = (-2.0 * cosW0) / a0
            val a2 = (1.0 - alpha) / a0
            return BiquadStage(b0, b1, b2, a1, a2)
        }

        fun lowPass(
            sampleRateHz: Double,
            cutoffHz: Double,
            q: Double = BUTTERWORTH_2ND_Q
        ): BiquadStage? {
            if (sampleRateHz <= 0.0 || cutoffHz <= 0.0 || cutoffHz >= sampleRateHz * 0.45) return null
            val w0 = 2.0 * PI * cutoffHz / sampleRateHz
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            val b0 = ((1.0 - cosW0) / 2.0) / a0
            val b1 = (1.0 - cosW0) / a0
            val b2 = ((1.0 - cosW0) / 2.0) / a0
            val a1 = (-2.0 * cosW0) / a0
            val a2 = (1.0 - alpha) / a0
            return BiquadStage(b0, b1, b2, a1, a2)
        }
    }
}

/**
 * SeisComP RMHP(windowSec): Causal Running-Mean High-Pass filter.
 * Subtracts a sliding window average of `windowSec` seconds to strip DC and ultra-low drift.
 */
class RunningMeanHighPass(
    sampleRateHz: Double,
    windowSec: Double
) {
    private val windowSize = (sampleRateHz * windowSec).roundToInt().coerceAtLeast(1)
    private val ring = DoubleArray(windowSize)
    private var cursor = 0
    private var filled = 0
    private var runningSum = 0.0
    private var stepsSinceResync = 0

    fun reset() {
        ring.fill(0.0)
        cursor = 0
        filled = 0
        runningSum = 0.0
        stepsSinceResync = 0
    }

    fun processSample(x: Double): Double {
        if (filled < windowSize) {
            ring[cursor] = x
            runningSum += x
            filled++
        } else {
            runningSum -= ring[cursor]
            ring[cursor] = x
            runningSum += x
        }
        cursor = (cursor + 1) % windowSize

        stepsSinceResync++
        if (stepsSinceResync >= 4096) {
            var exactSum = 0.0
            for (i in 0 until filled) {
                exactSum += ring[i]
            }
            runningSum = exactSum
            stepsSinceResync = 0
        }

        val mean = runningSum / filled.toDouble()
        return x - mean
    }
}

/**
 * SeisComP ITAPER(durationSec): Initial cosine ramp-in after stream start or data gap
 * so IIR Butterworth stages do not produce startup transient spikes.
 */
class InitialTaper(
    sampleRateHz: Double,
    durationSec: Double
) {
    private val totalSamples = (sampleRateHz * durationSec).roundToInt().coerceAtLeast(1)
    private var sampleIndex = 0

    fun reset() {
        sampleIndex = 0
    }

    fun processSample(x: Double): Double {
        if (sampleIndex >= totalSamples) return x
        val factor = 0.5 * (1.0 - cos(PI * sampleIndex.toDouble() / totalSamples.toDouble()))
        sampleIndex++
        return x * factor
    }
}

/**
 * SeisComP-compatible filter chain supporting:
 * - No filter
 * - RMHP(2)>>ITAPER(5)>>BW(3, 0.5, 8.0)
 * - RMHP(2)>>ITAPER(5)>>BW_HP(3, 3)
 */
class SeismicFilterChain(
    val preset: FilterPreset,
    val sampleRateHz: Double
) {
    private val rmhp: RunningMeanHighPass?
    private val taper: InitialTaper?
    private val hp1: FirstOrderStage?
    private val hp2: BiquadStage?
    private val lp1: FirstOrderStage?
    private val lp2: BiquadStage?

    init {
        when (preset) {
            FilterPreset.NO_FILTER -> {
                rmhp = null
                taper = null
                hp1 = null
                hp2 = null
                lp1 = null
                lp2 = null
            }
            FilterPreset.RMHP_BW_BP -> {
                rmhp = RunningMeanHighPass(sampleRateHz, 2.0)
                taper = InitialTaper(sampleRateHz, 5.0)
                hp1 = FirstOrderStage.highPass(sampleRateHz, 0.5)
                hp2 = BiquadStage.highPass(sampleRateHz, 0.5, q = 1.0)
                lp1 = FirstOrderStage.lowPass(sampleRateHz, 8.0)
                lp2 = BiquadStage.lowPass(sampleRateHz, 8.0, q = 1.0)
            }
            FilterPreset.RMHP_BW_HP -> {
                rmhp = RunningMeanHighPass(sampleRateHz, 2.0)
                taper = InitialTaper(sampleRateHz, 5.0)
                hp1 = FirstOrderStage.highPass(sampleRateHz, 3.0)
                hp2 = BiquadStage.highPass(sampleRateHz, 3.0, q = 1.0)
                lp1 = null
                lp2 = null
            }
        }
    }

    fun reset(@Suppress("UNUSED_PARAMETER") initialSample: Double? = null) {
        rmhp?.reset()
        taper?.reset()
        hp1?.reset()
        hp2?.reset()
        lp1?.reset()
        lp2?.reset()
    }

    fun processInto(rawSamples: IntArray): FloatArray {
        val out = FloatArray(rawSamples.size)
        if (rawSamples.isEmpty()) return out

        if (preset == FilterPreset.NO_FILTER) {
            for (i in rawSamples.indices) {
                out[i] = rawSamples[i].toFloat()
            }
            return out
        }

        for (i in rawSamples.indices) {
            var v = rawSamples[i].toDouble()
            rmhp?.let { v = it.processSample(v) }
            taper?.let { v = it.processSample(v) }
            hp1?.let { v = it.processSample(v) }
            hp2?.let { v = it.processSample(v) }
            lp1?.let { v = it.processSample(v) }
            lp2?.let { v = it.processSample(v) }
            out[i] = v.toFloat()
        }
        return out
    }
}
