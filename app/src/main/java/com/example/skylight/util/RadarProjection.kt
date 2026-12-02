package com.example.skylight.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.toColorInt
import com.example.skylight.model.AltitudeUnit
import com.example.skylight.model.DistanceUnit
import com.example.skylight.model.SpeedUnit
import com.example.skylight.ui.theme.AltitudeGold
import com.example.skylight.ui.theme.AltitudePeriwinkle
import com.example.skylight.ui.theme.AltitudeSkyBlue
import com.example.skylight.ui.theme.AltitudeTeal
import com.example.skylight.ui.theme.EmergencyCoral
import com.example.skylight.ui.theme.LuminousIce
import com.example.skylight.ui.theme.MutedSlate
import com.example.skylight.ui.theme.NebulaViolet
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object RadarProjection {
    private const val EARTH_RADIUS_NM = 3440.065 // Earth radius in nautical miles
    const val NM_TO_MILES = 1.15077945
    const val NM_TO_KM = 1.852
    const val MILES_TO_NM = 0.86897624
    const val MILES_TO_KM = 1.609344
    const val FT_TO_M = 0.3048
    const val KT_TO_MPH = 1.15077945
    const val KT_TO_KMH = 1.852

    fun milesToNauticalMiles(miles: Double): Double = miles * MILES_TO_NM

    fun nauticalMilesToDisplay(nm: Double, unit: DistanceUnit): Double = when (unit) {
        DistanceUnit.MI -> nm * NM_TO_MILES
        DistanceUnit.KM -> nm * NM_TO_KM
    }

    fun milesToDisplay(miles: Double, unit: DistanceUnit): Double = when (unit) {
        DistanceUnit.MI -> miles
        DistanceUnit.KM -> miles * MILES_TO_KM
    }

    fun formatDistanceFromNm(nm: Double, unit: DistanceUnit): String {
        val converted = nauticalMilesToDisplay(nm, unit)
        return String.format(Locale.US, "%.1f %s", converted, unit.label)
    }

    fun formatRadiusFromMiles(miles: Double, unit: DistanceUnit): String {
        val converted = milesToDisplay(miles, unit)
        return String.format(Locale.US, "%.1f %s", converted, unit.label)
    }

    fun formatAltitude(altitudeFeet: Int?, unit: AltitudeUnit): String {
        if (altitudeFeet == null) return "Alt: —"
        return when (unit) {
            AltitudeUnit.FT -> "$altitudeFeet ft"
            AltitudeUnit.M -> "${(altitudeFeet * FT_TO_M).roundToInt()} m"
        }
    }

    fun formatSpeed(groundSpeedKt: Double, unit: SpeedUnit): String = when (unit) {
        SpeedUnit.KT -> "${groundSpeedKt.roundToInt()} kt"
        SpeedUnit.MPH -> "${(groundSpeedKt * KT_TO_MPH).roundToInt()} mph"
        SpeedUnit.KMH -> "${(groundSpeedKt * KT_TO_KMH).roundToInt()} km/h"
    }

    /**
     * Computes great-circle distance between two coordinates in nautical miles using Haversine formula.
     */
    fun distanceNauticalMiles(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val clampedA = a.coerceIn(0.0, 1.0)
        val c = 2 * atan2(sqrt(clampedA), sqrt(1 - clampedA))
        return EARTH_RADIUS_NM * c
    }

    /**
     * Computes initial bearing from (lat1, lon1) towards (lat2, lon2) in degrees (0..360, clockwise from North).
     */
    fun initialBearing(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)

        val y = sin(dLon) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLon)
        val degrees = Math.toDegrees(atan2(y, x))
        return (degrees + 360.0) % 360.0
    }

    /**
     * Converts a target's bearing and distance from home into 2D canvas coordinates,
     * applying field rotation and horizontal/vertical mirror flips.
     */
    fun projectToCanvas(
        bearingDeg: Double,
        distanceNm: Double,
        maxRangeNm: Double,
        center: Offset,
        radiusPx: Float,
        rotationDeg: Float = 0f,
        mirrorX: Boolean = false,
        mirrorY: Boolean = false
    ): Offset {
        val clampedDist = distanceNm.coerceAtLeast(0.0)
        val normDist = (clampedDist / maxRangeNm.coerceAtLeast(0.1)).toFloat().coerceAtMost(1.05f)

        // Standard screen convention: North (0 deg) is straight up (-Y), East (90 deg) is right (+X)
        val angleRad = Math.toRadians(bearingDeg + rotationDeg - 90.0)
        var dx = (normDist * radiusPx * cos(angleRad)).toFloat()
        var dy = (normDist * radiusPx * sin(angleRad)).toFloat()

        if (mirrorX) dx = -dx
        if (mirrorY) dy = -dy

        return Offset(center.x + dx, center.y + dy)
    }

    /**
     * Projects an aircraft onto the look-up Sky Dome using true angular elevation above the horizon.
     * Zenith (90° overhead) maps to center; horizon (0°) maps to the outer ring.
     */
    fun projectSkyDomeToCanvas(
        bearingDeg: Double,
        distanceNm: Double,
        altitudeFeet: Int?,
        center: Offset,
        radiusPx: Float,
        rotationDeg: Float = 0f,
        mirrorX: Boolean = false,
        mirrorY: Boolean = false
    ): Offset {
        val altNm = ((altitudeFeet ?: 10_000).coerceAtLeast(100)) / 6076.1155
        val elevDeg = Math.toDegrees(atan2(altNm, distanceNm.coerceAtLeast(0.01))).coerceIn(0.0, 90.0)
        val normDist = ((90.0 - elevDeg) / 90.0).toFloat()
        val angleRad = Math.toRadians(bearingDeg + rotationDeg - 90.0)
        var dx = (normDist * radiusPx * cos(angleRad)).toFloat()
        var dy = (normDist * radiusPx * sin(angleRad)).toFloat()
        if (mirrorX) dx = -dx
        if (mirrorY) dy = -dy
        return Offset(center.x + dx, center.y + dy)
    }

    /**
     * Smoothly extrapolates an aircraft's latitude/longitude forward along its heading and ground speed.
     */
    fun extrapolatePosition(
        latDeg: Double,
        lonDeg: Double,
        trackDeg: Double,
        groundSpeedKt: Double,
        elapsedSec: Double
    ): Pair<Double, Double> {
        if (elapsedSec <= 0.0 || groundSpeedKt <= 1.0) return latDeg to lonDeg
        val distNm = groundSpeedKt * (elapsedSec / 3600.0)
        val radTrack = Math.toRadians(trackDeg)
        val dLatDeg = (distNm * cos(radTrack)) / 60.0
        val cosLat = cos(Math.toRadians(latDeg)).coerceAtLeast(0.05)
        val dLonDeg = (distNm * sin(radTrack)) / (60.0 * cosLat)
        return (latDeg + dLatDeg).coerceIn(-90.0, 90.0) to (lonDeg + dLonDeg)
    }

    /**
     * Safely parses a hex color string (#RRGGBB or #AARRGGBB) from SkylightConfig.palette.
     */
    fun parseHexColor(hex: String?, fallback: Color): Color {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color(hex.trim().toColorInt())
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Colorizes aircraft according to barometric/geometric altitude or emergency status.
     */
    fun altitudeColor(
        altitudeFeet: Int?,
        isEmergency: Boolean = false,
        useAltitudeColors: Boolean = true,
        highlightEmergency: Boolean = true,
        fallbackGlyphColor: Color = LuminousIce,
        emergencyColor: Color = EmergencyCoral
    ): Color {
        if (isEmergency && highlightEmergency) return emergencyColor
        if (!useAltitudeColors) return fallbackGlyphColor
        if (altitudeFeet == null) return MutedSlate
        return when {
            altitudeFeet <= 0 -> MutedSlate
            altitudeFeet < 5_000 -> AltitudeTeal
            altitudeFeet < 15_000 -> AltitudeSkyBlue
            altitudeFeet < 25_000 -> AltitudePeriwinkle
            altitudeFeet < 35_000 -> NebulaViolet
            else -> AltitudeGold
        }
    }
}
