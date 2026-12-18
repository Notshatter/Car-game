package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameCatalog
import com.example.data.HudSnapshot
import com.example.data.PoiKind
import com.example.ui.theme.ApexEmerald
import com.example.ui.theme.AsphaltVoid
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.GlassScrim
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingAmber
import com.example.ui.theme.RacingAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.world.OpenWorldMap
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI

fun formatCash(amount: Int): String =
    NumberFormat.getNumberInstance(Locale.US).format(amount)

fun formatTimeClock(hours: Float): String {
    val h = hours.toInt().coerceIn(0, 23)
    val m = ((hours - h) * 60f).toInt().coerceIn(0, 59)
    return "%02d:%02d".format(h, m)
}

fun formatRaceTimer(sec: Float): String {
    val totalMs = (sec * 1000f).toLong().coerceAtLeast(0L)
    val min = totalMs / 60_000L
    val remSec = (totalMs % 60_000L) / 1000L
    val tenths = (totalMs % 1000L) / 100L
    return "%d:%02d.%d".format(min, remSec, tenths)
}

@Composable
fun CashPill(cash: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GlassScrim)
            .border(1.dp, ChampionshipGold.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.AttachMoney,
            contentDescription = null,
            tint = ChampionshipGold,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = formatCash(cash),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = ChampionshipGold,
        )
    }
}

@Composable
fun LevelPill(level: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GlassScrim)
            .border(1.dp, NitroCyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = NitroCyan,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "LV $level",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = TextPrimary,
        )
    }
}

@Composable
fun StatBar(
    label: String,
    value: Float, // 0..100
    accent: Color = RacingAmber,
    delta: Float = 0f,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            val valText = if (delta > 0.1f) "${value.toInt()} (+${delta.toInt()})" else "${value.toInt()}"
            Text(valText, style = MaterialTheme.typography.labelSmall, color = if (delta > 0.1f) ApexEmerald else TextPrimary)
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(CarbonElevated),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent))
                    ),
            )
        }
    }
}

@Composable
fun AmberActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentStart: Color = RacingAmber,
    accentEnd: Color = RacingAmberGlow,
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(accentStart, accentEnd))
                else Brush.horizontalGradient(listOf(CarbonElevated, CarbonElevated))
            )
            .clickable(enabled = enabled, onClick = onClick),
        color = Color.Transparent,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) AsphaltVoid else TextSecondary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun MinimapCanvas(
    hud: HudSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(GlassScrim)
            .border(1.5.dp, CarbonOutline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Live GPS minimap. Tap to open full world map." },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val scale = size.minDimension / 1200f // 1.2 km radar span
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            fun toScreen(wx: Float, wz: Float): Offset =
                Offset(cx + (wx - hud.playerX) * scale, cy + (wz - hud.playerZ) * scale)

            // Roads
            for (r in OpenWorldMap.roads) {
                val a = toScreen(r.ax, r.az)
                val b = toScreen(r.bx, r.bz)
                if ((a.x < -40f && b.x < -40f) || (a.x > size.width + 40f && b.x > size.width + 40f)) continue
                if ((a.y < -40f && b.y < -40f) || (a.y > size.height + 40f && b.y > size.height + 40f)) continue
                drawLine(
                    color = when {
                        r.isCircuit -> RacingAmber.copy(alpha = 0.72f)
                        r.isHighway -> Color(0xFF56647D)
                        r.isDirtShortcut -> Color(0xFF7B6345)
                        else -> Color(0xFF3E4A60)
                    },
                    start = a, end = b,
                    strokeWidth = if (r.isHighway) 3.4f else 2.0f,
                    cap = StrokeCap.Round,
                )
            }

            // GPS route line
            val route = hud.gpsRoute
            if (route.size >= 2) {
                val path = Path().apply {
                    val p0 = toScreen(route.first().x, route.first().z)
                    moveTo(p0.x, p0.y)
                    for (i in 1 until route.size) {
                        val pt = toScreen(route[i].x, route[i].z)
                        lineTo(pt.x, pt.y)
                    }
                }
                drawPath(path, color = NitroCyan, style = Stroke(width = 4f, cap = StrokeCap.Round))
            }

            // POI markers
            for (poi in GameCatalog.allPois) {
                val pt = toScreen(poi.x, poi.z)
                if (pt.x !in -6f..(size.width + 6f) || pt.y !in -6f..(size.height + 6f)) continue
                val col = when (poi.kind) {
                    PoiKind.RACE -> RacingAmber
                    PoiKind.GARAGE -> ApexEmerald
                    PoiKind.SHOP -> NitroCyan
                    PoiKind.LANDMARK -> ChampionshipGold
                    PoiKind.SHORTCUT -> Color(0xFFB388FF)
                }
                drawCircle(col, radius = 4.5f, center = pt)
            }

            // Traffic dots
            for (t in hud.trafficDots) {
                val pt = toScreen(t.x, t.z)
                if (pt.x in 0f..size.width && pt.y in 0f..size.height) {
                    drawCircle(Color(0x99FFFFFF), radius = 2.0f, center = pt)
                }
            }

            // AI rivals
            for (ai in hud.aiPositions) {
                val pt = toScreen(ai.x, ai.z)
                drawCircle(BrakeRed, radius = 4.2f, center = pt)
            }

            // GPS pin
            hud.gpsTarget?.let { g ->
                val pt = toScreen(g.x, g.z)
                drawCircle(NitroCyan, radius = 6f, center = pt, style = Stroke(width = 2.2f))
            }

            // Player directional chevron
            val deg = (hud.playerYaw * (180f / PI.toFloat()))
            rotate(degrees = 180f - deg, pivot = Offset(cx, cy)) {
                val arrow = Path().apply {
                    moveTo(cx, cy - 8f)
                    lineTo(cx + 6f, cy + 7f)
                    lineTo(cx, cy + 3.5f)
                    lineTo(cx - 6f, cy + 7f)
                    close()
                }
                drawPath(arrow, color = NitroCyan)
                drawPath(arrow, color = Color.White, style = Stroke(width = 1.4f))
            }
        }
        Text(
            text = "MAP",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = NitroCyan,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}
