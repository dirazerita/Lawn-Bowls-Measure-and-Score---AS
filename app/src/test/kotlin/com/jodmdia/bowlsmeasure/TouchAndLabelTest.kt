package com.jodmdia.bowlsmeasure

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Everything that can be tapped is at least 48 dp in both directions and says what it is. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class TouchAndLabelTest(private val shot: Shot) {

    init {
        RuntimeEnvironment.setQualifiers(shot.qualifiers)
        RuntimeEnvironment.setFontScale(shot.fontScale)
    }

    @get:Rule
    val compose = createComposeRule()

    private fun SemanticsNode.says(): String =
        (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text, config.getOrNull(SemanticsActions.OnClick)?.label)).joinToString(" ").trim()

    @Test
    fun targets() {
        compose.setContent { shot.content() }
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        val min = with(compose.density) { 48f * density - 1f }
        val problems = nodes.mapNotNull { n ->
            val t = n.touchBoundsInRoot
            // A row that scrolls out of view is cut by its parent. Only the size that it was given counts.
            val w = maxOf(t.width, n.size.width.toFloat())
            val h = maxOf(t.height, n.size.height.toFloat())
            when {
                n.says().isEmpty() && n.children.all { it.says().isEmpty() } -> "no label: ${n.config}"
                w < min || h < min -> "${n.says()}: ${w / compose.density.density} x ${h / compose.density.density} dp"
                else -> null
            }
        }
        assertTrue("${shot.name}:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots() = Shots.all
    }
}
