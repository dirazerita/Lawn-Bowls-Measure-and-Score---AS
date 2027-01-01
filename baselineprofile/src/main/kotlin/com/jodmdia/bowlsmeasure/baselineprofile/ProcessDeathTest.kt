package com.jodmdia.bowlsmeasure.baselineprofile

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Android stops the app in the background, as it does when memory is short, and the user comes back. This
 * runs from another process, and on the shrunk build it also shows that R8 kept what the app needs.
 */
@RunWith(AndroidJUnit4::class)
class ProcessDeathTest {

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val app = "com.jodmdia.bowlsmeasure"

    private fun find(s: BySelector): UiObject2? {
        // "Pixel Launcher isn't responding" on a slow emulator covers every app.
        device.findObject(By.text("Wait"))?.click()
        return device.wait(Until.findObject(s), 20_000)
    }

    private fun onScreen() = ByteArrayOutputStream().also(device::dumpWindowHierarchy).toString()
        .let { Regex("(?:text|content-desc)=\"([^\"]+)\"").findAll(it) }.map { it.groupValues[1] }.toList()

    private fun tap(s: BySelector) {
        val o = find(s)
        assertNotNull("$s did not appear. On the screen: ${onScreen()}", o)
        o!!.click()
        device.waitForIdle()
    }

    /** Something to tap. The same name can also stand on the board, where it is plain text. */
    private fun key(text: String) = By.clickable(true).hasDescendant(By.textStartsWith(text))

    private fun launch() = inst.context.startActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(app, "$app.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
    )

    private fun pid() = device.executeShellCommand("pidof $app").trim()

    @Test
    fun theCardComesBack() {
        device.executeShellCommand("pm clear $app")
        launch()
        tap(key("Start"))
        tap(key("New match"))
        tap(key("Start match"))
        tap(key("Team 1"))
        tap(By.desc("3 shots"))
        val row = By.desc("End 1, Team 1 scored 3. Team 1 3, Team 2 0")
        assertNotNull("the end is on the card", find(row))

        val before = pid()
        device.pressHome()
        Thread.sleep(2_000)
        device.executeShellCommand("am kill $app")
        Thread.sleep(1_000)
        assertEquals("the app still runs", "", pid())
        launch()
        assertNotNull("the same card is open again", find(row))
        assertNotEquals(before, pid())
    }
}
