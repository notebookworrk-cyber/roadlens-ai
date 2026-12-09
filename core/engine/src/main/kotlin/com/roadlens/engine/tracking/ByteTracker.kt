package com.roadlens.engine.tracking

import com.roadlens.engine.detection.Detection
import com.roadlens.engine.geometry.Box
import kotlin.math.atan2

enum class TrackState { NEW, TRACKED, LOST, REMOVED }

/** A vehicle track as exposed to the rest of the application. */
data class TrackedVehicle(
    val trackId: Int,
    val box: Box,
    val className: String,
    val confidence: Float,
    val age: Int,
    val hits: Int,
    val timeSinceUpdate: Int,
    val directionDegrees: Float?,
    val trail: List<Pair<Float, Float>>,
)

data class TrackerConfig(
    val trackThreshold: Float = 0.5f,
    val lowThreshold: Float = 0.1f,
    val newTrackThreshold: Float = 0.6f,
    val matchIouThreshold: Float = 0.3f,
    val maxTimeLost: Int = 30,
    val minHitsToConfirm: Int = 1,
    val trailLength: Int = 24,
)

internal class Track(
    val trackId: Int,
    detection: Detection,
    val startFrame: Int,
) {
    val kalman = KalmanBoxFilter(detection.box)
    var state: TrackState = TrackState.NEW
    var className: String = detection.className
    var confidence: Float = detection.confidence
    var hits: Int = 1
    var age: Int = 0
    var timeSinceUpdate: Int = 0
    private val trailPoints = ArrayDeque<Pair<Float, Float>>()

    init {
        trailPoints.addLast(detection.box.centerX to detection.box.centerY)
    }

    fun update(detection: Detection, trailLength: Int) {
        kalman.update(detection.box)
        className = detection.className
        confidence = detection.confidence
        hits++
        timeSinceUpdate = 0
        state = TrackState.TRACKED
        trailPoints.addLast(detection.box.centerX to detection.box.centerY)
        while (trailPoints.size > trailLength) trailPoints.removeFirst()
    }

    fun directionDegrees(): Float? {
        if (trailPoints.size < 2) return null
        val first = trailPoints.first()
        val last = trailPoints.last()
        val dx = last.first - first.first
        val dy = last.second - first.second
        if (dx == 0f && dy == 0f) return null
        // Screen coordinates (y down) converted to a compass bearing: 0 = up, 90 = right.
        val degrees = Math.toDegrees(atan2(dx.toDouble(), -dy.toDouble())).toFloat()
        return ((degrees % 360f) + 360f) % 360f
    }

    fun trail(): List<Pair<Float, Float>> = trailPoints.toList()

    fun toTrackedVehicle(): TrackedVehicle = TrackedVehicle(
        trackId = trackId,
        box = kalman.box(),
        className = className,
        confidence = confidence,
        age = age,
        hits = hits,
        timeSinceUpdate = timeSinceUpdate,
        directionDegrees = directionDegrees(),
        trail = trail(),
    )
}

/**
 * ByteTrack-style multi-object tracker: high-confidence detections are
 * associated first, then remaining tracks are matched against low-confidence
 * detections before tracks are marked lost. Tracks survive brief detection
 * loss (occlusion) up to [TrackerConfig.maxTimeLost] frames.
 */
class ByteTracker(private val config: TrackerConfig = TrackerConfig()) {
    private val tracks = mutableListOf<Track>()
    private var nextTrackId = 1
    private var frameIndex = 0

    fun update(detections: List<Detection>): List<TrackedVehicle> {
        frameIndex++

        // Predict all live tracks once per frame.
        val predicted = HashMap<Track, Box>()
        for (track in tracks) {
            predicted[track] = track.kalman.predict()
            track.age++
        }

        val high = detections.filter { it.confidence >= config.trackThreshold }
        val low = detections.filter { it.confidence >= config.lowThreshold && it.confidence < config.trackThreshold }

        val pool = tracks.toList()
        val firstMatches = Hungarian.matchByIou(
            trackBoxes = pool.map { predicted.getValue(it) },
            detectionBoxes = high.map { it.box },
            iouThreshold = config.matchIouThreshold,
        )

        val matchedHighDets = mutableSetOf<Int>()
        val matchedTracks = mutableSetOf<Track>()
        for ((trackIdx, detIdx) in firstMatches) {
            val track = pool[trackIdx]
            track.update(high[detIdx], config.trailLength)
            matchedTracks.add(track)
            matchedHighDets.add(detIdx)
        }

        // Second pass: lost tracks may be recovered by low-confidence detections.
        val secondPool = pool.filter { it !in matchedTracks && it.state == TrackState.LOST }
        val secondMatches = Hungarian.matchByIou(
            trackBoxes = secondPool.map { predicted.getValue(it) },
            detectionBoxes = low.map { it.box },
            iouThreshold = config.matchIouThreshold,
        )
        for ((trackIdx, detIdx) in secondMatches) {
            val track = secondPool[trackIdx]
            track.update(low[detIdx], config.trailLength)
            matchedTracks.add(track)
        }

        // Unmatched high-confidence detections start new tracks.
        high.forEachIndexed { index, detection ->
            if (index !in matchedHighDets && detection.confidence >= config.newTrackThreshold) {
                tracks.add(Track(nextTrackId++, detection, frameIndex))
            }
        }

        // Age unmatched tracks and enforce lifecycle limits.
        for (track in tracks) {
            if (track !in matchedTracks) {
                track.timeSinceUpdate++
                if (track.state == TrackState.TRACKED) track.state = TrackState.LOST
            }
        }
        tracks.removeAll { track ->
            when {
                track.state == TrackState.LOST && track.timeSinceUpdate > config.maxTimeLost -> true
                track.state == TrackState.NEW && track.age > 1 -> true
                else -> false
            }
        }

        return tracks
            .filter { it.state == TrackState.TRACKED && it.hits >= config.minHitsToConfirm }
            .map { it.toTrackedVehicle() }
    }

    fun reset() {
        tracks.clear()
        nextTrackId = 1
        frameIndex = 0
    }

    /** Exposed for tests and diagnostics. */
    fun activeTrackCount(): Int = tracks.count { it.state == TrackState.TRACKED }
}
