package com.jodmdia.bowlsmeasure.measure

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.PhotoStore
import com.jodmdia.bowlsmeasure.core.data.SavedMatch
import com.jodmdia.bowlsmeasure.core.data.SettingsRepository
import com.jodmdia.bowlsmeasure.core.data.WorkDispatcher
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import com.jodmdia.bowlsmeasure.engine.measure.BowlMark
import com.jodmdia.bowlsmeasure.engine.measure.BowlSpec
import com.jodmdia.bowlsmeasure.engine.measure.HeadMeasurer
import com.jodmdia.bowlsmeasure.engine.measure.HeadResult
import com.jodmdia.bowlsmeasure.engine.measure.HeadScene
import com.jodmdia.bowlsmeasure.engine.score.EndEntry
import com.jodmdia.bowlsmeasure.engine.score.MatchEngine
import com.jodmdia.bowlsmeasure.engine.score.MatchEvent
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.score.Team
import com.jodmdia.bowlsmeasure.engine.vision.BallMark
import com.jodmdia.bowlsmeasure.engine.vision.MarkAssistant
import com.jodmdia.bowlsmeasure.nav.MeasureRoute
import com.jodmdia.bowlsmeasure.nav.NO_MATCH
import com.jodmdia.bowlsmeasure.track.CoreActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the user has marked so far. It is small, so it survives process death in the saved state. */
@Serializable
data class HeadDraft(
    val jack: BallMark? = null,
    val bowls: List<BowlMark> = emptyList(),
    /** [JACK] or a bowl id. */
    val selected: Int? = null,
    val nextId: Int = 1,
    /** The user has looked at the circles and said that they are right. */
    val confirmed: Boolean = false,
    /** The circles came from auto-detect and nobody has looked at them yet. */
    val suggested: Boolean = false,
    val searched: Boolean = false,
) {
    fun mark(id: Int): BallMark? = if (id == JACK) jack else bowls.firstOrNull { it.id == id }?.mark

    fun withMark(id: Int, m: BallMark) =
        if (id == JACK) copy(jack = m) else copy(bowls = bowls.map { if (it.id == id) it.copy(mark = m) else it })

    companion object {
        const val JACK = 0
    }
}

sealed interface MeasureUi {
    data object Loading : MeasureUi

    /** Android removed the photo, or it cannot be read. */
    data object PhotoGone : MeasureUi

    data class Ready(
        val photo: LoadedPhoto,
        val draft: HeadDraft,
        /** Null until the circles are confirmed. */
        val result: HeadResult?,
        val settings: AppSettings,
        /** Names and colours of the sides: from the match, or plain ones. */
        val sides: MatchSettings,
        /** The running match that can take the shots. */
        val matchId: Long?,
        val matchOpen: Boolean,
    ) : MeasureUi
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MeasureViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val loader: PhotoLoader,
    private val photos: PhotoStore,
    private val matches: MatchRepository,
    private val settings: SettingsRepository,
    private val actions: CoreActions,
    @WorkDispatcher private val work: CoroutineDispatcher,
) : ViewModel() {

    private val route = saved.toRoute<MeasureRoute>()
    private val draft = MutableStateFlow(saved.get<String>(DRAFT)?.let { Json.decodeFromString(HeadDraft.serializer(), it) } ?: HeadDraft())
    private val photo = MutableStateFlow<Result<LoadedPhoto?>?>(null)
    private var assistant: MarkAssistant? = null
    private val measurer = HeadMeasurer()
    private val adding = Mutex()

    private val _toMatch = Channel<Long>(Channel.BUFFERED)
    val toMatch: Flow<Long> = _toMatch.receiveAsFlow()

    private val match: Flow<SavedMatch?> = if (route.matchId == NO_MATCH) matches.running() else matches.watch(route.matchId)

    val ui = combine(photo, draft, settings.settings, match) { p, d, s, m -> Inputs(p, d, s, m) }
        .mapLatest(::build)
        .flowOn(work)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasureUi.Loading)

    private class Inputs(val photo: Result<LoadedPhoto?>?, val draft: HeadDraft, val settings: AppSettings, val match: SavedMatch?)

    init {
        viewModelScope.launch {
            val p = loader.load(route.photoId)
            photo.value = Result.success(p)
            if (p == null) return@launch
            val a = withContext(work) { MarkAssistant(p.planes, p.camera) }
            assistant = a
            val s = settings.settings.first()
            if (s.autoDetect && !draft.value.searched) {
                val found = withContext(work) { a.detect(s.jackSpec) }
                edit { d ->
                    // The user may have started to tap already. Their marks win.
                    if (d.jack != null || d.bowls.isNotEmpty()) {
                        d.copy(searched = true)
                    } else {
                        d.copy(
                            jack = found.jack?.mark,
                            bowls = found.bowls.mapIndexed { i, b -> BowlMark(i + 1, b.mark) },
                            nextId = found.bowls.size + 1,
                            suggested = found.jack != null || found.bowls.isNotEmpty(),
                            searched = true,
                        )
                    }
                }
            } else {
                edit { it.copy(searched = true) }
            }
        }
    }

    private fun build(i: Inputs): MeasureUi {
        val loaded = i.photo ?: return MeasureUi.Loading
        val p = loaded.getOrNull() ?: return MeasureUi.PhotoGone
        val sides = i.match?.card?.settings ?: MatchSettings(teamA = Team(colour = 0), teamB = Team(colour = 1))
        val jack = i.draft.jack
        val result = if (i.draft.confirmed && jack != null && i.draft.bowls.isNotEmpty()) {
            measurer.measure(
                HeadScene(
                    camera = p.camera,
                    intrinsicsSource = p.info.source,
                    gravity = Vec3(p.info.gravityX, p.info.gravityY, p.info.gravityZ),
                    jack = jack,
                    jackSpec = i.settings.jackSpec,
                    bowls = i.draft.bowls,
                    bowlSpec = Side.entries.associateWith { s -> sides.team(s).bowlMm?.let { BowlSpec.Diameter(it) } ?: BowlSpec.FromPhoto },
                ),
            )
        } else {
            null
        }
        return MeasureUi.Ready(p, i.draft, result, i.settings, sides, i.match?.id, i.match?.card?.isOver == false)
    }

    private fun edit(change: (HeadDraft) -> HeadDraft) {
        draft.update(change)
        saved[DRAFT] = Json.encodeToString(HeadDraft.serializer(), draft.value)
    }

    /** A tap on an empty place: first the jack, then bowls. */
    fun addAt(u: Double, v: Double) {
        val a = assistant ?: return
        viewModelScope.launch {
            // One tap after the other. A quick second tap must see the jack that the first one set.
            adding.withLock {
                val spec = settings.settings.first().jackSpec
                val d = draft.value
                if (d.jack == null) {
                    val m = withContext(work) { a.jackAt(u, v, spec) }
                    edit { it.copy(jack = m, selected = HeadDraft.JACK) }
                } else {
                    val m = withContext(work) { a.bowlAt(u, v, d.jack, spec) }
                    edit { it.copy(bowls = it.bowls + BowlMark(it.nextId, m), selected = it.nextId, nextId = it.nextId + 1) }
                }
            }
        }
    }

    fun select(id: Int?) = edit { it.copy(selected = id) }

    /** Moves or resizes the chosen circle by hand. It then counts as hand-placed until it is snapped. */
    fun adjust(du: Double = 0.0, dv: Double = 0.0, grow: Double = 1.0) = edit { d ->
        val id = d.selected ?: return@edit d
        val m = d.mark(id) ?: return@edit d
        val p = (photo.value?.getOrNull() ?: return@edit d).camera
        d.withMark(
            id,
            BallMark.manual(
                (m.u + du).coerceIn(0.0, p.width - 1.0),
                (m.v + dv).coerceIn(0.0, p.height - 1.0),
                (m.radius * grow).coerceIn(5.0, p.width / 2.0),
            ),
        )
    }

    /** Pulls the chosen circle onto the edge nearby. Leaves it alone when there is no clear edge. */
    fun snapSelected() {
        val a = assistant ?: return
        val id = draft.value.selected ?: return
        val m = draft.value.mark(id) ?: return
        viewModelScope.launch {
            val better = withContext(work) { a.snap(m, id == HeadDraft.JACK) } ?: return@launch
            edit { d -> if (d.mark(id) == m) d.withMark(id, better) else d }
        }
    }

    fun removeSelected() = edit { d ->
        when (val id = d.selected) {
            null -> d
            HeadDraft.JACK -> d.copy(jack = null, selected = null, confirmed = false)
            else -> d.copy(bowls = d.bowls.filter { it.id != id }, selected = null).let { if (it.bowls.isEmpty()) it.copy(confirmed = false) else it }
        }
    }

    fun clearAll() = edit { HeadDraft(searched = true, nextId = it.nextId) }

    fun confirm() {
        val first = !draft.value.confirmed
        edit { it.copy(confirmed = true, suggested = false, selected = null) }
        if (first && saved.get<Boolean>(COUNTED) != true) {
            saved[COUNTED] = true
            actions.headMeasured()
        }
    }

    fun assign(id: Int, side: Side?) = edit { d -> d.copy(bowls = d.bowls.map { if (it.id == id) it.copy(side = side) else it }) }

    /** Writes the shots as the next end of the running match. */
    fun sendShots() {
        val r = ui.value as? MeasureUi.Ready ?: return
        val shots = r.result?.shots ?: return
        val id = r.matchId ?: return
        if (!r.matchOpen || !shots.certain || shots.shots == 0) return
        viewModelScope.launch {
            matches.change(id) { log ->
                val max = MatchEngine.score(log).settings.maxShotsPerEnd
                MatchEngine.append(log, MatchEvent.EndAdded(EndEntry.scored(MatchEngine.nextEndId(log), shots.side, shots.shots.coerceAtMost(max))))
            }
            actions.meaningful()
            _toMatch.send(id)
        }
    }

    /** The result closes, so the photo goes. */
    override fun onCleared() = photos.delete(route.photoId)

    private companion object {
        const val DRAFT = "draft"
        const val COUNTED = "counted"
    }
}
