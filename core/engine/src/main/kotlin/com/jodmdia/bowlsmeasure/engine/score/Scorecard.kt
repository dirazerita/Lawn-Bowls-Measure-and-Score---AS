package com.jodmdia.bowlsmeasure.engine.score

/** One line of the card. */
data class EndLine(
    val entry: EndEntry,
    /** Number on the card, counted inside its set. A dead end carries the number of its replay. */
    val number: Int,
    val setIndex: Int,
    val isExtraEnd: Boolean,
    /** False for an end that was played after the match had been decided. */
    val counts: Boolean,
    /** Running totals inside the set for sets play, otherwise for the match. */
    val totalA: Int,
    val totalB: Int,
    val mat: Side?,
) {
    fun shots(side: Side) = if (entry.winner == side) entry.shots else 0
    fun total(side: Side) = if (side == Side.A) totalA else totalB
}

data class SetLine(
    val index: Int,
    val isTieBreak: Boolean,
    val shotsA: Int,
    val shotsB: Int,
    val endsPlayed: Int,
    val complete: Boolean,
) {
    fun shots(side: Side) = if (side == Side.A) shotsA else shotsB

    /** Null while the set is open, or when it was drawn. */
    val winner: Side?
        get() = when {
            !complete || shotsA == shotsB -> null
            shotsA > shotsB -> Side.A
            else -> Side.B
        }
}

sealed interface Outcome {
    data object InPlay : Outcome
    data class Won(val side: Side) : Outcome
    data object Drawn : Outcome
}

data class Scorecard(
    val settings: MatchSettings,
    val ends: List<EndLine>,
    val sets: List<SetLine>,
    /** Shots over the whole match. */
    val shotsA: Int,
    val shotsB: Int,
    val endsWonA: Int,
    val endsWonB: Int,
    /** Sets won, with half a set each for a drawn set. Doubled, so that it stays a whole number. */
    val halfSetsA: Int,
    val halfSetsB: Int,
    val outcome: Outcome,
    /** The users closed the card themselves. */
    val finishedByHand: Boolean,
    /** Who plays first in the next end. Null when a toss decides it or nobody has said. */
    val nextMat: Side?,
    val nextEndNumber: Int,
    /** The next end is the last one of the match if it gives a result. */
    val nextIsLastEnd: Boolean,
    val nextIsExtraEnd: Boolean,
) {
    val isSets: Boolean get() = settings.scoring is Scoring.SetsPlay
    val isOver: Boolean get() = outcome != Outcome.InPlay
    fun shots(side: Side) = if (side == Side.A) shotsA else shotsB
    fun endsWon(side: Side) = if (side == Side.A) endsWonA else endsWonB
    fun halfSets(side: Side) = if (side == Side.A) halfSetsA else halfSetsB

    /** The number that the big board shows: shots of the current set in sets play, otherwise all shots. */
    fun boardShots(side: Side): Int = if (isSets) sets.last().shots(side) else shots(side)

    val lastEnd: EndLine? get() = ends.lastOrNull { it.counts && it.entry.kind != EndKind.DEAD }
    val endsPlayed: Int get() = ends.count { it.counts && it.entry.kind != EndKind.DEAD }
}

/** Pure functions on a [MatchLog]. Nothing here keeps state. */
object MatchEngine {

    class InvalidEnd(message: String) : IllegalArgumentException(message)

    fun start(settings: MatchSettings) = MatchLog(checked(settings))

    fun append(log: MatchLog, event: MatchEvent): MatchLog {
        val current = replay(log)
        when (event) {
            is MatchEvent.EndAdded -> {
                if (score(log).isOver) throw InvalidEnd("The match is over")
                if (current.ends.any { it.id == event.end.id }) throw InvalidEnd("Duplicate end id")
                check(event.end, current.settings)
            }
            is MatchEvent.EndChanged -> {
                if (current.ends.none { it.id == event.end.id }) throw InvalidEnd("No such end")
                check(event.end, current.settings)
            }
            is MatchEvent.EndDeleted ->
                if (current.ends.none { it.id == event.endId }) throw InvalidEnd("No such end")
            is MatchEvent.SettingsChanged -> checked(event.settings)
            else -> Unit
        }
        return log.copy(events = log.events + event, undone = emptyList())
    }

    fun undo(log: MatchLog): MatchLog =
        if (!log.canUndo) log else log.copy(events = log.events.dropLast(1), undone = log.undone + log.events.last())

    fun redo(log: MatchLog): MatchLog =
        if (!log.canRedo) log else log.copy(events = log.events + log.undone.last(), undone = log.undone.dropLast(1))

    /** Next free end id. Deleted ends keep theirs, so undo can never bring back a clash. */
    fun nextEndId(log: MatchLog): Long =
        1 + ((log.events + log.undone).maxOfOrNull { (it as? MatchEvent.EndAdded)?.end?.id ?: 0L } ?: 0L)

    // ---- replay -------------------------------------------------------------------------------

    private class Raw(
        val settings: MatchSettings,
        val ends: List<EndEntry>,
        val finished: Boolean,
        val pendingMat: Side?,
    )

    private fun replay(log: MatchLog): Raw {
        var settings = log.initial
        val ends = ArrayList<EndEntry>()
        var finished = false
        var mat: Side? = null
        for (e in log.events) when (e) {
            is MatchEvent.EndAdded -> {
                ends += if (mat != null && e.end.matOverride == null) e.end.copy(matOverride = mat) else e.end
                mat = null
            }
            is MatchEvent.EndChanged -> ends.replaceAll { if (it.id == e.end.id) e.end else it }
            is MatchEvent.EndDeleted -> ends.removeAll { it.id == e.endId }
            is MatchEvent.SettingsChanged -> settings = e.settings
            is MatchEvent.MatGiven -> mat = e.side
            MatchEvent.Finished -> finished = true
            MatchEvent.Reopened -> finished = false
        }
        return Raw(settings, ends, finished, mat)
    }

    // ---- scoring ------------------------------------------------------------------------------

    private class SetTally(val index: Int, val limit: Int?, val isTieBreak: Boolean) {
        var a = 0
        var b = 0
        var played = 0
        var complete = false
        fun line() = SetLine(index, isTieBreak, a, b, played, complete)
    }

    fun score(log: MatchLog): Scorecard {
        val raw = replay(log)
        val s = raw.settings
        val scoring = s.scoring
        val lines = ArrayList<EndLine>()
        val sets = ArrayList<SetTally>()
        fun openSet() {
            val index = sets.size
            val tieBreak = scoring is Scoring.SetsPlay && index >= scoring.sets
            val limit = when (scoring) {
                is Scoring.SetsPlay -> if (tieBreak) scoring.tieBreakEnds else scoring.endsPerSet
                is Scoring.FixedEnds -> scoring.ends
                else -> null
            }
            sets += SetTally(index, limit, tieBreak)
        }
        openSet()

        var outcome: Outcome = Outcome.InPlay
        var shotsA = 0
        var shotsB = 0
        var wonA = 0
        var wonB = 0
        var halfA = 0
        var halfB = 0
        var lastScorer: Side? = null
        var deadMat: Side? = null
        var replaying = false

        /** An end past the limit of its set is an extra end, and the laws give it a fresh toss. */
        fun extraNow() = sets.last().let { it.limit != null && it.played >= it.limit }
        fun tossNow() = extraNow() || (sets.last().isTieBreak && sets.last().played == 0)
        fun matNow(): Side? = when {
            replaying -> deadMat
            tossNow() -> null
            lines.none { it.entry.kind != EndKind.DEAD } -> s.firstMat
            else -> lastScorer ?: s.firstMat
        }

        for (e in raw.ends) {
            if (sets.last().complete && outcome == Outcome.InPlay) openSet()
            val set = sets.last()
            val counts = outcome == Outcome.InPlay
            val mat = e.matOverride ?: matNow()
            val extra = extraNow()
            val number = set.played + 1
            if (counts && e.kind != EndKind.DEAD) {
                set.played++
                if (e.winner == Side.A) { set.a += e.shots; shotsA += e.shots; wonA++ }
                if (e.winner == Side.B) { set.b += e.shots; shotsB += e.shots; wonB++ }
                e.winner?.let { lastScorer = it }
                replaying = false
            } else if (counts) {
                replaying = true
                deadMat = mat
            }
            lines += EndLine(e, number, set.index, extra, counts, set.a, set.b, mat)
            if (!counts || e.kind == EndKind.DEAD) continue

            when (scoring) {
                is Scoring.ShotsUp ->
                    if (maxOf(shotsA, shotsB) >= scoring.target) {
                        set.complete = true
                        outcome = Outcome.Won(if (shotsA > shotsB) Side.A else Side.B)
                    }
                is Scoring.FixedEnds ->
                    if (set.played >= scoring.ends) {
                        if (shotsA != shotsB) {
                            set.complete = true
                            outcome = Outcome.Won(if (shotsA > shotsB) Side.A else Side.B)
                        } else if (!scoring.extraEndIfLevel) {
                            set.complete = true
                            outcome = Outcome.Drawn
                        }
                    }
                is Scoring.SetsPlay -> {
                    val full = set.played >= set.limit!!
                    if (full && (set.a != set.b || !set.isTieBreak)) {
                        set.complete = true
                        when {
                            set.a > set.b -> halfA += 2
                            set.b > set.a -> halfB += 2
                            else -> { halfA++; halfB++ }
                        }
                        val left = (scoring.sets - set.index - 1).coerceAtLeast(0) * 2
                        if (halfA > halfB + left) outcome = Outcome.Won(Side.A)
                        if (halfB > halfA + left) outcome = Outcome.Won(Side.B)
                    }
                }
                Scoring.Open -> Unit
            }
        }
        if (sets.last().complete && outcome == Outcome.InPlay) openSet()

        val decided = outcome != Outcome.InPlay
        if (raw.finished && !decided) outcome = handFinish(scoring, shotsA, shotsB, halfA, halfB)

        val set = sets.last()
        val extra = !decided && extraNow()
        return Scorecard(
            settings = s,
            ends = lines,
            sets = sets.map { it.line() },
            shotsA = shotsA,
            shotsB = shotsB,
            endsWonA = wonA,
            endsWonB = wonB,
            halfSetsA = halfA,
            halfSetsB = halfB,
            outcome = outcome,
            finishedByHand = raw.finished && !decided,
            nextMat = raw.pendingMat ?: matNow(),
            nextEndNumber = set.played + 1,
            nextIsLastEnd = extra || isLast(scoring, set, halfA, halfB),
            nextIsExtraEnd = extra,
        )
    }

    private fun isLast(scoring: Scoring, set: SetTally, halfA: Int, halfB: Int): Boolean = when (scoring) {
        is Scoring.FixedEnds -> set.played == scoring.ends - 1
        is Scoring.SetsPlay -> set.played == set.limit!! - 1 &&
            (set.isTieBreak || (set.index == scoring.sets - 1 && halfA != halfB))
        else -> false
    }

    private fun handFinish(scoring: Scoring, a: Int, b: Int, halfA: Int, halfB: Int): Outcome {
        val x = if (scoring is Scoring.SetsPlay) halfA else a
        val y = if (scoring is Scoring.SetsPlay) halfB else b
        return if (x == y) Outcome.Drawn else Outcome.Won(if (x > y) Side.A else Side.B)
    }

    // ---- checks -------------------------------------------------------------------------------

    private fun check(e: EndEntry, s: MatchSettings) {
        when (e.kind) {
            EndKind.SCORED -> {
                if (e.winner == null) throw InvalidEnd("A scored end needs a winner")
                if (e.shots !in 1..s.maxShotsPerEnd) throw InvalidEnd("Shots must be 1 to ${s.maxShotsPerEnd}")
            }
            else -> if (e.winner != null || e.shots != 0) throw InvalidEnd("This end has no score")
        }
    }

    private fun checked(s: MatchSettings): MatchSettings {
        require(s.bowlsPerPlayer in s.discipline.allowedBowls) { "Bowls per player not allowed" }
        when (val k = s.scoring) {
            is Scoring.ShotsUp -> require(k.target in 1..MAX_TARGET)
            is Scoring.FixedEnds -> require(k.ends in 1..MAX_ENDS)
            is Scoring.SetsPlay -> require(k.sets in 1..MAX_SETS && k.endsPerSet in 1..MAX_ENDS && k.tieBreakEnds in 1..MAX_ENDS)
            Scoring.Open -> Unit
        }
        return s
    }

    const val MAX_TARGET = 101
    const val MAX_ENDS = 50
    const val MAX_SETS = 7
}
