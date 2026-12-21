package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CameraMode
import com.example.model.ControlScheme
import com.example.model.GameSettings
import com.example.model.TrackId
import com.example.ui.components.ArcadeButton
import com.example.ui.components.ArcadeHeaderBar
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDark
import com.example.ui.theme.DangerRedLight
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreenLight

@Composable
fun SettingsScreen(
    settings: GameSettings,
    accountName: String,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onResetProgress: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_mode_bg),
            contentDescription = "Settings background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            ArcadeHeaderBar(
                title = "SETTINGS",
                coins = null,
                onBackClick = onBack
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left column: Audio & Steering
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xD9061638))
                        .border(1.8.dp, ElectricBlue, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SOUND EFFECTS", color = PureWhite, fontFamily = RussoOneFamily, fontSize = 15.sp)
                        Switch(
                            checked = settings.soundEnabled,
                            onCheckedChange = { onUpdateSettings { s -> s.copy(soundEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = VictoryGreenLight)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ENGINE AUDIO", color = PureWhite, fontFamily = RussoOneFamily, fontSize = 15.sp)
                        Switch(
                            checked = settings.engineAudioEnabled,
                            onCheckedChange = { onUpdateSettings { s -> s.copy(engineAudioEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = VictoryGreenLight)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("CONTROLS", color = NitroCyan, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ControlScheme.entries.forEach { scheme ->
                                val sel = settings.controlScheme == scheme
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) ElectricBlue else Color(0xFF0A1D47))
                                        .border(if (sel) 2.dp else 1.dp, if (sel) RaceGoldLight else Color(0x554D94FF), RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings { s -> s.copy(controlScheme = scheme) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(scheme.label.uppercase(), color = PureWhite, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SIGNED IN AS",
                                color = NitroCyan,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                            Text(
                                text = accountName,
                                color = PureWhite,
                                fontFamily = RussoOneFamily,
                                fontSize = 14.sp
                            )
                        }
                        ArcadeButton(
                            text = "SIGN OUT",
                            onClick = onSignOut,
                            topColor = DangerRedLight,
                            midColor = DangerRed,
                            bottomColor = DangerRedDark,
                            contentColor = PureWhite,
                            fontSize = 12.sp,
                            height = 48.dp,
                            modifier = Modifier.width(126.dp),
                            testTag = "settings_sign_out_button"
                        )
                    }
                }

                // Right column: Laps, Camera, Track & Reset
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xD9061638))
                        .border(1.8.dp, ElectricBlue, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("RACE LAPS", color = NitroCyan, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3).forEach { lap ->
                                val sel = settings.lapCount == lap
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) ElectricBlue else Color(0xFF0A1D47))
                                        .border(if (sel) 2.dp else 1.dp, if (sel) RaceGoldLight else Color(0x554D94FF), RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings { s -> s.copy(lapCount = lap) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("$lap LAP${if (lap > 1) "S" else ""}", color = PureWhite, fontFamily = RussoOneFamily, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("DEFAULT CAMERA", color = NitroCyan, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CameraMode.entries.forEach { cam ->
                                val sel = settings.cameraMode == cam
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) ElectricBlue else Color(0xFF0A1D47))
                                        .border(if (sel) 2.dp else 1.dp, if (sel) RaceGoldLight else Color(0x554D94FF), RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings { s -> s.copy(cameraMode = cam) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(cam.label.uppercase(), color = PureWhite, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    ArcadeButton(
                        text = "RESET PROGRESS",
                        onClick = onResetProgress,
                        topColor = DangerRedLight,
                        midColor = DangerRed,
                        bottomColor = DangerRedDark,
                        contentColor = PureWhite,
                        fontSize = 14.sp,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
