package com.jodmdia.bowlsmeasure.nav

import kotlinx.serialization.Serializable

/** Id that stands for "no match" in a route. */
const val NO_MATCH = -1L

@Serializable data object HomeRoute

@Serializable data object WelcomeRoute

/** @property matchId the match that gets the shots, or [NO_MATCH] */
@Serializable data class CameraRoute(val matchId: Long = NO_MATCH)

@Serializable data class MeasureRoute(val photoId: String, val matchId: Long = NO_MATCH)

/** @property matchId the match to edit, or [NO_MATCH] for a new one */
@Serializable data class SetupRoute(val matchId: Long = NO_MATCH)

@Serializable data class ScoreRoute(val matchId: Long)

@Serializable data object HistoryRoute

@Serializable data object PlayersRoute

@Serializable data class PlayerRoute(val playerId: Long)

@Serializable data object SettingsRoute

@Serializable data object GuideRoute
