package com.jodmdia.bowlsmeasure

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.jodmdia.bowlsmeasure.core.ads.AdsManager
import com.jodmdia.bowlsmeasure.core.ads.LocalAds
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.data.SettingsRepository
import com.jodmdia.bowlsmeasure.core.data.ThemeChoice
import com.jodmdia.bowlsmeasure.core.ui.BowlsTheme
import com.jodmdia.bowlsmeasure.nav.BowlsNavHost
import com.jodmdia.bowlsmeasure.track.CoreActions
import com.jodmdia.bowlsmeasure.track.ReviewPrompter
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
    /** Null until the settings are read, so the first frame already has the right theme. */
    val current: StateFlow<AppSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var counted = false

    /** Counts one launch per process start and not per rotation. */
    suspend fun countLaunch(): Pair<Int, Int>? {
        if (counted) return null
        counted = true
        val c = settings.updateCounters { it.copy(launches = it.launches + 1) }
        return c.launches to c.coreActions
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var ads: AdsManager
    @Inject lateinit var actions: CoreActions
    @Inject lateinit var reviews: ReviewPrompter

    private val app: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { app.current.value == null }

        lifecycleScope.launch {
            app.countLaunch()?.let { (launches, core) -> ads.start(this@MainActivity, launches, core) }
        }

        setContent {
            val s = app.current.collectAsStateWithLifecycle().value ?: return@setContent
            val system = isSystemInDarkTheme()
            val dark = !s.outdoor && when (s.theme) {
                ThemeChoice.SYSTEM -> system
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            BowlsTheme(dark = dark, outdoor = s.outdoor) {
                CompositionLocalProvider(LocalAds provides ads) {
                    BowlsNavHost(startWithWelcome = !s.welcomed, afterMatchSaved = ::afterMatchSaved)
                }
            }
        }
    }

    /** The one natural pause of the app: a match is complete and stored. */
    private fun afterMatchSaved() {
        val shown = ads.showInterstitial(this, com.jodmdia.bowlsmeasure.core.ads.AdMoment.MATCH_SAVED, com.jodmdia.bowlsmeasure.core.ads.AdPlacement.MATCH_SAVED)
        if (shown) reviews.onAdOrError() else reviews.maybeAsk(this)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) actions.sessionEnded()
    }
}
