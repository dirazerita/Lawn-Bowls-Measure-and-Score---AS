package com.jodmdia.bowlsmeasure.engine.camera

import kotlin.math.acos
import kotlin.math.atan2

/** How far the phone is from looking straight down. */
object Tilt {
    const val MAX_DEGREES = 5.0

    /**
     * Turns an Android gravity sensor reading into the direction of gravity in the upright image.
     *
     * The sensor reports the reaction to gravity in device axes: x right, y up the screen, z out of the
     * screen. The back camera looks along minus z. [displayRotationDegrees] is the display rotation the
     * photo was taken for, as in `Surface.ROTATION_90`: at 90 the picture's "up" is the device's plus x.
     */
    fun gravityInImage(sx: Double, sy: Double, sz: Double, displayRotationDegrees: Int = 0): Vec3 {
        // Gravity pulls opposite to the reading. Device (x, y, z) is camera (x, -y, -z).
        val x = -sx
        val y = sy
        val z = sz
        val turned = when (((displayRotationDegrees % 360) + 360) % 360) {
            90 -> Vec3(y, -x, z)
            180 -> Vec3(-x, -y, z)
            270 -> Vec3(-y, x, z)
            else -> Vec3(x, y, z)
        }
        return turned.normalized()
    }

    /** Angle between the optical axis and straight down. */
    fun degrees(gravity: Vec3): Double = Math.toDegrees(acos(gravity.normalized().z.coerceIn(-1.0, 1.0)))

    fun isAcceptable(gravity: Vec3): Boolean = degrees(gravity) < MAX_DEGREES

    /** Direction, in the image plane, in which the camera leans. Used to place the level bubble. */
    fun leanRadians(gravity: Vec3): Double = atan2(gravity.y, gravity.x)

    /** Rotation that takes camera coordinates to levelled coordinates, where z is straight down. */
    fun levelling(gravity: Vec3): Rotation = Rotation.between(gravity.normalized(), Vec3(0.0, 0.0, 1.0))

    /**
     * The same correction as an image homography `K R K^-1`: where pixel ([u], [v]) would have
     * been if the phone had been perfectly level.
     */
    fun levelPixel(i: CameraIntrinsics, gravity: Vec3, u: Double, v: Double): PixelPoint =
        i.project(levelling(gravity).apply(i.ray(u, v)))
}
