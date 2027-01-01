package com.jodmdia.bowlsmeasure.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How one place in the order looks. The picture and the list both read it from here, so number, colour and
 * line can never disagree.
 */
data class RankStyle(val color: Color, val onColor: Color, val dash: FloatArray?) {
    fun effect(width: Float): PathEffect? = dash?.let { d -> PathEffect.dashPathEffect(FloatArray(d.size) { d[it] * width }) }

    override fun equals(other: Any?) = other is RankStyle && other.color == color && other.dash.contentEquals(dash)
    override fun hashCode() = 31 * color.hashCode() + dash.contentHashCode()
}

object RankStyles {
    // Bright colours that stand out on grass. Dash patterns are multiples of the line width.
    private val styles = listOf(
        RankStyle(Color(0xFFFFC21A), Color(0xFF12211A), null),
        RankStyle(Color(0xFF7FE3FF), Color(0xFF06222B), floatArrayOf(4f, 2.2f)),
        RankStyle(Color(0xFFFF9BD2), Color(0xFF35091F), floatArrayOf(0.1f, 2.2f)),
        RankStyle(Color(0xFFFFFFFF), Color(0xFF12211A), floatArrayOf(5f, 2.2f, 0.1f, 2.2f)),
        RankStyle(Color(0xFFFFA36B), Color(0xFF331200), floatArrayOf(2f, 2f)),
        RankStyle(Color(0xFFCDB8FF), Color(0xFF1D0F3D), floatArrayOf(7f, 2.5f)),
        RankStyle(Color(0xFFB9F56B), Color(0xFF172600), floatArrayOf(5f, 2.2f, 0.1f, 2.2f, 0.1f, 2.2f)),
        RankStyle(Color(0xFFD8D2C2), Color(0xFF12211A), floatArrayOf(1f, 2.4f)),
    )

    /** [rank] starts at 1. Later places reuse the styles, and their numbers keep them apart. */
    fun of(rank: Int): RankStyle = styles[(rank - 1).coerceAtLeast(0) % styles.size]
}

/** Colours that a team can choose. Every team also has its own marker shape, so colour is never the only sign. */
enum class TeamColour(val color: Color, val onColor: Color) {
    BLUE(Color(0xFF1F5FBF), Color.White),
    RED(Color(0xFFC4302B), Color.White),
    YELLOW(Color(0xFFFFD23F), Color(0xFF12211A)),
    GREEN(Color(0xFF1E7A46), Color.White),
    WHITE(Color(0xFFFFFFFF), Color(0xFF12211A)),
    BLACK(Color(0xFF1B1B1F), Color.White),
    ORANGE(Color(0xFFE8731A), Color(0xFF12211A)),
    PURPLE(Color(0xFF7238A8), Color.White);

    companion object {
        fun of(index: Int): TeamColour = entries[((index % entries.size) + entries.size) % entries.size]
    }
}

/** The sticker on a team's bowls: a full disc for the first team, a ring for the second. */
@Composable
fun SideMarker(colour: TeamColour, first: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(Color(0xFF12211A), r)
        drawCircle(Color.White, r * 0.9f)
        if (first) {
            drawCircle(colour.color, r * 0.78f)
        } else {
            drawCircle(colour.color, r * 0.6f, style = Stroke(r * 0.36f))
        }
    }
}

/** Number of a place in its own colour. */
@Composable
fun RankBadge(rank: Int, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val style = RankStyles.of(rank)
    val face = rememberBoardTypeface()
    Canvas(modifier.size(size)) { drawRank(rank.toString(), style, center, this.size.minDimension / 2, face) }
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRank(
    text: String, style: RankStyle, at: Offset, radius: Float, face: android.graphics.Typeface,
) {
    drawCircle(Color(0xFF12211A), radius, at)
    drawCircle(style.color, radius * 0.9f, at)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = radius * if (text.length > 1) 1.25f else 1.5f
        textAlign = android.graphics.Paint.Align.CENTER
        color = android.graphics.Color.argb(
            255, (style.onColor.red * 255).toInt(), (style.onColor.green * 255).toInt(), (style.onColor.blue * 255).toInt(),
        )
    }
    val y = at.y - (paint.ascent() + paint.descent()) / 2
    drawContext.canvas.nativeCanvas.drawText(text, at.x, y, paint)
}

/** A short piece of the line that the picture draws for this place. */
@Composable
fun LineSwatch(rank: Int, modifier: Modifier = Modifier) {
    val style = RankStyles.of(rank)
    Canvas(modifier) {
        val w = 4.dp.toPx()
        val y = size.height / 2
        drawLine(Color(0xFF12211A), Offset(w, y), Offset(size.width - w, y), w * 2.1f, StrokeCap.Round)
        drawLine(style.color, Offset(w, y), Offset(size.width - w, y), w, if (style.dash == null) StrokeCap.Butt else StrokeCap.Round, style.effect(w))
    }
}
