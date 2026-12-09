package ai.roadlens

import android.app.Application
import androidx.room.Room
import ai.roadlens.data.model.ModelStatusProvider
import ai.roadlens.data.session.RoadLensDatabase
import ai.roadlens.data.session.SessionRepository
import ai.roadlens.data.settings.SettingsRepository

/**
 * Application entry point. Wires the local-only data layer (D8):
 * Room for sessions, DataStore for settings. No network, no analytics,
 * nothing leaves the device.
 */
class RoadLensApp : Application() {

    val database: RoadLensDatabase by lazy {
        Room.databaseBuilder(this, RoadLensDatabase::class.java, "roadlens.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    val sessionRepository: SessionRepository by lazy {
        SessionRepository(database.sessionDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }

    val modelStatusProvider: ModelStatusProvider by lazy {
        ModelStatusProvider(this)
    }
}
