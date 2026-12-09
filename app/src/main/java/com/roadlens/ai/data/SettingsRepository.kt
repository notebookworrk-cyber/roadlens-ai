package com.roadlens.ai.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "roadlens_settings")

enum class PerformanceMode(val label: String, val processingWidth: Int, val videoSampleIntervalMs: Long) {
    PERFORMANCE("Performance", 640, 1000),
    BALANCED("Balanced", 960, 500),
    ACCURACY("Accuracy", 1280, 250),
}

data class RoadLensSettings(
    val performanceMode: PerformanceMode = PerformanceMode.BALANCED,
    val detectionSensitivity: Float = 0.35f,
    val showMasks: Boolean = true,
    val showBoxes: Boolean = true,
    val showTrackIds: Boolean = true,
    val showPlates: Boolean = true,
    val showTrails: Boolean = false,
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<RoadLensSettings> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it.toSettings() }

    suspend fun update(transform: (RoadLensSettings) -> RoadLensSettings) {
        dataStore.edit { prefs ->
            prefs.write(transform(prefs.toSettings()))
        }
    }

    private object Keys {
        val MODE = stringPreferencesKey("performance_mode")
        val SENSITIVITY = floatPreferencesKey("detection_sensitivity")
        val SHOW_MASKS = booleanPreferencesKey("show_masks")
        val SHOW_BOXES = booleanPreferencesKey("show_boxes")
        val SHOW_IDS = booleanPreferencesKey("show_track_ids")
        val SHOW_PLATES = booleanPreferencesKey("show_plates")
        val SHOW_TRAILS = booleanPreferencesKey("show_trails")
    }

    private fun Preferences.toSettings(): RoadLensSettings = RoadLensSettings(
        performanceMode = runCatching { PerformanceMode.valueOf(this[Keys.MODE] ?: PerformanceMode.BALANCED.name) }
            .getOrDefault(PerformanceMode.BALANCED),
        detectionSensitivity = this[Keys.SENSITIVITY] ?: 0.35f,
        showMasks = this[Keys.SHOW_MASKS] ?: true,
        showBoxes = this[Keys.SHOW_BOXES] ?: true,
        showTrackIds = this[Keys.SHOW_IDS] ?: true,
        showPlates = this[Keys.SHOW_PLATES] ?: true,
        showTrails = this[Keys.SHOW_TRAILS] ?: false,
    )

    private fun androidx.datastore.preferences.core.MutablePreferences.write(settings: RoadLensSettings) {
        this[Keys.MODE] = settings.performanceMode.name
        this[Keys.SENSITIVITY] = settings.detectionSensitivity
        this[Keys.SHOW_MASKS] = settings.showMasks
        this[Keys.SHOW_BOXES] = settings.showBoxes
        this[Keys.SHOW_IDS] = settings.showTrackIds
        this[Keys.SHOW_PLATES] = settings.showPlates
        this[Keys.SHOW_TRAILS] = settings.showTrails
    }
}
