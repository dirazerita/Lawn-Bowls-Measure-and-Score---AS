package com.jodmdia.bowlsmeasure.engine.image

/**
 * The picture as two planes: brightness, and red minus green. Grass is the one thing in the picture
 * that is always greener than it is red, so the second plane keeps a dark green bowl or a yellow jack
 * visible when brightness alone does not.
 */
class PixelPlanes(val width: Int, val height: Int, val luma: FloatArray, val redMinusGreen: FloatArray) {
    init {
        require(luma.size == width * height && redMinusGreen.size == width * height)
    }

    fun sampleLuma(x: Double, y: Double) = bilinear(luma, x, y)
    fun sampleChroma(x: Double, y: Double) = bilinear(redMinusGreen, x, y)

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
                    b += redMinusGreen[i]
                    i++
                }
            }
            l[y * w + x] = a * k
            c[y * w + x] = b * k
        }
        return PixelPlanes(w, h, l, c)
    }

    companion object {
        /** From packed ARGB pixels, the format of `Bitmap.getPixels`. */
        fun fromArgb(pixels: IntArray, width: Int, height: Int): PixelPlanes {
            require(pixels.size >= width * height)
            val l = FloatArray(width * height)
            val c = FloatArray(width * height)
            for (i in l.indices) {
                val p = pixels[i]
                val r = (p shr 16) and 0xff
                val g = (p shr 8) and 0xff
                val b = p and 0xff
                l[i] = 0.299f * r + 0.587f * g + 0.114f * b
                c[i] = (r - g).toFloat()
            }
            return PixelPlanes(width, height, l, c)
        }
    }
}
