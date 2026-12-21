package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.CustomCarStore
import com.example.engine.ShowcaseFocus
import com.example.model.CarCatalog
import com.example.model.CarCustomization
import com.example.model.CarModelId
import com.example.model.NeonColor
import com.example.model.PaintPalette
import com.example.model.PlayerProfile
import com.example.model.SpoilerStyle
import com.example.model.WheelStyle
import com.example.ui.components.ArcadeButton
import com.example.ui.components.ArcadeHeaderBar
import com.example.ui.components.CarTurntableGLView
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldDark
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily

private enum class ModifyTab(val label: String, val icon: ImageVector, val focus: ShowcaseFocus) {
    COLOR("COLOR", Icons.Rounded.Palette, ShowcaseFocus.DEFAULT),
    WHEELS("WHEELS", Icons.Rounded.Settings, ShowcaseFocus.WHEELS),
    SPOILER("SPOILER", Icons.Rounded.Air, ShowcaseFocus.SPOILER),
    NEON("NEON", Icons.Rounded.Bolt, ShowcaseFocus.NEON),
    PLATE("PLATE", Icons.Rounded.ConfirmationNumber, ShowcaseFocus.PLATE)
}

@Composable
fun ModifyCarScreen(
    carId: CarModelId,
    profile: PlayerProfile,
    onApply: (CarCustomization) -> Unit,
    onBack: () -> Unit,
    onAddCoinsClick: () -> Unit
) {
    BackHandler(onBack = onBack)

    var draft by remember(carId) { mutableStateOf(profile.customizationFor(carId)) }
    var activeTab by remember { mutableStateOf(ModifyTab.COLOR) }
    val carSpec = CarCatalog.get(carId)
    val customCar by CustomCarStore.state.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_garage_bg),
            contentDescription = "Modify car garage backdrop",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x3804102C))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            ArcadeHeaderBar(
                title = "MODIFY ${carSpec.shortName}",
                coins = profile.coins,
                isHomeIcon = false,
                onBackClick = onBack,
                onAddCoinsClick = onAddCoinsClick
            )

            // Live 3D preview centered over turntable pedestal
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                CarTurntableGLView(
                    carId = carId,
                    customization = draft,
                    focus = activeTab.focus,
                    customModelVersion = customCar?.version ?: 0L,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Active tuning option strip right above the 5 icon tabs
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                when (activeTab) {
                    ModifyTab.COLOR -> {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xCC061638))
                                .border(1.5.dp, Color(0xFF3E8BFF), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PaintPalette.swatches.forEach { swatch ->
                                val selected = draft.paintHex == swatch.hex
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(swatch.hex))
                                        .border(if (selected) 3.dp else 1.5.dp, if (selected) RaceGoldLight else Color.White.copy(alpha = 0.6f), CircleShape)
                                        .clickable {
                                            draft = draft.copy(paintHex = swatch.hex, accentHex = swatch.accentHex)
                                        }
                                )
                            }
                        }
                    }

                    ModifyTab.WHEELS -> {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xCC061638))
                                .border(1.5.dp, Color(0xFF3E8BFF), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WheelStyle.entries.forEach { wheel ->
                                OptionChip(
                                    label = wheel.label,
                                    selected = draft.wheelStyle == wheel,
                                    onClick = { draft = draft.copy(wheelStyle = wheel) }
                                )
                            }
                        }
                    }

                    ModifyTab.SPOILER -> {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xCC061638))
                                .border(1.5.dp, Color(0xFF3E8BFF), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpoilerStyle.entries.forEach { sp ->
                                OptionChip(
                                    label = sp.label,
                                    selected = draft.spoilerStyle == sp,
                                    onClick = { draft = draft.copy(spoilerStyle = sp) }
                                )
                            }
                        }
                    }

                    ModifyTab.NEON -> {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xCC061638))
                                .border(1.5.dp, Color(0xFF3E8BFF), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NeonColor.entries.forEach { n ->
                                val selected = draft.neonColor == n
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Color(0xFF15408F) else Color(0xAA08173A))
                                        .border(if (selected) 2.dp else 1.dp, if (selected) RaceGoldLight else Color(0x554D94FF), RoundedCornerShape(10.dp))
                                        .clickable { draft = draft.copy(neonColor = n) }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(if (n == NeonColor.OFF) Color(0xFF334155) else Color(n.hex))
                                            .border(1.dp, Color.White, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = n.label.uppercase(),
                                        color = PureWhite,
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    ModifyTab.PLATE -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xEE061638))
                                .border(1.5.dp, NitroCyan, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CUSTOM PLATE:",
                                color = NitroCyan,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedTextField(
                                value = draft.plateText,
                                onValueChange = { raw ->
                                    val clean = raw.uppercase().filter { it.isLetterOrDigit() || it == '-' || it == ' ' }.take(8)
                                    draft = draft.copy(plateText = clean)
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .width(160.dp)
                                    .testTag("plate_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = PureWhite,
                                    unfocusedTextColor = PureWhite,
                                    focusedBorderColor = RaceGoldLight,
                                    unfocusedBorderColor = ElectricBlue,
                                    cursorColor = RaceGoldLight
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom 5 category tabs + yellow APPLY button matching mockup top-right panel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xDD07173B))
                        .border(1.8.dp, Color(0xFF2D7FFF), RoundedCornerShape(14.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModifyTab.entries.forEach { tab ->
                        val isSel = activeTab == tab
                        Column(
                            modifier = Modifier
                                .testTag("modify_tab_${tab.name.lowercase()}")
                                .width(76.dp)
                                .height(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSel) Brush.verticalGradient(listOf(Color(0xFF256BFF), Color(0xFF0A3288)))
                                    else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                )
                                .border(
                                    width = if (isSel) 1.5.dp else 0.dp,
                                    color = if (isSel) NitroCyan else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { activeTab = tab },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (isSel) RaceGoldLight else Color(0xFFD5E6FF),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = tab.label,
                                color = PureWhite,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                ArcadeButton(
                    text = "APPLY",
                    onClick = { onApply(draft) },
                    topColor = RaceGoldLight,
                    midColor = RaceGold,
                    bottomColor = RaceGoldDark,
                    contentColor = DarkInk,
                    fontSize = 19.sp,
                    height = 54.dp,
                    modifier = Modifier.width(142.dp),
                    testTag = "modify_apply_button"
                )
            }
        }
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF15408F) else Color(0xAA08173A))
            .border(if (selected) 2.dp else 1.dp, if (selected) RaceGoldLight else Color(0x554D94FF), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            color = if (selected) RaceGoldLight else PureWhite,
            fontFamily = RussoOneFamily,
            fontSize = 12.sp
        )
    }
}
