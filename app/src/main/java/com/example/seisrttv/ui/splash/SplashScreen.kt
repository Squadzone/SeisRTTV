package com.example.seisrttv.ui.splash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 5000,
                easing = LinearEasing
            )
        )
        onSplashFinished()
    }

    val currentFraction = progress.value
    val percentInt = (currentFraction * 100f).toInt().coerceIn(0, 100)

    val bootLog by remember(currentFraction, strings) {
        derivedStateOf {
            when {
                currentFraction < 0.20f -> strings.splashLogInit
                currentFraction < 0.40f -> strings.splashLogBuffer
                currentFraction < 0.60f -> strings.splashLogDsp
                currentFraction < 0.80f -> strings.splashLogParser
                currentFraction < 0.95f -> strings.splashLogNet
                else -> strings.splashLogReady
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "pulse_radar")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Center Content: Pulsing Radar Icon + Title + Progress + Tech Logs
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Radar pulse ring with brand icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(140.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    drawCircle(
                        color = palette.cyan.copy(alpha = pulseAlpha),
                        radius = radius * pulseScale,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .border(1.5.dp, palette.cyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art_1796488157710),
                        contentDescription = strings.splashLogoDesc,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "SeisRTTV",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = strings.splashSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Step status pills (SYS, BUFFER, DSP, PARSER, READY)
            Row(
                modifier = Modifier.widthIn(max = 340.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StepIndicator(name = "SYS", active = currentFraction >= 0.20f, modifier = Modifier.weight(1f))
                StepIndicator(name = "BUF", active = currentFraction >= 0.40f, modifier = Modifier.weight(1f))
                StepIndicator(name = "DSP", active = currentFraction >= 0.60f, modifier = Modifier.weight(1f))
                StepIndicator(name = "XML", active = currentFraction >= 0.80f, modifier = Modifier.weight(1f))
                StepIndicator(name = "LIVE", active = currentFraction >= 0.95f, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Progress Bar & Percentage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.splashLoadingSystem,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "$percentInt%",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.emerald,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                LinearProgressIndicator(
                    progress = { currentFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = palette.cyan,
                    trackColor = palette.border
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Terminal Boot Log
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = bootLog,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.emerald,
                    fontSize = 11.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Start
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            Text(
                text = strings.splashCreatedBy,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = strings.splashCopyright,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StepIndicator(
    name: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val bg = if (active) palette.emerald.copy(alpha = 0.2f) else palette.surfaceElevated
    val borderCol = if (active) palette.emerald else palette.border
    val textCol = if (active) palette.emerald else palette.textMuted

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(4.dp))
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (active) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = palette.emerald,
                modifier = Modifier.size(10.dp)
            )
            Spacer(modifier = Modifier.width(2.dp))
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = textCol,
            fontSize = 9.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}
