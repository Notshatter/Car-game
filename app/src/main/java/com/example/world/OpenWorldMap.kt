package com.example.world

import com.example.data.Vec2
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class Biome(val label: String) {
    DOWNTOWN("Neo-Metro Core"),
    COAST("Emerald Coast"),
    BEACH("Sunset Beach"),
    OCEAN("Emerald Bay"),
    MOUNTAIN("Alpine Summit"),
    FOREST("Redwood Forest"),
    INDUSTRIAL("Apex Industrial"),
    CIRCUIT("Apex Circuit"),
    COUNTRYSIDE("Valley Plains"),
}

data class RoadSegment(
    val id: Int,
    val ax: Float,
    val az: Float,
    val bx: Float,
    val bz: Float,
    val halfWidth: Float,
    val isHighway: Boolean = false,
    val isBridge: Boolean = false,
    val isTunnel: Boolean = false,
    val isCircuit: Boolean = false,
    val isDirtShortcut: Boolean = false,
    val lanes: Int = 2,
) {
    val dx: Float = bx - ax
    val dz: Float = bz - az
    val length: Float = hypot(dx, dz).coerceAtLeast(1f)
    val dirX: Float = dx / length
    val dirZ: Float = dz / length
    val normalX: Float = -dirZ
    val normalZ: Float = dirX
    val yawRad: Float = atan2(dirX, dirZ)
}

data class TrafficLightNode(
    val id: Int,
    val x: Float,
    val z: Float,
    val phaseOffset: Float,
)

data class BuildingBox(
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
    val height: Float,
    val baseY: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val hasWindows: Boolean,
    val accentHex: Int,
)

data class TreeProp(
    val x: Float,
    val z: Float,
    val baseY: Float,
    val scale: Float,
    val isPalm: Boolean,
)

data class SectorData(
    val keyX: Int,
    val keyZ: Int,
    val buildings: List<BuildingBox>,
    val trees: List<TreeProp>,
    val lamps: List<Vec2>,
)

/**
 * 16 km x 16 km (~256 km²) open-world map streamed in 400m x 400m sectors.
 * Zero giant allocation at startup: geometry and props are generated deterministically per sector.
 */
object OpenWorldMap {

    const val WORLD_HALF = 8000f // 16km x 16km = 256 km²
    const val SECTOR_SIZE = 400f
    const val OCEAN_LEVEL = -1.8f

    val roads: List<RoadSegment> by lazy { buildRoadNetwork() }
    val trafficLights: List<TrafficLightNode> by lazy { buildTrafficLights() }

    private val sectorCache = LinkedHashMap<Long, SectorData>(48, 0.75f, true)

    private fun sectorKey(sx: Int, sz: Int): Long = (sx.toLong() shl 32) xor (sz.toLong() and 0xffffffffL)

    fun getSector(sx: Int, sz: Int): SectorData {
        val key = sectorKey(sx, sz)
        synchronized(sectorCache) {
            sectorCache[key]?.let { return it }
        }
        val built = generateSector(sx, sz)
        synchronized(sectorCache) {
            sectorCache[key] = built
            if (sectorCache.size > 40) {
                val it = sectorCache.entries.iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
        }
        return built
    }

    fun clearCache() {
        synchronized(sectorCache) { sectorCache.clear() }
    }

    fun biomeAt(x: Float, z: Float): Biome {
        if (abs(x) < 1050f && abs(z) < 1050f) return Biome.DOWNTOWN
        if (hypot(x - 2550f, z - 1180f) < 760f) return Biome.CIRCUIT
        if (x > 1450f && z > 200f && z < 2100f) return Biome.INDUSTRIAL
        if (z > 2350f + sin(x * 0.0007f) * 280f) return Biome.OCEAN
        if (z > 2060f + sin(x * 0.0007f) * 260f) return Biome.BEACH
        if (z > 1350f && x < 1700f) return Biome.COAST
        if (z < -1250f && x > -2200f && x < 1800f) return Biome.MOUNTAIN
        if (x > 950f && z < 350f) return Biome.FOREST
        return Biome.COUNTRYSIDE
    }

    fun getGroundHeight(x: Float, z: Float): Float {
        // Keep downtown core, circuit, and industrial flat for crisp road intersections & racing
        val cityDist = max(abs(x), abs(z))
        if (cityDist < 1020f) return 0f

        val circuitDist = hypot(x - 2550f, z - 1180f)
        if (circuitDist < 720f) return 0f

        // Smooth bridge deck across bay segment
        if (z in 1760f..2060f && x in -1550f..-50f) return 4.2f * smoothStep(-1550f, -1250f, x) * (1f - smoothStep(-350f, -50f, x))

        val cityBlend = smoothStep(1020f, 1480f, cityDist)
        val coastLine = 2350f + sin(x * 0.0007f) * 280f
        if (z > coastLine + 120f) return -3.2f

        val beachDrop = if (z > coastLine - 320f) {
            smoothStep(coastLine - 320f, coastLine + 80f, z) * -2.6f
        } else 0f

        // Mountain range in north
        val northFactor = smoothStep(-1150f, -2600f, z)
        val mountain = northFactor * (
            26f + 22f * sin(x * 0.0012f + 0.4f) * cos(z * 0.0014f) +
                14f * sin(x * 0.0029f - z * 0.0023f)
            )

        // Rolling forest hills east
        val eastFactor = smoothStep(950f, 1900f, x) * (1f - smoothStep(350f, 700f, z))
        val hills = eastFactor * (
            7.5f + 5.5f * sin(x * 0.0021f) * cos(z * 0.0018f)
            )

        val general = 1.6f * sin(x * 0.0016f) * cos(z * 0.0015f)
        val raw = (general + mountain + hills + beachDrop) * cityBlend
        // Flatten near circuit border
        val circuitBlend = smoothStep(720f, 1020f, circuitDist)
        return raw * circuitBlend
    }

    fun getTerrainSurfaceGrip(x: Float, z: Float, isRaining: Boolean): Float {
        val roadDist = distanceToNearestRoad(x, z)
        val wetMul = if (isRaining) 0.78f else 1.0f
        if (roadDist <= 0f) return 1.0f * wetMul // strictly on asphalt
        return when (biomeAt(x, z)) {
            Biome.BEACH -> 0.62f * wetMul
            Biome.MOUNTAIN, Biome.FOREST -> 0.74f * wetMul
            else -> 0.80f * wetMul
        }
    }

    fun distanceToNearestRoad(x: Float, z: Float): Float {
        var bestMargin = Float.MAX_VALUE
        for (i in roads.indices) {
            val r = roads[i]
            val t = (((x - r.ax) * r.dirX + (z - r.az) * r.dirZ) / r.length).coerceIn(0f, 1f)
            val px = r.ax + r.dx * t
            val pz = r.az + r.dz * t
            val d = hypot(x - px, z - pz) - r.halfWidth
            if (d < bestMargin) bestMargin = d
        }
        return bestMargin
    }

    fun nearestRoadPoint(x: Float, z: Float): Pair<Vec2, Float> {
        var bestDist = Float.MAX_VALUE
        var bestPt = Vec2(0f, 0f)
        var bestYaw = 0f
        for (i in roads.indices) {
            val r = roads[i]
            val t = (((x - r.ax) * r.dirX + (z - r.az) * r.dirZ) / r.length).coerceIn(0f, 1f)
            val px = r.ax + r.dx * t
            val pz = r.az + r.dz * t
            val d = hypot(x - px, z - pz)
            if (d < bestDist) {
                bestDist = d
                bestPt = Vec2(px, pz)
                bestYaw = r.yawRad
            }
        }
        return bestPt to bestYaw
    }

    fun getTrafficLightColor(node: TrafficLightNode, worldTimeSec: Float): Int {
        // 0 = GREEN, 1 = YELLOW, 2 = RED
        val cycle = (worldTimeSec + node.phaseOffset) % 16f
        return when {
            cycle < 7.5f -> 0
            cycle < 9.5f -> 1
            else -> 2
        }
    }

    fun computeGpsRoute(from: Vec2, to: Vec2): List<Vec2> {
        val dist = hypot(to.x - from.x, to.z - from.z)
        if (dist < 140f) return listOf(from, to)
        val nearestStart = nearestRoadPoint(from.x, from.z).first
        val nearestEnd = nearestRoadPoint(to.x, to.z).first
        val mid1 = Vec2(
            lerp(nearestStart.x, nearestEnd.x, 0.33f),
            lerp(nearestStart.z, nearestEnd.z, 0.33f),
        )
        val mid2 = Vec2(
            lerp(nearestStart.x, nearestEnd.x, 0.66f),
            lerp(nearestStart.z, nearestEnd.z, 0.66f),
        )
        val snapMid1 = nearestRoadPoint(mid1.x, mid1.z).first
        val snapMid2 = nearestRoadPoint(mid2.x, mid2.z).first
        return listOf(from, nearestStart, snapMid1, snapMid2, nearestEnd, to)
    }

    fun isInsideRoadOrMargin(x: Float, z: Float, margin: Float): Boolean {
        for (i in roads.indices) {
            val r = roads[i]
            val minX = min(r.ax, r.bx) - r.halfWidth - margin
            val maxX = max(r.ax, r.bx) + r.halfWidth + margin
            if (x < minX || x > maxX) continue
            val minZ = min(r.az, r.bz) - r.halfWidth - margin
            val maxZ = max(r.az, r.bz) + r.halfWidth + margin
            if (z < minZ || z > maxZ) continue
            val t = (((x - r.ax) * r.dirX + (z - r.az) * r.dirZ) / r.length).coerceIn(0f, 1f)
            val px = r.ax + r.dx * t
            val pz = r.az + r.dz * t
            if (hypot(x - px, z - pz) < r.halfWidth + margin) return true
        }
        return false
    }

    fun checkBuildingCollision(x: Float, z: Float, carRadius: Float): Pair<Float, Float>? {
        val sx = floor(x / SECTOR_SIZE).toInt()
        val sz = floor(z / SECTOR_SIZE).toInt()
        for (dx in -1..1) {
            for (dz in -1..1) {
                val sec = getSector(sx + dx, sz + dz)
                for (b in sec.buildings) {
                    val closestX = x.coerceIn(b.x - b.halfW, b.x + b.halfW)
                    val closestZ = z.coerceIn(b.z - b.halfD, b.z + b.halfD)
                    val ox = x - closestX
                    val oz = z - closestZ
                    val distSq = ox * ox + oz * oz
                    if (distSq < carRadius * carRadius) {
                        val d = sqrt(distSq.coerceAtLeast(0.0001f))
                        val push = carRadius - d + 0.08f
                        return (ox / d * push) to (oz / d * push)
                    }
                }
            }
        }
        return null
    }

    private fun buildRoadNetwork(): List<RoadSegment> {
        val list = mutableListOf<RoadSegment>()
        var id = 1
        fun add(
            ax: Float, az: Float, bx: Float, bz: Float,
            hw: Float = 10.5f, highway: Boolean = false,
            bridge: Boolean = false, tunnel: Boolean = false,
            circuit: Boolean = false, dirt: Boolean = false,
            lanes: Int = 2,
        ) {
            list.add(RoadSegment(id++, ax, az, bx, bz, hw, highway, bridge, tunnel, circuit, dirt, lanes))
        }

        // 1. Neo-Metro Downtown Grid (-840..840, spacing 420m)
        val grid = listOf(-840f, -420f, 0f, 420f, 840f)
        for (g in grid) {
            val isMain = g == 0f || abs(g) == 840f
            val hw = if (isMain) 12.5f else 9.5f
            val lanes = if (isMain) 4 else 2
            add(-840f, g, 840f, g, hw, highway = abs(g) == 840f, lanes = lanes)
            add(g, -840f, g, 840f, hw, highway = abs(g) == 840f, lanes = lanes)
        }

        // 2. Massive Outer Ring Highway (~256 km² exploration perimeter)
        val ringPts = listOf(
            Vec2(-5200f, -4400f), Vec2(0f, -4800f), Vec2(5000f, -4100f),
            Vec2(5800f, 0f), Vec2(5200f, 2100f), Vec2(2200f, 1900f),
            Vec2(-200f, 1960f), Vec2(-2200f, 1960f), Vec2(-4800f, 1400f),
            Vec2(-5600f, -1600f),
        )
        for (i in ringPts.indices) {
            val a = ringPts[i]
            val b = ringPts[(i + 1) % ringPts.size]
            val isBridgeSeg = i == 6
            add(a.x, a.z, b.x, b.z, 13.5f, highway = true, bridge = isBridgeSeg, lanes = 4)
        }

        // 3. Connectors from Downtown to all Biomes
        add(0f, -840f, -450f, -1500f, 11f, highway = true, lanes = 2)      // North to Touge
        add(0f, 840f, -200f, 1960f, 12f, highway = true, lanes = 4)        // South to Coast/Bridge
        add(-840f, 0f, -2400f, 1400f, 11f, highway = true, lanes = 2)      // West to Marina
        add(-2400f, 1400f, -1900f, 1850f, 11.5f, highway = true, lanes = 2)
        add(-1900f, 1850f, -1200f, 2000f, 12f, highway = true, bridge = true, lanes = 4)
        add(-1200f, 2000f, -400f, 1950f, 12f, highway = true, bridge = true, lanes = 4)
        add(-400f, 1950f, 400f, 1850f, 12f, highway = true, lanes = 4)
        add(400f, 1850f, 1200f, 1800f, 12f, highway = true, lanes = 4)
        add(1200f, 1800f, 2200f, 1600f, 12f, highway = true, lanes = 4)

        // East to Forest & Industrial
        add(840f, -420f, 1150f, -450f, 10.5f)
        add(840f, 420f, 1980f, 1180f, 11.5f, highway = true)
        add(840f, -840f, 2150f, -1100f, 10f)

        // 4. Alpine Mountain Touge Switchbacks + Granite Pass Tunnel
        val touge = listOf(
            Vec2(-450f, -1500f), Vec2(-150f, -1850f), Vec2(260f, -2100f),
            Vec2(-80f, -2450f), Vec2(420f, -2750f), Vec2(850f, -2900f),
            Vec2(1400f, -2550f), Vec2(1650f, -1950f), Vec2(2150f, -1100f),
        )
        for (i in 0 until touge.lastIndex) {
            val a = touge[i]
            val b = touge[i + 1]
            add(a.x, a.z, b.x, b.z, 9.5f, tunnel = (i == 2))
        }
        // Scenic Granite Tunnel west route
        add(-450f, -1500f, -600f, -2100f, 10f, tunnel = true)
        add(-600f, -2100f, -1500f, -2600f, 10f)
        add(-1500f, -2600f, -2900f, -1800f, 10f)
        add(-2900f, -1800f, -2400f, 1400f, 10.5f)

        // 5. Redwood Forest & Village Loop
        val forest = listOf(
            Vec2(1150f, -450f), Vec2(1650f, -800f), Vec2(2150f, -1100f),
            Vec2(2550f, -720f), Vec2(2380f, -150f), Vec2(1800f, 120f),
            Vec2(1150f, -450f),
        )
        for (i in 0 until forest.lastIndex) {
            add(forest[i].x, forest[i].z, forest[i + 1].x, forest[i + 1].z, 9.2f)
        }
        add(2150f, -1100f, 2400f, -1550f, 8.5f)
        add(2400f, -1550f, 3800f, -1600f, 9f)
        add(3800f, -1600f, 5000f, -4100f, 10f, highway = true)

        // 6. Apex FIA-Style Racing Circuit Loop
        val circuit = listOf(
            Vec2(2200f, 1600f), Vec2(2800f, 1600f), Vec2(3150f, 1320f),
            Vec2(3150f, 920f), Vec2(2760f, 700f), Vec2(2280f, 820f),
            Vec2(1980f, 1180f), Vec2(2020f, 1460f), Vec2(2200f, 1600f),
        )
        for (i in 0 until circuit.lastIndex) {
            add(circuit[i].x, circuit[i].z, circuit[i + 1].x, circuit[i + 1].z, 13f, circuit = true, lanes = 4)
        }

        // 7. Hidden Dirt Shortcuts & Coastal Scenic Spur
        add(260f, -2100f, 720f, -1520f, 7.5f, dirt = true)
        add(720f, -1520f, 1150f, -450f, 7.5f, dirt = true)
        add(-2400f, 1400f, -3400f, 2300f, 8.5f, dirt = true)
        add(-3400f, 2300f, -2200f, 2120f, 8f, dirt = true)
        add(-2200f, 2120f, -1200f, 2000f, 8f, dirt = true)

        // Extra radial highway spokes for seamless 256 km² exploration
        add(0f, -4800f, 850f, -2900f, 10.5f, highway = true)
        add(3150f, 920f, 5800f, 0f, 10.5f, highway = true)
        add(-2400f, 1400f, -4800f, 1400f, 10.5f, highway = true)

        return list
    }

    private fun buildTrafficLights(): List<TrafficLightNode> {
        val nodes = mutableListOf<TrafficLightNode>()
        var id = 1
        val coords = listOf(-420f, 0f, 420f)
        for (x in coords) {
            for (z in coords) {
                nodes.add(TrafficLightNode(id++, x, z, (id * 3.7f) % 16f))
            }
        }
        return nodes
    }

    private fun hash(a: Int, b: Int, c: Int): Int {
        var h = a * 374761393 + b * 668265263 + c * 2147483647
        h = (h xor (h shr 13)) * 1274126177
        return h xor (h shr 16)
    }

    private fun hashFloat(a: Int, b: Int, c: Int): Float =
        ((hash(a, b, c) and 0x7fffffff) / 2147483647.0f)

    private fun generateSector(sx: Int, sz: Int): SectorData {
        val buildings = mutableListOf<BuildingBox>()
        val trees = mutableListOf<TreeProp>()
        val lamps = mutableListOf<Vec2>()

        val minX = sx * SECTOR_SIZE
        val minZ = sz * SECTOR_SIZE
        val centerX = minX + SECTOR_SIZE * 0.5f
        val centerZ = minZ + SECTOR_SIZE * 0.5f
        val biome = biomeAt(centerX, centerZ)

        // Buildings & skyscrapers
        when (biome) {
            Biome.DOWNTOWN -> {
                val cell = 64f
                for (ix in 0..5) {
                    for (iz in 0..5) {
                        val bx = minX + ix * cell + 32f
                        val bz = minZ + iz * cell + 32f
                        if (isInsideRoadOrMargin(bx, bz, 26f)) continue
                        if (hashFloat(sx * 10 + ix, sz * 10 + iz, 1) < 0.20f) continue
                        val h = 24f + hashFloat(sx * 10 + ix, sz * 10 + iz, 2) * 92f *
                            (1.25f - (hypot(bx, bz) / 1400f).coerceIn(0f, 0.7f))
                        val w = 13f + hashFloat(sx + ix, sz + iz, 3) * 11f
                        val d = 13f + hashFloat(sx + iz, sz + ix, 4) * 11f
                        val tint = hashFloat(ix, iz, sx + sz)
                        val accent = when {
                            tint < 0.35f -> 0x00E5FF
                            tint < 0.70f -> 0xFF8C24
                            else -> 0xDCE6FF
                        }
                        buildings.add(
                            BuildingBox(
                                bx, bz, w, d, h, 0f,
                                r = 0.14f + tint * 0.08f,
                                g = 0.17f + tint * 0.09f,
                                b = 0.24f + tint * 0.11f,
                                hasWindows = true,
                                accentHex = accent,
                            )
                        )
                    }
                }
            }
            Biome.INDUSTRIAL -> {
                for (i in 0..4) {
                    val bx = minX + 45f + hashFloat(sx, sz, i * 11) * (SECTOR_SIZE - 90f)
                    val bz = minZ + 45f + hashFloat(sz, sx, i * 13) * (SECTOR_SIZE - 90f)
                    if (isInsideRoadOrMargin(bx, bz, 24f)) continue
                    if (hypot(bx - 2550f, bz - 1180f) < 620f) continue
                    buildings.add(
                        BuildingBox(
                            bx, bz, 18f + hashFloat(sx, i, sz) * 14f, 12f + hashFloat(sz, i, sx) * 10f,
                            11f + hashFloat(i, sx, sz) * 12f, getGroundHeight(bx, bz),
                            0.32f, 0.35f, 0.39f, false, 0xFF6B00,
                        )
                    )
                }
            }
            Biome.COUNTRYSIDE, Biome.FOREST -> {
                // Occasional village cottage
                if (hashFloat(sx, sz, 77) > 0.55f) {
                    val bx = centerX + (hashFloat(sx, sz, 78) - 0.5f) * 140f
                    val bz = centerZ + (hashFloat(sx, sz, 79) - 0.5f) * 140f
                    if (!isInsideRoadOrMargin(bx, bz, 22f)) {
                        buildings.add(
                            BuildingBox(
                                bx, bz, 8f, 6.5f, 6.5f, getGroundHeight(bx, bz),
                                0.72f, 0.68f, 0.60f, true, 0xFFD27D,
                            )
                        )
                    }
                }
            }
            else -> Unit
        }

        // Vegetation
        val treeCount = when (biome) {
            Biome.FOREST -> 16
            Biome.MOUNTAIN -> 10
            Biome.BEACH, Biome.COAST -> 9
            Biome.COUNTRYSIDE -> 6
            Biome.DOWNTOWN -> 3
            else -> 0
        }
        for (i in 0 until treeCount) {
            val tx = minX + hashFloat(sx, sz, 200 + i * 3) * SECTOR_SIZE
            val tz = minZ + hashFloat(sx, sz, 201 + i * 3) * SECTOR_SIZE
            val ty = getGroundHeight(tx, tz)
            if (ty < OCEAN_LEVEL + 0.6f) continue
            if (isInsideRoadOrMargin(tx, tz, 11f)) continue
            trees.add(
                TreeProp(
                    x = tx, z = tz, baseY = ty,
                    scale = 0.75f + hashFloat(sx, i, sz) * 0.85f,
                    isPalm = (biome == Biome.BEACH || biome == Biome.COAST),
                )
            )
        }

        // Streetlights along road segments touching this sector
        for (r in roads) {
            if (r.isDirtShortcut) continue
            val segMinX = min(r.ax, r.bx) - 20f
            val segMaxX = max(r.ax, r.bx) + 20f
            val segMinZ = min(r.az, r.bz) - 20f
            val segMaxZ = max(r.az, r.bz) + 20f
            if (segMaxX < minX || segMinX > minX + SECTOR_SIZE || segMaxZ < minZ || segMinZ > minZ + SECTOR_SIZE) continue
            val spacing = if (biome == Biome.DOWNTOWN || r.isBridge || r.isCircuit) 58f else 92f
            val count = (r.length / spacing).toInt().coerceAtMost(24)
            for (k in 0..count) {
                val t = if (count == 0) 0.5f else k.toFloat() / count
                val rx = r.ax + r.dx * t
                val rz = r.az + r.dz * t
                if (rx !in minX..(minX + SECTOR_SIZE) || rz !in minZ..(minZ + SECTOR_SIZE)) continue
                val side = if (k % 2 == 0) 1f else -1f
                lamps.add(Vec2(rx + r.normalX * (r.halfWidth + 2.2f) * side, rz + r.normalZ * (r.halfWidth + 2.2f) * side))
            }
        }

        return SectorData(sx, sz, buildings, trees, lamps)
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
