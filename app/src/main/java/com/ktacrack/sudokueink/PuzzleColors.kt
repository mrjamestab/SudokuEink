package com.ktacrack.sudokueink

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
internal data class PuzzleColors(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val tint: Color,
    val fixed: Color,
    val grid: Color,
    val error: Color,
    val errorBackground: Color
)

private val LightPuzzleColors = PuzzleColors(
    background = Color(0xFFF3F5EF), surface = Color(0xFFFFFEF8), ink = Color(0xFF202C27),
    muted = Color(0xFF56675F), line = Color(0xFFCDD7CF), accent = Color(0xFF285D4B),
    onAccent = Color(0xFFFFFFFF), tint = Color(0xFFDCECE1), fixed = Color(0xFFE9EEE6),
    grid = Color(0xFF758A7D), error = Color(0xFF9B252C), errorBackground = Color(0xFFF8DFDC)
)

private val DarkPuzzleColors = PuzzleColors(
    background = Color(0xFF111B17), surface = Color(0xFF192721), ink = Color(0xFFEDF4EE),
    muted = Color(0xFFB4C7BC), line = Color(0xFF41574B), accent = Color(0xFF9AD8BA),
    onAccent = Color(0xFF12392A), tint = Color(0xFF284437), fixed = Color(0xFF22352C),
    grid = Color(0xFF8DAA99), error = Color(0xFFFFB3AE), errorBackground = Color(0xFF512C2E)
)

@Composable
internal fun puzzleColors(): PuzzleColors =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkPuzzleColors else LightPuzzleColors
