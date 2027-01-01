package com.jodmdia.bowlsmeasure.engine.vision

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.PixelPoint
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.serialization.Serializable

/**
 * The outline of a ball in the picture.
 *
 * The outline of a ball is a circle only in the middle of a picture. Towards the edge perspective
 * stretches it. The engine therefore describes it on a plane that faces the ball ("local view"), where
 * a ball is an exact circle at any position. One unit of that plane is one pixel at the picture's centre.
 */
@Serializable
data class BallMark(
    /** Centre in picture pixels. */
    val u: Double,
    val v: Double,
    /** Longest and shortest half width in local view pixels. Equal for a plain circle. */
    val semiMajor: Double,
    val semiMinor: Double,
    /** Direction of the longest half width, in radians. */
    val angle: Double,
    /** One standard deviation of the centre and of the half widths, in pixels. */
    val sigmaCentre: Double,
    val sigmaRadius: Double,
    val origin: MarkOrigin,
) {
    val radius: Double get() = (semiMajor + semiMinor) / 2.0
    val isRound: Boolean get() = semiMajor == semiMinor

    /** Points on the outline in picture pixels, for drawing. */
    fun outline(camera: CameraIntrinsics, points: Int = 64): List<PixelPoint> {
        val view = LocalView(camera, u, v)
        val ca = cos(angle)
        val sa = sin(angle)
        return List(points) {
            val t = 2 * Math.PI * it / points
            val x = semiMajor * cos(t)
            val y = semiMinor * sin(t)
            view.toImage(x * ca - y * sa, x * sa + y * ca)
        }
    }

    companion object {
        /** A circle that the user placed by hand. */
        fun manual(u: Double, v: Double, radius: Double) = BallMark(
            u = u, v = v, semiMajor = radius, semiMinor = radius, angle = 0.0,
            sigmaCentre = maxOf(0.8, radius * 0.02),
            sigmaRadius = maxOf(0.8, radius * 0.02),
            origin = MarkOrigin.MANUAL,
        )
    }
}

enum class MarkOrigin { SNAPPED, MANUAL }

/** Half the angle that a ball of local radius [r] covers, seen through focal length [f]. */
internal fun angularRadius(r: Double, f: Double): Double = 2.0 * atan(r / (2.0 * f))
