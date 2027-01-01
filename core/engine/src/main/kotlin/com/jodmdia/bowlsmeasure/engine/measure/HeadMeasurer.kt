package com.jodmdia.bowlsmeasure.engine.measure

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsSource
import com.jodmdia.bowlsmeasure.engine.camera.Rotation
import com.jodmdia.bowlsmeasure.engine.camera.Tilt
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.vision.BallMark
import com.jodmdia.bowlsmeasure.engine.vision.MarkOrigin
import com.jodmdia.bowlsmeasure.engine.vision.angularRadius
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.serialization.Serializable

@Serializable
data class BowlMark(
    val id: Int,
    val mark: BallMark,
    /** Null until the user says whose bowl it is. */
    val side: Side? = null,
)

/** Everything that one measurement depends on. */
data class HeadScene(
    val camera: CameraIntrinsics,
    val intrinsicsSource: IntrinsicsSource,
    /** Direction of gravity in the picture. */
    val gravity: Vec3,
    val jack: BallMark,
    val jackSpec: JackSpec,
    val bowls: List<BowlMark>,
    val bowlSpec: Map<Side, BowlSpec> = emptyMap(),
)

data class BowlResult(
    val id: Int,
    val side: Side?,
    /** 1 for the closest bowl. */
    val rank: Int,
    /** Nearest distance between the surfaces of jack and bowl. Never below zero. */
    val gapMm: Double,
    /** 95% range. */
    val lowMm: Double,
    val highMm: Double,
    /** Chance, 0 to 1, that this bowl is closer than the next one in the list. 1 for the last. */
    val closerThanNext: Double,
    /** Bowl size that the picture itself shows, in mm. */
    val seenDiameterMm: Double,
    /** Bowl centre relative to the jack centre, in mm, for the plan drawing. */
    val offsetXmm: Double,
    val offsetYmm: Double,
) {
    val tooCloseToNext: Boolean get() = closerThanNext < HeadMeasurer.CONFIDENCE
}

/** Shots held by one side. */
data class ShotCount(
    val side: Side,
    val shots: Int,
    /** False when another count is not ruled out at 95%. */
    val certain: Boolean,
    /** Smallest and largest count for [side] inside the 95% range. Zero means the other side may hold shot. */
    val least: Int,
    val most: Int,
)

enum class HeadWarning {
    /** The camera was closer or farther than the tested range. */
    CAMERA_TOO_LOW,
    CAMERA_TOO_HIGH,

    /** The bowls look much larger or smaller than legal bowls, so the jack type or a circle is wrong. */
    BOWL_SIZE_UNLIKELY,

    /** The bowls do not match the size that the user set. */
    BOWL_SIZE_DIFFERS,

    /** At least one circle is where the user put it and not on an edge that was found. */
    HAND_PLACED,
}

data class HeadResult(
    val bowls: List<BowlResult>,
    val cameraHeightMm: Double,
    /** Ids of every bowl that may be the closest one. More than one means "too close to call". */
    val contenders: List<Int>,
    /** Null until every bowl has a side. */
    val shots: ShotCount?,
    val warnings: Set<HeadWarning>,
) {
    val tooCloseToCall: Boolean get() = contenders.size > 1
}

/**
 * Ranks the bowls around a jack and works out how sure the ranking is.
 *
 * Errors are propagated with a Monte Carlo run: every sample moves the jack size, the bowl sizes, the
 * focal length, the tilt and every circle by a plausible error, then measures the whole head again.
 * All bowls share the jack and the camera within one sample, so errors that push every bowl the same way
 * do not make a clear order look doubtful.
 */
class HeadMeasurer(
    private val samples: Int = 500,
    private val seed: Long = 20270101L,
    /** False ignores the height of each ball. Only for tests that show what the correction is worth. */
    private val heightCorrection: Boolean = true,
) {


    fun measure(scene: HeadScene): HeadResult {
        require(scene.bowls.isNotEmpty()) { "No bowls to measure" }
        val n = scene.bowls.size
        val level = Tilt.levelling(scene.gravity)
        val exact = Draw(n)
        val nominal = DoubleArray(n)
        val detail = Detail(n)
        solve(scene, level, exact, nominal, detail)

        val random = Random(seed)
        val runs = Array(n) { DoubleArray(samples) }
        val gaps = DoubleArray(n)
        val draw = Draw(n)
        for (s in 0 until samples) {
            draw.randomize(random, scene)
            solve(scene, level, draw, gaps, null)
            for (i in 0 until n) runs[i][s] = gaps[i]
        }

        val order = (0 until n).sortedBy { nominal[it] }
        val first = order.first()
        val contenders = order.filter { it == first || closer(runs[first], runs[it]) < CONFIDENCE }
        val results = order.mapIndexed { pos, i ->
            val sorted = runs[i].sortedArray()
            BowlResult(
                id = scene.bowls[i].id,
                side = scene.bowls[i].side,
                rank = pos + 1,
                gapMm = nominal[i].coerceAtLeast(0.0),
                lowMm = minOf(percentile(sorted, 0.025), nominal[i]).coerceAtLeast(0.0),
                highMm = maxOf(percentile(sorted, 0.975), nominal[i]).coerceAtLeast(0.0),
                closerThanNext = if (pos == n - 1) 1.0 else closer(runs[i], runs[order[pos + 1]]),
                seenDiameterMm = detail.seenRadius[i] * 2,
                offsetXmm = detail.dx[i],
                offsetYmm = detail.dy[i],
            )
        }
        return HeadResult(
            bowls = results,
            cameraHeightMm = detail.height,
            contenders = contenders.map { scene.bowls[it].id },
            shots = countShots(scene, nominal, runs),
            warnings = warnings(scene, detail),
        )
    }

    /** One set of errors. All zero gives the best estimate. */
    private class Draw(n: Int) {
        var jackD = 0.0
        var focal = 1.0
        var tipX = 0.0
        var tipY = 0.0
        var jackU = 0.0
        var jackV = 0.0
        var jackR = 0.0
        val u = DoubleArray(n)
        val v = DoubleArray(n)
        val major = DoubleArray(n)
        val minor = DoubleArray(n)
        val size = DoubleArray(n)

        fun randomize(r: Random, scene: HeadScene) {
            jackD = r.nextGaussian() * scene.jackSpec.sigmaMm
            focal = 1.0 + r.nextGaussian() * scene.intrinsicsSource.focalRelativeSigma
            tipX = r.nextGaussian() * TILT_SIGMA
            tipY = r.nextGaussian() * TILT_SIGMA
            jackU = r.nextGaussian() * scene.jack.sigmaCentre
            jackV = r.nextGaussian() * scene.jack.sigmaCentre
            jackR = r.nextGaussian() * scene.jack.sigmaRadius
            val batch = r.nextGaussian() * BOWL_SIZE_SIGMA
            for (i in u.indices) {
                val m = scene.bowls[i].mark
                u[i] = r.nextGaussian() * m.sigmaCentre
                v[i] = r.nextGaussian() * m.sigmaCentre
                val both = r.nextGaussian() * m.sigmaRadius
                // A hand-drawn circle cannot show that the bowl is oval, so its shape stays open.
                val shape = r.nextGaussian() * if (m.isRound) m.radius * UNKNOWN_SHAPE else m.sigmaRadius
                major[i] = both + shape * 0.5
                minor[i] = both - shape * 0.5
                size[i] = batch + r.nextGaussian() * BOWL_SIZE_SIGMA
            }
        }
    }

    private class Detail(n: Int) {
        val dx = DoubleArray(n)
        val dy = DoubleArray(n)
        val seenRadius = DoubleArray(n)
        var height = 0.0
    }

    private fun solve(scene: HeadScene, level: Rotation, d: Draw, out: DoubleArray, detail: Detail?) {
        val f = scene.camera.focal * d.focal
        val cam = scene.camera.copy(fx = scene.camera.fx * d.focal, fy = scene.camera.fy * d.focal)
        val turn = if (d.tipX == 0.0 && d.tipY == 0.0) level else Rotation.tip(d.tipX, d.tipY).after(level)
        val jackRadius = (scene.jackSpec.diameterMm + d.jackD) / 2
        val jackRay = turn.apply(cam.ray(scene.jack.u + d.jackU, scene.jack.v + d.jackV))
        val jackAngle = angularRadius((scene.jack.radius + d.jackR).coerceAtLeast(1.0), f)
        val jack = HeadGeometry.ballCentre(jackRay, jackAngle, jackRadius)
        val height = HeadGeometry.cameraHeight(jack, jackRadius)
        detail?.height = height

        for (i in out.indices) {
            val b = scene.bowls[i]
            val m = b.mark
            val ray = turn.apply(cam.ray(m.u + d.u[i], m.v + d.v[i]))
            val a = (m.semiMajor + d.major[i]).coerceAtLeast(1.0)
            val c = (m.semiMinor + d.minor[i]).coerceAtLeast(1.0)
            val seen = HeadGeometry.bowlRadius(ray, angularRadius(maxOf(a, c), f), height)
            val running = when (val spec = b.side?.let { scene.bowlSpec[it] } ?: BowlSpec.FromPhoto) {
                BowlSpec.FromPhoto -> seen.coerceIn(BowlSpec.LEGAL_MIN_MM / 2 - 2, BowlSpec.LEGAL_MAX_MM / 2 + 2)
                is BowlSpec.Diameter -> (spec.mm + d.size[i]) / 2
            }
            val centre = if (heightCorrection) {
                HeadGeometry.bowlCentre(ray, height, running)
            } else {
                ray * (jack.z / ray.z)
            }
            val dx = centre.x - jack.x
            val dy = centre.y - jack.y
            val ratio = (minOf(a, c) / maxOf(a, c)).coerceIn(MIN_RATIO, 1.0)
            val angle = levelledAngle(turn, cam, m, if (a >= c) m.angle else m.angle + Math.PI / 2)
            out[i] = HeadGeometry.ovalGap(dx, dy, running, running * ratio, angle, jackRadius)
            if (detail != null) {
                detail.dx[i] = dx
                detail.dy[i] = dy
                detail.seenRadius[i] = seen
            }
        }
    }

    /** Tilt under 5 degrees turns directions by far less than the fit error, but it costs nothing to apply. */
    private fun levelledAngle(turn: Rotation, cam: CameraIntrinsics, m: BallMark, angle: Double): Double {
        if (m.isRound) return angle
        val p = turn.apply(cam.ray(m.u, m.v))
        val q = turn.apply(cam.ray(m.u + cos(angle) * m.radius, m.v + sin(angle) * m.radius))
        return kotlin.math.atan2(q.y / q.z - p.y / p.z, q.x / q.z - p.x / p.z)
    }

    private fun countShots(scene: HeadScene, nominal: DoubleArray, runs: Array<DoubleArray>): ShotCount? {
        val sides = scene.bowls.map { it.side ?: return null }
        val best = signedShots(sides) { nominal[it] }
        val counts = IntArray(samples) { s -> signedShots(sides) { runs[it][s] } }
        val side = if (best > 0) Side.A else Side.B
        val sign = if (best > 0) 1 else -1
        val own = counts.map { (it * sign).coerceAtLeast(0) }.sorted()
        val same = counts.count { it == best }.toDouble() / samples
        val certain = same >= CONFIDENCE
        return ShotCount(
            side = side,
            shots = best * sign,
            certain = certain,
            least = if (certain) best * sign else own[(samples * 0.025).toInt()],
            most = if (certain) best * sign else own[((samples - 1) * 0.975).toInt()],
        )
    }

    /** Shots for side A as a positive number, for side B as a negative one. */
    private inline fun signedShots(sides: List<Side>, gap: (Int) -> Double): Int {
        var nearestA = Double.MAX_VALUE
        var nearestB = Double.MAX_VALUE
        for (i in sides.indices) {
            val g = gap(i)
            if (sides[i] == Side.A) nearestA = minOf(nearestA, g) else nearestB = minOf(nearestB, g)
        }
        var shots = 0
        for (i in sides.indices) {
            if (nearestA < nearestB) {
                if (sides[i] == Side.A && gap(i) < nearestB) shots++
            } else if (sides[i] == Side.B && gap(i) < nearestA) shots--
        }
        return shots
    }

    private fun warnings(scene: HeadScene, detail: Detail): Set<HeadWarning> = buildSet {
        if (detail.height < MIN_HEIGHT_MM) add(HeadWarning.CAMERA_TOO_LOW)
        if (detail.height > MAX_HEIGHT_MM) add(HeadWarning.CAMERA_TOO_HIGH)
        val seen = detail.seenRadius.map { it * 2 }.sorted()
        val middle = seen[seen.size / 2]
        if (middle < BowlSpec.LEGAL_MIN_MM - 8 || middle > BowlSpec.LEGAL_MAX_MM + 8) {
            add(HeadWarning.BOWL_SIZE_UNLIKELY)
        } else {
            for (i in scene.bowls.indices) {
                val set = scene.bowls[i].side?.let { scene.bowlSpec[it] } as? BowlSpec.Diameter ?: continue
                if (kotlin.math.abs(detail.seenRadius[i] * 2 - set.mm) > 8) add(HeadWarning.BOWL_SIZE_DIFFERS)
            }
        }
        if (scene.jack.origin == MarkOrigin.MANUAL || scene.bowls.any { it.mark.origin == MarkOrigin.MANUAL }) {
            add(HeadWarning.HAND_PLACED)
        }
    }

    private fun closer(a: DoubleArray, b: DoubleArray): Double {
        var wins = 0.0
        for (i in a.indices) wins += if (a[i] < b[i]) 1.0 else if (a[i] == b[i]) 0.5 else 0.0
        return wins / a.size
    }

    private fun percentile(sorted: DoubleArray, p: Double): Double {
        val at = p * (sorted.size - 1)
        val i = at.toInt()
        val k = at - i
        return if (i + 1 < sorted.size) sorted[i] * (1 - k) + sorted[i + 1] * k else sorted[i]
    }

    companion object {
        const val CONFIDENCE = 0.95

        /** Range of the synthetic accuracy test, with a small margin. */
        const val MIN_HEIGHT_MM = 1000.0
        const val MAX_HEIGHT_MM = 1900.0

        /** Gravity sensor error and a green that is not perfectly level, per axis: 0.6 degrees. */
        private val TILT_SIGMA = Math.toRadians(0.6)

        /** Bowls of one marked size differ by wear and maker. Half shared by a set, half per bowl, in mm. */
        private const val BOWL_SIZE_SIGMA = 0.5

        /** Spread of the long to short half width when the shape is not known, as a share of the radius. */
        private const val UNKNOWN_SHAPE = 0.05
        private const val MIN_RATIO = 0.82
    }
}
