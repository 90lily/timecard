package com.lily.timecard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Primary = Color(0xFF2563EB)
private val Secondary = Color(0xFF64748B)
private val Success = Color(0xFF16A34A)
private val Danger = Color(0xFFDC2626)
private val Background = Color(0xFFEEF1F5)
private val Surface = Color(0xFFFFFFFF)

val LightColors = lightColorScheme(
    primary = Primary,
    secondary = Secondary,
    background = Background,
    surface = Surface,
    error = Danger,
)

val DarkColors = darkColorScheme(
    primary = Primary,
    secondary = Secondary,
)

val SuccessColor = Success
val DangerColor = Danger

@Composable
fun TimeCardTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}
