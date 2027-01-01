package com.jodmdia.bowlsmeasure

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.jodmdia.bowlsmeasure.core.data.UsageCounters
import com.jodmdia.bowlsmeasure.track.ReviewRule
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.w3c.dom.Element

@RunWith(RobolectricTestRunner::class)
class RulesTest {

    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun `the rating sheet waits for the third success`() {
        assertFalse(ReviewRule.mayAsk(UsageCounters(coreActions = 2), day, null, true))
        assertTrue(ReviewRule.mayAsk(UsageCounters(coreActions = 3), day, null, true))
        assertFalse("only after a success", ReviewRule.mayAsk(UsageCounters(coreActions = 3), day, null, false))
    }

    @Test
    fun `the rating sheet shows once in 90 days at most`() {
        val asked = UsageCounters(coreActions = 10, lastReviewPromptAt = 100 * day)
        assertFalse(ReviewRule.mayAsk(asked, 189 * day, null, true))
        assertTrue(ReviewRule.mayAsk(asked, 190 * day, null, true))
    }

    @Test
    fun `the rating sheet never follows an ad or an error`() {
        val c = UsageCounters(coreActions = 5)
        assertFalse(ReviewRule.mayAsk(c, day, 0, true))
        assertFalse(ReviewRule.mayAsk(c, day, ReviewRule.QUIET_AFTER_AD_OR_ERROR_MS - 1, true))
        assertTrue(ReviewRule.mayAsk(c, day, ReviewRule.QUIET_AFTER_AD_OR_ERROR_MS, true))
    }

    private fun texts(region: String) = ApplicationProvider.getApplicationContext<Context>().let { c ->
        c.createConfigurationContext(Configuration(c.resources.configuration).apply { setLocale(Locale.forLanguageTag("en-$region")) }).resources
    }

    @Test
    fun `each region reads its own words`() {
        for (r in listOf("GB", "IE", "IN", "US")) assertEquals(r, "Club championship", texts(r).getString(R.string.setup_competition_example))
        assertEquals("Saturday pennant", texts("AU").getString(R.string.setup_competition_example))
        assertEquals("Interclub", texts("NZ").getString(R.string.setup_competition_example))
        assertEquals("District league", texts("ZA").getString(R.string.setup_competition_example))
        assertEquals("Provincial playdowns", texts("CA").getString(R.string.setup_competition_example))
        assertTrue("Kitty" in texts("AU").getStringArray(R.array.glossary_words))
    }

    private fun entries(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val all = doc.documentElement.childNodes
        return (0 until all.length).mapNotNull { all.item(it) as? Element }.associate { it.getAttribute("name") to it.textContent.trim() }
    }

    @Test
    fun `plain English repeats every word that a region changes`() {
        val base = entries("values")
        val plain = entries("values-en")
        val changed = listOf("AU", "NZ", "ZA", "CA").flatMap { entries("values-en-r$it").keys }.toSet()
        assertEquals(changed, plain.keys)
        for ((k, v) in plain) assertEquals(k, base[k], v)
    }

    @Test
    fun `every region has one meaning for each word`() {
        for (r in listOf("GB", "AU", "NZ", "ZA", "CA")) {
            assertEquals(r, texts(r).getStringArray(R.array.glossary_words).size, texts(r).getStringArray(R.array.glossary_meanings).size)
        }
    }
}
