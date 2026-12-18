package com.example.graphics

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import com.example.data.BodyKitStyle
import com.example.data.CameraMode
import com.example.data.CarBodyType
import com.example.data.CarSpec
import com.example.data.GameCatalog
import com.example.data.OwnedCarState
import com.example.data.RacePhase
import com.example.data.RimStyle
import com.example.data.SpoilerStyle
import com.example.data.WeatherType
import com.example.engine.GameEngine
import com.example.world.Biome
import com.example.world.OpenWorldMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

class StreetLegendsRenderer(
    private val engine: GameEngine,
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var boxMesh: GlMesh
    private lateinit var centeredBoxMesh: GlMesh
    private lateinit var quadMesh: GlMesh
    private lateinit var discMesh: GlMesh
    private lateinit var pineMesh: GlMesh
    private lateinit var palmMesh: GlMesh
    private lateinit var archMesh: GlMesh
    private lateinit var pedMesh: GlMesh
    private lateinit var wheelMeshes: Array<GlMesh>

    // Cached dynamic player car meshes
    private var cachedCarKey: String = ""
    private lateinit var playerBodyMesh: GlMesh
    private lateinit var playerGlassMesh: GlMesh
    private val npcBodyMeshes = HashMap<CarBodyType, GlMesh>()
    private val npcGlassMeshes = HashMap<CarBodyType, GlMesh>()

    // Reusable matrices
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    // Smooth camera state
    private var camX = 0f
    private var camY = 5f
    private var camZ = 70f
    private var camLookX = 0f
    private var camLookY = 1f
    private var camLookZ = 55f
    private var lastFrameNanos = 0L
    private var screenWidth = 1280
    private var screenHeight = 720
    private var currentFov = 60f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        shader = ShaderProgram(ShaderProgram.VERTEX_SHADER, ShaderProgram.FRAGMENT_SHADER)
        boxMesh = PrimitiveMeshes.unitBox()
        centeredBoxMesh = PrimitiveMeshes.centeredBox()
        quadMesh = PrimitiveMeshes.flatQuad()
        discMesh = PrimitiveMeshes.disc(32)
        pineMesh = PrimitiveMeshes.pineTree()
        palmMesh = PrimitiveMeshes.palmTree()
        archMesh = PrimitiveMeshes.raceArch()
        pedMesh = PrimitiveMeshes.pedestrian()
        wheelMeshes = Array(4) { PrimitiveMeshes.wheelMesh(it) }

        for (type in CarBodyType.entries) {
            npcBodyMeshes[type] = PrimitiveMeshes.carBodyMesh(
                type, 4.5f, 1.9f, 1.32f, BodyKitStyle.STOCK, SpoilerStyle.DUCKTAIL
            )
            npcGlassMeshes[type] = PrimitiveMeshes.carGlassAndTrim(4.5f, 1.9f, 1.32f, type)
        }
        ensurePlayerMesh()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenWidth = width.coerceAtLeast(1)
        screenHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, screenWidth, screenHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        // FPS limiter support for 30 FPS battery/mid-range mode
        val targetFps = if (engine.settings.performanceMode) 30 else engine.settings.fpsLimit
        if (targetFps <= 30 && dt < 0.029f) {
            try {
                Thread.sleep(((0.032f - dt) * 1000f).toLong().coerceAtLeast(1L))
            } catch (_: InterruptedException) {
            }
        }

        engine.step(dt)
        ensurePlayerMesh()

        if (engine.isGarageMode) {
            renderGarageScene()
        } else {
            renderOpenWorldScene(dt)
        }
    }

    private fun ensurePlayerMesh() {
        val spec = engine.activeCarSpec
        val owned = engine.activeOwnedState
        val key = "${spec.id}_${owned.bodyKitStyle.name}_${owned.spoilerStyle.name}"
        if (key != cachedCarKey) {
            cachedCarKey = key
            playerBodyMesh = PrimitiveMeshes.carBodyMesh(
                spec.bodyType, spec.length, spec.width, spec.height, owned.bodyKitStyle, owned.spoilerStyle
            )
            playerGlassMesh = PrimitiveMeshes.carGlassAndTrim(spec.length, spec.width, spec.height, spec.bodyType)
        }
    }

    private fun renderGarageScene() {
        GLES20.glClearColor(0.035f, 0.048f, 0.075f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        shader.use()

        val aspect = screenWidth.toFloat() / screenHeight.toFloat()
        GlMath.perspective(proj, 46f, aspect, 0.25f, 120f)

        val yawRad = engine.garageOrbitYawDeg * (PI.toFloat() / 180f)
        val pitchRad = engine.garageOrbitPitchDeg.coerceIn(5f, 40f) * (PI.toFloat() / 180f)
        val dist = engine.garageOrbitDist.coerceIn(3.8f, 9.5f)
        val eyeX = sin(yawRad) * cos(pitchRad) * dist
        val eyeY = 0.85f + sin(pitchRad) * dist
        val eyeZ = cos(yawRad) * cos(pitchRad) * dist

        GlMath.lookAt(view, eyeX, eyeY, eyeZ, 0f, 0.65f, 0f)
        GlMath.multiply(vp, proj, view)

        // Moody studio lighting
        setLighting(
            lightX = 0.45f, lightY = 0.9f, lightZ = 0.35f,
            lr = 1.0f, lg = 0.95f, lb = 0.88f,
            sr = 0.30f, sg = 0.36f, sb = 0.48f,
            gr = 0.10f, gg = 0.11f, gb = 0.14f,
            fogR = 0.035f, fogG = 0.048f, fogB = 0.075f,
            fogDensity = 0.015f,
            camX = eyeX, camY = eyeY, camZ = eyeZ,
        )

        // Studio glossy epoxy floor
        drawMeshTransformed(quadMesh, 0f, -0.02f, 0f, 0f, 0f, 0f, 48f, 1f, 48f, 0.09f, 0.11f, 0.15f, spec = 0.65f, shininess = 48f)
        // Metallic turntable platform + glowing amber ring
        drawMeshTransformed(discMesh, 0f, 0.0f, 0f, 0f, 0f, 0f, 6.2f, 1f, 6.2f, 0.14f, 0.16f, 0.21f, spec = 0.85f, shininess = 64f)
        drawMeshTransformed(discMesh, 0f, -0.008f, 0f, 0f, 0f, 0f, 6.55f, 1f, 6.55f, 1.0f, 0.42f, 0.0f, emissive = 1.2f)

        // Garage architectural walls & pillars
        drawMeshTransformed(boxMesh, 0f, 0f, -11f, 0f, 0f, 0f, 28f, 7.5f, 0.6f, 0.08f, 0.10f, 0.14f)
        drawMeshTransformed(boxMesh, -13f, 0f, 0f, 0f, 0f, 0f, 0.6f, 7.5f, 24f, 0.07f, 0.09f, 0.13f)
        drawMeshTransformed(boxMesh, 13f, 0f, 0f, 0f, 0f, 0f, 0.6f, 7.5f, 24f, 0.07f, 0.09f, 0.13f)
        // Overhead geometric LED light bars
        drawMeshTransformed(centeredBoxMesh, 0f, 5.2f, 0f, 0f, 0f, 0f, 5.2f, 0.08f, 0.22f, 0.96f, 0.98f, 1.0f, emissive = 1.5f)
        drawMeshTransformed(centeredBoxMesh, 0f, 5.2f, 2.2f, 0f, 0f, 0f, 4.4f, 0.08f, 0.18f, 1.0f, 0.56f, 0.14f, emissive = 1.4f)
        drawMeshTransformed(centeredBoxMesh, 0f, 5.2f, -2.2f, 0f, 0f, 0f, 4.4f, 0.08f, 0.18f, 0.0f, 0.88f, 1.0f, emissive = 1.3f)

        // Render customized player car on turntable
        val spec = engine.activeCarSpec
        val owned = engine.activeOwnedState
        val paint = GameCatalog.paints.getOrElse(owned.paintIndex) { GameCatalog.paints.first() }
        val r = ((paint.hex shr 16) and 0xFF) / 255f
        val g = ((paint.hex shr 8) and 0xFF) / 255f
        val b = (paint.hex and 0xFF) / 255f
        drawPlayerCar(
            x = 0f, y = 0.02f, z = 0f, yaw = 0f, pitchDeg = 0f, rollDeg = 0f,
            spec = spec, owned = owned, r = r, g = g, b = b, metallic = paint.metallic,
            headlights = true, braking = false, showShadow = true,
        )
    }

    private fun renderOpenWorldScene(dt: Float) {
        val h = engine.timeOfDayHours
        val weather = engine.activeWeather
        val lighting = computeSkyAndLighting(h, weather)

        GLES20.glClearColor(lighting.skyR, lighting.skyG, lighting.skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        shader.use()

        val p = engine.player
        val spec = engine.activeCarSpec
        val owned = engine.activeOwnedState
        val speedNorm = (p.speedKmh / 320f).coerceIn(0f, 1f)
        val targetFov = 58f + speedNorm * (if (p.nitroActive) 18f else 11f)
        currentFov += (targetFov - currentFov) * (dt * 6f).coerceAtMost(1f)

        val aspect = screenWidth.toFloat() / screenHeight.toFloat()
        val drawDist = if (engine.settings.performanceMode) 240f else engine.settings.graphicsPreset.drawDistance
        GlMath.perspective(proj, currentFov, aspect, 0.3f, drawDist + 140f)

        // Update camera based on active CameraMode
        val fwdX = sin(p.yaw)
        val fwdZ = cos(p.yaw)
        val rightX = cos(p.yaw)
        val rightZ = -sin(p.yaw)

        val mode = if (engine.racePhase == RacePhase.REPLAY) CameraMode.CINEMATIC else engine.cameraMode
        when (mode) {
            CameraMode.CHASE -> {
                val chaseDist = 7.4f + speedNorm * 1.4f
                val tEyeX = p.x - fwdX * chaseDist
                val tEyeY = p.y + 2.85f + speedNorm * 0.35f
                val tEyeZ = p.z - fwdZ * chaseDist
                val tLookX = p.x + fwdX * 9f
                val tLookY = p.y + 1.15f
                val tLookZ = p.z + fwdZ * 9f
                val smooth = (dt * (7f + engine.settings.cameraSensitivity * 8f)).coerceAtMost(1f)
                camX += (tEyeX - camX) * smooth
                camY += (tEyeY - camY) * smooth
                camZ += (tEyeZ - camZ) * smooth
                camLookX += (tLookX - camLookX) * smooth
                camLookY += (tLookY - camLookY) * smooth
                camLookZ += (tLookZ - camLookZ) * smooth
                if (hypot(camX - tEyeX, camZ - tEyeZ) > 30f) {
                    camX = tEyeX; camY = tEyeY; camZ = tEyeZ
                    camLookX = tLookX; camLookY = tLookY; camLookZ = tLookZ
                }
            }
            CameraMode.COCKPIT -> {
                camX = p.x - rightX * 0.34f + fwdX * 0.12f
                camY = p.y + spec.height * 0.78f + p.suspensionBounce
                camZ = p.z - rightZ * 0.34f + fwdZ * 0.12f
                camLookX = camX + fwdX * 30f + rightX * (p.steerVisual * 2.5f)
                camLookY = camY - 0.15f
                camLookZ = camZ + fwdZ * 30f + rightZ * (p.steerVisual * 2.5f)
            }
            CameraMode.CINEMATIC -> {
                val orbit = engine.worldTimeSec * 0.42f
                val rad = 9.5f
                camX = p.x + sin(orbit) * rad
                camY = p.y + 3.2f + sin(orbit * 0.6f) * 1.1f
                camZ = p.z + cos(orbit) * rad
                camLookX = p.x; camLookY = p.y + 0.9f; camLookZ = p.z
            }
        }

        GlMath.lookAt(view, camX, camY, camZ, camLookX, camLookY, camLookZ)
        GlMath.multiply(vp, proj, view)

        setLighting(
            lightX = lighting.sunX, lightY = lighting.sunY, lightZ = lighting.sunZ,
            lr = lighting.sunR, lg = lighting.sunG, lb = lighting.sunB,
            sr = lighting.ambSkyR, sg = lighting.ambSkyG, sb = lighting.ambSkyB,
            gr = lighting.ambGndR, gg = lighting.ambGndG, gb = lighting.ambGndB,
            fogR = lighting.fogR, fogG = lighting.fogG, fogB = lighting.fogB,
            fogDensity = lighting.fogDensity,
            camX = camX, camY = camY, camZ = camZ,
        )

        // Sun or Moon glowing disc in sky
        val sunDist = drawDist * 0.92f
        val isNight = lighting.isNight
        drawMeshTransformed(
            discMesh,
            camX + lighting.sunX * sunDist,
            camY + lighting.sunY.coerceAtLeast(0.08f) * sunDist,
            camZ + lighting.sunZ * sunDist,
            90f, 0f, 0f,
            if (isNight) 22f else 36f, 1f, if (isNight) 22f else 36f,
            if (isNight) 0.85f else 1.0f,
            if (isNight) 0.90f else 0.92f,
            if (isNight) 1.0f else 0.68f,
            emissive = 1.6f,
        )

        // Dynamic ground biome patch beneath player (follows seamlessly across all 256 km²)
        val biome = OpenWorldMap.biomeAt(p.x, p.z)
        val (gR, gG, gB) = when (biome) {
            Biome.DOWNTOWN, Biome.INDUSTRIAL, Biome.CIRCUIT -> Triple(0.16f, 0.18f, 0.21f)
            Biome.BEACH -> Triple(0.76f, 0.68f, 0.48f)
            Biome.MOUNTAIN -> Triple(0.28f, 0.31f, 0.34f)
            Biome.FOREST, Biome.COUNTRYSIDE -> Triple(0.16f, 0.34f, 0.18f)
            Biome.COAST -> Triple(0.22f, 0.40f, 0.24f)
            Biome.OCEAN -> Triple(0.08f, 0.28f, 0.44f)
        }
        val wetSpec = if (weather == WeatherType.RAIN) 0.52f else 0.06f
        val tileBase = 240f
        val snapX = floor(p.x / tileBase) * tileBase
        val snapZ = floor(p.z / tileBase) * tileBase
        for (gx in -2..2) {
            for (gz in -2..2) {
                val tx = snapX + gx * tileBase
                val tz = snapZ + gz * tileBase
                val ty = OpenWorldMap.getGroundHeight(tx, tz) - 0.14f
                drawMeshTransformed(
                    quadMesh, tx, ty, tz, 0f, 0f, 0f, tileBase + 2f, 1f, tileBase + 2f,
                    gR, gG, gB, spec = wetSpec, shininess = 28f,
                )
            }
        }

        // Emerald Bay ocean water plane south of coastline
        if (p.z > 1200f) {
            val shimmer = 0.04f * sin(engine.worldTimeSec * 1.6f)
            drawMeshTransformed(
                quadMesh, p.x, OpenWorldMap.OCEAN_LEVEL, 4200f, 0f, 0f, 0f, 9000f, 1f, 3800f,
                0.04f + shimmer, 0.32f + shimmer, 0.52f, spec = 0.85f, shininess = 64f, alpha = 0.92f,
            )
        }

        // Render nearby Road Network segments (lanes, curbs, bridge rails, tunnel arches)
        for (r in OpenWorldMap.roads) {
            val midX = (r.ax + r.bx) * 0.5f
            val midZ = (r.az + r.bz) * 0.5f
            val approxDist = hypot(midX - p.x, midZ - p.z)
            if (approxDist > drawDist + r.length * 0.52f) continue

            val ry = OpenWorldMap.getGroundHeight(midX, midZ) + 0.03f
            val yawDeg = r.yawRad * (180f / PI.toFloat())
            val (rr, rg, rb) = if (r.isDirtShortcut) {
                Triple(0.42f, 0.33f, 0.22f)
            } else {
                Triple(0.11f, 0.12f, 0.14f)
            }
            // Main asphalt deck
            drawMeshTransformed(
                quadMesh, midX, ry, midZ, 0f, yawDeg, 0f, r.halfWidth * 2f, 1f, r.length + 14f,
                rr, rg, rb, spec = if (weather == WeatherType.RAIN) 0.72f else 0.18f, shininess = 40f,
            )

            // Center dashed divider line
            if (!r.isDirtShortcut) {
                val dashCount = (r.length / 18f).toInt().coerceAtMost(40)
                val step = 1f / dashCount.coerceAtLeast(1)
                for (d in 0 until dashCount) {
                    val t = (d + 0.5f) * step
                    val dx = r.ax + r.dx * t
                    val dz = r.az + r.dz * t
                    if (hypot(dx - p.x, dz - p.z) > drawDist * 0.72f) continue
                    val dy = OpenWorldMap.getGroundHeight(dx, dz) + 0.055f
                    drawMeshTransformed(
                        quadMesh, dx, dy, dz, 0f, yawDeg, 0f, 0.36f, 1f, 7.2f,
                        if (r.isHighway) 0.96f else 0.92f,
                        if (r.isHighway) 0.78f else 0.92f,
                        if (r.isHighway) 0.16f else 0.95f,
                        emissive = if (isNight) 0.22f else 0f,
                    )
                }
            }

            // Red/White FIA curbs on Apex Racing Circuit
            if (r.isCircuit) {
                val curbCount = (r.length / 14f).toInt().coerceAtMost(42)
                for (c in 0 until curbCount) {
                    val t = (c + 0.5f) / curbCount
                    val cx = r.ax + r.dx * t
                    val cz = r.az + r.dz * t
                    if (hypot(cx - p.x, cz - p.z) > drawDist * 0.72f) continue
                    val isRed = c % 2 == 0
                    for (side in listOf(-1f, 1f)) {
                        drawMeshTransformed(
                            quadMesh,
                            cx + r.normalX * (r.halfWidth - 0.5f) * side,
                            ry + 0.06f,
                            cz + r.normalZ * (r.halfWidth - 0.5f) * side,
                            0f, yawDeg, 0f, 1.4f, 1f, 12f,
                            if (isRed) 0.92f else 0.96f,
                            if (isRed) 0.14f else 0.96f,
                            if (isRed) 0.16f else 0.96f,
                        )
                    }
                }
            }

            // Bridge side guardrails & suspension pylons
            if (r.isBridge) {
                for (side in listOf(-1f, 1f)) {
                    drawMeshTransformed(
                        boxMesh,
                        midX + r.normalX * (r.halfWidth + 0.6f) * side,
                        ry,
                        midZ + r.normalZ * (r.halfWidth + 0.6f) * side,
                        0f, yawDeg, 0f, 0.9f, 1.6f, r.length,
                        0.72f, 0.75f, 0.80f,
                    )
                }
                drawMeshTransformed(boxMesh, midX + r.normalX * (r.halfWidth + 1.5f), ry, midZ + r.normalZ * (r.halfWidth + 1.5f), 0f, yawDeg, 0f, 2.2f, 44f, 2.6f, 0.82f, 0.84f, 0.88f)
                drawMeshTransformed(boxMesh, midX - r.normalX * (r.halfWidth + 1.5f), ry, midZ - r.normalZ * (r.halfWidth + 1.5f), 0f, yawDeg, 0f, 2.2f, 44f, 2.6f, 0.82f, 0.84f, 0.88f)
            }

            // Mountain Tunnel roof arches
            if (r.isTunnel) {
                val arches = 6
                for (a in 0 until arches) {
                    val t = (a + 0.5f) / arches
                    val ax = r.ax + r.dx * t
                    val az = r.az + r.dz * t
                    val ay = OpenWorldMap.getGroundHeight(ax, az)
                    drawMeshTransformed(archMesh, ax, ay, az, 0f, yawDeg, 0f, 1.15f, 1.0f, 3.2f, 0.25f, 0.26f, 0.29f)
                }
            }
        }

        // Streamed sectors around player (LOD-scaled by graphics preset!)
        val sxCenter = floor(p.x / OpenWorldMap.SECTOR_SIZE).toInt()
        val szCenter = floor(p.z / OpenWorldMap.SECTOR_SIZE).toInt()
        val sectorRadius = if (engine.settings.performanceMode || engine.settings.environmentDetail == 0) 1 else 2

        for (dx in -sectorRadius..sectorRadius) {
            for (dz in -sectorRadius..sectorRadius) {
                val sec = OpenWorldMap.getSector(sxCenter + dx, szCenter + dz)
                // Buildings / skyscrapers
                for (b in sec.buildings) {
                    if (hypot(b.x - p.x, b.z - p.z) > drawDist) continue
                    drawMeshTransformed(
                        boxMesh, b.x, b.baseY, b.z, 0f, 0f, 0f,
                        b.halfW * 2f, b.height, b.halfD * 2f,
                        b.r, b.g, b.b, spec = if (b.hasWindows) 0.45f else 0.1f, shininess = 32f,
                    )
                    if (b.hasWindows && (isNight || engine.settings.environmentDetail >= 1)) {
                        val ar = ((b.accentHex shr 16) and 0xFF) / 255f
                        val ag = ((b.accentHex shr 8) and 0xFF) / 255f
                        val ab = (b.accentHex and 0xFF) / 255f
                        val glow = if (isNight) 1.35f else 0.25f
                        // Glowing rooftop crown & vertical window accent strip
                        drawMeshTransformed(
                            boxMesh, b.x, b.baseY + b.height - 1.2f, b.z, 0f, 0f, 0f,
                            b.halfW * 2.04f, 1.4f, b.halfD * 2.04f,
                            ar, ag, ab, emissive = glow,
                        )
                    }
                }

                // Vegetation trees (LOD culling on lower detail presets)
                val treeStep = if (engine.settings.environmentDetail == 0) 2 else 1
                var ti = 0
                for (t in sec.trees) {
                    if (ti++ % treeStep != 0) continue
                    if (hypot(t.x - p.x, t.z - p.z) > drawDist * 0.85f) continue
                    drawMeshTransformed(
                        if (t.isPalm) palmMesh else pineMesh,
                        t.x, t.baseY, t.z, 0f, (t.x * 7f) % 360f, 0f,
                        t.scale, t.scale, t.scale, 1f, 1f, 1f, useVertexColor = 1f,
                    )
                }

                // Streetlights
                if (!engine.settings.performanceMode) {
                    for (lamp in sec.lamps) {
                        if (hypot(lamp.x - p.x, lamp.z - p.z) > drawDist * 0.55f) continue
                        val ly = OpenWorldMap.getGroundHeight(lamp.x, lamp.z)
                        drawMeshTransformed(boxMesh, lamp.x, ly, lamp.z, 0f, 0f, 0f, 0.24f, 7.6f, 0.24f, 0.28f, 0.30f, 0.34f)
                        drawMeshTransformed(
                            centeredBoxMesh, lamp.x, ly + 7.7f, lamp.z, 0f, 0f, 0f, 0.85f, 0.26f, 0.85f,
                            1.0f, 0.82f, 0.52f, emissive = if (isNight) 2.0f else 0.1f,
                        )
                    }
                }
            }
        }

        // Downtown traffic lights (live Green / Yellow / Red)
        for (tl in OpenWorldMap.trafficLights) {
            if (hypot(tl.x - p.x, tl.z - p.z) > drawDist * 0.7f) continue
            val col = OpenWorldMap.getTrafficLightColor(tl, engine.worldTimeSec)
            val (lr, lg, lb) = when (col) {
                0 -> Triple(0.05f, 0.95f, 0.42f)
                1 -> Triple(1.0f, 0.78f, 0.10f)
                else -> Triple(1.0f, 0.16f, 0.22f)
            }
            drawMeshTransformed(boxMesh, tl.x + 11f, 0f, tl.z + 11f, 0f, 0f, 0f, 0.4f, 6.2f, 0.4f, 0.22f, 0.24f, 0.28f)
            drawMeshTransformed(centeredBoxMesh, tl.x + 11f, 6.2f, tl.z + 11f, 0f, 0f, 0f, 0.95f, 1.8f, 0.95f, 0.10f, 0.10f, 0.12f)
            drawMeshTransformed(centeredBoxMesh, tl.x + 11f, 6.2f, tl.z + 11.45f, 0f, 0f, 0f, 0.6f, 0.6f, 0.2f, lr, lg, lb, emissive = 1.9f)
            drawMeshTransformed(centeredBoxMesh, tl.x + 11f, 6.2f, tl.z + 10.55f, 0f, 0f, 0f, 0.6f, 0.6f, 0.2f, lr, lg, lb, emissive = 1.9f)
        }

        // Tire skid marks on asphalt
        for (s in engine.skidMarks) {
            if (s.life <= 0f) continue
            drawMeshTransformed(
                quadMesh, s.x, s.y, s.z, 0f, s.yaw * (180f / PI.toFloat()), 0f,
                0.38f, 1f, 1.5f, 0.04f, 0.04f, 0.05f, alpha = (s.life / 14f).coerceIn(0f, 0.65f),
            )
        }

        // Active race checkpoints & glowing finish arch
        val ev = engine.activeEvent
        if (ev != null && (engine.racePhase == RacePhase.COUNTDOWN || engine.racePhase == RacePhase.RACING)) {
            val cps = ev.checkpoints
            for (i in cps.indices) {
                val cp = cps[i]
                val cy = OpenWorldMap.getGroundHeight(cp.x, cp.z)
                val isFinish = i == cps.lastIndex
                drawMeshTransformed(
                    archMesh, cp.x, cy, cp.z, 0f, ev.startYawRad * (180f / PI.toFloat()), 0f,
                    1f, 1f, 1f,
                    if (isFinish) 0.0f else 1.0f,
                    if (isFinish) 0.90f else 0.42f,
                    if (isFinish) 1.0f else 0.0f,
                    emissive = 1.1f,
                )
            }
        }

        // GPS Destination beacon pillar
        engine.gpsTarget?.let { tgt ->
            val ty = OpenWorldMap.getGroundHeight(tgt.x, tgt.z)
            drawMeshTransformed(
                boxMesh, tgt.x, ty, tgt.z, 0f, engine.worldTimeSec * 40f, 0f,
                1.6f, 68f, 1.6f, 0.0f, 0.90f, 1.0f, emissive = 1.6f, alpha = 0.42f,
            )
        }

        // NPC Traffic pool
        val headlightsOn = engine.isHeadlightsActive()
        for (v in engine.trafficAndAi.traffic) {
            if (hypot(v.x - p.x, v.z - p.z) > drawDist * 0.82f) continue
            drawSimpleCar(
                x = v.x, y = v.y, z = v.z, yaw = v.yaw,
                bodyType = if (v.isSuv) CarBodyType.SEDAN else CarBodyType.COUPE,
                r = v.colorR, g = v.colorG, b = v.colorB,
                headlights = headlightsOn, braking = v.braking,
            )
        }

        // Downtown pedestrians
        for (ped in engine.trafficAndAi.pedestrians) {
            if (hypot(ped.x - p.x, ped.z - p.z) > 150f) continue
            drawMeshTransformed(
                pedMesh, ped.x, ped.y + abs(sin(ped.walkPhase)) * 0.08f, ped.z,
                0f, ped.yaw * (180f / PI.toFloat()), 0f,
                1f, 1f, 1f, ped.shirtR, ped.shirtG, ped.shirtB, useVertexColor = 1f,
            )
        }

        // AI Race opponents
        for (ai in engine.trafficAndAi.aiRacers) {
            drawSimpleCar(
                x = ai.x, y = ai.y, z = ai.z, yaw = ai.yaw,
                bodyType = ai.bodyType, r = ai.colorR, g = ai.colorG, b = ai.colorB,
                headlights = headlightsOn, braking = false,
            )
        }

        // Player car (or cockpit interior dashboard in first-person view!)
        val paint = GameCatalog.paints.getOrElse(owned.paintIndex) { GameCatalog.paints.first() }
        val pr = ((paint.hex shr 16) and 0xFF) / 255f
        val pg = ((paint.hex shr 8) and 0xFF) / 255f
        val pb = (paint.hex and 0xFF) / 255f

        if (mode == CameraMode.COCKPIT) {
            drawCockpitInterior(p.x, p.y, p.z, p.yaw, spec, p.steerVisual, p.rpmFraction)
        } else {
            drawPlayerCar(
                x = p.x, y = p.y + p.suspensionBounce, z = p.z,
                yaw = p.yaw,
                pitchDeg = p.pitchRad * (180f / PI.toFloat()),
                rollDeg = p.rollRad * (180f / PI.toFloat()),
                spec = spec, owned = owned,
                r = pr, g = pg, b = pb, metallic = paint.metallic,
                headlights = headlightsOn, braking = p.braking,
                showShadow = engine.settings.shadowQuality > 0,
            )
        }

        // Tire smoke, nitro flames & collision sparks
        for (pt in engine.particles) {
            if (pt.life >= pt.maxLife) continue
            val t = 1f - (pt.life / pt.maxLife)
            when (pt.kind) {
                0 -> drawMeshTransformed(
                    centeredBoxMesh, pt.x, pt.y, pt.z, 0f, pt.life * 60f, 0f,
                    pt.size, pt.size * 0.72f, pt.size,
                    0.86f, 0.88f, 0.92f, emissive = 0.1f, alpha = t * 0.52f,
                )
                1 -> drawMeshTransformed(
                    centeredBoxMesh, pt.x, pt.y, pt.z, 0f, 0f, 0f,
                    pt.size, pt.size, pt.size * 2.2f,
                    0.05f, 0.82f, 1.0f, emissive = 2.4f, alpha = t * 0.92f,
                )
                else -> drawMeshTransformed(
                    centeredBoxMesh, pt.x, pt.y, pt.z, 0f, 0f, 0f,
                    pt.size, pt.size, pt.size,
                    1.0f, 0.72f, 0.12f, emissive = 2.5f, alpha = t,
                )
            }
        }

        // Weather rain streaks in front of camera
        if (weather == WeatherType.RAIN) {
            val rainDrops = if (engine.settings.performanceMode) 18 else 36
            for (i in 0 until rainDrops) {
                val seed = (i * 19.37f) + engine.worldTimeSec * 22f
                val rx = camX + ((sin(i * 4.1f) * 14f)) + fwdX * (8f + (i % 6) * 3f)
                val ry = camY + 5f - (seed % 11f)
                val rz = camZ + ((cos(i * 3.7f) * 14f)) + fwdZ * (8f + (i % 6) * 3f)
                drawMeshTransformed(
                    centeredBoxMesh, rx, ry, rz, 0f, 0f, 10f,
                    0.03f, 1.35f, 0.03f, 0.78f, 0.88f, 1.0f, emissive = 0.6f, alpha = 0.45f,
                )
            }
        }
    }

    private fun drawPlayerCar(
        x: Float, y: Float, z: Float,
        yaw: Float, pitchDeg: Float, rollDeg: Float,
        spec: CarSpec, owned: OwnedCarState,
        r: Float, g: Float, b: Float, metallic: Float,
        headlights: Boolean, braking: Boolean, showShadow: Boolean,
    ) {
        val yawDeg = yaw * (180f / PI.toFloat())
        val refStrength = if (engine.settings.reflectionQuality == 0) 0.15f else metallic

        // Soft ground contact shadow
        if (showShadow) {
            drawMeshTransformed(
                quadMesh, x, y + 0.035f, z, 0f, yawDeg, 0f,
                spec.width * 1.15f, 1f, spec.length * 1.08f,
                0.02f, 0.02f, 0.03f, alpha = 0.52f,
            )
        }

        // Main chassis
        GlMath.identity(model)
        GlMath.translate(model, x, y, z)
        GlMath.rotateY(model, yawDeg)
        GlMath.rotateX(model, pitchDeg)
        GlMath.rotateZ(model, rollDeg)
        drawWithModel(playerBodyMesh, r, g, b, spec = refStrength, shininess = 42f + metallic * 58f, useVertexColor = 1f)
        drawWithModel(playerGlassMesh, 1f, 1f, 1f, spec = 0.92f, shininess = 84f, useVertexColor = 1f)

        // Working headlights & taillights
        val lOffX = spec.width * 0.36f
        val hlZ = spec.length * 0.495f
        val tlZ = -spec.length * 0.495f
        val hlEmissive = if (headlights) 2.2f else 0.4f
        val tlEmissive = if (braking) 2.6f else if (headlights) 1.3f else 0.4f
        val baseM = FloatArray(16).also { GlMath.copy(it, model) }

        for (side in listOf(-1f, 1f)) {
            drawLocalBox(baseM, lOffX * side, 0.54f, hlZ, 0.36f, 0.13f, 0.08f, 0.92f, 0.97f, 1.0f, hlEmissive)
            drawLocalBox(baseM, lOffX * side, 0.56f, tlZ, 0.44f, 0.12f, 0.08f, 1.0f, 0.09f, 0.12f, tlEmissive)
            // Headlight ground illumination cone at night
            if (headlights && !engine.isGarageMode) {
                drawLocalQuad(baseM, lOffX * side, 0.08f, hlZ + 7.5f, 3.2f, 14f, 1.0f, 0.95f, 0.78f, emissive = 1.4f, alpha = 0.16f)
            }
        }

        // 4 Rotating + Steering wheels
        val wheelIdx = owned.rimStyle.ordinal.coerceIn(0, 3)
        val wMesh = wheelMeshes[wheelIdx]
        val wX = spec.width * 0.47f
        val wZ = spec.wheelbase * 0.5f
        val spinDeg = engine.player.wheelSpin * (180f / PI.toFloat())
        val steerDeg = engine.player.steerVisual * 26f
        val wheelCoords = arrayOf(
            floatArrayOf(-wX, 0.36f, wZ, 1f),
            floatArrayOf(wX, 0.36f, wZ, 1f),
            floatArrayOf(-wX, 0.36f, -wZ, 0f),
            floatArrayOf(wX, 0.36f, -wZ, 0f),
        )
        for (wc in wheelCoords) {
            GlMath.copy(model, baseM)
            GlMath.translate(model, wc[0], wc[1], wc[2])
            if (wc[3] > 0.5f) GlMath.rotateY(model, steerDeg)
            GlMath.rotateX(model, spinDeg)
            drawWithModel(wMesh, 1f, 1f, 1f, spec = 0.6f, shininess = 48f, useVertexColor = 1f)
        }
    }

    private fun drawSimpleCar(
        x: Float, y: Float, z: Float, yaw: Float,
        bodyType: CarBodyType,
        r: Float, g: Float, b: Float,
        headlights: Boolean, braking: Boolean,
    ) {
        val yawDeg = yaw * (180f / PI.toFloat())
        val bMesh = npcBodyMeshes[bodyType] ?: return
        val gMesh = npcGlassMeshes[bodyType] ?: return

        GlMath.identity(model)
        GlMath.translate(model, x, y, z)
        GlMath.rotateY(model, yawDeg)
        val baseM = FloatArray(16).also { GlMath.copy(it, model) }
        drawWithModel(bMesh, r, g, b, spec = 0.65f, shininess = 48f, useVertexColor = 1f)
        drawWithModel(gMesh, 1f, 1f, 1f, spec = 0.85f, shininess = 72f, useVertexColor = 1f)

        val hlE = if (headlights) 2.0f else 0.25f
        val tlE = if (braking) 2.4f else if (headlights) 1.2f else 0.25f
        for (side in listOf(-0.68f, 0.68f)) {
            drawLocalBox(baseM, side, 0.54f, 2.26f, 0.34f, 0.12f, 0.08f, 0.96f, 0.98f, 1.0f, hlE)
            drawLocalBox(baseM, side, 0.56f, -2.26f, 0.38f, 0.11f, 0.08f, 1.0f, 0.08f, 0.12f, tlE)
        }
        val wm = wheelMeshes[0]
        for (sx in listOf(-0.88f, 0.88f)) {
            for (sz in listOf(-1.35f, 1.35f)) {
                GlMath.copy(model, baseM)
                GlMath.translate(model, sx, 0.35f, sz)
                drawWithModel(wm, 1f, 1f, 1f, useVertexColor = 1f)
            }
        }
    }

    private fun drawCockpitInterior(
        x: Float, y: Float, z: Float, yaw: Float,
        spec: CarSpec, steerVisual: Float, rpm: Float,
    ) {
        val yawDeg = yaw * (180f / PI.toFloat())
        GlMath.identity(model)
        GlMath.translate(model, x, y + spec.height * 0.55f, z)
        GlMath.rotateY(model, yawDeg)
        val baseM = FloatArray(16).also { GlMath.copy(it, model) }

        // Dashboard cowl
        drawLocalBox(baseM, 0f, -0.02f, 0.72f, spec.width * 0.82f, 0.28f, 0.48f, 0.08f, 0.09f, 0.12f, 0f)
        // Hood visible beyond windshield
        drawLocalBox(baseM, 0f, -0.10f, 1.68f, spec.width * 0.86f, 0.12f, 1.45f, 0.20f, 0.24f, 0.30f, 0f)
        // Glowing digital instrument cluster bar
        drawLocalBox(baseM, -0.34f, 0.11f, 0.50f, 0.34f, 0.06f, 0.04f, 0.0f, 0.85f, 1.0f, 1.5f)
        drawLocalBox(baseM, -0.34f, 0.145f, 0.495f, 0.30f * rpm.coerceIn(0.1f, 1f), 0.018f, 0.04f, 1.0f, 0.42f, 0.0f, 1.9f)

        // Animated steering wheel rim
        val wheelM = FloatArray(16)
        GlMath.copy(wheelM, baseM)
        GlMath.translate(wheelM, -0.34f, 0.04f, 0.44f)
        GlMath.rotateZ(wheelM, -steerVisual * 65f)
        GlMath.copy(model, wheelM)
        drawWithModel(centeredBoxMesh, 0.12f, 0.13f, 0.16f, useVertexColor = 0f, sx = 0.28f, sy = 0.03f, sz = 0.03f)
        GlMath.copy(model, wheelM)
        drawWithModel(centeredBoxMesh, 0.12f, 0.13f, 0.16f, useVertexColor = 0f, sx = 0.03f, sy = 0.28f, sz = 0.03f)
    }

    private fun drawLocalBox(
        baseM: FloatArray, ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, emissive: Float,
    ) {
        GlMath.copy(model, baseM)
        GlMath.translate(model, ox, oy, oz)
        GlMath.scale(model, sx, sy, sz)
        drawWithModel(centeredBoxMesh, r, g, b, emissive = emissive)
    }

    private fun drawLocalQuad(
        baseM: FloatArray, ox: Float, oy: Float, oz: Float,
        sx: Float, sz: Float,
        r: Float, g: Float, b: Float, emissive: Float, alpha: Float,
    ) {
        GlMath.copy(model, baseM)
        GlMath.translate(model, ox, oy, oz)
        GlMath.scale(model, sx, 1f, sz)
        drawWithModel(quadMesh, r, g, b, emissive = emissive, alpha = alpha)
    }

    private fun drawMeshTransformed(
        mesh: GlMesh,
        x: Float, y: Float, z: Float,
        rx: Float, ry: Float, rz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        spec: Float = 0.15f, shininess: Float = 24f,
        emissive: Float = 0f, useVertexColor: Float = 0f, alpha: Float = 1f,
    ) {
        GlMath.identity(model)
        GlMath.translate(model, x, y, z)
        if (ry != 0f) GlMath.rotateY(model, ry)
        if (rx != 0f) GlMath.rotateX(model, rx)
        if (rz != 0f) GlMath.rotateZ(model, rz)
        GlMath.scale(model, sx, sy, sz)
        drawWithModel(mesh, r, g, b, spec, shininess, emissive, useVertexColor, alpha)
    }

    private fun drawWithModel(
        mesh: GlMesh,
        r: Float, g: Float, b: Float,
        spec: Float = 0.15f, shininess: Float = 24f,
        emissive: Float = 0f, useVertexColor: Float = 0f, alpha: Float = 1f,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
    ) {
        if (sx != 1f || sy != 1f || sz != 1f) {
            GlMath.scale(model, sx, sy, sz)
        }
        GlMath.multiply(mvp, vp, model)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, model, 0)
        GLES20.glUniform3f(shader.uTintColor, r, g, b)
        GLES20.glUniform1f(shader.uSpecular, spec)
        GLES20.glUniform1f(shader.uShininess, shininess)
        GLES20.glUniform1f(shader.uEmissive, emissive)
        GLES20.glUniform1f(shader.uUseVertexColor, useVertexColor)
        GLES20.glUniform1f(shader.uAlpha, alpha)
        mesh.draw(shader)
    }

    private fun setLighting(
        lightX: Float, lightY: Float, lightZ: Float,
        lr: Float, lg: Float, lb: Float,
        sr: Float, sg: Float, sb: Float,
        gr: Float, gg: Float, gb: Float,
        fogR: Float, fogG: Float, fogB: Float,
        fogDensity: Float,
        camX: Float, camY: Float, camZ: Float,
    ) {
        GLES20.glUniform3f(shader.uLightDir, lightX, lightY, lightZ)
        GLES20.glUniform3f(shader.uLightColor, lr, lg, lb)
        GLES20.glUniform3f(shader.uSkyAmbient, sr, sg, sb)
        GLES20.glUniform3f(shader.uGroundAmbient, gr, gg, gb)
        GLES20.glUniform3f(shader.uFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(shader.uFogDensity, fogDensity)
        GLES20.glUniform3f(shader.uCameraPos, camX, camY, camZ)
    }

    private data class SkyLighting(
        val skyR: Float, val skyG: Float, val skyB: Float,
        val fogR: Float, val fogG: Float, val fogB: Float,
        val fogDensity: Float,
        val sunX: Float, val sunY: Float, val sunZ: Float,
        val sunR: Float, val sunG: Float, val sunB: Float,
        val ambSkyR: Float, val ambSkyG: Float, val ambSkyB: Float,
        val ambGndR: Float, val ambGndG: Float, val ambGndB: Float,
        val isNight: Boolean,
    )

    private fun computeSkyAndLighting(hour: Float, weather: WeatherType): SkyLighting {
        val sunAng = ((hour - 6f) / 12f) * PI.toFloat()
        val sunY = sin(sunAng)
        val sunX = cos(sunAng) * 0.85f
        val sunZ = -0.45f
        val isNight = hour < 6.0f || hour > 19.2f

        var base = when {
            hour in 5.2f..7.6f -> SkyLighting( // Sunrise
                0.88f, 0.56f, 0.42f, 0.90f, 0.62f, 0.48f, 0.0028f,
                sunX, sunY.coerceAtLeast(0.18f), sunZ, 1.0f, 0.72f, 0.48f,
                0.56f, 0.42f, 0.44f, 0.22f, 0.16f, 0.14f, false,
            )
            hour in 7.6f..16.2f -> SkyLighting( // Crisp bright daytime
                0.34f, 0.62f, 0.92f, 0.58f, 0.76f, 0.94f, 0.0019f,
                sunX, sunY.coerceAtLeast(0.45f), sunZ, 1.0f, 0.96f, 0.88f,
                0.48f, 0.62f, 0.78f, 0.24f, 0.24f, 0.20f, false,
            )
            hour in 16.2f..19.2f -> SkyLighting( // Golden hour sunset (default!)
                0.82f, 0.42f, 0.24f, 0.84f, 0.48f, 0.30f, 0.0026f,
                sunX, sunY.coerceAtLeast(0.14f), sunZ, 1.0f, 0.68f, 0.34f,
                0.48f, 0.34f, 0.38f, 0.18f, 0.13f, 0.11f, false,
            )
            else -> SkyLighting( // Sleek starry midnight
                0.04f, 0.06f, 0.13f, 0.05f, 0.08f, 0.15f, 0.0032f,
                -0.4f, 0.68f, -0.5f, 0.38f, 0.48f, 0.72f,
                0.18f, 0.22f, 0.34f, 0.07f, 0.08f, 0.12f, true,
            )
        }

        if (weather == WeatherType.FOG) {
            base = base.copy(fogDensity = base.fogDensity * 2.6f, skyR = base.skyR * 0.7f + 0.18f, skyG = base.skyG * 0.7f + 0.19f, skyB = base.skyB * 0.7f + 0.22f, fogR = 0.56f, fogG = 0.59f, fogB = 0.64f)
        } else if (weather == WeatherType.RAIN) {
            base = base.copy(fogDensity = base.fogDensity * 1.9f, skyR = base.skyR * 0.52f, skyG = base.skyG * 0.56f, skyB = base.skyB * 0.68f, fogR = base.fogR * 0.5f, fogG = base.fogG * 0.54f, fogB = base.fogB * 0.66f)
        } else if (weather == WeatherType.SUNSET_HAZE) {
            base = base.copy(fogDensity = base.fogDensity * 1.45f, fogR = 0.88f, fogG = 0.52f, fogB = 0.32f)
        }
        return base
    }
}
