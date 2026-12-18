package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ControlScheme
import com.example.data.GameSettings
import com.example.data.GraphicsPreset
import com.example.data.WeatherType
import com.example.ui.theme.ApexEmerald
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.AsphaltVoid
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.GlassScrim
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdateSettings: (GameSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableIntStateOf(0) } // 0=GRAPHICS, 1=CONTROLS, 2=GAMEPLAY & WORLD
    val tabs = listOf("GRAPHICS", "CONTROLS", "GAMEPLAY & WORLD")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AsphaltVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(GlassScrim).border(1.dp, CarbonOutline, RoundedCornerShape(10.dp)),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = TextPrimary)
                }
                Text("SETTINGS", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { idx, label ->
                    val sel = tab == idx
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { tab = idx },
                        color = if (sel) RacingAmber else CarbonElevated,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = if (sel) AsphaltVoid else TextPrimary)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (tab) {
                0 -> {
                    item {
                        SettingGroup("GRAPHICS PRESET") {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                GraphicsPreset.entries.forEach { preset ->
                                    val sel = settings.graphicsPreset == preset
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                onUpdateSettings(
                                                    settings.copy(
                                                        graphicsPreset = preset,
                                                        resolutionScale = preset.resolutionScale,
                                                        fpsLimit = preset.targetFps,
                                                        shadowQuality = if (preset.shadows) 2 else 0,
                                                        reflectionQuality = if (preset.reflections) 2 else 0,
                                                        environmentDetail = preset.ordinal.coerceIn(0, 2),
                                                    )
                                                )
                                            },
                                        color = if (sel) RacingAmber else CarbonElevated,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(preset.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (sel) AsphaltVoid else TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SettingSlider("Resolution Scale", "${(settings.resolutionScale * 100).toInt()}%", settings.resolutionScale, 0.5f..1.0f) {
                            onUpdateSettings(settings.copy(resolutionScale = it))
                        }
                    }
                    item {
                        SettingQualityRow("Texture Quality", settings.textureQuality) { onUpdateSettings(settings.copy(textureQuality = it)) }
                    }
                    item {
                        SettingQualityRow("Shadow Quality", settings.shadowQuality) { onUpdateSettings(settings.copy(shadowQuality = it)) }
                    }
                    item {
                        SettingQualityRow("Reflection Quality", settings.reflectionQuality) { onUpdateSettings(settings.copy(reflectionQuality = it)) }
                    }
                    item {
                        SettingQualityRow("Environment Detail (LOD)", settings.environmentDetail) { onUpdateSettings(settings.copy(environmentDetail = it)) }
                    }
                    item {
                        SettingGroup("FRAME RATE & POST-FX") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(30, 60).forEach { fps ->
                                    val sel = settings.fpsLimit == fps
                                    Surface(
                                        modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp)).clickable { onUpdateSettings(settings.copy(fpsLimit = fps)) },
                                        color = if (sel) NitroCyan else CarbonElevated,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("$fps FPS TARGET", style = MaterialTheme.typography.labelLarge, color = if (sel) AsphaltVoid else TextPrimary)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            SettingToggle("Performance Mode (Mid-Range Optimization)", settings.performanceMode) { onUpdateSettings(settings.copy(performanceMode = it)) }
                            SettingToggle("Anti-Aliasing", settings.antiAliasing) { onUpdateSettings(settings.copy(antiAliasing = it)) }
                            SettingToggle("Speed Motion Blur", settings.motionBlur) { onUpdateSettings(settings.copy(motionBlur = it)) }
                        }
                    }
                }
                1 -> {
                    item {
                        SettingGroup("STEERING SCHEME") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                ControlScheme.entries.forEach { scheme ->
                                    val sel = settings.controlScheme == scheme
                                    Surface(
                                        modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp)).clickable { onUpdateSettings(settings.copy(controlScheme = scheme)) },
                                        color = if (sel) RacingAmber else CarbonElevated,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(scheme.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = if (sel) AsphaltVoid else TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SettingSlider("Steering Sensitivity", "${(settings.controlSensitivity * 100).toInt()}%", settings.controlSensitivity, 0.2f..1.0f) {
                            onUpdateSettings(settings.copy(controlSensitivity = it))
                        }
                    }
                    item {
                        SettingSlider("Button Vertical Position", "${settings.buttonVerticalOffset.toInt()} dp", settings.buttonVerticalOffset, -12f..36f) {
                            onUpdateSettings(settings.copy(buttonVerticalOffset = it))
                        }
                    }
                    item {
                        SettingSlider("Driving Assistance (Grip Stabilizer)", "${(settings.drivingAssist * 100).toInt()}%", settings.drivingAssist, 0f..1.0f) {
                            onUpdateSettings(settings.copy(drivingAssist = it))
                        }
                    }
                }
                else -> {
                    item {
                        SettingSlider("Traffic Density", "${(settings.trafficDensity * 100).toInt()}%", settings.trafficDensity, 0f..1.0f) {
                            onUpdateSettings(settings.copy(trafficDensity = it))
                        }
                    }
                    item {
                        SettingSlider("Camera Responsiveness", "${(settings.cameraSensitivity * 100).toInt()}%", settings.cameraSensitivity, 0.2f..1.0f) {
                            onUpdateSettings(settings.copy(cameraSensitivity = it))
                        }
                    }
                    item {
                        SettingSlider("Engine & SFX Volume", "${(settings.soundVolume * 100).toInt()}%", settings.soundVolume, 0f..1.0f) {
                            onUpdateSettings(settings.copy(soundVolume = it))
                        }
                    }
                    item {
                        SettingSlider("Music Volume", "${(settings.musicVolume * 100).toInt()}%", settings.musicVolume, 0f..1.0f) {
                            onUpdateSettings(settings.copy(musicVolume = it))
                        }
                    }
                    item {
                        SettingGroup("DAY / NIGHT CYCLE & WEATHER") {
                            SettingToggle("Dynamic 24-Hour Cycle", settings.autoDayNightCycle) { onUpdateSettings(settings.copy(autoDayNightCycle = it)) }
                            SettingSlider("Time of Day", formatTimeClock(settings.timeOfDayHours), settings.timeOfDayHours, 0f..23.9f) {
                                onUpdateSettings(settings.copy(timeOfDayHours = it))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WeatherType.entries.forEach { w ->
                                    val sel = settings.weather == w
                                    Surface(
                                        modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp)).clickable { onUpdateSettings(settings.copy(weather = w)) },
                                        color = if (sel) NitroCyan else CarbonElevated,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(w.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (sel) AsphaltVoid else TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingGroup(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CarbonSurface)
            .border(1.dp, CarbonOutline, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = NitroCyan)
        content()
    }
}

@Composable
private fun SettingSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonSurface)
            .border(1.dp, CarbonOutline, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = RacingAmber)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = RacingAmber, activeTrackColor = RacingAmber, inactiveTrackColor = CarbonElevated),
        )
    }
}

@Composable
private fun SettingQualityRow(label: String, level: Int, onChange: (Int) -> Unit) {
    val names = listOf("LOW", "MEDIUM", "HIGH")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonSurface)
            .border(1.dp, CarbonOutline, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            names.forEachIndexed { idx, name ->
                val sel = level == idx
                Surface(
                    modifier = Modifier.height(48.dp).clip(RoundedCornerShape(8.dp)).clickable { onChange(idx) },
                    color = if (sel) ApexEmerald else CarbonElevated,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(name, style = MaterialTheme.typography.labelSmall, color = if (sel) AsphaltVoid else TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = RacingAmber, checkedThumbColor = AsphaltDark),
        )
    }
}
