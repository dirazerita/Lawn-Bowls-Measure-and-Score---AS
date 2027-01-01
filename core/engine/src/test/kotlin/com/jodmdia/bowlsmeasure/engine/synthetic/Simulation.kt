package com.jodmdia.bowlsmeasure.engine.synthetic

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsSource
import com.jodmdia.bowlsmeasure.engine.camera.Rotation
import com.jodmdia.bowlsmeasure.engine.image.PixelPlanes
import com.jodmdia.bowlsmeasure.engine.measure.BowlMark
import com.jodmdia.bowlsmeasure.engine.measure.BowlSpec
import com.jodmdia.bowlsmeasure.engine.measure.HeadMeasurer
import com.jodmdia.bowlsmeasure.engine.measure.HeadResult
import com.jodmdia.bowlsmeasure.engine.measure.HeadScene
import com.jodmdia.bowlsmeasure.engine.measure.JackSpec
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.vision.BallMark
import com.jodmdia.bowlsmeasure.engine.vision.CircleFitter
import java.util.Random
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.roundToInt

/** One bowl measured in one scene. */
class GapSample(val truth: Double, val measured: Double, val low: Double, val high: Double, val snapped: Boolean) {
    val error get() = measured - truth
    val inside get() = truth in low..high
}

class SceneReport(
    val seed: Long,
    val gaps: List<GapSample>,
    val result: HeadResult,
    val trueWinner: Int,
    val trueShots: Int,
    val trueShotSide: Side,
    val jackSnapped: Boolean,
) {
    val winnerRight get() = result.bowls.first().id == trueWinner
}

/**
 * Runs the full path of the app on rendered pictures: rough taps, edge fit, geometry, uncertainty.
 * The phone's own errors are simulated too: gravity sensor, focal length and image centre are all slightly off.
 */
object Simulation {

    fun run(
        scenes: Int,
        options: SceneOptions = SceneOptions(),
        firstSeed: Long = 1,
        knownBowlSize: Boolean = true,
        measurer: HeadMeasurer = HeadMeasurer(),
    ): List<SceneReport> = IntStream.range(0, scenes).parallel().mapToObj { i ->
        one(firstSeed + i, options, knownBowlSize, measurer)
    }.toList()

    fun one(seed: Long, options: SceneOptions, knownBowlSize: Boolean, measurer: HeadMeasurer): SceneReport {
        val (scene, sides) = RandomScenes.scene(seed, options)
        val image = SceneRenderer.render(scene, fullFrame = false)
        return measure(seed, scene, sides, image, knownBowlSize, measurer)
    }

    fun believedCamera(scene: TrueScene, r: Random): CameraIntrinsics {
        val k = 1 + r.nextGaussian() * 0.003
        return scene.camera.copy(
            fx = scene.camera.fx * k, fy = scene.camera.fy * k,
            cx = scene.camera.cx + r.nextGaussian() * 4, cy = scene.camera.cy + r.nextGaussian() * 4,
        )
    }

    fun measure(
        seed: Long,
        scene: TrueScene,
        sides: List<Int>,
        image: PixelPlanes,
        knownBowlSize: Boolean,
        measurer: HeadMeasurer,
    ): SceneReport {
        val r = Random(seed + 991)
        val camera = believedCamera(scene, r)
        val gravity = Rotation.tip(Math.toRadians(r.nextGaussian() * 0.3), Math.toRadians(r.nextGaussian() * 0.3))
            .apply(scene.gravity)
        val fitter = CircleFitter(image, camera)

        var allSnapped = true
        fun mark(b: TrueBall, oval: Boolean): BallMark {
            val p = scene.project(b.x, b.y, b.running)
            val radius = scene.camera.focal * b.running / (scene.height - b.running)
            // A thumb lands within a quarter of the radius, and the first circle has roughly the right size.
            val u = p[0] + (r.nextDouble() - 0.5) * radius * 0.5
            val v = p[1] + (r.nextDouble() - 0.5) * radius * 0.5
            val guess = radius * (0.85 + r.nextDouble() * 0.3)
            val fit = fitter.fit(u, v, guess, allowOval = oval)
            if (fit != null) return fit.mark
            allSnapped = false
            // No edge found: the user then drags the circle with the magnifier, to about 2%.
            return BallMark.manual(
                p[0] + r.nextGaussian() * radius * 0.02,
                p[1] + r.nextGaussian() * radius * 0.02,
                radius * (1 + r.nextGaussian() * 0.02),
            )
        }

        val jack = mark(scene.jack, false)
        val jackSnapped = allSnapped
        val snapped = ArrayList<Boolean>()
        val marks = scene.bowls.mapIndexed { i, b ->
            allSnapped = true
            BowlMark(i, mark(b, true), Side.entries[sides[i]]).also { snapped += allSnapped }
        }
        val spec = if (knownBowlSize) {
            Side.entries.associateWith { s ->
                // The size stamped on the bowl: what the renderer used before its 0.5 mm spread.
                val ball = scene.bowls.filterIndexed { i, _ -> sides[i] == s.ordinal }.first().running * 2
                BowlSpec.Diameter(listOf(116.0, 118.0, 121.0, 122.5, 124.0, 125.5, 127.0).minBy { abs(it - ball) })
            }
        } else {
            emptyMap()
        }
        val result = measurer.measure(
            HeadScene(camera, IntrinsicsSource.CALIBRATION, gravity, jack, JackSpec.Grass, marks, spec),
        )
        val truth = scene.bowls.map { scene.trueGap(it) }
        val winner = truth.indices.minBy { truth[it] }
        val winSide = sides[winner]
        val rival = truth.indices.filter { sides[it] != winSide }.minOfOrNull { truth[it] } ?: Double.MAX_VALUE
        val byId = result.bowls.associateBy { it.id }
        return SceneReport(
            seed = seed,
            gaps = truth.indices.map { i ->
                val b = byId.getValue(i)
                GapSample(truth[i], b.gapMm, b.lowMm, b.highMm, snapped[i])
            },
            result = result,
            trueWinner = winner,
            trueShots = truth.indices.count { sides[it] == winSide && truth[it] < rival },
            trueShotSide = Side.entries[winSide],
            jackSnapped = jackSnapped,
        )
    }
}

class Summary(reports: List<SceneReport>) {
    private val all = reports.flatMap { it.gaps }
    private val abs = all.map { abs(it.error) }.sorted()
    private val clear = reports.filter { !it.result.tooCloseToCall }
    private val sure = reports.filter { it.result.shots!!.certain }
    val scenes = reports.size
    val bowls = all.size
    val median = abs[abs.size / 2]
    val p95 = abs[(abs.size * 0.95).toInt()]
    val worst = abs.last()
    val bias = all.sumOf { it.error } / all.size
    val coverage = all.count { it.inside }.toDouble() / all.size
    val clearScenes = clear.size
    val winnerRight = clear.count { it.winnerRight }.toDouble() / clear.size.coerceAtLeast(1)
    val winnerRightAll = reports.count { it.winnerRight }.toDouble() / reports.size
    val shotsSure = sure.size
    val shotsRight = sure.count {
        it.result.shots!!.shots == it.trueShots && it.result.shots.side == it.trueShotSide
    }.toDouble() / sure.size.coerceAtLeast(1)
    val bowlsSnapped = all.count { it.snapped }.toDouble() / all.size
    val jacksSnapped = reports.count { it.jackSnapped }.toDouble() / reports.size

    fun print(title: String) {
        fun f(v: Double) = ((v * 100).roundToInt() / 100.0).toString()
        fun pc(v: Double) = ((v * 1000).roundToInt() / 10.0).toString() + "%"
        println("RESULT | $title")
        println("RESULT |   scenes $scenes, bowls $bowls, jacks snapped ${pc(jacksSnapped)}, bowls snapped ${pc(bowlsSnapped)}")
        println("RESULT |   gap error: median ${f(median)} mm, 95th percentile ${f(p95)} mm, worst ${f(worst)} mm, mean signed ${f(bias)} mm")
        println("RESULT |   truth inside the stated 95% range: ${pc(coverage)}")
        println("RESULT |   winner right: ${pc(winnerRight)} of $clearScenes clear scenes, ${pc(winnerRightAll)} of all scenes")
        println("RESULT |   shots right: ${pc(shotsRight)} of $shotsSure scenes with a sure count")
    }
}
