package com.lurenjia534.notificationnotification.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val ThemeColor = Color(0xFF445E91)
internal val Midnight = Color(0xFF192F50)

private val Ink = Color(0xFF162944)
private val Ice = Color(0xFFE5EFFD)
private val Frost = Color(0xFFF1F5FA)
private val NightInk = Color(0xFFE8F0FC)
private val NightPanel = Color(0xFF182638)
private val NightBlue = Color(0xFFAACBFF)

internal val LightColors = lightColorScheme(
    primary = ThemeColor, onPrimary = Color.White,
    primaryContainer = Ice, onPrimaryContainer = Color(0xFF294E82),
    inversePrimary = NightBlue,
    secondary = Color(0xFF46627F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAF1F9), onSecondaryContainer = Color(0xFF334F70),
    tertiary = Color(0xFF306688), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDEFFB), onTertiaryContainer = Ink,
    background = Frost, onBackground = Ink,
    surface = Color.White, onSurface = Ink,
    surfaceVariant = Color(0xFFEAF0F7), onSurfaceVariant = Color(0xFF576C85),
    surfaceTint = ThemeColor, inverseSurface = Ink, inverseOnSurface = Frost,
    surfaceBright = Color.White, surfaceDim = Color(0xFFD5E0EE),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7FAFE),
    surfaceContainer = Frost, surfaceContainerHigh = Color(0xFFE8EFF8),
    surfaceContainerHighest = Color(0xFFDEE8F4),
    outline = Color(0xFF768BA3), outlineVariant = Color(0xFFDCE5F0),
    scrim = Color(0xFF081629),
)

internal val DarkColors = darkColorScheme(
    primary = NightBlue, onPrimary = Color(0xFF102A4B),
    primaryContainer = Color(0xFF263F62), onPrimaryContainer = Color(0xFFC9DFFF),
    inversePrimary = ThemeColor,
    secondary = Color(0xFFB1C8E2), onSecondary = Ink,
    secondaryContainer = Color(0xFF253952), onSecondaryContainer = Color(0xFFC4DAF4),
    tertiary = Color(0xFF9BCCEE), onTertiary = Ink,
    tertiaryContainer = Color(0xFF1E405B), onTertiaryContainer = NightInk,
    background = Color(0xFF0E1928), onBackground = NightInk,
    surface = NightPanel, onSurface = NightInk,
    surfaceVariant = Color(0xFF25364B), onSurfaceVariant = Color(0xFFB1C2D8),
    surfaceTint = NightBlue, inverseSurface = NightInk, inverseOnSurface = Ink,
    surfaceBright = Color(0xFF32435A), surfaceDim = Color(0xFF101A28),
    surfaceContainerLowest = Color(0xFF0A1421), surfaceContainerLow = NightPanel,
    surfaceContainer = Color(0xFF1D3046), surfaceContainerHigh = Color(0xFF23364D),
    surfaceContainerHighest = Color(0xFF2F425B),
    outline = Color(0xFF899FBB), outlineVariant = Color(0xFF304258),
    scrim = Color.Black,
)
