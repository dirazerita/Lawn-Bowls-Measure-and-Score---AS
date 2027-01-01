package com.jodmdia.bowlsmeasure.engine.synthetic

import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.Rotation
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import com.jodmdia.bowlsmeasure.engine.image.PixelPlanes
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A ball on the green. World axes: x and y on the green, z up, in mm. */
class TrueBall(
    val x: Double,
    val y: Double,
    /** Half the largest diameter. Also the height of the centre above the green. */
    val running: Double,
    /** Half the width across the rings. Equal to [running] for a perfect ball. */
    val across: Double,
    /** Direction of the running surface on the green. */
    val heading: Double,
    val r: Double,
    val g: Double,
    val b: Double,
    val ringed: Boolean,
    val shine: Double,
)

class TrueScene(
    val camera: CameraIntrinsics,
    /** Camera position: straight above world (0, 0) at this height. */
    val height: Double,
    /** Takes camera coordinates to levelled camera coordinates. */
    val tilt: Rotation,
    val jack: TrueBall,
    val bowls: List<TrueBall>,
    val sun: Vec3,
    val sunStrength: Double,
    val noise: Double,
    val blur: Double,
    val seed: Long,
) {
    /** Gravity in camera coordinates. */
    val gravity: Vec3 get() = tilt.inverse().apply(Vec3(0.0, 0.0, 1.0))

    /** Nearest distance from jack to bowl, found by search over the bowl's surface. No engine code. */
    fun trueGap(bowl: TrueBall): Double {
        val ca = cos(bowl.heading)
        val sa = sin(bowl.heading)
        val dx = jack.x - bowl.x
        val dy = jack.y - bowl.y
        val px = dx * ca + dy * sa
        val py = -dx * sa + dy * ca
        val pz = jack.running - bowl.running
        var best = Double.MAX_VALUE
        var bt = 0.0
        var bp = 0.0
        var step = 0.05
        var t0 = -Math.PI
        var t1 = Math.PI
        var p0 = -Math.PI / 2
        var p1 = Math.PI / 2
        repeat(4) {
            var t = t0
            while (t <= t1) {
                var p = p0
                while (p <= p1) {
                    val ex = bowl.running * cos(p) * cos(t) - px
                    val ey = bowl.across * cos(p) * sin(t) - py
                    val ez = bowl.running * sin(p) - pz
                    val d = ex * ex + ey * ey + ez * ez
                    if (d < best) { best = d; bt = t; bp = p }
                    p += step
                }
                t += step
            }
            t0 = bt - step * 1.5; t1 = bt + step * 1.5
            p0 = bp - step * 1.5; p1 = bp + step * 1.5
            step /= 8
        }
        return sqrt(best) - jack.running
    }

    fun project(x: Double, y: Double, z: Double): DoubleArray {
        val p = tilt.inverse().apply(Vec3(x, y, height - z))
        val q = camera.project(p)
        return doubleArrayOf(q.x, q.y)
    }
}

/** A small ray tracer: textured grass, sunlight, shadows, shiny ringed bowls, lens blur and sensor noise. */
object SceneRenderer {

    /** @param fullFrame false skips pixels far from every ball, which is faster and enough for the edge fit. */
    fun render(s: TrueScene, fullFrame: Boolean = true): PixelPlanes =
        PixelPlanes.fromArgb(renderArgb(s, fullFrame), s.camera.width, s.camera.height)

    /** The same picture as packed pixels without alpha. */
    fun renderArgb(s: TrueScene, fullFrame: Boolean = true): IntArray {
        val w = s.camera.width
        val h = s.camera.height
        val red = FloatArray(w * h)
        val green = FloatArray(w * h)
        val blue = FloatArray(w * h)
        val balls = s.bowls + s.jack
        val boxes = balls.map { box(s, it) }
        val active = BooleanArray(w * h) { fullFrame }
        if (!fullFrame) for (b in boxes) {
            val m = (b[2] - b[0]) / 4
            for (y in max(0, b[1] - m)..min(h - 1, b[3] + m)) {
                val from = y * w + (b[0] - m).coerceIn(0, w - 1)
                active.fill(true, from, y * w + (b[2] + m).coerceIn(0, w - 1) + 1)
            }
        }
        val out = DoubleArray(3)
        val near = ArrayList<TrueBall>(balls.size)
        // What each pixel centre sees: 0 sunlit grass, 1 shaded grass, 2 and up a ball.
        val kind = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (!active[i]) continue
            near.clear()
            for (k in balls.indices) {
                val b = boxes[k]
                if (x >= b[0] && x <= b[2] && y >= b[1] && y <= b[3]) near += balls[k]
            }
            kind[i] = trace(s, near, balls, x.toDouble(), y.toDouble(), out).toByte()
            red[i] = out[0].toFloat(); green[i] = out[1].toFloat(); blue[i] = out[2].toFloat()
        }
        // Only edges need more than one sample per pixel.
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            if (!active[i]) continue
            val k = kind[i]
            if (k == kind[i - 1] && k == kind[i + 1] && k == kind[i - w] && k == kind[i + w]) continue
            var r = 0.0
            var g = 0.0
            var b = 0.0
            for (sy in 0 until SUB) for (sx in 0 until SUB) {
                trace(s, balls, balls, x + (sx + 0.5) / SUB - 0.5, y + (sy + 0.5) / SUB - 0.5, out)
                r += out[0]; g += out[1]; b += out[2]
            }
            red[i] = (r / (SUB * SUB)).toFloat()
            green[i] = (g / (SUB * SUB)).toFloat()
            blue[i] = (b / (SUB * SUB)).toFloat()
        }
        var n = Random(s.seed).nextInt(NOISE.size)
        for (c in listOf(red, green, blue)) blur(c, w, h, s.blur, active)
        // Pixels that are left out take the plain colour of the grass.
        val argb = IntArray(w * h) { (78 * 2 / 3 shl 16) or (138 * 2 / 3 shl 8) or (52 * 2 / 3) }
        for (i in argb.indices) {
            if (!active[i]) continue
            val r = quantize(red[i] + NOISE[n++ and NOISE.lastIndex] * s.noise)
            val g = quantize(green[i] + NOISE[n++ and NOISE.lastIndex] * s.noise)
            val b = quantize(blue[i] + NOISE[n++ and NOISE.lastIndex] * s.noise)
            argb[i] = (r shl 16) or (g shl 8) or b
        }
        return argb
    }

    private const val SUB = 4
    private val NOISE = Random(5).let { r -> FloatArray(1 shl 20) { r.nextGaussian().toFloat() } }

    private fun quantize(v: Double) = Math.round(v.coerceIn(0.0, 255.0)).toInt()

    /** Pixel box that holds the ball and its shadow. */
    private fun box(s: TrueScene, b: TrueBall): IntArray {
        val pts = ArrayList<DoubleArray>()
        val sx = -s.sun.x / s.sun.z * b.running * 2
        val sy = -s.sun.y / s.sun.z * b.running * 2
        for (dx in listOf(-1.2, 1.2)) for (dy in listOf(-1.2, 1.2)) for (z in listOf(0.0, 2.0)) {
            pts += s.project(b.x + dx * b.running, b.y + dy * b.running, z * b.running)
            pts += s.project(b.x + dx * b.running + sx, b.y + dy * b.running + sy, 0.0)
        }
        return intArrayOf(
            floor(pts.minOf { it[0] }).toInt() - 2, floor(pts.minOf { it[1] }).toInt() - 2,
            floor(pts.maxOf { it[0] }).toInt() + 3, floor(pts.maxOf { it[1] }).toInt() + 3,
        )
    }

    /** Writes the colour seen at a pixel to [out] and returns what was hit. */
    private fun trace(
        s: TrueScene,
        balls: List<TrueBall>,
        all: List<TrueBall>,
        u: Double,
        v: Double,
        out: DoubleArray,
    ): Int {
        val ray = s.tilt.apply(s.camera.ray(u, v))
        // Levelled camera coordinates have z down. World has z up, with the camera at (0, 0, height).
        val dx = ray.x
        val dy = ray.y
        val dz = -ray.z
        var t = s.height / ray.z
        var hit: TrueBall? = null
        for (b in balls) {
            val k = intersect(b, 0.0, 0.0, s.height, dx, dy, dz)
            if (k > 0 && k < t) { t = k; hit = b }
        }
        val x = dx * t
        val y = dy * t
        val z = s.height + dz * t
        if (hit == null) {
            val lit = balls.none { intersect(it, x, y, 0.0, s.sun.x, s.sun.y, s.sun.z) > 1e-6 }
            // Sky light is blocked close to a ball, which makes the soft dark ring under it.
            var sky = 1.0
            for (b in balls) {
                val d = sqrt((x - b.x).pow(2) + (y - b.y).pow(2)) / b.running
                sky *= 1 - 0.5 * max(0.0, 1 - d / 1.5)
            }
            val light = 0.42 * sky + if (lit) s.sunStrength else 0.0
            val n = grass(x, y, s.seed)
            out[0] = 78.0 * light * n
            out[1] = 138.0 * light * n
            out[2] = 52.0 * light * n
            return if (lit) 0 else 1
        }
        // Surface normal and the ball's own axes.
        val ca = cos(hit.heading)
        val sa = sin(hit.heading)
        val lx = (x - hit.x) * ca + (y - hit.y) * sa
        val ly = -(x - hit.x) * sa + (y - hit.y) * ca
        val lz = z - hit.running
        var nx = lx / (hit.running * hit.running)
        var ny = ly / (hit.across * hit.across)
        var nz = lz / (hit.running * hit.running)
        val nl = sqrt(nx * nx + ny * ny + nz * nz)
        nx /= nl; ny /= nl; nz /= nl
        val wx = nx * ca - ny * sa
        val wy = nx * sa + ny * ca
        val diffuse = max(0.0, wx * s.sun.x + wy * s.sun.y + nz * s.sun.z)
        val light = 0.42 * (0.55 + 0.45 * nz) + s.sunStrength * diffuse
        var r = hit.r
        var g = hit.g
        var b = hit.b
        if (hit.ringed) {
            val q = abs(ly) / hit.across
            if (q in 0.62..0.67 || q in 0.74..0.77) { r = r * 0.6 + 70; g = g * 0.6 + 70; b = b * 0.6 + 60 }
            if (q > 0.9) { r = 205.0; g = 200.0; b = 190.0 }
        }
        val hx = s.sun.x
        val hy = s.sun.y
        val hz = s.sun.z + 1
        val hl = sqrt(hx * hx + hy * hy + hz * hz)
        val spec = max(0.0, (wx * hx + wy * hy + nz * hz) / hl).pow(60) * hit.shine * s.sunStrength
        out[0] = r * light + 230 * spec
        out[1] = g * light + 230 * spec
        out[2] = b * light + 225 * spec
        return 2 + all.indexOf(hit)
    }

    private fun intersect(b: TrueBall, ox: Double, oy: Double, oz: Double, dx: Double, dy: Double, dz: Double): Double {
        val ca = cos(b.heading)
        val sa = sin(b.heading)
        val px = ((ox - b.x) * ca + (oy - b.y) * sa) / b.running
        val py = (-(ox - b.x) * sa + (oy - b.y) * ca) / b.across
        val pz = (oz - b.running) / b.running
        val qx = (dx * ca + dy * sa) / b.running
        val qy = (-dx * sa + dy * ca) / b.across
        val qz = dz / b.running
        val a = qx * qx + qy * qy + qz * qz
        val h = px * qx + py * qy + pz * qz
        val c = px * px + py * py + pz * pz - 1
        val d = h * h - a * c
        if (d <= 0) return -1.0
        val t = (-h - sqrt(d)) / a
        return if (t > 1e-6) t else -1.0
    }

    private fun grass(x: Double, y: Double, seed: Long): Double =
        1.0 + 0.16 * (noise(x / 4.0, y / 4.0, seed) - 0.5) + 0.22 * (noise(x / 17.0, y / 17.0, seed + 1) - 0.5) +
            0.18 * (noise(x / 160.0, y / 160.0, seed + 2) - 0.5)

    private fun noise(x: Double, y: Double, seed: Long): Double {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val fx = (x - xi).let { it * it * (3 - 2 * it) }
        val fy = (y - yi).let { it * it * (3 - 2 * it) }
        val a = hash(xi, yi, seed)
        val b = hash(xi + 1, yi, seed)
        val c = hash(xi, yi + 1, seed)
        val d = hash(xi + 1, yi + 1, seed)
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy
    }

    private fun hash(x: Int, y: Int, seed: Long): Double {
        var h = x * 374761393 + y * 668265263 + seed.toInt() * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xffff) / 65535.0
    }

    private fun blur(p: FloatArray, w: Int, h: Int, sigma: Double, active: BooleanArray) {
        if (sigma <= 0.05) return
        val rad = min(4, (sigma * 3).toInt() + 1)
        val k = FloatArray(2 * rad + 1) { kotlin.math.exp(-(it - rad) * (it - rad) / (2 * sigma * sigma)).toFloat() }
        val sum = k.sum()
        for (i in k.indices) k[i] /= sum
        val t = FloatArray(p.size)
        for (y in 0 until h) for (x in 0 until w) {
            if (!active[y * w + x]) continue
            var a = 0f
            for (j in -rad..rad) a += k[j + rad] * p[y * w + (x + j).coerceIn(0, w - 1)]
            t[y * w + x] = a
        }
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (!active[row + x]) continue
                var a = 0f
                for (j in -rad..rad) a += k[j + rad] * t[(y + j).coerceIn(0, h - 1) * w + x]
                p[row + x] = a
            }
        }
    }
}
