package com.jodmdia.bowlsmeasure.core.ui

import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun rememberBoardTypeface(): Typeface {
    val context = LocalContext.current
    return remember(context) { boardTypeface(context) }
}

fun boardTypeface(context: android.content.Context): Typeface = context.resources.getFont(R.font.barlow_condensed_700)
fun textTypeface(context: android.content.Context): Typeface = context.resources.getFont(R.font.barlow_500)
fun textBoldTypeface(context: android.content.Context): Typeface = context.resources.getFont(R.font.barlow_700)

/** A cream plate that hangs on two hooks, as on a club's outdoor board. The digits fill the plate. */
@Composable
fun NumberPlate(number: Int, modifier: Modifier = Modifier, description: String? = null) {
    val c = BowlsTheme.board
    val text = number.toString()
    BoxWithConstraints(
        modifier
            .clearAndSetSemantics { if (description != null) contentDescription = description }
            .drawBehind {
                val r = CornerRadius(6.dp.toPx())
                drawRoundRect(c.plateEdge, cornerRadius = r)
                val inset = if (c.isOutdoor) 3.dp.toPx() else 1.5.dp.toPx()
                drawRoundRect(
                    c.plate, Offset(inset, inset),
                    androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2), CornerRadius(r.x - inset / 2),
                )
                if (!c.isOutdoor) {
                    val hole = 3.5.dp.toPx()
                    for (x in listOf(size.width * 0.2f, size.width * 0.8f)) drawCircle(c.board, hole, Offset(x, hole * 3))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Sized from the plate and not from the font scale: the digits are already as large as they can be.
        val perDigit = maxWidth.value / maxOf(text.length, 2) / 0.47f
        val size = with(LocalDensity.current) { minOf(maxHeight.value * if (c.isOutdoor) 1.15f else 1.02f, perDigit).coerceAtLeast(12f).dp.toSp() }
        Text(
            text, color = c.onPlate, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
            style = TextStyle(
                fontFamily = BoardFont, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size,
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            ),
            // The line box may be taller than the plate. Only the digits matter, and they sit in its middle.
            modifier = Modifier.wrapContentSize(unbounded = true).padding(top = if (c.isOutdoor) 0.dp else (maxHeight.value * 0.07f).dp),
        )
    }
}

enum class ButtonRole { MAIN, BOARD, PLAIN }

/** The one button shape of the app. Never lower than 64 dp, so it works with a thumb and in gloves. */
@Composable
fun BoardButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: ButtonRole = ButtonRole.BOARD,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    minHeight: Dp = 64.dp,
) {
    val c = BowlsTheme.board
    val inner: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
    val size = modifier.heightIn(min = minHeight)
    when (role) {
        ButtonRole.PLAIN -> OutlinedButton(
            onClick, size, enabled, MaterialTheme.shapes.medium,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            border = BorderStroke(if (c.isOutdoor) 3.dp else 1.5.dp, MaterialTheme.colorScheme.outline),
            content = inner,
        )
        else -> Button(
            onClick, size, enabled, MaterialTheme.shapes.medium,
            colors = if (role == ButtonRole.MAIN) {
                ButtonDefaults.buttonColors(containerColor = c.signal, contentColor = c.onSignal)
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            },
            border = if (c.isOutdoor) BorderStroke(3.dp, Color.Black) else null,
            content = inner,
        )
    }
}

@Composable
fun BoardIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    IconButton(onClick, modifier.size(56.dp), enabled) { Icon(painterResource(icon), description, Modifier.size(28.dp)) }
}

/** Title row of every inner screen. */
@Composable
fun BoardTopBar(title: String, backLabel: String, onBack: () -> Unit, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BoardIconButton(R.drawable.ic_back, backLabel, onBack)
        Text(
            title, Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface,
    )
}

/** A choice between a few values, laid out as plates that wrap when the text is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> PlateChoice(options: List<T>, selected: T?, onSelect: (T) -> Unit, label: @Composable (T) -> String, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (o in options) {
            val on = o == selected
            val c = MaterialTheme.colorScheme
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (on) c.primary else c.surfaceContainerLowest,
                contentColor = if (on) c.onPrimary else c.onSurface,
                border = BorderStroke(if (on) 3.dp else 1.5.dp, if (on) c.primary else c.outline),
                modifier = Modifier.clip(MaterialTheme.shapes.small).selectable(on, role = Role.RadioButton) { onSelect(o) },
            ) {
                Row(Modifier.defaultMinSize(56.dp, 56.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (on) {
                        Icon(painterResource(R.drawable.ic_check), null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(label(o), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun NumberStepper(
    label: String, value: Int, onChange: (Int) -> Unit, range: IntRange,
    lessLabel: String, moreLabel: String, modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge)
        StepButton(R.drawable.ic_remove, lessLabel, value > range.first) { onChange((value - 1).coerceIn(range)) }
        Text(
            value.toString(), Modifier.widthIn(min = 64.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineLarge,
        )
        StepButton(R.drawable.ic_add, moreLabel, value < range.last) { onChange((value + 1).coerceIn(range)) }
    }
}

@Composable
private fun StepButton(icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick, Modifier.size(56.dp), enabled, MaterialTheme.shapes.small, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
    ) { Icon(painterResource(icon), label, Modifier.size(26.dp), tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline) }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, detail: String? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, null)
    }
}

/** A plain row that opens something. Rows are parted by lines and not by boxes. */
@Composable
fun LinkRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, @DrawableRes icon: Int? = null) {
    Column(modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(painterResource(icon), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.outline)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Plain words when there is nothing to list yet, and the action that changes that. */
@Composable
fun EmptyState(title: String, detail: String, modifier: Modifier = Modifier, action: @Composable ColumnScope.() -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(vertical = 32.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(detail, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        action()
    }
}

/** A short message that needs attention, with a sign as well as a colour. */
@Composable
fun NoticeBar(text: String, modifier: Modifier = Modifier, strong: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val board = BowlsTheme.board
    Row(
        modifier.fillMaxWidth()
            .background(if (strong) board.signal else c.secondaryContainer, MaterialTheme.shapes.small)
            .then(if (board.isOutdoor) Modifier.border(3.dp, Color.Black, MaterialTheme.shapes.small) else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (strong) board.onSignal else c.onSecondaryContainer
        Icon(painterResource(R.drawable.ic_warning), null, Modifier.size(26.dp), tint = ink)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = ink)
    }
}

@Composable
fun ColourDot(colour: TeamColour, selected: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(42.dp).background(colour.color, CircleShape).border(if (selected) 4.dp else 1.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(24.dp), tint = colour.onColor)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ComponentsPreview() = BowlsTheme(dark = false) {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.background(BowlsTheme.board.board, RoundedCornerShape(10.dp)).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberPlate(21, Modifier.size(120.dp, 130.dp))
                NumberPlate(7, Modifier.size(120.dp, 130.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 1..4) { RankBadge(i); LineSwatch(i, Modifier.size(40.dp, 20.dp)) }
            }
            BoardButton("Measure", {}, Modifier.fillMaxWidth(), ButtonRole.MAIN, R.drawable.ic_measure)
            BoardButton("New match", {}, Modifier.fillMaxWidth(), ButtonRole.BOARD, R.drawable.ic_board)
            PlateChoice(listOf("mm", "cm", "in"), "mm", {}, { it })
            NumberStepper("Ends", 18, {}, 1..50, "Fewer", "More")
            NoticeBar("Too close to call", strong = true)
        }
    }
}
