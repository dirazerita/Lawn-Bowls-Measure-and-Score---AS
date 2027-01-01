package com.jodmdia.bowlsmeasure.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.jodmdia.bowlsmeasure.camera.CameraScreen
import com.jodmdia.bowlsmeasure.camera.CameraUi
import com.jodmdia.bowlsmeasure.camera.PermissionScreen
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.data.SavedMatch
import com.jodmdia.bowlsmeasure.core.ui.BowlsTheme
import com.jodmdia.bowlsmeasure.core.ui.TeamColour
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import com.jodmdia.bowlsmeasure.engine.score.Side
import com.jodmdia.bowlsmeasure.engine.stats.Statistics
import com.jodmdia.bowlsmeasure.guide.GuideScreen
import com.jodmdia.bowlsmeasure.guide.WelcomeScreen
import com.jodmdia.bowlsmeasure.history.HistoryScreen
import com.jodmdia.bowlsmeasure.home.HomeScreen
import com.jodmdia.bowlsmeasure.measure.HeadDraft
import com.jodmdia.bowlsmeasure.measure.MeasureActions
import com.jodmdia.bowlsmeasure.measure.MeasureScreen
import com.jodmdia.bowlsmeasure.measure.MeasureUi
import com.jodmdia.bowlsmeasure.players.PlayerScreen
import com.jodmdia.bowlsmeasure.players.PlayerUi
import com.jodmdia.bowlsmeasure.players.PlayersScreen
import com.jodmdia.bowlsmeasure.score.AddEnd
import com.jodmdia.bowlsmeasure.score.EditEnd
import com.jodmdia.bowlsmeasure.score.ScoreActions
import com.jodmdia.bowlsmeasure.score.ScoreScreen
import com.jodmdia.bowlsmeasure.score.ScoreUi
import com.jodmdia.bowlsmeasure.settings.SettingsScreen
import com.jodmdia.bowlsmeasure.setup.SetupScreen
import com.jodmdia.bowlsmeasure.setup.SetupUi
import com.jodmdia.bowlsmeasure.share.ClubStyle
import com.jodmdia.bowlsmeasure.share.ScorecardPainter
import com.jodmdia.bowlsmeasure.share.ShareChoices

@Composable
private fun Show(dark: Boolean = false, outdoor: Boolean = false, content: @Composable () -> Unit) =
    BowlsTheme(dark, outdoor) { Surface(color = MaterialTheme.colorScheme.background, content = content) }

@Composable
private fun snack() = remember { SnackbarHostState() }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun HomePreview() = Show { HomeScreen(SampleData.running, {}, {}, {}, {}, {}, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun HomeDarkPreview() = Show(dark = true) { HomeScreen(SampleData.running, {}, {}, {}, {}, {}, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun CameraPreview() = Show { CameraScreen(CameraUi(gravity = Vec3(0.02, -0.03, 0.999), ready = true), {}, {}, {}, { Box(it.background(Color(0xFF3E6B35))) }) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PermissionPreview() = Show { PermissionScreen(false, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun MarkPreview() = Show { MeasureScreen(SampleData.measured(SampleData.draft(assigned = false, confirmed = false)), {}, {}, MeasureActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun AdjustPreview() = Show { MeasureScreen(SampleData.measured(SampleData.draft().copy(selected = 2)), {}, {}, MeasureActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun ResultPreview() = Show { MeasureScreen(SampleData.measured(), {}, {}, MeasureActions()) }

@Preview(widthDp = 1100, heightDp = 740)
@Composable
fun ResultTabletPreview() = Show { MeasureScreen(SampleData.measured(), {}, {}, MeasureActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun TooClosePreview() = Show {
    val d = SampleData.draft()
    val close = d.copy(bowls = d.bowls.map { if (it.id == 2) it.copy(mark = it.mark.copy(u = 480.0, v = 831.5)) else it })
    MeasureScreen(SampleData.measured(close), {}, {}, MeasureActions())
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PhotoGonePreview() = Show { MeasureScreen(MeasureUi.PhotoGone, {}, {}, MeasureActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun MarkEmptyPreview() = Show { MeasureScreen(SampleData.measured(HeadDraft(searched = true)), {}, {}, MeasureActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun ScorePreview() = Show { ScoreScreen(ScoreUi.Ready(SampleData.running, AppSettings()), snack(), {}, {}, {}, ScoreActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun ScoreDarkPreview() = Show(dark = true) { ScoreScreen(ScoreUi.Ready(SampleData.running, AppSettings()), snack(), {}, {}, {}, ScoreActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun ScoreOutdoorPreview() = Show(outdoor = true) { ScoreScreen(ScoreUi.Ready(SampleData.running, AppSettings(outdoor = true)), snack(), {}, {}, {}, ScoreActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun ScoreFinishedPreview() = Show { ScoreScreen(ScoreUi.Ready(SampleData.finished, AppSettings()), snack(), {}, {}, {}, ScoreActions()) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun ScoreSetsPreview() = Show { ScoreScreen(ScoreUi.Ready(SampleData.sets, AppSettings()), snack(), {}, {}, {}, ScoreActions()) }

@Preview(widthDp = 1100, heightDp = 740)
@Composable
fun ScoreTabletPreview() = Show { ScoreScreen(ScoreUi.Ready(SampleData.running, AppSettings()), snack(), {}, {}, {}, ScoreActions()) }

@Preview(widthDp = 390)
@Composable
fun AddEndPreview() = Show { Column { AddEnd(Side.A, SampleData.pairs, 10, {}, {}) } }

@Preview(widthDp = 390)
@Composable
fun EditEndPreview() = Show { Column { EditEnd(SampleData.running.card.ends[2], SampleData.pairs, {}, {}) } }

@Preview(widthDp = 390)
@Composable
fun SharePreview() = Show { ShareChoices(false, null, true, {}, {}, {}) }

/** The picture that leaves the app when the card is shared. */
@Composable
private fun SharedCard(match: SavedMatch, club: ClubStyle?) {
    val context = LocalContext.current
    Image(remember { ScorecardPainter(context, match.card, club).toBitmap(1240).asImageBitmap() }, null, Modifier.fillMaxWidth())
}

@Preview(widthDp = 600)
@Composable
fun SharedCardPreview() = SharedCard(SampleData.finished, null)

@Preview(widthDp = 600)
@Composable
fun SharedSetsPreview() = SharedCard(SampleData.sets, null)

@Preview(widthDp = 600)
@Composable
fun SharedClubCardPreview() = SharedCard(SampleData.running, ClubStyle("Riverside Bowls Club", TeamColour.GREEN, TeamColour.YELLOW, null))

@Preview(widthDp = 390, heightDp = 2000)
@Composable
fun SetupPreview() = Show { SetupScreen(SetupUi(SampleData.pairs, SampleData.players, true), {}, {}, {}, { _, _, _ -> }, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun HistoryPreview() = Show { HistoryScreen(SampleData.history(), "", snack(), {}, {}, {}, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun HistoryEmptyPreview() = Show { HistoryScreen(emptyList(), "", snack(), {}, {}, {}, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PlayersPreview() = Show { PlayersScreen(SampleData.players.map { it to Statistics.forPlayer(it.name, listOf(SampleData.finished.card)) }, snack(), {}, {}, {}) }

@Preview(widthDp = 390, heightDp = 1100)
@Composable
fun PlayerPreview() = Show { PlayerScreen(PlayerUi(SampleData.players[2], Statistics.forPlayer("Margaret Hill", listOf(SampleData.finished.card))), snack(), {}, { _, _ -> }, {}) }

@Preview(widthDp = 390, heightDp = 1900)
@Composable
fun SettingsPreview() = Show { SettingsScreen(AppSettings(), null, true, snack(), {}, {}, {}, {}, {}) }

@Preview(widthDp = 390, heightDp = 3400)
@Composable
fun GuidePreview() = Show { GuideScreen {} }

@Preview(widthDp = 390, heightDp = 844)
@Composable
fun WelcomePreview() = Show { WelcomeScreen(AppSettings(), {}, {}) }
