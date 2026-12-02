package com.example.skylight.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

data class StarCatalogEntry(
    val id: String,
    val name: String,
    val raHours: Double,
    val decDeg: Double,
    val magnitude: Double,
    val color: Color
)

data class SkyPoint(
    val id: String,
    val name: String,
    val azimuthDeg: Double,
    val altitudeDeg: Double,
    val magnitude: Double,
    val color: Color,
    val kind: SkyBodyKind,
    val subtitle: String? = null
)

enum class SkyBodyKind {
    STAR,
    PLANET,
    SUN,
    MOON,
    SATELLITE
}

data class ConstellationSegment(
    val constellationId: String,
    val fromId: String,
    val toId: String
)

data class SkySnapshot(
    val stars: List<SkyPoint>,
    val starLookup: Map<String, SkyPoint>,
    val constellationSegments: List<ConstellationSegment>,
    val planets: List<SkyPoint>,
    val sun: SkyPoint?,
    val moon: SkyPoint?,
    val moonIlluminationFraction: Float = 1f,
    val moonWaxing: Boolean = true
)

/**
 * Self-contained spherical astronomy & low-precision J2000 Keplerian ephemeris engine
 * for rendering real stars, constellations, naked-eye planets, Sun, and Moon above the observer.
 */
object SkyAstronomyEngine {

    private val StarBlueWhite = Color(0xFFB8D8FF)
    private val StarPureWhite = Color(0xFFF2F6FF)
    private val StarWarmWhite = Color(0xFFFFF1D0)
    private val StarAmber = Color(0xFFFFC580)
    private val StarOrangeRed = Color(0xFFFF9A62)

    val BRIGHT_STARS: List<StarCatalogEntry> = listOf(
        // Top brightest navigation stars + key constellation stars
        StarCatalogEntry("sirius", "Sirius", 6.7525, -16.7161, -1.46, StarBlueWhite),
        StarCatalogEntry("canopus", "Canopus", 6.3992, -52.6957, -0.74, StarWarmWhite),
        StarCatalogEntry("arcturus", "Arcturus", 14.2610, 19.1824, -0.05, StarAmber),
        StarCatalogEntry("rigil_kent", "Alpha Cen", 14.6601, -60.8340, -0.01, StarWarmWhite),
        StarCatalogEntry("vega", "Vega", 18.6156, 38.7837, 0.03, StarBlueWhite),
        StarCatalogEntry("capella", "Capella", 5.2782, 45.9980, 0.08, StarWarmWhite),
        StarCatalogEntry("rigel", "Rigel", 5.2423, -8.2016, 0.13, StarBlueWhite),
        StarCatalogEntry("procyon", "Procyon", 7.6550, 5.2250, 0.34, StarWarmWhite),
        StarCatalogEntry("achernar", "Achernar", 1.6286, -57.2368, 0.46, StarBlueWhite),
        StarCatalogEntry("betelgeuse", "Betelgeuse", 5.9195, 7.4071, 0.50, StarOrangeRed),
        StarCatalogEntry("hadar", "Hadar", 14.0637, -60.3730, 0.61, StarBlueWhite),
        StarCatalogEntry("altair", "Altair", 19.8464, 8.8683, 0.76, StarPureWhite),
        StarCatalogEntry("acrux", "Acrux", 12.4433, -63.0991, 0.77, StarBlueWhite),
        StarCatalogEntry("aldebaran", "Aldebaran", 4.5987, 16.5093, 0.86, StarAmber),
        StarCatalogEntry("spica", "Spica", 13.4199, -11.1613, 0.97, StarBlueWhite),
        StarCatalogEntry("antares", "Antares", 16.4901, -26.4320, 1.06, StarOrangeRed),
        StarCatalogEntry("pollux", "Pollux", 7.7553, 28.0262, 1.14, StarAmber),
        StarCatalogEntry("fomalhaut", "Fomalhaut", 22.9608, -29.6222, 1.16, StarPureWhite),
        StarCatalogEntry("deneb", "Deneb", 20.6905, 45.2803, 1.25, StarPureWhite),
        StarCatalogEntry("mimosa", "Mimosa", 12.7953, -59.6888, 1.25, StarBlueWhite),
        StarCatalogEntry("regulus", "Regulus", 10.1395, 11.9672, 1.35, StarBlueWhite),
        StarCatalogEntry("adhara", "Adhara", 6.9771, -28.9721, 1.50, StarBlueWhite),
        StarCatalogEntry("castor", "Castor", 7.5767, 31.8883, 1.58, StarPureWhite),
        StarCatalogEntry("shaula", "Shaula", 17.5601, -37.1038, 1.62, StarBlueWhite),
        StarCatalogEntry("bellatrix", "Bellatrix", 5.4189, 6.3497, 1.64, StarBlueWhite),
        StarCatalogEntry("elnath", "Elnath", 5.4382, 28.6075, 1.65, StarBlueWhite),
        StarCatalogEntry("alnilam", "Alnilam", 5.6036, -1.2019, 1.69, StarBlueWhite),
        StarCatalogEntry("alnitak", "Alnitak", 5.6793, -1.9426, 1.77, StarBlueWhite),
        StarCatalogEntry("alioth", "Alioth", 12.9005, 55.9598, 1.77, StarPureWhite),
        StarCatalogEntry("dubhe", "Dubhe", 11.0621, 61.7510, 1.79, StarAmber),
        StarCatalogEntry("mirfak", "Mirfak", 3.4054, 49.8612, 1.80, StarWarmWhite),
        StarCatalogEntry("alkaid", "Alkaid", 13.7923, 49.3133, 1.86, StarBlueWhite),
        StarCatalogEntry("polaris", "Polaris", 2.5303, 89.2641, 1.98, StarWarmWhite),
        StarCatalogEntry("alphard", "Alphard", 9.4598, -8.6586, 1.99, StarAmber),
        StarCatalogEntry("hamal", "Hamal", 2.1196, 23.4624, 2.00, StarAmber),
        StarCatalogEntry("saiph", "Saiph", 5.7959, -9.6696, 2.06, StarBlueWhite),
        StarCatalogEntry("kochab", "Kochab", 14.8451, 74.1555, 2.07, StarAmber),
        StarCatalogEntry("alpheratz", "Alpheratz", 0.1398, 29.0904, 2.07, StarBlueWhite),
        StarCatalogEntry("mirach", "Mirach", 1.1622, 35.6206, 2.07, StarOrangeRed),
        StarCatalogEntry("denebola", "Denebola", 11.8177, 14.5721, 2.14, StarPureWhite),
        StarCatalogEntry("schedar", "Schedar", 0.6751, 56.5373, 2.23, StarAmber),
        StarCatalogEntry("mintaka", "Mintaka", 5.5334, -0.2991, 2.23, StarBlueWhite),
        StarCatalogEntry("mizar", "Mizar", 13.3987, 54.9254, 2.27, StarPureWhite),
        StarCatalogEntry("caph", "Caph", 0.1529, 59.1498, 2.28, StarWarmWhite),
        StarCatalogEntry("merak", "Merak", 11.0307, 56.3824, 2.37, StarPureWhite),
        StarCatalogEntry("phecda", "Phecda", 11.8972, 53.6948, 2.44, StarPureWhite),
        StarCatalogEntry("gamma_cas", "Gamma Cas", 0.9451, 60.7167, 2.47, StarBlueWhite),
        StarCatalogEntry("ruchbah", "Ruchbah", 1.4303, 60.2353, 2.68, StarPureWhite),
        StarCatalogEntry("megrez", "Megrez", 12.2570, 57.0326, 3.31, StarPureWhite),
        StarCatalogEntry("segin", "Segin", 1.9066, 63.6701, 3.37, StarBlueWhite)
    )

    val CONSTELLATION_SEGMENTS: List<ConstellationSegment> = listOf(
        // Orion
        ConstellationSegment("orion", "betelgeuse", "bellatrix"),
        ConstellationSegment("orion", "betelgeuse", "alnitak"),
        ConstellationSegment("orion", "bellatrix", "mintaka"),
        ConstellationSegment("orion", "mintaka", "alnilam"),
        ConstellationSegment("orion", "alnilam", "alnitak"),
        ConstellationSegment("orion", "mintaka", "rigel"),
        ConstellationSegment("orion", "alnitak", "saiph"),
        ConstellationSegment("orion", "rigel", "saiph"),

        // Big Dipper (Ursa Major)
        ConstellationSegment("ursa_major", "dubhe", "merak"),
        ConstellationSegment("ursa_major", "merak", "phecda"),
        ConstellationSegment("ursa_major", "phecda", "megrez"),
        ConstellationSegment("ursa_major", "megrez", "dubhe"),
        ConstellationSegment("ursa_major", "megrez", "alioth"),
        ConstellationSegment("ursa_major", "alioth", "mizar"),
        ConstellationSegment("ursa_major", "mizar", "alkaid"),

        // Cassiopeia (W shape)
        ConstellationSegment("cassiopeia", "caph", "schedar"),
        ConstellationSegment("cassiopeia", "schedar", "gamma_cas"),
        ConstellationSegment("cassiopeia", "gamma_cas", "ruchbah"),
        ConstellationSegment("cassiopeia", "ruchbah", "segin"),

        // Summer Triangle
        ConstellationSegment("summer_triangle", "vega", "deneb"),
        ConstellationSegment("summer_triangle", "deneb", "altair"),
        ConstellationSegment("summer_triangle", "altair", "vega"),

        // Winter Triangle
        ConstellationSegment("winter_triangle", "sirius", "betelgeuse"),
        ConstellationSegment("winter_triangle", "betelgeuse", "procyon"),
        ConstellationSegment("winter_triangle", "procyon", "sirius")
    )

    fun computeSkySnapshot(
        latDeg: Double,
        lonDeg: Double,
        epochMillis: Long,
        starMagLimit: Double,
        enabledConstellations: Map<String, Boolean>,
        includeStars: Boolean,
        includePlanets: Boolean,
        includeSun: Boolean,
        includeMoon: Boolean
    ): SkySnapshot {
        val jd = julianDate(epochMillis)
        val lstDeg = localSiderealTimeDeg(jd, lonDeg)
        val d = jd - 2451545.0 // Days since J2000.0

        val stars = mutableListOf<SkyPoint>()
        val starLookup = mutableMapOf<String, SkyPoint>()

        if (includeStars) {
            val activeConstellationStarIds = CONSTELLATION_SEGMENTS
                .filter { enabledConstellations[it.constellationId] != false }
                .flatMap { listOf(it.fromId, it.toId) }
                .toSet()

            for (entry in BRIGHT_STARS) {
                val (az, alt) = equatorialToHorizontal(entry.raHours * 15.0, entry.decDeg, latDeg, lstDeg)
                if (alt > 0.0) {
                    val point = SkyPoint(
                        id = entry.id,
                        name = entry.name,
                        azimuthDeg = az,
                        altitudeDeg = alt,
                        magnitude = entry.magnitude,
                        color = entry.color,
                        kind = SkyBodyKind.STAR,
                        subtitle = "Mag ${String.format(java.util.Locale.US, "%.1f", entry.magnitude)}"
                    )
                    if (entry.magnitude <= starMagLimit || entry.id in activeConstellationStarIds) {
                        starLookup[entry.id] = point
                    }
                    if (entry.magnitude <= starMagLimit) {
                        stars.add(point)
                    }
                }
            }
        }

        val activeSegments = if (includeStars) {
            CONSTELLATION_SEGMENTS.filter { seg ->
                enabledConstellations[seg.constellationId] != false &&
                        starLookup.containsKey(seg.fromId) &&
                        starLookup.containsKey(seg.toId)
            }
        } else {
            emptyList()
        }

        val planets = if (includePlanets) computeNakedEyePlanets(d, latDeg, lstDeg) else emptyList()
        val sun = if (includeSun) computeSun(d, latDeg, lstDeg) else null
        val moonResult = if (includeMoon) computeMoon(d, latDeg, lstDeg) else null

        return SkySnapshot(
            stars = stars,
            starLookup = starLookup,
            constellationSegments = activeSegments,
            planets = planets,
            sun = sun,
            moon = moonResult?.point,
            moonIlluminationFraction = moonResult?.illuminationFraction ?: 1f,
            moonWaxing = moonResult?.waxing ?: true
        )
    }

    /**
     * Generates concise astronomical & satellite highlight summaries for the Sky Events alert banner.
     */
    fun computeSkyEventSummary(snapshot: SkySnapshot, satellites: List<SkyPoint>): String? {
        val highlights = mutableListOf<String>()
        satellites.firstOrNull { it.name == "ISS" }?.let { iss ->
            highlights.add("ISS overhead at ${iss.altitudeDeg.toInt()}°")
        }
        val highPlanets = snapshot.planets
            .filter { it.altitudeDeg >= 15.0 }
            .sortedByDescending { it.altitudeDeg }
        if (highPlanets.size >= 2) {
            highlights.add("${highPlanets[0].name} & ${highPlanets[1].name} visible")
        } else if (highPlanets.size == 1) {
            highlights.add("${highPlanets[0].name} high at ${highPlanets[0].altitudeDeg.toInt()}°")
        }
        snapshot.moon?.let { moon ->
            val pct = (snapshot.moonIlluminationFraction * 100f).toInt().coerceIn(0, 100)
            val phaseName = when {
                pct < 6 -> "New Moon"
                pct < 44 -> if (snapshot.moonWaxing) "Waxing Crescent" else "Waning Crescent"
                pct <= 56 -> if (snapshot.moonWaxing) "First Quarter" else "Last Quarter"
                pct < 94 -> if (snapshot.moonWaxing) "Waxing Gibbous" else "Waning Gibbous"
                else -> "Full Moon"
            }
            highlights.add("$phaseName ($pct%) · ${moon.altitudeDeg.toInt()}°")
        }
        if (highlights.isEmpty() && satellites.isNotEmpty()) {
            val top = satellites.first()
            highlights.add("${top.name} overhead at ${top.altitudeDeg.toInt()}°")
        }
        return highlights.take(2).joinToString("  ·  ").ifBlank { null }
    }

    /**
     * Projects a sky body's (azimuthDeg, altitudeDeg) onto the circular radar dome.
     * Zenith (90°) is at canvas center; horizon (0°) is on the outer ring.
     */
    fun projectSkyToCanvas(
        azimuthDeg: Double,
        altitudeDeg: Double,
        center: Offset,
        radiusPx: Float,
        rotationDeg: Float,
        mirrorX: Boolean,
        mirrorY: Boolean
    ): Offset {
        val normDist = ((90.0 - altitudeDeg.coerceIn(0.0, 90.0)) / 90.0).toFloat()
        val angleRad = Math.toRadians(azimuthDeg + rotationDeg - 90.0)
        var dx = (normDist * radiusPx * cos(angleRad)).toFloat()
        var dy = (normDist * radiusPx * sin(angleRad)).toFloat()
        if (mirrorX) dx = -dx
        if (mirrorY) dy = -dy
        return Offset(center.x + dx, center.y + dy)
    }

    fun julianDate(epochMillis: Long): Double = (epochMillis / 86_400_000.0) + 2440587.5

    fun localSiderealTimeDeg(jd: Double, lonDeg: Double): Double {
        val d = jd - 2451545.0
        val gmst = 280.46061837 + 360.98564736629 * d
        return normalizeDeg(gmst + lonDeg)
    }

    fun equatorialToHorizontal(
        raDeg: Double,
        decDeg: Double,
        latDeg: Double,
        lstDeg: Double
    ): Pair<Double, Double> {
        val haRad = Math.toRadians(normalizeDeg(lstDeg - raDeg))
        val decRad = Math.toRadians(decDeg)
        val latRad = Math.toRadians(latDeg)

        val sinAlt = (sin(decRad) * sin(latRad) + cos(decRad) * cos(latRad) * cos(haRad)).coerceIn(-1.0, 1.0)
        val altRad = asin(sinAlt)

        val y = -cos(decRad) * sin(haRad)
        val x = sin(decRad) * cos(latRad) - cos(decRad) * sin(latRad) * cos(haRad)
        val azDeg = normalizeDeg(Math.toDegrees(atan2(y, x)))
        return azDeg to Math.toDegrees(altRad)
    }

    private fun computeSun(d: Double, latDeg: Double, lstDeg: Double): SkyPoint? {
        val meanLon = normalizeDeg(280.460 + 0.9856474 * d)
        val meanAnom = Math.toRadians(normalizeDeg(357.528 + 0.9856003 * d))
        val eclLon = Math.toRadians(normalizeDeg(meanLon + 1.915 * sin(meanAnom) + 0.020 * sin(2.0 * meanAnom)))
        val obl = Math.toRadians(23.439 - 0.0000004 * d)

        val raDeg = normalizeDeg(Math.toDegrees(atan2(cos(obl) * sin(eclLon), cos(eclLon))))
        val decDeg = Math.toDegrees(asin((sin(obl) * sin(eclLon)).coerceIn(-1.0, 1.0)))
        val (az, alt) = equatorialToHorizontal(raDeg, decDeg, latDeg, lstDeg)
        if (alt <= 0.0) return null

        return SkyPoint(
            id = "sun",
            name = "Sun",
            azimuthDeg = az,
            altitudeDeg = alt,
            magnitude = -26.7,
            color = Color(0xFFFFD166),
            kind = SkyBodyKind.SUN,
            subtitle = "Alt ${alt.toInt()}° · Az ${az.toInt()}°"
        )
    }

    private data class MoonComputation(
        val point: SkyPoint,
        val illuminationFraction: Float,
        val waxing: Boolean
    )

    private fun computeMoon(d: Double, latDeg: Double, lstDeg: Double): MoonComputation? {
        // Low-precision lunar ephemeris (accuracy ~1-2°)
        val l = normalizeDeg(218.316 + 13.176396 * d)
        val m = Math.toRadians(normalizeDeg(134.963 + 13.064993 * d))
        val f = Math.toRadians(normalizeDeg(93.272 + 13.229350 * d))

        val eclLon = Math.toRadians(normalizeDeg(l + 6.289 * sin(m)))
        val eclLat = Math.toRadians(5.128 * sin(f))
        val obl = Math.toRadians(23.439 - 0.0000004 * d)

        val xEcl = cos(eclLat) * cos(eclLon)
        val yEcl = cos(eclLat) * sin(eclLon)
        val zEcl = sin(eclLat)

        val yEq = yEcl * cos(obl) - zEcl * sin(obl)
        val zEq = yEcl * sin(obl) + zEcl * cos(obl)

        val raDeg = normalizeDeg(Math.toDegrees(atan2(yEq, xEcl)))
        val decDeg = Math.toDegrees(asin(zEq.coerceIn(-1.0, 1.0)))
        val (az, alt) = equatorialToHorizontal(raDeg, decDeg, latDeg, lstDeg)
        if (alt <= 0.0) return null

        // Approximate illuminated fraction & waxing/waning state from Sun-Moon elongation
        val sunLon = normalizeDeg(280.460 + 0.9856474 * d)
        val elongDeg = normalizeDeg(Math.toDegrees(eclLon) - sunLon)
        val elongRad = Math.toRadians(elongDeg)
        val illumFraction = ((1.0 - cos(elongRad)) * 0.5).toFloat().coerceIn(0f, 1f)
        val illumPct = (illumFraction * 100f).toInt().coerceIn(0, 100)
        val waxing = elongDeg < 180.0

        return MoonComputation(
            point = SkyPoint(
                id = "moon",
                name = "Moon",
                azimuthDeg = az,
                altitudeDeg = alt,
                magnitude = -12.0,
                color = Color(0xFFE6ECF5),
                kind = SkyBodyKind.MOON,
                subtitle = "$illumPct% lit · Alt ${alt.toInt()}°"
            ),
            illuminationFraction = illumFraction,
            waxing = waxing
        )
    }

    private data class PlanetElements(
        val id: String,
        val name: String,
        val color: Color,
        val approxMag: Double,
        val n0: Double, val nRate: Double,   // Longitude of ascending node (deg)
        val i0: Double, val iRate: Double,   // Inclination (deg)
        val w0: Double, val wRate: Double,   // Argument of perihelion (deg)
        val a0: Double, val aRate: Double,   // Semi-major axis (AU)
        val e0: Double, val eRate: Double,   // Eccentricity
        val m0: Double, val mRate: Double    // Mean anomaly (deg)
    )

    private val EARTH = PlanetElements(
        "earth", "Earth", Color.White, 0.0,
        0.0, 0.0,
        0.0, 0.0,
        102.9372, 0.0000470935,
        1.000000, 0.0,
        0.016709, -1.151e-9,
        357.5291, 0.98560028
    )

    private val NAKED_EYE_PLANETS = listOf(
        PlanetElements(
            "mercury", "Mercury", Color(0xFFD6DCE8), -0.4,
            48.3313, 3.24587e-5,
            7.0047, 5.00e-8,
            29.1241, 1.01444e-5,
            0.387098, 0.0,
            0.205635, 5.59e-10,
            168.6562, 4.0923344368
        ),
        PlanetElements(
            "venus", "Venus", Color(0xFFFFF4D6), -4.1,
            76.6799, 2.46590e-5,
            3.3946, 2.75e-8,
            54.8910, 1.38374e-5,
            0.723330, 0.0,
            0.006773, -1.302e-9,
            48.0052, 1.6021302244
        ),
        PlanetElements(
            "mars", "Mars", Color(0xFFFF8C69), 0.2,
            49.5574, 2.11081e-5,
            1.8497, -1.78e-8,
            286.5016, 2.92961e-5,
            1.523688, 0.0,
            0.093405, 2.516e-9,
            18.6021, 0.5240207766
        ),
        PlanetElements(
            "jupiter", "Jupiter", Color(0xFFFFD8A8), -2.4,
            100.4542, 2.76854e-5,
            1.3030, -1.557e-7,
            273.8777, 1.64505e-5,
            5.20256, 0.0,
            0.048498, 4.469e-9,
            19.8950, 0.0830853001
        ),
        PlanetElements(
            "saturn", "Saturn", Color(0xFFF4D58D), 0.4,
            113.6634, 2.38980e-5,
            2.4886, -1.081e-7,
            339.3939, 2.97661e-5,
            9.55475, 0.0,
            0.055546, -9.499e-9,
            316.9670, 0.0334442282
        )
    )

    private fun heliocentricEclipticXYZ(el: PlanetElements, d: Double): Triple<Double, Double, Double> {
        val n = Math.toRadians(normalizeDeg(el.n0 + el.nRate * d))
        val i = Math.toRadians(el.i0 + el.iRate * d)
        val w = Math.toRadians(normalizeDeg(el.w0 + el.wRate * d))
        val a = el.a0 + el.aRate * d
        val e = el.e0 + el.eRate * d
        val m = Math.toRadians(normalizeDeg(el.m0 + el.mRate * d))

        // Solve Kepler's equation E - e*sin(E) = M (3 Newton-Raphson iterations)
        var eccAnom = m + e * sin(m) * (1.0 + e * cos(m))
        repeat(3) {
            eccAnom -= (eccAnom - e * sin(eccAnom) - m) / (1.0 - e * cos(eccAnom))
        }

        val xv = a * (cos(eccAnom) - e)
        val yv = a * sqrt((1.0 - e * e).coerceAtLeast(0.0)) * sin(eccAnom)
        val v = atan2(yv, xv)
        val r = sqrt(xv * xv + yv * yv)

        val u = v + w
        val xh = r * (cos(n) * cos(u) - sin(n) * sin(u) * cos(i))
        val yh = r * (sin(n) * cos(u) + cos(n) * sin(u) * cos(i))
        val zh = r * (sin(u) * sin(i))
        return Triple(xh, yh, zh)
    }

    private fun computeNakedEyePlanets(d: Double, latDeg: Double, lstDeg: Double): List<SkyPoint> {
        val (xe, ye, ze) = heliocentricEclipticXYZ(EARTH, d)
        val obl = Math.toRadians(23.4393 - 3.563e-7 * d)
        val visible = mutableListOf<SkyPoint>()

        for (planet in NAKED_EYE_PLANETS) {
            val (xp, yp, zp) = heliocentricEclipticXYZ(planet, d)
            val xg = xp - xe
            val yg = yp - ye
            val zg = zp - ze

            val xEq = xg
            val yEq = yg * cos(obl) - zg * sin(obl)
            val zEq = yg * sin(obl) + zg * cos(obl)

            val raDeg = normalizeDeg(Math.toDegrees(atan2(yEq, xEq)))
            val decDeg = Math.toDegrees(atan2(zEq, sqrt(xEq * xEq + yEq * yEq)))
            val (az, alt) = equatorialToHorizontal(raDeg, decDeg, latDeg, lstDeg)

            if (alt > 0.0) {
                visible.add(
                    SkyPoint(
                        id = planet.id,
                        name = planet.name,
                        azimuthDeg = az,
                        altitudeDeg = alt,
                        magnitude = planet.approxMag,
                        color = planet.color,
                        kind = SkyBodyKind.PLANET,
                        subtitle = "Planet · Alt ${alt.toInt()}° · Az ${az.toInt()}°"
                    )
                )
            }
        }
        return visible
    }

    private fun normalizeDeg(deg: Double): Double {
        val r = deg % 360.0
        return if (r < 0.0) r + 360.0 else r
    }
}
