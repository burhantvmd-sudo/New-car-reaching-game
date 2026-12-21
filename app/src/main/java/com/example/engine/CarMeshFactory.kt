package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.CarCustomization
import com.example.model.CarModelId
import com.example.model.NeonColor
import com.example.model.SpoilerStyle
import com.example.model.WheelStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class CarModelBuffers(
    val bodyMesh: MeshData,
    val wheelMesh: MeshData,
    val brakeLightMesh: MeshData,
    val neonMesh: MeshData?,
    val flameMesh: MeshData,
    val headlightBeamMesh: MeshData,
    val wheelOffsets: List<WheelMount>,
    val plateMountZ: Float,
    val plateMountY: Float,
    val plateWidth: Float,
    val plateHeight: Float,
    val exhaustOffsets: List<Pair<Float, Float>>,
    val exhaustZ: Float,
    val skipProceduralWheels: Boolean = false,
    val customParts: List<CarMeshPart> = emptyList(),
    val customModelVersion: Long = 0L
)

data class WheelMount(
    val x: Float,
    val y: Float,
    val z: Float,
    val isFront: Boolean,
    val radius: Float
)

/**
 * High-craft sculpted 3D car builder using multi-station smooth lofted cross-sections
 * and interpolated smooth vertex normals so metallic clearcoat reflections sweep
 * organically across hoods, fenders, fastback canopies, and Le Mans clamshells.
 *
 * Coordinate convention: +Z front, -Z rear, +Y up (ground at Y = 0), +X car-left in OpenGL RH coords.
 */
object CarMeshFactory {

    private data class Slice(
        val z: Float,
        val yBot: Float,
        val wBot: Float,
        val yMid: Float,
        val wMid: Float,
        val yShoulder: Float,
        val wShoulder: Float,
        val yDeck: Float,
        val wDeck: Float
    )

    fun buildCar(carId: CarModelId, customization: CarCustomization): CarModelBuffers {
        val (pr, pg, pb) = argbToRgb(customization.paintHex)
        val (ar, ag, ab) = argbToRgb(customization.accentHex)

        val body = MeshBuilder(11 * 9000)
        val brakeLights = MeshBuilder(11 * 320)
        val mounts: List<WheelMount>
        val plateZ: Float
        val plateY: Float
        val plateW: Float
        val plateH: Float
        val exhausts: List<Pair<Float, Float>>
        val exhaustZ: Float

        when (carId) {
            CarModelId.MUSTANG_GT3 -> {
                buildMustangGt3Sculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.95f, 0.36f, 1.38f, true, 0.36f),
                    WheelMount(-0.95f, 0.36f, 1.38f, true, 0.36f),
                    WheelMount(0.98f, 0.38f, -1.36f, false, 0.38f),
                    WheelMount(-0.98f, 0.38f, -1.36f, false, 0.38f)
                )
                plateZ = -2.375f
                plateY = 0.56f
                plateW = 0.56f
                plateH = 0.15f
                exhausts = listOf(0.52f to 0.25f, -0.52f to 0.25f, 0.35f to 0.25f, -0.35f to 0.25f)
                exhaustZ = -2.34f
            }

            CarModelId.AUDI_R8C -> {
                buildAudiR8cSculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.95f, 0.34f, 1.37f, true, 0.34f),
                    WheelMount(-0.95f, 0.34f, 1.37f, true, 0.34f),
                    WheelMount(0.99f, 0.36f, -1.36f, false, 0.36f),
                    WheelMount(-0.99f, 0.36f, -1.36f, false, 0.36f)
                )
                plateZ = -2.445f
                plateY = 0.49f
                plateW = 0.52f
                plateH = 0.14f
                exhausts = listOf(0.29f to 0.31f, -0.29f to 0.31f)
                exhaustZ = -2.40f
            }

            CarModelId.FERRARI_SF26 -> {
                buildFerrariSf26Sculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.96f, 0.35f, 1.56f, true, 0.35f),
                    WheelMount(-0.96f, 0.35f, 1.56f, true, 0.35f),
                    WheelMount(0.98f, 0.37f, -1.52f, false, 0.37f),
                    WheelMount(-0.98f, 0.37f, -1.52f, false, 0.37f)
                )
                plateZ = -2.42f
                plateY = 0.62f
                plateW = 0.42f
                plateH = 0.12f
                exhausts = listOf(0.0f to 0.38f)
                exhaustZ = -2.28f
            }

            CarModelId.APEX_HYPER_V12 -> {
                buildApexHyperV12Sculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.99f, 0.35f, 1.44f, true, 0.35f),
                    WheelMount(-0.99f, 0.35f, 1.44f, true, 0.35f),
                    WheelMount(1.04f, 0.37f, -1.42f, false, 0.37f),
                    WheelMount(-1.04f, 0.37f, -1.42f, false, 0.37f)
                )
                plateZ = -2.45f
                plateY = 0.44f
                plateW = 0.48f
                plateH = 0.13f
                exhausts = listOf(0.20f to 0.56f, -0.20f to 0.56f)
                exhaustZ = -2.38f
            }

            CarModelId.TITAN_PROTOTYPE -> {
                buildTitanPrototypeSculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(1.00f, 0.35f, 1.48f, true, 0.35f),
                    WheelMount(-1.00f, 0.35f, 1.48f, true, 0.35f),
                    WheelMount(1.03f, 0.37f, -1.46f, false, 0.37f),
                    WheelMount(-1.03f, 0.37f, -1.46f, false, 0.37f)
                )
                plateZ = -2.50f
                plateY = 0.46f
                plateW = 0.46f
                plateH = 0.13f
                exhausts = listOf(0.32f to 0.34f, -0.32f to 0.34f)
                exhaustZ = -2.44f
            }

            CarModelId.SHADOW_TRACK_RS -> {
                buildShadowTrackRsSculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.96f, 0.36f, 1.36f, true, 0.36f),
                    WheelMount(-0.96f, 0.36f, 1.36f, true, 0.36f),
                    WheelMount(1.00f, 0.38f, -1.35f, false, 0.38f),
                    WheelMount(-1.00f, 0.38f, -1.35f, false, 0.38f)
                )
                plateZ = -2.39f
                plateY = 0.54f
                plateW = 0.54f
                plateH = 0.14f
                exhausts = listOf(0.40f to 0.25f, -0.40f to 0.25f)
                exhaustZ = -2.35f
            }

            CarModelId.DRIFT_KING_SR -> {
                buildDriftKingSrSculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.96f, 0.35f, 1.34f, true, 0.35f),
                    WheelMount(-0.96f, 0.35f, 1.34f, true, 0.35f),
                    WheelMount(1.02f, 0.37f, -1.34f, false, 0.37f),
                    WheelMount(-1.02f, 0.37f, -1.34f, false, 0.37f)
                )
                plateZ = -2.35f
                plateY = 0.50f
                plateW = 0.56f
                plateH = 0.15f
                exhausts = listOf(0.62f to 0.24f, -0.62f to 0.24f)
                exhaustZ = -2.31f
            }

            CarModelId.AUDI_90_QUATTRO -> {
                buildAudi90ImsaSculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.94f, 0.35f, 1.34f, true, 0.35f),
                    WheelMount(-0.94f, 0.35f, 1.34f, true, 0.35f),
                    WheelMount(0.97f, 0.36f, -1.32f, false, 0.36f),
                    WheelMount(-0.97f, 0.36f, -1.32f, false, 0.36f)
                )
                plateZ = -2.285f
                plateY = 0.58f
                plateW = 0.56f
                plateH = 0.15f
                exhausts = listOf(0.68f to 0.25f, -0.68f to 0.25f)
                exhaustZ = -2.24f
            }

            CarModelId.CUSTOM_GLB -> {
                val loaded = CustomCarStore.current
                if (loaded != null) {
                    brakeLights.boxSymmetricX(0.66f, 0.66f, -2.38f, 0.26f, 0.12f, 0.04f, 1.0f, 0.18f, 0.12f, mat = 2f)
                    val neonMesh = buildNeonMesh(customization.neonColor)
                    val flameMesh = buildFlameMesh()
                    val beamMesh = buildHeadlightBeamMesh()
                    return CarModelBuffers(
                        bodyMesh = loaded.meshData,
                        wheelMesh = MeshBuilder(11 * 4).build(),
                        brakeLightMesh = brakeLights.build(),
                        neonMesh = neonMesh,
                        flameMesh = flameMesh,
                        headlightBeamMesh = beamMesh,
                        wheelOffsets = emptyList(),
                        plateMountZ = -2.46f,
                        plateMountY = 0.52f,
                        plateWidth = 0.52f,
                        plateHeight = 0.14f,
                        exhaustOffsets = listOf(0.42f to 0.24f, -0.42f to 0.24f),
                        exhaustZ = -2.36f,
                        skipProceduralWheels = loaded.includesWheels,
                        customParts = loaded.parts,
                        customModelVersion = loaded.version
                    )
                }
                // Sleek fallback coupe before user picks a .GLB file
                buildMustangGt3Sculpted(body, brakeLights, pr, pg, pb, ar, ag, ab, customization.spoilerStyle)
                mounts = listOf(
                    WheelMount(0.95f, 0.36f, 1.38f, true, 0.36f),
                    WheelMount(-0.95f, 0.36f, 1.38f, true, 0.36f),
                    WheelMount(0.98f, 0.38f, -1.36f, false, 0.38f),
                    WheelMount(-0.98f, 0.38f, -1.36f, false, 0.38f)
                )
                plateZ = -2.375f
                plateY = 0.56f
                plateW = 0.56f
                plateH = 0.15f
                exhausts = listOf(0.52f to 0.25f, -0.52f to 0.25f)
                exhaustZ = -2.34f
            }
        }

        val wheelBuilder = MeshBuilder(11 * 1800)
        if (carId == CarModelId.FERRARI_SF26) {
            buildFormulaWheel(wheelBuilder, customization.wheelStyle, pr, pg, pb, ar, ag, ab)
        } else {
            buildHighDetailWheel(wheelBuilder, customization.wheelStyle, ar, ag, ab)
        }

        val neonMesh = buildNeonMesh(customization.neonColor)
        val flameMesh = buildFlameMesh()
        val beamMesh = buildHeadlightBeamMesh()

        return CarModelBuffers(
            bodyMesh = body.build(),
            wheelMesh = wheelBuilder.build(),
            brakeLightMesh = brakeLights.build(),
            neonMesh = neonMesh,
            flameMesh = flameMesh,
            headlightBeamMesh = beamMesh,
            wheelOffsets = mounts,
            plateMountZ = plateZ,
            plateMountY = plateY,
            plateWidth = plateW,
            plateHeight = plateH,
            exhaustOffsets = exhausts,
            exhaustZ = exhaustZ,
            skipProceduralWheels = false
        )
    }

    private fun buildNeonMesh(neonColor: NeonColor): MeshData? {
        if (neonColor == NeonColor.OFF) return null
        val (nr, ng, nb) = argbToRgb(neonColor.hex)
        val n = MeshBuilder(11 * 160)
        n.boxSymmetricX(0.92f, 0.105f, 0.0f, 0.032f, 0.022f, 2.35f, nr, ng, nb, 0.72f, mat = 2f)
        n.box(0f, 0.10f, 2.05f, 1.32f, 0.020f, 0.032f, nr, ng, nb, 0.65f, mat = 2f)
        n.box(0f, 0.105f, -2.08f, 1.34f, 0.020f, 0.032f, nr, ng, nb, 0.65f, mat = 2f)
        n.quad(-1.12f, 0.022f, 2.15f, 1.12f, 0.022f, 2.15f, 1.12f, 0.022f, -2.15f, -1.12f, 0.022f, -2.15f, nr, ng, nb, 0.16f, mat = 2f)
        return n.build()
    }

    private fun buildFlameMesh(): MeshData {
        val flameBuilder = MeshBuilder(11 * 320)
        flameBuilder.cylinderZ(0f, 0f, 0f, -1.35f, 0.125f, 0.012f, 12, 0.02f, 0.52f, 1.0f, 0.62f, mat = 2f)
        flameBuilder.cylinderZ(0f, 0f, 0f, -0.96f, 0.088f, 0.010f, 10, 0.25f, 0.92f, 1.0f, 0.86f, mat = 2f)
        flameBuilder.cylinderZ(0f, 0f, 0f, -0.52f, 0.056f, 0.012f, 8, 0.92f, 0.99f, 1.0f, 0.98f, mat = 2f)
        return flameBuilder.build()
    }

    private fun buildHeadlightBeamMesh(): MeshData {
        val beamBuilder = MeshBuilder(11 * 80)
        for (sx in listOf(-0.68f, 0.68f)) {
            beamBuilder.quad(sx - 0.18f, 0.08f, 2.35f, sx + 0.18f, 0.08f, 2.35f, sx + 1.5f, 0.06f, 16.5f, sx - 1.5f, 0.06f, 16.5f, 0.88f, 0.95f, 1.0f, 0.16f, mat = 2f)
        }
        return beamBuilder.build()
    }

    /**
     * Lofts a smooth rounded automotive cross-section hull across Z slices with averaged smooth vertex normals
     * so reflections curve like real sheet-metal panels instead of sharp low-poly boxes.
     */
    private fun loftSmoothHull(
        b: MeshBuilder,
        slices: List<Slice>,
        r: Float, g: Float, bl: Float,
        mat: Float = 1f,
        capFront: Boolean = true,
        capBack: Boolean = true
    ) {
        // Build closed ring of 10 profile points per slice:
        // left-bottom -> left-mid -> left-shoulder -> left-deck -> center-deck -> right-deck -> right-shoulder -> right-mid -> right-bottom -> center-bottom
        fun ring(s: Slice): Array<FloatArray> = arrayOf(
            floatArrayOf(-s.wBot, s.yBot, s.z),
            floatArrayOf(-s.wMid, s.yMid, s.z),
            floatArrayOf(-s.wShoulder, s.yShoulder, s.z),
            floatArrayOf(-s.wDeck, s.yDeck, s.z),
            floatArrayOf(0f, s.yDeck + 0.025f, s.z),
            floatArrayOf(s.wDeck, s.yDeck, s.z),
            floatArrayOf(s.wShoulder, s.yShoulder, s.z),
            floatArrayOf(s.wMid, s.yMid, s.z),
            floatArrayOf(s.wBot, s.yBot, s.z),
            floatArrayOf(0f, s.yBot, s.z)
        )

        val rings = slices.map { ring(it) }
        val ptCount = rings[0].size
        val normals = Array(rings.size) { Array(ptCount) { FloatArray(3) } }

        for (i in rings.indices) {
            val prev = if (i > 0) rings[i - 1] else rings[i]
            val next = if (i < rings.size - 1) rings[i + 1] else rings[i]
            for (j in 0 until ptCount) {
                val p = rings[i][j]
                val pPrevJ = rings[i][(j - 1 + ptCount) % ptCount]
                val pNextJ = rings[i][(j + 1) % ptCount]
                val tx = next[j][0] - prev[j][0]
                val ty = next[j][1] - prev[j][1]
                val tz = next[j][2] - prev[j][2]
                val sx = pNextJ[0] - pPrevJ[0]
                val sy = pNextJ[1] - pPrevJ[1]
                val sz = pNextJ[2] - pPrevJ[2]
                var nx = sy * tz - sz * ty
                var ny = sz * tx - sx * tz
                var nz = sx * ty - sy * tx
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                nx /= len; ny /= len; nz /= len
                // Make sure normal points outward from slice center
                val cx = p[0]; val cy = p[1] - 0.45f
                if (nx * cx + ny * cy < 0f && j != 9) {
                    nx = -nx; ny = -ny; nz = -nz
                }
                normals[i][j] = floatArrayOf(nx, ny, nz)
            }
        }

        for (i in 0 until rings.size - 1) {
            val r0 = rings[i]; val r1 = rings[i + 1]
            val n0 = normals[i]; val n1 = normals[i + 1]
            for (j in 0 until ptCount) {
                val jn = (j + 1) % ptCount
                val a = r0[j]; val c = r0[jn]
                val d = r1[j]; val e = r1[jn]
                val na = n0[j]; val nc = n0[jn]
                val nd = n1[j]; val ne = n1[jn]
                val isBottom = j == 8 || j == 9
                val rr = if (isBottom) r * 0.14f else r
                val gg = if (isBottom) g * 0.14f else g
                val bb = if (isBottom) bl * 0.16f else bl
                val m = if (isBottom) 0f else mat
                b.quadSmooth(
                    a[0], a[1], a[2], na[0], na[1], na[2],
                    d[0], d[1], d[2], nd[0], nd[1], nd[2],
                    e[0], e[1], e[2], ne[0], ne[1], ne[2],
                    c[0], c[1], c[2], nc[0], nc[1], nc[2],
                    rr, gg, bb, 1f, m
                )
            }
        }

        if (capBack) {
            val r0 = rings.first()
            val cY = (slices.first().yBot + slices.first().yDeck) * 0.5f
            val cZ = slices.first().z
            for (j in 0 until ptCount) {
                val a = r0[j]; val c = r0[(j + 1) % ptCount]
                b.tri(0f, cY, cZ, a[0], a[1], a[2], c[0], c[1], c[2], r * 0.92f, g * 0.92f, bl * 0.92f, mat = mat)
            }
        }
        if (capFront) {
            val r1 = rings.last()
            val cY = (slices.last().yBot + slices.last().yDeck) * 0.5f
            val cZ = slices.last().z
            for (j in 0 until ptCount) {
                val a = r1[j]; val c = r1[(j + 1) % ptCount]
                b.tri(0f, cY, cZ, c[0], c[1], c[2], a[0], a[1], a[2], r * 0.92f, g * 0.92f, bl * 0.92f, mat = mat)
            }
        }
    }

    /**
     * Smooth semicircular fender arch flare extruded over each wheel well.
     */
    private fun addFenderArch(
        b: MeshBuilder,
        sideSign: Float,
        centerZ: Float,
        centerY: Float,
        radius: Float,
        flareOut: Float,
        thickness: Float,
        r: Float, g: Float, bl: Float,
        mat: Float = 1f,
        isBoxy: Boolean = false
    ) {
        val segs = if (isBoxy) 8 else 14
        val innerX = sideSign * (0.88f)
        val outerX = sideSign * (0.88f + flareOut)
        val rOut = radius + thickness
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * PI.toFloat()
            val shape0 = if (isBoxy) 1.0f else 1.0f
            val z0 = centerZ + cos(a0) * rOut * shape0
            val y0 = (centerY + sin(a0) * rOut).coerceAtLeast(0.18f)
            val z1 = centerZ + cos(a1) * rOut * shape0
            val y1 = (centerY + sin(a1) * rOut).coerceAtLeast(0.18f)

            val zi0 = centerZ + cos(a0) * (radius + 0.03f)
            val yi0 = (centerY + sin(a0) * (radius + 0.03f)).coerceAtLeast(0.16f)
            val zi1 = centerZ + cos(a1) * (radius + 0.03f)
            val yi1 = (centerY + sin(a1) * (radius + 0.03f)).coerceAtLeast(0.16f)

            val ny0 = sin(a0); val nz0 = cos(a0)
            val ny1 = sin(a1); val nz1 = cos(a1)

            // Outer sculpted lip curving from car body out to fender peak
            if (sideSign > 0f) {
                b.quadSmooth(
                    innerX, y0, z0, 0.3f, ny0, nz0,
                    innerX, y1, z1, 0.3f, ny1, nz1,
                    outerX, y1 - 0.04f, z1, 0.92f, ny1 * 0.3f, nz1 * 0.3f,
                    outerX, y0 - 0.04f, z0, 0.92f, ny0 * 0.3f, nz0 * 0.3f,
                    r, g, bl, 1f, mat
                )
                b.quad(outerX, y0 - 0.04f, z0, outerX, y1 - 0.04f, z1, outerX, yi1, zi1, outerX, yi0, zi0, r * 0.94f, g * 0.94f, bl * 0.94f, mat = mat)
            } else {
                b.quadSmooth(
                    innerX, y1, z1, -0.3f, ny1, nz1,
                    innerX, y0, z0, -0.3f, ny0, nz0,
                    outerX, y0 - 0.04f, z0, -0.92f, ny0 * 0.3f, nz0 * 0.3f,
                    outerX, y1 - 0.04f, z1, -0.92f, ny1 * 0.3f, nz1 * 0.3f,
                    r, g, bl, 1f, mat
                )
                b.quad(outerX, y1 - 0.04f, z1, outerX, y0 - 0.04f, z0, outerX, yi0, zi0, outerX, yi1, zi1, r * 0.94f, g * 0.94f, bl * 0.94f, mat = mat)
            }
            // Inner dark wheel arch liner
            b.quad(innerX * 0.92f, yi0, zi0, innerX * 0.92f, yi1, zi1, outerX, yi1, zi1, outerX, yi0, zi0, 0.04f, 0.05f, 0.07f, mat = 0f)
        }
    }

    private fun buildMustangGt3Sculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        // Multi-station smooth GT3 fastback main hull
        val hull = listOf(
            Slice(-2.34f, 0.25f, 0.84f, 0.56f, 0.94f, 0.78f, 0.88f, 0.85f, 0.68f),
            Slice(-1.85f, 0.21f, 0.95f, 0.52f, 1.03f, 0.83f, 0.95f, 0.87f, 0.72f),
            Slice(-1.25f, 0.19f, 0.98f, 0.48f, 1.07f, 0.84f, 0.96f, 0.86f, 0.74f),
            Slice(-0.45f, 0.18f, 0.94f, 0.46f, 1.00f, 0.81f, 0.92f, 0.83f, 0.74f),
            Slice(0.45f,  0.18f, 0.94f, 0.46f, 1.00f, 0.80f, 0.92f, 0.82f, 0.74f),
            Slice(1.15f,  0.18f, 0.95f, 0.46f, 1.03f, 0.78f, 0.92f, 0.78f, 0.70f),
            Slice(1.75f,  0.17f, 0.92f, 0.44f, 0.99f, 0.70f, 0.88f, 0.71f, 0.64f),
            Slice(2.22f,  0.16f, 0.86f, 0.38f, 0.90f, 0.57f, 0.80f, 0.59f, 0.56f),
            Slice(2.38f,  0.16f, 0.72f, 0.34f, 0.76f, 0.51f, 0.68f, 0.53f, 0.44f)
        )
        loftSmoothHull(b, hull, pr, pg, pb, mat = 1f)

        // Sculpted flared GT3 wheel arches
        for (s in listOf(-1f, 1f)) {
            addFenderArch(b, s, 1.38f, 0.36f, 0.38f, 0.22f, 0.16f, pr, pg, pb)
            addFenderArch(b, s, -1.36f, 0.38f, 0.40f, 0.25f, 0.18f, pr, pg, pb)
            // Side carbon aero skirt + brake duct
            b.box(s * 1.03f, 0.17f, 0.0f, 0.14f, 0.075f, 2.02f, 0.07f, 0.08f, 0.11f, mat = 0f)
            b.box(s * 1.08f, 0.17f, 0.0f, 0.025f, 0.025f, 1.94f, ar, ag, ab, mat = 2f)
            // Fender cooling gills
            b.box(s * 1.01f, 0.56f, 0.88f, 0.045f, 0.28f, 0.16f, 0.06f, 0.07f, 0.09f, mat = 0f)
            // Dive plane canards on nose
            b.box(s * 0.94f, 0.30f, 2.18f, 0.18f, 0.028f, 0.32f, 0.07f, 0.08f, 0.10f, mat = 0f)
            b.box(s * 0.92f, 0.43f, 2.08f, 0.14f, 0.025f, 0.24f, 0.07f, 0.08f, 0.10f, mat = 0f)
            // Aero mirrors
            b.box(s * 0.86f, 0.87f, 0.42f, 0.10f, 0.04f, 0.08f, 0.08f, 0.09f, 0.12f, mat = 0f)
            b.box(s * 0.96f, 0.90f, 0.42f, 0.20f, 0.075f, 0.13f, pr, pg, pb, mat = 1f)
            // Door racing number panel
            b.box(s * 1.015f, 0.54f, -0.05f, 0.02f, 0.34f, 0.72f, 0.96f, 0.97f, 1.0f, mat = 1f)
            b.box(s * 1.025f, 0.67f, -0.05f, 0.015f, 0.065f, 0.72f, ar, ag, ab, mat = 1f)
        }

        // Front carbon splitter + lip accent
        b.box(0f, 0.12f, 2.40f, 2.04f, 0.05f, 0.42f, 0.07f, 0.08f, 0.10f, mat = 0f)
        b.box(0f, 0.12f, 2.59f, 1.98f, 0.025f, 0.04f, ar, ag, ab, mat = 2f)
        // Shark-nose recessed Mustang grille + chrome emblem + hood extractors
        b.box(0f, 0.41f, 2.38f, 1.24f, 0.26f, 0.09f, 0.04f, 0.05f, 0.07f, mat = 0f)
        b.box(0f, 0.41f, 2.42f, 0.24f, 0.065f, 0.03f, 0.92f, 0.95f, 1.0f, mat = 4f)
        b.box(0f, 0.22f, 2.40f, 1.08f, 0.10f, 0.06f, 0.03f, 0.04f, 0.06f, mat = 0f)
        b.box(0f, 0.74f, 1.56f, 0.62f, 0.035f, 0.48f, 0.07f, 0.08f, 0.10f, mat = 0f)

        // Smooth fastback glass greenhouse & roof cap
        val cabin = listOf(
            Slice(-1.80f, 0.84f, 0.74f, 0.86f, 0.72f, 0.88f, 0.66f, 0.89f, 0.56f),
            Slice(-0.88f, 0.84f, 0.78f, 1.06f, 0.71f, 1.23f, 0.62f, 1.26f, 0.48f),
            Slice(0.08f,  0.82f, 0.80f, 1.06f, 0.72f, 1.22f, 0.62f, 1.25f, 0.48f),
            Slice(0.92f,  0.79f, 0.76f, 0.82f, 0.72f, 0.85f, 0.68f, 0.86f, 0.54f)
        )
        loftSmoothHull(b, cabin, 0.06f, 0.12f, 0.22f, mat = 3f)
        // Painted roof arch over the glass canopy
        b.loftBox(-0.84f, 0.14f, 1.21f, 1.29f, 0.62f, 0.56f, 1.20f, 1.27f, 0.62f, 0.56f, pr, pg, pb, mat = 1f)
        // Interior racing seats & roll cage bar hints inside canopy
        b.boxSymmetricX(0.32f, 0.96f, -0.22f, 0.28f, 0.34f, 0.14f, 0.18f, 0.20f, 0.24f, mat = 0f)
        b.box(0f, 1.15f, -0.52f, 0.96f, 0.04f, 0.04f, ar, ag, ab, mat = 4f)

        // Dual GT3 racing stripes across hood, roof, deck
        b.boxSymmetricX(0.16f, 0.72f, 1.62f, 0.14f, 0.026f, 1.46f, ar, ag, ab, mat = 1f)
        b.boxSymmetricX(0.16f, 1.29f, -0.34f, 0.14f, 0.022f, 0.92f, ar, ag, ab, mat = 1f)
        b.boxSymmetricX(0.16f, 0.88f, -2.06f, 0.14f, 0.024f, 0.52f, ar, ag, ab, mat = 1f)

        // Signature tri-bar LED headlights
        for (s in listOf(-1f, 1f)) {
            b.box(s * 0.68f, 0.54f, 2.28f, 0.34f, 0.10f, 0.10f, 0.07f, 0.09f, 0.14f, mat = 3f)
            for (o in listOf(-0.09f, 0f, 0.09f)) {
                b.box(s * (0.68f + o), 0.54f, 2.34f, 0.042f, 0.085f, 0.03f, 0.94f, 0.99f, 1.0f, mat = 2f)
            }
        }

        // Signature tri-bar 3D LED rear taillights + brake flare mesh
        b.box(0f, 0.69f, -2.33f, 1.72f, 0.25f, 0.06f, 0.05f, 0.06f, 0.09f, mat = 0f)
        for (tx in listOf(0.52f, 0.64f, 0.76f, -0.52f, -0.64f, -0.76f)) {
            b.box(tx, 0.69f, -2.365f, 0.072f, 0.20f, 0.038f, 0.96f, 0.08f, 0.10f, mat = 2f)
            br.box(tx, 0.69f, -2.385f, 0.092f, 0.22f, 0.03f, 1.0f, 0.20f, 0.12f, mat = 2f)
        }

        // Deep rear Venturi diffuser & 6 aero fins + quad chrome exhausts
        b.box(0f, 0.27f, -2.32f, 1.62f, 0.28f, 0.16f, 0.05f, 0.06f, 0.08f, mat = 0f)
        for (fx in listOf(-0.68f, -0.42f, -0.15f, 0.15f, 0.42f, 0.68f)) {
            b.box(fx, 0.22f, -2.39f, 0.03f, 0.22f, 0.24f, 0.12f, 0.13f, 0.16f, mat = 0f)
        }
        for (ex in listOf(0.52f, -0.52f, 0.35f, -0.35f)) {
            b.cylinderZ(ex, 0.25f, -2.26f, -2.41f, 0.056f, 0.056f, 12, 0.80f, 0.84f, 0.90f, mat = 4f)
        }
        b.box(0f, 0.56f, -2.35f, 0.60f, 0.17f, 0.04f, 0.10f, 0.11f, 0.14f, mat = 0f)

        buildSpoiler(b, spoilerStyle, wingY = 1.24f, wingZ = -2.14f, span = 2.02f, pr = pr, pg = pg, pb = pb, ar = ar, ag = ag, ab = ab)
    }

    private fun buildAudiR8cSculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        // Low ground-effect sculpted Le Mans LMP prototype hull
        val hull = listOf(
            Slice(-2.42f, 0.20f, 0.88f, 0.42f, 0.96f, 0.64f, 0.92f, 0.70f, 0.72f),
            Slice(-1.82f, 0.15f, 0.98f, 0.38f, 1.04f, 0.66f, 0.98f, 0.72f, 0.76f),
            Slice(-1.12f, 0.14f, 1.00f, 0.36f, 1.06f, 0.64f, 0.98f, 0.68f, 0.72f),
            Slice(-0.22f, 0.14f, 0.92f, 0.34f, 0.98f, 0.58f, 0.90f, 0.60f, 0.66f),
            Slice(0.65f,  0.14f, 0.94f, 0.36f, 1.00f, 0.60f, 0.90f, 0.62f, 0.66f),
            Slice(1.35f,  0.13f, 0.95f, 0.36f, 1.03f, 0.62f, 0.92f, 0.54f, 0.56f),
            Slice(1.98f,  0.12f, 0.88f, 0.30f, 0.94f, 0.50f, 0.82f, 0.42f, 0.48f),
            Slice(2.40f,  0.12f, 0.72f, 0.22f, 0.76f, 0.34f, 0.68f, 0.34f, 0.42f)
        )
        loftSmoothHull(b, hull, pr, pg, pb, mat = 1f)

        // Sculpted sweeping rounded LMP front & rear pontoon fenders
        for (s in listOf(-1f, 1f)) {
            addFenderArch(b, s, 1.37f, 0.34f, 0.36f, 0.20f, 0.18f, pr, pg, pb)
            addFenderArch(b, s, -1.36f, 0.36f, 0.38f, 0.22f, 0.20f, pr, pg, pb)
            // Deep NACA radiator sidepod scoops
            b.box(s * 0.94f, 0.38f, 0.32f, 0.14f, 0.30f, 0.72f, 0.04f, 0.05f, 0.07f, mat = 0f)
            // Heritage accent waist stripe
            b.box(s * 0.98f, 0.24f, -0.08f, 0.03f, 0.09f, 1.88f, ar, ag, ab, mat = 1f)
            // Flush LMP headlights on curved fender pods
            b.box(s * 0.72f, 0.49f, 2.22f, 0.26f, 0.10f, 0.18f, 0.96f, 0.99f, 1.0f, mat = 2f)
        }

        // Front ground-effect carbon splitter
        b.box(0f, 0.10f, 2.40f, 2.02f, 0.042f, 0.36f, 0.06f, 0.07f, 0.09f, mat = 0f)
        b.box(0f, 0.10f, 2.56f, 1.92f, 0.024f, 0.04f, ar, ag, ab, mat = 2f)

        // Iconic bubble-teardrop closed-cockpit glass canopy
        val canopy = listOf(
            Slice(-1.28f, 0.62f, 0.48f, 0.68f, 0.44f, 0.78f, 0.32f, 0.80f, 0.18f),
            Slice(-0.48f, 0.56f, 0.60f, 0.86f, 0.56f, 1.12f, 0.44f, 1.15f, 0.28f),
            Slice(0.28f,  0.54f, 0.60f, 0.86f, 0.56f, 1.10f, 0.42f, 1.13f, 0.26f),
            Slice(1.16f,  0.46f, 0.56f, 0.52f, 0.52f, 0.56f, 0.46f, 0.58f, 0.32f)
        )
        loftSmoothHull(b, canopy, 0.05f, 0.11f, 0.22f, mat = 3f)
        // Painted roof spine + dorsal snorkel air intake + shark fin!
        b.loftBox(-1.95f, 0.22f, 0.68f, 1.18f, 0.06f, 0.03f, 0.68f, 1.16f, 0.22f, 0.18f, pr, pg, pb, mat = 1f)
        b.box(0f, 1.19f, 0.06f, 0.24f, 0.16f, 0.48f, ar, ag, ab, mat = 1f)
        b.box(0f, 1.19f, 0.30f, 0.16f, 0.11f, 0.04f, 0.03f, 0.04f, 0.06f, mat = 0f)
        b.loftBox(-2.22f, -0.58f, 0.68f, 1.02f, 0.025f, 0.015f, 0.72f, 1.16f, 0.03f, 0.015f, ar, ag, ab, mat = 1f)

        // Nose heritage stripe + Audi chrome badge bar
        b.box(0f, 0.46f, 1.78f, 0.24f, 0.028f, 1.24f, ar, ag, ab, mat = 1f)
        b.box(0f, 0.37f, 2.38f, 0.34f, 0.05f, 0.03f, 0.92f, 0.94f, 0.98f, mat = 4f)

        // Rear Venturi diffuser + full-width Le Mans glowing LED tail bar
        b.box(0f, 0.24f, -2.40f, 1.78f, 0.28f, 0.16f, 0.05f, 0.06f, 0.08f, mat = 0f)
        for (fx in listOf(-0.72f, -0.42f, -0.14f, 0.14f, 0.42f, 0.72f)) {
            b.box(fx, 0.20f, -2.46f, 0.032f, 0.24f, 0.22f, 0.12f, 0.13f, 0.16f, mat = 0f)
        }
        b.box(0f, 0.61f, -2.42f, 1.70f, 0.075f, 0.04f, 0.96f, 0.08f, 0.10f, mat = 2f)
        br.box(0f, 0.61f, -2.44f, 1.76f, 0.105f, 0.035f, 1.0f, 0.20f, 0.12f, mat = 2f)
        // Twin center-exit prototype exhausts
        b.cylinderZ(0.29f, 0.31f, -2.32f, -2.46f, 0.064f, 0.064f, 12, 0.84f, 0.86f, 0.90f, mat = 4f)
        b.cylinderZ(-0.29f, 0.31f, -2.32f, -2.46f, 0.064f, 0.064f, 12, 0.84f, 0.86f, 0.90f, mat = 4f)
        b.box(0f, 0.49f, -2.42f, 0.56f, 0.16f, 0.04f, 0.10f, 0.11f, 0.14f, mat = 0f)

        buildSpoiler(b, spoilerStyle, wingY = 1.06f, wingZ = -2.20f, span = 2.02f, pr = pr, pg = pg, pb = pb, ar = ar, ag = ag, ab = ab)
    }

    private fun buildAudi90ImsaSculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        // Classic widebody flared 1989 Audi 90 Quattro IMSA GTO sedan hull
        val hull = listOf(
            Slice(-2.26f, 0.24f, 0.90f, 0.56f, 0.96f, 0.82f, 0.92f, 0.88f, 0.80f),
            Slice(-1.75f, 0.20f, 0.96f, 0.54f, 1.04f, 0.86f, 0.96f, 0.90f, 0.82f),
            Slice(-1.05f, 0.18f, 0.98f, 0.52f, 1.06f, 0.86f, 0.96f, 0.89f, 0.82f),
            Slice(0.15f,  0.18f, 0.94f, 0.52f, 0.99f, 0.85f, 0.92f, 0.87f, 0.82f),
            Slice(1.15f,  0.18f, 0.96f, 0.52f, 1.04f, 0.82f, 0.94f, 0.83f, 0.80f),
            Slice(1.88f,  0.18f, 0.94f, 0.48f, 0.98f, 0.76f, 0.90f, 0.77f, 0.76f),
            Slice(2.26f,  0.18f, 0.88f, 0.44f, 0.92f, 0.70f, 0.86f, 0.72f, 0.72f)
        )
        loftSmoothHull(b, hull, pr, pg, pb, mat = 1f)

        // Boxy flared IMSA wheel arches + side exhaust dumps + heritage Audi Sport stripes
        for (s in listOf(-1f, 1f)) {
            addFenderArch(b, s, 1.34f, 0.35f, 0.37f, 0.24f, 0.19f, pr, pg, pb, isBoxy = true)
            addFenderArch(b, s, -1.32f, 0.36f, 0.38f, 0.25f, 0.20f, pr, pg, pb, isBoxy = true)
            // Classic Audi Sport diagonal heritage stripes (Red / Grey / Charcoal)
            b.box(s * 0.985f, 0.52f, 0.04f, 0.025f, 0.16f, 1.88f, 0.88f, 0.10f, 0.12f, mat = 1f)
            b.box(s * 0.985f, 0.35f, 0.04f, 0.025f, 0.11f, 1.88f, 0.42f, 0.44f, 0.48f, mat = 1f)
            b.box(s * 0.985f, 0.22f, 0.04f, 0.025f, 0.09f, 1.88f, 0.13f, 0.14f, 0.16f, mat = 0f)
            // Fender exit cooling louvers
            b.box(s * 1.03f, 0.50f, 0.80f, 0.05f, 0.32f, 0.18f, 0.06f, 0.07f, 0.09f, mat = 0f)
            // Side-exit turbo exhaust dump pipe
            b.box(s * 1.05f, 0.22f, -0.35f, 0.09f, 0.07f, 0.44f, 0.80f, 0.82f, 0.86f, mat = 4f)
            // Mirrors
            b.box(s * 0.96f, 0.94f, 0.48f, 0.18f, 0.085f, 0.12f, 0.88f, 0.10f, 0.12f, mat = 1f)
        }

        // Front deep intercooler chin spoiler & exposed radiator core
        b.box(0f, 0.16f, 2.28f, 1.98f, 0.14f, 0.24f, ar, ag, ab, mat = 1f)
        b.box(0f, 0.35f, 2.28f, 0.98f, 0.24f, 0.09f, 0.22f, 0.24f, 0.28f, mat = 4f)
        b.box(0f, 0.38f, 2.32f, 0.90f, 0.04f, 0.03f, 0.05f, 0.06f, 0.08f, mat = 0f)
        b.box(0f, 0.29f, 2.32f, 0.90f, 0.04f, 0.03f, 0.05f, 0.06f, 0.08f, mat = 0f)
        // Hood heritage bands
        b.box(0f, 0.83f, 1.52f, 0.38f, 0.025f, 1.38f, 0.88f, 0.10f, 0.12f, mat = 1f)
        b.box(0.29f, 0.83f, 1.52f, 0.18f, 0.025f, 1.38f, 0.42f, 0.44f, 0.48f, mat = 1f)
        b.box(-0.29f, 0.83f, 1.52f, 0.18f, 0.025f, 1.38f, 0.13f, 0.14f, 0.16f, mat = 0f)

        // Upright touring sedan greenhouse cabin + roll cage
        val cabin = listOf(
            Slice(-1.44f, 0.88f, 0.80f, 0.92f, 0.76f, 1.00f, 0.74f, 1.02f, 0.68f),
            Slice(-0.88f, 0.88f, 0.82f, 1.16f, 0.76f, 1.38f, 0.70f, 1.40f, 0.62f),
            Slice(0.38f,  0.86f, 0.82f, 1.14f, 0.76f, 1.36f, 0.70f, 1.38f, 0.62f),
            Slice(0.90f,  0.82f, 0.80f, 0.86f, 0.76f, 0.88f, 0.74f, 0.90f, 0.66f)
        )
        loftSmoothHull(b, cabin, 0.06f, 0.12f, 0.22f, mat = 3f)
        b.loftBox(-0.90f, 0.40f, 1.36f, 1.42f, 0.70f, 0.64f, 1.34f, 1.40f, 0.70f, 0.64f, pr, pg, pb, mat = 1f)
        // Red Audi Sport windshield sun-banner
        b.box(0f, 1.34f, 0.44f, 1.40f, 0.09f, 0.12f, 0.88f, 0.10f, 0.12f, mat = 1f)
        // Roll cage visible inside
        b.box(0f, 1.24f, -0.45f, 1.04f, 0.04f, 0.04f, 0.92f, 0.94f, 0.98f, mat = 4f)

        // Classic quad rectangular headlights + amber fog lamps + chrome quattro rings bar
        b.box(0f, 0.62f, 2.26f, 1.78f, 0.20f, 0.06f, 0.07f, 0.08f, 0.11f, mat = 0f)
        b.boxSymmetricX(0.60f, 0.62f, 2.295f, 0.34f, 0.13f, 0.04f, 1.0f, 0.96f, 0.82f, mat = 2f)
        b.boxSymmetricX(0.84f, 0.62f, 2.295f, 0.10f, 0.13f, 0.04f, 1.0f, 0.56f, 0.06f, mat = 2f)
        b.box(0f, 0.62f, 2.30f, 0.36f, 0.065f, 0.03f, 0.94f, 0.96f, 1.0f, mat = 4f)

        // Full-width classic Audi 90 red taillight bar
        b.box(0f, 0.72f, -2.25f, 1.78f, 0.19f, 0.06f, 0.68f, 0.05f, 0.08f, mat = 1f)
        b.boxSymmetricX(0.64f, 0.72f, -2.285f, 0.42f, 0.14f, 0.035f, 0.96f, 0.10f, 0.10f, mat = 2f)
        br.boxSymmetricX(0.64f, 0.72f, -2.305f, 0.48f, 0.16f, 0.03f, 1.0f, 0.20f, 0.10f, mat = 2f)
        b.box(0f, 0.30f, -2.26f, 1.88f, 0.24f, 0.12f, 0.11f, 0.12f, 0.15f, mat = 0f)
        b.cylinderZ(0.68f, 0.25f, -2.14f, -2.32f, 0.058f, 0.058f, 12, 0.78f, 0.80f, 0.85f, mat = 4f)
        b.cylinderZ(-0.68f, 0.25f, -2.14f, -2.32f, 0.058f, 0.058f, 12, 0.78f, 0.80f, 0.85f, mat = 4f)
        b.box(0f, 0.58f, -2.26f, 0.58f, 0.17f, 0.04f, 0.10f, 0.11f, 0.14f, mat = 0f)

        buildSpoiler(b, spoilerStyle, wingY = 1.29f, wingZ = -2.02f, span = 1.98f, pr = pr, pg = pg, pb = pb, ar = 0.88f, ag = 0.10f, ab = 0.12f)
    }

    /**
     * Sculpted 2026 Scuderia Ferrari SF-26 Formula 1 open-wheel car:
     * low Venturi ground-effect floor, narrow monocoque nose cone, swept multi-element front wing,
     * undercut sidepods, halo titanium cockpit arch, driver helmet, airbox intake, shark fin,
     * DRS twin-element rear wing, central FIA flashing rain light, and exposed double-wishbone arms.
     */
    private fun buildFerrariSf26Sculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        // Slim sculpted carbon ground-effect floor plank & bargeboards
        b.box(0f, 0.08f, -0.18f, 1.72f, 0.042f, 3.02f, 0.05f, 0.06f, 0.08f, mat = 0f)
        b.boxSymmetricX(0.84f, 0.11f, -0.18f, 0.04f, 0.075f, 2.94f, 0.09f, 0.10f, 0.13f, mat = 0f)
        b.boxSymmetricX(0.865f, 0.11f, -0.25f, 0.015f, 0.025f, 2.55f, ar, ag, ab, mat = 2f)

        // Central tapered F1 monocoque survival cell & sculpted nose cone
        val monocoque = listOf(
            Slice(-2.12f, 0.18f, 0.24f, 0.34f, 0.30f, 0.56f, 0.24f, 0.68f, 0.14f),
            Slice(-1.45f, 0.16f, 0.34f, 0.38f, 0.42f, 0.68f, 0.32f, 0.80f, 0.18f),
            Slice(-0.62f, 0.14f, 0.36f, 0.42f, 0.44f, 0.64f, 0.36f, 0.72f, 0.24f),
            Slice(0.28f,  0.14f, 0.34f, 0.40f, 0.38f, 0.56f, 0.32f, 0.60f, 0.26f),
            Slice(1.05f,  0.15f, 0.26f, 0.32f, 0.28f, 0.44f, 0.24f, 0.47f, 0.19f),
            Slice(1.88f,  0.15f, 0.17f, 0.25f, 0.18f, 0.32f, 0.15f, 0.34f, 0.12f),
            Slice(2.58f,  0.13f, 0.11f, 0.18f, 0.12f, 0.22f, 0.10f, 0.23f, 0.08f)
        )
        loftSmoothHull(b, monocoque, pr, pg, pb, mat = 1f)

        // Nose white Scuderia stripe & racing number crest plate (#16 / #44 accent)
        b.box(0f, 0.38f, 1.56f, 0.24f, 0.024f, 0.96f, ar, ag, ab, mat = 1f)
        b.box(0f, 0.27f, 2.38f, 0.16f, 0.022f, 0.36f, 1.0f, 0.82f, 0.05f, mat = 1f)

        // Sculpted undercut aerodynamic sidepods (Rosso Corsa with white HP-inspired band)
        for (s in listOf(-1f, 1f)) {
            val sidepod = listOf(
                Slice(-1.58f, 0.16f, 0.44f, 0.26f, 0.48f, 0.44f, 0.42f, 0.52f, 0.34f),
                Slice(-0.88f, 0.18f, 0.62f, 0.34f, 0.72f, 0.56f, 0.64f, 0.62f, 0.44f),
                Slice(-0.18f, 0.20f, 0.68f, 0.36f, 0.76f, 0.58f, 0.68f, 0.63f, 0.46f),
                Slice(0.42f,  0.22f, 0.60f, 0.38f, 0.68f, 0.56f, 0.62f, 0.60f, 0.44f)
            )
            // Shift sidepod symmetrically outward
            b.loftBox(-1.56f, 0.38f, 0.18f, 0.54f, 0.16f, 0.14f, 0.22f, 0.60f, 0.34f, 0.30f, pr, pg, pb, mat = 1f, cx = s * 0.48f)
            b.loftBox(0.38f, 0.58f, 0.24f, 0.59f, 0.34f, 0.30f, 0.30f, 0.55f, 0.26f, 0.22f, 0.04f, 0.05f, 0.07f, mat = 0f, cx = s * 0.48f)
            // White & yellow SF-26 flank livery accent stripe
            b.box(s * 0.76f, 0.45f, -0.32f, 0.03f, 0.095f, 1.44f, ar, ag, ab, mat = 1f)
            b.box(s * 0.77f, 0.37f, -0.32f, 0.02f, 0.03f, 1.38f, 1.0f, 0.84f, 0.05f, mat = 1f)
            // Cooling louver dark slots on top of sidepod
            for (lz in listOf(-0.12f, -0.30f, -0.48f, -0.66f)) {
                b.box(s * 0.50f, 0.59f, lz, 0.24f, 0.025f, 0.06f, 0.05f, 0.06f, 0.08f, mat = 0f)
            }
            // Sidepod mirror & aero vane
            b.box(s * 0.64f, 0.65f, 0.34f, 0.20f, 0.032f, 0.06f, 0.07f, 0.08f, 0.11f, mat = 0f)
            b.box(s * 0.73f, 0.69f, 0.34f, 0.12f, 0.065f, 0.10f, pr, pg, pb, mat = 1f)

            // Exposed carbon double-wishbone front suspension arms
            b.box(s * 0.58f, 0.43f, 1.56f, 0.74f, 0.028f, 0.07f, 0.08f, 0.09f, 0.12f, mat = 0f)
            b.box(s * 0.58f, 0.26f, 1.56f, 0.74f, 0.028f, 0.07f, 0.08f, 0.09f, 0.12f, mat = 0f)
            b.box(s * 0.56f, 0.35f, 1.36f, 0.70f, 0.024f, 0.06f, 0.08f, 0.09f, 0.12f, mat = 0f)
            // Exposed rear pushrod suspension arms
            b.box(s * 0.58f, 0.46f, -1.52f, 0.78f, 0.032f, 0.08f, 0.08f, 0.09f, 0.12f, mat = 0f)
            b.box(s * 0.58f, 0.26f, -1.52f, 0.78f, 0.032f, 0.08f, 0.08f, 0.09f, 0.12f, mat = 0f)
            // Front brake wheel brow / wake deflector
            b.box(s * 0.79f, 0.56f, 1.62f, 0.04f, 0.22f, 0.42f, 0.07f, 0.08f, 0.11f, mat = 0f)
            // Ignore unused sidepod list warning by consuming its bounds cleanly via subtle undercut lip
            if (sidepod.isNotEmpty()) {
                b.box(s * 0.66f, 0.14f, -0.45f, 0.24f, 0.03f, 1.85f, pr * 0.85f, pg * 0.85f, pb * 0.85f, mat = 1f)
            }
        }

        // Wide multi-element 2026 Formula 1 front wing & endplates
        b.box(0f, 0.13f, 2.48f, 1.98f, 0.038f, 0.36f, 0.06f, 0.07f, 0.09f, mat = 0f)
        b.box(0f, 0.17f, 2.38f, 1.92f, 0.034f, 0.22f, pr, pg, pb, mat = 1f)
        b.box(0f, 0.21f, 2.28f, 1.84f, 0.028f, 0.14f, ar, ag, ab, mat = 1f)
        for (s in listOf(-1f, 1f)) {
            b.box(s * 0.99f, 0.27f, 2.40f, 0.045f, 0.30f, 0.48f, pr, pg, pb, mat = 1f)
            b.box(s * 1.015f, 0.32f, 2.40f, 0.015f, 0.08f, 0.44f, ar, ag, ab, mat = 1f)
        }

        // Open cockpit tub, racing seat, driver helmet & titanium HALO arch
        b.box(0f, 0.56f, 0.12f, 0.44f, 0.22f, 0.78f, 0.04f, 0.05f, 0.07f, mat = 0f)
        // Driver helmet (Scuderia red/yellow) + reflective dark visor
        b.cylinderY(0f, 0.58f, 0.84f, -0.02f, 0.14f, 0.13f, 12, 0.98f, 0.82f, 0.05f, mat = 1f)
        b.box(0f, 0.74f, 0.09f, 0.21f, 0.085f, 0.07f, 0.06f, 0.14f, 0.28f, mat = 3f)
        // Halo central pillar + curved cockpit hoop
        b.box(0f, 0.72f, 0.44f, 0.055f, 0.30f, 0.07f, 0.10f, 0.11f, 0.14f, mat = 0f)
        b.box(0f, 0.87f, 0.14f, 0.52f, 0.055f, 0.54f, 0.11f, 0.12f, 0.16f, mat = 0f)
        b.boxSymmetricX(0.24f, 0.77f, -0.18f, 0.05f, 0.24f, 0.09f, pr, pg, pb, mat = 1f)

        // Tall triangular roll-hoop airbox intake + dorsal engine cover shark fin
        b.loftBox(-1.62f, -0.20f, 0.58f, 1.00f, 0.18f, 0.08f, 0.62f, 1.04f, 0.24f, 0.16f, pr, pg, pb, mat = 1f)
        b.box(0f, 0.98f, -0.18f, 0.22f, 0.16f, 0.06f, 0.03f, 0.04f, 0.06f, mat = 0f)
        b.box(0f, 1.07f, -0.24f, 0.18f, 0.04f, 0.18f, 1.0f, 0.84f, 0.05f, mat = 1f) // T-Cam pod
        // Glossy shark fin running cleanly to the rear wing
        b.loftBox(-2.12f, -0.78f, 0.56f, 0.90f, 0.03f, 0.02f, 0.64f, 0.98f, 0.035f, 0.02f, ar, ag, ab, mat = 1f)
        b.box(0f, 0.78f, -1.42f, 0.05f, 0.16f, 0.72f, pr, pg, pb, mat = 1f)

        // Rear diffuser channels + central F1 exhaust + FIA rain/brake LED bar
        b.box(0f, 0.22f, -2.20f, 1.38f, 0.22f, 0.34f, 0.05f, 0.06f, 0.08f, mat = 0f)
        for (fx in listOf(-0.56f, -0.32f, -0.11f, 0.11f, 0.32f, 0.56f)) {
            b.box(fx, 0.20f, -2.30f, 0.028f, 0.18f, 0.24f, 0.12f, 0.13f, 0.16f, mat = 0f)
        }
        b.cylinderZ(0f, 0.38f, -2.06f, -2.32f, 0.078f, 0.072f, 14, 0.76f, 0.79f, 0.85f, mat = 4f)
        // Iconic flashing vertical FIA rain light + brake flare
        b.box(0f, 0.30f, -2.38f, 0.08f, 0.22f, 0.045f, 0.98f, 0.06f, 0.08f, mat = 2f)
        br.box(0f, 0.30f, -2.41f, 0.14f, 0.26f, 0.045f, 1.0f, 0.18f, 0.10f, mat = 2f)

        // Iconic 2026 Ferrari SF-26 DRS high-downforce rear wing
        when (spoilerStyle) {
            SpoilerStyle.NONE -> {
                // Keep subtle F1 beam wing so car still reads as Formula 1
                b.box(0f, 0.52f, -2.22f, 1.36f, 0.04f, 0.22f, 0.07f, 0.08f, 0.11f, mat = 0f)
            }
            else -> {
                // Twin swan-neck pylons
                b.boxSymmetricX(0.11f, 0.72f, -2.14f, 0.04f, 0.54f, 0.22f, 0.07f, 0.08f, 0.11f, mat = 0f)
                // Main lower beam wing
                b.box(0f, 0.52f, -2.22f, 1.48f, 0.04f, 0.22f, 0.08f, 0.09f, 0.12f, mat = 0f)
                // Main plane & upper DRS flap
                b.box(0f, 0.98f, -2.24f, 1.72f, 0.055f, 0.34f, pr, pg, pb, mat = 1f)
                b.box(0f, 1.11f, -2.32f, 1.72f, 0.042f, 0.22f, ar, ag, ab, mat = 1f)
                // Central DRS actuator pod
                b.box(0f, 1.04f, -2.22f, 0.09f, 0.14f, 0.24f, 0.08f, 0.09f, 0.12f, mat = 0f)
                // Sculpted F1 endplates with Ferrari red & white strip + vertical rear LED strip
                for (s in listOf(-1f, 1f)) {
                    b.box(s * 0.87f, 0.84f, -2.26f, 0.042f, 0.62f, 0.44f, pr, pg, pb, mat = 1f)
                    b.box(s * 0.895f, 0.92f, -2.26f, 0.015f, 0.14f, 0.38f, ar, ag, ab, mat = 1f)
                    b.box(s * 0.87f, 0.82f, -2.49f, 0.036f, 0.42f, 0.03f, 0.98f, 0.08f, 0.10f, mat = 2f)
                    br.box(s * 0.87f, 0.82f, -2.51f, 0.055f, 0.46f, 0.03f, 1.0f, 0.22f, 0.12f, mat = 2f)
                }
            }
        }
    }

    /**
     * Apex Hyper V12 — razor-low mid-engine wedge hypercar with glowing LED blade nose,
     * deep side intake channels, V12 louver spine, and high-mounted titanium dual cannons.
     */
    private fun buildApexHyperV12Sculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        val hull = listOf(
            Slice(-2.42f, 0.22f, 0.96f, 0.44f, 1.06f, 0.72f, 0.98f, 0.76f, 0.78f),
            Slice(-1.82f, 0.16f, 1.04f, 0.40f, 1.12f, 0.76f, 1.04f, 0.80f, 0.82f),
            Slice(-1.08f, 0.14f, 0.98f, 0.38f, 1.02f, 0.73f, 0.94f, 0.77f, 0.72f),
            Slice(-0.20f, 0.14f, 0.96f, 0.36f, 1.00f, 0.70f, 0.92f, 0.74f, 0.70f),
            Slice(0.68f,  0.14f, 1.00f, 0.36f, 1.04f, 0.72f, 0.96f, 0.72f, 0.68f),
            Slice(1.45f,  0.13f, 0.98f, 0.34f, 1.04f, 0.64f, 0.92f, 0.61f, 0.60f),
            Slice(2.08f,  0.12f, 0.90f, 0.28f, 0.92f, 0.47f, 0.82f, 0.46f, 0.48f),
            Slice(2.44f,  0.11f, 0.74f, 0.24f, 0.76f, 0.36f, 0.66f, 0.36f, 0.38f)
        )
        loftSmoothHull(b, hull, pr, pg, pb, mat = 1f)

        // Low stealth fighter glass canopy
        val canopy = listOf(
            Slice(-1.42f, 0.76f, 0.66f, 0.84f, 0.62f, 0.90f, 0.50f, 0.92f, 0.38f),
            Slice(-0.52f, 0.74f, 0.76f, 0.98f, 0.68f, 1.12f, 0.52f, 1.15f, 0.36f),
            Slice(0.32f,  0.71f, 0.76f, 0.95f, 0.66f, 1.09f, 0.50f, 1.12f, 0.36f),
            Slice(1.12f,  0.66f, 0.70f, 0.70f, 0.62f, 0.72f, 0.54f, 0.72f, 0.40f)
        )
        loftSmoothHull(b, canopy, 0.05f, 0.11f, 0.20f, mat = 3f)

        // Painted carbon roof spine & V12 engine bay louvers
        b.box(0f, 1.13f, -0.18f, 0.58f, 0.045f, 1.08f, 0.08f, 0.09f, 0.12f, mat = 0f)
        b.box(0f, 1.03f, -1.06f, 0.42f, 0.06f, 0.96f, pr, pg, pb, mat = 1f)
        for (i in 0..4) {
            val lz = -0.82f - i * 0.22f
            b.box(0f, 0.84f - i * 0.02f, lz, 0.88f, 0.03f, 0.09f, 0.08f, 0.09f, 0.12f, mat = 0f)
        }

        // Flared hypercar wheel arches, deep side aero blades & glowing accents
        for (s in listOf(-1f, 1f)) {
            addFenderArch(b, s, 1.44f, 0.35f, 0.37f, 0.24f, 0.16f, pr, pg, pb)
            addFenderArch(b, s, -1.42f, 0.37f, 0.39f, 0.29f, 0.18f, pr, pg, pb)
            b.box(s * 1.04f, 0.14f, 0.0f, 0.18f, 0.055f, 2.28f, 0.07f, 0.08f, 0.10f, mat = 0f)
            b.box(s * 1.12f, 0.14f, 0.0f, 0.025f, 0.025f, 2.18f, ar, ag, ab, mat = 2f)
            // Side intake scoop blade
            b.box(s * 0.97f, 0.52f, -0.58f, 0.14f, 0.34f, 0.58f, 0.05f, 0.06f, 0.08f, mat = 0f)
            b.box(s * 1.05f, 0.54f, -0.44f, 0.03f, 0.30f, 0.12f, ar, ag, ab, mat = 1f)
            // Razor aero mirrors on thin stalks
            b.box(s * 0.84f, 0.84f, 0.52f, 0.12f, 0.03f, 0.06f, 0.08f, 0.09f, 0.12f, mat = 0f)
            b.box(s * 0.94f, 0.87f, 0.50f, 0.19f, 0.06f, 0.12f, ar, ag, ab, mat = 1f)
            // Y-shaped hypercar headlights
            b.box(s * 0.68f, 0.43f, 2.18f, 0.26f, 0.045f, 0.36f, 0.92f, 0.98f, 1.0f, mat = 2f)
            b.box(s * 0.72f, 0.39f, 2.34f, 0.18f, 0.03f, 0.05f, ar, ag, ab, mat = 2f)
        }

        // Front carbon triple-splitter + cyan glow strip
        b.box(0f, 0.10f, 2.46f, 2.08f, 0.042f, 0.42f, 0.06f, 0.07f, 0.09f, mat = 0f)
        b.box(0f, 0.10f, 2.66f, 2.00f, 0.024f, 0.04f, ar, ag, ab, mat = 2f)
        b.box(0f, 0.24f, 2.42f, 1.32f, 0.16f, 0.09f, 0.04f, 0.05f, 0.07f, mat = 0f)

        // Full-width laser taillight bar + high dual titanium exhaust cannons
        b.box(0f, 0.68f, -2.43f, 1.88f, 0.05f, 0.04f, 0.98f, 0.06f, 0.12f, mat = 2f)
        br.box(0f, 0.68f, -2.46f, 1.94f, 0.09f, 0.05f, 1.0f, 0.20f, 0.12f, mat = 2f)
        b.cylinderZ(0.20f, 0.56f, -2.28f, -2.45f, 0.085f, 0.078f, 12, 0.76f, 0.80f, 0.88f, mat = 4f)
        b.cylinderZ(-0.20f, 0.56f, -2.28f, -2.45f, 0.085f, 0.078f, 12, 0.76f, 0.80f, 0.88f, mat = 4f)

        // Aggressive rear diffuser with 6 carbon strakes
        b.box(0f, 0.18f, -2.36f, 1.96f, 0.22f, 0.24f, 0.05f, 0.06f, 0.08f, mat = 0f)
        for (fx in listOf(-0.68f, -0.40f, -0.14f, 0.14f, 0.40f, 0.68f)) {
            b.box(fx, 0.22f, -2.47f, 0.03f, 0.24f, 0.16f, 0.09f, 0.10f, 0.13f, mat = 0f)
        }

        buildSpoiler(b, spoilerStyle, 1.16f, -2.26f, 2.04f, pr, pg, pb, ar, ag, ab)
    }

    /**
     * Titan Le Mans P1 — closed-cockpit LMP1 endurance prototype featuring high pontoon
     * front fenders, fighter teardrop bubble canopy, full dorsal shark fin, and deep aero tunnels.
     */
    private fun buildTitanPrototypeSculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        val hull = listOf(
            Slice(-2.46f, 0.20f, 0.94f, 0.42f, 1.04f, 0.68f, 0.98f, 0.70f, 0.72f),
            Slice(-1.82f, 0.16f, 1.02f, 0.40f, 1.10f, 0.74f, 1.04f, 0.76f, 0.78f),
            Slice(-0.88f, 0.14f, 0.98f, 0.36f, 1.04f, 0.70f, 0.94f, 0.72f, 0.66f),
            Slice(0.24f,  0.14f, 0.98f, 0.36f, 1.04f, 0.70f, 0.94f, 0.72f, 0.66f),
            Slice(1.18f,  0.14f, 1.00f, 0.40f, 1.08f, 0.76f, 0.96f, 0.70f, 0.62f),
            Slice(1.94f,  0.14f, 0.94f, 0.38f, 1.00f, 0.66f, 0.88f, 0.56f, 0.50f),
            Slice(2.48f,  0.12f, 0.78f, 0.26f, 0.82f, 0.42f, 0.72f, 0.42f, 0.40f)
        )
        loftSmoothHull(b, hull, pr, pg, pb, mat = 1f)

        // Endurance teardrop bubble cockpit
        val bubble = listOf(
            Slice(-1.10f, 0.70f, 0.52f, 0.88f, 0.48f, 1.04f, 0.38f, 1.08f, 0.28f),
            Slice(-0.35f, 0.72f, 0.60f, 0.98f, 0.54f, 1.16f, 0.42f, 1.20f, 0.30f),
            Slice(0.45f,  0.70f, 0.58f, 0.94f, 0.52f, 1.10f, 0.40f, 1.14f, 0.28f),
            Slice(1.18f,  0.64f, 0.48f, 0.70f, 0.42f, 0.74f, 0.34f, 0.75f, 0.26f)
        )
        loftSmoothHull(b, bubble, 0.05f, 0.10f, 0.18f, mat = 3f)

        // Iconic LMP1 dorsal shark fin running from cockpit to rear wing!
        b.box(0f, 1.12f, -1.28f, 0.048f, 0.56f, 2.04f, ar, ag, ab, mat = 1f)
        b.box(0f, 1.22f, -1.28f, 0.058f, 0.09f, 1.98f, pr, pg, pb, mat = 1f)
        // Roof endurance camera & airbox scoop
        b.box(0f, 1.26f, -0.18f, 0.30f, 0.18f, 0.58f, 0.07f, 0.08f, 0.10f, mat = 0f)
        b.box(0f, 1.26f, 0.12f, 0.22f, 0.12f, 0.05f, 0.03f, 0.04f, 0.06f, mat = 0f)

        // Sculpted pontoon wheel pods + endurance LED headlights + side aero ducts
        for (s in listOf(-1f, 1f)) {
            addFenderArch(b, s, 1.48f, 0.35f, 0.37f, 0.26f, 0.18f, pr, pg, pb)
            addFenderArch(b, s, -1.46f, 0.37f, 0.39f, 0.28f, 0.19f, pr, pg, pb)
            // High LMP1 front pontoon nose block
            b.box(s * 0.78f, 0.56f, 1.68f, 0.44f, 0.30f, 1.10f, pr, pg, pb, mat = 1f)
            b.box(s * 0.78f, 0.58f, 2.24f, 0.28f, 0.16f, 0.10f, 0.96f, 0.98f, 1.0f, mat = 2f)
            b.box(s * 0.78f, 0.72f, 1.68f, 0.42f, 0.03f, 0.62f, ar, ag, ab, mat = 1f)
            // Carbon side skirt with racing accent stripe
            b.box(s * 1.05f, 0.14f, 0.0f, 0.18f, 0.06f, 2.30f, 0.06f, 0.07f, 0.09f, mat = 0f)
            b.box(s * 1.13f, 0.14f, 0.0f, 0.025f, 0.03f, 2.20f, ar, ag, ab, mat = 2f)
            // Endurance dive planes
            b.box(s * 0.98f, 0.29f, 2.26f, 0.22f, 0.03f, 0.34f, 0.07f, 0.08f, 0.10f, mat = 0f)
            // Rear vertical fin taillights
            b.box(s * 0.90f, 0.58f, -2.47f, 0.07f, 0.38f, 0.05f, 0.98f, 0.08f, 0.10f, mat = 2f)
            br.box(s * 0.90f, 0.58f, -2.50f, 0.11f, 0.42f, 0.05f, 1.0f, 0.20f, 0.12f, mat = 2f)
        }

        // Front nose splitter
        b.box(0f, 0.10f, 2.52f, 2.12f, 0.045f, 0.48f, 0.06f, 0.07f, 0.09f, mat = 0f)
        // Rear diffuser & center exhausts
        b.box(0f, 0.20f, -2.40f, 2.02f, 0.24f, 0.24f, 0.05f, 0.06f, 0.08f, mat = 0f)
        b.cylinderZ(0.32f, 0.34f, -2.30f, -2.49f, 0.075f, 0.070f, 12, 0.78f, 0.80f, 0.86f, mat = 4f)
        b.cylinderZ(-0.32f, 0.34f, -2.30f, -2.49f, 0.075f, 0.070f, 12, 0.78f, 0.80f, 0.86f, mat = 4f)

        buildSpoiler(b, spoilerStyle, 1.18f, -2.32f, 2.08f, pr, pg, pb, ar, ag, ab)
    }

    /**
     * Shadow Track RS — stealth widebody track coupe with roof snorkel air intake,
     * aggressive amber-trimmed carbon aero, hood extractors, and twin-element GT wing.
     */
    private fun buildShadowTrackRsSculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        val hull = listOf(
            Slice(-2.36f, 0.24f, 0.88f, 0.54f, 0.98f, 0.78f, 0.90f, 0.84f, 0.70f),
            Slice(-1.78f, 0.19f, 0.98f, 0.50f, 1.06f, 0.82f, 0.98f, 0.86f, 0.74f),
            Slice(-1.10f, 0.17f, 1.00f, 0.46f, 1.08f, 0.82f, 0.98f, 0.84f, 0.74f),
            Slice(-0.20f, 0.17f, 0.95f, 0.44f, 1.02f, 0.79f, 0.93f, 0.81f, 0.74f),
            Slice(0.66f,  0.17f, 0.96f, 0.44f, 1.04f, 0.78f, 0.94f, 0.79f, 0.72f),
            Slice(1.42f,  0.17f, 0.96f, 0.44f, 1.03f, 0.73f, 0.92f, 0.73f, 0.66f),
            Slice(2.06f,  0.15f, 0.88f, 0.36f, 0.92f, 0.57f, 0.82f, 0.58f, 0.56f),
            Slice(2.40f,  0.15f, 0.76f, 0.32f, 0.80f, 0.49f, 0.70f, 0.50f, 0.46f)
        )
        loftSmoothHull(b, hull, pr, pg, pb, mat = 1f)

        // Wide track glasshouse
        val cabin = listOf(
            Slice(-1.68f, 0.82f, 0.72f, 0.86f, 0.68f, 0.88f, 0.62f, 0.90f, 0.52f),
            Slice(-0.78f, 0.82f, 0.76f, 1.06f, 0.70f, 1.24f, 0.60f, 1.27f, 0.46f),
            Slice(0.12f,  0.80f, 0.78f, 1.05f, 0.70f, 1.23f, 0.60f, 1.26f, 0.46f),
            Slice(0.98f,  0.76f, 0.74f, 0.80f, 0.70f, 0.83f, 0.64f, 0.84f, 0.50f)
        )
        loftSmoothHull(b, cabin, 0.05f, 0.10f, 0.18f, mat = 3f)

        // Roof panel + aggressive motorsport roof snorkel scoop
        b.loftBox(-0.82f, 0.18f, 1.22f, 1.29f, 0.60f, 0.54f, 1.21f, 1.28f, 0.60f, 0.54f, pr, pg, pb, mat = 1f)
        b.box(0f, 1.32f, -0.24f, 0.28f, 0.14f, 0.72f, 0.07f, 0.08f, 0.10f, mat = 0f)
        b.box(0f, 1.32f, 0.14f, 0.20f, 0.09f, 0.05f, ar, ag, ab, mat = 2f)

        // Hood accent racing stripe & twin extractor ducts
        b.box(0f, 0.71f, 1.56f, 0.34f, 0.03f, 1.26f, ar, ag, ab, mat = 1f)
        b.boxSymmetricX(0.40f, 0.70f, 1.62f, 0.22f, 0.035f, 0.42f, 0.05f, 0.06f, 0.08f, mat = 0f)

        for (s in listOf(-1f, 1f)) {
            addFenderArch(b, s, 1.36f, 0.36f, 0.38f, 0.24f, 0.17f, pr, pg, pb)
            addFenderArch(b, s, -1.35f, 0.38f, 0.40f, 0.27f, 0.19f, pr, pg, pb)
            b.box(s * 1.04f, 0.16f, 0.0f, 0.16f, 0.07f, 2.08f, 0.06f, 0.07f, 0.09f, mat = 0f)
            b.box(s * 1.11f, 0.16f, 0.0f, 0.025f, 0.025f, 1.98f, ar, ag, ab, mat = 2f)
            // Front louver gill strip
            b.box(s * 1.00f, 0.56f, 0.90f, 0.05f, 0.26f, 0.18f, ar, ag, ab, mat = 1f)
            // Aero mirrors
            b.box(s * 0.86f, 0.88f, 0.46f, 0.11f, 0.038f, 0.07f, 0.07f, 0.08f, 0.11f, mat = 0f)
            b.box(s * 0.96f, 0.91f, 0.45f, 0.20f, 0.075f, 0.13f, ar, ag, ab, mat = 1f)
            // Aggressive angry LED headlights
            b.box(s * 0.66f, 0.48f, 2.28f, 0.30f, 0.075f, 0.24f, 0.96f, 0.98f, 1.0f, mat = 2f)
            b.box(s * 0.66f, 0.44f, 2.38f, 0.24f, 0.025f, 0.05f, ar, ag, ab, mat = 2f)
        }

        // Front carbon splitter + bumper intakes
        b.box(0f, 0.11f, 2.44f, 2.06f, 0.048f, 0.44f, 0.06f, 0.07f, 0.09f, mat = 0f)
        b.box(0f, 0.11f, 2.64f, 2.00f, 0.026f, 0.04f, ar, ag, ab, mat = 2f)
        b.box(0f, 0.34f, 2.40f, 1.28f, 0.22f, 0.09f, 0.04f, 0.05f, 0.07f, mat = 0f)

        // Rear full-width amber-framed light bar & center twin exhausts
        b.box(0f, 0.66f, -2.37f, 1.72f, 0.07f, 0.05f, 0.98f, 0.07f, 0.10f, mat = 2f)
        br.box(0f, 0.66f, -2.40f, 1.80f, 0.12f, 0.05f, 1.0f, 0.22f, 0.10f, mat = 2f)
        b.box(0f, 0.22f, -2.32f, 1.82f, 0.22f, 0.20f, 0.05f, 0.06f, 0.08f, mat = 0f)
        b.cylinderZ(0.40f, 0.25f, -2.20f, -2.40f, 0.072f, 0.068f, 12, 0.78f, 0.80f, 0.86f, mat = 4f)
        b.cylinderZ(-0.40f, 0.25f, -2.20f, -2.40f, 0.072f, 0.068f, 12, 0.78f, 0.80f, 0.86f, mat = 4f)

        buildSpoiler(b, spoilerStyle, 1.24f, -2.18f, 1.98f, pr, pg, pb, ar, ag, ab)
    }

    /**
     * Drift King SR — widebody tuned street-drift coupe with visible front intercooler,
     * twin racing stripes, bolted rear arches, and angled twin cannon exhausts.
     */
    private fun buildDriftKingSrSculpted(
        b: MeshBuilder, br: MeshBuilder,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float,
        spoilerStyle: SpoilerStyle
    ) {
        val hull = listOf(
            Slice(-2.32f, 0.23f, 0.88f, 0.50f, 0.98f, 0.75f, 0.90f, 0.81f, 0.70f),
            Slice(-1.74f, 0.19f, 1.00f, 0.48f, 1.09f, 0.79f, 1.00f, 0.82f, 0.74f),
            Slice(-1.05f, 0.17f, 1.02f, 0.45f, 1.11f, 0.79f, 1.00f, 0.80f, 0.74f),
            Slice(-0.18f, 0.17f, 0.96f, 0.43f, 1.02f, 0.76f, 0.93f, 0.78f, 0.72f),
            Slice(0.68f,  0.17f, 0.96f, 0.43f, 1.03f, 0.75f, 0.93f, 0.76f, 0.70f),
            Slice(1.42f,  0.16f, 0.96f, 0.42f, 1.02f, 0.70f, 0.90f, 0.70f, 0.64f),
            Slice(2.04f,  0.15f, 0.88f, 0.34f, 0.92f, 0.54f, 0.80f, 0.55f, 0.54f),
            Slice(2.36f,  0.14f, 0.76f, 0.30f, 0.80f, 0.46f, 0.68f, 0.47f, 0.44f)
        )
        loftSmoothHull(b, hull, pr, pg, pb, mat = 1f)

        // Sleek low coupe glasshouse
        val cabin = listOf(
            Slice(-1.58f, 0.79f, 0.70f, 0.84f, 0.66f, 0.86f, 0.60f, 0.88f, 0.50f),
            Slice(-0.72f, 0.79f, 0.75f, 1.02f, 0.68f, 1.19f, 0.58f, 1.22f, 0.45f),
            Slice(0.14f,  0.77f, 0.76f, 1.01f, 0.68f, 1.18f, 0.58f, 1.21f, 0.45f),
            Slice(0.96f,  0.73f, 0.72f, 0.77f, 0.68f, 0.80f, 0.62f, 0.81f, 0.48f)
        )
        loftSmoothHull(b, cabin, 0.06f, 0.12f, 0.22f, mat = 3f)
        b.loftBox(-0.76f, 0.18f, 1.18f, 1.24f, 0.58f, 0.52f, 1.17f, 1.23f, 0.58f, 0.52f, pr, pg, pb, mat = 1f)

        // Twin JDM racing stripes over hood, roof, and trunk
        for (sx in listOf(-0.18f, 0.18f)) {
            b.box(sx, 0.68f, 1.62f, 0.14f, 0.03f, 1.18f, ar, ag, ab, mat = 1f)
            b.box(sx, 1.245f, -0.28f, 0.14f, 0.02f, 0.94f, ar, ag, ab, mat = 1f)
            b.box(sx, 0.82f, -1.92f, 0.14f, 0.025f, 0.72f, ar, ag, ab, mat = 1f)
        }

        // Visible polished front-mount intercooler inside open bumper mouth
        b.box(0f, 0.28f, 2.35f, 1.18f, 0.22f, 0.09f, 0.05f, 0.06f, 0.08f, mat = 0f)
        b.box(0f, 0.28f, 2.39f, 0.98f, 0.16f, 0.04f, 0.80f, 0.85f, 0.92f, mat = 4f)
        b.box(0f, 0.10f, 2.40f, 2.04f, 0.045f, 0.40f, 0.06f, 0.07f, 0.09f, mat = 0f)

        for (s in listOf(-1f, 1f)) {
            addFenderArch(b, s, 1.34f, 0.35f, 0.37f, 0.24f, 0.17f, pr, pg, pb)
            addFenderArch(b, s, -1.34f, 0.37f, 0.39f, 0.30f, 0.20f, pr, pg, pb)
            b.box(s * 1.04f, 0.16f, 0.0f, 0.16f, 0.07f, 2.02f, 0.06f, 0.07f, 0.09f, mat = 0f)
            b.box(s * 1.11f, 0.16f, 0.0f, 0.025f, 0.03f, 1.94f, ar, ag, ab, mat = 2f)
            // Side door drift decal slash
            b.box(s * 1.02f, 0.50f, -0.04f, 0.022f, 0.16f, 1.24f, ar, ag, ab, mat = 1f)
            // Slim pop-style projector headlights
            b.box(s * 0.64f, 0.47f, 2.24f, 0.28f, 0.08f, 0.22f, 0.96f, 0.98f, 1.0f, mat = 2f)
            // Side mirrors
            b.box(s * 0.85f, 0.85f, 0.44f, 0.10f, 0.04f, 0.08f, 0.07f, 0.08f, 0.11f, mat = 0f)
            b.box(s * 0.95f, 0.88f, 0.44f, 0.19f, 0.07f, 0.12f, pr, pg, pb, mat = 1f)
            // Dual round JDM-inspired taillights
            b.box(s * 0.68f, 0.62f, -2.33f, 0.34f, 0.11f, 0.05f, 0.98f, 0.08f, 0.10f, mat = 2f)
            br.box(s * 0.68f, 0.62f, -2.36f, 0.40f, 0.15f, 0.05f, 1.0f, 0.22f, 0.12f, mat = 2f)
            // Big angled twin cannon exhausts
            b.cylinderZ(s * 0.62f, 0.24f, -2.14f, -2.38f, 0.088f, 0.082f, 12, 0.82f, 0.85f, 0.90f, mat = 4f)
        }

        // Rear diffuser trim
        b.box(0f, 0.20f, -2.29f, 1.78f, 0.18f, 0.18f, 0.05f, 0.06f, 0.08f, mat = 0f)

        buildSpoiler(b, spoilerStyle, 1.22f, -2.16f, 2.02f, pr, pg, pb, ar, ag, ab)
    }

    /**
     * Wide Formula 1 Pirelli-style slick tire with glowing red/accent sidewall ring and aero wheel cover.
     */
    private fun buildFormulaWheel(
        b: MeshBuilder,
        style: WheelStyle,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float
    ) {
        val tireR = 0.36f
        val rimR = 0.24f
        val width = 0.42f
        b.cylinderX(0f, 0f, 0f, tireR, width, 24, 0.065f, 0.07f, 0.085f, mat = 0f, capColor = Triple(0.08f, 0.09f, 0.11f))
        b.cylinderX(0f, 0f, 0f, rimR, width + 0.012f, 20, 0.12f, 0.13f, 0.16f, mat = 4f)

        val (rr, rg, rb) = when (style) {
            WheelStyle.GOLD_DISH -> Triple(0.96f, 0.76f, 0.16f)
            WheelStyle.TURBOFAN -> Triple(ar, ag, ab)
            else -> Triple(0.18f, 0.20f, 0.25f)
        }
        val ringR = 0.285f
        for (side in listOf(-1f, 1f)) {
            val sx = side * (width * 0.5f + 0.014f)
            // Signature Pirelli red/soft sidewall stripe segments
            for (i in 0 until 20) {
                val ang = (i * PI * 2.0 / 20.0).toFloat()
                b.box(sx, sin(ang) * ringR, cos(ang) * ringR, 0.018f, 0.026f, 0.058f, pr, pg, pb, mat = 2f)
            }
            // Aero wheel cover hub + center-lock nut
            b.cylinderX(sx, 0f, 0f, rimR * 0.86f, 0.025f, 16, rr, rg, rb, mat = 4f)
            b.cylinderX(sx + side * 0.016f, 0f, 0f, 0.056f, 0.04f, 10, 1.0f, 0.82f, 0.08f, mat = 4f)
        }
    }

    private fun buildSpoiler(
        b: MeshBuilder,
        style: SpoilerStyle,
        wingY: Float, wingZ: Float, span: Float,
        pr: Float, pg: Float, pb: Float,
        ar: Float, ag: Float, ab: Float
    ) {
        when (style) {
            SpoilerStyle.NONE -> return
            SpoilerStyle.LOW_LIP -> {
                b.box(0f, wingY - 0.36f, wingZ - 0.10f, span * 0.88f, 0.09f, 0.18f, 0.07f, 0.08f, 0.11f, mat = 0f)
                b.box(0f, wingY - 0.31f, wingZ - 0.13f, span * 0.88f, 0.028f, 0.12f, ar, ag, ab, mat = 1f)
            }
            SpoilerStyle.STOCK -> {
                b.boxSymmetricX(span * 0.28f, wingY - 0.26f, wingZ, 0.055f, 0.24f, 0.16f, 0.08f, 0.09f, 0.12f, mat = 0f)
                b.box(0f, wingY - 0.13f, wingZ - 0.04f, span * 0.86f, 0.055f, 0.26f, pr, pg, pb, mat = 1f)
                b.boxSymmetricX(span * 0.43f, wingY - 0.13f, wingZ - 0.04f, 0.04f, 0.18f, 0.32f, ar, ag, ab, mat = 1f)
            }
            SpoilerStyle.GT3_SWAN -> {
                b.boxSymmetricX(0.42f, wingY - 0.22f, wingZ + 0.06f, 0.05f, 0.48f, 0.22f, 0.07f, 0.08f, 0.11f, mat = 0f)
                b.box(0f, wingY, wingZ - 0.02f, span, 0.05f, 0.36f, 0.08f, 0.09f, 0.12f, mat = 1f)
                b.box(0f, wingY + 0.025f, wingZ - 0.18f, span, 0.028f, 0.04f, ar, ag, ab, mat = 2f)
                b.boxSymmetricX(span * 0.50f, wingY - 0.02f, wingZ - 0.02f, 0.045f, 0.38f, 0.50f, ar, ag, ab, mat = 1f)
            }
            SpoilerStyle.TWIN_DECK -> {
                b.boxSymmetricX(0.48f, wingY - 0.22f, wingZ + 0.04f, 0.05f, 0.50f, 0.20f, 0.07f, 0.08f, 0.11f, mat = 0f)
                b.box(0f, wingY - 0.04f, wingZ + 0.02f, span * 0.98f, 0.045f, 0.28f, 0.08f, 0.09f, 0.12f, mat = 1f)
                b.box(0f, wingY + 0.11f, wingZ - 0.10f, span * 0.98f, 0.045f, 0.24f, pr, pg, pb, mat = 1f)
                b.boxSymmetricX(span * 0.49f, wingY + 0.02f, wingZ - 0.04f, 0.045f, 0.42f, 0.50f, ar, ag, ab, mat = 1f)
            }
        }
    }

    private fun buildHighDetailWheel(
        b: MeshBuilder,
        style: WheelStyle,
        ar: Float, ag: Float, ab: Float
    ) {
        val tireR = 0.36f
        val rimR = 0.255f
        val width = 0.34f
        // Smooth 24-segment performance slick tire
        b.cylinderX(0f, 0f, 0f, tireR, width, 24, 0.07f, 0.075f, 0.09f, mat = 0f, capColor = Triple(0.10f, 0.11f, 0.13f))
        // Concave alloy inner barrel
        b.cylinderX(0f, 0f, 0f, rimR, width + 0.015f, 20, 0.14f, 0.15f, 0.18f, mat = 4f)
        // Cross-drilled steel brake disc inside wheel
        b.cylinderX(0f, 0f, 0f, rimR * 0.78f, width * 0.42f, 16, 0.62f, 0.65f, 0.70f, mat = 4f)
        // Racing caliper peeking cleanly through spokes
        b.box(0f, 0.10f, -0.11f, width * 0.78f, 0.12f, 0.09f, ar, ag, ab, mat = 1f)

        val (rr, rg, rb) = when (style) {
            WheelStyle.GOLD_DISH -> Triple(0.96f, 0.76f, 0.16f)
            WheelStyle.CARBON_AERO -> Triple(0.24f, 0.27f, 0.34f)
            WheelStyle.TURBOFAN -> Triple(0.95f, 0.96f, 0.99f)
            WheelStyle.GT_MULTI -> Triple(0.86f, 0.89f, 0.94f)
            WheelStyle.SPORT_5 -> Triple(0.82f, 0.86f, 0.92f)
        }

        val spokeCount = when (style) {
            WheelStyle.SPORT_5 -> 5
            WheelStyle.GT_MULTI -> 10
            WheelStyle.TURBOFAN -> 14
            WheelStyle.GOLD_DISH -> 6
            WheelStyle.CARBON_AERO -> 8
        }

        for (side in listOf(-1f, 1f)) {
            val sx = side * (width * 0.5f + 0.018f)
            // Center-lock nut
            b.cylinderX(sx, 0f, 0f, 0.056f, 0.042f, 10, ar, ag, ab, mat = 4f)
            // Thin alloy outer barrel lip ring
            for (i in 0 until 18) {
                val ang = (i * PI * 2.0 / 18.0).toFloat()
                b.box(sx, sin(ang) * (rimR - 0.012f), cos(ang) * (rimR - 0.012f), 0.036f, 0.038f, 0.038f, rr, rg, rb, mat = 4f)
            }
            for (i in 0 until spokeCount) {
                val ang = (i * PI * 2.0 / spokeCount).toFloat()
                val cy = sin(ang) * rimR * 0.52f
                val cz = cos(ang) * rimR * 0.52f
                val w = if (style == WheelStyle.TURBOFAN) 0.052f else 0.035f
                b.box(sx, cy, cz, 0.03f, w + abs(sin(ang)) * 0.14f, w + abs(cos(ang)) * 0.14f, rr, rg, rb, mat = 4f)
            }
        }
    }

    fun createLicensePlateBitmap(plateText: String): Bitmap {
        val w = 256; val h = 72
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 248, 255) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 46, 130)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 107, 255) }
        canvas.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), 10f, 10f, bgPaint)
        canvas.drawRoundRect(RectF(4f, 4f, 34f, h - 4f), 6f, 6f, stripPaint)
        canvas.drawRoundRect(RectF(3f, 3f, w - 3f, h - 3f), 10f, 10f, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 20, 44)
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val display = plateText.uppercase().take(8).ifBlank { "LEGEND" }
        canvas.drawText(display, (w + 26f) * 0.5f, h * 0.68f, textPaint)
        return bmp
    }
}
