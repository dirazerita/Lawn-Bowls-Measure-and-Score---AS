package com.jodmdia.bowlsmeasure.engine.measure

import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Positions on the green from one picture. Lengths in mm, in levelled camera coordinates: z points
 * straight down from the camera.
 *
 * The jack's known size gives the camera height. Each ball centre then sits at its own height above
 * the green, so each gets its own depth. Using one depth for all would push the taller bowls outwards.
 */
object HeadGeometry {

    /** Centre of a ball of radius [radiusMm] in direction [ray] whose outline covers half angle [halfAngle]. */
    fun ballCentre(ray: Vec3, halfAngle: Double, radiusMm: Double): Vec3 = ray * (radiusMm / sin(halfAngle))

    /** Height of the camera above the green: `H = Zj + Rj`. */
    fun cameraHeight(jackCentre: Vec3, jackRadius: Double): Double = jackCentre.z + jackRadius

    /** Centre of a bowl that rests on the green: depth `Zb = H - Rb` along [ray]. */
    fun bowlCentre(ray: Vec3, cameraHeight: Double, bowlRadius: Double): Vec3 =
        ray * ((cameraHeight - bowlRadius) / ray.z)

    /**
     * Radius of a bowl from its own outline. It solves `(H - R) / nz * sin(a) = R`, because the bowl's
     * depth depends on its radius.
     */
    fun bowlRadius(ray: Vec3, halfAngle: Double, cameraHeight: Double): Double {
        val s = sin(halfAngle)
        return cameraHeight * s / (ray.z + s)
    }

    /** Nearest distance between two balls that rest on the same green. */
    fun sphereGap(dx: Double, dy: Double, bowlRadius: Double, jackRadius: Double): Double {
        val dz = bowlRadius - jackRadius
        return sqrt(dx * dx + dy * dy + dz * dz) - bowlRadius - jackRadius
    }

    /**
     * Nearest distance between the jack and a bowl that is narrower across its rings than along its
     * running surface.
     *
     * The bowl is an ellipsoid: [running] is half its largest diameter (also its height above the
     * green), [across] is half its width, and [runningAngle] is the direction of the larger one.
     */
    fun ovalGap(
        dx: Double,
        dy: Double,
        running: Double,
        across: Double,
        runningAngle: Double,
        jackRadius: Double,
    ): Double {
        if (abs(running - across) < 0.05) return sphereGap(dx, dy, running, jackRadius)
        val c = kotlin.math.cos(runningAngle)
        val s = kotlin.math.sin(runningAngle)
        // Jack centre seen from the bowl centre, turned to the bowl's own axes.
        val px = -(dx * c + dy * s)
        val py = -(-dx * s + dy * c)
        val pz = running - jackRadius // z points down: the jack centre is lower than the bowl centre.
        // The bowl is round about its axle, so the problem is flat: distance from the axle line and along it.
        return pointToEllipse(hypot(px, pz), abs(py), running, across) - jackRadius
    }

    /** Distance from ([x], [y]), both >= 0 and outside, to the ellipse with half axes [a] and [b]. */
    internal fun pointToEllipse(x: Double, y: Double, a: Double, b: Double): Double {
        // Root of F(t) = (a x / (t + a^2))^2 + (b y / (t + b^2))^2 - 1. F falls steadily for t > -min(a, b)^2.
        val outside = (x / a) * (x / a) + (y / b) * (y / b) >= 1.0
        var lo = if (outside) 0.0 else -minOf(a, b).let { it * it } + 1e-9
        var hi = if (outside) hypot(a * x, b * y) else 0.0
        repeat(60) {
            val t = (lo + hi) / 2
            val u = a * x / (t + a * a)
            val v = b * y / (t + b * b)
            if (u * u + v * v > 1.0) lo = t else hi = t
        }
        val t = (lo + hi) / 2
        val qx = a * a * x / (t + a * a)
        val qy = b * b * y / (t + b * b)
        val d = hypot(x - qx, y - qy)
        return if (outside) d else -d
    }
}
