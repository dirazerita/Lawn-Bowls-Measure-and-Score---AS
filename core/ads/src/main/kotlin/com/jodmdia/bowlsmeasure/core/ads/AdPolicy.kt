package com.jodmdia.bowlsmeasure.core.ads

/** What just happened when a full-screen ad is considered. */
enum class AdMoment {
    APP_LAUNCH,
    APP_EXIT,
    BACK_PRESSED,
    SINGLE_MEASUREMENT,
    MATCH_SAVED,
}

enum class AdFormat { BANNER, NATIVE, INTERSTITIAL, REWARDED, APP_OPEN }

/** Why an ad was held back. The name goes into the `ad_blocked_by_policy` event. */
enum class AdBlock {
    WRONG_MOMENT,
    TASK_RUNNING,
    NO_CORE_ACTION_YET,
    TOO_SOON,
    TOO_FEW_ACTIONS,
    BACK_TO_BACK,
    EARLY_LAUNCH,
    NOT_AWAY_LONG_ENOUGH,
    AD_TOO_OLD,
}

/**
 * Every limit on full-screen ads, in one place and without any Android or AdMob code.
 *
 * @param now milliseconds from a clock that never jumps back, for example time since boot
 */
class AdPolicy(private val now: () -> Long) {

    private var launchNumber = 1
    private var coreActionsEver = 0
    private var lastInterstitialAt: Long? = null
    private var lastFullScreenAt: Long? = null
    private var actionsSinceFullScreen = 0
    private var runningTasks = 0

    /** @param launchNumber 1 for the very first start of the app */
    fun startSession(launchNumber: Int, coreActionsEver: Int) {
        this.launchNumber = launchNumber
        this.coreActionsEver = maxOf(this.coreActionsEver, coreActionsEver)
    }

    /** Something the user meant to do: an end recorded, a match started, a head measured. Not a tap or a scroll. */
    fun onMeaningfulAction() {
        actionsSinceFullScreen++
    }

    /** The user finished the core task: a head measured or a match completed. */
    fun onCoreAction() {
        coreActionsEver++
        onMeaningfulAction()
    }

    /** Between these two calls the user is in the middle of something: camera, marking, setup. */
    fun onTaskStarted() {
        runningTasks++
    }

    fun onTaskEnded() {
        runningTasks = (runningTasks - 1).coerceAtLeast(0)
    }

    fun onFullScreenShown(format: AdFormat) {
        val t = now()
        lastFullScreenAt = t
        if (format == AdFormat.INTERSTITIAL) lastInterstitialAt = t
        actionsSinceFullScreen = 0
    }

    /** Null means "go ahead". */
    fun interstitialBlock(moment: AdMoment): AdBlock? = when {
        moment != AdMoment.MATCH_SAVED -> AdBlock.WRONG_MOMENT
        runningTasks > 0 -> AdBlock.TASK_RUNNING
        coreActionsEver == 0 -> AdBlock.NO_CORE_ACTION_YET
        lastInterstitialAt?.let { now() - it < INTERSTITIAL_GAP_MS } == true -> AdBlock.TOO_SOON
        lastFullScreenAt != null && actionsSinceFullScreen == 0 -> AdBlock.BACK_TO_BACK
        lastFullScreenAt != null && actionsSinceFullScreen < MIN_ACTIONS -> AdBlock.TOO_FEW_ACTIONS
        else -> null
    }

    /** The user asked for this one, so only the limits that hold for every full-screen ad apply. */
    fun rewardedBlock(): AdBlock? = when {
        coreActionsEver == 0 -> AdBlock.NO_CORE_ACTION_YET
        lastFullScreenAt != null && actionsSinceFullScreen == 0 -> AdBlock.BACK_TO_BACK
        else -> null
    }

    /**
     * v1.0 has no app open placement. The rule stands here so that a later version cannot add one without it.
     */
    fun appOpenBlock(awayMs: Long, adAgeMs: Long): AdBlock? = when {
        launchNumber <= LAUNCHES_WITHOUT_APP_OPEN -> AdBlock.EARLY_LAUNCH
        awayMs < MIN_AWAY_MS -> AdBlock.NOT_AWAY_LONG_ENOUGH
        runningTasks > 0 -> AdBlock.TASK_RUNNING
        coreActionsEver == 0 -> AdBlock.NO_CORE_ACTION_YET
        adAgeMs > MAX_APP_OPEN_AGE_MS -> AdBlock.AD_TOO_OLD
        lastFullScreenAt != null && actionsSinceFullScreen == 0 -> AdBlock.BACK_TO_BACK
        else -> null
    }

    /** Google drops a full-screen ad an hour after it was loaded. A match lasts longer than that. */
    fun isStale(loadedAt: Long): Boolean = now() - loadedAt >= MAX_LOADED_AGE_MS

    companion object {
        private const val MINUTE = 60_000L
        const val INTERSTITIAL_GAP_MS = 6 * MINUTE
        const val MIN_ACTIONS = 2
        const val MIN_AWAY_MS = 30 * MINUTE
        const val MAX_APP_OPEN_AGE_MS = 240 * MINUTE
        const val MAX_LOADED_AGE_MS = 55 * MINUTE
        const val LAUNCHES_WITHOUT_APP_OPEN = 3

        /** A native ad takes the place after every this many rows of the history. */
        const val NATIVE_EVERY = 8

        /** Space between a banner and the nearest control, in dp. */
        const val BANNER_GAP_DP = 16
    }
}
