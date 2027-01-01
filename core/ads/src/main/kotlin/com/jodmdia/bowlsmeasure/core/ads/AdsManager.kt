package com.jodmdia.bowlsmeasure.core.ads

import android.app.Activity
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Placement names, as they appear in analytics. */
enum class AdPlacement { SCORECARD_BANNER, MATCH_SAVED, HISTORY_NATIVE, CLUB_PDF }

data class AdIds(
    val appId: String,
    val banner: String,
    val interstitial: String,
    val native: String,
    val rewarded: String,
)

data class AdsState(
    /** UMP allows requests and the SDK has started. */
    val ready: Boolean = false,
    /** UMP says that the app must offer a way back to the consent form. */
    val privacyOptionsRequired: Boolean = false,
)

enum class RewardResult {
    EARNED,

    /** Closed before the reward. */
    NOT_EARNED,

    /** No ad was there. The app carries on without it. */
    UNAVAILABLE,
}

/** Receives what analytics needs, so that this module does not know Firebase. */
interface AdEvents {
    fun onImpression(format: AdFormat, placement: AdPlacement) = Unit
    fun onBlocked(format: AdFormat, placement: AdPlacement, reason: AdBlock) = Unit

    /** Consent is settled for this session. */
    fun onConsentSettled(mayMeasure: Boolean) = Unit
}

/** All that the rest of the app may do with ads. */
interface AdsManager {
    val state: StateFlow<AdsState>
    val policy: AdPolicy

    /** Call once per launch with the visible activity. Asks for consent first and starts ads only after it. */
    fun start(activity: Activity, launchNumber: Int, coreActionsEver: Int)

    fun showPrivacyOptions(activity: Activity, onClosed: (error: Boolean) -> Unit)

    /** Loads full-screen ads again that are missing or too old. Cheap to call after any user action. */
    fun keepFresh() = Unit

    /** Shows an interstitial if the policy allows it and one is loaded. Never waits. @return true when one was shown */
    fun showInterstitial(activity: Activity, moment: AdMoment, placement: AdPlacement): Boolean

    suspend fun showRewarded(activity: Activity, placement: AdPlacement): RewardResult
}

/** For tests, previews and the time before consent. Shows nothing and never waits. */
class NoOpAdsManager : AdsManager {
    override val state: StateFlow<AdsState> = MutableStateFlow(AdsState())
    override val policy = AdPolicy { 0L }
    override fun start(activity: Activity, launchNumber: Int, coreActionsEver: Int) = Unit
    override fun showPrivacyOptions(activity: Activity, onClosed: (error: Boolean) -> Unit) = onClosed(false)
    override fun showInterstitial(activity: Activity, moment: AdMoment, placement: AdPlacement) = false
    override suspend fun showRewarded(activity: Activity, placement: AdPlacement) = RewardResult.UNAVAILABLE
}

val LocalAds = staticCompositionLocalOf<AdsManager> { NoOpAdsManager() }
