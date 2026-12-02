package com.example.skylight.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skylight.model.Palette
import com.example.skylight.ui.theme.AltitudeGold
import com.example.skylight.ui.theme.ElevatedCockpitSurface
import com.example.skylight.ui.theme.GridLineBlue
import com.example.skylight.ui.theme.LuminousIce
import com.example.skylight.ui.theme.MutedSlate
import com.example.skylight.ui.theme.ObsidianBlack
import com.example.skylight.ui.theme.TelemetryCyan
import com.example.skylight.ui.theme.skylightTextFieldColors
import com.example.skylight.util.RadarProjection

private data class PaletteFieldSpec(
    val key: String,
    val label: String,
    val value: String,
    val swatches: List<String>,
    val onChange: (String) -> Unit
)

private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaletteEditorSection(
    palette: Palette,
    onPaletteChange: (Palette) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val specs = listOf(
        PaletteFieldSpec(
            key = "bg",
            label = "Background",
            value = palette.bg,
            swatches = listOf("#000000", "#05070E", "#0B1020", "#101426", "#160D1D"),
            onChange = { onPaletteChange(palette.copy(bg = it)) }
        ),
        PaletteFieldSpec(
            key = "glyph",
            label = "Aircraft Icon",
            value = palette.glyph,
            swatches = listOf("#E8ECFF", "#38BDF8", "#FBBF24", "#34D399", "#F472B6"),
            onChange = { onPaletteChange(palette.copy(glyph = it)) }
        ),
        PaletteFieldSpec(
            key = "trail",
            label = "Flight Trails",
            value = palette.trail,
            swatches = listOf("#6B7280", "#38BDF8", "#9B7ECF", "#2DD4BF", "#F59E0B"),
            onChange = { onPaletteChange(palette.copy(trail = it)) }
        ),
        PaletteFieldSpec(
            key = "accent",
            label = "Accent / Routes",
            value = palette.accent,
            swatches = listOf("#9B7ECF", "#38BDF8", "#FBBF24", "#A78BFA", "#34D399"),
            onChange = { onPaletteChange(palette.copy(accent = it)) }
        ),
        PaletteFieldSpec(
            key = "warn",
            label = "Emergency Alert",
            value = palette.warn,
            swatches = listOf("#FF5A47", "#F87171", "#FB923C", "#FACC15", "#EC4899"),
            onChange = { onPaletteChange(palette.copy(warn = it)) }
        ),
        PaletteFieldSpec(
            key = "grid",
            label = "Rings & Grid",
            value = palette.grid,
            swatches = listOf("#3A4256", "#1E293B", "#233252", "#3B2F5C", "#1F4E5F"),
            onChange = { onPaletteChange(palette.copy(grid = it)) }
        ),
        PaletteFieldSpec(
            key = "text",
            label = "Labels & Text",
            value = palette.text,
            swatches = listOf("#AEB6C6", "#F8FAFC", "#7DD3FC", "#FDE68A", "#C4B5FD"),
            onChange = { onPaletteChange(palette.copy(text = it)) }
        )
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ElevatedCockpitSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, GridLineBlue.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("palette_editor_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Custom Color Palette",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = LuminousIce
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        specs.forEach { spec ->
                            val dotColor = RadarProjection.parseHexColor(spec.value, MutedSlate)
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(0.8.dp, LuminousIce.copy(alpha = 0.45f), CircleShape)
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse color palette" else "Expand color palette",
                    tint = TelemetryCyan
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = GridLineBlue.copy(alpha = 0.6f))

                    specs.forEach { spec ->
                        PaletteColorRow(spec = spec)
                    }

                    OutlinedButton(
                        onClick = { onPaletteChange(Palette()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("palette_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Default Colors")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteColorRow(spec: PaletteFieldSpec) {
    var hexInput by remember { mutableStateOf(spec.value.uppercase()) }

    LaunchedEffect(spec.value) {
        if (!hexInput.equals(spec.value, ignoreCase = true)) {
            hexInput = spec.value.uppercase()
        }
    }

    val previewColor = RadarProjection.parseHexColor(spec.value, MutedSlate)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(1.dp, LuminousIce.copy(alpha = 0.6f), CircleShape)
                )
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = AltitudeGold
                )
            }

            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val cleaned = raw.trim().uppercase().take(7)
                    val normalized = if (cleaned.isNotEmpty() && !cleaned.startsWith("#")) "#$cleaned" else cleaned
                    hexInput = normalized
                    if (HEX_COLOR_REGEX.matches(normalized)) {
                        spec.onChange(normalized)
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                ),
                colors = skylightTextFieldColors(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .width(116.dp)
                    .testTag("palette_hex_${spec.key}")
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            spec.swatches.forEach { swatchHex ->
                val swatchColor = RadarProjection.parseHexColor(swatchHex, MutedSlate)
                val isSelected = spec.value.equals(swatchHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) TelemetryCyan else LuminousIce.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                        .clickable {
                            hexInput = swatchHex.uppercase()
                            spec.onChange(swatchHex)
                        }
                        .testTag("palette_swatch_${spec.key}_${swatchHex.removePrefix("#")}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected $swatchHex",
                            tint = if (swatchHex == "#000000" || swatchHex == "#05070E" || swatchHex == "#0B1020") {
                                LuminousIce
                            } else {
                                ObsidianBlack
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
