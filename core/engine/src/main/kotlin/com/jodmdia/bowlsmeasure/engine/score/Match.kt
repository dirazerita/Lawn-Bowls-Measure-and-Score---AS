package com.jodmdia.bowlsmeasure.engine.score

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Side {
    A, B;

    val other: Side get() = if (this == A) B else A
}

@Serializable
enum class Discipline(val playersPerSide: Int, val defaultBowls: Int, val allowedBowls: IntRange) {
    // Bowls per player: Laws of the Sport of Bowls, 4th edition, laws 1.1 and 1.2.
    SINGLES(1, 4, 2..4),
    PAIRS(2, 4, 2..4),
    TRIPLES(3, 3, 2..3),
    FOURS(4, 2, 2..2),

    /** Any numbers of players, for roll-ups and club games. */
    FREE(0, 4, 1..8),
}

/** How a match is won. */
@Serializable
sealed interface Scoring {

    /** First side to reach [target] shots. */
    @Serializable
    @SerialName("shots")
    data class ShotsUp(val target: Int) : Scoring

    /** Most shots after [ends] ends. Dead ends do not count. */
    @Serializable
    @SerialName("ends")
    data class FixedEnds(val ends: Int, val extraEndIfLevel: Boolean = true) : Scoring

    /** [sets] sets of [endsPerSet] ends. If the sets are level, a tie-break of [tieBreakEnds] ends. */
    @Serializable
    @SerialName("sets")
    data class SetsPlay(val sets: Int = 2, val endsPerSet: Int = 9, val tieBreakEnds: Int = 3) : Scoring

    /** No limit. The players say when it is over. */
    @Serializable
    @SerialName("open")
    data object Open : Scoring
}

@Serializable
data class Team(
    val name: String = "",
    val players: List<String> = emptyList(),
    /** Index in the app's team colour list. */
    val colour: Int = 0,
    /** Bowl diameter that this side plays with, for measuring. Null works it out from the photo. */
    val bowlMm: Double? = null,
)

@Serializable
data class MatchSettings(
    val discipline: Discipline = Discipline.SINGLES,
    val bowlsPerPlayer: Int = discipline.defaultBowls,
    val scoring: Scoring = Scoring.ShotsUp(21),
    val teamA: Team = Team(),
    val teamB: Team = Team(colour = 1),
    /** Who won the toss and plays first. */
    val firstMat: Side? = null,
    val competition: String = "",
    val venue: String = "",
    val rink: String = "",
    /** Date of play as days since 1970-01-01. */
    val epochDay: Long = 0,
) {
    fun team(side: Side) = if (side == Side.A) teamA else teamB

    fun withTeam(side: Side, team: Team) = if (side == Side.A) copy(teamA = team) else copy(teamB = team)

    /** The most shots that one end can give. */
    val maxShotsPerEnd: Int
        get() = when (discipline) {
            Discipline.FREE -> FREE_MAX_SHOTS
            else -> discipline.playersPerSide * bowlsPerPlayer
        }

    companion object {
        const val FREE_MAX_SHOTS = 16
    }
}

@Serializable
enum class EndKind {
    SCORED,

    /** Nobody scored. It still counts as a played end (law 24). */
    TIED,

    /** The jack left the rink. It is replayed and does not count (law 20). */
    DEAD,
}

@Serializable
data class EndEntry(
    val id: Long,
    val kind: EndKind,
    val winner: Side? = null,
    val shots: Int = 0,
    /** Set when the side that played first is not the one that the laws give, for example after a toss. */
    val matOverride: Side? = null,
    val note: String = "",
) {
    companion object {
        fun scored(id: Long, winner: Side, shots: Int) = EndEntry(id, EndKind.SCORED, winner, shots)
        fun tied(id: Long) = EndEntry(id, EndKind.TIED)
        fun dead(id: Long) = EndEntry(id, EndKind.DEAD)
    }
}

/** Everything that can happen to a scorecard. The card is always worked out again from these. */
@Serializable
sealed interface MatchEvent {
    @Serializable
    @SerialName("end")
    data class EndAdded(val end: EndEntry) : MatchEvent

    @Serializable
    @SerialName("edit")
    data class EndChanged(val end: EndEntry) : MatchEvent

    @Serializable
    @SerialName("delete")
    data class EndDeleted(val endId: Long) : MatchEvent

    @Serializable
    @SerialName("settings")
    data class SettingsChanged(val settings: MatchSettings) : MatchEvent

    /** Who plays first in the end that comes next. */
    @Serializable
    @SerialName("mat")
    data class MatGiven(val side: Side) : MatchEvent

    @Serializable
    @SerialName("finish")
    data object Finished : MatchEvent

    @Serializable
    @SerialName("reopen")
    data object Reopened : MatchEvent
}

/** The stored form of a match. [undone] holds events that were taken back, newest last, for redo. */
@Serializable
data class MatchLog(
    val initial: MatchSettings,
    val events: List<MatchEvent> = emptyList(),
    val undone: List<MatchEvent> = emptyList(),
) {
    val canUndo: Boolean get() = events.isNotEmpty()
    val canRedo: Boolean get() = undone.isNotEmpty()
}
