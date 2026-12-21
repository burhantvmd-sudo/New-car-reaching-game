package com.example.ui

import android.app.Activity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.RaceAudioEngine
import com.example.data.GameRepository
import com.example.engine.CustomCarStore
import com.example.model.GameScreen
import com.example.model.RaceMode
import com.example.model.TrackId
import com.example.network.OnlineMultiplayerManager
import com.example.network.attemptAutoSignIn
import com.example.network.sanitizeDisplayName
import com.example.network.signInWithGoogle
import com.example.network.signOutGoogle
import com.example.ui.components.ArcadeButton
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateRoomScreen
import com.example.ui.screens.FinishScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JoinRoomScreen
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.LocalMatchScreen
import com.example.ui.screens.ModeSelectScreen
import com.example.ui.screens.ModifyCarScreen
import com.example.ui.screens.RaceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDark
import com.example.ui.theme.ElectricBlueLight
import com.example.ui.theme.Exo2Family
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RaceGold
import com.example.ui.theme.RaceGoldLight
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.VictoryGreen
import com.example.ui.theme.VictoryGreenDark
import com.example.ui.theme.VictoryGreenLight
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun RaceLegendsApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseAuth = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            Firebase.auth
        }.getOrNull()
    }

    var showStartupLoading by remember { mutableStateOf(true) }
    var startupProgress by remember { mutableStateOf(0.08f) }
    var startupPhase by remember { mutableStateOf("INITIALIZING ENGINE…") }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(firebaseAuth?.currentUser) }
    var isAuthLoading by remember { mutableStateOf(firebaseAuth?.currentUser == null) }
    var authError by remember {
        mutableStateOf<String?>(
            if (firebaseAuth == null) "Firebase initialization failed. Please restart the app." else null
        )
    }

    DisposableEffect(firebaseAuth) {
        val auth = firebaseAuth ?: return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { updatedAuth ->
            currentUser = updatedAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        startupProgress = 0.22f
        startupPhase = "BOOTING V10 ENGINE & AUDIO…"
        delay(420)

        startupProgress = 0.48f
        startupPhase = "RESTORING GARAGE & 3D MODELS…"
        withTimeoutOrNull(2500L) {
            withContext(Dispatchers.IO) {
                runCatching { CustomCarStore.restoreSavedIfPresent(context) }
            }
        }
        delay(480)

        startupProgress = 0.76f
        startupPhase = "TUNING PHYSICS & WIDE TRACKS…"
        if (firebaseAuth != null && firebaseAuth.currentUser == null) {
            withTimeoutOrNull(2500L) {
                runCatching { attemptAutoSignIn(context) }
            }
        }
        isAuthLoading = false
        delay(500)

        startupProgress = 0.96f
        startupPhase = "WARMING UP TRACK LIGHTS…"
        delay(380)

        startupProgress = 1.0f
        startupPhase = "READY TO RACE!"
        delay(260)
        showStartupLoading = false
    }

    Crossfade(
        targetState = showStartupLoading,
        animationSpec = tween(durationMillis = 420),
        label = "startupTransition"
    ) { isLoading ->
        if (isLoading) {
            LoadingScreen(
                progress = startupProgress,
                statusText = startupPhase
            )
        } else {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    isLoading = isAuthLoading,
                    errorMessage = authError,
                    onGoogleSignIn = {
                        if (firebaseAuth == null) {
                            authError = "Firebase is not ready yet. Please try restarting the app."
                            return@AuthScreen
                        }
                        authError = null
                        isAuthLoading = true
                        scope.launch {
                            val result = signInWithGoogle(context)
                            result.onFailure { err ->
                                authError = err.message ?: "Google Sign-In failed"
                            }
                            isAuthLoading = false
                        }
                    }
                )
            } else {
                key(user.uid) {
                    AuthenticatedRaceLegendsApp(
                        currentUser = user,
                        onSignOut = {
                            scope.launch {
                                signOutGoogle(context)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedRaceLegendsApp(
    currentUser: FirebaseUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { GameRepository(context) }
    val audioEngine = remember { RaceAudioEngine(context) }
    val dbId = stringResource(R.string.firestore_database_id)
    val onlineManager = remember(currentUser.uid, dbId) {
        val firestore = FirebaseFirestore.getInstance(dbId)
        OnlineMultiplayerManager(firestore = firestore, auth = Firebase.auth)
    }

    val profile by repository.profile.collectAsState()
    val peerState by onlineManager.state.collectAsState()

    var currentScreen by remember { mutableStateOf<GameScreen>(GameScreen.Home) }
    var showCoinBonusModal by remember { mutableStateOf(false) }
    var bonusMessage by remember { mutableStateOf<String?>(null) }

    audioEngine.sfxEnabled = profile.settings.soundEnabled
    audioEngine.engineEnabled = profile.settings.engineAudioEnabled

    LaunchedEffect(currentUser.uid) {
        onlineManager.syncUserProfile(profile)
    }

    DisposableEffect(onlineManager) {
        onDispose {
            audioEngine.stopEngineLoop()
            onlineManager.dispose()
        }
    }

    val displayName = remember(currentUser.displayName) {
        sanitizeDisplayName(currentUser.displayName)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(targetState = currentScreen, label = "screenTransition") { screen ->
            when (screen) {
                GameScreen.Home -> HomeScreen(
                    profile = profile,
                    onPlayClick = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.SelectMode
                    },
                    onGarageClick = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.Garage
                    },
                    onSettingsClick = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.Settings
                    },
                    onExitClick = {
                        audioEngine.playClick()
                        (context as? Activity)?.finish()
                    },
                    onAddCoinsClick = {
                        audioEngine.playClick()
                        bonusMessage = null
                        showCoinBonusModal = true
                    }
                )

                GameScreen.Garage -> GarageScreen(
                    profile = profile,
                    onBack = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.Home
                    },
                    onBuyCar = { carId ->
                        val ok = repository.purchaseCar(carId)
                        if (ok) {
                            audioEngine.playCoin()
                            scope.launch { onlineManager.syncUserProfile(repository.profile.value) }
                        } else {
                            audioEngine.playClick()
                        }
                        ok
                    },
                    onSelectCar = { carId ->
                        audioEngine.playClick()
                        repository.selectCar(carId)
                        scope.launch { onlineManager.syncUserProfile(repository.profile.value) }
                    },
                    onModifyCar = { carId ->
                        audioEngine.playClick()
                        currentScreen = GameScreen.ModifyCar(carId)
                    },
                    onAddCoinsClick = {
                        audioEngine.playClick()
                        bonusMessage = null
                        showCoinBonusModal = true
                    }
                )

                is GameScreen.ModifyCar -> ModifyCarScreen(
                    carId = screen.carId,
                    profile = profile,
                    onApply = { custom ->
                        repository.saveCustomization(screen.carId, custom)
                        audioEngine.playCoin()
                        currentScreen = GameScreen.Garage
                    },
                    onBack = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.Garage
                    },
                    onAddCoinsClick = {
                        audioEngine.playClick()
                        bonusMessage = null
                        showCoinBonusModal = true
                    }
                )

                GameScreen.SelectMode -> ModeSelectScreen(
                    selectedTrack = profile.settings.selectedTrack,
                    onTrackSelect = { track ->
                        audioEngine.playClick()
                        repository.updateSettings { it.copy(selectedTrack = track) }
                    },
                    onOfflinePlay = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.Race(
                            mode = RaceMode.OFFLINE_AI,
                            trackId = profile.settings.selectedTrack,
                            lapCount = profile.settings.lapCount
                        )
                    },
                    onCreateRoom = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.CreateRoom
                    },
                    onJoinRoom = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.JoinRoom
                    },
                    onLocalMatch = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.LocalMatch
                    },
                    onTimeTrial = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.Race(
                            mode = RaceMode.TIME_TRIAL,
                            trackId = profile.settings.selectedTrack,
                            lapCount = profile.settings.lapCount
                        )
                    },
                    onDriftMode = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.Race(
                            mode = RaceMode.DRIFT_MODE,
                            trackId = profile.settings.selectedTrack,
                            lapCount = profile.settings.lapCount
                        )
                    },
                    onFreeDrive = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.Race(
                            mode = RaceMode.FREE_DRIVE,
                            trackId = profile.settings.selectedTrack,
                            lapCount = 1
                        )
                    },
                    onBack = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.Home
                    }
                )

                GameScreen.CreateRoom -> CreateRoomScreen(
                    peerState = peerState,
                    onCreateStart = {
                        onlineManager.createPrivateRoom(
                            carId = profile.selectedCar,
                            custom = profile.customizationFor(profile.selectedCar),
                            trackId = profile.settings.selectedTrack,
                            lapCount = profile.settings.lapCount
                        )
                    },
                    onLaunchRace = { code, trackId, lapCount, opponent ->
                        audioEngine.playClick()
                        currentScreen = GameScreen.Race(
                            mode = RaceMode.ONLINE_HOST,
                            trackId = trackId,
                            roomCode = code,
                            lapCount = lapCount,
                            opponent = opponent,
                            isHost = true
                        )
                    },
                    onBack = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.SelectMode
                    }
                )

                GameScreen.JoinRoom -> JoinRoomScreen(
                    peerState = peerState,
                    onJoinSubmit = { code ->
                        audioEngine.playClick()
                        onlineManager.joinPrivateRoom(
                            rawCode = code,
                            carId = profile.selectedCar,
                            custom = profile.customizationFor(profile.selectedCar)
                        )
                    },
                    onConnectedRace = { code, trackId, lapCount, opponent ->
                        currentScreen = GameScreen.Race(
                            mode = RaceMode.ONLINE_CLIENT,
                            trackId = trackId,
                            roomCode = code,
                            lapCount = lapCount,
                            opponent = opponent,
                            isHost = false
                        )
                    },
                    onBack = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.SelectMode
                    }
                )

                GameScreen.LocalMatch -> LocalMatchScreen(
                    peerState = peerState,
                    onStartSearch = {
                        onlineManager.startPublicMatchmaking(
                            carId = profile.selectedCar,
                            custom = profile.customizationFor(profile.selectedCar),
                            trackId = profile.settings.selectedTrack,
                            lapCount = profile.settings.lapCount
                        )
                    },
                    onMatchReady = { code, trackId, lapCount, isHost, opponent ->
                        audioEngine.playClick()
                        currentScreen = GameScreen.Race(
                            mode = RaceMode.ONLINE_MATCH,
                            trackId = trackId,
                            roomCode = code,
                            lapCount = lapCount,
                            opponent = opponent,
                            isHost = isHost
                        )
                    },
                    onBack = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.SelectMode
                    }
                )

                is GameScreen.Race -> RaceScreen(
                    mode = screen.mode,
                    trackId = screen.trackId,
                    roomCode = screen.roomCode,
                    lapCount = screen.lapCount ?: profile.settings.lapCount,
                    opponentInfo = screen.opponent,
                    isHost = screen.isHost,
                    profile = profile,
                    audioEngine = audioEngine,
                    onlineManager = onlineManager,
                    onCameraModeChange = { cam ->
                        repository.updateSettings { it.copy(cameraMode = cam) }
                    },
                    onControlSchemeChange = { scheme ->
                        audioEngine.playClick()
                        repository.updateSettings { it.copy(controlScheme = scheme) }
                    },
                    onRaceFinish = { result ->
                        repository.recordRaceResult(
                            result.trackId,
                            result.playerTimeMs,
                            result.playerWon,
                            result.coinsEarned
                        )
                        if (screen.mode.isOnline && !screen.roomCode.isNullOrBlank()) {
                            val winnerUid = if (result.playerWon) currentUser.uid else screen.opponent?.uid
                            onlineManager.markRoomFinished(screen.roomCode, winnerUid)
                            onlineManager.stopListenersOnly()
                        }
                        scope.launch { onlineManager.syncUserProfile(repository.profile.value) }
                        currentScreen = GameScreen.Finish(result)
                    },
                    onExitToHome = {
                        audioEngine.playClick()
                        if (screen.mode.isOnline) {
                            onlineManager.leaveRoom(screen.roomCode)
                        } else {
                            onlineManager.stopAndReset()
                        }
                        currentScreen = GameScreen.Home
                    }
                )

                is GameScreen.Finish -> FinishScreen(
                    result = screen.result,
                    profile = profile,
                    onHome = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        currentScreen = GameScreen.Home
                    },
                    onRetry = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        if (screen.result.mode.isOnline) {
                            currentScreen = GameScreen.SelectMode
                        } else {
                            currentScreen = GameScreen.Race(
                                mode = screen.result.mode,
                                trackId = screen.result.trackId,
                                lapCount = profile.settings.lapCount
                            )
                        }
                    },
                    onNextRace = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        if (screen.result.mode.isOnline) {
                            currentScreen = GameScreen.LocalMatch
                        } else {
                            val tracks = TrackId.entries
                            val nextIdx = (tracks.indexOf(screen.result.trackId) + 1) % tracks.size
                            val nextTrack = tracks[nextIdx]
                            repository.updateSettings { it.copy(selectedTrack = nextTrack) }
                            currentScreen = GameScreen.Race(
                                mode = screen.result.mode,
                                trackId = nextTrack,
                                lapCount = profile.settings.lapCount
                            )
                        }
                    }
                )

                GameScreen.Settings -> SettingsScreen(
                    settings = profile.settings,
                    accountName = displayName,
                    onUpdateSettings = { tx ->
                        audioEngine.playClick()
                        repository.updateSettings(tx)
                    },
                    onResetProgress = {
                        audioEngine.playClick()
                        repository.resetProgress()
                        scope.launch { onlineManager.syncUserProfile(repository.profile.value) }
                    },
                    onSignOut = {
                        audioEngine.playClick()
                        onlineManager.stopAndReset()
                        onSignOut()
                    },
                    onBack = {
                        audioEngine.playClick()
                        currentScreen = GameScreen.Home
                    }
                )
            }
        }

        if (showCoinBonusModal) {
            val canClaim = repository.canClaimDailyBonus()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8040E26)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(360.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xEE07173B))
                        .border(2.dp, RaceGold, RoundedCornerShape(20.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "RACE COINS",
                        color = RaceGoldLight,
                        fontFamily = RussoOneFamily,
                        fontSize = 26.sp,
                        fontStyle = FontStyle.Italic
                    )
                    Text(
                        text = bonusMessage ?: "Win races to earn +3,000 coins per victory and unlock the 1999 Audi R8C in the Garage!",
                        color = PureWhite,
                        fontFamily = Exo2Family,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Wins: ${profile.wins}   •   Races: ${profile.races}",
                        color = Color(0xFF9EC5FF),
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArcadeButton(
                            text = if (canClaim) "CLAIM +2,500" else "CLAIMED TODAY",
                            enabled = canClaim,
                            onClick = {
                                if (repository.claimBonusCoins(2500)) {
                                    audioEngine.playCoin()
                                    bonusMessage = "+2,500 Daily Bonus Coins added!"
                                    scope.launch { onlineManager.syncUserProfile(repository.profile.value) }
                                }
                            },
                            topColor = VictoryGreenLight,
                            midColor = VictoryGreen,
                            bottomColor = VictoryGreenDark,
                            contentColor = PureWhite,
                            fontSize = 13.sp,
                            height = 48.dp,
                            modifier = Modifier.weight(1.2f)
                        )
                        ArcadeButton(
                            text = "CLOSE",
                            onClick = {
                                audioEngine.playClick()
                                showCoinBonusModal = false
                            },
                            topColor = ElectricBlueLight,
                            midColor = ElectricBlue,
                            bottomColor = ElectricBlueDark,
                            contentColor = PureWhite,
                            fontSize = 14.sp,
                            height = 48.dp,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }
        }
    }
}
