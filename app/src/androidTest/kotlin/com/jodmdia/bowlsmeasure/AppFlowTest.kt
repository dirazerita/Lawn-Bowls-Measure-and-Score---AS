package com.jodmdia.bowlsmeasure

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.regex.Pattern
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/** The app as a user has it: the real activity, database, camera, ads and consent code. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class AppFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context: Context = inst.targetContext
    private val device = UiDevice.getInstance(inst)

    private fun shell(command: String): String = device.executeShellCommand(command)

/** False too while the activity is still starting and has no content. */
    private fun exists(m: SemanticsMatcher) = try {
        compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    } catch (_: IllegalStateException) {
        false
    }

    /** Every text in the front window, for the message of a failed test. */
    private fun onScreen() = ByteArrayOutputStream().also(device::dumpWindowHierarchy).toString()
        .let { Regex("(?:text|content-desc|package)=\"([^\"]+)\"").findAll(it) }.map { it.groupValues[1] }.distinct().toList()

    private fun waitFor(m: SemanticsMatcher, ms: Long = 20_000) = try {
        compose.waitUntil(ms) { exists(m) }
    } catch (_: ComposeTimeoutException) {
        fail("${m.description} did not appear. On the screen: ${onScreen()}")
    }

    private fun appears(what: String, s: BySelector, ms: Long) {
        // Compose draws new frames only while its own test clock runs, so the wait has to go through it.
        try {
            compose.waitUntil(ms) { device.hasObject(s) }
        } catch (_: ComposeTimeoutException) {
            fail("$what did not appear. On the screen: ${onScreen()}")
        }
    }

    /** The row may be below the edge of the screen. */
    private fun press(node: SemanticsNodeInteraction) {
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    private fun tap(text: String) {
        val m = hasText(text, substring = true) and hasClickAction()
        waitFor(m)
        press(compose.onAllNodes(m).onFirst())
    }

    private fun tapIcon(label: String) {
        val m = hasContentDescription(label) and hasClickAction()
        waitFor(m)
        press(compose.onAllNodes(m).onFirst())
    }

    companion object {
        /** Before the app starts, so that no ad is loaded that could cover the page in the first test. */
        @BeforeClass
        @JvmStatic
        fun noNetwork() {
            val d = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            d.executeShellCommand("svc wifi disable")
            d.executeShellCommand("svc data disable")
            val end = SystemClock.uptimeMillis() + 30_000
            while (network() != null && SystemClock.uptimeMillis() < end) Thread.sleep(200)
            // The emulator of Android 8 keeps its network whatever a shell command says.
            if (Build.VERSION.SDK_INT >= 30) assertNull("there is still a network", network())
        }

        private fun network() = InstrumentationRegistry.getInstrumentation().targetContext.getSystemService(ConnectivityManager::class.java).activeNetwork
    }

    @Before
    fun home() {
        device.setOrientationNatural()
        waitFor(hasText("New match", substring = true) or hasText("Start"))
        if (exists(hasText("Start") and hasClickAction())) tap("Start")
        waitFor(hasText("New match", substring = true))
    }

    @After
    fun restore() {
        shell("svc wifi enable")
        shell("svc data enable")
        device.setOrientationNatural()
        device.unfreezeRotation()
    }

    private fun startMatch() {
        tap("New match")
        tap("Start match")
        waitFor(hasText("No ends yet", substring = true))
    }

    private fun end(team: String, shots: Int) {
        tap(team)
        tapIcon(if (shots == 1) "1 shot" else "$shots shots")
        compose.waitUntil(10_000) { !exists(hasText("Measure this head")) }
    }

    /** The whole card from the first tap to the list of past matches, without any network. */
    @Test
    fun a_matchWithoutNetwork() {
        startMatch()
        repeat(6) { end("Team 1", 3) }
        end("Team 2", 1)
        end("Team 1", 3)
        waitFor(hasText("Team 1 won 21 to 1", substring = true))
        val offline = network() == null
        tap("Save and close")
        if (!offline) {
            // With a network, Google's test ad may show here. Close it as a user would.
            compose.waitUntil(20_000) { device.hasObject(By.text("Test Ad")) || exists(hasText("Past matches", substring = true)) }
            if (device.hasObject(By.text("Test Ad"))) {
                Log.i("AppFlowTest", "RESULT Google's test ad showed after the match was saved")
                // The close button comes a moment after the ad.
                val close = device.wait(Until.findObject(By.desc("Close")), 10_000) ?: device.findObject(By.text("Close"))
                if (close != null) close.click() else device.pressBack()
            }
        }
        waitFor(hasText("Past matches", substring = true))
        tap("Past matches")
        waitFor(hasText("21", substring = true))
        if (offline) assertNull("the network came back", network())
        Log.i("AppFlowTest", "RESULT the match ran " + if (offline) "without any network" else "with a network")
    }

    @Test
    fun b_rotationAndRecreateKeepTheCard() {
        startMatch()
        end("Team 1", 2)
        waitFor(hasContentDescription("End 1, Team 1 scored 2. Team 1 2, Team 2 0"))
        device.setOrientationLandscape()
        compose.waitForIdle()
        waitFor(hasContentDescription("End 1, Team 1 scored 2. Team 1 2, Team 2 0"))
        device.setOrientationNatural()
        compose.activityRule.scenario.recreate()
        waitFor(hasContentDescription("End 1, Team 1 scored 2. Team 1 2, Team 2 0"))
        // Change the end, delete it, and bring it back.
        tapIcon("End 1, Team 1 scored 2. Team 1 2, Team 2 0")
        tap("Delete this end")
        waitFor(hasText("No ends yet", substring = true))
        tapIcon("Undo")
        waitFor(hasContentDescription("End 1, Team 1 scored 2. Team 1 2, Team 2 0"))
    }

    @Test
    fun c_deniedCameraLeavesTheScorecard() {
        assumeTrue("the camera is already allowed", shell("dumpsys package ${context.packageName}").substringAfter("runtime permissions").contains("CAMERA: granted=false") || !granted())
        tap("Measure")
        tap("Allow the camera")
        // Android names this button in different ways from version to version.
        val deny = device.wait(Until.findObject(By.res(Pattern.compile(".*permission_deny_button"))), 10_000)
            ?: device.wait(Until.findObject(By.text(Pattern.compile("(?i)(don.t allow|deny)"))), 10_000)
        if (deny == null) fail("Android's own question did not appear. On the screen: ${onScreen()}")
        deny!!.click()
        waitFor(hasText("Not now, use the scorecard only"))
        tap("Not now")
        waitFor(hasText("New match", substring = true))
        startMatch()
        end("Team 2", 1)
    }

    private fun granted() = context.checkSelfPermission(Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun galleryCount() = shell("content query --uri content://media/external/images/media --projection _id").lines().count { it.startsWith("Row:") }

    /** Needs the emulator's gravity set to "flat": `adb emu sensor set acceleration 0:0:9.81`. */
    @Test
    fun d_photoIsPrivateAndGoesAway() {
        shell("pm grant ${context.packageName} ${Manifest.permission.CAMERA}")
        val folder = File(context.cacheDir, "measure")
        val before = galleryCount()
        tap("Measure")
        // The bubble never rests, so these steps look from outside and do not wait for the page to be idle.
        Configurator.getInstance().waitForIdleTimeout = 0
        appears("the shutter", By.desc("Take the photo"), 30_000)
        appears("the level sign", By.textStartsWith("Level. Take the photo."), 30_000)
        val warm = SystemClock.uptimeMillis() + 3_000
        compose.waitUntil(10_000) { SystemClock.uptimeMillis() > warm }
        device.findObject(By.desc("Take the photo").enabled(true)).click()
        appears("the marking page", By.text("Mark the head"), 60_000)
        assertTrue("the photo is in the private cache", folder.listFiles().orEmpty().any { it.name.endsWith(".jpg") })

        val photo = SemanticsMatcher("photo") { it.config.getOrNull(SemanticsProperties.TestTag) == "photo" }
        waitFor(photo, 60_000)
        // The picture of the emulator has no head in it, so mark one by hand.
        compose.waitUntil(60_000) { !exists(hasText("Looking for the jack", substring = true)) }
        if (exists(hasText("Start again", substring = true))) tap("Start again")
        fun tapPhoto(x: Float, y: Float) = compose.onNode(photo).performTouchInput { down(center.copy(x = width * x, y = height * y)); up() }
        tapPhoto(0.5f, 0.5f)
        waitFor(hasText("Jack"))
        tapPhoto(0.3f, 0.3f)
        waitFor(hasText("Bowl"))
        device.pressBack()
        waitFor(hasText("New match", substring = true))
        compose.waitUntil("the photo is still there", 10_000) { folder.listFiles().orEmpty().isEmpty() }
        assertEquals("the gallery got a picture", before, galleryCount())
    }

    @Test
    fun e_everyPageOpens() {
        for ((page, sign) in listOf("Players" to "Players", "Guide" to "How to hold the phone", "Settings" to "Measuring", "Past matches" to "Past matches")) {
            tap(page)
            waitFor(hasText(sign, substring = true))
            waitFor(hasContentDescription("Back") and hasClickAction())
            tapIcon("Back")
            waitFor(hasText("New match", substring = true))
        }
    }
}
