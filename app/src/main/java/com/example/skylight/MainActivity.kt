package com.example.skylight

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skylight.ui.AppScreen
import com.example.skylight.ui.SkylightViewModel
import com.example.skylight.ui.screens.ControlPanelScreen
import com.example.skylight.ui.screens.LiveRadarScreen
import com.example.skylight.ui.screens.RadioDebugScreen
import com.example.skylight.ui.theme.DeepSpaceSurface
import com.example.skylight.ui.theme.MutedSlate
import com.example.skylight.ui.theme.ObsidianBlack
import com.example.skylight.ui.theme.SkylightTheme
import com.example.skylight.ui.theme.TelemetryCyan

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            SkylightTheme {
                SkylightControlApp()
            }
        }
    }
}

@Composable
fun SkylightControlApp(
    viewModel: SkylightViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val nearbyPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Granted or denied handled gracefully for LAN discovery */ }

    LaunchedEffect(Unit) {
        val permissionsToRequest = buildList {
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
        if (permissionsToRequest.isNotEmpty()) {
            nearbyPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    val hideBottomBar = uiState.currentScreen == AppScreen.LIVE_RADAR && uiState.isRadarFullScreen

    Scaffold(
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (!hideBottomBar) {
                NavigationBar(containerColor = DeepSpaceSurface, tonalElevation = 0.dp) {
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    listOf(AppScreen.HOME, AppScreen.LIVE_RADAR, AppScreen.RADIO_DEBUG, AppScreen.CONTROL_PANEL).forEach { page ->
                        val (title, tag) = when (page) {
                            AppScreen.HOME -> "Home" to "home"
                            AppScreen.LIVE_RADAR -> "Sky" to "live_preview"
                            AppScreen.RADIO_DEBUG -> "Aircraft" to "radio_debug"
                            AppScreen.CONTROL_PANEL -> "Settings" to "control"
                        }
                        NavigationBarItem(
                            selected = uiState.currentScreen == page,
                            onClick = {
                                if (uiState.currentScreen != page) {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    viewModel.navigateTo(page)
                                }
                            },
                            icon = { com.example.skylight.ui.screens.NightIcon(page) },
                            label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TelemetryCyan, selectedTextColor = TelemetryCyan,
                                indicatorColor = TelemetryCyan.copy(alpha = 0.13f),
                                unselectedIconColor = MutedSlate, unselectedTextColor = MutedSlate
                            ),
                            modifier = Modifier.testTag("nav_tab_$tag")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        androidx.activity.compose.BackHandler(uiState.currentScreen == AppScreen.CONTROL_PANEL) { viewModel.navigateBack() }
        when (uiState.currentScreen) {
            AppScreen.HOME -> com.example.skylight.ui.screens.NightHome(
                uiState, viewModel::updateConfig, viewModel::navigateTo,
                Modifier.fillMaxSize().padding(innerPadding)
            )
            AppScreen.CONTROL_PANEL -> {
                ControlPanelScreen(
                    uiState = uiState,
                    onSetPiUrl = viewModel::setPiUrl,
                    onSyncWithPi = viewModel::syncWithPi,
                    onAddSavedUrl = viewModel::addSavedUrl,
                    onRemoveSavedUrl = viewModel::removeSavedUrl,
                    onUpdateConfig = viewModel::updateConfig,
                    onSwitchSource = viewModel::switchDataSource,
                    onSearchLocation = viewModel::searchLocation,
                    onSetPreciseLocation = viewModel::setPreciseLocation,
                    onShowFeedback = viewModel::setFeedbackMessage,
                    onDismissFeedback = viewModel::clearFeedbackMessage,
                    onImportAirport = viewModel::importAirportRunways,
                    onSaveProfile = viewModel::saveCurrentProfile,
                    onSwitchProfile = viewModel::switchToProfile,
                    onDeleteProfile = viewModel::removeProfile,
                    onCenterOnTraffic = viewModel::centerOnTraffic,
                    onToggleConstellation = viewModel::toggleConstellation,
                    onResetConfig = viewModel::resetConfig,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            AppScreen.LIVE_RADAR -> {
                LiveRadarScreen(
                    uiState = uiState,
                    onNavigateBack = viewModel::navigateBack,
                    onZoomIn = viewModel::zoomInRadar,
                    onZoomOut = viewModel::zoomOutRadar,
                    onResetZoom = viewModel::setRadarZoom,
                    onSelectAircraft = viewModel::selectAircraftHex,
                    onTogglePolling = viewModel::toggleRadarPolling,
                    onToggleFeedSource = viewModel::toggleFeedSource,
                    onToggleMirror = viewModel::toggleMirrorX,
                    onRetryFeed = viewModel::fetchLiveRadarFeed,
                    onUpdateConfig = viewModel::updateConfig,
                    onToggleFullScreen = { viewModel.setRadarFullScreen(!uiState.isRadarFullScreen) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            AppScreen.RADIO_DEBUG -> {
                RadioDebugScreen(
                    uiState = uiState,
                    onNavigateBack = viewModel::navigateBack,
                    onSetDebugMode = viewModel::setDebugMode,
                    onSetRadioUrl = viewModel::setRadioUrl,
                    onFetchRadio = viewModel::fetchRadioDump,
                    onToggleAutoRefresh = viewModel::toggleRadioAutoRefresh,
                    onSetWebFeedUrl = viewModel::setWebFeedUrl,
                    onFetchWebFeed = viewModel::fetchWebFeed,
                    onToggleWebFeedAutoRefresh = viewModel::toggleWebFeedAutoRefresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}
