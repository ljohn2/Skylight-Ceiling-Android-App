package com.example.skylight.ui.theme

import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Night-Sky Observatory Palette — high contrast in dark rooms & daylight
val ObsidianBlack = Color(0xFF060913)
val DeepSpaceSurface = Color(0xFF0F172A)
val ElevatedCockpitSurface = Color(0xFF18233C)
val LuminousIce = Color(0xFFF1F5FF)
val MutedSlate = Color(0xFFA9B9D1)
val GridLineBlue = Color(0xFF2B3B5C)
val TelemetryCyan = Color(0xFF38BDF8)
val NebulaViolet = Color(0xFFA78BFA)
val AltitudeAmber = Color(0xFFFF8A3D)
val AltitudeGold = Color(0xFFFBBF24)
val AltitudeTeal = Color(0xFF5EEAD4)
val AltitudeSkyBlue = Color(0xFF6EB2FF)
val AltitudePeriwinkle = Color(0xFF9696FF)
val EmergencyCoral = Color(0xFFFF6459)
val EmeraldStatus = Color(0xFF34D399)

private val SkylightDarkColorScheme = darkColorScheme(
    primary = TelemetryCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = Color(0xFF0E334F),
    onPrimaryContainer = LuminousIce,
    secondary = AltitudeTeal,
    onSecondary = ObsidianBlack,
    secondaryContainer = Color(0xFF123654),
    onSecondaryContainer = LuminousIce,
    tertiary = AltitudeGold,
    onTertiary = ObsidianBlack,
    tertiaryContainer = Color(0xFF3A2C0F),
    onTertiaryContainer = LuminousIce,
    background = ObsidianBlack,
    onBackground = LuminousIce,
    surface = DeepSpaceSurface,
    onSurface = LuminousIce,
    surfaceVariant = ElevatedCockpitSurface,
    onSurfaceVariant = MutedSlate,
    surfaceContainer = DeepSpaceSurface,
    surfaceContainerLow = Color(0xFF0B1222),
    surfaceContainerHigh = ElevatedCockpitSurface,
    surfaceContainerHighest = Color(0xFF202F4F),
    error = EmergencyCoral,
    onError = ObsidianBlack,
    outline = GridLineBlue,
    outlineVariant = Color(0xFF22304D)
)

val SkylightTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.35.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.45.sp
    )
)

@Composable
fun skylightFilterChipColors(accentColor: Color = TelemetryCyan): SelectableChipColors =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = accentColor,
        selectedLabelColor = ObsidianBlack,
        selectedLeadingIconColor = ObsidianBlack,
        selectedTrailingIconColor = ObsidianBlack,
        containerColor = ElevatedCockpitSurface,
        labelColor = LuminousIce,
        iconColor = MutedSlate
    )

@Composable
fun skylightTextFieldColors(accentColor: Color = TelemetryCyan): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentColor,
        unfocusedBorderColor = GridLineBlue,
        focusedLabelColor = accentColor,
        unfocusedLabelColor = MutedSlate,
        focusedTextColor = LuminousIce,
        unfocusedTextColor = LuminousIce,
        focusedPlaceholderColor = MutedSlate.copy(alpha = 0.72f),
        unfocusedPlaceholderColor = MutedSlate.copy(alpha = 0.72f),
        cursorColor = accentColor,
        focusedContainerColor = ElevatedCockpitSurface.copy(alpha = 0.65f),
        unfocusedContainerColor = ElevatedCockpitSurface.copy(alpha = 0.42f)
    )

@Composable
fun skylightSwitchColors(accentColor: Color = TelemetryCyan): SwitchColors =
    SwitchDefaults.colors(
        checkedThumbColor = ObsidianBlack,
        checkedTrackColor = accentColor,
        checkedBorderColor = accentColor,
        uncheckedThumbColor = MutedSlate,
        uncheckedTrackColor = ElevatedCockpitSurface,
        uncheckedBorderColor = GridLineBlue
    )

@Composable
fun skylightSliderColors(accentColor: Color = TelemetryCyan): SliderColors =
    SliderDefaults.colors(
        thumbColor = accentColor,
        activeTrackColor = accentColor,
        inactiveTrackColor = GridLineBlue
    )

@Composable
fun SkylightTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SkylightDarkColorScheme,
        typography = SkylightTypography,
        content = content
    )
}
