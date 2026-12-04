package com.example.skylight.data

import com.example.skylight.model.RadioAircraft
import com.example.skylight.model.RadioDebugSnapshot
import com.example.skylight.util.RadarProjection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.roundToInt

sealed interface RadioFetchResult {
    data class Success(val snapshot: RadioDebugSnapshot) : RadioFetchResult
    data class Error(val message: String, val statusCode: Int? = null) : RadioFetchResult
}

class RadioDebugClient {
    private val userAgent = "skylight-android-control/14.0"

    companion object {
        const val DEFAULT_RADIO_URL = "http://skylight.local:8080/data/aircraft.json"
        private const val MAX_RESPONSE_CHARS = 1_500_000
        private const val MAX_RETAINED_RAW_JSON_CHARS = 48_000

        private fun readBoundedText(reader: BufferedReader, maxChars: Int = MAX_RESPONSE_CHARS): String {
            val sb = StringBuilder(8192)
            val buffer = CharArray(4096)
            var total = 0
            while (true) {
                val read = reader.read(buffer)
                if (read <= 0) break
                val allowed = (maxChars - total).coerceAtMost(read)
                if (allowed > 0) {
                    sb.append(buffer, 0, allowed)
                    total += allowed
                }
                if (total >= maxChars) break
            }
            return sb.toString()
        }

        fun deriveRadioUrl(piUrl: String): String {
            val trimmed = piUrl.trim()
            if (trimmed.isBlank()) {
                return DEFAULT_RADIO_URL
            }
            return try {
                val withScheme = if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                    "http://$trimmed"
                } else {
                    trimmed
                }
                val uri = java.net.URI(withScheme)
                val scheme = uri.scheme ?: "http"
                val host = uri.host ?: trimmed.substringAfter("://").substringBefore(":").substringBefore("/")
                if (host.isNotBlank()) {
                    "$scheme://$host:8080/data/aircraft.json"
                } else {
                    DEFAULT_RADIO_URL
                }
            } catch (_: Exception) {
                val host = trimmed.substringAfter("://").substringBefore(":").substringBefore("/")
                if (host.isNotBlank()) {
                    "http://$host:8080/data/aircraft.json"
                } else {
                    DEFAULT_RADIO_URL
                }
            }
        }

        /**
         * Formats an ADS-B aggregator URL template using observer coordinates and radius in nautical miles.
         * Public APIs (adsb.fi, adsb.lol, airplanes.live) accept distance in nautical miles.
         */
        fun formatApiUrl(template: String, lat: Double, lon: Double, distMiles: Double): String {
            val distNm = RadarProjection.milesToNauticalMiles(distMiles).roundToInt().coerceIn(5, 250)
            return template
                .replace("{lat}", "%.4f".format(Locale.US, lat))
                .replace("{lon}", "%.4f".format(Locale.US, lon))
                .replace("{r}", distNm.toString())
                .replace("{dist}", distNm.toString())
        }
    }

    suspend fun fetchAircraft(
        endpointUrl: String,
        fallbackUrls: List<String> = emptyList(),
        includeRawJson: Boolean = true
    ): RadioFetchResult = withContext(Dispatchers.IO) {
        val targets = buildList {
            val primary = endpointUrl.trim().ifBlank { DEFAULT_RADIO_URL }
            add(primary)
            fallbackUrls.forEach { fb ->
                val trimmed = fb.trim()
                if (trimmed.isNotBlank() && !contains(trimmed)) {
                    add(trimmed)
                }
            }
        }

        var lastError = "No valid endpoints"
        var lastCode: Int? = null

        for (target in targets) {
            if (target.startsWith("file:", ignoreCase = true)) {
                lastError = "Local file:// paths are read on the Pi — use the Skylight Pi (/api/aircraft) preset instead."
                continue
            }
            val fullUrl = if (!target.startsWith("http://") && !target.startsWith("https://")) {
                "http://$target"
            } else {
                target
            }

            var conn: HttpURLConnection? = null
            try {
                val url = URL(fullUrl)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3000
                    readTimeout = 3000
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty("Accept-Encoding", "gzip")
                }

                val code = conn.responseCode
                if (code in 200..299) {
                    val stream = if ("gzip".equals(conn.contentEncoding, ignoreCase = true)) {
                        GZIPInputStream(conn.inputStream)
                    } else {
                        conn.inputStream
                    }
                    val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use {
                        readBoundedText(it)
                    }
                    val snapshot = parseSnapshot(body, fullUrl, includeRawJson)
                    return@withContext RadioFetchResult.Success(snapshot)
                } else {
                    lastCode = code
                    lastError = "HTTP $code: ${conn.responseMessage ?: "Error"}"
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: e.javaClass.simpleName
            } finally {
                conn?.disconnect()
            }
        }

        RadioFetchResult.Error(message = lastError, statusCode = lastCode)
    }

    private fun optSafeString(item: JSONObject, vararg keys: String): String? {
        for (key in keys) {
            if (item.has(key) && !item.isNull(key)) {
                val str = item.optString(key, "").trim()
                if (str.isNotBlank() && !str.equals("null", ignoreCase = true)) {
                    return str
                }
            }
        }
        return null
    }

    private fun optSafeInt(item: JSONObject, vararg keys: String): Int? {
        for (key in keys) {
            if (item.has(key) && !item.isNull(key)) {
                val value = when (val raw = item.get(key)) {
                    is Number -> raw.toDouble().takeIf { it.isFinite() }?.roundToInt()
                    is String -> raw.trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToInt()
                    else -> null
                }
                if (value != null) return value
            }
        }
        return null
    }

    private fun optSafeLong(item: JSONObject, vararg keys: String): Long? {
        for (key in keys) {
            if (item.has(key) && !item.isNull(key)) {
                val value = when (val raw = item.get(key)) {
                    is Number -> raw.toLong()
                    is String -> raw.trim().toLongOrNull()
                    else -> null
                }
                if (value != null) return value
            }
        }
        return null
    }

    private fun optSafeDouble(item: JSONObject, vararg keys: String): Double? {
        for (key in keys) {
            if (item.has(key) && !item.isNull(key)) {
                val value = when (val raw = item.get(key)) {
                    is Number -> raw.toDouble().takeIf { it.isFinite() }
                    is String -> raw.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                    else -> null
                }
                if (value != null) return value
            }
        }
        return null
    }

    fun parseSnapshot(
        rawJson: String,
        sourceUrl: String = DEFAULT_RADIO_URL,
        includeRawJson: Boolean = true
    ): RadioDebugSnapshot {
        val obj = JSONObject(rawJson)
        val rawNow = optSafeDouble(obj, "now")
        val now = when {
            rawNow == null -> System.currentTimeMillis() / 1000.0
            rawNow > 1e11 -> rawNow / 1000.0
            else -> rawNow
        }
        val messages = optSafeLong(obj, "messages") ?: 0L
        val arr = obj.optJSONArray("aircraft") ?: obj.optJSONArray("ac")
        val aircraftList = ArrayList<RadioAircraft>(arr?.length() ?: 0)

        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val hex = optSafeString(item, "hex", "icao") ?: continue
                val flight = optSafeString(item, "flight", "callsign", "r")
                val rawAltBaroStr = optSafeString(item, "alt_baro", "altBaro", "altitude")
                val isOnGround = rawAltBaroStr.equals("ground", ignoreCase = true) ||
                    item.optBoolean("onGround", false)
                val altBaro = optSafeInt(item, "alt_baro", "altBaro", "altitude")
                val altGeom = optSafeInt(item, "alt_geom", "altGeom")
                val gs = optSafeDouble(item, "gs", "speed")
                val track = optSafeDouble(item, "track", "heading")
                val baroRate = optSafeInt(item, "baro_rate", "baroRate")
                val squawk = optSafeString(item, "squawk")
                val emergency = optSafeString(item, "emergency")
                val category = optSafeString(item, "category")
                val lat = optSafeDouble(item, "lat")?.takeIf { it in -90.0..90.0 }
                val lon = optSafeDouble(item, "lon")?.takeIf { it in -180.0..180.0 }
                val nic = optSafeInt(item, "nic")
                val rc = optSafeInt(item, "rc")
                val seenPos = optSafeDouble(item, "seen_pos", "seenPos")
                val version = optSafeInt(item, "version")
                val nacP = optSafeInt(item, "nac_p")
                val msgCount = optSafeLong(item, "messages")
                val seen = optSafeDouble(item, "seen")
                val rssi = optSafeDouble(item, "rssi")

                val registration = optSafeString(item, "reg", "registration", "r")
                val aircraftType = optSafeString(item, "typeName", "t", "typeCode", "type", "aircraftType", "model")
                val airlineName = optSafeString(item, "airline", "airlineName", "operator", "ownOp")
                val routeObj = item.optJSONObject("route")
                val destObj = item.optJSONObject("destination") ?: routeObj?.optJSONObject("destination")
                val origObj = item.optJSONObject("origin") ?: routeObj?.optJSONObject("origin")

                val originCode = optSafeString(item, "originCode", "originIata", "origin")
                    ?: origObj?.let { optSafeString(it, "iata", "icao", "code") }
                val originName = optSafeString(item, "originName", "originCity")
                    ?: origObj?.let { optSafeString(it, "city", "name") }
                val destCode = optSafeString(item, "destCode", "destIata", "destination")
                    ?: destObj?.let { optSafeString(it, "iata", "icao", "code") }
                val destName = optSafeString(item, "destName", "destCity")
                    ?: destObj?.let { optSafeString(it, "city", "name") }
                val destLat = (optSafeDouble(item, "destLat")
                    ?: destObj?.let { optSafeDouble(it, "lat") })?.takeIf { it in -90.0..90.0 }
                val destLon = (optSafeDouble(item, "destLon")
                    ?: destObj?.let { optSafeDouble(it, "lon") })?.takeIf { it in -180.0..180.0 }
                val destDistanceNm = optSafeDouble(item, "destDistanceNm", "destDistNm")
                    ?: destObj?.let { optSafeDouble(it, "distanceNm") }
                val destLocalTime = optSafeString(item, "destLocalTime")
                    ?: destObj?.let { optSafeString(it, "localTime") }

                aircraftList.add(
                    RadioAircraft(
                        hex = hex,
                        flight = flight,
                        altBaro = altBaro,
                        altGeom = altGeom,
                        groundSpeedKt = gs,
                        trackDeg = track,
                        baroRateFpm = baroRate,
                        squawk = squawk,
                        emergency = emergency,
                        category = category,
                        lat = lat,
                        lon = lon,
                        nic = nic,
                        rcMeters = rc,
                        seenPosSec = seenPos,
                        version = version,
                        nacP = nacP,
                        messages = msgCount,
                        seenSec = seen,
                        rssiDb = rssi,
                        isOnGround = isOnGround,
                        registration = registration,
                        aircraftType = aircraftType,
                        airlineName = airlineName,
                        originCode = originCode,
                        originName = originName,
                        destCode = destCode,
                        destName = destName,
                        destLat = destLat,
                        destLon = destLon,
                        destDistanceNm = destDistanceNm,
                        destLocalTime = destLocalTime
                    )
                )
            }
        }

        val retainedJson = when {
            !includeRawJson -> ""
            rawJson.length > MAX_RETAINED_RAW_JSON_CHARS ->
                rawJson.substring(0, MAX_RETAINED_RAW_JSON_CHARS) +
                    "\n… [truncated preview to ${MAX_RETAINED_RAW_JSON_CHARS} chars of ${rawJson.length} total]"
            else -> rawJson
        }

        return RadioDebugSnapshot(
            now = now,
            totalMessages = messages,
            aircraft = aircraftList,
            rawJson = retainedJson,
            fetchTimestampMillis = System.currentTimeMillis(),
            sourceUrl = sourceUrl
        )
    }
}
