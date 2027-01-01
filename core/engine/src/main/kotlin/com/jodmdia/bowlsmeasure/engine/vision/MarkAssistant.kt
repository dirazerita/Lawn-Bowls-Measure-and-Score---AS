package com.jodmdia.bowlsmeasure.engine.vision

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.image.PixelPlanes
import com.jodmdia.bowlsmeasure.engine.measure.BowlSpec
import com.jodmdia.bowlsmeasure.engine.measure.JackSpec
import kotlin.math.max

/** Turns a tap into a circle on the real edge, or into a plain circle of the right size when no edge is clear. */
class MarkAssistant(private val image: PixelPlanes, private val camera: CameraIntrinsics) {

    private val fitter = CircleFitter(image, camera)
    private val detector = HeadDetector(image, camera)

    fun detect(jackSpec: JackSpec): Detection = detector.detect(jackSpec)

    fun jackAt(u: Double, v: Double, spec: JackSpec): BallMark {
        val usual = jackRadius(u, v, spec, USUAL_HEIGHT)
        val least = jackRadius(u, v, spec, MAX_HEIGHT)
        val most = jackRadius(u, v, spec, MIN_HEIGHT)
        return fitter.fit(u, v, usual, least, most, searchRadius = usual * 0.8)?.mark ?: BallMark.manual(u, v, usual)
    }

    fun bowlAt(u: Double, v: Double, jack: BallMark?, spec: JackSpec): BallMark {
        val r = bowlRadius(u, v, jack, spec)
        val slack = if (jack == null) 0.35 else 0.14
        return fitter.fit(u, v, r, r * (1 - slack), r * (1 + slack), searchRadius = r * 0.5, allowOval = true)?.mark
            ?: BallMark.manual(u, v, r)
    }

    /** Pulls a circle that the user placed onto the nearest edge. Null when none is clear. */
    fun snap(mark: BallMark, isJack: Boolean): BallMark? =
        fitter.fit(mark.u, mark.v, mark.radius, mark.radius * 0.85, mark.radius * 1.18, mark.radius * 0.25, !isJack)?.mark

    private fun jackRadius(u: Double, v: Double, spec: JackSpec, height: Double): Double {
        val r = spec.diameterMm / 2
        return camera.focal * r / (height - r) * camera.ray(u, v).z
    }

    private fun bowlRadius(u: Double, v: Double, jack: BallMark?, spec: JackSpec): Double {
        val jackR = spec.diameterMm / 2
        // Height of the camera from the jack's size, in units of the focal length.
        val height = if (jack == null) USUAL_HEIGHT else camera.focal * jackR / max(1.0, jack.radius) * camera.ray(jack.u, jack.v).z + jackR
        return camera.focal * MIDDLE_BOWL / max(300.0, height - MIDDLE_BOWL) * camera.ray(u, v).z
    }

    private companion object {
        const val USUAL_HEIGHT = 1400.0
        const val MIN_HEIGHT = 900.0
        const val MAX_HEIGHT = 2100.0

        /** Middle of the legal range, a little smaller because bowls are narrower across their rings. */
        const val MIDDLE_BOWL = (BowlSpec.LEGAL_MIN_MM + 131.0) / 4 * 0.97
    }
}
