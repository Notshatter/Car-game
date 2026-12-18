package com.example.engine

import com.example.data.CarBodyType
import com.example.data.RaceDifficulty
import com.example.data.RaceEvent
import com.example.data.Vec2
import com.example.world.OpenWorldMap
import com.example.world.RoadSegment
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class TrafficVehicle(
    val id: Int,
    var road: RoadSegment,
    var t: Float,
    var forwardDir: Float, // +1 or -1
    var laneOffset: Float,
    var targetLaneOffset: Float,
    var speedMs: Float,
    val baseSpeedMs: Float,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float,
    val isSuv: Boolean,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var braking: Boolean = false,
)

class PedestrianNpc(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float,
    var walkPhase: Float,
    var turnTimer: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
)

class AiRacer(
    val id: Int,
    val name: String,
    val bodyType: CarBodyType,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var speedMs: Float = 0f,
    var wheelSpin: Float = 0f,
    var checkpointIdx: Int = 1,
    var lap: Int = 1,
    var finished: Boolean = false,
    var finishTimeSec: Float = 0f,
    var baseSkillMul: Float = 1f,
    var lateralBias: Float = 0f,
    var totalProgress: Float = 0f,
)

class TrafficAndAiSystem {
    val traffic = mutableListOf<TrafficVehicle>()
    val pedestrians = mutableListOf<PedestrianNpc>()
    val aiRacers = mutableListOf<AiRacer>()

    private val trafficPalette = listOf(
        Triple(0.84f, 0.86f, 0.89f),
        Triple(0.18f, 0.22f, 0.28f),
        Triple(0.68f, 0.16f, 0.18f),
        Triple(0.16f, 0.36f, 0.64f),
        Triple(0.45f, 0.49f, 0.54f),
        Triple(0.82f, 0.64f, 0.18f),
        Triple(0.15f, 0.48f, 0.38f),
    )

    private val rivalNames = listOf("Vortex_K", "DriftSora", "ApexElena", "NightWolf", "SunChaser")

    fun resetTrafficNear(px: Float, pz: Float, maxCount: Int) {
        traffic.clear()
        val nearbyRoads = OpenWorldMap.roads.filter { r ->
            hypot((r.ax + r.bx) * 0.5f - px, (r.az + r.bz) * 0.5f - pz) < 620f && !r.isCircuit && !r.isDirtShortcut
        }.ifEmpty { OpenWorldMap.roads.take(12) }

        for (i in 0 until maxCount) {
            val r = nearbyRoads[i % nearbyRoads.size]
            val dir = if (i % 2 == 0) 1f else -1f
            val lane = r.halfWidth * 0.42f * dir
            val col = trafficPalette[i % trafficPalette.size]
            val v = TrafficVehicle(
                id = i,
                road = r,
                t = Random.nextFloat().coerceIn(0.08f, 0.92f),
                forwardDir = dir,
                laneOffset = lane,
                targetLaneOffset = lane,
                speedMs = 11f,
                baseSpeedMs = 10f + Random.nextFloat() * 7.5f + (if (r.isHighway) 6f else 0f),
                colorR = col.first, colorG = col.second, colorB = col.third,
                isSuv = i % 3 == 0,
            )
            updateTrafficWorldPos(v)
            traffic.add(v)
        }

        // Spawn pedestrians on downtown sidewalks
        pedestrians.clear()
        val shirtColors = listOf(
            Triple(0.88f, 0.32f, 0.24f),
            Triple(0.22f, 0.58f, 0.88f),
            Triple(0.92f, 0.72f, 0.20f),
            Triple(0.28f, 0.76f, 0.52f),
            Triple(0.86f, 0.86f, 0.90f),
        )
        for (i in 0 until 18) {
            val road = OpenWorldMap.roads[i % 10]
            val t = Random.nextFloat().coerceIn(0.15f, 0.85f)
            val side = if (i % 2 == 0) 1f else -1f
            val sx = road.ax + road.dx * t + road.normalX * (road.halfWidth + 2.8f) * side
            val sz = road.az + road.dz * t + road.normalZ * (road.halfWidth + 2.8f) * side
            val sc = shirtColors[i % shirtColors.size]
            pedestrians.add(
                PedestrianNpc(
                    id = i,
                    x = sx, y = OpenWorldMap.getGroundHeight(sx, sz), z = sz,
                    yaw = road.yawRad + (if (side > 0) 0f else PI.toFloat()),
                    speed = 1.2f + Random.nextFloat() * 0.6f,
                    walkPhase = Random.nextFloat() * 6.28f,
                    turnTimer = 4f + Random.nextFloat() * 6f,
                    shirtR = sc.first, shirtG = sc.second, shirtB = sc.third,
                )
            )
        }
    }

    fun updateTraffic(
        dt: Float,
        worldTimeSec: Float,
        playerState: VehicleState,
        targetActiveCount: Int,
        onPlayerCollision: (Float) -> Unit,
    ) {
        while (traffic.size > targetActiveCount) traffic.removeAt(traffic.lastIndex)
        while (traffic.size < targetActiveCount) {
            val road = OpenWorldMap.roads.filter {
                !it.isCircuit && !it.isDirtShortcut &&
                    hypot((it.ax + it.bx) * 0.5f - playerState.x, (it.az + it.bz) * 0.5f - playerState.z) < 520f
            }.randomOrNull() ?: OpenWorldMap.roads.first()
            val dir = if (Random.nextBoolean()) 1f else -1f
            val lane = road.halfWidth * 0.42f * dir
            val col = trafficPalette.random()
            val v = TrafficVehicle(
                id = traffic.size,
                road = road,
                t = Random.nextFloat().coerceIn(0.1f, 0.9f),
                forwardDir = dir,
                laneOffset = lane,
                targetLaneOffset = lane,
                speedMs = 8f,
                baseSpeedMs = 11f + Random.nextFloat() * 6f,
                colorR = col.first, colorG = col.second, colorB = col.third,
                isSuv = Random.nextInt(3) == 0,
            )
            updateTrafficWorldPos(v)
            traffic.add(v)
        }

        for (v in traffic) {
            var desiredSpeed = v.baseSpeedMs
            v.braking = false

            // React to red traffic lights ahead
            val r = v.road
            val vDirX = r.dirX * v.forwardDir
            val vDirZ = r.dirZ * v.forwardDir
            for (tl in OpenWorldMap.trafficLights) {
                val dx = tl.x - v.x
                val dz = tl.z - v.z
                val dist = hypot(dx, dz)
                if (dist in 6f..34f) {
                    val forwardDot = (dx * vDirX + dz * vDirZ) / dist
                    if (forwardDot > 0.72f) {
                        val color = OpenWorldMap.getTrafficLightColor(tl, worldTimeSec)
                        if (color == 2 || (color == 1 && dist > 16f)) {
                            desiredSpeed = 0f
                            v.braking = true
                        }
                    }
                }
            }

            // React to player car cutting ahead or approaching fast
            val pdx = playerState.x - v.x
            val pdz = playerState.z - v.z
            val pDist = hypot(pdx, pdz)
            if (pDist < 28f && pDist > 0.1f) {
                val fwdDot = (pdx * vDirX + pdz * vDirZ) / pDist
                if (fwdDot > 0.65f) {
                    desiredSpeed = 0f
                    v.braking = true
                } else if (pDist < 14f && playerState.speedKmh > 60f) {
                    // Gently swerve to outer lane when player zooms past
                    v.targetLaneOffset = v.road.halfWidth * 0.62f * v.forwardDir
                }
            } else if (Random.nextFloat() < dt * 0.08f && v.road.lanes >= 4) {
                // Occasional organic lane change on highways
                val innerOrOuter = if (Random.nextBoolean()) 0.25f else 0.58f
                v.targetLaneOffset = v.road.halfWidth * innerOrOuter * v.forwardDir
            }

            // Collision with player car
            if (pDist < 3.4f) {
                val nx = if (pDist > 0.01f) pdx / pDist else 1f
                val nz = if (pDist > 0.01f) pdz / pDist else 0f
                val push = 3.5f - pDist
                playerState.x += nx * push
                playerState.z += nz * push
                playerState.vx += nx * 6f
                playerState.vz += nz * 6f
                playerState.vx *= 0.78f
                playerState.vz *= 0.78f
                val impulse = hypot(playerState.vx - sin(v.yaw) * v.speedMs, playerState.vz - cos(v.yaw) * v.speedMs)
                if (impulse > 4f) onPlayerCollision(impulse)
                v.speedMs *= 0.35f
                v.braking = true
            }

            val accel = if (desiredSpeed > v.speedMs) 4.8f else 9.5f
            v.speedMs += (desiredSpeed - v.speedMs).coerceIn(-accel * dt, accel * dt)
            v.laneOffset += (v.targetLaneOffset - v.laneOffset) * (dt * 2.5f).coerceAtMost(1f)
            v.t += (v.speedMs * v.forwardDir / r.length) * dt

            // Wrap or recycle far away traffic seamlessly around player (traffic pooling!)
            if (v.t < 0.01f || v.t > 0.99f || hypot(v.x - playerState.x, v.z - playerState.z) > 460f) {
                val nextRoad = OpenWorldMap.roads.filter {
                    !it.isCircuit && !it.isDirtShortcut &&
                        hypot((it.ax + it.bx) * 0.5f - playerState.x, (it.az + it.bz) * 0.5f - playerState.z) < 420f
                }.randomOrNull() ?: OpenWorldMap.roads.first()
                v.road = nextRoad
                v.forwardDir = if (Random.nextBoolean()) 1f else -1f
                v.t = if (v.forwardDir > 0) 0.04f else 0.96f
                v.laneOffset = nextRoad.halfWidth * 0.42f * v.forwardDir
                v.targetLaneOffset = v.laneOffset
            }

            updateTrafficWorldPos(v)
        }

        // Update downtown pedestrians
        for (p in pedestrians) {
            p.x += sin(p.yaw) * p.speed * dt
            p.z += cos(p.yaw) * p.speed * dt
            p.walkPhase += dt * 6.5f
            p.turnTimer -= dt
            if (p.turnTimer <= 0f) {
                p.yaw += PI.toFloat()
                p.turnTimer = 5f + Random.nextFloat() * 7f
            }
            p.y = OpenWorldMap.getGroundHeight(p.x, p.z)
        }
    }

    private fun updateTrafficWorldPos(v: TrafficVehicle) {
        val r = v.road
        v.x = r.ax + r.dx * v.t + r.normalX * v.laneOffset
        v.z = r.az + r.dz * v.t + r.normalZ * v.laneOffset
        v.y = OpenWorldMap.getGroundHeight(v.x, v.z)
        v.yaw = if (v.forwardDir > 0f) r.yawRad else r.yawRad + PI.toFloat()
    }

    fun spawnAiRacers(event: RaceEvent, difficulty: RaceDifficulty) {
        aiRacers.clear()
        if (event.aiCount <= 0) return
        val start = event.checkpoints.first()
        val colors = listOf(
            Triple(0.00f, 0.80f, 0.95f),
            Triple(0.95f, 0.18f, 0.28f),
            Triple(0.54f, 0.90f, 0.14f),
            Triple(0.75f, 0.24f, 0.98f),
            Triple(0.98f, 0.78f, 0.12f),
        )
        val bodies = listOf(
            CarBodyType.HYPERCAR, CarBodyType.MID_ENGINE, CarBodyType.COUPE,
            CarBodyType.TRACK_GT, CarBodyType.JDM_COUPE,
        )
        val fwdX = sin(event.startYawRad)
        val fwdZ = cos(event.startYawRad)
        val rightX = cos(event.startYawRad)
        val rightZ = -sin(event.startYawRad)

        for (i in 0 until event.aiCount.coerceAtMost(5)) {
            val row = (i / 2) + 1
            val side = if (i % 2 == 0) -1f else 1f
            val rx = start.x - fwdX * (row * 6.5f) + rightX * (side * 3.0f)
            val rz = start.z - fwdZ * (row * 6.5f) + rightZ * (side * 3.0f)
            val col = colors[i % colors.size]
            aiRacers.add(
                AiRacer(
                    id = i,
                    name = rivalNames[i % rivalNames.size],
                    bodyType = bodies[i % bodies.size],
                    colorR = col.first, colorG = col.second, colorB = col.third,
                    x = rx, y = OpenWorldMap.getGroundHeight(rx, rz), z = rz,
                    yaw = event.startYawRad,
                    checkpointIdx = 1 % event.checkpoints.size,
                    lap = 1,
                    baseSkillMul = difficulty.aiSpeedMul * (0.94f + (i * 0.032f)),
                    lateralBias = side * 2.4f,
                )
            )
        }
    }

    fun updateAiRacers(
        event: RaceEvent,
        dt: Float,
        raceTimerSec: Float,
        playerProgress: Float,
    ) {
        val cps = event.checkpoints
        if (cps.isEmpty()) return
        for (ai in aiRacers) {
            if (ai.finished) continue
            val targetCp = cps[ai.checkpointIdx]
            val tx = targetCp.x + ai.lateralBias
            val tz = targetCp.z + ai.lateralBias * 0.5f
            val dx = tx - ai.x
            val dz = tz - ai.z
            val dist = hypot(dx, dz).coerceAtLeast(0.1f)
            val desiredYaw = atan2(dx, dz)
            var yawErr = desiredYaw - ai.yaw
            while (yawErr > PI) yawErr -= (2 * PI).toFloat()
            while (yawErr < -PI) yawErr += (2 * PI).toFloat()
            ai.yaw += yawErr.coerceIn(-2.4f * dt, 2.4f * dt)

            // Gentle rubber-banding for exciting pack battles
            val progressDiff = playerProgress - ai.totalProgress
            val rubberBand = (1f + progressDiff * 0.035f).coerceIn(0.86f, 1.15f)
            val turnSlow = (1f - kotlin.math.abs(yawErr) * 0.35f).coerceIn(0.55f, 1f)
            val targetSpeed = 62f * ai.baseSkillMul * rubberBand * turnSlow
            ai.speedMs += (targetSpeed - ai.speedMs).coerceIn(-22f * dt, 18f * dt)

            ai.x += sin(ai.yaw) * ai.speedMs * dt
            ai.z += cos(ai.yaw) * ai.speedMs * dt
            ai.y = OpenWorldMap.getGroundHeight(ai.x, ai.z)
            ai.wheelSpin += (ai.speedMs / 0.36f) * dt

            if (dist < 22f) {
                ai.checkpointIdx++
                if (ai.checkpointIdx >= cps.size) {
                    if (ai.lap < event.laps) {
                        ai.lap++
                        ai.checkpointIdx = 0
                    } else {
                        ai.finished = true
                        ai.finishTimeSec = raceTimerSec
                    }
                }
            }
            ai.totalProgress = (ai.lap - 1) * cps.size + ai.checkpointIdx - (dist / 500f).coerceIn(0f, 0.99f)
        }
    }

    fun clearAiRacers() {
        aiRacers.clear()
    }
}
