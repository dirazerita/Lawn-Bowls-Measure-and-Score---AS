package com.jodmdia.bowlsmeasure

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jodmdia.bowlsmeasure.engine.score.Scoring
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.preview.SampleData
import com.jodmdia.bowlsmeasure.share.ScorecardPainter
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun pages(ends: Int): List<Int> {
        val log = SampleData.log(SampleData.pairs.copy(scoring = Scoring.FixedEnds(50)), List(ends) { (if (it % 3 == 0) Side.B else Side.A) to 1 + it % 3 })
        val file = File(context.cacheDir, "test.pdf")
        try {
            file.outputStream().use { ScorecardPainter(context, SampleData.match(1, log).card).writePdf(it) }
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { r ->
                return List(r.pageCount) { i ->
                    r.openPage(i).use { p ->
                        val b = Bitmap.createBitmap(p.width, p.height, Bitmap.Config.ARGB_8888)
                        b.eraseColor(Color.WHITE)
                        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val px = IntArray(b.width * b.height)
                        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
                        px.count { it != Color.WHITE }
                    }
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun aShortCardFitsOnePage() {
        val p = pages(18)
        assertEquals(1, p.size)
        assertTrue("the page is empty", p[0] > 5_000)
    }

    @Test
    fun aLongCardGoesOn() {
        val p = pages(50)
        assertTrue("${p.size} pages", p.size in 2..3)
        assertTrue("an empty page", p.all { it > 2_000 })
    }
}
