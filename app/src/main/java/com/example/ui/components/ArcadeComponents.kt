package com.example.ui.components

import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.GarageGLRenderer
import com.example.engine.ShowcaseFocus
import com.example.model.CarCustomization
import com.example.model.CarModelId
import com.example.ui.theme.ChakraPetchFamily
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
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun ArcadeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topColor: Color = RaceGoldLight,
    midColor: Color = RaceGold,
    bottomColor: Color = RaceGoldDark,
    contentColor: Color = DarkInk,
    borderColor: Color = Color(0x88FFFFFF),
    icon: ImageVector? = null,
    subText: String? = null,
    fontSize: TextUnit = 17.sp,
    height: Dp = 50.dp,
    skewX: Float = -0.10f,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(12.dp)
    val finalMod = modifier
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .height(height.coerceAtLeast(48.dp))
        .shadow(elevation = if (enabled) 8.dp else 0.dp, shape = shape, clip = false)
        .graphicsLayer {
            alpha = if (enabled) 1f else 0.52f
        }
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(topColor, midColor, bottomColor)
            )
        )
        .border(2.dp, borderColor, shape)
        .clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = Color.White),
            onClick = onClick
        )
        .drawBehind {
            // Glossy top specular arc highlight
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.48f), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.48f
                ),
                topLeft = Offset(3f, 2f),
                size = Size(size.width - 6f, size.height * 0.46f),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            // Bottom inner bevel shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.24f),
                topLeft = Offset(0f, size.height - 5.dp.toPx()),
                size = Size(size.width, 5.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }

    Box(
        modifier = finalMod.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { if (skewX != 0f) rotationZ = 0f }
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    color = contentColor,
                    fontFamily = RussoOneFamily,
                    fontSize = fontSize,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    letterSpacing = 0.8.sp
                )
                if (subText != null) {
                    Text(
                        text = subText,
                        color = contentColor.copy(alpha = 0.90f),
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CoinPill(
    coins: Int,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formatted = remember(coins) {
        NumberFormat.getNumberInstance(Locale.US).format(coins)
    }
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xD908132E))
            .border(1.8.dp, Color(0xFF2D6DE0), RoundedCornerShape(10.dp))
            .padding(start = 6.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Gold Coin Icon
        Canvas(modifier = Modifier.size(28.dp)) {
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFF176), RaceGold, RaceGoldDark))
            )
            drawCircle(
                color = Color(0xFFFFF8C4),
                radius = size.minDimension * 0.36f,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color(0xFFB36E00),
                radius = size.minDimension * 0.14f
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatted,
            color = PureWhite,
            fontFamily = RussoOneFamily,
            fontSize = 17.sp,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("add_coins_button")
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(VictoryGreenLight, VictoryGreen, VictoryGreenDark)))
                .border(1.5.dp, Color(0x99FFFFFF), RoundedCornerShape(8.dp))
                .clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Earn bonus coins",
                tint = PureWhite,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun ArcadeHeaderBar(
    title: String,
    coins: Int?,
    isHomeIcon: Boolean = false,
    onBackClick: () -> Unit,
    onAddCoinsClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .testTag("header_back_button")
                .size(48.dp)
                .shadow(6.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(ElectricBlueLight, ElectricBlue, ElectricBlueDark)))
                .border(2.dp, Color(0xAAFFFFFF), RoundedCornerShape(12.dp))
                .clickable(onClick = onBackClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isHomeIcon) Icons.Rounded.Home else Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = if (isHomeIcon) "Home" else "Back",
                tint = PureWhite,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            color = PureWhite,
            fontFamily = RussoOneFamily,
            fontSize = 26.sp,
            fontStyle = FontStyle.Italic,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (trailingAction != null) {
            trailingAction()
            Spacer(modifier = Modifier.width(10.dp))
        }
        if (coins != null && onAddCoinsClick != null) {
            CoinPill(coins = coins, onAddClick = onAddCoinsClick)
        }
    }
}

@Composable
fun StatBarRow(
    label: String,
    value: Float,
    accentColor: Color = NitroCyan,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFFD5E6FF),
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.6.sp,
            modifier = Modifier.width(74.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xAA04112E))
                .border(1.dp, Color(0x664DA6FF), RoundedCornerShape(4.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0.05f, 1f))
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(ElectricBlue, accentColor, Color.White.copy(alpha = 0.85f))
                        )
                    )
            )
        }
    }
}

@Composable
fun RaceLegendsLogo(
    modifier: Modifier = Modifier,
    badgeSize: Dp = 152.dp,
    showTagline: Boolean = true
) {
    val badgeShape = RoundedCornerShape(badgeSize * 0.20f)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(badgeSize)
                .shadow(
                    elevation = 16.dp,
                    shape = badgeShape,
                    ambientColor = NitroCyan,
                    spotColor = ElectricBlueLight
                )
                .clip(badgeShape)
                .border(2.5.dp, NitroCyan.copy(alpha = 0.85f), badgeShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.race_legends_logo),
                contentDescription = "Race Legends official logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (showTagline) {
            Text(
                text = "DRIVE • RACE • WIN",
                color = PureWhite,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 3.sp,
                modifier = Modifier
                    .background(Color(0xB804112B), RoundedCornerShape(8.dp))
                    .border(1.dp, NitroCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun GoldenTrophyGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        // Crossed checkered flags behind trophy
        for (dir in listOf(-1f, 1f)) {
            rotate(degrees = dir * 28f, pivot = Offset(cx, h * 0.55f)) {
                drawLine(
                    color = Color(0xFFCBD5E1),
                    start = Offset(cx + dir * w * 0.02f, h * 0.90f),
                    end = Offset(cx + dir * w * 0.36f, h * 0.06f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val fx = if (dir > 0) cx + w * 0.08f else cx - w * 0.34f
                val sq = w * 0.052f
                for (r in 0..3) {
                    for (c in 0..4) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) Color.White else Color(0xFF0E1420),
                            topLeft = Offset(fx + c * sq, h * 0.14f + r * sq),
                            size = Size(sq, sq)
                        )
                    }
                }
            }
        }

        // Trophy cup handles
        drawArc(
            color = RaceGold,
            startAngle = 90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.24f, h * 0.16f),
            size = Size(w * 0.16f, h * 0.30f),
            style = Stroke(width = 5.dp.toPx())
        )
        drawArc(
            color = RaceGold,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx + w * 0.08f, h * 0.16f),
            size = Size(w * 0.16f, h * 0.30f),
            style = Stroke(width = 5.dp.toPx())
        )

        // Trophy cup body
        val cup = Path().apply {
            moveTo(cx - w * 0.15f, h * 0.10f)
            lineTo(cx + w * 0.15f, h * 0.10f)
            lineTo(cx + w * 0.10f, h * 0.52f)
            quadraticTo(cx, h * 0.62f, cx - w * 0.10f, h * 0.52f)
            close()
        }
        drawPath(cup, Brush.horizontalGradient(listOf(RaceGoldDark, RaceGoldLight, RaceGold, RaceGoldDark)))
        drawPath(cup, Color(0xFFFFF5B0), style = Stroke(width = 2.dp.toPx()))
        // Stem & pedestal base
        drawRect(
            brush = Brush.horizontalGradient(listOf(RaceGoldDark, RaceGoldLight, RaceGoldDark)),
            topLeft = Offset(cx - w * 0.035f, h * 0.55f),
            size = Size(w * 0.07f, h * 0.18f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(RaceGoldLight, RaceGoldDark)),
            topLeft = Offset(cx - w * 0.12f, h * 0.72f),
            size = Size(w * 0.24f, h * 0.12f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
    }
}

@Composable
fun ConfettiOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "confetti")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val pieces = remember {
        val rng = Random(99)
        val palette = listOf(RaceGoldLight, ElectricBlueLight, Color(0xFFFF4D6D), VictoryGreenLight, NitroCyan, PureWhite)
        List(44) {
            ConfettiPiece(
                x = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.7f + rng.nextFloat() * 0.65f,
                color = palette[rng.nextInt(palette.size)],
                sizeDp = 5f + rng.nextFloat() * 6f,
                drift = (rng.nextFloat() - 0.5f) * 0.08f
            )
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val y = ((p.yOffset + phase * p.speed) % 1f) * size.height
            val x = ((p.x + sin((phase + p.yOffset) * 6.28f) * p.drift).coerceIn(0f, 1f)) * size.width
            rotate(degrees = (phase * 360f * p.speed), pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = 0.88f),
                    topLeft = Offset(x, y),
                    size = Size(p.sizeDp.dp.toPx(), (p.sizeDp * 0.55f).dp.toPx())
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float,
    val yOffset: Float,
    val speed: Float,
    val color: Color,
    val sizeDp: Float,
    val drift: Float
)

/**
 * Interactive 3D OpenGL ES car showcase mounted transparently over the neon garage turntable.
 * Supports drag-to-rotate and live camera focus transitions for car tuning tabs.
 */
@Composable
fun CarTurntableGLView(
    carId: CarModelId,
    customization: CarCustomization,
    focus: ShowcaseFocus = ShowcaseFocus.DEFAULT,
    customModelVersion: Long = 0L,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember { GarageGLRenderer() }
    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            holder.setFormat(PixelFormat.TRANSLUCENT)
            setZOrderOnTop(true)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            var lastX = 0f
            setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = ev.x
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.x - lastX
                        lastX = ev.x
                        renderer.onDrag(dx)
                        true
                    }
                    else -> true
                }
            }
        }
    }

    DisposableEffect(carId, customization, customModelVersion) {
        renderer.updateCar(carId, customization, customModelVersion)
        onDispose {}
    }
    DisposableEffect(focus) {
        renderer.setFocus(focus)
        onDispose {}
    }
    DisposableEffect(Unit) {
        glView.onResume()
        onDispose { glView.onPause() }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}

/**
 * Mini stylized car badge silhouette colored to match the car paint for garage carousel & finish VS cards.
 */
@Composable
fun MiniCarBadge(
    paintHex: Long,
    accentHex: Long,
    isPrototype: Boolean = false,
    isBoxyGto: Boolean = false,
    isFormula1: Boolean = false,
    modifier: Modifier = Modifier
) {
    val paintColor = Color(paintHex)
    val accentColor = Color(accentHex)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Ground shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.48f),
            topLeft = Offset(w * 0.06f, h * 0.68f),
            size = Size(w * 0.88f, h * 0.22f)
        )
        if (isFormula1) {
            // Open-wheel 2026 Formula 1 silhouette
            val floor = Path().apply {
                moveTo(w * 0.08f, h * 0.66f)
                lineTo(w * 0.92f, h * 0.66f)
                lineTo(w * 0.94f, h * 0.59f)
                lineTo(w * 0.06f, h * 0.59f)
                close()
            }
            drawPath(floor, Color(0xFF141824))
            val body = Path().apply {
                moveTo(w * 0.14f, h * 0.62f)
                lineTo(w * 0.16f, h * 0.44f)
                lineTo(w * 0.34f, h * 0.34f)
                lineTo(w * 0.44f, h * 0.30f)
                lineTo(w * 0.52f, h * 0.46f)
                lineTo(w * 0.72f, h * 0.50f)
                lineTo(w * 0.94f, h * 0.56f)
                lineTo(w * 0.94f, h * 0.63f)
                close()
            }
            drawPath(body, paintColor)
            drawPath(body, Color.White.copy(alpha = 0.45f), style = Stroke(1.3.dp.toPx()))
            // Halo arch
            drawArc(
                color = Color(0xFF1B2230),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.42f, h * 0.31f),
                size = Size(w * 0.20f, h * 0.24f),
                style = Stroke(2.2.dp.toPx())
            )
            // Accent stripe along engine cover & nose
            drawRect(
                color = accentColor,
                topLeft = Offset(w * 0.20f, h * 0.48f),
                size = Size(w * 0.58f, h * 0.06f)
            )
            // Rear DRS wing & front wing
            drawRect(
                color = Color(0xFF141824),
                topLeft = Offset(w * 0.04f, h * 0.24f),
                size = Size(w * 0.12f, h * 0.08f)
            )
            drawRect(
                color = accentColor,
                topLeft = Offset(w * 0.85f, h * 0.58f),
                size = Size(w * 0.11f, h * 0.05f)
            )
            // Open wheels with red F1 sidewall ring
            for (cx in listOf(w * 0.23f, w * 0.77f)) {
                drawCircle(Color(0xFF12161F), radius = h * 0.16f, center = Offset(cx, h * 0.67f))
                drawCircle(Color(0xFFE51E2B), radius = h * 0.115f, center = Offset(cx, h * 0.67f), style = Stroke(1.8.dp.toPx()))
                drawCircle(Color(0xFF2B313E), radius = h * 0.08f, center = Offset(cx, h * 0.67f))
            }
            return@Canvas
        }
        // Car silhouette
        val body = Path().apply {
            if (isPrototype) {
                moveTo(w * 0.06f, h * 0.66f)
                lineTo(w * 0.14f, h * 0.44f)
                lineTo(w * 0.36f, h * 0.38f)
                lineTo(w * 0.56f, h * 0.26f)
                lineTo(w * 0.78f, h * 0.38f)
                lineTo(w * 0.94f, h * 0.46f)
                lineTo(w * 0.94f, h * 0.66f)
                close()
            } else if (isBoxyGto) {
                moveTo(w * 0.08f, h * 0.66f)
                lineTo(w * 0.10f, h * 0.40f)
                lineTo(w * 0.30f, h * 0.38f)
                lineTo(w * 0.40f, h * 0.20f)
                lineTo(w * 0.70f, h * 0.20f)
                lineTo(w * 0.80f, h * 0.38f)
                lineTo(w * 0.92f, h * 0.42f)
                lineTo(w * 0.92f, h * 0.66f)
                close()
            } else {
                moveTo(w * 0.06f, h * 0.66f)
                lineTo(w * 0.12f, h * 0.42f)
                lineTo(w * 0.32f, h * 0.38f)
                lineTo(w * 0.48f, h * 0.22f)
                lineTo(w * 0.74f, h * 0.26f)
                lineTo(w * 0.92f, h * 0.44f)
                lineTo(w * 0.94f, h * 0.66f)
                close()
            }
        }
        drawPath(body, paintColor)
        drawPath(body, Color.White.copy(alpha = 0.45f), style = Stroke(1.5.dp.toPx()))
        // Racing accent stripe
        drawRect(
            color = accentColor,
            topLeft = Offset(w * 0.16f, h * 0.50f),
            size = Size(w * 0.68f, h * 0.08f)
        )
        // Rear wing
        drawRect(
            color = Color(0xFF141824),
            topLeft = Offset(w * 0.05f, h * 0.22f),
            size = Size(w * 0.12f, h * 0.07f)
        )
        // Wheels
        drawCircle(Color(0xFF141824), radius = h * 0.15f, center = Offset(w * 0.28f, h * 0.68f))
        drawCircle(Color(0xFFDDE6F5), radius = h * 0.08f, center = Offset(w * 0.28f, h * 0.68f))
        drawCircle(Color(0xFF141824), radius = h * 0.15f, center = Offset(w * 0.74f, h * 0.68f))
        drawCircle(Color(0xFFDDE6F5), radius = h * 0.08f, center = Offset(w * 0.74f, h * 0.68f))
        // Headlight glow
        drawCircle(Color(0xFFFFFFB0), radius = h * 0.045f, center = Offset(w * 0.89f, h * 0.49f))
    }
}
