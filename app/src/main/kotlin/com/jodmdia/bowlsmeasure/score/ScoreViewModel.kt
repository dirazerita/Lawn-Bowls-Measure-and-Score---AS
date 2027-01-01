package com.jodmdia.bowlsmeasure.score

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.SavedMatch
import com.jodmdia.bowlsmeasure.core.data.SettingsRepository
import com.jodmdia.bowlsmeasure.engine.score.EndEntry
import com.jodmdia.bowlsmeasure.engine.score.MatchEngine
import com.jodmdia.bowlsmeasure.engine.score.MatchEvent
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.nav.ScoreRoute
import com.jodmdia.bowlsmeasure.track.CoreActions
import com.jodmdia.bowlsmeasure.track.ReviewPrompter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ScoreUi {
    data object Loading : ScoreUi

    /** The match was deleted. */
    data object Gone : ScoreUi
    data class Ready(val match: SavedMatch, val settings: AppSettings) : ScoreUi
}

/** Something that the screen tells in a snackbar, with undo where that makes sense. */
enum class ScoreNote { END_ADDED, END_CHANGED, END_DELETED, MATCH_DELETED, NOT_SAVED }

@HiltViewModel
class ScoreViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val matches: MatchRepository,
    private val settings: SettingsRepository,
    private val actions: CoreActions,
    private val reviews: ReviewPrompter,
) : ViewModel() {

    private val id = saved.toRoute<ScoreRoute>().matchId

    val ui = combine(matches.watch(id), settings.settings) { m, s -> if (m == null) ScoreUi.Gone else ScoreUi.Ready(m, s) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScoreUi.Loading)

    private var openedFinished = false

    init {
        viewModelScope.launch { openedFinished = matches.watch(id).first()?.card?.isOver == true }
    }

    private val _notes = Channel<ScoreNote>(Channel.BUFFERED)
    val notes = _notes.receiveAsFlow()

    /** Ends that are new get their id here, inside the same write that stores them. */
    fun saveEnd(end: EndEntry) = edit(if (end.id == NEW_END) ScoreNote.END_ADDED else ScoreNote.END_CHANGED) {
        if (end.id == NEW_END) {
            actions.meaningful()
            matches.change(id) { log -> MatchEngine.append(log, MatchEvent.EndAdded(end.copy(id = MatchEngine.nextEndId(log)))) }
        } else {
            matches.apply(id, MatchEvent.EndChanged(end))
        }
    }

    fun deleteEnd(endId: Long) = edit(ScoreNote.END_DELETED) { matches.apply(id, MatchEvent.EndDeleted(endId)) }

    fun giveMat(side: Side) = edit(null) { matches.apply(id, MatchEvent.MatGiven(side)) }

    fun undo() = edit(null) { matches.undo(id) }

    fun redo() = edit(null) { matches.redo(id) }

    fun finish() = edit(null) { matches.apply(id, MatchEvent.Finished) }

    fun reopen() = edit(null) { matches.apply(id, MatchEvent.Reopened) }

    fun deleteMatch() = edit(ScoreNote.MATCH_DELETED) { matches.delete(id) }

    fun restoreMatch() = edit(null) { matches.restore(id) }

    fun setOutdoor(on: Boolean) {
        viewModelScope.launch { settings.update { it.copy(outdoor = on) } }
    }

    /**
     * The user closes a finished card. This is the completed core task, and it counts once.
     *
     * @return false for a card that was already finished when it was opened, for example from past matches
     */
    fun complete(): Boolean {
        if (openedFinished) return false
        openedFinished = true
        actions.matchCompleted()
        return true
    }

    private fun edit(note: ScoreNote?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (note != null) _notes.send(note)
            } catch (_: MatchEngine.InvalidEnd) {
                // For example a second tap that arrives after the winning end.
                reviews.onAdOrError()
                _notes.send(ScoreNote.NOT_SAVED)
            }
        }
    }

    companion object {
        const val NEW_END = 0L
    }
}
