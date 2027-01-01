package com.jodmdia.bowlsmeasure.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.BowlsTheme
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.SectionTitle
import com.jodmdia.bowlsmeasure.settings.JackPicker
import com.jodmdia.bowlsmeasure.settings.SettingsViewModel
import com.jodmdia.bowlsmeasure.settings.UnitPicker
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@Composable
fun GuideScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BoardTopBar(stringResource(R.string.guide), stringResource(R.string.back), onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).widthIn(max = 680.dp)) {
            SectionTitle(stringResource(R.string.guide_hold))
            HoldPicture(Modifier.fillMaxWidth().height(230.dp))
            // A real order of steps, so the numbers mean something.
            stringArrayResource(R.array.guide_hold_steps).forEachIndexed { i, t -> Step(i + 1, t) }

            SectionTitle(stringResource(R.string.guide_mark))
            for (t in stringArrayResource(R.array.guide_mark_text)) Body(t)

            SectionTitle(stringResource(R.string.guide_real))
            for (t in stringArrayResource(R.array.guide_real_text)) Body(t)

            SectionTitle(stringResource(R.string.guide_accuracy))
            for (t in stringArrayResource(R.array.guide_accuracy_text)) Body(t)

            SectionTitle(stringResource(R.string.guide_score))
            for (t in stringArrayResource(R.array.guide_score_text)) Body(t)

            SectionTitle(stringResource(R.string.glossary))
            val words = stringArrayResource(R.array.glossary_words)
            val meanings = stringArrayResource(R.array.glossary_meanings)
            words.zip(meanings).forEach { (w, m) ->
                Column(Modifier.padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
                    Text(w, style = MaterialTheme.typography.titleLarge)
                    Text(m, style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Body(text: String) = Text(text, Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Step(n: Int, text: String) = Row(Modifier.padding(vertical = 6.dp)) {
    Text(n.toString(), Modifier.width(36.dp), style = MaterialTheme.typography.headlineMedium)
    Text(text, Modifier.weight(1f).padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
}

/** Side view: the phone flat above the jack, its view as a cone, and the height that was tested. */
@Composable
private fun HoldPicture(modifier: Modifier) {
    val c = BowlsTheme.board
    val ink = MaterialTheme.colorScheme.onSurface
    val quiet = MaterialTheme.colorScheme.outline
    val text = stringResource(R.string.guide_picture)
    Canvas(modifier.semantics { contentDescription = text }) {
        val ground = size.height - 18.dp.toPx()
        val x = size.width / 2
        val top = 26.dp.toPx()
        val half = 46.dp.toPx()
        drawRect(if (c.isOutdoor) Color(0xFFDDDDDD) else Color(0xFF2F7A4F), Offset(0f, ground), Size(size.width, 18.dp.toPx()))
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
        for (k in listOf(-1, 1)) drawLine(quiet, Offset(x, top + 8.dp.toPx()), Offset(x + k * size.width * 0.33f, ground), 2.dp.toPx(), pathEffect = dash)
        drawRoundRect(ink, Offset(x - half, top), Size(half * 2, 11.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
        drawCircle(c.signal, 5.dp.toPx(), Offset(x, top + 5.5.dp.toPx()))
        val rb = 17.dp.toPx()
        val rj = 9.dp.toPx()
        drawCircle(Color.White, rj, Offset(x, ground - rj))
        drawCircle(ink, rj, Offset(x, ground - rj), style = Stroke(2.dp.toPx()))
        for (dx in listOf(-0.2f, 0.13f, 0.25f)) {
            val p = Offset(x + size.width * dx, ground - rb)
            drawCircle(c.board.takeIf { !c.isOutdoor } ?: Color.White, rb, p)
            drawCircle(ink, rb, p, style = Stroke(2.dp.toPx()))
            drawCircle(c.plate, rb * 0.5f, p, style = Stroke(2.dp.toPx()))
        }
        // Height arrow.
        val ax = size.width * 0.9f
        drawLine(ink, Offset(ax, top + 5.dp.toPx()), Offset(ax, ground), 2.5.dp.toPx())
        for ((y, s) in listOf(top + 5.dp.toPx() to 1, ground to -1)) for (k in listOf(-1, 1)) drawLine(ink, Offset(ax, y), Offset(ax + k * 7.dp.toPx(), y + s * 10.dp.toPx()), 2.5.dp.toPx())
    }
}

@Composable
fun WelcomeRouteScreen(onDone: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    s?.let { WelcomeScreen(it, vm::change) { vm.change { c -> c.copy(welcomed = true) }; onDone() } }
}

/** One page, two choices that change the result, and what the app cannot do. Then out of the way. */
@Composable
fun WelcomeScreen(s: AppSettings, change: ((AppSettings) -> AppSettings) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).widthIn(max = 640.dp)) {
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.displaySmall)
            Text(stringResource(R.string.welcome_text), Modifier.padding(top = 10.dp, bottom = 20.dp), style = MaterialTheme.typography.bodyLarge)
            JackPicker(s, change)
            Text(stringResource(R.string.set_unit), Modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
            UnitPicker(s.unit) { u -> change { it.copy(unit = u) } }
            Text(stringResource(R.string.welcome_honest), Modifier.padding(top = 20.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
        }
        BoardButton(stringResource(R.string.welcome_start), onDone, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), ButtonRole.MAIN, UiR.drawable.ic_check)
    }
}
