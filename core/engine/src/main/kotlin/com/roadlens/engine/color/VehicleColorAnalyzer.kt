package com.roadlens.engine.color

import com.roadlens.engine.mask.Mask
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class VehicleColor(val label: String) {
    BLACK("Black"),
    WHITE("White"),
    SILVER("Metallic Silver"),
    GREY("Grey"),
    RED("Red"),
    BLUE("Blue"),
    GREEN("Green"),
    YELLOW("Yellow"),
    ORANGE("Orange"),
    BROWN("Brown"),
    MAROON("Maroon"),
    GOLD("Gold / Beige"),
    PURPLE("Purple"),
    PINK("Pink"),
    UNKNOWN("Unknown"),
}

data class ColorEstimate(
    val dominant: VehicleColor,
    val secondary: VehicleColor?,
    val dominantShare: Float,
    val confidence: Float,
    val metallic: Boolean,
    val sampledPixels: Int,
    val notes: List<String> = emptyList(),
)

/**
 * Estimates body colour from the pixels inside a vehicle's segmentation mask.
 *
 * Pipeline: mask-gated sampling -> sRGB to CIELAB -> deterministic k-means ->
 * outlier rejection (small dark clusters such as tyres, glass and shadows) ->
 * nearest named-colour classification -> share-weighted confidence.
 *
 * This is a heuristic estimator, not a trained classifier. Confidence is
 * reported honestly and the method is documented in the model notes.
 */
class VehicleColorAnalyzer(
    private val maxSamples: Int = 20_000,
    private val clusters: Int = 3,
    private val maskThreshold: Float = 0.5f,
) {
    internal data class Lab(val l: Double, val a: Double, val b: Double) {
        fun distanceSquared(other: Lab): Double {
            val dl = l - other.l
            val da = a - other.a
            val db = b - other.b
            return dl * dl + da * da + db * db
        }
        fun chroma(): Double = sqrt(a * a + b * b)
    }

    private data class Cluster(val center: Lab, val count: Int, val lightnessStdDev: Double)

    fun analyze(argb: IntArray, width: Int, height: Int, mask: Mask): ColorEstimate {
        require(argb.size == width * height) { "Pixel buffer does not match dimensions" }
        require(mask.width == width && mask.height == height) { "Mask does not match pixel buffer" }

        val pixels = ArrayList<Int>(min(maxSamples, argb.size))
        val stride = max(1, sqrt(argb.size.toDouble() / maxSamples).toInt())
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val index = y * width + x
                if (mask.data[index] >= maskThreshold) pixels.add(argb[index])
                x += stride
            }
            y += stride
        }
        return analyzePixels(pixels)
    }

    /**
     * Estimates colour from pixels already gated by a segmentation mask.
     * Used by the Android layer, which samples the mask without rasterising
     * a full-resolution mask buffer.
     */
    fun analyzePixels(pixels: List<Int>): ColorEstimate {
        if (pixels.size < 32) {
            return ColorEstimate(VehicleColor.UNKNOWN, null, 0f, 0f, false, pixels.size, listOf("Too few masked pixels"))
        }

        val labs = pixels.map { rgbToLab(it) }
        val means = kMeans(labs, clusters)

        val total = means.sumOf { it.count }.toDouble()
        val labelled = means
            .filter { it.count > 0 }
            .map { cluster ->
                val share = cluster.count / total
                Triple(classify(cluster.center), share.toFloat(), cluster)
            }
            // Drop small dark clusters: glass, tyres, deep shadow.
            .filterNot { (_, share, cluster) -> cluster.center.l < 22.0 && share < 0.20f }
            .sortedByDescending { it.second }

        if (labelled.isEmpty()) {
            return ColorEstimate(VehicleColor.UNKNOWN, null, 0f, 0f, false, pixels.size, listOf("All clusters rejected"))
        }

        // Merge clusters that map to the same named colour.
        val merged = LinkedHashMap<VehicleColor, Float>()
        for ((color, share, _) in labelled) {
            merged[color] = (merged[color] ?: 0f) + share
        }
        val sorted = merged.entries.sortedByDescending { it.value }
        val dominant = sorted.first()
        val secondary = sorted.getOrNull(1)?.takeIf { it.value >= 0.15f }?.key

        val dominantCluster = labelled.first { it.first == dominant.key }.third
        val metallic = isMetallicAppearance(dominant.key, dominantCluster)

        val sampleFactor = min(1.0, pixels.size / 2000.0)
        val confidence = (0.35 + 0.5 * dominant.value + 0.1 * sampleFactor).toFloat().coerceIn(0f, 0.95f)

        val notes = buildList {
            add("Masked pixels sampled: ${pixels.size}")
            add("k-means clusters: ${clusters}")
            if (metallic) add("Metallic appearance heuristic: high lightness variance, low chroma")
            if (dominant.value < 0.4f) add("Dominant share is low; colour is uncertain")
        }

        return ColorEstimate(
            dominant = dominant.key,
            secondary = secondary,
            dominantShare = dominant.value,
            confidence = confidence,
            metallic = metallic,
            sampledPixels = pixels.size,
            notes = notes,
        )
    }

    private fun isMetallicAppearance(color: VehicleColor, cluster: Cluster): Boolean {
        val achromatic = cluster.center.chroma() < 12.0
        val likelyPaint = color == VehicleColor.SILVER || color == VehicleColor.GREY || color == VehicleColor.WHITE
        return likelyPaint && achromatic && cluster.lightnessStdDev > 10.0
    }

    private fun kMeans(points: List<Lab>, k: Int): List<Cluster> {
        if (points.isEmpty()) return emptyList()
        val effectiveK = min(k, points.size)
        val centers = ArrayList<Lab>()
        centers.add(points.reduce { acc, p -> Lab(acc.l + p.l, acc.a + p.a, acc.b + p.b) }.let {
            Lab(it.l / points.size, it.a / points.size, it.b / points.size)
        })
        while (centers.size < effectiveK) {
            var best: Lab? = null
            var bestDistance = -1.0
            for (point in points) {
                val nearest = centers.minOf { c -> c.distanceSquared(point) }
                if (nearest > bestDistance) {
                    bestDistance = nearest
                    best = point
                }
            }
            centers.add(best ?: break)
        }

        var assignments = IntArray(points.size)
        repeat(8) {
            for (i in points.indices) {
                var bestIndex = 0
                var bestDistance = Double.MAX_VALUE
                for (c in centers.indices) {
                    val d = centers[c].distanceSquared(points[i])
                    if (d < bestDistance) {
                        bestDistance = d
                        bestIndex = c
                    }
                }
                assignments[i] = bestIndex
            }
            for (c in centers.indices) {
                val members = points.filterIndexed { index, _ -> assignments[index] == c }
                if (members.isNotEmpty()) {
                    centers[c] = Lab(
                        members.map { it.l }.average(),
                        members.map { it.a }.average(),
                        members.map { it.b }.average(),
                    )
                }
            }
        }

        return centers.mapIndexed { index, center ->
            val members = points.filterIndexed { i, _ -> assignments[i] == index }
            val meanL = if (members.isEmpty()) 0.0 else members.map { it.l }.average()
            val variance = if (members.isEmpty()) 0.0 else members.sumOf { (it.l - meanL) * (it.l - meanL) } / members.size
            Cluster(center, members.size, sqrt(variance))
        }
    }

    private fun classify(lab: Lab): VehicleColor {
        val achromatic = lab.chroma() < 12.0
        val candidates = if (achromatic) {
            listOf(VehicleColor.BLACK to Lab(8.0, 0.0, 0.0), VehicleColor.GREY to Lab(54.0, 0.0, 0.0), VehicleColor.SILVER to Lab(76.0, 0.0, 0.0), VehicleColor.WHITE to Lab(96.0, 0.0, 0.0))
        } else {
            references
        }
        return candidates.minByOrNull { (_, reference) -> lab.distanceSquared(reference) }?.first ?: VehicleColor.UNKNOWN
    }

    companion object {
        private val references: List<Pair<VehicleColor, Lab>> = listOf(
            VehicleColor.BLACK to Lab(8.0, 0.0, 0.0),
            VehicleColor.WHITE to Lab(96.0, 0.0, 0.0),
            VehicleColor.SILVER to Lab(76.0, 0.0, 0.0),
            VehicleColor.GREY to Lab(54.0, 0.0, 0.0),
            VehicleColor.RED to Lab(48.0, 68.0, 48.0),
            VehicleColor.BLUE to Lab(38.0, 20.0, -48.0),
            VehicleColor.GREEN to Lab(52.0, -42.0, 36.0),
            VehicleColor.YELLOW to Lab(86.0, -6.0, 82.0),
            VehicleColor.ORANGE to Lab(68.0, 38.0, 62.0),
            VehicleColor.BROWN to Lab(38.0, 14.0, 26.0),
            VehicleColor.MAROON to Lab(30.0, 40.0, 16.0),
            VehicleColor.GOLD to Lab(72.0, 6.0, 44.0),
            VehicleColor.PURPLE to Lab(36.0, 38.0, -32.0),
            VehicleColor.PINK to Lab(70.0, 38.0, 6.0),
        )

        internal fun rgbToLab(argb: Int): Lab {
            val r = ((argb shr 16) and 0xFF) / 255.0
            val g = ((argb shr 8) and 0xFF) / 255.0
            val b = (argb and 0xFF) / 255.0

            fun linear(c: Double): Double =
                if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)

            val lr = linear(r)
            val lg = linear(g)
            val lb = linear(b)

            val x = (lr * 0.4124564 + lg * 0.3575761 + lb * 0.1804375) / 0.95047
            val y = (lr * 0.2126729 + lg * 0.7151522 + lb * 0.0721750)
            val z = (lr * 0.0193339 + lg * 0.1191920 + lb * 0.9503041) / 1.08883

            fun f(t: Double): Double = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
            val fx = f(x)
            val fy = f(y)
            val fz = f(z)
            return Lab(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz))
        }
    }
}
