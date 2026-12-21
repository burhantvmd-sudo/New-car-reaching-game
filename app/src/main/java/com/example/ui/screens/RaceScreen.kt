package com.example.ui.screens

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.RaceAudioEngine
import com.example.engine.RaceGLRenderer
import com.example.model.CameraMode
import com.example.model.CarCustomization
import com.example.model.CarModelId
import com.example.model.ControlScheme
import com.example.model.HudSnapshot
import com.example.model.OnlineOpponentInfo
import com.example.model.PlayerProfile
import com.example.model.RaceMode
import com.example.model.RaceResult
import com.example.model.TrackId
import com.example.model.formatRaceTime
import com.example.network.OnlineMultiplayerManager
import com.example.ui.components.ArcadeButton
import com.example.ui.components.ArrowSteerPad
import com.example.ui.components.BrakePedalVisual
import com.example.ui.components.GasPedalVisual
import com.example.ui.components.NitroReactorVisual
import com.example.ui.components.RaceMiniMapCard
import com.example.ui.components.RaceTelemetryCluster
import com.example.ui.components.RealisticSteeringWheel
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDark
import com.example.ui.theme.DangerRedLight
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDark
import com.example.ui.theme.ElectricBlueLight
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldDark
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreen
import com.example.ui.theme.VictoryGreenDark
import com.example.ui.theme.VictoryGreenLight
import kotlinx.coroutines.delay

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RaceScreen(
    mode: RaceMode,
    trackId: TrackId,
    roomCode: String?,
    lapCount: Int,
    opponentInfo: OnlineOpponentInfo?,
    isHost: Boolean,
    profile: PlayerProfile,
    audioEngine: RaceAudioEngine,
    onlineManager: OnlineMultiplayerManager,
    onCameraModeChange: (CameraMode) -> Unit,
    onControlSchemeChange: (ControlScheme) -> Unit,
    onRaceFinish: (RaceResult) -> Unit,
    onExitToHome: () -> Unit
) {
    val context = LocalContext.current
    val resolvedOpponentCar = if (mode.isOnline && opponentInfo != null) opponentInfo.carId else CarModelId.AUDI_90_QUATTRO
    val resolvedOpponentCustom = remember(mode, opponentInfo, profile.selectedCar) {
        if (mode.isOnline && opponentInfo != null) {
            CarCustomization(
                paintHex = opponentInfo.paintHex,
                accentHex = opponentInfo.accentHex
            )
        } else {
            profile.customizationFor(CarModelId.AUDI_90_QUATTRO)
        }
    }
    val resolvedOpponentLabel = if (mode.isOnline && opponentInfo != null) opponentInfo.displayName else "AI"

    var hud by remember {
        mutableStateOf(
            HudSnapshot(
                totalLaps = lapCount,
                cameraMode = profile.settings.cameraMode,
                waitingForRival = mode.isOnline,
                opponentLabel = resolvedOpponentLabel
            )
        )
    }
    var showPause by remember { mutableStateOf(false) }

    val renderer = remember(trackId, mode, roomCode, lapCount, isHost) {
        RaceGLRenderer(
            trackId = trackId,
            mode = mode,
            totalLaps = lapCount,
            isHost = isHost,
            playerCarId = profile.selectedCar,
            playerCustom = profile.customizationFor(profile.selectedCar),
            opponentCarId = resolvedOpponentCar,
            opponentCustom = resolvedOpponentCustom,
            opponentLabel = resolvedOpponentLabel,
            initialCameraMode = profile.settings.cameraMode,
            audioEngine = audioEngine,
            onHudUpdate = { snapshot -> hud = snapshot },
            onRaceFinished = { res -> onRaceFinish(res) },
            onSendLocalPose = if (mode.isOnline && !roomCode.isNullOrBlank()) {
                { pose -> onlineManager.publishPose(roomCode, pose) }
            } else null
        )
    }

    val glView = remember(renderer) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    // Keep real-time Firestore opponent pose synced during online race
    LaunchedEffect(renderer, mode, roomCode) {
        if (mode.isOnline && !roomCode.isNullOrBlank()) {
            val oppUid = opponentInfo?.uid.orEmpty()
            if (oppUid.isNotBlank()) {
                onlineManager.startPoseListener(roomCode, oppUid)
            }
            while (true) {
                val peer = onlineManager.state.value
                renderer.isPeerConnected = peer.isConnected
                renderer.remotePeerPose = onlineManager.latestRemotePose
                delay(33)
            }
        }
    }

    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var nitroPressed by remember { mutableStateOf(false) }
    var leftArrowPressed by remember { mutableStateOf(false) }
    var rightArrowPressed by remember { mutableStateOf(false) }
    var wheelAngleDeg by remember { mutableStateOf(0f) }

    val resetAllInputs = {
        gasPressed = false
        brakePressed = false
        nitroPressed = false
        leftArrowPressed = false
        rightArrowPressed = false
        wheelAngleDeg = 0f
        renderer.steerInput = 0f
        renderer.throttleInput = false
        renderer.brakeInput = false
        renderer.nitroInput = false
    }

    LaunchedEffect(showPause) {
        if (showPause) {
            resetAllInputs()
        }
    }

    DisposableEffect(Unit) {
        audioEngine.startEngineLoop(context)
        glView.onResume()
        onDispose {
            resetAllInputs()
            audioEngine.stopEngineLoop()
            glView.onPause()
        }
    }

    BackHandler {
        showPause = !showPause
        renderer.isPaused = showPause
        if (showPause) resetAllInputs()
    }

    val animatedWheelAngle by animateFloatAsState(targetValue = wheelAngleDeg, label = "wheelAngle")

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen real-time 3D OpenGL ES race canvas
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle cyan speed lines border pulse when Nitro Boost is active
        if (hud.nitroActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                for (i in 0..14) {
                    val y = (i / 14f) * h
                    drawLine(
                        color = NitroCyan.copy(alpha = 0.28f),
                        start = Offset(0f, y),
                        end = Offset(w * 0.14f, h * 0.5f + (y - h * 0.5f) * 0.85f),
                        strokeWidth = 3.dp.toPx()
                    )
                    drawLine(
                        color = NitroCyan.copy(alpha = 0.28f),
                        start = Offset(w, y),
                        end = Offset(w * 0.86f, h * 0.5f + (y - h * 0.5f) * 0.85f),
                        strokeWidth = 3.dp.toPx()
                    )
                }
            }
        }

        // Subtle red flash on guardrail bump
        if (hud.collisionFlash > 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DangerRed.copy(alpha = hud.collisionFlash * 0.22f))
            )
        }

        // HUD Overlay matching bottom-left panel of reference mockup
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: POS + Minimap (left) | Telemetry Cluster (center) | LAP + Camera + Pause (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(horizontalAlignment = Alignment.Start) {
                    // Angled carbon-glass POS badge
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(listOf(Color(0xDD0B1E47), Color(0xCC030B1F)))
                            )
                            .border(
                                width = 1.6.dp,
                                color = if (hud.position == 1 || mode.isSolo) RaceGold else NitroCyan,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = if (mode.isSolo) "${mode.label} " else "POS ",
                            color = Color(0xFFD0E5FF),
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = when {
                                mode == RaceMode.DRIFT_MODE -> "${hud.driftScore}"
                                mode.isSolo -> "SOLO"
                                hud.position == 1 -> "1ST"
                                hud.position == 2 -> "2ND"
                                else -> "${hud.position}/${hud.totalCars}"
                            },
                            color = if (hud.position == 1 || mode.isSolo) RaceGoldLight else PureWhite,
                            fontFamily = RussoOneFamily,
                            fontSize = if (mode.isSolo) 17.sp else 22.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (hud.miniMapTrack.isNotEmpty()) {
                        RaceMiniMapCard(
                            hud = hud,
                            isSoloMode = mode.isSolo
                        )
                    }
                }

                // Center Motorsport Telemetry Cluster (LED shift lights + big speed + gear + timer)
                RaceTelemetryCluster(hud = hud, mode = mode)

                // Right side: LAP 1/1 + Beveled Camera & Pause
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(listOf(Color(0xDD0B1E47), Color(0xCC030B1F)))
                            )
                            .border(1.6.dp, RaceGold, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "LAP ",
                            color = Color(0xFFD0E5FF),
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${hud.lap}/${hud.totalLaps}",
                            color = PureWhite,
                            fontFamily = RussoOneFamily,
                            fontSize = 22.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }

                    Box(
                        modifier = Modifier
                            .testTag("race_camera_button")
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(listOf(Color(0xDD142D61), Color(0xCC05112C)))
                            )
                            .border(1.6.dp, NitroCyan, RoundedCornerShape(12.dp))
                            .clickable {
                                val next = when (renderer.cameraMode) {
                                    CameraMode.CHASE -> CameraMode.FAR
                                    CameraMode.FAR -> CameraMode.HOOD
                                    CameraMode.HOOD -> CameraMode.CHASE
                                }
                                renderer.cameraMode = next
                                onCameraModeChange(next)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Switch camera angle",
                            tint = PureWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .testTag("race_pause_button")
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(listOf(Color(0xDD142D61), Color(0xCC05112C)))
                            )
                            .border(1.6.dp, RaceGold, RoundedCornerShape(12.dp))
                            .clickable {
                                showPause = !showPause
                                renderer.isPaused = showPause
                                if (showPause) resetAllInputs()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Pause",
                            tint = PureWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Bottom Controls Row: Steering Wheel (left) | Nitro + Brake + Gas Pedals (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (profile.settings.controlScheme == ControlScheme.WHEEL) {
                    // Relative-origin multi-touch GT Sport Steering Wheel (±108° lock + live shift LEDs)
                    var dragStartX by remember { mutableStateOf(0f) }
                    var activePointerId by remember { mutableStateOf(-1) }
                    val dragRangePx = remember(context) { 94f * context.resources.displayMetrics.density }
                    Box(
                        modifier = Modifier
                            .testTag("steering_wheel_control")
                            .size(164.dp)
                            .padding(start = 2.dp, bottom = 0.dp)
                            .pointerInteropFilter { ev ->
                                val idx = ev.actionIndex
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        activePointerId = ev.getPointerId(idx)
                                        dragStartX = ev.getX(idx)
                                        renderer.steerInput = 0f
                                        wheelAngleDeg = 0f
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_DOWN -> {
                                        if (activePointerId == -1) {
                                            activePointerId = ev.getPointerId(idx)
                                            dragStartX = ev.getX(idx)
                                            renderer.steerInput = 0f
                                            wheelAngleDeg = 0f
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        val pIdx = if (activePointerId != -1) ev.findPointerIndex(activePointerId) else -1
                                        if (pIdx >= 0) {
                                            val raw = ((ev.getX(pIdx) - dragStartX) / dragRangePx).coerceIn(-1f, 1f)
                                            val norm = if (kotlin.math.abs(raw) < 0.06f) {
                                                0f
                                            } else {
                                                val scaled = ((kotlin.math.abs(raw) - 0.06f) / 0.94f).coerceIn(0f, 1f)
                                                if (raw >= 0f) scaled else -scaled
                                            }
                                            renderer.steerInput = norm
                                            wheelAngleDeg = norm * 108f
                                        } else if (activePointerId != -1) {
                                            activePointerId = -1
                                            renderer.steerInput = 0f
                                            wheelAngleDeg = 0f
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_UP -> {
                                        if (ev.getPointerId(idx) == activePointerId) {
                                            activePointerId = -1
                                            renderer.steerInput = 0f
                                            wheelAngleDeg = 0f
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                        activePointerId = -1
                                        renderer.steerInput = 0f
                                        wheelAngleDeg = 0f
                                        true
                                    }
                                    else -> false
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        RealisticSteeringWheel(
                            angleDeg = animatedWheelAngle,
                            rpmNorm = hud.rpmNorm,
                            isGripped = activePointerId != -1,
                            modifier = Modifier.size(146.dp)
                        )
                    }
                } else {
                    // Beveled carbon-metallic Left / Right Arrow pads with strict multi-touch pointerId tracking
                    var leftPointerId by remember { mutableStateOf(-1) }
                    var rightPointerId by remember { mutableStateOf(-1) }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)) {
                        Box(
                            modifier = Modifier
                                .testTag("steer_left_button")
                                .size(82.dp)
                                .pointerInteropFilter { ev ->
                                    val idx = ev.actionIndex
                                    when (ev.actionMasked) {
                                        MotionEvent.ACTION_DOWN -> {
                                            leftPointerId = ev.getPointerId(idx)
                                            leftArrowPressed = true
                                            renderer.steerInput = if (rightArrowPressed) 0f else -1f
                                            true
                                        }
                                        MotionEvent.ACTION_POINTER_DOWN -> {
                                            if (leftPointerId == -1) leftPointerId = ev.getPointerId(idx)
                                            leftArrowPressed = true
                                            renderer.steerInput = if (rightArrowPressed) 0f else -1f
                                            true
                                        }
                                        MotionEvent.ACTION_MOVE -> {
                                            val active = leftPointerId != -1 && ev.findPointerIndex(leftPointerId) >= 0
                                            if (!active) {
                                                leftPointerId = -1
                                                leftArrowPressed = false
                                                renderer.steerInput = if (rightArrowPressed) 1f else 0f
                                            }
                                            true
                                        }
                                        MotionEvent.ACTION_POINTER_UP -> {
                                            if (ev.getPointerId(idx) == leftPointerId) {
                                                leftPointerId = -1
                                                leftArrowPressed = false
                                                renderer.steerInput = if (rightArrowPressed) 1f else 0f
                                            }
                                            true
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                            leftPointerId = -1
                                            leftArrowPressed = false
                                            renderer.steerInput = if (rightArrowPressed) 1f else 0f
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ArrowSteerPad(isLeft = true, pressed = leftArrowPressed, modifier = Modifier.fillMaxSize())
                        }
                        Box(
                            modifier = Modifier
                                .testTag("steer_right_button")
                                .size(82.dp)
                                .pointerInteropFilter { ev ->
                                    val idx = ev.actionIndex
                                    when (ev.actionMasked) {
                                        MotionEvent.ACTION_DOWN -> {
                                            rightPointerId = ev.getPointerId(idx)
                                            rightArrowPressed = true
                                            renderer.steerInput = if (leftArrowPressed) 0f else 1f
                                            true
                                        }
                                        MotionEvent.ACTION_POINTER_DOWN -> {
                                            if (rightPointerId == -1) rightPointerId = ev.getPointerId(idx)
                                            rightArrowPressed = true
                                            renderer.steerInput = if (leftArrowPressed) 0f else 1f
                                            true
                                        }
                                        MotionEvent.ACTION_MOVE -> {
                                            val active = rightPointerId != -1 && ev.findPointerIndex(rightPointerId) >= 0
                                            if (!active) {
                                                rightPointerId = -1
                                                rightArrowPressed = false
                                                renderer.steerInput = if (leftArrowPressed) -1f else 0f
                                            }
                                            true
                                        }
                                        MotionEvent.ACTION_POINTER_UP -> {
                                            if (ev.getPointerId(idx) == rightPointerId) {
                                                rightPointerId = -1
                                                rightArrowPressed = false
                                                renderer.steerInput = if (leftArrowPressed) -1f else 0f
                                            }
                                            true
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                            rightPointerId = -1
                                            rightArrowPressed = false
                                            renderer.steerInput = if (leftArrowPressed) -1f else 0f
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ArrowSteerPad(isLeft = false, pressed = rightArrowPressed, modifier = Modifier.fillMaxSize())
                        }
                    }
                }

                // Right Controls Cluster: Nitro Reactor, Drilled Brake Pedal, Ribbed Alloy Gas Pedal
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(end = 4.dp, bottom = 4.dp)
                ) {
                    var nitroPointerId by remember { mutableStateOf(-1) }
                    Box(
                        modifier = Modifier
                            .testTag("nitro_button")
                            .padding(bottom = 26.dp)
                            .size(76.dp)
                            .pointerInteropFilter { ev ->
                                val idx = ev.actionIndex
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        nitroPointerId = ev.getPointerId(idx)
                                        nitroPressed = true
                                        renderer.nitroInput = true
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_DOWN -> {
                                        if (nitroPointerId == -1) nitroPointerId = ev.getPointerId(idx)
                                        nitroPressed = true
                                        renderer.nitroInput = true
                                        true
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        if (nitroPointerId != -1 && ev.findPointerIndex(nitroPointerId) < 0) {
                                            nitroPointerId = -1
                                            nitroPressed = false
                                            renderer.nitroInput = false
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_UP -> {
                                        if (ev.getPointerId(idx) == nitroPointerId) {
                                            nitroPointerId = -1
                                            nitroPressed = false
                                            renderer.nitroInput = false
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                        nitroPointerId = -1
                                        nitroPressed = false
                                        renderer.nitroInput = false
                                        true
                                    }
                                    else -> false
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        NitroReactorVisual(
                            charge = hud.nitroCharge,
                            isActive = hud.nitroActive,
                            pressed = nitroPressed
                        )
                    }

                    var brakePointerId by remember { mutableStateOf(-1) }
                    Box(
                        modifier = Modifier
                            .testTag("brake_pedal")
                            .width(68.dp)
                            .height(68.dp)
                            .pointerInteropFilter { ev ->
                                val idx = ev.actionIndex
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        brakePointerId = ev.getPointerId(idx)
                                        brakePressed = true
                                        renderer.brakeInput = true
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_DOWN -> {
                                        if (brakePointerId == -1) brakePointerId = ev.getPointerId(idx)
                                        brakePressed = true
                                        renderer.brakeInput = true
                                        true
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        if (brakePointerId != -1 && ev.findPointerIndex(brakePointerId) < 0) {
                                            brakePointerId = -1
                                            brakePressed = false
                                            renderer.brakeInput = false
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_UP -> {
                                        if (ev.getPointerId(idx) == brakePointerId) {
                                            brakePointerId = -1
                                            brakePressed = false
                                            renderer.brakeInput = false
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                        brakePointerId = -1
                                        brakePressed = false
                                        renderer.brakeInput = false
                                        true
                                    }
                                    else -> false
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        BrakePedalVisual(pressed = brakePressed)
                    }

                    var gasPointerId by remember { mutableStateOf(-1) }
                    Box(
                        modifier = Modifier
                            .testTag("gas_pedal")
                            .width(68.dp)
                            .height(112.dp)
                            .pointerInteropFilter { ev ->
                                val idx = ev.actionIndex
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        gasPointerId = ev.getPointerId(idx)
                                        gasPressed = true
                                        renderer.throttleInput = true
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_DOWN -> {
                                        if (gasPointerId == -1) gasPointerId = ev.getPointerId(idx)
                                        gasPressed = true
                                        renderer.throttleInput = true
                                        true
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        if (gasPointerId != -1 && ev.findPointerIndex(gasPointerId) < 0) {
                                            gasPointerId = -1
                                            gasPressed = false
                                            renderer.throttleInput = false
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_POINTER_UP -> {
                                        if (ev.getPointerId(idx) == gasPointerId) {
                                            gasPointerId = -1
                                            gasPressed = false
                                            renderer.throttleInput = false
                                        }
                                        true
                                    }
                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                        gasPointerId = -1
                                        gasPressed = false
                                        renderer.throttleInput = false
                                        true
                                    }
                                    else -> false
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        GasPedalVisual(pressed = gasPressed)
                    }
                }
            }
        }

        // Waiting for real rival to load the track in online mode
        AnimatedVisibility(
            visible = hud.waitingForRival && !showPause,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xDC051335))
                    .border(2.dp, NitroCyan, RoundedCornerShape(20.dp))
                    .padding(horizontal = 28.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "SYNCING WITH ${hud.opponentLabel}…",
                    color = NitroCyan,
                    fontFamily = RussoOneFamily,
                    fontSize = 20.sp,
                    fontStyle = FontStyle.Italic
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Waiting for real player on the grid (No AI)",
                    color = PureWhite,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        // Giant glowing countdown overlay (3 -> 2 -> 1 -> GO!)
        AnimatedVisibility(
            visible = hud.countdownLabel != null && !hud.waitingForRival && !showPause,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val isGo = hud.countdownLabel == "GO!"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.radialGradient(
                            listOf(
                                (if (isGo) VictoryGreenLight else RaceGoldLight).copy(alpha = 0.30f),
                                Color(0xAA030B1F)
                            )
                        )
                    )
                    .border(
                        width = 3.dp,
                        color = if (isGo) VictoryGreenLight else RaceGold,
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(horizontal = 40.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = hud.countdownLabel ?: "",
                    color = if (isGo) VictoryGreenLight else RaceGoldLight,
                    fontFamily = RussoOneFamily,
                    fontSize = 96.sp,
                    fontStyle = FontStyle.Italic
                )
            }
        }

        // Pause Overlay Dialog
        if (showPause) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xC0030A1C)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(316.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xF50C2152), Color(0xF5040B20)))
                        )
                        .border(2.2.dp, NitroCyan, RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PAUSED",
                        color = RaceGoldLight,
                        fontFamily = RussoOneFamily,
                        fontSize = 30.sp,
                        fontStyle = FontStyle.Italic
                    )
                    ArcadeButton(
                        text = "RESUME",
                        onClick = {
                            showPause = false
                            renderer.isPaused = false
                        },
                        topColor = VictoryGreenLight,
                        midColor = VictoryGreen,
                        bottomColor = VictoryGreenDark,
                        contentColor = PureWhite,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ArcadeButton(
                        text = if (profile.settings.controlScheme == ControlScheme.WHEEL) "USE ARROWS (L/R)" else "USE STEERING WHEEL",
                        onClick = {
                            val next = if (profile.settings.controlScheme == ControlScheme.WHEEL) ControlScheme.ARROWS else ControlScheme.WHEEL
                            resetAllInputs()
                            onControlSchemeChange(next)
                        },
                        topColor = ElectricBlueLight,
                        midColor = ElectricBlue,
                        bottomColor = ElectricBlueDark,
                        contentColor = PureWhite,
                        fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "pause_toggle_controls_button"
                    )
                    if (mode == RaceMode.FREE_DRIVE) {
                        ArcadeButton(
                            text = "FINISH DRIVE",
                            onClick = {
                                showPause = false
                                renderer.finishSoloSession()
                            },
                            topColor = NitroCyan,
                            midColor = ElectricBlue,
                            bottomColor = ElectricBlueDark,
                            contentColor = PureWhite,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_finish_drive_button"
                        )
                    }
                    if (mode.isOnline) {
                        Text(
                            text = "Online race keeps running live",
                            color = NitroCyan,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    } else {
                        ArcadeButton(
                            text = "RESTART",
                            onClick = {
                                showPause = false
                                renderer.restart()
                            },
                            topColor = RaceGoldLight,
                            midColor = RaceGold,
                            bottomColor = RaceGoldDark,
                            contentColor = DarkInk,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ArcadeButton(
                        text = "HOME",
                        onClick = onExitToHome,
                        topColor = DangerRedLight,
                        midColor = DangerRed,
                        bottomColor = DangerRedDark,
                        contentColor = PureWhite,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
