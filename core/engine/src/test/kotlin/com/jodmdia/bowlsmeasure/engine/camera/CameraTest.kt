package com.jodmdia.bowlsmeasure.engine.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraTest {

    private val sensor = SensorDescription(
        calibration = null,
        focalLengthMm = 6.0, sensorWidthMm = 8.0, sensorHeightMm = 6.0,
        pixelArrayWidth = 4000, pixelArrayHeight = 3000,
        activeArray = SensorRect(0.0, 0.0, 4000.0, 3000.0),
    )

    @Test
    fun `focal length comes from the physical sensor when there is no calibration`() {
        val r = IntrinsicsResolver.resolve(sensor, 2000, 1500, 0)
        assertEquals(IntrinsicsSource.PHYSICAL, r.source)
        assertEquals(1500.0, r.intrinsics.fx, 1e-9)
        assertEquals(999.5, r.intrinsics.cx, 1e-9)
        assertEquals(749.5, r.intrinsics.cy, 1e-9)
    }

    @Test
    fun `calibration wins when it is plausible`() {
        val r = IntrinsicsResolver.resolve(sensor.copy(calibration = doubleArrayOf(3050.0, 3040.0, 2010.0, 1490.0, 0.0)), 4000, 3000, 0)
        assertEquals(IntrinsicsSource.CALIBRATION, r.source)
        assertEquals(3050.0, r.intrinsics.fx, 1e-9)
        assertEquals(2009.5, r.intrinsics.cx, 1e-9)
    }

    @Test
    fun `zero or absurd calibration is ignored`() {
        for (bad in listOf(
            doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0),
            doubleArrayOf(9000.0, 9000.0, 2000.0, 1500.0, 0.0),
            doubleArrayOf(3000.0, 3000.0, 100.0, 1500.0, 0.0),
            doubleArrayOf(3000.0),
        )) {
            assertEquals(IntrinsicsSource.PHYSICAL, IntrinsicsResolver.resolve(sensor.copy(calibration = bad), 4000, 3000, 0).source)
        }
    }

    @Test
    fun `a wide output crops top and bottom`() {
        val r = IntrinsicsResolver.resolve(sensor, 1600, 900, 0).intrinsics
        assertEquals(3000.0 / 2.5, r.fx, 1e-9)
        assertEquals(799.5, r.cx, 1e-9)
        assertEquals(449.5, r.cy, 1e-9)
    }

    @Test
    fun `digital zoom raises the focal length in pixels`() {
        val r = IntrinsicsResolver.resolve(sensor.copy(cropRegion = SensorRect(1000.0, 750.0, 2000.0, 1500.0)), 2000, 1500, 0).intrinsics
        assertEquals(3000.0, r.fx, 1e-9)
        assertEquals(999.5, r.cx, 1e-9)
    }

    @Test
    fun `rotation keeps every ray on the same scene point`() {
        val i = CameraIntrinsics(1000.0, 1010.0, 620.0, 410.0, 1200, 800)
        val u = 200.0
        val v = 100.0
        val ray = i.ray(u, v)
        val cw = IntrinsicsResolver.rotate(i, 90)
        assertEquals(800, cw.width)
        // Clockwise: old left goes up, so pixel (u, v) lands on (h - 1 - v, u).
        val r90 = cw.ray(800 - 1 - v, u)
        assertEquals(-ray.y, r90.x, 1e-9)
        assertEquals(ray.x, r90.y, 1e-9)
        val back = IntrinsicsResolver.rotate(cw, 270)
        assertEquals(i.cx, back.cx, 1e-9)
        assertEquals(i.cy, back.cy, 1e-9)
        assertEquals(i.fx, back.fx, 1e-9)
    }

    @Test
    fun `scaling keeps rays`() {
        val i = CameraIntrinsics(3000.0, 3000.0, 2003.0, 1490.0, 4000, 3000)
        val s = i.scaled(0.5, 2000, 1500)
        val a = i.ray(1000.5, 700.5)
        val b = s.ray(500.0, 350.0)
        assertEquals(a.x, b.x, 1e-9)
        assertEquals(a.y, b.y, 1e-9)
    }

    @Test
    fun `tilt is zero for a phone flat above the green and is refused from 5 degrees`() {
        assertEquals(0.0, Tilt.degrees(Tilt.gravityInImage(0.0, 0.0, 9.81)), 1e-6)
        val at = { deg: Double -> Tilt.gravityInImage(0.0, 9.81 * Math.sin(Math.toRadians(deg)), 9.81 * Math.cos(Math.toRadians(deg))) }
        assertTrue(Tilt.isAcceptable(at(4.9)))
        assertFalse(Tilt.isAcceptable(at(5.1)))
        assertEquals(3.0, Tilt.degrees(at(3.0)), 1e-9)
    }

    @Test
    fun `gravity turns with the display`() {
        // Top edge raised in the natural hold: gravity leans to the bottom of the picture.
        val portrait = Tilt.gravityInImage(0.0, 1.0, 9.0)
        assertTrue(portrait.y > 0)
        // Display at 90: the device's plus x is now up. Raising that edge must look the same.
        val landscape = Tilt.gravityInImage(1.0, 0.0, 9.0, 90)
        assertEquals(portrait.x, landscape.x, 1e-9)
        assertEquals(portrait.y, landscape.y, 1e-9)
        val other = Tilt.gravityInImage(-1.0, 0.0, 9.0, 270)
        assertEquals(portrait.y, other.y, 1e-9)
    }

    @Test
    fun `levelling homography moves the point below the camera to the image centre`() {
        val i = CameraIntrinsics(1500.0, 1500.0, 1000.0, 750.0, 2000, 1500)
        val g = Vec3(0.06, -0.03, 1.0).normalized()
        val p = i.project(g)
        val level = Tilt.levelPixel(i, g, p.x, p.y)
        assertEquals(1000.0, level.x, 1e-6)
        assertEquals(750.0, level.y, 1e-6)
    }
}
