package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppScreen
import com.example.graphics.StreetLegendsGlView
import com.example.ui.DrivingHud
import com.example.ui.GameViewModel
import com.example.ui.GarageScreen
import com.example.ui.MainMenuScreen
import com.example.ui.RacesScreen
import com.example.ui.SettingsScreen
import com.example.ui.ShopScreen
import com.example.ui.WorldMapScreen
import com.example.ui.theme.GlassScrimHeavy
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.StreetLegendsTheme
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Immersive full-screen landscape experience
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            StreetLegendsTheme {
                val vm: GameViewModel = viewModel()
                val screen by vm.screen.collectAsStateWithLifecycle()
                val profile by vm.profile.collectAsStateWithLifecycle()
                val ownedCars by vm.ownedCars.collectAsStateWithLifecycle()
                val activeSpec by vm.activeCarSpec.collectAsStateWithLifecycle()
                val activeOwned by vm.activeOwnedCar.collectAsStateWithLifecycle()
                val leaderboard by vm.leaderboard.collectAsStateWithLifecycle()
                val hud by vm.hud.collectAsStateWithLifecycle()
                val isPaused by vm.isPaused.collectAsStateWithLifecycle()
                val raceResult by vm.raceResult.collectAsStateWithLifecycle()
                val canClaimDaily by vm.canClaimDailyReward.collectAsStateWithLifecycle()
                val toast by vm.toast.collectAsStateWithLifecycle()

                LaunchedEffect(toast) {
                    if (toast != null) {
                        delay(2600L)
                        vm.clearToast()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Persistent live OpenGL ES 3D viewport (zero loading screens between world & garage!)
                    if (screen == AppScreen.PLAYING || screen == AppScreen.GARAGE) {
                        StreetLegendsGlView(
                            engine = vm.engine,
                            garageTouchOrbit = (screen == AppScreen.GARAGE),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    when (screen) {
                        AppScreen.MAIN_MENU -> MainMenuScreen(
                            profile = profile,
                            activeSpec = activeSpec,
                            activeOwned = activeOwned,
                            canClaimDaily = canClaimDaily,
                            onPlay = { vm.startFreeRoam() },
                            onGarage = { vm.navigateTo(AppScreen.GARAGE) },
                            onWorldMap = { vm.navigateTo(AppScreen.WORLD_MAP) },
                            onRaces = { vm.navigateTo(AppScreen.RACES) },
                            onShop = { vm.navigateTo(AppScreen.SHOP) },
                            onSettings = { vm.navigateTo(AppScreen.SETTINGS) },
                            onClaimDaily = { vm.claimDailyReward() },
                        )

                        AppScreen.PLAYING -> DrivingHud(
                            hud = hud,
                            cash = profile.cash,
                            settings = profile.settings,
                            input = vm.engine.input,
                            isPaused = isPaused,
                            raceResult = raceResult,
                            onOpenMap = { vm.navigateTo(AppScreen.WORLD_MAP) },
                            onTogglePause = { vm.togglePause() },
                            onCycleCamera = { vm.cycleCamera() },
                            onToggleHeadlights = { vm.toggleHeadlights() },
                            onRespawn = { vm.respawnOnRoad() },
                            onResume = { vm.resumeGame() },
                            onGoMainMenu = { vm.navigateTo(AppScreen.MAIN_MENU) },
                            onGoGarage = { vm.navigateTo(AppScreen.GARAGE) },
                            onGoSettings = { vm.navigateTo(AppScreen.SETTINGS) },
                            onRetryRace = { vm.retryActiveRace() },
                            onWatchReplay = { vm.watchReplay() },
                            onDismissResultToFreeRoam = { vm.dismissResultToFreeRoam() },
                        )

                        AppScreen.GARAGE -> GarageScreen(
                            cash = profile.cash,
                            ownedCars = ownedCars,
                            activeSpec = activeSpec,
                            activeOwned = activeOwned,
                            onSelectCar = { vm.selectOwnedCar(it) },
                            onSetPaint = { vm.setCarPaint(it) },
                            onSetRim = { vm.setCarRim(it) },
                            onSetSpoiler = { vm.setCarSpoiler(it) },
                            onSetBodyKit = { vm.setCarBodyKit(it) },
                            onUpgradePart = { vm.upgradePart(it) },
                            onDriveNow = { vm.navigateTo(AppScreen.PLAYING) },
                            onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        )

                        AppScreen.WORLD_MAP -> WorldMapScreen(
                            hud = hud,
                            unlockedGarages = profile.unlockedGarages,
                            onSetPin = { x, z, label -> vm.setGpsPin(x, z, label) },
                            onClearPin = { vm.clearGpsPin() },
                            onFastTravel = { x, z, label -> vm.fastTravel(x, z, label) },
                            onStartEvent = { ev, diff -> vm.startRace(ev, diff) },
                            onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        )

                        AppScreen.RACES -> RacesScreen(
                            profile = profile,
                            leaderboard = leaderboard,
                            onStartEvent = { ev, diff -> vm.startRace(ev, diff) },
                            onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        )

                        AppScreen.SHOP -> ShopScreen(
                            profile = profile,
                            ownedCars = ownedCars,
                            onBuyCar = { vm.buyCar(it) },
                            onUnlockGarage = { vm.unlockGarage(it) },
                            onOpenGarage = { vm.navigateTo(AppScreen.GARAGE) },
                            onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        )

                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = profile.settings,
                            onUpdateSettings = { vm.updateSettings(it) },
                            onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        )
                    }

                    // Toast banner overlay
                    AnimatedVisibility(
                        visible = toast != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 66.dp),
                    ) {
                        toast?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GlassScrimHeavy)
                                    .border(1.dp, NitroCyan, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(msg, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
