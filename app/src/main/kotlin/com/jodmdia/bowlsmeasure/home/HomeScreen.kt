package com.jodmdia.bowlsmeasure.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.colour
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.PhotoStore
import com.jodmdia.bowlsmeasure.core.data.SavedMatch
import com.jodmdia.bowlsmeasure.core.ui.BowlsTheme
import com.jodmdia.bowlsmeasure.core.ui.LinkRow
import com.jodmdia.bowlsmeasure.core.ui.NumberPlate
import com.jodmdia.bowlsmeasure.core.ui.SideMarker
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.sideName
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@HiltViewModel
class HomeViewModel @Inject constructor(matches: MatchRepository, private val photos: PhotoStore) : ViewModel() {
    val running = matches.running().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** No measurement can be open while Home is in front. This also clears a photo that a crash left behind. */
    fun clearPhotos() = photos.deleteAll()
}

@Composable
fun HomeRouteScreen(
    onMeasure: () -> Unit, onNewMatch: () -> Unit, onOpenMatch: (Long) -> Unit, onHistory: () -> Unit, onPlayers: () -> Unit, onGuide: () -> Unit, onSettings: () -> Unit,
    vm: HomeViewModel = hiltViewModel(),
) {
    val running by vm.running.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.clearPhotos()
        onPauseOrDispose { }
    }
    HomeScreen(running, onMeasure, onNewMatch, onOpenMatch, onHistory, onPlayers, onGuide, onSettings)
}

@Composable
fun HomeScreen(
    running: SavedMatch?, onMeasure: () -> Unit, onNewMatch: () -> Unit, onOpenMatch: (Long) -> Unit, onHistory: () -> Unit, onPlayers: () -> Unit, onGuide: () -> Unit, onSettings: () -> Unit,
) {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp)) {
                    Masthead()
                    Spacer(Modifier.height(20.dp))
                    MainKeys(onMeasure, onNewMatch)
                }
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp)) {
                    Running(running, onOpenMatch)
                    Links(onHistory, onPlayers, onGuide, onSettings)
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(sides)) {
                Masthead(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(horizontal = 16.dp).padding(top = 8.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(16.dp))
                    MainKeys(onMeasure, onNewMatch)
                    Running(running, onOpenMatch)
                    Links(onHistory, onPlayers, onGuide, onSettings)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

/** The name on club green, with a bowl that curls in to the jack: the one line every bowler knows. */
@Composable
private fun Masthead(modifier: Modifier = Modifier) {
    val c = BowlsTheme.board
    Box(modifier.fillMaxWidth().background(c.board, MaterialTheme.shapes.large)) {
        Canvas(Modifier.matchParentSize()) {
            if (c.isOutdoor) return@Canvas
            val w = size.width
            val h = size.height
            val jack = Offset(w - 46.dp.toPx(), 48.dp.toPx())
            val bowl = Offset(w - 86.dp.toPx(), 72.dp.toPx())
            // The line that a bowl draws on the green. It stays in the right third, clear of the words.
            val path = Path().apply {
                moveTo(w - 34.dp.toPx(), h)
                cubicTo(w - 20.dp.toPx(), h * 0.72f, w - 56.dp.toPx(), 92.dp.toPx(), bowl.x, bowl.y)
            }
            drawPath(path, c.boardLine, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            val rb = 19.dp.toPx()
            val rj = 9.dp.toPx()
            val d = (jack - bowl) / (jack - bowl).getDistance()
            drawLine(c.signal, bowl + d * rb, jack - d * rj, 4.dp.toPx())
            drawCircle(c.plate, rb, bowl)
            drawCircle(c.board, rb * 0.58f, bowl, style = Stroke(2.5.dp.toPx()))
            drawCircle(c.board, rb * 0.16f, bowl)
            drawCircle(androidx.compose.ui.graphics.Color.White, rj, jack)
        }
        Column(Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
            Text(stringResource(R.string.app_name), Modifier.fillMaxWidth(0.62f).semantics { heading() }, color = c.onBoard, style = MaterialTheme.typography.displayMedium)
            Text(stringResource(R.string.home_line), Modifier.fillMaxWidth(0.7f).padding(top = 6.dp), color = c.onBoardQuiet, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MainKeys(onMeasure: () -> Unit, onNewMatch: () -> Unit) {
    val c = BowlsTheme.board
    BigKey(stringResource(R.string.measure), stringResource(R.string.measure_line), UiR.drawable.ic_measure, c.signal, c.onSignal, onMeasure)
    Spacer(Modifier.height(12.dp))
    BigKey(stringResource(R.string.new_match), stringResource(R.string.new_match_line), UiR.drawable.ic_board, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, onNewMatch)
}

@Composable
private fun BigKey(title: String, detail: String, icon: Int, fill: androidx.compose.ui.graphics.Color, ink: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick, Modifier.fillMaxWidth().semantics { role = Role.Button }, shape = MaterialTheme.shapes.large, color = fill, contentColor = ink,
        border = if (BowlsTheme.board.isOutdoor) androidx.compose.foundation.BorderStroke(4.dp, androidx.compose.ui.graphics.Color.Black) else null,
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(44.dp))
            Spacer(Modifier.width(18.dp))
            Column {
                Text(title, style = MaterialTheme.typography.displaySmall)
                Text(detail, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Running(m: SavedMatch?, onOpen: (Long) -> Unit) {
    if (m == null) return
    val c = BowlsTheme.board
    val res = LocalResources.current
    val label = stringResource(R.string.continue_match)
    Spacer(Modifier.height(24.dp))
    Text(stringResource(R.string.running_match), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    Column(
        Modifier.fillMaxWidth().background(c.board, MaterialTheme.shapes.large)
            .then(if (c.isOutdoor) Modifier.border(4.dp, c.onBoard, MaterialTheme.shapes.large) else Modifier)
            .clickable(onClickLabel = label, role = Role.Button) { onOpen(m.id) }.padding(14.dp),
    ) {
        for (s in Side.entries) {
            val name = res.sideName(m.card.settings, s)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                SideMarker(m.card.settings.colour(s), s == Side.A, size = 24.dp)
                Spacer(Modifier.width(12.dp))
                Text(name, Modifier.weight(1f), color = c.onBoard, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                NumberPlate(m.card.boardShots(s), Modifier.size(78.dp, 64.dp), pluralStringResource(R.plurals.shots, m.card.boardShots(s), m.card.boardShots(s)))
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.now_end, m.card.nextEndNumber), Modifier.weight(1f), color = c.onBoardQuiet, style = MaterialTheme.typography.bodyLarge)
            Text(label, color = if (c.isOutdoor) c.onBoard else c.signal, style = MaterialTheme.typography.labelLarge)
            Icon(painterResource(UiR.drawable.ic_forward), null, Modifier.size(22.dp), tint = if (c.isOutdoor) c.onBoard else c.signal)
        }
    }
}

@Composable
private fun Links(onHistory: () -> Unit, onPlayers: () -> Unit, onGuide: () -> Unit, onSettings: () -> Unit) {
    Spacer(Modifier.height(14.dp))
    LinkRow(stringResource(R.string.past_matches), onHistory, icon = UiR.drawable.ic_history)
    LinkRow(stringResource(R.string.players), onPlayers, icon = UiR.drawable.ic_players)
    LinkRow(stringResource(R.string.guide), onGuide, icon = UiR.drawable.ic_guide)
    LinkRow(stringResource(R.string.settings), onSettings, icon = UiR.drawable.ic_settings)
}
