package com.example.seisrttv.data.dsp

import com.example.seisrttv.data.model.FilterPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Second-order Butterworth biquad IIR filter for real-time seismic signal conditioning.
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
        private const val BUTTERWORTH_Q = 0.7071067811865476

        fun highPass(sampleRateHz: Double, cutoffHz: Double): BiquadStage? {
            if (sampleRateHz <= 0.0 || cutoffHz <= 0.0 || cutoffHz >= sampleRateHz * 0.45) return null
            val w0 = 2.0 * PI * cutoffHz / sampleRateHz
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * BUTTERWORTH_Q)
            val a0 = 1.0 + alpha
            val b0 = ((1.0 + cosW0) / 2.0) / a0
            val b1 = (-(1.0 + cosW0)) / a0
            val b2 = ((1.0 + cosW0) / 2.0) / a0
            val a1 = (-2.0 * cosW0) / a0
            val a2 = (1.0 - alpha) / a0
            return BiquadStage(b0, b1, b2, a1, a2)
        }

        fun lowPass(sampleRateHz: Double, cutoffHz: Double): BiquadStage? {
            if (sampleRateHz <= 0.0 || cutoffHz <= 0.0 || cutoffHz >= sampleRateHz * 0.45) return null
            val w0 = 2.0 * PI * cutoffHz / sampleRateHz
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * BUTTERWORTH_Q)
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

class SeismicFilterChain(
    val preset: FilterPreset,
    val sampleRateHz: Double
) {
    private val hp: BiquadStage?
    private val lp: BiquadStage?
    private var dcBaseline: Double? = null

    init {
        when (preset) {
            FilterPreset.RAW_DEMEAN -> {
                hp = null
                lp = null
            }
            FilterPreset.BW_P_WAVE -> {
                hp = BiquadStage.highPass(sampleRateHz, 0.7)
                lp = BiquadStage.lowPass(sampleRateHz, 2.0)
            }
            FilterPreset.BW_REGIONAL -> {
                hp = BiquadStage.highPass(sampleRateHz, 0.1)
                lp = BiquadStage.lowPass(sampleRateHz, 1.0)
            }
            FilterPreset.HP_HIGH_FREQ -> {
                hp = BiquadStage.highPass(sampleRateHz, 1.0)
                lp = null
            }
        }
    }

    fun reset(initialSample: Double? = null) {
        hp?.reset()
        lp?.reset()
        dcBaseline = initialSample
    }

    fun processInto(rawSamples: IntArray): FloatArray {
        val out = FloatArray(rawSamples.size)
        if (rawSamples.isEmpty()) return out

        if (preset == FilterPreset.RAW_DEMEAN) {
            for (i in rawSamples.indices) {
                out[i] = rawSamples[i].toFloat()
            }
            return out
        }

        if (dcBaseline == null) {
            dcBaseline = rawSamples[0].toDouble()
        }
        val offset = dcBaseline ?: 0.0

        for (i in rawSamples.indices) {
            var v = rawSamples[i].toDouble() - offset
            hp?.let { v = it.processSample(v) }
            lp?.let { v = it.processSample(v) }
            out[i] = v.toFloat()
        }
        return out
    }
}
