package com.jodmdia.bowlsmeasure.players

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.Player
import com.jodmdia.bowlsmeasure.core.data.PlayerRepository
import com.jodmdia.bowlsmeasure.core.data.WorkDispatcher
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.EmptyState
import com.jodmdia.bowlsmeasure.core.ui.LinkRow
import com.jodmdia.bowlsmeasure.core.ui.SectionTitle
import com.jodmdia.bowlsmeasure.engine.stats.PlayerStats
import com.jodmdia.bowlsmeasure.engine.stats.Statistics
import com.jodmdia.bowlsmeasure.nav.PlayerRoute
import com.jodmdia.bowlsmeasure.setup.BowlSizePicker
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.NumberFormat
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@HiltViewModel
class PlayersViewModel @Inject constructor(private val players: PlayerRepository, matches: MatchRepository, @WorkDispatcher work: CoroutineDispatcher) : ViewModel() {
    val list = combine(players.watchAll(), matches.finishedCards()) { p, cards -> p.map { it to Statistics.forPlayer(it.name, cards) } }
        .flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _exists = Channel<String>(Channel.BUFFERED)
    val exists = _exists.receiveAsFlow()

    fun add(name: String) {
        viewModelScope.launch { if (!players.add(name)) _exists.send(name.trim()) }
    }
}

@Composable
fun PlayersRouteScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, vm: PlayersViewModel = hiltViewModel()) {
    val list by vm.list.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val res = LocalResources.current
    LaunchedEffect(Unit) { vm.exists.collect { snack.showSnackbar(res.getString(R.string.player_exists, it)) } }
    PlayersScreen(list, snack, onBack, onOpen, vm::add)
}

@Composable
fun PlayersScreen(list: List<Pair<Player, PlayerStats>>?, snack: SnackbarHostState, onBack: () -> Unit, onOpen: (Long) -> Unit, onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val add = { if (name.isNotBlank()) { onAdd(name); name = "" } }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snack) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            BoardTopBar(stringResource(R.string.players), stringResource(R.string.back), onBack)
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                item {
                    OutlinedTextField(
                        name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.new_player)) }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
                    )
                    Spacer(Modifier.height(10.dp))
                    BoardButton(stringResource(R.string.add_player), { add() }, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_add, enabled = name.isNotBlank())
                    Spacer(Modifier.height(12.dp))
                }
                if (list == null) return@LazyColumn
                if (list.isEmpty()) item { EmptyState(stringResource(R.string.players_empty_title), stringResource(R.string.players_empty)) }
                items(list, key = { it.first.id }) { (p, s) ->
                    LinkRow(p.name, { onOpen(p.id) }, Modifier.animateItem(), if (s.played == 0) stringResource(R.string.no_matches_yet) else pluralStringResource(R.plurals.played_won, s.played, s.played, s.won))
                }
            }
        }
    }
}

data class PlayerUi(val player: Player, val stats: PlayerStats)

sealed interface PlayerNote {
    data object Saved : PlayerNote
    data object NameTaken : PlayerNote
    data object Deleted : PlayerNote
}

@HiltViewModel
class PlayerViewModel @Inject constructor(saved: SavedStateHandle, private val players: PlayerRepository, matches: MatchRepository, @WorkDispatcher work: CoroutineDispatcher) : ViewModel() {
    private val id = saved.toRoute<PlayerRoute>().playerId
    val ui = combine(players.watch(id), matches.finishedCards()) { p, cards -> p?.let { PlayerUi(it, Statistics.forPlayer(it.name, cards)) } }
        .flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _notes = Channel<PlayerNote>(Channel.BUFFERED)
    val notes = _notes.receiveAsFlow()

    fun save(name: String, mm: Double?) {
        viewModelScope.launch { _notes.send(if (players.edit(id, name, mm)) PlayerNote.Saved else PlayerNote.NameTaken) }
    }

    fun delete() {
        viewModelScope.launch { players.delete(id); _notes.send(PlayerNote.Deleted) }
    }

    fun restore() {
        viewModelScope.launch { players.restore(id) }
    }
}

@Composable
fun PlayerRouteScreen(onBack: () -> Unit, vm: PlayerViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val res = LocalResources.current
    LaunchedEffect(Unit) {
        vm.notes.collect { n ->
            when (n) {
                PlayerNote.Saved -> snack.showSnackbar(res.getString(R.string.saved))
                PlayerNote.NameTaken -> snack.showSnackbar(res.getString(R.string.name_taken))
                // The page stays until the undo has passed, then it has nothing left to show.
                PlayerNote.Deleted -> if (snack.showSnackbar(res.getString(R.string.player_deleted), res.getString(R.string.undo), duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.restore() else onBack()
            }
        }
    }
    PlayerScreen(ui, snack, onBack, vm::save, vm::delete)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(ui: PlayerUi?, snack: SnackbarHostState, onBack: () -> Unit, onSave: (String, Double?) -> Unit, onDelete: () -> Unit) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snack) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            BoardTopBar(ui?.player?.name ?: stringResource(R.string.players), stringResource(R.string.back), onBack)
            if (ui == null) return@Column
            val p = ui.player
            val s = ui.stats
            var name by rememberSaveable(p.id) { mutableStateOf(p.name) }
            var mm by rememberSaveable(p.id) { mutableStateOf(p.bowlMm) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).widthIn(max = 640.dp)) {
                SectionTitle(stringResource(R.string.statistics))
                if (s.played == 0) {
                    Text(stringResource(R.string.stats_none), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val percent = NumberFormat.getPercentInstance()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Stat(s.played.toString(), R.string.stat_played)
                        Stat(s.won.toString(), R.string.stat_won)
                        Stat(s.drawn.toString(), R.string.stat_drawn)
                        Stat(s.lost.toString(), R.string.stat_lost)
                        Stat(s.shotsFor.toString(), R.string.stat_for)
                        Stat(s.shotsAgainst.toString(), R.string.stat_against)
                        s.endsWonShare?.let { Stat(percent.format(it), R.string.stat_ends) }
                        Stat(s.bestEnd.toString(), R.string.stat_best)
                    }
                }
                SectionTitle(stringResource(R.string.player_details))
                OutlinedTextField(
                    name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.player_name)) }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                )
                Text(stringResource(R.string.rename_note), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BowlSizePicker(mm) { mm = it }
                Spacer(Modifier.height(16.dp))
                BoardButton(stringResource(R.string.save), { onSave(name, mm) }, Modifier.fillMaxWidth(), ButtonRole.MAIN, UiR.drawable.ic_check, enabled = name.isNotBlank() && (name.trim() != p.name || mm != p.bowlMm))
                Spacer(Modifier.height(10.dp))
                BoardButton(stringResource(R.string.delete_player), onDelete, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_delete)
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: Int) = Column(Modifier.widthIn(min = 92.dp).semantics(mergeDescendants = true) {}) {
    Text(value, style = MaterialTheme.typography.displaySmall)
    Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
