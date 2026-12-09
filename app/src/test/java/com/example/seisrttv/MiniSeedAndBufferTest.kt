package com.example.seisrttv

import com.example.seisrttv.data.dsp.TraceChannelBuffer
import com.example.seisrttv.data.miniseed.MiniSeedDecoder
import com.example.seisrttv.data.miniseed.MiniSeedRecord
import com.example.seisrttv.data.model.FilterPreset
import com.example.seisrttv.data.model.GainMode
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.data.model.TimeWindowOption
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MiniSeedAndBufferTest {

    @Test
    fun btimeToEpochMs_calculatesExactUtcEpoch() {
        // 2026-01-01 00:00:00.000 UTC -> 20454 days * 86400000
        val epoch = MiniSeedDecoder.btimeToEpochMs(
            year = 2026,
            dayOfYear = 1,
            hour = 0,
            minute = 0,
            second = 0,
            tenthsOfMillis = 0
        )
        assertEquals(20_454L * 86_400_000L, epoch)
    }

    @Test
    fun computeSampleRate_handlesSeedConventions() {
        assertEquals(20.0, MiniSeedDecoder.computeSampleRate(20, 1), 1e-6)
        assertEquals(100.0, MiniSeedDecoder.computeSampleRate(50, 2), 1e-6)
        assertEquals(0.5, MiniSeedDecoder.computeSampleRate(1, -2), 1e-6)
        assertEquals(0.1, MiniSeedDecoder.computeSampleRate(-10, 1), 1e-6)
    }

    @Test
    fun decodeSteim1_decodesBigEndian512ByteRecordAccurately() {
        val record = ByteArray(512)
        val buf = ByteBuffer.wrap(record).order(ByteOrder.BIG_ENDIAN)

        // Fixed header (48 bytes)
        "000042D ".toByteArray(Charsets.US_ASCII).copyInto(record, 0)
        "UGM  ".toByteArray(Charsets.US_ASCII).copyInto(record, 8)
        "  ".toByteArray(Charsets.US_ASCII).copyInto(record, 13)
        "BHZ".toByteArray(Charsets.US_ASCII).copyInto(record, 15)
        "GE".toByteArray(Charsets.US_ASCII).copyInto(record, 18)

        buf.putShort(20, 2026.toShort()) // year
        buf.putShort(22, 10.toShort())   // doy
        record[24] = 12                  // hour
        record[25] = 30                  // min
        record[26] = 0                   // sec
        buf.putShort(28, 5000.toShort()) // 0.5000 s
        buf.putShort(30, 5.toShort())    // 5 samples
        buf.putShort(32, 20.toShort())   // 20 Hz
        buf.putShort(34, 1.toShort())
        record[39] = 1                   // 1 blockette
        buf.putShort(44, 64.toShort())   // dataOffset = 64
        buf.putShort(46, 48.toShort())   // firstBlocketteOffset = 48

        // Blockette 1000 at offset 48
        buf.putShort(48, 1000.toShort())
        buf.putShort(50, 0.toShort())
        record[52] = MiniSeedDecoder.ENCODING_STEIM1.toByte()
        record[53] = 1 // big endian
        record[54] = 9 // 2^9 = 512 bytes

        // Frame 0 at offset 64:
        // Samples: [100, 110, 105, 130, 125]
        // Diffs:   d0=0 (boundary), d1=+10, d2=-5, d3=+25, d4=-5
        // Word 0: nibble 3 = 1 (4x8-bit), nibble 4 = 1 (4x8-bit)
        val nibbleWord = (1 shl 24) or (1 shl 22)
        buf.putInt(64, nibbleWord)
        buf.putInt(68, 100) // X0
        buf.putInt(72, 125) // Xn
        // Word 3: 4 x 8-bit diffs: 0, +10, -5, +25
        val w3 = (0 shl 24) or ((10 and 0xFF) shl 16) or ((-5 and 0xFF) shl 8) or (25 and 0xFF)
        buf.putInt(76, w3)
        // Word 4: 4 x 8-bit diffs: -5, 0, 0, 0
        val w4 = ((-5 and 0xFF) shl 24)
        buf.putInt(80, w4)

        val decoded = MiniSeedDecoder.decode(record)
        assertNotNull(decoded)
        decoded!!
        assertEquals("GE", decoded.streamKey.network)
        assertEquals("UGM", decoded.streamKey.station)
        assertEquals("BHZ", decoded.streamKey.channel)
        assertEquals(20.0, decoded.sampleRateHz, 1e-6)
        assertArrayEquals(intArrayOf(100, 110, 105, 130, 125), decoded.samples)
    }

    @Test
    fun decodeSteim2_decodes15BitAnd10BitDifferences() {
        val record = ByteArray(512)
        val buf = ByteBuffer.wrap(record).order(ByteOrder.BIG_ENDIAN)

        "000099D ".toByteArray(Charsets.US_ASCII).copyInto(record, 0)
        "ANMO ".toByteArray(Charsets.US_ASCII).copyInto(record, 8)
        "00".toByteArray(Charsets.US_ASCII).copyInto(record, 13)
        "BHZ".toByteArray(Charsets.US_ASCII).copyInto(record, 15)
        "IU".toByteArray(Charsets.US_ASCII).copyInto(record, 18)

        buf.putShort(20, 2026.toShort())
        buf.putShort(22, 1.toShort())
        buf.putShort(30, 5.toShort())
        buf.putShort(32, 40.toShort())
        buf.putShort(34, 1.toShort())
        record[39] = 1
        buf.putShort(44, 64.toShort())
        buf.putShort(46, 48.toShort())

        buf.putShort(48, 1000.toShort())
        record[52] = MiniSeedDecoder.ENCODING_STEIM2.toByte()
        record[53] = 1
        record[54] = 9

        // Frame 0: nibble 3 = 2 (dnib=2 -> 2x15-bit), nibble 4 = 2 (dnib=3 -> 3x10-bit)
        // Samples: [1000, 1500, 1200, 1250, 1240]
        // Diffs: d0=0, d1=+500 (Word3); d2=-300, d3=+50, d4=-10 (Word4)
        val nibbleWord = (2 shl 24) or (2 shl 22)
        buf.putInt(64, nibbleWord)
        buf.putInt(68, 1000)
        buf.putInt(72, 1240)

        val w3 = (2 shl 30) or ((0 and 0x7FFF) shl 15) or (500 and 0x7FFF)
        buf.putInt(76, w3)

        val w4 = (3 shl 30) or ((-300 and 0x3FF) shl 20) or ((50 and 0x3FF) shl 10) or (-10 and 0x3FF)
        buf.putInt(80, w4)

        val decoded = MiniSeedDecoder.decode(record)
        assertNotNull(decoded)
        assertArrayEquals(intArrayOf(1000, 1500, 1200, 1250, 1240), decoded!!.samples)
    }

    @Test
    fun ringBuffer_preservesGapsAndAppliesFilter() {
        assertEquals(TimeWindowOption.FIVE_MIN, TimeWindowOption.DEFAULT)
        assertEquals("5m", TimeWindowOption.DEFAULT.label)
        assertEquals(3, FilterPreset.entries.size)

        val stream = StreamKey("GE", "UGM", "", "BHZ")
        val buffer = TraceChannelBuffer(stream, FilterPreset.NO_FILTER)

        val baseTime = 1_700_000_000_000L
        // First 2s segment (40 samples @ 20 Hz)
        buffer.appendRecord(
            MiniSeedRecord(
                sequenceNumber = "000001",
                quality = 'D',
                streamKey = stream,
                startTimeMs = baseTime,
                sampleRateHz = 20.0,
                numSamples = 40,
                encoding = 10,
                samples = IntArray(40) { i -> 10_000 + (i % 4) * 50 }
            )
        )
        // Gap of 10 seconds, then second 2s segment
        buffer.appendRecord(
            MiniSeedRecord(
                sequenceNumber = "000002",
                quality = 'D',
                streamKey = stream,
                startTimeMs = baseTime + 12_000L,
                sampleRateHz = 20.0,
                numSamples = 40,
                encoding = 10,
                samples = IntArray(40) { i -> 10_000 + (i % 4) * 120 }
            )
        )

        val state = buffer.buildRenderState(
            windowStartMs = baseTime,
            windowEndMs = baseTime + 15_000L,
            nowUtcMs = baseTime + 16_000L,
            gainMode = GainMode.AUTO,
            numBuckets = 30
        )

        // Middle buckets (during 2s..12s gap) must report no data
        assertTrue(state.bucketHasData[0])
        assertFalse(state.bucketHasData[10])
        assertTrue(state.bucketHasData[25])
        assertEquals(2L, state.packetCount)

        // Switching to RMHP(2)>>ITAPER(5)>>BW(3, 0.5, 8.0) succeeds without NaN
        buffer.setFilterPreset(FilterPreset.RMHP_BW_BP)
        val filteredBp = buffer.buildRenderState(
            windowStartMs = baseTime,
            windowEndMs = baseTime + 15_000L,
            nowUtcMs = baseTime + 16_000L,
            gainMode = GainMode.AUTO,
            numBuckets = 30
        )
        assertTrue(filteredBp.bucketMins.all { it.isFinite() })
        assertTrue(filteredBp.bucketMaxs.all { it.isFinite() })

        // Switching to RMHP(2)>>ITAPER(5)>>BW_HP(3, 3) succeeds without NaN
        buffer.setFilterPreset(FilterPreset.RMHP_BW_HP)
        val filteredHp = buffer.buildRenderState(
            windowStartMs = baseTime,
            windowEndMs = baseTime + 15_000L,
            nowUtcMs = baseTime + 16_000L,
            gainMode = GainMode.AUTO,
            numBuckets = 30
        )
        assertTrue(filteredHp.bucketMins.all { it.isFinite() })
        assertTrue(filteredHp.bucketMaxs.all { it.isFinite() })
    }
}
