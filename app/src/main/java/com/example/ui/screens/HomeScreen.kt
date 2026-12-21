package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Garage
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CarCatalog
import com.example.model.PlayerProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.RaceLegendsLogo
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DangerRedLight
import com.example.ui.theme.DarkInk
import com.example.ui.theme.Exo2Family
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldDark
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily

@Composable
fun HomeScreen(
    profile: PlayerProfile,
    onPlayClick: () -> Unit,
    onGarageClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onExitClick: () -> Unit,
    onAddCoinsClick: () -> Unit
) {
    val activeCar = CarCatalog.get(profile.selectedCar)
    val carColor = Color(profile.customizationFor(profile.selectedCar).paintHex)

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_home_bg),
            contentDescription = "Race Legends coastal highway background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Refined cinematic vignette keeping the artwork luminous on left and framing menu on right
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0x33040B1A),
                            Color(0x16040B1A),
                            Color(0xB8050C1B)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            // Top bar: Sleek dark-glass telemetry active car badge + Coin Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xC9081020))
                        .border(1.dp, NitroCyan.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(carColor)
                            .border(1.dp, PureWhite.copy(alpha = 0.7f), CircleShape)
                    )
                    Column {
                        Text(
                            text = activeCar.displayName.uppercase(),
                            color = PureWhite,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = "${activeCar.classLabel}  •  ${profile.settings.selectedTrack.title.uppercase()}",
                            color = NitroCyan,
                            fontFamily = Exo2Family,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                CoinPill(
                    coins = profile.coins,
                    onAddClick = onAddCoinsClick
                )
            }

            // Main content row: Official logo left, sleek AAA motorsport menu right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.Top
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    RaceLegendsLogo(
                        badgeSize = 152.dp,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }

                // Cohesive obsidian-carbon action stack with prominent gold PLAY hero button
                Column(
                    modifier = Modifier
                        .width(248.dp)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    // Hero primary CTA: PLAY
                    val playShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .testTag("home_play_button")
                            .shadow(14.dp, playShape, spotColor = RaceGoldLight)
                            .clip(playShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(RaceGoldLight, RaceGold, RaceGoldDark)
                                )
                            )
                            .border(1.5.dp, Color(0xFFFFF2B0), playShape)
                            .clickable(onClick = onPlayClick)
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x2E000000)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = DarkInk,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "PLAY",
                                        color = DarkInk,
                                        fontFamily = RussoOneFamily,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 23.sp,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = "PVP • ROOMS • SOLO",
                                        color = Color(0xFF422C00),
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = DarkInk,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Cohesive obsidian glass secondary actions
                    ObsidianMenuButton(
                        title = "GARAGE",
                        subtitle = "${profile.ownedCars.size} Cars • Import 3D",
                        accent = NitroCyan,
                        icon = Icons.Rounded.Garage,
                        onClick = onGarageClick,
                        testTag = "home_garage_button"
                    )
                    ObsidianMenuButton(
                        title = "SETTINGS",
                        subtitle = "Controls • Audio • Cam",
                        accent = Color(0xFFB388FF),
                        icon = Icons.Rounded.Settings,
                        onClick = onSettingsClick,
                        testTag = "home_settings_button"
                    )
                    ObsidianMenuButton(
                        title = "EXIT",
                        subtitle = "Close game",
                        accent = DangerRedLight,
                        icon = Icons.AutoMirrored.Rounded.ExitToApp,
                        onClick = onExitClick,
                        testTag = "home_exit_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun ObsidianMenuButton(
    title: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag(testTag)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xDD0C1529),
                        Color(0xCC070E1C)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.48f), shape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(4.dp)
                .background(accent)
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = title,
                        color = PureWhite,
                        fontFamily = RussoOneFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 15.sp,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = subtitle,
                        color = Color(0xFF93ACCF),
                        fontFamily = Exo2Family,
                        fontSize = 9.sp
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = accent.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
