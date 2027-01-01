package com.jodmdia.bowlsmeasure.engine.vision

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.PixelPoint
import com.jodmdia.bowlsmeasure.engine.camera.Rotation
import com.jodmdia.bowlsmeasure.engine.camera.Vec3

/**
 * A stereographic view that faces the pixel ([u], [v]). Stereographic projection keeps circles on the
 * view sphere circular, and the outline of a ball is such a circle.
 */
internal class LocalView(private val camera: CameraIntrinsics, u: Double, v: Double) {
    private val toLocal = Rotation.between(camera.ray(u, v), Vec3(0.0, 0.0, 1.0))
    private val toCamera = toLocal.inverse()
    private val f = camera.focal

    fun toImage(x: Double, y: Double): PixelPoint {
        val a = x / (2 * f)
        val b = y / (2 * f)
        val k = a * a + b * b
        return camera.project(toCamera.apply(Vec3(2 * a, 2 * b, 1 - k)))
    }

    fun toLocal(u: Double, v: Double): PixelPoint {
        val d = toLocal.apply(camera.ray(u, v))
        val k = 2 * f / (1 + d.z)
        return PixelPoint(d.x * k, d.y * k)
    }
}
