package com.example.skylight.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skylight.model.UrlPreset
import com.example.skylight.ui.theme.AltitudeGold
import com.example.skylight.ui.theme.ElevatedCockpitSurface
import com.example.skylight.ui.theme.GridLineBlue
import com.example.skylight.ui.theme.LuminousIce
import com.example.skylight.ui.theme.MutedSlate
import com.example.skylight.ui.theme.TelemetryCyan
import com.example.skylight.ui.theme.skylightFilterChipColors
import com.example.skylight.ui.theme.skylightTextFieldColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UrlPickerTextField(
    value: String,
    onValueChange: (String) -> Unit,
    presets: List<UrlPreset>,
    onSelectPreset: (UrlPreset) -> Unit,
    fieldTestTag: String,
    pickerTestTag: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    accentColor: Color = TelemetryCyan,
    addCustomLabel: String? = null,
    onAddCustom: (() -> Unit)? = null,
    showHelperCaption: Boolean = false,
    customHelperText: String? = null
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = label?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                placeholder = placeholder?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                singleLine = true,
                colors = skylightTextFieldColors(accentColor),
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    autoCorrectEnabled = false
                ),
                trailingIcon = {
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(pickerTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Choose preset URL",
                            tint = accentColor
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(fieldTestTag)
            )

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = RoundedCornerShape(14.dp),
                containerColor = ElevatedCockpitSurface,
                border = BorderStroke(1.dp, GridLineBlue),
                modifier = Modifier
                    .widthIn(min = 280.dp, max = 356.dp)
                    .heightIn(max = 460.dp)
            ) {
                var lastGroup: String? = null
                presets.forEachIndexed { index, preset ->
                    if (!preset.group.isNullOrBlank() && preset.group != lastGroup) {
                        if (index > 0) {
                            HorizontalDivider(
                                color = GridLineBlue.copy(alpha = 0.8f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        Text(
                            text = preset.group,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = if (preset.badge != null) AltitudeGold else MutedSlate,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        lastGroup = preset.group
                    }

                    val isSelected = value.trim().removeSuffix("/")
                        .equals(preset.url.trim().removeSuffix("/"), ignoreCase = true)

                    DropdownMenuItem(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSelected || preset.badge != null) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.SemiBold
                                        },
                                        color = if (isSelected) accentColor else LuminousIce
                                    )
                                    if (!preset.badge.isNullOrBlank()) {
                                        PresetBadgePill(text = preset.badge)
                                    }
                                }
                                Text(
                                    text = preset.url,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = accentColor.copy(alpha = 0.92f)
                                )
                                if (!preset.description.isNullOrBlank()) {
                                    Text(
                                        text = preset.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                            }
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            expanded = false
                            onSelectPreset(preset)
                        },
                        modifier = Modifier.heightIn(min = 52.dp)
                    )
                }

                if (addCustomLabel != null && onAddCustom != null) {
                    HorizontalDivider(color = GridLineBlue)
                    DropdownMenuItem(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        text = {
                            Text(
                                text = addCustomLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            expanded = false
                            onAddCustom()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (showHelperCaption) {
            UrlActiveHelperCaption(
                currentUrl = value,
                presets = presets,
                customHelperText = customHelperText,
                accentColor = accentColor
            )
        }
    }
}

@Composable
fun UrlActiveHelperCaption(
    currentUrl: String,
    presets: List<UrlPreset>,
    modifier: Modifier = Modifier,
    customHelperText: String? = null,
    accentColor: Color = TelemetryCyan
) {
    val normalizedCurrent = currentUrl.trim().removeSuffix("/")
    val matchedPreset = remember(normalizedCurrent, presets) {
        presets.firstOrNull {
            it.url.trim().removeSuffix("/").equals(normalizedCurrent, ignoreCase = true)
        }
    }
    val captionText = matchedPreset?.description ?: customHelperText ?: return
    val badgeText = matchedPreset?.badge

    AnimatedContent(
        targetState = Pair(badgeText, captionText),
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "url_helper_caption",
        modifier = modifier.fillMaxWidth()
    ) { (badge, description) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = if (badge != null) AltitudeGold else accentColor.copy(alpha = 0.85f),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(15.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (!badge.isNullOrBlank()) {
                    PresetBadgePill(text = badge)
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }
    }
}

@Composable
private fun PresetBadgePill(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = AltitudeGold.copy(alpha = 0.16f),
        modifier = modifier.border(0.75.dp, AltitudeGold.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = AltitudeGold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UrlPresetChipsRow(
    currentUrl: String,
    presets: List<UrlPreset>,
    onSelectPreset: (UrlPreset) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    accentColor: Color = TelemetryCyan
) {
    val normalizedCurrent = currentUrl.trim().removeSuffix("/")
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { preset ->
            val selected = normalizedCurrent.equals(
                preset.url.trim().removeSuffix("/"),
                ignoreCase = true
            )
            FilterChip(
                selected = selected,
                onClick = { onSelectPreset(preset) },
                label = {
                    Text(
                        text = preset.label,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                colors = skylightFilterChipColors(accentColor),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag("${tagPrefix}_${preset.label.lowercase().replace(Regex("[^a-z0-9]"), "_")}")
            )
        }
    }
}
