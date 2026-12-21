package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.CameraMode
import com.example.model.CarCatalog
import com.example.model.CarCustomization
import com.example.model.CarModelId
import com.example.model.ControlScheme
import com.example.model.GameSettings
import com.example.model.NeonColor
import com.example.model.PlayerProfile
import com.example.model.SpoilerStyle
import com.example.model.TrackId
import com.example.model.WheelStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class GameRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<PlayerProfile> = _profile.asStateFlow()

    private fun loadProfile(): PlayerProfile {
        val coins = prefs.getInt(KEY_COINS, 5000)
        val ownedRaw = prefs.getStringSet(KEY_OWNED_CARS, setOf(CarModelId.FERRARI_SF26.key, CarModelId.MUSTANG_GT3.key))
            ?: setOf(CarModelId.FERRARI_SF26.key, CarModelId.MUSTANG_GT3.key)
        val owned = ownedRaw.map { CarModelId.fromKey(it) }
            .filter { !CarCatalog.get(it).isOpponentOnly }
            .toMutableSet()
            .apply {
                add(CarModelId.MUSTANG_GT3)
                add(CarModelId.FERRARI_SF26)
                add(CarModelId.APEX_HYPER_V12)
                add(CarModelId.TITAN_PROTOTYPE)
                add(CarModelId.SHADOW_TRACK_RS)
                add(CarModelId.DRIFT_KING_SR)
                add(CarModelId.CUSTOM_GLB)
            }

        val selected = CarModelId.fromKey(prefs.getString(KEY_SELECTED_CAR, CarModelId.FERRARI_SF26.key))
            .takeIf { it in owned } ?: CarModelId.FERRARI_SF26

        val customizations = CarModelId.entries.associateWith { carId ->
            val spec = CarCatalog.get(carId)
            val prefix = "cust_${carId.key}_"
            val paint = prefs.getLong(prefix + "paint", spec.defaultPaintHex)
            val accent = prefs.getLong(prefix + "accent", spec.defaultAccentHex)
            val wheelName = prefs.getString(prefix + "wheel", null)
            val spoilerName = prefs.getString(prefix + "spoiler", null)
            val defaultWheel = when (carId) {
                CarModelId.FERRARI_SF26 -> WheelStyle.CARBON_AERO
                CarModelId.APEX_HYPER_V12 -> WheelStyle.CARBON_AERO
                CarModelId.TITAN_PROTOTYPE -> WheelStyle.GOLD_DISH
                CarModelId.SHADOW_TRACK_RS -> WheelStyle.GT_MULTI
                CarModelId.DRIFT_KING_SR -> WheelStyle.SPORT_5
                CarModelId.MUSTANG_GT3 -> WheelStyle.GT_MULTI
                CarModelId.AUDI_R8C -> WheelStyle.CARBON_AERO
                CarModelId.CUSTOM_GLB -> WheelStyle.CARBON_AERO
                CarModelId.AUDI_90_QUATTRO -> WheelStyle.TURBOFAN
            }
            val defaultSpoiler = when (carId) {
                CarModelId.AUDI_R8C, CarModelId.APEX_HYPER_V12, CarModelId.SHADOW_TRACK_RS -> SpoilerStyle.TWIN_DECK
                CarModelId.CUSTOM_GLB -> SpoilerStyle.NONE
                else -> SpoilerStyle.GT3_SWAN
            }
            // One-time cleanup so upgraded players lose the harsh legacy red underglow default
            if (!prefs.getBoolean("neon_clean_default_v2", false)) {
                prefs.edit()
                    .putBoolean("neon_clean_default_v2", true)
                    .remove("cust_${CarModelId.FERRARI_SF26.key}_neon")
                    .remove("cust_${CarModelId.MUSTANG_GT3.key}_neon")
                    .remove("cust_${CarModelId.AUDI_R8C.key}_neon")
                    .remove("cust_${CarModelId.CUSTOM_GLB.key}_neon")
                    .apply()
            }
            val neonNameClean = prefs.getString(prefix + "neon", null)
            val defaultNeon = NeonColor.OFF
            val defaultPlate = when (carId) {
                CarModelId.FERRARI_SF26 -> "SF26"
                CarModelId.APEX_HYPER_V12 -> "APEX12"
                CarModelId.TITAN_PROTOTYPE -> "TITAN1"
                CarModelId.SHADOW_TRACK_RS -> "SHDWRS"
                CarModelId.DRIFT_KING_SR -> "DRFTKR"
                CarModelId.MUSTANG_GT3 -> "GT3PRO"
                CarModelId.AUDI_R8C -> "R8C99"
                CarModelId.CUSTOM_GLB -> "GLBPRO"
                CarModelId.AUDI_90_QUATTRO -> "QUATRO"
            }
            CarCustomization(
                paintHex = paint,
                accentHex = accent,
                wheelStyle = wheelName?.let { runCatching { WheelStyle.valueOf(it) }.getOrNull() } ?: defaultWheel,
                spoilerStyle = spoilerName?.let { runCatching { SpoilerStyle.valueOf(it) }.getOrNull() } ?: defaultSpoiler,
                neonColor = neonNameClean?.let { runCatching { NeonColor.valueOf(it) }.getOrNull() } ?: defaultNeon,
                plateText = prefs.getString(prefix + "plate", defaultPlate) ?: defaultPlate
            )
        }

        val bestTimes = mutableMapOf<TrackId, Long>()
        TrackId.entries.forEach { track ->
            val t = prefs.getLong("best_${track.name}", 0L)
            if (t > 0L) bestTimes[track] = t
        }

        val settings = GameSettings(
            soundEnabled = prefs.getBoolean(KEY_SOUND, true),
            engineAudioEnabled = prefs.getBoolean(KEY_ENGINE_AUDIO, true),
            controlScheme = prefs.getString(KEY_CONTROL_SCHEME, null)
                ?.let { runCatching { ControlScheme.valueOf(it) }.getOrNull() } ?: ControlScheme.WHEEL,
            lapCount = prefs.getInt(KEY_LAP_COUNT, 1).coerceIn(1, 3),
            cameraMode = prefs.getString(KEY_CAMERA_MODE, null)
                ?.let { runCatching { CameraMode.valueOf(it) }.getOrNull() } ?: CameraMode.CHASE,
            selectedTrack = prefs.getString(KEY_TRACK, null)
                ?.let { runCatching { TrackId.valueOf(it) }.getOrNull() } ?: TrackId.COASTAL_CITY
        )

        return PlayerProfile(
            coins = coins,
            ownedCars = owned,
            selectedCar = selected,
            customizations = customizations,
            bestTimesMs = bestTimes,
            wins = prefs.getInt(KEY_WINS, 0),
            races = prefs.getInt(KEY_RACES, 0),
            lastDailyBonusEpochDay = prefs.getLong(KEY_DAILY_BONUS, 0L),
            settings = settings
        )
    }

    private fun saveCoins(coins: Int) {
        prefs.edit().putInt(KEY_COINS, coins).apply()
    }

    fun addCoins(amount: Int) {
        if (amount <= 0) return
        _profile.update { current ->
            val next = current.coins + amount
            saveCoins(next)
            current.copy(coins = next)
        }
    }

    fun claimBonusCoins(amount: Int): Boolean {
        val today = System.currentTimeMillis() / 86_400_000L
        val current = _profile.value
        if (current.lastDailyBonusEpochDay >= today) return false
        val nextCoins = current.coins + amount
        prefs.edit()
            .putInt(KEY_COINS, nextCoins)
            .putLong(KEY_DAILY_BONUS, today)
            .apply()
        _profile.value = current.copy(coins = nextCoins, lastDailyBonusEpochDay = today)
        return true
    }

    fun canClaimDailyBonus(): Boolean {
        val today = System.currentTimeMillis() / 86_400_000L
        return _profile.value.lastDailyBonusEpochDay < today
    }

    fun purchaseCar(carId: CarModelId): Boolean {
        val spec = CarCatalog.get(carId)
        val current = _profile.value
        if (spec.isOpponentOnly || carId in current.ownedCars || current.coins < spec.price) {
            return false
        }
        val nextCoins = current.coins - spec.price
        val nextOwned = current.ownedCars + carId
        prefs.edit()
            .putInt(KEY_COINS, nextCoins)
            .putStringSet(KEY_OWNED_CARS, nextOwned.map { it.key }.toSet())
            .putString(KEY_SELECTED_CAR, carId.key)
            .apply()
        _profile.value = current.copy(
            coins = nextCoins,
            ownedCars = nextOwned,
            selectedCar = carId
        )
        return true
    }

    fun selectCar(carId: CarModelId) {
        val current = _profile.value
        if (carId !in current.ownedCars || CarCatalog.get(carId).isOpponentOnly) return
        prefs.edit().putString(KEY_SELECTED_CAR, carId.key).apply()
        _profile.value = current.copy(selectedCar = carId)
    }

    fun saveCustomization(carId: CarModelId, customization: CarCustomization) {
        val cleanPlate = customization.plateText.uppercase()
            .filter { it.isLetterOrDigit() || it == ' ' || it == '-' }
            .take(8)
            .ifBlank { "LEGEND" }
        val sanitized = customization.copy(plateText = cleanPlate)
        val prefix = "cust_${carId.key}_"
        prefs.edit()
            .putLong(prefix + "paint", sanitized.paintHex)
            .putLong(prefix + "accent", sanitized.accentHex)
            .putString(prefix + "wheel", sanitized.wheelStyle.name)
            .putString(prefix + "spoiler", sanitized.spoilerStyle.name)
            .putString(prefix + "neon", sanitized.neonColor.name)
            .putString(prefix + "plate", sanitized.plateText)
            .apply()
        _profile.update { current ->
            current.copy(customizations = current.customizations + (carId to sanitized))
        }
    }

    fun recordRaceResult(trackId: TrackId, timeMs: Long, won: Boolean, coinsEarned: Int) {
        val current = _profile.value
        val prevBest = current.bestTimesMs[trackId]
        val newBestMap = if (prevBest == null || (timeMs > 0L && timeMs < prevBest)) {
            prefs.edit().putLong("best_${trackId.name}", timeMs).apply()
            current.bestTimesMs + (trackId to timeMs)
        } else {
            current.bestTimesMs
        }
        val nextCoins = current.coins + coinsEarned
        val nextWins = current.wins + if (won) 1 else 0
        val nextRaces = current.races + 1
        prefs.edit()
            .putInt(KEY_COINS, nextCoins)
            .putInt(KEY_WINS, nextWins)
            .putInt(KEY_RACES, nextRaces)
            .apply()
        _profile.value = current.copy(
            coins = nextCoins,
            bestTimesMs = newBestMap,
            wins = nextWins,
            races = nextRaces
        )
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val next = transform(_profile.value.settings)
        prefs.edit()
            .putBoolean(KEY_SOUND, next.soundEnabled)
            .putBoolean(KEY_ENGINE_AUDIO, next.engineAudioEnabled)
            .putString(KEY_CONTROL_SCHEME, next.controlScheme.name)
            .putInt(KEY_LAP_COUNT, next.lapCount)
            .putString(KEY_CAMERA_MODE, next.cameraMode.name)
            .putString(KEY_TRACK, next.selectedTrack.name)
            .apply()
        _profile.update { it.copy(settings = next) }
    }

    fun resetProgress() {
        prefs.edit().clear().apply()
        _profile.value = loadProfile()
    }

    companion object {
        private const val PREFS_NAME = "race_legends_prefs"
        private const val KEY_COINS = "coins"
        private const val KEY_OWNED_CARS = "owned_cars"
        private const val KEY_SELECTED_CAR = "selected_car"
        private const val KEY_WINS = "wins"
        private const val KEY_RACES = "races"
        private const val KEY_DAILY_BONUS = "daily_bonus_day"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_ENGINE_AUDIO = "engine_audio_enabled"
        private const val KEY_CONTROL_SCHEME = "control_scheme"
        private const val KEY_LAP_COUNT = "lap_count"
        private const val KEY_CAMERA_MODE = "camera_mode"
        private const val KEY_TRACK = "selected_track"
    }
}
