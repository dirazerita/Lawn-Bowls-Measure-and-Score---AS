package com.jodmdia.bowlsmeasure.engine.synthetic

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.Rotation
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import java.util.Random
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

class SceneOptions(
    val minHeight: Double = 1200.0,
    val maxHeight: Double = 1600.0,
    val maxTiltDegrees: Double = 5.0,
    val width: Int = 1536,
    val heightPx: Int = 2048,
    /** Real bowls are 3% to 12% narrower across the rings. False renders perfect balls. */
    val ovalBowls: Boolean = true,
    /** When set, the two nearest bowls belong to different sides and differ by at most this much. */
    val contestMm: Double? = null,
)

/** Random heads: 2 to 8 bowls from two teams within about 70 cm of the jack. */
object RandomScenes {

    private val bowlColours = listOf(
        doubleArrayOf(24.0, 24.0, 28.0), // black
        doubleArrayOf(95.0, 18.0, 30.0), // maroon
        doubleArrayOf(20.0, 45.0, 130.0), // blue
        doubleArrayOf(205.0, 60.0, 35.0), // orange red
        doubleArrayOf(225.0, 190.0, 50.0), // yellow
        doubleArrayOf(20.0, 75.0, 60.0), // dark green
        doubleArrayOf(150.0, 155.0, 165.0), // grey
    )

    fun scene(seed: Long, o: SceneOptions = SceneOptions()): Pair<TrueScene, List<Int>> {
        val r = Random(seed * 7919 + 13)
        fun u(a: Double, b: Double) = a + r.nextDouble() * (b - a)
        // A typical main camera: 26 mm equivalent, so about 0.72 times the long side.
        val f = maxOf(o.width, o.heightPx) * u(0.68, 0.78)
        val cam = CameraIntrinsics(
            f, f,
            (o.width - 1) / 2.0 + u(-6.0, 6.0), (o.heightPx - 1) / 2.0 + u(-6.0, 6.0),
            o.width, o.heightPx,
        )
        val h = u(o.minHeight, o.maxHeight)
        val lean = Math.toRadians(u(0.0, o.maxTiltDegrees))
        val dir = u(0.0, 2 * Math.PI)
        val tilt = Rotation.between(Vec3(sin(lean) * cos(dir), sin(lean) * sin(dir), cos(lean)), Vec3(0.0, 0.0, 1.0))

        val jackR = u(63.0, 64.0) / 2
        val yellow = r.nextDouble() < 0.4
        val halfW = h * o.width / 2.0 / f
        val halfH = h * o.heightPx / 2.0 / f
        // The view moves by h * tan(tilt) on the green when the phone leans.
        val shiftX = tan(lean) * cos(dir) * h
        val shiftY = tan(lean) * sin(dir) * h
        val teamColour = listOf(r.nextInt(bowlColours.size), r.nextInt(bowlColours.size))
        val teamSize = listOf(116.0, 118.0, 121.0, 122.5, 124.0, 125.5, 127.0).let { s -> List(2) { s[r.nextInt(s.size)] } }

        val inView = { x: Double, y: Double, rad: Double ->
            kotlin.math.abs(x + shiftX) < halfW - rad * 1.3 && kotlin.math.abs(y + shiftY) < halfH - rad * 1.3
        }
        var jx: Double
        var jy: Double
        do { jx = u(-150.0, 150.0); jy = u(-200.0, 200.0) } while (!inView(jx, jy, 32.0))
        val jack = TrueBall(
            jx, jy, jackR, jackR, 0.0,
            if (yellow) 245.0 else 240.0, if (yellow) 215.0 else 240.0, if (yellow) 60.0 else 235.0, false, 0.25,
        )
        val count = 2 + r.nextInt(7)
        val bowls = ArrayList<TrueBall>()
        val sides = ArrayList<Int>()
        var guard = 0
        while (bowls.size < count && guard++ < 4000) {
            val side = bowls.size % 2
            val rad = (teamSize[side] + r.nextGaussian() * 0.5) / 2
            val a = u(0.0, 2 * Math.PI)
            val contest = o.contestMm
            val d = when {
                contest == null -> 100.0 + 620.0 * Math.pow(r.nextDouble(), 0.8)
                bowls.isEmpty() -> u(150.0, 400.0)
                bowls.size == 1 -> hypot(bowls[0].x - jx, bowls[0].y - jy) + u(-contest, contest)
                else -> hypot(bowls[0].x - jx, bowls[0].y - jy) + u(60.0, 300.0)
            }
            val x = jx + cos(a) * d
            val y = jy + sin(a) * d
            if (!inView(x, y, rad)) continue
            if (hypot(x - jx, y - jy) < rad + jackR + 2) continue
            if (bowls.any { hypot(it.x - x, it.y - y) < it.running + rad + 2 }) continue
            val c = bowlColours[teamColour[side]]
            bowls += TrueBall(
                x, y, rad, if (o.ovalBowls) rad * u(0.88, 0.97) else rad, u(0.0, Math.PI), c[0], c[1], c[2],
                true, u(0.2, 0.9),
            )
            sides += side
        }
        val sunH = Math.toRadians(u(25.0, 75.0))
        val sunA = u(0.0, 2 * Math.PI)
        val sun = Vec3(cos(sunH) * cos(sunA), cos(sunH) * sin(sunA), sin(sunH))
        val overcast = r.nextDouble() < 0.35
        return TrueScene(
            cam, h, tilt, jack, bowls, sun,
            sunStrength = if (overcast) u(0.05, 0.2) else u(0.45, 0.75),
            noise = u(1.5, 7.0), blur = u(0.5, 1.3), seed = seed,
        ) to sides
    }
}
