package com.example.engine

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.model.CarCustomization
import com.example.model.CarModelId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

enum class ShowcaseFocus {
    DEFAULT,
    WHEELS,
    SPOILER,
    NEON,
    PLATE
}

/**
 * Renders the selected 3D car on a transparent GLSurfaceView directly over the
 * neon garage turntable backdrop, with touch-drag orbit rotation and live tuning updates.
 */
class GarageGLRenderer : GLSurfaceView.Renderer {
    private lateinit var shader: MainShaderProgram
    private lateinit var texCarShader: TexturedCarShaderProgram
    private lateinit var plateShader: TexturedQuadShader

    private var carBuffers: CarModelBuffers? = null
    private var partTexIds: Map<Int, Int> = emptyMap()
    private var plateTexId: Int = 0
    private var plateDirty: Boolean = true
    private var pendingPlateText: String = "GT3PRO"

    @Volatile private var desiredCarId: CarModelId = CarModelId.MUSTANG_GT3
    @Volatile private var desiredCustom: CarCustomization = CarCustomization()
    @Volatile private var desiredCustomVersion: Long = 0L
    @Volatile private var rebuildCarFlag: Boolean = true

    @Volatile var userYawDeg: Float = -34f
    @Volatile var autoSpinEnabled: Boolean = true
    @Volatile private var focus: ShowcaseFocus = ShowcaseFocus.DEFAULT

    private var curCamDist = 6.2f
    private var curCamHeight = 1.95f
    private var curLookY = 0.62f
    private var curYaw = -34f
    private var lastFrameNs = 0L

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val wheelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private val plateVerts: FloatBuffer
    private val plateUvs: FloatBuffer

    init {
        val v = floatArrayOf(
            -0.5f, -0.5f, 0f,
             0.5f, -0.5f, 0f,
             0.5f,  0.5f, 0f,
            -0.5f, -0.5f, 0f,
             0.5f,  0.5f, 0f,
            -0.5f,  0.5f, 0f
        )
        val u = floatArrayOf(
            1f, 1f,
            0f, 1f,
            0f, 0f,
            1f, 1f,
            0f, 0f,
            1f, 0f
        )
        plateVerts = ByteBuffer.allocateDirect(v.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(v); position(0)
        }
        plateUvs = ByteBuffer.allocateDirect(u.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(u); position(0)
        }
    }

    fun updateCar(carId: CarModelId, customization: CarCustomization, customModelVersion: Long = 0L) {
        if (carId != desiredCarId || customization != desiredCustom || customModelVersion != desiredCustomVersion) {
            desiredCarId = carId
            desiredCustom = customization
            desiredCustomVersion = customModelVersion
            pendingPlateText = customization.plateText
            rebuildCarFlag = true
            plateDirty = true
        }
    }

    fun setFocus(newFocus: ShowcaseFocus) {
        focus = newFocus
        when (newFocus) {
            ShowcaseFocus.WHEELS -> {
                userYawDeg = 92f
                autoSpinEnabled = false
            }
            ShowcaseFocus.SPOILER -> {
                userYawDeg = 148f
                autoSpinEnabled = false
            }
            ShowcaseFocus.PLATE -> {
                userYawDeg = 180f
                autoSpinEnabled = false
            }
            ShowcaseFocus.NEON -> {
                userYawDeg = -40f
                autoSpinEnabled = true
            }
            ShowcaseFocus.DEFAULT -> {
                userYawDeg = -34f
                autoSpinEnabled = true
            }
        }
    }

    fun onDrag(deltaX: Float) {
        autoSpinEnabled = false
        userYawDeg += deltaX * 0.42f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        shader = MainShaderProgram()
        texCarShader = TexturedCarShaderProgram()
        plateShader = TexturedQuadShader()
        partTexIds = emptyMap()
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        plateTexId = ids[0]
        rebuildCarFlag = true
        plateDirty = true
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.5f, 80f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = now

        if (rebuildCarFlag) {
            deleteCustomTextures()
            val built = CarMeshFactory.buildCar(desiredCarId, desiredCustom)
            carBuffers = built
            partTexIds = uploadCustomTextures(built.customParts)
            rebuildCarFlag = false
        }
        if (plateDirty && plateTexId != 0) {
            val bmp = CarMeshFactory.createLicensePlateBitmap(pendingPlateText)
            uploadTexture(plateTexId, bmp)
            bmp.recycle()
            plateDirty = false
        }

        val targetDist: Float
        val targetHeight: Float
        val targetLookY: Float
        when (focus) {
            ShowcaseFocus.WHEELS -> { targetDist = 4.0f; targetHeight = 0.80f; targetLookY = 0.40f }
            ShowcaseFocus.SPOILER -> { targetDist = 4.8f; targetHeight = 1.85f; targetLookY = 0.88f }
            ShowcaseFocus.PLATE -> { targetDist = 3.5f; targetHeight = 0.90f; targetLookY = 0.54f }
            ShowcaseFocus.NEON -> { targetDist = 5.8f; targetHeight = 1.50f; targetLookY = 0.45f }
            ShowcaseFocus.DEFAULT -> { targetDist = 5.25f; targetHeight = 1.65f; targetLookY = 0.58f }
        }
        val lerp = (dt * 5.5f).coerceIn(0f, 1f)
        curCamDist += (targetDist - curCamDist) * lerp
        curCamHeight += (targetHeight - curCamHeight) * lerp
        curLookY += (targetLookY - curLookY) * lerp

        if (autoSpinEnabled) {
            userYawDeg += dt * 16f
        }
        curYaw += (userYawDeg - curYaw) * (dt * 8f).coerceIn(0f, 1f)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val yawRad = Math.toRadians(curYaw.toDouble())
        val camX = sin(yawRad).toFloat() * curCamDist
        val camZ = cos(yawRad).toFloat() * curCamDist
        val camY = curCamHeight

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, curLookY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val car = carBuffers ?: return

        GLES20.glUseProgram(shader.programId)
        GLES20.glUniform3f(shader.uLightDir, 0.45f, 0.78f, 0.62f)
        GLES20.glUniform3f(shader.uSkyColor, 0.72f, 0.88f, 1.0f)
        GLES20.glUniform3f(shader.uGroundColor, 0.16f, 0.34f, 0.64f)
        GLES20.glUniform3f(shader.uFogColor, 0.04f, 0.12f, 0.30f)
        GLES20.glUniform1f(shader.uFogNear, 40f)
        GLES20.glUniform1f(shader.uFogFar, 120f)
        GLES20.glUniform3f(shader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform1f(shader.uGlowBoost, 0.42f)
        GLES20.glUniform1f(shader.uIsNight, 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)

        // Draw neon underglow halo first with depth write disabled so it glows cleanly
        car.neonMesh?.let { neon ->
            GLES20.glDepthMask(false)
            shader.drawMesh(neon)
            GLES20.glDepthMask(true)
        }

        // Draw main car body (textured sub-meshes for imported GLB/OBJ cars when present)
        if (car.customParts.isNotEmpty()) {
            var usingTextured = false
            for (part in car.customParts) {
                val texId = if (part.textureBitmap != null && part.uvBuffer != null) partTexIds[part.textureKey] else null
                if (texId != null && texId != 0 && part.uvBuffer != null) {
                    if (!usingTextured) {
                        GLES20.glUseProgram(texCarShader.programId)
                        GLES20.glUniform3f(texCarShader.uLightDir, 0.45f, 0.78f, 0.62f)
                        GLES20.glUniform3f(texCarShader.uSkyColor, 0.72f, 0.88f, 1.0f)
                        GLES20.glUniform3f(texCarShader.uGroundColor, 0.16f, 0.34f, 0.64f)
                        GLES20.glUniform3f(texCarShader.uFogColor, 0.04f, 0.12f, 0.30f)
                        GLES20.glUniform1f(texCarShader.uFogNear, 40f)
                        GLES20.glUniform1f(texCarShader.uFogFar, 120f)
                        GLES20.glUniform3f(texCarShader.uCameraPos, camX, camY, camZ)
                        GLES20.glUniform1f(texCarShader.uGlowBoost, 0.42f)
                        GLES20.glUniformMatrix4fv(texCarShader.uModelMatrix, 1, false, modelMatrix, 0)
                        GLES20.glUniformMatrix4fv(texCarShader.uMvpMatrix, 1, false, mvpMatrix, 0)
                        usingTextured = true
                    }
                    texCarShader.drawTexturedMesh(part.mesh, part.uvBuffer, texId)
                } else {
                    if (usingTextured) {
                        GLES20.glUseProgram(shader.programId)
                        usingTextured = false
                    }
                    shader.drawMesh(part.mesh)
                }
            }
            if (usingTextured) {
                GLES20.glUseProgram(shader.programId)
            }
        } else {
            shader.drawMesh(car.bodyMesh)
        }

        // Draw 4 wheels (skipped when an imported GLB already includes its own wheels)
        if (!car.skipProceduralWheels) {
            for (wm in car.wheelOffsets) {
                Matrix.setIdentityM(wheelMatrix, 0)
                Matrix.translateM(wheelMatrix, 0, wm.x, wm.y, wm.z)
                if (wm.isFront && focus == ShowcaseFocus.DEFAULT) {
                    Matrix.rotateM(wheelMatrix, 0, 12f, 0f, 1f, 0f)
                }
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, wheelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, wheelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
                shader.drawMesh(car.wheelMesh)
            }
        }

        // Draw license plate texture on rear bumper
        if (plateTexId != 0) {
            GLES20.glUseProgram(plateShader.programId)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, car.plateMountY, car.plateMountZ)
            Matrix.scaleM(modelMatrix, 0, car.plateWidth, car.plateHeight, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(plateShader.uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(plateShader.uAlpha, 1f)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, plateTexId)
            GLES20.glUniform1i(plateShader.uTexture, 0)

            GLES20.glVertexAttribPointer(plateShader.aPos, 3, GLES20.GL_FLOAT, false, 0, plateVerts)
            GLES20.glEnableVertexAttribArray(plateShader.aPos)
            GLES20.glVertexAttribPointer(plateShader.aUv, 2, GLES20.GL_FLOAT, false, 0, plateUvs)
            GLES20.glEnableVertexAttribArray(plateShader.aUv)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }
    }

    private fun uploadCustomTextures(parts: List<CarMeshPart>): Map<Int, Int> {
        if (parts.isEmpty()) return emptyMap()
        val map = HashMap<Int, Int>()
        for (part in parts) {
            val bmp = part.textureBitmap ?: continue
            if (part.textureKey < 0 || map.containsKey(part.textureKey) || bmp.isRecycled) continue
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            val texId = ids[0]
            if (texId != 0) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
                map[part.textureKey] = texId
            }
        }
        return map
    }

    private fun deleteCustomTextures() {
        if (partTexIds.isEmpty()) return
        val ids = partTexIds.values.filter { it != 0 }.toIntArray()
        if (ids.isNotEmpty()) {
            GLES20.glDeleteTextures(ids.size, ids, 0)
        }
        partTexIds = emptyMap()
    }

    private fun uploadTexture(texId: Int, bmp: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
    }
}
