package com.jeiel.daddyheartjournal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.jeiel.daddyheartjournal.R

/**
 * 항공 우편의 색. 바탕은 얇은 편지지의 옅은 푸른 회색이고, 글은 남색 잉크로 쓴다.
 * 빨강은 봉랍(봉한 편지)과 녹음에만, 파랑은 듣는 중인 자리에만 쓴다. 색 옆에는 늘 글이나 아이콘을 둔다.
 */
@Immutable
data class Ink(
    val paper: Color,
    val sheet: Color,
    val ink: Color,
    val soft: Color,
    val line: Color,
    val fill: Color,
    val onInk: Color,
    val seal: Color,
    val blue: Color,
    val over: Color,
)

private val Light = Ink(
    paper = Color(0xFFE9EEF4), sheet = Color(0xFFFBFCFE), ink = Color(0xFF16243A), soft = Color(0xFF4C5B73),
    line = Color(0xFFC5D0DD), fill = Color(0xFFD6DFEA), onInk = Color(0xFFFFFFFF),
    seal = Color(0xFFB3202C), blue = Color(0xFF24508F), over = Color(0xFFB3202C),
)

private val Dark = Ink(
    paper = Color(0xFF0F1624), sheet = Color(0xFF1A2333), ink = Color(0xFFE6ECF5), soft = Color(0xFF9FAEC4),
    line = Color(0xFF2E3A4F), fill = Color(0xFF29354A), onInk = Color(0xFF0F1624),
    seal = Color(0xFFF08A8F), blue = Color(0xFF8DB4EE), over = Color(0xFFF08A8F),
)

val LocalInk = staticCompositionLocalOf { Light }

val Sans = FontFamily(
    Font(R.font.sans_regular, FontWeight.Normal),
    Font(R.font.sans_bold, FontWeight.Bold),
)

/** 숫자 폭을 같게 해 숫자의 자릿수가 줄마다 맞는다. */
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Sans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = "tnum")

val Serif = FontFamily(Font(R.font.serif, FontWeight.Normal))

/** 편지 본문. 줄을 그어 맞추므로 첫 줄과 끝 줄도 같은 높이를 갖게 한다. */
val LetterText = TextStyle(
    fontFamily = Serif, fontSize = 18.sp, lineHeight = 34.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None), platformStyle = PlatformTextStyle(includeFontPadding = false),
)

private val Type = Typography(
    displaySmall = style(34, 42, FontWeight.Bold),
    headlineMedium = style(28, 36, FontWeight.Bold),
    headlineSmall = style(23, 31, FontWeight.Bold),
    titleLarge = style(20, 28, FontWeight.Bold),
    titleMedium = style(17, 24, FontWeight.Bold),
    titleSmall = style(15, 21, FontWeight.Bold),
    bodyLarge = style(17, 25),
    bodyMedium = style(15, 22),
    bodySmall = style(13, 19),
    labelLarge = style(16, 22, FontWeight.Bold),
    labelMedium = style(13, 18, FontWeight.Bold),
    labelSmall = style(12, 16, FontWeight.Bold),
)

@Composable
fun JournalTheme(dark: Boolean, content: @Composable () -> Unit) {
    val ink = if (dark) Dark else Light
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = ink.ink, onPrimary = ink.onInk, primaryContainer = ink.fill, onPrimaryContainer = ink.ink,
        secondary = ink.ink, onSecondary = ink.onInk, secondaryContainer = ink.fill, onSecondaryContainer = ink.ink,
        tertiary = ink.blue, onTertiary = ink.onInk,
        background = ink.paper, onBackground = ink.ink, surface = ink.sheet, onSurface = ink.ink,
        surfaceVariant = ink.fill, onSurfaceVariant = ink.soft, surfaceTint = ink.sheet,
        surfaceContainerLowest = ink.sheet, surfaceContainerLow = ink.sheet, surfaceContainer = ink.sheet,
        surfaceContainerHigh = ink.sheet, surfaceContainerHighest = ink.fill,
        inverseSurface = ink.ink, inverseOnSurface = ink.onInk, inversePrimary = ink.onInk,
        outline = ink.soft, outlineVariant = ink.line, error = ink.over, onError = ink.onInk,
    )
    CompositionLocalProvider(LocalInk provides ink) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}
