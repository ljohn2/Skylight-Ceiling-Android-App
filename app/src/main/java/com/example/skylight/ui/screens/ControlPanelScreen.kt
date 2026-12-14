package com.example.skylight.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.skylight.R
import com.example.skylight.data.PiControlClient
import com.example.skylight.model.AggregatorPresets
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
import com.example.skylight.model.RadioPresetTarget
import com.example.skylight.model.RadioUrlPresets
import com.example.skylight.model.SkylightConfig
import com.example.skylight.model.SpeedUnit
import com.example.skylight.model.ThemeMode
import com.example.skylight.model.UrlPreset
import com.example.skylight.ui.SkylightControlUiState
import com.example.skylight.ui.components.PaletteEditorSection
import com.example.skylight.ui.components.SkylightScreenHeader
import com.example.skylight.ui.components.UrlPickerTextField
import com.example.skylight.ui.components.UrlPresetChipsRow
import com.example.skylight.ui.theme.AltitudeGold
import com.example.skylight.ui.theme.DeepSpaceSurface
import com.example.skylight.ui.theme.ElevatedCockpitSurface
import com.example.skylight.ui.theme.EmeraldStatus
import com.example.skylight.ui.theme.EmergencyCoral
import com.example.skylight.ui.theme.GridLineBlue
import com.example.skylight.ui.theme.LuminousIce
import com.example.skylight.ui.theme.MutedSlate
import com.example.skylight.ui.theme.ObsidianBlack
import com.example.skylight.ui.theme.TelemetryCyan
import com.example.skylight.ui.theme.skylightFilterChipColors
import com.example.skylight.ui.theme.skylightSwitchColors
import com.example.skylight.ui.theme.skylightTextFieldColors
import com.example.skylight.util.CompassAlignHelper
import com.example.skylight.util.DiscoveredPiService
import com.example.skylight.util.PiDiscoveryHelper
import com.example.skylight.util.RadarProjection
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val CONTROL_SECTIONS = listOf(
    "Location",
    "Data Source",
    "Calibration",
    "Visuals",
    "Labels",
    "Filtering",
    "Sky Layer",
    "System"
)

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ControlPanelScreen(
    uiState: SkylightControlUiState,
    onConnectPi: (String) -> Unit,
    onSyncWithPi: () -> Unit,
    onUpdateConfig: ((SkylightConfig) -> SkylightConfig) -> Unit,
    onSwitchSource: (DataSourceType) -> Unit,
    onSearchLocation: (String) -> Unit,
    onImportAirport: (String) -> Unit,
    onSaveProfile: () -> Unit,
    onSwitchProfile: (LocationProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onCenterOnTraffic: () -> Unit,
    onToggleConstellation: (String, Boolean) -> Unit,
    onResetConfig: () -> Unit,
    modifier: Modifier = Modifier,
    onAddSavedUrl: (String) -> Unit = {},
    onRemoveSavedUrl: (String) -> Unit = {},
    onSetPreciseLocation: (Double, Double, Boolean) -> Unit = { _, _, _ -> },
    onShowFeedback: (String) -> Unit = {},
    onDismissFeedback: () -> Unit = {}
) {
    val cfg = uiState.config
    val caps = uiState.serverCapabilities
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val sections = remember(uiState.piConnected) {
        val first = if (uiState.piConnected) listOf("Projector", "Connection")
                    else listOf("Connection", "Projector")
        first + CONTROL_SECTIONS
    }
    val activeSectionIndex by remember(listState, sections) {
        androidx.compose.runtime.derivedStateOf {
            if (!listState.canScrollForward && listState.canScrollBackward) sections.lastIndex
            else listState.firstVisibleItemIndex.coerceIn(sections.indices)
        }
    }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    if (confirmReset) {
        val targetHost = PiControlClient.extractHost(uiState.piUrl)
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Restore default settings?") },
            text = { Text("This resets the projector settings on $targetHost. Scenes saved on this phone stay here.") },
            confirmButton = { TextButton(onClick = {
                confirmReset = false
                onResetConfig()
            }) { Text("Reset projector") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
    var sectionPickerOpen by remember { mutableStateOf(false) }
    var connectionExpanded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var locationExpanded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var sourceExpanded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var lastCommittedPiUrl by rememberSaveable { mutableStateOf(uiState.piUrl) }
    var piUrlDraft by rememberSaveable { mutableStateOf(uiState.piUrl) }

    LaunchedEffect(uiState.piUrl) {
        if (uiState.piUrl != lastCommittedPiUrl) {
            lastCommittedPiUrl = uiState.piUrl
            piUrlDraft = uiState.piUrl
        }
    }


    var locationInput by remember { mutableStateOf("") }
    var latInput by remember {
        mutableStateOf(String.format(Locale.US, "%.4f", cfg.centerLat))
    }
    var lonInput by remember {
        mutableStateOf(String.format(Locale.US, "%.4f", cfg.centerLon))
    }
    var isFetchingGps by remember { mutableStateOf(false) }
    var airportCodeInput by remember(cfg.airport.icao) { mutableStateOf(cfg.airport.icao) }
    var showAddUrlDialog by remember { mutableStateOf(false) }
    var customUrlInput by remember { mutableStateOf("") }
    var activeLocationCancel by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isScanningPi by remember { mutableStateOf(false) }
    var discoveredPis by remember { mutableStateOf<List<DiscoveredPiService>>(emptyList()) }
    var activeDiscoveryCancel by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isAligningCompass by remember { mutableStateOf(false) }
    var activeCompassCancel by remember { mutableStateOf<(() -> Unit)?>(null) }

    val piHost = remember(uiState.piUrl) { PiControlClient.extractHost(uiState.piUrl) }
    val piUrlPresets = remember(uiState.savedUrls) {
        uiState.savedUrls
            .filterNot { PiControlClient.isExcludedUrl(it) }
            .map { saved ->
                val label = if (saved.equals(PiControlClient.DEFAULT_PI_URL, ignoreCase = true)) {
                    "Skylight Pi (Default)"
                } else {
                    PiControlClient.extractHost(saved)
                }
                UrlPreset(label = label, url = saved)
            }
    }
    val radioUrlPresets = remember(piHost, uiState.piUrl, caps.supportsFileRadioUrl) {
        RadioUrlPresets.forContext(
            host = piHost,
            target = RadioPresetTarget.PI_SERVER,
            supportsFileRadioUrl = caps.supportsFileRadioUrl,
            piBaseUrl = uiState.piUrl
        )
    }
    val apiUrlPresets = remember { AggregatorPresets.PRESETS }

    // Sync coordinate inputs from external config changes without clobbering intermediate user typing
    LaunchedEffect(cfg.centerLat) {
        val currentParsed = latInput.trim().toDoubleOrNull()
        if (currentParsed == null || abs(currentParsed - cfg.centerLat) > 1e-4) {
            latInput = String.format(Locale.US, "%.4f", cfg.centerLat)
        }
    }
    LaunchedEffect(cfg.centerLon) {
        val currentParsed = lonInput.trim().toDoubleOrNull()
        if (currentParsed == null || abs(currentParsed - cfg.centerLon) > 1e-4) {
            lonInput = String.format(Locale.US, "%.4f", cfg.centerLon)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeLocationCancel?.invoke()
            activeLocationCancel = null
            activeDiscoveryCancel?.invoke()
            activeDiscoveryCancel = null
            activeCompassCancel?.invoke()
            activeCompassCancel = null
        }
    }

    val applyDeviceLocation: (Location) -> Unit = { loc ->
        activeLocationCancel = null
        isFetchingGps = false
        val latStr = String.format(Locale.US, "%.4f", loc.latitude)
        val lonStr = String.format(Locale.US, "%.4f", loc.longitude)
        latInput = latStr
        lonInput = lonStr
        locationInput = "$latStr, $lonStr"
        onSetPreciseLocation(loc.latitude, loc.longitude, true)
    }

    val fetchDeviceGpsLocation: () -> Unit = {
        activeLocationCancel?.invoke()
        activeLocationCancel = null
        isFetchingGps = true
        activeLocationCancel = fetchCurrentDeviceLocation(
            context = context.applicationContext,
            onSuccess = applyDeviceLocation,
            onError = { errMsg ->
                activeLocationCancel = null
                isFetchingGps = false
                onShowFeedback(errMsg)
            }
        )
    }

    val startPiDiscovery: () -> Unit = {
        activeDiscoveryCancel?.invoke()
        discoveredPis = emptyList()
        isScanningPi = true
        activeDiscoveryCancel = PiDiscoveryHelper.startDiscovery(
            context = context.applicationContext,
            onServiceFound = { service ->
                discoveredPis = (discoveredPis + service)
                    .distinctBy { it.url }
                    .sortedByDescending { it.isSkylightMatch }
            },
            onFinished = { foundCount, err ->
                activeDiscoveryCancel = null
                isScanningPi = false
                if (err != null) {
                    onShowFeedback(err)
                } else if (foundCount == 0) {
                    onShowFeedback("No Skylight Pi found on Wi-Fi. Check power or enter IP manually.")
                } else {
                    onShowFeedback("Found $foundCount device${if (foundCount == 1) "" else "s"} on Wi-Fi")
                }
            }
        )
    }

    val nearbyPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Run discovery either way: mDNS uses nearby Wi-Fi permission, while
        // direct skylight.local and subnet probes work without it.
        startPiDiscovery()
    }

    val requestScanWifi: () -> Unit = {
        val missingPermissions = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.NEARBY_WIFI_DEVICES
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.NEARBY_WIFI_DEVICES)
                }
            }
            if (Build.VERSION.SDK_INT >= 37) {
                val localNetworkPerm = "android.permission.ACCESS_LOCAL_NETWORK"
                if (ContextCompat.checkSelfPermission(
                        context,
                        localNetworkPerm
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(localNetworkPerm)
                }
            }
        }
        if (missingPermissions.isNotEmpty()) {
            nearbyPermissionsLauncher.launch(missingPermissions.toTypedArray())
        } else {
            startPiDiscovery()
        }
    }

    val locationPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            fetchDeviceGpsLocation()
        } else {
            isFetchingGps = false
            onShowFeedback("Allow location access to use your current GPS position.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            // Fixed Top Header + Status Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBlack)
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SkylightScreenHeader(
                    title = "Controls",
                    subtitle = if (uiState.piConnected) {
                        "Connected · ${uiState.status.source.label}"
                    } else {
                        "Connect to your Skylight Pi"
                    },
                    status = if (uiState.piConnected) "${uiState.status.count} aircraft" else "Offline",
                    statusColor = if (uiState.piConnected) EmeraldStatus else MutedSlate,
                )
                Box(modifier = Modifier.fillMaxWidth().testTag("control_section_jump_bar")) {
                    OutlinedButton(
                        onClick = { sectionPickerOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Go to section", color = MutedSlate, modifier = Modifier.weight(1f))
                        Text(sections[activeSectionIndex], color = LuminousIce, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = sectionPickerOpen,
                        onDismissRequest = { sectionPickerOpen = false },
                    ) {
                        sections.forEachIndexed { index, section ->
                            DropdownMenuItem(
                                text = { Text(section, color = if (index == activeSectionIndex) TelemetryCyan else LuminousIce) },
                                onClick = {
                                    sectionPickerOpen = false
                                    when (section) {
                                        "Connection" -> connectionExpanded = true
                                        "Location" -> locationExpanded = true
                                        "Data Source" -> sourceExpanded = true
                                    }
                                    coroutineScope.launch { listState.animateScrollToItem(index) }
                                },
                                modifier = Modifier.testTag(
                                    "jump_section_$index",
                                ),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = GridLineBlue.copy(alpha = 0.6f))

            // Scrollable Control Sections
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Use positional keys for these two rows so reconnecting at the top
                // reveals the projector instead of anchoring the list to Connection.
                fun projector() {
                    item {
                        ProjectorControls(cfg, onUpdateConfig)
                    }
                }
                if (uiState.piConnected) projector()
                item {
                    ControlSectionCard(
                        title = "Connection",
                        subtitle = if (uiState.piConnected) {
                            PiControlClient.extractHost(uiState.piUrl)
                        } else {
                            "Find your Pi or enter its address"
                        },
                        expanded = connectionExpanded ?: !uiState.piConnected,
                        onExpandedChange = { connectionExpanded = it },
                    ) {
                        if (!uiState.piConnected && !uiState.hasEverConnected) {
                            Text(
                                text = "Make sure your phone and Raspberry Pi are on the same Wi-Fi network.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }

                        val draftDiffers = piUrlDraft.trim().removeSuffix("/") != uiState.piUrl.trim().removeSuffix("/")
                        val connectButtonLabel = when {
                            draftDiffers || (!uiState.piConnected && !uiState.hasEverConnected) -> "Connect"
                            !uiState.piConnected -> "Reconnect"
                            else -> stringResource(R.string.btn_connect_pi)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UrlPickerTextField(
                                value = piUrlDraft,
                                onValueChange = { piUrlDraft = it },
                                presets = piUrlPresets,
                                onSelectPreset = { preset ->
                                    piUrlDraft = preset.url
                                    onConnectPi(preset.url)
                                },
                                label = stringResource(R.string.label_pi_host),
                                placeholder = PiControlClient.DEFAULT_PI_URL,
                                fieldTestTag = "pi_url_input",
                                pickerTestTag = "pi_url_picker_button",
                                addCustomLabel = stringResource(R.string.btn_add_saved_url),
                                onAddCustom = {
                                    val candidate = piUrlDraft.trim()
                                    customUrlInput = if (
                                        candidate.isNotBlank() &&
                                        candidate !in uiState.savedUrls &&
                                        !PiControlClient.isExcludedUrl(candidate)
                                    ) {
                                        candidate
                                    } else {
                                        "http://"
                                    }
                                    showAddUrlDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            )

                            Button(
                                onClick = {
                                    if (draftDiffers) {
                                        onConnectPi(piUrlDraft)
                                    } else {
                                        onSyncWithPi()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TelemetryCyan,
                                    contentColor = ObsidianBlack
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("sync_pi_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = connectButtonLabel,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.label_saved_urls).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate
                                )

                                val currentTrimmed = PiControlClient.validatedAddress(piUrlDraft).orEmpty()
                                if (currentTrimmed.isNotBlank() &&
                                    currentTrimmed !in uiState.savedUrls &&
                                    !PiControlClient.isExcludedUrl(currentTrimmed)
                                ) {
                                    TextButton(
                                        onClick = { onAddSavedUrl(currentTrimmed) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("save_current_url_btn")
                                    ) {
                                        Text(
                                            text = "+ Save Address",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AltitudeGold,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.savedUrls.filterNot { PiControlClient.isExcludedUrl(it) }.forEach { savedUrl ->
                                    val isSelectedUrl = uiState.piUrl.trim().removeSuffix("/") == savedUrl
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        FilterChip(
                                            selected = isSelectedUrl,
                                            onClick = {
                                                piUrlDraft = savedUrl
                                                onConnectPi(savedUrl)
                                            },
                                            label = {
                                                Text(
                                                    text = savedUrl,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = skylightFilterChipColors(),
                                            modifier = Modifier
                                                .widthIn(max = 260.dp)
                                                .heightIn(min = 40.dp)
                                                .testTag(
                                                    "pi_url_preset_${savedUrl.replace(Regex("[^a-zA-Z0-9]"), "_")}"
                                                )
                                        )
                                        if (uiState.savedUrls.size > 1) {
                                            IconButton(
                                                onClick = { onRemoveSavedUrl(savedUrl) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag(
                                                        "remove_url_${savedUrl.replace(Regex("[^a-zA-Z0-9]"), "_")}"
                                                    )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove $savedUrl",
                                                    tint = MutedSlate,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                AssistChip(
                                    onClick = {
                                        val candidate = piUrlDraft.trim()
                                        customUrlInput = if (
                                            candidate.isNotBlank() &&
                                            candidate !in uiState.savedUrls &&
                                            !PiControlClient.isExcludedUrl(candidate)
                                        ) {
                                            candidate
                                        } else {
                                            "http://"
                                        }
                                        showAddUrlDialog = true
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.btn_add_saved_url),
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = TelemetryCyan
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = ElevatedCockpitSurface,
                                        labelColor = TelemetryCyan
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("add_custom_url_chip")
                                )

                                AssistChip(
                                    onClick = {
                                        if (isScanningPi) {
                                            activeDiscoveryCancel?.invoke()
                                            activeDiscoveryCancel = null
                                            isScanningPi = false
                                        } else {
                                            requestScanWifi()
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (isScanningPi) "Scanning Wi-Fi…" else "Scan Wi-Fi",
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (isScanningPi) AltitudeGold else TelemetryCyan
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = ElevatedCockpitSurface,
                                        labelColor = if (isScanningPi) AltitudeGold else TelemetryCyan
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("scan_wifi_pi_chip")
                                )
                            }

                            if (discoveredPis.isNotEmpty()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "DISCOVERED ON WI-FI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldStatus
                                    )
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        discoveredPis.forEach { svc ->
                                            AssistChip(
                                                onClick = {
                                                    onAddSavedUrl(svc.url)
                                                    piUrlDraft = svc.url
                                                    onConnectPi(svc.url)
                                                },
                                                label = {
                                                    val tag = if (svc.isSkylightMatch) "Skylight · " else ""
                                                    Text(
                                                        text = "$tag${svc.name} (${svc.url.removePrefix("http://")})",
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = if (svc.isSkylightMatch) {
                                                        EmeraldStatus.copy(alpha = 0.16f)
                                                    } else {
                                                        ElevatedCockpitSurface
                                                    },
                                                    labelColor = if (svc.isSkylightMatch) EmeraldStatus else LuminousIce
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 40.dp)
                                                    .testTag("discovered_pi_${svc.url.replace(Regex("[^a-zA-Z0-9]"), "_")}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!uiState.status.message.isNullOrBlank()) {
                            Text(
                                text = uiState.status.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.status.ok) EmeraldStatus else EmergencyCoral
                            )
                        }

                        if (!uiState.piConnectionMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ElevatedCockpitSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = uiState.piConnectionMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.piConnected) EmeraldStatus else MutedSlate,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }

                if (!uiState.piConnected) projector()

                // Location & Runways Section
                item(key = "section_location") {
                    ControlSectionCard(
                        title = "Location and runways",
                        subtitle = "${cfg.locationName} · ${cfg.airport.icao}".trimEnd(' ', '·'),
                        expanded = locationExpanded ?: !uiState.piConnected,
                        onExpandedChange = { locationExpanded = it },
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElevatedCockpitSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = cfg.locationName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LuminousIce
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.4f°, %.4f° · %s (%s)",
                                        cfg.centerLat,
                                        cfg.centerLon,
                                        cfg.airport.icao,
                                        cfg.airport.name
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TelemetryCyan,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        val latitude = latInput.trim().toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
                        val longitude = lonInput.trim().toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
                        val focus = androidx.compose.ui.platform.LocalFocusManager.current
                        // Latitude & Longitude coordinate fields
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = latInput,
                                onValueChange = { latInput = it },
                                isError = latitude == null,
                                label = { Text(stringResource(R.string.label_latitude)) },
                                placeholder = { Text("37.6213") },
                                singleLine = true,
                                colors = skylightTextFieldColors(),
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    autoCorrectEnabled = false
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("latitude_input")
                            )
                            OutlinedTextField(
                                value = lonInput,
                                onValueChange = { lonInput = it },
                                isError = longitude == null,
                                label = { Text(stringResource(R.string.label_longitude)) },
                                placeholder = { Text("-122.3790") },
                                singleLine = true,
                                colors = skylightTextFieldColors(),
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    autoCorrectEnabled = false
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("longitude_input")
                            )
                        }

                        if (latitude == null || longitude == null) {
                            Text("Latitude must be between -90 and 90, longitude between -180 and 180.",
                                color = EmergencyCoral, style = MaterialTheme.typography.bodySmall)
                        } else if (abs(latitude - cfg.centerLat) > 0.00005 || abs(longitude - cfg.centerLon) > 0.00005) {
                            Button(
                                onClick = {
                                    focus.clearFocus()
                                    onSetPreciseLocation(latitude, longitude, false)
                                },
                                modifier = Modifier.fillMaxWidth().testTag("apply_coordinates")
                            ) { Text("Apply coordinates") }
                        }

                        Button(
                            onClick = {
                                val hasFine = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val hasCoarse = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED

                                if (hasFine || hasCoarse) {
                                    fetchDeviceGpsLocation()
                                } else {
                                    locationPermissionsLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TelemetryCyan,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("precise_location_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isFetchingGps) "Finding your location…" else stringResource(R.string.btn_precise_location),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = locationInput,
                                onValueChange = { locationInput = it },
                                placeholder = { Text("Search city, airport, or coordinates", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                colors = skylightTextFieldColors(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("location_search_input")
                            )
                            Button(
                                onClick = { onSearchLocation(locationInput) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TelemetryCyan,
                                    contentColor = ObsidianBlack
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("location_search_button")
                            ) {
                                Text("Set", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSaveProfile,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("save_profile_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.btn_save_profile),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                            OutlinedButton(
                                onClick = onCenterOnTraffic,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("center_traffic_button")
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.btn_center_traffic),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }

                        if (cfg.locationProfiles.isNotEmpty()) {
                            Text(
                                text = "Saved Places",
                                style = MaterialTheme.typography.labelLarge,
                                color = AltitudeGold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                cfg.locationProfiles.forEach { profile ->
                                    val isActive = abs(profile.lat - cfg.centerLat) < 1e-4 &&
                                        abs(profile.lon - cfg.centerLon) < 1e-4
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AssistChip(
                                            onClick = { onSwitchProfile(profile) },
                                            label = { Text(profile.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = if (isActive) {
                                                    TelemetryCyan.copy(alpha = 0.22f)
                                                } else {
                                                    ElevatedCockpitSurface
                                                },
                                                labelColor = if (isActive) TelemetryCyan else LuminousIce
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 40.dp)
                                                .testTag("profile_chip_${profile.id}")
                                        )
                                        if (cfg.locationProfiles.size > 1) {
                                            IconButton(
                                                onClick = { onDeleteProfile(profile.id) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("delete_profile_${profile.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove ${profile.name}",
                                                    tint = MutedSlate,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        LabeledSlider(
                            label = "Viewing Radius",
                            description = "How far around your home location to track planes.",
                            valueText = RadarProjection.formatRadiusFromMiles(cfg.radiusMiles, cfg.distanceUnit),
                            value = cfg.radiusMiles.toFloat(),
                            onValueChange = { r -> onUpdateConfig { it.copy(radiusMiles = (r * 10).roundToInt() / 10.0) } },
                            valueRange = 1f..50f,
                            tag = "radius_slider"
                        )

                        HorizontalDivider(color = GridLineBlue)

                        ControlToggleRow(
                            label = stringResource(R.string.label_airport_runways),
                            description = "Draws nearby airport runway lines on the map.",
                            checked = cfg.showAirport,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showAirport = v) } },
                            tag = "toggle_airport_runways"
                        )

                        if (cfg.showAirport && caps.supports(ConfigFeatureKeys.RUNWAY_SIZE_SCALE)) {
                            LabeledSlider(
                                label = "Runway Glyph Size",
                                description = "Scale multiplier for drawn runway geometry.",
                                valueText = String.format(Locale.US, "%.1f×", cfg.runwaySizeScale),
                                value = cfg.runwaySizeScale,
                                onValueChange = { s ->
                                    onUpdateConfig { it.copy(runwaySizeScale = (s * 10f).roundToInt() / 10f) }
                                },
                                valueRange = 0.2f..5.0f,
                                tag = "runway_size_scale_slider"
                            )
                        }
                        if (cfg.showAirport && caps.supports(ConfigFeatureKeys.AIRPORT_LABEL_SIZE_PX)) {
                            LabeledSlider(
                                label = "Airport Label Size",
                                description = "Font size for the airport code at the runways.",
                                valueText = "${cfg.airportLabelSizePx} px",
                                value = cfg.airportLabelSizePx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(airportLabelSizePx = px.roundToInt()) }
                                },
                                valueRange = 6f..40f,
                                tag = "airport_label_size_slider"
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = airportCodeInput,
                                onValueChange = { airportCodeInput = it },
                                label = { Text("Airport Code", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("KSFO, EGLL, KJFK…") },
                                singleLine = true,
                                colors = skylightTextFieldColors(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("airport_code_input")
                            )
                            OutlinedButton(
                                onClick = { onImportAirport(airportCodeInput) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("import_airport_button")
                            ) {
                                Text(stringResource(R.string.btn_import_runways), maxLines = 1)
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AirportsCatalog.ALL.forEach { ap ->
                                AssistChip(
                                    onClick = {
                                        airportCodeInput = ap.icao
                                        onImportAirport(ap.icao)
                                    },
                                    label = { Text("${ap.name} (${ap.icao})", maxLines = 1) },
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("quick_airport_${ap.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Source Section (Local Radio vs Online Feed + Skylight GitHub URL Pickers)
                item(key = "section_source") {
                    ControlSectionCard(
                        title = "Flight data source",
                        subtitle = if (uiState.piConnected) uiState.status.source.label else
                            "Choose the Pi’s radio receiver or an online feed",
                        expanded = sourceExpanded ?: !uiState.piConnected,
                        onExpandedChange = { sourceExpanded = it },
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DataSourceType.entries.forEach { src ->
                                FilterChip(
                                    selected = uiState.status.source == src,
                                    onClick = { onSwitchSource(src) },
                                    label = { Text(src.label, maxLines = 1) },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("source_chip_${src.wireValue}")
                                )
                            }
                        }

                        Text(
                            text = when (uiState.status.source) {
                                DataSourceType.RADIO -> "Reads nearby planes directly from your Pi's USB radio—works offline."
                                DataSourceType.API -> "Loads nearby flights over the internet from a free public feed."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )

                        HorizontalDivider(color = GridLineBlue.copy(alpha = 0.6f))

                        Text(
                            text = "Local Radio URL",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )

                        UrlPickerTextField(
                            value = cfg.radioUrl,
                            onValueChange = { u -> onUpdateConfig { it.copy(radioUrl = u) } },
                            presets = radioUrlPresets,
                            onSelectPreset = { preset ->
                                onUpdateConfig { it.copy(radioUrl = preset.url) }
                            },
                            label = "Receiver Feed URL",
                            placeholder = if (caps.supportsFileRadioUrl) {
                                RadioUrlPresets.DIRECT_FILE_RADIO_URL
                            } else {
                                "http://localhost:8080/data/aircraft.json"
                            },
                            fieldTestTag = "radio_url_input",
                            pickerTestTag = "radio_url_picker_button",
                            showHelperCaption = true,
                            customHelperText = if (caps.supportsFileRadioUrl) {
                                "Custom feed — supports local file://*.json paths or dump1090 / readsb HTTP URLs."
                            } else {
                                "Custom feed — expects standard dump1090 or readsb aircraft.json."
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        UrlPresetChipsRow(
                            currentUrl = cfg.radioUrl,
                            presets = radioUrlPresets,
                            onSelectPreset = { preset ->
                                onUpdateConfig { it.copy(radioUrl = preset.url) }
                            },
                            tagPrefix = "radio_preset"
                        )

                        HorizontalDivider(color = GridLineBlue.copy(alpha = 0.6f))

                        Text(
                            text = "Online Flight Feed URL",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )

                        UrlPickerTextField(
                            value = cfg.apiUrl,
                            onValueChange = { u -> onUpdateConfig { it.copy(apiUrl = u) } },
                            presets = apiUrlPresets,
                            onSelectPreset = { preset ->
                                onUpdateConfig { it.copy(apiUrl = preset.url) }
                            },
                            label = "Feed URL Template",
                            placeholder = "https://opendata.adsb.fi/api/v3/lat/{lat}/lon/{lon}/dist/{r}",
                            fieldTestTag = "api_url_input",
                            pickerTestTag = "api_url_picker_button",
                            showHelperCaption = true,
                            customHelperText = "Custom feed — supports {lat}, {lon}, and {r} radius placeholders.",
                            modifier = Modifier.fillMaxWidth()
                        )

                        UrlPresetChipsRow(
                            currentUrl = cfg.apiUrl,
                            presets = apiUrlPresets,
                            onSelectPreset = { preset ->
                                onUpdateConfig { it.copy(apiUrl = preset.url) }
                            },
                            tagPrefix = "aggregator_preset"
                        )
                    }
                }

                // Calibration & Projection Section
                item(key = "section_calibration") {
                    ControlSectionCard(
                        title = "Calibration",
                        subtitle = "Align the projection with your ceiling and room orientation."
                    ) {
                        LabeledSlider(
                            label = "Compass Rotation",
                            description = "Rotate the map so North lines up with your room.",
                            valueText = "${cfg.rotationDeg.roundToInt()}°",
                            value = cfg.rotationDeg,
                            onValueChange = { deg -> onUpdateConfig { it.copy(rotationDeg = deg.roundToInt().toFloat()) } },
                            valueRange = 0f..360f,
                            tag = "rotation_slider"
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0f, 90f, 180f, 270f).forEach { presetDeg ->
                                FilterChip(
                                    selected = abs(cfg.rotationDeg - presetDeg) < 0.5f,
                                    onClick = { onUpdateConfig { it.copy(rotationDeg = presetDeg) } },
                                    label = { Text("${presetDeg.roundToInt()}°") },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("rotation_preset_${presetDeg.roundToInt()}")
                                )
                            }

                            AssistChip(
                                onClick = {
                                    activeCompassCancel?.invoke()
                                    isAligningCompass = true
                                    activeCompassCancel = CompassAlignHelper.readCompassHeading(
                                        context = context.applicationContext,
                                        onHeading = { azimuthDeg ->
                                            activeCompassCancel = null
                                            isAligningCompass = false
                                            onUpdateConfig { it.copy(rotationDeg = azimuthDeg) }
                                            onShowFeedback("Aligned rotation to phone compass (${azimuthDeg.roundToInt()}°)")
                                        },
                                        onError = { errMsg ->
                                            activeCompassCancel = null
                                            isAligningCompass = false
                                            onShowFeedback(errMsg)
                                        }
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (isAligningCompass) "Reading Compass…" else "Match Compass",
                                        maxLines = 1
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = TelemetryCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = ElevatedCockpitSurface,
                                    labelColor = TelemetryCyan
                                ),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("compass_align_button")
                            )
                        }

                        LabeledSlider(
                            label = "Label Angle",
                            description = "Rotate flight labels so they read upright from where you watch.",
                            valueText = "${cfg.labelRotationDeg.roundToInt()}°",
                            value = cfg.labelRotationDeg,
                            onValueChange = { deg -> onUpdateConfig { it.copy(labelRotationDeg = deg.roundToInt().toFloat()) } },
                            valueRange = 0f..360f,
                            tag = "label_rotation_slider"
                        )

                        ControlToggleRow(
                            label = stringResource(R.string.label_mirror_x),
                            description = "Flips left and right so ceiling projection matches the real sky.",
                            checked = cfg.mirrorX,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(mirrorX = v) } },
                            tag = "toggle_mirror_x"
                        )
                        ControlToggleRow(
                            label = stringResource(R.string.label_mirror_y),
                            description = "Flips top and bottom for inverted or rear-mounted projectors.",
                            checked = cfg.mirrorY,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(mirrorY = v) } },
                            tag = "toggle_mirror_y"
                        )
                        ControlToggleRow(
                            label = stringResource(R.string.label_show_hud),
                            description = "Shows crosshairs and compass readouts on the projector.",
                            checked = cfg.showHud,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showHud = v) } },
                            tag = "toggle_show_hud"
                        )
                        if (cfg.showHud && caps.supports(ConfigFeatureKeys.HUD_TEXT_SIZE_PX)) {
                            LabeledSlider(
                                label = "HUD Text Size",
                                description = "Font size for the on-screen HUD bar on the display.",
                                valueText = "${cfg.hudTextSizePx} px",
                                value = cfg.hudTextSizePx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(hudTextSizePx = px.roundToInt()) }
                                },
                                valueRange = 8f..28f,
                                tag = "hud_text_size_slider"
                            )
                        }
                    }
                }

                // Visuals & Theme Section
                item(key = "section_visuals") {
                    ControlSectionCard(
                        title = "Visuals and theme",
                        subtitle = "Choose a projector theme, icon size, trail length and colors."
                    ) {
                        Text(
                            text = "Projector theme",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { th ->
                                FilterChip(
                                    selected = cfg.theme == th,
                                    onClick = { onUpdateConfig { it.copy(theme = th) } },
                                    label = { Text(th.label, maxLines = 1) },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("theme_chip_${th.wireValue}")
                                )
                            }
                        }
                        Text(
                            text = when (cfg.theme) {
                                ThemeMode.AMBIENT -> "Soft, low-glare colors made for dark rooms."
                                ThemeMode.TELEMETRY -> "High-contrast cyan and gold highlighting flight data."
                                ThemeMode.FOCUS -> "Minimal look that keeps attention on the nearest planes."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )

                        LabeledSlider(
                            label = "Aircraft Glyph Size",
                            description = "Scales aircraft icons on Sky and the Pi display.",
                            valueText = "${cfg.glyphSizePx} px",
                            value = cfg.glyphSizePx.toFloat(),
                            onValueChange = { px -> onUpdateConfig { it.copy(glyphSizePx = px.roundToInt()) } },
                            valueRange = 6f..40f,
                            tag = "glyph_size_slider"
                        )

                        if (caps.supports(ConfigFeatureKeys.FOCUS_TEXT_SIZE_PX)) {
                            LabeledSlider(
                                label = "Focus Panel Text Size",
                                description = "Font size for the bottom-left readout in Focus theme.",
                                valueText = "${cfg.focusTextSizePx} px",
                                value = cfg.focusTextSizePx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(focusTextSizePx = px.roundToInt()) }
                                },
                                valueRange = 16f..64f,
                                tag = "focus_text_size_slider"
                            )
                        }

                        LabeledSlider(
                            label = "Flight Trails",
                            description = "Seconds of flight path shown behind each plane.",
                            valueText = "${cfg.trailSeconds} s",
                            value = cfg.trailSeconds.toFloat(),
                            onValueChange = { s -> onUpdateConfig { it.copy(trailSeconds = s.roundToInt()) } },
                            valueRange = 0f..120f,
                            tag = "trail_seconds_slider"
                        )

                        ControlToggleRow(
                            label = stringResource(R.string.label_altitude_color),
                            description = "Colors planes from teal (low) to gold (cruising altitude).",
                            checked = cfg.altitudeColor,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(altitudeColor = v) } },
                            tag = "toggle_altitude_color"
                        )

                        PaletteEditorSection(
                            palette = cfg.palette,
                            onPaletteChange = { nextPalette ->
                                onUpdateConfig { it.copy(palette = nextPalette) }
                            }
                        )
                    }
                }

                // Labels, Units & Routes Section
                item(key = "section_labels") {
                    ControlSectionCard(
                        title = "Labels, units and routes",
                        subtitle = "Choose what flight details to show and pick your units."
                    ) {
                        Text(
                            text = "Label Density",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LabelDensity.entries.forEach { d ->
                                FilterChip(
                                    selected = cfg.labelDensity == d,
                                    onClick = { onUpdateConfig { it.copy(labelDensity = d) } },
                                    label = { Text(d.label, maxLines = 1) },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("label_density_${d.wireValue}")
                                )
                            }
                        }
                        Text(
                            text = when (cfg.labelDensity) {
                                LabelDensity.ALL -> "Shows labels on every plane in range."
                                LabelDensity.NEAREST_N -> "Labels only the closest ${cfg.nearestN} planes to reduce clutter."
                                LabelDensity.NEAREST_ONLY -> "Labels only the single closest plane."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )

                        if (cfg.labelDensity == LabelDensity.NEAREST_N) {
                            LabeledSlider(
                                label = "Max Labeled Planes",
                                valueText = "${cfg.nearestN}",
                                value = cfg.nearestN.toFloat(),
                                onValueChange = { n -> onUpdateConfig { it.copy(nearestN = n.roundToInt()) } },
                                valueRange = 1f..15f,
                                tag = "nearest_n_slider"
                            )
                        }

                        if (caps.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX)) {
                            LabeledSlider(
                                label = "Aircraft Title Size",
                                description = "Font size for the primary flight name on aircraft labels.",
                                valueText = "${cfg.aircraftLabelTitlePx} px",
                                value = cfg.aircraftLabelTitlePx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(aircraftLabelTitlePx = px.roundToInt()) }
                                },
                                valueRange = 8f..32f,
                                tag = "aircraft_label_title_slider"
                            )
                        }
                        if (caps.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX)) {
                            LabeledSlider(
                                label = "Aircraft Detail Size",
                                description = "Font size for altitude, speed, and route lines on labels.",
                                valueText = "${cfg.aircraftLabelSubPx} px",
                                value = cfg.aircraftLabelSubPx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(aircraftLabelSubPx = px.roundToInt()) }
                                },
                                valueRange = 7f..28f,
                                tag = "aircraft_label_sub_slider"
                            )
                        }

                        Text(
                            text = "Flight Name Style",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NameDisplay.entries.forEach { nd ->
                                FilterChip(
                                    selected = cfg.nameDisplay == nd,
                                    onClick = { onUpdateConfig { it.copy(nameDisplay = nd) } },
                                    label = { Text(nd.label, maxLines = 1) },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("name_display_${nd.wireValue}")
                                )
                            }
                        }

                        Text(
                            text = "Airport Label Style",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LocationDisplay.entries.forEach { ld ->
                                FilterChip(
                                    selected = cfg.locationDisplay == ld,
                                    onClick = { onUpdateConfig { it.copy(locationDisplay = ld) } },
                                    label = { Text(ld.label, maxLines = 1) },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("location_display_${ld.wireValue}")
                                )
                            }
                        }

                        Text(
                            text = "Shown Details",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = cfg.showFields.name,
                                onClick = { onUpdateConfig { it.copy(showFields = it.showFields.copy(name = !it.showFields.name)) } },
                                label = { Text("Name") },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("field_chip_name")
                            )
                            FilterChip(
                                selected = cfg.showFields.type,
                                onClick = { onUpdateConfig { it.copy(showFields = it.showFields.copy(type = !it.showFields.type)) } },
                                label = { Text("Aircraft") },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("field_chip_type")
                            )
                            FilterChip(
                                selected = cfg.showFields.altitude,
                                onClick = { onUpdateConfig { it.copy(showFields = it.showFields.copy(altitude = !it.showFields.altitude)) } },
                                label = { Text("Altitude") },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("field_chip_altitude")
                            )
                            FilterChip(
                                selected = cfg.showFields.speed,
                                onClick = { onUpdateConfig { it.copy(showFields = it.showFields.copy(speed = !it.showFields.speed)) } },
                                label = { Text("Speed") },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("field_chip_speed")
                            )
                            FilterChip(
                                selected = cfg.showFields.verticalRate,
                                onClick = { onUpdateConfig { it.copy(showFields = it.showFields.copy(verticalRate = !it.showFields.verticalRate)) } },
                                label = { Text("Climb Rate") },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("field_chip_vertical_rate")
                            )
                            FilterChip(
                                selected = cfg.showFields.destination,
                                onClick = { onUpdateConfig { it.copy(showFields = it.showFields.copy(destination = !it.showFields.destination)) } },
                                label = { Text("Route") },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("field_chip_destination")
                            )
                            FilterChip(
                                selected = cfg.showFields.registration,
                                onClick = { onUpdateConfig { it.copy(showFields = it.showFields.copy(registration = !it.showFields.registration)) } },
                                label = { Text("Tail Number") },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("field_chip_registration")
                            )
                        }

                        ControlToggleRow(
                            label = stringResource(R.string.label_dest_arcs),
                            description = "Draws a curved line pointing toward each flight's destination.",
                            checked = cfg.showDestArc,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showDestArc = v) } },
                            tag = "toggle_dest_arcs"
                        )
                        ControlToggleRow(
                            label = stringResource(R.string.label_route_detail),
                            description = "Shows local time and distance to each flight's destination.",
                            checked = cfg.showRouteDetail,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showRouteDetail = v) } },
                            tag = "toggle_route_detail"
                        )

                        HorizontalDivider(color = GridLineBlue.copy(alpha = 0.6f))

                        Text(
                            text = "Display Units",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Speed",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedSlate
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SpeedUnit.entries.forEach { u ->
                                        FilterChip(
                                            selected = cfg.speedUnit == u,
                                            onClick = { onUpdateConfig { it.copy(speedUnit = u) } },
                                            label = { Text(u.label) },
                                            colors = skylightFilterChipColors(),
                                            modifier = Modifier.heightIn(min = 40.dp).testTag("speed_unit_${u.wireValue}")
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Altitude",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedSlate
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AltitudeUnit.entries.forEach { u ->
                                        FilterChip(
                                            selected = cfg.altitudeUnit == u,
                                            onClick = { onUpdateConfig { it.copy(altitudeUnit = u) } },
                                            label = { Text(u.label) },
                                            colors = skylightFilterChipColors(),
                                            modifier = Modifier.heightIn(min = 40.dp).testTag("alt_unit_${u.wireValue}")
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Distance",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedSlate
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DistanceUnit.entries.forEach { u ->
                                        FilterChip(
                                            selected = cfg.distanceUnit == u,
                                            onClick = { onUpdateConfig { it.copy(distanceUnit = u) } },
                                            label = { Text(u.label) },
                                            colors = skylightFilterChipColors(),
                                            modifier = Modifier.heightIn(min = 40.dp).testTag("dist_unit_${u.wireValue}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Filtering & Motion Section
                item(key = "section_filtering") {
                    ControlSectionCard(
                        title = "Filtering and motion",
                        subtitle = "Filter flights by altitude and tune motion smoothness."
                    ) {
                        LabeledSlider(
                            label = "Minimum Altitude",
                            description = "Hide flights below this altitude.",
                            valueText = RadarProjection.formatAltitude(cfg.minAltitudeFt, cfg.altitudeUnit),
                            value = cfg.minAltitudeFt.toFloat(),
                            onValueChange = { a -> onUpdateConfig { it.copy(minAltitudeFt = (a / 100).roundToInt() * 100) } },
                            valueRange = 0f..15000f,
                            tag = "min_altitude_slider"
                        )

                        LabeledSlider(
                            label = "Maximum Altitude",
                            description = "Hide flights above this altitude.",
                            valueText = RadarProjection.formatAltitude(cfg.maxAltitudeFt, cfg.altitudeUnit),
                            value = cfg.maxAltitudeFt.toFloat(),
                            onValueChange = { a -> onUpdateConfig { it.copy(maxAltitudeFt = (a / 1000).roundToInt() * 1000) } },
                            valueRange = 5000f..60000f,
                            tag = "max_altitude_slider"
                        )

                        ControlToggleRow(
                            label = stringResource(R.string.label_hide_on_ground),
                            description = "Hides parked and taxiing aircraft at airports.",
                            checked = cfg.hideOnGround,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(hideOnGround = v) } },
                            tag = "toggle_hide_on_ground"
                        )
                        ControlToggleRow(
                            label = stringResource(R.string.label_interpolate),
                            description = "Animates planes smoothly between radio updates.",
                            checked = cfg.interpolate,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(interpolate = v) } },
                            tag = "toggle_interpolate"
                        )

                        LabeledSlider(
                            label = "Max Coasting Time",
                            description = "Seconds to smoothly glide a plane forward between radio packets.",
                            valueText = "${cfg.maxExtrapolationSec} s",
                            value = cfg.maxExtrapolationSec.toFloat().coerceIn(0f, 15f),
                            onValueChange = { s -> onUpdateConfig { it.copy(maxExtrapolationSec = s.roundToInt()) } },
                            valueRange = 0f..15f,
                            tag = "max_extrapolation_slider"
                        )

                        LabeledSlider(
                            label = "Motion Smoothing",
                            description = "Higher values reduce jitter; lower values track turns faster.",
                            valueText = String.format(Locale.US, "%.2f", cfg.smoothing),
                            value = cfg.smoothing,
                            onValueChange = { s -> onUpdateConfig { it.copy(smoothing = s) } },
                            valueRange = 0f..0.85f,
                            tag = "smoothing_slider"
                        )

                        LabeledSlider(
                            label = "Signal Timeout",
                            description = "Seconds to keep a plane visible after its last update.",
                            valueText = "${cfg.staleSec} s",
                            value = cfg.staleSec.toFloat(),
                            onValueChange = { s -> onUpdateConfig { it.copy(staleSec = s.roundToInt()) } },
                            valueRange = 5f..60f,
                            tag = "stale_sec_slider"
                        )

                        Text(
                            text = "Frame Rate Limit",
                            style = MaterialTheme.typography.labelLarge,
                            color = AltitudeGold
                        )
                        Text(
                            text = "Cap frame rate on older Raspberry Pi models to reduce heat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "Uncapped", 30 to "30 FPS", 60 to "60 FPS").forEach { (fps, lbl) ->
                                FilterChip(
                                    selected = cfg.maxFps == fps,
                                    onClick = { onUpdateConfig { it.copy(maxFps = fps) } },
                                    label = { Text(lbl) },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier.heightIn(min = 40.dp).testTag("max_fps_chip_$fps")
                                )
                            }
                        }
                    }
                }

                // Overlays & Sky Layer Section
                item(key = "section_overlays") {
                    ControlSectionCard(
                        title = "Overlays and sky",
                        subtitle = "Toggle radar rings, stars, constellations, planets, and satellites."
                    ) {
                        ControlToggleRow(
                            label = stringResource(R.string.label_range_rings),
                            description = "Distance rings around your home location.",
                            checked = cfg.rangeRings,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(rangeRings = v) } },
                            tag = "toggle_range_rings"
                        )
                        if (cfg.rangeRings && caps.supports(ConfigFeatureKeys.RANGE_RING_LINE_WIDTH)) {
                            LabeledSlider(
                                label = "Range Ring Line Weight",
                                description = "Stroke thickness of distance rings.",
                                valueText = String.format(Locale.US, "%.1f px", cfg.rangeRingLineWidth),
                                value = cfg.rangeRingLineWidth,
                                onValueChange = { w ->
                                    onUpdateConfig { it.copy(rangeRingLineWidth = (w * 5f).roundToInt() / 5f) }
                                },
                                valueRange = 0f..6f,
                                tag = "range_ring_line_width_slider"
                            )
                        }
                        if (cfg.rangeRings && caps.supports(ConfigFeatureKeys.RANGE_RING_LABEL_SIZE_PX)) {
                            LabeledSlider(
                                label = "Range Ring Label Size",
                                description = "Font size for distance and elevation ring labels.",
                                valueText = "${cfg.rangeRingLabelSizePx} px",
                                value = cfg.rangeRingLabelSizePx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(rangeRingLabelSizePx = px.roundToInt()) }
                                },
                                valueRange = 6f..28f,
                                tag = "range_ring_label_size_slider"
                            )
                        }
                        ControlToggleRow(
                            label = stringResource(R.string.label_compass),
                            description = "Shows N, E, S, and W around the outer edge.",
                            checked = cfg.compass,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(compass = v) } },
                            tag = "toggle_compass"
                        )
                        if (cfg.compass && caps.supports(ConfigFeatureKeys.COMPASS_LABEL_SIZE_PX)) {
                            LabeledSlider(
                                label = "Compass Label Size",
                                description = "Font size for N, E, S, and W markers.",
                                valueText = "${cfg.compassLabelSizePx} px",
                                value = cfg.compassLabelSizePx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(compassLabelSizePx = px.roundToInt()) }
                                },
                                valueRange = 6f..40f,
                                tag = "compass_label_size_slider"
                            )
                        }
                        ControlToggleRow(
                            label = stringResource(R.string.label_highlight_emergency),
                            description = "Highlights emergency codes (7500, 7600, 7700) in red.",
                            checked = cfg.highlightEmergency,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(highlightEmergency = v) } },
                            tag = "toggle_highlight_emergency"
                        )

                        HorizontalDivider(color = GridLineBlue)

                        ControlToggleRow(
                            label = stringResource(R.string.label_planetarium_mode),
                            description = "Hides all aircraft for a live night-sky display.",
                            checked = cfg.planetariumMode,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(planetariumMode = v) } },
                            tag = "control_toggle_planetarium"
                        )
                        ControlToggleRow(
                            label = stringResource(R.string.label_stars),
                            description = "Plots bright overhead stars for your location and time.",
                            checked = cfg.showStars,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showStars = v) } },
                            tag = "control_toggle_stars"
                        )

                        if (cfg.showStars) {
                            LabeledSlider(
                                label = "Star Density",
                                description = "Higher values include fainter stars.",
                                valueText = String.format(Locale.US, "Mag %.1f", cfg.starMagLimit),
                                value = cfg.starMagLimit,
                                onValueChange = { m -> onUpdateConfig { it.copy(starMagLimit = m) } },
                                valueRange = 0.5f..4.5f,
                                tag = "star_mag_limit_slider"
                            )
                            LabeledSlider(
                                label = "Star Names",
                                description = "Controls how many bright stars show text names.",
                                valueText = String.format(Locale.US, "Mag %.1f", cfg.starLabelMagLimit),
                                value = cfg.starLabelMagLimit,
                                onValueChange = { m -> onUpdateConfig { it.copy(starLabelMagLimit = m) } },
                                valueRange = -1.0f..2.5f,
                                tag = "star_label_mag_slider"
                            )
                            if (caps.supports(ConfigFeatureKeys.STAR_SIZE_SCALE)) {
                                LabeledSlider(
                                    label = "Star Glyph Size",
                                    description = "Size multiplier for plotted stars.",
                                    valueText = String.format(Locale.US, "%.1f×", cfg.starSizeScale),
                                    value = cfg.starSizeScale,
                                    onValueChange = { s ->
                                        onUpdateConfig { it.copy(starSizeScale = (s * 10f).roundToInt() / 10f) }
                                    },
                                    valueRange = 0.2f..5.0f,
                                    tag = "star_size_scale_slider"
                                )
                            }
                            if (caps.supports(ConfigFeatureKeys.CONSTELLATION_LINE_WIDTH)) {
                                LabeledSlider(
                                    label = "Constellation Line Weight",
                                    description = "Stroke thickness of constellation lines.",
                                    valueText = String.format(Locale.US, "%.1f px", cfg.constellationLineWidth),
                                    value = cfg.constellationLineWidth,
                                    onValueChange = { w ->
                                        onUpdateConfig { it.copy(constellationLineWidth = (w * 5f).roundToInt() / 5f) }
                                    },
                                    valueRange = 0f..6f,
                                    tag = "constellation_line_width_slider"
                                )
                            }

                            Text(
                                text = "Constellations",
                                style = MaterialTheme.typography.labelLarge,
                                color = AltitudeGold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConstellationsCatalog.ALL.forEach { c ->
                                    val enabled = cfg.constellations[c.id] != false
                                    FilterChip(
                                        selected = enabled,
                                        onClick = { onToggleConstellation(c.id, !enabled) },
                                        label = { Text(c.name) },
                                        colors = skylightFilterChipColors(),
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .testTag("constellation_chip_${c.id}")
                                    )
                                }
                            }
                        }

                        ControlToggleRow(
                            label = stringResource(R.string.label_sun),
                            description = "Shows the Sun when above the horizon.",
                            checked = cfg.showSun,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showSun = v) } },
                            tag = "control_toggle_sun"
                        )
                        ControlToggleRow(
                            label = stringResource(R.string.label_moon),
                            description = "Shows the Moon and its current phase.",
                            checked = cfg.showMoon,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showMoon = v) } },
                            tag = "control_toggle_moon"
                        )
                        ControlToggleRow(
                            label = stringResource(R.string.label_planets),
                            description = "Shows Mercury, Venus, Mars, Jupiter, and Saturn when visible.",
                            checked = cfg.showPlanets,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showPlanets = v) } },
                            tag = "control_toggle_planets"
                        )
                        if (cfg.showPlanets && caps.supports(ConfigFeatureKeys.PLANET_SIZE_SCALE)) {
                            LabeledSlider(
                                label = "Planet Glyph Size",
                                description = "Size multiplier for plotted planets.",
                                valueText = String.format(Locale.US, "%.1f×", cfg.planetSizeScale),
                                value = cfg.planetSizeScale,
                                onValueChange = { s ->
                                    onUpdateConfig { it.copy(planetSizeScale = (s * 10f).roundToInt() / 10f) }
                                },
                                valueRange = 0.2f..5.0f,
                                tag = "planet_size_scale_slider"
                            )
                        }
                        if (caps.supports(ConfigFeatureKeys.SKY_LABEL_SIZE_PX)) {
                            LabeledSlider(
                                label = "Sky Label Size",
                                description = "Font size for star, planet, and satellite labels.",
                                valueText = "${cfg.skyLabelSizePx} px",
                                value = cfg.skyLabelSizePx.toFloat(),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(skyLabelSizePx = px.roundToInt()) }
                                },
                                valueRange = 6f..24f,
                                tag = "sky_label_size_slider"
                            )
                        }
                        ControlToggleRow(
                            label = stringResource(R.string.label_satellites),
                            description = "Tracks the ISS and bright visible satellites overhead.",
                            checked = cfg.showSatellites,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showSatellites = v) } },
                            tag = "control_toggle_satellites"
                        )
                        if (cfg.showSatellites) {
                            ControlToggleRow(
                                label = stringResource(R.string.label_satellite_labels),
                                description = "Always labels the ISS; turn on to label other satellites too.",
                                checked = cfg.satelliteLabels,
                                onCheckedChange = { v -> onUpdateConfig { it.copy(satelliteLabels = v) } },
                                tag = "control_toggle_satellite_labels"
                            )
                        }
                        ControlToggleRow(
                            label = stringResource(R.string.label_sky_events),
                            description = "Highlights upcoming ISS passes and planetary alignments on Pi.",
                            checked = cfg.showSkyEvents,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showSkyEvents = v) } },
                            tag = "control_toggle_sky_events"
                        )

                        // Sky Time Offset Scrubber
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (cfg.skyTimeOffsetMin == 0) {
                                        "Sky Time: Live"
                                    } else {
                                        val sign = if (cfg.skyTimeOffsetMin > 0) "+" else ""
                                        "Sky Time: $sign${cfg.skyTimeOffsetMin / 60}h ${abs(cfg.skyTimeOffsetMin % 60)}m"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LuminousIce
                                )
                                Text(
                                    text = "Preview the sky up to 12 hours ahead or behind.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlate
                                )
                            }
                            if (cfg.skyTimeOffsetMin != 0) {
                                TextButton(
                                    onClick = { onUpdateConfig { it.copy(skyTimeOffsetMin = 0) } },
                                    modifier = Modifier.testTag("reset_sky_clock_button")
                                ) {
                                    Text(
                                        text = "Live",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TelemetryCyan
                                    )
                                }
                            }
                        }
                        Slider(
                            value = cfg.skyTimeOffsetMin.toFloat().coerceIn(-720f, 720f),
                            onValueChange = { v -> onUpdateConfig { it.copy(skyTimeOffsetMin = v.roundToInt()) } },
                            valueRange = -720f..720f,
                            thumb = { NightThumb() },
                            track = { NightTrack(it) },
                            modifier = Modifier
                                .padding(vertical = 4.dp)
                                .testTag("sky_clock_slider")
                        )
                    }
                }

                // System Section
                item(key = "section_system") {
                    ControlSectionCard(
                        title = "System",
                        subtitle = if (caps.supportsTelemetry) {
                            "Privacy preferences and reset options."
                        } else {
                            "Reset options."
                        }
                    ) {
                        if (caps.supportsTelemetry) {
                            ControlToggleRow(
                                label = stringResource(R.string.label_telemetry_ping),
                                description = "Sends one anonymous daily ping to help track Skylight adoption.",
                                checked = cfg.telemetry,
                                onCheckedChange = { v -> onUpdateConfig { it.copy(telemetry = v) } },
                                tag = "toggle_telemetry_ping"
                            )
                        }

                        OutlinedButton(
                            onClick = { confirmReset = true },
                            enabled = uiState.piConnected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reset_config_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_reset_config))
                        }
                        if (!uiState.piConnected) {
                            Text(
                                text = "Connect to your Pi to reset its projector settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                    }
                }
            }
        }

        // Transient floating feedback toast (auto-clears; never lingers inside Raspberry Pi Connection)
        AnimatedVisibility(
            visible = !uiState.feedbackMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElevatedCockpitSurface,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TelemetryCyan.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .testTag("control_feedback_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = uiState.feedbackMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LuminousIce,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissFeedback,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("dismiss_feedback_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notification",
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAddUrlDialog) {
        val address = PiControlClient.validatedAddress(customUrlInput)
        val canSave = address != null && !PiControlClient.isExcludedUrl(address)
        AlertDialog(
            onDismissRequest = { showAddUrlDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.dialog_add_url_title),
                    color = LuminousIce,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your Raspberry Pi's local network address:",
                        color = MutedSlate,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = customUrlInput,
                        isError = !canSave && customUrlInput != "http://",
                        supportingText = {
                            if (!canSave) Text(if (address == null) "Enter a host and optional port, e.g. skylight.local:3000."
                                else "This address cannot be saved. Check the host and port.")
                        },
                        onValueChange = { customUrlInput = it },
                        placeholder = { Text(stringResource(R.string.dialog_add_url_hint)) },
                        singleLine = true,
                        colors = skylightTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_url_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = canSave,
                    onClick = {
                        if (address != null && canSave) {
                            onAddSavedUrl(address)
                            piUrlDraft = address
                            onConnectPi(address)
                            showAddUrlDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelemetryCyan,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_add_url_button")
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddUrlDialog = false },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("cancel_add_url_button")
                ) {
                    Text(stringResource(R.string.btn_cancel), color = MutedSlate)
                }
            },
            containerColor = DeepSpaceSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun ControlSectionCard(
    title: String,
    subtitle: String? = null,
    expanded: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DeepSpaceSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GridLineBlue, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().then(
                    if (onExpandedChange == null) Modifier else Modifier
                        .heightIn(min = 48.dp)
                        .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                        .clickable(role = Role.Button) { onExpandedChange(!expanded) },
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = LuminousIce)
                    if (!subtitle.isNullOrBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                }
                if (onExpandedChange != null) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MutedSlate,
                    )
                }
            }
            if (expanded) content()
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    tag: String,
    description: String? = null
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = LuminousIce,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = TelemetryCyan,
                fontFamily = FontFamily.Monospace
            )
        }
        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MutedSlate,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            thumb = { NightThumb() },
            track = { NightTrack(it) },
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun ControlToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    description: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = LuminousIce
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = skylightSwitchColors(),
            modifier = Modifier.testTag(tag)
        )
    }
}

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
private fun fetchCurrentDeviceLocation(
    context: Context,
    onSuccess: (Location) -> Unit,
    onError: (String) -> Unit
): (() -> Unit)? {
    val appContext = context.applicationContext
    var cancelled = false
    var activeSignal: CancellationSignal? = null
    var activeLegacyListener: LocationListener? = null
    val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    val mainHandler = android.os.Handler(Looper.getMainLooper())
    var timeoutRunnable: Runnable? = null

    val clearActiveTimer: () -> Unit = {
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
    }

    val cancelAll: () -> Unit = {
        cancelled = true
        clearActiveTimer()
        activeSignal?.let { signal -> runCatching { signal.cancel() } }
        activeSignal = null
        activeLegacyListener?.let { listener ->
            runCatching { locationManager?.removeUpdates(listener) }
        }
        activeLegacyListener = null
    }

    val completeSuccess: (Location) -> Unit = { loc ->
        if (!cancelled) {
            cancelAll()
            onSuccess(loc)
        }
    }
    val completeError: (String) -> Unit = { msg ->
        if (!cancelled) {
            cancelAll()
            onError(msg)
        }
    }

    try {
        if (locationManager == null) {
            completeError("Location service unavailable on this device")
            return null
        }

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLastKnown: Location? = null
        for (provider in providers) {
            try {
                if (locationManager.isProviderEnabled(provider)) {
                    val loc = locationManager.getLastKnownLocation(provider)
                    if (loc != null) {
                        if (bestLastKnown == null || loc.accuracy < bestLastKnown.accuracy) {
                            bestLastKnown = loc
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val enabledProviders = buildList {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        if (enabledProviders.isEmpty()) {
            if (bestLastKnown != null) {
                completeSuccess(bestLastKnown)
            } else {
                completeError("Turn on Location in your phone settings to use GPS.")
            }
            return null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val perProviderTimeoutMs = if (enabledProviders.size > 1) 5_000L else 10_000L

            fun requestProvider(index: Int) {
                if (cancelled) return
                clearActiveTimer()
                if (index >= enabledProviders.size) {
                    if (bestLastKnown != null) {
                        completeSuccess(bestLastKnown)
                    } else {
                        completeError("Couldn't get a GPS fix. Check that Location is turned on.")
                    }
                    return
                }

                val signal = CancellationSignal()
                activeSignal = signal
                var providerFinished = false

                val stepTimeout = Runnable {
                    if (cancelled || providerFinished) return@Runnable
                    providerFinished = true
                    runCatching { signal.cancel() }
                    if (activeSignal === signal) {
                        activeSignal = null
                    }
                    requestProvider(index + 1)
                }
                timeoutRunnable = stepTimeout
                mainHandler.postDelayed(stepTimeout, perProviderTimeoutMs)

                locationManager.getCurrentLocation(
                    enabledProviders[index],
                    signal,
                    appContext.mainExecutor
                ) { location ->
                    if (cancelled || providerFinished) return@getCurrentLocation
                    providerFinished = true
                    clearActiveTimer()
                    if (activeSignal === signal) {
                        activeSignal = null
                    }
                    if (location != null) {
                        completeSuccess(location)
                    } else {
                        requestProvider(index + 1)
                    }
                }
            }
            requestProvider(0)
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    completeSuccess(location)
                }

                override fun onProviderDisabled(provider: String) {
                    if (bestLastKnown != null) {
                        completeSuccess(bestLastKnown)
                    } else {
                        completeError("Turn on Location in your phone settings to use GPS.")
                    }
                }
            }
            activeLegacyListener = listener
            val legacyTimeout = Runnable {
                if (bestLastKnown != null) {
                    completeSuccess(bestLastKnown)
                } else {
                    completeError("Location request timed out. Check your GPS signal and try again.")
                }
            }
            timeoutRunnable = legacyTimeout
            mainHandler.postDelayed(legacyTimeout, 10_000L)

            locationManager.requestSingleUpdate(
                enabledProviders.first(),
                listener,
                Looper.getMainLooper()
            )
        }
    } catch (e: SecurityException) {
        completeError("Allow location access to use your current GPS position.")
    } catch (e: Exception) {
        completeError("Couldn't read your location. Try again in a moment.")
    }

    return if (cancelled) null else cancelAll
}
