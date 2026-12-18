package com.example.graphics

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(data: FloatArray) {
    // Layout: px, py, pz, nx, ny, nz, r, g, b (9 floats per vertex)
    val vertexCount: Int = data.size / 9
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    fun draw(shader: ShaderProgram) {
        val stride = 9 * 4
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, stride, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, buffer)

        buffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, stride, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}

class MeshBuilder {
    private val verts = ArrayList<Float>(1024)

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
    ) {
        verts.add(x1); verts.add(y1); verts.add(z1)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(r); verts.add(g); verts.add(b)

        verts.add(x2); verts.add(y2); verts.add(z2)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(r); verts.add(g); verts.add(b)

        verts.add(x3); verts.add(y3); verts.add(z3)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(r); verts.add(g); verts.add(b)
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float,
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        nx /= len; ny /= len; nz /= len
        tri(x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, r, g, b)
        tri(x1, y1, z1, x3, y3, z3, x4, y4, z4, nx, ny, nz, r, g, b)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        taperTop: Float = 1f,
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val tx = hx * taperTop; val tz = hz * taperTop
        val x0 = cx - hx; val x1 = cx + hx
        val tx0 = cx - tx; val tx1 = cx + tx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        val tz0 = cz - tz; val tz1 = cz + tz

        // Front (+Z)
        quad(x0, y0, z1, x1, y0, z1, tx1, y1, tz1, tx0, y1, tz1, r, g, b)
        // Back (-Z)
        quad(x1, y0, z0, x0, y0, z0, tx0, y1, tz0, tx1, y1, tz0, r, g, b)
        // Right (+X)
        quad(x1, y0, z1, x1, y0, z0, tx1, y1, tz0, tx1, y1, tz1, r * 0.94f, g * 0.94f, b * 0.94f)
        // Left (-X)
        quad(x0, y0, z0, x0, y0, z1, tx0, y1, tz1, tx0, y1, tz0, r * 0.94f, g * 0.94f, b * 0.94f)
        // Top (+Y)
        quad(tx0, y1, tz1, tx1, y1, tz1, tx1, y1, tz0, tx0, y1, tz0, r * 1.06f, g * 1.06f, b * 1.06f)
        // Bottom (-Y)
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.5f, g * 0.5f, b * 0.5f)
    }

    fun addCylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int,
        r: Float, g: Float, b: Float,
        capR: Float = r, capG: Float = g, capB: Float = b,
    ) {
        val hw = width * 0.5f
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments * 2.0 * PI).toFloat()
            val a1 = ((i + 1).toDouble() / segments * 2.0 * PI).toFloat()
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            // Tread
            quad(cx - hw, y0, z0, cx + hw, y0, z0, cx + hw, y1, z1, cx - hw, y1, z1, r, g, b)
            // Caps
            tri(cx + hw, cy, cz, cx + hw, y1, z1, cx + hw, y0, z0, 1f, 0f, 0f, capR, capG, capB)
            tri(cx - hw, cy, cz, cx - hw, y0, z0, cx - hw, y1, z1, -1f, 0f, 0f, capR, capG, capB)
        }
    }

    fun addCylinderY(
        cx: Float, baseY: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int, r: Float, g: Float, b: Float,
    ) {
        val y1 = baseY + height
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments * 2.0 * PI).toFloat()
            val a1 = ((i + 1).toDouble() / segments * 2.0 * PI).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            quad(
                cx + c0 * radiusBottom, baseY, cz + s0 * radiusBottom,
                cx + c0 * radiusTop, y1, cz + s0 * radiusTop,
                cx + c1 * radiusTop, y1, cz + s1 * radiusTop,
                cx + c1 * radiusBottom, baseY, cz + s1 * radiusBottom,
                r, g, b,
            )
            if (radiusTop > 0.01f) {
                tri(cx, y1, cz, cx + c1 * radiusTop, y1, cz + s1 * radiusTop, cx + c0 * radiusTop, y1, cz + s0 * radiusTop, 0f, 1f, 0f, r * 1.05f, g * 1.05f, b * 1.05f)
            }
        }
    }

    fun addDisc(cx: Float, y: Float, cz: Float, radius: Float, segments: Int, r: Float, g: Float, b: Float) {
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments * 2.0 * PI).toFloat()
            val a1 = ((i + 1).toDouble() / segments * 2.0 * PI).toFloat()
            tri(
                cx, y, cz,
                cx + cos(a1) * radius, y, cz + sin(a1) * radius,
                cx + cos(a0) * radius, y, cz + sin(a0) * radius,
                0f, 1f, 0f, r, g, b,
            )
        }
    }

    fun build(): GlMesh = GlMesh(verts.toFloatArray())
}

object PrimitiveMeshes {
    fun unitBox(): GlMesh = MeshBuilder().apply { addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f) }.build()

    fun centeredBox(): GlMesh = MeshBuilder().apply { addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f) }.build()

    fun flatQuad(): GlMesh = MeshBuilder().apply {
        quad(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f, 1f, 1f, 1f)
    }.build()

    fun disc(segments: Int = 24): GlMesh = MeshBuilder().apply {
        addDisc(0f, 0f, 0f, 0.5f, segments, 1f, 1f, 1f)
    }.build()

    fun pineTree(): GlMesh = MeshBuilder().apply {
        addCylinderY(0f, 0f, 0f, 0.35f, 0.25f, 3.2f, 6, 0.36f, 0.24f, 0.14f)
        addCylinderY(0f, 2.4f, 0f, 2.4f, 0.1f, 3.8f, 7, 0.10f, 0.34f, 0.16f)
        addCylinderY(0f, 4.6f, 0f, 1.8f, 0.08f, 3.5f, 7, 0.13f, 0.41f, 0.19f)
        addCylinderY(0f, 6.6f, 0f, 1.2f, 0.04f, 2.8f, 7, 0.17f, 0.47f, 0.22f)
    }.build()

    fun palmTree(): GlMesh = MeshBuilder().apply {
        addCylinderY(0f, 0f, 0f, 0.28f, 0.17f, 6.8f, 6, 0.46f, 0.36f, 0.24f)
        for (i in 0 until 6) {
            val ang = i * 60f * (PI.toFloat() / 180f)
            val dx = cos(ang) * 2.6f
            val dz = sin(ang) * 2.6f
            val nx = -sin(ang) * 0.45f
            val nz = cos(ang) * 0.45f
            quad(
                0f, 6.9f, 0f,
                dx * 0.5f + nx, 7.2f, dz * 0.5f + nz,
                dx, 5.9f, dz,
                dx * 0.5f - nx, 7.2f, dz * 0.5f - nz,
                0.18f, 0.52f, 0.22f,
            )
        }
    }.build()

    fun wheelMesh(rimStyleIndex: Int): GlMesh = MeshBuilder().apply {
        // Dark rubber tire
        addCylinderX(0f, 0f, 0f, 0.36f, 0.26f, 14, 0.11f, 0.11f, 0.12f, 0.14f, 0.14f, 0.16f)
        // Outer metallic rim dish
        val (rr, rg, rb) = when (rimStyleIndex) {
            1 -> Triple(0.86f, 0.72f, 0.34f) // Gold deep dish
            2 -> Triple(0.88f, 0.90f, 0.95f) // Forged star silver
            3 -> Triple(0.24f, 0.27f, 0.32f) // Turbo aero gunmetal
            else -> Triple(0.72f, 0.76f, 0.82f)
        }
        addCylinderX(0f, 0f, 0f, 0.24f, 0.28f, 12, rr * 0.7f, rg * 0.7f, rb * 0.7f, rr, rg, rb)
        // Brake caliper hint
        addBox(0.11f, 0.08f, -0.04f, 0.06f, 0.14f, 0.12f, 0.95f, 0.22f, 0.12f)
    }.build()

    fun carBodyMesh(
        bodyType: com.example.data.CarBodyType,
        length: Float,
        width: Float,
        height: Float,
        bodyKit: com.example.data.BodyKitStyle,
        spoiler: com.example.data.SpoilerStyle,
    ): GlMesh = MeshBuilder().apply {
        val kitExtraW = when (bodyKit) {
            com.example.data.BodyKitStyle.STOCK -> 0f
            com.example.data.BodyKitStyle.STREET_WIDE -> 0.14f
            com.example.data.BodyKitStyle.TRACK_AERO -> 0.22f
        }
        val w = width + kitExtraW
        val l = length
        val lowY = 0.24f
        val beltY = height * 0.56f
        val roofY = height

        // Lower chassis body (main paint color tinted via uniform)
        addBox(0f, (lowY + beltY) * 0.5f, 0f, w, beltY - lowY, l, 1f, 1f, 1f, taperTop = 0.96f)

        // Sculpted hood wedge
        val hoodLen = when (bodyType) {
            com.example.data.CarBodyType.MID_ENGINE,
            com.example.data.CarBodyType.HYPERCAR -> l * 0.32f
            com.example.data.CarBodyType.SEDAN -> l * 0.30f
            else -> l * 0.36f
        }
        addBox(0f, beltY + 0.03f, l * 0.5f - hoodLen * 0.5f - 0.1f, w * 0.92f, 0.14f, hoodLen, 0.98f, 0.98f, 0.98f, taperTop = 0.90f)

        // Cabin greenhouse (slightly offset backward for aggressive GT proportions)
        val cabinLen = when (bodyType) {
            com.example.data.CarBodyType.SEDAN -> l * 0.52f
            com.example.data.CarBodyType.MID_ENGINE,
            com.example.data.CarBodyType.HYPERCAR -> l * 0.42f
            else -> l * 0.44f
        }
        val cabinZ = when (bodyType) {
            com.example.data.CarBodyType.MID_ENGINE,
            com.example.data.CarBodyType.HYPERCAR -> 0.05f
            com.example.data.CarBodyType.SEDAN -> -0.05f
            else -> -0.22f
        }
        addBox(0f, (beltY + roofY) * 0.5f, cabinZ, w * 0.80f, roofY - beltY, cabinLen, 0.92f, 0.92f, 0.92f, taperTop = 0.78f)

        // Dark rear diffuser & front aero splitter (subtle contrast baked in)
        addBox(0f, lowY + 0.04f, l * 0.50f, w * 0.98f, 0.09f, 0.22f, 0.15f, 0.15f, 0.17f)
        addBox(0f, lowY + 0.08f, -l * 0.50f, w * 0.94f, 0.14f, 0.20f, 0.14f, 0.14f, 0.16f)

        // Body kit extras (side skirts & wide fender flares & canards)
        if (bodyKit != com.example.data.BodyKitStyle.STOCK) {
            addBox(w * 0.50f, lowY + 0.06f, 0f, 0.12f, 0.12f, l * 0.58f, 0.16f, 0.16f, 0.18f)
            addBox(-w * 0.50f, lowY + 0.06f, 0f, 0.12f, 0.12f, l * 0.58f, 0.16f, 0.16f, 0.18f)
            // Flared wheel arches
            addBox(w * 0.49f, lowY + 0.24f, l * 0.30f, 0.12f, 0.36f, 0.82f, 0.96f, 0.96f, 0.96f)
            addBox(-w * 0.49f, lowY + 0.24f, l * 0.30f, 0.12f, 0.36f, 0.82f, 0.96f, 0.96f, 0.96f)
            addBox(w * 0.49f, lowY + 0.25f, -l * 0.30f, 0.14f, 0.38f, 0.88f, 0.96f, 0.96f, 0.96f)
            addBox(-w * 0.49f, lowY + 0.25f, -l * 0.30f, 0.14f, 0.38f, 0.88f, 0.96f, 0.96f, 0.96f)
        }
        if (bodyKit == com.example.data.BodyKitStyle.TRACK_AERO) {
            addBox(0f, lowY + 0.02f, l * 0.55f, w * 1.08f, 0.05f, 0.34f, 0.12f, 0.12f, 0.14f)
            addBox(w * 0.52f, lowY + 0.20f, l * 0.47f, 0.16f, 0.05f, 0.26f, 0.14f, 0.14f, 0.16f)
            addBox(-w * 0.52f, lowY + 0.20f, l * 0.47f, 0.16f, 0.05f, 0.26f, 0.14f, 0.14f, 0.16f)
        }

        // Spoiler options
        when (spoiler) {
            com.example.data.SpoilerStyle.NONE -> Unit
            com.example.data.SpoilerStyle.DUCKTAIL -> {
                addBox(0f, beltY + 0.12f, -l * 0.45f, w * 0.88f, 0.14f, 0.22f, 0.96f, 0.96f, 0.96f)
            }
            com.example.data.SpoilerStyle.GT_WING -> {
                addBox(w * 0.28f, beltY + 0.24f, -l * 0.44f, 0.06f, 0.38f, 0.18f, 0.14f, 0.14f, 0.16f)
                addBox(-w * 0.28f, beltY + 0.24f, -l * 0.44f, 0.06f, 0.38f, 0.18f, 0.14f, 0.14f, 0.16f)
                addBox(0f, beltY + 0.44f, -l * 0.47f, w * 1.06f, 0.06f, 0.34f, 0.16f, 0.16f, 0.18f)
                addBox(w * 0.53f, beltY + 0.44f, -l * 0.47f, 0.04f, 0.20f, 0.36f, 0.18f, 0.18f, 0.20f)
                addBox(-w * 0.53f, beltY + 0.44f, -l * 0.47f, 0.04f, 0.20f, 0.36f, 0.18f, 0.18f, 0.20f)
            }
            com.example.data.SpoilerStyle.SWAN_NECK -> {
                addBox(w * 0.22f, beltY + 0.30f, -l * 0.44f, 0.05f, 0.50f, 0.14f, 0.12f, 0.12f, 0.14f)
                addBox(-w * 0.22f, beltY + 0.30f, -l * 0.44f, 0.05f, 0.50f, 0.14f, 0.12f, 0.12f, 0.14f)
                addBox(0f, beltY + 0.54f, -l * 0.50f, w * 1.14f, 0.07f, 0.42f, 0.14f, 0.14f, 0.16f)
                addBox(w * 0.57f, beltY + 0.52f, -l * 0.50f, 0.04f, 0.28f, 0.44f, 0.96f, 0.96f, 0.96f)
                addBox(-w * 0.57f, beltY + 0.52f, -l * 0.50f, 0.04f, 0.28f, 0.44f, 0.96f, 0.96f, 0.96f)
            }
        }
    }.build()

    fun carGlassAndTrim(length: Float, width: Float, height: Float, bodyType: com.example.data.CarBodyType): GlMesh =
        MeshBuilder().apply {
            val beltY = height * 0.56f
            val roofY = height
            val cabinLen = when (bodyType) {
                com.example.data.CarBodyType.SEDAN -> length * 0.52f
                com.example.data.CarBodyType.MID_ENGINE,
                com.example.data.CarBodyType.HYPERCAR -> length * 0.42f
                else -> length * 0.44f
            }
            val cabinZ = when (bodyType) {
                com.example.data.CarBodyType.MID_ENGINE,
                com.example.data.CarBodyType.HYPERCAR -> 0.05f
                com.example.data.CarBodyType.SEDAN -> -0.05f
                else -> -0.22f
            }
            // Tinted windshield / side glass wrap
            addBox(0f, (beltY + roofY) * 0.5f, cabinZ, width * 0.82f, (roofY - beltY) * 0.78f, cabinLen * 1.01f, 0.06f, 0.09f, 0.14f, taperTop = 0.80f)
            // Side mirrors
            addBox(width * 0.52f, beltY + 0.08f, cabinZ + cabinLen * 0.28f, 0.16f, 0.10f, 0.18f, 0.14f, 0.14f, 0.16f)
            addBox(-width * 0.52f, beltY + 0.08f, cabinZ + cabinLen * 0.28f, 0.16f, 0.10f, 0.18f, 0.14f, 0.14f, 0.16f)
            // Dual exhaust pipes
            addBox(width * 0.24f, 0.28f, -length * 0.51f, 0.12f, 0.10f, 0.16f, 0.65f, 0.68f, 0.72f)
            addBox(-width * 0.24f, 0.28f, -length * 0.51f, 0.12f, 0.10f, 0.16f, 0.65f, 0.68f, 0.72f)
            // Front grille
            addBox(0f, 0.36f, length * 0.50f, width * 0.56f, 0.20f, 0.08f, 0.05f, 0.05f, 0.07f)
        }.build()

    fun raceArch(): GlMesh = MeshBuilder().apply {
        addBox(-9.5f, 4.2f, 0f, 1.2f, 8.4f, 1.2f, 0.16f, 0.18f, 0.24f)
        addBox(9.5f, 4.2f, 0f, 1.2f, 8.4f, 1.2f, 0.16f, 0.18f, 0.24f)
        addBox(0f, 8.2f, 0f, 20.5f, 1.1f, 1.4f, 1f, 1f, 1f)
    }.build()

    fun pedestrian(): GlMesh = MeshBuilder().apply {
        // Legs
        addBox(-0.12f, 0.42f, 0f, 0.16f, 0.84f, 0.18f, 0.15f, 0.20f, 0.30f)
        addBox(0.12f, 0.42f, 0f, 0.16f, 0.84f, 0.18f, 0.15f, 0.20f, 0.30f)
        // Torso
        addBox(0f, 1.14f, 0f, 0.46f, 0.62f, 0.26f, 1f, 1f, 1f)
        // Head
        addBox(0f, 1.60f, 0f, 0.24f, 0.26f, 0.24f, 0.88f, 0.72f, 0.60f)
    }.build()
}
