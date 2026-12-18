package com.example.engine

import com.example.data.CarSpec
import com.example.data.OwnedCarState
import com.example.world.OpenWorldMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

class ControlInput {
    @Volatile var throttle: Float = 0f      // 0..1
    @Volatile var brake: Float = 0f         // 0..1
    @Volatile var steer: Float = 0f         // -1 (left) .. +1 (right)
    @Volatile var handbrake: Boolean = false
    @Volatile var nitro: Boolean = false
}

class VehicleState {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 60f
    var yaw: Float = Math.PI.toFloat()
    var vx: Float = 0f
    var vz: Float = 0f
    var steerVisual: Float = 0f
    var wheelSpin: Float = 0f
    var pitchRad: Float = 0f
    var rollRad: Float = 0f
    var suspensionBounce: Float = 0f
    var speedMs: Float = 0f
    var speedKmh: Float = 0f
    var forwardSpeedMs: Float = 0f
    var lateralSpeedMs: Float = 0f
    var driftAngleRad: Float = 0f
    var isDrifting: Boolean = false
    var gear: Int = 1
    var rpmFraction: Float = 0.14f
    var nitro: Float = 1f
    var nitroActive: Boolean = false
    var braking: Boolean = false
    var isReversing: Boolean = false
    var lastCollisionImpulse: Float = 0f

    // Drift combo state
    var liveDriftPoints: Float = 0f
    var driftCombo: Int = 1
    var driftHoldTimer: Float = 0f
    var bankedDriftPoints: Int = 0

    fun reset(nx: Float, nz: Float, nYaw: Float) {
        x = nx
        z = nz
        y = OpenWorldMap.getGroundHeight(nx, nz)
        yaw = nYaw
        vx = 0f; vz = 0f
        steerVisual = 0f; pitchRad = 0f; rollRad = 0f; suspensionBounce = 0f
        speedMs = 0f; speedKmh = 0f; forwardSpeedMs = 0f; lateralSpeedMs = 0f
        driftAngleRad = 0f; isDrifting = false; gear = 1; rpmFraction = 0.14f
        nitro = 1f; nitroActive = false; braking = false; isReversing = false
        liveDriftPoints = 0f; driftCombo = 1; driftHoldTimer = 0f
        lastCollisionImpulse = 0f
    }
}

class VehiclePhysics {
    private var prevForwardSpeed = 0f
    private var prevLateralSpeed = 0f

    fun step(
        state: VehicleState,
        input: ControlInput,
        spec: CarSpec,
        owned: OwnedCarState,
        dt: Float,
        drivingAssist: Float,
        sensitivity: Float,
        isRaining: Boolean,
        onDriftBanked: (Int) -> Unit,
        onGearShift: () -> Unit,
        onCollision: (Float) -> Unit,
    ) {
        state.lastCollisionImpulse = 0f

        val topSpeedKmh = owned.effectiveTopSpeed(spec)
        val topSpeedMs = topSpeedKmh / 3.6f
        val accelStat = owned.effectiveAcceleration(spec) / 100f
        val handlingStat = owned.effectiveHandling(spec) / 100f
        val brakingStat = owned.effectiveBraking(spec) / 100f

        val fwdX = sin(state.yaw)
        val fwdZ = cos(state.yaw)
        val rightX = cos(state.yaw)
        val rightZ = -sin(state.yaw)

        val currentFwd = state.vx * fwdX + state.vz * fwdZ
        val currentLat = state.vx * rightX + state.vz * rightZ
        state.forwardSpeedMs = currentFwd
        state.lateralSpeedMs = currentLat
        state.speedMs = hypot(state.vx, state.vz)
        state.speedKmh = state.speedMs * 3.6f

        val surfaceGrip = OpenWorldMap.getTerrainSurfaceGrip(state.x, state.z, isRaining)
        val targetSteer = (input.steer * (0.68f + sensitivity * 0.55f)).coerceIn(-1f, 1f)
        state.steerVisual += (targetSteer - state.steerVisual) * (dt * 10f).coerceAtMost(1f)

        // Nitro logic
        val wantsNitro = input.nitro && state.nitro > 0.04f && input.throttle > 0.1f && !state.isReversing
        state.nitroActive = wantsNitro
        if (wantsNitro) {
            state.nitro = (state.nitro - dt * 0.24f).coerceAtLeast(0f)
        } else {
            val driftCharge = if (state.isDrifting) 0.18f else 0.04f
            state.nitro = (state.nitro + dt * driftCharge).coerceAtMost(1f)
        }

        // Longitudinal drive & brake forces
        val effectiveTopMs = topSpeedMs * (if (wantsNitro) 1.24f else 1.0f) *
            (if (surfaceGrip < 0.85f) 0.88f else 1.0f)
        val drivePower = (11.5f + accelStat * 13.5f) * (if (wantsNitro) 1.55f else 1.0f)
        val brakePower = 18.0f + brakingStat * 16.0f

        var accel = 0f
        state.braking = false
        state.isReversing = false

        if (input.throttle > 0.01f) {
            // Smooth torque taper near top speed
            val speedRatio = (currentFwd / effectiveTopMs).coerceIn(0f, 1.25f)
            val torqueCurve = (1.05f - speedRatio * 0.85f).coerceAtLeast(0.08f)
            accel += drivePower * input.throttle * torqueCurve
        }

        if (input.brake > 0.01f) {
            if (currentFwd > 1.8f) {
                accel -= brakePower * input.brake
                state.braking = true
            } else {
                accel -= 10.5f * input.brake
                state.isReversing = true
            }
        }

        if (input.handbrake && currentFwd > 2f) {
            accel -= 7.5f
            state.braking = true
        }

        // Aerodynamic drag + rolling resistance
        val drag = 0.0014f * currentFwd * abs(currentFwd) + 0.55f * (if (input.throttle < 0.05f && input.brake < 0.05f) 2.1f else 0.7f) * sign(currentFwd)
        val newFwd = (currentFwd + (accel - drag) * dt).coerceIn(-18f, effectiveTopMs)

        // Steering yaw rate — scales smoothly with speed & handbrake drift
        val speedFactor = (abs(newFwd) / 11f).coerceIn(0f, 1f) * (1f - (abs(newFwd) / (effectiveTopMs * 1.65f)).coerceIn(0f, 0.42f))
        val dirSign = if (newFwd >= -0.4f) 1f else -1f
        val baseTurnRate = (1.65f + handlingStat * 0.95f) * (if (input.handbrake) 1.38f * spec.driftFactor else 1f)
        val yawDelta = state.steerVisual * baseTurnRate * speedFactor * dirSign * dt
        state.yaw += yawDelta

        val nFwdX = sin(state.yaw)
        val nFwdZ = cos(state.yaw)
        val nRightX = cos(state.yaw)
        val nRightZ = -sin(state.yaw)

        // Lateral friction: lower during handbrake drift for smooth sideways slides
        val gripBase = (5.4f + handlingStat * 3.8f) * surfaceGrip
        val latGrip = if (input.handbrake) {
            gripBase * (0.20f + drivingAssist * 0.14f)
        } else {
            gripBase * (0.72f + drivingAssist * 0.38f)
        }

        // Induce controlled rear slip when turning hard with handbrake
        val slipKick = if (input.handbrake && abs(state.steerVisual) > 0.15f && currentFwd > 8f) {
            -state.steerVisual * 6.8f * spec.driftFactor * dt
        } else 0f

        val newLat = (currentLat + slipKick) * (1f - (latGrip * dt).coerceAtMost(0.92f))

        state.vx = nFwdX * newFwd + nRightX * newLat
        state.vz = nFwdZ * newFwd + nRightZ * newLat

        // Move & check world boundaries
        val nextX = (state.x + state.vx * dt).coerceIn(-OpenWorldMap.WORLD_HALF + 100f, OpenWorldMap.WORLD_HALF - 100f)
        val nextZ = (state.z + state.vz * dt).coerceIn(-OpenWorldMap.WORLD_HALF + 100f, OpenWorldMap.WORLD_HALF - 100f)

        state.x = nextX
        state.z = nextZ

        // Building / wall collision response
        val col = OpenWorldMap.checkBuildingCollision(state.x, state.z, spec.width * 0.65f + 0.35f)
        if (col != null) {
            state.x += col.first
            state.z += col.second
            val normLen = hypot(col.first, col.second).coerceAtLeast(0.001f)
            val nx = col.first / normLen
            val nz = col.second / normLen
            val vn = state.vx * nx + state.vz * nz
            if (vn < 0f) {
                val impulse = -vn
                state.vx -= 1.42f * vn * nx
                state.vz -= 1.42f * vn * nz
                state.vx *= 0.72f
                state.vz *= 0.72f
                state.lastCollisionImpulse = impulse
                if (impulse > 4.5f) {
                    onCollision(impulse)
                    if (state.liveDriftPoints > 0f) {
                        state.liveDriftPoints = 0f
                        state.driftCombo = 1
                    }
                }
            }
        }

        // Prevent sinking deep into ocean water (soft coastal barrier)
        val groundY = OpenWorldMap.getGroundHeight(state.x, state.z)
        if (groundY < OpenWorldMap.OCEAN_LEVEL - 0.4f) {
            state.z -= 2.2f
            state.vx *= 0.7f
            state.vz *= -0.4f
        }
        val targetY = max(groundY, OpenWorldMap.OCEAN_LEVEL + 0.1f)
        val yDelta = targetY - state.y
        state.y += yDelta * (dt * 14f).coerceAtMost(1f)
        state.suspensionBounce = (state.suspensionBounce * (1f - dt * 8f) + yDelta * 0.8f).coerceIn(-0.18f, 0.18f)

        // Dynamic body pitch & roll for juicy weight transfer
        val longAccel = (newFwd - prevForwardSpeed) / dt.coerceAtLeast(0.001f)
        val latAccel = (newLat - prevLateralSpeed) / dt.coerceAtLeast(0.001f)
        prevForwardSpeed = newFwd
        prevLateralSpeed = newLat
        val targetPitch = (-longAccel * 0.0038f).coerceIn(-0.075f, 0.075f)
        val targetRoll = (latAccel * 0.0065f - state.steerVisual * speedFactor * 0.045f).coerceIn(-0.11f, 0.11f)
        state.pitchRad += (targetPitch - state.pitchRad) * (dt * 9f).coerceAtMost(1f)
        state.rollRad += (targetRoll - state.rollRad) * (dt * 9f).coerceAtMost(1f)

        // Wheel spin visual
        state.wheelSpin += (newFwd / 0.36f) * dt

        // Automatic transmission & RPM
        val prevGear = state.gear
        val speedRatio = (abs(newFwd) / effectiveTopMs).coerceIn(0f, 1.05f)
        state.gear = if (state.isReversing && newFwd < -0.5f) {
            0 // R
        } else {
            (1 + (speedRatio * spec.gears).toInt()).coerceIn(1, spec.gears)
        }
        if (state.gear > prevGear && prevGear >= 1 && input.throttle > 0.3f) {
            onGearShift()
        }
        val gearSlice = 1f / spec.gears
        val inGearPos = if (state.gear == 0) {
            (abs(newFwd) / 18f).coerceIn(0f, 1f)
        } else {
            ((speedRatio - (state.gear - 1) * gearSlice) / gearSlice).coerceIn(0f, 1f)
        }
        val targetRpm = (0.16f + inGearPos * 0.80f + if (input.throttle > 0.1f && state.speedKmh < 8f) 0.25f else 0f)
            .coerceIn(0.12f, 1.0f)
        state.rpmFraction += (targetRpm - state.rpmFraction) * (dt * 12f).coerceAtMost(1f)

        // Drift angle & combo scoring
        val slipAngle = if (state.speedMs > 6f) {
            abs(kotlin.math.atan2(newLat, max(abs(newFwd), 2f)))
        } else 0f
        state.driftAngleRad = if (newLat >= 0f) slipAngle else -slipAngle
        state.isDrifting = state.speedKmh > 38f && (slipAngle > 0.16f || (input.handbrake && abs(state.steerVisual) > 0.2f))

        if (state.isDrifting) {
            state.driftHoldTimer = 1.6f
            val gain = (slipAngle * 140f + state.speedKmh * 1.4f) * dt * state.driftCombo
            state.liveDriftPoints += gain
            state.driftCombo = (1 + (state.liveDriftPoints / 450f).toInt()).coerceAtMost(8)
        } else if (state.liveDriftPoints > 0f) {
            state.driftHoldTimer -= dt
            if (state.driftHoldTimer <= 0f) {
                val banked = state.liveDriftPoints.toInt()
                if (banked >= 50) {
                    state.bankedDriftPoints += banked
                    onDriftBanked(banked)
                }
                state.liveDriftPoints = 0f
                state.driftCombo = 1
            }
        }
    }
}
