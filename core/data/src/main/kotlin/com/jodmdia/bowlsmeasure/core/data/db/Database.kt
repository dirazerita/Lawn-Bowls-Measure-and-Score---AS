package com.jodmdia.bowlsmeasure.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One match. [log] is the truth. The other columns only make lists and search fast. */
@Entity(tableName = "matches", indices = [Index("playedOn"), Index("deletedAt")])
data class MatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val log: String,
    val playedOn: Long,
    val isOver: Boolean,
    /** Lower case names, competition, venue and rink. */
    val searchText: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Set when the user deleted the match. It is removed for good at a later start of the app. */
    val deletedAt: Long? = null,
)

@Entity(tableName = "players", indices = [Index("name", unique = true)])
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val bowlMm: Double? = null,
    val deletedAt: Long? = null,
)

@Dao
interface MatchDao {
    @Insert
    suspend fun insert(match: MatchEntity): Long

    @Update
    suspend fun update(match: MatchEntity)

    @Query("SELECT * FROM matches WHERE id = :id")
    fun watch(id: Long): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE id = :id")
    suspend fun get(id: Long): MatchEntity?

    @Query("SELECT * FROM matches WHERE deletedAt IS NULL AND searchText LIKE '%' || :text || '%' ESCAPE '\\' ORDER BY playedOn DESC, id DESC")
    fun search(text: String): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE deletedAt IS NULL AND isOver = 0 ORDER BY updatedAt DESC LIMIT 1")
    fun running(): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE deletedAt IS NULL AND isOver = 1")
    fun finished(): Flow<List<MatchEntity>>

    @Query("UPDATE matches SET deletedAt = :at WHERE id = :id")
    suspend fun setDeleted(id: Long, at: Long?)

    @Query("DELETE FROM matches WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purge(before: Long)
}

@Dao
interface PlayerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(player: PlayerEntity): Long

    @Update(onConflict = OnConflictStrategy.IGNORE)
    suspend fun update(player: PlayerEntity): Int

    @Query("SELECT * FROM players WHERE deletedAt IS NULL ORDER BY name")
    fun watchAll(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE id = :id")
    fun watch(id: Long): Flow<PlayerEntity?>

    @Query("SELECT * FROM players WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun byName(name: String): PlayerEntity?

    @Query("UPDATE players SET deletedAt = :at WHERE id = :id")
    suspend fun setDeleted(id: Long, at: Long?)

    @Query("DELETE FROM players WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purge(before: Long)
}

@Database(entities = [MatchEntity::class, PlayerEntity::class], version = 1, exportSchema = true)
abstract class BowlsDatabase : RoomDatabase() {
    abstract fun matches(): MatchDao
    abstract fun players(): PlayerDao
}
