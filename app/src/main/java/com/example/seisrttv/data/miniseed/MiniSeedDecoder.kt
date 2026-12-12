package com.example.seisrttv.data.miniseed

import com.example.seisrttv.data.model.StreamKey

/**
 * Decoded MiniSEED 2.4 data record.
 */
data class MiniSeedRecord(
    val sequenceNumber: String,
    val quality: Char,
    val streamKey: StreamKey,
    val startTimeMs: Long,
    val sampleRateHz: Double,
    val numSamples: Int,
    val encoding: Int,
    val samples: IntArray,
    val rawPayloadText: String? = null,
    val activityFlags: Int = 0,
    val ioAndClockFlags: Int = 0,
    val dataQualityFlags: Int = 0
) {
    val endTimeMs: Long
        get() = if (sampleRateHz > 0.0 && numSamples > 0) {
            startTimeMs + ((numSamples - 1) * 1000.0 / sampleRateHz).toLong()
        } else {
            startTimeMs
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MiniSeedRecord) return false
        return sequenceNumber == other.sequenceNumber &&
            streamKey == other.streamKey &&
            startTimeMs == other.startTimeMs &&
            numSamples == other.numSamples
    }

    override fun hashCode(): Int {
        var result = sequenceNumber.hashCode()
        result = 31 * result + streamKey.hashCode()
        result = 31 * result + startTimeMs.hashCode()
        result = 31 * result + numSamples
        return result
    }
}

/**
 * High-speed, zero-JNI MiniSEED (SEED 2.4) binary decoder supporting Steim-1, Steim-2,
 * Int16, Int32, Float32, Float64, and ASCII (for SLINFO) payloads.
 */
object MiniSeedDecoder {

    private const val MIN_HEADER_SIZE = 48

    const val ENCODING_ASCII = 0
    const val ENCODING_INT16 = 1
    const val ENCODING_INT24 = 2
    const val ENCODING_INT32 = 3
    const val ENCODING_FLOAT32 = 4
    const val ENCODING_FLOAT64 = 5
    const val ENCODING_STEIM1 = 10
    const val ENCODING_STEIM2 = 11

    fun decode(record: ByteArray, length: Int = record.size): MiniSeedRecord? {
        if (length < MIN_HEADER_SIZE) return null

        val seq = ascii(record, 0, 6)
        val quality = record[6].toInt().toChar()

        val station = ascii(record, 8, 5).trim()
        val location = ascii(record, 13, 2).trim()
        val channel = ascii(record, 15, 3).trim()
        val network = ascii(record, 18, 2).trim()

        // Detect fixed-header byte order via BTIME year & dayOfYear range check
        val yearBE = readUInt16(record, 20, bigEndian = true)
        val doyBE = readUInt16(record, 22, bigEndian = true)
        val yearLE = readUInt16(record, 20, bigEndian = false)
        val doyLE = readUInt16(record, 22, bigEndian = false)

        val headerBigEndian = when {
            yearBE in 1900..2200 && doyBE in 0..366 -> true
            yearLE in 1900..2200 && doyLE in 0..366 -> false
            else -> true
        }

        val year = if (headerBigEndian) yearBE else yearLE
        val dayOfYear = if (headerBigEndian) doyBE else doyLE
        val hour = record[24].toInt() and 0xFF
        val minute = record[25].toInt() and 0xFF
        val second = record[26].toInt() and 0xFF
        val tenthsOfMillis = readUInt16(record, 28, headerBigEndian)

        val numSamples = readUInt16(record, 30, headerBigEndian)
        val rateFactor = readInt16(record, 32, headerBigEndian)
        val rateMultiplier = readInt16(record, 34, headerBigEndian)
        val activityFlags = record[36].toInt() and 0xFF
        val ioAndClockFlags = record[37].toInt() and 0xFF
        val dataQualityFlags = record[38].toInt() and 0xFF
        val numBlockettes = record[39].toInt() and 0xFF
        val timeCorrection = readInt32(record, 40, headerBigEndian)
        val dataOffset = readUInt16(record, 44, headerBigEndian)
        val firstBlocketteOffset = readUInt16(record, 46, headerBigEndian)

        var startTimeMs = btimeToEpochMs(year, dayOfYear, hour, minute, second, tenthsOfMillis)
        // Apply time correction if not already applied (activity bit 1 == 0x02)
        if ((activityFlags and 0x02) == 0 && timeCorrection != 0) {
            startTimeMs += timeCorrection / 10L
        }

        var sampleRateHz = computeSampleRate(rateFactor, rateMultiplier)
        var encoding = ENCODING_STEIM1
        var dataBigEndian = headerBigEndian
        var recordLength = length

        // Parse Blockettes (Blockette 1000 & Blockette 100)
        var blocketteOffset = firstBlocketteOffset
        var visited = 0
        while (blocketteOffset in MIN_HEADER_SIZE until length - 4 && visited < numBlockettes && visited < 16) {
            val type = readUInt16(record, blocketteOffset, headerBigEndian)
            val nextOffset = readUInt16(record, blocketteOffset + 2, headerBigEndian)
            when (type) {
                1000 -> {
                    if (blocketteOffset + 7 < length) {
                        encoding = record[blocketteOffset + 4].toInt() and 0xFF
                        dataBigEndian = (record[blocketteOffset + 5].toInt() and 0xFF) != 0
                        val recLenExp = record[blocketteOffset + 6].toInt() and 0xFF
                        if (recLenExp in 7..16) {
                            recordLength = minOf(length, 1 shl recLenExp)
                        }
                    }
                }
                100 -> {
                    if (blocketteOffset + 8 <= length) {
                        val b100Rate = Float.fromBits(readInt32(record, blocketteOffset + 4, headerBigEndian))
                        if (b100Rate.isFinite() && b100Rate > 0f) {
                            sampleRateHz = b100Rate.toDouble()
                        }
                    }
                }
            }
            if (nextOffset <= blocketteOffset) break
            blocketteOffset = nextOffset
            visited++
        }

        // Handle ASCII / SLINFO records
        if (encoding == ENCODING_ASCII || (numSamples == 0 && dataOffset in MIN_HEADER_SIZE until recordLength)) {
            val payload = if (dataOffset in MIN_HEADER_SIZE until recordLength) {
                String(record, dataOffset, recordLength - dataOffset, Charsets.UTF_8)
                    .trimEnd('\u0000', ' ', '\r', '\n')
            } else {
                ""
            }
            return MiniSeedRecord(
                sequenceNumber = seq,
                quality = quality,
                streamKey = StreamKey(network, station, location, channel),
                startTimeMs = startTimeMs,
                sampleRateHz = sampleRateHz,
                numSamples = numSamples,
                encoding = encoding,
                samples = IntArray(0),
                rawPayloadText = payload
            )
        }

        if (numSamples <= 0 || dataOffset < MIN_HEADER_SIZE || dataOffset >= recordLength) {
            return MiniSeedRecord(
                sequenceNumber = seq,
                quality = quality,
                streamKey = StreamKey(network, station, location, channel),
                startTimeMs = startTimeMs,
                sampleRateHz = sampleRateHz,
                numSamples = 0,
                encoding = encoding,
                samples = IntArray(0)
            )
        }

        val samples = when (encoding) {
            ENCODING_STEIM1 -> decodeSteim1(record, dataOffset, recordLength, numSamples, dataBigEndian)
            ENCODING_STEIM2 -> decodeSteim2(record, dataOffset, recordLength, numSamples, dataBigEndian)
            ENCODING_INT16 -> decodeInt16(record, dataOffset, recordLength, numSamples, dataBigEndian)
            ENCODING_INT32 -> decodeInt32(record, dataOffset, recordLength, numSamples, dataBigEndian)
            ENCODING_FLOAT32 -> decodeFloat32(record, dataOffset, recordLength, numSamples, dataBigEndian)
            ENCODING_FLOAT64 -> decodeFloat64(record, dataOffset, recordLength, numSamples, dataBigEndian)
            else -> IntArray(0)
        }

        return MiniSeedRecord(
            sequenceNumber = seq,
            quality = quality,
            streamKey = StreamKey(network, station, location, channel),
            startTimeMs = startTimeMs,
            sampleRateHz = sampleRateHz,
            numSamples = samples.size,
            encoding = encoding,
            samples = samples,
            activityFlags = activityFlags,
            ioAndClockFlags = ioAndClockFlags,
            dataQualityFlags = dataQualityFlags
        )
    }

    private fun decodeSteim1(
        data: ByteArray,
        dataOffset: Int,
        recordLength: Int,
        expectedSamples: Int,
        bigEndian: Boolean
    ): IntArray {
        val out = IntArray(expectedSamples)
        var count = 0
        var current = 0
        var isFirstDiff = true

        val totalFrames = (recordLength - dataOffset) / 64
        for (frameIdx in 0 until totalFrames) {
            val frameStart = dataOffset + frameIdx * 64
            val nibbleWord = readInt32(data, frameStart, bigEndian)

            if (frameIdx == 0) {
                val x0 = readInt32(data, frameStart + 4, bigEndian)
                current = x0
                if (expectedSamples > 0) {
                    out[0] = x0
                    count = 1
                }
            }

            val startWord = if (frameIdx == 0) 3 else 1
            for (wIdx in startWord until 16) {
                if (count >= expectedSamples) return out
                val nibble = (nibbleWord ushr (30 - 2 * wIdx)) and 0x03
                if (nibble == 0) continue

                val word = readInt32(data, frameStart + wIdx * 4, bigEndian)

                when (nibble) {
                    1 -> {
                        for (shift in intArrayOf(24, 16, 8, 0)) {
                            if (count >= expectedSamples) break
                            val diff = (word shr shift).toByte().toInt()
                            if (isFirstDiff) {
                                isFirstDiff = false
                            } else {
                                current += diff
                                out[count++] = current
                            }
                        }
                    }
                    2 -> {
                        for (shift in intArrayOf(16, 0)) {
                            if (count >= expectedSamples) break
                            val diff = (word shr shift).toShort().toInt()
                            if (isFirstDiff) {
                                isFirstDiff = false
                            } else {
                                current += diff
                                out[count++] = current
                            }
                        }
                    }
                    3 -> {
                        if (isFirstDiff) {
                            isFirstDiff = false
                        } else {
                            current += word
                            out[count++] = current
                        }
                    }
                }
            }
        }
        return if (count == expectedSamples) out else out.copyOf(count)
    }

    private fun decodeSteim2(
        data: ByteArray,
        dataOffset: Int,
        recordLength: Int,
        expectedSamples: Int,
        bigEndian: Boolean
    ): IntArray {
        val out = IntArray(expectedSamples)
        var count = 0
        var current = 0
        var isFirstDiff = true

        val totalFrames = (recordLength - dataOffset) / 64
        for (frameIdx in 0 until totalFrames) {
            val frameStart = dataOffset + frameIdx * 64
            val nibbleWord = readInt32(data, frameStart, bigEndian)

            if (frameIdx == 0) {
                val x0 = readInt32(data, frameStart + 4, bigEndian)
                current = x0
                if (expectedSamples > 0) {
                    out[0] = x0
                    count = 1
                }
            }

            val startWord = if (frameIdx == 0) 3 else 1
            for (wIdx in startWord until 16) {
                if (count >= expectedSamples) return out
                val nibble = (nibbleWord ushr (30 - 2 * wIdx)) and 0x03
                if (nibble == 0) continue

                val word = readInt32(data, frameStart + wIdx * 4, bigEndian)

                when (nibble) {
                    1 -> {
                        // Four 8-bit signed differences
                        for (shift in intArrayOf(24, 16, 8, 0)) {
                            if (count >= expectedSamples) break
                            val diff = (word shr shift).toByte().toInt()
                            if (isFirstDiff) {
                                isFirstDiff = false
                            } else {
                                current += diff
                                out[count++] = current
                            }
                        }
                    }
                    2 -> {
                        val dnib = (word ushr 30) and 0x03
                        when (dnib) {
                            1 -> {
                                // One 30-bit difference
                                val diff = (word shl 2) shr 2
                                if (isFirstDiff) {
                                    isFirstDiff = false
                                } else {
                                    current += diff
                                    out[count++] = current
                                }
                            }
                            2 -> {
                                // Two 15-bit differences
                                val d0 = (word shl 2) shr 17
                                val d1 = (word shl 17) shr 17
                                for (diff in intArrayOf(d0, d1)) {
                                    if (count >= expectedSamples) break
                                    if (isFirstDiff) {
                                        isFirstDiff = false
                                    } else {
                                        current += diff
                                        out[count++] = current
                                    }
                                }
                            }
                            3 -> {
                                // Three 10-bit differences
                                val d0 = (word shl 2) shr 22
                                val d1 = (word shl 12) shr 22
                                val d2 = (word shl 22) shr 22
                                for (diff in intArrayOf(d0, d1, d2)) {
                                    if (count >= expectedSamples) break
                                    if (isFirstDiff) {
                                        isFirstDiff = false
                                    } else {
                                        current += diff
                                        out[count++] = current
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        val dnib = (word ushr 30) and 0x03
                        when (dnib) {
                            0 -> {
                                // Five 6-bit differences
                                for (i in 0 until 5) {
                                    if (count >= expectedSamples) break
                                    val diff = (word shl (2 + 6 * i)) shr 26
                                    if (isFirstDiff) {
                                        isFirstDiff = false
                                    } else {
                                        current += diff
                                        out[count++] = current
                                    }
                                }
                            }
                            1 -> {
                                // Six 5-bit differences
                                for (i in 0 until 6) {
                                    if (count >= expectedSamples) break
                                    val diff = (word shl (2 + 5 * i)) shr 27
                                    if (isFirstDiff) {
                                        isFirstDiff = false
                                    } else {
                                        current += diff
                                        out[count++] = current
                                    }
                                }
                            }
                            2 -> {
                                // Seven 4-bit differences
                                for (i in 0 until 7) {
                                    if (count >= expectedSamples) break
                                    val diff = (word shl (4 + 4 * i)) shr 28
                                    if (isFirstDiff) {
                                        isFirstDiff = false
                                    } else {
                                        current += diff
                                        out[count++] = current
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return if (count == expectedSamples) out else out.copyOf(count)
    }

    private fun decodeInt16(
        data: ByteArray,
        dataOffset: Int,
        recordLength: Int,
        expectedSamples: Int,
        bigEndian: Boolean
    ): IntArray {
        val avail = minOf(expectedSamples, (recordLength - dataOffset) / 2)
        return IntArray(avail) { i -> readInt16(data, dataOffset + i * 2, bigEndian) }
    }

    private fun decodeInt32(
        data: ByteArray,
        dataOffset: Int,
        recordLength: Int,
        expectedSamples: Int,
        bigEndian: Boolean
    ): IntArray {
        val avail = minOf(expectedSamples, (recordLength - dataOffset) / 4)
        return IntArray(avail) { i -> readInt32(data, dataOffset + i * 4, bigEndian) }
    }

    private fun decodeFloat32(
        data: ByteArray,
        dataOffset: Int,
        recordLength: Int,
        expectedSamples: Int,
        bigEndian: Boolean
    ): IntArray {
        val avail = minOf(expectedSamples, (recordLength - dataOffset) / 4)
        return IntArray(avail) { i ->
            Float.fromBits(readInt32(data, dataOffset + i * 4, bigEndian)).toInt()
        }
    }

    private fun decodeFloat64(
        data: ByteArray,
        dataOffset: Int,
        recordLength: Int,
        expectedSamples: Int,
        bigEndian: Boolean
    ): IntArray {
        val avail = minOf(expectedSamples, (recordLength - dataOffset) / 8)
        return IntArray(avail) { i ->
            Double.fromBits(readInt64(data, dataOffset + i * 8, bigEndian)).toInt()
        }
    }

    fun computeSampleRate(factor: Int, multiplier: Int): Double {
        return when {
            factor > 0 && multiplier > 0 -> factor.toDouble() * multiplier.toDouble()
            factor > 0 && multiplier < 0 -> -factor.toDouble() / multiplier.toDouble()
            factor < 0 && multiplier > 0 -> -multiplier.toDouble() / factor.toDouble()
            factor < 0 && multiplier < 0 -> 1.0 / (factor.toDouble() * multiplier.toDouble())
            else -> 0.0
        }
    }

    fun btimeToEpochMs(
        year: Int,
        dayOfYear: Int,
        hour: Int,
        minute: Int,
        second: Int,
        tenthsOfMillis: Int
    ): Long {
        val ym1 = year - 1
        val leaps = ym1 / 4 - ym1 / 100 + ym1 / 400
        val leaps1969 = 1969 / 4 - 1969 / 100 + 1969 / 400
        val daysToYear = (year - 1970) * 365L + (leaps - leaps1969)
        val totalDays = daysToYear + (dayOfYear - 1).coerceAtLeast(0)
        return totalDays * 86_400_000L +
            hour * 3_600_000L +
            minute * 60_000L +
            second * 1_000L +
            (tenthsOfMillis / 10L)
    }

    private fun ascii(bytes: ByteArray, offset: Int, len: Int): String {
        return String(bytes, offset, len, Charsets.US_ASCII)
    }

    private fun readUInt16(bytes: ByteArray, offset: Int, bigEndian: Boolean): Int {
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        return if (bigEndian) (b0 shl 8) or b1 else (b1 shl 8) or b0
    }

    private fun readInt16(bytes: ByteArray, offset: Int, bigEndian: Boolean): Int {
        return readUInt16(bytes, offset, bigEndian).toShort().toInt()
    }

    private fun readInt32(bytes: ByteArray, offset: Int, bigEndian: Boolean): Int {
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        val b2 = bytes[offset + 2].toInt() and 0xFF
        val b3 = bytes[offset + 3].toInt() and 0xFF
        return if (bigEndian) {
            (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        } else {
            (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
        }
    }

    private fun readInt64(bytes: ByteArray, offset: Int, bigEndian: Boolean): Long {
        val hi = readInt32(bytes, offset, bigEndian).toLong() and 0xFFFFFFFFL
        val lo = readInt32(bytes, offset + 4, bigEndian).toLong() and 0xFFFFFFFFL
        return if (bigEndian) (hi shl 32) or lo else (lo shl 32) or hi
    }
}
