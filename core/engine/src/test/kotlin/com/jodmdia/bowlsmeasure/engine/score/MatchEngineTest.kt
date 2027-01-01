package com.jodmdia.bowlsmeasure.engine.score

import com.jodmdia.bowlsmeasure.engine.score.Side.A
import com.jodmdia.bowlsmeasure.engine.score.Side.B
import com.jodmdia.bowlsmeasure.engine.stats.Statistics
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchEngineTest {

    private fun start(s: MatchSettings) = MatchEngine.start(s)

    private fun MatchLog.end(side: Side, shots: Int): MatchLog =
        MatchEngine.append(this, MatchEvent.EndAdded(EndEntry.scored(MatchEngine.nextEndId(this), side, shots)))

    private fun MatchLog.tied() = MatchEngine.append(this, MatchEvent.EndAdded(EndEntry.tied(MatchEngine.nextEndId(this))))
    private fun MatchLog.dead() = MatchEngine.append(this, MatchEvent.EndAdded(EndEntry.dead(MatchEngine.nextEndId(this))))
    private fun MatchLog.ends(vararg e: Pair<Side, Int>) = e.fold(this) { l, (s, n) -> l.end(s, n) }
    private fun MatchLog.card() = MatchEngine.score(this)
    private fun MatchLog.on(e: MatchEvent) = MatchEngine.append(this, e)

    private val singles = MatchSettings(teamA = Team("Ann", listOf("Ann")), teamB = Team("Ben", listOf("Ben")), firstMat = A)

    // ---- formats ------------------------------------------------------------------------------

    @Test
    fun `singles to 21 shots up`() {
        var l = start(singles)
        repeat(5) { l = l.end(A, 4) }
        assertFalse(l.card().isOver)
        l = l.end(B, 3).end(A, 2)
        assertEquals(Outcome.Won(A), l.card().outcome)
        assertEquals(22, l.card().shotsA)
        assertEquals(3, l.card().shotsB)
        assertEquals(6, l.card().endsWonA)
        assertThrows(MatchEngine.InvalidEnd::class.java) { l.end(B, 1) }
    }

    @Test
    fun `pairs over 18 ends with an extra end when level`() {
        var l = start(MatchSettings(Discipline.PAIRS, scoring = Scoring.FixedEnds(18), firstMat = B))
        repeat(9) { l = l.end(A, 1).end(B, 1) }
        var c = l.card()
        assertFalse(c.isOver)
        assertTrue(c.nextIsExtraEnd)
        assertTrue(c.nextIsLastEnd)
        assertNull("an extra end starts with a toss", c.nextMat)
        l = l.tied()
        assertFalse(l.card().isOver)
        l = l.end(B, 2)
        c = l.card()
        assertEquals(Outcome.Won(B), c.outcome)
        assertTrue(c.ends.last().isExtraEnd)
        assertEquals(20, c.endsPlayed)
    }

    @Test
    fun `a level match can end as a draw`() {
        val l = start(MatchSettings(Discipline.PAIRS, scoring = Scoring.FixedEnds(2, extraEndIfLevel = false))).ends(A to 3, B to 3)
        assertEquals(Outcome.Drawn, l.card().outcome)
    }

    @Test
    fun `triples allow nine shots in an end and fours eight`() {
        val triples = start(MatchSettings(Discipline.TRIPLES, scoring = Scoring.FixedEnds(18)))
        assertEquals(9, triples.end(A, 9).card().shotsA)
        assertThrows(MatchEngine.InvalidEnd::class.java) { triples.end(A, 10) }
        val fours = start(MatchSettings(Discipline.FOURS, scoring = Scoring.FixedEnds(21)))
        assertEquals(8, fours.end(B, 8).card().shotsB)
        assertThrows(MatchEngine.InvalidEnd::class.java) { fours.end(B, 9) }
    }

    @Test
    fun `fours win on total shots after the last end`() {
        var l = start(MatchSettings(Discipline.FOURS, scoring = Scoring.FixedEnds(3)))
        l = l.ends(A to 1, A to 1)
        assertTrue(l.card().nextIsLastEnd)
        assertEquals(Outcome.Won(B), l.end(B, 5).card().outcome)
    }

    @Test
    fun `sets play goes to a tie-break at one set all`() {
        var l = start(singles.copy(scoring = Scoring.SetsPlay(2, 3, 3)))
        l = l.ends(A to 2, A to 1, B to 1)
        assertEquals(2, l.card().halfSetsA)
        assertEquals("the board starts the new set at zero", 0, l.card().boardShots(A))
        l = l.ends(B to 4, A to 1, B to 1)
        var c = l.card()
        assertFalse(c.isOver)
        assertEquals(3, c.sets.size)
        assertTrue(c.sets.last().isTieBreak)
        assertNull(c.nextMat)
        l = l.ends(A to 1, B to 1).tied()
        assertFalse("a level tie-break plays on", l.card().isOver)
        assertTrue(l.card().nextIsExtraEnd)
        l = l.end(A, 1)
        c = l.card()
        assertEquals(Outcome.Won(A), c.outcome)
        assertEquals(4, c.halfSetsA)
        assertEquals(2, c.halfSetsB)
    }

    @Test
    fun `a drawn set and a won set win the match without a tie-break`() {
        val l = start(singles.copy(scoring = Scoring.SetsPlay(2, 2, 1))).ends(A to 1, B to 1, B to 2, B to 1)
        val c = l.card()
        assertEquals(1, c.halfSetsA)
        assertEquals(3, c.halfSetsB)
        assertEquals(Outcome.Won(B), c.outcome)
    }

    @Test
    fun `best of five sets stops when the lead is out of reach`() {
        val l = start(singles.copy(scoring = Scoring.SetsPlay(5, 1, 1))).ends(A to 1, A to 1, A to 1)
        assertEquals(Outcome.Won(A), l.card().outcome)
    }

    @Test
    fun `free format runs until the players finish it`() {
        var l = start(MatchSettings(Discipline.FREE, scoring = Scoring.Open))
        repeat(30) { l = l.end(if (it % 2 == 0) A else B, 2) }
        assertFalse(l.card().isOver)
        l = l.end(A, 12).on(MatchEvent.Finished)
        assertEquals(Outcome.Won(A), l.card().outcome)
        assertTrue(l.card().finishedByHand)
        assertFalse(l.on(MatchEvent.Reopened).card().isOver)
    }

    @Test
    fun `a timed game can stop early`() {
        val l = start(MatchSettings(Discipline.TRIPLES, scoring = Scoring.FixedEnds(18))).ends(A to 3, B to 1).on(MatchEvent.Finished)
        assertEquals(Outcome.Won(A), l.card().outcome)
    }

    // ---- mat ----------------------------------------------------------------------------------

    @Test
    fun `the winner of the last scoring end has the mat`() {
        var l = start(singles)
        assertEquals(A, l.card().nextMat)
        l = l.end(B, 1)
        assertEquals(B, l.card().nextMat)
        l = l.tied()
        assertEquals("a tied end keeps the previous scorer", B, l.card().nextMat)
        l = l.end(A, 2).dead()
        assertEquals("a dead end is replayed by the same side", A, l.card().nextMat)
        assertEquals(listOf(A, B, B, A), l.card().ends.map { it.mat })
    }

    @Test
    fun `a first tied end leaves the mat with the side that had it`() {
        assertEquals(A, start(singles).tied().card().nextMat)
    }

    @Test
    fun `the mat can be given by hand for the next end only`() {
        var l = start(singles.copy(firstMat = null))
        assertNull(l.card().nextMat)
        l = l.on(MatchEvent.MatGiven(B))
        assertEquals(B, l.card().nextMat)
        l = l.end(A, 1)
        assertEquals(B, l.card().ends[0].mat)
        assertEquals(A, l.card().nextMat)
    }

    @Test
    fun `dead ends do not count`() {
        val l = start(MatchSettings(Discipline.PAIRS, scoring = Scoring.FixedEnds(2))).end(A, 1).dead().dead()
        assertEquals(1, l.card().endsPlayed)
        assertFalse(l.card().isOver)
        assertEquals(listOf(1, 2, 2), l.card().ends.map { it.number })
        assertTrue(l.end(A, 1).card().isOver)
    }

    // ---- edit, delete, undo, for every format ---------------------------------------------------

    private val formats = listOf(
        singles,
        MatchSettings(Discipline.PAIRS, scoring = Scoring.FixedEnds(18)),
        MatchSettings(Discipline.TRIPLES, scoring = Scoring.FixedEnds(18)),
        MatchSettings(Discipline.FOURS, scoring = Scoring.FixedEnds(21)),
        singles.copy(scoring = Scoring.SetsPlay(2, 9, 3)),
        MatchSettings(Discipline.FREE, scoring = Scoring.Open),
    )

    @Test
    fun `editing any end recalculates every total`() {
        for (f in formats) {
            val l = start(f).ends(A to 1, B to 2, A to 3)
            val edited = l.on(MatchEvent.EndChanged(EndEntry.scored(2, A, 4)))
            val c = edited.card()
            assertEquals(f.toString(), 8, c.shotsA)
            assertEquals(0, c.shotsB)
            assertEquals(3, c.endsWonA)
            assertEquals(listOf(1, 5, 8), c.ends.map { it.totalA })
            assertEquals(l.card(), MatchEngine.undo(edited).card())
        }
    }

    @Test
    fun `deleting any end renumbers the card and undo restores it`() {
        for (f in formats) {
            val l = start(f).ends(A to 1, B to 2, A to 3)
            for (id in 1L..3L) {
                val deleted = l.on(MatchEvent.EndDeleted(id))
                assertEquals(f.toString(), listOf(1, 2), deleted.card().ends.map { it.number })
                assertEquals(l.card(), MatchEngine.undo(deleted).card())
                assertEquals(deleted.card(), MatchEngine.redo(MatchEngine.undo(deleted)).card())
            }
        }
    }

    @Test
    fun `every setting and name can change during the match and come back`() {
        for (f in formats) {
            val l = start(f).ends(A to 1, B to 2)
            val changes = listOf(
                f.copy(teamA = Team("Carol's four", listOf("Carol", "Dev"), 3, 121.0)),
                f.copy(teamB = f.teamB.copy(name = "Visitors")),
                f.copy(competition = "Club final", venue = "Green B", rink = "4", epochDay = 20819),
                f.copy(firstMat = B),
                f.copy(scoring = Scoring.ShotsUp(31)),
                f.copy(scoring = Scoring.FixedEnds(10)),
                f.copy(discipline = Discipline.PAIRS, bowlsPerPlayer = 3),
            )
            for (s in changes) {
                val changed = l.on(MatchEvent.SettingsChanged(s))
                assertEquals(s, changed.card().settings)
                assertEquals(2, changed.card().ends.size)
                assertEquals(l.card(), MatchEngine.undo(changed).card())
            }
        }
    }

    @Test
    fun `an edit can reopen a finished match and close it again`() {
        var l = start(singles.copy(scoring = Scoring.ShotsUp(5))).ends(A to 3, A to 2)
        assertTrue(l.card().isOver)
        l = l.on(MatchEvent.EndChanged(EndEntry.scored(2, B, 2)))
        assertFalse(l.card().isOver)
        l = l.end(A, 2)
        assertTrue(l.card().isOver)
    }

    @Test
    fun `ends played after an earlier decision stay on the card but do not count`() {
        val l = start(singles.copy(scoring = Scoring.ShotsUp(5))).ends(A to 1, A to 3, B to 1)
            .on(MatchEvent.EndChanged(EndEntry.scored(1, A, 2)))
        val c = l.card()
        assertEquals(Outcome.Won(A), c.outcome)
        assertEquals(listOf(true, true, false), c.ends.map { it.counts })
        assertEquals(0, c.shotsB)
    }

    @Test
    fun `a new action clears redo`() {
        val l = MatchEngine.undo(start(singles).ends(A to 1, B to 2))
        assertTrue(l.canRedo)
        assertFalse(l.end(A, 1).canRedo)
        assertEquals("undo past the start does nothing", start(singles), MatchEngine.undo(start(singles)))
    }

    @Test
    fun `ids stay unique after undo`() {
        val l = MatchEngine.undo(start(singles).ends(A to 1, B to 2))
        assertEquals(3, MatchEngine.nextEndId(l))
    }

    @Test
    fun `bad ends are refused`() {
        val l = start(singles).end(A, 1)
        for (e in listOf(
            EndEntry(9, EndKind.SCORED, null, 1), EndEntry(9, EndKind.SCORED, A, 0), EndEntry(9, EndKind.SCORED, A, 5),
            EndEntry(9, EndKind.TIED, A, 0), EndEntry(9, EndKind.DEAD, null, 1), EndEntry(1, EndKind.SCORED, A, 1),
        )) {
            assertThrows(e.toString(), MatchEngine.InvalidEnd::class.java) { l.on(MatchEvent.EndAdded(e)) }
        }
        assertThrows(MatchEngine.InvalidEnd::class.java) { l.on(MatchEvent.EndDeleted(7)) }
    }

    @Test
    fun `a log survives storage`() {
        val l = MatchEngine.undo(
            start(singles.copy(scoring = Scoring.SetsPlay())).ends(A to 1, B to 2).dead().tied()
                .on(MatchEvent.EndDeleted(1)).on(MatchEvent.MatGiven(A)).on(MatchEvent.Finished).on(MatchEvent.Reopened),
        )
        val text = Json.encodeToString(MatchLog.serializer(), l)
        assertEquals(l, Json.decodeFromString(MatchLog.serializer(), text))
    }

    // ---- statistics ---------------------------------------------------------------------------

    @Test
    fun `statistics count finished matches of one player`() {
        val short = singles.copy(scoring = Scoring.ShotsUp(3))
        val cards = listOf(
            start(short).ends(A to 3).card(),
            start(short).ends(B to 1, A to 1, B to 2).card(),
            start(short).ends(A to 1).card(),
            start(short.copy(teamA = Team("Ben", listOf("ben ")), teamB = Team("Cy", listOf("Cy")))).ends(A to 4).card(),
        )
        val ben = Statistics.forPlayer("BEN", cards)
        assertEquals(3, ben.played)
        assertEquals(2, ben.won)
        assertEquals(1, ben.lost)
        assertEquals(7, ben.shotsFor)
        assertEquals(4, ben.shotsAgainst)
        assertEquals(4, ben.bestEnd)
        assertEquals(3.0 / 5.0, ben.endsWonShare!!, 1e-9)
        assertEquals(0, Statistics.forPlayer("Nobody", cards).played)
    }
}
