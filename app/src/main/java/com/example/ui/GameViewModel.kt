package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppScreen
import com.example.data.BodyKitStyle
import com.example.data.CarSpec
import com.example.data.GameCatalog
import com.example.data.GameDatabase
import com.example.data.GameRepository
import com.example.data.GameSettings
import com.example.data.HudSnapshot
import com.example.data.LeaderboardRecord
import com.example.data.OwnedCarState
import com.example.data.PlayerProfile
import com.example.data.RaceDifficulty
import com.example.data.RaceEvent
import com.example.data.RacePhase
import com.example.data.RaceResult
import com.example.data.RimStyle
import com.example.data.SpoilerStyle
import com.example.data.Vec2
import com.example.engine.GameEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = GameDatabase.getInstance(application)
    private val repo = GameRepository(db.gameDao())
    val engine = GameEngine()

    private val _screen = MutableStateFlow(AppScreen.MAIN_MENU)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _raceResult = MutableStateFlow<RaceResult?>(null)
    val raceResult: StateFlow<RaceResult?> = _raceResult.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    val profile: StateFlow<PlayerProfile> = repo.profileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerProfile())

    val ownedCars: StateFlow<List<OwnedCarState>> = repo.ownedCarsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, listOf(OwnedCarState("kuro_supra")))

    val leaderboard: StateFlow<List<LeaderboardRecord>> = repo.leaderboardFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeOwnedCar: StateFlow<OwnedCarState> = combine(profile, ownedCars) { p, cars ->
        cars.find { it.carId == p.selectedCarId } ?: cars.firstOrNull() ?: OwnedCarState("kuro_supra")
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OwnedCarState("kuro_supra"))

    val activeCarSpec: StateFlow<CarSpec> = profile.combine(ownedCars) { p, _ ->
        GameCatalog.carById(p.selectedCarId)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, GameCatalog.cars.first())

    val canClaimDailyReward: StateFlow<Boolean> = profile.combine(ownedCars) { p, _ ->
        val today = System.currentTimeMillis() / 86_400_000L
        p.lastDailyRewardDay < today
    }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    init {
        engine.audio.start()

        engine.onHudUpdate = { snap ->
            _hud.value = snap
        }
        engine.onRaceFinished = { result ->
            _raceResult.value = result
            viewModelScope.launch {
                repo.addRewards(
                    cashDelta = result.cashEarned,
                    xpDelta = result.xpEarned,
                    completedEventId = if (result.won) result.event.id else null,
                )
                repo.recordLeaderboard(
                    eventId = result.event.id,
                    carName = activeCarSpec.value.fullName,
                    timeSec = result.finishTimeSec,
                    driftScore = if (result.event.type == com.example.data.RaceEventType.SPEED_CHALLENGE) result.topSpeedKmh.toInt() else result.driftScore,
                )
            }
        }
        engine.onPoiDiscovered = { poiId, label ->
            viewModelScope.launch {
                if (repo.markPoiDiscovered(poiId)) {
                    showToast("Discovered $label! +$2,500")
                }
            }
        }
        engine.onStatsFlush = { distKm, driftAdded, maxSpeed ->
            viewModelScope.launch {
                repo.updateStats(distKm, driftAdded, maxSpeed)
            }
        }
        engine.onDriftBanked = { pts ->
            if (pts >= 250) {
                val cashBonus = (pts / 12).coerceAtLeast(25)
                viewModelScope.launch {
                    repo.addRewards(cashDelta = cashBonus, xpDelta = (pts / 30).coerceAtLeast(10))
                }
                showToast("DRIFT +$pts pts  (+$${cashBonus})")
            }
        }

        viewModelScope.launch {
            repo.ensureSeeded()
        }
        viewModelScope.launch {
            combine(activeCarSpec, activeOwnedCar) { spec, owned -> spec to owned }
                .collect { (spec, owned) ->
                    engine.applyCar(spec, owned)
                }
        }
        viewModelScope.launch {
            profile.collect { p ->
                engine.applySettings(p.settings)
            }
        }
    }

    fun navigateTo(target: AppScreen) {
        _screen.value = target
        engine.isGarageMode = (target == AppScreen.GARAGE)
        val shouldPause = target !in listOf(AppScreen.PLAYING, AppScreen.GARAGE)
        engine.paused = shouldPause
        _isPaused.value = false
    }

    fun resumeGame() {
        _isPaused.value = false
        engine.paused = false
    }

    fun togglePause() {
        val next = !_isPaused.value
        _isPaused.value = next
        engine.paused = next
    }

    fun startFreeRoam() {
        _raceResult.value = null
        engine.exitRaceToFreeRoam()
        navigateTo(AppScreen.PLAYING)
    }

    fun startRace(event: RaceEvent, difficulty: RaceDifficulty) {
        _raceResult.value = null
        engine.startRaceEvent(event, difficulty)
        navigateTo(AppScreen.PLAYING)
        showToast("${event.title} • ${difficulty.label}")
    }

    fun retryActiveRace() {
        val ev = engine.activeEvent ?: return
        _raceResult.value = null
        engine.startRaceEvent(ev, engine.activeDifficulty)
    }

    fun watchReplay() {
        _raceResult.value = null
        engine.startReplay()
    }

    fun dismissResultToFreeRoam() {
        _raceResult.value = null
        engine.exitRaceToFreeRoam()
    }

    fun setGpsPin(x: Float, z: Float, label: String) {
        engine.setGpsDestination(Vec2(x, z))
        showToast("GPS set: $label")
    }

    fun clearGpsPin() {
        engine.setGpsDestination(null)
    }

    fun fastTravel(x: Float, z: Float, label: String) {
        engine.fastTravelTo(x, z)
        navigateTo(AppScreen.PLAYING)
        showToast("Arrived at $label")
    }

    fun cycleCamera() {
        val mode = engine.cycleCamera()
        showToast("Camera: ${mode.label}")
    }

    fun toggleHeadlights() {
        engine.manualHeadlights = !engine.manualHeadlights
        showToast(if (engine.manualHeadlights) "Headlights ON" else "Headlights AUTO")
    }

    fun respawnOnRoad() {
        engine.respawnOnNearestRoad()
        showToast("Reset to nearest road")
    }

    fun selectOwnedCar(carId: String) {
        viewModelScope.launch {
            repo.selectCar(carId)
        }
    }

    fun buyCar(carId: String) {
        viewModelScope.launch {
            val spec = GameCatalog.carById(carId)
            val ok = repo.buyCar(carId)
            if (ok) {
                showToast("Purchased ${spec.fullName}!")
            } else {
                showToast("Need more CASH for ${spec.model}")
            }
        }
    }

    fun unlockGarage(garageId: String) {
        viewModelScope.launch {
            val g = GameCatalog.garages.find { it.id == garageId } ?: return@launch
            val ok = repo.unlockGarage(garageId)
            if (ok) {
                showToast("Unlocked ${g.name}!")
            } else {
                showToast("Need more CASH to unlock")
            }
        }
    }

    fun setCarPaint(paintIndex: Int) {
        val current = activeOwnedCar.value
        val paint = GameCatalog.paints.getOrNull(paintIndex) ?: return
        val cost = if (current.paintIndex == paintIndex) 0 else paint.price
        viewModelScope.launch {
            val ok = repo.customizeCar(current.copy(paintIndex = paintIndex), cost)
            showToast(if (ok) "Applied ${paint.name}" else "Need $${paint.price} CASH")
        }
    }

    fun setCarRim(rim: RimStyle) {
        val current = activeOwnedCar.value
        val cost = if (current.rimStyle == rim) 0 else rim.price
        viewModelScope.launch {
            val ok = repo.customizeCar(current.copy(rimStyle = rim), cost)
            showToast(if (ok) "Equipped ${rim.label}" else "Need $${rim.price} CASH")
        }
    }

    fun setCarSpoiler(spoiler: SpoilerStyle) {
        val current = activeOwnedCar.value
        val cost = if (current.spoilerStyle == spoiler) 0 else spoiler.price
        viewModelScope.launch {
            val ok = repo.customizeCar(current.copy(spoilerStyle = spoiler), cost)
            showToast(if (ok) "Fitted ${spoiler.label}" else "Need $${spoiler.price} CASH")
        }
    }

    fun setCarBodyKit(kit: BodyKitStyle) {
        val current = activeOwnedCar.value
        val cost = if (current.bodyKitStyle == kit) 0 else kit.price
        viewModelScope.launch {
            val ok = repo.customizeCar(current.copy(bodyKitStyle = kit), cost)
            showToast(if (ok) "Installed ${kit.label}" else "Need $${kit.price} CASH")
        }
    }

    fun upgradePart(part: String) {
        val current = activeOwnedCar.value
        val (curLv, updated) = when (part) {
            "ENGINE" -> current.engineLv to current.copy(engineLv = (current.engineLv + 1).coerceAtMost(5))
            "TURBO" -> current.turboLv to current.copy(turboLv = (current.turboLv + 1).coerceAtMost(5))
            "BRAKES" -> current.brakeLv to current.copy(brakeLv = (current.brakeLv + 1).coerceAtMost(5))
            else -> current.handlingLv to current.copy(handlingLv = (current.handlingLv + 1).coerceAtMost(5))
        }
        if (curLv >= 5) {
            showToast("$part already MAXED")
            return
        }
        val cost = GameCatalog.upgradeCost(curLv)
        viewModelScope.launch {
            val ok = repo.customizeCar(updated, cost)
            showToast(if (ok) "$part upgraded to LV ${curLv + 1}!" else "Need $${cost} CASH")
        }
    }

    fun claimDailyReward() {
        val today = System.currentTimeMillis() / 86_400_000L
        viewModelScope.launch {
            val bonus = repo.claimDailyReward(today)
            if (bonus != null) {
                showToast("Daily Reward Claimed: +$$bonus!")
            } else {
                showToast("Already claimed today!")
            }
        }
    }

    fun updateSettings(settings: GameSettings) {
        engine.applySettings(settings)
        viewModelScope.launch {
            repo.updateSettings(settings)
        }
    }

    fun showToast(msg: String) {
        _toast.value = msg
    }

    fun clearToast() {
        _toast.value = null
    }

    override fun onCleared() {
        super.onCleared()
        engine.audio.stop()
    }
}
