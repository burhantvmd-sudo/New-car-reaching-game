package com.example.engine

import android.content.Context
import kotlin.math.max
import kotlin.math.min

/**
 * Memory-safe Wavefront .OBJ loader for user-supplied 3D car models placed under
 * app/src/main/assets/cars/ (e.g., ferrari_sf26.obj, mustang.obj, audi_r8c.obj, audi_90.obj).
 * Streams lines incrementally, normalizes scale to real racing proportions (~5.1m for F1),
 * places tires on Y = 0, and supports both positive/negative OBJ indices.
 */
object ObjModelLoader {
    fun hasAsset(context: Context, assetPath: String): Boolean {
        return runCatching {
            context.assets.open(assetPath).use { true }
        }.getOrDefault(false)
    }

    fun loadFromAssets(
        context: Context,
        assetPath: String,
        targetLengthMeters: Float = 5.05f,
        paintRgb: Triple<Float, Float, Float> = Triple(0.86f, 0.04f, 0.04f),
        materialId: Float = 1f,
        maxTriangles: Int = 18_000
    ): MeshData? {
        return runCatching {
            val verts = ArrayList<FloatArray>(2048)
            val norms = ArrayList<FloatArray>(2048)
            val faces = ArrayList<IntArray>(4096)

            context.assets.open(assetPath).bufferedReader().useLines { seq ->
                for (raw in seq) {
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) continue
                    when {
                        line.startsWith("v ") -> {
                            val p = line.split(Regex("\\s+"))
                            if (p.size >= 4) {
                                val x = p[1].toFloatOrNull() ?: continue
                                val y = p[2].toFloatOrNull() ?: continue
                                val z = p[3].toFloatOrNull() ?: continue
                                verts.add(floatArrayOf(x, y, z))
                            }
                        }
                        line.startsWith("vn ") -> {
                            val p = line.split(Regex("\\s+"))
                            if (p.size >= 4) {
                                val x = p[1].toFloatOrNull() ?: continue
                                val y = p[2].toFloatOrNull() ?: continue
                                val z = p[3].toFloatOrNull() ?: continue
                                norms.add(floatArrayOf(x, y, z))
                            }
                        }
                        line.startsWith("f ") && faces.size < maxTriangles -> {
                            val tokens = line.split(Regex("\\s+")).drop(1)
                            val poly = tokens.mapNotNull { tok ->
                                val sub = tok.split("/")
                                val vi = sub[0].toIntOrNull() ?: return@mapNotNull null
                                val resolvedV = if (vi > 0) vi - 1 else verts.size + vi
                                if (resolvedV !in verts.indices) return@mapNotNull null
                                val ni = sub.getOrNull(2)?.toIntOrNull()?.let {
                                    val r = if (it > 0) it - 1 else norms.size + it
                                    if (r in norms.indices) r else -1
                                } ?: -1
                                resolvedV to ni
                            }
                            for (i in 1 until poly.size - 1) {
                                if (faces.size >= maxTriangles) break
                                val a = poly[0]; val b = poly[i]; val c = poly[i + 1]
                                faces.add(intArrayOf(a.first, b.first, c.first, a.second, b.second, c.second))
                            }
                        }
                    }
                }
            }

            if (verts.isEmpty() || faces.isEmpty()) return null

            var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
            for (v in verts) {
                minX = min(minX, v[0]); maxX = max(maxX, v[0])
                minY = min(minY, v[1]); maxY = max(maxY, v[1])
                minZ = min(minZ, v[2]); maxZ = max(maxZ, v[2])
            }
            val spanZ = (maxZ - minZ).coerceAtLeast(0.01f)
            val spanX = (maxX - minX).coerceAtLeast(0.01f)
            val longest = max(spanZ, spanX)
            val scale = targetLengthMeters / longest
            val cx = (minX + maxX) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            val swapXZ = spanX > spanZ

            val builder = MeshBuilder(11 * faces.size * 3)
            for (f in faces) {
                val p1 = verts[f[0]]; val p2 = verts[f[1]]; val p3 = verts[f[2]]
                fun tx(p: FloatArray) = ((if (swapXZ) p[2] - cz else p[0] - cx) * scale)
                fun ty(p: FloatArray) = ((p[1] - minY) * scale)
                fun tz(p: FloatArray) = ((if (swapXZ) p[0] - cx else p[2] - cz) * scale)

                if (f[3] >= 0 && f[4] >= 0 && f[5] >= 0) {
                    val n1 = norms[f[3]]; val n2 = norms[f[4]]; val n3 = norms[f[5]]
                    fun nx(n: FloatArray) = if (swapXZ) n[2] else n[0]
                    fun nz(n: FloatArray) = if (swapXZ) n[0] else n[2]
                    builder.vertex(tx(p1), ty(p1), tz(p1), nx(n1), n1[1], nz(n1), paintRgb.first, paintRgb.second, paintRgb.third, 1f, materialId)
                    builder.vertex(tx(p2), ty(p2), tz(p2), nx(n2), n2[1], nz(n2), paintRgb.first, paintRgb.second, paintRgb.third, 1f, materialId)
                    builder.vertex(tx(p3), ty(p3), tz(p3), nx(n3), n3[1], nz(n3), paintRgb.first, paintRgb.second, paintRgb.third, 1f, materialId)
                } else {
                    builder.tri(
                        tx(p1), ty(p1), tz(p1),
                        tx(p2), ty(p2), tz(p2),
                        tx(p3), ty(p3), tz(p3),
                        paintRgb.first, paintRgb.second, paintRgb.third, 1f, materialId
                    )
                }
            }
            builder.build()
        }.getOrNull()
    }

    fun parseBytes(
        bytes: ByteArray,
        targetLengthMeters: Float = 4.95f,
        paintRgb: Triple<Float, Float, Float> = Triple(0.16f, 0.46f, 0.94f),
        materialId: Float = 1f,
        maxTriangles: Int = 28_000
    ): MeshData? {
        return runCatching {
            val verts = ArrayList<FloatArray>(2048)
            val vertColors = ArrayList<FloatArray?>(2048)
            val norms = ArrayList<FloatArray>(2048)
            val faces = ArrayList<IntArray>(4096)

            bytes.inputStream().bufferedReader().useLines { seq ->
                for (raw in seq) {
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) continue
                    when {
                        line.startsWith("v ") -> {
                            val p = line.split(Regex("\\s+"))
                            if (p.size >= 4) {
                                val x = p[1].toFloatOrNull() ?: continue
                                val y = p[2].toFloatOrNull() ?: continue
                                val z = p[3].toFloatOrNull() ?: continue
                                verts.add(floatArrayOf(x, y, z))
                                if (p.size >= 7) {
                                    val rc = p[4].toFloatOrNull()
                                    val gc = p[5].toFloatOrNull()
                                    val bc = p[6].toFloatOrNull()
                                    if (rc != null && gc != null && bc != null) {
                                        val norm = if (rc > 1.01f || gc > 1.01f || bc > 1.01f) 255f else 1f
                                        vertColors.add(floatArrayOf((rc / norm).coerceIn(0f, 1f), (gc / norm).coerceIn(0f, 1f), (bc / norm).coerceIn(0f, 1f)))
                                    } else {
                                        vertColors.add(null)
                                    }
                                } else {
                                    vertColors.add(null)
                                }
                            }
                        }
                        line.startsWith("vn ") -> {
                            val p = line.split(Regex("\\s+"))
                            if (p.size >= 4) {
                                val x = p[1].toFloatOrNull() ?: continue
                                val y = p[2].toFloatOrNull() ?: continue
                                val z = p[3].toFloatOrNull() ?: continue
                                norms.add(floatArrayOf(x, y, z))
                            }
                        }
                        line.startsWith("f ") && faces.size < maxTriangles -> {
                            val tokens = line.split(Regex("\\s+")).drop(1)
                            val poly = tokens.mapNotNull { tok ->
                                val sub = tok.split("/")
                                val vi = sub[0].toIntOrNull() ?: return@mapNotNull null
                                val resolvedV = if (vi > 0) vi - 1 else verts.size + vi
                                if (resolvedV !in verts.indices) return@mapNotNull null
                                val ni = sub.getOrNull(2)?.toIntOrNull()?.let {
                                    val r = if (it > 0) it - 1 else norms.size + it
                                    if (r in norms.indices) r else -1
                                } ?: -1
                                resolvedV to ni
                            }
                            for (i in 1 until poly.size - 1) {
                                if (faces.size >= maxTriangles) break
                                val a = poly[0]; val b = poly[i]; val c = poly[i + 1]
                                faces.add(intArrayOf(a.first, b.first, c.first, a.second, b.second, c.second))
                            }
                        }
                    }
                }
            }

            if (verts.isEmpty() || faces.isEmpty()) return null
            var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
            for (v in verts) {
                minX = min(minX, v[0]); maxX = max(maxX, v[0])
                minY = min(minY, v[1]); maxY = max(maxY, v[1])
                minZ = min(minZ, v[2]); maxZ = max(maxZ, v[2])
            }
            val spanZ = (maxZ - minZ).coerceAtLeast(0.01f)
            val spanX = (maxX - minX).coerceAtLeast(0.01f)
            val longest = max(spanZ, spanX)
            val scale = targetLengthMeters / longest
            val cx = (minX + maxX) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            val swapXZ = spanX > spanZ

            fun vCol(idx: Int): Triple<Float, Float, Float> {
                val c = vertColors.getOrNull(idx) ?: return paintRgb
                return Triple(c[0], c[1], c[2])
            }

            val builder = MeshBuilder(11 * faces.size * 3)
            for (f in faces) {
                val p1 = verts[f[0]]; val p2 = verts[f[1]]; val p3 = verts[f[2]]
                val c1 = vCol(f[0]); val c2 = vCol(f[1]); val c3 = vCol(f[2])
                fun tx(p: FloatArray) = ((if (swapXZ) p[2] - cz else p[0] - cx) * scale)
                fun ty(p: FloatArray) = ((p[1] - minY) * scale)
                fun tz(p: FloatArray) = ((if (swapXZ) p[0] - cx else p[2] - cz) * scale)
                if (f[3] >= 0 && f[4] >= 0 && f[5] >= 0) {
                    val n1 = norms[f[3]]; val n2 = norms[f[4]]; val n3 = norms[f[5]]
                    fun nx(n: FloatArray) = if (swapXZ) n[2] else n[0]
                    fun nz(n: FloatArray) = if (swapXZ) n[0] else n[2]
                    builder.vertex(tx(p1), ty(p1), tz(p1), nx(n1), n1[1], nz(n1), c1.first, c1.second, c1.third, 1f, materialId)
                    builder.vertex(tx(p2), ty(p2), tz(p2), nx(n2), n2[1], nz(n2), c2.first, c2.second, c2.third, 1f, materialId)
                    builder.vertex(tx(p3), ty(p3), tz(p3), nx(n3), n3[1], nz(n3), c3.first, c3.second, c3.third, 1f, materialId)
                } else {
                    val x1 = tx(p1); val y1 = ty(p1); val z1 = tz(p1)
                    val x2 = tx(p2); val y2 = ty(p2); val z2 = tz(p2)
                    val x3 = tx(p3); val y3 = ty(p3); val z3 = tz(p3)
                    val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
                    val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
                    var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
                    val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                    nx /= len; ny /= len; nz /= len
                    builder.vertex(x1, y1, z1, nx, ny, nz, c1.first, c1.second, c1.third, 1f, materialId)
                    builder.vertex(x2, y2, z2, nx, ny, nz, c2.first, c2.second, c2.third, 1f, materialId)
                    builder.vertex(x3, y3, z3, nx, ny, nz, c3.first, c3.second, c3.third, 1f, materialId)
                }
            }
            builder.build()
        }.getOrNull()
    }
}
