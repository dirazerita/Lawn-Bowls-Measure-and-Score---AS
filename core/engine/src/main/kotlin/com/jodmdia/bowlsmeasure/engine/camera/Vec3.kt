package com.jodmdia.bowlsmeasure.engine.camera

import kotlin.math.sqrt

/**
 * Camera coordinates in this engine: x to the right of the image, y down the image,
 * z forwards along the optical axis. A camera that looks straight down has gravity (0, 0, 1).
 */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)
    infix fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun length() = sqrt(this dot this)
    fun normalized(): Vec3 = this * (1.0 / length())
}

/** A 3x3 rotation, stored as its three rows. */
class Rotation private constructor(private val r0: Vec3, private val r1: Vec3, private val r2: Vec3) {

    fun apply(v: Vec3) = Vec3(r0 dot v, r1 dot v, r2 dot v)

    fun inverse() = Rotation(
        Vec3(r0.x, r1.x, r2.x),
        Vec3(r0.y, r1.y, r2.y),
        Vec3(r0.z, r1.z, r2.z),
    )

    /** `this` after [first]. */
    fun after(first: Rotation): Rotation {
        val t = first.inverse()
        return Rotation(
            Vec3(r0 dot t.r0, r0 dot t.r1, r0 dot t.r2),
            Vec3(r1 dot t.r0, r1 dot t.r1, r1 dot t.r2),
            Vec3(r2 dot t.r0, r2 dot t.r1, r2 dot t.r2),
        )
    }

    companion object {
        val Identity = Rotation(Vec3(1.0, 0.0, 0.0), Vec3(0.0, 1.0, 0.0), Vec3(0.0, 0.0, 1.0))

        /** The smallest rotation that takes unit vector [from] to unit vector [to]. */
        fun between(from: Vec3, to: Vec3): Rotation {
            val v = from cross to
            val c = from dot to
            require(c > -0.999) { "Opposite vectors have no unique smallest rotation" }
            val k = 1.0 / (1.0 + c)
            return Rotation(
                Vec3(v.x * v.x * k + c, v.x * v.y * k - v.z, v.x * v.z * k + v.y),
                Vec3(v.y * v.x * k + v.z, v.y * v.y * k + c, v.y * v.z * k - v.x),
                Vec3(v.z * v.x * k - v.y, v.z * v.y * k + v.x, v.z * v.z * k + c),
            )
        }

        /** Small rotation that tips the optical axis by [ax] and [ay] radians. */
        fun tip(ax: Double, ay: Double): Rotation =
            between(Vec3(0.0, 0.0, 1.0), Vec3(ax, ay, 1.0).normalized())
    }
}
