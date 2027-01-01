package com.jodmdia.bowlsmeasure.nav

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.jodmdia.bowlsmeasure.camera.CameraRouteScreen
import com.jodmdia.bowlsmeasure.core.ads.LocalAds
import com.jodmdia.bowlsmeasure.guide.GuideScreen
import com.jodmdia.bowlsmeasure.guide.WelcomeRouteScreen
import com.jodmdia.bowlsmeasure.history.HistoryRouteScreen
import com.jodmdia.bowlsmeasure.home.HomeRouteScreen
import com.jodmdia.bowlsmeasure.measure.MeasureRouteScreen
import com.jodmdia.bowlsmeasure.players.PlayerRouteScreen
import com.jodmdia.bowlsmeasure.players.PlayersRouteScreen
import com.jodmdia.bowlsmeasure.score.ScoreRouteScreen
import com.jodmdia.bowlsmeasure.settings.SettingsRouteScreen
import com.jodmdia.bowlsmeasure.setup.SetupRouteScreen

/** Full-screen ads stay away while a screen that calls this is open. */
@Composable
fun RunningTask() {
    if (LocalInspectionMode.current) return
    val policy = LocalAds.current.policy
    DisposableEffect(policy) {
        policy.onTaskStarted()
        onDispose { policy.onTaskEnded() }
    }
}

@Composable
fun BowlsNavHost(startWithWelcome: Boolean, afterMatchSaved: () -> Unit, nav: NavHostController = rememberNavController()) {
    // A quick second tap on Back must not take Home away as well and leave an empty page.
    val back: () -> Unit = { if (nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED && nav.previousBackStackEntry != null) nav.popBackStack() }
    // A start that is fixed for the life of this host. Finishing the welcome page navigates on its own.
    val start: Any = androidx.compose.runtime.saveable.rememberSaveable { startWithWelcome }.let { if (it) WelcomeRoute else HomeRoute }

    Surface(color = MaterialTheme.colorScheme.background) {
        NavHost(nav, startDestination = start, modifier = Modifier, enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
            composable<WelcomeRoute> {
                WelcomeRouteScreen(onDone = { nav.navigate(HomeRoute) { popUpTo<WelcomeRoute> { inclusive = true } } })
            }
            composable<HomeRoute> {
                HomeRouteScreen(
                    onMeasure = { nav.navigate(CameraRoute()) },
                    onNewMatch = { nav.navigate(SetupRoute()) },
                    onOpenMatch = { nav.navigate(ScoreRoute(it)) },
                    onHistory = { nav.navigate(HistoryRoute) },
                    onPlayers = { nav.navigate(PlayersRoute) },
                    onGuide = { nav.navigate(GuideRoute) },
                    onSettings = { nav.navigate(SettingsRoute) },
                )
            }
            composable<CameraRoute> { entry ->
                val route = entry.toRoute<CameraRoute>()
                CameraRouteScreen(
                    onBack = back,
                    onPhoto = { id -> nav.navigate(MeasureRoute(id, route.matchId)) { popUpTo<CameraRoute> { inclusive = true } } },
                    onGuide = { nav.navigate(GuideRoute) },
                )
            }
            composable<MeasureRoute> { entry ->
                val route = entry.toRoute<MeasureRoute>()
                MeasureRouteScreen(
                    onBack = back,
                    onRetake = { nav.navigate(CameraRoute(route.matchId)) { popUpTo<MeasureRoute> { inclusive = true } } },
                    onOpenMatch = { id ->
                        // Coming from the scorecard, go back to it. Coming from Home, open it.
                        if (!nav.popBackStack(ScoreRoute(id), inclusive = false)) {
                            nav.navigate(ScoreRoute(id)) { popUpTo<HomeRoute>() }
                        }
                    },
                )
            }
            composable<SetupRoute> {
                SetupRouteScreen(
                    onBack = back,
                    onStarted = { id -> nav.navigate(ScoreRoute(id)) { popUpTo<SetupRoute> { inclusive = true } } },
                )
            }
            composable<ScoreRoute> { entry ->
                val id = entry.toRoute<ScoreRoute>().matchId
                ScoreRouteScreen(
                    onBack = back,
                    onEdit = { nav.navigate(SetupRoute(id)) },
                    onMeasure = { nav.navigate(CameraRoute(id)) },
                    onSaved = {
                        nav.popBackStack<HomeRoute>(inclusive = false)
                        afterMatchSaved()
                    },
                )
            }
            composable<HistoryRoute> { HistoryRouteScreen(onBack = back, onOpen = { nav.navigate(ScoreRoute(it)) }, onNewMatch = { nav.navigate(SetupRoute()) }) }
            composable<PlayersRoute> { PlayersRouteScreen(onBack = back, onOpen = { nav.navigate(PlayerRoute(it)) }) }
            composable<PlayerRoute> { PlayerRouteScreen(onBack = back) }
            composable<SettingsRoute> { SettingsRouteScreen(onBack = back) }
            composable<GuideRoute> { GuideScreen(onBack = back) }
        }
    }
}
