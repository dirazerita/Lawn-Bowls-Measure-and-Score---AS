package com.jodmdia.bowlsmeasure.track

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jodmdia.bowlsmeasure.BuildConfig
import com.jodmdia.bowlsmeasure.core.ads.AdBlock
import com.jodmdia.bowlsmeasure.core.ads.AdEvents
import com.jodmdia.bowlsmeasure.core.ads.AdFormat
import com.jodmdia.bowlsmeasure.core.ads.AdIds
import com.jodmdia.bowlsmeasure.core.ads.AdMobManager
import com.jodmdia.bowlsmeasure.core.ads.AdPlacement
import com.jodmdia.bowlsmeasure.core.ads.AdsManager
import com.jodmdia.bowlsmeasure.core.data.Clock
import com.jodmdia.bowlsmeasure.core.data.SettingsRepository
import com.jodmdia.bowlsmeasure.core.data.UsageCounters
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Work that must outlive a screen. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

/** Events carry fixed names and counts only. Never a player's name, free text or a place. */
interface Tracker {
    fun log(event: String, values: Map<String, Any> = emptyMap())

    /** Nothing is collected before this is called with true. */
    fun allow(allowed: Boolean)
}

object NoTracker : Tracker {
    override fun log(event: String, values: Map<String, Any>) = Unit
    override fun allow(allowed: Boolean) = Unit
}

private class FirebaseTracker(context: Context) : Tracker {
    private val analytics = FirebaseAnalytics.getInstance(context)
    private var allowed = false

    override fun log(event: String, values: Map<String, Any>) {
        if (!allowed) return
        val b = Bundle()
        for ((k, v) in values) if (v is Number) b.putLong(k, v.toLong()) else b.putString(k, v.toString())
        analytics.logEvent(event, b)
    }

    override fun allow(allowed: Boolean) {
        this.allowed = allowed
        analytics.setAnalyticsCollectionEnabled(allowed)
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = allowed
    }
}

/** What the user achieved. One call per success feeds the ad rules, analytics and the rating prompt. */
@Singleton
class CoreActions @Inject constructor(
    private val settings: SettingsRepository,
    private val tracker: Tracker,
    private val ads: AdsManager,
    private val reviews: ReviewPrompter,
    @AppScope private val scope: CoroutineScope,
) {
    private var inSession = 0

    fun headMeasured() = core("measure")

    fun matchCompleted() = core("match")

    /** Smaller steps that count for the ad rules only: a match started, an end recorded. */
    fun meaningful() {
        ads.policy.onMeaningfulAction()
        ads.keepFresh()
    }

    private fun core(kind: String) {
        ads.policy.onCoreAction()
        ads.keepFresh()
        reviews.onSuccess()
        inSession++
        scope.launch {
            val c = settings.updateCounters { it.copy(coreActions = it.coreActions + 1) }
            if (c.coreActions == 1) tracker.log("first_core_action", mapOf("kind" to kind))
            tracker.log("core_action_done", mapOf("kind" to kind))
        }
    }

    fun sessionEnded() {
        if (inSession > 0) tracker.log("session_core_count", mapOf("count" to inSession))
        inSession = 0
    }
}

/** When the Play rating sheet may show. Pure, so that it can be tested. */
object ReviewRule {
    const val MIN_CORE_ACTIONS = 3
    const val GAP_MS = 90L * 24 * 60 * 60 * 1000
    const val QUIET_AFTER_AD_OR_ERROR_MS = 3 * 60 * 1000L

    fun mayAsk(c: UsageCounters, now: Long, sinceTrouble: Long?, successInSession: Boolean): Boolean =
        successInSession && c.coreActions >= MIN_CORE_ACTIONS &&
            (c.lastReviewPromptAt == 0L || now - c.lastReviewPromptAt >= GAP_MS) &&
            (sinceTrouble == null || sinceTrouble >= QUIET_AFTER_AD_OR_ERROR_MS)
}

/** Asks Play to show its own rating sheet. The app adds no question before it and never filters anyone. */
@Singleton
class ReviewPrompter @Inject constructor(
    @ApplicationContext context: Context,
    private val settings: SettingsRepository,
    private val tracker: Tracker,
    private val clock: Clock,
    @AppScope private val scope: CoroutineScope,
) {
    private val manager by lazy { ReviewManagerFactory.create(context) }
    private var troubleAt: Long? = null
    private var success = false

    fun onSuccess() {
        success = true
    }

    /** An ad was shown or something went wrong. Not the moment to ask. */
    fun onAdOrError() {
        troubleAt = SystemClock.elapsedRealtime()
    }

    fun maybeAsk(activity: Activity) {
        scope.launch {
            val since = troubleAt?.let { SystemClock.elapsedRealtime() - it }
            if (!ReviewRule.mayAsk(settings.counters.first(), clock.now(), since, success)) return@launch
            manager.requestReviewFlow().addOnSuccessListener { info ->
                if (activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener
                success = false
                manager.launchReviewFlow(activity, info)
                tracker.log("review_prompt_shown")
                scope.launch { settings.updateCounters { it.copy(lastReviewPromptAt = clock.now()) } }
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object TrackingModule {

    @Provides @Singleton @AppScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Provides @Singleton
    fun tracker(@ApplicationContext context: Context): Tracker =
        if (FirebaseApp.getApps(context).isEmpty()) NoTracker else FirebaseTracker(context)

    @Provides @Singleton
    fun ads(@ApplicationContext context: Context, tracker: Tracker, @AppScope scope: CoroutineScope): AdsManager = AdMobManager(
        context,
        AdIds(
            appId = BuildConfig.AD_APP_ID,
            banner = BuildConfig.AD_BANNER_ID,
            interstitial = BuildConfig.AD_INTERSTITIAL_ID,
            native = BuildConfig.AD_NATIVE_ID,
            rewarded = BuildConfig.AD_REWARDED_ID,
        ),
        object : AdEvents {
            override fun onImpression(format: AdFormat, placement: AdPlacement) =
                tracker.log("ad_impression", mapOf("format" to format.name.lowercase(), "placement" to placement.name.lowercase()))

            override fun onBlocked(format: AdFormat, placement: AdPlacement, reason: AdBlock) = tracker.log(
                "ad_blocked_by_policy",
                mapOf("format" to format.name.lowercase(), "placement" to placement.name.lowercase(), "reason" to reason.name.lowercase()),
            )

            override fun onConsentSettled(mayMeasure: Boolean) = tracker.allow(mayMeasure)
        },
        scope,
    )
}
