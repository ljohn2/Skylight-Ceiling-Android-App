package com.example.skylight.ui.screens

import androidx.core.content.edit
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
import com.example.skylight.ui.theme.*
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
internal fun ProjectorControls(
    cfg: SkylightConfig,
    update: ((SkylightConfig) -> SkylightConfig) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val prefs = LocalContext.current.getSharedPreferences("night_scenes", 0)
    var scenes by remember { mutableStateOf(prefs.all.keys.sorted()) }
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<String?>(null) }
    var invalidScene by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(DeepSpaceSurface).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Brightness", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text("${(cfg.brightness*100).roundToInt()}%", color = TelemetryCyan, fontSize = 21.sp)
        }
        Slider(value = cfg.brightness, onValueChange = { v -> update { it.copy(brightness = v) } },
            valueRange = 0.1f..1f, modifier = Modifier.testTag("brightness_slider").semantics { contentDescription = "Projection brightness" },
            thumb = { NightThumb() }, track = { NightTrack(it) })
        Text("Projection", style = MaterialTheme.typography.labelLarge, color = MutedSlate)
        Row(Modifier.padding(top=8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProjectionMode.entries.forEach { mode ->
                val selected = cfg.projectionMode == mode
                Surface(onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    update { it.copy(projectionMode = mode) }
                }, modifier = Modifier.weight(1f).testTag("projection_chip_${mode.wireValue}").semantics { this.selected = selected },
                    shape = RoundedCornerShape(12.dp), color = if (selected) TelemetryCyan else ElevatedCockpitSurface) {
                    Box(Modifier.heightIn(min=48.dp), contentAlignment = Alignment.Center) {
                        Text(mode.label, color = if (selected) ObsidianBlack else LuminousIce, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        HorizontalDivider(Modifier.padding(top = 16.dp), color = GridLineBlue)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Scenes", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            TextButton({ name = ""; naming = true }) { Text("+ Save scene") }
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
