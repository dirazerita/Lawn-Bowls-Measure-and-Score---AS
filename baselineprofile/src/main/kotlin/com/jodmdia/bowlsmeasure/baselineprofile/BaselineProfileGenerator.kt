package com.jodmdia.bowlsmeasure.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Start, set up a match, record two ends. Run with `gradlew :app:generateBaselineProfile`. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect("com.jodmdia.bowlsmeasure") {
        pressHome()
        startActivityAndWait()
        fun key(text: String) = By.clickable(true).textStartsWith(text)
        fun tap(text: String) = device.wait(Until.findObject(key(text)), 5_000)?.click()
        // The first page shows only once.
        if (device.wait(Until.hasObject(By.clickable(true).text("Start")), 5_000)) tap("Start")
        tap("New match")
        tap("Start match")
        repeat(2) {
            tap("Team 1")
            device.wait(Until.findObject(By.desc("2 shots")), 5_000)?.click()
            device.waitForIdle()
        }
        device.pressBack()
        tap("Past matches")
        device.waitForIdle()
    }
}
