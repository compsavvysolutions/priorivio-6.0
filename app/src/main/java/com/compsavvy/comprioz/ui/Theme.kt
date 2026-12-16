package com.compsavvy.comprioz.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ElectricBlue = Color(0xFF084BFF)
val MidnightNavy = Color(0xFF08132F)
val LightBackground = Color(0xFFF4F7FC)
val SuccessGreen = Color(0xFF16A34A)
val RewardGold = Color(0xFFF59E0B)
val CriticalRed = Color(0xFFB91C1C)
val HighOrange = Color(0xFFEA580C)
val SomedayGrey = Color(0xFF6B7280)

fun priorityColor(p: Int): Color = when (p) {
    1 -> CriticalRed
    2 -> HighOrange
    3 -> Color(0xFF2563EB)
    4 -> SuccessGreen
    else -> SomedayGrey
}

fun priorityLabel(p: Int): String = when (p) {
    1 -> "P1 Critical"
    2 -> "P2 High"
    3 -> "P3 Medium"
    4 -> "P4 Low"
    else -> "P5 Someday"
}

private val LightColors = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = MidnightNavy,
    secondary = MidnightNavy,
    onSecondary = Color.White,
    tertiary = SuccessGreen,
    background = LightBackground,
    onBackground = MidnightNavy,
    surface = Color.White,
    onSurface = MidnightNavy,
    surfaceVariant = Color(0xFFE8EEF9),
    onSurfaceVariant = Color(0xFF4A5677),
    outlineVariant = Color(0xFFCBD5EA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7C9DFF),
    onPrimary = MidnightNavy,
    primaryContainer = Color(0xFF16306E),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFB8C7EE),
    onSecondary = MidnightNavy,
    tertiary = Color(0xFF4ADE80),
    background = MidnightNavy,
    onBackground = Color(0xFFE6ECFA),
    surface = Color(0xFF101E44),
    onSurface = Color(0xFFE6ECFA),
    surfaceVariant = Color(0xFF1B2B57),
    onSurfaceVariant = Color(0xFFAEBBDA),
    outlineVariant = Color(0xFF2C3C6A),
)

@Composable
fun ComPrioZTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = Typography(), content = content)
}
