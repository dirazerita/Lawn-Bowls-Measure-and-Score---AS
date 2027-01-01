package com.jodmdia.bowlsmeasure.measure

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.jodmdia.bowlsmeasure.core.ui.RankStyles
import com.jodmdia.bowlsmeasure.core.ui.TeamColour
import com.jodmdia.bowlsmeasure.core.ui.drawRank
import com.jodmdia.bowlsmeasure.core.ui.rememberBoardTypeface
import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.measure.HeadResult
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.vision.BallMark
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val Casing = Color(0xCC0A1711)

/** Picture to screen: fit, then the user's zoom and pan. */
internal class View(private val box: Size, private val w: Int, private val h: Int, val zoom: Float, val pan: Offset) {
    val fit = if (box.width <= 0f) 1f else min(box.width / w, box.height / h)
    val scale = fit * zoom
    private val origin = Offset((box.width - w * scale) / 2 + pan.x, (box.height - h * scale) / 2 + pan.y)
    fun toScreen(u: Double, v: Double) = Offset(origin.x + ((u + 0.5) * scale).toFloat(), origin.y + ((v + 0.5) * scale).toFloat())
    fun toImage(p: Offset) = ((p.x - origin.x) / scale - 0.5) to ((p.y - origin.y) / scale - 0.5)
    val frame get() = Rect(origin, Size(w * scale, h * scale))

    /** Keeps the picture from being pushed off the screen. */
    fun clampPan(p: Offset): Offset {
        val mx = max(0f, (w * scale - box.width) / 2)
        val my = max(0f, (h * scale - box.height) / 2)
        return Offset(p.x.coerceIn(-mx, mx), p.y.coerceIn(-my, my))
    }
}

@Composable
fun HeadPhoto(
    image: ImageBitmap,
    camera: CameraIntrinsics,
    draft: HeadDraft,
    result: HeadResult?,
    sideColour: (Side) -> TeamColour,
    describe: (Int) -> String,
    onTapEmpty: (Double, Double) -> Unit,
    onSelect: (Int?) -> Unit,
    onDrag: (Double, Double) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var box by remember { mutableStateOf(Size.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val view = View(box, image.width, image.height, zoom, pan)
    val face = rememberBoardTypeface()
    val current by rememberUpdatedState(draft)
    val latest by rememberUpdatedState(view)
    val reach = with(LocalDensity.current) { 30.dp.toPx() }
    val tap by rememberUpdatedState(onTapEmpty)
    val select by rememberUpdatedState(onSelect)
    val drag by rememberUpdatedState(onDrag)
    val dragEnd by rememberUpdatedState(onDragEnd)

    fun hit(p: Offset): Int? {
        val d = current
        return (d.bowls.map { it.id to it.mark } + listOfNotNull(d.jack?.let { HeadDraft.JACK to it }))
            .map { (id, m) -> Triple(id, (latest.toScreen(m.u, m.v) - p).getDistance(), (m.radius * latest.scale).toFloat()) }
            .filter { it.second < max(it.third, reach) }.minByOrNull { it.second }?.first
    }

    Box(
        modifier.testTag("photo").clipToBounds().onSizeChanged { box = Size(it.width.toFloat(), it.height.toFloat()) }.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val target = hit(down.position)
                val dragging = target != null && target == current.selected
                var moved = false
                var fingers = 1
                do {
                    val event = awaitPointerEvent()
                    fingers = max(fingers, event.changes.count { it.pressed })
                    val shift = event.calculatePan()
                    if (fingers == 1) {
                        if (!moved && (event.changes.first().position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                        if (moved && dragging) {
                            drag(shift.x / latest.scale.toDouble(), shift.y / latest.scale.toDouble())
                        } else if (moved) {
                            pan = latest.clampPan(pan + shift)
                        }
                    } else {
                        moved = true
                        val change = event.calculateZoom()
                        val about = event.calculateCentroid(useCurrent = false)
                        if (change != 1f && about != Offset.Unspecified) {
                            val next = (zoom * change).coerceIn(1f, 8f)
                            val real = next / zoom
                            val middle = Offset(box.width / 2, box.height / 2)
                            pan = (pan + (about - middle - pan) * (1 - real))
                            zoom = next
                        }
                        pan = latest.clampPan(pan + shift)
                    }
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                } while (event.changes.any { it.pressed })
                if (moved) {
                    if (dragging && fingers == 1) dragEnd()
                } else if (target != null) {
                    select(if (target == current.selected) null else target)
                } else {
                    val (u, v) = latest.toImage(down.position)
                    val inside = u >= 0 && v >= 0 && u < image.width && v < image.height
                    // While marking, one tap for each ball is enough, also when the last circle is still chosen.
                    if (inside && (current.selected == null || !current.confirmed)) tap(u, v) else select(null)
                }
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawHead(image, camera, draft, result, sideColour, view, face) }
        // One element per circle, so that TalkBack can find, read and choose each ball.
        for ((id, m) in draft.bowls.map { it.id to it.mark } + listOfNotNull(draft.jack?.let { HeadDraft.JACK to it })) {
            val at = view.toScreen(m.u, m.v)
            val half = with(LocalDensity.current) { 28.dp.toPx() }
            val text = describe(id)
            Box(
                Modifier.offset { IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt()) }.size(56.dp).semantics {
                    contentDescription = text
                    role = Role.Button
                    onClick { onSelect(id); true }
                },
            )
        }
    }
}

/** The marked picture. The screen, the magnifier and the saved picture all use this one. */
internal fun DrawScope.drawHead(
    image: ImageBitmap,
    camera: CameraIntrinsics,
    draft: HeadDraft,
    result: HeadResult?,
    sideColour: (Side) -> TeamColour,
    view: View,
    face: Typeface,
    line: Float = 4.dp.toPx(),
    badges: Boolean = true,
) {
    val f = view.frame
    drawImage(
        image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset(f.left.roundToInt(), f.top.roundToInt()),
        IntSize(f.width.roundToInt(), f.height.roundToInt()), filterQuality = FilterQuality.Medium,
    )
    val jack = draft.jack
    val ranks = result?.bowls?.associate { it.id to it.rank }.orEmpty()
    // Farther bowls first, so the closest line lies on top.
    for (b in draft.bowls.sortedByDescending { ranks[it.id] ?: 0 }) {
        val rank = ranks[b.id]
        if (jack != null && rank != null) {
            val style = RankStyles.of(rank)
            val from = view.toScreen(jack.u, jack.v)
            val to = view.toScreen(b.mark.u, b.mark.v)
            val d = to - from
            val n = d.getDistance()
            if (n > 1f) {
                val a = from + d / n * (jack.radius * view.scale).toFloat()
                val z = to - d / n * (b.mark.radius * view.scale).toFloat()
                if ((z - a).getDistance() > 1f && (z - a).x * d.x + (z - a).y * d.y > 0) {
                    drawLine(Casing, a, z, line * 2.1f, StrokeCap.Round)
                    drawLine(style.color, a, z, line, if (style.dash == null) StrokeCap.Butt else StrokeCap.Round, style.effect(line))
                }
            }
        }
    }
    fun ring(m: BallMark, color: Color, effect: androidx.compose.ui.graphics.PathEffect?, strong: Boolean) {
        val path = Path()
        m.outline(camera).forEachIndexed { i, p -> view.toScreen(p.x, p.y).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
        path.close()
        val w = line * if (strong) 1.1f else 0.75f
        drawPath(path, Casing, style = Stroke(w * 2.1f))
        drawPath(path, color, style = Stroke(w, cap = StrokeCap.Round, pathEffect = effect))
    }
    for (b in draft.bowls) {
        val rank = ranks[b.id]
        val style = rank?.let(RankStyles::of)
        ring(b.mark, style?.color ?: Color.White, style?.effect(line * 0.75f), draft.selected == b.id)
        if (!badges) continue
        val at = view.toScreen(b.mark.u, b.mark.v)
        val r = (b.mark.radius * view.scale).toFloat()
        if (rank != null && style != null) drawRank(rank.toString(), style, at, (r * 0.52f).coerceIn(9.dp.toPx(), 24.dp.toPx()), face)
        b.side?.let { s ->
            val c = sideColour(s)
            val k = (r * 0.26f).coerceIn(6.dp.toPx(), 13.dp.toPx())
            // On the far side from the jack, clear of the rank number and of the line.
            val away = if (jack == null) Offset(1f, 1f) else at - view.toScreen(jack.u, jack.v)
            val q = at + away / away.getDistance().coerceAtLeast(1f) * (r + k * 0.8f)
            drawCircle(Casing, k * 1.25f, q)
            drawCircle(Color.White, k * 1.05f, q)
            if (s == Side.A) drawCircle(c.color, k * 0.88f, q) else drawCircle(c.color, k * 0.66f, q, style = Stroke(k * 0.42f))
        }
    }
    if (jack != null) {
        ring(jack, Color.White, null, draft.selected == HeadDraft.JACK)
        if (badges) {
            val at = view.toScreen(jack.u, jack.v)
            val k = (jack.radius * view.scale * 0.45f).toFloat()
            for (q in listOf(Offset(k, 0f), Offset(0f, k))) {
                drawLine(Casing, at - q, at + q, line * 1.2f)
                drawLine(Color.White, at - q, at + q, line * 0.5f)
            }
        }
    }
}

/** An enlarged view of the chosen ball, so the thumb never hides the edge. */
@Composable
fun Magnifier(image: ImageBitmap, camera: CameraIntrinsics, draft: HeadDraft, modifier: Modifier = Modifier) {
    val m = draft.selected?.let(draft::mark) ?: return
    val face = rememberBoardTypeface()
    Canvas(modifier) {
        val r = size.minDimension / 2
        val circle = Path().apply { addOval(Rect(center, r)) }
        clipPath(circle) {
            drawRect(Color.Black)
            val fit = min(size.width / image.width, size.height / image.height)
            val scale = (r * 0.74f / m.radius).toFloat()
            val pan = Offset(
                ((image.width / 2.0 - m.u - 0.5) * scale).toFloat(),
                ((image.height / 2.0 - m.v - 0.5) * scale).toFloat(),
            )
            drawHead(image, camera, draft.copy(bowls = draft.bowls.map { it.copy(side = null) }), null, { TeamColour.WHITE }, View(size, image.width, image.height, scale / fit, pan), face, 2.dp.toPx(), badges = false)
            val c = 8.dp.toPx()
            drawLine(Color.White, center - Offset(c, 0f), center + Offset(c, 0f), 1.5.dp.toPx())
            drawLine(Color.White, center - Offset(0f, c), center + Offset(0f, c), 1.5.dp.toPx())
        }
        drawCircle(Color(0xFF0A1711), r - 2.dp.toPx(), style = Stroke(5.dp.toPx()))
        drawCircle(Color.White, r - 2.dp.toPx(), style = Stroke(2.5.dp.toPx()))
    }
}

/** The marked picture as a new bitmap, for saving and sharing. */
fun renderMarked(photo: LoadedPhoto, draft: HeadDraft, result: HeadResult?, sideColour: (Side) -> TeamColour, face: Typeface): android.graphics.Bitmap {
    val out = createBitmap(photo.bitmap.width, photo.bitmap.height)
    val size = Size(out.width.toFloat(), out.height.toFloat())
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(out.width / 400f), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(android.graphics.Canvas(out)), size,
    ) {
        drawHead(photo.bitmap.asImageBitmap(), photo.camera, draft.copy(selected = null), result, sideColour, View(size, out.width, out.height, 1f, Offset.Zero), face)
    }
    return out
}

