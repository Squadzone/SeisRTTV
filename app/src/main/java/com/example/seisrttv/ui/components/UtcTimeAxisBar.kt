package com.example.seisrttv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObservatoryBorder
import com.example.ui.theme.ObservatorySurfaceElevated
import com.example.ui.theme.SeismicAmber
import com.example.ui.theme.SeismicCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

/**
 * Synchronized UTC time axis ruler aligned directly above the scrttv trace canvases.
 */
@Composable
fun UtcTimeAxisBar(
    stationRailWidth: Dp,
    windowStartMs: Long,
    windowEndMs: Long,
    isLiveFollowing: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer: TextMeasurer = rememberTextMeasurer()
    val labelStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            color = TextSecondary
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .background(ObservatorySurfaceElevated)
            .border(0.5.dp, ObservatoryBorder),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(stationRailWidth)
                .fillMaxHeight()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = if (isLiveFollowing) "STASIUN • UTC" else "INSPEKSI",
                style = MaterialTheme.typography.labelSmall,
                color = if (isLiveFollowing) SeismicCyan else SeismicAmber,
                fontSize = 9.sp
            )
        }

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            val spanMs = (windowEndMs - windowStartMs).coerceAtLeast(1L)
            val tickStepMs = computeTickStepMs(spanMs)

            // Draw tick lines & labels aligned to clean UTC boundaries
            val firstTick = ((windowStartMs / tickStepMs) + 1L) * tickStepMs
            var t = firstTick
            while (t <= windowEndMs) {
                val fraction = (t - windowStartMs).toFloat() / spanMs.toFloat()
                val x = fraction * size.width
                drawLine(
                    color = Color(0xFF475569),
                    start = Offset(x, size.height - 6.dp.toPx()),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                val label = if (spanMs >= 1_800_000L) {
                    UtcTimeFormatter.formatHm(t)
                } else {
                    UtcTimeFormatter.formatHms(t)
                }
                val measured = textMeasurer.measure(label, labelStyle)
                val textX = (x - measured.size.width / 2f)
                    .coerceIn(4f, (size.width - measured.size.width - 4f).coerceAtLeast(4f))
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(textX, 3.dp.toPx())
                )
                t += tickStepMs
            }

            // Live edge marker
            drawLine(
                color = if (isLiveFollowing) SeismicCyan else SeismicAmber,
                start = Offset(size.width - 1.dp.toPx(), 0f),
                end = Offset(size.width - 1.dp.toPx(), size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

fun computeTickStepMs(spanMs: Long): Long {
    return when {
        spanMs <= 90_000L -> 15_000L
        spanMs <= 360_000L -> 60_000L
        spanMs <= 900_000L -> 120_000L
        else -> 300_000L
    }
}
