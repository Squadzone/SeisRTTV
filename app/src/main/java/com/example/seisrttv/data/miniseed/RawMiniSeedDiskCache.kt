package com.example.seisrttv.data.miniseed

import android.content.Context
import com.example.seisrttv.data.model.StreamKey
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

data class MiniSeedIndexEntry(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val fileOffset: Long,
    val length: Int = RawMiniSeedDiskCache.RECORD_SIZE
)

/**
 * Lightweight, zero-RAM-overhead circular disk cache for 512-byte raw MiniSEED records.
 * Keeps memory usage minimal while supporting long-duration, multi-hour MiniSEED exports.
 */
class RawMiniSeedDiskCache(context: Context) {

    private val baseDir = File(context.cacheDir, "mseed_cache").apply { mkdirs() }
    private val indexMap = ConcurrentHashMap<String, MutableList<MiniSeedIndexEntry>>()
    private val lockMap = ConcurrentHashMap<String, ReentrantReadWriteLock>()

    companion object {
        const val RECORD_SIZE = 512
        const val MAX_RECORDS_PER_STREAM = 28_800 // ~8 hours at 1 pkt/sec per stream (~14.7 MB)
    }

    private fun getLock(streamId: String) = lockMap.computeIfAbsent(streamId) { ReentrantReadWriteLock() }

    private fun getStreamFile(streamId: String): File {
        val safeName = streamId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(baseDir, "$safeName.mseed")
    }

    fun writeRecord(streamKey: StreamKey, startTimeMs: Long, endTimeMs: Long, rawBytes: ByteArray) {
        if (rawBytes.size != RECORD_SIZE) return
        val streamId = streamKey.id
        val lock = getLock(streamId)
        val file = getStreamFile(streamId)

        lock.write {
            try {
                val list = indexMap.computeIfAbsent(streamId) { mutableListOf() }
                val currentLength = file.length()
                FileOutputStream(file, true).use { out ->
                    out.write(rawBytes)
                    out.flush()
                }
                list.add(MiniSeedIndexEntry(startTimeMs, endTimeMs, currentLength, RECORD_SIZE))

                // Rolling prune if exceeding buffer limit
                if (list.size > MAX_RECORDS_PER_STREAM + 500) {
                    pruneStreamFile(file, list)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun pruneStreamFile(file: File, list: MutableList<MiniSeedIndexEntry>) {
        try {
            val toKeep = list.takeLast(MAX_RECORDS_PER_STREAM)
            val tempFile = File(file.parentFile, "${file.name}.tmp")
            RandomAccessFile(file, "r").use { raf ->
                FileOutputStream(tempFile).use { out ->
                    val buffer = ByteArray(RECORD_SIZE)
                    var newOffset = 0L
                    val newList = mutableListOf<MiniSeedIndexEntry>()
                    for (entry in toKeep) {
                        raf.seek(entry.fileOffset)
                        raf.readFully(buffer)
                        out.write(buffer)
                        newList.add(entry.copy(fileOffset = newOffset))
                        newOffset += RECORD_SIZE
                    }
                    out.flush()
                    list.clear()
                    list.addAll(newList)
                }
            }
            if (tempFile.exists()) {
                file.delete()
                tempFile.renameTo(file)
            }
        } catch (_: Exception) {
        }
    }

    fun getAvailableDurationMs(streamId: String): Long {
        val list = indexMap[streamId] ?: return 0L
        if (list.isEmpty()) return 0L
        val first = list.first().startTimeMs
        val last = list.last().endTimeMs
        return (last - first).coerceAtLeast(0L)
    }

    fun getCachedRecordCount(streamId: String): Int {
        return indexMap[streamId]?.size ?: 0
    }

    /**
     * Exports raw MiniSEED records within [startMs, endMs] across [streamIds] into [outputStream].
     * For 3-component streams, blocks from Z, N, E are multiplexed chronologically into a single .mseed file.
     */
    fun exportStreams(
        streamIds: List<String>,
        startMs: Long,
        endMs: Long,
        outputStream: OutputStream
    ): Int {
        data class ExportBlock(
            val streamId: String,
            val entry: MiniSeedIndexEntry
        )

        val matchedBlocks = mutableListOf<ExportBlock>()
        for (sid in streamIds) {
            val list = indexMap[sid] ?: continue
            val lock = getLock(sid)
            lock.read {
                for (entry in list) {
                    if (entry.endTimeMs >= startMs && entry.startTimeMs <= endMs) {
                        matchedBlocks.add(ExportBlock(sid, entry))
                    }
                }
            }
        }

        // Sort chronologically by startTimeMs so multi-component multiplexing is ordered
        matchedBlocks.sortBy { it.entry.startTimeMs }

        val buf = ByteArray(RECORD_SIZE)
        var exportedCount = 0

        val openFiles = mutableMapOf<String, RandomAccessFile?>()
        try {
            for (block in matchedBlocks) {
                val raf = openFiles.getOrPut(block.streamId) {
                    val file = getStreamFile(block.streamId)
                    if (file.exists()) RandomAccessFile(file, "r") else null
                } ?: continue

                raf.seek(block.entry.fileOffset)
                raf.readFully(buf)
                outputStream.write(buf)
                exportedCount++
            }
            outputStream.flush()
        } finally {
            openFiles.values.forEach {
                try {
                    it?.close()
                } catch (_: Exception) {
                }
            }
        }
        return exportedCount
    }

    fun clearCacheForStream(streamId: String) {
        val lock = getLock(streamId)
        lock.write {
            indexMap.remove(streamId)
            val file = getStreamFile(streamId)
            if (file.exists()) file.delete()
        }
    }

    fun clearAllCache() {
        indexMap.clear()
        baseDir.listFiles()?.forEach { it.delete() }
    }
}
