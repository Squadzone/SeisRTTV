package com.example.seisrttv.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object UtcTimeFormatter {
    private val hmsFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat("HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }
    }

    private val hmFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat("HH:mm", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }
    }

    private val fullHmsMsFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }
    }

    fun formatHms(epochMs: Long): String = hmsFormat.get()!!.format(Date(epochMs))

    fun formatHm(epochMs: Long): String = hmFormat.get()!!.format(Date(epochMs))

    fun formatFullUtc(epochMs: Long): String = fullHmsMsFormat.get()!!.format(Date(epochMs))

    fun formatLatency(latencyMs: Long): String {
        return when {
            latencyMs < 0L -> "--"
            latencyMs < 1_000L -> "${latencyMs}ms"
            latencyMs < 60_000L -> String.format(Locale.US, "%.1fs", latencyMs / 1000.0)
            else -> "${latencyMs / 60_000L}m${(latencyMs % 60_000L) / 1000L}s"
        }
    }
}
