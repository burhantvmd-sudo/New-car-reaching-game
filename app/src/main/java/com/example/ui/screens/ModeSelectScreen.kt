package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.TrackId
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.Exo2Family
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreenLight

@Composable
fun ModeSelectScreen(
    selectedTrack: TrackId,
    onTrackSelect: (TrackId) -> Unit,
    onOfflinePlay: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onLocalMatch: () -> Unit,
    onTimeTrial: () -> Unit,
    onDriftMode: () -> Unit,
    onFreeDrive: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF050A14))) {
        Image(
            painter = painterResource(id = R.drawable.img_mode_bg),
            contentDescription = "Select game mode background",
            contentScale = ContentScale.Crop,
            alpha = 0.28f,
            modifier = Modifier.fillMaxSize()
        )
        // Sleek obsidian-carbon vignette & diagonal telemetry lines
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xE8040914),
                            Color(0xCF071022),
                            Color(0xF5030710)
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 52.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = Color(0x0A6BA8FF),
                    start = Offset(x, size.height),
                    end = Offset(x + size.height * 0.6f, 0f),
                    strokeWidth = 1f
                )
                x += step
            }
            // Subtle top cyan accent edge
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, NitroCyan.copy(alpha = 0.55f), RaceGoldLight.copy(alpha = 0.35f), Color.Transparent)
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 2.dp.toPx()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar: Back button + Title + Circuit Selector Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xB80E182B))
                            .border(1.dp, Color(0x448AB4FF), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(48.dp).testTag("mode_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "RACE MODES",
                            color = PureWhite,
                            fontFamily = RussoOneFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = 22.sp,
                            letterSpacing = 1.2.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(NitroCyan)
                            )
                            Text(
                                text = "CHOOSE YOUR CIRCUIT & EVENT",
                                color = Color(0xFF93B3E3),
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                letterSpacing = 1.1.sp
                            )
                        }
                    }
                }

                // Refined dark-glass track selector strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xC2091224))
                        .border(1.dp, Color(0x3376A4EE), RoundedCornerShape(14.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    TrackId.entries.forEach { track ->
                        val selected = track == selectedTrack
                        val dotColor = when {
                            track.isNight -> Color(0xFF9C7CFF)
                            track.isSunset -> Color(0xFFFF9838)
                            else -> Color(0xFF38D4FF)
                        }
                        val goldSec = (track.goldTimeMs / 1000L).toInt()
                        val goldLabel = "${goldSec / 60}:${(goldSec % 60).toString().padStart(2, '0')}"

                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) Brush.horizontalGradient(
                                        listOf(Color(0xFF14356B), Color(0xFF0E254D))
                                    ) else Brush.horizontalGradient(
                                        listOf(Color.Transparent, Color.Transparent)
                                    )
                                )
                                .border(
                                    width = if (selected) 1.2.dp else 0.dp,
                                    color = if (selected) NitroCyan.copy(alpha = 0.85f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onTrackSelect(track) }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) dotColor else dotColor.copy(alpha = 0.45f))
                                )
                                Column {
                                    Text(
                                        text = track.title.uppercase(),
                                        color = if (selected) PureWhite else Color(0xFF8AA4CC),
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "GOLD $goldLabel",
                                        color = if (selected) RaceGoldLight else Color(0xFF5D769E),
                                        fontFamily = Exo2Family,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 8.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Main content area: Split cleanly into MULTIPLAYER PVP (top) + SOLO & SKILL (bottom)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Section 1: Multiplayer PVP
                Column(
                    modifier = Modifier.weight(1.08f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SectionLabelRow(
                        title = "MULTIPLAYER PVP",
                        badgeText = "LIVE • ZERO AI",
                        accent = NitroCyan
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Featured wide Online Match hero card
                        HeroOnlineCard(
                            title = "ONLINE MATCH",
                            subtitle = "Instant real-player showdown on ${selectedTrack.title}",
                            ctaText = "FIND MATCH",
                            accent = NitroCyan,
                            icon = Icons.Rounded.Public,
                            onClick = onLocalMatch,
                            testTag = "mode_local_card",
                            modifier = Modifier
                                .weight(1.45f)
                                .fillMaxHeight()
                        )
                        // Create Room sleek card
                        CompactAccentCard(
                            title = "CREATE ROOM",
                            subtitle = "Private 6-digit code",
                            tagText = "HOST",
                            accent = VictoryGreenLight,
                            icon = Icons.Rounded.GroupAdd,
                            onClick = onCreateRoom,
                            testTag = "mode_create_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        // Join Room sleek card
                        CompactAccentCard(
                            title = "JOIN ROOM",
                            subtitle = "Enter friend's code",
                            tagText = "JOIN",
                            accent = Color(0xFFB388FF),
                            icon = Icons.AutoMirrored.Rounded.Login,
                            onClick = onJoinRoom,
                            testTag = "mode_join_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }

                // Section 2: Solo & Practice Events
                Column(
                    modifier = Modifier.weight(0.92f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SectionLabelRow(
                        title = "SOLO & SKILL",
                        badgeText = "OFFLINE READY",
                        accent = RaceGoldLight
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompactAccentCard(
                            title = "OFFLINE AI",
                            subtitle = "Duel rival racer",
                            tagText = "RACE",
                            accent = Color(0xFF42A5F5),
                            icon = Icons.Rounded.DirectionsCar,
                            onClick = onOfflinePlay,
                            testTag = "mode_offline_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        CompactAccentCard(
                            title = "TIME TRIAL",
                            subtitle = "Beat gold target",
                            tagText = "LAP",
                            accent = RaceGoldLight,
                            icon = Icons.Rounded.Timer,
                            onClick = onTimeTrial,
                            testTag = "mode_time_trial_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        CompactAccentCard(
                            title = "DRIFT ZONE",
                            subtitle = "Chain slip combos",
                            tagText = "DRIFT",
                            accent = Color(0xFFFF5E8E),
                            icon = Icons.Rounded.Speed,
                            onClick = onDriftMode,
                            testTag = "mode_drift_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        CompactAccentCard(
                            title = "FREE DRIVE",
                            subtitle = "No timer cruise",
                            tagText = "CRUISE",
                            accent = Color(0xFF2CE0D0),
                            icon = Icons.Rounded.Explore,
                            onClick = onFreeDrive,
                            testTag = "mode_free_drive_card",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabelRow(
    title: String,
    badgeText: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = title,
            color = Color(0xFFD8E6FF),
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp
        )
        Text(
            text = badgeText,
            color = accent,
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(accent.copy(alpha = 0.14f))
                .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp, vertical = 1.5.dp)
        )
    }
}

@Composable
private fun HeroOnlineCard(
    title: String,
    subtitle: String,
    ctaText: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .testTag(testTag)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF0E2342),
                        Color(0xFF091426),
                        Color(0xFF060D1A)
                    )
                )
            )
            .border(1.4.dp, accent.copy(alpha = 0.72f), shape)
            .clickable(onClick = onClick)
    ) {
        // Subtle glow orb in top-right corner
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.90f, size.height * 0.15f),
                    radius = size.maxDimension * 0.55f
                )
            )
        }
        // Left vertical accent blade
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(4.dp)
                .background(
                    Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.2f)))
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "LIVE PVP",
                        color = VictoryGreenLight,
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(VictoryGreenLight.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = title,
                    color = PureWhite,
                    fontFamily = RussoOneFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 21.sp,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = subtitle,
                    color = Color(0xFFA9C2E8),
                    fontFamily = Exo2Family,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Sleek cyan pill action button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(accent, Color(0xFF0099DD))))
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = ctaText,
                    color = Color(0xFF021124),
                    fontFamily = RussoOneFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 12.sp
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color(0xFF021124),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactAccentCard(
    title: String,
    subtitle: String,
    tagText: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .testTag(testTag)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF101A2F),
                        Color(0xFF091020)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.42f), shape)
            .clickable(onClick = onClick)
    ) {
        // Subtle top glowing accent strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(
                    Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.15f)))
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(0.9.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = tagText,
                    color = accent,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = PureWhite,
                    fontFamily = RussoOneFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = subtitle,
                        color = Color(0xFF91A9CE),
                        fontFamily = Exo2Family,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
