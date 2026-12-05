package com.example.seisrttv.data.model

/**
 * Uniquely identifies a seismic data stream in SEED convention: NET.STA.LOC.CHA
 */
data class StreamKey(
    val network: String,
    val station: String,
    val location: String = "",
    val channel: String = "BHZ"
) {
    val id: String
        get() = "$network.$station.$location.$channel"

    val shortLabel: String
        get() = if (location.isBlank()) "$network.$station.$channel" else "$network.$station.$location.$channel"

    val seedLinkSelector: String
        get() = if (location.isBlank()) channel else "$location$channel"

    companion object {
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
    val type: String = "D"
)

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    LIVE,
    RECONNECTING,
    ERROR
}

enum class FilterPreset(val label: String, val shortCode: String) {
    RAW_DEMEAN("Raw (Demean)", "RAW"),
    BW_P_WAVE("BP 0.7–2.0 Hz", "BP 0.7-2"),
    BW_REGIONAL("BP 0.1–1.0 Hz", "BP 0.1-1"),
    HP_HIGH_FREQ("HP 1.0 Hz", "HP 1.0")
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
    THIRTY_MIN("30m", 1_800_000L)
}
