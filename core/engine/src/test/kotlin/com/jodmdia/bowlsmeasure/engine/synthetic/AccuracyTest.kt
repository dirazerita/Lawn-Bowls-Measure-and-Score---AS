package com.jodmdia.bowlsmeasure.engine.synthetic

import org.junit.Assert.assertTrue
import org.junit.Test

/** The acceptance test of the master prompt, section 10. */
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
}
