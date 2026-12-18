package com.example.data

enum class CarClass(val label: String) {
    STREET("STREET"),
    SUPER("SUPER"),
    HYPER("HYPER"),
}

enum class CarBodyType {
    SEDAN,
    COUPE,
    JDM_COUPE,
    MID_ENGINE,
    TRACK_GT,
    HYPERCAR,
}

enum class RimStyle(val label: String, val price: Int) {
    MULTI_SPOKE("Multi-Spoke", 0),
    DEEP_DISH("Deep Dish", 3500),
    FORGED_STAR("Forged Star", 6500),
    TURBO_AERO("Turbo Aero", 9500),
}

enum class SpoilerStyle(val label: String, val price: Int) {
    NONE("Clean", 0),
    DUCKTAIL("Ducktail Lip", 2500),
    GT_WING("Carbon GT", 6000),
    SWAN_NECK("Swan-Neck Pro", 10500),
}

enum class BodyKitStyle(val label: String, val price: Int) {
    STOCK("Factory", 0),
    STREET_WIDE("Street Wide", 7500),
    TRACK_AERO("Track Aero", 14000),
}

data class PaintOption(
    val id: Int,
    val name: String,
    val hex: Long,
    val metallic: Float,
    val price: Int = 0,
)

data class CarSpec(
    val id: String,
    val brand: String,
    val model: String,
    val carClass: CarClass,
    val bodyType: CarBodyType,
    val price: Int,
    val topSpeedKmh: Float,
    val acceleration: Float,    // 0..100 stat scale
    val handling: Float,        // 0..100 stat scale
    val braking: Float,         // 0..100 stat scale
    val driftFactor: Float,     // 0.8..1.3
    val gears: Int,
    val cylinders: Int,
    val redlineRpm: Int,
    val defaultPaintIndex: Int,
    val length: Float,
    val width: Float,
    val height: Float,
    val wheelbase: Float,
) {
    val fullName: String get() = "$brand $model"
}

data class OwnedCarState(
    val carId: String,
    val paintIndex: Int = 0,
    val rimStyle: RimStyle = RimStyle.MULTI_SPOKE,
    val spoilerStyle: SpoilerStyle = SpoilerStyle.NONE,
    val bodyKitStyle: BodyKitStyle = BodyKitStyle.STOCK,
    val engineLv: Int = 1,
    val turboLv: Int = 1,
    val brakeLv: Int = 1,
    val handlingLv: Int = 1,
) {
    fun effectiveTopSpeed(spec: CarSpec): Float =
        spec.topSpeedKmh + (engineLv - 1) * 14f + (turboLv - 1) * 9f

    fun effectiveAcceleration(spec: CarSpec): Float =
        (spec.acceleration + (engineLv - 1) * 4.5f + (turboLv - 1) * 5.0f).coerceAtMost(100f)

    fun effectiveHandling(spec: CarSpec): Float =
        (spec.handling + (handlingLv - 1) * 5.5f + if (bodyKitStyle == BodyKitStyle.TRACK_AERO) 4f else 0f)
            .coerceAtMost(100f)

    fun effectiveBraking(spec: CarSpec): Float =
        (spec.braking + (brakeLv - 1) * 6.0f).coerceAtMost(100f)

    fun powerRating(spec: CarSpec): Int = (
        (effectiveTopSpeed(spec) / 420f * 100f) * 0.30f +
            effectiveAcceleration(spec) * 0.30f +
            effectiveHandling(spec) * 0.25f +
            effectiveBraking(spec) * 0.15f
        ).toInt().coerceIn(20, 99)
}

enum class RaceEventType(val label: String) {
    STREET("Street Race"),
    CIRCUIT("Circuit Race"),
    HIGHWAY("Highway Sprint"),
    DRIFT("Drift Challenge"),
    TIME_TRIAL("Time Trial"),
    CHECKPOINT("Checkpoint Run"),
    SPEED_CHALLENGE("Speed Trap"),
}

enum class RaceDifficulty(val label: String, val aiSpeedMul: Float, val rewardMul: Float) {
    EASY("Easy", 0.78f, 0.85f),
    MEDIUM("Medium", 0.92f, 1.0f),
    HARD("Hard", 1.05f, 1.35f),
    LEGEND("Legend", 1.16f, 1.85f),
}

data class Vec2(val x: Float, val z: Float)

data class RaceEvent(
    val id: String,
    val title: String,
    val district: String,
    val type: RaceEventType,
    val laps: Int,
    val rewardCash: Int,
    val rewardXp: Int,
    val aiCount: Int,
    val targetScore: Int,       // drift points or target km/h for speed trap
    val timeLimitSec: Float,
    val checkpoints: List<Vec2>,
    val startYawRad: Float,
    val useCircuitBanner: Boolean,
    val unlockLevel: Int = 1,
)

data class GarageLocation(
    val id: String,
    val name: String,
    val district: String,
    val x: Float,
    val z: Float,
    val unlockCost: Int,
)

enum class PoiKind(val label: String) {
    RACE("Race"),
    GARAGE("Garage"),
    SHOP("Tuning Shop"),
    LANDMARK("Hidden Spot"),
    SHORTCUT("Shortcut"),
}

data class MapPoi(
    val id: String,
    val label: String,
    val kind: PoiKind,
    val x: Float,
    val z: Float,
    val linkedId: String = "",
)

enum class GraphicsPreset(
    val label: String,
    val resolutionScale: Float,
    val drawDistance: Float,
    val maxTraffic: Int,
    val maxParticles: Int,
    val reflections: Boolean,
    val shadows: Boolean,
    val targetFps: Int,
) {
    VERY_LOW("Very Low", 0.65f, 220f, 8, 40, false, false, 30),
    LOW("Low", 0.75f, 280f, 12, 70, false, true, 30),
    MEDIUM("Medium", 0.85f, 360f, 18, 110, true, true, 60),
    HIGH("High", 0.95f, 460f, 24, 160, true, true, 60),
    ULTRA("Ultra", 1.0f, 580f, 28, 220, true, true, 60),
}

enum class ControlScheme(val label: String) {
    BUTTONS("Buttons"),
    STEERING_WHEEL("Wheel"),
    TILT("Tilt"),
}

enum class CameraMode(val label: String) {
    CHASE("Chase"),
    COCKPIT("Cockpit"),
    CINEMATIC("Cinematic"),
}

enum class WeatherType(val label: String) {
    CLEAR("Clear"),
    SUNSET_HAZE("Haze"),
    FOG("Fog"),
    RAIN("Rain"),
}

data class GameSettings(
    val graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    val resolutionScale: Float = 0.95f,
    val textureQuality: Int = 2,       // 0..2
    val shadowQuality: Int = 2,        // 0..2
    val reflectionQuality: Int = 2,    // 0..2
    val antiAliasing: Boolean = true,
    val fpsLimit: Int = 60,            // 30 or 60
    val motionBlur: Boolean = true,
    val environmentDetail: Int = 2,    // 0..2
    val performanceMode: Boolean = false,
    val controlScheme: ControlScheme = ControlScheme.BUTTONS,
    val controlSensitivity: Float = 0.72f,
    val buttonVerticalOffset: Float = 0f, // -16f..+24f dp
    val trafficDensity: Float = 0.70f,
    val cameraSensitivity: Float = 0.75f,
    val soundVolume: Float = 0.80f,
    val musicVolume: Float = 0.45f,
    val drivingAssist: Float = 0.55f,
    val autoDayNightCycle: Boolean = true,
    val timeOfDayHours: Float = 16.8f,  // golden hour start!
    val weather: WeatherType = WeatherType.CLEAR,
)

data class PlayerProfile(
    val cash: Int = 45000,
    val xp: Int = 0,
    val level: Int = 1,
    val selectedCarId: String = "kuro_supra",
    val totalDistanceKm: Float = 0f,
    val totalDriftScore: Long = 0L,
    val bestSpeedKmh: Float = 0f,
    val lastDailyRewardDay: Long = 0L,
    val unlockedGarages: Set<String> = setOf("garage_downtown"),
    val discoveredPois: Set<String> = emptySet(),
    val completedEvents: Set<String> = emptySet(),
    val settings: GameSettings = GameSettings(),
) {
    val xpForNextLevel: Int get() = 1000 + (level - 1) * 650
}

data class LeaderboardRecord(
    val id: Long = 0L,
    val eventId: String,
    val racerName: String,
    val carName: String,
    val timeMs: Long,
    val driftScore: Int,
    val isPlayer: Boolean,
)

data class ReplayFrame(
    val t: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val speedKmh: Float,
    val steerAngle: Float,
    val driftAngle: Float,
    val nitroActive: Boolean,
    val braking: Boolean,
)

enum class AppScreen {
    MAIN_MENU,
    PLAYING,
    GARAGE,
    WORLD_MAP,
    RACES,
    SHOP,
    SETTINGS,
}

enum class RacePhase {
    FREE_ROAM,
    COUNTDOWN,
    RACING,
    FINISHED,
    REPLAY,
}

data class RaceResult(
    val event: RaceEvent,
    val position: Int,
    val totalRacers: Int,
    val finishTimeSec: Float,
    val driftScore: Int,
    val topSpeedKmh: Float,
    val cashEarned: Int,
    val xpEarned: Int,
    val won: Boolean,
)

data class HudSnapshot(
    val speedKmh: Float = 0f,
    val rpmFraction: Float = 0.1f,
    val gear: Int = 1,
    val isReversing: Boolean = false,
    val nitro: Float = 1f,
    val nitroActive: Boolean = false,
    val driftScoreLive: Int = 0,
    val driftCombo: Int = 1,
    val driftBanked: Int = 0,
    val headlightsOn: Boolean = false,
    val cameraMode: CameraMode = CameraMode.CHASE,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val districtName: String = "Neo-Metro Core",
    val timeOfDayHours: Float = 16.8f,
    val weather: WeatherType = WeatherType.CLEAR,
    val gpsTarget: Vec2? = null,
    val gpsDistanceM: Float = 0f,
    val gpsRoute: List<Vec2> = emptyList(),
    val racePhase: RacePhase = RacePhase.FREE_ROAM,
    val activeEventTitle: String = "",
    val activeEventType: RaceEventType = RaceEventType.STREET,
    val countdownSec: Int = 0,
    val racePosition: Int = 1,
    val totalRacers: Int = 1,
    val currentLap: Int = 1,
    val totalLaps: Int = 1,
    val nextCheckpointIdx: Int = 0,
    val totalCheckpoints: Int = 0,
    val raceTimerSec: Float = 0f,
    val targetScore: Int = 0,
    val bestTrapSpeedKmh: Float = 0f,
    val aiPositions: List<Vec2> = emptyList(),
    val trafficDots: List<Vec2> = emptyList(),
    val fpsEstimate: Int = 60,
    val replayProgress: Float = 0f,
)
