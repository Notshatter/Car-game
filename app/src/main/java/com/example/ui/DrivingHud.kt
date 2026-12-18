package com.example.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ControlScheme
import com.example.data.GameSettings
import com.example.data.HudSnapshot
import com.example.data.RaceEventType
import com.example.data.RacePhase
import com.example.data.RaceResult
import com.example.engine.ControlInput
import com.example.ui.theme.ApexEmerald
import com.example.ui.theme.AsphaltVoid
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.GlassScrim
import com.example.ui.theme.GlassScrimHeavy
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingAmber
import com.example.ui.theme.RacingAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DrivingHud(
    hud: HudSnapshot,
    cash: Int,
    settings: GameSettings,
    input: ControlInput,
    isPaused: Boolean,
    raceResult: RaceResult?,
    onOpenMap: () -> Unit,
    onTogglePause: () -> Unit,
    onCycleCamera: () -> Unit,
    onToggleHeadlights: () -> Unit,
    onRespawn: () -> Unit,
    onResume: () -> Unit,
    onGoMainMenu: () -> Unit,
    onGoGarage: () -> Unit,
    onGoSettings: () -> Unit,
    onRetryRace: () -> Unit,
    onWatchReplay: () -> Unit,
    onDismissResultToFreeRoam: () -> Unit,
) {
    // Live accelerometer tilt steering when TILT scheme is selected
    val context = LocalContext.current
    if (settings.controlScheme == ControlScheme.TILT) {
        DisposableEffect(context) {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    // Landscape phone tilt along Y axis
                    val tilt = (event.values[1] / 5.5f).coerceIn(-1f, 1f)
                    input.steer = tilt
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
            onDispose {
                sm.unregisterListener(listener)
                input.steer = 0f
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // TOP BAR: Minimap | Status/Race/GPS | Utility & Cash
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            MinimapCanvas(
                hud = hud,
                onClick = onOpenMap,
                modifier = Modifier.size(width = 132.dp, height = 96.dp).testTag("hud_minimap"),
            )

            // Center Telemetry / Race Header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when (hud.racePhase) {
                    RacePhase.RACING, RacePhase.COUNTDOWN -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassScrim)
                                .border(1.dp, RacingAmber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hud.totalRacers > 1) {
                                Text("P${hud.racePosition}/${hud.totalRacers}", style = MaterialTheme.typography.titleLarge, color = ChampionshipGold)
                            }
                            if (hud.totalLaps > 1) {
                                Text("LAP ${hud.currentLap}/${hud.totalLaps}", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                            Text(formatRaceTimer(hud.raceTimerSec), style = MaterialTheme.typography.titleMedium, color = NitroCyan)
                            if (hud.activeEventType == RaceEventType.DRIFT) {
                                Text("DRIFT ${hud.driftBanked + hud.driftScoreLive}/${hud.targetScore}", style = MaterialTheme.typography.labelLarge, color = ApexEmerald)
                            } else if (hud.activeEventType == RaceEventType.SPEED_CHALLENGE) {
                                Text("TRAP ${hud.bestTrapSpeedKmh.toInt()}/${hud.targetScore}", style = MaterialTheme.typography.labelLarge, color = RacingAmberGlow)
                            } else if (hud.totalCheckpoints > 0) {
                                Text("CP ${hud.nextCheckpointIdx + 1}/${hud.totalCheckpoints}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            }
                        }
                    }
                    RacePhase.REPLAY -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassScrim)
                                .border(1.dp, NitroCyan, RoundedCornerShape(10.dp))
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, tint = NitroCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CINEMATIC REPLAY  ${(hud.replayProgress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = NitroCyan)
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassScrim)
                                .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(hud.districtName.uppercase(), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(formatTimeClock(hud.timeOfDayHours), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Text(hud.weather.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                            Text("${hud.fpsEstimate} FPS", style = MaterialTheme.typography.labelSmall, color = ApexEmerald)
                        }
                        if (hud.gpsTarget != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "GPS  ${if (hud.gpsDistanceM >= 1000f) "%.1f km".format(hud.gpsDistanceM / 1000f) else "${hud.gpsDistanceM.toInt()} m"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = NitroCyan,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GlassScrim)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                // Live drift combo badge
                if (hud.driftScoreLive > 15) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "DRIFT +${hud.driftScoreLive}  ×${hud.driftCombo}",
                        style = MaterialTheme.typography.titleLarge,
                        color = RacingAmberGlow,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xBB1E0E00))
                            .border(1.dp, RacingAmber, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            // Right utility icons & Cash
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CashPill(cash)
                    HudIconBtn(Icons.Rounded.Pause, stringResource(R.string.hud_pause), "hud_pause_button", onTogglePause)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HudIconBtn(Icons.Rounded.Videocam, stringResource(R.string.hud_camera), "hud_camera_button", onCycleCamera)
                    HudIconBtn(
                        Icons.Rounded.Highlight,
                        stringResource(R.string.hud_headlights),
                        "hud_headlights_button",
                        onToggleHeadlights,
                        tint = if (hud.headlightsOn) ChampionshipGold else TextSecondary,
                    )
                    HudIconBtn(Icons.Rounded.Refresh, stringResource(R.string.hud_respawn), "hud_respawn_button", onRespawn)
                }
            }
        }

        // Countdown overlay (3 - 2 - 1)
        if (hud.racePhase == RacePhase.COUNTDOWN) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                Text(
                    text = if (hud.countdownSec > 0) "${hud.countdownSec}" else "GO!",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 84.sp),
                    color = if (hud.countdownSec > 0) RacingAmberGlow else ApexEmerald,
                )
            }
        }

        // BOTTOM CONTROLS: Steering | Speedometer | Gas / Brake / Drift / Nitro
        if (hud.racePhase != RacePhase.REPLAY) {
            val offsetY = settings.buttonVerticalOffset.dp

            // Left Steering Control (Buttons / Steering Wheel / Tilt indicator)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(y = -offsetY)
                    .padding(bottom = 8.dp),
            ) {
                when (settings.controlScheme) {
                    ControlScheme.BUTTONS -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            HoldTouchButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                label = "L",
                                contentDesc = stringResource(R.string.hud_steer_left),
                                modifier = Modifier.size(72.dp).testTag("hud_steer_left"),
                                onPressChange = { pressed -> input.steer = if (pressed) -1f else if (input.steer < 0f) 0f else input.steer },
                            )
                            HoldTouchButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                label = "R",
                                contentDesc = stringResource(R.string.hud_steer_right),
                                modifier = Modifier.size(72.dp).testTag("hud_steer_right"),
                                onPressChange = { pressed -> input.steer = if (pressed) 1f else if (input.steer > 0f) 0f else input.steer },
                            )
                        }
                    }
                    ControlScheme.STEERING_WHEEL -> {
                        TouchSteeringWheel(
                            modifier = Modifier.size(134.dp),
                            onSteerChange = { input.steer = it },
                        )
                    }
                    ControlScheme.TILT -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassScrim)
                                .border(1.dp, NitroCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text("TILT STEER ACTIVE", style = MaterialTheme.typography.labelMedium, color = NitroCyan)
                        }
                    }
                }
            }

            // Center Motorsport Speedometer + RPM Arc + Gear + Nitro
            SpeedometerCluster(
                hud = hud,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
            )

            // Right Pedals + Handbrake Drift + Nitro Boost
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(y = -offsetY)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    HoldActionPill(
                        text = "NOS",
                        accent = NitroCyan,
                        modifier = Modifier.width(70.dp).height(50.dp).testTag("hud_nitro"),
                        onPressChange = { input.nitro = it },
                    )
                    HoldActionPill(
                        text = "DRIFT",
                        accent = RacingAmber,
                        modifier = Modifier.width(70.dp).height(50.dp).testTag("hud_drift"),
                        onPressChange = { input.handbrake = it },
                    )
                }

                HoldPedal(
                    label = "BRAKE",
                    accent = BrakeRed,
                    modifier = Modifier.width(64.dp).height(88.dp).testTag("hud_brake"),
                    onPressChange = { input.brake = if (it) 1f else 0f },
                )

                HoldPedal(
                    label = "GAS",
                    accent = ApexEmerald,
                    modifier = Modifier.width(74.dp).height(116.dp).testTag("hud_gas"),
                    onPressChange = { input.throttle = if (it) 1f else 0f },
                )
            }
        } else {
            // Replay Exit Button
            AmberActionButton(
                text = "EXIT REPLAY",
                onClick = onDismissResultToFreeRoam,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            )
        }

        // Pause Overlay
        if (isPaused) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xB805080F)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(GlassScrimHeavy)
                        .border(1.dp, CarbonOutline, RoundedCornerShape(18.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("PAUSED", style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                    AmberActionButton("RESUME", onResume, Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SecondaryOverlayBtn("GARAGE", Modifier.weight(1f), onGoGarage)
                        SecondaryOverlayBtn("SETTINGS", Modifier.weight(1f), onGoSettings)
                    }
                    SecondaryOverlayBtn("MAIN MENU", Modifier.fillMaxWidth(), onGoMainMenu)
                }
            }
        }

        // Race Result Overlay
        if (raceResult != null && hud.racePhase == RacePhase.FINISHED) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xC805080F)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(420.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(GlassScrimHeavy)
                        .border(1.5.dp, if (raceResult.won) ChampionshipGold else CarbonOutline, RoundedCornerShape(18.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (raceResult.won) "VICTORY  •  P${raceResult.position}" else "FINISH  •  P${raceResult.position}",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (raceResult.won) ChampionshipGold else RacingAmberGlow,
                    )
                    Text(raceResult.event.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ResultStat("TIME", formatRaceTimer(raceResult.finishTimeSec), NitroCyan)
                        ResultStat("DRIFT", "${raceResult.driftScore}", RacingAmberGlow)
                        ResultStat("TOP", "${raceResult.topSpeedKmh.toInt()} km/h", TextPrimary)
                        ResultStat("REWARD", "+$${formatCash(raceResult.cashEarned)}", ApexEmerald)
                    }
                    Spacer(Modifier.height(4.dp))
                    AmberActionButton("CONTINUE FREE ROAM", onDismissResultToFreeRoam, Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SecondaryOverlayBtn("WATCH REPLAY", Modifier.weight(1f), onWatchReplay)
                        SecondaryOverlayBtn("RETRY", Modifier.weight(1f), onRetryRace)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedometerCluster(hud: HudSnapshot, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(GlassScrim)
            .border(1.dp, CarbonOutline, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = 132.dp, height = 74.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 7.dp.toPx()
                val arcSize = Size(size.width - stroke, size.width - stroke)
                val topLeft = Offset(stroke * 0.5f, stroke * 0.5f)
                // Track
                drawArc(
                    color = Color(0xFF232C3D),
                    startAngle = 160f, sweepAngle = 220f,
                    useCenter = false, topLeft = topLeft, size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // RPM fill
                val sweep = 220f * hud.rpmFraction.coerceIn(0f, 1f)
                drawArc(
                    brush = Brush.horizontalGradient(listOf(NitroCyan, RacingAmber, BrakeRed)),
                    startAngle = 160f, sweepAngle = sweep,
                    useCenter = false, topLeft = topLeft, size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 14.dp)) {
                Text(
                    text = "${hud.speedKmh.toInt()}",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp),
                    color = TextPrimary,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("KM/H", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = if (hud.isReversing || hud.gear == 0) "R" else "G${hud.gear}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = RacingAmberGlow,
                    )
                }
            }
        }
        // Nitro bar
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF1F2A3A)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(hud.nitro.coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (hud.nitroActive) Color.White else NitroCyan),
            )
        }
    }
}

@Composable
private fun TouchSteeringWheel(
    modifier: Modifier = Modifier,
    onSteerChange: (Float) -> Unit,
) {
    var angleDeg by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        angleDeg = 0f
                        onSteerChange(0f)
                    },
                    onDragCancel = {
                        angleDeg = 0f
                        onSteerChange(0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        angleDeg = (angleDeg + dragAmount.x * 0.9f).coerceIn(-85f, 85f)
                        onSteerChange(angleDeg / 85f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            rotate(degrees = angleDeg) {
                val r = size.minDimension * 0.45f
                drawCircle(Color(0xAA0C111B), radius = r, center = center)
                drawCircle(CarbonOutline, radius = r, center = center, style = Stroke(width = 14f))
                drawLine(RacingAmber, start = Offset(center.x, center.y - r - 4f), end = Offset(center.x, center.y - r + 14f), strokeWidth = 8f, cap = StrokeCap.Round)
                drawLine(Color(0xFF475569), start = Offset(center.x - r, center.y), end = Offset(center.x + r, center.y), strokeWidth = 10f)
                drawLine(Color(0xFF475569), start = Offset(center.x, center.y), end = Offset(center.x, center.y + r), strokeWidth = 10f)
                drawCircle(RacingAmber, radius = 16f, center = center)
            }
        }
    }
}

@Composable
private fun HoldTouchButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDesc: String,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (pressed) RacingAmber.copy(alpha = 0.55f) else GlassScrim)
            .border(1.5.dp, if (pressed) RacingAmberGlow else CarbonOutline, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChange(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDesc, tint = TextPrimary, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun HoldActionPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (pressed) accent.copy(alpha = 0.65f) else GlassScrim)
            .border(1.5.dp, accent, RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChange(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (text == "NOS") Icon(Icons.Rounded.Bolt, contentDescription = null, tint = if (pressed) AsphaltVoid else accent, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (pressed) AsphaltVoid else accent)
        }
    }
}

@Composable
private fun HoldPedal(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (pressed) Brush.verticalGradient(listOf(accent.copy(alpha = 0.8f), accent.copy(alpha = 0.45f)))
                else Brush.verticalGradient(listOf(Color(0xD0161E2B), Color(0xD00B1018)))
            )
            .border(1.5.dp, if (pressed) Color.White else accent, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChange(false)
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (pressed) AsphaltVoid else accent,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun HudIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    tag: String,
    onClick: () -> Unit,
    tint: Color = TextPrimary,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GlassScrim)
            .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
            .testTag(tag),
    ) {
        Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SecondaryOverlayBtn(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = Color(0xFF1A2232),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }
    }
}

@Composable
private fun ResultStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}
