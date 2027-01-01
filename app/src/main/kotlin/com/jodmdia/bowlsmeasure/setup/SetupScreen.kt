package com.jodmdia.bowlsmeasure.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.data.Player
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.ColourDot
import com.jodmdia.bowlsmeasure.core.ui.LinkRow
import com.jodmdia.bowlsmeasure.core.ui.NumberStepper
import com.jodmdia.bowlsmeasure.core.ui.PlateChoice
import com.jodmdia.bowlsmeasure.core.ui.SectionTitle
import com.jodmdia.bowlsmeasure.core.ui.SideMarker
import com.jodmdia.bowlsmeasure.core.ui.SwitchRow
import com.jodmdia.bowlsmeasure.core.ui.TeamColour
import com.jodmdia.bowlsmeasure.engine.measure.BowlSpec
import com.jodmdia.bowlsmeasure.engine.score.Discipline
import com.jodmdia.bowlsmeasure.engine.score.MatchEngine
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Scoring
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.formatDay
import com.jodmdia.bowlsmeasure.nav.NO_MATCH
import com.jodmdia.bowlsmeasure.nav.RunningTask
import com.jodmdia.bowlsmeasure.sideName
import com.jodmdia.bowlsmeasure.teamColourName
import java.text.NumberFormat
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@Composable
fun SetupRouteScreen(onBack: () -> Unit, onStarted: (Long) -> Unit, vm: SetupViewModel = hiltViewModel()) {
    RunningTask()
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.done.collect { if (it == NO_MATCH) onBack() else onStarted(it) } }
    ui?.let { SetupScreen(it, onBack, vm::change, vm::pickDiscipline, vm::setPlayer, vm::save) }
}

private enum class Rule { SHOTS, ENDS, SETS, OPEN }

private val Scoring.rule
    get() = when (this) {
        is Scoring.ShotsUp -> Rule.SHOTS
        is Scoring.FixedEnds -> Rule.ENDS
        is Scoring.SetsPlay -> Rule.SETS
        Scoring.Open -> Rule.OPEN
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    ui: SetupUi, onBack: () -> Unit, change: ((MatchSettings) -> MatchSettings) -> Unit, onDiscipline: (Discipline) -> Unit, onPlayer: (Side, Int, String) -> Unit, onSave: () -> Unit,
) {
    val s = ui.settings
    val res = LocalResources.current
    var picking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        BoardTopBar(stringResource(if (ui.isNew) R.string.new_match else R.string.edit_match), stringResource(R.string.back), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                SectionTitle(stringResource(R.string.setup_game))
                PlateChoice(Discipline.entries, s.discipline, onDiscipline, { stringResource(disciplineName(it)) })
                if (s.discipline.allowedBowls.first < s.discipline.allowedBowls.last) {
                    NumberStepper(stringResource(R.string.bowls_each), s.bowlsPerPlayer, { n -> change { it.copy(bowlsPerPlayer = n) } }, s.discipline.allowedBowls, stringResource(R.string.fewer), stringResource(R.string.more_of))
                }

                SectionTitle(stringResource(R.string.setup_rule))
                PlateChoice(Rule.entries, s.scoring.rule, { r ->
                    if (r != s.scoring.rule) change {
                        it.copy(scoring = when (r) { Rule.SHOTS -> Scoring.ShotsUp(21); Rule.ENDS -> Scoring.FixedEnds(18); Rule.SETS -> Scoring.SetsPlay(); Rule.OPEN -> Scoring.Open })
                    }
                }, { stringResource(when (it) { Rule.SHOTS -> R.string.rule_shots; Rule.ENDS -> R.string.rule_ends; Rule.SETS -> R.string.rule_sets; Rule.OPEN -> R.string.rule_open }) })
                RuleDetails(s.scoring) { k -> change { it.copy(scoring = k) } }

                for (side in Side.entries) TeamForm(side, s, ui.players, change, onPlayer)

                SectionTitle(stringResource(R.string.setup_first))
                PlateChoice(listOf(Side.A, Side.B, null), s.firstMat, { m -> change { it.copy(firstMat = m) } }, { if (it == null) stringResource(R.string.setup_first_later) else res.sideName(s, it) })

                SectionTitle(stringResource(R.string.setup_details))
                LinkRow(formatDay(s.epochDay, java.time.format.FormatStyle.FULL), { picking = true }, detail = stringResource(R.string.setup_date))
                Spacer(Modifier.height(12.dp))
                Field(s.competition, R.string.setup_competition, { v -> change { it.copy(competition = v) } }, R.string.setup_competition_example)
                Field(s.venue, R.string.setup_venue, { v -> change { it.copy(venue = v) } })
                Field(s.rink, R.string.setup_rink, { v -> change { it.copy(rink = v.take(12)) } })
                Spacer(Modifier.height(20.dp))
            }
        }
        BoardButton(
            stringResource(if (ui.isNew) R.string.start_match else R.string.save), onSave,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), ButtonRole.MAIN, UiR.drawable.ic_check,
        )
    }
    if (picking) {
        val day = 24L * 60 * 60 * 1000
        val state = rememberDatePickerState(initialSelectedDateMillis = s.epochDay * day)
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { ms -> change { it.copy(epochDay = Math.floorDiv(ms, day)) } }
                    picking = false
                }) { Text(stringResource(R.string.done), style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = { TextButton({ picking = false }) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge) } },
        ) { DatePicker(state) }
    }
}

private fun disciplineName(d: Discipline) = when (d) {
    Discipline.SINGLES -> R.string.discipline_singles
    Discipline.PAIRS -> R.string.discipline_pairs
    Discipline.TRIPLES -> R.string.discipline_triples
    Discipline.FOURS -> R.string.discipline_fours
    Discipline.FREE -> R.string.discipline_free
}

@Composable
private fun RuleDetails(k: Scoring, set: (Scoring) -> Unit) {
    val less = stringResource(R.string.fewer)
    val more = stringResource(R.string.more_of)
    when (k) {
        is Scoring.ShotsUp -> NumberStepper(stringResource(R.string.shots_to_win), k.target, { set(k.copy(target = it)) }, 1..MatchEngine.MAX_TARGET, less, more)
        is Scoring.FixedEnds -> {
            NumberStepper(stringResource(R.string.number_of_ends), k.ends, { set(k.copy(ends = it)) }, 1..MatchEngine.MAX_ENDS, less, more)
            SwitchRow(stringResource(R.string.extra_end_if_level), k.extraEndIfLevel, { set(k.copy(extraEndIfLevel = it)) })
        }
        is Scoring.SetsPlay -> {
            NumberStepper(stringResource(R.string.number_of_sets), k.sets, { set(k.copy(sets = it)) }, 1..MatchEngine.MAX_SETS, less, more)
            NumberStepper(stringResource(R.string.ends_per_set), k.endsPerSet, { set(k.copy(endsPerSet = it)) }, 1..MatchEngine.MAX_ENDS, less, more)
            NumberStepper(stringResource(R.string.tie_break_ends), k.tieBreakEnds, { set(k.copy(tieBreakEnds = it)) }, 1..MatchEngine.MAX_ENDS, less, more)
        }
        Scoring.Open -> Text(stringResource(R.string.open_detail), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamForm(side: Side, s: MatchSettings, known: List<Player>, change: ((MatchSettings) -> MatchSettings) -> Unit, onPlayer: (Side, Int, String) -> Unit) {
    val t = s.team(side)
    val res = LocalResources.current
    Spacer(Modifier.height(16.dp))
    HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
    Row(verticalAlignment = Alignment.CenterVertically) {
        SideMarker(TeamColour.of(t.colour), side == Side.A, Modifier.padding(top = 12.dp), 28.dp)
        Spacer(Modifier.width(10.dp))
        SectionTitle(stringResource(if (side == Side.A) R.string.team_one else R.string.team_two))
    }
    val taken = s.teamA.players + s.teamB.players
    t.players.forEachIndexed { i, name ->
        PlayerField(name, if (t.players.size == 1 && s.discipline != Discipline.FREE) stringResource(R.string.player_name) else stringResource(R.string.player_n, i + 1), known.map { it.name }.filter { it !in taken }) { onPlayer(side, i, it) }
    }
    if (s.discipline == Discipline.FREE && t.players.size < 8) {
        BoardButton(stringResource(R.string.add_player), { change { m -> m.withTeam(side, t.copy(players = t.players + "")) } }, Modifier.fillMaxWidth().padding(bottom = 10.dp), ButtonRole.PLAIN, UiR.drawable.ic_add)
    }
    if (s.discipline != Discipline.SINGLES) Field(t.name, R.string.team_name, { v -> change { it.withTeam(side, t.copy(name = v)) } })
    Text(stringResource(R.string.team_colour), Modifier.padding(top = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
    FlowRow(Modifier.fillMaxWidth()) {
        for (c in TeamColour.entries) ColourDot(c, TeamColour.of(t.colour) == c, res.teamColourName(c)) { change { it.withTeam(side, t.copy(colour = c.ordinal)) } }
    }
    BowlSizePicker(t.bowlMm) { v -> change { it.withTeam(side, t.copy(bowlMm = v)) } }
}

/** "Size 3 (124 mm)", or the size from the photo. */
@Composable
fun BowlSizePicker(mm: Double?, onPick: (Double?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val format = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 } }
    @Composable
    fun name(v: Double?): String = BowlSpec.NumberedSizesMm.firstOrNull { it.second == v }?.let { stringResource(R.string.bowl_size_n, it.first, format.format(it.second)) }
        ?: v?.let { stringResource(R.string.length_mm, format.format(it)) } ?: stringResource(R.string.bowl_size_photo)
    Column(Modifier.fillMaxWidth()) {
        LinkRow(name(mm), { open = true }, detail = stringResource(R.string.bowl_size))
        DropdownMenu(open, { open = false }) {
            for (v in listOf<Double?>(null) + BowlSpec.NumberedSizesMm.map { it.second }) {
                DropdownMenuItem({ Text(name(v), style = MaterialTheme.typography.bodyLarge) }, { open = false; onPick(v) }, Modifier.heightIn(min = 56.dp))
            }
        }
    }
}

@Composable
private fun Field(value: String, label: Int, onChange: (String) -> Unit, example: Int? = null) = OutlinedTextField(
    value, { onChange(it.take(60)) }, Modifier.fillMaxWidth().padding(bottom = 10.dp), label = { Text(stringResource(label)) }, singleLine = true,
    placeholder = example?.let { { Text(stringResource(it)) } },
    textStyle = MaterialTheme.typography.bodyLarge, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
)

/** A name with the saved players behind a button. */
@Composable
private fun PlayerField(value: String, label: String, known: List<String>, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        OutlinedTextField(
            value, { onChange(it.take(40)) }, Modifier.fillMaxWidth().padding(bottom = 10.dp), label = { Text(label) }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            trailingIcon = if (known.isEmpty()) null else {
                { IconButton({ open = true }, Modifier.size(48.dp)) { Icon(painterResource(UiR.drawable.ic_players), stringResource(R.string.pick_player), Modifier.size(26.dp)) } }
            },
        )
        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 420.dp)) {
            for (n in known) DropdownMenuItem({ Text(n, style = MaterialTheme.typography.bodyLarge) }, { open = false; onChange(n) }, Modifier.heightIn(min = 56.dp))
        }
    }
}
