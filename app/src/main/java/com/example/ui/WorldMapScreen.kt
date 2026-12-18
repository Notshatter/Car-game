package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameCatalog
import com.example.data.HudSnapshot
import com.example.data.MapPoi
import com.example.data.PoiKind
import com.example.data.RaceDifficulty
import com.example.data.RaceEvent
import com.example.ui.theme.ApexEmerald
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.AsphaltVoid
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.GlassScrimHeavy
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.world.OpenWorldMap
import kotlin.math.hypot

@Composable
fun WorldMapScreen(
    hud: HudSnapshot,
    unlockedGarages: Set<String>,
    onSetPin: (Float, Float, String) -> Unit,
    onClearPin: () -> Unit,
    onFastTravel: (Float, Float, String) -> Unit,
    onStartEvent: (RaceEvent, RaceDifficulty) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var centerX by remember { mutableFloatStateOf(0f) }
    var centerZ by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var selectedPoi by remember { mutableStateOf<MapPoi?>(null) }
    var canvasW by remember { mutableFloatStateOf(1f) }
    var canvasH by remember { mutableFloatStateOf(1f) }

    Box(modifier = Modifier.fillMaxSize().background(AsphaltVoid)) {
        // Full-screen interactive world map canvas (16km x 16km = 256 km²)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(0.6f, 4.5f)
                        val worldPerPx = 11500f / (size.width.coerceAtLeast(1) * zoom)
                        centerX = (centerX - pan.x * worldPerPx).coerceIn(-6500f, 6500f)
                        centerZ = (centerZ - pan.y * worldPerPx).coerceIn(-6500f, 6500f)
                    }
                }
                .pointerInput(centerX, centerZ, zoom) {
                    detectTapGestures { tap ->
                        val worldPerPx = 11500f / (size.width.coerceAtLeast(1) * zoom)
                        val wx = centerX + (tap.x - size.width * 0.5f) * worldPerPx
                        val wz = centerZ + (tap.y - size.height * 0.5f) * worldPerPx
                        // Check if user tapped near an existing POI
                        val hit = GameCatalog.allPois.minByOrNull { hypot(it.x - wx, it.z - wz) }
                        if (hit != null && hypot(hit.x - wx, hit.z - wz) < 320f / zoom) {
                            selectedPoi = hit
                        } else {
                            selectedPoi = null
                            onSetPin(wx, wz, "Custom Pin")
                        }
                    }
                },
        ) {
            canvasW = size.width
            canvasH = size.height
            val scale = (size.width / 11500f) * zoom
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            fun toScreen(wx: Float, wz: Float) = Offset(cx + (wx - centerX) * scale, cy + (wz - centerZ) * scale)

            // Biome backdrop tint bands
            drawRect(Color(0xFF0E1B16)) // countryside/forest base
            // Ocean south
            val seaTop = toScreen(0f, 2320f).y
            drawRect(Color(0xFF0B2940), topLeft = Offset(0f, seaTop), size = androidx.compose.ui.geometry.Size(size.width, (size.height - seaTop).coerceAtLeast(0f)))
            // Downtown district block
            val dtTopLeft = toScreen(-1050f, -1050f)
            val dtSize = 2100f * scale
            drawRect(Color(0xFF1A202D), topLeft = dtTopLeft, size = androidx.compose.ui.geometry.Size(dtSize, dtSize))
            // Alpine north zone
            drawCircle(Color(0xFF21262E), radius = 1900f * scale, center = toScreen(100f, -2550f))
            // Apex circuit zone
            drawCircle(Color(0xFF241E1C), radius = 850f * scale, center = toScreen(2550f, 1180f))

            // Roads
            for (r in OpenWorldMap.roads) {
                drawLine(
                    color = when {
                        r.isCircuit -> RacingAmber
                        r.isBridge -> NitroCyan
                        r.isTunnel -> Color(0xFF9E82FF)
                        r.isDirtShortcut -> Color(0xFF94754B)
                        r.isHighway -> Color(0xFF6B7B99)
                        else -> Color(0xFF47546C)
                    },
                    start = toScreen(r.ax, r.az),
                    end = toScreen(r.bx, r.bz),
                    strokeWidth = (if (r.isHighway) 5f else 3f) * zoom.coerceAtMost(1.8f),
                    cap = StrokeCap.Round,
                )
            }

            // GPS Route line
            if (hud.gpsRoute.size >= 2) {
                val p = Path().apply {
                    val s0 = toScreen(hud.gpsRoute.first().x, hud.gpsRoute.first().z)
                    moveTo(s0.x, s0.y)
                    for (i in 1 until hud.gpsRoute.size) {
                        val s = toScreen(hud.gpsRoute[i].x, hud.gpsRoute[i].z)
                        lineTo(s.x, s.y)
                    }
                }
                drawPath(p, NitroCyan, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }

            // POIs
            for (poi in GameCatalog.allPois) {
                val pt = toScreen(poi.x, poi.z)
                val col = when (poi.kind) {
                    PoiKind.RACE -> RacingAmber
                    PoiKind.GARAGE -> ApexEmerald
                    PoiKind.SHOP -> NitroCyan
                    PoiKind.LANDMARK -> ChampionshipGold
                    PoiKind.SHORTCUT -> Color(0xFFB388FF)
                }
                val isSel = selectedPoi?.id == poi.id
                drawCircle(AsphaltDark, radius = if (isSel) 15f else 11f, center = pt)
                drawCircle(col, radius = if (isSel) 11f else 7.5f, center = pt)
            }

            // Custom GPS pin
            hud.gpsTarget?.let { g ->
                val pt = toScreen(g.x, g.z)
                drawCircle(NitroCyan.copy(alpha = 0.25f), radius = 18f, center = pt)
                drawCircle(NitroCyan, radius = 9f, center = pt, style = Stroke(width = 3f))
            }

            // Player dot
            val pp = toScreen(hud.playerX, hud.playerZ)
            drawCircle(Color.White, radius = 9f, center = pp)
            drawCircle(NitroCyan, radius = 6f, center = pp)
        }

        // Top Header & Legend
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(GlassScrimHeavy).border(1.dp, CarbonOutline, RoundedCornerShape(10.dp)),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = TextPrimary)
                }
                Column(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(GlassScrimHeavy).border(1.dp, CarbonOutline, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("WORLD MAP  •  256 KM²", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("TAP ANYWHERE TO SET GPS PIN  •  PINCH TO ZOOM", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(GlassScrimHeavy).border(1.dp, CarbonOutline, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                LegendDot("RACE", RacingAmber)
                LegendDot("GARAGE", ApexEmerald)
                LegendDot("SHOP", NitroCyan)
                LegendDot("SPOT", ChampionshipGold)
            }
        }

        // Recenter Button
        IconButton(
            onClick = {
                centerX = hud.playerX
                centerZ = hud.playerZ
                zoom = 1.6f
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
                .clip(CircleShape)
                .background(GlassScrimHeavy)
                .border(1.dp, NitroCyan, CircleShape),
        ) {
            Icon(Icons.Rounded.MyLocation, contentDescription = "Center on player", tint = NitroCyan)
        }

        // Selected POI Action Card
        selectedPoi?.let { poi ->
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp)
                    .width(290.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassScrimHeavy)
                    .border(1.dp, CarbonOutline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(poi.kind.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                Text(poi.label, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                val distM = hypot(poi.x - hud.playerX, poi.z - hud.playerZ)
                Text(
                    "Distance: ${if (distM >= 1000f) "%.1f km".format(distM / 1000f) else "${distM.toInt()} m"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AmberActionButton("SET GPS", { onSetPin(poi.x, poi.z, poi.label) }, Modifier.weight(1f), accentStart = NitroCyan, accentEnd = ApexEmerald)
                    when (poi.kind) {
                        PoiKind.RACE -> {
                            AmberActionButton(
                                "RACE",
                                { onStartEvent(GameCatalog.eventById(poi.linkedId), RaceDifficulty.MEDIUM) },
                                Modifier.weight(1f),
                            )
                        }
                        PoiKind.GARAGE -> {
                            val unlocked = poi.linkedId in unlockedGarages
                            AmberActionButton(
                                "TRAVEL",
                                { onFastTravel(poi.x, poi.z, poi.label) },
                                Modifier.weight(1f),
                                enabled = unlocked,
                            )
                        }
                        else -> {
                            AmberActionButton("TRAVEL", { onFastTravel(poi.x, poi.z, poi.label) }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (selectedPoi == null && hud.gpsTarget != null) {
            AmberActionButton(
                text = "CLEAR GPS PIN",
                onClick = onClearPin,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
                accentStart = CarbonOutline,
                accentEnd = CarbonOutline,
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}
