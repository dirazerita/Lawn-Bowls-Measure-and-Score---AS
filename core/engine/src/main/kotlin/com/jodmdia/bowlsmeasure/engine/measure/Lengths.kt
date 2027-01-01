package com.jodmdia.bowlsmeasure.engine.measure

import kotlinx.serialization.Serializable

@Serializable
enum class LengthUnit(val mm: Double, val decimals: Int) {
    MILLIMETRES(1.0, 0),
    CENTIMETRES(10.0, 1),
    INCHES(25.4, 2);

    /** The value rounded to what this unit shows. */
    fun of(mm: Double): Double {
        val k = Math.pow(10.0, decimals.toDouble())
        return Math.round(mm / this.mm * k) / k
    }
}
