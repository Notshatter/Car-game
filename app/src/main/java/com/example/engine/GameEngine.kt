package com.example.engine

import com.example.data.CameraMode
import com.example.data.CarSpec
import com.example.data.GameCatalog
import com.example.data.GameSettings
import com.example.data.HudSnapshot
import com.example.data.OwnedCarState
import com.example.data.RaceDifficulty
import com.example.data.RaceEvent
import com.example.data.RaceEventType
import com.example.data.RacePhase
import com.example.data.RaceResult
import com.example.data.ReplayFrame
import com.example.data.Vec2
import com.example.data.WeatherType
import com.example.world.OpenWorldMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class SmokeParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var size: Float = 0.6f,
    var life: Float = 0f,
    var maxLife: Float = 1f,
    var kind: Int = 0, // 0=smoke, 1=nitro flame, 2=spark
)

class SkidMark(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var life: Float = 0f,
)

class GameEngine(
    val audio: AudioEngine = AudioEngine(),
) {
    val input = ControlInput()
    val player = VehicleState()
    val physics = VehiclePhysics()
    val trafficAndAi = TrafficAndAiSystem()

    val particles = Array(220) { SmokeParticle() }
    val skidMarks = Array(140) { SkidMark() }
    private var nextParticleIdx = 0
    private var nextSkidIdx = 0
    private var skidTimer = 0f

    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var activeCarSpec: CarSpec = GameCatalog.cars.first()
    @Volatile var activeOwnedState: OwnedCarState = OwnedCarState("kuro_supra")
    @Volatile var cameraMode: CameraMode = CameraMode.CHASE
    @Volatile var manualHeadlights: Boolean = false
    @Volatile var isGarageMode: Boolean = false
    @Volatile var paused: Boolean = false

    // Garage orbit camera state
    @Volatile var garageOrbitYawDeg: Float = 38f
    @Volatile var garageOrbitPitchDeg: Float = 14f
    @Volatile var garageOrbitDist: Float = 6.2f

    // World time & weather
    var worldTimeSec: Float = 0f
    var timeOfDayHours: Float = 16.8f
    var activeWeather: WeatherType = WeatherType.CLEAR
    private var weatherCycleTimer = 95f

    // GPS
    @Volatile var gpsTarget: Vec2? = null
    @Volatile var gpsRoute: List<Vec2> = emptyList()
    private var gpsRefreshTimer = 0f

    // Race state machine
    @Volatile var racePhase: RacePhase = RacePhase.FREE_ROAM
    @Volatile var activeEvent: RaceEvent? = null
    @Volatile var activeDifficulty: RaceDifficulty = RaceDifficulty.MEDIUM
    private var countdownTimer = 0f
    private var lastBeepSec = 4
    private var raceTimerSec = 0f
    private var currentLap = 1
    private var nextCheckpointIdx = 0
    private var raceDriftScore = 0
    private var bestTrapSpeedKmh = 0f
    private var lastRaceTopSpeed = 0f
    var lastResult: RaceResult? = null

    // Replay ring buffer
    private val replayFrames = ArrayList<ReplayFrame>(1200)
    private var replayRecordTimer = 0f
    private var replayPlayTime = 0f
    private var replayTotalTime = 1f

    // Distance & stats deltas
    private var accumDistKm = 0f
    private var accumDrift = 0L
    private var maxSpeedSeen = 0f
    private var hudEmitTimer = 0f
    private var statsCallbackTimer = 0f

    // FPS tracking
    private var frameCount = 0
    private var fpsTimer = 0f
    private var fpsEstimate = 60

    // Callbacks to ViewModel / Repository
    var onHudUpdate: ((HudSnapshot) -> Unit)? = null
    var onRaceFinished: ((RaceResult) -> Unit)? = null
    var onPoiDiscovered: ((String, String) -> Unit)? = null
    var onStatsFlush: ((Float, Long, Float) -> Unit)? = null
    var onDriftBanked: ((Int) -> Unit)? = null

    private val discoveredSession = mutableSetOf<String>()
    private var initializedTraffic = false

    init {
        player.reset(0f, 60f, PI.toFloat())
    }

    fun applyCar(spec: CarSpec, owned: OwnedCarState) {
        activeCarSpec = spec
        activeOwnedState = owned
        audio.cylinders = spec.cylinders
    }

    fun applySettings(newSettings: GameSettings) {
        val prevAuto = settings.autoDayNightCycle
        settings = newSettings
        if (!newSettings.autoDayNightCycle || prevAuto != newSettings.autoDayNightCycle) {
            timeOfDayHours = newSettings.timeOfDayHours
        }
        activeWeather = newSettings.weather
        audio.soundVolume = newSettings.soundVolume
        audio.musicVolume = newSettings.musicVolume
    }

    fun setGpsDestination(target: Vec2?) {
        gpsTarget = target
        gpsRoute = if (target != null) {
            OpenWorldMap.computeGpsRoute(Vec2(player.x, player.z), target)
        } else {
            emptyList()
        }
    }

    fun fastTravelTo(x: Float, z: Float, yaw: Float = PI.toFloat()) {
        racePhase = RacePhase.FREE_ROAM
        activeEvent = null
        trafficAndAi.clearAiRacers()
        player.reset(x, z, yaw)
        trafficAndAi.resetTrafficNear(x, z, currentMaxTraffic())
        setGpsDestination(null)
    }

    fun respawnOnNearestRoad() {
        val (pt, yaw) = OpenWorldMap.nearestRoadPoint(player.x, player.z)
        player.reset(pt.x, pt.z, yaw)
    }

    fun cycleCamera(): CameraMode {
        val modes = CameraMode.entries
        cameraMode = modes[(cameraMode.ordinal + 1) % modes.size]
        return cameraMode
    }

    fun startRaceEvent(event: RaceEvent, difficulty: RaceDifficulty) {
        activeEvent = event
        activeDifficulty = difficulty
        racePhase = RacePhase.COUNTDOWN
        countdownTimer = 3.2f
        lastBeepSec = 4
        raceTimerSec = 0f
        currentLap = 1
        nextCheckpointIdx = if (event.checkpoints.size > 1) 1 else 0
        raceDriftScore = 0
        bestTrapSpeedKmh = 0f
        lastRaceTopSpeed = 0f
        lastResult = null
        replayFrames.clear()
        replayPlayTime = 0f

        val start = event.checkpoints.first()
        player.reset(start.x, start.z, event.startYawRad)
        trafficAndAi.spawnAiRacers(event, difficulty)
        trafficAndAi.resetTrafficNear(start.x, start.z, (currentMaxTraffic() / 2).coerceAtLeast(4))
        setGpsDestination(event.checkpoints.getOrNull(nextCheckpointIdx))
        paused = false
    }

    fun exitRaceToFreeRoam() {
        racePhase = RacePhase.FREE_ROAM
        activeEvent = null
        trafficAndAi.clearAiRacers()
        setGpsDestination(null)
    }

    fun startReplay() {
        if (replayFrames.size < 10) return
        racePhase = RacePhase.REPLAY
        replayPlayTime = 0f
        replayTotalTime = replayFrames.last().t.coerceAtLeast(1f)
        paused = false
    }

    fun isHeadlightsActive(): Boolean {
        return manualHeadlights ||
            timeOfDayHours < 6.4f ||
            timeOfDayHours > 18.6f ||
            activeWeather == WeatherType.FOG ||
            activeWeather == WeatherType.RAIN
    }

    private fun currentMaxTraffic(): Int {
        val presetMax = if (settings.performanceMode) 10 else settings.graphicsPreset.maxTraffic
        return (presetMax * settings.trafficDensity).toInt().coerceIn(0, 28)
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTimeSec += dt

        frameCount++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            fpsEstimate = (frameCount / fpsTimer).toInt().coerceIn(15, 120)
            frameCount = 0
            fpsTimer = 0f
        }

        if (isGarageMode) {
            garageOrbitYawDeg += dt * 7f
            audio.isPlayingMode = false
            return
        }

        if (paused) {
            audio.isPlayingMode = false
            return
        }

        if (!initializedTraffic) {
            trafficAndAi.resetTrafficNear(player.x, player.z, currentMaxTraffic())
            initializedTraffic = true
        }

        // Day / Night cycle (1 full 24h cycle = ~12 minutes real time)
        if (settings.autoDayNightCycle) {
            timeOfDayHours = (timeOfDayHours + dt * (24f / 720f)) % 24f
        }

        // Gentle weather shift in free roam when clear
        weatherCycleTimer -= dt
        if (weatherCycleTimer <= 0f) {
            weatherCycleTimer = 110f + Random.nextFloat() * 60f
        }

        // Handle Replay playback
        if (racePhase == RacePhase.REPLAY) {
            replayPlayTime += dt
            if (replayPlayTime >= replayTotalTime) {
                racePhase = RacePhase.FINISHED
                audio.isPlayingMode = false
                return
            }
            val f = sampleReplay(replayPlayTime)
            player.x = f.x; player.y = f.y; player.z = f.z
            player.yaw = f.yaw; player.speedKmh = f.speedKmh
            player.steerVisual = f.steerAngle
            player.driftAngleRad = f.driftAngle
            player.nitroActive = f.nitroActive
            player.braking = f.braking
            player.wheelSpin += (f.speedKmh / 3.6f / 0.36f) * dt
            audio.isPlayingMode = true
            audio.rpmFraction = (f.speedKmh / 320f).coerceIn(0.15f, 0.98f)
            audio.driftIntensity = if (kotlin.math.abs(f.driftAngle) > 0.16f) 0.7f else 0f
            audio.nitroActive = f.nitroActive
            emitHudIfDue(dt)
            return
        }

        // Race Countdown
        if (racePhase == RacePhase.COUNTDOWN) {
            countdownTimer -= dt
            val secInt = kotlin.math.ceil(countdownTimer).toInt()
            if (secInt < lastBeepSec && secInt >= 1) {
                lastBeepSec = secInt
                audio.triggerBeep(520f, 160)
            }
            if (countdownTimer <= 0f) {
                racePhase = RacePhase.RACING
                audio.triggerBeep(980f, 280)
            }
            // Allow revving engine on grid
            audio.isPlayingMode = true
            audio.rpmFraction = (0.16f + input.throttle * 0.78f).coerceIn(0.12f, 0.98f)
            audio.throttle = input.throttle
            audio.driftIntensity = 0f
            audio.nitroActive = false
            emitHudIfDue(dt)
            return
        }

        // Regular driving physics (Free Roam or Active Race)
        val prevX = player.x
        val prevZ = player.z
        physics.step(
            state = player,
            input = input,
            spec = activeCarSpec,
            owned = activeOwnedState,
            dt = dt,
            drivingAssist = settings.drivingAssist,
            sensitivity = settings.controlSensitivity,
            isRaining = activeWeather == WeatherType.RAIN,
            onDriftBanked = { pts ->
                accumDrift += pts
                raceDriftScore += pts
                onDriftBanked?.invoke(pts)
            },
            onGearShift = { audio.triggerShiftPop() },
            onCollision = { audio.triggerCollision() },
        )

        val dKm = hypot(player.x - prevX, player.z - prevZ) / 1000f
        accumDistKm += dKm
        if (player.speedKmh > maxSpeedSeen) maxSpeedSeen = player.speedKmh
        if (player.speedKmh > lastRaceTopSpeed) lastRaceTopSpeed = player.speedKmh
        if (player.speedKmh > bestTrapSpeedKmh) bestTrapSpeedKmh = player.speedKmh

        // Audio sync
        audio.isPlayingMode = (racePhase == RacePhase.FREE_ROAM || racePhase == RacePhase.RACING)
        audio.rpmFraction = player.rpmFraction
        audio.throttle = input.throttle
        audio.nitroActive = player.nitroActive
        audio.driftIntensity = if (player.isDrifting) (kotlin.math.abs(player.driftAngleRad) * 1.6f).coerceIn(0.15f, 1f) else 0f

        // Update pooled NPC traffic & downtown pedestrians
        trafficAndAi.updateTraffic(
            dt = dt,
            worldTimeSec = worldTimeSec,
            playerState = player,
            targetActiveCount = currentMaxTraffic(),
            onPlayerCollision = { audio.triggerCollision() },
        )

        // Check landmark/shortcut discoveries in free roam
        for (poi in GameCatalog.shopsAndLandmarks) {
            if (poi.id in discoveredSession) continue
            if (hypot(player.x - poi.x, player.z - poi.z) < 38f) {
                discoveredSession.add(poi.id)
                onPoiDiscovered?.invoke(poi.id, poi.label)
            }
        }

        // Update active Race logic
        val ev = activeEvent
        if (racePhase == RacePhase.RACING && ev != null) {
            raceTimerSec += dt
            val cps = ev.checkpoints
            val playerCpDist = if (cps.isNotEmpty()) {
                val cp = cps[nextCheckpointIdx]
                hypot(player.x - cp.x, player.z - cp.z)
            } else 999f

            val playerProgress = (currentLap - 1) * cps.size + nextCheckpointIdx - (playerCpDist / 500f).coerceIn(0f, 0.99f)
            trafficAndAi.updateAiRacers(ev, dt, raceTimerSec, playerProgress)

            // Record replay frame at ~20 Hz
            replayRecordTimer += dt
            if (replayRecordTimer >= 0.05f && replayFrames.size < 1200) {
                replayRecordTimer = 0f
                replayFrames.add(
                    ReplayFrame(
                        t = raceTimerSec,
                        x = player.x, y = player.y, z = player.z,
                        yaw = player.yaw, speedKmh = player.speedKmh,
                        steerAngle = player.steerVisual, driftAngle = player.driftAngleRad,
                        nitroActive = player.nitroActive, braking = player.braking,
                    )
                )
            }

            if (playerCpDist < 24f) {
                audio.triggerBeep(820f, 120)
                nextCheckpointIdx++
                if (nextCheckpointIdx >= cps.size) {
                    if (currentLap < ev.laps) {
                        currentLap++
                        nextCheckpointIdx = 0
                    } else {
                        finishRace(ev, playerProgress)
                    }
                }
                if (racePhase == RacePhase.RACING && cps.isNotEmpty()) {
                    setGpsDestination(cps[nextCheckpointIdx])
                }
            }

            // Early fail on expired time-trial / drift challenge timer
            if (racePhase == RacePhase.RACING && ev.type in listOf(RaceEventType.DRIFT, RaceEventType.TIME_TRIAL, RaceEventType.SPEED_CHALLENGE) && raceTimerSec >= ev.timeLimitSec) {
                finishRace(ev, playerProgress)
            }
        }

        // Periodic GPS polyline refresh
        gpsRefreshTimer += dt
        if (gpsTarget != null && gpsRefreshTimer > 1.2f) {
            gpsRefreshTimer = 0f
            gpsRoute = OpenWorldMap.computeGpsRoute(Vec2(player.x, player.z), gpsTarget!!)
        }

        // Update tire smoke, nitro flames, sparks, and skid marks
        updateParticlesAndSkids(dt)

        // Flush stats periodically to Room
        statsCallbackTimer += dt
        if (statsCallbackTimer >= 4f && (accumDistKm > 0.01f || accumDrift > 0)) {
            statsCallbackTimer = 0f
            onStatsFlush?.invoke(accumDistKm, accumDrift, maxSpeedSeen)
            accumDistKm = 0f
            accumDrift = 0L
        }

        emitHudIfDue(dt)
    }

    private fun finishRace(ev: RaceEvent, playerProgress: Float) {
        racePhase = RacePhase.FINISHED
        audio.triggerBeep(1040f, 360)
        val totalScore = raceDriftScore + player.liveDriftPoints.toInt()
        val position = if (ev.aiCount > 0) {
            1 + trafficAndAi.aiRacers.count { it.finished || it.totalProgress > playerProgress }
        } else 1
        val won = when (ev.type) {
            RaceEventType.DRIFT -> totalScore >= ev.targetScore
            RaceEventType.SPEED_CHALLENGE -> bestTrapSpeedKmh >= ev.targetScore
            RaceEventType.TIME_TRIAL -> raceTimerSec <= ev.timeLimitSec
            else -> position == 1
        }
        val posMul = when (position) {
            1 -> 1.0f
            2 -> 0.65f
            3 -> 0.45f
            else -> 0.25f
        }
        val driftBonus = (totalScore / 15).coerceAtMost(6000)
        val cash = ((ev.rewardCash * activeDifficulty.rewardMul * (if (won) 1f else 0.35f) * posMul) + driftBonus).toInt()
        val xp = (ev.rewardXp * (if (won) 1f else 0.45f)).toInt()
        val result = RaceResult(
            event = ev,
            position = position,
            totalRacers = ev.aiCount + 1,
            finishTimeSec = raceTimerSec,
            driftScore = totalScore,
            topSpeedKmh = lastRaceTopSpeed,
            cashEarned = cash,
            xpEarned = xp,
            won = won,
        )
        lastResult = result
        onRaceFinished?.invoke(result)
    }

    private fun updateParticlesAndSkids(dt: Float) {
        val fwdX = sin(player.yaw)
        val fwdZ = cos(player.yaw)
        val rightX = cos(player.yaw)
        val rightZ = -sin(player.yaw)

        val maxP = if (settings.performanceMode) 55 else settings.graphicsPreset.maxParticles

        // Emit tire smoke & skid marks during drift
        if (player.isDrifting) {
            skidTimer += dt
            val rearOffset = -activeCarSpec.wheelbase * 0.46f
            val halfTrack = activeCarSpec.width * 0.42f
            for (side in listOf(-1f, 1f)) {
                val wx = player.x + fwdX * rearOffset + rightX * (halfTrack * side)
                val wz = player.z + fwdZ * rearOffset + rightZ * (halfTrack * side)
                if (nextParticleIdx % maxP < maxP) {
                    val p = particles[nextParticleIdx % maxP]
                    p.x = wx; p.y = player.y + 0.25f; p.z = wz
                    p.vx = (Random.nextFloat() - 0.5f) * 1.4f
                    p.vy = 0.8f + Random.nextFloat() * 0.9f
                    p.vz = (Random.nextFloat() - 0.5f) * 1.4f
                    p.size = 0.55f + Random.nextFloat() * 0.35f
                    p.life = 0f; p.maxLife = 0.65f + Random.nextFloat() * 0.35f
                    p.kind = 0
                    nextParticleIdx++
                }
                if (skidTimer > 0.045f) {
                    val s = skidMarks[nextSkidIdx % skidMarks.size]
                    s.x = wx; s.y = player.y + 0.04f; s.z = wz
                    s.yaw = player.yaw; s.life = 14f
                    nextSkidIdx++
                }
            }
            if (skidTimer > 0.045f) skidTimer = 0f
        }

        // Emit nitro exhaust flames
        if (player.nitroActive) {
            val back = -activeCarSpec.length * 0.52f
            for (side in listOf(-0.36f, 0.36f)) {
                val p = particles[nextParticleIdx % maxP]
                p.x = player.x + fwdX * back + rightX * side
                p.y = player.y + 0.34f
                p.z = player.z + fwdZ * back + rightZ * side
                p.vx = -fwdX * 8f + (Random.nextFloat() - 0.5f) * 1.2f
                p.vy = (Random.nextFloat() - 0.5f) * 0.6f
                p.vz = -fwdZ * 8f + (Random.nextFloat() - 0.5f) * 1.2f
                p.size = 0.36f + Random.nextFloat() * 0.22f
                p.life = 0f; p.maxLife = 0.16f
                p.kind = 1
                nextParticleIdx++
            }
        }

        // Collision sparks
        if (player.lastCollisionImpulse > 5f) {
            repeat(8) {
                val p = particles[nextParticleIdx % maxP]
                p.x = player.x + (Random.nextFloat() - 0.5f) * 1.2f
                p.y = player.y + 0.5f
                p.z = player.z + (Random.nextFloat() - 0.5f) * 1.2f
                p.vx = (Random.nextFloat() - 0.5f) * 10f
                p.vy = 2f + Random.nextFloat() * 4f
                p.vz = (Random.nextFloat() - 0.5f) * 10f
                p.size = 0.18f; p.life = 0f; p.maxLife = 0.32f; p.kind = 2
                nextParticleIdx++
            }
        }

        // Integrate particles
        for (p in particles) {
            if (p.life < p.maxLife) {
                p.life += dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                if (p.kind == 0) p.size += dt * 1.6f
                if (p.kind == 2) p.vy -= 12f * dt
            }
        }
        for (s in skidMarks) {
            if (s.life > 0f) s.life -= dt
        }
    }

    private fun sampleReplay(time: Float): ReplayFrame {
        if (replayFrames.isEmpty()) return ReplayFrame(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, false, false)
        val idx = replayFrames.indexOfFirst { it.t >= time }.coerceAtLeast(0)
        return replayFrames[idx]
    }

    private fun emitHudIfDue(dt: Float) {
        hudEmitTimer += dt
        if (hudEmitTimer < 0.038f) return // ~26Hz smooth UI updates
        hudEmitTimer = 0f

        val ev = activeEvent
        val cps = ev?.checkpoints ?: emptyList()
        val playerCpDist = if (cps.isNotEmpty() && nextCheckpointIdx < cps.size) {
            hypot(player.x - cps[nextCheckpointIdx].x, player.z - cps[nextCheckpointIdx].z)
        } else 0f
        val pProg = (currentLap - 1) * cps.size + nextCheckpointIdx - (playerCpDist / 500f).coerceIn(0f, 0.99f)
        val pos = if (ev != null && ev.aiCount > 0) {
            1 + trafficAndAi.aiRacers.count { it.finished || it.totalProgress > pProg }
        } else 1

        val tgt = gpsTarget
        val gpsDist = if (tgt != null) hypot(tgt.x - player.x, tgt.z - player.z) else 0f

        onHudUpdate?.invoke(
            HudSnapshot(
                speedKmh = player.speedKmh,
                rpmFraction = player.rpmFraction,
                gear = player.gear,
                isReversing = player.isReversing,
                nitro = player.nitro,
                nitroActive = player.nitroActive,
                driftScoreLive = player.liveDriftPoints.toInt(),
                driftCombo = player.driftCombo,
                driftBanked = player.bankedDriftPoints,
                headlightsOn = isHeadlightsActive(),
                cameraMode = cameraMode,
                playerX = player.x,
                playerZ = player.z,
                playerYaw = player.yaw,
                districtName = OpenWorldMap.biomeAt(player.x, player.z).label,
                timeOfDayHours = timeOfDayHours,
                weather = activeWeather,
                gpsTarget = tgt,
                gpsDistanceM = gpsDist,
                gpsRoute = gpsRoute,
                racePhase = racePhase,
                activeEventTitle = ev?.title ?: "",
                activeEventType = ev?.type ?: RaceEventType.STREET,
                countdownSec = kotlin.math.ceil(countdownTimer).toInt().coerceAtLeast(0),
                racePosition = pos,
                totalRacers = (ev?.aiCount ?: 0) + 1,
                currentLap = currentLap,
                totalLaps = ev?.laps ?: 1,
                nextCheckpointIdx = nextCheckpointIdx,
                totalCheckpoints = cps.size,
                raceTimerSec = raceTimerSec,
                targetScore = ev?.targetScore ?: 0,
                bestTrapSpeedKmh = bestTrapSpeedKmh,
                aiPositions = trafficAndAi.aiRacers.map { Vec2(it.x, it.z) },
                trafficDots = trafficAndAi.traffic.map { Vec2(it.x, it.z) },
                fpsEstimate = fpsEstimate,
                replayProgress = if (racePhase == RacePhase.REPLAY) (replayPlayTime / replayTotalTime).coerceIn(0f, 1f) else 0f,
            )
        )
    }
}
