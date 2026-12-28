package com.tumpuk.ui.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.tumpuk.core.data.settings.ThemeMode

private fun lightScheme(): ColorScheme = lightColorScheme(
  primary = LightPalette.clay,
  onPrimary = Color(0xFFFFF8F3),
  primaryContainer = Color(0xFFF6D9C5),
  onPrimaryContainer = Color(0xFF2E1508),
  secondary = LightPalette.moss,
  onSecondary = Color(0xFFFFFBF7),
  secondaryContainer = Color(0xFFDCE8DC),
  onSecondaryContainer = Color(0xFF13261A),
  tertiary = LightPalette.amber,
  onTertiary = Color(0xFF2A1A05),
  tertiaryContainer = Color(0xFFF7E2BE),
  onTertiaryContainer = Color(0xFF2C1D06),
  background = LightPalette.paper,
  onBackground = LightPalette.ink,
  surface = LightPalette.paper,
  onSurface = LightPalette.ink,
  surfaceVariant = Color(0xFFEDE3D8),
  onSurfaceVariant = Color(0xFF514840),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFF8F2EC),
  surfaceContainer = Color(0xFFF3EBE3),
  surfaceContainerHigh = Color(0xFFEDE3D9),
  surfaceContainerHighest = Color(0xFFE6DBD0),
  outline = Color(0xFF83766B),
  outlineVariant = Color(0xFFD5C9BC),
  error = Color(0xFFA03A2C),
  onError = Color(0xFFFFF8F5),
  errorContainer = Color(0xFFF7DAD3),
  onErrorContainer = Color(0xFF3A0B05),
  inverseSurface = Color(0xFF322B26),
  inverseOnSurface = Color(0xFFF7EEE6),
  inversePrimary = Color(0xFFE7A97F),
  scrim = Color(0xFF000000),
)

private fun darkScheme(): ColorScheme = darkColorScheme(
  primary = DarkPalette.clay,
  onPrimary = Color(0xFF47210D),
  primaryContainer = Color(0xFF63361C),
  onPrimaryContainer = Color(0xFFFFDBC5),
  secondary = DarkPalette.moss,
  onSecondary = Color(0xFF1F3523),
  secondaryContainer = Color(0xFF344C38),
  onSecondaryContainer = Color(0xFFDCE8DC),
  tertiary = DarkPalette.amber,
  onTertiary = Color(0xFF422C08),
  tertiaryContainer = Color(0xFF5E421A),
  onTertiaryContainer = Color(0xFFF7E2BE),
  background = DarkPalette.paper,
  onBackground = DarkPalette.ink,
  surface = DarkPalette.paper,
  onSurface = DarkPalette.ink,
  surfaceVariant = Color(0xFF37302A),
  onSurfaceVariant = Color(0xFFD3C7BA),
  surfaceContainerLowest = Color(0xFF0F0D0B),
  surfaceContainerLow = Color(0xFF1B1815),
  surfaceContainer = Color(0xFF201C19),
  surfaceContainerHigh = Color(0xFF2A2521),
  surfaceContainerHighest = Color(0xFF352F2A),
  outline = Color(0xFF9C8F82),
  outlineVariant = Color(0xFF4B423A),
  error = Color(0xFFF2B8AC),
  onError = Color(0xFF561C12),
  errorContainer = Color(0xFF7A2A1D),
  onErrorContainer = Color(0xFFFFDAD2),
  inverseSurface = Color(0xFFEFE6DC),
  inverseOnSurface = Color(0xFF322B26),
  inversePrimary = Color(0xFF8A4B28),
  scrim = Color(0xFF000000),
)

/** Extra Tumpuk-specific colours that have no Material slot. */
@androidx.compose.runtime.Immutable
data class TumpukColors(
  val link: Color,
  val note: Color,
  val text: Color,
  val image: Color,
  val file: Color,
  val highlight: Color,
  val success: Color,
  val warning: Color,
)

private val LocalTumpukColors = staticCompositionLocalOf {
  TumpukColors(
    link = Color.Unspecified,
    note = Color.Unspecified,
    text = Color.Unspecified,
    image = Color.Unspecified,
    file = Color.Unspecified,
    highlight = Color.Unspecified,
    success = Color.Unspecified,
    warning = Color.Unspecified,
  )
}

object TumpukTheme {
  val extra: TumpukColors
    @Composable @ReadOnlyComposable get() = LocalTumpukColors.current
}

@Composable
fun TumpukTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val dark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }
  val scheme = if (dark) darkScheme() else lightScheme()
  val palette = if (dark) DarkPalette else LightPalette
  // `dynamicColor` is honoured by the Android host where the platform palette is available; the
  // shared theme keeps the Tumpuk identity otherwise so both look like the same product.
  val extraColors = TumpukColors(
    link = if (dark) Color(0xFF9FC6E8) else Color(0xFF2F5E88),
    note = palette.clay,
    text = palette.slate,
    image = palette.moss,
    file = if (dark) Color(0xFFC7A9D4) else Color(0xFF6A4C86),
    highlight = if (dark) Color(0x33E8BE84) else Color(0x33B4752A),
    success = if (dark) Color(0xFF9FD3A8) else Color(0xFF2F6B3E),
    warning = if (dark) Color(0xFFF0C07A) else Color(0xFF8A5A11),
  )

  CompositionLocalProvider(LocalTumpukColors provides extraColors) {
    MaterialTheme(
      colorScheme = scheme,
      typography = TumpukTypography,
      shapes = androidx.compose.material3.Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(Shapes.xs),
        small = androidx.compose.foundation.shape.RoundedCornerShape(Shapes.sm),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(Shapes.md),
        large = androidx.compose.foundation.shape.RoundedCornerShape(Shapes.lg),
        extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(Shapes.xl),
      ),
      content = content,
    )
  }
}

/** Convenience for tests and previews where only colours matter. */
@Composable
fun tumpukExtraColors(): TumpukColors = TumpukTheme.extra
