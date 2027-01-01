package com.jodmdia.bowlsmeasure.engine.image

import kotlin.math.sqrt

/**
 * The picture as two planes.
 *
 * [luma] is brightness. [offSurface] says how far the colour of a pixel is from the colour of the
 * playing surface, whatever its brightness. The surface colour is the middle colour of the picture, so it
 * works on green grass, dry grass and blue or sand coloured carpet. Shade changes brightness but hardly
 * colour, so a shadow is nearly invisible in [offSurface] while the edge of a bowl stays clear.
 */
class PixelPlanes(val width: Int, val height: Int, val luma: FloatArray, val offSurface: FloatArray) {
    init {
        require(luma.size == width * height && offSurface.size == width * height)
    }

    fun sampleLuma(x: Double, y: Double) = bilinear(luma, x, y)
    fun sampleOffSurface(x: Double, y: Double) = bilinear(offSurface, x, y)

    fun contains(x: Double, y: Double, margin: Double = 0.0) =
        x >= margin && y >= margin && x <= width - 1 - margin && y <= height - 1 - margin

    private fun bilinear(p: FloatArray, x: Double, y: Double): Double {
        val cx = x.coerceIn(0.0, width - 1.001)
        val cy = y.coerceIn(0.0, height - 1.001)
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val fx = cx - x0
        val fy = cy - y0
        val i = y0 * width + x0
        val top = p[i] * (1 - fx) + p[i + 1] * fx
        val bottom = p[i + width] * (1 - fx) + p[i + width + 1] * fx
        return top * (1 - fy) + bottom * fy
    }

    /** Averages blocks of [factor] x [factor] pixels. */
    fun downsample(factor: Int): PixelPlanes {
        if (factor <= 1) return this
        val w = width / factor
        val h = height / factor
        val l = FloatArray(w * h)
        val c = FloatArray(w * h)
        val k = 1f / (factor * factor)
        for (y in 0 until h) for (x in 0 until w) {
            var a = 0f
            var b = 0f
            for (j in 0 until factor) {
                var i = (y * factor + j) * width + x * factor
                repeat(factor) {
                    a += luma[i]
                    b += offSurface[i]
                    i++
                }
            }
            l[y * w + x] = a * k
            c[y * w + x] = b * k
        }
        return PixelPlanes(w, h, l, c)
    }

    companion object {
        /** A colour difference of 0.2, typical for a bowl on grass, becomes 60 units. */
        private const val COLOUR_SCALE = 300f

        /** Keeps the colour of nearly black pixels from being pure noise. */
        private const val DARK_GUARD = 30f
        private const val BINS = 512

        /** From packed ARGB pixels, the format of `Bitmap.getPixels`. */
        fun fromArgb(pixels: IntArray, width: Int, height: Int): PixelPlanes {
            val n = width * height
            require(pixels.size >= n)
            val luma = FloatArray(n)
            val red = FloatArray(n)
            val green = FloatArray(n)
            for (i in 0 until n) {
                val p = pixels[i]
                val r = ((p shr 16) and 0xff).toFloat()
                val g = ((p shr 8) and 0xff).toFloat()
                val b = (p and 0xff).toFloat()
                luma[i] = 0.299f * r + 0.587f * g + 0.114f * b
                // Share of red and green in the colour. The guard pulls dark pixels towards grey.
                val sum = r + g + b + DARK_GUARD
                red[i] = (r + DARK_GUARD / 3) / sum
                green[i] = (g + DARK_GUARD / 3) / sum
            }
            val mr = median(red)
            val mg = median(green)
            for (i in 0 until n) {
                val a = red[i] - mr
                val b = green[i] - mg
                red[i] = COLOUR_SCALE * sqrt(a * a + b * b)
            }
            return PixelPlanes(width, height, luma, red)
        }

        private fun median(v: FloatArray): Float {
            val hist = IntArray(BINS)
            val step = maxOf(1, v.size / 200_000)
            var count = 0
            var i = 0
            while (i < v.size) {
                hist[(v[i] * BINS).toInt().coerceIn(0, BINS - 1)]++
                count++
                i += step
            }
            var seen = 0
            for (k in hist.indices) {
                seen += hist[k]
                if (seen * 2 >= count) return (k + 0.5f) / BINS
            }
            return 0.33f
        }
    }
}
