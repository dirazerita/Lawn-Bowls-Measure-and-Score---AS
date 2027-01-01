package com.jodmdia.bowlsmeasure.core.data

import com.jodmdia.bowlsmeasure.core.data.db.MatchDao
import com.jodmdia.bowlsmeasure.core.data.db.MatchEntity
import com.jodmdia.bowlsmeasure.engine.score.MatchEngine
import com.jodmdia.bowlsmeasure.engine.score.MatchEvent
import com.jodmdia.bowlsmeasure.engine.score.MatchLog
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Scorecard
import com.jodmdia.bowlsmeasure.engine.score.Side
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

data class SavedMatch(val id: Long, val log: MatchLog, val card: Scorecard)

@Singleton
class MatchRepository @Inject constructor(
    private val dao: MatchDao,
    private val clock: Clock,
    @WorkDispatcher private val work: CoroutineDispatcher,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Two quick taps must not both build on the same old card. */
    private val writing = Mutex()

    fun watch(id: Long): Flow<SavedMatch?> =
        dao.watch(id).distinctUntilChanged().map { it?.takeIf { m -> m.deletedAt == null }?.toSaved() }.flowOn(work)

    fun running(): Flow<SavedMatch?> = dao.running().distinctUntilChanged().map { it?.toSaved() }.flowOn(work)

    fun search(text: String): Flow<List<SavedMatch>> =
        dao.search(escape(text.trim().lowercase())).distinctUntilChanged().map { l -> l.mapNotNull { it.toSaved() } }.flowOn(work)

    fun finishedCards(): Flow<List<Scorecard>> =
        dao.finished().distinctUntilChanged().map { l -> l.mapNotNull { it.toSaved()?.card } }.flowOn(work)

    suspend fun create(settings: MatchSettings): Long = withContext(work) {
        val now = clock.now()
        dao.insert(entity(0, MatchEngine.start(settings), now, now))
    }

    suspend fun apply(id: Long, event: MatchEvent): SavedMatch? = change(id) { MatchEngine.append(it, event) }

    suspend fun undo(id: Long): SavedMatch? = change(id, MatchEngine::undo)

    suspend fun redo(id: Long): SavedMatch? = change(id, MatchEngine::redo)

    suspend fun change(id: Long, edit: (MatchLog) -> MatchLog): SavedMatch? = withContext(work) {
        writing.withLock {
            val old = dao.get(id) ?: return@withLock null
            val log = edit(old.toSaved()?.log ?: return@withLock null)
            val new = entity(id, log, old.createdAt, clock.now()).copy(deletedAt = old.deletedAt)
            dao.update(new)
            new.toSaved()
        }
    }

    suspend fun delete(id: Long) = dao.setDeleted(id, clock.now())

    suspend fun restore(id: Long) = dao.setDeleted(id, null)

    /** Removes matches that were deleted more than a day ago, when nobody can still press undo. */
    suspend fun purgeDeleted() = dao.purge(clock.now() - DAY_MS)

    private fun entity(id: Long, log: MatchLog, created: Long, updated: Long): MatchEntity {
        val card = MatchEngine.score(log)
        val s = card.settings
        val words = Side.entries.flatMap { listOf(s.team(it).name) + s.team(it).players } + listOf(s.competition, s.venue, s.rink)
        return MatchEntity(
            id = id,
            log = json.encodeToString(MatchLog.serializer(), log),
            playedOn = s.epochDay,
            isOver = card.isOver,
            searchText = words.filter { it.isNotBlank() }.joinToString("\n").lowercase(),
            createdAt = created,
            updatedAt = updated,
        )
    }

    /** A row that cannot be read is skipped, so one damaged match never hides the others. */
    private fun MatchEntity.toSaved(): SavedMatch? = try {
        val l = json.decodeFromString(MatchLog.serializer(), log)
        SavedMatch(id, l, MatchEngine.score(l))
    } catch (_: SerializationException) {
        null
    }

    private fun escape(s: String) = s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
