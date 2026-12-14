package com.example.skylight.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skylight.R
import com.example.skylight.data.PiControlClient
import com.example.skylight.data.RadioDebugClient
import com.example.skylight.model.AggregatorPresets
import com.example.skylight.model.RadioAircraft
import com.example.skylight.model.RadioPresetTarget
import com.example.skylight.model.RadioUrlPresets
import com.example.skylight.ui.DebugSourceMode
import com.example.skylight.ui.SkylightControlUiState
import com.example.skylight.ui.components.UrlActiveHelperCaption
import com.example.skylight.ui.components.SkylightScreenHeader
import com.example.skylight.ui.components.UrlPickerTextField
import com.example.skylight.ui.components.UrlPresetChipsRow
import com.example.skylight.ui.theme.AltitudeGold
import com.example.skylight.ui.theme.AltitudeSkyBlue
import com.example.skylight.ui.theme.AltitudeTeal
import com.example.skylight.ui.theme.DeepSpaceSurface
import com.example.skylight.ui.theme.ElevatedCockpitSurface
import com.example.skylight.ui.theme.EmeraldStatus
import com.example.skylight.ui.theme.EmergencyCoral
import com.example.skylight.ui.theme.GridLineBlue
import com.example.skylight.ui.theme.LuminousIce
import com.example.skylight.ui.theme.MutedSlate
import com.example.skylight.ui.theme.ObsidianBlack
import com.example.skylight.ui.theme.TelemetryCyan
import com.example.skylight.ui.theme.skylightSwitchColors
import com.example.skylight.ui.theme.skylightTextFieldColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONException
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RadioDebugScreen(
    uiState: SkylightControlUiState,
    onNavigateBack: () -> Unit,
    onSetDebugMode: (DebugSourceMode) -> Unit,
    onSetRadioUrl: (String) -> Unit,
    onFetchRadio: () -> Unit,
    onToggleAutoRefresh: (Boolean?) -> Unit,
    onSetWebFeedUrl: (String) -> Unit,
    onFetchWebFeed: () -> Unit,
    onToggleWebFeedAutoRefresh: (Boolean?) -> Unit,
    onViewOnSky: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyWithPosition by remember { mutableStateOf(false) }
    var inspectedHex by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val isRadioDump = uiState.debugMode == DebugSourceMode.RADIO_DUMP
    val accentColor = TelemetryCyan
    val snapshot = if (isRadioDump) uiState.radioSnapshot else uiState.webFeedSnapshot
    val currentUrl = if (isRadioDump) uiState.radioUrl else uiState.webFeedUrl
    val onSetUrl = if (isRadioDump) onSetRadioUrl else onSetWebFeedUrl
    val isLoading = if (isRadioDump) uiState.radioLoading else uiState.webFeedLoading
    val currentError = if (isRadioDump) uiState.radioError else uiState.webFeedError
    var endpointExpansion by rememberSaveable(isRadioDump) { mutableStateOf<Boolean?>(null) }
    val endpointExpanded = endpointExpansion ?: (snapshot == null || currentError != null)
    val onFetch = if (isRadioDump) onFetchRadio else onFetchWebFeed
    val autoRefresh = if (isRadioDump) uiState.radioAutoRefresh else uiState.webFeedAutoRefresh
    val onToggleRefresh = if (isRadioDump) onToggleAutoRefresh else onToggleWebFeedAutoRefresh

    val piHost = remember(uiState.piUrl) { PiControlClient.extractHost(uiState.piUrl) }
    val supportsFileRadioUrl = uiState.serverCapabilities.supportsFileRadioUrl
    val activePresets = remember(
        isRadioDump,
        piHost,
        uiState.piUrl,
        supportsFileRadioUrl,
        uiState.config.centerLat,
        uiState.config.centerLon,
        uiState.radarZoomMiles
    ) {
        if (isRadioDump) {
            RadioUrlPresets.forContext(
                host = piHost,
                target = RadioPresetTarget.PHONE_DIRECT,
                supportsFileRadioUrl = supportsFileRadioUrl,
                piBaseUrl = uiState.piUrl
            )
        } else {
            AggregatorPresets.PRESETS.map { preset ->
                preset.copy(
                    url = RadioDebugClient.formatApiUrl(
                        template = preset.url,
                        lat = uiState.config.centerLat,
                        lon = uiState.config.centerLon,
                        distMiles = uiState.radarZoomMiles
                    )
                )
            }
        }
    }

    val aircraft = snapshot?.aircraft ?: emptyList()
    val filteredAircraft = remember(aircraft, searchQuery, onlyWithPosition) {
        aircraft.filter { ac ->
            val matchesSearch = searchQuery.isBlank() ||
                ac.hex.contains(searchQuery, ignoreCase = true) ||
                (ac.flight?.contains(searchQuery, ignoreCase = true) == true) ||
                (ac.squawk?.contains(searchQuery, ignoreCase = true) == true)
            val matchesPos = !onlyWithPosition || ac.hasPosition
            matchesSearch && matchesPos
        }
    }

    val rawJson = snapshot?.rawJson.orEmpty()
    val jsonChunks = remember(rawJson, selectedTab) {
        if (selectedTab != 1 || rawJson.isBlank()) return@remember emptyList<String>()
        val formatted = try {
            JSONObject(rawJson).toString(2)
        } catch (_: JSONException) {
            rawJson
        }
        formatted.lineSequence().chunked(24) { it.joinToString("\n") }.toList()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkylightScreenHeader(
                title = "Aircraft",
                subtitle = if (isRadioDump) "Local receiver" else "Online flight feed",
                status = when {
                    isLoading -> "Fetching"
                    currentError != null -> "Offline"
                    snapshot != null -> "${snapshot.aircraft.size} aircraft"
                    else -> "Ready"
                },
                statusColor = when {
                    isLoading -> AltitudeGold
                    currentError != null -> EmergencyCoral
                    snapshot != null -> EmeraldStatus
                    else -> MutedSlate
                },
            )

            // Unified scrollable body so endpoint controls, stats, tabs, aircraft cards,
            // and raw JSON all scroll cleanly together without cramping or nested scroll traps.
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Mode Selector: Radio Dump vs Web Feed (single-line, 48dp tall)
                item(key = "mode_selector") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = isRadioDump,
                            onClick = { onSetDebugMode(DebugSourceMode.RADIO_DUMP) },
                            label = {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Local Radio",
                                        fontWeight = if (isRadioDump) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TelemetryCyan,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = DeepSpaceSurface,
                                labelColor = LuminousIce
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("debug_mode_radio_chip")
                        )
                        FilterChip(
                            selected = !isRadioDump,
                            onClick = { onSetDebugMode(DebugSourceMode.WEB_FEED) },
                            label = {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Online Feed",
                                        fontWeight = if (!isRadioDump) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TelemetryCyan,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = DeepSpaceSurface,
                                labelColor = LuminousIce
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("debug_mode_web_chip")
                        )
                    }
                }

                // Collapsible Endpoint Configuration Card with Skylight URL Picker
                item(key = "endpoint_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DeepSpaceSurface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .border(1.dp, GridLineBlue, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .clickable { endpointExpansion = !endpointExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isRadioDump) {
                                            "Receiver feed"
                                        } else {
                                            "Online feed endpoint"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LuminousIce,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!endpointExpanded) {
                                        Text(
                                            text = currentUrl,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = MutedSlate,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!endpointExpanded) {
                                        IconButton(
                                            onClick = onFetch,
                                            enabled = !isLoading,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("radio_quick_fetch_button")
                                        ) {
                                            if (isLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = accentColor
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = stringResource(R.string.btn_radio_fetch),
                                                    tint = accentColor
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { endpointExpansion = !endpointExpanded },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("toggle_endpoint_card_button")
                                    ) {
                                        Icon(
                                            imageVector = if (endpointExpanded) {
                                                Icons.Default.KeyboardArrowUp
                                            } else {
                                                Icons.Default.KeyboardArrowDown
                                            },
                                            contentDescription = if (endpointExpanded) {
                                                "Collapse endpoint controls"
                                            } else {
                                                "Expand endpoint controls"
                                            },
                                            tint = MutedSlate
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = endpointExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UrlPickerTextField(
                                            value = currentUrl,
                                            onValueChange = onSetUrl,
                                            presets = activePresets,
                                            onSelectPreset = { preset ->
                                                onSetUrl(preset.url)
                                                onFetch()
                                            },
                                            placeholder = if (isRadioDump) {
                                                if (supportsFileRadioUrl) {
                                                    "${uiState.piUrl.trim().removeSuffix("/")}/api/aircraft"
                                                } else {
                                                    RadioDebugClient.DEFAULT_RADIO_URL
                                                }
                                            } else {
                                                "https://opendata.adsb.fi/api/v3/lat/.../lon/.../dist/..."
                                            },
                                            accentColor = accentColor,
                                            fieldTestTag = "debug_endpoint_url_input",
                                            pickerTestTag = "debug_endpoint_url_picker",
                                            modifier = Modifier.weight(1f)
                                        )

                                        Button(
                                            onClick = onFetch,
                                            enabled = !isLoading,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = accentColor,
                                                contentColor = ObsidianBlack
                                            ),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .heightIn(min = 52.dp)
                                                .testTag("radio_fetch_button")
                                        ) {
                                            if (isLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = ObsidianBlack
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.btn_radio_fetch),
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    UrlActiveHelperCaption(
                                        currentUrl = currentUrl,
                                        presets = activePresets,
                                        customHelperText = if (isRadioDump) {
                                            "Custom feed — expects standard dump1090 or readsb aircraft.json."
                                        } else {
                                            "Custom feed — expects flight JSON with an aircraft or ac list."
                                        },
                                        accentColor = accentColor
                                    )

                                    UrlPresetChipsRow(
                                        currentUrl = currentUrl,
                                        presets = activePresets,
                                        onSelectPreset = { preset ->
                                            onSetUrl(preset.url)
                                            onFetch()
                                        },
                                        accentColor = accentColor,
                                        tagPrefix = if (isRadioDump) "debug_radio_preset" else "debug_web_preset"
                                    )

                                    // Full-row clickable Auto-Refresh Toggle
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onToggleRefresh(!autoRefresh) }
                                            .padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.btn_radio_auto_refresh),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = LuminousIce
                                            )
                                            Text(
                                                text = if (isRadioDump) {
                                                    "Refreshes your local radio feed every 2.5 seconds."
                                                } else {
                                                    "Refreshes the online flight feed every 3 seconds."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedSlate,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Switch(
                                            checked = autoRefresh,
                                            onCheckedChange = { onToggleRefresh(it) },
                                            colors = skylightSwitchColors(accentColor),
                                            modifier = Modifier.testTag("radio_auto_refresh_toggle")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Error display with diagnostic hint
                if (currentError != null) {
                    item(key = "error_banner") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = EmergencyCoral.copy(alpha = 0.15f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .border(1.dp, EmergencyCoral.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .testTag("radio_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = EmergencyCoral,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Failed to load telemetry: $currentError",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EmergencyCoral,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (isRadioDump && currentUrl.contains("localhost")) {
                                        Text(
                                            text = "Tip: Pick a LAN preset above or use 10.0.2.2:8080 inside an emulator.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlate
                                        )
                                    } else if (isRadioDump && (currentUrl.contains(":8080") || currentUrl.startsWith("file:", ignoreCase = true))) {
                                        Text(
                                            text = "Tip: Newer Pi installs read dump1090 via file:// with no :8080 server — pick the Skylight Pi (/api/aircraft) preset above.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlate
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab Selector: Aircraft Telemetry vs Raw JSON
                item(key = "tab_row") {
                    SecondaryTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = DeepSpaceSurface,
                        contentColor = accentColor,
                        indicator = {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(selectedTab),
                                color = accentColor,
                                height = 3.dp
                            )
                        },
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, GridLineBlue, RoundedCornerShape(10.dp))
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = {
                                Text(
                                    text = "${stringResource(R.string.tab_aircraft_list)} (${snapshot?.aircraft?.size ?: 0})",
                                    fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tab_aircraft_telemetry")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = {
                                Text(
                                    text = stringResource(R.string.tab_raw_json),
                                    fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tab_raw_json")
                        )
                    }
                }

                // Tab content rendered directly in the unified LazyColumn
                if (selectedTab == 0) {
                    // Filter & Search Controls
                    item(key = "aircraft_search") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.search_aircraft_hint),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MutedSlate,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                singleLine = true,
                                colors = skylightTextFieldColors(accentColor),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("aircraft_search_input")
                            )

                            FilterChip(
                                selected = onlyWithPosition,
                                onClick = { onlyWithPosition = !onlyWithPosition },
                                label = {
                                    Text(
                                        text = "GPS Only",
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TelemetryCyan,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ElevatedCockpitSurface,
                                    labelColor = LuminousIce
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("filter_gps_only_chip")
                            )
                        }
                    }

                    if (filteredAircraft.isEmpty()) {
                        item(key = "aircraft_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DeepSpaceSurface)
                                    .border(1.dp, GridLineBlue, RoundedCornerShape(12.dp))
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MutedSlate,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_aircraft),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSlate
                                    )
                                    if (snapshot == null) {
                                        Text(
                                            text = "Tap Fetch or pick a preset above",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = filteredAircraft,
                            key = { index, ac -> "ac_${ac.hex}_$index" }
                        ) { _, ac ->
                            RadioAircraftCard(
                                ac = ac,
                                onClick = { inspectedHex = ac.hex },
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                    }
                } else {
                    // Radio Stats Pill Row (crisp labels that fit 360dp without clipping)
                    item(key = "stats_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RadioStatPill(
                                label = "Messages",
                                value = snapshot?.totalMessages?.toString() ?: "—",
                                modifier = Modifier.weight(1f)
                            )
                            RadioStatPill(
                                label = "Aircraft",
                                value = snapshot?.totalCount?.toString() ?: "0",
                                modifier = Modifier.weight(1f)
                            )
                            RadioStatPill(
                                label = "GPS",
                                value = snapshot?.positionedCount?.toString() ?: "0",
                                modifier = Modifier.weight(1f)
                            )
                            RadioStatPill(
                                label = "RSSI (dB)",
                                value = snapshot?.averageRssi?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Raw JSON Inspector Toolbar
                    item(key = "json_toolbar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val timestampText = snapshot?.let {
                                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(it.fetchTimestampMillis))
                            } ?: "—"
                            Text(
                                text = if (rawJson.isBlank()) "No response" else "Received $timestampText · ${rawJson.toByteArray().size} B",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Button(
                                enabled = rawJson.isNotBlank(),
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Skylight JSON", rawJson))
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.msg_json_copied),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElevatedCockpitSurface,
                                    contentColor = TelemetryCyan
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_raw_json_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.btn_copy_json),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Raw JSON rendered in seamless lazy chunks directly in the unified LazyColumn
                    // (no nested scrollable inside SelectionContainer, so vertical scrolling is always smooth).
                    itemsIndexed(
                        items = jsonChunks,
                        key = { index, _ -> "json_chunk_$index" }
                    ) { index, chunk ->
                        val isFirst = index == 0
                        val isLast = index == jsonChunks.lastIndex
                        val chunkShape = RoundedCornerShape(
                            topStart = if (isFirst) 12.dp else 0.dp,
                            topEnd = if (isFirst) 12.dp else 0.dp,
                            bottomStart = if (isLast) 12.dp else 0.dp,
                            bottomEnd = if (isLast) 12.dp else 0.dp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(chunkShape)
                                .background(DeepSpaceSurface)
                                .drawBehind {
                                    val strokePx = 1.dp.toPx()
                                    val half = strokePx / 2f
                                    // Left & right edges for continuous card frame
                                    drawLine(
                                        color = GridLineBlue,
                                        start = Offset(half, 0f),
                                        end = Offset(half, size.height),
                                        strokeWidth = strokePx
                                    )
                                    drawLine(
                                        color = GridLineBlue,
                                        start = Offset(size.width - half, 0f),
                                        end = Offset(size.width - half, size.height),
                                        strokeWidth = strokePx
                                    )
                                    if (isFirst) {
                                        drawLine(
                                            color = GridLineBlue,
                                            start = Offset(0f, half),
                                            end = Offset(size.width, half),
                                            strokeWidth = strokePx
                                        )
                                    }
                                    if (isLast) {
                                        drawLine(
                                            color = GridLineBlue,
                                            start = Offset(0f, size.height - half),
                                            end = Offset(size.width, size.height - half),
                                            strokeWidth = strokePx
                                        )
                                    }
                                }
                                .padding(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = if (isFirst) 12.dp else 0.dp,
                                    bottom = if (isLast) 12.dp else 0.dp
                                )
                                .then(if (isFirst) Modifier.testTag("raw_json_text_view") else Modifier)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = chunk,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = LuminousIce,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val inspectedAircraft = remember(inspectedHex, snapshot) {
        val target = inspectedHex ?: return@remember null
        snapshot?.aircraft?.firstOrNull { it.hex.equals(target, ignoreCase = true) }
    }
    if (inspectedAircraft != null) {
        AircraftDetailSheet(
            ac = inspectedAircraft,
            onDismiss = { inspectedHex = null },
            onViewOnSky = {
                val hex = inspectedAircraft.hex
                inspectedHex = null
                onViewOnSky(hex)
            },
            onCopyCallsign = {
                val label = inspectedAircraft.displayCallsign
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Aircraft", label))
                Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AircraftDetailSheet(
    ac: RadioAircraft,
    onDismiss: () -> Unit,
    onViewOnSky: () -> Unit,
    onCopyCallsign: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepSpaceSurface,
        contentColor = LuminousIce
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .testTag("aircraft_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ac.displayCallsign,
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (ac.isEmergency) EmergencyCoral else LuminousIce
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = ElevatedCockpitSurface,
                            modifier = Modifier.border(0.5.dp, GridLineBlue, RoundedCornerShape(4.dp))
                        ) {
                            Text(
                                text = ac.hex.uppercase(),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val subtitleParts = listOfNotNull(
                        ac.airlineName?.takeIf { it.isNotBlank() },
                        ac.aircraftType?.takeIf { it.isNotBlank() },
                        ac.registration?.takeIf { it.isNotBlank() }
                    )
                    if (subtitleParts.isNotEmpty()) {
                        Text(
                            text = subtitleParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
                TextButton(onClick = onDismiss) { Text("Done") }
            }

            if (!ac.originCode.isNullOrBlank() || !ac.destCode.isNullOrBlank()) {
                val route = listOfNotNull(
                    ac.originCode?.takeIf { it.isNotBlank() },
                    ac.destCode?.takeIf { it.isNotBlank() }
                ).joinToString(" → ")
                val routeMeta = listOfNotNull(
                    ac.destName?.takeIf { it.isNotBlank() },
                    ac.destDistanceNm?.let { "${it.toInt()} nm" },
                    ac.destLocalTime?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElevatedCockpitSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = route,
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = TelemetryCyan
                        )
                        if (routeMeta.isNotBlank()) {
                            Text(
                                text = routeMeta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = GridLineBlue.copy(alpha = 0.6f))

            val alt = ac.altBaro ?: ac.altGeom
            val altText = when {
                ac.isOnGround -> "On ground"
                alt != null -> {
                    val rate = ac.baroRateFpm?.let {
                        val sign = if (it >= 0) "+" else ""
                        " ($sign$it fpm)"
                    }.orEmpty()
                    "$alt ft$rate"
                }
                else -> "—"
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AircraftDetailStat("Altitude", altText, AltitudeSkyBlue)
                AircraftDetailStat("Speed", ac.groundSpeedKt?.let { "${it.toInt()} kt" } ?: "—", AltitudeTeal)
                AircraftDetailStat("Track", ac.trackDeg?.let { "${it.toInt()}°" } ?: "—", LuminousIce)
                AircraftDetailStat(
                    "Squawk",
                    ac.squawk ?: "—",
                    if (ac.isEmergency) EmergencyCoral else LuminousIce
                )
                AircraftDetailStat(
                    "Signal",
                    ac.rssiDb?.let { String.format(Locale.US, "%.1f dB", it) } ?: "—",
                    MutedSlate
                )
                AircraftDetailStat(
                    "Last seen",
                    "${String.format(Locale.US, "%.1fs", ac.seenSec ?: 0.0)} (${ac.messages ?: 0} msgs)",
                    MutedSlate
                )
            }

            if (ac.hasPosition) {
                Text(
                    text = String.format(Locale.US, "Position: %.4f, %.4f (NIC %d)", ac.lat, ac.lon, ac.nic ?: 0),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MutedSlate
                )
            } else {
                Text(
                    text = "No GPS position reported for this aircraft yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onViewOnSky,
                    enabled = ac.hasPosition,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelemetryCyan,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("aircraft_detail_view_sky")
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View on Sky", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onCopyCallsign,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("aircraft_detail_copy_callsign")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = TelemetryCyan
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy callsign", color = LuminousIce, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun AircraftDetailStat(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun RadioStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DeepSpaceSurface,
        modifier = modifier.border(1.dp, GridLineBlue, RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = LuminousIce,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadioAircraftCard(
    ac: RadioAircraft,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (ac.isEmergency) EmergencyCoral.copy(alpha = 0.15f)
            else DeepSpaceSurface
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (ac.isEmergency) EmergencyCoral else GridLineBlue,
                RoundedCornerShape(12.dp)
            )
            .testTag("aircraft_card_${ac.hex}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header Row: Callsign, Hex, Squawk & RSSI
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = ac.displayCallsign,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (ac.isEmergency) EmergencyCoral else LuminousIce,
                        maxLines = 1
                    )

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = ElevatedCockpitSurface,
                        modifier = Modifier.border(0.5.dp, GridLineBlue, RoundedCornerShape(4.dp))
                    ) {
                        Text(
                            text = ac.hex.uppercase(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = TelemetryCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (ac.squawk != null) {
                        Text(
                            text = "SQ ${ac.squawk}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = if (ac.isEmergency) EmergencyCoral else MutedSlate
                        )
                    }
                }

                // Signal Strength RSSI
                ac.rssiDb?.let { rssi ->
                    Text(
                        text = String.format(Locale.US, "RSSI %.1f dB", rssi),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            // Metrics row: Altitude, Ground Speed, Track, Messages
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val alt = ac.altBaro ?: ac.altGeom
                Text(
                    text = if (alt != null) "$alt ft" else "Alt: —",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = AltitudeSkyBlue,
                    fontWeight = FontWeight.SemiBold
                )

                ac.groundSpeedKt?.let { gs ->
                    Text(
                        text = "${gs.toInt()} kt",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = AltitudeTeal
                    )
                }

                ac.trackDeg?.let { trk ->
                    Text(
                        text = "Track ${trk.toInt()}°",
                        style = MaterialTheme.typography.bodySmall,
                        color = LuminousIce,
                    )
                }

                Text(
                    text = "${ac.messages ?: 0} msgs · ${String.format(Locale.US, "%.1fs", ac.seenSec ?: 0.0)}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MutedSlate
                )
            }

            // Coordinates row if available
            if (ac.hasPosition) {
                Text(
                    text = String.format(Locale.US, "GPS: %.4f, %.4f (NIC %d)", ac.lat, ac.lon, ac.nic ?: 0),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MutedSlate
                )
            }
        }
    }
}
