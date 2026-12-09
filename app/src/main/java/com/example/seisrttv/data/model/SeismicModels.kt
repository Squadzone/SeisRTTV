package com.example.seisrttv.data.model

data class StreamLimitMergeResult(
    val mergedStreams: List<StreamKey>,
    val addedStreams: List<StreamKey>,
    val skippedCount: Int,
    val warningMessage: String?
)

/**
 * Uniquely identifies a seismic data stream in SEED convention: NET.STA.LOC.CHA
 */
data class StreamKey(
    val network: String,
    val station: String,
    val location: String = "",
    val channel: String = "BHZ",
    val sampleRateHz: Double = 0.0
) {
    val id: String
        get() = "$network.$station.$location.$channel"

    val shortLabel: String
        get() = if (location.isBlank()) "$network.$station.$channel" else "$network.$station.$location.$channel"

    val seedLinkSelector: String
        get() = if (location.isBlank()) channel else "$location$channel"

    companion object {
        const val MAX_ACTIVE_STREAMS = 40

        fun mergeWithMaxLimit(
            existing: List<StreamKey>,
            incoming: List<StreamKey>,
            maxLimit: Int = MAX_ACTIVE_STREAMS
        ): StreamLimitMergeResult {
            val current = existing.distinctBy { it.id }.take(maxLimit)
            val existingIds = current.map { it.id }.toSet()
            val incomingDistinct = incoming.distinctBy { it.id }
            val newCandidates = incomingDistinct.filterNot { it.id in existingIds }

            if (current.size >= maxLimit && newCandidates.isNotEmpty()) {
                return StreamLimitMergeResult(
                    mergedStreams = current,
                    addedStreams = emptyList(),
                    skippedCount = newCandidates.size,
                    warningMessage = "Batas maksimum $maxLimit stasiun/stream aktif sudah tercapai. Hapus stasiun yang sudah ada lebih dahulu sebelum menambahkan lagi."
                )
            }

            if (incomingDistinct.size > maxLimit && newCandidates.isEmpty()) {
                return StreamLimitMergeResult(
                    mergedStreams = current,
                    addedStreams = emptyList(),
                    skippedCount = 0,
                    warningMessage = "File XML berisi ${incomingDistinct.size} stasiun, melebihi batas maksimum $maxLimit stasiun."
                )
            }

            val availableSlots = (maxLimit - current.size).coerceAtLeast(0)
            if (newCandidates.size > availableSlots) {
                val accepted = newCandidates.take(availableSlots)
                val skipped = newCandidates.size - accepted.size
                val warning = if (current.isEmpty()) {
                    "File XML berisi ${newCandidates.size} stasiun, melebihi batas maksimum $maxLimit stasiun. Hanya $maxLimit stasiun pertama yang dimasukkan ke Stream Aktif."
                } else {
                    "Batas maksimum $maxLimit stream aktif tercapai. Hanya $availableSlots stasiun ditambahkan ($skipped dilewati); hapus stasiun yang sudah ada lebih dahulu."
                }
                return StreamLimitMergeResult(
                    mergedStreams = current + accepted,
                    addedStreams = accepted,
                    skippedCount = skipped,
                    warningMessage = warning
                )
            }

            return StreamLimitMergeResult(
                mergedStreams = current + newCandidates,
                addedStreams = newCandidates,
                skippedCount = 0,
                warningMessage = null
            )
        }

        fun parse(raw: String): StreamKey? {
            val parts = raw.trim().split(".")
            return when (parts.size) {
                4 -> StreamKey(
                    network = parts[0].trim().uppercase(),
                    station = parts[1].trim().uppercase(),
                    location = parts[2].trim().uppercase(),
                    channel = parts[3].trim().uppercase()
                )
                3 -> StreamKey(
                    network = parts[0].trim().uppercase(),
                    station = parts[1].trim().uppercase(),
                    location = "",
                    channel = parts[2].trim().uppercase()
                )
                else -> null
            }
        }
    }
}

data class StationCatalogEntry(
    val network: String,
    val station: String,
    val description: String,
    val channels: List<ChannelCatalogEntry>
)

data class ChannelCatalogEntry(
    val location: String,
    val channel: String,
    val type: String = "D",
    val sampleRateHz: Double = 0.0
)

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    LIVE,
    RECONNECTING,
    ERROR
}

enum class FilterPreset(val label: String, val shortCode: String) {
    NO_FILTER("No filter", "No filter"),
    RMHP_BW_BP("RMHP(2)>>ITAPER(5)>>BW(3, 0.5, 8.0)", "BW(3, 0.5, 8.0)"),
    RMHP_BW_HP("RMHP(2)>>ITAPER(5)>>BW_HP(3, 3)", "BW_HP(3, 3)")
}

enum class GainMode(val label: String, val multiplier: Float) {
    AUTO("Auto", 1f),
    X1("1x", 1f),
    X2("2x", 2f),
    X5("5x", 5f),
    X10("10x", 10f)
}

enum class TimeWindowOption(val label: String, val durationMs: Long) {
    ONE_MIN("1m", 60_000L),
    FIVE_MIN("5m", 300_000L),
    TEN_MIN("10m", 600_000L),
    THIRTY_MIN("30m", 1_800_000L);

    companion object {
        val DEFAULT = FIVE_MIN
    }
}
