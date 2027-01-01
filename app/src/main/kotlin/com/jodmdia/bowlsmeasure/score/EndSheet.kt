package com.jodmdia.bowlsmeasure.score

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.PlateChoice
import com.jodmdia.bowlsmeasure.engine.score.EndEntry
import com.jodmdia.bowlsmeasure.engine.score.EndKind
import com.jodmdia.bowlsmeasure.engine.score.EndLine
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.sideName
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

/** What the sheet is open for. */
sealed interface EndTask {
    /** A new end for [side]. One tap on the number stores it. */
    data class Add(val side: Side) : EndTask

    /** An end already on the card. Every part of it can change. */
    data class Edit(val line: EndLine) : EndTask
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndSheet(task: EndTask, settings: MatchSettings, endNumber: Int, onSave: (EndEntry) -> Unit, onDelete: (Long) -> Unit, onMeasure: () -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            when (task) {
                is EndTask.Add -> AddEnd(task.side, settings, endNumber, onSave, onMeasure)
                is EndTask.Edit -> EditEnd(task.line, settings, onSave, onDelete)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun AddEnd(side: Side, settings: MatchSettings, endNumber: Int, onSave: (EndEntry) -> Unit, onMeasure: () -> Unit) {
    val name = LocalResources.current.sideName(settings, side)
    Text(stringResource(R.string.end_title, endNumber), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.end_how_many, name), Modifier.padding(bottom = 14.dp), style = MaterialTheme.typography.bodyLarge)
    ShotKeys(settings.maxShotsPerEnd, null) { onSave(EndEntry.scored(ScoreViewModel.NEW_END, side, it)) }
    Spacer(Modifier.height(18.dp))
    BoardButton(stringResource(R.string.measure_this_head), onMeasure, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_measure)
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.end_tied), { onSave(EndEntry.tied(ScoreViewModel.NEW_END)) }, Modifier.fillMaxWidth(), ButtonRole.PLAIN)
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.end_dead), { onSave(EndEntry.dead(ScoreViewModel.NEW_END)) }, Modifier.fillMaxWidth(), ButtonRole.PLAIN)
}

@Composable
fun EditEnd(line: EndLine, settings: MatchSettings, onSave: (EndEntry) -> Unit, onDelete: (Long) -> Unit) {
    val res = LocalResources.current
    val e = line.entry
    var kind by rememberSaveable { mutableStateOf(e.kind) }
    var winner by rememberSaveable { mutableStateOf(e.winner) }
    var shots by rememberSaveable { mutableStateOf(e.shots.takeIf { it > 0 }) }
    var mat by rememberSaveable { mutableStateOf(e.matOverride ?: line.mat) }
    var note by rememberSaveable { mutableStateOf(e.note) }

    Text(stringResource(R.string.end_edit_title, line.number), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(12.dp))
    PlateChoice(EndKind.entries, kind, { kind = it }, {
        stringResource(when (it) { EndKind.SCORED -> R.string.end_scored; EndKind.TIED -> R.string.end_tied_short; EndKind.DEAD -> R.string.end_dead_short })
    })
    if (kind == EndKind.SCORED) {
        Label(R.string.end_winner)
        PlateChoice(Side.entries, winner, { winner = it }, { res.sideName(settings, it) })
        Label(R.string.end_shots)
        ShotKeys(maxOf(settings.maxShotsPerEnd, e.shots), shots) { shots = it }
    }
    Label(R.string.end_mat)
    PlateChoice(Side.entries, mat, { mat = it }, { res.sideName(settings, it) })
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(note, { note = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.end_note)) }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(18.dp))
    val ready = kind != EndKind.SCORED || (winner != null && shots != null && shots!! <= settings.maxShotsPerEnd)
    BoardButton(stringResource(R.string.save), {
        val scored = kind == EndKind.SCORED
        // The laws give the mat by themselves, so only a different choice is stored.
        val override = if (mat == line.mat && e.matOverride == null) null else mat
        onSave(EndEntry(e.id, kind, if (scored) winner else null, if (scored) shots ?: 0 else 0, override, note.trim()))
    }, Modifier.fillMaxWidth(), ButtonRole.MAIN, UiR.drawable.ic_check, enabled = ready)
    Spacer(Modifier.height(10.dp))
    BoardButton(stringResource(R.string.end_delete), { onDelete(e.id) }, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_delete)
}

@Composable
private fun Label(text: Int) = Text(stringResource(text), Modifier.padding(top = 16.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)

/** Number plates for 1 to [max] shots. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShotKeys(max: Int, chosen: Int?, onPick: (Int) -> Unit) {
    Column(Modifier.widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in (1..max).chunked(4)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (n in row) {
                    val label = pluralStringResource(R.plurals.shots, n, n)
                    val on = n == chosen
                    val c = MaterialTheme.colorScheme
                    Surface(
                        onClick = { onPick(n) },
                        modifier = Modifier.weight(1f).heightIn(min = 72.dp).semantics { contentDescription = label; role = Role.Button; selected = on },
                        shape = MaterialTheme.shapes.small, color = if (on) c.primary else c.surfaceContainerLowest, contentColor = if (on) c.onPrimary else c.onSurface,
                        border = BorderStroke(if (on) 3.dp else 2.dp, if (on) c.primary else c.outline),
                    ) { Box(contentAlignment = Alignment.Center) { Text(n.toString(), style = MaterialTheme.typography.displaySmall) } }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
