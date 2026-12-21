package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.CustomCarStore
import com.example.model.CarCatalog
import com.example.model.CarModelId
import com.example.model.PlayerProfile
import com.example.ui.components.ArcadeButton
import com.example.ui.components.ArcadeHeaderBar
import com.example.ui.components.CarTurntableGLView
import com.example.ui.components.MiniCarBadge
import com.example.ui.components.StatBarRow
import com.example.ui.theme.ArcadePurple
import com.example.ui.theme.ArcadePurpleLight
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDark
import com.example.ui.theme.ElectricBlueLight
import com.example.ui.theme.Exo2Family
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldDark
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreen
import com.example.ui.theme.VictoryGreenDark
import com.example.ui.theme.VictoryGreenLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

@Composable
fun GarageScreen(
    profile: PlayerProfile,
    onBack: () -> Unit,
    onBuyCar: (CarModelId) -> Boolean,
    onSelectCar: (CarModelId) -> Unit,
    onModifyCar: (CarModelId) -> Unit,
    onAddCoinsClick: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customCar by CustomCarStore.state.collectAsState()

    val cars = CarCatalog.allCars
    var currentIndex by remember {
        mutableIntStateOf(cars.indexOfFirst { it.id == profile.selectedCar }.coerceAtLeast(0))
    }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isImportingGlb by remember { mutableStateOf(false) }

    val glbPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImportingGlb = true
        statusBanner = "Loading 3D model…"
        scope.launch {
            val fileName = withContext(Dispatchers.IO) { resolveDisplayName(context, uri) }
            val result = withContext(Dispatchers.IO) {
                CustomCarStore.loadFromUri(context, uri, fileName)
            }
            isImportingGlb = false
            result.onSuccess { loaded ->
                val customIdx = cars.indexOfFirst { it.id == CarModelId.CUSTOM_GLB }
                if (customIdx >= 0) currentIndex = customIdx
                onSelectCar(CarModelId.CUSTOM_GLB)
                val triText = NumberFormat.getNumberInstance(Locale.US).format(loaded.triangleCount)
                statusBanner = "Loaded ${loaded.fileName} ($triText tris)!"
            }.onFailure { err ->
                statusBanner = err.message ?: "Failed to load .GLB file"
            }
        }
    }

    val car = cars[currentIndex]
    val custom = profile.customizationFor(car.id)
    val isOwned = car.id in profile.ownedCars
    val isEquipped = profile.selectedCar == car.id
    val priceFormatted = remember(car.price) {
        NumberFormat.getNumberInstance(Locale.US).format(car.price)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // High-tech blue neon garage backdrop with glowing turntable ring
        Image(
            painter = painterResource(id = R.drawable.img_garage_bg),
            contentDescription = "Neon racing garage background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x5504102C), Color(0x1004102C), Color(0xAA04102C))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            ArcadeHeaderBar(
                title = "GARAGE",
                coins = profile.coins,
                isHomeIcon = true,
                onBackClick = onBack,
                onAddCoinsClick = onAddCoinsClick,
                trailingAction = {
                    ArcadeButton(
                        text = if (isImportingGlb) "LOADING…" else "IMPORT 3D",
                        icon = Icons.Rounded.FolderOpen,
                        enabled = !isImportingGlb,
                        onClick = { glbPickerLauncher.launch(arrayOf("*/*")) },
                        topColor = ArcadePurpleLight,
                        midColor = ArcadePurple,
                        bottomColor = Color(0xFF3E0B8A),
                        contentColor = PureWhite,
                        fontSize = 12.sp,
                        height = 48.dp,
                        modifier = Modifier.width(154.dp),
                        testTag = "garage_top_import_3d_button"
                    )
                }
            )

            // Center stage: 3D car turntable left/center + Stats & Actions right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Interactive 3D OpenGL turntable showcase
                Box(
                    modifier = Modifier
                        .weight(1.45f)
                        .fillMaxHeight()
                ) {
                    CarTurntableGLView(
                        carId = car.id,
                        customization = custom,
                        customModelVersion = customCar?.version ?: 0L,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Car Title & Class badge floating top-left of turntable
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 6.dp, top = 2.dp)
                            .background(Color(0xCC061638), RoundedCornerShape(10.dp))
                            .border(1.5.dp, if (car.isOpponentOnly) DangerRed else NitroCyan, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (car.id == CarModelId.CUSTOM_GLB && customCar != null) "CUSTOM .GLB LOADED" else car.classLabel,
                            color = if (car.isOpponentOnly) Color(0xFFFF7A7A) else if (car.isFreeStarter) VictoryGreenLight else RaceGoldLight,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (car.id == CarModelId.CUSTOM_GLB && customCar != null) customCar!!.fileName else car.displayName,
                            color = PureWhite,
                            fontFamily = RussoOneFamily,
                            fontSize = 16.sp,
                            fontStyle = FontStyle.Italic,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "DRAG TO ROTATE 3D",
                        color = Color(0xCCBFD8FF),
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                            .background(Color(0x9904112B), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Right stats panel matching mockup (scrollable for shorter landscape phones)
                Column(
                    modifier = Modifier
                        .width(248.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xD907173B))
                        .border(1.8.dp, Color(0xFF2B7BFF), RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatBarRow(label = "SPEED", value = car.speedStat, accentColor = NitroCyan)
                    StatBarRow(label = "HANDLING", value = car.handlingStat, accentColor = VictoryGreenLight)
                    StatBarRow(label = "BRAKING", value = car.brakingStat, accentColor = RaceGoldLight)
                    StatBarRow(label = "NITRO", value = car.nitroStat, accentColor = Color(0xFF66B2FF))

                    Text(
                        text = car.description,
                        color = Color(0xFFC5DCFF),
                        fontFamily = Exo2Family,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    statusBanner?.let { msg ->
                        Text(
                            text = msg,
                            color = RaceGoldLight,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Instant zero-permission .GLB / .OBJ 3D car loader
                    ArcadeButton(
                        text = if (isImportingGlb) "LOADING GLB…" else "CHOOSE GLB FILE",
                        subText = if (customCar != null) "ACTIVE: ${customCar!!.fileName}" else "LOAD YOUR OWN 3D CAR",
                        icon = Icons.Rounded.FolderOpen,
                        enabled = !isImportingGlb,
                        onClick = {
                            glbPickerLauncher.launch(arrayOf("*/*"))
                        },
                        topColor = ArcadePurpleLight,
                        midColor = ArcadePurple,
                        bottomColor = Color(0xFF3E0B8A),
                        contentColor = PureWhite,
                        fontSize = 13.sp,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "garage_choose_glb_button"
                    )

                    when {
                        car.isOpponentOnly -> {
                            ArcadeButton(
                                text = "OPPONENT CAR",
                                icon = Icons.Rounded.Lock,
                                onClick = { statusBanner = "Driven by your race rival!" },
                                topColor = DangerRed,
                                midColor = Color(0xFFB51622),
                                bottomColor = Color(0xFF750B14),
                                contentColor = PureWhite,
                                fontSize = 14.sp,
                                height = 48.dp,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "garage_opponent_badge"
                            )
                        }
                        !isOwned -> {
                            val canAfford = profile.coins >= car.price
                            ArcadeButton(
                                text = "BUY $priceFormatted",
                                subText = if (canAfford) "TAP TO UNLOCK" else "WIN RACES FOR COINS",
                                icon = Icons.Rounded.ShoppingCart,
                                onClick = {
                                    if (onBuyCar(car.id)) {
                                        statusBanner = "Unlocked ${car.shortName}!"
                                    } else {
                                        statusBanner = "Need ${NumberFormat.getNumberInstance(Locale.US).format(car.price - profile.coins)} more coins!"
                                    }
                                },
                                topColor = if (canAfford) VictoryGreenLight else Color(0xFF64748B),
                                midColor = if (canAfford) VictoryGreen else Color(0xFF475569),
                                bottomColor = if (canAfford) VictoryGreenDark else Color(0xFF334155),
                                contentColor = PureWhite,
                                fontSize = 16.sp,
                                height = 52.dp,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "garage_buy_button"
                            )
                        }
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArcadeButton(
                                    text = if (isEquipped) "EQUIPPED" else "SELECT",
                                    icon = if (isEquipped) Icons.Rounded.CheckCircle else null,
                                    onClick = {
                                        onSelectCar(car.id)
                                        statusBanner = "${car.shortName} ready!"
                                    },
                                    topColor = if (isEquipped) ElectricBlueLight else RaceGoldLight,
                                    midColor = if (isEquipped) ElectricBlue else RaceGold,
                                    bottomColor = if (isEquipped) ElectricBlueDark else RaceGoldDark,
                                    contentColor = if (isEquipped) PureWhite else DarkInk,
                                    fontSize = 13.sp,
                                    height = 48.dp,
                                    modifier = Modifier.weight(1f),
                                    testTag = "garage_select_button"
                                )
                                ArcadeButton(
                                    text = "MODIFY",
                                    icon = Icons.Rounded.Build,
                                    onClick = { onModifyCar(car.id) },
                                    topColor = VictoryGreenLight,
                                    midColor = VictoryGreen,
                                    bottomColor = VictoryGreenDark,
                                    contentColor = PureWhite,
                                    fontSize = 13.sp,
                                    height = 48.dp,
                                    modifier = Modifier.weight(1f),
                                    testTag = "garage_modify_button"
                                )
                            }
                        }
                    }
                }
            }

            // Bottom 3-car carousel matching the mockup garage selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC0A1E47))
                        .border(1.5.dp, Color(0xFF3E8BFF), RoundedCornerShape(10.dp))
                        .clickable {
                            currentIndex = (currentIndex - 1 + cars.size) % cars.size
                            statusBanner = null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous car",
                        tint = PureWhite,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    cars.forEachIndexed { idx, item ->
                        val selectedCard = idx == currentIndex
                        val itemCustom = profile.customizationFor(item.id)
                        val unlocked = item.id in profile.ownedCars
                        val borderColor = when {
                            selectedCard -> RaceGoldLight
                            item.isOpponentOnly -> DangerRed.copy(alpha = 0.7f)
                            else -> Color(0xFF3E8BFF).copy(alpha = 0.65f)
                        }
                        Box(
                            modifier = Modifier
                                .testTag("car_card_${item.id.key}")
                                .width(156.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selectedCard) Color(0xEE102E6E) else Color(0xCC071636)
                                )
                                .border(if (selectedCard) 2.5.dp else 1.5.dp, borderColor, RoundedCornerShape(10.dp))
                                .clickable {
                                    currentIndex = idx
                                    statusBanner = null
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MiniCarBadge(
                                    paintHex = itemCustom.paintHex,
                                    accentHex = itemCustom.accentHex,
                                    isPrototype = item.id == CarModelId.AUDI_R8C,
                                    isBoxyGto = item.id == CarModelId.AUDI_90_QUATTRO,
                                    isFormula1 = item.id == CarModelId.FERRARI_SF26,
                                    modifier = Modifier.width(66.dp).height(46.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = if (item.id == CarModelId.CUSTOM_GLB && customCar != null) {
                                            customCar!!.fileName
                                        } else {
                                            item.shortName
                                        },
                                        color = PureWhite,
                                        fontFamily = RussoOneFamily,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            item.isOpponentOnly -> "RIVAL AI"
                                            item.id == CarModelId.CUSTOM_GLB && customCar == null -> "IMPORT .GLB"
                                            unlocked -> if (profile.selectedCar == item.id) "EQUIPPED" else "OWNED"
                                            else -> "${item.price / 1000}K COINS"
                                        },
                                        color = when {
                                            item.isOpponentOnly -> Color(0xFFFF7A7A)
                                            item.id == CarModelId.CUSTOM_GLB && customCar == null -> ArcadePurpleLight
                                            unlocked -> VictoryGreenLight
                                            else -> RaceGoldLight
                                        },
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC0A1E47))
                        .border(1.5.dp, Color(0xFF3E8BFF), RoundedCornerShape(10.dp))
                        .clickable {
                            currentIndex = (currentIndex + 1) % cars.size
                            statusBanner = null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next car",
                        tint = PureWhite,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}
