package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import com.example.audio.RaceAudioEngine
import com.example.model.CameraMode
import com.example.model.CarCatalog
import com.example.model.CarCustomization
import com.example.model.CarModelId
import com.example.model.HudSnapshot
import com.example.model.MiniMapPoint
import com.example.model.RaceMode
import com.example.model.RaceResult
import com.example.model.RemoteCarPose
import com.example.model.TrackId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time 3D OpenGL ES racing engine supporting:
 *  - Verified OpenGL RH steering (Left steers LEFT, Right steers RIGHT)
 *  - Zero-AI online multiplayer with dead-reckoning & lap-wrap-safe interpolation
 *  - Opposite-lane grid starts for host vs guest (no overlapping spawns)
 *  - Pre-allocated matrices and main-thread UI callbacks
 */
class RaceGLRenderer(
    private val trackId: TrackId,
    private val mode: RaceMode,
    private val totalLaps: Int,
    private val isHost: Boolean,
    private val playerCarId: CarModelId,
    private val playerCustom: CarCustomization,
    private val opponentCarId: CarModelId,
    private val opponentCustom: CarCustomization,
    private val opponentLabel: String,
    private val initialCameraMode: CameraMode,
    private val audioEngine: RaceAudioEngine?,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onRaceFinished: (RaceResult) -> Unit,
    private val onSendLocalPose: ((RemoteCarPose) -> Unit)? = null
) : GLSurfaceView.Renderer {

    private val isOnlineMode: Boolean = mode.isOnline
    private val isSoloMode: Boolean = mode.isSolo
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var shader: MainShaderProgram
    private lateinit var texCarShader: TexturedCarShaderProgram
    private lateinit var plateShader: TexturedQuadShader
    private lateinit var track: RaceTrack
    private lateinit var playerMesh: CarModelBuffers
    private lateinit var opponentMesh: CarModelBuffers
    private var playerPartTexIds: Map<Int, Int> = emptyMap()
    private var opponentPartTexIds: Map<Int, Int> = emptyMap()
    private var sparkMesh: MeshData? = null
    private var smokeMesh: MeshData? = null
    private var shadowMesh: MeshData? = null

    private var playerPlateTexId = 0
    private var aspect = 1.77f

    // Generous opposite lanes on the wider 33m 4-lane track
    private val playerStartLane = if (isSoloMode) 0f else if (isOnlineMode && !isHost) 4.6f else -4.6f
    private val opponentStartLane = if (isOnlineMode && !isHost) -4.6f else 4.6f

    // Bold, real-racing-game car proportions on the 33m highway
    private val carScale = 1.42f

    // Realistic world-travel scaling so 200+ km/h feels controllable and true to real racing games
    private val worldSpeedScale = 0.48f

    // Player physics state
    private var pProgress = 0.002f
    private var pLateral = playerStartLane
    private var pLatVel = 0f
    private var pFilteredSteer = 0f
    private var pSpeed = 0f // displayed-basis m/s (world step multiplied by worldSpeedScale)
    private var pHeadingErr = 0f
    private var pSlipAngleDeg = 0f
    private var pPitchDeg = 0f
    private var pRollDeg = 0f
    private var pGear = 1
    private var pRpmNorm = 0.18f
    private var pWheelSpin = 0f
    private var pLap = 1
    private var pNitro = 0.85f
    private var pNitroActive = false
    private var pTopSpeedKmh = 0f
    private var pFinished = false
    private var pFinishTimeMs = 0L
    private var pDriftScore = 0
    private var pActiveDriftPts = 0f
    private var pDriftComboTimer = 0f
    private var pSurfaceLabel = "ASPHALT"

    // Opponent state (real remote player in online mode; AI only in OFFLINE_AI; unused in solo modes)
    private var oProgress = if (isOnlineMode) 0.002f else 0.003f
    private var oLateral = opponentStartLane
    private var oTargetLane = opponentStartLane
    private var oTargetProgress = if (isOnlineMode) 0.002f else 0.003f
    private var oTargetLateral = opponentStartLane
    private var oTargetSpeed = 0f
    private var oSpeed = 0f
    private var oWheelSpin = 0f
    private var oLap = 1
    private var oNitroActive = false
    private var oBraking = false
    private var oSteer = 0f
    private var oFinished = false
    private var oFinishTimeMs = 0L
    private var lastAppliedRemoteTs = 0L
    private var hasReceivedRemotePose = false

    // Lightweight 3D drift smoke puff pool
    private data class SmokePuff(
        var x: Float = 0f, var y: Float = 0f, var z: Float = 0f,
        var life: Float = 0f, var scale: Float = 0.3f
    )
    private val smokePuffs = Array(18) { SmokePuff() }
    private var smokeIndex = 0
    private var smokeSpawnTimer = 0f

    // Race timing & flow
    private var rivalReadyReceived = !isOnlineMode
    private var countdownSec = 3.2f
    private var lastCountdownBeep = 4
    private var raceTimeMs = 0L
    private var raceStarted = false
    private var resultDispatched = false
    private var lastFrameNs = 0L
    private var hudTimer = 0f
    private var netTimer = 0f
    private var collisionFlash = 0f
    private var cameraShake = 0f
    private var curFov = 58f
    private var camPosX = 0f
    private var camPosY = 4f
    private var camPosZ = -10f
    private var camInit = false

    // Thread-safe player input flags
    @Volatile var steerInput: Float = 0f // -1 = LEFT on screen, +1 = RIGHT on screen
    @Volatile var throttleInput: Boolean = false
    @Volatile var brakeInput: Boolean = false
    @Volatile var nitroInput: Boolean = false
    @Volatile var isPaused: Boolean = false
    @Volatile var cameraMode: CameraMode = initialCameraMode
    @Volatile var remotePeerPose: RemoteCarPose? = null
    @Volatile var isPeerConnected: Boolean = false

    private val playerSpec = CarCatalog.get(playerCarId)
    private val opponentSpec = CarCatalog.get(opponentCarId)

    // Pre-allocated matrices to avoid per-frame allocations on the GL thread
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val baseMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val wheelMatrix = FloatArray(16)
    private val exhaustMatrix = FloatArray(16)
    private val plateMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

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
            1f, 1f, 0f, 1f, 0f, 0f,
            1f, 1f, 0f, 0f, 1f, 0f
        )
        plateVerts = ByteBuffer.allocateDirect(v.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(v); position(0)
        }
        plateUvs = ByteBuffer.allocateDirect(u.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(u); position(0)
        }
    }

    fun restart() {
        if (isOnlineMode) return
        pProgress = 0.002f; pLateral = playerStartLane; pLatVel = 0f; pFilteredSteer = 0f; pSpeed = 0f; pHeadingErr = 0f
        pSlipAngleDeg = 0f; pPitchDeg = 0f; pRollDeg = 0f; pGear = 1; pRpmNorm = 0.18f
        pLap = 1; pNitro = 0.85f; pNitroActive = false; pTopSpeedKmh = 0f
        pFinished = false; pFinishTimeMs = 0L
        pDriftScore = 0; pActiveDriftPts = 0f; pDriftComboTimer = 0f; pSurfaceLabel = "ASPHALT"

        oProgress = 0.003f; oLateral = opponentStartLane; oTargetLane = opponentStartLane; oSpeed = 0f
        oLap = 1; oNitroActive = false; oBraking = false; oSteer = 0f; oFinished = false; oFinishTimeMs = 0L

        smokePuffs.forEach { it.life = 0f }
        countdownSec = 3.2f; lastCountdownBeep = 4
        raceTimeMs = 0L; raceStarted = false; resultDispatched = false
        collisionFlash = 0f; cameraShake = 0f; camInit = false
        isPaused = false
    }

    /**
     * Allows FREE_DRIVE players to finish cleanly from the pause menu and collect drift/distance coins.
     */
    fun finishSoloSession() {
        if (!isSoloMode || resultDispatched) return
        pFinished = true
        pFinishTimeMs = raceTimeMs
        dispatchResult()
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shader = MainShaderProgram()
        texCarShader = TexturedCarShaderProgram()
        plateShader = TexturedQuadShader()
        track = TrackFactory.buildTrack(trackId)
        playerMesh = CarMeshFactory.buildCar(playerCarId, playerCustom)
        opponentMesh = CarMeshFactory.buildCar(opponentCarId, opponentCustom)
        playerPartTexIds = uploadCustomTextures(playerMesh.customParts)
        opponentPartTexIds = uploadCustomTextures(opponentMesh.customParts)

        // Contact shadow quad cleanly above asphalt to eliminate z-fighting
        val sh = MeshBuilder(11 * 12)
        sh.quad(-1.18f, 0.055f, 2.45f, 1.18f, 0.055f, 2.45f, 1.18f, 0.055f, -2.45f, -1.18f, 0.055f, -2.45f, 0.02f, 0.03f, 0.06f, 0.50f, mat = 0f)
        shadowMesh = sh.build()

        // Guardrail bump spark diamond
        val sp = MeshBuilder(11 * 24)
        sp.box(0f, 0.35f, 0f, 0.14f, 0.14f, 0.55f, 1.0f, 0.84f, 0.22f, 0.94f, mat = 2f)
        sparkMesh = sp.build()

        // Drift tire smoke puff cube
        val sm = MeshBuilder(11 * 24)
        sm.box(0f, 0f, 0f, 0.65f, 0.50f, 0.65f, 0.92f, 0.95f, 1.0f, 0.38f, mat = 0f)
        smokeMesh = sm.build()

        // Upload rear license plate texture
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        playerPlateTexId = ids[0]
        val bmp = CarMeshFactory.createLicensePlateBitmap(playerCustom.plateText)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, playerPlateTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()

        val theme = track.theme
        GLES20.glClearColor(theme.fogColor.first, theme.fogColor.second, theme.fogColor.third, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        lastFrameNs = System.nanoTime()

        // Signal readiness immediately in online mode so both devices start countdown together
        if (isOnlineMode) {
            sendLocalPose(forceReady = true)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, curFov, aspect, 0.35f, 840f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = (now - lastFrameNs) / 1_000_000_000f
        lastFrameNs = now
        val dt = rawDt.coerceIn(0f, 0.05f)

        // Never freeze an online multiplayer simulation when the local pause overlay is open
        if (!isPaused || isOnlineMode) {
            updateSimulation(dt)
        } else {
            audioEngine?.updateEngine(0f, false)
        }

        renderScene(dt)

        hudTimer += dt
        if (hudTimer >= 0.045f) {
            hudTimer = 0f
            emitHud()
        }
    }

    private fun updateSimulation(dt: Float) {
        val remote = remotePeerPose
        if (isOnlineMode && remote != null && remote.ready) {
            rivalReadyReceived = true
        }

        val waitingForRival = isOnlineMode && !rivalReadyReceived
        if (!waitingForRival && !raceStarted) {
            countdownSec -= dt
            val ceilSec = ceil(countdownSec).toInt()
            if (ceilSec in 1..3 && ceilSec < lastCountdownBeep) {
                lastCountdownBeep = ceilSec
                audioEngine?.playCountdownBeep(false)
            }
            if (countdownSec <= 0.12f) {
                raceStarted = true
                if (!isOnlineMode && !isSoloMode) {
                    oSpeed = 8f
                }
                audioEngine?.playCountdownBeep(true)
            }
        }

        if (raceStarted && !pFinished) {
            raceTimeMs += (dt * 1000f).toLong()
        }

        val activeThrottle = if (isOnlineMode && isPaused) false else throttleInput
        val activeBrake = if (isOnlineMode && isPaused) false else brakeInput
        val activeNitro = if (isOnlineMode && isPaused) false else nitroInput
        val activeSteer = if (isOnlineMode && isPaused) 0f else steerInput

        // True automotive physics: realistic top speed (m/s), gear-ratio torque curve, aero drag, rolling resistance
        val maxSpeedMs = playerSpec.topSpeedKmh / 3.6f
        val wantNitro = raceStarted && !pFinished && activeNitro && pNitro > 0.03f && pSpeed > 4f
        pNitroActive = wantNitro
        if (pNitroActive) {
            pNitro = (pNitro - dt * 0.25f).coerceAtLeast(0f)
        } else if (raceStarted) {
            val driftCharge = if (abs(pSlipAngleDeg) > 6f && pSpeed > 14f) 0.11f else 0.0f
            pNitro = (pNitro + dt * (0.045f + driftCharge)).coerceAtMost(1f)
        }

        val speedRatio = (pSpeed / maxSpeedMs.coerceAtLeast(1f)).coerceIn(0f, 1.35f)
        val effMaxSpeed = if (pNitroActive) maxSpeedMs * playerSpec.nitroPower else maxSpeedMs

        // Curb detection & surface grip
        val curbStart = track.roadHalfWidth - 1.25f
        val onCurb = abs(pLateral) > curbStart
        pSurfaceLabel = if (onCurb) "CURB" else "ASPHALT"
        val surfaceGrip = if (onCurb) 0.88f else 1.0f

        // Longitudinal forces (torque curve -> wheel thrust, aero drag v^2, rolling resistance, braking)
        val prevSpeed = pSpeed
        if (raceStarted) {
            val maxGears = playerSpec.maxGears.coerceIn(4, 8)
            val gearBand = 1.0f / maxGears
            val computedGear = (1 + (speedRatio / gearBand).toInt()).coerceIn(1, maxGears)
            if (computedGear > pGear && pSpeed > 4f) {
                audioEngine?.playGearShift()
            }
            pGear = computedGear
            val bandStart = (pGear - 1) * gearBand
            val inGearFrac = ((speedRatio - bandStart) / gearBand).coerceIn(0f, 1f)
            val targetRpm = if (pSpeed < 0.5f && !activeThrottle) 0.14f else (0.28f + inGearFrac * 0.70f).coerceIn(0.14f, 0.99f)
            pRpmNorm += (targetRpm - pRpmNorm) * (dt * 12f).coerceIn(0f, 1f)

            // Peak torque around lower gears tapering smoothly toward top speed
            val gearTorqueMult = 1.22f - (pGear - 1) * (0.48f / maxGears)
            val rpmPowerFactor = 0.78f + 0.32f * sin(pRpmNorm * PI.toFloat()).coerceAtLeast(0f)
            val aeroDrag = 0.00205f * pSpeed * pSpeed
            val rollingResist = 0.58f + (if (onCurb) 0.85f else 0f)
            val driftScrub = abs(pSlipAngleDeg) * 0.14f

            when {
                pFinished -> {
                    val decel = 11.5f + aeroDrag + rollingResist
                    pSpeed = (pSpeed - decel * dt).coerceAtLeast(0f)
                }
                activeBrake -> {
                    val brakeDecel = (playerSpec.brakeRate * 1.15f) + aeroDrag + rollingResist
                    pSpeed = (pSpeed - brakeDecel * dt).coerceAtLeast(0f)
                }
                activeThrottle || pNitroActive -> {
                    val engineThrust = playerSpec.accelRate * gearTorqueMult * rpmPowerFactor * (if (pNitroActive) 1.48f else 1.0f)
                    val netAccel = engineThrust - aeroDrag - rollingResist - driftScrub
                    pSpeed = (pSpeed + netAccel * dt).coerceIn(0f, effMaxSpeed)
                }
                else -> {
                    val engineBrake = 2.6f + aeroDrag + rollingResist + driftScrub
                    pSpeed = (pSpeed - engineBrake * dt).coerceAtLeast(0f)
                }
            }
        }

        // Crisp, responsive steering matched tightly to the wheel/arrows & front tires
        val absRawSteer = abs(activeSteer)
        val rawTargetSteer = if (absRawSteer < 0.04f) {
            0f
        } else {
            val normalized = ((absRawSteer - 0.04f) / 0.96f).coerceIn(0f, 1f)
            sign(activeSteer) * normalized.pow(1.38f)
        }
        val steerRate = if (abs(rawTargetSteer) < abs(pFilteredSteer) || rawTargetSteer == 0f || sign(rawTargetSteer) != sign(pFilteredSteer)) {
            12.0f // Instant, planted return-to-center & counter-steer feel
        } else {
            6.2f // Crisp turn-in that stays perfectly synchronized with the steering wheel
        }
        pFilteredSteer += (rawTargetSteer - pFilteredSteer) * (dt * steerRate).coerceIn(0f, 1f)
        if (rawTargetSteer == 0f && abs(pFilteredSteer) < 0.015f) {
            pFilteredSteer = 0f
        }
        val curvedSteer = pFilteredSteer

        // Track curvature centrifugal force so fast corners reward steering into the apex
        var centrifugalLat = 0f
        if (raceStarted && !pFinished && pSpeed > 12f && ::track.isInitialized) {
            val sCur = track.sampleAtProgress(pProgress)
            val sAhead = track.sampleAtProgress(pProgress + 0.012f)
            var dYaw = sAhead.yawRad - sCur.yawRad
            while (dYaw > PI.toFloat()) dYaw -= (2.0 * PI).toFloat()
            while (dYaw < -PI.toFloat()) dYaw += (2.0 * PI).toFloat()
            // Positive dYaw means track bends LEFT (+X), pushing car slightly RIGHT (+rx)
            val speedNorm = (pSpeed / 58f).coerceIn(0f, 1.35f)
            centrifugalLat = (dYaw * 9.5f * speedNorm * speedNorm).coerceIn(-3.0f, 3.0f)
        }

        // Planted lateral tire grip & controlled slip-angle drift physics
        val speedTurnFactor = (pSpeed / 14f).coerceIn(0f, 1.0f)
        val highSpeedStability = 1f - (speedRatio * 0.28f).coerceIn(0f, 0.28f)
        val gripCoeff = playerSpec.gripFactor * surfaceGrip
        val maxLatVel = 9.2f * gripCoeff * highSpeedStability
        val targetLatVel = if (!pFinished && raceStarted) {
            (curvedSteer * maxLatVel + centrifugalLat * 0.55f) * speedTurnFactor
        } else 0f

        // Smooth turn-in, ultra-crisp straight-line stabilization when released
        val driftingInput = raceStarted && pSpeed > 15f && abs(curvedSteer) > 0.58f && (activeBrake || pNitroActive || speedRatio > 0.66f)
        val isReleased = abs(curvedSteer) <= 0.01f
        val isReturningCenter = abs(targetLatVel) < abs(pLatVel)
        val latResponse = when {
            isReleased -> 14.0f
            driftingInput -> 4.2f
            isReturningCenter -> 9.8f
            else -> 6.4f
        }
        pLatVel += (targetLatVel - pLatVel) * (dt * latResponse).coerceIn(0f, 1f)
        if (isReleased && abs(pLatVel) < 0.22f && abs(centrifugalLat) < 0.25f) {
            pLatVel = 0f
        }
        pLateral += pLatVel * dt

        // Realistic tire slip angle & cohesive nose-first yaw heading matched directly to steering
        val desiredSlip = if (raceStarted && pSpeed > 8f && !isReleased) {
            (curvedSteer * (if (driftingInput) 18.5f else 7.2f)) + (targetLatVel - pLatVel) * 0.52f
        } else 0f
        val slipRate = if (isReleased) 11.5f else 8.2f
        pSlipAngleDeg += (desiredSlip.coerceIn(-24f, 24f) - pSlipAngleDeg) * (dt * slipRate).coerceIn(0f, 1f)
        if (isReleased && abs(pSlipAngleDeg) < 0.22f) pSlipAngleDeg = 0f
        val targetHeading = (pFilteredSteer * 0.36f * speedTurnFactor) + (pSlipAngleDeg / 24f) * 0.26f
        pHeadingErr += (targetHeading - pHeadingErr) * (dt * (if (isReleased) 12.0f else 9.5f)).coerceIn(0f, 1f)

        if (raceStarted && !pFinished && abs(pSlipAngleDeg) > 8.0f && pSpeed > 13f) {
            pActiveDriftPts += abs(pSlipAngleDeg) * (pSpeed / 20f) * dt * 14f
            pDriftComboTimer = 1.2f
        } else if (pDriftComboTimer > 0f) {
            pDriftComboTimer -= dt
            if (pDriftComboTimer <= 0f && pActiveDriftPts > 0f) {
                pDriftScore += pActiveDriftPts.toInt()
                pActiveDriftPts = 0f
            }
        }

        // True chassis weight transfer: squat on accel, dive on brake, pronounced OUTWARD body roll in corners
        val longAccel = (pSpeed - prevSpeed) / dt.coerceAtLeast(0.001f)
        val targetPitch = (-longAccel * 0.17f).coerceIn(-3.4f, 4.0f)
        val targetRoll = (-pFilteredSteer * 4.7f * speedTurnFactor).coerceIn(-5.2f, 5.2f)
        pPitchDeg += (targetPitch - pPitchDeg) * (dt * 9.5f).coerceIn(0f, 1f)
        pRollDeg += (targetRoll - pRollDeg) * (dt * 10.5f).coerceIn(0f, 1f)

        // Curb rumble vibration feedback
        if (onCurb && pSpeed > 10f) {
            cameraShake = maxOf(cameraShake, 0.09f)
        }

        // Wide guardrail bounds matched to scaled car width (soft glancing elastic bounce)
        val maxLat = track.roadHalfWidth - 2.35f
        if (abs(pLateral) > maxLat) {
            val wallSign = if (pLateral > 0f) 1f else -1f
            pLateral = wallSign * maxLat
            pLatVel = -wallSign * (abs(pLatVel) * 0.30f).coerceAtLeast(1.5f)
            if (pSpeed > 12f) {
                pSpeed *= 0.96f
                collisionFlash = 0.55f
                cameraShake = 0.24f
                audioEngine?.playCollision()
            }
            if (pActiveDriftPts > 0f) {
                pActiveDriftPts = 0f
                pDriftComboTimer = 0f
            }
        }

        // Advance along the circuit using realistic world speed scaling
        val prevP = pProgress
        val worldMove = pSpeed * worldSpeedScale * dt
        pProgress += worldMove / track.totalLength
        var justFinished = false
        if (pProgress >= 1f) {
            pProgress -= 1f
            if (raceStarted && !pFinished && prevP > 0.7f) {
                if (mode == RaceMode.FREE_DRIVE) {
                    pLap += 1
                    audioEngine?.playLapChime()
                } else if (pLap >= totalLaps) {
                    pFinished = true
                    pFinishTimeMs = raceTimeMs
                    if (pActiveDriftPts > 0f) {
                        pDriftScore += pActiveDriftPts.toInt()
                        pActiveDriftPts = 0f
                    }
                    justFinished = true
                } else {
                    pLap += 1
                    audioEngine?.playLapChime()
                }
            }
        }
        pWheelSpin += (pSpeed * worldSpeedScale) * dt * 2.8f

        // Drift & braking tire smoke puffs
        smokeSpawnTimer += dt
        if (raceStarted && smokeSpawnTimer >= 0.055f && ((abs(pSlipAngleDeg) > 10f && pSpeed > 16f) || (activeBrake && pSpeed > 14f))) {
            smokeSpawnTimer = 0f
            val ps = track.sampleAtProgress(pProgress)
            val rearX = ps.x + ps.rx * pLateral - ps.tx * 2.0f
            val rearZ = ps.z + ps.rz * pLateral - ps.tz * 2.0f
            for (tireSide in listOf(-0.88f, 0.88f)) {
                val p = smokePuffs[smokeIndex]
                smokeIndex = (smokeIndex + 1) % smokePuffs.size
                p.x = rearX + ps.rx * tireSide
                p.y = ps.y + 0.22f
                p.z = rearZ + ps.rz * tireSide
                p.life = 1.0f
                p.scale = 0.45f
            }
        }
        for (p in smokePuffs) {
            if (p.life > 0f) {
                p.life = (p.life - dt * 1.9f).coerceAtLeast(0f)
                p.y += dt * 0.9f
                p.scale += dt * 1.5f
            }
        }

        val kmh = (pSpeed * 3.6f).coerceAtLeast(0f)
        if (kmh > pTopSpeedKmh) pTopSpeedKmh = kmh

        // STRICT ZERO-AI RULE: Online mode ONLY moves opponent from real remote snapshots; solo hides opponent
        if (isOnlineMode) {
            updateRemoteOpponent(dt, remote)
        } else if (!isSoloMode) {
            updateAiOpponent(dt)
        }
        oWheelSpin += (oSpeed * worldSpeedScale) * dt * 2.8f

        // Soft car-to-car separation scaled to match larger 1.42x car bodies
        if (!isSoloMode) {
            val progDiff = wrapProgressDiff(pProgress, oProgress) * track.totalLength
            val latDiff = pLateral - oLateral
            if (abs(progDiff) < 6.2f && abs(latDiff) < 3.15f && raceStarted) {
                val pushSign = if (latDiff >= 0f) 1f else -1f
                val overlap = (3.15f - abs(latDiff)) * 0.45f
                pLateral = (pLateral + pushSign * overlap).coerceIn(-maxLat, maxLat)
                if (!isOnlineMode) {
                    oLateral = (oLateral - pushSign * overlap).coerceIn(-maxLat, maxLat)
                }
                if (pSpeed > 12f) {
                    collisionFlash = 0.35f
                    cameraShake = 0.20f
                    audioEngine?.playCollision()
                }
            }
        }

        // Publish live pose during online matches (~12 Hz smooth cadence)
        netTimer += dt
        if (isOnlineMode && onSendLocalPose != null && (justFinished || netTimer >= 0.085f)) {
            netTimer = 0f
            sendLocalPose(forceReady = true)
        }

        collisionFlash = (collisionFlash - dt * 2.5f).coerceAtLeast(0f)
        cameraShake = (cameraShake - dt * 2.4f).coerceAtLeast(0f)

        val throttleLoad = when {
            pNitroActive -> 1.15f
            activeThrottle -> 0.96f
            activeBrake -> 0.05f
            else -> 0.12f
        }
        if (raceStarted && !pFinished) {
            val driftIntensity = if (pSpeed > 11f) {
                (((abs(pSlipAngleDeg) - 4.5f) / 17f).coerceIn(0f, 1f) + (if (activeBrake && pSpeed > 13f) 0.62f else 0f)).coerceIn(0f, 1f)
            } else 0f
            audioEngine?.updateEngine(
                rpmNormalized = pRpmNorm.coerceIn(0.18f, 1.28f),
                isNitro = pNitroActive,
                driftIntensity = driftIntensity,
                onCurb = onCurb && pSpeed > 8f,
                throttleLoad = throttleLoad
            )
        } else {
            audioEngine?.updateEngine(
                rpmNormalized = if (!raceStarted && activeThrottle) 0.52f else 0.12f,
                isNitro = false,
                driftIntensity = 0f,
                onCurb = false,
                throttleLoad = if (!raceStarted && activeThrottle) 0.85f else 0.10f
            )
        }

        if (pFinished && !resultDispatched) {
            dispatchResult()
        }
    }

    private fun dispatchResult() {
        if (resultDispatched) return
        resultDispatched = true
        if (pActiveDriftPts > 0f) {
            pDriftScore += pActiveDriftPts.toInt()
            pActiveDriftPts = 0f
        }
        val playerTotal = pFinishTimeMs
        val targetTimeMs = trackId.goldTimeMs * totalLaps.coerceAtLeast(1)
        val result = when (mode) {
            RaceMode.TIME_TRIAL -> {
                val beatGold = playerTotal <= targetTimeMs
                val winBonus = if (beatGold) 2200 else 850
                val fastBonus = (pTopSpeedKmh.toInt() * 2).coerceAtMost(600)
                if (beatGold) audioEngine?.playVictoryFanfare() else audioEngine?.playFinishChime()
                RaceResult(
                    playerTimeMs = playerTotal,
                    opponentTimeMs = targetTimeMs,
                    playerWon = beatGold,
                    trackId = trackId,
                    mode = mode,
                    coinsEarned = winBonus + fastBonus,
                    winBonus = winBonus,
                    fastLapBonus = fastBonus,
                    playerCarId = playerCarId,
                    opponentCarId = opponentCarId,
                    opponentLabel = "GOLD TARGET",
                    topSpeedReached = pTopSpeedKmh.toInt(),
                    driftScore = pDriftScore,
                    isSoloMode = true
                )
            }
            RaceMode.DRIFT_MODE -> {
                val won = pDriftScore >= 1500
                val driftCoins = (pDriftScore / 3).coerceIn(500, 4000)
                if (won) audioEngine?.playVictoryFanfare() else audioEngine?.playFinishChime()
                RaceResult(
                    playerTimeMs = playerTotal,
                    opponentTimeMs = targetTimeMs,
                    playerWon = won,
                    trackId = trackId,
                    mode = mode,
                    coinsEarned = driftCoins,
                    winBonus = driftCoins,
                    fastLapBonus = 0,
                    playerCarId = playerCarId,
                    opponentCarId = opponentCarId,
                    opponentLabel = "DRIFT SCORE",
                    topSpeedReached = pTopSpeedKmh.toInt(),
                    driftScore = pDriftScore,
                    isSoloMode = true
                )
            }
            RaceMode.FREE_DRIVE -> {
                val cruiseCoins = (400 + (pDriftScore / 5)).coerceIn(400, 2500)
                audioEngine?.playFinishChime()
                RaceResult(
                    playerTimeMs = playerTotal,
                    opponentTimeMs = 0L,
                    playerWon = true,
                    trackId = trackId,
                    mode = mode,
                    coinsEarned = cruiseCoins,
                    winBonus = cruiseCoins,
                    fastLapBonus = 0,
                    playerCarId = playerCarId,
                    opponentCarId = opponentCarId,
                    opponentLabel = "FREE DRIVE",
                    topSpeedReached = pTopSpeedKmh.toInt(),
                    driftScore = pDriftScore,
                    isSoloMode = true
                )
            }
            else -> {
                val maxSpeedMs = playerSpec.topSpeedKmh / 3.6f
                val opponentTotal = if (oFinished && oFinishTimeMs > 0L) {
                    oFinishTimeMs
                } else {
                    val pDist = pLap + pProgress
                    val oDist = oLap + oProgress
                    val remainingM = ((totalLaps + 1) - oDist).coerceAtLeast(0.01f) * track.totalLength
                    val estSpeed = (oSpeed * worldSpeedScale).coerceAtLeast(maxSpeedMs * worldSpeedScale * 0.72f)
                    (raceTimeMs + (remainingM / estSpeed) * 1000f).toLong()
                        .coerceAtLeast(if (pDist >= oDist) playerTotal + 420L else playerTotal - 380L)
                }
                val won = playerTotal <= opponentTotal
                val winBonus = if (won) 2500 else 900
                val fastBonus = if (pTopSpeedKmh >= 220f) 500 else 200
                if (won) audioEngine?.playVictoryFanfare() else audioEngine?.playFinishChime()
                RaceResult(
                    playerTimeMs = playerTotal,
                    opponentTimeMs = opponentTotal,
                    playerWon = won,
                    trackId = trackId,
                    mode = mode,
                    coinsEarned = winBonus + fastBonus,
                    winBonus = winBonus,
                    fastLapBonus = fastBonus,
                    playerCarId = playerCarId,
                    opponentCarId = opponentCarId,
                    opponentLabel = opponentLabel,
                    topSpeedReached = pTopSpeedKmh.toInt(),
                    driftScore = pDriftScore,
                    isSoloMode = false
                )
            }
        }
        mainHandler.post { onRaceFinished(result) }
    }

    private fun sendLocalPose(forceReady: Boolean) {
        onSendLocalPose?.invoke(
            RemoteCarPose(
                progress = pProgress,
                lateral = pLateral,
                speed = pSpeed,
                steering = steerInput,
                nitro = pNitroActive,
                braking = brakeInput,
                lap = pLap,
                ready = forceReady,
                finished = pFinished,
                finishTimeMs = pFinishTimeMs,
                carId = playerCarId,
                paintHex = playerCustom.paintHex,
                accentHex = playerCustom.accentHex
            )
        )
    }

    /**
     * Smooth velocity-aware dead-reckoning + lap-wrap-safe interpolation for real online opponents.
     * Avoids harsh backward rubber-banding/freezing when a delayed snapshot arrives slightly behind
     * the extrapolated position.
     */
    private fun updateRemoteOpponent(dt: Float, remote: RemoteCarPose?) {
        if (remote == null) return

        val isFreshPacket = !hasReceivedRemotePose || remote.receivedAtMs != lastAppliedRemoteTs
        if (isFreshPacket) {
            if (!hasReceivedRemotePose) {
                oProgress = remote.progress
                oLateral = remote.lateral
                oSpeed = remote.speed
                hasReceivedRemotePose = true
            }
            oTargetProgress = remote.progress
            oTargetLateral = remote.lateral
            oTargetSpeed = remote.speed.coerceAtLeast(0f)
            oNitroActive = remote.nitro
            oBraking = remote.braking
            oLap = remote.lap.coerceIn(1, totalLaps)
            lastAppliedRemoteTs = remote.receivedAtMs
            if (remote.finished && !oFinished) {
                oFinished = true
                oFinishTimeMs = remote.finishTimeMs
            }
        }

        // Continuously advance the target forward at remote's speed between packets so motion never stalls
        if (raceStarted && !oFinished && oTargetSpeed > 0.2f) {
            oTargetProgress += (oTargetSpeed * worldSpeedScale * dt) / track.totalLength
            if (oTargetProgress >= 1f) oTargetProgress -= 1f
            if (oTargetProgress < 0f) oTargetProgress += 1f
        }

        // Smooth speed blend
        oSpeed += (oTargetSpeed - oSpeed) * (dt * 7.5f).coerceIn(0f, 1f)

        // Advance visual car smoothly using blended speed
        if (raceStarted && !oFinished) {
            oProgress += (oSpeed * worldSpeedScale * dt) / track.totalLength
            if (oProgress >= 1f) oProgress -= 1f
            if (oProgress < 0f) oProgress += 1f
        }

        // Gentle wrap-safe correction toward extrapolated target without snapping backwards on tiny jitter
        val delta = wrapProgressDiff(oTargetProgress, oProgress)
        when {
            abs(delta) > 0.18f -> {
                oProgress = oTargetProgress
            }
            delta > 0.0005f -> {
                oProgress += delta * (dt * 6.0f).coerceIn(0f, 0.45f)
            }
            delta < -0.020f -> {
                // Only gently pull back if genuinely far ahead (e.g., rival braked/stopped hard)
                oProgress += delta * (dt * 3.2f).coerceIn(0f, 0.25f)
            }
            delta < 0f && oSpeed < 4f -> {
                oProgress += delta * (dt * 5.0f).coerceIn(0f, 0.35f)
            }
        }
        if (oProgress >= 1f) oProgress -= 1f
        if (oProgress < 0f) oProgress += 1f

        oLateral += (oTargetLateral - oLateral) * (dt * 7.5f).coerceIn(0f, 1f)
        oSteer += (remote.steering - oSteer) * (dt * 7.0f).coerceIn(0f, 1f)
    }

    private fun updateAiOpponent(dt: Float) {
        if (!raceStarted) return
        val baseMax = (opponentSpec.topSpeedKmh / 3.6f) * 0.94f
        val pTotal = (pLap - 1) + pProgress
        val oTotal = (oLap - 1) + oProgress
        val gap = pTotal - oTotal

        val paceFactor = when {
            gap > 0.16f -> 1.10f
            gap > 0.05f -> 1.04f
            gap < -0.18f -> 0.86f
            gap < -0.06f -> 0.92f
            else -> 0.99f
        }
        val targetSpeed = (baseMax * paceFactor).coerceAtLeast(28f)
        oNitroActive = gap > 0.12f && !oFinished
        val accel = opponentSpec.accelRate * (if (oNitroActive) 1.25f else 1.0f)

        oSpeed = if (oSpeed < targetSpeed) {
            (oSpeed + accel * dt).coerceAtMost(targetSpeed)
        } else {
            (oSpeed - 10f * dt).coerceAtLeast(targetSpeed)
        }
        oBraking = oSpeed > targetSpeed + 6f

        val maxLane = track.roadHalfWidth - 3.6f
        val idealLine = sin(oProgress * PI * 2.0).toFloat() * 3.8f + 3.6f
        val distMeters = wrapProgressDiff(pProgress, oProgress) * track.totalLength
        oTargetLane = if (abs(distMeters) < 18f) {
            if (pLateral <= 0f) maxLane.coerceAtLeast(5.0f) else (-maxLane).coerceAtMost(-5.0f)
        } else {
            idealLine.coerceIn(-maxLane, maxLane)
        }

        val dLat = oTargetLane - oLateral
        val moveStep = (dLat * dt * 2.0f).coerceIn(-4.5f * dt, 4.5f * dt)
        oLateral = (oLateral + moveStep).coerceIn(-maxLane, maxLane)
        oSteer += ((dLat * 0.14f).coerceIn(-0.45f, 0.45f) - oSteer) * (dt * 6f).coerceIn(0f, 1f)

        val prevO = oProgress
        oProgress += (oSpeed * worldSpeedScale * dt) / track.totalLength
        if (oProgress >= 1f) {
            oProgress -= 1f
            if (prevO > 0.7f && !oFinished) {
                if (oLap >= totalLaps) {
                    oFinished = true
                    oFinishTimeMs = raceTimeMs
                } else {
                    oLap += 1
                }
            }
        }
    }

    private fun wrapProgressDiff(a: Float, b: Float): Float {
        var d = a - b
        if (d > 0.5f) d -= 1f
        if (d < -0.5f) d += 1f
        return d
    }

    private fun renderScene(dt: Float) {
        val pSample = track.sampleAtProgress(pProgress)
        val pWorldX = pSample.x + pSample.rx * pLateral
        val pWorldY = pSample.y
        val pWorldZ = pSample.z + pSample.rz * pLateral
        val pYawDeg = Math.toDegrees(pSample.yawRad.toDouble()).toFloat() - pHeadingErr * 34f

        val oSample = track.sampleAtProgress(oProgress)
        val oWorldX = oSample.x + oSample.rx * oLateral
        val oWorldY = oSample.y
        val oWorldZ = oSample.z + oSample.rz * oLateral
        val oYawDeg = Math.toDegrees(oSample.yawRad.toDouble()).toFloat() - oSteer * 24f

        val targetFov = when (cameraMode) {
            CameraMode.HOOD -> if (pNitroActive) 76f else 65f
            CameraMode.FAR -> if (pNitroActive) 68f else 58f
            CameraMode.CHASE -> if (pNitroActive) 70f else 57f
        }
        curFov += (targetFov - curFov) * (dt * 6f).coerceIn(0f, 1f)
        Matrix.perspectiveM(projMatrix, 0, curFov, aspect, 0.35f, 840f)

        val fwdX = sin(pSample.yawRad)
        val fwdZ = cos(pSample.yawRad)
        val targetCamX: Float
        val targetCamY: Float
        val targetCamZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float

        when (cameraMode) {
            CameraMode.CHASE -> {
                // Heroic chase cam with sweeping corner orbit so car lean & turned front wheels stand out clearly
                val back = if (pNitroActive) 6.3f else 6.95f
                val camOrbit = -pFilteredSteer * 2.15f
                targetCamX = pWorldX - fwdX * back + pSample.rx * camOrbit
                targetCamY = pWorldY + 2.48f
                targetCamZ = pWorldZ - fwdZ * back + pSample.rz * camOrbit
                lookX = pWorldX + fwdX * 14.5f + pSample.rx * (pFilteredSteer * 0.94f)
                lookY = pWorldY + 1.15f
                lookZ = pWorldZ + fwdZ * 14.5f + pSample.rz * (pFilteredSteer * 0.94f)
            }
            CameraMode.FAR -> {
                targetCamX = pWorldX - fwdX * 10.6f
                targetCamY = pWorldY + 4.1f
                targetCamZ = pWorldZ - fwdZ * 10.6f
                lookX = pWorldX + fwdX * 16f
                lookY = pWorldY + 1.35f
                lookZ = pWorldZ + fwdZ * 16f
            }
            CameraMode.HOOD -> {
                targetCamX = pWorldX + fwdX * 1.05f
                targetCamY = pWorldY + 2.05f
                targetCamZ = pWorldZ + fwdZ * 1.05f
                lookX = pWorldX + fwdX * 32f
                lookY = pWorldY + 1.82f
                lookZ = pWorldZ + fwdZ * 32f
            }
        }

        if (!camInit) {
            camPosX = targetCamX; camPosY = targetCamY; camPosZ = targetCamZ
            camInit = true
        } else {
            val cLerp = if (cameraMode == CameraMode.HOOD) 1f else (dt * 6.5f).coerceIn(0f, 1f)
            camPosX += (targetCamX - camPosX) * cLerp
            camPosY += (targetCamY - camPosY) * cLerp
            camPosZ += (targetCamZ - camPosZ) * cLerp
        }

        val shakeX = if (cameraShake > 0f) (Random.nextFloat() - 0.5f) * cameraShake else 0f
        val shakeY = if (cameraShake > 0f) (Random.nextFloat() - 0.5f) * cameraShake * 0.6f else 0f

        Matrix.setLookAtM(
            viewMatrix, 0,
            camPosX + shakeX, camPosY + shakeY, camPosZ,
            lookX, lookY, lookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val theme = track.theme
        val isNightFlag = if (trackId == TrackId.NEON_METROPOLIS) 1f else 0f
        GLES20.glUseProgram(shader.programId)
        GLES20.glUniform3f(shader.uLightDir, theme.sunDir.first, theme.sunDir.second, theme.sunDir.third)
        GLES20.glUniform3f(shader.uSkyColor, theme.skyAmbient.first, theme.skyAmbient.second, theme.skyAmbient.third)
        GLES20.glUniform3f(shader.uGroundColor, theme.groundAmbient.first, theme.groundAmbient.second, theme.groundAmbient.third)
        GLES20.glUniform3f(shader.uFogColor, theme.fogColor.first, theme.fogColor.second, theme.fogColor.third)
        GLES20.glUniform1f(shader.uFogNear, if (trackId == TrackId.NEON_METROPOLIS) 95f else 135f)
        GLES20.glUniform1f(shader.uFogFar, 440f)
        GLES20.glUniform3f(shader.uCameraPos, camPosX, camPosY, camPosZ)
        GLES20.glUniform1f(shader.uGlowBoost, if (trackId == TrackId.NEON_METROPOLIS) 0.55f else 0.18f)
        GLES20.glUniform1f(shader.uIsNight, isNightFlag)

        // Sky dome
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camPosX, camPosY - 12f, camPosZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        shader.drawMesh(track.skyDomeMesh)
        GLES20.glDepthMask(true)

        // Track & city skyline
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        shader.drawMesh(track.worldMesh)

        // Realistic aggressive front wheel lock (up to ±44° low speed, ±30° high speed)
        val maxWheelSteerDeg = 44f - (pSpeed / 65f).coerceIn(0f, 1f) * 14f

        // Opponent Car (hidden in solo modes)
        if (!isSoloMode) {
            drawCar(
                car = opponentMesh,
                x = oWorldX, y = oWorldY, z = oWorldZ,
                yawDeg = oYawDeg,
                rollDeg = -oSteer * 4.8f,
                pitchDeg = if (oBraking) 2.5f else 0f,
                wheelSpinRad = oWheelSpin,
                frontSteerDeg = -oSteer * 36f,
                isBraking = oBraking,
                isNitro = oNitroActive,
                plateTex = 0,
                partTexIds = opponentPartTexIds
            )
        }

        // Player Car with dynamic physics weight-transfer pitch, outward roll & crisp front-wheel steering
        if (cameraMode != CameraMode.HOOD) {
            drawCar(
                car = playerMesh,
                x = pWorldX, y = pWorldY, z = pWorldZ,
                yawDeg = pYawDeg,
                rollDeg = pRollDeg,
                pitchDeg = pPitchDeg,
                wheelSpinRad = pWheelSpin,
                frontSteerDeg = -pFilteredSteer * maxWheelSteerDeg,
                isBraking = brakeInput && pSpeed > 2f,
                isNitro = pNitroActive,
                plateTex = playerPlateTexId,
                partTexIds = playerPartTexIds
            )

            if (collisionFlash > 0.1f) {
                sparkMesh?.let { sm ->
                    val sideSign = if (pLateral >= 0f) 1f else -1f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, pWorldX + pSample.rx * sideSign * 1.15f, pWorldY + 0.35f, pWorldZ + pSample.rz * sideSign * 1.15f)
                    Matrix.rotateM(modelMatrix, 0, pYawDeg, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1f + collisionFlash, 1f + collisionFlash, 1f + collisionFlash * 2.5f)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
                    shader.drawMesh(sm)
                }
            }
        }

        // Drift tire smoke puffs
        smokeMesh?.let { sm ->
            GLES20.glDepthMask(false)
            for (p in smokePuffs) {
                if (p.life > 0.05f) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                    val sc = p.scale * p.life.coerceAtLeast(0.4f)
                    Matrix.scaleM(modelMatrix, 0, sc, sc, sc)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
                    shader.drawMesh(sm)
                }
            }
            GLES20.glDepthMask(true)
        }
    }

    private fun drawCar(
        car: CarModelBuffers,
        x: Float, y: Float, z: Float,
        yawDeg: Float, rollDeg: Float, pitchDeg: Float,
        wheelSpinRad: Float, frontSteerDeg: Float,
        isBraking: Boolean, isNitro: Boolean,
        plateTex: Int,
        partTexIds: Map<Int, Int>
    ) {
        GLES20.glUseProgram(shader.programId)
        Matrix.setIdentityM(baseMatrix, 0)
        Matrix.translateM(baseMatrix, 0, x, y, z)
        Matrix.rotateM(baseMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(baseMatrix, 0, carScale, carScale, carScale)

        shadowMesh?.let { sh ->
            GLES20.glDepthMask(false)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, baseMatrix, 0)
            GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, baseMatrix, 0)
            GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
            shader.drawMesh(sh)
            // Keep underglow subtle and strictly on night circuit so daylight racing never shows a red glow slab under the car
            if (trackId == TrackId.NEON_METROPOLIS) {
                car.neonMesh?.let { shader.drawMesh(it) }
            }
            if (trackId != TrackId.COASTAL_CITY) {
                shader.drawMesh(car.headlightBeamMesh)
            }
            GLES20.glDepthMask(true)
        }

        System.arraycopy(baseMatrix, 0, modelMatrix, 0, 16)
        Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        if (car.customParts.isNotEmpty()) {
            val theme = track.theme
            val glowBoost = if (trackId == TrackId.NEON_METROPOLIS) 0.55f else 0.18f
            var usingTextured = false
            for (part in car.customParts) {
                val texId = if (part.textureBitmap != null && part.uvBuffer != null) partTexIds[part.textureKey] else null
                if (texId != null && texId != 0 && part.uvBuffer != null) {
                    if (!usingTextured) {
                        GLES20.glUseProgram(texCarShader.programId)
                        GLES20.glUniform3f(texCarShader.uLightDir, theme.sunDir.first, theme.sunDir.second, theme.sunDir.third)
                        GLES20.glUniform3f(texCarShader.uSkyColor, theme.skyAmbient.first, theme.skyAmbient.second, theme.skyAmbient.third)
                        GLES20.glUniform3f(texCarShader.uGroundColor, theme.groundAmbient.first, theme.groundAmbient.second, theme.groundAmbient.third)
                        GLES20.glUniform3f(texCarShader.uFogColor, theme.fogColor.first, theme.fogColor.second, theme.fogColor.third)
                        GLES20.glUniform1f(texCarShader.uFogNear, if (trackId == TrackId.NEON_METROPOLIS) 95f else 135f)
                        GLES20.glUniform1f(texCarShader.uFogFar, 440f)
                        GLES20.glUniform3f(texCarShader.uCameraPos, camPosX, camPosY, camPosZ)
                        GLES20.glUniform1f(texCarShader.uGlowBoost, glowBoost)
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

        if (isBraking) {
            GLES20.glUniform1f(shader.uGlowBoost, 1.45f)
            shader.drawMesh(car.brakeLightMesh)
            GLES20.glUniform1f(shader.uGlowBoost, if (trackId == TrackId.NEON_METROPOLIS) 0.55f else 0.18f)
        }

        if (isNitro) {
            val flicker = 0.85f + Random.nextFloat() * 0.72f
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(shader.uGlowBoost, 1.4f)
            for ((ex, ey) in car.exhaustOffsets) {
                Matrix.setIdentityM(exhaustMatrix, 0)
                Matrix.translateM(exhaustMatrix, 0, ex, ey, car.exhaustZ)
                Matrix.multiplyMM(wheelMatrix, 0, modelMatrix, 0, exhaustMatrix, 0)
                Matrix.scaleM(wheelMatrix, 0, 1.0f, 1.0f, flicker * 1.48f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, wheelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, wheelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
                shader.drawMesh(car.flameMesh)
            }
            GLES20.glUniform1f(shader.uGlowBoost, if (trackId == TrackId.NEON_METROPOLIS) 0.55f else 0.18f)
            GLES20.glDepthMask(true)
        }

        if (!car.skipProceduralWheels) {
            val spinDeg = Math.toDegrees(wheelSpinRad.toDouble()).toFloat()
            for (wm in car.wheelOffsets) {
                System.arraycopy(baseMatrix, 0, wheelMatrix, 0, 16)
                Matrix.translateM(wheelMatrix, 0, wm.x, wm.y, wm.z)
                if (wm.isFront) {
                    Matrix.rotateM(wheelMatrix, 0, frontSteerDeg, 0f, 1f, 0f)
                }
                Matrix.rotateM(wheelMatrix, 0, spinDeg, 1f, 0f, 0f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, wheelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, wheelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
                shader.drawMesh(car.wheelMesh)
            }
        }

        if (plateTex != 0) {
            GLES20.glUseProgram(plateShader.programId)
            Matrix.translateM(plateMatrix, 0, modelMatrix, 0, 0f, car.plateMountY, car.plateMountZ)
            Matrix.scaleM(plateMatrix, 0, car.plateWidth, car.plateHeight, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, plateMatrix, 0)
            GLES20.glUniformMatrix4fv(plateShader.uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(plateShader.uAlpha, 1f)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, plateTex)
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

    private fun emitHud() {
        val pTotal = (pLap - 1) + pProgress
        val oTotal = (oLap - 1) + oProgress
        val pos = if (isSoloMode || pTotal >= oTotal) 1 else 2
        val waitingForRival = isOnlineMode && !rivalReadyReceived
        val countdownLabel = when {
            waitingForRival -> null
            !raceStarted -> {
                val c = ceil(countdownSec).toInt()
                if (c > 0) c.toString() else "GO!"
            }
            else -> null
        }
        val kmh = (pSpeed * 3.6f).toInt().coerceAtLeast(0)
        val snapshot = HudSnapshot(
            position = pos,
            totalCars = if (isSoloMode) 1 else 2,
            lap = pLap.coerceAtMost(if (mode == RaceMode.FREE_DRIVE) pLap else totalLaps),
            totalLaps = totalLaps,
            raceTimeMs = raceTimeMs,
            speedKmh = kmh,
            gear = pGear,
            rpmNorm = pRpmNorm,
            driftAngleDeg = abs(pSlipAngleDeg),
            driftScore = pDriftScore,
            activeDriftPts = pActiveDriftPts.toInt(),
            targetTimeMs = trackId.goldTimeMs * totalLaps.coerceAtLeast(1),
            surfaceLabel = pSurfaceLabel,
            nitroCharge = pNitro,
            nitroActive = pNitroActive,
            countdownLabel = countdownLabel,
            steeringNormalized = steerInput,
            isBraking = brakeInput,
            isPaused = isPaused,
            miniMapTrack = if (::track.isInitialized) track.miniMapPoints else emptyList(),
            playerMapPos = if (::track.isInitialized) track.miniMapPoint(pProgress) else MiniMapPoint(0.5f, 0.5f),
            opponentMapPos = if (::track.isInitialized) track.miniMapPoint(oProgress) else MiniMapPoint(0.5f, 0.5f),
            cameraMode = cameraMode,
            raceProgress = if (mode == RaceMode.FREE_DRIVE) pProgress else (pTotal / totalLaps).coerceIn(0f, 1f),
            collisionFlash = collisionFlash,
            isOnlinePeerConnected = isOnlineMode && (isPeerConnected || rivalReadyReceived),
            waitingForRival = waitingForRival,
            opponentLabel = opponentLabel
        )
        mainHandler.post { onHudUpdate(snapshot) }
    }
}
