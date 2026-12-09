package ai.roadlens.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "roadlens_settings")

/** Performance modes (D13): resolution + stride + delegate presets. */
enum class PerformanceMode { PERFORMANCE, BALANCED, ACCURACY }

/**
 * Settings backed by DataStore Preferences — the real store behind the
 * Settings screen. Names match the mission brief; defaults are the
 * Balanced-mode values from D13 (416 px input).
 */
class SettingsRepository(context: Context) {

    private val store = context.dataStore

    companion object {
        private val KEY_RESOLUTION = intPreferencesKey("inference_resolution")
        private val KEY_PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        private val KEY_DETECTION_THRESHOLD = floatPreferencesKey("detection_threshold")
        private val KEY_OVERLAY_BOXES = booleanPreferencesKey("overlay_boxes")
        private val KEY_OVERLAY_MASKS = booleanPreferencesKey("overlay_masks")
        private val KEY_OVERLAY_IDS = booleanPreferencesKey("overlay_ids")
        private val KEY_OVERLAY_PLATES = booleanPreferencesKey("overlay_plates")
        private val KEY_AUTO_EXPIRE_DAYS = intPreferencesKey("auto_expire_days")
    }

    val inferenceResolution: Flow<Int> =
        store.data.map { it[KEY_RESOLUTION] ?: 416 }

    val performanceMode: Flow<PerformanceMode> =
        store.data.map { prefs ->
            runCatching { PerformanceMode.valueOf(prefs[KEY_PERFORMANCE_MODE] ?: "BALANCED") }
                .getOrDefault(PerformanceMode.BALANCED)
        }

    val detectionThreshold: Flow<Float> =
        store.data.map { it[KEY_DETECTION_THRESHOLD] ?: 0.50f }

    val overlayBoxes: Flow<Boolean> = store.data.map { it[KEY_OVERLAY_BOXES] ?: true }
    val overlayMasks: Flow<Boolean> = store.data.map { it[KEY_OVERLAY_MASKS] ?: true }
    val overlayIds: Flow<Boolean> = store.data.map { it[KEY_OVERLAY_IDS] ?: true }
    val overlayPlates: Flow<Boolean> = store.data.map { it[KEY_OVERLAY_PLATES] ?: true }

    /** Session auto-expiry (D8): delete sessions older than this many days. 0 = never. */
    val autoExpireDays: Flow<Int> = store.data.map { it[KEY_AUTO_EXPIRE_DAYS] ?: 30 }

    suspend fun setInferenceResolution(px: Int) {
        require(px in setOf(320, 416, 640)) { "Resolution must be 320, 416 or 640" }
        store.edit { it[KEY_RESOLUTION] = px }
    }

    suspend fun setPerformanceMode(mode: PerformanceMode) {
        store.edit { it[KEY_PERFORMANCE_MODE] = mode.name }
    }

    suspend fun setDetectionThreshold(value: Float) {
        require(value in 0.25f..0.75f) { "Threshold must be 0.25–0.75" }
        store.edit { it[KEY_DETECTION_THRESHOLD] = value }
    }

    suspend fun setOverlayBoxes(enabled: Boolean) = store.edit { it[KEY_OVERLAY_BOXES] = enabled }
    suspend fun setOverlayMasks(enabled: Boolean) = store.edit { it[KEY_OVERLAY_MASKS] = enabled }
    suspend fun setOverlayIds(enabled: Boolean) = store.edit { it[KEY_OVERLAY_IDS] = enabled }
    suspend fun setOverlayPlates(enabled: Boolean) = store.edit { it[KEY_OVERLAY_PLATES] = enabled }

    suspend fun setAutoExpireDays(days: Int) {
        require(days in setOf(0, 7, 30, 90)) { "Auto-expire must be 0, 7, 30 or 90 days" }
        store.edit { it[KEY_AUTO_EXPIRE_DAYS] = days }
    }
}
