package com.jodmdia.bowlsmeasure.engine.synthetic

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.image.PixelPlanes
import com.jodmdia.bowlsmeasure.engine.measure.JackSpec
import com.jodmdia.bowlsmeasure.engine.vision.BallMark
import com.jodmdia.bowlsmeasure.engine.vision.HeadDetector
import com.jodmdia.bowlsmeasure.engine.vision.MarkAssistant
import java.util.stream.IntStream
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Automatic suggestions. They only save taps, so the bar is lower than for the measurement itself. */
class DetectionTest {

    private class Tally(val jack: Boolean, val bowls: Int, val found: Int, val extra: Int, val note: String)

    private fun matches(m: BallMark, s: TrueScene, b: TrueBall): Boolean {
        val p = s.project(b.x, b.y, b.running)
        val r = s.camera.focal * b.running / (s.height - b.running) * s.camera.ray(p[0], p[1]).z
        return hypot(m.u - p[0], m.v - p[1]) < r * 0.12 && m.radius / r in 0.88..1.06
    }

    private fun run(title: String, scenes: Int, first: Long, options: SceneOptions): List<Tally> {
        val t = IntStream.range(0, scenes).parallel().mapToObj { i ->
            val (s, _) = RandomScenes.scene(first + i, options)
            val d = HeadDetector(SceneRenderer.render(s), s.camera).detect(JackSpec.Grass)
            val found = s.bowls.count { b -> d.bowls.any { matches(it.mark, s, b) } }
            val extra = d.bowls.count { m -> s.bowls.none { matches(m.mark, s, it) } }
            val jack = d.jack != null && matches(d.jack!!.mark, s, s.jack)
            Tally(jack, s.bowls.size, found, extra, "${first + i}: jack $jack, $found of ${s.bowls.size}, extra $extra")
        }.toList()
        val bowls = t.sumOf { it.bowls }
        println("RESULT | $title: jack right ${t.count { it.jack }} of ${t.size}, bowls found ${t.sumOf { it.found }} of $bowls, wrong extra circles ${t.sumOf { it.extra }}")
        t.filter { !it.jack || it.found < it.bowls || it.extra > 0 }.take(12).forEach { println("   ${it.note}") }
        return t
    }

    @Test
    fun `suggests the jack and most bowls on grass`() {
        val t = run("auto-detect on grass", 60, 20_000, SceneOptions())
        assertTrue(t.count { it.jack } >= t.size * 0.9)
        assertTrue(t.sumOf { it.found } >= t.sumOf { it.bowls } * 0.85)
        assertTrue(t.sumOf { it.extra } <= t.sumOf { it.bowls } * 0.05)
    }

    @Test
    fun `a careless tap still lands on the right edge`() {
        val hits = IntStream.range(0, 60).parallel().mapToObj { i ->
            val (s, _) = RandomScenes.scene(30_000L + i)
            val rnd = java.util.Random(i.toLong())
            val a = MarkAssistant(SceneRenderer.render(s, fullFrame = false), s.camera)
            fun tap(b: TrueBall): Pair<Double, Double> {
                val p = s.project(b.x, b.y, b.running)
                val r = s.camera.focal * b.running / (s.height - b.running)
                return p[0] + (rnd.nextDouble() - 0.5) * r to p[1] + (rnd.nextDouble() - 0.5) * r
            }
            val jack = tap(s.jack).let { a.jackAt(it.first, it.second, JackSpec.Grass) }
            val ok = s.bowls.count { b -> tap(b).let { matches(a.bowlAt(it.first, it.second, jack, JackSpec.Grass), s, b) } }
            Triple(matches(jack, s, s.jack), ok, s.bowls.size)
        }.toList()
        val jacks = hits.count { it.first }
        println("RESULT | taps up to half a radius off: jack right $jacks of ${hits.size}, bowls right ${hits.sumOf { it.second }} of ${hits.sumOf { it.third }}")
        assertTrue(jacks >= hits.size * 0.95)
        assertTrue(hits.sumOf { it.second } >= hits.sumOf { it.third } * 0.95)
    }

    @Test
    fun `finds nothing on an empty green`() {
        val cam = CameraIntrinsics(1400.0, 1400.0, 767.5, 1023.5, 1536, 2048)
        val (s, _) = RandomScenes.scene(1)
        val empty = TrueScene(cam, 1400.0, s.tilt, TrueBall(9000.0, 9000.0, 32.0, 32.0, 0.0, 0.0, 0.0, 0.0, false, 0.0), emptyList(), s.sun, 0.6, 5.0, 0.8, 3)
        val d = HeadDetector(SceneRenderer.render(empty), cam).detect(JackSpec.Grass)
        assertNull(d.jack)
        assertEquals(0, d.bowls.size)
    }

    @Test
    fun `a tiny picture does not crash`() {
        val cam = CameraIntrinsics(40.0, 40.0, 24.5, 24.5, 50, 50)
        val d = HeadDetector(PixelPlanes.fromArgb(IntArray(2500) { 0x00ff00 }, 50, 50), cam).detect(JackSpec.Grass)
        assertNull(d.jack)
    }
}
