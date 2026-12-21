package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HudSnapshot
import com.example.model.RaceMode
import com.example.model.formatRaceTime
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DangerRedLight
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ElectricBlueLight
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreenLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Photorealistic GT / Formula sport steering wheel rendered via Canvas:
 *  - Brushed titanium paddle shifters behind the spokes
 *  - Sculpted carbon/leather rim with 3D lighting, stitching & 9/3 o'clock thumb bolsters
 *  - Red 12-o'clock centering stripe
 *  - Live 9-LED RPM shift-light arc embedded into the top rim
 *  - 3-spoke anodized metal spider with bolt rivets & glowing center emblem hub
 */
@Composable
fun RealisticSteeringWheel(
    angleDeg: Float,
    rpmNorm: Float,
    isGripped: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isGripped) 1.035f else 1.0f,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.72f),
        label = "wheelScale"
    )
    Canvas(
        modifier = modifier
            .graphicsLayer {
                rotationZ = angleDeg
                scaleX = scale
                scaleY = scale
            }
    ) {
        val c = center
        val r = size.minDimension * 0.41f
        val rimW = size.minDimension * 0.115f

        // Soft drop shadow behind wheel for crisp separation from track
        drawCircle(
            color = Color(0x66020617),
            radius = r + rimW * 0.56f,
            center = Offset(c.x, c.y + 4.dp.toPx())
        )

        // Brushed titanium paddle shifters behind 9 & 3 o'clock
        val paddleColor = Brush.linearGradient(
            listOf(Color(0xFF94A3B8), Color(0xFF334155), Color(0xFF64748B))
        )
        drawRoundRect(
            brush = paddleColor,
            topLeft = Offset(c.x - r * 0.90f, c.y - r * 0.56f),
            size = Size(r * 0.24f, r * 0.62f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            brush = paddleColor,
            topLeft = Offset(c.x + r * 0.66f, c.y - r * 0.56f),
            size = Size(r * 0.24f, r * 0.62f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        // Subtle paddle rim highlight
        drawRoundRect(
            color = Color(0x55E2E8F0),
            topLeft = Offset(c.x - r * 0.90f, c.y - r * 0.56f),
            size = Size(r * 0.24f, r * 0.62f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )
        drawRoundRect(
            color = Color(0x55E2E8F0),
            topLeft = Offset(c.x + r * 0.66f, c.y - r * 0.56f),
            size = Size(r * 0.24f, r * 0.62f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // Recessed interior spider / 3-spoke anodized frame
        val spokeBrush = Brush.linearGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF334155))
        )
        // Horizontal GT spokes
        drawLine(
            brush = spokeBrush,
            start = Offset(c.x - r * 0.94f, c.y + r * 0.04f),
            end = Offset(c.x + r * 0.94f, c.y + r * 0.04f),
            strokeWidth = rimW * 1.15f,
            cap = StrokeCap.Round
        )
        // Bottom twin-rib spoke
        drawLine(
            brush = spokeBrush,
            start = Offset(c.x - r * 0.14f, c.y + r * 0.12f),
            end = Offset(c.x - r * 0.10f, c.y + r * 0.92f),
            strokeWidth = rimW * 0.56f,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = spokeBrush,
            start = Offset(c.x + r * 0.14f, c.y + r * 0.12f),
            end = Offset(c.x + r * 0.10f, c.y + r * 0.92f),
            strokeWidth = rimW * 0.56f,
            cap = StrokeCap.Round
        )
        // Inner anodized accent edge on horizontal spokes
        drawLine(
            color = Color(0x4438BDF8),
            start = Offset(c.x - r * 0.72f, c.y - r * 0.02f),
            end = Offset(c.x + r * 0.72f, c.y - r * 0.02f),
            strokeWidth = 1.5.dp.toPx()
        )

        // Sculpted outer leather/carbon steering wheel rim (layered for real 3D tube depth)
        drawCircle(
            color = Color(0xFF0A0F1A),
            radius = r,
            style = Stroke(width = rimW + 3.dp.toPx())
        )
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFF334155),
                    Color(0xFF111827),
                    Color(0xFF283548),
                    Color(0xFF0F172A),
                    Color(0xFF334155)
                ),
                center = c
            ),
            radius = r,
            style = Stroke(width = rimW)
        )
        // Outer specular sheen
        drawCircle(
            color = Color(0x66CBD5E1),
            radius = r + rimW * 0.44f,
            style = Stroke(width = 1.4.dp.toPx())
        )
        // Subtle leather contrast stitching inner ring
        drawCircle(
            color = if (isGripped) NitroCyan.copy(alpha = 0.65f) else Color(0x5594A3B8),
            radius = r - rimW * 0.42f,
            style = Stroke(width = 1.2.dp.toPx())
        )

        // Contoured 9 & 3 o'clock thumb-grip bolsters (red-accent perforated zones)
        drawArc(
            color = Color(0xFF1E293B),
            startAngle = 152f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = rimW * 1.18f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFF1E293B),
            startAngle = -28f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = rimW * 1.18f, cap = StrokeCap.Round)
        )
        // Crisp red racing grip accents at 9 & 3
        drawArc(
            color = if (isGripped) NitroCyan else DangerRedLight.copy(alpha = 0.85f),
            startAngle = 166f,
            sweepAngle = 28f,
            useCenter = false,
            topLeft = Offset(c.x - r - rimW * 0.25f, c.y - r - rimW * 0.25f),
            size = Size((r + rimW * 0.25f) * 2f, (r + rimW * 0.25f) * 2f),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = if (isGripped) NitroCyan else DangerRedLight.copy(alpha = 0.85f),
            startAngle = -14f,
            sweepAngle = 28f,
            useCenter = false,
            topLeft = Offset(c.x - r - rimW * 0.25f, c.y - r - rimW * 0.25f),
            size = Size((r + rimW * 0.25f) * 2f, (r + rimW * 0.25f) * 2f),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // Iconic 12-o'clock motorsport red centering stripe
        drawArc(
            color = DangerRedLight,
            startAngle = 261f,
            sweepAngle = 18f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = rimW * 1.04f, cap = StrokeCap.Butt)
        )
        drawArc(
            color = PureWhite.copy(alpha = 0.85f),
            startAngle = 268.5f,
            sweepAngle = 3f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = rimW * 1.05f, cap = StrokeCap.Butt)
        )

        // Integrated 9-LED live RPM shift-light strip along inner top arc
        val ledRadius = r * 0.78f
        val ledCount = 9
        for (i in 0 until ledCount) {
            val frac = i / (ledCount - 1f)
            val angDeg = 232f + frac * 76f
            val rad = angDeg * (PI / 180.0)
            val lx = c.x + cos(rad).toFloat() * ledRadius
            val ly = c.y + sin(rad).toFloat() * ledRadius
            val lit = rpmNorm >= (0.28f + frac * 0.65f)
            val ledCol = when {
                !lit -> Color(0x551E293B)
                frac < 0.45f -> VictoryGreenLight
                frac < 0.75f -> RaceGoldLight
                else -> DangerRedLight
            }
            if (lit) {
                drawCircle(color = ledCol.copy(alpha = 0.40f), radius = 4.6.dp.toPx(), center = Offset(lx, ly))
            }
            drawCircle(color = ledCol, radius = 2.4.dp.toPx(), center = Offset(lx, ly))
        }

        // Mini brushed hex rivets on the hub surround
        val hubR = r * 0.36f
        val rivetR = hubR * 0.82f
        for (i in 0..5) {
            val a = (i * 60f + 30f) * (PI / 180.0)
            drawCircle(
                color = Color(0xFF94A3B8),
                radius = 1.6.dp.toPx(),
                center = Offset(c.x + cos(a).toFloat() * rivetR, c.y + sin(a).toFloat() * rivetR)
            )
        }

        // Center sculpted metallic horn boss
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1E293B), Color(0xFF060B16)),
                center = Offset(c.x - hubR * 0.25f, c.y - hubR * 0.25f),
                radius = hubR * 1.4f
            ),
            radius = hubR
        )
        drawCircle(
            color = if (isGripped) RaceGoldLight else NitroCyan,
            radius = hubR * 0.94f,
            style = Stroke(width = 2.4.dp.toPx())
        )
        // Winged racing apex emblem inside center hub
        val crest = Path().apply {
            moveTo(c.x, c.y - hubR * 0.46f)
            lineTo(c.x + hubR * 0.34f, c.y + hubR * 0.28f)
            lineTo(c.x, c.y + hubR * 0.08f)
            lineTo(c.x - hubR * 0.34f, c.y + hubR * 0.28f)
            close()
        }
        drawPath(crest, color = if (isGripped) RaceGoldLight else NitroCyan)
        drawPath(crest, color = PureWhite.copy(alpha = 0.7f), style = Stroke(width = 1.dp.toPx()))
    }
}

/**
 * Sleek beveled carbon-metallic directional steering pad for ARROWS mode.
 */
@Composable
fun ArrowSteerPad(
    isLeft: Boolean,
    pressed: Boolean,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (pressed) {
        Brush.verticalGradient(listOf(Color(0xF02563EB), Color(0xF00B2C7A)))
    } else {
        Brush.verticalGradient(listOf(Color(0xCC1E293B), Color(0xCC06112B)))
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .border(
                width = if (pressed) 2.8.dp else 2.dp,
                color = if (pressed) RaceGoldLight else NitroCyan.copy(alpha = 0.85f),
                shape = RoundedCornerShape(18.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val w = size.width; val h = size.height
            val col = if (pressed) RaceGoldLight else PureWhite
            val subCol = if (pressed) NitroCyan else NitroCyan.copy(alpha = 0.5f)
            val dir = if (isLeft) -1f else 1f

            // Primary bold chevron
            val p1 = Path().apply {
                moveTo(w * (0.5f - dir * 0.24f), h * 0.5f)
                lineTo(w * (0.5f + dir * 0.14f), h * 0.16f)
                lineTo(w * (0.5f + dir * 0.04f), h * 0.5f)
                lineTo(w * (0.5f + dir * 0.14f), h * 0.84f)
                close()
            }
            drawPath(p1, color = col)
            // Secondary trailing speed chevron
            val p2 = Path().apply {
                moveTo(w * (0.5f + dir * 0.12f), h * 0.5f)
                lineTo(w * (0.5f + dir * 0.36f), h * 0.26f)
                lineTo(w * (0.5f + dir * 0.28f), h * 0.5f)
                lineTo(w * (0.5f + dir * 0.36f), h * 0.74f)
                close()
            }
            drawPath(p2, color = subCol)
        }
    }
}

/**
 * Center motorsport telemetry cluster featuring segmented shift-light LEDs,
 * digital speed, glowing gear indicator, race timer, and live mode status pill.
 */
@Composable
fun RaceTelemetryCluster(
    hud: HudSnapshot,
    mode: RaceMode,
    modifier: Modifier = Modifier
) {
    val borderBrush = if (hud.nitroActive) {
        Brush.horizontalGradient(listOf(NitroCyan, RaceGoldLight, NitroCyan))
    } else {
        Brush.horizontalGradient(listOf(ElectricBlueLight.copy(alpha = 0.7f), NitroCyan, ElectricBlueLight.copy(alpha = 0.7f)))
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD80A1735), Color(0xCC03091B))
                )
            )
            .border(1.8.dp, borderBrush, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        // 12-segment shift-light LED bar across top edge
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val segments = 12
            for (i in 0 until segments) {
                val threshold = i / segments.toFloat()
                val lit = hud.rpmNorm >= threshold + 0.04f
                val segColor = when {
                    !lit -> Color(0x44334155)
                    i < 5 -> VictoryGreenLight
                    i < 9 -> RaceGoldLight
                    else -> DangerRedLight
                }
                Box(
                    modifier = Modifier
                        .width(9.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(segColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = formatRaceTime(hud.raceTimeMs),
                color = Color(0xFFDCEBFF),
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${hud.speedKmh}",
                    color = if (hud.nitroActive) NitroCyan else RaceGoldLight,
                    fontFamily = RussoOneFamily,
                    fontSize = 24.sp,
                    fontStyle = FontStyle.Italic
                )
                Text(
                    text = " KM/H",
                    color = PureWhite.copy(alpha = 0.8f),
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Box(
                modifier = Modifier
                    .padding(bottom = 3.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xEE1D4ED8), Color(0xEE0E2F7E)))
                    )
                    .border(1.2.dp, if (hud.rpmNorm > 0.88f) DangerRedLight else NitroCyan, RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "G${hud.gear}",
                    color = PureWhite,
                    fontFamily = RussoOneFamily,
                    fontSize = 12.sp
                )
            }
        }
        val statusText: String?
        val statusColor: Color
        when {
            hud.activeDriftPts > 0 -> {
                statusText = "DRIFT +${hud.activeDriftPts}"
                statusColor = RaceGoldLight
            }
            mode == RaceMode.DRIFT_MODE && hud.driftScore > 0 -> {
                statusText = "SCORE ${hud.driftScore}"
                statusColor = RaceGoldLight
            }
            mode == RaceMode.TIME_TRIAL && hud.targetTimeMs > 0L -> {
                statusText = "TARGET ${formatRaceTime(hud.targetTimeMs)}"
                statusColor = NitroCyan
            }
            mode.isOnline -> {
                statusText = "LIVE • VS ${hud.opponentLabel}"
                statusColor = if (hud.isOnlinePeerConnected) VictoryGreenLight else RaceGoldLight
            }
            hud.surfaceLabel == "CURB" -> {
                statusText = "CURB GRIP"
                statusColor = RaceGoldLight
            }
            else -> {
                statusText = null
                statusColor = NitroCyan
            }
        }
        if (statusText != null) {
            Text(
                text = statusText,
                color = statusColor,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp
            )
        }
    }
}

/**
 * Translucent carbon-glass closed-loop track minimap with glowing outline.
 */
@Composable
fun RaceMiniMapCard(
    hud: HudSnapshot,
    isSoloMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.radialGradient(
                    listOf(Color(0x900C2352), Color(0x9A030B1F))
                )
            )
            .border(1.4.dp, Color(0x8838BDF8), RoundedCornerShape(14.dp))
            .padding(6.dp)
    ) {
        if (hud.miniMapTrack.isEmpty()) return@Canvas
        val path = Path()
        hud.miniMapTrack.forEachIndexed { idx, pt ->
            val x = pt.x * size.width
            val y = pt.y * size.height
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        // Outer glow shadow
        drawPath(
            path = path,
            color = Color(0x6600E8FF),
            style = Stroke(width = 8.5.dp.toPx(), join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = Color(0xEE0F172A),
            style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = Color(0xF5F8FAFC),
            style = Stroke(width = 3.2.dp.toPx(), join = StrokeJoin.Round)
        )
        // Opponent marker
        if (!isSoloMode) {
            val ox = hud.opponentMapPos.x * size.width
            val oy = hud.opponentMapPos.y * size.height
            drawCircle(color = DangerRedLight.copy(alpha = 0.45f), radius = 7.dp.toPx(), center = Offset(ox, oy))
            drawCircle(color = DangerRedLight, radius = 4.4.dp.toPx(), center = Offset(ox, oy))
        }
        // Player marker with target ring
        val px = hud.playerMapPos.x * size.width
        val py = hud.playerMapPos.y * size.height
        drawCircle(color = NitroCyan.copy(alpha = 0.40f), radius = 9.dp.toPx(), center = Offset(px, py))
        drawCircle(color = NitroCyan, radius = 5.4.dp.toPx(), center = Offset(px, py))
        drawCircle(color = PureWhite, radius = 2.4.dp.toPx(), center = Offset(px, py))
    }
}

/**
 * Glowing radial NITRO reactor button with animated outer aura when charged.
 */
@Composable
fun NitroReactorVisual(
    charge: Float,
    isActive: Boolean,
    pressed: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val ready = charge > 0.25f
        if (ready || isActive) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        (if (isActive) RaceGoldLight else NitroCyan).copy(alpha = if (isActive) 0.55f else 0.28f),
                        Color.Transparent
                    )
                ),
                radius = size.minDimension * 0.52f
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    if (pressed || isActive) Color(0xF50284C7) else Color(0xE60C2E6E),
                    Color(0xEE040D26)
                )
            ),
            radius = size.minDimension * 0.44f
        )
        drawCircle(
            color = Color(0x5538BDF8),
            radius = size.minDimension * 0.44f,
            style = Stroke(width = 6.dp.toPx())
        )
        val arcR = size.minDimension * 0.44f
        drawArc(
            color = when {
                isActive -> RaceGoldLight
                charge > 0.15f -> NitroCyan
                else -> Color(0xFF64748B)
            },
            startAngle = -90f,
            sweepAngle = 360f * charge.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(center.x - arcR, center.y - arcR),
            size = Size(arcR * 2f, arcR * 2f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = "Activate nitro boost",
            tint = if (isActive || pressed) RaceGoldLight else NitroCyan,
            modifier = Modifier.size(30.dp)
        )
        Text(
            text = "NITRO",
            color = PureWhite,
            fontFamily = RussoOneFamily,
            fontSize = 10.sp,
            letterSpacing = 0.6.sp
        )
    }
}

/**
 * Sculpted drilled-aluminum racing BRAKE pedal.
 */
@Composable
fun BrakePedalVisual(pressed: Boolean) {
    val bgBrush = if (pressed) {
        Brush.verticalGradient(listOf(Color(0xEEB91C1C), Color(0xEE7F1D1D)))
    } else {
        Brush.verticalGradient(listOf(Color(0xEE94A3B8), Color(0xEE475569)))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(13.dp))
            .background(bgBrush)
            .border(
                width = 2.4.dp,
                color = if (pressed) DangerRedLight else Color(0xFFE2E8F0),
                shape = RoundedCornerShape(13.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            for (r in 0..2) {
                for (c in 0..2) {
                    drawCircle(
                        color = Color(0xCC0F172A),
                        radius = 3.6.dp.toPx(),
                        center = Offset(
                            (c + 0.5f) * size.width / 3f,
                            (r + 0.5f) * size.height / 3f
                        )
                    )
                    drawCircle(
                        color = Color(0x44FFFFFF),
                        radius = 3.8.dp.toPx(),
                        center = Offset(
                            (c + 0.5f) * size.width / 3f,
                            (r + 0.5f) * size.height / 3f + 0.8.dp.toPx()
                        ),
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                }
            }
        }
        Text(
            text = "BRAKE",
            color = PureWhite,
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
        )
    }
}

/**
 * Tall ribbed alloy motorsport GAS pedal with active throttle indicator strip.
 */
@Composable
fun GasPedalVisual(pressed: Boolean) {
    val bgBrush = if (pressed) {
        Brush.verticalGradient(listOf(Color(0xEE22C55E), Color(0xEE14532D)))
    } else {
        Brush.verticalGradient(listOf(Color(0xEED1D5DB), Color(0xEE64748B)))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(13.dp))
            .background(bgBrush)
            .border(
                width = 2.6.dp,
                color = if (pressed) VictoryGreenLight else Color(0xFFF8FAFC),
                shape = RoundedCornerShape(13.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        // Top glowing pedal indicator strip
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp, start = 10.dp, end = 10.dp)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (pressed) RaceGoldLight else Color(0x880F172A))
        )
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 11.dp, vertical = 16.dp)) {
            for (i in 0..5) {
                val y = i * (size.height / 5.5f)
                drawRoundRect(
                    color = Color(0xCC0F172A),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, 6.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
        Text(
            text = "GAS",
            color = if (pressed) PureWhite else DarkInk,
            fontFamily = RussoOneFamily,
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
        )
    }
}
