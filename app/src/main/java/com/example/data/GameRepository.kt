package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.max

class GameRepository(private val dao: GameDao) {

    val profileFlow: Flow<PlayerProfile> = dao.observeProfile().map { it?.toModel() ?: PlayerProfile() }

    val ownedCarsFlow: Flow<List<OwnedCarState>> = dao.observeOwnedCars().map { list ->
        if (list.isEmpty()) listOf(OwnedCarState("kuro_supra", paintIndex = 0))
        else list.map { it.toModel() }
    }

    val leaderboardFlow: Flow<List<LeaderboardRecord>> = dao.observeLeaderboard().map { list ->
        list.map {
            LeaderboardRecord(
                id = it.id,
                eventId = it.eventId,
                racerName = it.racerName,
                carName = it.carName,
                timeMs = it.timeMs,
                driftScore = it.driftScore,
                isPlayer = it.isPlayer,
            )
        }
    }

    suspend fun ensureSeeded() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
        if (dao.getOwnedCarsOnce().isEmpty()) {
            dao.upsertCar(
                OwnedCarEntity(
                    carId = "kuro_supra",
                    paintIndex = GameCatalog.carById("kuro_supra").defaultPaintIndex,
                )
            )
        }
        if (dao.getLeaderboardCount() == 0) {
            dao.insertLeaderboardEntries(
                GameCatalog.seededRivals.map {
                    LeaderboardEntity(
                        eventId = it.eventId,
                        racerName = it.racerName,
                        carName = it.carName,
                        timeMs = it.timeMs,
                        driftScore = it.driftScore,
                        isPlayer = false,
                    )
                }
            )
        }
    }

    suspend fun selectCar(carId: String) {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(current.copy(selectedCarId = carId))
    }

    suspend fun buyCar(carId: String): Boolean {
        val spec = GameCatalog.carById(carId)
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val owned = dao.getOwnedCarsOnce().any { it.carId == carId }
        if (owned) {
            dao.upsertProfile(profile.copy(selectedCarId = carId))
            return true
        }
        if (profile.cash < spec.price) return false
        dao.upsertProfile(profile.copy(cash = profile.cash - spec.price, selectedCarId = carId))
        dao.upsertCar(OwnedCarEntity(carId = carId, paintIndex = spec.defaultPaintIndex))
        return true
    }

    suspend fun unlockGarage(garageId: String): Boolean {
        val garage = GameCatalog.garages.find { it.id == garageId } ?: return false
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val unlocked = profile.unlockedGaragesCsv.split(',').filter { it.isNotBlank() }.toMutableSet()
        if (garageId in unlocked) return true
        if (profile.cash < garage.unlockCost) return false
        unlocked.add(garageId)
        dao.upsertProfile(
            profile.copy(
                cash = profile.cash - garage.unlockCost,
                unlockedGaragesCsv = unlocked.joinToString(","),
            )
        )
        return true
    }

    suspend fun customizeCar(updated: OwnedCarState, cost: Int): Boolean {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        if (cost > 0 && profile.cash < cost) return false
        if (cost > 0) {
            dao.upsertProfile(profile.copy(cash = profile.cash - cost))
        }
        dao.upsertCar(updated.toEntity())
        return true
    }

    suspend fun addRewards(cashDelta: Int, xpDelta: Int, completedEventId: String? = null) {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        var xp = profile.xp + xpDelta
        var level = profile.level
        while (xp >= 1000 + (level - 1) * 650) {
            xp -= 1000 + (level - 1) * 650
            level++
        }
        val completed = profile.completedEventsCsv.split(',').filter { it.isNotBlank() }.toMutableSet()
        if (!completedEventId.isNullOrBlank()) completed.add(completedEventId)
        dao.upsertProfile(
            profile.copy(
                cash = profile.cash + cashDelta,
                xp = xp,
                level = level,
                completedEventsCsv = completed.joinToString(","),
            )
        )
    }

    suspend fun claimDailyReward(todayEpochDay: Long): Int? {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        if (profile.lastDailyRewardDay >= todayEpochDay) return null
        val bonus = 15000 + profile.level * 2500
        dao.upsertProfile(
            profile.copy(
                cash = profile.cash + bonus,
                lastDailyRewardDay = todayEpochDay,
            )
        )
        return bonus
    }

    suspend fun markPoiDiscovered(poiId: String): Boolean {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val set = profile.discoveredPoisCsv.split(',').filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(poiId)) return false
        dao.upsertProfile(
            profile.copy(
                cash = profile.cash + 2500,
                xp = profile.xp + 120,
                discoveredPoisCsv = set.joinToString(","),
            )
        )
        return true
    }

    suspend fun updateStats(distanceDeltaKm: Float, driftAdded: Long, speedKmh: Float) {
        val profile = dao.getProfileOnce() ?: return
        dao.upsertProfile(
            profile.copy(
                totalDistanceKm = profile.totalDistanceKm + distanceDeltaKm,
                totalDriftScore = profile.totalDriftScore + driftAdded,
                bestSpeedKmh = max(profile.bestSpeedKmh, speedKmh),
            )
        )
    }

    suspend fun recordLeaderboard(eventId: String, carName: String, timeSec: Float, driftScore: Int) {
        dao.insertLeaderboardEntry(
            LeaderboardEntity(
                eventId = eventId,
                racerName = "YOU",
                carName = carName,
                timeMs = (timeSec * 1000f).toLong().coerceAtLeast(1000L),
                driftScore = driftScore,
                isPlayer = true,
            )
        )
    }

    suspend fun updateSettings(settings: GameSettings) {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            profile.copy(
                graphicsPreset = settings.graphicsPreset.name,
                resolutionScale = settings.resolutionScale,
                textureQuality = settings.textureQuality,
                shadowQuality = settings.shadowQuality,
                reflectionQuality = settings.reflectionQuality,
                antiAliasing = settings.antiAliasing,
                fpsLimit = settings.fpsLimit,
                motionBlur = settings.motionBlur,
                environmentDetail = settings.environmentDetail,
                performanceMode = settings.performanceMode,
                controlScheme = settings.controlScheme.name,
                controlSensitivity = settings.controlSensitivity,
                buttonVerticalOffset = settings.buttonVerticalOffset,
                trafficDensity = settings.trafficDensity,
                cameraSensitivity = settings.cameraSensitivity,
                soundVolume = settings.soundVolume,
                musicVolume = settings.musicVolume,
                drivingAssist = settings.drivingAssist,
                autoDayNightCycle = settings.autoDayNightCycle,
                timeOfDayHours = settings.timeOfDayHours,
                weather = settings.weather.name,
            )
        )
    }

    private fun PlayerProfileEntity.toModel(): PlayerProfile = PlayerProfile(
        cash = cash,
        xp = xp,
        level = level,
        selectedCarId = selectedCarId,
        totalDistanceKm = totalDistanceKm,
        totalDriftScore = totalDriftScore,
        bestSpeedKmh = bestSpeedKmh,
        lastDailyRewardDay = lastDailyRewardDay,
        unlockedGarages = unlockedGaragesCsv.split(',').filter { it.isNotBlank() }.toSet()
            .ifEmpty { setOf("garage_downtown") },
        discoveredPois = discoveredPoisCsv.split(',').filter { it.isNotBlank() }.toSet(),
        completedEvents = completedEventsCsv.split(',').filter { it.isNotBlank() }.toSet(),
        settings = GameSettings(
            graphicsPreset = GraphicsPreset.entries.find { it.name == graphicsPreset } ?: GraphicsPreset.HIGH,
            resolutionScale = resolutionScale,
            textureQuality = textureQuality,
            shadowQuality = shadowQuality,
            reflectionQuality = reflectionQuality,
            antiAliasing = antiAliasing,
            fpsLimit = fpsLimit,
            motionBlur = motionBlur,
            environmentDetail = environmentDetail,
            performanceMode = performanceMode,
            controlScheme = ControlScheme.entries.find { it.name == controlScheme } ?: ControlScheme.BUTTONS,
            controlSensitivity = controlSensitivity,
            buttonVerticalOffset = buttonVerticalOffset,
            trafficDensity = trafficDensity,
            cameraSensitivity = cameraSensitivity,
            soundVolume = soundVolume,
            musicVolume = musicVolume,
            drivingAssist = drivingAssist,
            autoDayNightCycle = autoDayNightCycle,
            timeOfDayHours = timeOfDayHours,
            weather = WeatherType.entries.find { it.name == weather } ?: WeatherType.CLEAR,
        ),
    )

    private fun OwnedCarEntity.toModel(): OwnedCarState = OwnedCarState(
        carId = carId,
        paintIndex = paintIndex,
        rimStyle = RimStyle.entries.find { it.name == rimStyle } ?: RimStyle.MULTI_SPOKE,
        spoilerStyle = SpoilerStyle.entries.find { it.name == spoilerStyle } ?: SpoilerStyle.NONE,
        bodyKitStyle = BodyKitStyle.entries.find { it.name == bodyKitStyle } ?: BodyKitStyle.STOCK,
        engineLv = engineLv,
        turboLv = turboLv,
        brakeLv = brakeLv,
        handlingLv = handlingLv,
    )

    private fun OwnedCarState.toEntity(): OwnedCarEntity = OwnedCarEntity(
        carId = carId,
        paintIndex = paintIndex,
        rimStyle = rimStyle.name,
        spoilerStyle = spoilerStyle.name,
        bodyKitStyle = bodyKitStyle.name,
        engineLv = engineLv,
        turboLv = turboLv,
        brakeLv = brakeLv,
        handlingLv = handlingLv,
    )
}
