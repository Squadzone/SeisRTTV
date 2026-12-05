package com.example.seisrttv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.observatoryPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundSettingsSheet(
    backgroundEnabled: Boolean,
    foregroundEnabled: Boolean,
    notificationEnabled: Boolean,
    batteryOptimizationAllowed: Boolean,
    onBackgroundChanged: (Boolean) -> Unit,
    onForegroundChanged: (Boolean) -> Unit,
    onNotificationChanged: (Boolean) -> Unit,
    onBatteryOptimizationChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = MaterialTheme.observatoryPalette

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = palette.cyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pengaturan Layar & Latar Belakang",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_button")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = palette.textSecondary)
                }
            }

            Text(
                text = "Kelola perilaku operasional SeisRTTV saat aplikasi berjalan di background atau foreground.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(4.dp))

            SettingToggleCard(
                title = "Berjalan di Background",
                subtitle = "Izinkan proses ring buffer dan koneksi socket tetap aktif saat aplikasi diminimalkan.",
                checked = backgroundEnabled,
                onCheckedChange = onBackgroundChanged,
                testTag = "switch_background"
            )

            SettingToggleCard(
                title = "Layanan Foreground (FGS)",
                subtitle = "Gunakan layanan aktif sistem untuk menjaga stabilitas pipeline data seismik.",
                checked = foregroundEnabled,
                onCheckedChange = onForegroundChanged,
                testTag = "switch_foreground"
            )

            SettingToggleCard(
                title = "Notifikasi Status",
                subtitle = "Tampilkan notifikasi status penerimaan stream real-time.",
                checked = notificationEnabled,
                onCheckedChange = onNotificationChanged,
                testTag = "switch_notification"
            )

            SettingToggleCard(
                title = "Abaikan Optimasi Baterai",
                subtitle = "Minta pengecualian penghemat baterai agar sistem tidak menutup koneksi SeedLink.",
                checked = batteryOptimizationAllowed,
                onCheckedChange = onBatteryOptimizationChanged,
                testTag = "switch_battery"
            )

            Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = MaterialTheme.observatoryPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.surface,
                checkedTrackColor = palette.cyan,
                uncheckedThumbColor = palette.textMuted,
                uncheckedTrackColor = palette.border
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
