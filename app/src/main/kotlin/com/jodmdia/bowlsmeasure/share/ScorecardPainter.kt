package com.jodmdia.bowlsmeasure.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.ui.TeamColour
import com.jodmdia.bowlsmeasure.core.ui.boardTypeface
import com.jodmdia.bowlsmeasure.core.ui.textBoldTypeface
import com.jodmdia.bowlsmeasure.core.ui.textTypeface
import com.jodmdia.bowlsmeasure.engine.score.EndKind
import com.jodmdia.bowlsmeasure.engine.score.EndLine
import com.jodmdia.bowlsmeasure.engine.score.Scorecard
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.finalScore
import com.jodmdia.bowlsmeasure.formatDay
import com.jodmdia.bowlsmeasure.formatName
import com.jodmdia.bowlsmeasure.score.resultLine
import com.jodmdia.bowlsmeasure.sideName
import java.io.OutputStream
import java.time.format.FormatStyle
import kotlin.math.ceil
import kotlin.math.min

/** Club dress for the PDF. Null gives the plain card. */
class ClubStyle(val name: String, val colour: TeamColour, val accent: TeamColour, val logo: Bitmap?)

/**
 * Draws a scorecard on any canvas. The shared picture and the PDF come from the same code, so they
 * always agree with each other. Units are points of an A4 page.
 */
class ScorecardPainter(private val context: Context, private val card: Scorecard, private val club: ClubStyle? = null) {

    private val res = context.resources
    private val head = club?.colour?.color?.toArgb() ?: Color.rgb(11, 58, 42)
    private val onHead = club?.colour?.onColor?.toArgb() ?: Color.rgb(247, 240, 220)
    private val accent = club?.accent?.color?.toArgb() ?: Color.rgb(255, 194, 26)
    private val ink = Color.rgb(18, 33, 26)
    private val quiet = Color.rgb(70, 88, 78)
    private val rule = Color.rgb(205, 199, 178)
    private val board = boardTypeface(context)
    private val text = textTypeface(context)
    private val bold = textBoldTypeface(context)
    private val lines: List<EndLine> = card.ends

    private fun paint(size: Float, color: Int, face: android.graphics.Typeface = text, align: Paint.Align = Paint.Align.LEFT) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = face; textAlign = align; fontFeatureSettings = "tnum" }

    /** Text that is cut with an ellipsis when it does not fit [width]. */
    private fun Canvas.put(s: String, x: Float, y: Float, p: TextPaint, width: Float) =
        drawText(TextUtils.ellipsize(s, p, width, TextUtils.TruncateAt.END).toString(), x, y, p)

    fun writePdf(out: OutputStream) {
        val doc = PdfDocument()
        try {
            val first = rowsOnFirst(PAGE_H)
            val pages = if (lines.size <= first) 1 else 1 + ceil((lines.size - first) / rowsOnNext().toFloat()).toInt()
            var from = 0
            for (n in 1..pages) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W.toInt(), PAGE_H.toInt(), n).create())
                val count = if (n == 1) first else rowsOnNext()
                val to = min(lines.size, from + count)
                var y = MARGIN
                if (n == 1) y = drawHead(page.canvas)
                drawTable(page.canvas, y, from, to)
                drawFoot(page.canvas, PAGE_H, if (pages > 1) res.getString(R.string.page_of, n, pages) else null)
                doc.finishPage(page)
                from = to
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    /** One tall picture with every end, for chats. */
    fun toBitmap(width: Int = 1240): Bitmap {
        val height = headHeight() + TABLE_HEAD + lines.size * ROW + setBreaks(0, lines.size) * SET_ROW + FOOT + MARGIN
        val k = width / PAGE_W
        val b = createBitmap(width, (height * k).toInt())
        val c = Canvas(b)
        c.drawColor(Color.WHITE)
        c.scale(k, k)
        drawTable(c, drawHead(c), 0, lines.size)
        drawFoot(c, height, null)
        return b
    }

    private fun headHeight() = if (club == null) 268f else 300f
    private fun rowsOnFirst(h: Float) = ((h - headHeight() - TABLE_HEAD - FOOT - MARGIN - SET_ROW * (card.sets.size + 1)) / ROW).toInt()
    private fun rowsOnNext() = ((PAGE_H - MARGIN * 2 - TABLE_HEAD - FOOT - SET_ROW * 2) / ROW).toInt()
    private fun setBreaks(from: Int, to: Int) = if (!card.isSets) 0 else (from until to).count { it == from || lines[it].setIndex != lines[it - 1].setIndex }

    private fun drawHead(c: Canvas): Float {
        val s = card.settings
        val inner = PAGE_W - MARGIN * 2
        val bandH = headHeight() - 60f
        c.drawRect(0f, 0f, PAGE_W, bandH, Paint().apply { color = head })
        c.drawRect(0f, bandH, PAGE_W, bandH + 5f, Paint().apply { color = accent })
        var y = MARGIN + 18f
        var left = MARGIN
        if (club != null) {
            club.logo?.let { logo ->
                val k = min(56f / logo.height, 120f / logo.width)
                c.drawBitmap(logo, null, RectF(MARGIN, 22f, MARGIN + logo.width * k, 22f + logo.height * k), Paint(Paint.FILTER_BITMAP_FLAG))
                left += logo.width * k + 14f
            }
            if (club.name.isNotBlank()) {
                c.put(club.name, left, y + 2f, paint(26f, onHead, board), PAGE_W - left - MARGIN)
                y += 28f
            }
        }
        c.put(s.competition.ifBlank { res.getString(R.string.scorecard) }, left, y, paint(20f, onHead, board), PAGE_W - left - MARGIN)
        y += 18f
        val place = listOf(formatDay(s.epochDay, FormatStyle.LONG), s.venue, s.rink.takeIf { it.isNotBlank() }?.let { res.getString(R.string.rink_n, it) }.orEmpty()).filter { it.isNotBlank() }
        c.put(place.joinToString("  ·  "), left, y, paint(12f, onHead), PAGE_W - left - MARGIN)

        // Two plates side by side, like the board on the screen.
        val half = (inner - 20f) / 2
        val top = bandH - 104f
        for (side in Side.entries) {
            val x = MARGIN + if (side == Side.A) 0f else half + 20f
            val plate = RectF(x + half - 92f, top, x + half, top + 84f)
            c.drawRoundRect(plate, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(247, 240, 220) })
            val score = card.finalScore(side)
            c.drawText(score, plate.centerX(), plate.top + 64f, paint(if (score.length > 2) 44f else 66f, ink, board, Paint.Align.CENTER))
            val w = half - 104f
            drawMarker(c, x + 8f, top + 13f, side)
            // Without a team name the players are the name, so nobody stands there twice.
            val team = s.team(side)
            val players = team.players.filter { it.isNotBlank() }
            val title = team.name.ifBlank { players.firstOrNull() ?: res.sideName(s, side) }
            c.put(title, x + 22f, top + 20f, paint(20f, onHead, board), w - 22f)
            val p = paint(11f, onHead)
            players.drop(if (team.name.isBlank()) 1 else 0).take(4).forEachIndexed { i, n -> c.put(n, x, top + 36f + i * 15f, p, w) }
        }
        y = bandH + 28f
        c.put(resultLine(res, card, card.outcome), MARGIN, y, paint(18f, ink, board), inner)
        c.put(res.formatName(s), MARGIN, y + 17f, paint(12f, quiet), inner)
        return headHeight()
    }

    private fun drawMarker(c: Canvas, x: Float, y: Float, side: Side) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.drawCircle(x, y, 8f, p)
        p.color = TeamColour.of(card.settings.team(side).colour).color.toArgb()
        if (side == Side.A) c.drawCircle(x, y, 6.6f, p) else { p.style = Paint.Style.STROKE; p.strokeWidth = 3.2f; c.drawCircle(x, y, 5f, p) }
    }

    /** Centres of the five columns. */
    private val columns = (PAGE_W - MARGIN * 2).let { w -> listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f).map { MARGIN + w * it } }

    private fun drawTable(c: Canvas, start: Float, from: Int, to: Int) {
        var y = start + 14f
        val h = paint(11f, quiet, bold, Paint.Align.CENTER)
        listOf(R.string.col_shots, R.string.col_total, R.string.col_end, R.string.col_total, R.string.col_shots).forEachIndexed { i, t -> c.drawText(res.getString(t), columns[i], y, h) }
        y += 7f
        c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, Paint().apply { color = ink; strokeWidth = 1.5f })
        y = start + TABLE_HEAD
        val big = paint(17f, ink, board, Paint.Align.CENTER)
        val soft = paint(15f, quiet, board, Paint.Align.CENTER)
        val thin = Paint().apply { color = rule; strokeWidth = 0.7f }
        for (i in from until to) {
            val l = lines[i]
            if (card.isSets && (i == from || l.setIndex != lines[i - 1].setIndex)) {
                c.drawText(res.getString(if (card.sets[l.setIndex].isTieBreak) R.string.tie_break else R.string.set_number, l.setIndex + 1), MARGIN, y + 16f, paint(14f, ink, board))
                y += SET_ROW
            }
            val base = y + ROW - 5f
            c.drawText(if (l.isExtraEnd) res.getString(R.string.extra_short) else l.number.toString(), columns[2], base, soft)
            if (l.entry.kind == EndKind.DEAD) {
                c.drawText(res.getString(R.string.end_dead_short), (columns[0] + columns[1]) / 2, base, paint(12f, quiet, text, Paint.Align.CENTER))
            } else {
                for ((side, shot, total) in listOf(Triple(Side.A, columns[0], columns[1]), Triple(Side.B, columns[4], columns[3]))) {
                    val n = l.shots(side)
                    c.drawText(if (n == 0) "–" else n.toString(), shot, base, if (n == 0) soft else big)
                    c.drawText(l.total(side).toString(), total, base, soft)
                }
            }
            y += ROW
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, thin)
        }
    }

    private fun drawFoot(c: Canvas, height: Float, page: String?) {
        val y = height - MARGIN + 6f
        c.drawText(res.getString(R.string.made_with, res.getString(R.string.app_name)), MARGIN, y, paint(10f, quiet))
        if (page != null) c.drawText(page, PAGE_W - MARGIN, y, paint(10f, quiet, text, Paint.Align.RIGHT))
    }

    companion object {
        const val PAGE_W = 595f
        const val PAGE_H = 842f
        private const val MARGIN = 36f
        private const val TABLE_HEAD = 26f
        private const val ROW = 21f
        private const val SET_ROW = 24f
        private const val FOOT = 24f
    }
}
