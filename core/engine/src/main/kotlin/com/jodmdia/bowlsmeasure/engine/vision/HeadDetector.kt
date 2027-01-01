package com.jodmdia.bowlsmeasure.engine.vision

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.image.PixelPlanes
import com.jodmdia.bowlsmeasure.engine.measure.JackSpec
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/** Circles that the app suggests. The user confirms or corrects every one of them. */
data class Detection(val jack: FitResult?, val bowls: List<FitResult>)

/**
 * Looks for the jack and the bowls with a circular Hough transform on a small copy of the picture, then
 * fits each find on the full picture.
 *
 * The jack is the one ball whose size makes the other balls come out as legal bowls.
 */
class HeadDetector(private val image: PixelPlanes, private val camera: CameraIntrinsics) {

    private class Blob(val x: Double, val y: Double, val r: Double, val score: Double, val brightness: Double)

    private val factor = max(1, ceil(max(image.width, image.height) / SMALL_SIDE).toInt())
    private val fitter = CircleFitter(image, camera)

    fun detect(jackSpec: JackSpec, maxBowls: Int = 16): Detection {
        val small = image.downsample(factor)
        val f = camera.focal / factor
        val jackR = jackSpec.diameterMm / 2
        val minR = f * jackR / (MAX_HEIGHT - jackR) * 0.92
        val maxR = f * BOWL_MAX / (MIN_HEIGHT - BOWL_MAX) * 1.05
        if (minR < 3) return Detection(null, emptyList())
        val blobs = hough(small, minR, maxR)
        val jackMax = f * jackR / (MIN_HEIGHT - jackR) * 1.05

        // A bowl carries rings and discs that look like small balls. Anything inside a larger ball is one of those.
        val outer = blobs.filter { b -> blobs.none { it !== b && it.r > b.r * 1.25 && hypot(it.x - b.x, it.y - b.y) < it.r * 0.8 && it.score > b.score * 0.6 } }
        val ratioLow = BOWL_MIN * 0.93 / jackR
        val ratioHigh = BOWL_MAX * 1.06 / jackR
        val pick = outer.filter { it.r <= jackMax }.maxByOrNull { j ->
            val family = outer.filter { it !== j && it.r / j.r in ratioLow..ratioHigh }.sumOf { it.score }
            // White and yellow jacks are the brightest balls on the green.
            j.score * (0.4 + j.brightness) * 2 + minOf(family, 4.0)
        } ?: return Detection(null, fitAll(outer.filter { it.r > minR * 1.6 }, maxBowls))

        val jack = fit(pick, oval = false)
        val scale = jack?.let { it.mark.radius / factor } ?: pick.r
        // The jack sets the scale, so every bowl is looked for at the size that a real bowl must have.
        val expected = scale * (BOWL_MIN + BOWL_MAX) / 2 * 0.97 / jackR
        val bowls = outer.filter { it !== pick && hypot(it.x - pick.x, it.y - pick.y) > expected * 0.9 && it.r / scale in ratioLow * 0.65..ratioHigh * 1.2 }
            .map { Blob(it.x, it.y, expected * facing(it.x * factor, it.y * factor) / facing(pick.x * factor, pick.y * factor), it.score, it.brightness) }
        val fits = fitAll(bowls, maxBowls * 3).filter {
            val seen = it.mark.radius / facing(it.mark.u, it.mark.v) * facing(pick.x * factor, pick.y * factor)
            seen / factor / scale in ratioLow..ratioHigh
        }
        return Detection(jack?.takeIf { it.support >= JACK_SUPPORT }, fits.take(maxBowls))
    }

    /** A ball towards the edge of the picture is farther from the camera, so its outline covers a smaller angle. */
    private fun facing(u: Double, v: Double): Double = camera.ray(u, v).z

    private fun fitAll(blobs: List<Blob>, limit: Int): List<FitResult> {
        val kept = ArrayList<FitResult>()
        for (b in blobs.sortedByDescending { it.score }.take(limit)) {
            val r = fit(b, oval = true) ?: continue
            if (r.support < BOWL_SUPPORT) continue
            // Two balls cannot share the same place.
            if (kept.any { hypot(it.mark.u - r.mark.u, it.mark.v - r.mark.v) < (it.mark.radius + r.mark.radius) * 0.75 }) continue
            kept += r
        }
        return kept
    }

    private fun fit(b: Blob, oval: Boolean): FitResult? {
        val u = (b.x + 0.5) * factor - 0.5
        val v = (b.y + 0.5) * factor - 0.5
        val r = b.r * factor
        return fitter.fit(u, v, r, r * 0.85, r * 1.18, r * 0.35, oval)
    }

    private fun hough(s: PixelPlanes, minR: Double, maxR: Double): List<Blob> {
        val w = s.width
        val h = s.height
        val radii = ArrayList<Double>()
        var r = minR
        while (r <= maxR) { radii += r; r += max(0.7, r * 0.05) }
        val votes = Array(radii.size) { FloatArray(w * h) }
        val d = s.offSurface
        val l = s.luma
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val gx = sobelX(d, i, w)
            val gy = sobelY(d, i, w)
            val g = sqrt(gx * gx + gy * gy)
            if (g >= EDGE) {
                // Colour grows towards the inside of a ball, so only that direction gets a vote.
                vote(votes, radii, w, h, x, y, gx / g, gy / g, minOf(1f, g / (EDGE * 2)))
                continue
            }
            // Weak colour, for example a green bowl on grass: brightness helps, in both directions.
            val lx = sobelX(l, i, w)
            val ly = sobelY(l, i, w)
            val k = sqrt(lx * lx + ly * ly)
            if (k >= EDGE * 1.5f) {
                vote(votes, radii, w, h, x, y, lx / k, ly / k, 0.35f)
                vote(votes, radii, w, h, x, y, -lx / k, -ly / k, 0.35f)
            }
        }
        // Bowls are oval by up to a tenth, so their votes spread over a few pixels. The box sum gathers them.
        for (k in radii.indices) {
            boxSum(votes[k], w, h, if (radii[k] > WIDE_FROM) 2 else 1, (1 / (2 * PI * radii[k])).toFloat())
        }
        val found = ArrayList<Blob>()
        for (k in radii.indices) {
            val a = votes[k]
            val half = max(1, radii[k].toInt() / 2)
            for (y in 2 until h - 2) for (x in 2 until w - 2) {
                val i = y * w + x
                if (a[i] < MIN_SCORE || !isPeak(votes, k, i, w)) continue
                found += Blob(x.toDouble(), y.toDouble(), radii[k], a[i].toDouble(), brightness(l, x, y, half, w, h))
            }
        }
        // Keep the best of each cluster.
        val kept = ArrayList<Blob>()
        for (b in found.sortedByDescending { it.score }) {
            if (kept.none { hypot(it.x - b.x, it.y - b.y) < 0.5 * max(it.r, b.r) && b.r / it.r in 0.72..1.38 }) kept += b
            if (kept.size >= 80) break
        }
        return kept
    }

    private fun vote(votes: Array<FloatArray>, radii: List<Double>, w: Int, h: Int, x: Int, y: Int, nx: Float, ny: Float, weight: Float) {
        for (k in radii.indices) {
            val cx = Math.round(x + nx * radii[k]).toInt()
            val cy = Math.round(y + ny * radii[k]).toInt()
            if (cx in 0 until w && cy in 0 until h) votes[k][cy * w + cx] += weight
        }
    }

    private fun boxSum(a: FloatArray, w: Int, h: Int, half: Int, scale: Float) {
        val t = FloatArray(a.size)
        for (y in 0 until h) for (x in half until w - half) {
            var s = 0f
            for (d in -half..half) s += a[y * w + x + d]
            t[y * w + x] = s
        }
        a.fill(0f)
        for (y in half until h - half) for (x in half until w - half) {
            var s = 0f
            for (d in -half..half) s += t[(y + d) * w + x]
            a[y * w + x] = s * scale
        }
    }

    private fun isPeak(v: Array<FloatArray>, k: Int, i: Int, w: Int): Boolean {
        val own = v[k][i]
        for (q in max(0, k - 1)..minOf(v.lastIndex, k + 1)) for (dy in -1..1) for (dx in -1..1) {
            if (v[q][i + dy * w + dx] > own) return false
        }
        return true
    }

    private fun brightness(l: FloatArray, x: Int, y: Int, r: Int, w: Int, h: Int): Double {
        var s = 0.0
        var n = 0
        for (dy in -r..r) for (dx in -r..r) {
            val px = x + dx
            val py = y + dy
            if (px in 0 until w && py in 0 until h) { s += l[py * w + px]; n++ }
        }
        return s / n / 255.0
    }

    private fun sobelX(p: FloatArray, i: Int, w: Int) =
        ((p[i + 1 - w] - p[i - 1 - w]) + 2 * (p[i + 1] - p[i - 1]) + (p[i + 1 + w] - p[i - 1 + w])) / 4f

    private fun sobelY(p: FloatArray, i: Int, w: Int) =
        ((p[i + w - 1] - p[i - w - 1]) + 2 * (p[i + w] - p[i - w]) + (p[i + w + 1] - p[i - w + 1])) / 4f

    private companion object {
        const val SMALL_SIDE = 520.0
        const val MIN_HEIGHT = 950.0
        const val MAX_HEIGHT = 2000.0
        const val BOWL_MIN = 56.0
        const val BOWL_MAX = 67.0
        const val EDGE = 14f
        const val MIN_SCORE = 0.3f
        const val WIDE_FROM = 11.0
        const val JACK_SUPPORT = 0.6
        const val BOWL_SUPPORT = 0.55
    }
}
