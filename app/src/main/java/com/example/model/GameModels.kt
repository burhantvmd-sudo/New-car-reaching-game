package com.example.model

import androidx.compose.runtime.Immutable

enum class CarModelId(val key: String, val networkKey: String = key) {
    MUSTANG_GT3("mustang_gt3"),
    FERRARI_SF26("ferrari_sf26"),
    APEX_HYPER_V12("apex_hyper_v12"),
    SHADOW_TRACK_RS("shadow_track_rs"),
    DRIFT_KING_SR("drift_king_sr"),
    TITAN_PROTOTYPE("titan_prototype"),
    AUDI_R8C("audi_r8c"),
    AUDI_90_QUATTRO("audi_90_quattro"),
    CUSTOM_GLB("custom_glb", networkKey = "ferrari_sf26");

    companion object {
        fun fromKey(key: String?): CarModelId = entries.find { it.key == key } ?: FERRARI_SF26
    }
}

@Immutable
data class CarSpec(
    val id: CarModelId,
    val displayName: String,
    val shortName: String,
    val classLabel: String,
    val price: Int,
    val isFreeStarter: Boolean,
    val isOpponentOnly: Boolean,
    val speedStat: Float,      // 0..1
    val handlingStat: Float,   // 0..1
    val brakingStat: Float,    // 0..1
    val nitroStat: Float,      // 0..1
    val topSpeedKmh: Float,
    val accelRate: Float,      // Realistic m/s^2 base launch force
    val gripFactor: Float,
    val brakeRate: Float,
    val nitroPower: Float,
    val maxGears: Int,
    val defaultPaintHex: Long,
    val defaultAccentHex: Long,
    val description: String
)

object CarCatalog {
    val MUSTANG_GT3 = CarSpec(
        id = CarModelId.MUSTANG_GT3,
        displayName = "Ford Mustang GT3",
        shortName = "MUSTANG GT3",
        classLabel = "FREE STARTER",
        price = 0,
        isFreeStarter = true,
        isOpponentOnly = false,
        speedStat = 0.78f,
        handlingStat = 0.76f,
        brakingStat = 0.75f,
        nitroStat = 0.76f,
        topSpeedKmh = 218f,
        accelRate = 8.4f,
        gripFactor = 1.00f,
        brakeRate = 17.5f,
        nitroPower = 1.20f,
        maxGears = 6,
        defaultPaintHex = 0xFF0A6BFFL,
        defaultAccentHex = 0xFFFFC71FL,
        description = "Widebody GT3 muscle racer with swan-neck wing and balanced rear-wheel drift control."
    )

    val AUDI_R8C = CarSpec(
        id = CarModelId.AUDI_R8C,
        displayName = "1999 Audi R8C",
        shortName = "AUDI R8C",
        classLabel = "PRO GARAGE",
        price = 15000,
        isFreeStarter = false,
        isOpponentOnly = false,
        speedStat = 0.92f,
        handlingStat = 0.90f,
        brakingStat = 0.89f,
        nitroStat = 0.90f,
        topSpeedKmh = 242f,
        accelRate = 9.8f,
        gripFactor = 1.12f,
        brakeRate = 20.5f,
        nitroPower = 1.22f,
        maxGears = 6,
        defaultPaintHex = 0xFFE6EBF5L,
        defaultAccentHex = 0xFFE51E2BL,
        description = "Closed-cockpit Le Mans prototype built for planted high-speed cornering."
    )

    val AUDI_90_QUATTRO = CarSpec(
        id = CarModelId.AUDI_90_QUATTRO,
        displayName = "1989 Audi 90 IMSA GTO",
        shortName = "AUDI 90 GTO",
        classLabel = "RIVAL CAR",
        price = 0,
        isFreeStarter = false,
        isOpponentOnly = true,
        speedStat = 0.82f,
        handlingStat = 0.84f,
        brakingStat = 0.80f,
        nitroStat = 0.78f,
        topSpeedKmh = 224f,
        accelRate = 8.8f,
        gripFactor = 1.04f,
        brakeRate = 18.0f,
        nitroPower = 1.19f,
        maxGears = 5,
        defaultPaintHex = 0xFFF2F4F8L,
        defaultAccentHex = 0xFFE01F26L,
        description = "Legendary flared widebody Quattro turbo icon driven by your race rival."
    )

    val FERRARI_SF26 = CarSpec(
        id = CarModelId.FERRARI_SF26,
        displayName = "2026 Ferrari SF-26",
        shortName = "FERRARI SF-26",
        classLabel = "F1 SPECIAL",
        price = 0,
        isFreeStarter = true,
        isOpponentOnly = false,
        speedStat = 0.98f,
        handlingStat = 0.98f,
        brakingStat = 0.96f,
        nitroStat = 0.94f,
        topSpeedKmh = 258f,
        accelRate = 10.8f,
        gripFactor = 1.20f,
        brakeRate = 22.5f,
        nitroPower = 1.23f,
        maxGears = 7,
        defaultPaintHex = 0xFFDC0000L,
        defaultAccentHex = 0xFFF5F7FAL,
        description = "2026 Scuderia Ferrari Formula 1 open-wheel racer with halo, DRS wing, and Rosso Corsa aero."
    )

    val APEX_HYPER_V12 = CarSpec(
        id = CarModelId.APEX_HYPER_V12,
        displayName = "Apex Hyper V12",
        shortName = "APEX V12",
        classLabel = "HYPERCAR",
        price = 0,
        isFreeStarter = true,
        isOpponentOnly = false,
        speedStat = 0.96f,
        handlingStat = 0.93f,
        brakingStat = 0.92f,
        nitroStat = 0.95f,
        topSpeedKmh = 252f,
        accelRate = 10.4f,
        gripFactor = 1.15f,
        brakeRate = 21.5f,
        nitroPower = 1.24f,
        maxGears = 7,
        defaultPaintHex = 0xFF00B894L,
        defaultAccentHex = 0xFF00E5FFL,
        description = "Sculpted wedge V12 hypercar with triple aero splitters, center-lock alloys, and jet-style dual exhausts."
    )

    val SHADOW_TRACK_RS = CarSpec(
        id = CarModelId.SHADOW_TRACK_RS,
        displayName = "Shadow Track RS",
        shortName = "SHADOW RS",
        classLabel = "TRACK SPEC",
        price = 0,
        isFreeStarter = true,
        isOpponentOnly = false,
        speedStat = 0.91f,
        handlingStat = 0.95f,
        brakingStat = 0.94f,
        nitroStat = 0.89f,
        topSpeedKmh = 240f,
        accelRate = 9.7f,
        gripFactor = 1.18f,
        brakeRate = 22.0f,
        nitroPower = 1.22f,
        maxGears = 6,
        defaultPaintHex = 0xFF1F2738L,
        defaultAccentHex = 0xFFFF9F1CL,
        description = "Stealth widebody track coupe featuring a roof snorkel scoop, aggressive louver vents, and twin-element GT wing."
    )

    val DRIFT_KING_SR = CarSpec(
        id = CarModelId.DRIFT_KING_SR,
        displayName = "Drift King SR",
        shortName = "DRIFT SR",
        classLabel = "DRIFT SPEC",
        price = 0,
        isFreeStarter = true,
        isOpponentOnly = false,
        speedStat = 0.85f,
        handlingStat = 0.92f,
        brakingStat = 0.84f,
        nitroStat = 0.93f,
        topSpeedKmh = 230f,
        accelRate = 9.3f,
        gripFactor = 0.96f,
        brakeRate = 19.0f,
        nitroPower = 1.25f,
        maxGears = 6,
        defaultPaintHex = 0xFFFF5E14L,
        defaultAccentHex = 0xFFF5F8FFL,
        description = "Tuned street-drift coupe built with ultra-wide rear arches, aggressive angle lock, and snappy turbo spool."
    )

    val TITAN_PROTOTYPE = CarSpec(
        id = CarModelId.TITAN_PROTOTYPE,
        displayName = "Titan Le Mans P1",
        shortName = "TITAN P1",
        classLabel = "PROTOTYPE",
        price = 0,
        isFreeStarter = true,
        isOpponentOnly = false,
        speedStat = 0.97f,
        handlingStat = 0.96f,
        brakingStat = 0.95f,
        nitroStat = 0.92f,
        topSpeedKmh = 255f,
        accelRate = 10.5f,
        gripFactor = 1.19f,
        brakeRate = 22.2f,
        nitroPower = 1.23f,
        maxGears = 7,
        defaultPaintHex = 0xFFFFB800L,
        defaultAccentHex = 0xFF121826L,
        description = "Endurance LMP1 prototype with teardrop bubble cockpit, dorsal shark fin, and full-width carbon diffuser."
    )

    val CUSTOM_GLB = CarSpec(
        id = CarModelId.CUSTOM_GLB,
        displayName = "Custom GLB Car",
        shortName = "CUSTOM GLB",
        classLabel = "IMPORTED 3D",
        price = 0,
        isFreeStarter = true,
        isOpponentOnly = false,
        speedStat = 0.88f,
        handlingStat = 0.88f,
        brakingStat = 0.86f,
        nitroStat = 0.88f,
        topSpeedKmh = 235f,
        accelRate = 9.4f,
        gripFactor = 1.08f,
        brakeRate = 19.5f,
        nitroPower = 1.22f,
        maxGears = 6,
        defaultPaintHex = 0xFF00D4FFL,
        defaultAccentHex = 0xFFFFC71FL,
        description = "Your imported .GLB / .OBJ 3D car model ready for garage preview and racing."
    )

    val allCars: List<CarSpec> = listOf(
        FERRARI_SF26,
        APEX_HYPER_V12,
        TITAN_PROTOTYPE,
        SHADOW_TRACK_RS,
        DRIFT_KING_SR,
        MUSTANG_GT3,
        AUDI_R8C,
        CUSTOM_GLB,
        AUDI_90_QUATTRO
    )

    fun get(id: CarModelId): CarSpec = when (id) {
        CarModelId.FERRARI_SF26 -> FERRARI_SF26
        CarModelId.APEX_HYPER_V12 -> APEX_HYPER_V12
        CarModelId.TITAN_PROTOTYPE -> TITAN_PROTOTYPE
        CarModelId.SHADOW_TRACK_RS -> SHADOW_TRACK_RS
        CarModelId.DRIFT_KING_SR -> DRIFT_KING_SR
        CarModelId.MUSTANG_GT3 -> MUSTANG_GT3
        CarModelId.AUDI_R8C -> AUDI_R8C
        CarModelId.CUSTOM_GLB -> CUSTOM_GLB
        CarModelId.AUDI_90_QUATTRO -> AUDI_90_QUATTRO
    }
}

enum class WheelStyle(val label: String) {
    SPORT_5("5-Spoke"),
    GT_MULTI("GT Mesh"),
    TURBOFAN("Turbofan"),
    GOLD_DISH("Gold Dish"),
    CARBON_AERO("Carbon")
}

enum class SpoilerStyle(val label: String) {
    GT3_SWAN("GT3 Wing"),
    LOW_LIP("Low Lip"),
    TWIN_DECK("Twin Wing"),
    STOCK("Stock"),
    NONE("Clean")
}

enum class NeonColor(val label: String, val hex: Long) {
    OFF("Off", 0x00000000L),
    ELECTRIC_BLUE("Blue", 0xFF0088FFL),
    CYAN("Cyan", 0xFF00F0FFL),
    GOLD("Gold", 0xFFFFC71FL),
    CRIMSON("Red", 0xFFFF2A3AL),
    LIME("Lime", 0xFF39FF5AL),
    VIOLET("Violet", 0xFFB044FFL)
}

@Immutable
data class PaintSwatch(val name: String, val hex: Long, val accentHex: Long)

object PaintPalette {
    val swatches = listOf(
        PaintSwatch("Electric Blue", 0xFF0A6BFFL, 0xFFFFC71FL),
        PaintSwatch("Crimson Red", 0xFFE51E2BL, 0xFFFFFFFFL),
        PaintSwatch("Solar Gold", 0xFFFFB800L, 0xFF141824L),
        PaintSwatch("Pearl White", 0xFFF2F5FAL, 0xFFE51E2BL),
        PaintSwatch("Hyper Purple", 0xFF8B2CF5L, 0xFF00E8FFL),
        PaintSwatch("Emerald GT", 0xFF0FB857L, 0xFFFFEA52L),
        PaintSwatch("Sunset Orange", 0xFFFF6A00L, 0xFF181C26L),
        PaintSwatch("Stealth Carbon", 0xFF212633L, 0xFF00E8FFL)
    )
}

@Immutable
data class CarCustomization(
    val paintHex: Long = 0xFF0A6BFFL,
    val accentHex: Long = 0xFFFFC71FL,
    val wheelStyle: WheelStyle = WheelStyle.GT_MULTI,
    val spoilerStyle: SpoilerStyle = SpoilerStyle.GT3_SWAN,
    val neonColor: NeonColor = NeonColor.OFF,
    val plateText: String = "LEGEND"
)

enum class TrackId(
    val title: String,
    val subtitle: String,
    val isNight: Boolean,
    val isSunset: Boolean,
    val goldTimeMs: Long
) {
    COASTAL_CITY("Coastal City", "Wide Sunny Skyline Loop", false, false, 68_000L),
    SUNSET_HARBOR("Sunset Harbor", "Golden Bridge Circuit", false, true, 72_000L),
    NEON_METROPOLIS("Neon Metro", "Midnight Tower Run", true, false, 70_000L)
}

enum class ControlScheme(val label: String) {
    WHEEL("Steering Wheel"),
    ARROWS("Arrow Buttons")
}

enum class CameraMode(val label: String) {
    CHASE("Chase"),
    FAR("Far Chase"),
    HOOD("Hood Cam")
}

enum class RaceMode(val label: String, val isOnline: Boolean, val isSolo: Boolean = false) {
    OFFLINE_AI("OFFLINE AI", false, false),
    ONLINE_HOST("ROOM HOST", true, false),
    ONLINE_CLIENT("ROOM JOIN", true, false),
    ONLINE_MATCH("ONLINE MATCH", true, false),
    TIME_TRIAL("TIME TRIAL", false, true),
    DRIFT_MODE("DRIFT ZONE", false, true),
    FREE_DRIVE("FREE DRIVE", false, true)
}

@Immutable
data class GameSettings(
    val soundEnabled: Boolean = true,
    val engineAudioEnabled: Boolean = true,
    val controlScheme: ControlScheme = ControlScheme.WHEEL,
    val lapCount: Int = 1,
    val cameraMode: CameraMode = CameraMode.CHASE,
    val selectedTrack: TrackId = TrackId.COASTAL_CITY
)

@Immutable
data class PlayerProfile(
    val coins: Int = 5000,
    val ownedCars: Set<CarModelId> = setOf(
        CarModelId.FERRARI_SF26,
        CarModelId.APEX_HYPER_V12,
        CarModelId.TITAN_PROTOTYPE,
        CarModelId.SHADOW_TRACK_RS,
        CarModelId.DRIFT_KING_SR,
        CarModelId.MUSTANG_GT3,
        CarModelId.CUSTOM_GLB
    ),
    val selectedCar: CarModelId = CarModelId.FERRARI_SF26,
    val customizations: Map<CarModelId, CarCustomization> = mapOf(
        CarModelId.FERRARI_SF26 to CarCustomization(
            paintHex = CarCatalog.FERRARI_SF26.defaultPaintHex,
            accentHex = CarCatalog.FERRARI_SF26.defaultAccentHex,
            wheelStyle = WheelStyle.CARBON_AERO,
            spoilerStyle = SpoilerStyle.GT3_SWAN,
            neonColor = NeonColor.OFF,
            plateText = "SF26"
        ),
        CarModelId.APEX_HYPER_V12 to CarCustomization(
            paintHex = CarCatalog.APEX_HYPER_V12.defaultPaintHex,
            accentHex = CarCatalog.APEX_HYPER_V12.defaultAccentHex,
            wheelStyle = WheelStyle.CARBON_AERO,
            spoilerStyle = SpoilerStyle.TWIN_DECK,
            neonColor = NeonColor.OFF,
            plateText = "APEX12"
        ),
        CarModelId.TITAN_PROTOTYPE to CarCustomization(
            paintHex = CarCatalog.TITAN_PROTOTYPE.defaultPaintHex,
            accentHex = CarCatalog.TITAN_PROTOTYPE.defaultAccentHex,
            wheelStyle = WheelStyle.GOLD_DISH,
            spoilerStyle = SpoilerStyle.GT3_SWAN,
            neonColor = NeonColor.OFF,
            plateText = "TITAN1"
        ),
        CarModelId.SHADOW_TRACK_RS to CarCustomization(
            paintHex = CarCatalog.SHADOW_TRACK_RS.defaultPaintHex,
            accentHex = CarCatalog.SHADOW_TRACK_RS.defaultAccentHex,
            wheelStyle = WheelStyle.GT_MULTI,
            spoilerStyle = SpoilerStyle.TWIN_DECK,
            neonColor = NeonColor.OFF,
            plateText = "SHDWRS"
        ),
        CarModelId.DRIFT_KING_SR to CarCustomization(
            paintHex = CarCatalog.DRIFT_KING_SR.defaultPaintHex,
            accentHex = CarCatalog.DRIFT_KING_SR.defaultAccentHex,
            wheelStyle = WheelStyle.SPORT_5,
            spoilerStyle = SpoilerStyle.GT3_SWAN,
            neonColor = NeonColor.OFF,
            plateText = "DRFTKR"
        ),
        CarModelId.MUSTANG_GT3 to CarCustomization(
            paintHex = CarCatalog.MUSTANG_GT3.defaultPaintHex,
            accentHex = CarCatalog.MUSTANG_GT3.defaultAccentHex,
            wheelStyle = WheelStyle.GT_MULTI,
            spoilerStyle = SpoilerStyle.GT3_SWAN,
            neonColor = NeonColor.OFF,
            plateText = "GT3PRO"
        ),
        CarModelId.AUDI_R8C to CarCustomization(
            paintHex = CarCatalog.AUDI_R8C.defaultPaintHex,
            accentHex = CarCatalog.AUDI_R8C.defaultAccentHex,
            wheelStyle = WheelStyle.CARBON_AERO,
            spoilerStyle = SpoilerStyle.TWIN_DECK,
            neonColor = NeonColor.OFF,
            plateText = "R8C99"
        ),
        CarModelId.CUSTOM_GLB to CarCustomization(
            paintHex = CarCatalog.CUSTOM_GLB.defaultPaintHex,
            accentHex = CarCatalog.CUSTOM_GLB.defaultAccentHex,
            wheelStyle = WheelStyle.CARBON_AERO,
            spoilerStyle = SpoilerStyle.NONE,
            neonColor = NeonColor.OFF,
            plateText = "GLBPRO"
        ),
        CarModelId.AUDI_90_QUATTRO to CarCustomization(
            paintHex = CarCatalog.AUDI_90_QUATTRO.defaultPaintHex,
            accentHex = CarCatalog.AUDI_90_QUATTRO.defaultAccentHex,
            wheelStyle = WheelStyle.TURBOFAN,
            spoilerStyle = SpoilerStyle.GT3_SWAN,
            neonColor = NeonColor.OFF,
            plateText = "QUATRO"
        )
    ),
    val bestTimesMs: Map<TrackId, Long> = emptyMap(),
    val wins: Int = 0,
    val races: Int = 0,
    val lastDailyBonusEpochDay: Long = 0L,
    val settings: GameSettings = GameSettings()
) {
    fun customizationFor(carId: CarModelId): CarCustomization {
        return customizations[carId] ?: CarCustomization(
            paintHex = CarCatalog.get(carId).defaultPaintHex,
            accentHex = CarCatalog.get(carId).defaultAccentHex
        )
    }
}

sealed interface GameScreen {
    data object Home : GameScreen
    data object Garage : GameScreen
    data class ModifyCar(val carId: CarModelId) : GameScreen
    data object SelectMode : GameScreen
    data object CreateRoom : GameScreen
    data object JoinRoom : GameScreen
    data object LocalMatch : GameScreen
    data class Race(
        val mode: RaceMode,
        val trackId: TrackId,
        val roomCode: String? = null,
        val lapCount: Int? = null,
        val opponent: OnlineOpponentInfo? = null,
        val isHost: Boolean = true
    ) : GameScreen
    data class Finish(val result: RaceResult) : GameScreen
    data object Settings : GameScreen
}

@Immutable
data class RaceResult(
    val playerTimeMs: Long,
    val opponentTimeMs: Long,
    val playerWon: Boolean,
    val trackId: TrackId,
    val mode: RaceMode,
    val coinsEarned: Int,
    val winBonus: Int,
    val fastLapBonus: Int,
    val playerCarId: CarModelId,
    val opponentCarId: CarModelId,
    val opponentLabel: String,
    val topSpeedReached: Int,
    val driftScore: Int = 0,
    val isSoloMode: Boolean = false
)

@Immutable
data class MiniMapPoint(val x: Float, val y: Float)

@Immutable
data class HudSnapshot(
    val position: Int = 1,
    val totalCars: Int = 2,
    val lap: Int = 1,
    val totalLaps: Int = 1,
    val raceTimeMs: Long = 0L,
    val speedKmh: Int = 0,
    val gear: Int = 1,
    val rpmNorm: Float = 0.1f,
    val driftAngleDeg: Float = 0f,
    val driftScore: Int = 0,
    val activeDriftPts: Int = 0,
    val targetTimeMs: Long = 0L,
    val surfaceLabel: String = "ASPHALT",
    val nitroCharge: Float = 0.65f,
    val nitroActive: Boolean = false,
    val countdownLabel: String? = "3",
    val steeringNormalized: Float = 0f,
    val isBraking: Boolean = false,
    val isPaused: Boolean = false,
    val miniMapTrack: List<MiniMapPoint> = emptyList(),
    val playerMapPos: MiniMapPoint = MiniMapPoint(0.5f, 0.5f),
    val opponentMapPos: MiniMapPoint = MiniMapPoint(0.5f, 0.5f),
    val cameraMode: CameraMode = CameraMode.CHASE,
    val raceProgress: Float = 0f,
    val wrongWay: Boolean = false,
    val collisionFlash: Float = 0f,
    val isOnlinePeerConnected: Boolean = false,
    val waitingForRival: Boolean = false,
    val opponentLabel: String = "AI"
)

@Immutable
data class OnlineOpponentInfo(
    val uid: String = "",
    val displayName: String = "RIVAL",
    val carId: CarModelId = CarModelId.MUSTANG_GT3,
    val paintHex: Long = CarCatalog.MUSTANG_GT3.defaultPaintHex,
    val accentHex: Long = CarCatalog.MUSTANG_GT3.defaultAccentHex
)

@Immutable
data class NetworkPeerState(
    val active: Boolean = false,
    val roomCode: String = "",
    val statusText: String = "Idle",
    val isConnected: Boolean = false,
    val isHost: Boolean = false,
    val isSearching: Boolean = false,
    val errorText: String? = null,
    val trackId: TrackId = TrackId.COASTAL_CITY,
    val lapCount: Int = 1,
    val startAtEpochMs: Long = 0L,
    val opponent: OnlineOpponentInfo? = null
)

data class RemoteCarPose(
    val progress: Float = 0f,
    val lateral: Float = 0f,
    val speed: Float = 0f,
    val steering: Float = 0f,
    val nitro: Boolean = false,
    val braking: Boolean = false,
    val lap: Int = 1,
    val ready: Boolean = false,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L,
    val carId: CarModelId = CarModelId.MUSTANG_GT3,
    val paintHex: Long = CarCatalog.MUSTANG_GT3.defaultPaintHex,
    val accentHex: Long = CarCatalog.MUSTANG_GT3.defaultAccentHex,
    val receivedAtMs: Long = 0L,
    val serverTimestampMs: Long = 0L
)

fun formatRaceTime(timeMs: Long): String {
    val clamped = timeMs.coerceAtLeast(0L)
    val minutes = clamped / 60_000L
    val seconds = (clamped % 60_000L) / 1_000L
    val hundredths = (clamped % 1_000L) / 10L
    return String.format("%02d:%02d.%02d", minutes, seconds, hundredths)
}
