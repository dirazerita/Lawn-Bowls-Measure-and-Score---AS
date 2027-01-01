package com.jodmdia.bowlsmeasure.engine.measure

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsSource
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.vision.BallMark
import com.jodmdia.bowlsmeasure.engine.vision.MarkOrigin
import kotlin.math.asin
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadGeometryTest {

    private val cam = CameraIntrinsics(1500.0, 1500.0, 1000.0, 750.0, 2000, 1500)
    private val down = Vec3(0.0, 0.0, 1.0)

    /** Exact mark of a ball at ([x], [y]) on the green for a level camera at height [h]. */
    private fun mark(x: Double, y: Double, radius: Double, h: Double, sigma: Double = 0.15): BallMark {
        val c = Vec3(x, y, h - radius)
        val p = cam.project(c)
        val local = 2 * cam.focal * tan(asin(radius / c.length()) / 2)
        return BallMark(p.x, p.y, local, local, 0.0, sigma, sigma, MarkOrigin.SNAPPED)
    }

    private fun scene(h: Double, bowls: List<Triple<Double, Double, Side?>>, radius: Double = 60.0, spec: BowlSpec = BowlSpec.Diameter(120.0), sigma: Double = 0.15) = HeadScene(
        cam, IntrinsicsSource.CALIBRATION, down, mark(50.0, -30.0, 31.75, h, sigma), JackSpec.Grass,
        bowls.mapIndexed { i, b -> BowlMark(i, mark(50.0 + b.first, -30.0 + b.second, radius, h, sigma), b.third) },
        Side.entries.associateWith { spec },
    )

    private fun gap(d: Double, r: Double = 60.0) = hypot(d, r - 31.75) - r - 31.75

    @Test
    fun `exact circles give exact gaps`() {
        val r = HeadMeasurer().measure(scene(1400.0, listOf(Triple(200.0, 0.0, Side.A), Triple(0.0, 350.0, Side.B), Triple(-400.0, -300.0, Side.A))))
        assertEquals(1400.0, r.cameraHeightMm, 0.01)
        assertEquals(gap(200.0), r.bowls[0].gapMm, 0.05)
        assertEquals(gap(350.0), r.bowls[1].gapMm, 0.05)
        assertEquals(gap(500.0), r.bowls[2].gapMm, 0.05)
        assertEquals(listOf(1, 2, 3), r.bowls.map { it.rank })
    }

    @Test
    fun `bowl size from the photo matches the real size`() {
        val r = HeadMeasurer().measure(scene(1400.0, listOf(Triple(300.0, 100.0, Side.A)), radius = 63.5, spec = BowlSpec.FromPhoto))
        assertEquals(127.0, r.bowls[0].seenDiameterMm, 0.05)
        assertEquals(gap(hypot(300.0, 100.0), 63.5), r.bowls[0].gapMm, 0.05)
    }

    @Test
    fun `a 120 mm bowl next to a small jack needs the height correction`() {
        val s = scene(1300.0, listOf(Triple(420.0, 250.0, Side.A)))
        val truth = gap(hypot(420.0, 250.0))
        val with = abs(HeadMeasurer().measure(s).bowls[0].gapMm - truth)
        val without = abs(HeadMeasurer(heightCorrection = false).measure(s).bowls[0].gapMm - truth)
        println("RESULT | parallax, 120 mm bowl at 489 mm: error with correction $with mm, without $without mm")
        assertTrue("with $with, without $without", with < 0.1 && without > 5.0)
    }

    @Test
    fun `two bowls at nearly the same distance are too close to call`() {
        val close = HeadMeasurer().measure(scene(1400.0, listOf(Triple(250.0, 0.0, Side.A), Triple(0.0, 251.0, Side.B))))
        assertTrue(close.tooCloseToCall)
        assertEquals(2, close.contenders.size)
        assertFalse(close.shots!!.certain)
        val clear = HeadMeasurer().measure(scene(1400.0, listOf(Triple(250.0, 0.0, Side.A), Triple(0.0, 290.0, Side.B))))
        assertFalse(clear.tooCloseToCall)
        assertTrue(clear.shots!!.certain)
    }

    @Test
    fun `shots count stops at the nearest bowl of the other side`() {
        val r = HeadMeasurer().measure(scene(1400.0, listOf(
            Triple(150.0, 0.0, Side.B), Triple(0.0, 220.0, Side.B), Triple(-300.0, 0.0, Side.A), Triple(0.0, -420.0, Side.B),
        )))
        assertEquals(Side.B, r.shots!!.side)
        assertEquals(2, r.shots.shots)
        assertTrue(r.shots.certain)
    }

    @Test
    fun `shots need a side for every bowl`() {
        assertNull(HeadMeasurer().measure(scene(1400.0, listOf(Triple(150.0, 0.0, Side.B), Triple(0.0, 220.0, null)))).shots)
    }

    @Test
    fun `one side with every bowl holds them all`() {
        val r = HeadMeasurer().measure(scene(1400.0, listOf(Triple(150.0, 0.0, Side.A), Triple(0.0, 220.0, Side.A))))
        assertEquals(2, r.shots!!.shots)
    }

    @Test
    fun `worse circles widen the range`() {
        val b = listOf(Triple(300.0, 0.0, Side.A))
        val good = HeadMeasurer().measure(scene(1400.0, b)).bowls[0].let { it.highMm - it.lowMm }
        val poor = HeadMeasurer().measure(scene(1400.0, b, sigma = 1.5)).bowls[0].let { it.highMm - it.lowMm }
        assertTrue("$good < $poor", good < poor * 0.5)
    }

    @Test
    fun `the same scene always gives the same answer`() {
        val s = scene(1400.0, listOf(Triple(250.0, 0.0, Side.A), Triple(0.0, 252.0, Side.B)))
        assertEquals(HeadMeasurer().measure(s), HeadMeasurer().measure(s))
    }

    @Test
    fun `wrong jack type is noticed by the size of the bowls`() {
        val s = scene(1400.0, listOf(Triple(250.0, 0.0, Side.A))).copy(jackSpec = JackSpec.CrownGreen)
        assertTrue(HeadWarning.BOWL_SIZE_UNLIKELY in HeadMeasurer().measure(s).warnings)
    }

    @Test
    fun `oval gap equals the ball gap for a round bowl and follows the direction for an oval one`() {
        assertEquals(HeadGeometry.sphereGap(300.0, 0.0, 60.0, 32.0), HeadGeometry.ovalGap(300.0, 0.0, 60.0, 59.999, 0.0, 32.0), 0.05)
        val along = HeadGeometry.ovalGap(300.0, 0.0, 60.0, 54.0, 0.0, 32.0)
        val across = HeadGeometry.ovalGap(0.0, 300.0, 60.0, 54.0, 0.0, 32.0)
        assertEquals(HeadGeometry.sphereGap(300.0, 0.0, 60.0, 32.0), along, 0.01)
        assertEquals(6.0, across - along, 0.4)
    }

    @Test
    fun `units round to what they show`() {
        assertEquals(123.0, LengthUnit.MILLIMETRES.of(123.4), 0.0)
        assertEquals(12.3, LengthUnit.CENTIMETRES.of(123.4), 1e-9)
        assertEquals(4.86, LengthUnit.INCHES.of(123.4), 1e-9)
    }
}
