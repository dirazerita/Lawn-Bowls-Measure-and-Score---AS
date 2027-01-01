package com.jodmdia.bowlsmeasure.core.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdPolicyTest {

    private var now = 10_000_000L
    private val minute = 60_000L

    /** A user who knows the app: fourth launch, core task done before. */
    private fun policy(launch: Int = 4, core: Int = 1) = AdPolicy { now }.apply { startSession(launch, core) }

    private fun AdPolicy.saved() = interstitialBlock(AdMoment.MATCH_SAVED)

    @Test
    fun `an interstitial may follow a saved match`() = assertNull(policy().saved())

    @Test
    fun `no interstitial on launch, exit, back or a single measurement`() {
        for (m in AdMoment.entries - AdMoment.MATCH_SAVED) {
            assertEquals(m.name, AdBlock.WRONG_MOMENT, policy().interstitialBlock(m))
        }
    }

    @Test
    fun `no interstitial in the middle of a task`() {
        val p = policy()
        p.onTaskStarted()
        assertEquals(AdBlock.TASK_RUNNING, p.saved())
        p.onTaskStarted()
        p.onTaskEnded()
        assertEquals("one of two tasks still runs", AdBlock.TASK_RUNNING, p.saved())
        p.onTaskEnded()
        assertNull(p.saved())
    }

    @Test
    fun `a stray end of a task does not hide the next one`() {
        val p = policy()
        p.onTaskEnded()
        p.onTaskStarted()
        assertEquals(AdBlock.TASK_RUNNING, p.saved())
    }

    @Test
    fun `at most one interstitial in six minutes`() {
        val p = policy()
        p.onFullScreenShown(AdFormat.INTERSTITIAL)
        repeat(5) { p.onMeaningfulAction() }
        now += 6 * minute - 1
        assertEquals(AdBlock.TOO_SOON, p.saved())
        now += 1
        assertNull(p.saved())
    }

    @Test
    fun `two meaningful actions must lie between interstitials`() {
        val p = policy()
        p.onFullScreenShown(AdFormat.INTERSTITIAL)
        now += 30 * minute
        assertEquals(AdBlock.BACK_TO_BACK, p.saved())
        p.onMeaningfulAction()
        assertEquals(AdBlock.TOO_FEW_ACTIONS, p.saved())
        p.onMeaningfulAction()
        assertNull(p.saved())
    }

    @Test
    fun `never two full-screen ads in a row, whatever the formats`() {
        for (first in listOf(AdFormat.INTERSTITIAL, AdFormat.REWARDED, AdFormat.APP_OPEN)) {
            val p = policy()
            p.onFullScreenShown(first)
            now += 60 * minute
            assertEquals(AdBlock.BACK_TO_BACK, p.saved())
            assertEquals(AdBlock.BACK_TO_BACK, p.rewardedBlock())
            assertEquals(AdBlock.BACK_TO_BACK, p.appOpenBlock(awayMs = 40 * minute, adAgeMs = 0))
        }
    }

    @Test
    fun `no full-screen ad before the core task was done once`() {
        val p = policy(launch = 1, core = 0)
        assertEquals(AdBlock.NO_CORE_ACTION_YET, p.saved())
        assertEquals(AdBlock.NO_CORE_ACTION_YET, p.rewardedBlock())
        assertEquals(AdBlock.NO_CORE_ACTION_YET, policy(launch = 9, core = 0).appOpenBlock(40 * minute, 0))
        p.onCoreAction()
        assertNull(p.saved())
        assertNull(p.rewardedBlock())
    }

    @Test
    fun `app open needs thirty minutes away`() {
        assertEquals(AdBlock.NOT_AWAY_LONG_ENOUGH, policy().appOpenBlock(30 * minute - 1, 0))
        assertNull(policy().appOpenBlock(30 * minute, 0))
    }

    @Test
    fun `app open never on the first three launches`() {
        for (n in 1..3) assertEquals(AdBlock.EARLY_LAUNCH, policy(launch = n).appOpenBlock(40 * minute, 0))
        assertNull(policy(launch = 4).appOpenBlock(40 * minute, 0))
    }

    @Test
    fun `app open never over a running task`() {
        val p = policy()
        p.onTaskStarted()
        assertEquals(AdBlock.TASK_RUNNING, p.appOpenBlock(40 * minute, 0))
    }

    @Test
    fun `app open ads expire after four hours`() {
        assertNull(policy().appOpenBlock(300 * minute, 240 * minute))
        assertEquals(AdBlock.AD_TOO_OLD, policy().appOpenBlock(300 * minute, 240 * minute + 1))
    }

    @Test
    fun `a loaded ad is replaced before Google drops it after an hour`() {
        assertFalse(AdPolicy { 54 * minute }.isStale(0))
        assertTrue(AdPolicy { 55 * minute }.isStale(0))
    }

    @Test
    fun `a rewarded ad needs only one action since the last ad`() {
        val p = policy()
        p.onFullScreenShown(AdFormat.INTERSTITIAL)
        p.onMeaningfulAction()
        assertNull(p.rewardedBlock())
    }

    @Test
    fun `layout limits are the ones in the plan`() {
        assertEquals(8, AdPolicy.NATIVE_EVERY)
        assertTrue(AdPolicy.BANNER_GAP_DP >= 16)
    }
}
