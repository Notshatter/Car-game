package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameCatalog
import com.example.data.LeaderboardRecord
import com.example.data.PlayerProfile
import com.example.data.RaceDifficulty
import com.example.data.RaceEvent
import com.example.data.RaceEventType
import com.example.ui.theme.ApexEmerald
import com.example.ui.theme.AsphaltVoid
import com.example.ui.theme.CarbonElevated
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
fun RacesScreen(
    profile: PlayerProfile,
    leaderboard: List<LeaderboardRecord>,
    onStartEvent: (RaceEvent, RaceDifficulty) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var selectedEvent by remember { mutableStateOf(GameCatalog.raceEvents.first()) }
    var difficulty by remember { mutableStateOf(RaceDifficulty.MEDIUM) }

    val eventRecords = remember(leaderboard, selectedEvent) {
        leaderboard.filter { it.eventId == selectedEvent.id }
            .sortedBy {
                when (selectedEvent.type) {
                    RaceEventType.DRIFT, RaceEventType.SPEED_CHALLENGE -> -it.driftScore.toLong()
                    else -> it.timeMs
                }
            }
            .take(6)
    }

    Box(modifier = Modifier.fillMaxSize().background(AsphaltVoid)) {
        Image(
            painter = painterResource(id = if (selectedEvent.useCircuitBanner) R.drawable.img_race_circuit else R.drawable.img_race_coastal),
            contentDescription = stringResource(if (selectedEvent.useCircuitBanner) R.string.cd_circuit_banner else R.string.cd_coastal_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(modifier = Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xE8070A10), Color(0xBB070A10), Color(0xDD070A10)))))

        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    Text("RACING EVENTS", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LevelPill(profile.level)
                    CashPill(profile.cash)
                }
            }
            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // Left events list
                LazyColumn(
                    modifier = Modifier.weight(1.1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(GameCatalog.raceEvents, key = { it.id }) { ev ->
                        val isSel = ev.id == selectedEvent.id
                        val locked = profile.level < ev.unlockLevel
                        val done = ev.id in profile.completedEvents
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) Color(0xE0212D40) else GlassScrim)
                                .border(1.dp, if (isSel) RacingAmber else CarbonOutline, RoundedCornerShape(12.dp))
                                .clickable { selectedEvent = ev }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ev.type.label.uppercase()}  •  ${ev.district.uppercase()}", style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                                Text(ev.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (locked) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = TextSecondary)
                                    Text("LV ${ev.unlockLevel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                } else {
                                    if (done) Icon(Icons.Rounded.CheckCircle, contentDescription = "Completed", tint = ApexEmerald)
                                    Text("$${formatCash((ev.rewardCash * difficulty.rewardMul).toInt())}", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                                }
                            }
                        }
                    }
                }

                // Right Event Details + Difficulty + Leaderboard
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassScrimHeavy)
                        .border(1.dp, CarbonOutline, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(selectedEvent.type.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = RacingAmberGlow)
                        Text(selectedEvent.title.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("LAPS: ${selectedEvent.laps}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Text("RIVALS: ${selectedEvent.aiCount}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Text("PRIZE: $${formatCash((selectedEvent.rewardCash * difficulty.rewardMul).toInt())}", style = MaterialTheme.typography.labelMedium, color = ChampionshipGold)
                        }
                        if (selectedEvent.type == RaceEventType.DRIFT) {
                            Text("Target Drift Score: ${formatCash(selectedEvent.targetScore)} pts", style = MaterialTheme.typography.bodyMedium, color = ApexEmerald)
                        } else if (selectedEvent.type == RaceEventType.SPEED_CHALLENGE) {
                            Text("Target Speed Trap: ${selectedEvent.targetScore} km/h", style = MaterialTheme.typography.bodyMedium, color = RacingAmberGlow)
                        }

                        // Difficulty Selector
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            RaceDifficulty.entries.forEach { d ->
                                val sel = difficulty == d
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { difficulty = d },
                                    color = if (sel) RacingAmber else CarbonElevated,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(d.label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = if (sel) AsphaltVoid else TextPrimary)
                                    }
                                }
                            }
                        }

                        // Event Leaderboard
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = ChampionshipGold)
                            Text("LEADERBOARD", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                        LazyColumn(
                            modifier = Modifier.height(106.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(eventRecords) { rec ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (rec.isPlayer) Color(0xFF1F3448) else Color(0xFF141B27))
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("${rec.racerName}  (${rec.carName})", style = MaterialTheme.typography.labelSmall, color = if (rec.isPlayer) NitroCyan else TextPrimary)
                                    val metric = when (selectedEvent.type) {
                                        RaceEventType.DRIFT -> "${rec.driftScore} pts"
                                        RaceEventType.SPEED_CHALLENGE -> "${rec.driftScore} km/h"
                                        else -> formatRaceTimer(rec.timeMs / 1000f)
                                    }
                                    Text(metric, style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                                }
                            }
                        }
                    }

                    val locked = profile.level < selectedEvent.unlockLevel
                    AmberActionButton(
                        text = if (locked) "UNLOCKS AT LEVEL ${selectedEvent.unlockLevel}" else "START EVENT",
                        enabled = !locked,
                        onClick = { onStartEvent(selectedEvent, difficulty) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
