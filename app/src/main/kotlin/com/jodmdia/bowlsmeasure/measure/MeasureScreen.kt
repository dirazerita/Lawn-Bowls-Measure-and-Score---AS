package com.jodmdia.bowlsmeasure.measure

import android.content.res.Resources
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.colour
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardIconButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.BowlsTheme
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.EmptyState
import com.jodmdia.bowlsmeasure.core.ui.LineSwatch
import com.jodmdia.bowlsmeasure.core.ui.NoticeBar
import com.jodmdia.bowlsmeasure.core.ui.PlateChoice
import com.jodmdia.bowlsmeasure.core.ui.RankBadge
import com.jodmdia.bowlsmeasure.core.ui.SideMarker
import com.jodmdia.bowlsmeasure.core.ui.boardTypeface
import com.jodmdia.bowlsmeasure.engine.measure.BowlResult
import com.jodmdia.bowlsmeasure.engine.measure.HeadWarning
import com.jodmdia.bowlsmeasure.engine.measure.LengthUnit
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.nav.RunningTask
import com.jodmdia.bowlsmeasure.share.Sharing
import com.jodmdia.bowlsmeasure.sideName
import java.text.NumberFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

/** "412 mm", "41.2 cm" or "16.22 in", in the number format of the device's region. */
fun Resources.length(mm: Double, unit: LengthUnit): String {
    val n = NumberFormat.getNumberInstance().apply { minimumFractionDigits = unit.decimals; maximumFractionDigits = unit.decimals }.format(unit.of(mm))
    return getString(
        when (unit) {
            LengthUnit.MILLIMETRES -> R.string.length_mm
            LengthUnit.CENTIMETRES -> R.string.length_cm
            LengthUnit.INCHES -> R.string.length_in
        },
        n,
    )
}

private fun number(mm: Double, unit: LengthUnit): String =
    NumberFormat.getNumberInstance().apply { minimumFractionDigits = unit.decimals; maximumFractionDigits = unit.decimals }.format(unit.of(mm))

@Composable
fun MeasureRouteScreen(onBack: () -> Unit, onRetake: () -> Unit, onOpenMatch: (Long) -> Unit, vm: MeasureViewModel = hiltViewModel()) {
    RunningTask()
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.toMatch.collect(onOpenMatch) }
    val context = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    val ready = ui as? MeasureUi.Ready
    suspend fun picture() = withContext(Dispatchers.Default) {
        ready?.let { r -> renderMarked(r.photo, r.draft, r.result, { r.sides.colour(it) }, boardTypeface(context)) }
    }
    // The system file picker writes one file that the user names. No storage permission is involved.
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        if (uri != null) scope.launch { picture()?.let { Sharing.writeJpeg(context, uri, it) } }
    }
    MeasureScreen(
        ui = ui, onBack = onBack, onRetake = onRetake,
        actions = MeasureActions(
            addAt = vm::addAt, select = vm::select, drag = { u, v -> vm.adjust(u, v) }, dragEnd = {}, grow = { vm.adjust(grow = it) },
            snap = vm::snapSelected, remove = vm::removeSelected, clear = vm::clearAll, confirm = vm::confirm, assign = vm::assign,
            send = vm::sendShots, openMatch = { ready?.matchId?.let(onOpenMatch) },
            save = { save.launch("head.jpg") },
            share = { scope.launch { picture()?.let { Sharing.shareImage(context, it, "head.jpg", res.getString(R.string.share_head)) } } },
        ),
    )
}

class MeasureActions(
    val addAt: (Double, Double) -> Unit = { _, _ -> },
    val select: (Int?) -> Unit = {},
    val drag: (Double, Double) -> Unit = { _, _ -> },
    val dragEnd: () -> Unit = {},
    val grow: (Double) -> Unit = {},
    val snap: () -> Unit = {},
    val remove: () -> Unit = {},
    val clear: () -> Unit = {},
    val confirm: () -> Unit = {},
    val assign: (Int, Side?) -> Unit = { _, _ -> },
    val send: () -> Unit = {},
    val openMatch: () -> Unit = {},
    val save: () -> Unit = {},
    val share: () -> Unit = {},
)

@Composable
fun MeasureScreen(ui: MeasureUi, onBack: () -> Unit, onRetake: () -> Unit, actions: MeasureActions) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BoardTopBar(
            stringResource(if ((ui as? MeasureUi.Ready)?.result != null) R.string.measure_result else R.string.measure_mark), stringResource(R.string.back), onBack,
        ) { BoardIconButton(UiR.drawable.ic_camera, stringResource(R.string.measure_retake), onRetake) }
        when (ui) {
            MeasureUi.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            MeasureUi.PhotoGone -> EmptyState(stringResource(R.string.measure_gone_title), stringResource(R.string.measure_gone), Modifier.padding(horizontal = 20.dp)) {
                BoardButton(stringResource(R.string.measure_retake), onRetake, Modifier.fillMaxWidth(), ButtonRole.MAIN, UiR.drawable.ic_camera)
            }
            is MeasureUi.Ready -> Content(ui, onRetake, actions)
        }
    }
}

@Composable
private fun Content(ui: MeasureUi.Ready, onRetake: () -> Unit, actions: MeasureActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && maxWidth >= 560.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Photo(ui, actions, Modifier.weight(1.1f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) { Panel(ui, onRetake, actions) }
            }
        } else {
            val panelHeight = maxHeight * 0.52f
            Column(Modifier.fillMaxSize()) {
                Photo(ui, actions, Modifier.fillMaxWidth().weight(1f))
                Column(Modifier.fillMaxWidth().heightIn(max = panelHeight).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) { Panel(ui, onRetake, actions) }
            }
        }
    }
}

@Composable
private fun Photo(ui: MeasureUi.Ready, actions: MeasureActions, modifier: Modifier) {
    val image = remember(ui.photo) { ui.photo.bitmap.asImageBitmap() }
    val res = LocalResources.current
    Box(modifier.background(Color(0xFF0A1711))) {
        HeadPhoto(
            image, ui.photo.camera, ui.draft, ui.result, { ui.sides.colour(it) },
            describe = { id -> describeMark(res, ui, id) },
            onTapEmpty = actions.addAt, onSelect = actions.select, onDrag = actions.drag, onDragEnd = actions.dragEnd,
            modifier = Modifier.fillMaxSize(),
        )
        val chosen = ui.draft.selected?.let(ui.draft::mark)
        if (chosen != null) {
            // Opposite to the ball, so that the glass never covers what it enlarges.
            val corner = if (chosen.u < ui.photo.camera.width / 2.0) Alignment.TopEnd else Alignment.TopStart
            Magnifier(image, ui.photo.camera, ui.draft, Modifier.align(corner).padding(10.dp).size(148.dp))
        }
    }
}

private fun describeMark(res: Resources, ui: MeasureUi.Ready, id: Int): String {
    if (id == HeadDraft.JACK) return res.getString(R.string.mark_jack)
    val side = ui.draft.bowls.firstOrNull { it.id == id }?.side?.let { res.sideName(ui.sides, it) } ?: res.getString(R.string.mark_no_side)
    val r = ui.result?.bowls?.firstOrNull { it.id == id } ?: return res.getString(R.string.mark_bowl, side)
    return res.getString(R.string.mark_bowl_ranked, r.rank, side, res.length(r.gapMm, ui.settings.unit))
}

@Composable
private fun Panel(ui: MeasureUi.Ready, onRetake: () -> Unit, a: MeasureActions) {
    val d = ui.draft
    Spacer(Modifier.height(12.dp))
    when {
        d.selected != null -> Adjust(ui, a)
        ui.result != null -> ResultPanel(ui, onRetake, a)
        else -> Marking(ui, a)
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Marking(ui: MeasureUi.Ready, a: MeasureActions) {
    val d = ui.draft
    val n = d.bowls.size
    val (title, detail) = when {
        !d.searched -> R.string.step_searching to null
        d.jack == null && n == 0 -> R.string.step_jack to R.string.step_jack_detail
        d.jack == null -> R.string.step_jack to R.string.step_jack_missing
        d.suggested -> R.string.step_check to R.string.step_check_detail
        else -> R.string.step_bowls to R.string.step_bowls_detail
    }
    Text(stringResource(title), Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineSmall)
    if (detail != null) Text(stringResource(detail), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (n > 0) Text(pluralStringResource(R.plurals.bowls_marked, n, n), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(14.dp))
    BoardButton(
        stringResource(if (d.suggested) R.string.circles_right else R.string.show_result), a.confirm, Modifier.fillMaxWidth(), ButtonRole.MAIN,
        UiR.drawable.ic_check, enabled = d.jack != null && n > 0,
    )
    if (d.jack != null || n > 0) {
        Spacer(Modifier.height(10.dp))
        BoardButton(stringResource(R.string.clear_marks), a.clear, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_undo)
    }
}

/** Fine control of one circle with large keys. It also works without dragging. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Adjust(ui: MeasureUi.Ready, a: MeasureActions) {
    val id = ui.draft.selected ?: return
    val res = LocalResources.current
    Text(stringResource(if (id == HeadDraft.JACK) R.string.adjust_jack else R.string.adjust_bowl), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.adjust_detail), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val bowl = ui.draft.bowls.firstOrNull { it.id == id }
    if (bowl != null) {
        Spacer(Modifier.height(10.dp))
        PlateChoice(Side.entries, bowl.side, { a.assign(id, it) }, { res.sideName(ui.sides, it) })
    }
    Spacer(Modifier.height(10.dp))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
        BoardIconButton(UiR.drawable.ic_remove, stringResource(R.string.smaller), { a.grow(1 / 1.02) })
        BoardIconButton(UiR.drawable.ic_add, stringResource(R.string.larger), { a.grow(1.02) })
        BoardIconButton(UiR.drawable.ic_left, stringResource(R.string.move_left), { a.drag(-1.0, 0.0) })
        BoardIconButton(UiR.drawable.ic_right, stringResource(R.string.move_right), { a.drag(1.0, 0.0) })
        BoardIconButton(UiR.drawable.ic_up, stringResource(R.string.move_up), { a.drag(0.0, -1.0) })
        BoardIconButton(UiR.drawable.ic_down, stringResource(R.string.move_down), { a.drag(0.0, 1.0) })
    }
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.snap_edge), a.snap, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_snap)
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.done), { a.select(null) }, Modifier.fillMaxWidth(), ButtonRole.MAIN, UiR.drawable.ic_check)
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.remove_mark), a.remove, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_delete)
}

@Composable
private fun ResultPanel(ui: MeasureUi.Ready, onRetake: () -> Unit, a: MeasureActions) {
    val r = ui.result ?: return
    val res = LocalResources.current
    val first = r.bowls.first()
    val unit = ui.settings.unit

    if (r.tooCloseToCall) {
        NoticeBar(stringResource(R.string.too_close_title), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, strong = true)
        Text(pluralStringResource(R.plurals.too_close_detail, r.contenders.size, r.contenders.size), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
    } else {
        Text(
            if (first.side != null) stringResource(R.string.closest_side, res.sideName(ui.sides, first.side!!)) else stringResource(R.string.closest_bowl),
            Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineMedium,
        )
        Text(stringResource(R.string.gap_to_jack, res.length(first.gapMm, unit)), style = MaterialTheme.typography.bodyLarge)
    }

    Shots(ui, a)
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    for (b in r.bowls) {
        BowlRow(b, ui, b.id in r.contenders && r.tooCloseToCall, a)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
    Text(stringResource(R.string.range_note), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    for (w in r.warnings) {
        val text = when (w) {
            HeadWarning.CAMERA_TOO_LOW -> R.string.warn_low
            HeadWarning.CAMERA_TOO_HIGH -> R.string.warn_high
            HeadWarning.BOWL_SIZE_UNLIKELY -> R.string.warn_size
            HeadWarning.BOWL_SIZE_DIFFERS -> R.string.warn_size_set
            HeadWarning.HAND_PLACED -> R.string.warn_hand
        }
        NoticeBar(stringResource(text), Modifier.padding(top = 10.dp))
    }
    Spacer(Modifier.height(16.dp))
    BoardButton(stringResource(R.string.measure_retake), onRetake, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_camera)
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.save_picture), a.save, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_save)
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.share_picture), a.share, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_share)
    Text(stringResource(R.string.photo_note), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Shots held, once every bowl has a side. Only a sure count can go to the scorecard. */
@Composable
private fun Shots(ui: MeasureUi.Ready, a: MeasureActions) {
    val r = ui.result ?: return
    val s = r.shots
    val res = LocalResources.current
    Spacer(Modifier.height(10.dp))
    if (s == null) {
        Text(stringResource(R.string.assign_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val name = res.sideName(ui.sides, s.side)
    when {
        s.certain && s.shots > 0 -> {
            Text(pluralStringResource(R.plurals.holds_shots, s.shots, name, s.shots), style = MaterialTheme.typography.headlineSmall)
            if (ui.matchOpen) {
                Spacer(Modifier.height(10.dp))
                BoardButton(pluralStringResource(R.plurals.send_shots, s.shots, s.shots), a.send, Modifier.fillMaxWidth(), ButtonRole.MAIN, UiR.drawable.ic_board)
            }
        }
        else -> {
            Text(
                if (s.least == s.most || s.shots == 0) stringResource(R.string.shots_unsure) else stringResource(R.string.shots_unsure_range, name, s.least, s.most),
                style = MaterialTheme.typography.titleMedium,
            )
            if (ui.matchOpen) {
                Spacer(Modifier.height(10.dp))
                BoardButton(stringResource(R.string.measured_by_hand), a.openMatch, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_board)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BowlRow(b: BowlResult, ui: MeasureUi.Ready, close: Boolean, a: MeasureActions) {
    val res = LocalResources.current
    val unit = ui.settings.unit
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.adjust_bowl), role = Role.Button) { a.select(b.id) }.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RankBadge(b.rank, size = 40.dp)
            LineSwatch(b.rank, Modifier.padding(horizontal = 8.dp).size(44.dp, 20.dp))
            Column(Modifier.weight(1f)) {
                Text(res.length(b.gapMm, unit), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.range, number(b.lowMm, unit), res.length(b.highMm, unit)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (close) Text(stringResource(R.string.may_be_closest), style = MaterialTheme.typography.labelMedium)
            }
            b.side?.let { SideMarker(ui.sides.colour(it), it == Side.A, Modifier.padding(start = 8.dp), 30.dp) }
        }
        Spacer(Modifier.height(8.dp))
        PlateChoice(Side.entries, b.side, { a.assign(b.id, it) }, { res.sideName(ui.sides, it) })
    }
}
