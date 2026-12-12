package com.example.skylight.ui.screens

import androidx.compose.animation.core.*
import androidx.core.content.edit
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.skylight.model.*
import com.example.skylight.ui.AppScreen
import com.example.skylight.ui.SkylightControlUiState
import com.example.skylight.ui.components.SkylightScreenHeader
import com.example.skylight.ui.theme.*
import com.example.skylight.util.SkyAstronomyEngine
import kotlin.math.*

@Composable
internal fun NightIcon(page: AppScreen) {
    val ink = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24
        fun pt(x: Int, y: Int) = Offset(x*u,y*u)
        fun line(points: List<Offset>) {
            points.zipWithNext { a,b -> drawLine(ink,a,b,1.8f*u,StrokeCap.Round) }
        }
        when (page) {
            AppScreen.HOME -> line(listOf(pt(2,11),pt(12,3),pt(22,11),pt(20,11),pt(20,21),pt(15,21),pt(15,14),pt(9,14),pt(9,21),pt(4,21),pt(4,11),pt(2,11)))
            AppScreen.LIVE_RADAR -> {
                drawCircle(ink,9*u,style=Stroke(1.6f*u))
                drawCircle(ink,5*u,style=Stroke(1.4f*u))
                line(listOf(center,pt(18,6)))
                drawCircle(ink,1.7f*u,pt(8,14))
            }
            AppScreen.RADIO_DEBUG -> line(listOf(pt(12,2),pt(14,5),pt(14,10),pt(22,15),pt(22,17),pt(14,15),pt(14,19),pt(16,22),pt(12,21),pt(8,22),pt(10,19),pt(10,15),pt(2,17),pt(2,15),pt(10,10),pt(10,5),pt(12,2)))
            AppScreen.CONTROL_PANEL -> for (y in listOf(5,12,19)) {
                val x = if (y==12) 15 else 9
                line(listOf(pt(3,y),pt(x-3,y)))
                line(listOf(pt(x+3,y),pt(21,y)))
                drawCircle(ink,2.5f*u,pt(x,y),style=Stroke(1.7f*u))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NightHome(
    state: SkylightControlUiState,
    update: ((SkylightConfig) -> SkylightConfig) -> Unit,
    navigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    val haptic = LocalHapticFeedback.current
    val prefs = LocalContext.current.getSharedPreferences("night_scenes", 0)
    var scenes by remember { mutableStateOf(prefs.all.keys.sorted()) }
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<String?>(null) }
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    var invalidScene by remember { mutableStateOf(false) }
    val enabled = state.piConnected
    val glow by animateFloatAsState(cfg.brightness, spring(stiffness = 250f), label = "Horizon")
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SkylightScreenHeader("Skylight", if (enabled) "Connected · ${state.status.source.label}" else "Projector offline",
            if (enabled) "${state.status.count} aircraft" else "Offline", if (enabled) EmeraldStatus else AltitudeGold)
        Box(Modifier.fillMaxWidth().heightIn(min = (windowHeight * .345f).coerceIn(190.dp, 340.dp)).clip(RoundedCornerShape(24.dp))
            .clickable { navigate(AppScreen.LIVE_RADAR) }) {
            Horizon(cfg, glow, Modifier.matchParentSize())
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                Text(cfg.locationName.ifBlank { "Your sky" }, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = LuminousIce)
                Text("Open sky  ↗", color = TelemetryCyan, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (!enabled) {
            Text(state.piConnectionMessage ?: "Connect your Skylight Pi to control the projection.", color = MutedSlate)
            Button({ navigate(AppScreen.CONTROL_PANEL) }, Modifier.fillMaxWidth()) { Text("Connection settings") }
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(DeepSpaceSurface).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Brightness", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text("${(cfg.brightness*100).roundToInt()}%", color = TelemetryCyan, fontSize = 21.sp)
                }
                Slider(value = cfg.brightness, onValueChange = { v -> update { it.copy(brightness = v) } },
                    valueRange = 0.1f..1f, modifier = Modifier.testTag("overview_brightness_slider").semantics { contentDescription = "Projection brightness" },
                    thumb = { NightThumb() }, track = { NightTrack(it) })
                Text("Projection", style = MaterialTheme.typography.labelLarge, color = MutedSlate)
                Row(Modifier.padding(top=8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProjectionMode.entries.forEach { mode ->
                        val selected = cfg.projectionMode == mode
                        Surface(onClick = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            update { it.copy(projectionMode = mode) }
                        }, modifier = Modifier.weight(1f).semantics { this.selected = selected },
                            shape = RoundedCornerShape(12.dp), color = if (selected) TelemetryCyan else ElevatedCockpitSurface) {
                            Box(Modifier.heightIn(min=48.dp), contentAlignment = Alignment.Center) {
                                Text(mode.label, color = if (selected) ObsidianBlack else LuminousIce, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Themes", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    TextButton({ name = ""; naming = true }) { Text("+ Save scene") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { theme ->
                        val selected = theme == cfg.theme
                        val tint = when (theme) {
                            ThemeMode.AMBIENT -> TelemetryCyan
                            ThemeMode.TELEMETRY -> EmeraldStatus
                            ThemeMode.FOCUS -> AltitudeGold
                        }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(Brush.verticalGradient(listOf(tint.copy(alpha=.21f),DeepSpaceSurface)))
                            .border(1.dp, if (selected) tint else Color.Transparent, RoundedCornerShape(16.dp))
                            .clickable { update { it.copy(theme = theme) } }.semantics { this.selected = selected }
                            .padding(vertical=14.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Canvas(Modifier.size(28.dp)) {
                                val u=size.width/28
                                when (theme) {
                                    ThemeMode.AMBIENT -> for (j in 1..3) drawCircle(tint.copy(alpha=1f/j),j*4*u,style=Stroke(u*1.5f))
                                    ThemeMode.FOCUS -> { drawCircle(tint,10*u,style=Stroke(1.5f*u)); drawCircle(tint,4*u) }
                                    ThemeMode.TELEMETRY -> listOf(6,14,22,10,16).forEachIndexed { k,v ->
                                        val x=(4+k*5)*u
                                        drawLine(tint,Offset(x,center.y-v*u/2),Offset(x,center.y+v*u/2),2*u,StrokeCap.Round)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(theme.label,style=MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (scenes.isNotEmpty()) {
                    Text("Saved scenes", Modifier.padding(top = 18.dp), color = MutedSlate,
                        style = MaterialTheme.typography.labelLarge)
                }
                scenes.forEach { key ->
                    Row(Modifier.fillMaxWidth().padding(top=8.dp),verticalAlignment=Alignment.CenterVertically) {
                        TextButton({
                            val parts = (prefs.all[key] as? String)?.split('|').orEmpty()
                            val theme = ThemeMode.entries.find { it.name == parts.getOrNull(0) }
                            val brightness = parts.getOrNull(1)?.toFloatOrNull()
                            val projection = ProjectionMode.entries.find { it.name == parts.getOrNull(2) }
                            if (parts.size != 3 || theme == null || projection == null ||
                                brightness == null || brightness !in 0.1f..1f) {
                                invalidScene = true
                            } else {
                                update { it.copy(theme = theme, brightness = brightness, projectionMode = projection) }
                            }
                        },Modifier.weight(1f)) { Text(key) }
                        TextButton({ removing = key }) { Text("Delete",color = MutedSlate) }
                    }
                }
            }
            state.feedbackMessage?.let { Text(it, color=MutedSlate) }
        }
    }
    if (invalidScene) AlertDialog(
        onDismissRequest = { invalidScene = false },
        title = { Text("Cannot load scene") },
        text = { Text("This scene has missing or unsupported settings. Your projection is unchanged.") },
        confirmButton = { TextButton({ invalidScene = false }) { Text("OK") } }
    )
    if (naming) AlertDialog(onDismissRequest={ naming=false }, title={ Text("Save scene") },
        text={ Column {
            Text("Save the theme, brightness and projection mode on this phone.")
            val duplicate = name.trim() in scenes
            OutlinedTextField(name, { name = it.take(40) }, singleLine = true,
                label = { Text("Scene name") }, isError = duplicate,
                supportingText = { if (duplicate) Text("Name already used. Choose another.") })

        } }, confirmButton={ TextButton({
            prefs.edit { putString(name.trim(),"${cfg.theme.name}|${cfg.brightness}|${cfg.projectionMode.name}") }
            scenes=prefs.all.keys.sorted()
            naming=false
        },enabled=name.isNotBlank() && name.trim() !in scenes) { Text("Save") } },
        dismissButton={ TextButton({ naming=false }) { Text("Cancel") } })
    removing?.let { key ->
        AlertDialog(onDismissRequest={ removing=null },title={ Text("Delete $key?") },
            confirmButton={ TextButton({
                prefs.edit { remove(key) }
                scenes=prefs.all.keys.sorted()
                removing=null
            }) { Text("Delete") } },dismissButton={ TextButton({ removing=null }) { Text("Cancel") } })
    }
}

@Composable
internal fun NightThumb() {
    Box(Modifier.size(22.dp).background(LuminousIce,CircleShape).border(3.dp,TelemetryCyan,CircleShape))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NightTrack(state: SliderState) {
    val fraction = (state.value-state.valueRange.start)/(state.valueRange.endInclusive-state.valueRange.start)
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(GridLineBlue)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f,1f))
            .background(Brush.horizontalGradient(listOf(Color(0xFF4364DA),TelemetryCyan,AltitudeSkyBlue))))
    }
}

@Composable
private fun Horizon(cfg: SkylightConfig, brightness: Float, modifier: Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60000)
            now = System.currentTimeMillis()
        }
    }
    val sky = remember(now,cfg.centerLat,cfg.centerLon,cfg.starMagLimit,cfg.showStars,cfg.showPlanets,cfg.showMoon,cfg.showSun) {
        SkyAstronomyEngine.computeSkySnapshot(cfg.centerLat,cfg.centerLon,now,cfg.starMagLimit.toDouble(),
            emptyMap(),cfg.showStars,cfg.showPlanets,cfg.showSun,cfg.showMoon)
    }
    val shimmer = rememberInfiniteTransition(label="Starlight").animateFloat(0f,6.283f,
        infiniteRepeatable(tween(6800,easing=LinearEasing)),label="Twinkle")
    val hue by animateColorAsState(when(cfg.theme) {
        ThemeMode.AMBIENT -> Color(0xFF579AFF)
        ThemeMode.TELEMETRY -> Color(0xFF26CBBE)
        ThemeMode.FOCUS -> Color(0xFFF39A66)
    },label="Scene")
    Canvas(modifier) {
        val w=size.width
        val h=size.height
        val phase = shimmer.value
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0A142B),Color(0xFF162B56),hue,DeepSpaceSurface)))
        drawRect(Brush.radialGradient(listOf(hue.copy(alpha=.75f*brightness),Color.Transparent),Offset(w*.68f,h*.68f),w*.61f))
        // Panoramic horizon, azimuth wraps at north.
        (sky.stars+sky.planets+listOfNotNull(sky.sun,sky.moon)).forEachIndexed { i,body ->
            val point=Offset(w*(body.azimuthDeg/360).toFloat(),h*(.65f-.64f*(body.altitudeDeg/90).toFloat()))
            val r=when(body) {
                sky.moon -> 8.dp.toPx()
                sky.sun -> 6.dp.toPx()
                else -> (1.55f-body.magnitude.toFloat()*.24f).coerceIn(.7f,2.7f).dp.toPx()
            }
            val opacity=(.8f+.19f*sin(phase+i))*(.45f+.55f*brightness)
            drawCircle(Brush.radialGradient(listOf(body.color.copy(alpha=.29f*opacity),Color.Transparent),point,r*5),r*5,point)
            drawCircle(body.color,r,point,opacity)
            if (body == sky.moon) {
                val lit = sky.moonIlluminationFraction.coerceIn(0f,1f)
                val side = if (sky.moonWaxing) 1f else -1f
                drawCircle(Color(0xFF293B61),r,point)
                for (row in -r.toInt()..r.toInt()) {
                    val dx = sqrt(r*r-row*row)*side
                    drawLine(LuminousIce,point+Offset(dx*(1-2*lit),row.toFloat()),
                        point+Offset(dx,row.toFloat()),1.2f)
                }
            }
        }
        repeat(3) { layer ->
            val path=Path().apply {
                moveTo(0f,h)
                for (j in 0..120) {
                    val x=j/120f
                    val y=.61f+layer*.09f+.06f*sin(x*10+layer*5)+.026f*sin(x*29+layer)+.009f*sin(x*96)+.005f*sin(x*212+layer)
                    lineTo(x*w,y*h)
                }
                lineTo(w,h)
                close()
            }
            drawPath(path,listOf(Color(0xFF223D68),Color(0xFF152743),DeepSpaceSurface)[layer])
        }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent,DeepSpaceSurface),startY=h*.53f))
    }
}
