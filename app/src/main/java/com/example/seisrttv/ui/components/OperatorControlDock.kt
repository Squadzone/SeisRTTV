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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seisrttv.data.model.FilterPreset
import com.example.seisrttv.data.model.GainMode
import com.example.seisrttv.data.model.TimeWindowOption
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette

@Composable
fun OperatorControlDock(
    selectedWindow: TimeWindowOption,
    selectedFilter: FilterPreset,
    selectedGain: GainMode,
    onSelectWindow: (TimeWindowOption) -> Unit,
    onSelectFilter: (FilterPreset) -> Unit,
    onSelectGain: (GainMode) -> Unit,
    showLayoutToggle: Boolean = false,
    isGridLayout: Boolean = false,
    onToggleGridLayout: () -> Unit = {},
    showDesktopHints: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
            .border(0.5.dp, palette.border)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1080.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockDropdownSelector(
                    label = strings.dockWindow,
                    selectedText = selectedWindow.label,
                    accentColor = palette.cyan,
                    items = TimeWindowOption.entries,
                    itemLabel = { it.label },
                    selectedItem = selectedWindow,
                    onSelect = onSelectWindow,
                    testTag = "dropdown_rentang",
                    modifier = Modifier.weight(0.8f)
                )

                DockDropdownSelector(
                    label = strings.dockGain,
                    selectedText = selectedGain.label,
                    accentColor = palette.emerald,
                    items = GainMode.entries,
                    itemLabel = { it.label },
                    selectedItem = selectedGain,
                    onSelect = onSelectGain,
                    testTag = "dropdown_gain",
                    modifier = Modifier.weight(0.8f)
                )

                DockDropdownSelector(
                    label = strings.dockFilter,
                    selectedText = selectedFilter.shortCode,
                    accentColor = palette.cyan,
                    items = FilterPreset.entries,
                    itemLabel = { it.label },
                    selectedItem = selectedFilter,
                    onSelect = onSelectFilter,
                    testTag = "dropdown_filter",
                    modifier = Modifier.weight(1.4f)
                )

                if (showLayoutToggle) {
                    val hoverSource = remember { MutableInteractionSource() }
                    val isHovered by hoverSource.collectIsHoveredAsState()
                    val activeColor = if (isGridLayout) palette.cyan else palette.textSecondary
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isGridLayout -> palette.cyan.copy(alpha = 0.14f)
                                    isHovered -> palette.surfaceElevated
                                    else -> palette.surfaceCard
                                }
                            )
                            .border(
                                1.dp,
                                if (isGridLayout || isHovered) palette.cyan.copy(alpha = 0.65f) else palette.border,
                                RoundedCornerShape(8.dp)
                            )
                            .hoverable(hoverSource)
                            .clickable(onClick = onToggleGridLayout)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("grid_layout_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isGridLayout) Icons.Outlined.GridView else Icons.Outlined.ViewStream,
                            contentDescription = strings.toggleLayoutDesc,
                            tint = activeColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = strings.dockLayout,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                            Text(
                                text = if (isGridLayout) strings.layoutGridLabel else strings.layoutListLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = activeColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (showDesktopHints) {
                Text(
                    text = strings.desktopShortcutsHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun <T> DockDropdownSelector(
    label: String,
    selectedText: String,
    accentColor: Color,
    items: List<T>,
    itemLabel: (T) -> String,
    selectedItem: T,
    onSelect: (T) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val palette = MaterialTheme.observatoryPalette

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surfaceCard)
                .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag(testTag)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    fontSize = 9.sp,
                    maxLines = 1
                )
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val strings = LocalAppStrings.current
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "${strings.dockSelectPrefix} $label",
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(palette.surfaceElevated)
        ) {
            items.forEach { item ->
                val isSelected = item == selectedItem
                DropdownMenuItem(
                    text = {
                        Text(
                            text = itemLabel(item),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) accentColor else palette.textPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(item)
                    }
                )
            }
        }
    }
}
