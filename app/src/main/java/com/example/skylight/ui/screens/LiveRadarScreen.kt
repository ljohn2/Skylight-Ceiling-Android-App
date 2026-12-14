package com.example.skylight.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withRotation
import com.example.skylight.R
import com.example.skylight.model.AltitudeUnit
import com.example.skylight.model.ConfigFeatureKeys
import com.example.skylight.model.DistanceUnit
import com.example.skylight.model.LabelDensity
import com.example.skylight.model.LocationDisplay
import com.example.skylight.model.NameDisplay
import com.example.skylight.model.Palette
import com.example.skylight.model.ProjectionMode
import com.example.skylight.model.RadioAircraft
import com.example.skylight.model.Runway
import com.example.skylight.model.SkylightConfig
import com.example.skylight.model.TrailPoint
import com.example.skylight.ui.SkylightControlUiState
import com.example.skylight.ui.components.SkylightScreenHeader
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
import com.example.skylight.ui.theme.skylightFilterChipColors
import com.example.skylight.util.RadarProjection
import com.example.skylight.util.SkyAstronomyEngine
import com.example.skylight.util.SkyBodyKind
import com.example.skylight.util.SkyPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class ProjectedTarget(
    val aircraft: RadioAircraft,
    val canvasOffset: Offset,
    val distanceNm: Double,
    val bearingDeg: Double,
    val displayLat: Double,
    val displayLon: Double
)

private data class ProjectedSkyTarget(
    val body: SkyPoint,
    val canvasOffset: Offset
)

private data class ResolvedPalette(
    val bg: Color,
    val glyph: Color,
    val trail: Color,
    val accent: Color,
    val warn: Color,
    val grid: Color,
    val text: Color
)

private fun resolvePalette(palette: Palette): ResolvedPalette = ResolvedPalette(
    bg = RadarProjection.parseHexColor(palette.bg, ObsidianBlack),
    glyph = RadarProjection.parseHexColor(palette.glyph, LuminousIce),
    trail = RadarProjection.parseHexColor(palette.trail, MutedSlate),
    accent = RadarProjection.parseHexColor(palette.accent, TelemetryCyan),
    warn = RadarProjection.parseHexColor(palette.warn, EmergencyCoral),
    grid = RadarProjection.parseHexColor(palette.grid, GridLineBlue),
    text = RadarProjection.parseHexColor(palette.text, LuminousIce)
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private class ProjectedTargetHolder {
    val targets: MutableList<ProjectedTarget> = ArrayList(64)
    val skyTargets: MutableList<ProjectedSkyTarget> = ArrayList(32)
    val projectedStars: MutableMap<String, Offset> = HashMap(64)
    val labeledHexes: MutableSet<String> = HashSet(64)
    val placedLabelRects: MutableList<RectF> = ArrayList(32)
}

private fun previewScale(ratio: Float, minScale: Float, maxScale: Float): Float =
    (0.72f + 0.28f * ratio).coerceIn(minScale, maxScale)

private fun previewWeightScale(weight: Float): Float =
    if (weight <= 0f) 0f else (0.55f + 0.45f * weight).coerceIn(0.35f, 2.2f)

private class RadarPaints(
    density: Float,
    palette: ResolvedPalette,
    rangeRingLabelScale: Float = 1f,
    hudTextScale: Float = 1f,
    compassLabelScale: Float = 1f,
    airportLabelScale: Float = 1f,
    aircraftTitleScale: Float = 1f,
    aircraftSubScale: Float = 1f,
    skyLabelScale: Float = 1f
) {
    val pillRect = RectF()
    val scratchPath = Path()
    val arcPath = Path()

    val rangePaint = Paint().apply {
        color = palette.text.copy(alpha = 0.78f).toArgb()
        textSize = 9.5f * density * rangeRingLabelScale
        isAntiAlias = true
        textAlign = Paint.Align.LEFT
    }
    val hudPaint = Paint().apply {
        color = TelemetryCyan.copy(alpha = 0.85f).toArgb()
        textSize = 9.0f * density * hudTextScale
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.LEFT
    }
    val cardinalPaint = Paint().apply {
        color = TelemetryCyan.toArgb()
        textSize = 11.5f * density * compassLabelScale
        isFakeBoldText = true
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }
    val runwayLabelPaint = Paint().apply {
        color = TelemetryCyan.copy(alpha = 0.9f).toArgb()
        textSize = 8.5f * density * airportLabelScale
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    val aircraftLabelPaint = Paint().apply {
        color = palette.text.toArgb()
        textSize = 10.5f * density * aircraftTitleScale
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    val aircraftSubLabelPaint = Paint().apply {
        color = AltitudeSkyBlue.toArgb()
        textSize = 8.7f * density * aircraftSubScale
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
    }
    val selectedAircraftLabelPaint = Paint().apply {
        color = Color.White.toArgb()
        textSize = 10.5f * density * aircraftTitleScale
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    val starLabelPaint = Paint().apply {
        color = Color(0xFFD6E4FF).toArgb()
        textSize = 8.5f * density * skyLabelScale
        isAntiAlias = true
        typeface = Typeface.SANS_SERIF
    }
    val planetLabelPaint = Paint().apply {
        color = Color(0xFFFFE7B8).toArgb()
        textSize = 9.5f * density * skyLabelScale
        isAntiAlias = true
        typeface = Typeface.SANS_SERIF
        isFakeBoldText = true
    }
    val satelliteLabelPaint = Paint().apply {
        color = Color(0xFF86EFAC).toArgb()
        textSize = 9.0f * density * skyLabelScale
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    val issLabelPaint = Paint().apply {
        color = Color(0xFFFFD166).toArgb()
        textSize = 10.0f * density * skyLabelScale
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    val pillBgPaint = Paint().apply {
        color = ObsidianBlack.toArgb()
        isAntiAlias = true
        style = Paint.Style.FILL
    }
    val selectedPillStrokePaint = Paint().apply {
        color = TelemetryCyan.copy(alpha = 0.85f).toArgb()
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * density
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LiveRadarScreen(
    uiState: SkylightControlUiState,
    onNavigateBack: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetZoom: (Double) -> Unit,
    onSelectAircraft: (String?) -> Unit,
    onTogglePolling: (Boolean?) -> Unit,
    modifier: Modifier = Modifier,
    onToggleFeedSource: () -> Unit = {},
    onToggleMirror: () -> Unit = {},
    onRetryFeed: () -> Unit = {},
    onUpdateConfig: ((SkylightConfig) -> SkylightConfig) -> Unit = {},
    onToggleFullScreen: () -> Unit = {}
) {
    val isFullScreen = uiState.isRadarFullScreen

    var interaction by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var showExit by remember { mutableStateOf(true) }
    LaunchedEffect(isFullScreen, interaction) {
        showExit = true
        if (isFullScreen) {
            delay(4000)
            showExit = false
        }
    }
    BackHandler {
        if (isFullScreen) {
            onToggleFullScreen()
        } else {
            onNavigateBack()
        }
    }

    // Keep screen awake while viewing the Live Preview / Standalone Display
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val cfg = uiState.config
    val caps = uiState.serverCapabilities
    val homeLat = cfg.centerLat
    val homeLon = cfg.centerLon
    val zoomMiles = uiState.radarZoomMiles
    val maxRangeNm = RadarProjection.milesToNauticalMiles(zoomMiles)
    val rotationDeg = cfg.rotationDeg
    val mirrorX = cfg.mirrorX
    val mirrorY = cfg.mirrorY
    val distanceUnit = cfg.distanceUnit
    val formattedZoom = RadarProjection.formatRadiusFromMiles(zoomMiles, distanceUnit)
    val glyphScale = (cfg.glyphSizePx / 22f).coerceIn(0.35f, 1.95f)
    val resolvedPalette = remember(cfg.palette) { resolvePalette(cfg.palette) }

    var showDisplayTray by remember { mutableStateOf(false) }
    var selectedSkyBody by remember { mutableStateOf<SkyPoint?>(null) }
    var interpolationElapsedSec by remember { mutableDoubleStateOf(0.0) }

    val snapshotTimestamp = uiState.radarSnapshot?.fetchTimestampMillis ?: 0L
    LaunchedEffect(
        uiState.radarPolling,
        cfg.interpolate,
        cfg.maxExtrapolationSec,
        cfg.maxFps,
        cfg.planetariumMode,
        snapshotTimestamp
    ) {
        interpolationElapsedSec = 0.0
        if (!cfg.interpolate || cfg.maxExtrapolationSec <= 0 || cfg.planetariumMode || !uiState.radarPolling || snapshotTimestamp == 0L) {
            return@LaunchedEffect
        }
        val targetFps = if (cfg.maxFps in 1..60) cfg.maxFps else 30
        val frameDelayMs = (1000L / targetFps).coerceIn(16L, 200L)
        val maxSec = cfg.maxExtrapolationSec.toDouble()
        while (isActive) {
            val elapsed = ((System.currentTimeMillis() - snapshotTimestamp) / 1000.0).coerceIn(0.0, maxSec)
            interpolationElapsedSec = elapsed
            if (elapsed >= maxSec) break
            delay(frameDelayMs)
        }
    }

    val rawAircraftList = uiState.radarSnapshot?.aircraft ?: emptyList()
    val aircraftList = remember(
        rawAircraftList,
        cfg.hideOnGround,
        cfg.minAltitudeFt,
        cfg.maxAltitudeFt,
        cfg.planetariumMode,
        cfg.projectionMode,
        homeLat,
        homeLon,
        maxRangeNm
    ) {
        if (cfg.planetariumMode) {
            emptyList()
        } else {
            val maxDistNm = maxRangeNm * 1.02
            rawAircraftList.filter { ac ->
                if (!ac.hasPosition) return@filter false
                val alt = ac.altBaro ?: ac.altGeom
                if (cfg.hideOnGround && (ac.isOnGround || (alt != null && alt <= 0))) {
                    return@filter false
                }
                if (alt != null && (alt < cfg.minAltitudeFt || alt > cfg.maxAltitudeFt)) {
                    return@filter false
                }
                if (cfg.projectionMode == ProjectionMode.MAP) {
                    val lat = ac.lat ?: return@filter false
                    val lon = ac.lon ?: return@filter false
                    val distNm = RadarProjection.distanceNauticalMiles(homeLat, homeLon, lat, lon)
                    if (distNm > maxDistNm) return@filter false
                }
                true
            }
        }
    }

    val skySnapshot = remember(
        homeLat,
        homeLon,
        uiState.skyTimestampMillis / 30_000L,
        cfg.starMagLimit,
        cfg.constellations,
        cfg.showStars,
        cfg.showPlanets,
        cfg.showSun,
        cfg.showMoon
    ) {
        SkyAstronomyEngine.computeSkySnapshot(
            latDeg = homeLat,
            lonDeg = homeLon,
            epochMillis = uiState.skyTimestampMillis,
            starMagLimit = cfg.starMagLimit.toDouble(),
            enabledConstellations = cfg.constellations,
            includeStars = cfg.showStars,
            includePlanets = cfg.showPlanets,
            includeSun = cfg.showSun,
            includeMoon = cfg.showMoon
        )
    }

    val visibleSatellites = if (cfg.showSatellites) uiState.satellites else emptyList()
    val skyEventBannerText = remember(cfg.showSkyEvents, skySnapshot, visibleSatellites) {
        if (cfg.showSkyEvents) {
            SkyAstronomyEngine.computeSkyEventSummary(skySnapshot, visibleSatellites)
        } else {
            null
        }
    }

    val selectedAircraft = remember(aircraftList, uiState.selectedAircraftHex) {
        aircraftList.firstOrNull { it.hex == uiState.selectedAircraftHex }
    }

    val density = LocalDensity.current
    val rangeRingLabelScale = if (caps.supports(ConfigFeatureKeys.RANGE_RING_LABEL_SIZE_PX)) {
        previewScale(cfg.rangeRingLabelSizePx / 9f, 0.70f, 1.40f)
    } else 1f
    val hudTextScale = if (caps.supports(ConfigFeatureKeys.HUD_TEXT_SIZE_PX)) {
        previewScale(cfg.hudTextSizePx / 12f, 0.70f, 1.35f)
    } else 1f
    val compassLabelScale = if (caps.supports(ConfigFeatureKeys.COMPASS_LABEL_SIZE_PX)) {
        previewScale(cfg.compassLabelSizePx / 12f, 0.70f, 1.40f)
    } else 1f
    val airportLabelScale = if (caps.supports(ConfigFeatureKeys.AIRPORT_LABEL_SIZE_PX)) {
        previewScale(cfg.airportLabelSizePx / 13f, 0.70f, 1.40f)
    } else 1f
    val aircraftTitleScale = if (caps.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX)) {
        previewScale(cfg.aircraftLabelTitlePx / 14f, 0.70f, 1.38f)
    } else 1f
    val aircraftSubScale = if (caps.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX)) {
        previewScale(cfg.aircraftLabelSubPx / 11f, 0.70f, 1.35f)
    } else 1f
    val skyLabelScale = if (caps.supports(ConfigFeatureKeys.SKY_LABEL_SIZE_PX)) {
        previewScale(cfg.skyLabelSizePx / 10f, 0.70f, 1.35f)
    } else 1f
    val rangeRingWeightScale = if (caps.supports(ConfigFeatureKeys.RANGE_RING_LINE_WIDTH)) {
        previewWeightScale(cfg.rangeRingLineWidth)
    } else 1f
    val starSizeScale = if (caps.supports(ConfigFeatureKeys.STAR_SIZE_SCALE)) {
        (0.65f + 0.35f * cfg.starSizeScale).coerceIn(0.45f, 1.75f)
    } else 1f
    val constellationLineWeight = if (caps.supports(ConfigFeatureKeys.CONSTELLATION_LINE_WIDTH)) {
        previewWeightScale(cfg.constellationLineWidth)
    } else 1f
    val planetSizeScale = if (caps.supports(ConfigFeatureKeys.PLANET_SIZE_SCALE)) {
        (0.65f + 0.35f * cfg.planetSizeScale).coerceIn(0.45f, 1.75f)
    } else 1f
    val runwaySizeScale = if (caps.supports(ConfigFeatureKeys.RUNWAY_SIZE_SCALE)) {
        (0.65f + 0.35f * cfg.runwaySizeScale).coerceIn(0.45f, 2.0f)
    } else 1f

    val radarPaints = remember(
        density.density,
        resolvedPalette,
        rangeRingLabelScale,
        hudTextScale,
        compassLabelScale,
        airportLabelScale,
        aircraftTitleScale,
        aircraftSubScale,
        skyLabelScale
    ) {
        RadarPaints(
            density = density.density,
            palette = resolvedPalette,
            rangeRingLabelScale = rangeRingLabelScale,
            hudTextScale = hudTextScale,
            compassLabelScale = compassLabelScale,
            airportLabelScale = airportLabelScale,
            aircraftTitleScale = aircraftTitleScale,
            aircraftSubScale = aircraftSubScale,
            skyLabelScale = skyLabelScale
        )
    }
    val targetHolder = remember { ProjectedTargetHolder() }
    val latestZoomMiles by rememberUpdatedState(zoomMiles)
    val latestOnResetZoom by rememberUpdatedState(onResetZoom)

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isFullScreen) {
                if (isFullScreen) awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (event.type == androidx.compose.ui.input.pointer.PointerEventType.Press) interaction++
                    }
                }
            }
            .background(if (isFullScreen) resolvedPalette.bg else ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        val compact = maxHeight < 560.dp || maxWidth < 360.dp || density.fontScale > 1.2f
        val sideBySide = !isFullScreen && maxWidth >= 500.dp && maxWidth > maxHeight
        val radarWidth = minOf(maxHeight, maxWidth - 316.dp)
        val radar: @Composable (Modifier) -> Unit = { viewport ->
            // Radar & Sky Dome Canvas Container
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isFullScreen) resolvedPalette.bg else ObsidianBlack
                ),
                shape = RoundedCornerShape(if (isFullScreen) 0.dp else 16.dp),
                modifier = viewport
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .pointerInput(Unit) {
                                detectTransformGestures { _, _, zoom, _ ->
                                    if (abs(zoom - 1f) > 0.005f) {
                                        val nextZoom = (latestZoomMiles / zoom.toDouble()).coerceIn(3.0, 150.0)
                                        latestOnResetZoom(nextZoom)
                                    }
                                }
                            }
                            .pointerInput(
                                aircraftList,
                                skySnapshot,
                                visibleSatellites,
                                maxRangeNm,
                                homeLat,
                                homeLon,
                                rotationDeg,
                                mirrorX,
                                mirrorY,
                                cfg.projectionMode,
                                cfg.radiusMiles
                            ) {
                                detectTapGestures(onDoubleTap = { onResetZoom(cfg.radiusMiles) }) { tapOffset ->
                                    val threshold = 42f * this.density
                                    var closestAc: ProjectedTarget? = null
                                    var minAcDist = Float.MAX_VALUE

                                    for (target in targetHolder.targets) {
                                        val dx = target.canvasOffset.x - tapOffset.x
                                        val dy = target.canvasOffset.y - tapOffset.y
                                        val dist = sqrt(dx * dx + dy * dy)
                                        if (dist < threshold && dist < minAcDist) {
                                            minAcDist = dist
                                            closestAc = target
                                        }
                                    }

                                    if (closestAc != null) {
                                        selectedSkyBody = null
                                        onSelectAircraft(closestAc.aircraft.hex)
                                    } else {
                                        var closestSky: ProjectedSkyTarget? = null
                                        var minSkyDist = Float.MAX_VALUE
                                        for (sky in targetHolder.skyTargets) {
                                            val dx = sky.canvasOffset.x - tapOffset.x
                                            val dy = sky.canvasOffset.y - tapOffset.y
                                            val dist = sqrt(dx * dx + dy * dy)
                                            if (dist < threshold && dist < minSkyDist) {
                                                minSkyDist = dist
                                                closestSky = sky
                                            }
                                        }
                                        onSelectAircraft(null)
                                        selectedSkyBody = closestSky?.body
                                    }
                                }
                            }
                            .testTag("radar_canvas")
                    ) {
                        val canvasCenter = Offset(size.width / 2f, size.height / 2f)
                        val radarRadius = (min(size.width, size.height) / 2f - 5.dp.toPx()).coerceAtLeast(0f)
                        val placedRects = targetHolder.placedLabelRects
                        placedRects.clear()

                        // 1. Deep-sky radial backdrop & Radar Grid (respecting custom Palette)
                        drawCircle(
                            color = resolvedPalette.bg,
                            radius = radarRadius,
                            center = canvasCenter
                        )

                        if (!isFullScreen && radarRadius > 0f) {
                            drawCircle(
                                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                    listOf(TelemetryCyan.copy(alpha = .09f), TelemetryCyan.copy(alpha = .025f)),
                                    canvasCenter, radarRadius
                                ),
                                radius = radarRadius, center = canvasCenter
                            )
                            if (cfg.compass) {
                                repeat(72) { index ->
                                    val angle = index * Math.PI / 36
                                    val direction = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
                                    val major = index % 6 == 0
                                    drawLine(
                                        TelemetryCyan.copy(alpha = if (major) .65f else .25f),
                                        canvasCenter + direction * (radarRadius - (if (major) 5.dp else 2.dp).toPx()),
                                        canvasCenter + direction * radarRadius,
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                            }
                        }
                        drawRadarGrid(
                            center = canvasCenter,
                            radius = radarRadius,
                            maxRangeNm = maxRangeNm,
                            zoomMiles = zoomMiles,
                            distanceUnit = distanceUnit,
                            projectionMode = cfg.projectionMode,
                            showRangeRings = cfg.rangeRings,
                            showCompass = cfg.compass,
                            rotationDeg = rotationDeg,
                            mirrorX = mirrorX,
                            mirrorY = mirrorY,
                            gridColor = resolvedPalette.grid,
                            rangeRingLineWidth = rangeRingWeightScale,
                            paints = radarPaints,
                            cardinalBounds = placedRects,
                        )

                        // 2. Sky Layer: Constellations, Stars, Sun, Moon, Planets, and Live Satellites
                        val projectedSky = targetHolder.skyTargets
                        projectedSky.clear()

                        fun projectSkyMarker(body: SkyPoint): Offset {
                            val pos = SkyAstronomyEngine.projectSkyToCanvas(
                                azimuthDeg = body.azimuthDeg,
                                altitudeDeg = body.altitudeDeg,
                                center = canvasCenter,
                                radiusPx = radarRadius,
                                rotationDeg = rotationDeg,
                                mirrorX = mirrorX,
                                mirrorY = mirrorY,
                            )
                            val direction = pos - canvasCenter
                            val distance = direction.getDistance()
                            val limit = (radarRadius - 14.dp.toPx()).coerceAtLeast(0f)
                            if (distance == 0f) return pos
                            val edgeDistance = distance.coerceAtMost(limit)
                            val nearEdge = canvasCenter + direction * (edgeDistance / distance)
                            val clearance = 12.dp.toPx()
                            val overlapsCompass = placedRects.any { rect ->
                                rect.left - clearance < nearEdge.x && rect.right + clearance > nearEdge.x &&
                                    rect.top - clearance < nearEdge.y && rect.bottom + clearance > nearEdge.y
                            }
                            return if (overlapsCompass) {
                                val inside = (edgeDistance - 24.dp.toPx()).coerceAtLeast(0f)
                                canvasCenter + direction * (inside / distance)
                            } else {
                                nearEdge
                            }
                        }

                        if (cfg.showStars) {
                            drawConstellationsAndStars(
                                skySnapshot = skySnapshot,
                                starSizeScale = starSizeScale,
                                constellationLineWidth = constellationLineWeight,
                                canvasCenter = canvasCenter,
                                radarRadius = radarRadius,
                                rotationDeg = rotationDeg,
                                mirrorX = mirrorX,
                                mirrorY = mirrorY,
                                projectedStars = targetHolder.projectedStars
                            )
                        }

                        skySnapshot.sun?.let { sun ->
                            val pos = projectSkyMarker(sun)
                            drawSunGlyph(pos, 1f)
                            projectedSky.add(ProjectedSkyTarget(sun, pos))
                        }

                        skySnapshot.moon?.let { moon ->
                            val pos = projectSkyMarker(moon)
                            drawMoonGlyph(
                                pos = pos,
                                glyphScale = 1f,
                                illuminationFraction = skySnapshot.moonIlluminationFraction,
                                waxing = skySnapshot.moonWaxing,
                                bgColor = resolvedPalette.bg,
                            )
                            projectedSky.add(ProjectedSkyTarget(moon, pos))
                        }

                        if (cfg.showPlanets) {
                            for (planet in skySnapshot.planets) {
                                val pos = projectSkyMarker(planet)
                                drawPlanetGlyph(
                                    planet = planet,
                                    pos = pos,
                                    planetSizeScale = planetSizeScale,
                                    isSelected = selectedSkyBody?.id == planet.id,
                                )
                                projectedSky.add(ProjectedSkyTarget(planet, pos))
                            }
                        }

                        if (cfg.showSatellites) {
                            for (sat in visibleSatellites) {
                                val pos = projectSkyMarker(sat)
                                drawSatelliteGlyph(
                                    sat = sat,
                                    pos = pos,
                                    glyphScale = 1f,
                                    isSelected = selectedSkyBody?.id == sat.id,
                                    paints = radarPaints,
                                )
                                projectedSky.add(ProjectedSkyTarget(sat, pos))
                            }
                        }

                        // 3. Draw Airport Runways if enabled
                        if (cfg.showAirport && cfg.airport.runways.isNotEmpty()) {
                            drawAirportRunways(
                                runways = cfg.airport.runways,
                                homeLat = homeLat,
                                homeLon = homeLon,
                                maxRangeNm = maxRangeNm,
                                canvasCenter = canvasCenter,
                                radarRadius = radarRadius,
                                rotationDeg = rotationDeg,
                                mirrorX = mirrorX,
                                mirrorY = mirrorY,
                                runwaySizeScale = runwaySizeScale,
                                paints = radarPaints
                            )
                        }

                        // 4. Project all filtered aircraft (supporting smooth interpolation & Sky Dome vs Flat Map)
                        val projected = targetHolder.targets
                        projected.clear()
                        for (ac in aircraftList) {
                            val rawLat = ac.lat ?: continue
                            val rawLon = ac.lon ?: continue
                            val alt = ac.altBaro ?: ac.altGeom

                            val (lat, lon) = if (cfg.interpolate && interpolationElapsedSec > 0.0 && ac.trackDeg != null && ac.groundSpeedKt != null) {
                                RadarProjection.extrapolatePosition(
                                    latDeg = rawLat,
                                    lonDeg = rawLon,
                                    trackDeg = ac.trackDeg,
                                    groundSpeedKt = ac.groundSpeedKt,
                                    elapsedSec = interpolationElapsedSec
                                )
                            } else {
                                rawLat to rawLon
                            }

                            val distNm = RadarProjection.distanceNauticalMiles(homeLat, homeLon, lat, lon)
                            val bearing = RadarProjection.initialBearing(homeLat, homeLon, lat, lon)

                            val canvasOffset = if (cfg.projectionMode == ProjectionMode.SKY) {
                                RadarProjection.projectSkyDomeToCanvas(
                                    bearingDeg = bearing,
                                    distanceNm = distNm,
                                    altitudeFeet = alt,
                                    center = canvasCenter,
                                    radiusPx = radarRadius,
                                    rotationDeg = rotationDeg,
                                    mirrorX = mirrorX,
                                    mirrorY = mirrorY
                                )
                            } else {
                                RadarProjection.projectToCanvas(
                                    bearingDeg = bearing,
                                    distanceNm = distNm,
                                    maxRangeNm = maxRangeNm,
                                    center = canvasCenter,
                                    radiusPx = radarRadius,
                                    rotationDeg = rotationDeg,
                                    mirrorX = mirrorX,
                                    mirrorY = mirrorY
                                )
                            }

                            projected.add(ProjectedTarget(ac, canvasOffset, distNm, bearing, lat, lon))
                        }

                        // 4b. Draw fading flight comet trails
                        if (cfg.trailSeconds > 0 && uiState.aircraftTrails.isNotEmpty()) {
                            for (target in projected) {
                                val points = uiState.aircraftTrails[target.aircraft.hex]
                                if (!points.isNullOrEmpty()) {
                                    drawFlightTrail(
                                        points = points,
                                        currentOffset = target.canvasOffset,
                                        altitudeFeet = target.aircraft.altBaro ?: target.aircraft.altGeom,
                                        homeLat = homeLat,
                                        homeLon = homeLon,
                                        maxRangeNm = maxRangeNm,
                                        projectionMode = cfg.projectionMode,
                                        canvasCenter = canvasCenter,
                                        radarRadius = radarRadius,
                                        rotationDeg = rotationDeg,
                                        mirrorX = mirrorX,
                                        mirrorY = mirrorY,
                                        trailColor = resolvedPalette.trail
                                    )
                                }
                            }
                        }

                        // 4c. Draw Destination Great-Circle Arcs ("Window to Elsewhere")
                        if (cfg.showDestArc) {
                            for (target in projected) {
                                val dLat = target.aircraft.destLat
                                val dLon = target.aircraft.destLon
                                if (dLat != null && dLon != null) {
                                    drawDestinationArc(
                                        target = target,
                                        destLat = dLat,
                                        destLon = dLon,
                                        canvasCenter = canvasCenter,
                                        radarRadius = radarRadius,
                                        rotationDeg = rotationDeg,
                                        mirrorX = mirrorX,
                                        mirrorY = mirrorY,
                                        accentColor = resolvedPalette.accent,
                                        paints = radarPaints
                                    )
                                }
                            }
                        }

                        val labeledHexes = targetHolder.labeledHexes
                        labeledHexes.clear()
                        when (cfg.labelDensity) {
                            LabelDensity.ALL -> projected.forEach { labeledHexes.add(it.aircraft.hex) }
                            LabelDensity.NEAREST_ONLY -> projected.minByOrNull { it.distanceNm }?.let { labeledHexes.add(it.aircraft.hex) }
                            LabelDensity.NEAREST_N -> projected.sortedBy { it.distanceNm }.take(cfg.nearestN).forEach { labeledHexes.add(it.aircraft.hex) }
                        }

                        // 5a. Draw Aircraft Glyphs first so no aircraft icon ever covers a label
                        for (target in projected) {
                            val ac = target.aircraft
                            val isSelected = ac.hex == uiState.selectedAircraftHex
                            val alt = ac.altBaro ?: ac.altGeom
                            val blipColor = RadarProjection.altitudeColor(
                                altitudeFeet = alt,
                                isEmergency = ac.isEmergency,
                                useAltitudeColors = cfg.altitudeColor,
                                highlightEmergency = cfg.highlightEmergency,
                                fallbackGlyphColor = resolvedPalette.glyph,
                                emergencyColor = resolvedPalette.warn
                            )

                            drawAircraftGlyphOnly(
                                target = target,
                                color = blipColor,
                                isSelected = isSelected,
                                glyphScale = glyphScale,
                                rotationDeg = rotationDeg,
                                mirrorX = mirrorX,
                                mirrorY = mirrorY,
                                paints = radarPaints
                            )
                        }

                        // 5b. Draw Aircraft Labels in a second pass with edge clamping & collision avoidance
                        val aircraftMarkerRadius = (7.dp.toPx() * glyphScale)
                            .coerceIn(5.dp.toPx(), 16.dp.toPx())
                        for (target in projected) {
                            val pos = target.canvasOffset
                            placedRects.add(RectF(
                                pos.x - aircraftMarkerRadius, pos.y - aircraftMarkerRadius,
                                pos.x + aircraftMarkerRadius, pos.y + aircraftMarkerRadius,
                            ))
                        }
                        val skyMarkerRadius = 8.dp.toPx()
                        for (target in projectedSky) {
                            val pos = target.canvasOffset
                            placedRects.add(RectF(
                                pos.x - skyMarkerRadius, pos.y - skyMarkerRadius,
                                pos.x + skyMarkerRadius, pos.y + skyMarkerRadius,
                            ))
                        }
                        val labelOrder = projected.sortedWith(
                            compareByDescending<ProjectedTarget> { it.aircraft.hex == uiState.selectedAircraftHex }
                                .thenBy { it.distanceNm }
                        )
                        for (target in labelOrder) {
                            val ac = target.aircraft
                            val isSelected = ac.hex == uiState.selectedAircraftHex
                            val showLabel = isSelected || ac.hex in labeledHexes
                            if (!showLabel) continue

                            val primaryName = when (cfg.nameDisplay) {
                                NameDisplay.AIRLINE -> ac.airlineName?.takeIf { it.isNotBlank() } ?: ac.displayCallsign
                                NameDisplay.FLIGHT -> ac.displayCallsign
                            }
                            val subLine = buildAircraftSubLabel(ac, cfg)

                            drawAircraftLabelSmart(
                                target = target,
                                isSelected = isSelected,
                                primaryLabel = if (cfg.showFields.name || isSelected) primaryName else null,
                                subLabel = subLine,
                                glyphScale = glyphScale,
                                labelRotationDeg = cfg.labelRotationDeg,
                                mirrorX = mirrorX,
                                canvasCenter = canvasCenter,
                                radarRadius = radarRadius,
                                placedRects = placedRects,
                                paints = radarPaints
                            )
                        }

                        drawSkyLabels(
                            targets = projectedSky,
                            selectedId = selectedSkyBody?.id,
                            showSatelliteLabels = cfg.satelliteLabels,
                            center = canvasCenter,
                            radius = radarRadius,
                            occupied = placedRects,
                            paints = radarPaints,
                        )

                        if (cfg.showStars) {
                            drawStarNames(skySnapshot, cfg.starLabelMagLimit.toDouble(),
                                targetHolder.projectedStars, radarPaints.starLabelPaint,
                                canvasCenter, radarRadius, placedRects)
                        }

                        // 6. Center Home Location Marker
                        drawCircle(
                            color = TelemetryCyan.copy(alpha = 0.25f),
                            radius = 6.dp.toPx(),
                            center = canvasCenter
                        )
                        drawCircle(
                            color = TelemetryCyan,
                            radius = 2.dp.toPx(),
                            center = canvasCenter
                        )

                        // 7. Calibration HUD Overlay (crosshairs, bezel ticks, orientation telemetry)
                        if (cfg.showHud) {
                            drawCalibrationHud(
                                center = canvasCenter,
                                radius = radarRadius,
                                rotationDeg = rotationDeg,
                                mirrorX = mirrorX,
                                mirrorY = mirrorY,
                                projectionMode = cfg.projectionMode,
                                formattedZoom = formattedZoom,
                                paints = radarPaints
                            )
                        }

                        // 8. Brightness Dimming Preview
                        if (cfg.brightness < 0.99f) {
                            val dimAlpha = (1f - cfg.brightness).coerceIn(0f, 0.85f)
                            drawCircle(
                                color = ObsidianBlack.copy(alpha = dimAlpha),
                                radius = radarRadius + 2.dp.toPx(),
                                center = canvasCenter
                            )
                        }
                    }

                    // Floating Exit Full-Screen Pill in Standalone Display Mode
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isFullScreen && showExit,
                        modifier = Modifier.align(Alignment.TopEnd),
                        enter = androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.fadeOut()
                    ) {
                        Surface(
                            onClick = onToggleFullScreen,
                            shape = RoundedCornerShape(20.dp),
                            color = DeepSpaceSurface.copy(alpha = 0.72f),
                            modifier = Modifier
                                .padding(10.dp)
                                .border(1.dp, TelemetryCyan.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                .testTag("radar_exit_fullscreen_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Exit Full Screen",
                                    tint = TelemetryCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Exit Full Screen",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = LuminousIce,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        if (sideBySide) {
            radar(Modifier.align(Alignment.CenterStart).size(radarWidth))
        }
        val minContentHeight = (360 + 140 * (density.fontScale - 1f).coerceAtLeast(0f)).dp
        val scrollControls = !isFullScreen && !sideBySide && maxHeight < minContentHeight
        Column(
            modifier = Modifier
                .then(when {
                    isFullScreen -> Modifier.fillMaxSize()
                    sideBySide -> Modifier.fillMaxSize().padding(start = radarWidth).verticalScroll(rememberScrollState())
                    else -> Modifier.widthIn(max = 760.dp).fillMaxSize()
                })
                .then(if (scrollControls) Modifier.verticalScroll(rememberScrollState()).height(minContentHeight) else Modifier)
                .padding(
                    horizontal = 4.dp,
                    vertical = if (isFullScreen) 4.dp else 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isFullScreen) 6.dp else 10.dp)
        ) {
            if (!isFullScreen) {
            val mirrorLabel = when {
                mirrorX && mirrorY -> "Mirror: both axes"
                mirrorX -> "Mirror: look-up"
                mirrorY -> "Mirror: vertical"
                else -> "Mirror: off"
            }
            val airportLabel = if (cfg.airport.icao.isNotBlank()) " · ${cfg.airport.icao}" else ""
            SkylightScreenHeader(
                modifier = Modifier.padding(horizontal = 12.dp),
                title = "Sky",
                subtitle = if (compact) "$mirrorLabel / ${uiState.status.source.label}" else "${cfg.locationName}$airportLabel\n$mirrorLabel  \u00b7  ${uiState.status.source.label}",
                status = when {
                    uiState.radarError != null -> "Offline"
                    cfg.planetariumMode -> "Sky only"
                    !uiState.radarPolling -> "Paused"
                    else -> "${aircraftList.size} aircraft"
                },
                statusColor = when {
                    uiState.radarError != null -> EmergencyCoral
                    !uiState.radarPolling -> AltitudeGold
                    else -> EmeraldStatus
                },
            )

            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RadarQuickAction("Display settings", { showDisplayTray = true }, modifier = Modifier.weight(1f).testTag("radar_display_tray_toggle"))
                RadarQuickAction("Full screen", onToggleFullScreen, modifier = Modifier.weight(1f).testTag("radar_fullscreen_toggle_button"))
            }

            if (showDisplayTray) {
                ModalBottomSheet(
                    onDismissRequest = { showDisplayTray = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = DeepSpaceSurface,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
                            .testTag("radar_display_tray"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Display settings",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { showDisplayTray = false }) { Text("Done") }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElevatedCockpitSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (uiState.piConnected) {
                                    "Changes here update both your ceiling projector and this preview. Zoom, pause and full screen stay on your phone."
                                } else {
                                    "Pi offline. Changes here update this phone preview only."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.piConnected) TelemetryCyan else MutedSlate,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }

                        uiState.feedbackMessage?.let { message ->
                            Text(message, color = LuminousIce, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RadarQuickAction(
                            label = mirrorLabel,
                            onClick = onToggleMirror,
                            modifier = Modifier.weight(1f).testTag("radar_mirror_toggle_button"),
                        )
                        RadarQuickAction(
                            label = "Feed: ${uiState.status.source.label}",
                            onClick = onToggleFeedSource,
                            modifier = Modifier.weight(1f).testTag("radar_feed_source_button"),
                        )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Aircraft icon size",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LuminousIce
                                )
                                Text(
                                    text = "Scales aircraft markers on the radar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlate
                                )
                            }
                            Text(
                                text = "${cfg.glyphSizePx} px",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TelemetryCyan
                            )
                        }

                        Slider(
                            value = cfg.glyphSizePx.toFloat().coerceIn(6f, 40f),
                            onValueChange = { px -> onUpdateConfig { it.copy(glyphSizePx = px.roundToInt()) } },
                            valueRange = 6f..40f,
                            thumb = { NightThumb() },
                            track = { NightTrack(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("radar_glyph_size_slider")
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Small" to 16, "Medium" to 24, "Large" to 32).forEach { (label, px) ->
                                val active = cfg.glyphSizePx == px
                                FilterChip(
                                    selected = active,
                                    onClick = { onUpdateConfig { it.copy(glyphSizePx = px) } },
                                    label = { Text("$label (${px}px)", maxLines = 1) },
                                    colors = skylightFilterChipColors(),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("radar_glyph_preset_${label.first()}")
                                )
                            }
                        }

                        if (caps.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_TITLE_PX)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Aircraft label size",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LuminousIce
                                    )
                                    Text(
                                        text = "Scales callsigns and flight titles",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                                Text(
                                    text = "${cfg.aircraftLabelTitlePx} px",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = TelemetryCyan
                                )
                            }
                            Slider(
                                value = cfg.aircraftLabelTitlePx.toFloat().coerceIn(8f, 32f),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(aircraftLabelTitlePx = px.roundToInt()) }
                                },
                                valueRange = 8f..32f,
                                thumb = { NightThumb() },
                                track = { NightTrack(it) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("radar_aircraft_title_size_slider")
                            )
                        }

                        if (caps.supports(ConfigFeatureKeys.AIRCRAFT_LABEL_SUB_PX)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Aircraft detail size",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LuminousIce
                                    )
                                    Text(
                                        text = "Scales altitude, speed and route text",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                                Text(
                                    text = "${cfg.aircraftLabelSubPx} px",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = TelemetryCyan
                                )
                            }
                            Slider(
                                value = cfg.aircraftLabelSubPx.toFloat().coerceIn(7f, 28f),
                                onValueChange = { px ->
                                    onUpdateConfig { it.copy(aircraftLabelSubPx = px.roundToInt()) }
                                },
                                valueRange = 7f..28f,
                                thumb = { NightThumb() },
                                track = { NightTrack(it) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("radar_aircraft_sub_size_slider")
                            )
                        }

                        Text("Sky and overlays", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = cfg.showStars,
                                onClick = { onUpdateConfig { it.copy(showStars = !it.showStars) } },
                                label = { Text("Stars (${skySnapshot.stars.size})", maxLines = 1) },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("radar_toggle_stars")
                            )
                            FilterChip(
                                selected = cfg.showPlanets,
                                onClick = { onUpdateConfig { it.copy(showPlanets = !it.showPlanets) } },
                                label = { Text("Planets (${skySnapshot.planets.size})", maxLines = 1) },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("radar_toggle_planets")
                            )
                            FilterChip(
                                selected = cfg.showSatellites,
                                onClick = { onUpdateConfig { it.copy(showSatellites = !it.showSatellites) } },
                                label = { Text("Satellites (${visibleSatellites.size})", maxLines = 1) },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("radar_toggle_satellites")
                            )
                            FilterChip(
                                selected = cfg.showAirport,
                                onClick = { onUpdateConfig { it.copy(showAirport = !it.showAirport) } },
                                label = { Text("Runways", maxLines = 1) },
                                colors = skylightFilterChipColors(),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("radar_toggle_runways")
                            )
                        }
                    }
                }
            }

            // Sky Event Alerts Banner (ISS passes, bright planets, Moon phase)
            if (skyEventBannerText != null && !isFullScreen) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DeepSpaceSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AltitudeGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .testTag("radar_sky_events_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = AltitudeGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = skyEventBannerText,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = LuminousIce,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Explicit offline / error banner when live feed is unreachable
            if (uiState.radarError != null && !cfg.planetariumMode && !isFullScreen) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = EmergencyCoral.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmergencyCoral.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .testTag("radar_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Feed Offline",
                            tint = EmergencyCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = uiState.radarError,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmergencyCoral,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetryFeed,
                            modifier = Modifier.testTag("radar_retry_button")
                        ) {
                            Text(
                                text = "Retry",
                                color = TelemetryCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            } // end if (!isFullScreen)

            if (!sideBySide) radar(Modifier.fillMaxWidth().weight(1f))

            // Dedicated Bottom Thumb-Zone Control Dock (hidden in full-screen standalone display mode)
            if (!isFullScreen) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = DeepSpaceSurface.copy(alpha = .86f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .border(1.dp, GridLineBlue.copy(alpha = .65f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Live polling toggle + Range readout
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        TextButton(
                            onClick = { onTogglePolling(null) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("radar_play_pause_button"),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (uiState.radarPolling) "Pause" else "Resume")
                                if (compact) Text(formattedZoom, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        if (!compact) Column {
                            Text(
                                text = "RANGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate,
                                maxLines = 1
                            )
                            Text(
                                text = formattedZoom,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TelemetryCyan,
                                maxLines = 1
                            )
                        }
                    }

                    // Right: Properly spaced 48dp + / - zoom controls & Center Home (fits 360dp cleanly)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .background(ElevatedCockpitSurface, RoundedCornerShape(28.dp))
                                .border(1.dp, GridLineBlue, RoundedCornerShape(28.dp))
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            IconButton(
                                onClick = onZoomOut,
                                modifier = Modifier
                                    .testTag("radar_zoom_out_button")
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(DeepSpaceSurface)
                            ) {
                                Text(
                                    text = "−",
                                    modifier = Modifier.semantics { contentDescription = "Zoom out" },
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LuminousIce
                                )
                            }

                            IconButton(
                                onClick = onZoomIn,
                                modifier = Modifier
                                    .testTag("radar_zoom_in_button")
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(DeepSpaceSurface)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.btn_zoom_in),
                                    tint = LuminousIce,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onResetZoom(cfg.radiusMiles) },
                            modifier = Modifier
                                .testTag("radar_center_home_button")
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ElevatedCockpitSurface)
                                .border(1.dp, GridLineBlue, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = stringResource(R.string.btn_center_radar),
                                tint = TelemetryCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            } // end if (!isFullScreen)

            // Bottom Target Inspection HUD Card (Aircraft or Celestial Body / Satellite)
            if (selectedAircraft != null) {
                val ac = selectedAircraft
                val distNm = if (ac.hasPosition) {
                    RadarProjection.distanceNauticalMiles(
                        homeLat,
                        homeLon,
                        ac.lat ?: 0.0,
                        ac.lon ?: 0.0
                    )
                } else null

                ModalBottomSheet(
                    onDismissRequest = { onSelectAircraft(null) },
                    containerColor = DeepSpaceSurface,
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (ac.isEmergency && cfg.highlightEmergency) {
                                    EmergencyCoral.copy(alpha = 0.15f)
                                } else {
                                    DeepSpaceSurface
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (ac.isEmergency && cfg.highlightEmergency) EmergencyCoral else TelemetryCyan.copy(alpha = 0.5f),
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("radar_flight_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = ac.displayCallsign,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (ac.isEmergency && cfg.highlightEmergency) EmergencyCoral else LuminousIce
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
                                                color = if (ac.isEmergency && cfg.highlightEmergency) EmergencyCoral else AltitudeGold
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { onSelectAircraft(null) },
                                        modifier = Modifier
                                            .testTag("radar_deselect_button")
                                            .size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.btn_close_inspection),
                                            tint = MutedSlate,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val alt = ac.altBaro ?: ac.altGeom
                                    Text(
                                        text = RadarProjection.formatAltitude(alt, cfg.altitudeUnit),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AltitudeSkyBlue
                                    )

                                    ac.groundSpeedKt?.let { gs ->
                                        Text(
                                            text = RadarProjection.formatSpeed(gs, cfg.speedUnit),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            color = AltitudeTeal
                                        )
                                    }

                                    distNm?.let { d ->
                                        Text(
                                            text = "${RadarProjection.formatDistanceFromNm(d, distanceUnit)} out",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            color = AltitudeGold
                                        )
                                    }

                                    ac.trackDeg?.let { trk ->
                                        Text(
                                            text = "HDG ${trk.roundToInt()}°",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            color = LuminousIce
                                        )
                                    }

                                    ac.baroRateFpm?.let { vr ->
                                        if (abs(vr) >= 100) {
                                            val arrow = if (vr > 0) "↑" else "↓"
                                            Text(
                                                text = "$arrow${abs(vr)} fpm",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.sp,
                                                color = if (vr > 0) EmeraldStatus else AltitudeGold
                                            )
                                        }
                                    }
                                }

                                // Enriched Pi Flight Details ("Window to Elsewhere": airline, aircraft type, route, destination local time)
                                val routeStr = formatRouteLabel(ac, cfg.locationDisplay)
                                val metaParts = buildList {
                                    ac.airlineName?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    ac.aircraftType?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    ac.registration?.takeIf { it.isNotBlank() }?.let { add(it) }
                                }
                                if (routeStr != null || metaParts.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        if (metaParts.isNotEmpty()) {
                                            Text(
                                                text = metaParts.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedSlate,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (routeStr != null) {
                                            val destExtra = if (cfg.showRouteDetail) {
                                                buildList {
                                                    ac.destDistanceNm?.let { d ->
                                                        add(RadarProjection.formatDistanceFromNm(d, distanceUnit))
                                                    }
                                                    ac.destLocalTime?.takeIf { it.isNotBlank() }?.let { t ->
                                                        add("Local $t")
                                                    }
                                                }.joinToString(" · ").takeIf { it.isNotBlank() }
                                            } else null

                                            Text(
                                                text = if (destExtra != null) "$routeStr  ($destExtra)" else routeStr,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = FontFamily.Monospace,
                                                color = resolvedPalette.accent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (selectedSkyBody != null) {
                val body = selectedSkyBody!!
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSpaceSurface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, body.color.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .testTag("radar_sky_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = body.color,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = body.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = LuminousIce
                                )
                                Text(
                                    text = body.subtitle
                                        ?: "Alt ${body.altitudeDeg.roundToInt()}° · Az ${body.azimuthDeg.roundToInt()}°",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = body.color
                                )
                            }
                        }
                        IconButton(
                            onClick = { selectedSkyBody = null },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.btn_close_inspection),
                                tint = MutedSlate,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else if (!isFullScreen && !compact) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.label_no_selection_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun RadarQuickAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (active) TelemetryCyan.copy(alpha = 0.13f) else DeepSpaceSurface.copy(alpha = .78f),
            contentColor = if (active) TelemetryCyan else LuminousIce,
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

private fun formatRouteLabel(ac: RadioAircraft, locationDisplay: LocationDisplay): String? {
    val origin = when (locationDisplay) {
        LocationDisplay.NAME -> ac.originName?.takeIf { it.isNotBlank() } ?: ac.originCode
        LocationDisplay.IATA -> ac.originCode?.takeIf { it.isNotBlank() } ?: ac.originName
    }
    val dest = when (locationDisplay) {
        LocationDisplay.NAME -> ac.destName?.takeIf { it.isNotBlank() } ?: ac.destCode
        LocationDisplay.IATA -> ac.destCode?.takeIf { it.isNotBlank() } ?: ac.destName
    }
    return when {
        !origin.isNullOrBlank() && !dest.isNullOrBlank() -> "$origin → $dest"
        !dest.isNullOrBlank() -> "→ $dest"
        !origin.isNullOrBlank() -> "$origin →"
        else -> null
    }
}

private fun buildAircraftSubLabel(ac: RadioAircraft, cfg: SkylightConfig): String? {
    val fields = cfg.showFields
    val parts = ArrayList<String>(4)
    val alt = ac.altBaro ?: ac.altGeom

    if (fields.altitude && alt != null) {
        parts.add(formatCompactAltitude(alt, cfg.altitudeUnit))
    }
    if (fields.speed && ac.groundSpeedKt != null) {
        parts.add(RadarProjection.formatSpeed(ac.groundSpeedKt, cfg.speedUnit))
    }
    if (fields.verticalRate && ac.baroRateFpm != null && abs(ac.baroRateFpm) >= 150) {
        val arrow = if (ac.baroRateFpm > 0) "↑" else "↓"
        parts.add("$arrow${abs(ac.baroRateFpm)}")
    }
    if (fields.destination) {
        val destLabel = when (cfg.locationDisplay) {
            LocationDisplay.NAME -> ac.destName?.takeIf { it.isNotBlank() } ?: ac.destCode
            LocationDisplay.IATA -> ac.destCode?.takeIf { it.isNotBlank() } ?: ac.destName
        }
        if (!destLabel.isNullOrBlank()) {
            parts.add("→$destLabel")
        }
    }
    if (fields.type && !ac.aircraftType.isNullOrBlank() && parts.size < 3) {
        parts.add(ac.aircraftType)
    }
    if (fields.registration && !ac.registration.isNullOrBlank() && parts.size < 3) {
        parts.add(ac.registration)
    }
    return if (parts.isEmpty()) null else parts.joinToString(" · ")
}

private fun formatCompactAltitude(altitudeFeet: Int, unit: AltitudeUnit): String = when (unit) {
    AltitudeUnit.FT -> if (altitudeFeet >= 1000) {
        String.format(java.util.Locale.US, "%.1fk ft", altitudeFeet / 1000.0)
    } else {
        "$altitudeFeet ft"
    }
    AltitudeUnit.M -> {
        val meters = (altitudeFeet * RadarProjection.FT_TO_M).roundToInt()
        if (meters >= 1000) {
            String.format(java.util.Locale.US, "%.1fk m", meters / 1000.0)
        } else {
            "$meters m"
        }
    }
}

private fun DrawScope.drawLabelPill(
    text: String,
    x: Float,
    baselineY: Float,
    paint: Paint,
    selected: Boolean = false,
    paints: RadarPaints,
    subText: String? = null,
    subPaint: Paint? = null,
    canPlace: ((RectF) -> Boolean)? = null,
): Boolean {
    val padX = 4.5.dp.toPx()
    val padY = 2.5.dp.toPx()
    val primaryWidth = paint.measureText(text)
    val subWidth = if (subText != null && subPaint != null) subPaint.measureText(subText) else 0f
    val boxWidth = max(primaryWidth, subWidth) + padX * 2f

    val fm = paint.fontMetrics
    val lineHeight = fm.descent - fm.ascent
    val subHeight = if (subText != null && subPaint != null) {
        val sfm = subPaint.fontMetrics
        (sfm.descent - sfm.ascent) + 1.dp.toPx()
    } else {
        0f
    }

    val left = when (paint.textAlign) {
        Paint.Align.RIGHT -> x - boxWidth + padX
        Paint.Align.CENTER -> x - boxWidth / 2f
        else -> x - padX
    }
    val top = baselineY + fm.ascent - padY
    val rect = paints.pillRect
    rect.set(left, top, left + boxWidth, top + lineHeight + subHeight + padY * 2f)
    if (canPlace != null && !canPlace(rect)) return false
    val corner = 4.dp.toPx()

    drawContext.canvas.nativeCanvas.drawRoundRect(rect, corner, corner, paints.pillBgPaint)
    if (selected) {
        drawContext.canvas.nativeCanvas.drawRoundRect(rect, corner, corner, paints.selectedPillStrokePaint)
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, baselineY, paint)

    if (subText != null && subPaint != null) {
        subPaint.textAlign = paint.textAlign
        drawContext.canvas.nativeCanvas.drawText(subText, x, baselineY + subHeight, subPaint)
    }
    return true
}

private fun DrawScope.drawSkyLabels(
    targets: List<ProjectedSkyTarget>,
    selectedId: String?,
    showSatelliteLabels: Boolean,
    center: Offset,
    radius: Float,
    occupied: MutableList<RectF>,
    paints: RadarPaints,
) {
    for (target in targets) {
        val body = target.body
        val selected = body.id == selectedId
        val paint = if (body.kind == SkyBodyKind.SATELLITE) {
            if (body.name == "ISS") paints.issLabelPaint
            else if (selected || showSatelliteLabels) paints.satelliteLabelPaint
            else continue
        } else {
            paints.planetLabelPaint
        }
        val pos = target.canvasOffset
        val preferLeft = pos.x > center.x
        for (left in listOf(preferLeft, !preferLeft)) {
            paint.textAlign = if (left) Paint.Align.RIGHT else Paint.Align.LEFT
            val off = if (left) -13.dp.toPx() else 13.dp.toPx()
            val placed = drawLabelPill(
                text = body.name,
                x = pos.x + off,
                baselineY = pos.y + 3.5.dp.toPx(),
                paint = paint,
                selected = selected,
                paints = paints,
                canPlace = { rect ->
                    val dx = max(abs(rect.left - center.x), abs(rect.right - center.x))
                    val dy = max(abs(rect.top - center.y), abs(rect.bottom - center.y))
                    if (dx * dx + dy * dy > radius * radius || occupied.any { RectF.intersects(it, rect) }) {
                        false
                    } else {
                        occupied.add(RectF(rect))
                        true
                    }
                },
            )
            if (placed) break
        }
    }
}

private fun DrawScope.drawConstellationsAndStars(
    skySnapshot: com.example.skylight.util.SkySnapshot,
    starSizeScale: Float = 1f,
    constellationLineWidth: Float = 1f,
    canvasCenter: Offset,
    radarRadius: Float,
    rotationDeg: Float,
    mirrorX: Boolean,
    mirrorY: Boolean,
    projectedStars: MutableMap<String, Offset>
) {
    projectedStars.clear()
    for ((id, star) in skySnapshot.starLookup) {
        projectedStars[id] = SkyAstronomyEngine.projectSkyToCanvas(
            azimuthDeg = star.azimuthDeg,
            altitudeDeg = star.altitudeDeg,
            center = canvasCenter,
            radiusPx = radarRadius,
            rotationDeg = rotationDeg,
            mirrorX = mirrorX,
            mirrorY = mirrorY
        )
    }

    // Subtle constellation lines
    if (constellationLineWidth > 0f) {
        val lineColor = Color(0xFF8FA8FF).copy(alpha = 0.28f)
        val strokePx = constellationLineWidth.dp.toPx()
        for (seg in skySnapshot.constellationSegments) {
            val from = projectedStars[seg.fromId] ?: continue
            val to = projectedStars[seg.toId] ?: continue
            drawLine(
                color = lineColor,
                start = from,
                end = to,
                strokeWidth = strokePx
            )
        }
    }

    // Magnitude-scaled stars (delicate phone-proportioned radii)
    val starScale = starSizeScale.coerceIn(0.45f, 1.75f)
    for (star in skySnapshot.stars) {
        val pos = projectedStars[star.id] ?: continue
        val brightness = ((3.8 - star.magnitude) / 4.8).coerceIn(0.25, 1.0).toFloat()
        val coreRadius = (0.85f + brightness * 1.15f).dp.toPx() * starScale

        // Soft starlight glow
        drawCircle(
            color = star.color.copy(alpha = 0.20f * brightness),
            radius = coreRadius * 1.85f,
            center = pos
        )
        // Bright star core
        drawCircle(
            color = star.color.copy(alpha = 0.65f + 0.35f * brightness),
            radius = coreRadius,
            center = pos
        )

        // Subtle 4-point sparkle for first-magnitude stars
        if (star.magnitude <= 0.6) {
            val ray = coreRadius * 2.1f
            drawLine(
                color = star.color.copy(alpha = 0.50f),
                start = Offset(pos.x - ray, pos.y),
                end = Offset(pos.x + ray, pos.y),
                strokeWidth = 0.7.dp.toPx()
            )
            drawLine(
                color = star.color.copy(alpha = 0.50f),
                start = Offset(pos.x, pos.y - ray),
                end = Offset(pos.x, pos.y + ray),
                strokeWidth = 0.7.dp.toPx()
            )
        }

    }
}

// Stars are drawn beneath traffic, but their names get the last choice of space.
private fun DrawScope.drawStarNames(
    sky: com.example.skylight.util.SkySnapshot,
    limit: Double,
    positions: Map<String, Offset>,
    paint: Paint,
    center: Offset,
    radius: Float,
    occupied: MutableList<RectF>
) {
    paint.textAlign = Paint.Align.LEFT
    val margin = 2.dp.toPx()
    for (star in sky.stars) {
        if (star.magnitude > limit) continue
        val pos = positions[star.id] ?: continue
        val width = paint.measureText(star.name)
        val baseline = pos.y - (paint.ascent() + paint.descent()) / 2
        for (side in 0..1) {
            val x = if (side == 0) pos.x + 6.dp.toPx() else pos.x - 6.dp.toPx() - width
            val bounds = RectF(x - margin, baseline + paint.ascent() - margin,
                x + width + margin, baseline + paint.descent() + margin)
            val dx = abs(bounds.centerX() - center.x) + bounds.width() / 2
            val dy = abs(bounds.centerY() - center.y) + bounds.height() / 2
            if (dx * dx + dy * dy > radius * radius || occupied.any { RectF.intersects(it, bounds) }) continue
            drawContext.canvas.nativeCanvas.drawText(star.name, x, baseline, paint)
            occupied.add(bounds)
            break
        }
    }
}

private fun DrawScope.drawSunGlyph(
    pos: Offset,
    glyphScale: Float
) {
    val scale = (0.85f + 0.25f * glyphScale).coerceIn(0.8f, 1.4f)
    val radius = 5.5.dp.toPx() * scale
    drawCircle(
        color = Color(0xFFFFD166).copy(alpha = 0.22f),
        radius = radius * 1.85f,
        center = pos
    )
    drawCircle(
        color = Color(0xFFFFD166),
        radius = radius,
        center = pos
    )
}

private fun DrawScope.drawMoonGlyph(
    pos: Offset,
    glyphScale: Float,
    illuminationFraction: Float,
    waxing: Boolean,
    bgColor: Color
) {
    val scale = (0.85f + 0.25f * glyphScale).coerceIn(0.8f, 1.4f)
    val radius = 6.2.dp.toPx() * scale
    val illum = illuminationFraction.coerceIn(0f, 1f)

    // Soft lunar halo scaled by illumination
    drawCircle(
        color = Color(0xFFE6ECF5).copy(alpha = 0.12f + 0.18f * illum),
        radius = radius * 1.9f,
        center = pos
    )
    // Unlit lunar limb (subtle earthshine disc)
    drawCircle(
        color = bgColor,
        radius = radius,
        center = pos
    )
    drawCircle(
        color = Color(0xFF64748B).copy(alpha = 0.45f),
        radius = radius,
        center = pos,
        style = Stroke(width = 0.9.dp.toPx())
    )

    val litColor = Color(0xFFE6ECF5)
    val topLeft = Offset(pos.x - radius, pos.y - radius)
    val discSize = Size(radius * 2f, radius * 2f)

    // Draw illuminated hemisphere (right side for waxing, left side for waning)
    if (illum >= 0.04f) {
        val startAngle = if (waxing) -90f else 90f
        drawArc(
            color = litColor,
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = topLeft,
            size = discSize
        )

        // Overlay terminator ellipse: dark for crescent (< 0.5), lit for gibbous (> 0.5)
        val terminatorRx = radius * abs(1f - 2f * illum)
        if (terminatorRx > 0.3f) {
            drawOval(
                color = if (illum < 0.5f) bgColor else litColor,
                topLeft = Offset(pos.x - terminatorRx, pos.y - radius),
                size = Size(terminatorRx * 2f, radius * 2f)
            )
        }
    }
}

private fun DrawScope.drawPlanetGlyph(
    planet: SkyPoint,
    pos: Offset,
    planetSizeScale: Float,
    isSelected: Boolean
) {
    val radius = 3.4.dp.toPx() * planetSizeScale.coerceIn(0.45f, 1.75f)

    if (isSelected) {
        drawCircle(
            color = planet.color.copy(alpha = 0.35f),
            radius = radius * 2.5f,
            center = pos
        )
    }

    // Outer glow & dark outline ring for crisp contrast
    drawCircle(
        color = planet.color.copy(alpha = 0.24f),
        radius = radius * 1.85f,
        center = pos
    )
    drawCircle(
        color = ObsidianBlack,
        radius = radius + 1.0.dp.toPx(),
        center = pos
    )
    drawCircle(
        color = planet.color,
        radius = radius,
        center = pos
    )

    // Iconic tilted ring for Saturn
    if (planet.id == "saturn") {
        val rx = radius * 2.1f
        val ry = radius * 0.7f
        drawLine(
            color = planet.color.copy(alpha = 0.9f),
            start = Offset(pos.x - rx, pos.y + ry),
            end = Offset(pos.x + rx, pos.y - ry),
            strokeWidth = 1.4.dp.toPx()
        )
    }
}

private fun DrawScope.drawSatelliteGlyph(
    sat: SkyPoint,
    pos: Offset,
    glyphScale: Float,
    isSelected: Boolean,
    paints: RadarPaints,
) {
    val isIss = sat.name == "ISS"
    val scale = (0.85f + 0.25f * glyphScale).coerceIn(0.8f, 1.45f) * if (isIss) 1.25f else 1.0f
    val coreSize = 3.8.dp.toPx() * scale
    val wingSpan = 8.5.dp.toPx() * scale

    if (isSelected || isIss) {
        drawCircle(
            color = sat.color.copy(alpha = if (isSelected) 0.32f else 0.18f),
            radius = wingSpan * 1.4f,
            center = pos
        )
    }

    // Solar panel crossbar with dark outline for readability
    drawLine(
        color = ObsidianBlack,
        start = Offset(pos.x - wingSpan, pos.y - wingSpan * 0.35f),
        end = Offset(pos.x + wingSpan, pos.y + wingSpan * 0.35f),
        strokeWidth = 3.6.dp.toPx()
    )
    drawLine(
        color = sat.color,
        start = Offset(pos.x - wingSpan, pos.y - wingSpan * 0.35f),
        end = Offset(pos.x + wingSpan, pos.y + wingSpan * 0.35f),
        strokeWidth = 1.8.dp.toPx()
    )

    // Diamond spacecraft bus
    val diamond = paints.scratchPath.apply {
        reset()
        moveTo(pos.x, pos.y - coreSize)
        lineTo(pos.x + coreSize, pos.y)
        lineTo(pos.x, pos.y + coreSize)
        lineTo(pos.x - coreSize, pos.y)
        close()
    }
    drawPath(path = diamond, color = ObsidianBlack, style = Stroke(width = 2.dp.toPx()))
    drawPath(path = diamond, color = sat.color)
}

private fun DrawScope.drawRadarGrid(
    center: Offset,
    radius: Float,
    maxRangeNm: Double,
    zoomMiles: Double,
    distanceUnit: DistanceUnit,
    projectionMode: ProjectionMode,
    showRangeRings: Boolean,
    showCompass: Boolean,
    rotationDeg: Float,
    mirrorX: Boolean,
    mirrorY: Boolean,
    gridColor: Color,
    rangeRingLineWidth: Float = 1f,
    paints: RadarPaints,
    cardinalBounds: MutableList<RectF>,
) {
    if (rangeRingLineWidth > 0f) {
        drawCircle(
            color = gridColor,
            radius = radius,
            center = center,
            style = Stroke(width = (1f * rangeRingLineWidth).dp.toPx())
        )
    }

    if (showRangeRings) {
        val ringSteps = if (projectionMode == ProjectionMode.SKY) {
            listOf(1f / 3f, 2f / 3f) // 60° and 30° elevation rings
        } else {
            listOf(0.25f, 0.50f, 0.75f)
        }
        if (rangeRingLineWidth > 0f) {
            val innerStrokePx = (0.75f * rangeRingLineWidth).dp.toPx()
            for (step in ringSteps) {
                val r = radius * step
                drawCircle(
                    color = gridColor.copy(alpha = 0.55f),
                    radius = r,
                    center = center,
                    style = Stroke(width = innerStrokePx)
                )
            }

            drawLine(
                color = gridColor.copy(alpha = 0.45f),
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = innerStrokePx
            )
            drawLine(
                color = gridColor.copy(alpha = 0.45f),
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = innerStrokePx
            )
        }

        if (projectionMode == ProjectionMode.SKY) {
            drawContext.canvas.nativeCanvas.drawText(
                "60°",
                center.x + 4.dp.toPx(),
                center.y - (radius / 3f) - 3.dp.toPx(),
                paints.rangePaint
            )
            drawContext.canvas.nativeCanvas.drawText(
                "30°",
                center.x + 4.dp.toPx(),
                center.y - (radius * 2f / 3f) - 3.dp.toPx(),
                paints.rangePaint
            )
        } else {
            val halfDisplay = RadarProjection.milesToDisplay(zoomMiles * 0.5, distanceUnit).roundToInt()
            val fullDisplay = RadarProjection.milesToDisplay(zoomMiles, distanceUnit).roundToInt()

            drawContext.canvas.nativeCanvas.drawText(
                "$halfDisplay ${distanceUnit.label}",
                center.x + 4.dp.toPx(),
                center.y - (radius * 0.5f) - 3.dp.toPx(),
                paints.rangePaint
            )
            drawContext.canvas.nativeCanvas.drawText(
                "$fullDisplay ${distanceUnit.label}",
                center.x + radius * .21f,
                center.y - radius * .83f,
                paints.rangePaint
            )
        }
    }

    if (showCompass) {
        val cardinals = listOf("N" to 0.0, "E" to 90.0, "S" to 180.0, "W" to 270.0)
        val labelRadiusNm = maxRangeNm * 0.90
        val verticalOffset = 4.dp.toPx()
        for ((label, bearing) in cardinals) {
            val pos = RadarProjection.projectToCanvas(
                bearingDeg = bearing,
                distanceNm = labelRadiusNm,
                maxRangeNm = maxRangeNm,
                center = center,
                radiusPx = radius,
                rotationDeg = rotationDeg,
                mirrorX = mirrorX,
                mirrorY = mirrorY
            )
            val baseline = pos.y + verticalOffset
            val paint = paints.cardinalPaint
            val halfWidth = paint.measureText(label) / 2f + 3.dp.toPx()
            val metrics = paint.fontMetrics
            cardinalBounds.add(RectF(
                pos.x - halfWidth, baseline + metrics.ascent,
                pos.x + halfWidth, baseline + metrics.descent,
            ))
            drawContext.canvas.nativeCanvas.drawText(label, pos.x, baseline, paint)
        }
    }
}

private fun DrawScope.drawFlightTrail(
    points: List<TrailPoint>,
    currentOffset: Offset,
    altitudeFeet: Int?,
    homeLat: Double,
    homeLon: Double,
    maxRangeNm: Double,
    projectionMode: ProjectionMode,
    canvasCenter: Offset,
    radarRadius: Float,
    rotationDeg: Float,
    mirrorX: Boolean,
    mirrorY: Boolean,
    trailColor: Color
) {
    if (points.isEmpty()) return
    val totalSegments = points.size
    val strokePx = 1.6.dp.toPx()
    var prevOffset: Offset? = null

    for (i in points.indices) {
        val pt = points[i]
        val distNm = RadarProjection.distanceNauticalMiles(homeLat, homeLon, pt.lat, pt.lon)
        val bearing = RadarProjection.initialBearing(homeLat, homeLon, pt.lat, pt.lon)
        val offset = if (projectionMode == ProjectionMode.SKY) {
            RadarProjection.projectSkyDomeToCanvas(
                bearingDeg = bearing,
                distanceNm = distNm,
                altitudeFeet = altitudeFeet,
                center = canvasCenter,
                radiusPx = radarRadius,
                rotationDeg = rotationDeg,
                mirrorX = mirrorX,
                mirrorY = mirrorY
            )
        } else {
            RadarProjection.projectToCanvas(
                bearingDeg = bearing,
                distanceNm = distNm,
                maxRangeNm = maxRangeNm,
                center = canvasCenter,
                radiusPx = radarRadius,
                rotationDeg = rotationDeg,
                mirrorX = mirrorX,
                mirrorY = mirrorY
            )
        }
        prevOffset?.let { start ->
            val progress = i.toFloat() / totalSegments.toFloat()
            val alpha = (0.08f + 0.68f * progress).coerceIn(0.08f, 0.76f)
            drawLine(
                color = trailColor.copy(alpha = alpha),
                start = start,
                end = offset,
                strokeWidth = strokePx
            )
        }
        prevOffset = offset
    }

    prevOffset?.let { lastPt ->
        drawLine(
            color = trailColor.copy(alpha = 0.78f),
            start = lastPt,
            end = currentOffset,
            strokeWidth = strokePx
        )
    }
}

private fun DrawScope.drawDestinationArc(
    target: ProjectedTarget,
    destLat: Double,
    destLon: Double,
    canvasCenter: Offset,
    radarRadius: Float,
    rotationDeg: Float,
    mirrorX: Boolean,
    mirrorY: Boolean,
    accentColor: Color,
    paints: RadarPaints
) {
    val destBearing = RadarProjection.initialBearing(target.displayLat, target.displayLon, destLat, destLon)
    var angleDeg = destBearing + rotationDeg - 90.0
    if (mirrorX) angleDeg = 180.0 - angleDeg
    if (mirrorY) angleDeg = -angleDeg
    val rad = Math.toRadians(angleDeg)

    val start = target.canvasOffset
    val arcLen = min(radarRadius * 0.42f, 84.dp.toPx())
    val end = Offset(
        start.x + (arcLen * cos(rad)).toFloat(),
        start.y + (arcLen * sin(rad)).toFloat()
    )
    // Gentle great-circle curve perpendicular offset
    val midX = (start.x + end.x) / 2f
    val midY = (start.y + end.y) / 2f
    val perpRad = rad + Math.PI / 2.0
    val bulge = arcLen * 0.14f
    val ctrl = Offset(
        midX + (bulge * cos(perpRad)).toFloat(),
        midY + (bulge * sin(perpRad)).toFloat()
    )

    val path = paints.arcPath.apply {
        reset()
        moveTo(start.x, start.y)
        quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
    }
    drawPath(
        path = path,
        color = accentColor.copy(alpha = 0.45f),
        style = Stroke(width = 1.2.dp.toPx())
    )
    drawCircle(
        color = accentColor.copy(alpha = 0.75f),
        radius = 2.dp.toPx(),
        center = end
    )
}

private fun DrawScope.drawCalibrationHud(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    mirrorX: Boolean,
    mirrorY: Boolean,
    projectionMode: ProjectionMode,
    formattedZoom: String,
    paints: RadarPaints
) {
    val hudColor = TelemetryCyan.copy(alpha = 0.75f)
    val tickInner = radius - 6.dp.toPx()
    val tickMajorInner = radius - 11.dp.toPx()

    // 30-degree calibration bezel ticks
    for (deg in 0 until 360 step 15) {
        val isMajor = deg % 90 == 0
        val rad = Math.toRadians(deg.toDouble() - 90.0)
        val rIn = if (isMajor) tickMajorInner else tickInner
        drawLine(
            color = hudColor.copy(alpha = if (isMajor) 0.9f else 0.45f),
            start = Offset(center.x + (rIn * cos(rad)).toFloat(), center.y + (rIn * sin(rad)).toFloat()),
            end = Offset(center.x + (radius * cos(rad)).toFloat(), center.y + (radius * sin(rad)).toFloat()),
            strokeWidth = if (isMajor) 1.6.dp.toPx() else 0.9.dp.toPx()
        )
    }

    // Center optical alignment crosshair
    val cross = 14.dp.toPx()
    drawLine(
        color = hudColor,
        start = Offset(center.x - cross, center.y),
        end = Offset(center.x + cross, center.y),
        strokeWidth = 1.1.dp.toPx()
    )
    drawLine(
        color = hudColor,
        start = Offset(center.x, center.y - cross),
        end = Offset(center.x, center.y + cross),
        strokeWidth = 1.1.dp.toPx()
    )

    val mir = buildString {
        if (mirrorX) append("X")
        if (mirrorY) append("Y")
        if (isEmpty()) append("OFF")
    }
    val projTag = if (projectionMode == ProjectionMode.SKY) "DOME" else "MAP"
    val hudLine = "ROT ${rotationDeg.roundToInt()}° · MIR $mir · $projTag · $formattedZoom"
    paints.hudPaint.textAlign = Paint.Align.CENTER
    drawContext.canvas.nativeCanvas.drawText(
        hudLine,
        center.x,
        center.y + radius - 16.dp.toPx(),
        paints.hudPaint
    )
}

private fun DrawScope.drawAirportRunways(
    runways: List<Runway>,
    homeLat: Double,
    homeLon: Double,
    maxRangeNm: Double,
    canvasCenter: Offset,
    radarRadius: Float,
    rotationDeg: Float,
    mirrorX: Boolean,
    mirrorY: Boolean,
    runwaySizeScale: Float = 1f,
    paints: RadarPaints
) {
    val labelOffsetUp = 3.dp.toPx()
    val labelOffsetDown = 9.dp.toPx()
    val strokePx = (2.5f * runwaySizeScale).dp.toPx()

    for (rw in runways) {
        val distLe = RadarProjection.distanceNauticalMiles(homeLat, homeLon, rw.leLat, rw.leLon)
        val bearingLe = RadarProjection.initialBearing(homeLat, homeLon, rw.leLat, rw.leLon)
        val pLe = RadarProjection.projectToCanvas(
            bearingDeg = bearingLe,
            distanceNm = distLe,
            maxRangeNm = maxRangeNm,
            center = canvasCenter,
            radiusPx = radarRadius,
            rotationDeg = rotationDeg,
            mirrorX = mirrorX,
            mirrorY = mirrorY
        )

        val distHe = RadarProjection.distanceNauticalMiles(homeLat, homeLon, rw.heLat, rw.heLon)
        val bearingHe = RadarProjection.initialBearing(homeLat, homeLon, rw.heLat, rw.heLon)
        val pHe = RadarProjection.projectToCanvas(
            bearingDeg = bearingHe,
            distanceNm = distHe,
            maxRangeNm = maxRangeNm,
            center = canvasCenter,
            radiusPx = radarRadius,
            rotationDeg = rotationDeg,
            mirrorX = mirrorX,
            mirrorY = mirrorY
        )

        val midX = (pLe.x + pHe.x) / 2f
        val midY = (pLe.y + pHe.y) / 2f
        val scaledLe = Offset(midX + (pLe.x - midX) * runwaySizeScale, midY + (pLe.y - midY) * runwaySizeScale)
        val scaledHe = Offset(midX + (pHe.x - midX) * runwaySizeScale, midY + (pHe.y - midY) * runwaySizeScale)

        drawLine(
            color = TelemetryCyan.copy(alpha = 0.85f),
            start = scaledLe,
            end = scaledHe,
            strokeWidth = strokePx
        )

        if (maxRangeNm <= 45.0) {
            drawContext.canvas.nativeCanvas.drawText(rw.leIdent, scaledLe.x, scaledLe.y - labelOffsetUp, paints.runwayLabelPaint)
            drawContext.canvas.nativeCanvas.drawText(rw.heIdent, scaledHe.x, scaledHe.y + labelOffsetDown, paints.runwayLabelPaint)
        }
    }
}

/**
 * Draws an individual aircraft glyph scaled by glyphSizePx, with dark silhouette outline for crisp contrast.
 */
private fun DrawScope.drawAircraftGlyphOnly(
    target: ProjectedTarget,
    color: Color,
    isSelected: Boolean,
    glyphScale: Float,
    rotationDeg: Float,
    mirrorX: Boolean,
    mirrorY: Boolean,
    paints: RadarPaints
) {
    val center = target.canvasOffset
    val trkDeg = target.aircraft.trackDeg ?: target.bearingDeg

    if (isSelected) {
        drawCircle(
            color = TelemetryCyan.copy(alpha = 0.30f),
            radius = 18.dp.toPx() * glyphScale,
            center = center
        )
        drawCircle(
            color = TelemetryCyan,
            radius = 14.dp.toPx() * glyphScale,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )
    }

    var angleDeg = trkDeg + rotationDeg - 90.0
    if (mirrorX) angleDeg = 180.0 - angleDeg
    if (mirrorY) angleDeg = -angleDeg
    val angleRad = Math.toRadians(angleDeg)

    // Adjustable airplane silhouette scaled cleanly from cfg.glyphSizePx
    val noseLen = 11.5.dp.toPx() * glyphScale
    val wingLen = 9.0.dp.toPx() * glyphScale
    val wingNotch = 3.4.dp.toPx() * glyphScale
    val tailLen = 5.8.dp.toPx() * glyphScale
    val tailNotch = 2.4.dp.toPx() * glyphScale

    val nose = Offset(
        center.x + (noseLen * cos(angleRad)).toFloat(),
        center.y + (noseLen * sin(angleRad)).toFloat()
    )
    val leftWing = Offset(
        center.x + (wingLen * cos(angleRad + Math.toRadians(130.0))).toFloat(),
        center.y + (wingLen * sin(angleRad + Math.toRadians(130.0))).toFloat()
    )
    val leftBody = Offset(
        center.x + (wingNotch * cos(angleRad + Math.toRadians(154.0))).toFloat(),
        center.y + (wingNotch * sin(angleRad + Math.toRadians(154.0))).toFloat()
    )
    val leftTail = Offset(
        center.x + (tailLen * cos(angleRad + Math.toRadians(167.0))).toFloat(),
        center.y + (tailLen * sin(angleRad + Math.toRadians(167.0))).toFloat()
    )
    val tailCenter = Offset(
        center.x - (tailNotch * cos(angleRad)).toFloat(),
        center.y - (tailNotch * sin(angleRad)).toFloat()
    )
    val rightTail = Offset(
        center.x + (tailLen * cos(angleRad - Math.toRadians(167.0))).toFloat(),
        center.y + (tailLen * sin(angleRad - Math.toRadians(167.0))).toFloat()
    )
    val rightBody = Offset(
        center.x + (wingNotch * cos(angleRad - Math.toRadians(154.0))).toFloat(),
        center.y + (wingNotch * sin(angleRad - Math.toRadians(154.0))).toFloat()
    )
    val rightWing = Offset(
        center.x + (wingLen * cos(angleRad - Math.toRadians(130.0))).toFloat(),
        center.y + (wingLen * sin(angleRad - Math.toRadians(130.0))).toFloat()
    )

    val path = paints.scratchPath.apply {
        reset()
        moveTo(nose.x, nose.y)
        lineTo(leftWing.x, leftWing.y)
        lineTo(leftBody.x, leftBody.y)
        lineTo(leftTail.x, leftTail.y)
        lineTo(tailCenter.x, tailCenter.y)
        lineTo(rightTail.x, rightTail.y)
        lineTo(rightBody.x, rightBody.y)
        lineTo(rightWing.x, rightWing.y)
        close()
    }

    // Crisp dark silhouette outline + solid altitude-colored fill
    drawPath(path = path, color = ObsidianBlack, style = Stroke(width = 2.6.dp.toPx()))
    drawPath(path = path, color = color)
}

private fun overlapArea(a: RectF, b: RectF): Float {
    val ix = min(a.right, b.right) - max(a.left, b.left)
    val iy = min(a.bottom, b.bottom) - max(a.top, b.top)
    return if (ix > 0f && iy > 0f) ix * iy else 0f
}

/**
 * Draws an aircraft label pill in a second pass with smart inward edge flipping,
 * circular boundary clamping (preventing edge clipping), and bounding-box collision avoidance.
 */
private fun DrawScope.drawAircraftLabelSmart(
    target: ProjectedTarget,
    isSelected: Boolean,
    primaryLabel: String?,
    subLabel: String?,
    glyphScale: Float,
    labelRotationDeg: Float,
    mirrorX: Boolean,
    canvasCenter: Offset,
    radarRadius: Float,
    placedRects: MutableList<RectF>,
    paints: RadarPaints
) {
    if (primaryLabel == null && subLabel == null) return
    val primaryText = primaryLabel ?: (subLabel ?: "")
    val subText = if (primaryLabel != null) subLabel else null
    val labelPaint = if (isSelected) paints.selectedAircraftLabelPaint else paints.aircraftLabelPaint
    val subPaint = if (subText != null) paints.aircraftSubLabelPaint else null

    val padX = 4.5.dp.toPx()
    val padY = 2.5.dp.toPx()
    val primaryWidth = labelPaint.measureText(primaryText)
    val subWidth = if (subText != null && subPaint != null) subPaint.measureText(subText) else 0f
    val boxWidth = max(primaryWidth, subWidth) + padX * 2f

    val fm = labelPaint.fontMetrics
    val lineHeight = fm.descent - fm.ascent
    val subHeight = if (subText != null && subPaint != null) {
        val sfm = subPaint.fontMetrics
        (sfm.descent - sfm.ascent) + 1.dp.toPx()
    } else {
        0f
    }
    val boxHeight = lineHeight + subHeight + padY * 2f

    val center = target.canvasOffset
    val gapX = (11.dp.toPx() * glyphScale).coerceIn(7.dp.toPx(), 20.dp.toPx()) + 3.dp.toPx()
    val gapY = (10.dp.toPx() * glyphScale).coerceIn(6.dp.toPx(), 18.dp.toPx()) + 3.dp.toPx()

    // Prefer placing inward toward center when near the left/right edges
    val defaultLeft = when {
        center.x > canvasCenter.x + radarRadius * 0.35f -> true
        center.x < canvasCenter.x - radarRadius * 0.35f -> false
        else -> mirrorX
    }

    fun drawWithoutDetails() {
        if (primaryLabel != null && subLabel != null) {
            drawAircraftLabelSmart(
                target, isSelected, primaryLabel, null, glyphScale, labelRotationDeg,
                mirrorX, canvasCenter, radarRadius, placedRects, paints,
            )
        }
    }

    val safeR = (radarRadius - 6.dp.toPx()).coerceAtLeast(0f)
    val halfWidth = boxWidth * 0.5f
    val verticalReach = sqrt((safeR * safeR - halfWidth * halfWidth).coerceAtLeast(0f))
    if (verticalReach * 2f < boxHeight) {
        drawWithoutDetails()
        return
    }
    val minY = canvasCenter.y - verticalReach
    val maxY = canvasCenter.y + verticalReach - boxHeight

    fun clampRectToCircle(rawLeft: Float, rawTop: Float): RectF {
        val clampedTop = rawTop.coerceIn(minY, maxY)
        val dy = max(abs(clampedTop - canvasCenter.y), abs(clampedTop + boxHeight - canvasCenter.y))
        val chordHalf = sqrt((safeR * safeR - dy * dy).coerceAtLeast(0f))
        val minLeft = canvasCenter.x - chordHalf
        val maxLeft = (canvasCenter.x + chordHalf - boxWidth).coerceAtLeast(minLeft)
        val clampedLeft = rawLeft.coerceIn(minLeft, maxLeft)
        return RectF(clampedLeft, clampedTop, clampedLeft + boxWidth, clampedTop + boxHeight)
    }

    val leftCandidateLeft = center.x - gapX - boxWidth
    val rightCandidateLeft = center.x + gapX
    val midTop = center.y - boxHeight * 0.5f
    val centeredLeft = center.x - boxWidth * 0.5f
    val aboveTop = center.y - gapY - boxHeight
    val belowTop = center.y + gapY

    val candidates = listOf(
        if (defaultLeft) clampRectToCircle(leftCandidateLeft, midTop) else clampRectToCircle(rightCandidateLeft, midTop),
        if (defaultLeft) clampRectToCircle(rightCandidateLeft, midTop) else clampRectToCircle(leftCandidateLeft, midTop),
        clampRectToCircle(centeredLeft, aboveTop),
        clampRectToCircle(centeredLeft, belowTop)
    )

    var bestRect = candidates[0]
    var bestOverlap = Float.MAX_VALUE
    for (cand in candidates) {
        var totalOverlap = 0f
        for (existing in placedRects) {
            totalOverlap += overlapArea(cand, existing)
        }
        if (totalOverlap < bestOverlap) {
            bestOverlap = totalOverlap
            bestRect = cand
            if (totalOverlap == 0f) break
        }
    }

    if (bestOverlap > 0f && !isSelected) {
        drawWithoutDetails()
        return
    }

    val margin = 2.dp.toPx()
    placedRects.add(
        RectF(
            bestRect.left - margin,
            bestRect.top - margin,
            bestRect.right + margin,
            bestRect.bottom + margin
        )
    )

    labelPaint.textAlign = Paint.Align.LEFT
    val drawX = bestRect.left + padX
    val baselineY = bestRect.top + padY - fm.ascent
    val leaderEnd = Offset(
        center.x.coerceIn(bestRect.left, bestRect.right),
        center.y.coerceIn(bestRect.top, bestRect.bottom),
    )
    val leader = leaderEnd - center
    val clearance = (8.dp.toPx() * glyphScale).coerceIn(7.dp.toPx(), 18.dp.toPx())
    if (leader.getDistance() > clearance + 3.dp.toPx() && abs(labelRotationDeg) <= 0.5f) {
        drawLine(
            color = Color(labelPaint.color).copy(alpha = 0.45f),
            start = center + leader * (clearance / leader.getDistance()),
            end = leaderEnd,
            strokeWidth = 0.8.dp.toPx(),
        )
    }

    val nativeCanvas = drawContext.canvas.nativeCanvas
    if (abs(labelRotationDeg) > 0.5f) {
        nativeCanvas.withRotation(labelRotationDeg, bestRect.centerX(), bestRect.centerY()) {
            drawLabelPill(
                text = primaryText,
                x = drawX,
                baselineY = baselineY,
                paint = labelPaint,
                selected = isSelected,
                paints = paints,
                subText = subText,
                subPaint = subPaint
            )
        }
    } else {
        drawLabelPill(
            text = primaryText,
            x = drawX,
            baselineY = baselineY,
            paint = labelPaint,
            selected = isSelected,
            paints = paints,
            subText = subText,
            subPaint = subPaint
        )
    }
}
