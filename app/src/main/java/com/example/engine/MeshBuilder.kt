package com.example.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout:
 * [x, y, z, nx, ny, nz, r, g, b, a, mat] -> 11 floats per vertex (44 bytes)
 * mat:
 *   0f = matte/rubber/concrete
 *   1f = glossy metallic car paint (clearcoat specular + fresnel)
 *   2f = emissive (lights, neon, flames, glowing windows)
 *   3f = tinted reflective glass
 *   4f = polished chrome / alloy
 */
class MeshData(val buffer: FloatBuffer, val vertexCount: Int) {
    companion object {
        const val FLOATS_PER_VERTEX = 11
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class MeshBuilder(initialFloats: Int = 11 * 1024) {
    private var data = FloatArray(initialFloats)
    private var size = 0

    private fun ensureCapacity(extra: Int) {
        if (size + extra > data.size) {
            var newSize = data.size * 2
            while (newSize < size + extra) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f
    ) {
        ensureCapacity(11)
        val i = size
        data[i] = x
        data[i + 1] = y
        data[i + 2] = z
        data[i + 3] = nx
        data[i + 4] = ny
        data[i + 5] = nz
        data[i + 6] = r
        data[i + 7] = g
        data[i + 8] = b
        data[i + 9] = a
        data[i + 10] = mat
        size = i + 11
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) {
            nx /= len; ny /= len; nz /= len
        } else {
            nx = 0f; ny = 1f; nz = 0f
        }
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a, mat)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a, mat)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a, mat)
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f
    ) {
        tri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a, mat)
        tri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, a, mat)
    }

    fun quadSmooth(
        x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float,
        x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float,
        x3: Float, y3: Float, z3: Float, nx3: Float, ny3: Float, nz3: Float,
        x4: Float, y4: Float, z4: Float, nx4: Float, ny4: Float, nz4: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f
    ) {
        vertex(x1, y1, z1, nx1, ny1, nz1, r, g, b, a, mat)
        vertex(x2, y2, z2, nx2, ny2, nz2, r, g, b, a, mat)
        vertex(x3, y3, z3, nx3, ny3, nz3, r, g, b, a, mat)
        vertex(x1, y1, z1, nx1, ny1, nz1, r, g, b, a, mat)
        vertex(x3, y3, z3, nx3, ny3, nz3, r, g, b, a, mat)
        vertex(x4, y4, z4, nx4, ny4, nz4, r, g, b, a, mat)
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // +Z front
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a, mat)
        // -Z back
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a, mat)
        // +X right
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a, mat)
        // -X left
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a, mat)
        // +Y top
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a, mat)
        // -Y bottom
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a, mat)
    }

    /**
     * Tapered/angled prism between z0 (rear) and z1 (front), centered at X=0 (or cx).
     */
    fun loftBox(
        z0: Float, z1: Float,
        yBot0: Float, yTop0: Float, wBot0: Float, wTop0: Float,
        yBot1: Float, yTop1: Float, wBot1: Float, wTop1: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 1f,
        cx: Float = 0f,
        capBack: Boolean = true,
        capFront: Boolean = true,
        topColorOverride: Triple<Float, Float, Float>? = null,
        topMatOverride: Float? = null,
        sideColorOverride: Triple<Float, Float, Float>? = null,
        sideMatOverride: Float? = null
    ) {
        val lb0 = cx - wBot0; val rb0 = cx + wBot0
        val lt0 = cx - wTop0; val rt0 = cx + wTop0
        val lb1 = cx - wBot1; val rb1 = cx + wBot1
        val lt1 = cx - wTop1; val rt1 = cx + wTop1

        val tr = topColorOverride?.first ?: r
        val tg = topColorOverride?.second ?: g
        val tb = topColorOverride?.third ?: b
        val tMat = topMatOverride ?: mat

        val sr = sideColorOverride?.first ?: r
        val sg = sideColorOverride?.second ?: g
        val sb = sideColorOverride?.third ?: b
        val sMat = sideMatOverride ?: mat

        // Top
        quad(lt1, yTop1, z1, rt1, yTop1, z1, rt0, yTop0, z0, lt0, yTop0, z0, tr, tg, tb, a, tMat)
        // Bottom
        quad(lb0, yBot0, z0, rb0, yBot0, z0, rb1, yBot1, z1, lb1, yBot1, z1, sr * 0.45f, sg * 0.45f, sb * 0.45f, a, 0f)
        // Right
        quad(rb1, yBot1, z1, rb0, yBot0, z0, rt0, yTop0, z0, rt1, yTop1, z1, sr, sg, sb, a, sMat)
        // Left
        quad(lb0, yBot0, z0, lb1, yBot1, z1, lt1, yTop1, z1, lt0, yTop0, z0, sr, sg, sb, a, sMat)
        // Back (-Z)
        if (capBack) {
            quad(rb0, yBot0, z0, lb0, yBot0, z0, lt0, yTop0, z0, rt0, yTop0, z0, r, g, b, a, mat)
        }
        // Front (+Z)
        if (capFront) {
            quad(lb1, yBot1, z1, rb1, yBot1, z1, rt1, yTop1, z1, lt1, yTop1, z1, r, g, b, a, mat)
        }
    }

    /**
     * Cylinder aligned along X axis (ideal for wheels & axles).
     */
    fun cylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f,
        capColor: Triple<Float, Float, Float>? = null,
        capMat: Float = mat
    ) {
        val hx = width * 0.5f
        val x0 = cx - hx
        val x1 = cx + hx
        val cr = capColor?.first ?: r
        val cg = capColor?.second ?: g
        val cb = capColor?.third ?: b
        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val y0 = sin(a0); val z0 = cos(a0)
            val y1 = sin(a1); val z1 = cos(a1)
            quadSmooth(
                x0, cy + y0 * radius, cz + z0 * radius, 0f, y0, z0,
                x1, cy + y0 * radius, cz + z0 * radius, 0f, y0, z0,
                x1, cy + y1 * radius, cz + z1 * radius, 0f, y1, z1,
                x0, cy + y1 * radius, cz + z1 * radius, 0f, y1, z1,
                r, g, b, a, mat
            )
            // Outer caps
            tri(
                x1, cy, cz,
                x1, cy + y0 * radius, cz + z0 * radius,
                x1, cy + y1 * radius, cz + z1 * radius,
                cr, cg, cb, a, capMat
            )
            tri(
                x0, cy, cz,
                x0, cy + y1 * radius, cz + z1 * radius,
                x0, cy + y0 * radius, cz + z0 * radius,
                cr, cg, cb, a, capMat
            )
        }
    }

    /**
     * Cylinder aligned along Y axis (ideal for tree trunks, lamp posts, pillars).
     */
    fun cylinderY(
        cx: Float, y0: Float, y1: Float, cz: Float,
        rBot: Float, rTop: Float, segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f
    ) {
        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            quadSmooth(
                cx + c0 * rBot, y0, cz + s0 * rBot, c0, 0.1f, s0,
                cx + c1 * rBot, y0, cz + s1 * rBot, c1, 0.1f, s1,
                cx + c1 * rTop, y1, cz + s1 * rTop, c1, 0.1f, s1,
                cx + c0 * rTop, y1, cz + s0 * rTop, c0, 0.1f, s0,
                r, g, b, a, mat
            )
        }
    }

    /**
     * Cylinder aligned along Z axis (ideal for exhaust pipes & nitro flames).
     */
    fun cylinderZ(
        cx: Float, cy: Float, z0: Float, z1: Float,
        r0: Float, r1: Float, segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 2f
    ) {
        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            quadSmooth(
                cx + c0 * r0, cy + s0 * r0, z0, c0, s0, 0f,
                cx + c0 * r1, cy + s0 * r1, z1, c0, s0, 0f,
                cx + c1 * r1, cy + s1 * r1, z1, c1, s1, 0f,
                cx + c1 * r0, cy + s1 * r0, z0, c1, s1, 0f,
                r, g, b, a, mat
            )
        }
    }

    /**
     * Oriented quad/panel strip helper for wings, splitters, racing stripes.
     */
    fun boxSymmetricX(
        absX: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        mat: Float = 0f
    ) {
        box(absX, cy, cz, sx, sy, sz, r, g, b, a, mat)
        if (absX > 0.001f) {
            box(-absX, cy, cz, sx, sy, sz, r, g, b, a, mat)
        }
    }

    fun build(): MeshData {
        val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, size)
        fb.position(0)
        return MeshData(fb, size / MeshData.FLOATS_PER_VERTEX)
    }
}

fun argbToRgb(hex: Long): Triple<Float, Float, Float> {
    val r = ((hex shr 16) and 0xFFL).toFloat() / 255f
    val g = ((hex shr 8) and 0xFFL).toFloat() / 255f
    val b = (hex and 0xFFL).toFloat() / 255f
    return Triple(r, g, b)
}
