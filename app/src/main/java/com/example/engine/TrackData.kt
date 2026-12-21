package com.example.engine

import com.example.model.MiniMapPoint
import com.example.model.TrackId
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class TrackSample(
    val x: Float,
    val y: Float,
    val z: Float,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val rx: Float, // right vector
    val rz: Float,
    val yawRad: Float,
    val distFromStart: Float
)

data class TrackTheme(
    val skyTop: Triple<Float, Float, Float>,
    val skyBottom: Triple<Float, Float, Float>,
    val fogColor: Triple<Float, Float, Float>,
    val sunDir: Triple<Float, Float, Float>,
    val skyAmbient: Triple<Float, Float, Float>,
    val groundAmbient: Triple<Float, Float, Float>,
    val terrainColor: Triple<Float, Float, Float>,
    val asphaltColor: Triple<Float, Float, Float>,
    val shoulderColor: Triple<Float, Float, Float>,
    val buildingEmissive: Boolean
)

class RaceTrack(
    val trackId: TrackId,
    val samples: List<TrackSample>,
    val totalLength: Float,
    val roadHalfWidth: Float,
    val miniMapPoints: List<MiniMapPoint>,
    val worldMesh: MeshData,
    val skyDomeMesh: MeshData,
    val theme: TrackTheme
) {
    fun sampleAtProgress(progress: Float): TrackSample {
        var p = progress % 1f
        if (p < 0f) p += 1f
        val f = p * samples.size
        val i0 = f.toInt().coerceIn(0, samples.size - 1)
        val i1 = (i0 + 1) % samples.size
        val t = f - f.toInt()
        val a = samples[i0]
        val b = samples[i1]
        val x = a.x + (b.x - a.x) * t
        val y = a.y + (b.y - a.y) * t
        val z = a.z + (b.z - a.z) * t
        val tx = a.tx + (b.tx - a.tx) * t
        val ty = a.ty + (b.ty - a.ty) * t
        val tz = a.tz + (b.tz - a.tz) * t
        val len = max(0.001f, sqrt(tx * tx + tz * tz))
        val ntx = tx / len
        val ntz = tz / len
        return TrackSample(
            x = x, y = y, z = z,
            tx = ntx, ty = ty, tz = ntz,
            // OpenGL RH rule: fwd (ntx,0,ntz) x up (0,1,0) = (-ntz, 0, ntx) = TRUE SCREEN RIGHT
            rx = -ntz, rz = ntx,
            yawRad = atan2(ntx, ntz),
            distFromStart = p * totalLength
        )
    }

    fun miniMapPoint(progress: Float): MiniMapPoint {
        var p = progress % 1f
        if (p < 0f) p += 1f
        val idx = (p * miniMapPoints.size).toInt().coerceIn(0, miniMapPoints.lastIndex)
        return miniMapPoints[idx]
    }
}

object TrackFactory {
    // Wide 33m 4-lane racing circuit so players can race cleanly without scraping walls
    private const val ROAD_HALF_WIDTH = 16.5f
    private const val TRACK_LENGTH_SCALE = 1.42f

    fun themeFor(trackId: TrackId): TrackTheme = when (trackId) {
        TrackId.COASTAL_CITY -> TrackTheme(
            skyTop = Triple(0.11f, 0.44f, 0.90f),
            skyBottom = Triple(0.62f, 0.85f, 1.00f),
            fogColor = Triple(0.60f, 0.82f, 0.98f),
            sunDir = Triple(0.45f, 0.72f, 0.52f),
            skyAmbient = Triple(0.76f, 0.86f, 1.00f),
            groundAmbient = Triple(0.42f, 0.46f, 0.38f),
            terrainColor = Triple(0.22f, 0.62f, 0.28f),
            asphaltColor = Triple(0.24f, 0.26f, 0.30f),
            shoulderColor = Triple(0.56f, 0.58f, 0.60f),
            buildingEmissive = false
        )

        TrackId.SUNSET_HARBOR -> TrackTheme(
            skyTop = Triple(0.18f, 0.20f, 0.58f),
            skyBottom = Triple(1.00f, 0.56f, 0.28f),
            fogColor = Triple(0.96f, 0.58f, 0.36f),
            sunDir = Triple(-0.62f, 0.34f, 0.70f),
            skyAmbient = Triple(0.98f, 0.72f, 0.56f),
            groundAmbient = Triple(0.44f, 0.32f, 0.28f),
            terrainColor = Triple(0.28f, 0.46f, 0.26f),
            asphaltColor = Triple(0.21f, 0.20f, 0.26f),
            shoulderColor = Triple(0.52f, 0.46f, 0.44f),
            buildingEmissive = true
        )

        TrackId.NEON_METROPOLIS -> TrackTheme(
            skyTop = Triple(0.03f, 0.05f, 0.16f),
            skyBottom = Triple(0.09f, 0.20f, 0.46f),
            fogColor = Triple(0.07f, 0.14f, 0.32f),
            sunDir = Triple(0.25f, 0.80f, 0.52f),
            skyAmbient = Triple(0.36f, 0.54f, 0.88f),
            groundAmbient = Triple(0.18f, 0.22f, 0.34f),
            terrainColor = Triple(0.08f, 0.12f, 0.20f),
            asphaltColor = Triple(0.14f, 0.16f, 0.22f),
            shoulderColor = Triple(0.22f, 0.26f, 0.38f),
            buildingEmissive = true
        )
    }

    fun buildTrack(trackId: TrackId): RaceTrack {
        val rawControlPoints = when (trackId) {
            TrackId.COASTAL_CITY -> listOf(
                Triple(0f, 0f, 0f),
                Triple(0f, 0f, 115f),
                Triple(32f, 1.5f, 200f),
                Triple(120f, 3.0f, 225f),
                Triple(205f, 1.5f, 175f),
                Triple(225f, 0f, 80f),
                Triple(175f, 2.5f, -5f),
                Triple(210f, 1.5f, -95f),
                Triple(150f, 0f, -180f),
                Triple(55f, 0f, -175f),
                Triple(-5f, 0f, -100f)
            )
            TrackId.SUNSET_HARBOR -> listOf(
                Triple(0f, 0f, 0f),
                Triple(0f, 1.0f, 120f),
                Triple(55f, 4.0f, 210f),
                Triple(165f, 5.0f, 220f),
                Triple(240f, 2.0f, 140f),
                Triple(205f, 0f, 45f),
                Triple(125f, 1.0f, -10f),
                Triple(155f, 2.5f, -120f),
                Triple(75f, 0f, -200f),
                Triple(-15f, 0f, -125f)
            )
            TrackId.NEON_METROPOLIS -> listOf(
                Triple(0f, 0f, 0f),
                Triple(0f, 0f, 130f),
                Triple(-45f, 2.5f, 215f),
                Triple(-145f, 1.0f, 210f),
                Triple(-195f, 3.0f, 120f),
                Triple(-120f, 0f, 35f),
                Triple(-190f, 0f, -55f),
                Triple(-140f, 1.5f, -165f),
                Triple(-30f, 0f, -175f),
                Triple(15f, 0f, -95f)
            )
        }
        val controlPoints = rawControlPoints.map { (x, y, z) ->
            Triple(x * TRACK_LENGTH_SCALE, y * 1.1f, z * TRACK_LENGTH_SCALE)
        }

        val samples = interpolateClosedCatmullRom(controlPoints, subdivisionsPerSegment = 28)
        var totalLen = 0f
        for (i in samples.indices) {
            val a = samples[i]
            val b = samples[(i + 1) % samples.size]
            val dx = b.x - a.x; val dz = b.z - a.z
            totalLen += sqrt(dx * dx + dz * dz)
        }

        // Normalize minimap points into 0.08..0.92 box
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        samples.forEach {
            minX = min(minX, it.x); maxX = max(maxX, it.x)
            minZ = min(minZ, it.z); maxZ = max(maxZ, it.z)
        }
        val span = max(maxX - minX, maxZ - minZ).coerceAtLeast(1f)
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val miniPts = samples.mapIndexedNotNull { idx, s ->
            if (idx % 2 == 0) {
                MiniMapPoint(
                    x = 0.5f + ((s.x - cx) / span) * 0.80f,
                    y = 0.5f - ((s.z - cz) / span) * 0.80f
                )
            } else null
        }

        val theme = themeFor(trackId)
        val worldMesh = buildWorldGeometry(trackId, samples, theme, cx, cz, span)
        val skyDome = buildSkyDome(theme)

        return RaceTrack(
            trackId = trackId,
            samples = samples,
            totalLength = totalLen,
            roadHalfWidth = ROAD_HALF_WIDTH,
            miniMapPoints = miniPts,
            worldMesh = worldMesh,
            skyDomeMesh = skyDome,
            theme = theme
        )
    }

    private fun interpolateClosedCatmullRom(
        ctrl: List<Triple<Float, Float, Float>>,
        subdivisionsPerSegment: Int
    ): List<TrackSample> {
        val n = ctrl.size
        val raw = ArrayList<Triple<Float, Float, Float>>(n * subdivisionsPerSegment)
        for (i in 0 until n) {
            val p0 = ctrl[(i - 1 + n) % n]
            val p1 = ctrl[i]
            val p2 = ctrl[(i + 1) % n]
            val p3 = ctrl[(i + 2) % n]
            for (s in 0 until subdivisionsPerSegment) {
                val t = s.toFloat() / subdivisionsPerSegment.toFloat()
                raw.add(catmullRom(p0, p1, p2, p3, t))
            }
        }
        val samples = ArrayList<TrackSample>(raw.size)
        var dist = 0f
        for (i in raw.indices) {
            val prev = raw[(i - 1 + raw.size) % raw.size]
            val curr = raw[i]
            val next = raw[(i + 1) % raw.size]
            if (i > 0) {
                val dx = curr.first - prev.first
                val dz = curr.third - prev.third
                dist += sqrt(dx * dx + dz * dz)
            }
            val tx = next.first - prev.first
            val ty = next.second - prev.second
            val tz = next.third - prev.third
            val len = max(0.001f, sqrt(tx * tx + tz * tz))
            val ntx = tx / len
            val ntz = tz / len
            samples.add(
                TrackSample(
                    x = curr.first, y = curr.second, z = curr.third,
                    tx = ntx, ty = ty / len, tz = ntz,
                    // True OpenGL RH screen-right vector
                    rx = -ntz, rz = ntx,
                    yawRad = atan2(ntx, ntz),
                    distFromStart = dist
                )
            )
        }
        return samples
    }

    private fun catmullRom(
        p0: Triple<Float, Float, Float>,
        p1: Triple<Float, Float, Float>,
        p2: Triple<Float, Float, Float>,
        p3: Triple<Float, Float, Float>,
        t: Float
    ): Triple<Float, Float, Float> {
        val t2 = t * t
        val t3 = t2 * t
        fun interp(a: Float, b: Float, c: Float, d: Float): Float =
            0.5f * ((2f * b) + (-a + c) * t + (2f * a - 5f * b + 4f * c - d) * t2 + (-a + 3f * b - 3f * c + d) * t3)
        return Triple(
            interp(p0.first, p1.first, p2.first, p3.first),
            interp(p0.second, p1.second, p2.second, p3.second),
            interp(p0.third, p1.third, p2.third, p3.third)
        )
    }

    private fun buildWorldGeometry(
        trackId: TrackId,
        samples: List<TrackSample>,
        theme: TrackTheme,
        centerX: Float,
        centerZ: Float,
        span: Float
    ): MeshData {
        val m = MeshBuilder(11 * 28000)
        val n = samples.size
        val hw = ROAD_HALF_WIDTH
        val curbW = 1.45f
        val barrierOffset = hw + curbW + 0.85f
        val (ar, ag, ab) = theme.asphaltColor
        val (tr, tg, tb) = theme.terrainColor

        // Vast ground plane below track so horizon is lush and solid
        val gHalf = span * 1.9f + 220f
        m.quad(
            centerX - gHalf, -0.5f, centerZ + gHalf,
            centerX + gHalf, -0.5f, centerZ + gHalf,
            centerX + gHalf, -0.5f, centerZ - gHalf,
            centerX - gHalf, -0.5f, centerZ - gHalf,
            tr, tg, tb, mat = 0f
        )

        // Track ribbon: road, lane markings, curbs, guardrails, terrain skirts
        for (i in 0 until n) {
            val a = samples[i]
            val b = samples[(i + 1) % n]

            val shade = if (i % 2 == 0) 1.0f else 0.94f
            // Road surface
            val alx = a.x - a.rx * hw; val alz = a.z - a.rz * hw
            val arx = a.x + a.rx * hw; val arz = a.z + a.rz * hw
            val blx = b.x - b.rx * hw; val blz = b.z - b.rz * hw
            val brx = b.x + b.rx * hw; val brz = b.z + b.rz * hw
            m.quad(alx, a.y, alz, arx, a.y, arz, brx, b.y, brz, blx, b.y, blz, ar * shade, ag * shade, ab * shade, mat = 6f)

            // Multi-lane 4-lane highway dashed lines (-8.25m, 0m, +8.25m)
            if (i % 2 == 0) {
                for (laneOffset in listOf(-hw * 0.5f, 0f, hw * 0.5f)) {
                    val lw = if (laneOffset == 0f) 0.28f else 0.19f
                    val isCenter = laneOffset == 0f
                    val lr = if (isCenter && trackId != TrackId.NEON_METROPOLIS) 1.0f else 0.94f
                    val lg = if (isCenter && trackId != TrackId.NEON_METROPOLIS) 0.84f else 0.96f
                    val lb = if (isCenter && trackId != TrackId.NEON_METROPOLIS) 0.20f else 1.0f
                    m.quad(
                        a.x + a.rx * (laneOffset - lw), a.y + 0.03f, a.z + a.rz * (laneOffset - lw),
                        a.x + a.rx * (laneOffset + lw), a.y + 0.03f, a.z + a.rz * (laneOffset + lw),
                        b.x + b.rx * (laneOffset + lw), b.y + 0.03f, b.z + b.rz * (laneOffset + lw),
                        b.x + b.rx * (laneOffset - lw), b.y + 0.03f, b.z + b.rz * (laneOffset - lw),
                        lr, lg, lb, mat = if (theme.buildingEmissive) 2f else 0f
                    )
                }
            }

            // Solid shoulder white edge lines
            for (side in listOf(-1f, 1f)) {
                val eIn = side * (hw - 0.55f)
                val eOut = side * (hw - 0.25f)
                m.quad(
                    a.x + a.rx * eIn, a.y + 0.03f, a.z + a.rz * eIn,
                    a.x + a.rx * eOut, a.y + 0.03f, a.z + a.rz * eOut,
                    b.x + b.rx * eOut, b.y + 0.03f, b.z + b.rz * eOut,
                    b.x + b.rx * eIn, b.y + 0.03f, b.z + b.rz * eIn,
                    0.94f, 0.95f, 0.98f, mat = 0f
                )
            }

            // Start/Finish checkered line right at index 0 & 1
            if (i == 0 || i == n - 1) {
                val cols = 12
                val cw = (hw * 2f) / cols
                for (c in 0 until cols) {
                    val f0 = -hw + c * cw
                    val f1 = f0 + cw
                    val isWhite = (c + i) % 2 == 0
                    val cr = if (isWhite) 0.98f else 0.08f
                    val cg = if (isWhite) 0.98f else 0.09f
                    val cb = if (isWhite) 1.0f else 0.12f
                    m.quad(
                        a.x + a.rx * f0, a.y + 0.05f, a.z + a.rz * f0,
                        a.x + a.rx * f1, a.y + 0.05f, a.z + a.rz * f1,
                        b.x + b.rx * f1, b.y + 0.05f, b.z + b.rz * f1,
                        b.x + b.rx * f0, b.y + 0.05f, b.z + b.rz * f0,
                        cr, cg, cb, mat = 0f
                    )
                }
            }

            // Red/White racing curbs (or Cyan/White on Neon Metro)
            val isAlt = i % 2 == 0
            val curbR = if (isAlt) (if (trackId == TrackId.NEON_METROPOLIS) 0.08f else 0.92f) else 0.96f
            val curbG = if (isAlt) (if (trackId == TrackId.NEON_METROPOLIS) 0.85f else 0.16f) else 0.96f
            val curbB = if (isAlt) (if (trackId == TrackId.NEON_METROPOLIS) 1.0f else 0.16f) else 0.98f
            val curbMat = if (trackId == TrackId.NEON_METROPOLIS && isAlt) 2f else 0f

            for (side in listOf(-1f, 1f)) {
                val c0 = side * hw
                val c1 = side * (hw + curbW)
                if (side > 0f) {
                    m.quad(
                        a.x + a.rx * c0, a.y + 0.04f, a.z + a.rz * c0,
                        a.x + a.rx * c1, a.y + 0.16f, a.z + a.rz * c1,
                        b.x + b.rx * c1, b.y + 0.16f, b.z + b.rz * c1,
                        b.x + b.rx * c0, b.y + 0.04f, b.z + b.rz * c0,
                        curbR, curbG, curbB, mat = curbMat
                    )
                } else {
                    m.quad(
                        a.x + a.rx * c1, a.y + 0.16f, a.z + a.rz * c1,
                        a.x + a.rx * c0, a.y + 0.04f, a.z + a.rz * c0,
                        b.x + b.rx * c0, b.y + 0.04f, b.z + b.rz * c0,
                        b.x + b.rx * c1, b.y + 0.16f, b.z + b.rz * c1,
                        curbR, curbG, curbB, mat = curbMat
                    )
                }

                // Concrete barrier guardrail with orange/yellow racing accents (matching reference!)
                val bPos = side * barrierOffset
                val wallH = 1.25f
                val wallIsOrange = (i / 2) % 2 == 0
                val wr = if (wallIsOrange) 0.98f else 0.78f
                val wg = if (wallIsOrange) 0.48f else 0.80f
                val wb = if (wallIsOrange) 0.12f else 0.84f
                val wx0 = a.x + a.rx * bPos; val wz0 = a.z + a.rz * bPos
                val wx1 = b.x + b.rx * bPos; val wz1 = b.z + b.rz * bPos
                val wx0o = a.x + a.rx * (bPos + side * 0.55f); val wz0o = a.z + a.rz * (bPos + side * 0.55f)
                val wx1o = b.x + b.rx * (bPos + side * 0.55f); val wz1o = b.z + b.rz * (bPos + side * 0.55f)

                if (side > 0f) {
                    m.quad(wx0, a.y, wz0, wx1, b.y, wz1, wx1, b.y + wallH, wz1, wx0, a.y + wallH, wz0, wr, wg, wb, mat = 0f)
                } else {
                    m.quad(wx1, b.y, wz1, wx0, a.y, wz0, wx0, a.y + wallH, wz0, wx1, b.y + wallH, wz1, wr, wg, wb, mat = 0f)
                }
                // Top cap
                m.quad(wx0, a.y + wallH, wz0, wx0o, a.y + wallH, wz0o, wx1o, b.y + wallH, wz1o, wx1, b.y + wallH, wz1, 0.88f, 0.90f, 0.94f, mat = 0f)

                // Raised grass embankment sloping from barrier to ground
                val sPos = side * (barrierOffset + 6.5f)
                m.quad(
                    wx0o, a.y + 0.1f, wz0o,
                    a.x + a.rx * sPos, -0.45f, a.z + a.rz * sPos,
                    b.x + b.rx * sPos, -0.45f, b.z + b.rz * sPos,
                    wx1o, b.y + 0.1f, wz1o,
                    tr * 0.95f, tg * 1.05f, tb * 0.95f, mat = 0f
                )
            }
        }

        // Start/Finish Gantry Arch with checkered banner spanning the wider highway
        buildStartGantry(m, samples[0], hw + 2.0f)

        // Pit-lane garage complex on right side of start/finish straight
        buildPitGarages(m, samples, n, barrierOffset)

        // Grandstands near start/finish and key corners
        for (gsIdx in listOf(4, 14, n / 3, (n * 2) / 3)) {
            val s = samples[gsIdx % n]
            val side = if (gsIdx % 2 == 0) -1f else 1f
            val gx = s.x + s.rx * side * (barrierOffset + 9.2f)
            val gz = s.z + s.rz * side * (barrierOffset + 9.2f)
            if (isClearOfTrack(gx, gz, samples, barrierOffset + 6.5f)) {
                buildGrandstand(m, gx, s.y, gz, s.rx * (-side), s.rz * (-side), s.tx, s.tz, trackId)
            }
        }

        // Extra overhead highway light arches along the circuit for strong speed sensation
        for (archIdx in listOf(n / 4, n / 2, (n * 3) / 4)) {
            buildLightArch(m, samples[archIdx % n], hw + 1.9f, trackId)
        }

        // Roadside palm trees, lamp posts, sponsor billboards, braking markers, and city skyline
        val rng = Random(trackId.ordinal * 777 + 42)
        for (i in 0 until n step 4) {
            val s = samples[i]
            val side = if ((i / 4) % 2 == 0) 1f else -1f
            // Richer dual-side palm & pine clusters along outer barriers
            if (i % 6 == 0 && i > 6 && i < n - 6) {
                for (tSide in listOf(-1f, 1f)) {
                    if (tSide == side || rng.nextFloat() > 0.45f) {
                        val tx = s.x + s.rx * tSide * (barrierOffset + 4.2f + rng.nextFloat() * 4.2f)
                        val tz = s.z + s.rz * tSide * (barrierOffset + 4.2f + rng.nextFloat() * 4.2f)
                        buildTree(m, tx, s.y, tz, trackId == TrackId.NEON_METROPOLIS, rng.nextFloat() * 2.6f + 5.8f)
                    }
                }
            }
            // Street lamps on both sides
            if (i % 12 == 0) {
                for (lSide in listOf(-1f, 1f)) {
                    val lx = s.x + s.rx * lSide * (barrierOffset + 1.25f)
                    val lz = s.z + s.rz * lSide * (barrierOffset + 1.25f)
                    m.cylinderY(lx, s.y, s.y + 8.0f, lz, 0.18f, 0.13f, 6, 0.30f, 0.34f, 0.40f, mat = 4f)
                    val headCol = if (trackId == TrackId.NEON_METROPOLIS) Triple(0.20f, 0.90f, 1.0f) else Triple(1.0f, 0.95f, 0.78f)
                    m.box(lx - s.rx * lSide * 1.15f, s.y + 7.9f, lz - s.rz * lSide * 1.15f, 2.2f, 0.28f, 0.60f, headCol.first, headCol.second, headCol.third, mat = 2f)
                }
            }
            // Vibrant sponsor billboards framing the circuit
            if (i % 20 == 8 && i > 10 && i < n - 10) {
                val bx = s.x + s.rx * side * (barrierOffset + 3.2f)
                val bz = s.z + s.rz * side * (barrierOffset + 3.2f)
                val col = when ((i / 20) % 4) {
                    0 -> Triple(0.06f, 0.56f, 1.0f)
                    1 -> Triple(0.96f, 0.18f, 0.22f)
                    2 -> Triple(1.0f, 0.76f, 0.08f)
                    else -> Triple(0.08f, 0.86f, 0.48f)
                }
                buildBillboard(m, bx, s.y, bz, col.first, col.second, col.third)
            }
            // Corner direction chevron signs & distance braking markers on curves
            if (i % 6 == 0) {
                val prevS = samples[(i - 4 + n) % n]
                val nextS = samples[(i + 4) % n]
                val turnCross = prevS.tx * nextS.tz - prevS.tz * nextS.tx
                if (kotlin.math.abs(turnCross) > 0.12f) {
                    val outerSide = if (turnCross > 0f) -1f else 1f
                    val cx = s.x + s.rx * outerSide * (barrierOffset + 1.05f)
                    val cz = s.z + s.rz * outerSide * (barrierOffset + 1.05f)
                    m.box(cx, s.y + 2.1f, cz, 2.2f, 1.15f, 0.28f, 0.08f, 0.10f, 0.14f, mat = 0f)
                    m.box(cx, s.y + 2.1f, cz, 1.65f, 0.65f, 0.34f, 1.0f, 0.80f, 0.08f, mat = 2f)
                    // 150 / 100 / 50 braking marker board before sharp corner entry
                    val markerS = samples[(i - 8 + n) % n]
                    val mx = markerS.x + markerS.rx * outerSide * (barrierOffset + 1.15f)
                    val mz = markerS.z + markerS.rz * outerSide * (barrierOffset + 1.15f)
                    m.box(mx, markerS.y + 1.6f, mz, 1.4f, 1.1f, 0.22f, 0.96f, 0.97f, 1.0f, mat = 0f)
                    m.box(mx, markerS.y + 1.6f, mz, 1.0f, 0.35f, 0.28f, 0.95f, 0.18f, 0.14f, mat = 2f)
                }
            }
            // Skyscrapers lining the city horizon outside the circuit
            if (i % 8 == 4) {
                for (bSide in listOf(-1f, 1f)) {
                    val dist = barrierOffset + 22f + rng.nextFloat() * 44f
                    val bx = s.x + s.rx * bSide * dist
                    val bz = s.z + s.rz * bSide * dist
                    if (isClearOfTrack(bx, bz, samples, barrierOffset + 16f)) {
                        val bw = 13f + rng.nextFloat() * 18f
                        val bd = 13f + rng.nextFloat() * 18f
                        val bh = 28f + rng.nextFloat() * 76f
                        buildSkyscraper(m, bx, -0.5f, bz, bw, bh, bd, trackId, rng)
                    }
                }
            }
        }

        return m.build()
    }

    private fun buildPitGarages(m: MeshBuilder, samples: List<TrackSample>, n: Int, barrierOffset: Float) {
        val offsets = listOf(n - 10, n - 5, 0, 5, 10)
        for ((idx, rawI) in offsets.withIndex()) {
            val s = samples[(rawI + n) % n]
            val px = s.x + s.rx * (barrierOffset + 7.5f)
            val pz = s.z + s.rz * (barrierOffset + 7.5f)
            val roofR = if (idx % 2 == 0) 0.16f else 0.22f
            val roofG = if (idx % 2 == 0) 0.22f else 0.26f
            val roofB = if (idx % 2 == 0) 0.34f else 0.40f
            m.box(px, s.y + 3.0f, pz, 7.2f, 6.0f, 8.8f, roofR, roofG, roofB, mat = 4f)
            m.box(px, s.y + 6.15f, pz, 7.8f, 0.5f, 9.2f, 0.94f, 0.96f, 1.0f, mat = 0f)
            // Team colored garage fascia banner
            val tr = when (idx % 3) { 0 -> 0.92f; 1 -> 0.08f; else -> 1.0f }
            val tg = when (idx % 3) { 0 -> 0.12f; 1 -> 0.52f; else -> 0.78f }
            val tb = when (idx % 3) { 0 -> 0.16f; 1 -> 1.0f; else -> 0.08f }
            m.box(px - s.rx * 3.7f, s.y + 4.9f, pz - s.rz * 3.7f, 0.35f, 0.95f, 8.2f, tr, tg, tb, mat = 2f)
        }
    }

    private fun buildGrandstand(
        m: MeshBuilder,
        x: Float, y: Float, z: Float,
        inX: Float, inZ: Float,
        tx: Float, tz: Float,
        trackId: TrackId
    ) {
        val tiers = 4
        val seatColors = if (trackId == TrackId.NEON_METROPOLIS) {
            listOf(Triple(0.08f, 0.72f, 1.0f), Triple(0.88f, 0.18f, 0.80f))
        } else {
            listOf(Triple(0.14f, 0.44f, 0.92f), Triple(0.95f, 0.24f, 0.22f))
        }
        for (t in 0 until tiers) {
            val ox = x - inX * (t * 2.1f)
            val oz = z - inZ * (t * 2.1f)
            val h = 1.6f + t * 1.4f
            val col = seatColors[t % seatColors.size]
            m.box(ox, y + h * 0.5f, oz, 12.0f, h, 3.2f, 0.22f, 0.25f, 0.32f, mat = 0f)
            m.box(ox + tx * 0.1f, y + h + 0.25f, oz + tz * 0.1f, 11.4f, 0.45f, 2.2f, col.first, col.second, col.third, mat = 0f)
        }
        // Overhead steel canopy roof
        m.box(x - inX * 3.2f, y + 9.2f, z - inZ * 3.2f, 13.0f, 0.55f, 10.2f, 0.88f, 0.92f, 0.98f, mat = 4f)
        // Rear columns
        for (off in listOf(-5.2f, 5.2f)) {
            m.box(x - inX * 6.8f + tx * off, y + 4.6f, z - inZ * 6.8f + tz * off, 0.65f, 9.2f, 0.65f, 0.35f, 0.39f, 0.46f, mat = 4f)
        }
    }

    private fun buildLightArch(m: MeshBuilder, s: TrackSample, halfSpan: Float, trackId: TrackId) {
        val y = s.y
        val glow = when (trackId) {
            TrackId.NEON_METROPOLIS -> Triple(0.08f, 0.94f, 1.0f)
            TrackId.SUNSET_HARBOR -> Triple(1.0f, 0.62f, 0.16f)
            TrackId.COASTAL_CITY -> Triple(0.14f, 0.68f, 1.0f)
        }
        for (side in listOf(-1f, 1f)) {
            val px = s.x + s.rx * side * halfSpan
            val pz = s.z + s.rz * side * halfSpan
            m.box(px, y + 5.2f, pz, 0.95f, 10.4f, 0.95f, 0.20f, 0.25f, 0.35f, mat = 4f)
        }
        val lx = s.x - s.rx * halfSpan; val lz = s.z - s.rz * halfSpan
        val rx = s.x + s.rx * halfSpan; val rz = s.z + s.rz * halfSpan
        m.quad(lx, y + 9.4f, lz, rx, y + 9.4f, rz, rx, y + 10.3f, rz, lx, y + 10.3f, lz, glow.first, glow.second, glow.third, mat = 2f)
        m.quad(rx, y + 9.4f, rz, lx, y + 9.4f, lz, lx, y + 10.3f, lz, rx, y + 10.3f, rz, glow.first, glow.second, glow.third, mat = 2f)
    }

    private fun buildBillboard(m: MeshBuilder, x: Float, y: Float, z: Float, r: Float, g: Float, b: Float) {
        m.box(x, y + 1.8f, z, 0.35f, 3.6f, 0.35f, 0.25f, 0.28f, 0.35f, mat = 4f)
        m.box(x, y + 4.4f, z, 5.4f, 2.2f, 0.38f, 0.08f, 0.11f, 0.18f, mat = 0f)
        m.box(x, y + 4.4f, z, 4.9f, 1.65f, 0.44f, r, g, b, mat = 2f)
    }

    private fun isClearOfTrack(x: Float, z: Float, samples: List<TrackSample>, minDist: Float): Boolean {
        val md2 = minDist * minDist
        for (i in samples.indices step 3) {
            val s = samples[i]
            val dx = x - s.x; val dz = z - s.z
            if (dx * dx + dz * dz < md2) return false
        }
        return true
    }

    private fun buildStartGantry(m: MeshBuilder, s: TrackSample, halfSpan: Float) {
        val y = s.y
        for (side in listOf(-1f, 1f)) {
            val px = s.x + s.rx * side * halfSpan
            val pz = s.z + s.rz * side * halfSpan
            m.box(px, y + 4.8f, pz, 1.2f, 9.6f, 1.2f, 0.16f, 0.22f, 0.34f, mat = 4f)
            m.box(px, y + 8.6f, pz, 1.4f, 0.6f, 1.4f, 1.0f, 0.78f, 0.12f, mat = 2f)
        }
        // Overhead truss beam spanning the road
        val steps = 10
        for (c in 0 until steps) {
            val f0 = -halfSpan + c * (halfSpan * 2f / steps)
            val f1 = f0 + (halfSpan * 2f / steps)
            val isWhite = c % 2 == 0
            val r = if (isWhite) 0.98f else 0.08f
            val g = if (isWhite) 0.98f else 0.09f
            val b = if (isWhite) 1.0f else 0.12f
            val x0 = s.x + s.rx * f0; val z0 = s.z + s.rz * f0
            val x1 = s.x + s.rx * f1; val z1 = s.z + s.rz * f1
            m.quad(x0, y + 7.6f, z0, x1, y + 7.6f, z1, x1, y + 9.2f, z1, x0, y + 9.2f, z0, r, g, b, mat = 2f)
            m.quad(x1, y + 7.6f, z1, x0, y + 7.6f, z0, x0, y + 9.2f, z0, x1, y + 9.2f, z1, r, g, b, mat = 2f)
        }
        // Golden top banner bar
        val lx = s.x - s.rx * halfSpan; val lz = s.z - s.rz * halfSpan
        val rx = s.x + s.rx * halfSpan; val rz = s.z + s.rz * halfSpan
        m.quad(lx, y + 9.2f, lz, rx, y + 9.2f, rz, rx, y + 9.8f, rz, lx, y + 9.8f, lz, 1.0f, 0.80f, 0.12f, mat = 2f)
        m.quad(rx, y + 9.2f, rz, lx, y + 9.2f, lz, lx, y + 9.8f, lz, rx, y + 9.8f, rz, 1.0f, 0.80f, 0.12f, mat = 2f)
    }

    private fun buildTree(m: MeshBuilder, x: Float, y: Float, z: Float, isNeon: Boolean, h: Float) {
        m.cylinderY(x, y - 0.5f, y + h, z, 0.38f, 0.20f, 7, 0.44f, 0.29f, 0.16f, mat = 0f)
        val leafR = if (isNeon) 0.06f else 0.15f
        val leafG = if (isNeon) 0.58f else 0.72f
        val leafB = if (isNeon) 0.78f else 0.20f
        val mat = if (isNeon) 2f else 0f
        // Multi-frond palm crown fan
        for (f in 0 until 6) {
            val ang = (f * Math.PI * 2.0 / 6.0).toFloat()
            val fx = cos(ang) * 2.1f
            val fz = sin(ang) * 2.1f
            m.tri(
                x, y + h + 0.5f, z,
                x + fx * 0.45f - sin(ang) * 0.7f, y + h + 0.1f, z + fz * 0.45f + cos(ang) * 0.7f,
                x + fx * 1.45f, y + h - 1.1f, z + fz * 1.45f,
                leafR * 1.1f, leafG * 1.1f, leafB, mat = mat
            )
            m.tri(
                x, y + h + 0.5f, z,
                x + fx * 1.45f, y + h - 1.1f, z + fz * 1.45f,
                x + fx * 0.45f + sin(ang) * 0.7f, y + h + 0.1f, z + fz * 0.45f - cos(ang) * 0.7f,
                leafR, leafG, leafB, mat = mat
            )
        }
        m.box(x, y + h + 0.4f, z, 1.1f, 0.8f, 1.1f, leafR * 0.9f, leafG * 0.95f, leafB * 0.9f, mat = mat)
    }

    private fun buildSkyscraper(
        m: MeshBuilder,
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        trackId: TrackId,
        rng: Random
    ) {
        val (r, g, b) = when (trackId) {
            TrackId.COASTAL_CITY -> when (rng.nextInt(4)) {
                0 -> Triple(0.42f, 0.58f, 0.82f)
                1 -> Triple(0.56f, 0.68f, 0.84f)
                2 -> Triple(0.32f, 0.48f, 0.72f)
                else -> Triple(0.68f, 0.76f, 0.86f)
            }
            TrackId.SUNSET_HARBOR -> when (rng.nextInt(3)) {
                0 -> Triple(0.34f, 0.28f, 0.46f)
                1 -> Triple(0.44f, 0.32f, 0.40f)
                else -> Triple(0.26f, 0.24f, 0.38f)
            }
            TrackId.NEON_METROPOLIS -> when (rng.nextInt(3)) {
                0 -> Triple(0.10f, 0.14f, 0.28f)
                1 -> Triple(0.12f, 0.10f, 0.26f)
                else -> Triple(0.08f, 0.16f, 0.30f)
            }
        }
        // mat = 5f renders crisp procedural glowing glass window grid in shader!
        m.box(x, y + h * 0.5f, z, w, h, d, r, g, b, mat = 5f)
        if (trackId == TrackId.NEON_METROPOLIS) {
            val accent = when (rng.nextInt(3)) {
                0 -> Triple(0.0f, 0.92f, 1.0f)
                1 -> Triple(1.0f, 0.22f, 0.76f)
                else -> Triple(1.0f, 0.82f, 0.16f)
            }
            m.box(x, y + h + 0.6f, z, w + 0.45f, 0.9f, d + 0.45f, accent.first, accent.second, accent.third, mat = 2f)
            m.box(x + w * 0.5f, y + h * 0.5f, z + d * 0.5f, 0.42f, h, 0.42f, accent.first, accent.second, accent.third, mat = 2f)
        } else {
            m.box(x, y + h + 0.4f, z, w * 0.72f, 1.2f, d * 0.72f, r * 0.82f, g * 0.82f, b * 0.88f, mat = 4f)
        }
    }

    private fun buildSkyDome(theme: TrackTheme): MeshData {
        val m = MeshBuilder(11 * 480)
        val radius = 580f
        val segs = 24
        val rings = 8
        for (ri in 0 until rings) {
            val p0 = (ri.toFloat() / rings) * (Math.PI * 0.52f).toFloat()
            val p1 = ((ri + 1).toFloat() / rings) * (Math.PI * 0.52f).toFloat()
            val y0 = sin(p0) * radius
            val y1 = sin(p1) * radius
            val rad0 = cos(p0) * radius
            val rad1 = cos(p1) * radius
            val t0 = ri.toFloat() / rings
            val t1 = (ri + 1).toFloat() / rings
            val r0 = theme.skyBottom.first + (theme.skyTop.first - theme.skyBottom.first) * t0
            val g0 = theme.skyBottom.second + (theme.skyTop.second - theme.skyBottom.second) * t0
            val b0 = theme.skyBottom.third + (theme.skyTop.third - theme.skyBottom.third) * t0
            val r1 = theme.skyBottom.first + (theme.skyTop.first - theme.skyBottom.first) * t1
            val g1 = theme.skyBottom.second + (theme.skyTop.second - theme.skyBottom.second) * t1
            val b1 = theme.skyBottom.third + (theme.skyTop.third - theme.skyBottom.third) * t1
            val mr = (r0 + r1) * 0.5f; val mg = (g0 + g1) * 0.5f; val mb = (b0 + b1) * 0.5f
            for (si in 0 until segs) {
                val a0 = (si * Math.PI * 2.0 / segs).toFloat()
                val a1 = ((si + 1) * Math.PI * 2.0 / segs).toFloat()
                // Inward facing quads
                m.quad(
                    cos(a1) * rad0, y0 - 20f, sin(a1) * rad0,
                    cos(a0) * rad0, y0 - 20f, sin(a0) * rad0,
                    cos(a0) * rad1, y1 - 20f, sin(a0) * rad1,
                    cos(a1) * rad1, y1 - 20f, sin(a1) * rad1,
                    mr, mg, mb, mat = 2f
                )
            }
        }
        return m.build()
    }
}
