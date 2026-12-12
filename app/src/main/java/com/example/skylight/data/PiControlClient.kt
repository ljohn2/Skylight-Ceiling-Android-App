package com.example.skylight.data

import com.example.skylight.model.Airport
import com.example.skylight.model.AirportsCatalog
import com.example.skylight.model.AltitudeUnit
import com.example.skylight.model.ConfigFeatureKeys
import com.example.skylight.model.ConstellationsCatalog
import com.example.skylight.model.DataSourceType
import com.example.skylight.model.DistanceUnit
import com.example.skylight.model.LabelDensity
import com.example.skylight.model.LocationDisplay
import com.example.skylight.model.LocationProfile
import com.example.skylight.model.NameDisplay
import com.example.skylight.model.Palette
import com.example.skylight.model.PiSourceStatus
import com.example.skylight.model.ProjectionMode
import com.example.skylight.model.Runway
import com.example.skylight.model.ServerCapabilities
import com.example.skylight.model.ShowFields
import com.example.skylight.model.SkylightConfig
import com.example.skylight.model.SpeedUnit
import com.example.skylight.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GeocodeResult(
    val name: String,
    val lat: Double,
    val lon: Double
)

data class ConfigFetchResult(
    val config: SkylightConfig,
    val capabilities: ServerCapabilities
)

class PiControlClient {
    private val userAgent = "skylight-android-control/14.0"

    fun normalizeBaseUrl(rawUrl: String): String {
        val fallback = rawUrl.trim().ifBlank { DEFAULT_PI_URL }
        val withoutPath = fallback
            .removeSuffix("/")
            .removeSuffix("/control")
            .removeSuffix("/")
        return if (withoutPath.startsWith("http://") || withoutPath.startsWith("https://")) {
            withoutPath
        } else {
            "http://$withoutPath"
        }
    }

    suspend fun fetchConfigWithCapabilities(piBaseUrl: String): ConfigFetchResult? =
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(piBaseUrl)
            try {
                val json = getJsonObject("$base/api/config") ?: return@withContext null
                ConfigFetchResult(
                    config = parseConfigJson(json, SkylightConfig()),
                    capabilities = extractCapabilities(json)
                )
            } catch (_: Exception) {
                null
            }
        }

    suspend fun fetchConfig(piBaseUrl: String): SkylightConfig? =
        fetchConfigWithCapabilities(piBaseUrl)?.config

    suspend fun patchConfigDiff(
        piBaseUrl: String,
        previous: SkylightConfig,
        current: SkylightConfig,
        capabilities: ServerCapabilities
    ): ConfigFetchResult? = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(piBaseUrl)
        try {
            val payload = diffConfigToJson(previous, current, capabilities)
            if (payload.length() == 0) {
                return@withContext ConfigFetchResult(current, capabilities)
            }
            val response = postJsonObject("$base/api/config", payload) ?: return@withContext null
            ConfigFetchResult(
                config = parseConfigJson(response, current),
                capabilities = extractCapabilities(response)
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun patchConfig(
        piBaseUrl: String,
        config: SkylightConfig,
        capabilities: ServerCapabilities? = null
    ): SkylightConfig? =
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(piBaseUrl)
            try {
                val payload = configToJson(config, capabilities)
                val response = postJsonObject("$base/api/config", payload) ?: return@withContext null
                parseConfigJson(response, config)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun resetConfigWithCapabilities(piBaseUrl: String): ConfigFetchResult? =
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(piBaseUrl)
            try {
                val response = postJsonObject("$base/api/config/reset", JSONObject()) ?: return@withContext null
                ConfigFetchResult(
                    config = parseConfigJson(response, SkylightConfig()),
                    capabilities = extractCapabilities(response)
                )
            } catch (_: Exception) {
                null
            }
        }

    suspend fun resetConfigOnPi(piBaseUrl: String): SkylightConfig? =
        resetConfigWithCapabilities(piBaseUrl)?.config

    suspend fun fetchStatus(piBaseUrl: String): PiSourceStatus? = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(piBaseUrl)
        try {
            val json = getJsonObject("$base/api/status") ?: return@withContext null
            parseStatusJson(json)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setSource(piBaseUrl: String, source: DataSourceType): PiSourceStatus? =
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(piBaseUrl)
            try {
                val body = JSONObject().put("source", source.wireValue)
                val json = postJsonObject("$base/api/source", body) ?: return@withContext null
                parseStatusJson(json)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun fetchTrafficCentroid(piBaseUrl: String): Pair<Double, Double>? =
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(piBaseUrl)
            try {
                val json = getJsonObject("$base/api/aircraft") ?: return@withContext null
                val arr = json.optJSONArray("aircraft") ?: return@withContext null
                var sumLat = 0.0
                var sumLon = 0.0
                var count = 0
                for (i in 0 until arr.length()) {
                    val ac = arr.optJSONObject(i) ?: continue
                    if (ac.has("lat") && ac.has("lon")) {
                        val lat = ac.optDouble("lat", Double.NaN)
                        val lon = ac.optDouble("lon", Double.NaN)
                        if (!lat.isNaN() && !lon.isNaN()) {
                            sumLat += lat
                            sumLon += lon
                            count++
                        }
                    }
                }
                if (count > 0) (sumLat / count) to (sumLon / count) else null
            } catch (_: Exception) {
                null
            }
        }

    suspend fun geocodeLocation(piBaseUrl: String, query: String): GeocodeResult? =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext null

            // 1. Direct lat,lon literal check
            val parts = trimmed.split(",")
            if (parts.size == 2) {
                val lat = parts[0].trim().toDoubleOrNull()
                val lon = parts[1].trim().toDoubleOrNull()
                if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    return@withContext GeocodeResult("%.4f, %.4f".format(lat, lon), lat, lon)
                }
            }

            // 2. Try the Raspberry Pi server's /api/geocode endpoint first
            val base = normalizeBaseUrl(piBaseUrl)
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            try {
                val json = getJsonObject("$base/api/geocode?q=$encoded")
                if (json != null && json.has("lat") && json.has("lon")) {
                    return@withContext GeocodeResult(
                        name = json.optString("name", trimmed),
                        lat = json.getDouble("lat"),
                        lon = json.getDouble("lon")
                    )
                }
            } catch (_: Exception) {
                // Fall back to local airport catalog or Nominatim
            }

            // 3. Built-in airport catalog
            AirportsCatalog.findByCode(trimmed)?.let { ap ->
                return@withContext GeocodeResult("${ap.fullName} (${ap.name})", ap.lat, ap.lon)
            }

            // 4. Direct OpenStreetMap Nominatim lookup
            var conn: HttpURLConnection? = null
            try {
                val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 3500
                    setRequestProperty("User-Agent", userAgent)
                }
                if (conn.responseCode in 200..299) {
                    val raw = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(raw)
                    if (arr.length() > 0) {
                        val hit = arr.getJSONObject(0)
                        val name = hit.optString("display_name", trimmed).split(",").take(2).joinToString(",")
                        val lat = hit.getString("lat").toDoubleOrNull()
                        val lon = hit.getString("lon").toDoubleOrNull()
                        if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                            return@withContext GeocodeResult(
                                name = name,
                                lat = lat,
                                lon = lon
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Ignore
            } finally {
                conn?.disconnect()
            }
            null
        }

    suspend fun lookupAirportRunways(piBaseUrl: String, code: String): Airport? =
        withContext(Dispatchers.IO) {
            val trimmed = code.trim().uppercase()
            if (trimmed.isEmpty()) return@withContext null

            val base = normalizeBaseUrl(piBaseUrl)
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            try {
                val json = getJsonObject("$base/api/airport?code=$encoded")
                if (json != null && json.has("icao")) {
                    return@withContext parseAirportJson(json)
                }
            } catch (_: Exception) {
                // Fall back to built-in catalog
            }

            AirportsCatalog.findByCode(trimmed)
        }

    private fun getJsonObject(urlString: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } finally {
            conn?.disconnect()
        }
    }

    private fun postJsonObject(urlString: String, body: JSONObject): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { os ->
                os.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        const val DEFAULT_PI_URL = "http://skylight.local:3000"
        val PI_URL_PRESETS = listOf(
            "http://skylight.local:3000"
        )

        fun validatedAddress(input: String): String? {
            val raw = input.trim()
            val address = if ("://" in raw) raw else "http://$raw"
            val uri = runCatching { java.net.URI(address) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return null
            if (uri.host.isNullOrBlank() || uri.rawAuthority.endsWith(":") ||
                uri.userInfo != null || uri.query != null || uri.fragment != null ||
                (uri.port != -1 && uri.port !in 1..65535)) return null
            return scheme + address.substringAfter(uri.scheme).trimEnd('/')
        }

        fun isExcludedUrl(url: String): Boolean {
            val clean = url.trim().lowercase().removeSuffix("/")
            return clean == "http://skylight.local" ||
                   clean == "https://skylight.local" ||
                   clean == "skylight.local" ||
                   clean.contains("raspberrypi.local")
        }

        fun extractHost(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return "skylight.local"
            return try {
                val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    trimmed
                } else {
                    "http://$trimmed"
                }
                java.net.URI(withScheme).host?.takeIf { it.isNotBlank() } ?: "skylight.local"
            } catch (_: Exception) {
                trimmed.substringAfter("://").substringBefore(":").substringBefore("/").ifBlank { "skylight.local" }
            }
        }

        fun parseStatusJson(json: JSONObject): PiSourceStatus {
            return PiSourceStatus(
                source = DataSourceType.fromWire(json.optString("source", "radio")),
                ok = json.optBoolean("ok", true),
                count = json.optInt("count", 0),
                positionedCount = json.optInt("positionedCount", json.optInt("count", 0)),
                message = json.optString("message", "").ifEmpty { null }
            )
        }

        fun parseAirportJson(json: JSONObject): Airport {
            val runwaysArr = json.optJSONArray("runways") ?: JSONArray()
            val runways = mutableListOf<Runway>()
            for (i in 0 until runwaysArr.length()) {
                val r = runwaysArr.optJSONObject(i) ?: continue
                val le = r.optJSONArray("le")
                val he = r.optJSONArray("he")
                if (le != null && he != null && le.length() >= 2 && he.length() >= 2) {
                    runways.add(
                        Runway(
                            leIdent = r.optString("leIdent", ""),
                            heIdent = r.optString("heIdent", ""),
                            leLat = le.optDouble(0),
                            leLon = le.optDouble(1),
                            heLat = he.optDouble(0),
                            heLon = he.optDouble(1),
                            widthFt = r.optInt("widthFt", 200)
                        )
                    )
                }
            }
            return Airport(
                icao = json.optString("icao", "KSFO"),
                name = json.optString("name", "SFO"),
                fullName = json.optString("fullName", json.optString("name", "SFO")),
                lat = json.optDouble("lat", 37.6213),
                lon = json.optDouble("lon", -122.3790),
                runways = runways
            )
        }

        fun airportToJson(airport: Airport): JSONObject {
            val rwArr = JSONArray()
            airport.runways.forEach { r ->
                rwArr.put(
                    JSONObject()
                        .put("leIdent", r.leIdent)
                        .put("heIdent", r.heIdent)
                        .put("le", JSONArray().put(r.leLat).put(r.leLon))
                        .put("he", JSONArray().put(r.heLat).put(r.heLon))
                        .put("widthFt", r.widthFt)
                )
            }
            return JSONObject()
                .put("icao", airport.icao)
                .put("name", airport.name)
                .put("fullName", airport.fullName)
                .put("lat", airport.lat)
                .put("lon", airport.lon)
                .put("runways", rwArr)
        }

        fun extractCapabilities(json: JSONObject): ServerCapabilities {
            val keys = buildSet {
                val iter = json.keys()
                while (iter.hasNext()) {
                    add(iter.next())
                }
            }
            val hasTelemetry = ConfigFeatureKeys.TELEMETRY in keys
            val hasForkSliders = ConfigFeatureKeys.FORK_SLIDER_KEYS.any { it in keys }
            val radioUrlIsFile = json.optString("radioUrl", "").trim().startsWith("file:", ignoreCase = true)
            val supportsFileRadioUrl = radioUrlIsFile || (!hasTelemetry && hasForkSliders)
            return ServerCapabilities(
                hasSyncedWithServer = true,
                supportedConfigKeys = keys,
                supportsFileRadioUrl = supportsFileRadioUrl
            )
        }

        fun capabilitiesToJson(capabilities: ServerCapabilities): JSONObject {
            val keysArr = JSONArray()
            capabilities.supportedConfigKeys.forEach { keysArr.put(it) }
            return JSONObject()
                .put("hasSyncedWithServer", capabilities.hasSyncedWithServer)
                .put("supportedConfigKeys", keysArr)
                .put("supportsFileRadioUrl", capabilities.supportsFileRadioUrl)
        }

        fun parseCapabilitiesJson(json: JSONObject): ServerCapabilities {
            val keysArr = json.optJSONArray("supportedConfigKeys")
            val keys = buildSet {
                if (keysArr != null) {
                    for (i in 0 until keysArr.length()) {
                        val k = keysArr.optString(i).trim()
                        if (k.isNotEmpty()) add(k)
                    }
                }
            }
            return ServerCapabilities(
                hasSyncedWithServer = json.optBoolean("hasSyncedWithServer", false),
                supportedConfigKeys = keys,
                supportsFileRadioUrl = json.optBoolean("supportsFileRadioUrl", false)
            )
        }

        fun parseConfigJson(json: JSONObject, base: SkylightConfig): SkylightConfig {
            val paletteObj = json.optJSONObject("palette")
            val palette = if (paletteObj != null) {
                Palette(
                    bg = paletteObj.optString("bg", base.palette.bg),
                    glyph = paletteObj.optString("glyph", base.palette.glyph),
                    trail = paletteObj.optString("trail", base.palette.trail),
                    accent = paletteObj.optString("accent", base.palette.accent),
                    warn = paletteObj.optString("warn", base.palette.warn),
                    grid = paletteObj.optString("grid", base.palette.grid),
                    text = paletteObj.optString("text", base.palette.text)
                )
            } else {
                base.palette
            }

            val fieldsObj = json.optJSONObject("showFields")
            val showFields = if (fieldsObj != null) {
                ShowFields(
                    name = fieldsObj.optBoolean("name", base.showFields.name),
                    type = fieldsObj.optBoolean("type", base.showFields.type),
                    altitude = fieldsObj.optBoolean("altitude", base.showFields.altitude),
                    speed = fieldsObj.optBoolean("speed", base.showFields.speed),
                    verticalRate = fieldsObj.optBoolean("verticalRate", base.showFields.verticalRate),
                    destination = fieldsObj.optBoolean("destination", base.showFields.destination),
                    registration = fieldsObj.optBoolean("registration", base.showFields.registration)
                )
            } else {
                base.showFields
            }

            val profilesArr = json.optJSONArray("locationProfiles")
            val profiles = if (profilesArr != null) {
                buildList {
                    for (i in 0 until profilesArr.length()) {
                        val p = profilesArr.optJSONObject(i) ?: continue
                        val apObj = p.optJSONObject("airport")
                        add(
                            LocationProfile(
                                id = p.optString("id", "p_$i"),
                                name = p.optString("name", "Saved Place"),
                                lat = p.optDouble("lat", base.centerLat),
                                lon = p.optDouble("lon", base.centerLon),
                                radiusMiles = p.optDouble("radiusMiles", base.radiusMiles),
                                airport = apObj?.let { parseAirportJson(it) },
                                showAirport = p.optBoolean("showAirport", true)
                            )
                        )
                    }
                }
            } else {
                base.locationProfiles
            }

            val constObj = json.optJSONObject("constellations")
            val constellations = if (constObj != null) {
                val map = ConstellationsCatalog.defaultMap().toMutableMap()
                for (c in ConstellationsCatalog.ALL) {
                    if (constObj.has(c.id)) {
                        map[c.id] = constObj.optBoolean(c.id, true)
                    }
                }
                map
            } else {
                base.constellations
            }

            val airportObj = json.optJSONObject("airport")
            val airport = airportObj?.let { parseAirportJson(it) } ?: base.airport

            return base.copy(
                centerLat = json.optDouble("centerLat", base.centerLat),
                centerLon = json.optDouble("centerLon", base.centerLon),
                locationName = json.optString("locationName", base.locationName),
                radiusMiles = json.optDouble("radiusMiles", base.radiusMiles),
                locationProfiles = profiles,
                radioUrl = json.optString("radioUrl", base.radioUrl),
                apiUrl = json.optString("apiUrl", base.apiUrl),
                telemetry = json.optBoolean("telemetry", base.telemetry),
                rotationDeg = json.optDouble("rotationDeg", base.rotationDeg.toDouble()).toFloat(),
                mirrorX = json.optBoolean("mirrorX", base.mirrorX),
                mirrorY = json.optBoolean("mirrorY", base.mirrorY),
                labelRotationDeg = json.optDouble("labelRotationDeg", base.labelRotationDeg.toDouble()).toFloat(),
                projectionMode = ProjectionMode.fromWire(json.optString("projectionMode", base.projectionMode.wireValue)),
                minAltitudeFt = json.optInt("minAltitudeFt", base.minAltitudeFt),
                maxAltitudeFt = json.optInt("maxAltitudeFt", base.maxAltitudeFt),
                hideOnGround = json.optBoolean("hideOnGround", base.hideOnGround),
                interpolate = json.optBoolean("interpolate", base.interpolate),
                maxExtrapolationSec = json.optInt("maxExtrapolationSec", base.maxExtrapolationSec),
                staleSec = json.optInt("staleSec", base.staleSec),
                smoothing = json.optDouble("smoothing", base.smoothing.toDouble()).toFloat(),
                maxFps = json.optInt("maxFps", base.maxFps),
                theme = ThemeMode.fromWire(json.optString("theme", base.theme.wireValue)),
                palette = palette,
                glyphSizePx = json.optInt("glyphSizePx", base.glyphSizePx),
                altitudeColor = json.optBoolean("altitudeColor", base.altitudeColor),
                trailSeconds = json.optInt("trailSeconds", base.trailSeconds),
                brightness = json.optDouble("brightness", base.brightness.toDouble()).toFloat(),
                labelDensity = LabelDensity.fromWire(json.optString("labelDensity", base.labelDensity.wireValue)),
                nearestN = json.optInt("nearestN", base.nearestN),
                aircraftLabelTitlePx = json.optInt(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX, base.aircraftLabelTitlePx),
                aircraftLabelSubPx = json.optInt(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX, base.aircraftLabelSubPx),
                skyLabelSizePx = json.optInt(ConfigFeatureKeys.SKY_LABEL_SIZE_PX, base.skyLabelSizePx),
                rangeRingLineWidth = json.optDouble(ConfigFeatureKeys.RANGE_RING_LINE_WIDTH, base.rangeRingLineWidth.toDouble()).toFloat(),
                rangeRingLabelSizePx = json.optInt(ConfigFeatureKeys.RANGE_RING_LABEL_SIZE_PX, base.rangeRingLabelSizePx),
                compassLabelSizePx = json.optInt(ConfigFeatureKeys.COMPASS_LABEL_SIZE_PX, base.compassLabelSizePx),
                airportLabelSizePx = json.optInt(ConfigFeatureKeys.AIRPORT_LABEL_SIZE_PX, base.airportLabelSizePx),
                runwaySizeScale = json.optDouble(ConfigFeatureKeys.RUNWAY_SIZE_SCALE, base.runwaySizeScale.toDouble()).toFloat(),
                hudTextSizePx = json.optInt(ConfigFeatureKeys.HUD_TEXT_SIZE_PX, base.hudTextSizePx),
                focusTextSizePx = json.optInt(ConfigFeatureKeys.FOCUS_TEXT_SIZE_PX, base.focusTextSizePx),
                showFields = showFields,
                nameDisplay = NameDisplay.fromWire(json.optString("nameDisplay", base.nameDisplay.wireValue)),
                locationDisplay = LocationDisplay.fromWire(json.optString("locationDisplay", base.locationDisplay.wireValue)),
                speedUnit = SpeedUnit.fromWire(json.optString("speedUnit", base.speedUnit.wireValue)),
                altitudeUnit = AltitudeUnit.fromWire(json.optString("altitudeUnit", base.altitudeUnit.wireValue)),
                distanceUnit = DistanceUnit.fromWire(json.optString("distanceUnit", base.distanceUnit.wireValue)),
                rangeRings = json.optBoolean("rangeRings", base.rangeRings),
                compass = json.optBoolean("compass", base.compass),
                highlightEmergency = json.optBoolean("highlightEmergency", base.highlightEmergency),
                showAirport = json.optBoolean("showAirport", base.showAirport),
                airport = airport,
                showHud = json.optBoolean("showHud", base.showHud),
                planetariumMode = json.optBoolean("planetariumMode", base.planetariumMode),
                showStars = json.optBoolean("showStars", base.showStars),
                showSun = json.optBoolean("showSun", base.showSun),
                showMoon = json.optBoolean("showMoon", base.showMoon),
                showSatellites = json.optBoolean("showSatellites", base.showSatellites),
                satelliteLabels = json.optBoolean("satelliteLabels", base.satelliteLabels),
                showPlanets = json.optBoolean("showPlanets", base.showPlanets),
                showSkyEvents = json.optBoolean("showSkyEvents", base.showSkyEvents),
                constellations = constellations,
                starMagLimit = json.optDouble("starMagLimit", base.starMagLimit.toDouble()).toFloat(),
                starLabelMagLimit = json.optDouble("starLabelMagLimit", base.starLabelMagLimit.toDouble()).toFloat(),
                starSizeScale = json.optDouble(ConfigFeatureKeys.STAR_SIZE_SCALE, base.starSizeScale.toDouble()).toFloat(),
                constellationLineWidth = json.optDouble(ConfigFeatureKeys.CONSTELLATION_LINE_WIDTH, base.constellationLineWidth.toDouble()).toFloat(),
                planetSizeScale = json.optDouble(ConfigFeatureKeys.PLANET_SIZE_SCALE, base.planetSizeScale.toDouble()).toFloat(),
                skyTimeOffsetMin = json.optInt("skyTimeOffsetMin", base.skyTimeOffsetMin),
                showDestArc = json.optBoolean("showDestArc", base.showDestArc),
                showRouteDetail = json.optBoolean("showRouteDetail", base.showRouteDetail)
            )
        }

        private fun paletteToJson(palette: Palette): JSONObject = JSONObject()
            .put("bg", palette.bg)
            .put("glyph", palette.glyph)
            .put("trail", palette.trail)
            .put("accent", palette.accent)
            .put("warn", palette.warn)
            .put("grid", palette.grid)
            .put("text", palette.text)

        private fun showFieldsToJson(showFields: ShowFields): JSONObject = JSONObject()
            .put("name", showFields.name)
            .put("type", showFields.type)
            .put("altitude", showFields.altitude)
            .put("speed", showFields.speed)
            .put("verticalRate", showFields.verticalRate)
            .put("destination", showFields.destination)
            .put("registration", showFields.registration)

        private fun profilesToJson(profiles: List<LocationProfile>): JSONArray {
            val profilesArr = JSONArray()
            profiles.forEach { p ->
                val pObj = JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("lat", p.lat)
                    .put("lon", p.lon)
                    .put("radiusMiles", p.radiusMiles)
                    .put("showAirport", p.showAirport)
                if (p.airport != null) {
                    pObj.put("airport", airportToJson(p.airport))
                }
                profilesArr.put(pObj)
            }
            return profilesArr
        }

        fun diffConfigToJson(
            previous: SkylightConfig,
            current: SkylightConfig,
            capabilities: ServerCapabilities
        ): JSONObject {
            val patch = JSONObject()
            if (current.centerLat != previous.centerLat) patch.put("centerLat", current.centerLat)
            if (current.centerLon != previous.centerLon) patch.put("centerLon", current.centerLon)
            if (current.locationName != previous.locationName) patch.put("locationName", current.locationName)
            if (current.radiusMiles != previous.radiusMiles) patch.put("radiusMiles", current.radiusMiles)
            if (current.locationProfiles != previous.locationProfiles) {
                patch.put("locationProfiles", profilesToJson(current.locationProfiles))
            }
            if (current.radioUrl != previous.radioUrl) patch.put("radioUrl", current.radioUrl)
            if (current.apiUrl != previous.apiUrl) patch.put("apiUrl", current.apiUrl)
            if (capabilities.supportsTelemetry && current.telemetry != previous.telemetry) {
                patch.put(ConfigFeatureKeys.TELEMETRY, current.telemetry)
            }
            if (current.rotationDeg != previous.rotationDeg) patch.put("rotationDeg", current.rotationDeg.toDouble())
            if (current.mirrorX != previous.mirrorX) patch.put("mirrorX", current.mirrorX)
            if (current.mirrorY != previous.mirrorY) patch.put("mirrorY", current.mirrorY)
            if (current.labelRotationDeg != previous.labelRotationDeg) {
                patch.put("labelRotationDeg", current.labelRotationDeg.toDouble())
            }
            if (current.projectionMode != previous.projectionMode) {
                patch.put("projectionMode", current.projectionMode.wireValue)
            }
            if (current.minAltitudeFt != previous.minAltitudeFt) patch.put("minAltitudeFt", current.minAltitudeFt)
            if (current.maxAltitudeFt != previous.maxAltitudeFt) patch.put("maxAltitudeFt", current.maxAltitudeFt)
            if (current.hideOnGround != previous.hideOnGround) patch.put("hideOnGround", current.hideOnGround)
            if (current.interpolate != previous.interpolate) patch.put("interpolate", current.interpolate)
            if (current.maxExtrapolationSec != previous.maxExtrapolationSec) {
                patch.put("maxExtrapolationSec", current.maxExtrapolationSec)
            }
            if (current.staleSec != previous.staleSec) patch.put("staleSec", current.staleSec)
            if (current.smoothing != previous.smoothing) patch.put("smoothing", current.smoothing.toDouble())
            if (current.maxFps != previous.maxFps) patch.put("maxFps", current.maxFps)
            if (current.theme != previous.theme) patch.put("theme", current.theme.wireValue)
            if (current.palette != previous.palette) patch.put("palette", paletteToJson(current.palette))
            if (current.glyphSizePx != previous.glyphSizePx) patch.put("glyphSizePx", current.glyphSizePx)
            if (current.altitudeColor != previous.altitudeColor) patch.put("altitudeColor", current.altitudeColor)
            if (current.trailSeconds != previous.trailSeconds) patch.put("trailSeconds", current.trailSeconds)
            if (current.brightness != previous.brightness) patch.put("brightness", current.brightness.toDouble())
            if (current.labelDensity != previous.labelDensity) {
                patch.put("labelDensity", current.labelDensity.wireValue)
            }
            if (current.nearestN != previous.nearestN) patch.put("nearestN", current.nearestN)
            if (capabilities.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX) &&
                current.aircraftLabelTitlePx != previous.aircraftLabelTitlePx
            ) {
                patch.put(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX, current.aircraftLabelTitlePx)
            }
            if (capabilities.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX) &&
                current.aircraftLabelSubPx != previous.aircraftLabelSubPx
            ) {
                patch.put(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX, current.aircraftLabelSubPx)
            }
            if (capabilities.supports(ConfigFeatureKeys.SKY_LABEL_SIZE_PX) &&
                current.skyLabelSizePx != previous.skyLabelSizePx
            ) {
                patch.put(ConfigFeatureKeys.SKY_LABEL_SIZE_PX, current.skyLabelSizePx)
            }
            if (capabilities.supports(ConfigFeatureKeys.RANGE_RING_LINE_WIDTH) &&
                current.rangeRingLineWidth != previous.rangeRingLineWidth
            ) {
                patch.put(ConfigFeatureKeys.RANGE_RING_LINE_WIDTH, current.rangeRingLineWidth.toDouble())
            }
            if (capabilities.supports(ConfigFeatureKeys.RANGE_RING_LABEL_SIZE_PX) &&
                current.rangeRingLabelSizePx != previous.rangeRingLabelSizePx
            ) {
                patch.put(ConfigFeatureKeys.RANGE_RING_LABEL_SIZE_PX, current.rangeRingLabelSizePx)
            }
            if (capabilities.supports(ConfigFeatureKeys.COMPASS_LABEL_SIZE_PX) &&
                current.compassLabelSizePx != previous.compassLabelSizePx
            ) {
                patch.put(ConfigFeatureKeys.COMPASS_LABEL_SIZE_PX, current.compassLabelSizePx)
            }
            if (capabilities.supports(ConfigFeatureKeys.AIRPORT_LABEL_SIZE_PX) &&
                current.airportLabelSizePx != previous.airportLabelSizePx
            ) {
                patch.put(ConfigFeatureKeys.AIRPORT_LABEL_SIZE_PX, current.airportLabelSizePx)
            }
            if (capabilities.supports(ConfigFeatureKeys.RUNWAY_SIZE_SCALE) &&
                current.runwaySizeScale != previous.runwaySizeScale
            ) {
                patch.put(ConfigFeatureKeys.RUNWAY_SIZE_SCALE, current.runwaySizeScale.toDouble())
            }
            if (capabilities.supports(ConfigFeatureKeys.HUD_TEXT_SIZE_PX) &&
                current.hudTextSizePx != previous.hudTextSizePx
            ) {
                patch.put(ConfigFeatureKeys.HUD_TEXT_SIZE_PX, current.hudTextSizePx)
            }
            if (capabilities.supports(ConfigFeatureKeys.FOCUS_TEXT_SIZE_PX) &&
                current.focusTextSizePx != previous.focusTextSizePx
            ) {
                patch.put(ConfigFeatureKeys.FOCUS_TEXT_SIZE_PX, current.focusTextSizePx)
            }
            if (current.showFields != previous.showFields) patch.put("showFields", showFieldsToJson(current.showFields))
            if (current.nameDisplay != previous.nameDisplay) patch.put("nameDisplay", current.nameDisplay.wireValue)
            if (current.locationDisplay != previous.locationDisplay) {
                patch.put("locationDisplay", current.locationDisplay.wireValue)
            }
            if (current.speedUnit != previous.speedUnit) patch.put("speedUnit", current.speedUnit.wireValue)
            if (current.altitudeUnit != previous.altitudeUnit) patch.put("altitudeUnit", current.altitudeUnit.wireValue)
            if (current.distanceUnit != previous.distanceUnit) patch.put("distanceUnit", current.distanceUnit.wireValue)
            if (current.rangeRings != previous.rangeRings) patch.put("rangeRings", current.rangeRings)
            if (current.compass != previous.compass) patch.put("compass", current.compass)
            if (current.highlightEmergency != previous.highlightEmergency) {
                patch.put("highlightEmergency", current.highlightEmergency)
            }
            if (current.showAirport != previous.showAirport) patch.put("showAirport", current.showAirport)
            if (current.airport != previous.airport) patch.put("airport", airportToJson(current.airport))
            if (current.showHud != previous.showHud) patch.put("showHud", current.showHud)
            if (current.planetariumMode != previous.planetariumMode) {
                patch.put("planetariumMode", current.planetariumMode)
            }
            if (current.showStars != previous.showStars) patch.put("showStars", current.showStars)
            if (current.showSun != previous.showSun) patch.put("showSun", current.showSun)
            if (current.showMoon != previous.showMoon) patch.put("showMoon", current.showMoon)
            if (current.showSatellites != previous.showSatellites) patch.put("showSatellites", current.showSatellites)
            if (current.satelliteLabels != previous.satelliteLabels) {
                patch.put("satelliteLabels", current.satelliteLabels)
            }
            if (current.showPlanets != previous.showPlanets) patch.put("showPlanets", current.showPlanets)
            if (current.showSkyEvents != previous.showSkyEvents) patch.put("showSkyEvents", current.showSkyEvents)
            if (current.constellations != previous.constellations) {
                val constPatch = JSONObject()
                for ((k, v) in current.constellations) {
                    if (previous.constellations[k] != v) {
                        constPatch.put(k, v)
                    }
                }
                if (constPatch.length() > 0) {
                    patch.put("constellations", constPatch)
                }
            }
            if (current.starMagLimit != previous.starMagLimit) {
                patch.put("starMagLimit", current.starMagLimit.toDouble())
            }
            if (current.starLabelMagLimit != previous.starLabelMagLimit) {
                patch.put("starLabelMagLimit", current.starLabelMagLimit.toDouble())
            }
            if (capabilities.supports(ConfigFeatureKeys.STAR_SIZE_SCALE) &&
                current.starSizeScale != previous.starSizeScale
            ) {
                patch.put(ConfigFeatureKeys.STAR_SIZE_SCALE, current.starSizeScale.toDouble())
            }
            if (capabilities.supports(ConfigFeatureKeys.CONSTELLATION_LINE_WIDTH) &&
                current.constellationLineWidth != previous.constellationLineWidth
            ) {
                patch.put(ConfigFeatureKeys.CONSTELLATION_LINE_WIDTH, current.constellationLineWidth.toDouble())
            }
            if (capabilities.supports(ConfigFeatureKeys.PLANET_SIZE_SCALE) &&
                current.planetSizeScale != previous.planetSizeScale
            ) {
                patch.put(ConfigFeatureKeys.PLANET_SIZE_SCALE, current.planetSizeScale.toDouble())
            }
            if (current.skyTimeOffsetMin != previous.skyTimeOffsetMin) {
                patch.put("skyTimeOffsetMin", current.skyTimeOffsetMin)
            }
            if (current.showDestArc != previous.showDestArc) patch.put("showDestArc", current.showDestArc)
            if (current.showRouteDetail != previous.showRouteDetail) {
                patch.put("showRouteDetail", current.showRouteDetail)
            }
            return patch
        }

        fun configToJson(
            cfg: SkylightConfig,
            capabilities: ServerCapabilities? = null
        ): JSONObject {
            val constObj = JSONObject()
            cfg.constellations.forEach { (k, v) -> constObj.put(k, v) }

            val obj = JSONObject()
                .put("centerLat", cfg.centerLat)
                .put("centerLon", cfg.centerLon)
                .put("locationName", cfg.locationName)
                .put("radiusMiles", cfg.radiusMiles)
                .put("locationProfiles", profilesToJson(cfg.locationProfiles))
                .put("radioUrl", cfg.radioUrl)
                .put("apiUrl", cfg.apiUrl)
                .put("rotationDeg", cfg.rotationDeg.toDouble())
                .put("mirrorX", cfg.mirrorX)
                .put("mirrorY", cfg.mirrorY)
                .put("labelRotationDeg", cfg.labelRotationDeg.toDouble())
                .put("projectionMode", cfg.projectionMode.wireValue)
                .put("minAltitudeFt", cfg.minAltitudeFt)
                .put("maxAltitudeFt", cfg.maxAltitudeFt)
                .put("hideOnGround", cfg.hideOnGround)
                .put("interpolate", cfg.interpolate)
                .put("maxExtrapolationSec", cfg.maxExtrapolationSec)
                .put("staleSec", cfg.staleSec)
                .put("smoothing", cfg.smoothing.toDouble())
                .put("maxFps", cfg.maxFps)
                .put("theme", cfg.theme.wireValue)
                .put("palette", paletteToJson(cfg.palette))
                .put("glyphSizePx", cfg.glyphSizePx)
                .put("altitudeColor", cfg.altitudeColor)
                .put("trailSeconds", cfg.trailSeconds)
                .put("brightness", cfg.brightness.toDouble())
                .put("labelDensity", cfg.labelDensity.wireValue)
                .put("nearestN", cfg.nearestN)
                .put("showFields", showFieldsToJson(cfg.showFields))
                .put("nameDisplay", cfg.nameDisplay.wireValue)
                .put("locationDisplay", cfg.locationDisplay.wireValue)
                .put("speedUnit", cfg.speedUnit.wireValue)
                .put("altitudeUnit", cfg.altitudeUnit.wireValue)
                .put("distanceUnit", cfg.distanceUnit.wireValue)
                .put("rangeRings", cfg.rangeRings)
                .put("compass", cfg.compass)
                .put("highlightEmergency", cfg.highlightEmergency)
                .put("showAirport", cfg.showAirport)
                .put("airport", airportToJson(cfg.airport))
                .put("showHud", cfg.showHud)
                .put("planetariumMode", cfg.planetariumMode)
                .put("showStars", cfg.showStars)
                .put("showSun", cfg.showSun)
                .put("showMoon", cfg.showMoon)
                .put("showSatellites", cfg.showSatellites)
                .put("satelliteLabels", cfg.satelliteLabels)
                .put("showPlanets", cfg.showPlanets)
                .put("showSkyEvents", cfg.showSkyEvents)
                .put("constellations", constObj)
                .put("starMagLimit", cfg.starMagLimit.toDouble())
                .put("starLabelMagLimit", cfg.starLabelMagLimit.toDouble())
                .put("skyTimeOffsetMin", cfg.skyTimeOffsetMin)
                .put("showDestArc", cfg.showDestArc)
                .put("showRouteDetail", cfg.showRouteDetail)

            if (capabilities == null || capabilities.supportsTelemetry) {
                obj.put(ConfigFeatureKeys.TELEMETRY, cfg.telemetry)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX)) {
                obj.put(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX, cfg.aircraftLabelTitlePx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX)) {
                obj.put(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX, cfg.aircraftLabelSubPx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.SKY_LABEL_SIZE_PX)) {
                obj.put(ConfigFeatureKeys.SKY_LABEL_SIZE_PX, cfg.skyLabelSizePx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.RANGE_RING_LINE_WIDTH)) {
                obj.put(ConfigFeatureKeys.RANGE_RING_LINE_WIDTH, cfg.rangeRingLineWidth.toDouble())
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.RANGE_RING_LABEL_SIZE_PX)) {
                obj.put(ConfigFeatureKeys.RANGE_RING_LABEL_SIZE_PX, cfg.rangeRingLabelSizePx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.COMPASS_LABEL_SIZE_PX)) {
                obj.put(ConfigFeatureKeys.COMPASS_LABEL_SIZE_PX, cfg.compassLabelSizePx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.AIRPORT_LABEL_SIZE_PX)) {
                obj.put(ConfigFeatureKeys.AIRPORT_LABEL_SIZE_PX, cfg.airportLabelSizePx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.RUNWAY_SIZE_SCALE)) {
                obj.put(ConfigFeatureKeys.RUNWAY_SIZE_SCALE, cfg.runwaySizeScale.toDouble())
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.HUD_TEXT_SIZE_PX)) {
                obj.put(ConfigFeatureKeys.HUD_TEXT_SIZE_PX, cfg.hudTextSizePx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.FOCUS_TEXT_SIZE_PX)) {
                obj.put(ConfigFeatureKeys.FOCUS_TEXT_SIZE_PX, cfg.focusTextSizePx)
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.STAR_SIZE_SCALE)) {
                obj.put(ConfigFeatureKeys.STAR_SIZE_SCALE, cfg.starSizeScale.toDouble())
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.CONSTELLATION_LINE_WIDTH)) {
                obj.put(ConfigFeatureKeys.CONSTELLATION_LINE_WIDTH, cfg.constellationLineWidth.toDouble())
            }
            if (capabilities == null || capabilities.supports(ConfigFeatureKeys.PLANET_SIZE_SCALE)) {
                obj.put(ConfigFeatureKeys.PLANET_SIZE_SCALE, cfg.planetSizeScale.toDouble())
            }
            return obj
        }
    }
}
