package com.jodmdia.bowlsmeasure.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.jodmdia.bowlsmeasure.core.data.db.BowlsDatabase
import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsSource
import com.jodmdia.bowlsmeasure.engine.measure.LengthUnit
import com.jodmdia.bowlsmeasure.engine.score.EndEntry
import com.jodmdia.bowlsmeasure.engine.score.MatchEvent
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Scoring
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.score.Team
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: BowlsDatabase
    private var now = 1_000_000_000L
    private lateinit var matches: MatchRepository
    private lateinit var players: PlayerRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, BowlsDatabase::class.java).allowMainThreadQueries().build()
        matches = MatchRepository(db.matches(), { now }, Dispatchers.Unconfined)
        players = PlayerRepository(db.players()) { now }
    }

    @After
    fun tearDown() = db.close()

    private val settings = MatchSettings(
        scoring = Scoring.ShotsUp(5), teamA = Team("Ann", listOf("Ann")), teamB = Team("Ben", listOf("Ben")),
        competition = "50% Cup", epochDay = 20_000,
    )

    private fun end(id: Long, side: Side, shots: Int) = MatchEvent.EndAdded(EndEntry.scored(id, side, shots))

    @Test
    fun `a match is stored, scored and comes back`() = runTest {
        val id = matches.create(settings)
        matches.apply(id, end(1, Side.A, 3))
        matches.apply(id, end(2, Side.B, 1))
        val saved = matches.watch(id).first()!!
        assertEquals(3, saved.card.shotsA)
        assertEquals(1, saved.card.shotsB)
        assertEquals(id, matches.running().first()!!.id)
        matches.apply(id, end(3, Side.A, 2))
        assertNull("a finished match is no longer running", matches.running().first())
        assertEquals(1, matches.finishedCards().first().size)
        matches.undo(id)
        assertNotNull(matches.running().first())
        matches.redo(id)
        assertTrue(matches.watch(id).first()!!.card.isOver)
    }

    @Test
    fun `deleted matches leave every list, come back with undo and are purged after a day`() = runTest {
        val id = matches.create(settings)
        matches.delete(id)
        assertEquals(0, matches.search("").first().size)
        assertNull(matches.running().first())
        assertNull(matches.watch(id).first())
        matches.restore(id)
        assertEquals(1, matches.search("").first().size)
        matches.delete(id)
        now += MatchRepository.DAY_MS / 2
        matches.purgeDeleted()
        matches.restore(id)
        assertEquals(1, matches.search("").first().size)
        matches.delete(id)
        now += MatchRepository.DAY_MS + 1
        matches.purgeDeleted()
        matches.restore(id)
        assertEquals(0, matches.search("").first().size)
    }

    @Test
    fun `search finds names, competition and special characters`() = runTest {
        matches.create(settings)
        matches.create(settings.copy(teamA = Team("Carol"), competition = "League"))
        assertEquals(1, matches.search("CAROL").first().size)
        assertEquals(2, matches.search("ben").first().size)
        assertEquals(1, matches.search("50%").first().size)
        assertEquals(0, matches.search("x_").first().size)
    }

    @Test
    fun `a new name is found after an edit`() = runTest {
        val id = matches.create(settings)
        matches.apply(id, MatchEvent.SettingsChanged(settings.copy(teamB = Team("Zoe"))))
        assertEquals(1, matches.search("zoe").first().size)
        assertEquals(0, matches.search("ben").first().size)
    }

    @Test
    fun `players are unique without regard to case and can be restored`() = runTest {
        assertTrue(players.add("Ann", 121.0))
        assertFalse(players.add("ann"))
        assertFalse(players.add("  "))
        val ann = players.watchAll().first().single()
        players.delete(ann.id)
        assertEquals(0, players.watchAll().first().size)
        assertTrue("adding a deleted name brings it back", players.add("Ann"))
        assertEquals(121.0, players.watchAll().first().single().bowlMm!!, 0.0)
    }

    @Test
    fun `a player can take the name of a deleted one but not of a present one`() = runTest {
        players.add("Ann")
        players.add("Ben")
        val (ann, ben) = players.watchAll().first()
        assertFalse(players.edit(ben.id, "ANN", null))
        players.delete(ann.id)
        assertTrue(players.edit(ben.id, "Ann", 118.0))
        assertEquals(listOf("Ann"), players.watchAll().first().map { it.name })
    }

    @Test
    fun `settings and counters survive`() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(context.cacheDir, "t.preferences_pb") }
        val s = SettingsRepository(store)
        s.settings.test {
            assertEquals(LengthUnit.MILLIMETRES, awaitItem().unit)
            s.update { it.copy(unit = LengthUnit.INCHES, outdoor = true, clubName = "Riverside") }
            val changed = awaitItem()
            assertEquals(LengthUnit.INCHES, changed.unit)
            assertTrue(changed.outdoor)
            assertEquals("Riverside", changed.clubName)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, s.updateCounters { it.copy(coreActions = it.coreActions + 1) }.coreActions)
        assertEquals(2, s.updateCounters { it.copy(coreActions = it.coreActions + 1) }.coreActions)
    }

    @Test
    fun `photos stay in the private cache, one at a time, and go when told`() = runTest {
        val photos = PhotoStore(context, Dispatchers.Unconfined)
        val info = PhotoInfo(CameraIntrinsics(1.0, 1.0, 1.0, 1.0, 2, 2), IntrinsicsSource.PHYSICAL, 0.0, 0.0, 1.0, 90)
        val (first, file) = photos.newPhoto()
        file.writeBytes(byteArrayOf(1))
        photos.saveInfo(first, info)
        assertEquals(info, photos.info(first))
        assertTrue(file.path.startsWith(context.cacheDir.path))
        val (second, next) = photos.newPhoto()
        assertFalse("the old photo is gone", file.exists())
        assertNull(photos.info(first))
        next.writeBytes(byteArrayOf(1))
        photos.saveInfo(second, info)
        photos.delete(second)
        assertEquals(0, File(context.cacheDir, "measure").listFiles()!!.size)
    }
}
