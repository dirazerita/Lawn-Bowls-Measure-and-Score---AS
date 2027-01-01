package com.jodmdia.bowlsmeasure

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jodmdia.bowlsmeasure.core.ads.NoOpAdsManager
import com.jodmdia.bowlsmeasure.core.data.MatchRepository
import com.jodmdia.bowlsmeasure.core.data.PhotoInfo
import com.jodmdia.bowlsmeasure.core.data.PhotoStore
import com.jodmdia.bowlsmeasure.core.data.SettingsRepository
import com.jodmdia.bowlsmeasure.core.data.db.BowlsDatabase
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsSource
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.synthetic.RandomScenes
import com.jodmdia.bowlsmeasure.engine.synthetic.SceneRenderer
import com.jodmdia.bowlsmeasure.engine.synthetic.TrueBall
import com.jodmdia.bowlsmeasure.engine.synthetic.TrueScene
import com.jodmdia.bowlsmeasure.measure.MeasureUi
import com.jodmdia.bowlsmeasure.measure.MeasureViewModel
import com.jodmdia.bowlsmeasure.measure.PhotoLoader
import com.jodmdia.bowlsmeasure.track.CoreActions
import com.jodmdia.bowlsmeasure.track.NoTracker
import com.jodmdia.bowlsmeasure.track.ReviewPrompter
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * The whole measuring path of the app on rendered heads whose truth is known: JPEG file, turned pixels,
 * auto-detect, confirm, result, shots to the card, and the photo gone afterwards.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MeasureFlowTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var db: BowlsDatabase
    private lateinit var matches: MatchRepository
    private lateinit var settings: SettingsRepository
    private lateinit var photos: PhotoStore
    private lateinit var actions: CoreActions

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(context, BowlsDatabase::class.java).allowMainThreadQueries().build()
        matches = MatchRepository(db.matches(), { 1_000L }, Dispatchers.IO)
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(context.cacheDir, "s${System.nanoTime()}.preferences_pb") })
        photos = PhotoStore(context, Dispatchers.IO)
        actions = CoreActions(settings, NoTracker, NoOpAdsManager(), ReviewPrompter(context, settings, NoTracker, { 1_000L }, scope), scope)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        scope.cancel()
        db.close()
    }

    private fun viewModel(photoId: String, matchId: Long, saved: SavedStateHandle = SavedStateHandle(mapOf("photoId" to photoId, "matchId" to matchId))) =
        MeasureViewModel(saved, PhotoLoader(photos, Dispatchers.IO), photos, matches, settings, actions, Dispatchers.Default)

    private suspend fun MeasureViewModel.ready(test: (MeasureUi.Ready) -> Boolean) = withTimeout(60_000) { ui.filterIsInstance<MeasureUi.Ready>().first { test(it) } }

    /** Saves the scene as the camera would: sideways pixels plus the turn that makes them upright. */
    private suspend fun store(seed: Long, turn: Int): Pair<String, TrueScene> {
        val (scene, _) = RandomScenes.scene(seed)
        val argb = SceneRenderer.renderArgb(scene)
        for (i in argb.indices) argb[i] = argb[i] or (0xFF shl 24)
        val upright = Bitmap.createBitmap(argb, scene.camera.width, scene.camera.height, Bitmap.Config.ARGB_8888)
        val stored = if (turn == 0) upright else Bitmap.createBitmap(upright, 0, 0, upright.width, upright.height, Matrix().apply { postRotate(-turn.toFloat()) }, false)
        val (id, file) = photos.newPhoto()
        file.outputStream().use { stored.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        val g = scene.gravity
        photos.saveInfo(id, PhotoInfo(scene.camera, IntrinsicsSource.CALIBRATION, g.x, g.y, g.z, turn))
        return id to scene
    }

    @Test
    fun `a photo file becomes the right result`() = runBlocking {
        val errors = ArrayList<Double>()
        var extra = 0
        for ((seed, turn) in listOf(9001L to 0, 9002L to 90, 9003L to 270, 9004L to 90)) {
            val (id, scene) = store(seed, turn)
            val vm = viewModel(id, -1L)
            vm.ready { it.draft.searched }
            assertEquals("nothing counts before the circles are confirmed", null, (vm.ui.value as MeasureUi.Ready).result)
            vm.confirm()
            val r = vm.ready { it.result != null }
            val found = HashSet<TrueBall>()
            for (b in r.result!!.bowls) {
                val m = r.draft.mark(b.id)!!
                fun away(t: TrueBall) = scene.project(t.x, t.y, t.running).let { hypot(it[0] - m.u, it[1] - m.v) }
                val ball = scene.bowls.minBy(::away)
                // A circle on something that is not a bowl. The user sees it and removes it.
                if (away(ball) > m.radius * 0.5) {
                    extra++
                    continue
                }
                found += ball
                errors += abs(b.gapMm - scene.trueGap(ball))
            }
            assertEquals("every bowl of scene $seed has a circle", scene.bowls.size, found.size)
        }
        errors.sort()
        println("RESULT app path: ${errors.size} bowls, median ${errors[errors.size / 2]} mm, worst ${errors.last()} mm, $extra wrong extra circles")
        assertTrue("extra circles", extra <= 1)
        assertTrue("median", errors[errors.size / 2] <= 4.0)
        assertTrue("worst", errors.last() <= 20.0)
    }

    @Test
    fun `shots go to the running match and the draft survives a restart`() = runBlocking {
        val matchId = matches.create(MatchSettings())
        val (id, _) = store(9005L, 90)
        val saved = SavedStateHandle(mapOf("photoId" to id, "matchId" to matchId))
        val vm = viewModel(id, matchId, saved)
        vm.ready { it.draft.searched }
        vm.confirm()
        val first = vm.ready { it.result != null }
        for (b in first.draft.bowls) vm.assign(b.id, if (b.id == first.result!!.bowls[0].id) Side.B else Side.A)

        // A new view model with the same saved state is what Android makes after it stopped the app.
        val again = viewModel(id, matchId, SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        val r = again.ready { it.result?.shots != null }
        val shots = r.result!!.shots!!
        assertEquals(Side.B, shots.side)
        assertEquals(1, shots.shots)
        if (shots.certain) {
            again.sendShots()
            assertEquals(matchId, withTimeout(10_000) { again.toMatch.first() })
            assertEquals(1, matches.watch(matchId).first()!!.card.shotsB)
        }
    }

    @Test
    fun `quick taps by hand give one jack and then bowls`() = runBlocking {
        settings.update { it.copy(autoDetect = false) }
        val (id, scene) = store(9002L, 90)
        val vm = viewModel(id, -1L)
        vm.ready { it.draft.searched }
        val balls = listOf(scene.jack) + scene.bowls
        for (b in balls) scene.project(b.x, b.y, b.running).let { vm.addAt(it[0], it[1]) }
        val d = vm.ready { it.draft.bowls.size == scene.bowls.size }.draft
        for ((ball, mark) in balls.zip(listOf(d.jack!!) + d.bowls.map { it.mark })) {
            val p = scene.project(ball.x, ball.y, ball.running)
            assertTrue("a circle is on its ball", hypot(p[0] - mark.u, p[1] - mark.v) < mark.radius * 0.5)
        }
    }

    @Test
    fun `the photo is deleted and a missing photo says so`() = runBlocking {
        val (id, _) = store(9006L, 0)
        assertTrue(photos.file(id).exists())
        photos.delete(id)
        assertFalse(photos.file(id).exists())
        val vm = viewModel(id, -1L)
        withTimeout(10_000) { vm.ui.first { it == MeasureUi.PhotoGone } }
        Unit
    }
}
