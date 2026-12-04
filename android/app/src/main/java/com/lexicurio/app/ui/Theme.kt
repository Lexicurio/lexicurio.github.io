package com.lexicurio.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Palette {
    val accent = Color(0xFF1F4F8C)
    val accentDark = Color(0xFF9DBDEB)
    val brass = Color(0xFFA87319)
    val gold = Color(0xFFC9961C)
    val silver = Color(0xFF8F99A6)
    val bronze = Color(0xFFA1612E)
    fun medal(place: Int): Color = listOf(gold, silver, bronze)[(place - 1).coerceIn(0, 2)]
}

private val Light = lightColorScheme(
    primary = Palette.accent,
    onPrimary = Color.White,
    secondary = Palette.brass,
    secondaryContainer = Color(0xFFD6E2F3),
    onSecondaryContainer = Color(0xFF0B1E36),
    background = Color(0xFFF2F2F7),
    surface = Color(0xFFF2F2F7),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
)

private val Dark = darkColorScheme(
    primary = Palette.accentDark,
    onPrimary = Color(0xFF0B1E36),
    secondary = Color(0xFFD9A24A),
    secondaryContainer = Color(0xFF2A3D57),
    onSecondaryContainer = Color(0xFFD6E2F3),
    background = Color.Black,
    surface = Color.Black,
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerLow = Color(0xFF1C1C1E),
)

@Composable
fun LexicurioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
