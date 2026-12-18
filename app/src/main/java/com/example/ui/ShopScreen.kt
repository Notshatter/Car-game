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
import com.example.R
import com.example.data.CarClass
import com.example.data.GameCatalog
import com.example.data.OwnedCarState
import com.example.data.PlayerProfile
import com.example.ui.theme.ApexEmerald
import com.example.ui.theme.AsphaltVoid
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.GlassScrim
import com.example.ui.theme.GlassScrimHeavy
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ShopScreen(
    profile: PlayerProfile,
    ownedCars: List<OwnedCarState>,
    onBuyCar: (String) -> Unit,
    onUnlockGarage: (String) -> Unit,
    onOpenGarage: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var filter by remember { mutableStateOf<CarClass?>(null) }
    var showGarages by remember { mutableStateOf(false) }
    val ownedIds = remember(ownedCars) { ownedCars.map { it.carId }.toSet() }
    val filteredCars = remember(filter) {
        if (filter == null) GameCatalog.cars else GameCatalog.cars.filter { it.carClass == filter }
    }
    var inspectedId by remember { mutableStateOf(GameCatalog.cars[1].id) }
    val inspected = GameCatalog.carById(inspectedId)

    Box(modifier = Modifier.fillMaxSize().background(AsphaltVoid)) {
        Image(
            painter = painterResource(id = R.drawable.img_garage_bay),
            contentDescription = stringResource(R.string.cd_garage_bg),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(modifier = Modifier.fillMaxSize().background(Color(0xBB070A10)))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Header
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
                    Text("DEALERSHIP & GARAGES", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChipBtn("CARS", !showGarages) { showGarages = false }
                    FilterChipBtn("GARAGES", showGarages) { showGarages = true }
                    CashPill(profile.cash)
                }
            }
            Spacer(Modifier.height(10.dp))

            if (!showGarages) {
                // Class Filter Strip
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipBtn("ALL", filter == null) { filter = null }
                    CarClass.entries.forEach { cls ->
                        FilterChipBtn(cls.label, filter == cls) { filter = cls }
                    }
                }
                Spacer(Modifier.height(10.dp))

                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Left car catalog list
                    LazyColumn(
                        modifier = Modifier.weight(1.2f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredCars, key = { it.id }) { spec ->
                            val isOwned = spec.id in ownedIds
                            val selected = spec.id == inspectedId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color(0xE01F2A3C) else GlassScrim)
                                    .border(1.dp, if (selected) RacingAmber else CarbonOutline, RoundedCornerShape(12.dp))
                                    .clickable { inspectedId = spec.id }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(spec.carClass.label, style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                                    Text(spec.fullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                }
                                Text(
                                    text = if (isOwned) "OWNED" else "$${formatCash(spec.price)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isOwned) ApexEmerald else ChampionshipGold,
                                )
                            }
                        }
                    }

                    // Right detail / purchase card
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GlassScrimHeavy)
                            .border(1.dp, CarbonOutline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${inspected.carClass.label}  •  ${inspected.cylinders}-CYL  •  ${inspected.gears}-SPD", style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                            Text(inspected.fullName.uppercase(), style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                            Text("Redline ${inspected.redlineRpm} RPM  •  Body ${inspected.bodyType.name.replace('_', ' ')}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            StatBar("TOP SPEED (${inspected.topSpeedKmh.toInt()} KM/H)", (inspected.topSpeedKmh / 420f) * 100f, RacingAmber)
                            StatBar("ACCELERATION", inspected.acceleration, NitroCyan)
                            StatBar("HANDLING", inspected.handling, ApexEmerald)
                            StatBar("BRAKING", inspected.braking, ChampionshipGold)
                        }

                        val isOwned = inspected.id in ownedIds
                        if (isOwned) {
                            AmberActionButton(
                                text = "OPEN IN GARAGE",
                                onClick = {
                                    onBuyCar(inspected.id)
                                    onOpenGarage()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                accentStart = NitroCyan,
                                accentEnd = ApexEmerald,
                            )
                        } else {
                            val canAfford = profile.cash >= inspected.price
                            AmberActionButton(
                                text = if (canAfford) "BUY  $${formatCash(inspected.price)}" else "NEED $${formatCash(inspected.price - profile.cash)} MORE",
                                onClick = { onBuyCar(inspected.id) },
                                enabled = canAfford,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            } else {
                // Unlockable Garages
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(GameCatalog.garages, key = { it.id }) { g ->
                        val unlocked = g.id in profile.unlockedGarages
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(GlassScrimHeavy)
                                .border(1.dp, if (unlocked) ApexEmerald.copy(alpha = 0.6f) else CarbonOutline, RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(g.district.uppercase(), style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                                Text(g.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            }
                            if (unlocked) {
                                Text("UNLOCKED", style = MaterialTheme.typography.labelLarge, color = ApexEmerald)
                            } else {
                                AmberActionButton(
                                    text = "UNLOCK $${formatCash(g.unlockCost)}",
                                    enabled = profile.cash >= g.unlockCost,
                                    onClick = { onUnlockGarage(g.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipBtn(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Brush.horizontalGradient(listOf(RacingAmber, RacingAmber)) else Brush.horizontalGradient(listOf(CarbonElevated, CarbonElevated)))
            .border(1.dp, if (selected) RacingAmber else CarbonOutline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = Color.Transparent,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) AsphaltVoid else TextPrimary)
        }
    }
}
