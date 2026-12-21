package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DangerRedLight
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueLight
import com.example.ui.theme.Exo2Family
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreenLight
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RacingTips = listOf(
    "TIP: Load your own .GLB or .OBJ 3D car anytime inside the Garage!",
    "TIP: Share a room code to race real friends online — zero AI bots.",
    "TIP: Feather the brakes before tight corners to chain huge drift combos.",
    "TIP: Hit Nitro on long straights after shifting into higher gears."
)

private val LoadingStages = listOf("ENGINE", "GARAGE", "PHYSICS", "TRACK")

/**
 * High-impact motorsport startup loading screen featuring a precision RPM tachometer gauge
 * around the official Race Legends logo, animated speed streaks, stage milestones, and live tips.
 */
@Composable
fun LoadingScreen(
    progress: Float,
    statusText: String
) {
    val clampedTarget = progress.coerceIn(0f, 1f)
    val smoothProgress by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "loadingProgress"
    )
    val inf = rememberInfiniteTransition(label = "loadingMotion")
    val sweep by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "rpmSweep"
    )
    val shimmer by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer"
    )
    val streakPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "speedStreaks"
    )
    val heroZoom by inf.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            tween(5200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "heroZoom"
    )
    val glowPulse by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            tween(1100, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    var tipIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1750L)
            tipIndex = (tipIndex + 1) % RacingTips.size
        }
    }

    val rpmValue = (1800 + (smoothProgress * 12400f)).toInt()
    val stageThresholds = remember { listOf(0.15f, 0.38f, 0.68f, 0.92f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020816))
            .testTag("startup_loading_screen")
    ) {
        // Full-bleed hero artwork with subtle Ken-Burns zoom
        Image(
            painter = painterResource(id = R.drawable.img_home_bg),
            contentDescription = "Race Legends loading backdrop",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = heroZoom
                    scaleY = heroZoom
                }
        )

        // Deep obsidian-carbon motorsport vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xF2040812),
                            Color(0xD4071022),
                            Color(0xF703060E)
                        )
                    )
                )
        )

        // Ambient speed streaks and subtle radial cockpit glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricBlueLight.copy(alpha = 0.24f * glowPulse),
                        NitroCyan.copy(alpha = 0.08f * glowPulse),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.36f, size.height * 0.46f),
                    radius = size.minDimension * 0.72f
                )
            )
            // Moving racing light streaks
            val streakCount = 8
            for (i in 0 until streakCount) {
                val laneY = size.height * (0.10f + i * 0.11f)
                val speedMul = 0.85f + (i % 3) * 0.35f
                val t = (streakPhase * speedMul + i * 0.19f) % 1f
                val segW = size.width * (0.12f + (i % 2) * 0.09f)
                val startX = (size.width + segW) * (1f - t) - segW
                val color = if (i % 2 == 0) NitroCyan else RaceGoldLight
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, color.copy(alpha = 0.22f), Color.Transparent),
                        startX = startX,
                        endX = startX + segW
                    ),
                    start = Offset(startX, laneY),
                    end = Offset(startX + segW, laneY - 12f),
                    strokeWidth = if (i % 3 == 0) 2.8f else 1.6f,
                    cap = StrokeCap.Round
                )
            }
            // Checkered top/bottom motorsport trim accent bar
            val sq = 7.dp.toPx()
            val count = (size.width / sq).toInt() + 1
            for (c in 0 until count) {
                if (c % 2 == 0) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.12f),
                        topLeft = Offset(c * sq, 0f),
                        size = Size(sq, 3.dp.toPx())
                    )
                    drawRect(
                        color = RaceGoldLight.copy(alpha = 0.18f),
                        topLeft = Offset(c * sq, size.height - 3.dp.toPx()),
                        size = Size(sq, 3.dp.toPx())
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 28.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top telemetry bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xC2061536))
                        .border(1.dp, NitroCyan.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(VictoryGreenLight.copy(alpha = glowPulse))
                    )
                    Text(
                        text = "WIDE TRACK  •  REAL PHYSICS  •  LIVE PVP",
                        color = NitroCyan,
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xC2061536))
                        .border(1.dp, RaceGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "RPM $rpmValue",
                        color = RaceGoldLight,
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(10.dp)
                            .background(Color(0x55FFFFFF))
                    )
                    Text(
                        text = "v1.0",
                        color = Color(0xFFBBD6FF),
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }

            // Centerpiece: Precision RPM tachometer ring around official Race Legends logo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.size(178.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension * 0.47f
                        val arcPad = 14.dp.toPx()
                        val arcDiam = size.minDimension - arcPad * 2f

                        // Outer 24-segment RPM tick ring
                        val tickCount = 24
                        val startDeg = 135f
                        val totalSweep = 270f
                        for (i in 0 until tickCount) {
                            val frac = i.toFloat() / (tickCount - 1)
                            val rad = (startDeg + frac * totalSweep) * PI / 180.0
                            val cosA = cos(rad).toFloat()
                            val sinA = sin(rad).toFloat()
                            val active = frac <= smoothProgress
                            val tickColor = when {
                                !active -> Color(0x337099D6)
                                frac >= 0.82f -> DangerRedLight
                                frac >= 0.56f -> RaceGoldLight
                                else -> NitroCyan
                            }
                            val innerLen = if (i % 4 == 0) 9.dp.toPx() else 5.dp.toPx()
                            drawLine(
                                color = tickColor,
                                start = Offset(cx + cosA * (outerR - innerLen), cy + sinA * (outerR - innerLen)),
                                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                                strokeWidth = if (i % 4 == 0) 3.dp.toPx() else 1.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Background progress track arc
                        drawArc(
                            color = Color(0x3D2E6EFF),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(arcPad, arcPad),
                            size = Size(arcDiam, arcDiam),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Active sweep gradient RPM progress arc
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(NitroCyan, ElectricBlueLight, RaceGoldLight, DangerRedLight, NitroCyan)
                            ),
                            startAngle = 135f,
                            sweepAngle = 270f * smoothProgress.coerceAtLeast(0.06f),
                            useCenter = false,
                            topLeft = Offset(arcPad, arcPad),
                            size = Size(arcDiam, arcDiam),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Rotating gold telemetry scanner arc
                        drawArc(
                            color = RaceGoldLight.copy(alpha = 0.85f),
                            startAngle = sweep,
                            sweepAngle = 48f,
                            useCenter = false,
                            topLeft = Offset(arcPad - 5.dp.toPx(), arcPad - 5.dp.toPx()),
                            size = Size(arcDiam + 10.dp.toPx(), arcDiam + 10.dp.toPx()),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Opposite cyan scanner highlight
                        drawArc(
                            color = NitroCyan.copy(alpha = 0.7f),
                            startAngle = (sweep + 180f) % 360f,
                            sweepAngle = 32f,
                            useCenter = false,
                            topLeft = Offset(arcPad - 5.dp.toPx(), arcPad - 5.dp.toPx()),
                            size = Size(arcDiam + 10.dp.toPx(), arcDiam + 10.dp.toPx()),
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    val badgeShape = RoundedCornerShape(24.dp)
                    Image(
                        painter = painterResource(id = R.drawable.race_legends_logo),
                        contentDescription = "Race Legends official logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(116.dp)
                            .shadow(
                                elevation = 18.dp,
                                shape = badgeShape,
                                ambientColor = NitroCyan,
                                spotColor = ElectricBlueLight
                            )
                            .clip(badgeShape)
                            .border(2.5.dp, RaceGoldLight, badgeShape)
                    )
                }

                Spacer(modifier = Modifier.width(26.dp))

                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "DRIVE  •  RACE  •  WIN",
                        color = NitroCyan,
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 3.2.sp
                    )
                    Text(
                        text = "RACE",
                        color = PureWhite,
                        fontFamily = RussoOneFamily,
                        fontSize = 46.sp,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 2.sp,
                        lineHeight = 46.sp
                    )
                    Text(
                        text = "LEGENDS",
                        color = RaceGoldLight,
                        fontFamily = RussoOneFamily,
                        fontSize = 44.sp,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.8.sp,
                        lineHeight = 44.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LoadingFeaturePill("9 CUSTOM CARS", NitroCyan)
                        LoadingFeaturePill("SF-26 • HYPER V12", Color(0xFFFF5E6C))
                        LoadingFeaturePill("LIVE PVP", RaceGoldLight)
                    }
                }
            }

            // Bottom obsidian-glass telemetry progress dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xDC081020))
                    .border(1.dp, NitroCyan.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Status row + live stage milestone dots + big percentage
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusText.uppercase(),
                            color = PureWhite,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LoadingStages.forEachIndexed { idx, label ->
                                val done = smoothProgress >= stageThresholds[idx]
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (done) VictoryGreenLight else Color(0x557EA6E0))
                                    )
                                    Text(
                                        text = label,
                                        color = if (done) VictoryGreenLight else Color(0x889AC0FF),
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "${(smoothProgress * 100f).toInt()}%",
                        color = RaceGoldLight,
                        fontFamily = RussoOneFamily,
                        fontSize = 24.sp,
                        fontStyle = FontStyle.Italic
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sleek nitro progress bar with glowing spark head
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xEE040D22))
                        .border(1.5.dp, ElectricBlueLight.copy(alpha = 0.8f), RoundedCornerShape(7.dp))
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(smoothProgress.coerceAtLeast(0.03f))
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ElectricBlue, NitroCyan, RaceGoldLight)
                                )
                            )
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val barW = size.width * smoothProgress
                        if (barW > 14f) {
                            val glowX = shimmer * barW
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, PureWhite.copy(alpha = 0.65f), Color.Transparent),
                                    startX = glowX - 36f,
                                    endX = glowX + 36f
                                ),
                                topLeft = Offset((glowX - 36f).coerceAtLeast(0f), 0f),
                                size = Size(72f.coerceAtMost(barW), size.height),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                            // Bright tip spark at leading edge
                            drawCircle(
                                color = PureWhite.copy(alpha = 0.9f),
                                radius = size.height * 0.62f,
                                center = Offset(barW.coerceIn(4f, size.width - 4f), size.height / 2f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Smoothly rotating racing tip
                AnimatedContent(
                    targetState = RacingTips[tipIndex],
                    transitionSpec = {
                        fadeIn(tween(320)) togetherWith fadeOut(tween(240))
                    },
                    label = "loadingTip"
                ) { tip ->
                    Text(
                        text = tip,
                        color = Color(0xFFB3D0FF),
                        fontFamily = Exo2Family,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingFeaturePill(label: String, accent: Color) {
    Text(
        text = label,
        color = accent,
        fontFamily = ChakraPetchFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 0.9.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xB805132E))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
