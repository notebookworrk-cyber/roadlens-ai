package com.roadlens.ai.di

import android.content.Context
import com.roadlens.ai.data.SessionRepository
import com.roadlens.ai.data.SettingsRepository
import com.roadlens.ai.data.settingsDataStore
import com.roadlens.ai.vision.MlKitOcrEngine
import com.roadlens.ai.vision.OcrEngine
import com.roadlens.ai.vision.PlateIntelligence
import com.roadlens.ai.vision.TfliteVehicleSegmenter
import com.roadlens.ai.vision.TrafficAnalyzer
import com.roadlens.ai.vision.VehicleSegmenter
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container. Deliberately simple: no DI framework, no
 * hidden service locator. Everything is local to the process.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** App-scoped work that must survive a screen or ViewModel going away. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsRepository = SettingsRepository(appContext.settingsDataStore)

    val sessionRepository = SessionRepository(
        sessionsDirectory = File(appContext.filesDir, "sessions"),
        snapshotsDirectory = File(appContext.filesDir, "snapshots"),
    )

    val ocrEngine: OcrEngine = MlKitOcrEngine()
    val segmenter: VehicleSegmenter = TfliteVehicleSegmenter(appContext)
    val plateIntelligence = PlateIntelligence(ocrEngine)
    val analyzer = TrafficAnalyzer(segmenter, plateIntelligence)

    fun newSessionId(): String =
        "rl-${System.currentTimeMillis()}-${(1000..9999).random()}"

    fun modelStatus(): String = segmenter.status
}
