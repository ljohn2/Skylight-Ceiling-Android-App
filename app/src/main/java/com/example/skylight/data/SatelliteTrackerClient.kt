package com.example.skylight.data

import androidx.compose.ui.graphics.Color
import com.example.skylight.util.SkyAstronomyEngine
import com.example.skylight.util.SkyBodyKind
import com.example.skylight.util.SkyPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class SatelliteOrbitElement(
    val noradId: Int,
    val name: String,
    val epochMillis: Long,
    val meanMotionRevPerDay: Double,
    val eccentricity: Double,
    val inclinationDeg: Double,
    val raanDeg: Double,
    val argPerigeeDeg: Double,
    val meanAnomalyDeg: Double,
    val isIss: Boolean
)

data class DirectSatelliteFix(
    val noradId: Int,
    val name: String,
    val latDeg: Double,
    val lonDeg: Double,
    val altitudeKm: Double,
    val isIss: Boolean
)

data class SatelliteCatalogCache(
    val elements: List<SatelliteOrbitElement> = emptyList(),
    val directFixes: List<DirectSatelliteFix> = emptyList(),
    val fetchedAtMillis: Long = 0L
)

/**
 * Fetches live orbital elements for bright visible satellites (ISS, Tiangong, Hubble, etc.)
 * from CelesTrak GP JSON (with WhereTheISS live ISS fallback) and propagates real topocentric
 * azimuth/elevation above the observer's coordinates.
 */
class SatelliteTrackerClient {

    private val userAgent = "skylight-android-control/14.0"

    companion object {
        private const val CELESTRAK_VISUAL_URL =
            "https://celestrak.org/NORAD/elements/gp.php?GROUP=visual&FORMAT=json"
        private const val ISS_LIVE_URL =
            "https://api.wheretheiss.at/v1/satellites/25544"

        private const val MU_KM3_S2 = 398600.4418
        private const val EARTH_RADIUS_KM = 6378.137
        private const val J2 = 1.08262668e-3

        private val IssGold = Color(0xFFFFD166)
        private val SatEmerald = Color(0xFF4ADE80)
        private val ISO_UTC_REGEX = Regex(
            """^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?(?:Z|\+00:00)?$"""
        )
    }

    suspend fun fetchCatalog(): SatelliteCatalogCache = withContext(Dispatchers.IO) {
        val celestrakElements = fetchCelesTrakVisual()
        if (celestrakElements.isNotEmpty()) {
            return@withContext SatelliteCatalogCache(
                elements = celestrakElements,
                fetchedAtMillis = System.currentTimeMillis()
            )
        }

        val issFix = fetchDirectIssFix()
        SatelliteCatalogCache(
            directFixes = listOfNotNull(issFix),
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    fun computeVisibleSatellites(
        cache: SatelliteCatalogCache,
        observerLatDeg: Double,
        observerLonDeg: Double,
        targetEpochMillis: Long,
        maxCount: Int = 18
    ): List<SkyPoint> {
        val visible = mutableListOf<SkyPoint>()

        if (cache.elements.isNotEmpty()) {
            val jd = SkyAstronomyEngine.julianDate(targetEpochMillis)
            val gmstRad = Math.toRadians(SkyAstronomyEngine.localSiderealTimeDeg(jd, 0.0))

            for (el in cache.elements) {
                val (satX, satY, satZ, altKm) = propagateEcef(el, targetEpochMillis, gmstRad) ?: continue
                val (azDeg, elevDeg) = ecefToTopocentric(
                    satX, satY, satZ,
                    observerLatDeg, observerLonDeg
                )
                if (elevDeg > 0.0) {
                    val displayName = if (el.isIss) "ISS" else formatSatName(el.name)
                    visible.add(
                        SkyPoint(
                            id = "sat_${el.noradId}",
                            name = displayName,
                            azimuthDeg = azDeg,
                            altitudeDeg = elevDeg,
                            magnitude = if (el.isIss) -3.0 else 2.0,
                            color = if (el.isIss) IssGold else SatEmerald,
                            kind = SkyBodyKind.SATELLITE,
                            subtitle = "NORAD ${el.noradId} · ${altKm.roundToInt()} km · Elev ${elevDeg.roundToInt()}°"
                        )
                    )
                }
            }
        } else if (cache.directFixes.isNotEmpty()) {
            for (fix in cache.directFixes) {
                val (sx, sy, sz) = geodeticToEcef(fix.latDeg, fix.lonDeg, fix.altitudeKm)
                val (azDeg, elevDeg) = ecefToTopocentric(sx, sy, sz, observerLatDeg, observerLonDeg)
                if (elevDeg > 0.0) {
                    visible.add(
                        SkyPoint(
                            id = "sat_${fix.noradId}",
                            name = fix.name,
                            azimuthDeg = azDeg,
                            altitudeDeg = elevDeg,
                            magnitude = if (fix.isIss) -3.0 else 2.0,
                            color = if (fix.isIss) IssGold else SatEmerald,
                            kind = SkyBodyKind.SATELLITE,
                            subtitle = "NORAD ${fix.noradId} · ${fix.altitudeKm.roundToInt()} km · Elev ${elevDeg.roundToInt()}°"
                        )
                    )
                }
            }
        }

        return visible
            .sortedWith(compareByDescending<SkyPoint> { it.name == "ISS" }.thenByDescending { it.altitudeDeg })
            .take(maxCount)
    }

    private fun fetchCelesTrakVisual(): List<SatelliteOrbitElement> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(CELESTRAK_VISUAL_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4500
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Encoding", "gzip")
            }
            if (conn.responseCode !in 200..299) return emptyList()
            val stream = if ("gzip".equals(conn.contentEncoding, ignoreCase = true)) {
                GZIPInputStream(conn.inputStream)
            } else {
                conn.inputStream
            }
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            val arr = JSONArray(body)
            val list = mutableListOf<SatelliteOrbitElement>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val noradId = obj.optInt("NORAD_CAT_ID", -1)
                val name = obj.optString("OBJECT_NAME", "").trim()
                val epochStr = obj.optString("EPOCH", "").trim()
                val meanMotion = obj.optDouble("MEAN_MOTION", Double.NaN)
                val ecc = obj.optDouble("ECCENTRICITY", Double.NaN)
                val inc = obj.optDouble("INCLINATION", Double.NaN)
                val raan = obj.optDouble("RA_OF_ASC_NODE", Double.NaN)
                val argp = obj.optDouble("ARG_OF_PERICENTER", Double.NaN)
                val meanAnom = obj.optDouble("MEAN_ANOMALY", Double.NaN)
                val epochMillis = parseIsoUtcMillis(epochStr) ?: continue

                if (noradId > 0 && name.isNotBlank() &&
                    meanMotion.isFinite() && meanMotion > 0.0 &&
                    ecc.isFinite() && ecc in 0.0..0.95 &&
                    inc.isFinite() && raan.isFinite() && argp.isFinite() && meanAnom.isFinite()
                ) {
                    val isIss = noradId == 25544 || name.contains("ISS (ZARYA)", ignoreCase = true)
                    list.add(
                        SatelliteOrbitElement(
                            noradId = noradId,
                            name = name,
                            epochMillis = epochMillis,
                            meanMotionRevPerDay = meanMotion,
                            eccentricity = ecc,
                            inclinationDeg = inc,
                            raanDeg = raan,
                            argPerigeeDeg = argp,
                            meanAnomalyDeg = meanAnom,
                            isIss = isIss
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchDirectIssFix(): DirectSatelliteFix? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(ISS_LIVE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val obj = JSONObject(body)
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            val alt = obj.optDouble("altitude", Double.NaN)
            if (!lat.isFinite() || !lon.isFinite() || !alt.isFinite()) return null
            DirectSatelliteFix(
                noradId = 25544,
                name = "ISS",
                latDeg = lat,
                lonDeg = lon,
                altitudeKm = alt,
                isIss = true
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseIsoUtcMillis(epochStr: String): Long? {
        return try {
            val match = ISO_UTC_REGEX.matchEntire(epochStr.trim()) ?: return null
            val year = match.groupValues[1].toInt()
            val month = match.groupValues[2].toInt()
            val day = match.groupValues[3].toInt()
            val hour = match.groupValues[4].toInt()
            val minute = match.groupValues[5].toInt()
            val second = match.groupValues[6].toInt()
            val fracStr = match.groupValues[7]
            val millis = if (fracStr.isNotEmpty()) {
                fracStr.padEnd(3, '0').take(3).toInt()
            } else {
                0
            }
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.clear()
            cal.set(year, month - 1, day, hour, minute, second)
            cal.set(Calendar.MILLISECOND, millis)
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    private data class EcefPosition(
        val x: Double,
        val y: Double,
        val z: Double,
        val altitudeKm: Double
    )

    private fun propagateEcef(
        el: SatelliteOrbitElement,
        targetEpochMillis: Long,
        gmstRad: Double
    ): EcefPosition? {
        val dtSec = (targetEpochMillis - el.epochMillis) / 1000.0
        val nRadSec = el.meanMotionRevPerDay * 2.0 * PI / 86400.0
        if (nRadSec <= 0.0) return null

        val a = cbrt(MU_KM3_S2 / (nRadSec * nRadSec))
        val e = el.eccentricity
        val inc = Math.toRadians(el.inclinationDeg)
        val p = a * (1.0 - e * e)
        if (p <= 0.0) return null

        // Secular J2 perturbations for node & perigee precession
        val j2Factor = J2 * (EARTH_RADIUS_KM / p) * (EARTH_RADIUS_KM / p)
        val raanRate = -1.5 * nRadSec * j2Factor * cos(inc)
        val argpRate = 0.75 * nRadSec * j2Factor * (5.0 * cos(inc) * cos(inc) - 1.0)

        val raan = Math.toRadians(el.raanDeg) + raanRate * dtSec
        val argp = Math.toRadians(el.argPerigeeDeg) + argpRate * dtSec
        val meanAnom = (Math.toRadians(el.meanAnomalyDeg) + nRadSec * dtSec) % (2.0 * PI)

        var eccAnom = meanAnom + e * sin(meanAnom)
        repeat(4) {
            eccAnom -= (eccAnom - e * sin(eccAnom) - meanAnom) / (1.0 - e * cos(eccAnom))
        }

        val cosE = cos(eccAnom)
        val sinE = sin(eccAnom)
        val r = a * (1.0 - e * cosE)
        val trueAnom = atan2(sqrt((1.0 - e * e).coerceAtLeast(0.0)) * sinE, cosE - e)
        val u = argp + trueAnom

        val cosO = cos(raan)
        val sinO = sin(raan)
        val cosU = cos(u)
        val sinU = sin(u)
        val cosI = cos(inc)
        val sinI = sin(inc)

        val xEci = r * (cosO * cosU - sinO * sinU * cosI)
        val yEci = r * (sinO * cosU + cosO * sinU * cosI)
        val zEci = r * (sinU * sinI)

        val cosG = cos(gmstRad)
        val sinG = sin(gmstRad)
        val xEcef = cosG * xEci + sinG * yEci
        val yEcef = -sinG * xEci + cosG * yEci
        val zEcef = zEci

        val altKm = (r - EARTH_RADIUS_KM).coerceAtLeast(0.0)
        return EcefPosition(xEcef, yEcef, zEcef, altKm)
    }

    private fun geodeticToEcef(latDeg: Double, lonDeg: Double, altKm: Double): Triple<Double, Double, Double> {
        val lat = Math.toRadians(latDeg)
        val lon = Math.toRadians(lonDeg)
        val r = EARTH_RADIUS_KM + altKm
        return Triple(
            r * cos(lat) * cos(lon),
            r * cos(lat) * sin(lon),
            r * sin(lat)
        )
    }

    private fun ecefToTopocentric(
        satX: Double,
        satY: Double,
        satZ: Double,
        obsLatDeg: Double,
        obsLonDeg: Double
    ): Pair<Double, Double> {
        val lat = Math.toRadians(obsLatDeg)
        val lon = Math.toRadians(obsLonDeg)
        val obsX = EARTH_RADIUS_KM * cos(lat) * cos(lon)
        val obsY = EARTH_RADIUS_KM * cos(lat) * sin(lon)
        val obsZ = EARTH_RADIUS_KM * sin(lat)

        val dx = satX - obsX
        val dy = satY - obsY
        val dz = satZ - obsZ

        val east = -sin(lon) * dx + cos(lon) * dy
        val north = -sin(lat) * cos(lon) * dx - sin(lat) * sin(lon) * dy + cos(lat) * dz
        val up = cos(lat) * cos(lon) * dx + cos(lat) * sin(lon) * dy + sin(lat) * dz

        val horiz = sqrt(east * east + north * north)
        val elevDeg = Math.toDegrees(atan2(up, horiz))
        val azDeg = (Math.toDegrees(atan2(east, north)) + 360.0) % 360.0
        return azDeg to elevDeg
    }

    private fun formatSatName(raw: String): String {
        val clean = raw.trim()
        return when {
            clean.contains("CSS (TIANHE)", ignoreCase = true) -> "Tiangong"
            clean.contains("HST", ignoreCase = true) -> "Hubble"
            clean.length > 14 -> clean.take(14).trim()
            else -> clean.replaceFirstChar { it.titlecase(Locale.US) }
        }
    }
}
