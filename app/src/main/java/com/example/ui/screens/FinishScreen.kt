package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CarModelId
import com.example.model.PlayerProfile
import com.example.model.RaceResult
import com.example.model.formatRaceTime
import com.example.ui.components.ArcadeButton
import com.example.ui.components.ConfettiOverlay
import com.example.ui.components.GoldenTrophyGraphic
import com.example.ui.components.MiniCarBadge
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDark
import com.example.ui.theme.ElectricBlueLight
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldDark
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreen
import com.example.ui.theme.VictoryGreenDark
import com.example.ui.theme.VictoryGreenLight

@Composable
fun FinishScreen(
    result: RaceResult,
    profile: PlayerProfile,
    onHome: () -> Unit,
    onRetry: () -> Unit,
    onNextRace: () -> Unit
) {
    BackHandler(onBack = onHome)
    val playerCustom = profile.customizationFor(result.playerCarId)
    val opponentCustom = profile.customizationFor(result.opponentCarId)

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_finish_bg),
            contentDescription = "Race finish background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x52051230))
        )
        if (result.playerWon) {
            ConfettiOverlay()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Trophy + Crossed Checkered Flags + FINISH! banner
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    GoldenTrophyGraphic(modifier = Modifier.width(190.dp).height(96.dp))
                    Text(
                        text = if (result.playerWon) "FINISH!" else "2ND PLACE",
                        color = RaceGoldLight,
                        fontFamily = RussoOneFamily,
                        fontSize = 38.sp,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 2.sp,
                        modifier = Modifier
                            .background(Color(0xE0081229), RoundedCornerShape(10.dp))
                            .border(2.dp, RaceGold, RoundedCornerShape(10.dp))
                            .padding(horizontal = 22.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "+${result.coinsEarned} COINS EARNED   •   TOP SPEED ${result.topSpeedReached} KM/H",
                    color = PureWhite,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .background(Color(0xC80B4D1E), RoundedCornerShape(8.dp))
                        .border(1.dp, VictoryGreenLight, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            // Result banner: SOLO summary card for Time Trial / Drift / Free Drive, or YOU vs OPPONENT
            if (result.isSoloMode) {
                Row(
                    modifier = Modifier
                        .width(460.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xEE0B47BF), Color(0xEE072B80))))
                        .border(2.5.dp, Color(0xFF4CC6FF), RoundedCornerShape(18.dp))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MiniCarBadge(
                            paintHex = playerCustom.paintHex,
                            accentHex = playerCustom.accentHex,
                            isPrototype = result.playerCarId == CarModelId.AUDI_R8C,
                            isBoxyGto = result.playerCarId == CarModelId.AUDI_90_QUATTRO,
                            isFormula1 = result.playerCarId == CarModelId.FERRARI_SF26,
                            modifier = Modifier.width(86.dp).height(56.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = result.mode.label,
                                color = RaceGoldLight,
                                fontFamily = RussoOneFamily,
                                fontSize = 18.sp,
                                fontStyle = FontStyle.Italic
                            )
                            Text(
                                text = "TIME ${formatRaceTime(result.playerTimeMs)}",
                                color = PureWhite,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (result.mode == com.example.model.RaceMode.DRIFT_MODE) "DRIFT SCORE" else if (result.opponentTimeMs > 0L) "GOLD TARGET" else "DRIFT PTS",
                            color = Color(0xFFBEE3FF),
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = if (result.mode == com.example.model.RaceMode.DRIFT_MODE) {
                                "${result.driftScore}"
                            } else if (result.opponentTimeMs > 0L) {
                                formatRaceTime(result.opponentTimeMs)
                            } else {
                                "${result.driftScore}"
                            },
                            color = if (result.playerWon) VictoryGreenLight else RaceGoldLight,
                            fontFamily = RussoOneFamily,
                            fontSize = 22.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Player Card (Blue glow)
                    Row(
                        modifier = Modifier
                            .width(248.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xEE0B47BF), Color(0xEE072B80))))
                            .border(2.5.dp, Color(0xFF4CC6FF), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniCarBadge(
                            paintHex = playerCustom.paintHex,
                            accentHex = playerCustom.accentHex,
                            isPrototype = result.playerCarId == CarModelId.AUDI_R8C,
                            isBoxyGto = result.playerCarId == CarModelId.AUDI_90_QUATTRO,
                            isFormula1 = result.playerCarId == CarModelId.FERRARI_SF26,
                            modifier = Modifier.width(78.dp).height(52.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "YOU",
                                color = RaceGoldLight,
                                fontFamily = RussoOneFamily,
                                fontSize = 18.sp,
                                fontStyle = FontStyle.Italic
                            )
                            Text(
                                text = formatRaceTime(result.playerTimeMs),
                                color = PureWhite,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                    }

                    Text(
                        text = "VS",
                        color = PureWhite,
                        fontFamily = RussoOneFamily,
                        fontSize = 28.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    // Opponent Card (Red glow)
                    Row(
                        modifier = Modifier
                            .width(248.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xEE9C121D), Color(0xEED81F2D))))
                            .border(2.5.dp, Color(0xFFFF7A7A), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniCarBadge(
                            paintHex = opponentCustom.paintHex,
                            accentHex = opponentCustom.accentHex,
                            isPrototype = result.opponentCarId == CarModelId.AUDI_R8C,
                            isBoxyGto = result.opponentCarId == CarModelId.AUDI_90_QUATTRO,
                            isFormula1 = result.opponentCarId == CarModelId.FERRARI_SF26,
                            modifier = Modifier.width(78.dp).height(52.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = result.opponentLabel,
                                color = PureWhite,
                                fontFamily = RussoOneFamily,
                                fontSize = 18.sp,
                                fontStyle = FontStyle.Italic
                            )
                            Text(
                                text = formatRaceTime(result.opponentTimeMs),
                                color = PureWhite,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                    }
                }
            }

            // Bottom 3 glossy arcade buttons matching mockup exact order & colors
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArcadeButton(
                    text = "HOME",
                    icon = Icons.Rounded.Home,
                    onClick = onHome,
                    topColor = ElectricBlueLight,
                    midColor = ElectricBlue,
                    bottomColor = ElectricBlueDark,
                    contentColor = PureWhite,
                    fontSize = 18.sp,
                    height = 52.dp,
                    modifier = Modifier.width(168.dp),
                    testTag = "finish_home_button"
                )
                val isOnline = result.mode.isOnline
                ArcadeButton(
                    text = if (isOnline) "LOBBY" else "RETRY",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                    topColor = RaceGoldLight,
                    midColor = RaceGold,
                    bottomColor = RaceGoldDark,
                    contentColor = DarkInk,
                    fontSize = 18.sp,
                    height = 52.dp,
                    modifier = Modifier.width(168.dp),
                    testTag = "finish_retry_button"
                )
                ArcadeButton(
                    text = if (isOnline) "NEW MATCH" else "NEXT RACE",
                    icon = Icons.Rounded.FastForward,
                    onClick = onNextRace,
                    topColor = VictoryGreenLight,
                    midColor = VictoryGreen,
                    bottomColor = VictoryGreenDark,
                    contentColor = PureWhite,
                    fontSize = 17.sp,
                    height = 52.dp,
                    modifier = Modifier.width(196.dp),
                    testTag = "finish_next_button"
                )
            }
        }
    }
}
