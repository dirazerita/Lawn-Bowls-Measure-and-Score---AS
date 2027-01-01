package com.jodmdia.bowlsmeasure.core.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * AdMob through the GMA Next-Gen SDK. Nothing is requested until UMP says `canRequestAds()`.
 * The SDK calls back on its own threads, so every callback returns to the main thread first.
 */
class AdMobManager(
    context: Context,
    internal val ids: AdIds,
    internal val events: AdEvents,
    private val scope: CoroutineScope,
) : AdsManager {

    private val app = context.applicationContext
    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(app)
    private val started = AtomicBoolean(false)
    private val _state = MutableStateFlow(AdsState())
    override val state: StateFlow<AdsState> = _state.asStateFlow()
    override val policy = AdPolicy(SystemClock::elapsedRealtime)

    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var interstitialAt = 0L
    private var rewardedAt = 0L
    private var loadingInterstitial = false
    private var loadingRewarded = false

    override fun start(activity: Activity, launchNumber: Int, coreActionsEver: Int) {
        policy.startSession(launchNumber, coreActionsEver)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.i(TAG, "Consent form: ${error.message}")
                    afterConsent()
                }
            },
            { error ->
                // Usually no connection. Consent from an earlier session still counts.
                Log.i(TAG, "Consent info: ${error.message}")
                afterConsent()
            },
        )
        // Consent from the last session is enough to begin at once.
        if (consent.canRequestAds()) afterConsent()
    }

    private fun afterConsent() {
        _state.update {
            it.copy(
                privacyOptionsRequired = consent.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
            )
        }
        val allowed = consent.canRequestAds()
        events.onConsentSettled(allowed)
        if (!allowed || !started.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            MobileAds.initialize(app, InitializationConfig.Builder(ids.appId).build()) {}
            launch(Dispatchers.Main) {
                _state.update { it.copy(ready = true) }
                loadInterstitial()
                loadRewarded()
            }
        }
    }

    override fun showPrivacyOptions(activity: Activity, onClosed: (error: Boolean) -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            events.onConsentSettled(consent.canRequestAds())
            onClosed(error != null)
        }
    }

    override fun keepFresh() {
        if (interstitial != null && policy.isStale(interstitialAt)) interstitial = null
        if (rewarded != null && policy.isStale(rewardedAt)) rewarded = null
        loadInterstitial()
        loadRewarded()
    }

    private fun loadInterstitial() {
        if (interstitial != null || loadingInterstitial || !_state.value.ready) return
        loadingInterstitial = true
        InterstitialAd.load(
            AdRequest.Builder(ids.interstitial).build(),
            object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) = onMain { interstitial = ad; interstitialAt = SystemClock.elapsedRealtime(); loadingInterstitial = false }
                override fun onAdFailedToLoad(adError: LoadAdError) = onMain {
                    Log.i(TAG, "Interstitial: ${adError.message}")
                    loadingInterstitial = false
                }
            },
        )
    }

    override fun showInterstitial(activity: Activity, moment: AdMoment, placement: AdPlacement): Boolean {
        policy.interstitialBlock(moment)?.let {
            events.onBlocked(AdFormat.INTERSTITIAL, placement, it)
            return false
        }
        keepFresh()
        val ad = interstitial
        if (ad == null || activity.isFinishing) {
            return false
        }
        interstitial = null
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdImpression() = onMain { events.onImpression(AdFormat.INTERSTITIAL, placement) }
            override fun onAdDismissedFullScreenContent() = onMain { loadInterstitial() }
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = onMain {
                Log.i(TAG, "Interstitial: ${fullScreenContentError.message}")
                loadInterstitial()
            }
        }
        policy.onFullScreenShown(AdFormat.INTERSTITIAL)
        ad.show(activity)
        return true
    }

    private fun loadRewarded() {
        if (rewarded != null || loadingRewarded || !_state.value.ready) return
        loadingRewarded = true
        RewardedAd.load(
            AdRequest.Builder(ids.rewarded).build(),
            object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(ad: RewardedAd) = onMain { rewarded = ad; rewardedAt = SystemClock.elapsedRealtime(); loadingRewarded = false }
                override fun onAdFailedToLoad(adError: LoadAdError) = onMain {
                    Log.i(TAG, "Rewarded: ${adError.message}")
                    loadingRewarded = false
                }
            },
        )
    }

    override suspend fun showRewarded(activity: Activity, placement: AdPlacement): RewardResult {
        policy.rewardedBlock()?.let {
            events.onBlocked(AdFormat.REWARDED, placement, it)
            return RewardResult.UNAVAILABLE
        }
        keepFresh()
        val ad = rewarded
        if (ad == null || activity.isFinishing) {
            return RewardResult.UNAVAILABLE
        }
        rewarded = null
        return suspendCancellableCoroutine { waiting ->
            var earned = false
            fun finish(result: RewardResult) {
                loadRewarded()
                if (waiting.isActive) waiting.resume(result)
            }
            ad.adEventCallback = object : RewardedAdEventCallback {
                override fun onAdImpression() = onMain { events.onImpression(AdFormat.REWARDED, placement) }
                override fun onAdDismissedFullScreenContent() = onMain {
                    finish(if (earned) RewardResult.EARNED else RewardResult.NOT_EARNED)
                }
                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = onMain {
                    Log.i(TAG, "Rewarded: ${fullScreenContentError.message}")
                    finish(RewardResult.UNAVAILABLE)
                }
            }
            policy.onFullScreenShown(AdFormat.REWARDED)
            ad.show(activity) { onMain { earned = true } }
        }
    }

    internal fun onMain(block: () -> Unit) {
        scope.launch(Dispatchers.Main) { block() }
    }

    private companion object {
        const val TAG = "AdMobManager"
    }
}
