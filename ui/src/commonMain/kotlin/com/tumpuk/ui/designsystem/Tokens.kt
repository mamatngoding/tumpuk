package com.tumpuk.ui.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tumpuk design tokens. Every colour, shape and spacing value used by a screen comes from here or
 * from the Material theme, never from a literal at the call site (AGENT.md section 7).
 */

/** Warm neutral surfaces with a distinctive amber/clay primary: paper, ink, and a highlighter. */
@Immutable
data class TumpukPalette(
  val ink: Color,
  val paper: Color,
  val clay: Color,
  val amber: Color,
  val moss: Color,
  val slate: Color,
)

internal val LightPalette = TumpukPalette(
  ink = Color(0xFF201A17),
  paper = Color(0xFFFBF7F2),
  clay = Color(0xFF8A4B28),
  amber = Color(0xFFB4752A),
  moss = Color(0xFF4C6650),
  slate = Color(0xFF5A5560),
)

internal val DarkPalette = TumpukPalette(
  ink = Color(0xFFEFE6DC),
  paper = Color(0xFF151210),
  clay = Color(0xFFE7A97F),
  amber = Color(0xFFE8BE84),
  moss = Color(0xFFA9C4AE),
  slate = Color(0xFFC9C2CD),
)

/** Spacing scale (4dp base). Screens use [Spacing] rather than raw dp values. */
object Spacing {
  val xxs = 2.dp
  val xs = 4.dp
  val sm = 8.dp
  val md = 12.dp
  val lg = 16.dp
  val xl = 24.dp
  val xxl = 32.dp
  val xxxl = 48.dp
}

/** Corner radii. Expressive direction: generous but not cartoonish. */
object Shapes {
  val xs = 6.dp
  val sm = 10.dp
  val md = 16.dp
  val lg = 22.dp
  val xl = 28.dp
  val pill = 100.dp
}

/** Motion durations in milliseconds, shared so animations feel like one product. */
object Motion {
  const val quick = 120
  const val standard = 220
  const val emphasized = 380
}

/**
 * Typography: a single readable family with tight, editorial headings. Sizes scale with the system
 * font setting because they are expressed in `sp`.
 */
val TumpukTypography = Typography(
  displaySmall = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 34.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.5).sp,
  ),
  headlineMedium = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 26.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.2).sp,
  ),
  headlineSmall = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Medium,
    fontSize = 22.sp,
    lineHeight = 28.sp,
  ),
  titleLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 19.sp,
    lineHeight = 26.sp,
  ),
  titleMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 22.sp,
  ),
  titleSmall = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  bodySmall = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
  ),
  labelLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  labelMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.4.sp,
  ),
  labelSmall = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.5.sp,
  ),
)
