package com.example.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CarSpec
import com.example.data.OwnedCarState
import com.example.data.PlayerProfile
import com.example.ui.theme.ApexEmerald
import com.example.ui.theme.AsphaltVoid
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.GlassScrim
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingAmber
import com.example.ui.theme.RacingAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainMenuScreen(
    profile: PlayerProfile,
    activeSpec: CarSpec,
    activeOwned: OwnedCarState,
    canClaimDaily: Boolean,
    onPlay: () -> Unit,
    onGarage: () -> Unit,
    onWorldMap: () -> Unit,
    onRaces: () -> Unit,
    onShop: () -> Unit,
    onSettings: () -> Unit,
    onClaimDaily: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(AsphaltVoid)) {
        // Dramatic dusk supercar city hero artwork
        Image(
            painter = painterResource(id = R.drawable.img_hero_city_dusk),
            contentDescription = stringResource(R.string.cd_hero_bg),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Diagonal dark atmospheric scrim for sharp typography legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xEE060910),
                        0.48f to Color(0xA6080C15),
                        1.0f to Color(0x33080C15),
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xAA060910),
                        0.3f to Color.Transparent,
                        0.78f to Color.Transparent,
                        1.0f to Color(0xCC060910),
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top telemetry bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(RacingAmber),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "STREET LEGENDS",
                            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.6.sp),
                            color = TextPrimary,
                        )
                        Text(
                            text = "256 KM² OPEN WORLD RACING",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
                            color = RacingAmberGlow,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (canClaimDaily) {
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, ApexEmerald.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onClaimDaily)
                                .testTag("daily_reward_button"),
                            color = Color(0xCC092618),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.CardGiftcard, contentDescription = stringResource(R.string.hud_daily_reward), tint = ApexEmerald, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("DAILY", style = MaterialTheme.typography.labelLarge, color = ApexEmerald)
                            }
                        }
                    }
                    LevelPill(profile.level)
                    CashPill(profile.cash)
                }
            }

            // Center asymmetrical hero action stack
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left primary navigation stack
                Column(
                    modifier = Modifier.width(260.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(RacingAmber, RacingAmberGlow)))
                            .clickable(onClick = onPlay)
                            .testTag("menu_play_button"),
                        color = Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = AsphaltVoid, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("PLAY FREE ROAM", style = MaterialTheme.typography.titleLarge, color = AsphaltVoid)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MenuTileButton("GARAGE", Icons.Rounded.DirectionsCar, NitroCyan, Modifier.weight(1f).testTag("menu_garage_button"), onGarage)
                        MenuTileButton("RACES", Icons.Rounded.EmojiEvents, RacingAmberGlow, Modifier.weight(1f).testTag("menu_races_button"), onRaces)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MenuTileButton("WORLD MAP", Icons.Rounded.Map, ApexEmerald, Modifier.weight(1f).testTag("menu_map_button"), onWorldMap)
                        MenuTileButton("SHOP", Icons.Rounded.ShoppingBag, ChampionshipGold, Modifier.weight(1f).testTag("menu_shop_button"), onShop)
                    }
                }

                // Right bottom-anchored active ride summary badge
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.fillMaxHeight().padding(bottom = 6.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlassScrim)
                            .border(1.dp, CarbonOutline, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(activeSpec.carClass.label, style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                        Text(activeSpec.fullName.uppercase(), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("PWR ${activeOwned.powerRating(activeSpec)}", style = MaterialTheme.typography.labelMedium, color = RacingAmberGlow)
                            Text("${activeOwned.effectiveTopSpeed(activeSpec).toInt()} KM/H", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("DIST ${"%.1f".format(profile.totalDistanceKm)} km", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("TOP ${profile.bestSpeedKmh.toInt()} km/h", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("DRIFT ${formatCash(profile.totalDriftScore.toInt())}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }

            // Bottom subtle row with Settings button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "EVENTS ${profile.completedEvents.size}/8  •  GARAGES ${profile.unlockedGarages.size}/4  •  SPOTS ${profile.discoveredPois.size}/9",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
                        .clickable(onClick = onSettings)
                        .testTag("menu_settings_button"),
                    color = GlassScrim,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SETTINGS", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTileButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = GlassScrim,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = TextPrimary, maxLines = 1)
        }
    }
}
