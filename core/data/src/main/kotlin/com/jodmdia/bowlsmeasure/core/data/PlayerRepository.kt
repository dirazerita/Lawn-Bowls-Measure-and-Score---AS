package com.jodmdia.bowlsmeasure.core.data

import com.jodmdia.bowlsmeasure.core.data.db.PlayerDao
import com.jodmdia.bowlsmeasure.core.data.db.PlayerEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Player(val id: Long, val name: String, val bowlMm: Double?)

@Singleton
class PlayerRepository @Inject constructor(private val dao: PlayerDao, private val clock: Clock) {

    fun watchAll(): Flow<List<Player>> = dao.watchAll().map { l -> l.map { it.toPlayer() } }

    fun watch(id: Long): Flow<Player?> = dao.watch(id).map { it?.takeIf { p -> p.deletedAt == null }?.toPlayer() }

    /**
     * Adds a player, or brings back a deleted one of the same name.
     * @return false when that name is already on the list
     */
    suspend fun add(name: String, bowlMm: Double? = null): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        val old = dao.byName(clean)
        if (old != null) {
            if (old.deletedAt == null) return false
            dao.update(old.copy(name = clean, bowlMm = bowlMm ?: old.bowlMm, deletedAt = null))
            return true
        }
        return dao.insert(PlayerEntity(name = clean, bowlMm = bowlMm)) > 0
    }

    /** @return false when another player already has that name */
    suspend fun edit(id: Long, name: String, bowlMm: Double?): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        val other = dao.byName(clean)
        if (other != null && other.id != id) {
            if (other.deletedAt == null) return false
            // A deleted player still holds the name. Nobody can see that entry, so it goes now.
            dao.update(other.copy(name = "$clean\u0000${other.id}"))
        }
        return dao.update(PlayerEntity(id, clean, bowlMm)) > 0
    }

    suspend fun delete(id: Long) = dao.setDeleted(id, clock.now())

    suspend fun restore(id: Long) = dao.setDeleted(id, null)

    suspend fun purgeDeleted() = dao.purge(clock.now() - MatchRepository.DAY_MS)

    /** Names from a new match join the list, so that they can be picked next time. */
    suspend fun remember(names: List<String>) = names.forEach { add(it) }

    private fun PlayerEntity.toPlayer() = Player(id, name, bowlMm)
}
