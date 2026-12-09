package com.roadlens.ai.vision

import android.graphics.Bitmap
import com.roadlens.ai.data.SessionRepository
import com.roadlens.engine.geometry.Box

object SnapshotUtil {

    /** Saves a vehicle crop, returning the file path or null when the box is unusable. */
    suspend fun saveVehicleCrop(
        repository: SessionRepository,
        frame: Bitmap,
        box: Box,
        name: String,
    ): String? {
        val left = box.left.toInt().coerceIn(0, frame.width - 1)
        val top = box.top.toInt().coerceIn(0, frame.height - 1)
        val right = box.right.toInt().coerceIn(left + 1, frame.width)
        val bottom = box.bottom.toInt().coerceIn(top + 1, frame.height)
        if (right - left < 8 || bottom - top < 8) return null
        val crop = runCatching { Bitmap.createBitmap(frame, left, top, right - left, bottom - top) }.getOrNull()
            ?: return null
        return try {
            repository.saveSnapshot(crop, name)
        } finally {
            crop.recycle()
        }
    }
}
