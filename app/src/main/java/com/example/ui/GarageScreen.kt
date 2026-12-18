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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BodyKitStyle
import com.example.data.CarSpec
import com.example.data.GameCatalog
import com.example.data.OwnedCarState
import com.example.data.RimStyle
import com.example.data.SpoilerStyle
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
fun GarageScreen(
    cash: Int,
    ownedCars: List<OwnedCarState>,
    activeSpec: CarSpec,
    activeOwned: OwnedCarState,
    onSelectCar: (String) -> Unit,
    onSetPaint: (Int) -> Unit,
    onSetRim: (RimStyle) -> Unit,
    onSetSpoiler: (SpoilerStyle) -> Unit,
    onSetBodyKit: (BodyKitStyle) -> Unit,
    onUpgradePart: (String) -> Unit,
    onDriveNow: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableIntStateOf(0) } // 0=CARS, 1=PAINT, 2=STYLE, 3=TUNE
    val tabs = listOf("CARS", "PAINT", "STYLE", "TUNE")

    // Left 58% leaves the live interactive 3D turntable fully visible and touch-rotatable!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // Top-left back + car header overlay
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(GlassScrim)
                    .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
                    .testTag("garage_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = TextPrimary)
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(GlassScrim)
                    .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text("${activeSpec.carClass.label}  •  PWR ${activeOwned.powerRating(activeSpec)}", style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                Text(activeSpec.fullName.uppercase(), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }

        // Bottom-left stat bars + orbit hint
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .width(280.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GlassScrim)
                .border(1.dp, CarbonOutline, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("DRAG TO ROTATE  •  PINCH TO ZOOM", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextSecondary)
            StatBar("TOP SPEED  (${activeOwned.effectiveTopSpeed(activeSpec).toInt()} KM/H)", (activeOwned.effectiveTopSpeed(activeSpec) / 420f) * 100f, RacingAmber)
            StatBar("ACCELERATION", activeOwned.effectiveAcceleration(activeSpec), NitroCyan)
            StatBar("HANDLING", activeOwned.effectiveHandling(activeSpec), ApexEmerald)
            StatBar("BRAKING", activeOwned.effectiveBraking(activeSpec), ChampionshipGold)
        }

        // Right docked customization panel
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(330.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GlassScrimHeavy)
                .border(1.dp, CarbonOutline, RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("3D GARAGE", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                CashPill(cash)
            }
            Spacer(Modifier.height(8.dp))

            // Tab Strip
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEachIndexed { idx, label ->
                    val selected = tab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { tab = idx },
                        color = if (selected) RacingAmber else CarbonElevated,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (selected) AsphaltVoid else TextSecondary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            // Tab Body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ownedCars, key = { it.carId }) { owned ->
                                val spec = GameCatalog.carById(owned.carId)
                                val isSelected = spec.id == activeSpec.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) Color(0xFF233044) else CarbonElevated)
                                        .border(1.dp, if (isSelected) RacingAmber else CarbonOutline, RoundedCornerShape(10.dp))
                                        .clickable { onSelectCar(spec.id) }
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(spec.carClass.label, style = MaterialTheme.typography.labelSmall, color = NitroCyan)
                                        Text(spec.fullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("PWR ${owned.powerRating(spec)}", style = MaterialTheme.typography.labelMedium, color = RacingAmberGlow)
                                        if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = ApexEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GameCatalog.paints.chunked(3)) { rowPaints ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowPaints.forEach { paint ->
                                        val selected = activeOwned.paintIndex == paint.id
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(CarbonElevated)
                                                .border(1.5.dp, if (selected) RacingAmber else CarbonOutline, RoundedCornerShape(10.dp))
                                                .clickable { onSetPaint(paint.id) }
                                                .padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(paint.hex))
                                                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(paint.name.split(" ").first(), style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                                            Text(
                                                if (selected) "EQUIPPED" else if (paint.price == 0) "FREE" else "$${paint.price}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = if (selected) ApexEmerald else ChampionshipGold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { Text("RIMS", style = MaterialTheme.typography.labelMedium, color = NitroCyan) }
                            items(RimStyle.entries) { rim ->
                                PartOptionRow(
                                    label = rim.label,
                                    price = rim.price,
                                    selected = activeOwned.rimStyle == rim,
                                    onClick = { onSetRim(rim) },
                                )
                            }
                            item { Text("SPOILER", style = MaterialTheme.typography.labelMedium, color = NitroCyan, modifier = Modifier.padding(top = 6.dp)) }
                            items(SpoilerStyle.entries) { sp ->
                                PartOptionRow(
                                    label = sp.label,
                                    price = sp.price,
                                    selected = activeOwned.spoilerStyle == sp,
                                    onClick = { onSetSpoiler(sp) },
                                )
                            }
                            item { Text("BODY KIT", style = MaterialTheme.typography.labelMedium, color = NitroCyan, modifier = Modifier.padding(top = 6.dp)) }
                            items(BodyKitStyle.entries) { kit ->
                                PartOptionRow(
                                    label = kit.label,
                                    price = kit.price,
                                    selected = activeOwned.bodyKitStyle == kit,
                                    onClick = { onSetBodyKit(kit) },
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { UpgradeCard("ENGINE", "Top speed & low-end torque", activeOwned.engineLv, onUpgradePart) }
                            item { UpgradeCard("TURBO", "Spool boost & mid-range pull", activeOwned.turboLv, onUpgradePart) }
                            item { UpgradeCard("BRAKES", "Stopping power & trail-braking", activeOwned.brakeLv, onUpgradePart) }
                            item { UpgradeCard("HANDLING", "Cornering grip & drift balance", activeOwned.handlingLv, onUpgradePart) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            AmberActionButton("DRIVE NOW", onDriveNow, Modifier.fillMaxWidth().testTag("garage_drive_button"))
        }
    }
}

@Composable
private fun PartOptionRow(label: String, price: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF233044) else CarbonElevated)
            .border(1.dp, if (selected) RacingAmber else CarbonOutline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(
            if (selected) "EQUIPPED" else if (price == 0) "STOCK" else "$${formatCash(price)}",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ApexEmerald else ChampionshipGold,
        )
    }
}

@Composable
private fun UpgradeCard(part: String, desc: String, level: Int, onUpgrade: (String) -> Unit) {
    val isMax = level >= 5
    val cost = GameCatalog.upgradeCost(level)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CarbonElevated)
            .border(1.dp, CarbonOutline, RoundedCornerShape(10.dp))
            .clickable(enabled = !isMax) { onUpgrade(part) }
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(part, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 1..5) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (i <= level) RacingAmber else Color(0xFF2C364A)),
                        )
                    }
                }
            }
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (isMax) Color(0xFF0E2C1E) else RacingAmber.copy(alpha = 0.2f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isMax) Icon(Icons.Rounded.Upgrade, contentDescription = null, tint = RacingAmberGlow, modifier = Modifier.size(16.dp))
            Text(
                if (isMax) "MAX" else "$${formatCash(cost)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (isMax) ApexEmerald else RacingAmberGlow,
            )
        }
    }
}
