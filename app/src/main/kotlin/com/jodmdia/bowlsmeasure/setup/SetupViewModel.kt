package com.jodmdia.bowlsmeasure.setup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.Player
import com.jodmdia.bowlsmeasure.core.data.PlayerRepository
import com.jodmdia.bowlsmeasure.engine.score.Discipline
import com.jodmdia.bowlsmeasure.engine.score.MatchEvent
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Scoring
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.score.Team
import com.jodmdia.bowlsmeasure.nav.NO_MATCH
import com.jodmdia.bowlsmeasure.nav.SetupRoute
import com.jodmdia.bowlsmeasure.track.CoreActions
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

data class SetupUi(val settings: MatchSettings, val players: List<Player>, val isNew: Boolean)

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val matches: MatchRepository,
    private val players: PlayerRepository,
    private val actions: CoreActions,
) : ViewModel() {

    private val id = saved.toRoute<SetupRoute>().matchId

    /** The form as text in the saved state, so that a call or a restart never costs the typing. */
    private val form = saved.getStateFlow<String?>(FORM, null)

    val ui = combine(form, players.watchAll()) { f, p -> f?.let { SetupUi(Json.decodeFromString(MatchSettings.serializer(), it), p, id == NO_MATCH) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _saved = Channel<Long>(Channel.BUFFERED)
    val done = _saved.receiveAsFlow()
    private var saving = false

    init {
        if (form.value == null) {
            viewModelScope.launch {
                val start = if (id == NO_MATCH) blank() else matches.watch(id).first()?.card?.settings ?: blank()
                if (form.value == null) put(start)
            }
        }
    }

    private fun blank() = MatchSettings(teamA = Team(colour = 0, players = listOf("")), teamB = Team(colour = 1, players = listOf("")), epochDay = LocalDate.now().toEpochDay())

    private fun put(s: MatchSettings) {
        saved[FORM] = Json.encodeToString(MatchSettings.serializer(), s)
    }

    fun change(edit: (MatchSettings) -> MatchSettings) {
        val now = form.value ?: return
        put(edit(Json.decodeFromString(MatchSettings.serializer(), now)))
    }

    fun pickDiscipline(d: Discipline) = change { s ->
        val n = if (d == Discipline.FREE) 1 else d.playersPerSide
        fun fit(t: Team) = t.copy(players = List(maxOf(n, if (d == Discipline.FREE) t.players.size else 0)) { t.players.getOrElse(it) { "" } })
        s.copy(discipline = d, bowlsPerPlayer = d.defaultBowls, scoring = usual(d), teamA = fit(s.teamA), teamB = fit(s.teamB))
    }

    /** A picked player brings along the bowl size that is saved with the name. */
    fun setPlayer(side: Side, index: Int, name: String) = change { s ->
        val t = s.team(side)
        val known = ui.value?.players?.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.bowlMm
        s.withTeam(side, t.copy(players = t.players.mapIndexed { i, old -> if (i == index) name else old }, bowlMm = if (t.players.size == 1 && known != null) known else t.bowlMm))
    }

    fun save() {
        val f = form.value ?: return
        if (saving) return
        saving = true
        val s = clean(Json.decodeFromString(MatchSettings.serializer(), f))
        viewModelScope.launch {
            players.remember((s.teamA.players + s.teamB.players).filter { it.isNotBlank() })
            if (id == NO_MATCH) {
                actions.meaningful()
                _saved.send(matches.create(s))
            } else {
                matches.apply(id, MatchEvent.SettingsChanged(s))
                _saved.send(NO_MATCH)
            }
        }
    }

    private fun clean(s: MatchSettings): MatchSettings {
        fun t(t: Team) = t.copy(name = t.name.trim(), players = t.players.map { it.trim() }.dropLastWhile { it.isEmpty() })
        return s.copy(teamA = t(s.teamA), teamB = t(s.teamB), competition = s.competition.trim(), venue = s.venue.trim(), rink = s.rink.trim())
    }

    companion object {
        private const val FORM = "form"

        /** Common club formats. All of them can be changed on the same page. */
        fun usual(d: Discipline): Scoring = when (d) {
            Discipline.SINGLES -> Scoring.ShotsUp(21)
            Discipline.PAIRS, Discipline.TRIPLES, Discipline.FOURS -> Scoring.FixedEnds(18)
            Discipline.FREE -> Scoring.Open
        }
    }
}
