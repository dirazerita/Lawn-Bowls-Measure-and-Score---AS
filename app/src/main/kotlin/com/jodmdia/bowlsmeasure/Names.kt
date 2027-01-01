package com.jodmdia.bowlsmeasure

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import com.jodmdia.bowlsmeasure.core.ui.TeamColour
import com.jodmdia.bowlsmeasure.engine.score.MatchSettings
import com.jodmdia.bowlsmeasure.engine.score.Scorecard
import com.jodmdia.bowlsmeasure.engine.score.Scoring
import com.jodmdia.bowlsmeasure.engine.score.Side
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The name on the board: the team name, else the players, else "Team 1" or "Team 2". */
fun Resources.sideName(s: MatchSettings, side: Side): String {
    val t = s.team(side)
    val players = t.players.filter { it.isNotBlank() }
    return when {
        t.name.isNotBlank() -> t.name
        players.size in 1..2 -> players.joinToString(" & ")
        players.size > 2 -> getString(R.string.team_of, players.last())
        else -> getString(if (side == Side.A) R.string.team_one else R.string.team_two)
    }
}

@Composable
@ReadOnlyComposable
fun sideName(s: MatchSettings, side: Side): String = LocalResources.current.sideName(s, side)

fun MatchSettings.colour(side: Side): TeamColour = TeamColour.of(team(side).colour)

fun Resources.teamColourName(c: TeamColour): String = getString(
    when (c) {
        TeamColour.BLUE -> R.string.colour_blue
        TeamColour.RED -> R.string.colour_red
        TeamColour.YELLOW -> R.string.colour_yellow
        TeamColour.GREEN -> R.string.colour_green
        TeamColour.WHITE -> R.string.colour_white
        TeamColour.BLACK -> R.string.colour_black
        TeamColour.ORANGE -> R.string.colour_orange
        TeamColour.PURPLE -> R.string.colour_purple
    },
)

/** "1½" for three half sets. */
fun halfSets(n: Int): String = when {
    n % 2 == 0 -> (n / 2).toString()
    n == 1 -> "½"
    else -> "${n / 2}½"
}

fun Resources.formatName(s: MatchSettings): String {
    val kind = getString(
        when (s.discipline) {
            com.jodmdia.bowlsmeasure.engine.score.Discipline.SINGLES -> R.string.discipline_singles
            com.jodmdia.bowlsmeasure.engine.score.Discipline.PAIRS -> R.string.discipline_pairs
            com.jodmdia.bowlsmeasure.engine.score.Discipline.TRIPLES -> R.string.discipline_triples
            com.jodmdia.bowlsmeasure.engine.score.Discipline.FOURS -> R.string.discipline_fours
            com.jodmdia.bowlsmeasure.engine.score.Discipline.FREE -> R.string.discipline_free
        },
    )
    val rule = when (val k = s.scoring) {
        is Scoring.ShotsUp -> getString(R.string.format_shots_up, k.target)
        is Scoring.FixedEnds -> getQuantityString(R.plurals.format_ends, k.ends, k.ends)
        is Scoring.SetsPlay -> getString(R.string.format_sets, k.sets, k.endsPerSet)
        Scoring.Open -> getString(R.string.format_open)
    }
    return getString(R.string.format_line, kind, rule)
}

/** The score that decides the match: sets in sets play, shots otherwise. */
fun Scorecard.finalScore(side: Side): String = if (isSets) halfSets(halfSets(side)) else shots(side).toString()

fun formatDay(epochDay: Long, style: FormatStyle = FormatStyle.MEDIUM): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofLocalizedDate(style))
