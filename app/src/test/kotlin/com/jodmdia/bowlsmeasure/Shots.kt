package com.jodmdia.bowlsmeasure

import androidx.compose.runtime.Composable
import com.jodmdia.bowlsmeasure.preview.*

/** One screen in one state. The list feeds the screenshot tests and the accessibility tests. */
class Shot(val name: String, val w: Int = 390, val h: Int = 844, val fontScale: Float = 1f, val region: String = "en-rGB", val content: @Composable () -> Unit) {
    override fun toString() = name

    /** Robolectric wants the region before the size. */
    val qualifiers get() = "$region-w${w}dp-h${h}dp-${if (w > h) "land" else "port"}-hdpi"
}

object Shots {
    val all = listOf(
        Shot("home") { HomePreview() },
        Shot("home_dark") { HomeDarkPreview() },
        Shot("home_font200", fontScale = 2f) { HomePreview() },
        Shot("camera") { CameraPreview() },
        Shot("camera_font200", fontScale = 2f) { CameraPreview() },
        Shot("camera_permission") { PermissionPreview() },
        Shot("mark_empty") { MarkEmptyPreview() },
        Shot("mark") { MarkPreview() },
        Shot("adjust") { AdjustPreview() },
        Shot("result") { ResultPreview() },
        Shot("result_font200", fontScale = 2f) { ResultPreview() },
        Shot("result_small", w = 320, h = 568) { ResultPreview() },
        Shot("result_tablet", w = 1100, h = 740) { ResultTabletPreview() },
        Shot("too_close") { TooClosePreview() },
        Shot("photo_gone") { PhotoGonePreview() },
        Shot("score") { ScorePreview() },
        Shot("score_dark") { ScoreDarkPreview() },
        Shot("score_outdoor") { ScoreOutdoorPreview() },
        Shot("score_font200", fontScale = 2f) { ScorePreview() },
        Shot("score_small", w = 320, h = 568) { ScorePreview() },
        Shot("score_finished") { ScoreFinishedPreview() },
        Shot("score_sets") { ScoreSetsPreview() },
        Shot("score_landscape", w = 844, h = 390) { ScorePreview() },
        Shot("score_tablet", w = 1100, h = 740) { ScoreTabletPreview() },
        Shot("end_add", h = 620) { AddEndPreview() },
        Shot("end_edit", h = 900) { EditEndPreview() },
        Shot("share", h = 560) { SharePreview() },
        Shot("shared_card", w = 600, h = 700) { SharedCardPreview() },
        Shot("shared_sets", w = 600, h = 760) { SharedSetsPreview() },
        Shot("shared_club", w = 600, h = 760) { SharedClubCardPreview() },
        Shot("setup", h = 2000) { SetupPreview() },
        Shot("setup_font200", h = 1600, fontScale = 2f) { SetupPreview() },
        Shot("history") { HistoryPreview() },
        Shot("history_empty") { HistoryEmptyPreview() },
        Shot("players") { PlayersPreview() },
        Shot("player", h = 1100) { PlayerPreview() },
        Shot("settings", h = 1900) { SettingsPreview() },
        Shot("guide_gb", h = 3400) { GuidePreview() },
        Shot("guide_au", h = 3400, region = "en-rAU") { GuidePreview() },
        Shot("welcome") { WelcomePreview() },
        Shot("welcome_font200", fontScale = 2f) { WelcomePreview() },
        Shot("home_tablet", w = 1100, h = 740) { HomePreview() },
    )
}
