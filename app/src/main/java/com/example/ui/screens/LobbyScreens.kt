package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.NetworkPeerState
import com.example.model.OnlineOpponentInfo
import com.example.model.TrackId
import com.example.ui.components.ArcadeButton
import com.example.ui.components.ArcadeHeaderBar
import com.example.ui.theme.ChakraPetchFamily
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
import kotlinx.coroutines.delay

/**
 * Private room host lobby. Waits strictly for a REAL friend to join — no AI start bypass.
 */
@Composable
fun CreateRoomScreen(
    peerState: NetworkPeerState,
    onCreateStart: () -> Unit,
    onLaunchRace: (roomCode: String, trackId: TrackId, lapCount: Int, opponent: OnlineOpponentInfo) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var copiedHint by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { onCreateStart() }
    LaunchedEffect(peerState.isConnected, peerState.errorText) {
        if (peerState.isConnected || peerState.errorText != null) return@LaunchedEffect
        elapsedSec = 0
        while (true) {
            delay(1000)
            elapsedSec += 1
        }
    }
    LaunchedEffect(peerState.isConnected, peerState.opponent) {
        val opp = peerState.opponent
        if (peerState.isConnected && opp != null && peerState.roomCode.isNotBlank()) {
            delay(250)
            onLaunchRace(peerState.roomCode, peerState.trackId, peerState.lapCount, opp)
        }
    }
    LaunchedEffect(copiedHint) {
        if (copiedHint) {
            delay(1800)
            copiedHint = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_mode_bg),
            contentDescription = "Create room background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArcadeHeaderBar(
                title = "CREATE ROOM",
                coins = null,
                onBackClick = onBack
            )

            Spacer(modifier = Modifier.weight(1f))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(420.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE0051335))
                    .border(2.dp, ElectricBlueLight, RoundedCornerShape(20.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = if (peerState.isConnected) VictoryGreenLight else NitroCyan,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = if (peerState.isConnected) {
                        "${peerState.opponent?.displayName ?: "Friend"} Joined!"
                    } else {
                        "Room Created — Real Players Only"
                    },
                    color = if (peerState.isConnected) VictoryGreenLight else PureWhite,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF040D24))
                        .border(2.dp, RaceGold, RoundedCornerShape(14.dp))
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = peerState.roomCode.ifBlank { "------" },
                        color = RaceGoldLight,
                        fontFamily = RussoOneFamily,
                        fontSize = 40.sp,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 6.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (copiedHint) {
                        "Room code copied!"
                    } else {
                        "Share this 6-digit code with your friend — race starts automatically when they join."
                    },
                    color = if (copiedHint) VictoryGreenLight else Color(0xFFC5DCFF),
                    fontFamily = Exo2Family,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                val statusDisplay = peerState.errorText ?: if (peerState.roomCode.isNotBlank() && !peerState.isConnected) {
                    "${peerState.statusText} (${elapsedSec}s)"
                } else {
                    peerState.statusText
                }
                Text(
                    text = statusDisplay,
                    color = if (peerState.errorText != null) Color(0xFFFF7A7A) else NitroCyan,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val hasCode = peerState.roomCode.length == 6
                    if (peerState.errorText != null && !hasCode) {
                        ArcadeButton(
                            text = "RETRY",
                            icon = Icons.Rounded.Refresh,
                            onClick = {
                                elapsedSec = 0
                                onCreateStart()
                            },
                            topColor = VictoryGreenLight,
                            midColor = VictoryGreen,
                            bottomColor = VictoryGreenDark,
                            contentColor = PureWhite,
                            fontSize = 14.sp,
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "create_room_retry_button"
                        )
                    } else {
                        ArcadeButton(
                            text = if (copiedHint) "COPIED" else "COPY CODE",
                            icon = Icons.Rounded.ContentCopy,
                            enabled = hasCode,
                            onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cb?.setPrimaryClip(ClipData.newPlainText("Room Code", peerState.roomCode))
                                copiedHint = true
                            },
                            topColor = ElectricBlueLight,
                            midColor = ElectricBlue,
                            bottomColor = ElectricBlueDark,
                            contentColor = PureWhite,
                            fontSize = 14.sp,
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "create_room_copy_button"
                        )
                        ArcadeButton(
                            text = "SHARE",
                            icon = Icons.Rounded.Share,
                            enabled = hasCode,
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my Race Legends online race! Room Code: ${peerState.roomCode}"
                                    )
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Room Code"))
                            },
                            topColor = RaceGoldLight,
                            midColor = RaceGold,
                            bottomColor = RaceGoldDark,
                            contentColor = DarkInk,
                            fontSize = 14.sp,
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "create_room_share_button"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Private room guest lobby. Strictly connects to real host — NO AI fallback button.
 */
@Composable
fun JoinRoomScreen(
    peerState: NetworkPeerState,
    onJoinSubmit: (String) -> Unit,
    onConnectedRace: (roomCode: String, trackId: TrackId, lapCount: Int, opponent: OnlineOpponentInfo) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var codeInput by remember { mutableStateOf("") }

    LaunchedEffect(peerState.isConnected, peerState.opponent) {
        val opp = peerState.opponent
        if (peerState.isConnected && opp != null && peerState.roomCode.isNotBlank()) {
            delay(250)
            onConnectedRace(peerState.roomCode, peerState.trackId, peerState.lapCount, opp)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_mode_bg),
            contentDescription = "Join room background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArcadeHeaderBar(
                title = "JOIN ROOM",
                coins = null,
                onBackClick = onBack
            )

            Spacer(modifier = Modifier.weight(1f))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(380.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE0051335))
                    .border(2.dp, NitroCyan, RoundedCornerShape(20.dp))
                    .padding(horizontal = 28.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "Enter Friend's Room Code",
                    color = PureWhite,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { raw ->
                        codeInput = raw.filter { it.isDigit() }.take(6)
                    },
                    placeholder = {
                        Text(
                            text = "738521",
                            color = Color(0x66FFFFFF),
                            fontFamily = RussoOneFamily,
                            fontSize = 26.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = PureWhite,
                        fontFamily = RussoOneFamily,
                        fontSize = 28.sp,
                        letterSpacing = 6.sp,
                        textAlign = TextAlign.Center
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RaceGoldLight,
                        unfocusedBorderColor = ElectricBlue,
                        focusedContainerColor = Color(0xFF040D24),
                        unfocusedContainerColor = Color(0xFF040D24),
                        cursorColor = RaceGoldLight
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_room_input")
                )

                val statusMsg = peerState.errorText ?: if (peerState.active) peerState.statusText else "Real players only — works on Wi-Fi or mobile data."
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusMsg,
                    color = if (peerState.errorText != null) Color(0xFFFF7A7A) else NitroCyan,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))
                ArcadeButton(
                    text = if (peerState.isSearching) "JOINING…" else "JOIN ROOM",
                    enabled = codeInput.length == 6 && !peerState.isSearching,
                    onClick = { onJoinSubmit(codeInput) },
                    topColor = RaceGoldLight,
                    midColor = RaceGold,
                    bottomColor = RaceGoldDark,
                    contentColor = DarkInk,
                    fontSize = 18.sp,
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "join_room_submit_button"
                )
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Public online matchmaking lobby. Searches strictly for another REAL player — zero AI fallback.
 */
@Composable
fun LocalMatchScreen(
    peerState: NetworkPeerState,
    onStartSearch: () -> Unit,
    onMatchReady: (roomCode: String, trackId: TrackId, lapCount: Int, isHost: Boolean, opponent: OnlineOpponentInfo) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var searchElapsedSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        onStartSearch()
    }
    LaunchedEffect(peerState.isConnected, peerState.errorText) {
        if (peerState.isConnected || peerState.errorText != null) return@LaunchedEffect
        searchElapsedSec = 0
        while (true) {
            delay(1000)
            searchElapsedSec += 1
        }
    }
    LaunchedEffect(peerState.isConnected, peerState.opponent) {
        val opp = peerState.opponent
        if (peerState.isConnected && opp != null && peerState.roomCode.isNotBlank()) {
            delay(650)
            onMatchReady(peerState.roomCode, peerState.trackId, peerState.lapCount, peerState.isHost, opp)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "radar")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_mode_bg),
            contentDescription = "Online match radar background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArcadeHeaderBar(
                title = "ONLINE MATCH",
                coins = null,
                onBackClick = onBack
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = if (peerState.isConnected) {
                    "Matched with ${peerState.opponent?.displayName ?: "Player"}!"
                } else if (peerState.errorText != null) {
                    "Matchmaking paused"
                } else {
                    "Searching for real player… ${searchElapsedSec}s"
                },
                color = if (peerState.isConnected) VictoryGreenLight else if (peerState.errorText != null) Color(0xFFFF7A7A) else PureWhite,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                fontStyle = FontStyle.Italic
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier.size(146.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxR = size.minDimension * 0.48f
                    drawCircle(
                        color = (if (peerState.isConnected) VictoryGreenLight else NitroCyan).copy(alpha = (1f - pulse) * 0.65f),
                        radius = maxR * (0.45f + pulse * 0.55f),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = ElectricBlueLight.copy(alpha = 0.55f),
                        radius = maxR * 0.62f,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFF1F7EFF), Color(0xFF06256B))),
                        radius = maxR * 0.44f
                    )
                }
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF145CE0))
                        .border(2.5.dp, if (peerState.isConnected) VictoryGreenLight else NitroCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = peerState.errorText ?: if (peerState.isConnected) {
                    "Launching race…"
                } else {
                    "Real players only (No AI bots). Leave open or use Create Room with a friend."
                },
                color = if (peerState.errorText != null) Color(0xFFFF7A7A) else Color(0xFFD0E5FF),
                fontFamily = Exo2Family,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (peerState.errorText != null) {
                    ArcadeButton(
                        text = "RETRY",
                        icon = Icons.Rounded.Refresh,
                        onClick = {
                            searchElapsedSec = 0
                            onStartSearch()
                        },
                        topColor = VictoryGreenLight,
                        midColor = VictoryGreen,
                        bottomColor = VictoryGreenDark,
                        contentColor = PureWhite,
                        fontSize = 15.sp,
                        height = 48.dp,
                        modifier = Modifier.width(150.dp),
                        testTag = "online_match_retry_button"
                    )
                }
                ArcadeButton(
                    text = "CANCEL SEARCH",
                    onClick = onBack,
                    topColor = ElectricBlueLight,
                    midColor = ElectricBlue,
                    bottomColor = ElectricBlueDark,
                    contentColor = PureWhite,
                    fontSize = 15.sp,
                    height = 48.dp,
                    modifier = Modifier.width(200.dp),
                    testTag = "online_match_cancel_button"
                )
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
