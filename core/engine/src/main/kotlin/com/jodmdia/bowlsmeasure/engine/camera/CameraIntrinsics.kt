package com.jodmdia.bowlsmeasure.engine.camera

import kotlin.math.abs
import kotlin.math.min
import kotlinx.serialization.Serializable

/** Pinhole camera for one upright image, in that image's own pixels. */
@Serializable
data class CameraIntrinsics(
    val fx: Double,
    val fy: Double,
    val cx: Double,
    val cy: Double,
    val width: Int,
    val height: Int,
) {
    /** Unit view ray through pixel ([u], [v]). */
    fun ray(u: Double, v: Double): Vec3 = Vec3((u - cx) / fx, (v - cy) / fy, 1.0).normalized()

    fun project(p: Vec3): PixelPoint = PixelPoint(cx + fx * p.x / p.z, cy + fy * p.y / p.z)

    val focal: Double get() = (fx + fy) / 2.0

    /** The same camera for the image resized by [scale]. Pixel centres stay aligned. */
    fun scaled(scale: Double, newWidth: Int, newHeight: Int) = CameraIntrinsics(
        fx = fx * scale,
        fy = fy * scale,
        cx = (cx + 0.5) * scale - 0.5,
        cy = (cy + 0.5) * scale - 0.5,
        width = newWidth,
        height = newHeight,
    )
}

@Serializable
data class PixelPoint(val x: Double, val y: Double)

/** A rectangle on the sensor, in sensor pixels. */
data class SensorRect(val left: Double, val top: Double, val width: Double, val height: Double)

/** Where the focal length came from. It decides how far the result can be trusted. */
enum class IntrinsicsSource(val focalRelativeSigma: Double) {
    /** `LENS_INTRINSIC_CALIBRATION`, measured per device. */
    CALIBRATION(0.004),

    /** Focal length in mm over the physical sensor size. */
    PHYSICAL(0.012),
}

/** What the phone reports about its camera. Every value is raw, straight from the platform. */
data class SensorDescription(
    /** fx, fy, cx, cy, s in pixels of [activeArray], or null when the device has none. */
    val calibration: DoubleArray?,
    val focalLengthMm: Double,
    val sensorWidthMm: Double,
    val sensorHeightMm: Double,
    /** Full pixel array that the physical size describes. */
    val pixelArrayWidth: Int,
    val pixelArrayHeight: Int,
    val activeArray: SensorRect,
    /** Zoom or stabilisation crop, in active array pixels. Null means the whole active array. */
    val cropRegion: SensorRect? = null,
)

data class ResolvedIntrinsics(val intrinsics: CameraIntrinsics, val source: IntrinsicsSource)

object IntrinsicsResolver {

    /**
     * Intrinsics of the upright output image.
     *
     * The camera fits the output aspect ratio inside the crop region and centres it, then the image
     * is scaled to [outputWidth] x [outputHeight] and turned clockwise by [rotationDegrees].
     * [outputWidth] and [outputHeight] describe the image **before** that turn.
     */
    fun resolve(
        sensor: SensorDescription,
        outputWidth: Int,
        outputHeight: Int,
        rotationDegrees: Int,
    ): ResolvedIntrinsics {
        require(outputWidth > 0 && outputHeight > 0) { "Empty output image" }
        val crop = sensor.cropRegion ?: SensorRect(0.0, 0.0, sensor.activeArray.width, sensor.activeArray.height)
        val scale = min(crop.width / outputWidth, crop.height / outputHeight)
        val usedLeft = crop.left + (crop.width - outputWidth * scale) / 2.0
        val usedTop = crop.top + (crop.height - outputHeight * scale) / 2.0

        val cal = sensor.calibration?.takeIf { isPlausible(it, sensor) }
        val fx: Double
        val fy: Double
        val cx: Double
        val cy: Double
        if (cal != null) {
            fx = cal[0]; fy = cal[1]; cx = cal[2]; cy = cal[3]
        } else {
            fx = physicalFocal(sensor.focalLengthMm, sensor.pixelArrayWidth, sensor.sensorWidthMm)
            fy = physicalFocal(sensor.focalLengthMm, sensor.pixelArrayHeight, sensor.sensorHeightMm)
            cx = sensor.activeArray.width / 2.0
            cy = sensor.activeArray.height / 2.0
        }
        val landscape = CameraIntrinsics(
            fx = fx / scale,
            fy = fy / scale,
            cx = (cx - usedLeft) / scale - 0.5,
            cy = (cy - usedTop) / scale - 0.5,
            width = outputWidth,
            height = outputHeight,
        )
        return ResolvedIntrinsics(
            rotate(landscape, rotationDegrees),
            if (cal != null) IntrinsicsSource.CALIBRATION else IntrinsicsSource.PHYSICAL,
        )
    }

    /** Intrinsics after the image is turned clockwise by [degrees] (a multiple of 90). */
    fun rotate(i: CameraIntrinsics, degrees: Int): CameraIntrinsics = when (((degrees % 360) + 360) % 360) {
        0 -> i
        90 -> CameraIntrinsics(i.fy, i.fx, i.height - 1 - i.cy, i.cx, i.height, i.width)
        180 -> CameraIntrinsics(i.fx, i.fy, i.width - 1 - i.cx, i.height - 1 - i.cy, i.width, i.height)
        270 -> CameraIntrinsics(i.fy, i.fx, i.cy, i.width - 1 - i.cx, i.height, i.width)
        else -> throw IllegalArgumentException("Rotation must be a multiple of 90, was $degrees")
    }

    private fun physicalFocal(focalMm: Double, pixels: Int, sizeMm: Double): Double {
        require(focalMm > 0 && sizeMm > 0 && pixels > 0) { "Camera reports no focal length or sensor size" }
        return focalMm * pixels / sizeMm
    }

    /**
     * Some phones publish zeros or values for another array. A calibration that is more than 15% away
     * from the physical focal length, or whose centre is far off, is ignored.
     */
    private fun isPlausible(c: DoubleArray, s: SensorDescription): Boolean {
        if (c.size < 4 || c[0] <= 0.0 || c[1] <= 0.0) return false
        val w = s.activeArray.width
        val h = s.activeArray.height
        if (abs(c[2] - w / 2) > w * 0.1 || abs(c[3] - h / 2) > h * 0.1) return false
        if (s.focalLengthMm <= 0 || s.sensorWidthMm <= 0) return true
        val physical = s.focalLengthMm * s.pixelArrayWidth / s.sensorWidthMm
        return abs(c[0] / physical - 1.0) < 0.15
    }
}
