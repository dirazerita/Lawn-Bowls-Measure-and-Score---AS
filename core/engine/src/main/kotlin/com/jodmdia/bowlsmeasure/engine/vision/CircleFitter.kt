package com.jodmdia.bowlsmeasure.engine.vision

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.image.PixelPlanes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** A circle that was pulled onto a real edge, and how much of that edge was found. */
data class FitResult(
    val mark: BallMark,
    /** Share of the outline, 0 to 1, that has a clear edge on the fitted curve. */
    val support: Double,
    /** Spread of the edge points around the curve, in pixels. */
    val residual: Double,
)

/**
 * Finds the real edge of a ball near a rough circle.
 *
 * 1. Slide and resize the rough circle to where the most of its outline lies on an edge.
 * 2. Cast rays from the centre and keep the strongest brightness or colour steps on each.
 * 3. RANSAC picks the circle that most rays agree on, so shadows, rings and highlights drop out.
 * 4. Weighted least squares refines the centre, the size and, for bowls, the oval shape.
 */
class CircleFitter(private val image: PixelPlanes, private val camera: CameraIntrinsics) {

    /**
     * @param searchRadius how far the centre may be from ([u], [v]), in pixels
     * @param allowOval true for bowls, which are not perfect balls
     * @return null when there is no convincing edge. The caller then keeps the user's own circle.
     */
    fun fit(
        u: Double,
        v: Double,
        radius: Double,
        minRadius: Double = radius * 0.75,
        maxRadius: Double = radius * 1.3,
        searchRadius: Double = radius * 0.4,
        allowOval: Boolean = false,
        seed: Int = 7,
    ): FitResult? {
        if (radius < MIN_RADIUS_PX || !image.contains(u, v)) return null
        var cu = u
        var cv = v
        val coarse = slide(LocalView(camera, cu, cv), radius, minRadius, maxRadius, searchRadius) ?: return null
        LocalView(camera, cu, cv).toImage(coarse.x, coarse.y).let { cu = it.x; cv = it.y }
        var r = coarse.r

        var last: Refined? = null
        repeat(if (allowOval) 3 else 2) { pass ->
            if (!image.contains(cu, cv)) return null
            val view = LocalView(camera, cu, cv)
            val span = if (pass == 0) 0.22 else 0.14
            val peaks = castRays(view, r, max(minRadius * 0.95, r * (1 - span)), min(maxRadius * 1.05, r * (1 + span)))
            val shape = ransac(peaks, r, allowOval, Random(seed + pass)) ?: return null
            val refined = refine(peaks, shape, allowOval) ?: return null
            view.toImage(refined.x, refined.y).let { cu = it.x; cv = it.y }
            r = refined.mean
            last = refined
        }
        val fit = last ?: return null
        if (fit.support < MIN_SUPPORT || r < minRadius * 0.95 || r > maxRadius * 1.05) return null
        if (hypot(cu - u, cv - v) > searchRadius + radius * 0.35) return null
        return FitResult(
            mark = BallMark(
                u = cu,
                v = cv,
                semiMajor = fit.mean + fit.oval,
                semiMinor = fit.mean - fit.oval,
                angle = fit.angle,
                sigmaCentre = fit.sigmaCentre,
                sigmaRadius = fit.sigmaRadius,
                origin = MarkOrigin.SNAPPED,
            ),
            support = fit.support,
            residual = fit.residual,
        )
    }

    // ---- 1. slide -----------------------------------------------------------------------------

    private class Circle(val x: Double, val y: Double, val r: Double)

    private fun slide(view: LocalView, r0: Double, rMin: Double, rMax: Double, search: Double): Circle? {
        var bx = 0.0
        var by = 0.0
        var br = r0.coerceIn(rMin, rMax)
        var best = -1.0
        // A blurred copy of the edge lets coarse steps still land on it.
        var step = max(1.5, r0 * 0.12)
        var halfXy = search
        var lo = rMin
        var hi = rMax
        while (true) {
            val blur = max(1.0, step * 0.6)
            val n = (halfXy / step).toInt().coerceAtLeast(1)
            val nr = ((hi - lo) / step).toInt().coerceAtLeast(2)
            val ox = bx
            val oy = by
            best = -1.0
            for (ir in 0..nr) {
                val r = lo + (hi - lo) * ir / nr
                for (iy in -n..n) for (ix in -n..n) {
                    val x = ox + ix * step
                    val y = oy + iy * step
                    if (x * x + y * y > (search + step) * (search + step)) continue
                    val s = outlineScore(view, x, y, r, blur) * (1 - 0.15 * hypot(x, y) / (search + r0))
                    if (s > best) {
                        best = s; bx = x; by = y; br = r
                    }
                }
            }
            if (step <= 1.0) break
            halfXy = step * 1.2
            lo = max(rMin, br - step * 1.5)
            hi = min(rMax, br + step * 1.5)
            step = max(0.8, step * 0.4)
        }
        return if (best < MIN_EDGE * 0.4) null else Circle(bx, by, br)
    }

    /** Mean edge strength along a circle. Each part is capped, so one strong edge cannot win alone. */
    private fun outlineScore(view: LocalView, x: Double, y: Double, r: Double, blur: Double): Double {
        var sum = 0.0
        for (i in 0 until COARSE_RAYS) {
            val a = 2 * PI * i / COARSE_RAYS
            val ca = cos(a)
            val sa = sin(a)
            val inner = view.toImage(x + (r - blur) * ca, y + (r - blur) * sa)
            val outer = view.toImage(x + (r + blur) * ca, y + (r + blur) * sa)
            val dl = image.sampleLuma(outer.x, outer.y) - image.sampleLuma(inner.x, inner.y)
            // Colour leaves the surface only towards the inside of a ball, so its sign counts.
            val dc = image.sampleOffSurface(inner.x, inner.y) - image.sampleOffSurface(outer.x, outer.y)
            sum += COLOUR_TRUST * dc.coerceIn(-EDGE_CAP * 0.3, EDGE_CAP) + (1 - COLOUR_TRUST) * min(abs(dl), EDGE_CAP)
        }
        return sum / COARSE_RAYS
    }

    // ---- 2. rays ------------------------------------------------------------------------------

    private class Peak(val ray: Int, a: Double, val r: Double, val strength: Double) {
        val ct = cos(a)
        val st = sin(a)
        val x = r * ct
        val y = r * st
    }

    private fun castRays(view: LocalView, r: Double, lo: Double, hi: Double): List<Peak> {
        val peaks = ArrayList<Peak>()
        val n = ((hi - lo) / SAMPLE_STEP).toInt() + 1
        if (n < 8) return peaks
        val luma = DoubleArray(n)
        val colour = DoubleArray(n)
        val g = Array(2) { DoubleArray(n) }
        val rays = (2 * PI * r / 1.6).toInt().coerceIn(48, 180)
        for (ray in 0 until rays) {
            val a = 2 * PI * ray / rays
            val ca = cos(a)
            val sa = sin(a)
            for (i in 0 until n) {
                val q = lo + i * SAMPLE_STEP
                var l = 0.0
                var c = 0.0
                for (k in -1..1) {
                    val p = view.toImage(q * ca - k * 0.7 * sa, q * sa + k * 0.7 * ca)
                    l += image.sampleLuma(p.x, p.y)
                    c += image.sampleOffSurface(p.x, p.y)
                }
                luma[i] = l / 3
                colour[i] = c / 3
            }
            for (i in 0 until n) {
                g[0][i] = COLOUR_GAIN * max(0.0, -slope(colour, i))
                g[1][i] = abs(slope(luma, i))
            }
            val found = ArrayList<Peak>()
            for (e in g) for (i in 1 until n - 1) {
                if (e[i] < MIN_EDGE || e[i] < e[i - 1] || e[i] <= e[i + 1]) continue
                val d = e[i - 1] - 2 * e[i] + e[i + 1]
                val shift = if (abs(d) < 1e-9) 0.0 else 0.5 * (e[i - 1] - e[i + 1]) / d
                // Just outside the real outline there is only the surface. Inside it, past a ring, there is more bowl.
                val beyond = colour[min(n - 1, i + BEYOND)] / SURFACE_SPREAD
                found += Peak(ray, a, lo + (i + shift) * SAMPLE_STEP, e[i] * (0.25 + 0.75 * exp(-beyond * beyond)))
            }
            found.sortByDescending { it.strength }
            peaks += found.take(PEAKS_PER_RAY)
        }
        return peaks
    }

    private fun slope(p: DoubleArray, i: Int): Double {
        var s = 0.0
        for (k in 1..KERNEL.size) {
            val hi = p[min(p.size - 1, i + k)]
            val lo = p[max(0, i - k)]
            s += KERNEL[k - 1] * (hi - lo)
        }
        return s
    }

    // ---- 3. RANSAC ----------------------------------------------------------------------------

    /**
     * An outline around the view centre: `r + dx cos t + dy sin t + c cos 2t + s sin 2t`.
     * [dx], [dy] move the centre, [c], [s] make it oval.
     */
    private class Shape(val r: Double, val dx: Double, val dy: Double, val c: Double, val s: Double) {
        fun at(ct: Double, st: Double) = r + dx * ct + dy * st + c * (ct * ct - st * st) + s * 2 * st * ct
    }

    private fun ransac(peaks: List<Peak>, r0: Double, oval: Boolean, random: Random): Shape? {
        if (peaks.size < 12) return null
        val rays = peaks.maxOf { it.ray } + 1
        val tol = max(0.9, r0 * 0.03)
        val m = if (oval) 5 else 3
        var best: Shape? = null
        var bestScore = 0.0
        val seen = DoubleArray(rays)
        val a = Array(m) { DoubleArray(m + 1) }
        repeat(if (oval) RANSAC_ROUNDS * 3 else RANSAC_ROUNDS) {
            for (row in a) {
                val p = peaks[random.nextInt(peaks.size)]
                row[0] = 1.0
                row[1] = p.ct
                row[2] = p.st
                if (oval) {
                    row[3] = p.ct * p.ct - p.st * p.st
                    row[4] = 2 * p.st * p.ct
                }
                row[m] = p.r
            }
            if (!eliminate(a)) return@repeat
            val k = Shape(a[0][m], a[1][m], a[2][m], if (oval) a[3][m] else 0.0, if (oval) a[4][m] else 0.0)
            if (k.r < r0 * 0.7 || k.r > r0 * 1.4) return@repeat
            if (hypot(k.dx, k.dy) > r0 * 0.5 || hypot(k.c, k.s) > k.r * MAX_OVAL) return@repeat
            seen.fill(0.0)
            for (p in peaks) {
                val d = abs(p.r - k.at(p.ct, p.st))
                if (d < tol) {
                    val w = (1 - (d / tol) * (d / tol)) * min(1.0, p.strength / (MIN_EDGE * 4))
                    if (w > seen[p.ray]) seen[p.ray] = w
                }
            }
            val score = seen.sum()
            if (score > bestScore) {
                bestScore = score
                best = k
            }
        }
        return best
    }

    /** Solves the small system in place. The answer ends up in the last column. */
    private fun eliminate(a: Array<DoubleArray>): Boolean {
        val n = a.size
        for (c in 0 until n) {
            var pivot = c
            for (r in c + 1 until n) if (abs(a[r][c]) > abs(a[pivot][c])) pivot = r
            if (abs(a[pivot][c]) < 1e-3) return false
            val t = a[c]; a[c] = a[pivot]; a[pivot] = t
            val d = a[c][c]
            for (j in c..n) a[c][j] /= d
            for (r in 0 until n) if (r != c) {
                val k = a[r][c]
                for (j in c..n) a[r][j] -= k * a[c][j]
            }
        }
        return true
    }

    // ---- 4. least squares ---------------------------------------------------------------------

    private class Refined(
        val x: Double,
        val y: Double,
        val mean: Double,
        val oval: Double,
        val angle: Double,
        val sigmaCentre: Double,
        val sigmaRadius: Double,
        val support: Double,
        val residual: Double,
    )

    /**
     * Around its own centre, a slightly oval outline is `r + c cos 2t + s sin 2t`, and a wrong centre
     * adds `dx cos t + dy sin t`. Both are linear, so each round solves one small linear system.
     */
    private fun refine(peaks: List<Peak>, start: Shape, oval: Boolean): Refined? {
        val rays = peaks.maxOf { it.ray } + 1
        val m = if (oval) 5 else 3
        var x = start.dx
        var y = start.dy
        val p = DoubleArray(5)
        p[0] = start.r
        p[3] = start.c
        p[4] = start.s
        var tol = max(1.6, start.r * 0.045)
        var cov = Array(m) { DoubleArray(m) }
        var used = 0
        var residual = 0.0
        repeat(ROUNDS) {
            val ata = Array(m) { DoubleArray(m) }
            val atb = DoubleArray(m)
            val bestPerRay = arrayOfNulls<DoubleArray>(rays)
            for (k in peaks) {
                val dx = k.x - x
                val dy = k.y - y
                val t = atan2(dy, dx)
                val q = hypot(dx, dy)
                val e = q - model(p, t)
                if (abs(e) > tol) continue
                val old = bestPerRay[k.ray]
                // Nearest edge to the current curve, with a small bonus for stronger ones.
                val cost = abs(e) - 0.15 * tol * min(1.0, k.strength / EDGE_CAP)
                if (old == null || cost < old[3]) bestPerRay[k.ray] = doubleArrayOf(t, q, k.strength, cost)
            }
            used = 0
            var sw = 0.0
            var se = 0.0
            for (b in bestPerRay) {
                if (b == null) continue
                used++
                val t = b[0]
                val e = b[1] - model(p, t)
                val w = (1 - (e / tol) * (e / tol)).let { it * it } * min(1.0, b[2] / (MIN_EDGE * 3))
                val row = doubleArrayOf(1.0, cos(t), sin(t), cos(2 * t), sin(2 * t))
                for (i in 0 until m) {
                    atb[i] += w * row[i] * b[1]
                    for (j in 0 until m) ata[i][j] += w * row[i] * row[j]
                }
                sw += w
                se += w * e * e
            }
            if (used < rays * MIN_SUPPORT * 0.8 || sw <= 0) return null
            val inv = invert(ata) ?: return null
            val s = DoubleArray(m) { i -> (0 until m).sumOf { j -> inv[i][j] * atb[j] } }
            x += s[1]
            y += s[2]
            p[0] = s[0]
            if (oval) {
                p[3] = s[3]; p[4] = s[4]
            }
            cov = inv
            residual = sqrt(se / sw)
            tol = max(1.2, min(tol * 0.75, residual * 3.5 + 0.4))
        }
        // Neighbouring rays see the same pixels, so about one in three counts as independent.
        val spread = max(residual, 0.2) * sqrt(3.0)
        return Refined(
            x = x,
            y = y,
            mean = p[0],
            oval = if (oval) hypot(p[3], p[4]).coerceAtMost(p[0] * MAX_OVAL) else 0.0,
            angle = if (oval) atan2(p[4], p[3]) / 2 else 0.0,
            sigmaCentre = hypot(spread * sqrt(max(cov[1][1], cov[2][2])), CENTRE_FLOOR),
            sigmaRadius = hypot(spread * sqrt(cov[0][0]), RADIUS_FLOOR),
            support = used.toDouble() / rays,
            residual = residual,
        )
    }

    private fun model(p: DoubleArray, t: Double) = p[0] + p[3] * cos(2 * t) + p[4] * sin(2 * t)

    private fun invert(a: Array<DoubleArray>): Array<DoubleArray>? {
        val n = a.size
        val m = Array(n) { i -> DoubleArray(2 * n) { j -> if (j < n) a[i][j] else if (j - n == i) 1.0 else 0.0 } }
        for (c in 0 until n) {
            val pivot = (c until n).maxByOrNull { abs(m[it][c]) } ?: return null
            if (abs(m[pivot][c]) < 1e-9) return null
            val t = m[c]; m[c] = m[pivot]; m[pivot] = t
            val d = m[c][c]
            for (j in 0 until 2 * n) m[c][j] /= d
            for (r in 0 until n) if (r != c) {
                val k = m[r][c]
                if (k != 0.0) for (j in 0 until 2 * n) m[r][j] -= k * m[c][j]
            }
        }
        return Array(n) { i -> DoubleArray(n) { j -> m[i][j + n] } }
    }

    companion object {
        const val MIN_RADIUS_PX = 5.0
        const val MIN_SUPPORT = 0.45
        private const val COARSE_RAYS = 28
        private const val EDGE_CAP = 45.0
        private const val MIN_EDGE = 5.0
        private const val SAMPLE_STEP = 0.5
        private const val PEAKS_PER_RAY = 4

        /** Weight of colour against brightness: in the first search, and when edges compete on one ray. */
        private const val COLOUR_TRUST = 0.7
        private const val COLOUR_GAIN = 1.6

        /** How far outside an edge, in samples, the surface is looked for, and how much its colour varies. */
        private const val BEYOND = 6
        private const val SURFACE_SPREAD = 20.0
        private const val RANSAC_ROUNDS = 220
        private const val ROUNDS = 7
        private const val MAX_OVAL = 0.1

        /** Errors that the fit itself cannot see: blur, glare and soft shadow at the edge. */
        private const val CENTRE_FLOOR = 0.2
        private const val RADIUS_FLOOR = 0.2

        /** Gaussian derivative, sigma 1 px, sampled every 0.5 px, scaled to give the full step height. */
        private val KERNEL: DoubleArray = DoubleArray(6) { k ->
            val d = (k + 1) * SAMPLE_STEP
            d * exp(-d * d / 2)
        }.let { raw ->
            val total = raw.sum()
            DoubleArray(raw.size) { raw[it] / total }
        }
    }
}
