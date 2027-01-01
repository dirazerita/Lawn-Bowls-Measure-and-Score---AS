package com.jodmdia.bowlsmeasure.score

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.colour
import com.jodmdia.bowlsmeasure.core.ads.AdBanner
import com.jodmdia.bowlsmeasure.core.ads.AdPlacement
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardIconButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.BowlsTheme
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.EmptyState
import com.jodmdia.bowlsmeasure.core.ui.NumberPlate
import com.jodmdia.bowlsmeasure.core.ui.SideMarker
import com.jodmdia.bowlsmeasure.engine.score.EndEntry
import com.jodmdia.bowlsmeasure.engine.score.EndKind
import com.jodmdia.bowlsmeasure.engine.score.EndLine
import com.jodmdia.bowlsmeasure.engine.score.Outcome
import com.jodmdia.bowlsmeasure.engine.score.Scorecard
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.finalScore
import com.jodmdia.bowlsmeasure.formatName
import com.jodmdia.bowlsmeasure.halfSets
import com.jodmdia.bowlsmeasure.share.ShareSheet
import com.jodmdia.bowlsmeasure.sideName
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@Composable
fun ScoreRouteScreen(onBack: () -> Unit, onEdit: () -> Unit, onMeasure: () -> Unit, onSaved: () -> Unit, vm: ScoreViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val res = LocalResources.current
    LaunchedEffect(Unit) {
        vm.notes.collect { note ->
            val text = res.getString(
                when (note) {
                    ScoreNote.END_ADDED -> R.string.note_end_added
                    ScoreNote.END_CHANGED -> R.string.note_end_changed
                    ScoreNote.END_DELETED -> R.string.note_end_deleted
                    ScoreNote.MATCH_DELETED -> R.string.note_match_deleted
                    ScoreNote.NOT_SAVED -> R.string.note_not_saved
                },
            )
            snack.currentSnackbarData?.dismiss()
            val canUndo = note != ScoreNote.NOT_SAVED
            val r = snack.showSnackbar(text, if (canUndo) res.getString(R.string.undo) else null, duration = if (note == ScoreNote.MATCH_DELETED) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) if (note == ScoreNote.MATCH_DELETED) vm.restoreMatch() else vm.undo()
        }
    }
    ScoreScreen(
        ui, snack, onBack, onEdit, onMeasure,
        ScoreActions(
            save = vm::saveEnd, deleteEnd = vm::deleteEnd, mat = vm::giveMat, undo = vm::undo, redo = vm::redo, finish = vm::finish, reopen = vm::reopen,
            deleteMatch = vm::deleteMatch, outdoor = vm::setOutdoor, complete = { vm.complete(onSaved) },
        ),
    )
}

class ScoreActions(
    val save: (EndEntry) -> Unit = {},
    val deleteEnd: (Long) -> Unit = {},
    val mat: (Side) -> Unit = {},
    val undo: () -> Unit = {},
    val redo: () -> Unit = {},
    val finish: () -> Unit = {},
    val reopen: () -> Unit = {},
    val deleteMatch: () -> Unit = {},
    val outdoor: (Boolean) -> Unit = {},
    val complete: () -> Unit = {},
)

@Composable
fun ScoreScreen(ui: ScoreUi, snack: SnackbarHostState, onBack: () -> Unit, onEdit: () -> Unit, onMeasure: () -> Unit, a: ScoreActions) {
    var adding by rememberSaveable { mutableStateOf<Side?>(null) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var finishing by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val ready = ui as? ScoreUi.Ready
    val dialogOpen = adding != null || editing != null || sharing || finishing || menu
    val outdoor = ready?.settings?.outdoor == true
    KeepScreenOn(outdoor)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            Box(Modifier.padding(WindowInsets.safeDrawing.topAndSides())) {
                BoardTopBar(ready?.match?.card?.settings?.competition?.ifBlank { null } ?: stringResource(R.string.scorecard), stringResource(R.string.back), onBack) {
                    if (ready == null) return@BoardTopBar
                    BoardIconButton(UiR.drawable.ic_undo, stringResource(R.string.undo), a.undo, enabled = ready.match.log.canUndo)
                    BoardIconButton(UiR.drawable.ic_sun, stringResource(if (outdoor) R.string.outdoor_off else R.string.outdoor_on), { a.outdoor(!outdoor) })
                    Box {
                        BoardIconButton(UiR.drawable.ic_more, stringResource(R.string.more), { menu = true })
                        DropdownMenu(menu, { menu = false }) {
                            @Composable
                            fun item(text: Int, icon: Int, enabled: Boolean = true, action: () -> Unit) = DropdownMenuItem(
                                { Text(stringResource(text), style = MaterialTheme.typography.bodyLarge) }, { menu = false; action() }, enabled = enabled,
                                leadingIcon = { Icon(painterResource(icon), null, Modifier.size(24.dp)) }, modifier = Modifier.heightIn(min = 56.dp),
                            )
                            item(R.string.redo, UiR.drawable.ic_redo, ready.match.log.canRedo, a.redo)
                            item(R.string.edit_match, UiR.drawable.ic_edit, action = onEdit)
                            item(R.string.share_card, UiR.drawable.ic_share) { sharing = true }
                            if (ready.match.card.finishedByHand) item(R.string.reopen_match, UiR.drawable.ic_undo, action = a.reopen)
                            else if (!ready.match.card.isOver) item(R.string.finish_match, UiR.drawable.ic_check) { finishing = true }
                            item(R.string.delete_match, UiR.drawable.ic_delete, action = a.deleteMatch)
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (ready != null) {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(WindowInsets.safeDrawing.bottomAndSides())) {
                    Keys(ready.match.card, { adding = it }, { sharing = true }, a.complete)
                    AdBanner(AdPlacement.SCORECARD_BANNER, visible = !outdoor && !dialogOpen)
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (ui) {
                ScoreUi.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                ScoreUi.Gone -> EmptyState(stringResource(R.string.match_gone_title), stringResource(R.string.match_gone), Modifier.padding(horizontal = 20.dp)) {
                    BoardButton(stringResource(R.string.back), onBack, Modifier.fillMaxWidth())
                }
                is ScoreUi.Ready -> Card(ui.match.card, outdoor, { editing = it }, a.mat)
            }
        }
    }

    if (ready == null) return
    val card = ready.match.card
    val line = editing?.let { id -> card.ends.firstOrNull { it.entry.id == id } }
    val task = adding?.let { EndTask.Add(it) } ?: line?.let { EndTask.Edit(it) }
    if (task != null) {
        val close = { adding = null; editing = null }
        EndSheet(task, card.settings, card.nextEndNumber, { close(); a.save(it) }, { close(); a.deleteEnd(it) }, { close(); onMeasure() }, close)
    }
    if (sharing) ShareSheet(card, ready.settings) { sharing = false }
    if (finishing) {
        AlertDialog(
            onDismissRequest = { finishing = false },
            title = { Text(stringResource(R.string.finish_match)) },
            text = { Text(stringResource(R.string.finish_detail), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton({ finishing = false; a.finish() }) { Text(stringResource(R.string.finish_yes), style = MaterialTheme.typography.labelLarge) } },
            dismissButton = { TextButton({ finishing = false }) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge) } },
        )
    }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

/** The keys sit at the bottom edge, under the thumb. */
@Composable
private fun Keys(card: Scorecard, onAdd: (Side) -> Unit, onShare: () -> Unit, onComplete: () -> Unit) {
    val res = LocalResources.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp)) {
        when (val o = card.outcome) {
            Outcome.InPlay -> TwoKeys(
                { m -> BoardButton(res.sideName(card.settings, Side.A), { onAdd(Side.A) }, m, ButtonRole.MAIN, UiR.drawable.ic_add, minHeight = 76.dp) },
                { m -> BoardButton(res.sideName(card.settings, Side.B), { onAdd(Side.B) }, m, ButtonRole.MAIN, UiR.drawable.ic_add, minHeight = 76.dp) },
            )
            else -> {
                Text(
                    resultLine(res, card, o), Modifier.fillMaxWidth().padding(bottom = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
                )
                TwoKeys(
                    { m -> BoardButton(stringResource(R.string.share), onShare, m, ButtonRole.PLAIN, UiR.drawable.ic_share) },
                    { m -> BoardButton(stringResource(R.string.save_close), onComplete, m, ButtonRole.MAIN, UiR.drawable.ic_check) },
                )
            }
        }
    }
}

/** Two keys side by side with the same height, or one above the other when large text leaves no room. */
@Composable
private fun TwoKeys(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    BoxWithConstraints {
        if (maxWidth.value / LocalDensity.current.fontScale < 320f) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { first(Modifier.fillMaxWidth()); second(Modifier.fillMaxWidth()) }
        } else {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                first(Modifier.weight(1f).fillMaxHeight())
                second(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

fun resultLine(res: android.content.res.Resources, card: Scorecard, o: Outcome): String = when (o) {
    is Outcome.Won -> res.getString(R.string.result_won, res.sideName(card.settings, o.side), card.finalScore(o.side), card.finalScore(o.side.other))
    Outcome.Drawn -> res.getString(R.string.result_drawn, card.finalScore(Side.A), card.finalScore(Side.B))
    Outcome.InPlay -> res.getString(R.string.in_play)
}

@Composable
private fun Card(card: Scorecard, outdoor: Boolean, onEdit: (Long) -> Unit, onMat: (Side) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && maxWidth >= 600.dp
        if (wide) {
            val plate = (maxHeight * 0.62f).coerceIn(110.dp, 380.dp)
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 8.dp)) { Board(card, outdoor, onMat, plate) }
                LazyColumn(Modifier.weight(1f).fillMaxHeight().padding(start = 8.dp, end = 16.dp)) { endTable(card, onEdit) }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                item { Board(card, outdoor, onMat, (maxHeight * if (outdoor) 0.5f else 0.34f).coerceIn(110.dp, 420.dp)) }
                endTable(card, onEdit)
            }
        }
    }
}

/** The big board: names, hanging plates, sets, and who has the mat. */
@Composable
fun Board(card: Scorecard, outdoor: Boolean, onMat: (Side) -> Unit, plateHeight: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val c = BowlsTheme.board
    val res = LocalResources.current
    Column(
        modifier.fillMaxWidth().background(c.board, MaterialTheme.shapes.large).then(if (outdoor) Modifier.border(4.dp, c.onBoard, MaterialTheme.shapes.large) else Modifier).padding(14.dp),
    ) {
        // Row by row and not side by side, so the plates stay level when one name needs two lines.
        BothSides(Alignment.CenterVertically) { s ->
            Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                SideMarker(card.settings.colour(s), s == Side.A, size = 24.dp)
                Spacer(Modifier.width(8.dp))
                Text(res.sideName(card.settings, s), color = c.onBoard, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(6.dp))
        BothSides { s ->
            val n = card.boardShots(s)
            NumberPlate(n, Modifier.fillMaxWidth().height(plateHeight), pluralStringResource(R.plurals.side_shots, n, res.sideName(card.settings, s), n))
        }
        if (card.isSets) {
            BothSides { s -> Text(stringResource(R.string.sets_won, halfSets(card.halfSets(s))), Modifier.padding(top = 6.dp), color = c.onBoard, style = MaterialTheme.typography.titleLarge) }
        }
        if (!card.isOver) BothSides { s -> MatSpot(card.nextMat == s, card.nextMat == null, res.sideName(card.settings, s)) { onMat(s) } }
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = c.boardLine, thickness = if (outdoor) 3.dp else 1.5.dp)
        val last = card.lastEnd
        val now = when {
            card.isOver -> res.formatName(card.settings)
            card.nextIsExtraEnd -> stringResource(R.string.extra_end)
            card.nextIsLastEnd -> stringResource(R.string.now_last_end, card.nextEndNumber)
            card.isSets && card.sets.last().isTieBreak -> stringResource(R.string.now_tie_break, card.nextEndNumber)
            card.isSets -> stringResource(R.string.now_set_end, card.sets.size, card.nextEndNumber)
            else -> stringResource(R.string.now_end, card.nextEndNumber)
        }
        Text(now, color = c.onBoard, style = MaterialTheme.typography.titleLarge)
        if (last != null) {
            val w = last.entry.winner
            Text(
                if (w == null) stringResource(R.string.last_end_tied) else pluralStringResource(R.plurals.last_end, last.entry.shots, res.sideName(card.settings, w), last.entry.shots),
                color = c.onBoardQuiet, style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Text(res.formatName(card.settings), color = c.onBoardQuiet, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun BothSides(alignment: Alignment.Vertical = Alignment.Top, content: @Composable (Side) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = alignment) {
        for (s in Side.entries) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content(s) }
    }
}

/** Shows the mat on the side that plays first. With no mat yet, either side can be tapped. */
@Composable
private fun MatSpot(has: Boolean, open: Boolean, name: String, onMat: () -> Unit) {
    val c = BowlsTheme.board
    val text = stringResource(if (has) R.string.has_mat else R.string.give_mat)
    val label = stringResource(if (has) R.string.has_mat_side else R.string.give_mat_side, name)
    Row(
        Modifier.padding(top = 8.dp).heightIn(min = 48.dp).then(if (has) Modifier.background(c.signal, MaterialTheme.shapes.small) else Modifier.border(1.5.dp, c.boardLine, MaterialTheme.shapes.small))
            .then(if (has) Modifier else Modifier.clickable(role = Role.Button, onClick = onMat)).padding(horizontal = 12.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (has) c.onSignal else if (open) c.onBoard else c.onBoardQuiet
        Icon(painterResource(UiR.drawable.ic_mat), null, Modifier.size(22.dp), tint = ink)
        Spacer(Modifier.width(8.dp))
        Text(text, color = ink, style = MaterialTheme.typography.labelMedium)
    }
}

/** The paper card: end, shots and total for both sides. Newest end first, because that is the one to check. */
private fun LazyListScope.endTable(card: Scorecard, onEdit: (Long) -> Unit) {
    if (card.ends.isEmpty()) {
        item { Text(stringResource(R.string.no_ends), Modifier.padding(vertical = 20.dp), style = MaterialTheme.typography.bodyLarge) }
        return
    }
    item {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.Bottom) {
            val st = MaterialTheme.typography.labelSmall
            Text(stringResource(R.string.col_shots), Modifier.weight(1f), style = st, textAlign = TextAlign.Center)
            Text(stringResource(R.string.col_total), Modifier.weight(1f), style = st, textAlign = TextAlign.Center)
            Text(stringResource(R.string.col_end), Modifier.width(72.dp), style = st, textAlign = TextAlign.Center)
            Text(stringResource(R.string.col_total), Modifier.weight(1f), style = st, textAlign = TextAlign.Center)
            Text(stringResource(R.string.col_shots), Modifier.weight(1f), style = st, textAlign = TextAlign.Center)
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
    }
    val lines = card.ends.reversed()
    items(lines, key = { it.entry.id }) { l ->
        val newSet = card.isSets && lines.getOrNull(lines.indexOf(l) - 1)?.setIndex != l.setIndex
        Column(Modifier.animateItem()) {
            if (newSet) {
                Text(
                    stringResource(if (card.sets[l.setIndex].isTieBreak) R.string.tie_break else R.string.set_number, l.setIndex + 1),
                    Modifier.padding(top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.titleLarge,
                )
            }
            EndRow(l, card, onEdit)
        }
    }
    item { Spacer(Modifier.height(20.dp)) }
}

@Composable
private fun EndRow(l: EndLine, card: Scorecard, onEdit: (Long) -> Unit) {
    val res = LocalResources.current
    val e = l.entry
    val a = res.sideName(card.settings, Side.A)
    val b = res.sideName(card.settings, Side.B)
    val spoken = when (e.kind) {
        EndKind.SCORED -> res.getString(R.string.row_scored, l.number, res.sideName(card.settings, e.winner!!), e.shots, a, l.totalA, b, l.totalB)
        EndKind.TIED -> res.getString(R.string.row_tied, l.number)
        EndKind.DEAD -> res.getString(R.string.row_dead, l.number)
    }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.edit_end), role = Role.Button) { onEdit(e.id) }.semantics(mergeDescendants = true) { contentDescription = spoken }) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            if (e.kind == EndKind.DEAD) {
                Text(stringResource(R.string.end_dead_short), Modifier.weight(2f), color = quiet, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            } else {
                Shot(l, Side.A, Modifier.weight(1f))
                Total(l.totalA, l.counts, Modifier.weight(1f))
            }
            Text(if (l.isExtraEnd) stringResource(R.string.extra_short) else l.number.toString(), Modifier.width(72.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, color = quiet)
            if (e.kind == EndKind.DEAD) {
                Spacer(Modifier.weight(2f))
            } else {
                Total(l.totalB, l.counts, Modifier.weight(1f))
                Shot(l, Side.B, Modifier.weight(1f))
            }
        }
        if (!l.counts) Text(stringResource(R.string.after_result), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodySmall, color = quiet)
        if (e.note.isNotBlank()) Text(e.note, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodySmall, color = quiet)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun Shot(l: EndLine, s: Side, modifier: Modifier) {
    val n = l.shots(s)
    // A dash, as on paper, for the side that did not score.
    Text(if (n == 0) "–" else n.toString(), modifier, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, color = if (n == 0) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Total(n: Int, counts: Boolean, modifier: Modifier) =
    Text(n.toString(), modifier, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, color = if (counts) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline)
