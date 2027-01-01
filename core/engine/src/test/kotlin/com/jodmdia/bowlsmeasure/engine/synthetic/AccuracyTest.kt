package com.jodmdia.bowlsmeasure.engine.synthetic

import com.jodmdia.bowlsmeasure.engine.measure.HeadMeasurer
import org.junit.Assert.assertTrue
import org.junit.Test

/** The acceptance tests of the master prompt, section 10. Every printed number goes into PROGRESS.md. */
class AccuracyTest {

    @Test
    fun `300 rendered scenes meet the accuracy targets`() {
        val s = Summary(Simulation.run(300))
        s.print("main set: camera 1.2 to 1.6 m, tilt to 5 degrees, oval bowls, size known")
        assertTrue("median ${s.median}", s.median < 3.0)
        assertTrue("95th percentile ${s.p95}", s.p95 < 8.0)
        assertTrue("winner ${s.winnerRight}", s.winnerRight >= 0.98)
        assertTrue("coverage ${s.coverage}", s.coverage >= 0.93)
        assertTrue("shots ${s.shotsRight}", s.shotsRight >= 0.95)
    }

    @Test
    fun `the winner is right when two bowls are nearly level`() {
        val s = Summary(Simulation.run(120, SceneOptions(contestMm = 20.0), firstSeed = 5000))
        s.print("contest set: the two nearest bowls differ by 0 to 20 mm")
        assertTrue("winner ${s.winnerRight}", s.winnerRight >= 0.98)
        assertTrue("some scenes must be too close", s.clearScenes < s.scenes)
        assertTrue("some scenes must be clear", s.clearScenes > s.scenes / 4)
    }

    @Test
    fun `bowl size from the photo is nearly as good as a known size`() {
        val s = Summary(Simulation.run(120, firstSeed = 9000, knownBowlSize = false))
        s.print("size unknown: bowl size worked out from the photo")
        assertTrue("median ${s.median}", s.median < 3.0)
        assertTrue("95th percentile ${s.p95}", s.p95 < 8.0)
        assertTrue("winner ${s.winnerRight}", s.winnerRight >= 0.98)
    }

    @Test
    fun `height correction reduces the error on rendered scenes`() {
        val with = Summary(Simulation.run(60, firstSeed = 3000))
        val without = Summary(Simulation.run(60, firstSeed = 3000, measurer = HeadMeasurer(heightCorrection = false)))
        with.print("parallax set, with height correction")
        without.print("parallax set, without height correction")
        assertTrue("${with.median} vs ${without.median}", with.median < without.median / 2)
    }
}
