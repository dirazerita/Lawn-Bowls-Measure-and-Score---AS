package com.jodmdia.bowlsmeasure.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.colour
import com.jodmdia.bowlsmeasure.core.ads.AdPlacement
import com.jodmdia.bowlsmeasure.core.ads.AdPolicy
import com.jodmdia.bowlsmeasure.core.ads.NativeAdRow
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.SavedMatch
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardIconButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.EmptyState
import com.jodmdia.bowlsmeasure.core.ui.SideMarker
import com.jodmdia.bowlsmeasure.engine.score.Outcome
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.finalScore
import com.jodmdia.bowlsmeasure.formatDay
import com.jodmdia.bowlsmeasure.formatName
import com.jodmdia.bowlsmeasure.sideName
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(private val saved: SavedStateHandle, private val matches: MatchRepository) : ViewModel() {
    val query = saved.getStateFlow("query", "")
    val list = query.flatMapLatest { matches.search(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _deleted = Channel<Long>(Channel.BUFFERED)
    val deleted = _deleted.receiveAsFlow()

    fun search(text: String) {
        saved["query"] = text.take(60)
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            matches.delete(id)
            _deleted.send(id)
        }
    }

    fun restore(id: Long) {
        viewModelScope.launch { matches.restore(id) }
    }
}

@Composable
fun HistoryRouteScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, onNewMatch: () -> Unit, vm: HistoryViewModel = hiltViewModel()) {
    val list by vm.list.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val res = LocalResources.current
    LaunchedEffect(Unit) {
        vm.deleted.collect { id ->
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar(res.getString(R.string.note_match_deleted), res.getString(R.string.undo), duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.restore(id)
        }
    }
    HistoryScreen(list, query, snack, onBack, vm::search, onOpen, vm::delete, onNewMatch)
}

@Composable
fun HistoryScreen(list: List<SavedMatch>?, query: String, snack: SnackbarHostState, onBack: () -> Unit, onSearch: (String) -> Unit, onOpen: (Long) -> Unit, onDelete: (Long) -> Unit, onNewMatch: () -> Unit) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snack) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            BoardTopBar(stringResource(R.string.past_matches), stringResource(R.string.back), onBack)
            if (list == null) return@Column
            if (list.isNotEmpty() || query.isNotEmpty()) {
                OutlinedTextField(
                    query, onSearch, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true, textStyle = MaterialTheme.typography.bodyLarge,
                    label = { Text(stringResource(R.string.search_matches)) }, leadingIcon = { Icon(painterResource(UiR.drawable.ic_search), null, Modifier.size(26.dp)) },
                    trailingIcon = if (query.isEmpty()) null else { { BoardIconButton(UiR.drawable.ic_close, stringResource(R.string.clear_search), { onSearch("") }) } },
                )
            }
            if (list.isEmpty()) {
                if (query.isEmpty()) {
                    EmptyState(stringResource(R.string.history_empty_title), stringResource(R.string.history_empty), Modifier.padding(horizontal = 20.dp)) {
                        BoardButton(stringResource(R.string.new_match), onNewMatch, Modifier.fillMaxWidth(), ButtonRole.BOARD, UiR.drawable.ic_board)
                    }
                } else {
                    EmptyState(stringResource(R.string.search_none_title), stringResource(R.string.search_none), Modifier.padding(horizontal = 20.dp))
                }
                return@Column
            }
            val state = rememberLazyListState()
            // An ad sits after every eighth row, but only one of them may be on the screen at a time.
            val firstAd by remember { derivedStateOf { state.layoutInfo.visibleItemsInfo.firstOrNull { (it.key as? String)?.startsWith("ad") == true }?.key } }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state) {
                list.forEachIndexed { i, m ->
                    item(key = m.id) { MatchRow(m, onOpen, onDelete, Modifier.animateItem()) }
                    if ((i + 1) % AdPolicy.NATIVE_EVERY == 0) {
                        item(key = "ad$i") { Box(Modifier.fillMaxWidth()) { if (firstAd == null || firstAd == "ad$i") NativeAdRow(AdPlacement.HISTORY_NATIVE) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchRow(m: SavedMatch, onOpen: (Long) -> Unit, onDelete: (Long) -> Unit, modifier: Modifier) {
    val res = LocalResources.current
    val s = m.card.settings
    val won = (m.card.outcome as? Outcome.Won)?.side
    Column(modifier.clickable(role = Role.Button) { onOpen(m.id) }) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    listOf(formatDay(s.epochDay), s.competition.ifBlank { res.formatName(s) }, if (m.card.isOver) "" else res.getString(R.string.in_play)).filter { it.isNotBlank() }.joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                for (side in Side.entries) {
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SideMarker(s.colour(side), side == Side.A, size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(res.sideName(s, side), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (won == side) Icon(painterResource(UiR.drawable.ic_check), stringResource(R.string.winner), Modifier.size(22.dp))
                        Text(m.card.finalScore(side), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
            BoardIconButton(UiR.drawable.ic_delete, stringResource(R.string.delete_match), { onDelete(m.id) }, Modifier.padding(start = 8.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
