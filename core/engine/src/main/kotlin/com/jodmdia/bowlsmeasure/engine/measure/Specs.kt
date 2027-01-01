package com.jodmdia.bowlsmeasure.engine.measure

import kotlinx.serialization.Serializable

/**
 * Jack sizes.
 *
 * Flat green: Laws of the Sport of Bowls, Crystal Mark Fourth Edition, law 51. Grass greens 63 to 64 mm,
 * synthetic and indoor greens 63 to 67 mm.
 * Crown green: BCGBA Laws of the Game, appendix A.1. The standard jack is 90.5 mm (+/- 0.5) wide and
 * 98 mm high, so it is not a sphere. Seen from above it is treated as a ball of the mean plan size
 * and carries a larger uncertainty.
 */
@Serializable
sealed interface JackSpec {
    val diameterMm: Double

    /** One standard deviation of the real diameter around [diameterMm]. */
    val sigmaMm: Double

    @Serializable
    data object Grass : JackSpec {
        override val diameterMm get() = 63.5
        override val sigmaMm get() = 0.3
    }

    @Serializable
    data object SyntheticOrIndoor : JackSpec {
        override val diameterMm get() = 65.0
        override val sigmaMm get() = 1.2
    }

    @Serializable
    data object CrownGreen : JackSpec {
        override val diameterMm get() = 94.25
        override val sigmaMm get() = 1.2
    }

    /** The user measured the club's jack. This gives the best result on every surface. */
    @Serializable
    data class Measured(override val diameterMm: Double) : JackSpec {
        override val sigmaMm get() = 0.2
    }

    companion object {
        const val MIN_MM = 55.0
        const val MAX_MM = 110.0
    }
}

/**
 * Bowl size. Law 52: 112 to 131 mm at the widest point for resin bowls, up to 134 mm for wood.
 */
@Serializable
sealed interface BowlSpec {

    /** The size is worked out from the photo with the jack as the scale. */
    @Serializable
    data object FromPhoto : BowlSpec

    /** The size on the bowl, in mm across its widest point. */
    @Serializable
    data class Diameter(val mm: Double) : BowlSpec

    companion object {
        const val LEGAL_MIN_MM = 112.0
        const val LEGAL_MAX_MM = 134.0

        /** Numbered sizes with published diameters (Drakes Pride Professional). Other makers differ slightly. */
        val NumberedSizesMm: List<Pair<String, Double>> = listOf(
            "00" to 116.0,
            "0" to 118.0,
            "1" to 121.0,
            "2" to 122.5,
            "3" to 124.0,
            "4" to 125.5,
            "5" to 127.0,
        )
    }
}
