package com.airscroll.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.airscroll.app.tracking.EngineMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.airScrollDataStore: DataStore<Preferences> by preferencesDataStore(name = "airscroll_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val USE_FRONT_CAMERA = booleanPreferencesKey("use_front_camera")
        val PINCH_THRESHOLD = floatPreferencesKey("pinch_threshold")
        val SWIPE_DISTANCE = floatPreferencesKey("swipe_distance")
        val SWIPE_DURATION_MS = longPreferencesKey("swipe_duration_ms")
        val COOLDOWN_MS = longPreferencesKey("cooldown_ms")
        val SWIPE_DOWN_ENABLED = booleanPreferencesKey("swipe_down_enabled")
        val SWIPE_HORIZONTAL_ENABLED = booleanPreferencesKey("swipe_horizontal_enabled")
        val PLAY_PAUSE_ENABLED = booleanPreferencesKey("play_pause_enabled")
        val LIKE_ENABLED = booleanPreferencesKey("like_enabled")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val VISUAL_PULSE = booleanPreferencesKey("visual_pulse")
        val PER_APP_FILTER_ENABLED = booleanPreferencesKey("per_app_filter_enabled")
        val ALLOWED_PACKAGES = stringSetPreferencesKey("allowed_packages")
        val ENGINE_MODE = stringPreferencesKey("engine_mode")
        val FPS_CAP = intPreferencesKey("fps_cap")
        val LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
    }

    val settings: Flow<GestureSettings> = context.airScrollDataStore.data
        .catch { ex ->
            if (ex is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw ex
            }
        }
        .map { prefs -> readSettings(prefs) }

    private fun readSettings(prefs: Preferences): GestureSettings {
        val engineName = prefs[Keys.ENGINE_MODE]
        val engineMode = EngineMode.entries.firstOrNull { it.name == engineName } ?: EngineMode.AUTO
        return GestureSettings(
            useFrontCamera = prefs[Keys.USE_FRONT_CAMERA] ?: true,
            pinchThreshold = prefs[Keys.PINCH_THRESHOLD] ?: 0.40f,
            swipeDistance = prefs[Keys.SWIPE_DISTANCE] ?: 0.075f,
            swipeDurationMs = prefs[Keys.SWIPE_DURATION_MS] ?: 125L,
            cooldownMs = prefs[Keys.COOLDOWN_MS] ?: 420L,
            swipeDownEnabled = prefs[Keys.SWIPE_DOWN_ENABLED] ?: true,
            swipeHorizontalEnabled = prefs[Keys.SWIPE_HORIZONTAL_ENABLED] ?: true,
            playPauseEnabled = prefs[Keys.PLAY_PAUSE_ENABLED] ?: true,
            likeEnabled = prefs[Keys.LIKE_ENABLED] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            visualPulseFeedback = prefs[Keys.VISUAL_PULSE] ?: true,
            perAppFilterEnabled = prefs[Keys.PER_APP_FILTER_ENABLED] ?: true,
            allowedPackages = prefs[Keys.ALLOWED_PACKAGES] ?: GestureSettings.DEFAULT_ALLOWED_PACKAGES,
            engineMode = engineMode,
            fpsCap = prefs[Keys.FPS_CAP] ?: 0,
            liquidGlassEnabled = prefs[Keys.LIQUID_GLASS_ENABLED] ?: true,
            reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false
        )
    }

    suspend fun update(transform: (GestureSettings) -> GestureSettings) {
        context.airScrollDataStore.edit { prefs ->
            val current = readSettings(prefs)
            val next = transform(current)
            prefs[Keys.USE_FRONT_CAMERA] = next.useFrontCamera
            prefs[Keys.PINCH_THRESHOLD] = next.pinchThreshold
            prefs[Keys.SWIPE_DISTANCE] = next.swipeDistance
            prefs[Keys.SWIPE_DURATION_MS] = next.swipeDurationMs
            prefs[Keys.COOLDOWN_MS] = next.cooldownMs
            prefs[Keys.SWIPE_DOWN_ENABLED] = next.swipeDownEnabled
            prefs[Keys.SWIPE_HORIZONTAL_ENABLED] = next.swipeHorizontalEnabled
            prefs[Keys.PLAY_PAUSE_ENABLED] = next.playPauseEnabled
            prefs[Keys.LIKE_ENABLED] = next.likeEnabled
            prefs[Keys.HAPTIC_FEEDBACK] = next.hapticFeedback
            prefs[Keys.VISUAL_PULSE] = next.visualPulseFeedback
            prefs[Keys.PER_APP_FILTER_ENABLED] = next.perAppFilterEnabled
            prefs[Keys.ALLOWED_PACKAGES] = next.allowedPackages
            prefs[Keys.ENGINE_MODE] = next.engineMode.name
            prefs[Keys.FPS_CAP] = next.fpsCap
            prefs[Keys.LIQUID_GLASS_ENABLED] = next.liquidGlassEnabled
            prefs[Keys.REDUCE_TRANSPARENCY] = next.reduceTransparency
        }
    }

    suspend fun togglePackage(packageName: String) {
        update { current ->
            val updated = current.allowedPackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            current.copy(allowedPackages = updated)
        }
    }

    suspend fun resetDefaults() {
        context.airScrollDataStore.edit { it.clear() }
    }
}
