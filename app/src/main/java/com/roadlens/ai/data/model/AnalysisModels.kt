package com.roadlens.ai.data.model

import kotlinx.serialization.Serializable

@Serializable
data class VehicleRecord(
    val trackId: Int,
    val className: String,
    val confidence: Float,
    val mainColor: String,
    val secondaryColor: String? = null,
    val metallic: Boolean = false,
    val colorConfidence: Float = 0f,
    val plate: String? = null,
    val plateStatus: String? = null,
    val plateFormatConfidence: Float = 0f,
    val ocrConfidence: Float? = null,
    val bodyStyle: String = "Unknown",
    val description: String = "",
    val snapshotPath: String? = null,
    val firstSeenMs: Long = 0,
    val lastSeenMs: Long = 0,
    val framesSeen: Int = 0,
)

@Serializable
data class AnalysisSession(
    val id: String,
    val createdAt: Long,
    val source: String,
    val sourceName: String? = null,
    val durationMs: Long = 0,
    val framesProcessed: Int = 0,
    val inferenceMsTotal: Long = 0,
    val vehicles: List<VehicleRecord> = emptyList(),
    val notes: List<String> = emptyList(),
) {
    val vehicleCount: Int get() = vehicles.size
    val averageInferenceMs: Long
        get() = if (framesProcessed == 0) 0 else inferenceMsTotal / framesProcessed
}

data class LibraryStats(
    val sessionCount: Int = 0,
    val vehicleCount: Int = 0,
    val platesRead: Int = 0,
)
