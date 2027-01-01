package com.jodmdia.bowlsmeasure.engine.stats

import com.jodmdia.bowlsmeasure.engine.score.EndKind
import com.jodmdia.bowlsmeasure.engine.score.Outcome
import com.jodmdia.bowlsmeasure.engine.score.Scorecard
import com.jodmdia.bowlsmeasure.engine.score.Side

data class PlayerStats(
    val played: Int = 0,
    val won: Int = 0,
    val drawn: Int = 0,
    val lost: Int = 0,
    val shotsFor: Int = 0,
    val shotsAgainst: Int = 0,
    val endsPlayed: Int = 0,
    val endsWon: Int = 0,
    /** Most shots scored in one end. */
    val bestEnd: Int = 0,
) {
    val endsWonShare: Double? get() = if (endsPlayed == 0) null else endsWon.toDouble() / endsPlayed
    val shotDifference: Int get() = shotsFor - shotsAgainst
}

object Statistics {

    /** Results of one player over finished matches. Names match without regard to case or outer spaces. */
    fun forPlayer(name: String, cards: List<Scorecard>): PlayerStats {
        val key = key(name)
        if (key.isEmpty()) return PlayerStats()
        return cards.filter { it.isOver }.fold(PlayerStats()) { sum, card ->
            val side = Side.entries.firstOrNull { s -> plays(card, s, key) } ?: return@fold sum
            add(sum, card, side)
        }
    }

    private fun plays(card: Scorecard, side: Side, key: String): Boolean {
        val team = card.settings.team(side)
        return team.players.any { key(it) == key } || key(team.name) == key
    }

    private fun add(s: PlayerStats, c: Scorecard, side: Side): PlayerStats {
        val won = c.outcome == Outcome.Won(side)
        val drawn = c.outcome == Outcome.Drawn
        val best = c.ends.filter { it.counts && it.entry.kind == EndKind.SCORED }.maxOfOrNull { it.shots(side) } ?: 0
        return PlayerStats(
            played = s.played + 1,
            won = s.won + if (won) 1 else 0,
            drawn = s.drawn + if (drawn) 1 else 0,
            lost = s.lost + if (!won && !drawn) 1 else 0,
            shotsFor = s.shotsFor + c.shots(side),
            shotsAgainst = s.shotsAgainst + c.shots(side.other),
            endsPlayed = s.endsPlayed + c.endsPlayed,
            endsWon = s.endsWon + c.endsWon(side),
            bestEnd = maxOf(s.bestEnd, best),
        )
    }

    fun key(name: String) = name.trim().lowercase()
}
