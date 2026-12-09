package com.roadlens.engine.plates

enum class PlateStatus {
    /** Format is valid, state code recognised. OCR confidence is separate. */
    HIGH_CONFIDENCE,

    /** Valid Bharat (BH) series format. */
    BHARAT_SERIES,

    /** Plausible but not fully verifiable (unknown state code, unusual layout). */
    UNVERIFIED,

    /** Does not match any supported Indian format. */
    INVALID,
}

data class PlateValidation(
    val raw: String,
    val normalized: String,
    val status: PlateStatus,
    val stateCode: String?,
    val rtoCode: Int?,
    val formatConfidence: Float,
    val reasons: List<String>,
) {
    val isValid: Boolean get() = status == PlateStatus.HIGH_CONFIDENCE || status == PlateStatus.BHARAT_SERIES
}

/**
 * Validates Indian registration formats. It never inserts or guesses missing
 * characters: normalisation only uppercases and removes separators, and an
 * incomplete plate stays incomplete.
 *
 * Supported layouts:
 *  - Standard: SS RR LLL NNNN (state, RTO, series, number)
 *  - Bharat series: YY BH NNNN LL
 *  - Legacy/special layouts are reported as UNVERIFIED, never auto-corrected.
 */
object IndianPlateValidator {

    private val stateCodes = setOf(
        "AN", "AP", "AR", "AS", "BR", "CG", "CH", "DD", "DH", "DL", "DN", "GA",
        "GJ", "HP", "HR", "JH", "JK", "KA", "KL", "LA", "LD", "MH", "ML", "MN",
        "MP", "MZ", "NL", "OD", "PB", "PY", "RJ", "SK", "TN", "TR", "TS", "TG",
        "UK", "UP", "WB",
    )

    private val standard = Regex("^([A-Z]{2})(\\d{1,2})([A-Z]{1,3})(\\d{4})$")
    private val bharat = Regex("^(\\d{2})BH(\\d{4})([A-Z]{1,2})$")

    fun normalize(raw: String): String =
        raw.uppercase().filter { it.isLetterOrDigit() }

    fun isKnownStateCode(code: String): Boolean = code in stateCodes

    fun validate(raw: String): PlateValidation {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) {
            return PlateValidation(raw, normalized, PlateStatus.INVALID, null, null, 0f, listOf("Empty plate"))
        }

        bharat.matchEntire(normalized)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val reasons = mutableListOf("Bharat series layout")
            if (year == null || year !in 0..99) reasons.add("Implausible year prefix")
            return PlateValidation(
                raw = raw,
                normalized = normalized,
                status = PlateStatus.BHARAT_SERIES,
                stateCode = null,
                rtoCode = null,
                formatConfidence = 0.8f,
                reasons = reasons,
            )
        }

        standard.matchEntire(normalized)?.let { match ->
            val state = match.groupValues[1]
            val rto = match.groupValues[2].toIntOrNull()
            val reasons = mutableListOf<String>()
            var confidence = 0.9f
            var status = PlateStatus.HIGH_CONFIDENCE

            if (!isKnownStateCode(state)) {
                status = PlateStatus.UNVERIFIED
                confidence = 0.5f
                reasons.add("Unrecognised state code '$state'")
            } else {
                reasons.add("Known state code $state")
            }
            if (rto == null || rto !in 1..99) {
                status = PlateStatus.UNVERIFIED
                confidence = minOf(confidence, 0.45f)
                reasons.add("RTO code out of range")
            } else {
                reasons.add("RTO ${rto.toString().padStart(2, '0')}")
            }

            return PlateValidation(
                raw = raw,
                normalized = normalized,
                status = status,
                stateCode = state,
                rtoCode = rto,
                formatConfidence = confidence,
                reasons = reasons,
            )
        }

        // Special-issue plates (temporary, dealer, defence) are not validated,
        // but are not silently rewritten either.
        val special = listOf("TEMP", "DEFENCE", "ARMY", "POLICE")
        if (special.any { normalized.contains(it) }) {
            return PlateValidation(
                raw = raw,
                normalized = normalized,
                status = PlateStatus.UNVERIFIED,
                stateCode = null,
                rtoCode = null,
                formatConfidence = 0.3f,
                reasons = listOf("Special-issue plate layout is not validated"),
            )
        }

        return PlateValidation(
            raw = raw,
            normalized = normalized,
            status = PlateStatus.INVALID,
            stateCode = null,
            rtoCode = null,
            formatConfidence = 0f,
            reasons = listOf("Does not match a supported Indian registration layout"),
        )
    }
}
