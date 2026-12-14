package com.example.skylight.ui

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.skylight.data.PiControlClient
import com.example.skylight.data.RadioDebugClient
import com.example.skylight.data.RadioFetchResult
import com.example.skylight.data.SatelliteCatalogCache
import com.example.skylight.data.SatelliteTrackerClient
import com.example.skylight.model.AirportsCatalog
import com.example.skylight.model.DataSourceType
import com.example.skylight.model.LocationProfile
import com.example.skylight.model.PiSourceStatus
import com.example.skylight.model.RadioAircraft
import com.example.skylight.model.RadioDebugSnapshot
import com.example.skylight.model.ServerCapabilities
import com.example.skylight.model.SkylightConfig
import com.example.skylight.model.TrailPoint
import com.example.skylight.util.SkyPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import kotlin.math.abs

enum class AppScreen {
    CONTROL_PANEL,
    LIVE_RADAR,
    RADIO_DEBUG
}

enum class DebugSourceMode {
    RADIO_DUMP,
    WEB_FEED
}

const val DEFAULT_SKYLIGHT_URL: String = PiControlClient.DEFAULT_PI_URL

val DEFAULT_SAVED_URLS: List<String> = PiControlClient.PI_URL_PRESETS

data class SkylightControlUiState(
    val currentScreen: AppScreen = AppScreen.CONTROL_PANEL,
    val piUrl: String = DEFAULT_SKYLIGHT_URL,
    val savedUrls: List<String> = DEFAULT_SAVED_URLS,
    val piConnected: Boolean = false,
    val hasEverConnected: Boolean = false,
    val isSyncing: Boolean = false,
    val status: PiSourceStatus = PiSourceStatus(),
    val config: SkylightConfig = SkylightConfig(),
    val serverCapabilities: ServerCapabilities = ServerCapabilities(),
    val piConnectionMessage: String? = null,
    val feedbackMessage: String? = null,
    val debugMode: DebugSourceMode = DebugSourceMode.RADIO_DUMP,
    val radioUrl: String = RadioDebugClient.DEFAULT_RADIO_URL,
    val radioLoading: Boolean = false,
    val radioAutoRefresh: Boolean = false,
    val radioSnapshot: RadioDebugSnapshot? = null,
    val radioError: String? = null,
    val webFeedUrl: String = "https://opendata.adsb.fi/api/v3/lat/37.6213/lon/-122.3790/dist/22",
    val webFeedLoading: Boolean = false,
    val webFeedAutoRefresh: Boolean = false,
    val webFeedSnapshot: RadioDebugSnapshot? = null,
    val webFeedError: String? = null,
    val radarSnapshot: RadioDebugSnapshot? = null,
    val radarLoading: Boolean = false,
    val radarError: String? = null,
    val radarZoomMiles: Double = 25.0,
    val selectedAircraftHex: String? = null,
    val radarPolling: Boolean = true,
    val isRadarFullScreen: Boolean = false,
    val aircraftTrails: Map<String, List<TrailPoint>> = emptyMap(),
    val satellites: List<SkyPoint> = emptyList(),
    val skyTimestampMillis: Long = System.currentTimeMillis()
)

class SkylightViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val client: PiControlClient = PiControlClient()
    private val radioClient: RadioDebugClient = RadioDebugClient()
    private val satelliteClient: SatelliteTrackerClient = SatelliteTrackerClient()
    private var satelliteCache: SatelliteCatalogCache = SatelliteCatalogCache()
    private var satelliteFetchJob: Job? = null
    private var statusPollingJob: Job? = null
    private var radioJob: Job? = null
    private var webFeedJob: Job? = null
    private var liveRadarJob: Job? = null
    private var patchConfigJob: Job? = null
    private var syncPiJob: Job? = null
    private var activeSyncUrl: String? = null
    private var syncGeneration: Long = 0L
    private var feedbackJob: Job? = null
    private var configRevision: Long = 0L
    private var isAppInForeground: Boolean = true
    private var pendingSkyInspectHex: String? = null

    private val patchConfigMutex = Mutex()
    private val radioFetchMutex = Mutex()
    private val webFeedFetchMutex = Mutex()
    private val radarFetchMutex = Mutex()
    private val statusFetchMutex = Mutex()
    private val sourceMutex = Mutex()
    private val trailHistory: MutableMap<String, ArrayDeque<TrailPoint>> = LinkedHashMap()
    private val trailLastSeenMillis: MutableMap<String, Long> = HashMap()

    private val prefs = application.getSharedPreferences("skylight_prefs", Context.MODE_PRIVATE)

    private val initialPiUrl: String = run {
        val saved = prefs.getString("pi_url", null)
        if (!saved.isNullOrBlank() && !PiControlClient.isExcludedUrl(saved)) {
            saved
        } else {
            DEFAULT_SKYLIGHT_URL
        }
    }

    private val initialHasEverConnected: Boolean = prefs.getBoolean("has_ever_connected", false)

    private val initialConfig: SkylightConfig = loadCachedConfig()
    private val initialCapabilities: ServerCapabilities = loadCachedCapabilities()
    private var lastSyncedConfig: SkylightConfig = initialConfig

    private val initialRadioUrl: String = run {
        val saved = prefs.getString("radio_url", null)?.trim()
        if (!saved.isNullOrBlank() && !saved.startsWith("file:", ignoreCase = true)) {
            saved
        } else {
            resolvePhoneRadioUrl(initialConfig.radioUrl, initialPiUrl)
        }
    }

    private fun loadCachedConfig(): SkylightConfig {
        return try {
            val raw = prefs.getString("cached_config_json", null)
            if (!raw.isNullOrBlank()) {
                PiControlClient.parseConfigJson(JSONObject(raw), SkylightConfig())
            } else {
                SkylightConfig()
            }
        } catch (_: Exception) {
            SkylightConfig()
        }
    }

    private fun persistConfig(cfg: SkylightConfig) {
        try {
            prefs.edit {
                putString("cached_config_json", PiControlClient.configToJson(cfg).toString())
            }
        } catch (_: Exception) {
        }
    }

    private fun loadCachedCapabilities(): ServerCapabilities {
        return try {
            val raw = prefs.getString("cached_server_capabilities_json", null)
            if (!raw.isNullOrBlank()) {
                PiControlClient.parseCapabilitiesJson(JSONObject(raw))
            } else {
                ServerCapabilities()
            }
        } catch (_: Exception) {
            ServerCapabilities()
        }
    }

    private fun persistCapabilities(capabilities: ServerCapabilities) {
        try {
            prefs.edit {
                putString(
                    "cached_server_capabilities_json",
                    PiControlClient.capabilitiesToJson(capabilities).toString()
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun persistRadioUrl(url: String) {
        try {
            prefs.edit { putString("radio_url", url) }
        } catch (_: Exception) {
        }
    }

    private fun clearTrails() {
        trailHistory.clear()
        trailLastSeenMillis.clear()
    }

    private fun deriveWebFeedUrl(cfg: SkylightConfig, distMiles: Double = 25.0): String {
        return RadioDebugClient.formatApiUrl(
            template = cfg.apiUrl,
            lat = cfg.centerLat,
            lon = cfg.centerLon,
            distMiles = distMiles
        )
    }

    /**
     * Resolves a Pi-local radio URL (e.g., `file:///run/dump1090-fa/aircraft.json` or
     * `http://localhost:8080/data/aircraft.json`) to a phone-reachable LAN URL.
     * For `file://` URLs (where the Pi reads dump1090 directly without a `:8080` HTTP wrapper),
     * routes the phone to the Pi server's `/api/aircraft` endpoint.
     */
    private fun resolvePhoneRadioUrl(configRadioUrl: String, piUrl: String): String {
        val trimmed = configRadioUrl.trim()
        if (trimmed.isBlank()) return RadioDebugClient.deriveRadioUrl(piUrl)
        if (trimmed.startsWith("file:", ignoreCase = true)) {
            return "${client.normalizeBaseUrl(piUrl)}/api/aircraft"
        }
        return try {
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
            val radioUri = URI(withScheme)
            val host = radioUri.host?.lowercase(Locale.US)
            if (host == "localhost" || host == "127.0.0.1" || host == "::1") {
                val piNormalized = client.normalizeBaseUrl(piUrl)
                val piHost = URI(piNormalized).host
                if (!piHost.isNullOrBlank()) {
                    val scheme = radioUri.scheme ?: "http"
                    val portPart = if (radioUri.port > 0) ":${radioUri.port}" else ""
                    val pathPart = radioUri.rawPath?.ifBlank { "/data/aircraft.json" } ?: "/data/aircraft.json"
                    "$scheme://$piHost$portPart$pathPart"
                } else {
                    RadioDebugClient.deriveRadioUrl(piUrl)
                }
            } else {
                withScheme
            }
        } catch (_: Exception) {
            RadioDebugClient.deriveRadioUrl(piUrl)
        }
    }

    private val _uiState = MutableStateFlow(
        SkylightControlUiState(
            piUrl = initialPiUrl,
            savedUrls = loadSavedUrls(),
            hasEverConnected = initialHasEverConnected,
            config = initialConfig,
            serverCapabilities = initialCapabilities,
            radioUrl = initialRadioUrl,
            webFeedUrl = deriveWebFeedUrl(initialConfig, 25.0)
        )
    )
    val uiState: StateFlow<SkylightControlUiState> = _uiState.asStateFlow()

    init {
        syncWithPi()
        startStatusPolling()
    }

    private fun startStatusPolling() {
        statusPollingJob?.cancel()
        statusPollingJob = viewModelScope.launch {
            var pollTick = 0
            while (isActive) {
                delay(5000L)
                if (!isAppInForeground) continue
                val state = _uiState.value
                if (state.currentScreen != AppScreen.CONTROL_PANEL) continue
                val url = state.piUrl
                if (state.isSyncing || PiControlClient.validatedAddress(url) == null) continue
                if (!statusFetchMutex.tryLock()) continue
                try {
                    val remoteStatus = client.fetchStatus(url)
                    if (_uiState.value.piUrl != url || _uiState.value.isSyncing) continue
                    if (remoteStatus != null) {
                        if (!_uiState.value.piConnected) {
                            // Read the new server's config before enabling projector controls.
                            syncWithPi()
                            continue
                        }
                        _uiState.update {
                            it.copy(piConnected = true, status = remoteStatus)
                        }
                        // Multi-device sync: refresh Pi config every 3rd tick (~15s) when idle
                        pollTick++
                        if (pollTick % 3 == 0 && patchConfigJob?.isActive != true) {
                            val revBefore = configRevision
                            val remoteResult = client.fetchConfigWithCapabilities(url)
                            if (remoteResult != null && revBefore == configRevision && _uiState.value.piUrl == url) {
                                val remoteCfg = remoteResult.config
                                val remoteCaps = remoteResult.capabilities
                                lastSyncedConfig = remoteCfg
                                persistConfig(remoteCfg)
                                persistCapabilities(remoteCaps)
                                val resolvedRadio = resolvePhoneRadioUrl(remoteCfg.radioUrl, url)
                                persistRadioUrl(resolvedRadio)
                                _uiState.update {
                                    it.copy(
                                        config = remoteCfg,
                                        serverCapabilities = remoteCaps,
                                        radioUrl = resolvedRadio,
                                        webFeedUrl = deriveWebFeedUrl(remoteCfg, it.radarZoomMiles)
                                    )
                                }
                            }
                        }
                    } else {
                        _uiState.update { state ->
                            val msg = if (state.piConnected || state.hasEverConnected) {
                                "Connection lost. Retrying automatically…"
                            } else {
                                "Couldn't find your Skylight Pi. Check that your phone and Pi are on the same Wi-Fi."
                            }
                            state.copy(piConnected = false, piConnectionMessage = msg)
                        }
                    }
                } finally {
                    statusFetchMutex.unlock()
                }
            }
        }
    }

    fun onAppForegrounded() {
        isAppInForeground = true
        if (statusPollingJob?.isActive != true) {
            startStatusPolling()
        }
        val state = _uiState.value
        when (state.currentScreen) {
            AppScreen.LIVE_RADAR -> {
                if (state.radarPolling && liveRadarJob?.isActive != true) {
                    startRadarLoop()
                }
            }
            AppScreen.RADIO_DEBUG -> {
                if (state.debugMode == DebugSourceMode.RADIO_DUMP && state.radioAutoRefresh && radioJob?.isActive != true) {
                    toggleRadioAutoRefresh(true)
                } else if (state.debugMode == DebugSourceMode.WEB_FEED && state.webFeedAutoRefresh && webFeedJob?.isActive != true) {
                    toggleWebFeedAutoRefresh(true)
                }
            }
            AppScreen.CONTROL_PANEL -> Unit
        }
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        liveRadarJob?.cancel()
        radioJob?.cancel()
        webFeedJob?.cancel()
    }

    private fun loadSavedUrls(): List<String> {
        return try {
            val raw = prefs.getString("saved_urls", null)
            if (!raw.isNullOrBlank()) {
                val arr = JSONArray(raw)
                val list = mutableListOf<String>()
                var modified = false
                for (i in 0 until arr.length()) {
                    val u = arr.optString(i).trim().removeSuffix("/")
                    if (u.isNotBlank() && !PiControlClient.isExcludedUrl(u) && !list.contains(u)) {
                        list.add(u)
                    } else if (u.isNotBlank() && PiControlClient.isExcludedUrl(u)) {
                        modified = true
                    }
                }
                val result = if (list.isEmpty()) DEFAULT_SAVED_URLS else list
                if (modified) {
                    persistSavedUrls(result)
                }
                result
            } else {
                DEFAULT_SAVED_URLS
            }
        } catch (_: Exception) {
            DEFAULT_SAVED_URLS
        }
    }

    private fun persistSavedUrls(urls: List<String>) {
        try {
            val arr = JSONArray()
            urls.filterNot { PiControlClient.isExcludedUrl(it) }.forEach { arr.put(it) }
            prefs.edit { putString("saved_urls", arr.toString()) }
        } catch (_: Exception) {
        }
    }

    fun addSavedUrl(url: String) {
        val formatted = PiControlClient.validatedAddress(url) ?: return
        if (PiControlClient.isExcludedUrl(formatted)) return
        val current = _uiState.value.savedUrls
        if (!current.contains(formatted)) {
            val updated = current + formatted
            _uiState.update { it.copy(savedUrls = updated) }
            persistSavedUrls(updated)
        }
    }

    fun removeSavedUrl(url: String) {
        val target = url.trim().removeSuffix("/")
        val current = _uiState.value.savedUrls
        val updated = current.filterNot { it.equals(target, ignoreCase = true) }
        _uiState.update { it.copy(savedUrls = updated) }
        persistSavedUrls(updated)
    }

    fun connectToPi(rawUrl: String) {
        val validated = PiControlClient.validatedAddress(rawUrl)
        if (validated == null) {
            val msg = "Check the address and port (for example, http://skylight.local:3000)."
            _uiState.update { it.copy(piConnectionMessage = msg) }
            setFeedbackMessage("Check the address and port.")
            return
        }
        if (PiControlClient.isExcludedUrl(validated)) {
            _uiState.update { it.copy(piConnectionMessage = "That address can't be used for a Skylight Pi.") }
            return
        }
        val prevUrl = _uiState.value.piUrl
        val urlChanged = !client.normalizeBaseUrl(validated).equals(client.normalizeBaseUrl(prevUrl), ignoreCase = true)
        if (urlChanged) {
            configRevision++
            patchConfigJob?.cancel()
            val derivedRadio = resolvePhoneRadioUrl(_uiState.value.config.radioUrl, validated)
            _uiState.update {
                it.copy(
                    piUrl = validated,
                    piConnected = false,
                    radioUrl = derivedRadio,
                    serverCapabilities = ServerCapabilities(),
                    piConnectionMessage = null
                )
            }
        }
        syncWithPi()
    }

    fun setPiUrl(url: String) {
        connectToPi(url)
    }

    fun syncWithPi() {
        val url = _uiState.value.piUrl
        if (PiControlClient.validatedAddress(url) == null) {
            _uiState.update {
                it.copy(piConnectionMessage = "Check the address and port (for example, http://skylight.local:3000).")
            }
            setFeedbackMessage("Check the address and port.")
            return
        }
        if (syncPiJob?.isActive == true && activeSyncUrl == url) return
        syncPiJob?.cancel()
        activeSyncUrl = url
        val gen = ++syncGeneration
        syncPiJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSyncing = true, piConnectionMessage = null) }
                val remoteResult = client.fetchConfigWithCapabilities(url)
                if (!isActive || gen != syncGeneration || _uiState.value.piUrl != url) return@launch

                if (remoteResult != null) {
                    val remoteCfg = remoteResult.config
                    val remoteCaps = remoteResult.capabilities
                    val remoteStatus = client.fetchStatus(url)
                    if (!isActive || gen != syncGeneration || _uiState.value.piUrl != url) return@launch

                    val resolvedRadio = resolvePhoneRadioUrl(remoteCfg.radioUrl, url)
                    lastSyncedConfig = remoteCfg
                    persistConfig(remoteCfg)
                    persistCapabilities(remoteCaps)
                    persistRadioUrl(resolvedRadio)
                    try {
                        prefs.edit {
                            if (!PiControlClient.isExcludedUrl(url)) {
                                putString("pi_url", url)
                            }
                            putBoolean("has_ever_connected", true)
                        }
                    } catch (_: Exception) {
                    }
                    _uiState.update {
                        it.copy(
                            piConnected = true,
                            hasEverConnected = true,
                            isSyncing = false,
                            config = remoteCfg,
                            serverCapabilities = remoteCaps,
                            radioUrl = resolvedRadio,
                            webFeedUrl = deriveWebFeedUrl(remoteCfg, it.radarZoomMiles),
                            status = remoteStatus ?: it.status,
                            piConnectionMessage = "Connected to Skylight Pi"
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val msg = if (state.hasEverConnected) {
                            "Couldn't reach your Pi. Check power and Wi-Fi, then tap Reconnect."
                        } else {
                            "Couldn't find your Skylight Pi. Check that your phone and Pi are on the same Wi-Fi, then tap Connect."
                        }
                        state.copy(
                            piConnected = false,
                            isSyncing = false,
                            piConnectionMessage = msg
                        )
                    }
                }
            } finally {
                if (gen == syncGeneration) {
                    activeSyncUrl = null
                    _uiState.update { if (it.isSyncing) it.copy(isSyncing = false) else it }
                }
            }
        }
    }

    fun updateConfig(transform: (SkylightConfig) -> SkylightConfig) {
        val oldCfg = _uiState.value.config
        val rawNext = transform(oldCfg)
        // Enforce minAltitudeFt <= maxAltitudeFt coherency
        val nextCfg = if (rawNext.minAltitudeFt > rawNext.maxAltitudeFt) {
            if (rawNext.minAltitudeFt != oldCfg.minAltitudeFt) {
                rawNext.copy(maxAltitudeFt = rawNext.minAltitudeFt)
            } else {
                rawNext.copy(minAltitudeFt = rawNext.maxAltitudeFt)
            }
        } else {
            rawNext
        }

        val rev = ++configRevision
        val radioUrlChanged = nextCfg.radioUrl != oldCfg.radioUrl

        val locationChanged = abs(nextCfg.centerLat - oldCfg.centerLat) > 1e-4 ||
            abs(nextCfg.centerLon - oldCfg.centerLon) > 1e-4
        if (locationChanged) {
            clearTrails()
        }

        _uiState.update { state ->
            val updatedZoom = if (nextCfg.radiusMiles != oldCfg.radiusMiles) {
                nextCfg.radiusMiles.coerceIn(3.0, 150.0)
            } else {
                state.radarZoomMiles
            }
            val syncedWebFeedUrl = deriveWebFeedUrl(nextCfg, updatedZoom)
            val updatedRadioUrl = if (radioUrlChanged) {
                resolvePhoneRadioUrl(nextCfg.radioUrl, state.piUrl)
            } else {
                state.radioUrl
            }
            state.copy(
                config = nextCfg,
                radarZoomMiles = updatedZoom,
                radioUrl = updatedRadioUrl,
                webFeedUrl = syncedWebFeedUrl,
                webFeedError = null,
                aircraftTrails = if (locationChanged) emptyMap() else state.aircraftTrails
            )
        }

        persistConfig(nextCfg)

        if (radioUrlChanged) {
            try {
                prefs.edit { putString("radio_url", _uiState.value.radioUrl) }
            } catch (_: Exception) {
            }
        }

        if (nextCfg.showSatellites != oldCfg.showSatellites ||
            nextCfg.skyTimeOffsetMin != oldCfg.skyTimeOffsetMin ||
            nextCfg.centerLat != oldCfg.centerLat ||
            nextCfg.centerLon != oldCfg.centerLon
        ) {
            refreshSkyLayer()
        }

        patchConfigJob?.cancel()
        patchConfigJob = viewModelScope.launch {
            delay(250L)
            patchConfigMutex.lock()
            try {
                if (rev != configRevision) return@launch
                val currentState = _uiState.value
                if (!currentState.piConnected) {
                    setFeedbackMessage("Pi offline. Changes are local only.")
                    return@launch
                }
                val latestUrl = currentState.piUrl
                val latestCfg = currentState.config
                val latestCaps = currentState.serverCapabilities
                val syncedResult = client.patchConfigDiff(latestUrl, lastSyncedConfig, latestCfg, latestCaps)
                if (rev != configRevision || latestUrl != _uiState.value.piUrl) return@launch
                if (syncedResult == null) {
                    if (currentState.piConnected) {
                        val confirmed = lastSyncedConfig
                        val radio = resolvePhoneRadioUrl(confirmed.radioUrl, latestUrl)
                        persistConfig(confirmed)
                        persistRadioUrl(radio)
                        _uiState.update {
                            val zoom = if (confirmed.radiusMiles == latestCfg.radiusMiles) it.radarZoomMiles else confirmed.radiusMiles
                            it.copy(config = confirmed, radioUrl = radio, radarZoomMiles = zoom,
                                webFeedUrl = deriveWebFeedUrl(confirmed, zoom))
                        }
                        refreshSkyLayer()
                        setFeedbackMessage("Could not confirm the change. Showing the last synced settings.")
                    } else {
                        setFeedbackMessage("Pi offline. Changes are local only.")
                    }
                } else {
                    lastSyncedConfig = syncedResult.config
                    persistConfig(syncedResult.config)
                    persistCapabilities(syncedResult.capabilities)
                    _uiState.update {
                        it.copy(
                            piConnected = true,
                            config = syncedResult.config,
                            serverCapabilities = syncedResult.capabilities,
                            webFeedUrl = deriveWebFeedUrl(syncedResult.config, it.radarZoomMiles)
                        )
                    }
                }
            } finally {
                patchConfigMutex.unlock()
            }
        }
    }

    fun switchDataSource(source: DataSourceType) {
        val initial = _uiState.value
        val url = initial.piUrl
        if (!initial.piConnected) {
            clearTrails()
            _uiState.update { state ->
                state.copy(
                    status = state.status.copy(source = source),
                    radarError = null,
                    aircraftTrails = emptyMap()
                )
            }
            if (initial.currentScreen == AppScreen.LIVE_RADAR) fetchLiveRadarFeed()
            setFeedbackMessage("Preview only: ${source.label}")
            return
        }
        viewModelScope.launch {
            if (!sourceMutex.tryLock()) return@launch
            try {
                val result = client.setSource(url, source)
                val current = _uiState.value
                if (current.piUrl != url) return@launch
                if (result == null && current.piConnected) {
                    setFeedbackMessage("Could not switch the feed on the Pi.")
                    return@launch
                }
                clearTrails()
                _uiState.update { state ->
                    state.copy(
                        status = result ?: state.status.copy(source = source),
                        radarError = null,
                        aircraftTrails = emptyMap()
                    )
                }
                if (current.currentScreen == AppScreen.LIVE_RADAR) fetchLiveRadarFeed()
                setFeedbackMessage(if (result == null) "Preview only: ${source.label}" else "Switched to ${result.source.label}")
            } finally {
                sourceMutex.unlock()
            }
        }
    }

    fun toggleFeedSource() {
        val nextSource = if (_uiState.value.status.source == DataSourceType.RADIO) {
            DataSourceType.API
        } else {
            DataSourceType.RADIO
        }
        switchDataSource(nextSource)
    }

    fun toggleMirrorX() {
        updateConfig { cfg ->
            cfg.copy(mirrorX = !cfg.mirrorX)
        }
    }

    fun searchLocation(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            val url = _uiState.value.piUrl
            val hit = client.geocodeLocation(url, query)
            if (hit != null) {
                val matchingAirport = AirportsCatalog.findByCode(query)
                updateConfig { cfg ->
                    cfg.copy(
                        centerLat = hit.lat,
                        centerLon = hit.lon,
                        locationName = hit.name,
                        airport = matchingAirport ?: cfg.airport
                    )
                }
                setFeedbackMessage("Location set to ${hit.name}")
            } else {
                setFeedbackMessage("Couldn't find \"$query\"")
            }
        }
    }

    fun setPreciseLocation(lat: Double, lon: Double, isPreciseGps: Boolean = true) {
        val clampedLat = lat.coerceIn(-90.0, 90.0)
        val clampedLon = lon.coerceIn(-180.0, 180.0)
        val formattedCoords = String.format(Locale.US, "%.4f, %.4f", clampedLat, clampedLon)
        val label = if (isPreciseGps) "My Location ($formattedCoords)" else "Custom Location"
        updateConfig { cfg ->
            cfg.copy(
                centerLat = clampedLat,
                centerLon = clampedLon,
                locationName = label
            )
        }
        setFeedbackMessage("Location updated")
    }

    fun setFeedbackMessage(message: String) {
        feedbackJob?.cancel()
        _uiState.update { it.copy(feedbackMessage = message) }
        feedbackJob = viewModelScope.launch {
            delay(3500L)
            _uiState.update { state ->
                if (state.feedbackMessage == message) state.copy(feedbackMessage = null) else state
            }
        }
    }

    fun clearFeedbackMessage() {
        feedbackJob?.cancel()
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun importAirportRunways(code: String) {
        if (code.isBlank()) return
        viewModelScope.launch {
            val url = _uiState.value.piUrl
            val airport = client.lookupAirportRunways(url, code)
            if (airport != null) {
                updateConfig { cfg ->
                    cfg.copy(
                        airport = airport,
                        showAirport = true
                    )
                }
                setFeedbackMessage("Loaded ${airport.runways.size} runways for ${airport.name} (${airport.icao})")
            } else {
                setFeedbackMessage("Airport \"$code\" not found. Try KSFO, KLAX, KJFK, EGLL, or RJTT.")
            }
        }
    }

    fun saveCurrentProfile() {
        updateConfig { cfg ->
            val id = "loc_${System.currentTimeMillis()}"
            val profile = LocationProfile(
                id = id,
                name = cfg.locationName.ifBlank {
                    String.format(Locale.US, "%.4f, %.4f", cfg.centerLat, cfg.centerLon)
                },
                lat = cfg.centerLat,
                lon = cfg.centerLon,
                radiusMiles = cfg.radiusMiles,
                airport = cfg.airport,
                showAirport = cfg.showAirport
            )
            val rest = cfg.locationProfiles.filterNot {
                abs(it.lat - cfg.centerLat) < 1e-4 && abs(it.lon - cfg.centerLon) < 1e-4
            }
            cfg.copy(locationProfiles = rest + profile)
        }
        setFeedbackMessage("Saved place to your list")
    }

    fun switchToProfile(profile: LocationProfile) {
        updateConfig { cfg ->
            cfg.copy(
                centerLat = profile.lat,
                centerLon = profile.lon,
                locationName = profile.name,
                radiusMiles = profile.radiusMiles,
                airport = profile.airport ?: cfg.airport,
                showAirport = profile.showAirport
            )
        }
        setFeedbackMessage("Location set to ${profile.name}")
    }

    fun removeProfile(id: String) {
        updateConfig { cfg ->
            cfg.copy(locationProfiles = cfg.locationProfiles.filterNot { it.id == id })
        }
    }

    fun centerOnTraffic() {
        viewModelScope.launch {
            val url = _uiState.value.piUrl
            val centroid = client.fetchTrafficCentroid(url)
            if (centroid != null) {
                updateConfig { cfg ->
                    cfg.copy(
                        centerLat = centroid.first,
                        centerLon = centroid.second,
                        locationName = "Nearby Traffic"
                    )
                }
                setFeedbackMessage("Centered on nearby traffic")
            } else {
                setFeedbackMessage("No live aircraft available to center on yet")
            }
        }
    }

    fun toggleConstellation(id: String, enabled: Boolean) {
        updateConfig { cfg ->
            val nextMap = cfg.constellations.toMutableMap()
            nextMap[id] = enabled
            cfg.copy(constellations = nextMap)
        }
    }

    fun resetConfig() {
        val current = _uiState.value
        if (!current.piConnected) {
            setFeedbackMessage("Connect to your Pi before restoring default settings.")
            return
        }
        viewModelScope.launch {
            val url = current.piUrl
            val revision = ++configRevision
            patchConfigJob?.cancel()
            val remoteReset = client.resetConfigWithCapabilities(url)
            if (revision != configRevision || url != _uiState.value.piUrl || !_uiState.value.piConnected) return@launch
            if (remoteReset == null) {
                setFeedbackMessage("Could not reset the Pi. Check the connection and try again.")
                return@launch
            }
            val fresh = remoteReset.config
            val caps = remoteReset.capabilities
            lastSyncedConfig = fresh
            persistConfig(fresh)
            persistCapabilities(caps)
            val resolvedRadio = resolvePhoneRadioUrl(fresh.radioUrl, url)
            persistRadioUrl(resolvedRadio)
            clearTrails()
            _uiState.update {
                it.copy(
                    config = fresh,
                    serverCapabilities = caps,
                    radioUrl = resolvedRadio,
                    webFeedUrl = deriveWebFeedUrl(fresh, it.radarZoomMiles),
                    aircraftTrails = emptyMap()
                )
            }
            setFeedbackMessage("Restored default settings")
        }
    }

    private fun stopDebugAutoRefresh(releaseRawJson: Boolean = false) {
        radioJob?.cancel()
        webFeedJob?.cancel()
        _uiState.update { state ->
            state.copy(
                radioAutoRefresh = false,
                webFeedAutoRefresh = false,
                radioSnapshot = if (releaseRawJson) state.radioSnapshot?.copy(rawJson = "") else state.radioSnapshot,
                webFeedSnapshot = if (releaseRawJson) state.webFeedSnapshot?.copy(rawJson = "") else state.webFeedSnapshot
            )
        }
    }

    fun navigateTo(screen: AppScreen) {
        if (screen != AppScreen.LIVE_RADAR) {
            liveRadarJob?.cancel()
            clearTrails()
        }
        if (screen != AppScreen.RADIO_DEBUG) {
            stopDebugAutoRefresh(releaseRawJson = true)
        }

        _uiState.update {
            it.copy(
                currentScreen = screen,
                isRadarFullScreen = if (screen == AppScreen.LIVE_RADAR) it.isRadarFullScreen else false,
                aircraftTrails = if (screen == AppScreen.LIVE_RADAR) it.aircraftTrails else emptyMap()
            )
        }

        when (screen) {
            AppScreen.LIVE_RADAR -> {
                refreshSkyLayer()
                if (_uiState.value.radarPolling) {
                    startRadarLoop()
                } else {
                    fetchLiveRadarFeed()
                }
            }
            AppScreen.RADIO_DEBUG -> {
                if (_uiState.value.debugMode == DebugSourceMode.RADIO_DUMP) {
                    if (_uiState.value.radioSnapshot == null || _uiState.value.radioSnapshot?.rawJson.isNullOrEmpty()) {
                        fetchRadioDump()
                    }
                } else {
                    if (_uiState.value.webFeedSnapshot == null || _uiState.value.webFeedSnapshot?.rawJson.isNullOrEmpty()) {
                        fetchWebFeed()
                    }
                }
            }
            AppScreen.CONTROL_PANEL -> Unit
        }
    }

    fun inspectAircraftOnSky(hex: String) {
        val current = _uiState.value
        val activeDebugSnap = if (current.debugMode == DebugSourceMode.RADIO_DUMP) {
            current.radioSnapshot
        } else {
            current.webFeedSnapshot
        }
        pendingSkyInspectHex = hex
        _uiState.update { state ->
            state.copy(
                selectedAircraftHex = hex,
                radarSnapshot = state.radarSnapshot ?: activeDebugSnap
            )
        }
        navigateTo(AppScreen.LIVE_RADAR)
    }

    fun navigateBack() {
        pendingSkyInspectHex = null
        liveRadarJob?.cancel()
        clearTrails()
        stopDebugAutoRefresh(releaseRawJson = true)
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.CONTROL_PANEL,
                isRadarFullScreen = false,
                aircraftTrails = emptyMap()
            )
        }
    }

    fun setRadarFullScreen(fullScreen: Boolean) {
        _uiState.update { it.copy(isRadarFullScreen = fullScreen) }
    }

    fun setRadarZoom(miles: Double) {
        val clamped = miles.coerceIn(3.0, 150.0)
        _uiState.update {
            it.copy(
                radarZoomMiles = clamped,
                webFeedUrl = deriveWebFeedUrl(it.config, clamped)
            )
        }
    }

    fun zoomInRadar() {
        setRadarZoom(_uiState.value.radarZoomMiles * 0.75)
    }

    fun zoomOutRadar() {
        setRadarZoom(_uiState.value.radarZoomMiles * 1.35)
    }

    fun selectAircraftHex(hex: String?) {
        _uiState.update { it.copy(selectedAircraftHex = hex) }
    }

    fun toggleRadarPolling(enabled: Boolean? = null) {
        val next = enabled ?: !_uiState.value.radarPolling
        _uiState.update { it.copy(radarPolling = next) }
        liveRadarJob?.cancel()
        if (next && _uiState.value.currentScreen == AppScreen.LIVE_RADAR) {
            startRadarLoop()
        }
    }

    private fun startRadarLoop() {
        liveRadarJob?.cancel()
        liveRadarJob = viewModelScope.launch {
            while (isActive) {
                if (isAppInForeground && _uiState.value.currentScreen == AppScreen.LIVE_RADAR) {
                    refreshSkyLayer()
                    performLiveRadarFetch()
                }
                delay(2000L)
            }
        }
    }

    fun refreshSkyLayer(forceFetchSatellites: Boolean = false) {
        val state = _uiState.value
        val cfg = state.config
        val skyMillis = System.currentTimeMillis() + cfg.skyTimeOffsetMin * 60_000L

        if (!cfg.showSatellites) {
            _uiState.update { it.copy(satellites = emptyList(), skyTimestampMillis = skyMillis) }
            return
        }

        val now = System.currentTimeMillis()
        val cacheStale = (satelliteCache.elements.isEmpty() && satelliteCache.directFixes.isEmpty()) ||
                (now - satelliteCache.fetchedAtMillis > 20 * 60_000L)

        if (!cacheStale) {
            val visible = satelliteClient.computeVisibleSatellites(
                cache = satelliteCache,
                observerLatDeg = cfg.centerLat,
                observerLonDeg = cfg.centerLon,
                targetEpochMillis = skyMillis
            )
            _uiState.update { it.copy(satellites = visible, skyTimestampMillis = skyMillis) }
            return
        }

        _uiState.update { it.copy(skyTimestampMillis = skyMillis) }
        if (satelliteFetchJob?.isActive == true && !forceFetchSatellites) return

        satelliteFetchJob = viewModelScope.launch {
            val freshCache = satelliteClient.fetchCatalog()
            if (freshCache.elements.isNotEmpty() || freshCache.directFixes.isNotEmpty()) {
                satelliteCache = freshCache
            }
            val latestCfg = _uiState.value.config
            val latestSkyMillis = System.currentTimeMillis() + latestCfg.skyTimeOffsetMin * 60_000L
            val visible = if (latestCfg.showSatellites) {
                satelliteClient.computeVisibleSatellites(
                    cache = satelliteCache,
                    observerLatDeg = latestCfg.centerLat,
                    observerLonDeg = latestCfg.centerLon,
                    targetEpochMillis = latestSkyMillis
                )
            } else {
                emptyList()
            }
            _uiState.update { it.copy(satellites = visible, skyTimestampMillis = latestSkyMillis) }
        }
    }

    fun setDebugMode(mode: DebugSourceMode) {
        // Stop auto-refresh for the inactive debug mode when switching modes
        if (mode == DebugSourceMode.RADIO_DUMP) {
            webFeedJob?.cancel()
            _uiState.update { it.copy(debugMode = mode, webFeedAutoRefresh = false) }
            if (_uiState.value.radioSnapshot == null) {
                fetchRadioDump()
            }
        } else {
            radioJob?.cancel()
            _uiState.update { it.copy(debugMode = mode, radioAutoRefresh = false) }
            if (_uiState.value.webFeedSnapshot == null) {
                fetchWebFeed()
            }
        }
    }

    fun setRadioUrl(url: String) {
        val trimmed = url.trim()
        _uiState.update { it.copy(radioUrl = trimmed, radioError = null) }
        try {
            prefs.edit { putString("radio_url", trimmed) }
        } catch (_: Exception) {
        }
    }

    fun setWebFeedUrl(url: String) {
        val trimmed = url.trim()
        _uiState.update { state ->
            val formatted = if (trimmed.contains("{lat}") || trimmed.contains("{lon}") || trimmed.contains("{r}")) {
                RadioDebugClient.formatApiUrl(
                    template = trimmed,
                    lat = state.config.centerLat,
                    lon = state.config.centerLon,
                    distMiles = state.radarZoomMiles
                )
            } else {
                trimmed
            }
            state.copy(webFeedUrl = formatted, webFeedError = null)
        }
    }

    /**
     * Strictly pulls telemetry from the local ADS-B radio receiver dump only (no web feed, no mock fallback).
     */
    fun fetchRadioDump() {
        viewModelScope.launch {
            performRadioDumpFetch()
        }
    }

    private suspend fun performRadioDumpFetch() {
        if (!radioFetchMutex.tryLock()) return
        try {
            _uiState.update { it.copy(radioLoading = true, radioError = null) }
            val state = _uiState.value
            val primary = state.radioUrl
                .ifBlank { resolvePhoneRadioUrl(state.config.radioUrl, state.piUrl) }
                .ifBlank { RadioDebugClient.DEFAULT_RADIO_URL }

            when (val res = radioClient.fetchAircraft(primary, emptyList(), includeRawJson = true)) {
                is RadioFetchResult.Success -> {
                    _uiState.update {
                        it.copy(
                            radioLoading = false,
                            radioSnapshot = res.snapshot,
                            radioError = null
                        )
                    }
                }
                is RadioFetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            radioLoading = false,
                            radioSnapshot = null,
                            radioError = res.message
                        )
                    }
                }
            }
        } finally {
            radioFetchMutex.unlock()
        }
    }

    /**
     * Fetches public web feed telemetry from the configured aggregator API.
     */
    fun fetchWebFeed() {
        viewModelScope.launch {
            performWebFeedFetch()
        }
    }

    private suspend fun performWebFeedFetch() {
        if (!webFeedFetchMutex.tryLock()) return
        try {
            _uiState.update { it.copy(webFeedLoading = true, webFeedError = null) }
            val state = _uiState.value
            val target = state.webFeedUrl.ifBlank {
                deriveWebFeedUrl(state.config, state.radarZoomMiles)
            }
            when (val res = radioClient.fetchAircraft(target, emptyList(), includeRawJson = true)) {
                is RadioFetchResult.Success -> {
                    _uiState.update {
                        it.copy(
                            webFeedLoading = false,
                            webFeedSnapshot = res.snapshot,
                            webFeedError = null
                        )
                    }
                }
                is RadioFetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            webFeedLoading = false,
                            webFeedSnapshot = null,
                            webFeedError = res.message
                        )
                    }
                }
            }
        } finally {
            webFeedFetchMutex.unlock()
        }
    }

    /**
     * Feed fetcher for the Live Radar projector preview. Respects control panel data source (radio vs API).
     * Never substitutes fake simulated traffic when offline; reports real errors clearly.
     */
    fun fetchLiveRadarFeed() {
        viewModelScope.launch {
            performLiveRadarFetch()
        }
    }

    private fun recordAircraftTrails(
        aircraft: List<RadioAircraft>,
        nowMillis: Long,
        trailSeconds: Int,
        staleSec: Int
    ): Map<String, List<TrailPoint>> {
        val windowMillis = trailSeconds.coerceAtLeast(15) * 1000L
        val pruneCutoff = nowMillis - windowMillis
        val staleCutoff = nowMillis - staleSec.coerceAtLeast(20) * 1000L

        for (ac in aircraft) {
            val lat = ac.lat ?: continue
            val lon = ac.lon ?: continue
            trailLastSeenMillis[ac.hex] = nowMillis
            val deque = trailHistory.getOrPut(ac.hex) { ArrayDeque(16) }
            val last = deque.lastOrNull()
            if (last == null || abs(last.lat - lat) > 1e-5 || abs(last.lon - lon) > 1e-5) {
                deque.addLast(TrailPoint(lat = lat, lon = lon, timestampMillis = nowMillis))
                while (deque.size > MAX_TRAIL_POINTS_PER_AIRCRAFT) {
                    deque.removeFirst()
                }
            }
            while (deque.isNotEmpty() && deque.first().timestampMillis < pruneCutoff) {
                deque.removeFirst()
            }
        }

        // Prune vanished aircraft to keep memory strictly bounded
        val staleHexes = trailLastSeenMillis.entries
            .filter { it.value < staleCutoff }
            .map { it.key }
        for (hex in staleHexes) {
            trailLastSeenMillis.remove(hex)
            trailHistory.remove(hex)
        }
        // Hard cap on total tracked trails
        while (trailHistory.size > MAX_TRACKED_TRAILS) {
            val oldestKey = trailHistory.keys.firstOrNull() ?: break
            trailHistory.remove(oldestKey)
            trailLastSeenMillis.remove(oldestKey)
        }

        if (trailSeconds <= 0) return emptyMap()
        val snapshot = HashMap<String, List<TrailPoint>>(trailHistory.size)
        for ((hex, deque) in trailHistory) {
            if (deque.size >= 2) {
                snapshot[hex] = deque.toList()
            }
        }
        return snapshot
    }

    private suspend fun performLiveRadarFetch() {
        if (!radarFetchMutex.tryLock()) return
        try {
            _uiState.update { it.copy(radarLoading = true) }
            val state = _uiState.value
            val cfg = state.config
            val isApiSource = state.status.source == DataSourceType.API

            val directUrl = if (isApiSource) {
                deriveWebFeedUrl(cfg, state.radarZoomMiles)
            } else {
                state.radioUrl
                    .ifBlank { resolvePhoneRadioUrl(cfg.radioUrl, state.piUrl) }
                    .ifBlank { RadioDebugClient.DEFAULT_RADIO_URL }
            }

            // Prefer the Pi's enriched /api/aircraft endpoint when connected (includes routes,
            // airline names, aircraft types, registrations, and destination coordinates).
            val res: RadioFetchResult = if (state.piConnected && state.piUrl.isNotBlank()) {
                val piAircraftUrl = "${client.normalizeBaseUrl(state.piUrl)}/api/aircraft"
                val piResult = radioClient.fetchAircraft(piAircraftUrl, emptyList(), includeRawJson = false)
                if (piResult is RadioFetchResult.Success) {
                    piResult
                } else {
                    radioClient.fetchAircraft(directUrl, emptyList(), includeRawJson = false)
                }
            } else {
                radioClient.fetchAircraft(directUrl, emptyList(), includeRawJson = false)
            }

            when (res) {
                is RadioFetchResult.Success -> {
                    val trails = recordAircraftTrails(
                        aircraft = res.snapshot.aircraft,
                        nowMillis = res.snapshot.fetchTimestampMillis,
                        trailSeconds = cfg.trailSeconds,
                        staleSec = cfg.staleSec
                    )
                    _uiState.update {
                        it.copy(
                            radarLoading = false,
                            radarSnapshot = res.snapshot,
                            aircraftTrails = trails,
                            radarError = null
                        )
                    }
                    val requestedHex = pendingSkyInspectHex
                    if (requestedHex != null) {
                        pendingSkyInspectHex = null
                        val found = res.snapshot.aircraft.any { it.hex.equals(requestedHex, ignoreCase = true) }
                        if (!found) {
                            setFeedbackMessage("This aircraft isn't visible on your current Sky feed. Switch feeds in Display settings if needed.")
                        }
                    }
                }
                is RadioFetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            radarLoading = false,
                            radarError = "Feed unavailable: ${res.message}"
                        )
                    }
                }
            }
        } finally {
            radarFetchMutex.unlock()
        }
    }

    companion object {
        private const val MAX_TRAIL_POINTS_PER_AIRCRAFT = 60
        private const val MAX_TRACKED_TRAILS = 200
    }

    fun toggleRadioAutoRefresh(enabled: Boolean? = null) {
        val nextState = enabled ?: !_uiState.value.radioAutoRefresh
        _uiState.update { it.copy(radioAutoRefresh = nextState) }
        radioJob?.cancel()
        if (nextState) {
            radioJob = viewModelScope.launch {
                while (isActive) {
                    if (isAppInForeground && _uiState.value.currentScreen == AppScreen.RADIO_DEBUG) {
                        performRadioDumpFetch()
                    }
                    delay(2500L)
                }
            }
        }
    }

    fun toggleWebFeedAutoRefresh(enabled: Boolean? = null) {
        val nextState = enabled ?: !_uiState.value.webFeedAutoRefresh
        _uiState.update { it.copy(webFeedAutoRefresh = nextState) }
        webFeedJob?.cancel()
        if (nextState) {
            webFeedJob = viewModelScope.launch {
                while (isActive) {
                    if (isAppInForeground && _uiState.value.currentScreen == AppScreen.RADIO_DEBUG) {
                        performWebFeedFetch()
                    }
                    delay(3000L)
                }
            }
        }
    }
}
