package com.jodmdia.bowlsmeasure.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The painted board of a bowls club: deep green wood, cream number plates, one bright signal colour. */
@Immutable
data class BoardColors(
    val board: Color,
    val onBoard: Color,
    val onBoardQuiet: Color,
    val boardLine: Color,
    val plate: Color,
    val onPlate: Color,
    val plateEdge: Color,
    /** Only for the closest bowl and the one main action of a screen. */
    val signal: Color,
    val onSignal: Color,
    val isOutdoor: Boolean,
)

private val Pine = Color(0xFF0B3A2A)
private val PineDeep = Color(0xFF072619)
private val PineLine = Color(0xFF5E9C7E)
private val Cream = Color(0xFFF7F0DC)
private val CreamPaper = Color(0xFFFBF8EE)
private val Ink = Color(0xFF12211A)
private val InkQuiet = Color(0xFF46584E)
private val Signal = Color(0xFFFFC21A)

internal val LightBoard = BoardColors(
    board = Pine, onBoard = Cream, onBoardQuiet = Color(0xFFBFD3C6), boardLine = PineLine,
    plate = Cream, onPlate = Ink, plateEdge = Color(0xFFD6CBAC),
    signal = Signal, onSignal = Ink, isOutdoor = false,
)

internal val DarkBoard = LightBoard.copy(
    board = Color(0xFF0F4532), plate = Color(0xFFEDE5CE), plateEdge = Color(0xFFB9AE90),
)

/** Black on white, because dark digits on a bright screen stay readable when the sun is on it. */
internal val OutdoorBoard = BoardColors(
    board = Color.White, onBoard = Color.Black, onBoardQuiet = Color.Black, boardLine = Color.Black,
    plate = Color.White, onPlate = Color.Black, plateEdge = Color.Black,
    signal = Color(0xFFFFD400), onSignal = Color.Black, isOutdoor = true,
)

internal val LightScheme = lightColorScheme(
    primary = Pine, onPrimary = Cream,
    primaryContainer = Color(0xFFD5E6DB), onPrimaryContainer = Ink,
    secondary = InkQuiet, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E9DB), onSecondaryContainer = Ink,
    tertiary = Color(0xFF7A5600), onTertiary = Color.White,
    tertiaryContainer = Signal, onTertiaryContainer = Ink,
    background = CreamPaper, onBackground = Ink,
    surface = CreamPaper, onSurface = Ink,
    surfaceVariant = Color(0xFFEDE8D6), onSurfaceVariant = InkQuiet,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F3E4),
    surfaceContainer = Color(0xFFF3EEDC), surfaceContainerHigh = Color(0xFFEEE9D6),
    surfaceContainerHighest = Color(0xFFE8E2CD),
    outline = Color(0xFF6B7B71), outlineVariant = Color(0xFFD3CDB8),
    error = Color(0xFFA3211B), onError = Color.White,
    errorContainer = Color(0xFFFADCD6), onErrorContainer = Color(0xFF45100D),
)

internal val DarkScheme = darkColorScheme(
    primary = Color(0xFFA9D5BC), onPrimary = PineDeep,
    primaryContainer = Color(0xFF17513B), onPrimaryContainer = Cream,
    secondary = Color(0xFFBBCBC0), onSecondary = PineDeep,
    secondaryContainer = Color(0xFF26392F), onSecondaryContainer = Cream,
    tertiary = Signal, onTertiary = Ink,
    tertiaryContainer = Signal, onTertiaryContainer = Ink,
    background = Color(0xFF0A1711), onBackground = Color(0xFFEDE8D8),
    surface = Color(0xFF0A1711), onSurface = Color(0xFFEDE8D8),
    surfaceVariant = Color(0xFF22332A), onSurfaceVariant = Color(0xFFB9C7BD),
    surfaceContainerLowest = Color(0xFF06100B), surfaceContainerLow = Color(0xFF101F17),
    surfaceContainer = Color(0xFF14251C), surfaceContainerHigh = Color(0xFF1B2E24),
    surfaceContainerHighest = Color(0xFF24382D),
    outline = Color(0xFF8A9B90), outlineVariant = Color(0xFF34483C),
    error = Color(0xFFFFB4A9), onError = Color(0xFF5C120D),
    errorContainer = Color(0xFF7A211A), onErrorContainer = Color(0xFFFFDAD4),
)

internal val OutdoorScheme = lightColorScheme(
    primary = Color.Black, onPrimary = Color.White,
    primaryContainer = Color.White, onPrimaryContainer = Color.Black,
    secondary = Color.Black, onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDEDED), onSecondaryContainer = Color.Black,
    tertiary = Color.Black, onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD400), onTertiaryContainer = Color.Black,
    background = Color.White, onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black,
    surfaceVariant = Color(0xFFEDEDED), onSurfaceVariant = Color.Black,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF2F2F2),
    surfaceContainerHighest = Color(0xFFEDEDED),
    outline = Color.Black, outlineVariant = Color.Black,
    error = Color(0xFF8C0000), onError = Color.White,
    errorContainer = Color.White, onErrorContainer = Color(0xFF8C0000),
)

private val Barlow = FontFamily(
    Font(R.font.barlow_500, FontWeight.Medium),
    Font(R.font.barlow_700, FontWeight.Bold),
)

/** Numerals and headings. */
val BoardFont = FontFamily(
    Font(R.font.barlow_condensed_600, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_700, FontWeight.Bold),
)

/** Digits of equal width, so that totals line up and do not jump. */
const val TABULAR = "tnum"

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Medium) =
    TextStyle(fontFamily = Barlow, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private fun board(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = BoardFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, fontFeatureSettings = TABULAR)

// Body text starts at 17 sp: most players are over 50 and read this at arm's length.
private val BowlsType = Typography(
    displayLarge = board(64, 64, FontWeight.Bold),
    displayMedium = board(48, 50, FontWeight.Bold),
    displaySmall = board(38, 42),
    headlineLarge = board(34, 38),
    headlineMedium = board(30, 34),
    headlineSmall = board(26, 30),
    titleLarge = board(25, 30),
    titleMedium = text(19, 25, FontWeight.Bold),
    titleSmall = text(17, 23, FontWeight.Bold),
    bodyLarge = text(18, 26),
    bodyMedium = text(17, 24),
    bodySmall = text(15, 21),
    labelLarge = text(18, 24, FontWeight.Bold),
    labelMedium = text(15, 20, FontWeight.Bold),
    labelSmall = text(14, 18),
)

private val BowlsShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp),
)

private val LocalBoard = staticCompositionLocalOf { LightBoard }

object BowlsTheme {
    val board: BoardColors
        @Composable @ReadOnlyComposable
        get() = LocalBoard.current
}

@Composable
fun BowlsTheme(dark: Boolean = isSystemInDarkTheme(), outdoor: Boolean = false, content: @Composable () -> Unit) {
    val board = when {
        outdoor -> OutdoorBoard
        dark -> DarkBoard
        else -> LightBoard
    }
    CompositionLocalProvider(LocalBoard provides board) {
        MaterialTheme(
            colorScheme = when {
                outdoor -> OutdoorScheme
                dark -> DarkScheme
                else -> LightScheme
            },
            typography = BowlsType,
            shapes = BowlsShapes,
            content = content,
        )
    }
}
