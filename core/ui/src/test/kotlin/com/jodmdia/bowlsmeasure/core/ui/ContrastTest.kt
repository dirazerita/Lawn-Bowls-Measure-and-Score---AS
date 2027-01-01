package com.jodmdia.bowlsmeasure.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every text colour against every surface that it stands on, by the WCAG formula. */
class ContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val x = a.luminance() + 0.05
        val y = b.luminance() + 0.05
        return maxOf(x, y) / minOf(x, y)
    }

    @Test
    fun `text has a contrast of at least 4,5 to 1`() {
        val low = ArrayList<String>()
        var lowest = Double.MAX_VALUE
        fun check(what: String, ink: Color, ground: Color, min: Double = 4.5) {
            val c = contrast(ink, ground)
            if (min == 4.5) lowest = minOf(lowest, c)
            if (c < min) low += "$what: %.2f".format(c)
        }
        for ((name, s, b) in listOf(Triple("light", LightScheme, LightBoard), Triple("dark", DarkScheme, DarkBoard), Triple("outdoor", OutdoorScheme, OutdoorBoard))) {
            for (ground in listOf(s.background, s.surface, s.surfaceContainerLowest, s.surfaceContainerLow, s.surfaceContainer, s.surfaceContainerHigh, s.surfaceContainerHighest)) {
                check("$name text", s.onSurface, ground)
                check("$name quiet text", s.onSurfaceVariant, ground)
                check("$name outline", s.outline, ground, 3.0)
            }
            check("$name error", s.error, s.background)
            check("$name primary", s.onPrimary, s.primary)
            check("$name primary container", s.onPrimaryContainer, s.primaryContainer)
            check("$name secondary container", s.onSecondaryContainer, s.secondaryContainer)
            check("$name board", b.onBoard, b.board)
            check("$name quiet on board", b.onBoardQuiet, b.board)
            check("$name signal on board", if (b.isOutdoor) b.onBoard else b.signal, b.board)
            check("$name line on board", b.boardLine, b.board, 3.0)
            check("$name plate", b.onPlate, b.plate)
            check("$name signal", b.onSignal, b.signal)
        }
        for (r in 1..8) check("rank $r", RankStyles.of(r).onColor, RankStyles.of(r).color)
        for (t in TeamColour.entries) check("team $t", t.onColor, t.color)
        println("RESULT lowest text contrast %.2f to 1".format(lowest))
        assertTrue(low.joinToString("\n"), low.isEmpty())
    }
}
