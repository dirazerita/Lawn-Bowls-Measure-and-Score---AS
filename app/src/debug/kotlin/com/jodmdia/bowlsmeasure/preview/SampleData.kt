package com.jodmdia.bowlsmeasure.preview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.data.PhotoInfo
import com.jodmdia.bowlsmeasure.core.data.Player
import com.jodmdia.bowlsmeasure.core.data.SavedMatch
import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsSource
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import com.jodmdia.bowlsmeasure.engine.measure.BowlMark
import com.jodmdia.bowlsmeasure.engine.measure.HeadMeasurer
import com.jodmdia.bowlsmeasure.engine.measure.HeadResult
import com.jodmdia.bowlsmeasure.engine.measure.HeadScene
import com.jodmdia.bowlsmeasure.engine.score.Discipline
import com.jodmdia.bowlsmeasure.engine.score.EndEntry
import com.jodmdia.bowlsmeasure.engine.score.MatchEngine
import com.jodmdia.bowlsmeasure.engine.score.MatchEvent
import com.jodmdia.bowlsmeasure.engine.score.MatchLog
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Scoring
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.score.Team
import com.jodmdia.bowlsmeasure.engine.vision.BallMark
import com.jodmdia.bowlsmeasure.engine.vision.MarkOrigin
import com.jodmdia.bowlsmeasure.measure.HeadDraft
import com.jodmdia.bowlsmeasure.measure.LoadedPhoto
import com.jodmdia.bowlsmeasure.measure.MeasureUi
import com.jodmdia.bowlsmeasure.measure.PhotoLoader

/** Sample states for previews and screenshot tests. This folder is part of debug builds only. */
object SampleData {

    val pairs = MatchSettings(
        discipline = Discipline.PAIRS, scoring = Scoring.FixedEnds(18), firstMat = Side.A, competition = "Club pairs final", venue = "Riverside, green B", rink = "4", epochDay = 20_818,
        teamA = Team("", listOf("Margaret Hill", "Tom Ashby"), 0, 121.0), teamB = Team("Visitors", listOf("Joan Price", "Alan Reid"), 1),
    )

    private val playedEnds = listOf(Side.A to 2, Side.B to 1, Side.A to 3, Side.B to 4, null, Side.A to 1, Side.B to 2, Side.A to 2, Side.A to 1)

    fun log(s: MatchSettings = pairs, ends: List<Pair<Side, Int>?> = playedEnds): MatchLog = ends.fold(MatchEngine.start(s)) { l, e ->
        val id = MatchEngine.nextEndId(l)
        MatchEngine.append(l, MatchEvent.EndAdded(if (e == null) EndEntry.tied(id) else EndEntry.scored(id, e.first, e.second)))
    }

    fun match(id: Long = 1, log: MatchLog = log()) = SavedMatch(id, log, MatchEngine.score(log))

    val running get() = match()

    val finished get() = match(2, log(pairs.copy(discipline = Discipline.SINGLES, bowlsPerPlayer = 4, scoring = Scoring.ShotsUp(21), competition = "", teamA = Team("", listOf("Margaret Hill"), 2), teamB = Team("", listOf("Neil Okafor"), 7)), List(5) { Side.A to 4 } + listOf(Side.B to 3, Side.B to 4, Side.A to 1)))

    val sets get() = match(3, log(pairs.copy(discipline = Discipline.SINGLES, bowlsPerPlayer = 4, scoring = Scoring.SetsPlay(2, 5, 1), competition = "Winter league"), listOf(Side.A to 2, Side.B to 1, Side.A to 1, Side.B to 1, Side.A to 3, Side.B to 2, Side.B to 1)))

    fun history(n: Int = 10): List<SavedMatch> = List(n) { i -> (listOf(finished, running, sets)[i % 3]).let { it.copy(id = i + 1L) } }

    val players = listOf(Player(1, "Alan Reid", null), Player(2, "Joan Price", 118.0), Player(3, "Margaret Hill", 121.0), Player(4, "Tom Ashby", 124.0))

    // ---- a head ---------------------------------------------------------------------------------

    private val camera = CameraIntrinsics(1100.0, 1100.0, 599.5, 799.5, 1200, 1600)
    private val info = PhotoInfo(camera, IntrinsicsSource.CALIBRATION, 0.0, 0.0, 1.0, 0)

    private class Spot(val u: Double, val v: Double, val r: Double, val colour: Int)

    private val jackSpot = Spot(590.0, 760.0, 25.5, Color.rgb(245, 244, 236))
    private val bowlSpots = listOf(
        Spot(700.0, 690.0, 50.0, Color.rgb(28, 28, 34)), Spot(455.0, 850.0, 50.0, Color.rgb(120, 24, 36)),
        Spot(640.0, 985.0, 50.0, Color.rgb(28, 28, 34)), Spot(330.0, 560.0, 50.0, Color.rgb(120, 24, 36)),
    )

    private fun mark(s: Spot) = BallMark(s.u, s.v, s.r, s.r, 0.0, 0.25, 0.25, MarkOrigin.SNAPPED)

    /** A plain drawing that stands in for a photo. */
    val photo: LoadedPhoto by lazy {
        val b = Bitmap.createBitmap(camera.width, camera.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(74, 122, 58))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(80, 130, 62)
        for (i in 0 until camera.width step 160) c.drawRect(i.toFloat(), 0f, i + 80f, camera.height.toFloat(), p)
        for (s in bowlSpots + jackSpot) {
            p.style = Paint.Style.FILL
            p.color = s.colour
            c.drawCircle(s.u.toFloat(), s.v.toFloat(), s.r.toFloat(), p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f
            p.color = Color.argb(120, 255, 255, 255)
            if (s !== jackSpot) c.drawCircle(s.u.toFloat(), s.v.toFloat(), (s.r * 0.6).toFloat(), p)
        }
        PhotoLoader.fromBitmap(b, camera, info)
    }

    private val sides = listOf(Side.A, Side.B, Side.A, Side.B)

    fun draft(assigned: Boolean = true, confirmed: Boolean = true) = HeadDraft(
        jack = mark(jackSpot), bowls = bowlSpots.mapIndexed { i, s -> BowlMark(i + 1, mark(s), if (assigned) sides[i] else null) }, nextId = 5, confirmed = confirmed, searched = true, suggested = !confirmed,
    )

    fun result(d: HeadDraft = draft(), settings: AppSettings = AppSettings()): HeadResult =
        HeadMeasurer().measure(HeadScene(camera, IntrinsicsSource.CALIBRATION, Vec3(0.0, 0.0, 1.0), d.jack!!, settings.jackSpec, d.bowls))

    fun measured(d: HeadDraft = draft(), settings: AppSettings = AppSettings()) =
        MeasureUi.Ready(photo, d, if (d.confirmed) result(d, settings) else null, settings, pairs, 1, true)
}
