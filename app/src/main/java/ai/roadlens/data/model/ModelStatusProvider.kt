package ai.roadlens.data.model

import android.content.Context
import java.io.IOException

/** Honest model status: checks whether the exported .tflite files are in assets. */
sealed interface ModelStatus {
    /** No model file bundled yet — expected until Phase 04 (T03 export). */
    data object Missing : ModelStatus
    data class Present(val fileName: String, val sizeBytes: Long) : ModelStatus
}

/**
 * Reads the real asset list. The model file (yolo11n-seg.tflite) does not
 * exist until Phase 04, so Home shows "not downloaded yet" — never a fake
 * "ready" state.
 */
class ModelStatusProvider(private val context: Context) {

    fun vehicleModelStatus(): ModelStatus = checkAsset("yolo11n-seg.tflite")

    fun plateModelStatus(): ModelStatus = checkAsset("yolo11n-plate.tflite")

    private fun checkAsset(fileName: String): ModelStatus {
        return try {
            val names = context.assets.list("")?.toSet().orEmpty()
            if (fileName !in names) {
                ModelStatus.Missing
            } else {
                val size = context.assets.openFd(fileName).use { it.length }
                ModelStatus.Present(fileName, size)
            }
        } catch (_: IOException) {
            ModelStatus.Missing
        }
    }
}
