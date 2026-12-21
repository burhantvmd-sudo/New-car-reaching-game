package com.example.network

import android.util.Log
import com.example.model.CarCatalog
import com.example.model.CarCustomization
import com.example.model.CarModelId
import com.example.model.NetworkPeerState
import com.example.model.OnlineOpponentInfo
import com.example.model.PlayerProfile
import com.example.model.RemoteCarPose
import com.example.model.TrackId
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Real-time Firebase Firestore multiplayer manager.
 * Guarantees ZERO AI fallbacks in online modes: players only race once a real
 * opponent joins the private room code or public matchmaking room.
 */
class OnlineMultiplayerManager(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val TAG = "OnlineMP"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_ROOMS = "rooms"
        private const val SUBCOLLECTION_PLAYERS = "players"
        private const val MAX_STALE_ROOM_MS = 10 * 60 * 1000L
        private const val POSE_THROTTLE_MS = 85L
        private const val POSE_IN_FLIGHT_TIMEOUT_MS = 650L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(NetworkPeerState())
    val state: StateFlow<NetworkPeerState> = _state.asStateFlow()

    @Volatile
    var latestRemotePose: RemoteCarPose? = null
        private set

    private var roomListenerJob: Job? = null
    private var roomPollJob: Job? = null
    private var poseListenerJob: Job? = null
    private var matchmakingLoopJob: Job? = null
    private var activeRoomCode: String? = null
    private var lastPoseSentMs = 0L
    private var poseInFlightStartedMs = 0L
    private var lastReadySent = false
    private var lastFinishedSent = false
    private var lastRemoteServerTs = 0L
    private var isPoseWriteInFlight = false
    private var disposed = false

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    private fun myDisplayName(): String =
        sanitizeDisplayName(auth.currentUser?.displayName)

    /**
     * Upserts the authenticated player's profile in /users/{uid} preserving createdAt.
     */
    suspend fun syncUserProfile(profile: PlayerProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "$COLLECTION_USERS/$uid"
        val displayName = myDisplayName()
        return try {
            val docRef = firestore.collection(COLLECTION_USERS).document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to displayName,
                        "coins" to profile.coins.coerceIn(0, 100_000_000).toLong(),
                        "wins" to profile.wins.coerceIn(0, 1_000_000).toLong(),
                        "races" to profile.races.coerceIn(0, 1_000_000).toLong(),
                        "selectedCar" to profile.selectedCar.networkKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "coins" to profile.coins.coerceIn(0, 100_000_000).toLong(),
                        "wins" to profile.wins.coerceIn(0, 1_000_000).toLong(),
                        "races" to profile.races.coerceIn(0, 1_000_000).toLong(),
                        "selectedCar" to profile.selectedCar.networkKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Creates a private 6-digit room and waits for a real friend to join.
     */
    fun createPrivateRoom(
        carId: CarModelId,
        custom: CarCustomization,
        trackId: TrackId,
        lapCount: Int
    ) {
        stopAndReset()
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            _state.value = NetworkPeerState(active = true, errorText = e.message)
            return
        }
        val clampedLaps = lapCount.coerceIn(1, 3)
        _state.value = NetworkPeerState(
            active = true,
            isHost = true,
            isSearching = true,
            trackId = trackId,
            lapCount = clampedLaps,
            statusText = "Creating online room…"
        )

        scope.launch {
            var createdCode: String? = null
            var lastError: Throwable? = null
            for (attempt in 0 until 6) {
                val candidate = Random.nextInt(100000, 999999).toString()
                val ref = firestore.collection(COLLECTION_ROOMS).document(candidate)
                val payload = mapOf(
                    "roomCode" to candidate,
                    "roomType" to "private",
                    "status" to "waiting",
                    "hostUid" to uid,
                    "hostName" to myDisplayName(),
                    "hostCarId" to carId.networkKey,
                    "hostPaintHex" to custom.paintHex,
                    "hostAccentHex" to custom.accentHex,
                    "trackId" to trackId.name,
                    "lapCount" to clampedLaps.toLong(),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    // Write directly without pre-reading non-existent doc (avoids null-resource PERMISSION_DENIED)
                    ref.set(payload).await()
                    createdCode = candidate
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    logFirestoreError(e, OperationType.CREATE, "$COLLECTION_ROOMS/$candidate")
                    // Only retry on possible room code collision
                    val code = (e as? FirebaseFirestoreException)?.code
                    if (code != FirebaseFirestoreException.Code.ALREADY_EXISTS &&
                        code != FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ) {
                        break
                    }
                }
            }

            if (createdCode == null) {
                _state.value = _state.value.copy(
                    isSearching = false,
                    errorText = "Could not create room: ${lastError?.message ?: "check internet"}"
                )
                return@launch
            }

            activeRoomCode = createdCode
            _state.value = NetworkPeerState(
                active = true,
                roomCode = createdCode,
                isHost = true,
                isSearching = true,
                trackId = trackId,
                lapCount = clampedLaps,
                statusText = "Waiting for your friend to join…"
            )
            observeRoom(createdCode, isHost = true, myUid = uid)
            startPrivateRoomWatchLoop(createdCode, uid)
        }
    }

    /**
     * Periodically polls the server for guest arrival and sends a light heartbeat so
     * private room hosts still match instantly even after switching apps to share the code.
     */
    private fun startPrivateRoomWatchLoop(roomCode: String, myUid: String) {
        roomPollJob?.cancel()
        val ref = firestore.collection(COLLECTION_ROOMS).document(roomCode)
        roomPollJob = scope.launch {
            var tick = 0
            while (!_state.value.isConnected && activeRoomCode == roomCode) {
                delay(2200L)
                if (_state.value.isConnected || activeRoomCode != roomCode) break
                tick++
                try {
                    val snap = ref.get(Source.SERVER).await()
                    if (snap.exists()) {
                        handleRoomSnapshot(snap, isHost = true, myUid = myUid)
                        if (_state.value.isConnected) break
                    }
                    if (tick % 4 == 0 && !_state.value.isConnected) {
                        runCatching {
                            ref.update("updatedAt", FieldValue.serverTimestamp()).await()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Private room poll retry for $roomCode", e)
                }
            }
        }
    }

    /**
     * Joins an existing private 6-digit room created by a friend.
     */
    fun joinPrivateRoom(
        rawCode: String,
        carId: CarModelId,
        custom: CarCustomization
    ) {
        val code = rawCode.filter { it.isDigit() }
        if (code.length != 6) {
            _state.value = _state.value.copy(
                active = true,
                errorText = "Enter a valid 6-digit room code"
            )
            return
        }
        stopAndReset()
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            _state.value = NetworkPeerState(active = true, errorText = e.message)
            return
        }
        _state.value = NetworkPeerState(
            active = true,
            roomCode = code,
            isHost = false,
            isSearching = true,
            statusText = "Joining room $code…"
        )

        scope.launch {
            joinRoomTransaction(
                roomCode = code,
                myUid = uid,
                carId = carId,
                custom = custom
            )
        }
    }

    /**
     * Public matchmaking: joins a waiting public room from another real player,
     * or creates a public room and waits until a real player joins (NO AI fallback).
     */
    fun startPublicMatchmaking(
        carId: CarModelId,
        custom: CarCustomization,
        trackId: TrackId,
        lapCount: Int
    ) {
        stopAndReset()
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            _state.value = NetworkPeerState(active = true, errorText = e.message)
            return
        }
        val clampedLaps = lapCount.coerceIn(1, 3)
        _state.value = NetworkPeerState(
            active = true,
            isSearching = true,
            trackId = trackId,
            lapCount = clampedLaps,
            statusText = "Searching for a real player online…"
        )

        scope.launch {
            // Step 1: Scan live waiting public rooms (single-field query avoids missing composite index)
            if (tryJoinWaitingPublicRoom(uid, carId, custom, allowAnyHost = true) != null) {
                return@launch
            }

            // Step 2: No waiting opponent yet -> host a public room and continuously re-scan with UID tie-breaking
            val publicCode = "pub_${uid.take(8)}_${Random.nextInt(1000, 9999)}"
            val ref = firestore.collection(COLLECTION_ROOMS).document(publicCode)
            val payload = mapOf(
                "roomCode" to publicCode,
                "roomType" to "public",
                "status" to "waiting",
                "hostUid" to uid,
                "hostName" to myDisplayName(),
                "hostCarId" to carId.networkKey,
                "hostPaintHex" to custom.paintHex,
                "hostAccentHex" to custom.accentHex,
                "trackId" to trackId.name,
                "lapCount" to clampedLaps.toLong(),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                ref.set(payload).await()
                activeRoomCode = publicCode
                _state.value = NetworkPeerState(
                    active = true,
                    roomCode = publicCode,
                    isHost = true,
                    isSearching = true,
                    trackId = trackId,
                    lapCount = clampedLaps,
                    statusText = "Searching for a real player online…"
                )
                observeRoom(publicCode, isHost = true, myUid = uid)
                startPublicMatchmakingLoop(publicCode, uid, carId, custom)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.CREATE, "$COLLECTION_ROOMS/$publicCode")
                _state.value = _state.value.copy(
                    isSearching = false,
                    errorText = "Matchmaking unavailable: ${e.message ?: "check internet"}"
                )
            }
        }
    }

    private suspend fun tryJoinWaitingPublicRoom(
        myUid: String,
        carId: CarModelId,
        custom: CarCustomization,
        allowAnyHost: Boolean,
        myHostedRoomCode: String? = null
    ): String? {
        return try {
            val waiting = firestore.collection(COLLECTION_ROOMS)
                .whereEqualTo("status", "waiting")
                .limit(50)
                .get()
                .await()

            val nowMs = System.currentTimeMillis()
            val candidates = waiting.documents.filter { doc ->
                val roomType = doc.getString("roomType")
                val hostUid = doc.getString("hostUid")
                val updatedMs = doc.getTimestamp("updatedAt")?.toDate()?.time
                    ?: doc.getTimestamp("createdAt")?.toDate()?.time
                    ?: nowMs
                val isFresh = (nowMs - updatedMs) < MAX_STALE_ROOM_MS
                val passesTieBreak = allowAnyHost || (hostUid != null && hostUid < myUid)
                roomType == "public" &&
                    doc.id != myHostedRoomCode &&
                    hostUid != null &&
                    hostUid != myUid &&
                    isFresh &&
                    passesTieBreak
            }.sortedByDescending { doc ->
                doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            }

            for (doc in candidates) {
                // If already hosting our own room, verify we weren't already joined before yielding
                if (myHostedRoomCode != null && _state.value.isConnected) return null
                val joined = joinRoomTransaction(
                    roomCode = doc.id,
                    myUid = myUid,
                    carId = carId,
                    custom = custom,
                    silentFailOnFull = true
                )
                if (joined) {
                    if (myHostedRoomCode != null) {
                        scope.launch {
                            runCatching {
                                firestore.collection(COLLECTION_ROOMS).document(myHostedRoomCode).delete().await()
                            }
                        }
                    }
                    return doc.id
                }
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.LIST, COLLECTION_ROOMS)
            null
        }
    }

    /**
     * Heartbeats the waiting public room and periodically re-scans for simultaneous players.
     * Uses deterministic UID tie-breaking (higher UID yields & joins lower UID) so two friends
     * entering ONLINE MATCH at the exact same moment always connect together.
     */
    private fun startPublicMatchmakingLoop(
        hostedRoomCode: String,
        myUid: String,
        carId: CarModelId,
        custom: CarCustomization
    ) {
        matchmakingLoopJob?.cancel()
        matchmakingLoopJob = scope.launch {
            var tick = 0
            while (!_state.value.isConnected && _state.value.isSearching && activeRoomCode == hostedRoomCode) {
                delay(2200L)
                if (_state.value.isConnected || !_state.value.isSearching || activeRoomCode != hostedRoomCode) break
                tick++
                // Re-scan using deterministic tie-breaking; after 2 ticks also allow joining any fresher peer room
                val joinedOther = tryJoinWaitingPublicRoom(
                    myUid = myUid,
                    carId = carId,
                    custom = custom,
                    allowAnyHost = (tick >= 2),
                    myHostedRoomCode = hostedRoomCode
                )
                if (joinedOther != null) break

                // Refresh heartbeat on our own waiting room
                runCatching {
                    firestore.collection(COLLECTION_ROOMS)
                        .document(hostedRoomCode)
                        .update("updatedAt", FieldValue.serverTimestamp())
                        .await()
                }
            }
        }
    }

    private suspend fun joinRoomTransaction(
        roomCode: String,
        myUid: String,
        carId: CarModelId,
        custom: CarCustomization,
        silentFailOnFull: Boolean = false
    ): Boolean {
        val ref = firestore.collection(COLLECTION_ROOMS).document(roomCode)
        // Explicit server pre-check gives crisp diagnostics for private room joins (never stale cache)
        if (!silentFailOnFull) {
            try {
                val preSnap = ref.get(Source.SERVER).await()
                if (!preSnap.exists()) {
                    _state.value = _state.value.copy(
                        isSearching = false,
                        isConnected = false,
                        errorText = "Room $roomCode not found. Make sure your friend has Create Room open."
                    )
                    return false
                }
                val preStatus = preSnap.getString("status")
                val preHostUid = preSnap.getString("hostUid")
                val preGuestUid = preSnap.getString("guestUid")
                if (preHostUid == myUid) {
                    _state.value = _state.value.copy(
                        isSearching = false,
                        isConnected = false,
                        errorText = "You created this room — join from your friend's phone/account."
                    )
                    return false
                }
                if (preStatus == "racing" && preGuestUid == myUid) {
                    val hostUid = preHostUid.orEmpty()
                    val opponent = OnlineOpponentInfo(
                        uid = hostUid,
                        displayName = sanitizeDisplayName(preSnap.getString("hostName")),
                        carId = CarModelId.fromKey(preSnap.getString("hostCarId")),
                        paintHex = preSnap.getLong("hostPaintHex") ?: CarCatalog.FERRARI_SF26.defaultPaintHex,
                        accentHex = preSnap.getLong("hostAccentHex") ?: CarCatalog.FERRARI_SF26.defaultAccentHex
                    )
                    val track = parseTrackId(preSnap.getString("trackId"))
                    val laps = (preSnap.getLong("lapCount") ?: 1L).toInt().coerceIn(1, 3)
                    activeRoomCode = roomCode
                    _state.value = NetworkPeerState(
                        active = true,
                        roomCode = roomCode,
                        isHost = false,
                        isConnected = true,
                        isSearching = false,
                        trackId = track,
                        lapCount = laps,
                        startAtEpochMs = preSnap.getLong("startAtEpochMs") ?: 0L,
                        opponent = opponent,
                        statusText = "Connected to ${opponent.displayName}!"
                    )
                    observeRoom(roomCode, isHost = false, myUid = myUid)
                    startPoseListener(roomCode, opponent.uid)
                    return true
                }
                if (preStatus != "waiting") {
                    _state.value = _state.value.copy(
                        isSearching = false,
                        isConnected = false,
                        errorText = "Room $roomCode is already racing or closed."
                    )
                    return false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.GET, "$COLLECTION_ROOMS/$roomCode")
            }
        }

        val maxAttempts = if (silentFailOnFull) 1 else 3
        var lastError: Exception? = null
        for (attempt in 0 until maxAttempts) {
            try {
                val startAt = System.currentTimeMillis() + 3500L
                val joinedInfo = firestore.runTransaction { tx ->
                    val snap = tx.get(ref)
                    if (!snap.exists()) throw IllegalStateException("Room $roomCode not found")
                    val status = snap.getString("status")
                    val hostUid = snap.getString("hostUid")
                        ?: throw IllegalStateException("Room host missing")
                    val existingGuest = snap.getString("guestUid")
                    if (hostUid == myUid) throw IllegalStateException("You cannot join your own room")

                    // Idempotent success if a previous attempt actually committed on server
                    if (!(status == "racing" && existingGuest == myUid)) {
                        if (status != "waiting") throw IllegalStateException("Room already started or closed")
                        tx.update(
                            ref,
                            mapOf(
                                "guestUid" to myUid,
                                "guestName" to myDisplayName(),
                                "guestCarId" to carId.networkKey,
                                "guestPaintHex" to custom.paintHex,
                                "guestAccentHex" to custom.accentHex,
                                "memberUids" to listOf(hostUid, myUid),
                                "status" to "racing",
                                "startAtEpochMs" to startAt,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    val hostName = snap.getString("hostName") ?: "HOST"
                    val hostCarId = CarModelId.fromKey(snap.getString("hostCarId"))
                    val hostPaint = snap.getLong("hostPaintHex") ?: CarCatalog.FERRARI_SF26.defaultPaintHex
                    val hostAccent = snap.getLong("hostAccentHex") ?: CarCatalog.FERRARI_SF26.defaultAccentHex
                    val track = parseTrackId(snap.getString("trackId"))
                    val laps = (snap.getLong("lapCount") ?: 1L).toInt().coerceIn(1, 3)

                    Triple(
                        OnlineOpponentInfo(
                            uid = hostUid,
                            displayName = sanitizeDisplayName(hostName),
                            carId = hostCarId,
                            paintHex = hostPaint,
                            accentHex = hostAccent
                        ),
                        track,
                        laps
                    )
                }.await()

                activeRoomCode = roomCode
                val (opponent, track, laps) = joinedInfo
                _state.value = NetworkPeerState(
                    active = true,
                    roomCode = roomCode,
                    isHost = false,
                    isConnected = true,
                    isSearching = false,
                    trackId = track,
                    lapCount = laps,
                    startAtEpochMs = startAt,
                    opponent = opponent,
                    statusText = "Connected to ${opponent.displayName}!"
                )
                observeRoom(roomCode, isHost = false, myUid = myUid)
                startPoseListener(roomCode, opponent.uid)
                return true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                val code = (e as? FirebaseFirestoreException)?.code
                val retryable = code == FirebaseFirestoreException.Code.ABORTED ||
                    code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                if (retryable && attempt < maxAttempts - 1) {
                    delay(350L)
                    continue
                }
                break
            }
        }

        lastError?.let { e ->
            logFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ROOMS/$roomCode")
            if (!silentFailOnFull) {
                val msg = when {
                    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Room is full, closed, or unavailable."
                    else -> e.message ?: "Unable to join room"
                }
                _state.value = _state.value.copy(
                    isSearching = false,
                    isConnected = false,
                    errorText = msg
                )
            }
        }
        return false
    }

    private fun observeRoom(roomCode: String, isHost: Boolean, myUid: String) {
        roomListenerJob?.cancel()
        val ref = firestore.collection(COLLECTION_ROOMS).document(roomCode)
        roomListenerJob = scope.launch {
            ref.snapshots()
                .catch { e ->
                    val cause = (e as? CancellationException)?.cause
                    if (e is CancellationException && cause !is FirebaseFirestoreException) throw e
                    val actual = cause ?: e
                    logFirestoreError(actual, OperationType.GET, "$COLLECTION_ROOMS/$roomCode")
                    _state.value = _state.value.copy(
                        isSearching = false,
                        errorText = "Connection lost. Please retry."
                    )
                }
                .collect { snap ->
                    if (!snap.exists()) {
                        if (_state.value.isConnected || _state.value.isSearching) {
                            _state.value = _state.value.copy(
                                isConnected = false,
                                isSearching = false,
                                statusText = "Room closed by opponent"
                            )
                        }
                        return@collect
                    }
                    handleRoomSnapshot(snap, isHost, myUid)
                }
        }
    }

    private fun handleRoomSnapshot(snap: DocumentSnapshot, isHost: Boolean, myUid: String) {
        val status = snap.getString("status") ?: "waiting"
        val track = parseTrackId(snap.getString("trackId"))
        val laps = (snap.getLong("lapCount") ?: 1L).toInt().coerceIn(1, 3)
        val startAt = snap.getLong("startAtEpochMs") ?: 0L

        if (status == "cancelled") {
            _state.value = _state.value.copy(
                isConnected = false,
                isSearching = false,
                statusText = "Opponent left the room"
            )
            return
        }

        val opponent = if (isHost) {
            val guestUid = snap.getString("guestUid")
            if (!guestUid.isNullOrBlank() && guestUid != myUid) {
                OnlineOpponentInfo(
                    uid = guestUid,
                    displayName = sanitizeDisplayName(snap.getString("guestName")),
                    carId = CarModelId.fromKey(snap.getString("guestCarId")),
                    paintHex = snap.getLong("guestPaintHex") ?: 0xFF0A6BFFL,
                    accentHex = snap.getLong("guestAccentHex") ?: 0xFFFFC71FL
                )
            } else null
        } else {
            val hostUid = snap.getString("hostUid")
            if (!hostUid.isNullOrBlank() && hostUid != myUid) {
                OnlineOpponentInfo(
                    uid = hostUid,
                    displayName = sanitizeDisplayName(snap.getString("hostName")),
                    carId = CarModelId.fromKey(snap.getString("hostCarId")),
                    paintHex = snap.getLong("hostPaintHex") ?: 0xFFDC0000L,
                    accentHex = snap.getLong("hostAccentHex") ?: 0xFFF5F7FAL
                )
            } else null
        }

        // Prevent stale cached 'waiting' snapshots from cancelling an already-established connection
        if (status == "waiting" && _state.value.isConnected && _state.value.roomCode == snap.id) {
            return
        }

        val connected = opponent != null && (status == "racing" || status == "finished")
        _state.value = _state.value.copy(
            roomCode = snap.id,
            trackId = track,
            lapCount = laps,
            startAtEpochMs = startAt,
            opponent = opponent,
            isConnected = connected,
            isSearching = !connected && status == "waiting",
            errorText = null,
            statusText = when {
                connected && opponent != null -> "Connected to ${opponent.displayName}!"
                status == "finished" -> "Race finished"
                else -> if (isHost) "Waiting for your friend to join…" else "Joining room…"
            }
        )

        if (connected && opponent != null) {
            matchmakingLoopJob?.cancel()
            matchmakingLoopJob = null
            roomPollJob?.cancel()
            roomPollJob = null
            if (poseListenerJob == null) {
                startPoseListener(snap.id, opponent.uid)
            }
        }
    }

    /**
     * Subscribes to the SINGLE opponent pose document (matches `allow list: if false`).
     */
    fun startPoseListener(roomCode: String, opponentUid: String) {
        if (opponentUid.isBlank() || roomCode.isBlank()) return
        poseListenerJob?.cancel()
        val path = "$COLLECTION_ROOMS/$roomCode/$SUBCOLLECTION_PLAYERS/$opponentUid"
        val ref = firestore.collection(COLLECTION_ROOMS)
            .document(roomCode)
            .collection(SUBCOLLECTION_PLAYERS)
            .document(opponentUid)

        poseListenerJob = scope.launch {
            ref.snapshots()
                .catch { e ->
                    val cause = (e as? CancellationException)?.cause
                    if (e is CancellationException && cause !is FirebaseFirestoreException) throw e
                    logFirestoreError(cause ?: e, OperationType.GET, path)
                }
                .collect { snap ->
                    if (!snap.exists()) return@collect
                    val serverTs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                    if (serverTs > 0L && serverTs < lastRemoteServerTs) {
                        return@collect
                    }
                    if (serverTs > lastRemoteServerTs) {
                        lastRemoteServerTs = serverTs
                    }
                    latestRemotePose = RemoteCarPose(
                        progress = (snap.getDouble("progress") ?: 0.0).toFloat(),
                        lateral = (snap.getDouble("lateral") ?: 0.0).toFloat(),
                        speed = (snap.getDouble("speed") ?: 0.0).toFloat(),
                        steering = (snap.getDouble("steering") ?: 0.0).toFloat(),
                        nitro = snap.getBoolean("nitro") ?: false,
                        braking = snap.getBoolean("braking") ?: false,
                        lap = (snap.getLong("lap") ?: 1L).toInt(),
                        ready = snap.getBoolean("ready") ?: false,
                        finished = snap.getBoolean("finished") ?: false,
                        finishTimeMs = snap.getLong("finishTimeMs") ?: 0L,
                        carId = CarModelId.fromKey(snap.getString("carId")),
                        paintHex = snap.getLong("paintHex") ?: 0xFFDC0000L,
                        accentHex = snap.getLong("accentHex") ?: 0xFFF5F7FAL,
                        receivedAtMs = System.currentTimeMillis(),
                        serverTimestampMs = serverTs
                    )
                }
        }
    }

    /**
     * Publishes the local player's pose safely and smoothly (~12 Hz) without starving on slow networks.
     * Flushes immediately when ready or finished changes.
     */
    fun publishPose(roomCode: String?, pose: RemoteCarPose) {
        if (roomCode.isNullOrBlank()) return
        val uid = auth.currentUser?.uid ?: return
        val now = System.currentTimeMillis()
        val stateChanged = (pose.ready != lastReadySent) || (pose.finished != lastFinishedSent)
        val inFlightTimedOut = isPoseWriteInFlight && (now - poseInFlightStartedMs) > POSE_IN_FLIGHT_TIMEOUT_MS
        if (!stateChanged && ((isPoseWriteInFlight && !inFlightTimedOut) || (now - lastPoseSentMs) < POSE_THROTTLE_MS)) {
            return
        }
        lastPoseSentMs = now
        poseInFlightStartedMs = now
        lastReadySent = pose.ready
        lastFinishedSent = pose.finished
        isPoseWriteInFlight = true

        val payload = mapOf(
            "userId" to uid,
            "carId" to pose.carId.networkKey,
            "paintHex" to pose.paintHex,
            "accentHex" to pose.accentHex,
            "progress" to pose.progress.toDouble().coerceIn(-0.1, 1.2),
            "lateral" to pose.lateral.toDouble().coerceIn(-25.0, 25.0),
            "speed" to pose.speed.toDouble().coerceIn(-5.0, 220.0),
            "steering" to pose.steering.toDouble().coerceIn(-1.5, 1.5),
            "nitro" to pose.nitro,
            "braking" to pose.braking,
            "lap" to pose.lap.coerceIn(1, 5).toLong(),
            "ready" to pose.ready,
            "finished" to pose.finished,
            "finishTimeMs" to pose.finishTimeMs.coerceIn(0L, 3_600_000L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val path = "$COLLECTION_ROOMS/$roomCode/$SUBCOLLECTION_PLAYERS/$uid"
        scope.launch {
            try {
                firestore.collection(COLLECTION_ROOMS)
                    .document(roomCode)
                    .collection(SUBCOLLECTION_PLAYERS)
                    .document(uid)
                    .set(payload)
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.WRITE, path)
            } finally {
                isPoseWriteInFlight = false
            }
        }
    }

    /**
     * Marks a room finished atomically so the second finisher does not hit terminal lock errors.
     */
    fun markRoomFinished(roomCode: String?, winnerUid: String?) {
        if (roomCode.isNullOrBlank()) return
        val uid = auth.currentUser?.uid ?: return
        val ref = firestore.collection(COLLECTION_ROOMS).document(roomCode)
        scope.launch {
            try {
                firestore.runTransaction { tx ->
                    val snap = tx.get(ref)
                    if (!snap.exists()) return@runTransaction
                    val status = snap.getString("status") ?: return@runTransaction
                    if (status == "finished" || status == "cancelled") return@runTransaction
                    val updates = mutableMapOf<String, Any>(
                        "status" to "finished",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val safeWinner = winnerUid?.takeIf { it.isNotBlank() } ?: uid
                    updates["winnerUid"] = safeWinner
                    tx.update(ref, updates)
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ROOMS/$roomCode")
            }
        }
    }

    /**
     * Cancels or deletes the active room cleanly and stops all listeners.
     */
    fun leaveRoom(roomCode: String? = activeRoomCode) {
        val codeToClean = roomCode
        val uid = auth.currentUser?.uid
        stopListenersOnly()
        activeRoomCode = null
        latestRemotePose = null
        lastRemoteServerTs = 0L
        lastReadySent = false
        lastFinishedSent = false
        isPoseWriteInFlight = false
        _state.value = NetworkPeerState()

        if (!codeToClean.isNullOrBlank() && uid != null) {
            val ref = firestore.collection(COLLECTION_ROOMS).document(codeToClean)
            scope.launch {
                try {
                    val snap = ref.get().await()
                    if (!snap.exists()) return@launch
                    val status = snap.getString("status") ?: "waiting"
                    val hostUid = snap.getString("hostUid")
                    if (status == "waiting" && hostUid == uid) {
                        ref.delete().await()
                    } else if (status == "waiting" || status == "racing") {
                        ref.update(
                            mapOf(
                                "status" to "cancelled",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Non-fatal room cleanup error for $codeToClean", e)
                }
            }
        }
    }

    fun stopAndReset() {
        val existing = activeRoomCode
        if (!existing.isNullOrBlank()) {
            leaveRoom(existing)
        } else {
            stopListenersOnly()
            latestRemotePose = null
            lastRemoteServerTs = 0L
            lastReadySent = false
            lastFinishedSent = false
            isPoseWriteInFlight = false
            _state.value = NetworkPeerState()
        }
    }

    fun stopListenersOnly() {
        matchmakingLoopJob?.cancel()
        matchmakingLoopJob = null
        roomPollJob?.cancel()
        roomPollJob = null
        roomListenerJob?.cancel()
        roomListenerJob = null
        poseListenerJob?.cancel()
        poseListenerJob = null
    }

    fun dispose() {
        if (disposed) return
        disposed = true
        stopAndReset()
        scope.cancel()
    }

    private fun parseTrackId(raw: String?): TrackId =
        TrackId.entries.find { it.name == raw } ?: TrackId.COASTAL_CITY
}
